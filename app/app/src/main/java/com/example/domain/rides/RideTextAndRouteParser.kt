package com.example.domain.rides

import com.example.data.local.RidePlatform
import kotlin.math.roundToInt

sealed class OfferGateResult {
    data class Allowed(val offer: ParsedRideOffer) : OfferGateResult()
    data class Rejected(val reason: String) : OfferGateResult()
}

data class LocalCalcResult(
    val fareBrl: Double,
    val totalKm: Double,
    val durationMinutes: Int,
    val perKm: Double,
    val perHour: Double,
    val estimatedCostBrl: Double,
    val netProfitBrl: Double,
    val profitPercent: Int,
    val verdict: String // "aceitar" | "atencao" | "recusar"
)

object LocalCalc {
    const val DEFAULT_COST_PER_KM = 1.2
    const val DEFAULT_MIN_PER_KM = 1.8
    const val DEFAULT_MIN_PER_HOUR = 25.0

    fun evaluate(
        fareBrl: Double,
        totalKm: Double,
        durationMinutes: Int,
        costPerKm: Double = DEFAULT_COST_PER_KM,
        minPerKm: Double = DEFAULT_MIN_PER_KM,
        minPerHour: Double = DEFAULT_MIN_PER_HOUR
    ): LocalCalcResult {
        val hasKm = totalKm > 0.0
        val hasTime = durationMinutes > 0
        val rkm = if (hasKm) round2(fareBrl / totalKm) else 0.0
        val rh = if (hasTime) round2(fareBrl / (durationMinutes / 60.0)) else 0.0
        val cost = if (hasKm) round2(totalKm * costPerKm.coerceAtLeast(0.0)) else 0.0
        val net = round2(fareBrl - cost)
        var problems = 0
        if (hasKm && rkm < minPerKm) problems++
        if (hasTime && rh < minPerHour) problems++
        if (net <= 0.0) problems++
        val verdict = when {
            problems == 0 -> "aceitar"
            problems == 1 -> "atencao"
            else -> "recusar"
        }
        val profitPct = if (fareBrl > 0.0) ((net / fareBrl) * 100.0).roundToInt() else 0
        return LocalCalcResult(
            fareBrl = round2(fareBrl),
            totalKm = round2(totalKm),
            durationMinutes = durationMinutes.coerceAtLeast(0),
            perKm = rkm,
            perHour = rh,
            estimatedCostBrl = cost,
            netProfitBrl = net,
            profitPercent = profitPct,
            verdict = verdict
        )
    }

    private fun round2(v: Double): Double = kotlin.math.round(v * 100.0) / 100.0
}

class RideTextAndRouteParser {

    companion object {
        const val ETA_AVG_KMH = 30.0
        private const val MIN_VALID_FARE_BRL = 3.0
        private const val MAX_VALID_FARE_BRL = 500.0

        private val MONEY_REGEX = Regex("""R\$\s*(\d{1,4}(?:[.,]\d{1,2})?)""", RegexOption.IGNORE_CASE)
        private val BARE_MONEY_REGEX = Regex("""^(\d{1,4}[.,]\d{2})$""")
        private val BARE_MONEY_INLINE_REGEX = Regex("""(?<![\d.,])(\d{1,4}[.,]\d{2})(?!\s*(?:km|min|m\b|/|h\b|\d))""", RegexOption.IGNORE_CASE)
        private val CURRENCY_TOKEN_REGEX = Regex("""^R\$?\s*$""", RegexOption.IGNORE_CASE)
        private val RATE_UNIT_REGEX = Regex("""(?:/\s*(?:km|min|hora|h)\b|r\$\s*[\d.,]+\s*/|km/h\b)""", RegexOption.IGNORE_CASE)
        // Valor de taxa por unidade (ex.: "R$ 3,50/km", "R$ 1,20/min"). Serve
        // para remover a taxa e nao confundir com a tarifa nem com a distancia.
        private val RATE_VALUE_REGEX = Regex("""R\$\s*[\d.,]+\s*/\s*(?:km|min|hora|h)\b""", RegexOption.IGNORE_CASE)

        private val DIST_REGEX = Regex(
            """(\d+(?:[.,]\d+)?)\s*(km|quil[oô]metros?|metros?|m(?![a-zA-Z/]))""",
            RegexOption.IGNORE_CASE
        )
        private val MIN_REGEX = Regex("""(\d+)\s*min(?:utos?)?\b""", RegexOption.IGNORE_CASE)

        private val RC_DIST_TEMPO_REGEX = Regex(
            """(\d+(?:[.,]\d+)?)\s*(km|quil[oô]metros?|metros?|m(?![a-zA-Z/]))\s*\(\s*(\d+)\s*min(?:utos?)?\s*\)""",
            RegexOption.IGNORE_CASE
        )
        private val RC_SUMMARY_KM_REGEX = Regex(
            """(\d+(?:[.,]\d+)?)\s*km\s*\(\s*R\$\s*([\d.,]+)\s*/\s*km\s*\)""",
            RegexOption.IGNORE_CASE
        )
        private val ANY_RATE_PER_KM_REGEX = Regex(
            """R\$\s*([\d.,]+)\s*/\s*km\b""",
            RegexOption.IGNORE_CASE
        )
        private val DIST_PREFIX_REGEX = Regex(
            """\(\s*\d+(?:[.,]\d+)?\s*(?:km|m|metros?)\s*\)\s*""",
            RegexOption.IGNORE_CASE
        )
        private val TIME_DIST_PREFIX_REGEX = Regex(
            """\d+\s*min(?:utos?)?\s*\(\s*\d+(?:[.,]\d+)?\s*(?:km|m|metros?)\s*\)\s*""",
            RegexOption.IGNORE_CASE
        )
        private val RC_SUMMARY_MIN_REGEX = Regex(
            """(\d+)\s*min(?:utos?)?\s*\(\s*R\$\s*[\d.,]+\s*/\s*min\s*\)""",
            RegexOption.IGNORE_CASE
        )
        // inDrive marca a distância de busca com "~": "~570 m", "~4,6 km".
        private val IND_TILDE_DIST_REGEX = Regex(
            """~\s*(\d+(?:[.,]\d+)?)\s*(km|quil[oô]metros?|metros?|m(?![a-zA-Z/]))""",
            RegexOption.IGNORE_CASE
        )
        private val PASSENGER_RATING_REGEX = Regex(
            """(?:[★⭐]\s*([345][.,]\d{1,2})|([345][.,]\d{1,2})\s*[★⭐]|nota\s*:?\s*([345][.,]\d{1,2}))""",
            RegexOption.IGNORE_CASE
        )

        private val STREET_PREFIX_REGEX = Regex(
            """^(?:r\.|rua|av\.|av\b|avenida|trav\.|travessa|alameda|al\.|rod\.|rodovia|br-\d+|est\.|estrada|praça|praca|largo|loteamento|condom[ií]nio|setor|bairro)\b""",
            RegexOption.IGNORE_CASE
        )

        private val ACCEPT_ANCHORS = listOf(
            "aceitar",
            "accept",
            "pegar corrida",
            "confirmar corrida",
            "aceitar oferta",
            "aceitar viagem",
            "deslize",
            "deslizar",
            "arraste",
            "arrastar",
            "puxe para aceitar"
        )

        private val POST_ACCEPT_ANCHORS = listOf(
            "cheguei ao local",
            "cheguei no local",
            "iniciar viagem",
            "iniciar corrida",
            "finalizar viagem",
            "finalizar corrida",
            "cancelar viagem",
            "cancelar corrida",
            "a caminho do embarque",
            "a caminho do passageiro",
            "a caminho do destino",
            "aguardando passageiro",
            "em andamento",
            "avaliar passageiro",
            "detalhes da viagem",
            "detalhes da corrida",
            "detalhes da rota",
            "corrida aceita",
            "viagem aceita",
            "ir para embarque",
            "navegar ate",
            "navegar até"
        )

        /**
         * Âncoras que NÃO existem em card de oferta: são botões/estados da
         * corrida já aceita. Elas vencem qualquer "Aceitar" que tenha sobrado
         * na árvore de acessibilidade (o botão antigo pode continuar invisível).
         */
        private val HARD_POST_ACCEPT_ANCHORS = listOf(
            "cheguei ao local",
            "cheguei no local",
            "iniciar viagem",
            "iniciar corrida",
            "finalizar viagem",
            "finalizar corrida",
            "a caminho do embarque",
            "a caminho do passageiro",
            "aguardando passageiro",
            "avaliar passageiro",
            "corrida aceita",
            "viagem aceita",
            "ir para embarque",
            "navegar ate",
            "navegar até"
        )

        private val HOME_ANCHORS = listOf(
            "carteira",
            "saldo disponivel",
            "saldo disponível",
            "meu saldo",
            "extrato",
            "ficar online",
            "ficar offline",
            "voce esta online",
            "você está online",
            "voce esta offline",
            "você está offline",
            "ganhos de hoje",
            // Urbano Norte (e afins): tela de histórico/ganhos não é oferta.
            "historico de ganhos",
            "historico de corridas",
            "seus ganhos neste dia",
            "ganhos neste dia",
            "ganho por km",
            "tempo online",
            "horas trabalhadas",
            "corridas por forma de pagamento",
            "taxa de aceita",
            "taxa de cancelamento",
            "procurando corridas",
            "buscando viagens"
        )
    }

    fun detectPlatform(packageName: String?, rawText: String): RidePlatform {
        PlatformCatalog.forPackage(packageName)?.let { return it.platform }
        val pkg = packageName.orEmpty().lowercase()
        val text = rawText.lowercase()
        return when {
            pkg.contains("uber") || text.contains("uber") -> RidePlatform.UBER
            pkg.contains("99") || pkg.contains("didi") || text.contains("99pop") || Regex("""\b99\b""").containsMatchIn(text) -> RidePlatform.NINE_NINE
            pkg.contains("indriver") || text.contains("indrive") || text.contains("indriver") -> RidePlatform.INDRIVE
            pkg.contains("lamov") || text.contains("la move") || text.contains("lamove") -> RidePlatform.LAMOVE
            pkg.contains("urban66") || text.contains("urban66") || text.contains("urban 66") -> RidePlatform.URBAN66
            pkg.contains("rapidoc") || text.contains("rapidocar") || text.contains("rápidocar") || text.contains("rapidoc") -> RidePlatform.RAPIDOC
            text.contains("particular") -> RidePlatform.PARTICULAR
            else -> RidePlatform.OUTRA
        }
    }

    fun parseOffer(rawText: String, sourcePackage: String? = null): ParsedRideOffer? {
        val nodes = splitRawTextToNodes(rawText)
        return parseNodes(nodes, sourcePackage)
    }

    fun parseNodes(nodes: List<String>, sourcePackage: String? = null): ParsedRideOffer? {
        val cleanNodes = nodes.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanNodes.isEmpty()) return null

        val joined = cleanNodes.joinToString("\n")
        val spec = PlatformCatalog.forPackage(sourcePackage)
        val platform = spec?.platform ?: detectPlatform(sourcePackage, joined)
        val isRapidocar = spec?.id == "rapidocar" || platform == RidePlatform.RAPIDOC
        val isIndrive = spec?.id == "indrive" || platform == RidePlatform.INDRIVE

        val baseOffer = when {
            isRapidocar ->
                parseRapidocar(cleanNodes, joined, platform) ?: parseGeneric(cleanNodes, joined, platform)
            isIndrive ->
                parseIndrive(cleanNodes, joined, platform) ?: parseGeneric(cleanNodes, joined, platform)
            else ->
                parseGeneric(cleanNodes, joined, platform)
        } ?: return null

        val passengerRating = extractPassengerRating(cleanNodes)
        return applyEtaEstimate(baseOffer).copy(
            rawText = joined,
            rawNodes = cleanNodes,
            passengerRating = passengerRating
        )
    }

    /**
     * Parser leniente: não exige valor (R$) na tela, mas exige estrutura forte
     * de oferta (âncora de aceite + 2+ endereços). Usado quando o parser
     * rigoroso falha, ex. Waze que nem sempre expõe o preço como texto
     * acessível.
     */
    private fun parseLenientOffer(
        nodes: List<String>,
        joinedRawText: String,
        platform: RidePlatform
    ): ParsedRideOffer? {
        // Sem âncora de aceite não é oferta.
        if (!hasAcceptAnchors(nodes)) return null
        val (pickupKm, tripKm, totalMin) = extractGenericDistancesAndTime(nodes)
        val (origin, destination) = extractOriginAndDestination(nodes)
        // Precisa de ao menos origem e destino preenchidos.
        if (origin.isBlank() || destination.isBlank()) return null
        // Pelo menos uma métrica de distância ou tempo.
        if (pickupKm <= 0.0 && tripKm <= 0.0 && totalMin <= 0) return null
        return ParsedRideOffer(
            platform = platform,
            fareBrl = 0.0,
            pickupDistanceKm = pickupKm,
            tripDistanceKm = tripKm,
            durationMinutes = totalMin,
            originText = origin,
            destinationText = destination,
            rawText = joinedRawText,
            displayedRatePerKm = null,
            etaEstimated = false,
            pickupDurationMinutes = 0
        )
    }

    private fun extractPassengerRating(nodes: List<String>): Double? {
        for (node in nodes) {
            if (node.contains("R$", ignoreCase = true) ||
                node.contains("km", ignoreCase = true) ||
                node.contains("min", ignoreCase = true)
            ) {
                // Only inspect nodes with explicit star/nota token if currency or km are also on same line
                if (!node.contains("★") && !node.contains("⭐") && !node.contains("nota", ignoreCase = true)) {
                    continue
                }
            }
            val m = PASSENGER_RATING_REGEX.find(node) ?: continue
            val rawNum = listOf(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                .firstOrNull { it.isNotBlank() }
                ?.replace(',', '.')
                ?.toDoubleOrNull()
            if (rawNum != null && rawNum in 3.0..5.0) {
                return rawNum
            }
        }
        return null
    }

    /**
     * Pipeline oficial anti-falso-positivo (4 camadas no modo automático):
     * 1) Bloqueia telas pós-aceite / corrida em andamento
     * 2) Bloqueia telas de mapa / carteira / resumo sem âncora de aceite
     * 3) Faz parsing nó-a-nó (+ RápidoCar dedicado + ETA 30 km/h)
     * 4) Valida que o card é de oferta real (valor, distância/tempo, âncora ou 2+ endereços)
     */
    fun parseAndValidateAutoOffer(
        nodes: List<String>,
        sourcePackage: String?
    ): OfferGateResult {
        val cleanNodes = nodes.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanNodes.isEmpty()) return OfferGateResult.Rejected("Tela vazia")

        if (isPostAcceptScreen(cleanNodes)) {
            return OfferGateResult.Rejected("Gate pós-aceite: corrida em andamento ou tela final")
        }
        if (isHomeOrWalletScreen(cleanNodes)) {
            return OfferGateResult.Rejected("Gate inicial/carteira: tela sem botão de aceite")
        }

        val parsed = parseNodes(cleanNodes, sourcePackage)
            ?: parseLenientOffer(
                cleanNodes,
                cleanNodes.joinToString("\n"),
                detectPlatform(sourcePackage, cleanNodes.joinToString("\n"))
            )
            ?: return OfferGateResult.Rejected("Sem valor ou estrutura mínima de oferta")

        if (!isOfferScreen(cleanNodes, parsed)) {
            return OfferGateResult.Rejected("Gate oferta: sem distância/tempo ou âncoras válidas de chamada")
        }

        return OfferGateResult.Allowed(parsed)
    }

    fun hasAcceptAnchors(nodes: List<String>): Boolean {
        val normalized = nodes.map { TextNormalizer.normalize(it) }
        return normalized.any { line ->
            ACCEPT_ANCHORS.any { anchor -> line.contains(anchor) }
        }
    }

    fun isPostAcceptScreen(nodes: List<String>): Boolean {
        val normalized = nodes.map { TextNormalizer.normalize(it) }
        val hardMatch = normalized.any { line ->
            HARD_POST_ACCEPT_ANCHORS.any { anchor -> line.contains(TextNormalizer.normalize(anchor)) }
        }
        if (hardMatch) return true
        if (hasAcceptAnchors(nodes)) return false
        return normalized.any { line ->
            POST_ACCEPT_ANCHORS.any { anchor -> line.contains(TextNormalizer.normalize(anchor)) }
        }
    }

    fun isHomeOrWalletScreen(nodes: List<String>): Boolean {
        if (hasAcceptAnchors(nodes)) return false
        val normalized = nodes.map { TextNormalizer.normalize(it) }
        return normalized.any { line ->
            HOME_ANCHORS.any { anchor -> line.contains(TextNormalizer.normalize(anchor)) }
        }
    }

    fun isOfferScreen(nodes: List<String>, parsed: ParsedRideOffer): Boolean {
        if (parsed.fareBrl > 0.0 && parsed.fareBrl < MIN_VALID_FARE_BRL) return false
        val hasMetrics = parsed.pickupDistanceKm > 0.0 ||
            parsed.tripDistanceKm > 0.0 ||
            parsed.durationMinutes > 0
        val hasBothAddresses = parsed.originText.isNotBlank() && parsed.destinationText.isNotBlank()
        val isIndriveWithAddresses = parsed.platform == RidePlatform.INDRIVE &&
            parsed.fareBrl >= MIN_VALID_FARE_BRL &&
            hasBothAddresses
        if (!hasMetrics && !isIndriveWithAddresses) return false

        if (hasAcceptAnchors(nodes)) return true
        if (hasBothAddresses) return true

        val addressCount = nodes.count { isLikelyStreetAddress(it) }
        return addressCount >= 2
    }

    fun applyEtaEstimate(offer: ParsedRideOffer): ParsedRideOffer {
        if (offer.durationMinutes > 0) {
            // Preserva o total já calculado (inclusive quando o parser somou
            // o embarque estimado a um tempo de viagem).
            return offer
        }
        val baseKm = if (offer.tripDistanceKm > 0.0) offer.tripDistanceKm else offer.pickupDistanceKm
        return if (baseKm > 0.0) {
            val estMin = ((baseKm / ETA_AVG_KMH) * 60.0).roundToInt().coerceAtLeast(1)
            offer.copy(durationMinutes = estMin, etaEstimated = true)
        } else {
            offer.copy(durationMinutes = 0, etaEstimated = false)
        }
    }

    /**
     * Parser específico do inDrive.
     *
     * O card do inDrive escreve a distância até o passageiro com "~" na
     * frente ("~570 m", "~4,6 km"), logo acima do valor da oferta. Antes
     * desse marcador o número caía na regra genérica "primeira distância =
     * embarque quando há duas, senão viagem" e acabava gravado como
     * VIAGEM — o card do RodaNorte mostrava "Embarque 0,0 km" e o R$/km
     * era calculado sobre a distância de busca.
     *
     * A distância da viagem normalmente só existe no mapa (não é texto
     * acessível); quando aparece (ex.: "9,0 km"), é usada como viagem. Sem
     * ela a oferta fica com viagem 0 e o motor marca a avaliação como
     * INCOMPLETA em vez de inventar nota.
     */
    private fun cleanIndriveNodeAddress(raw: String): String {
        var text = raw.trim()
        if (text.length > 2 && (text.startsWith("A ") || text.startsWith("B "))) {
            text = text.substring(2).trim()
        }
        text = text.replace(Regex("(\\.\\.\\.|…)\\s*$"), "").trim()
        val openIdx = text.lastIndexOf('(')
        val closeIdx = text.lastIndexOf(')')
        if (openIdx >= 0 && closeIdx < openIdx) {
            text = "$text)"
        }
        return text.replace(Regex("\\s*-\\s*\\)$"), ")").trim()
    }

    private fun parseIndrive(
        nodes: List<String>,
        joinedRawText: String,
        platform: RidePlatform
    ): ParsedRideOffer? {
        var explicitOrigin = ""
        var explicitDest = ""
        val normalized = nodes.map { raw ->
            val trimmed = raw.trim()
            when {
                trimmed.length > 3 && trimmed.startsWith("A ") -> {
                    val cleaned = cleanIndriveNodeAddress(trimmed)
                    if (explicitOrigin.isBlank() && cleaned.length >= 4 && !isDistanceOnly(cleaned)) {
                        explicitOrigin = cleaned
                    }
                    cleaned
                }
                trimmed.length > 3 && trimmed.startsWith("B ") -> {
                    val cleaned = cleanIndriveNodeAddress(trimmed)
                    if (explicitDest.isBlank() && cleaned.length >= 4 && !isDistanceOnly(cleaned)) {
                        explicitDest = cleaned
                    }
                    cleaned
                }
                else -> cleanIndriveNodeAddress(trimmed)
            }
        }

        // 1) Embarque: a distância com "~" na frente.
        var pickupKm = 0.0
        var pickupToken: String? = null
        for (node in normalized) {
            val m = IND_TILDE_DIST_REGEX.find(node) ?: continue
            val unit = m.groupValues[2].lowercase()
            // Em metros, "1.200 m" é milhar; em km, "1.200 km" no card é 1,2 km.
            val num = if (unit == "m" || unit.startsWith("metro")) {
                parseLocalizedNumber(m.groupValues[1])
            } else {
                m.groupValues[1].replace(",", ".").toDoubleOrNull()
            } ?: continue
            pickupKm = toKm(num, unit)
            if (pickupKm in 0.02..250.0) {
                pickupToken = m.value
                break
            }
        }
        if (pickupKm <= 0.0) {
            // Sem o "~" (algum aparelho entrega o til separado): no card do
            // inDrive a primeira distância em texto é a de busca.
            outer@ for (node in normalized) {
                val cleaned = node.replace(RATE_VALUE_REGEX, " ")
                if (cleaned.contains("km/h", ignoreCase = true) ||
                    cleaned.contains("/km", ignoreCase = true)
                ) {
                    continue
                }
                for (m in DIST_REGEX.findAll(cleaned)) {
                    val num = parseLocalizedNumber(m.groupValues[1]) ?: continue
                    val km = toKm(num, m.groupValues[2].lowercase())
                    if (km in 0.02..250.0) {
                        pickupKm = km
                        break@outer
                    }
                }
            }
        }

        // 2) Tarifa: primeiro "R$" do card é a oferta do passageiro
        // ("R$ 15"); chips de sugestão ("R$ 17", "R$ 18") vêm depois.
        val fare = extractFareFromNodes(normalized, maxCap = MAX_VALID_FARE_BRL) ?: return null

        // 3) Viagem: qualquer OUTRA distância que não seja o embarque
        // (ex.: etiqueta "9,0 km" do mapa, quando o mapa expõe texto).
        var tripKm = 0.0
        val minuteLegs = mutableListOf<Int>()
        for (node in normalized) {
            val withoutPickup = pickupToken?.let { node.replace(it, " ") } ?: node
            val cleanedForDistance = withoutPickup.replace(RATE_VALUE_REGEX, " ")
            if (!cleanedForDistance.contains("km/h", ignoreCase = true) &&
                !cleanedForDistance.contains("/km", ignoreCase = true)
            ) {
                DIST_REGEX.findAll(cleanedForDistance).forEach { m ->
                    val num = parseLocalizedNumber(m.groupValues[1]) ?: return@forEach
                    val km = toKm(num, m.groupValues[2].lowercase())
                    // Igual ao embarque é eco do mesmo número (balão do mapa).
                    if (km in 0.02..250.0 && kotlin.math.abs(km - pickupKm) > 0.02) {
                        tripKm = maxOf(tripKm, km)
                    }
                }
            }
            val lowerNode = node.lowercase()
            val isCountdownOrRate = lowerNode.contains("/min") ||
                lowerNode.contains("expira") ||
                lowerNode.contains("restant")
            if (!isCountdownOrRate) {
                MIN_REGEX.findAll(node).forEach { m ->
                    val mins = m.groupValues[1].toIntOrNull() ?: 0
                    if (mins in 1..360 && !minuteLegs.contains(mins)) {
                        minuteLegs.add(mins)
                    }
                }
            }
        }
        val totalMin = minuteLegs.take(2).sum().coerceAtMost(360)

        val (extractedOrigin, extractedDest) = extractOriginAndDestination(normalized)
        val origin = explicitOrigin.ifBlank { extractedOrigin }
        val destination = explicitDest.ifBlank { extractedDest }

        val hasAnyAddressPair = origin.isNotBlank() && destination.isNotBlank()
        if (pickupKm <= 0.0 && tripKm <= 0.0 && totalMin <= 0 && !hasAnyAddressPair) {
            return null
        }

        return ParsedRideOffer(
            platform = platform,
            fareBrl = fare,
            pickupDistanceKm = pickupKm,
            tripDistanceKm = tripKm,
            durationMinutes = totalMin,
            originText = origin,
            destinationText = destination,
            rawText = joinedRawText
        )
    }

    private fun parseRapidocar(
        nodes: List<String>,
        joinedRawText: String,
        platform: RidePlatform
    ): ParsedRideOffer? {
        // 1) Fare: "(Motorista)" followed by value or inline, else valid R$ 3..300
        var fare: Double? = null
        for (i in nodes.indices) {
            val lower = nodes[i].lowercase()
            if (lower.contains("(motorista)") || lower.contains("motorista")) {
                fare = extractFirstMoneyValue(nodes[i], allowBare = true, maxCap = 300.0)
                    ?: nodes.getOrNull(i + 1)?.let { extractFirstMoneyValue(it, allowBare = true, maxCap = 300.0) }
                if (fare != null) break
            }
        }
        if (fare == null) {
            fare = extractFareFromNodes(nodes, maxCap = 300.0)
        }
        if (fare == null) return null

        // 2) Extract summary rate lines (if any): e.g. "5,5 km (R$ 2,84/km)" & "9 min (R$ 1,71/min)"
        var summaryKm: Double? = null
        var summaryMin: Int? = null
        var summaryRate: Double? = null
        val rcLegs = mutableListOf<Pair<Double, Int>>()

        for (node in nodes) {
            RC_SUMMARY_KM_REGEX.find(node)?.let { m ->
                summaryKm = m.groupValues[1].replace(",", ".").toDoubleOrNull()
                summaryRate = m.groupValues[2].replace(",", ".").toDoubleOrNull()
            }
            RC_SUMMARY_MIN_REGEX.find(node)?.let { m ->
                summaryMin = m.groupValues[1].toIntOrNull()
            }
            if (!RATE_UNIT_REGEX.containsMatchIn(node)) {
                RC_DIST_TEMPO_REGEX.findAll(node).forEach { match ->
                    val valNum = match.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return@forEach
                    val unit = match.groupValues[2].lowercase()
                    val kmVal = toKm(valNum, unit)
                    val minsVal = match.groupValues[3].toIntOrNull() ?: 0
                    rcLegs.add(kmVal to minsVal)
                }
            }
        }

        val (origin, destination) = extractOriginAndDestination(nodes)

        var pickupKm: Double
        var tripKm: Double
        val totalMin: Int
        var pickupMin = 0

        when {
            rcLegs.size >= 2 -> {
                pickupKm = rcLegs.first().first
                tripKm = rcLegs.drop(1).sumOf { it.first }
                pickupMin = rcLegs.first().second
                totalMin = summaryMin ?: rcLegs.sumOf { it.second }
            }
            rcLegs.size == 1 -> {
                val firstKm = rcLegs.first().first
                val firstMin = rcLegs.first().second
                val sumKm = summaryKm
                if (sumKm != null && sumKm > firstKm) {
                    // Só um trecho foi lido. Na dúvida, o trecho maior é tratado
                    // como deslocamento (o robô nunca aceita por engano um
                    // embarque distante). Falso negativo é seguro; falso
                    // positivo não é.
                    val otherKm = (sumKm - firstKm).coerceAtLeast(0.0)
                    pickupKm = maxOf(firstKm, otherKm)
                    tripKm = minOf(firstKm, otherKm)
                } else {
                    pickupKm = 0.0
                    tripKm = firstKm
                }
                totalMin = summaryMin ?: firstMin
            }
            else -> {
                val (genPickup, genTrip, genMin) = extractGenericDistancesAndTime(nodes)
                pickupKm = genPickup
                tripKm = genTrip
                totalMin = summaryMin ?: genMin
            }
        }

        // O card do RápidoCar repete o total em "7,7 km (R$ 1,71/km)". Se as
        // pernas lidas somarem menos que o total, a parte que faltou é o
        // deslocamento (que aparece antes na tela) — corrige o caso em que o
        // leitor perde a linha do embarque e o robô aceita achando que é perto.
        val summaryTotal = summaryKm
        if (summaryTotal != null && summaryTotal > pickupKm + tripKm + 0.05) {
            val missing = summaryTotal - pickupKm - tripKm
            if (pickupKm <= 0.0) {
                pickupKm = missing
            } else {
                tripKm += missing
            }
        }
        if (rcLegs.isEmpty() && summaryTotal != null) {
            tripKm = summaryTotal
        }

        return ParsedRideOffer(
            platform = platform,
            fareBrl = fare,
            pickupDistanceKm = pickupKm,
            tripDistanceKm = tripKm,
            durationMinutes = totalMin,
            originText = origin,
            destinationText = destination,
            rawText = joinedRawText,
            displayedRatePerKm = summaryRate,
            pickupDurationMinutes = pickupMin.coerceIn(0, totalMin.coerceAtLeast(0))
        )
    }

    private fun parseGeneric(
        nodes: List<String>,
        joinedRawText: String,
        platform: RidePlatform
    ): ParsedRideOffer? {
        val fareBrl = extractFareFromNodes(nodes, maxCap = MAX_VALID_FARE_BRL) ?: return null
        val (pickupKm, tripKm, totalMin) = extractGenericDistancesAndTime(nodes)
        val (origin, destination) = extractOriginAndDestination(nodes)
        val displayedRate = nodes.firstNotNullOfOrNull { node ->
            ANY_RATE_PER_KM_REGEX.find(node)?.groupValues?.getOrNull(1)
                ?.let(::parseLocalizedNumber)
        }

        // Um único tempo no card costuma ser só o da VIAGEM: La Move e Urban66
        // não mostram o tempo até o embarque, enquanto Urbano Norte e RápidoCar
        // mostram as duas pernas (dois tempos, total já correto). Sem isso o
        // R$/h dessas plataformas saía inflado porque o deslocamento não entrava
        // na conta. O total normalizado é o mesmo em todas.
        var durationMinutes = totalMin
        var pickupDurationMinutes = 0
        var etaEstimated = false
        if (totalMin > 0 && pickupKm > 0.0 && tripKm > 0.0 && countTimeMatches(nodes) == 1) {
            val estimatedPickup = kotlin.math.ceil((pickupKm / ETA_AVG_KMH) * 60.0)
                .toInt()
                .coerceAtLeast(1)
            durationMinutes = totalMin + estimatedPickup
            pickupDurationMinutes = estimatedPickup
            etaEstimated = true
        }

        return ParsedRideOffer(
            platform = platform,
            fareBrl = fareBrl,
            pickupDistanceKm = pickupKm,
            tripDistanceKm = tripKm,
            durationMinutes = durationMinutes,
            originText = origin,
            destinationText = destination,
            rawText = joinedRawText,
            displayedRatePerKm = displayedRate,
            etaEstimated = etaEstimated,
            pickupDurationMinutes = pickupDurationMinutes
        )
    }

    /** Quantos tempos ("X min") o card traz fora das taxas R$/min. */
    private fun countTimeMatches(nodes: List<String>): Int {
        var count = 0
        for (node in nodes) {
            if (node.contains("/min", ignoreCase = true)) continue
            MIN_REGEX.findAll(node).forEach { m ->
                val mins = m.groupValues[1].toIntOrNull() ?: 0
                if (mins in 1..360) count++
            }
        }
        return count
    }

    private fun extractFareFromNodes(nodes: List<String>, maxCap: Double): Double? {
        val hasCurrencyMarker = nodes.any {
            it.contains("R$", ignoreCase = true) || CURRENCY_TOKEN_REGEX.matches(it)
        }

        for (i in nodes.indices) {
            val node = nodes[i]
            // Linha com taxa por km/min: remove SO a taxa e procura a tarifa
            // de verdade que possa estar na mesma linha. Antes a linha inteira
            // era descartada e "R$ 19,80 • R$ 3,30/km" podia virar 3,30.
            if (RATE_UNIT_REGEX.containsMatchIn(node)) {
                val withoutRates = RATE_VALUE_REGEX.replace(node, " ")
                extractFirstMoneyValue(withoutRates, allowBare = false, maxCap = maxCap)?.let { return it }
                continue
            }

            // Explicit R$ inside node
            extractFirstMoneyValue(node, allowBare = false, maxCap = maxCap)?.let { return it }

            // Split node case: node[i] == "R$" and node[i+1] == "17,02"
            if (CURRENCY_TOKEN_REGEX.matches(node)) {
                val nextNode = nodes.getOrNull(i + 1)
                if (nextNode != null && !RATE_UNIT_REGEX.containsMatchIn(nextNode)) {
                    extractFirstMoneyValue(nextNode, allowBare = true, maxCap = maxCap)?.let { return it }
                }
            }
        }

        // Bare money fallback ONLY when currency marker is present anywhere on
        // the screen. Pega o MAIOR valor plausivel: evita confundir nota do
        // motorista ("4,90") ou contador com a tarifa.
        if (hasCurrencyMarker) {
            var best: Double? = null
            for (node in nodes) {
                if (RATE_UNIT_REGEX.containsMatchIn(node)) continue
                BARE_MONEY_REGEX.find(node)?.let { match ->
                    val parsed = parseLocalizedNumber(match.groupValues[1])
                    if (parsed != null && parsed in MIN_VALID_FARE_BRL..maxCap) {
                        if (best == null || parsed > best!!) best = parsed
                    }
                }
            }
            if (best != null) return best
        }

        return null
    }

    private fun extractFirstMoneyValue(
        text: String,
        allowBare: Boolean,
        maxCap: Double
    ): Double? {
        MONEY_REGEX.findAll(text).forEach { match ->
            val value = parseLocalizedNumber(match.groupValues[1])
            if (value != null && value in MIN_VALID_FARE_BRL..maxCap) {
                return value
            }
        }
        if (allowBare) {
            val trimmed = text.trim()
            val match = BARE_MONEY_REGEX.find(trimmed) ?: BARE_MONEY_INLINE_REGEX.find(trimmed)
            match?.let {
                val value = parseLocalizedNumber(it.groupValues[1])
                if (value != null && value in MIN_VALID_FARE_BRL..maxCap) {
                    return value
                }
            }
        }
        return null
    }

    private fun extractGenericDistancesAndTime(nodes: List<String>): Triple<Double, Double, Int> {
        val distanceLegsKm = mutableListOf<Double>()
        var totalMinutes = 0

        for (node in nodes) {
            val cleanedForDistance = node
                .replace(RATE_VALUE_REGEX, " ")
                .replace(Regex("""\(\s*R\$\s*[\d.,]+\s*/\s*(?:km|min)\s*\)""", RegexOption.IGNORE_CASE), "")
            if (!cleanedForDistance.contains("km/h", ignoreCase = true) &&
                !cleanedForDistance.contains("/km", ignoreCase = true)
            ) {
                DIST_REGEX.findAll(cleanedForDistance).forEach { m ->
                    val num = parseLocalizedNumber(m.groupValues[1]) ?: return@forEach
                    val unit = m.groupValues[2].lowercase()
                    val km = toKm(num, unit)
                    if (km in 0.02..250.0) {
                        distanceLegsKm.add(km)
                    }
                }
            }

            if (!node.contains("/min", ignoreCase = true)) {
                MIN_REGEX.findAll(cleanedForDistance).forEach { m ->
                    val mins = m.groupValues[1].toIntOrNull() ?: 0
                    if (mins in 1..360) {
                        totalMinutes += mins
                    }
                }
            }
        }

        // Alguns cards repetem a distancia total num resumo. Se uma perna for
        // ~igual a soma das outras, ela e o total (nao uma terceira perna) e
        // somar tudo dobraria a viagem, derrubando o R$/km. Vale tanto para o
        // total no fim quanto no comeco do card.
        var changed = true
        while (changed && distanceLegsKm.size >= 3) {
            changed = false
            for (idx in listOf(distanceLegsKm.lastIndex, 0)) {
                if (idx !in distanceLegsKm.indices) continue
                val total = distanceLegsKm[idx]
                val others = distanceLegsKm.filterIndexed { i, _ -> i != idx }
                if (others.isNotEmpty() && kotlin.math.abs(total - others.sum()) <= 0.15) {
                    distanceLegsKm.removeAt(idx)
                    changed = true
                    break
                }
            }
        }

        val pickupKm: Double
        val tripKm: Double
        when {
            distanceLegsKm.size >= 2 -> {
                pickupKm = distanceLegsKm.first()
                tripKm = distanceLegsKm.drop(1).sum()
            }
            distanceLegsKm.size == 1 -> {
                pickupKm = 0.0
                tripKm = distanceLegsKm.first()
            }
            else -> {
                pickupKm = 0.0
                tripKm = 0.0
            }
        }

        return Triple(pickupKm, tripKm, totalMinutes)
    }

    private fun toKm(value: Double, unit: String): Double {
        return if (unit == "m" || unit.startsWith("metro")) {
            value / 1000.0
        } else {
            value
        }
    }

    /**
     * Converte números pt-BR/en-US preservando separador de milhar
     * (ex.: "1.200" -> 1200.0, "1.200,50" -> 1200.5, "1,200.50" -> 1200.5, "12,50" -> 12.5).
     */
    internal fun parseLocalizedNumber(raw: String): Double? {
        val cleaned = raw.trim().replace(" ", "")
        if (cleaned.isEmpty()) return null
        val lastDot = cleaned.lastIndexOf('.')
        val lastComma = cleaned.lastIndexOf(',')
        val normalized = when {
            lastDot >= 0 && lastComma >= 0 -> {
                val decimal = if (lastComma > lastDot) ',' else '.'
                val thousands = if (decimal == ',') '.' else ','
                cleaned.replace(thousands.toString(), "").replace(decimal, '.')
            }
            lastComma >= 0 -> normalizeSingleNumericSeparator(cleaned, ',')
            lastDot >= 0 -> normalizeSingleNumericSeparator(cleaned, '.')
            else -> cleaned
        }
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun normalizeSingleNumericSeparator(text: String, separator: Char): String {
        val occurrences = text.count { it == separator }
        if (occurrences > 1) return text.replace(separator.toString(), "")
        val parts = text.split(separator)
        if (parts.size != 2 || parts[0].isEmpty() || parts[1].isEmpty()) return text
        val prefix = parts[0]
        val suffix = parts[1]
        val looksLikeThousands = prefix.length <= 3 &&
            suffix.length == 3 &&
            prefix.all { it.isDigit() } &&
            suffix.all { it.isDigit() }
        return if (looksLikeThousands) prefix + suffix else text.replace(separator, '.')
    }

    private fun extractOriginAndDestination(lines: List<String>): Pair<String, String> {
        var origin = ""
        var destination = ""

        for (line in lines) {
            val lower = line.lowercase()
            when {
                lower.startsWith("origem:") || lower.startsWith("de:") || lower.startsWith("embarque:") -> {
                    val value = line.substringAfter(":").trim()
                    // "Embarque: 3,2 km (6 min)" é distância, não endereço.
                    if (!isDistanceOnly(value)) origin = value
                }
                lower.startsWith("destino:") || lower.startsWith("para:") || lower.startsWith("desembarque:") -> {
                    val value = line.substringAfter(":").trim()
                    if (!isDistanceOnly(value)) destination = value
                }
            }
        }

        if (origin.isNotBlank() && destination.isNotBlank()) {
            return origin to destination
        }

        // Enderecos ancorados no marcador de distancia do card
        // ("(1,30 km) Rua ...", "2 min (667m) R. ...", "7,0 km (11 min) Rua ...").
        // Evita pegar rotulos do mapa ("Av. Brasil", "Nova Brasília").
        val anchored = lines.mapNotNull { raw ->
            val stripped = raw
                .replace(TIME_DIST_PREFIX_REGEX, "")
                .replace(DIST_PREFIX_REGEX, "")
                .trim()
            if (stripped == raw.trim() || stripped.isEmpty()) return@mapNotNull null
            if (!isLikelyStreetAddress(stripped) && !isLikelyPlaceAddress(stripped)) {
                return@mapNotNull null
            }
            stripped
        }
        if (anchored.size >= 2) {
            return anchored[0] to anchored[1]
        }
        if (anchored.size == 1) {
            if (origin.isBlank()) origin = anchored[0]
            else if (destination.isBlank()) destination = anchored[0]
        }

        val addressCandidates = lines.filter { isLikelyStreetAddress(it) }
        if (addressCandidates.size >= 2) {
            if (origin.isBlank()) origin = addressCandidates[0]
            if (destination.isBlank()) destination = addressCandidates.last()
        } else if (addressCandidates.size == 1) {
            if (origin.isBlank()) origin = addressCandidates[0]
            else if (destination.isBlank()) destination = addressCandidates[0]
        }
        return origin to destination
    }

    private fun isLikelyStreetAddress(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 10) return false
        // "2,4 km (4 min)" tem vírgula decimal, mas é distância, não rua.
        if (isDistanceOnly(trimmed)) return false
        val l = trimmed.lowercase()
        if (MONEY_REGEX.containsMatchIn(l) || CURRENCY_TOKEN_REGEX.matches(l) || BARE_MONEY_REGEX.matches(l)) {
            return false
        }
        if (ACCEPT_ANCHORS.any { l.contains(it) } ||
            l.contains("recusar") ||
            l.contains("rejeitar") ||
            l.contains("mapa do google")
        ) {
            return false
        }
        // Rotulo de mapa nao tem numero nem virgula (ex.: "Av. Brasil").
        val looksLikeMapLabel = !trimmed.any { it.isDigit() } && !trimmed.contains(",")
        if (looksLikeMapLabel) return false
        return STREET_PREFIX_REGEX.containsMatchIn(trimmed) ||
            l.contains("rua ") ||
            l.contains("av.") ||
            l.contains("av ") ||
            l.contains("avenida") ||
            l.contains("bairro") ||
            l.contains(" - ") ||
            l.contains(",")
    }

    /**
     * Aceita pontos de embarque que são nomes de lugar (praça, shopping,
     * condomínio) sem o prefixo "Rua/Av." e sem número. Eles só entram quando
     * a linha veio ancorada por distância/tempo, o que reduz falso positivo.
     */
    private fun isDistanceOnly(value: String): Boolean {
        val text = value.trim()
        if (text.isEmpty()) return true
        return Regex(
            """^[\d.,]+\s*(km|m|metros?)\s*(\(\s*\d+\s*min(?:utos?)?\s*\))?$""",
            RegexOption.IGNORE_CASE
        ).matches(text) ||
            Regex(
                """^\(\s*[\d.,]+\s*(km|m|metros?)\s*\)$""",
                RegexOption.IGNORE_CASE
            ).matches(text)
    }

    private fun isLikelyPlaceAddress(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length !in 6..70) return false
        if (trimmed.count { it == ' ' } < 1) return false
        val lower = trimmed.lowercase()
        if (MONEY_REGEX.containsMatchIn(trimmed) ||
            BARE_MONEY_REGEX.matches(trimmed) ||
            lower.contains("aceitar") ||
            lower.contains("recusar") ||
            lower.contains("mapa") ||
            lower.contains("rota") ||
            lower.contains("motorista") ||
            lower.contains("passageiro") ||
            lower.contains("embarque") ||
            lower.contains("destino")
        ) {
            return false
        }
        if (lower == "ji-parana" || lower == "ji-paraná" ||
            lower == "ji-parana - ro" || lower == "ji-paraná - ro"
        ) {
            return false
        }
        return trimmed.any { it.isLetter() }
    }

    private fun splitRawTextToNodes(rawText: String): List<String> {
        return rawText
            .split("\n", "|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
}
