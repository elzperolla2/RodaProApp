package com.example.domain.rides

import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.RidePlatform
import java.text.Normalizer
import java.util.Locale

enum class SemaphoreGrade(val label: String) {
    CATASTROFE("Catástrofe"),
    OTIMA("Ótima"),
    BOA("Boa"),
    MEDIA("Média"),
    RUIM("Ruim")
}

enum class NeighborhoodRisk(val label: String) {
    BOM("Bom"),
    MEDIO("Médio"),
    RUIM("Ruim"),
    DESCONHECIDO("Não mapeado")
}

enum class RideRecordState {
    REGISTRADA,
    TOCADA
}

enum class OverlayRegistrationMode(val label: String) {
    AUTO_REGISTER("Auto-registrar"),
    TAP_TO_REGISTER("Por toque")
}

enum class ProfitDisplayMode(val label: String) {
    PERCENTAGE("Percentual"),
    NET_VALUE("Valor líquido")
}

enum class SemaphoreOverlayStyle(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String
) {
    PILULA_COMPACTA(
        displayName = "1. Compacto Animado",
        shortLabel = "Compacto",
        subtitle = "Minimalista e rápido: anel brilhante, valor e lucro"
    ),
    CARD_ROTA_EXPANSIVO(
        displayName = "2. Completo Animado",
        shortLabel = "Completo",
        subtitle = "Score /100, retorno, métricas e origem → destino"
    ),
    PAINEL_VELOCIMETRO(
        displayName = "3. Premium Animado",
        shortLabel = "Premium",
        subtitle = "Destaque dourado com anel de rentabilidade 0–100"
    ),
    CLASSICO_VERTICAL(
        displayName = "4. Vertical Compacto",
        shortLabel = "Vertical",
        subtitle = "Economiza largura na tela com métricas e destino"
    ),
    BOLHA_FLUTUANTE_MINIMAL(
        displayName = "5. Inteligente Animado",
        shortLabel = "Inteligente",
        subtitle = "Com alertas de demanda/risco e decisão rápida"
    ),
    FAROL_HORIZ_NEON(
        displayName = "6. Minimalista Barra",
        shortLabel = "Minimalista",
        subtitle = "Linha única limpa sem poluição visual"
    )
}

enum class EvaluationCriterion(val label: String) {
    AUTOMATIC("Automático"),
    PER_KM("Por R$/km"),
    PER_HOUR("Por R$/hora"),
    NET_PROFIT("Lucro líquido"),
    /** Nota só pelo R$/km, comparado ao mínimo do robô (como o "CI" do RodaPro). */
    MINIMUM_PER_KM("Mínimo por km"),
    /** Lucro desejado transformado em referência de R$/km e R$/h. */
    PROFIT_REFERENCE("Lucro por referência")
}

data class RideEvaluationConfig(
    val overlayDurationSeconds: Int = 25,
    val overlayStyle: SemaphoreOverlayStyle = SemaphoreOverlayStyle.CLASSICO_VERTICAL,
    val overlayOpacityPercent: Int = 94,
    val overlayPositionXPercent: Int = 50,
    val overlayPositionYPercent: Int = 14,
    val overlayScalePercent: Int = 100,
    val overlayBottomSlots: List<OverlaySlot> = emptyList(),
    val overlayShowPlatformLogo: Boolean = true,
    /** Métricas exibidas no card, iguais aos interruptores do RodaPro. */
    val overlayShowPerKm: Boolean = true,
    val overlayShowPerHour: Boolean = true,
    val overlayShowProfit: Boolean = true,
    val overlayShowPerMinute: Boolean = false,
    /** Vibra uma vez quando uma oferta nova aparece. */
    val overlayVibrate: Boolean = true,
    /**
     * Faixas da referência curta/longa. Zero nas referências significa
     * "calcular pela média das últimas 30 corridas".
     */
    val shortMaxKm: Double = 5.0,
    val longMinKm: Double = 15.0,
    val shortReferencePerKm: Double = 0.0,
    val shortReferencePerHour: Double = 0.0,
    val longReferencePerKm: Double = 0.0,
    val longReferencePerHour: Double = 0.0,
    val registrationMode: OverlayRegistrationMode = OverlayRegistrationMode.AUTO_REGISTER,
    val profitDisplayMode: ProfitDisplayMode = ProfitDisplayMode.NET_VALUE,
    val evaluationCriterion: EvaluationCriterion = EvaluationCriterion.AUTOMATIC,
    val includeFuelCost: Boolean = true,
    val includeMaintenanceCost: Boolean = true,
    val includeFixedCost: Boolean = false,
    val targetPerKmBrl: Double = 1.80,
    val goodPerKmBrl: Double = 2.20,
    val greatPerKmBrl: Double = 2.80,
    val badPerKmBrl: Double = 1.30,
    val targetPerHourBrl: Double = 45.0,
    val goodPerHourBrl: Double = 65.0,
    val badPerHourBrl: Double = 30.0,
    val dailyGoalBrl: Double = 200.0,
    val monthlyGoalBrl: Double = 5200.0,
    val plannedWorkDaysPerMonth: Int = 26,
    val enableGoalCarryover: Boolean = true,
    val useGpsJourneyTracking: Boolean = true,
    val autoAcceptEnabled: Boolean = false,
    /** Quando ligado, o card/notificação só aparece para ofertas BOA/ÓTIMA. */
    val onlyGoodOffers: Boolean = false,
    /** Silencia a notificação de oferta dentro do horário configurado. */
    val notificationQuietEnabled: Boolean = true,
    val notificationQuietStartHour: Int = 22,
    val notificationQuietEndHour: Int = 7,
    /** Margem de lucro desejada no modo Lucro (%). */
    val targetProfitMarginPercent: Double = 30.0,
    val robotMinPerKmBrl: Double = 2.00,
    val robotMinPerHourBrl: Double = 50.0,
    val robotMinFareBrl: Double = 10.0,
    val robotMaxPickupKm: Double = 3.0,
    val robotMinPassengerRating: Double = 4.50,
    val robotBlockBadNeighborhood: Boolean = true,
    val robotBlockUnknownNeighborhood: Boolean = true,
    val robotRequireCompleteOfferData: Boolean = true,
    val floatingBotBubbleEnabled: Boolean = false,
    val adminScreenCaptureAuthorized: Boolean = true,
    val referenceFuelPriceBrl: Double = 5.80,
    val targetKmEfficiencyPercent: Double = 80.0,
    val badPassengerRating: Double = 4.30,
    val goodPassengerRating: Double = 4.80,
    val monitoredPlatforms: Set<String> = emptySet(),
    val platformModeOverrides: Map<String, PlatformBotMode> = emptyMap()
) {
    /** Verifica se uma plataforma está habilitada no monitoramento do semáforo/robô. */
    fun isPlatformMonitored(platformId: String): Boolean {
        if (monitoredPlatforms.isEmpty()) return true
        return monitoredPlatforms.contains(platformId.trim().lowercase())
    }
}

/** Slots exibidos na linha inferior do cartão do semáforo. */
enum class OverlaySlot(val label: String) {
    FARE("Valor"),
    PROFIT("Lucro"),
    PER_KM("R$/km"),
    PER_HOUR("R$/h"),
    PICKUP_KM("Embarque"),
    TRIP_KM("Viagem"),
    DESTINATION("Destino")
}

data class ParsedRideOffer(
    val platform: RidePlatform,
    val fareBrl: Double,
    val pickupDistanceKm: Double,
    val tripDistanceKm: Double,
    val durationMinutes: Int,
    val originText: String,
    val destinationText: String,
    val rawText: String = "",
    val etaEstimated: Boolean = false,
    val rawNodes: List<String> = emptyList(),
    /** R$/km que a propria plataforma imprimiu no card (para conferir a leitura). */
    val displayedRatePerKm: Double? = null,
    /** Nota do passageiro lida no card da oferta (quando disponível). */
    val passengerRating: Double? = null
)

data class MatchedNeighborhood(
    val name: String,
    val risk: NeighborhoodRisk
)

data class RideEvaluationResult(
    val earningsPerKm: Double,
    val earningsPerHour: Double,
    val earningsPerMinute: Double,
    val totalDistanceKm: Double,
    val estimatedCostBrl: Double,
    val costPerKmBrl: Double = 0.0,
    val estimatedNetProfitBrl: Double,
    val profitMarginPercent: Double,
    val semaphoreGrade: SemaphoreGrade,
    val originNeighborhood: MatchedNeighborhood,
    val destinationNeighborhood: MatchedNeighborhood,
    val autoAcceptApproved: Boolean,
    val autoAcceptReason: String,
    val rentabilityScore: Int = 70,
    val returnPotentialLabel: String = "Médio",
    val smartAlertMessage: String? = null
)

object TextNormalizer {
    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

class RideEvaluationEngine {

    private val STREET_PREFIXES = listOf(
        "r.", "rua ", "av.", "av ", "avenida", "trav.", "travessa", "tv.",
        "br-", "ro-", "estrada", "alameda", "rod.", "rodovia"
    )
    private val PLACE_WORDS = listOf(
        "auto posto", "posto ", "supermercado", "shopping", "mercado", "farmacia",
        "farmácia", "padaria", "restaurante", "hotel", "hospital", "ubs",
        "atacadao", "atacadão", "caixa economica", "caixa econômica", "banco ",
        "loterica", "lotérica", "escola", "universidade", "unir", "fundacao",
        "fundação", "igreja", "colegio", "colégio", "academia", "oficina",
        "loja ", "casa da sogra"
    )
    private val CITY_NAMES = listOf("ji-parana", "ji-paraná", "rondonia", "rondônia", "brasil", "ro")

    /**
     * Extrai APENAS o bairro do endereco do card.
     * 1. junta quebras de linha e remove distancia/tempo;
     * 2. remove CEP e "Brasil";
     * 3. quebra por " - " (hifen com espaco) e olha de tras para frente;
     * 4. de cada pedaco usa so o texto antes da primeira virgula;
     * 5. valida contra ruas, numeros, estabelecimentos, cidade/estado.
     */
    fun extractBairro(address: String): String {
        var text = address.replace("\n", " ").replace("\r", " ").trim()
        if (text.isBlank()) return ""
        text = text
            .replace(Regex("""^\d+\s*min(?:utos?)?\s*\(\s*[\d.,]+\s*(?:km|m)\s*\)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^\(\s*[\d.,]+\s*(?:km|m)\s*\)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^[\d.,]+\s*(?:km|m)\s*\(\s*\d+\s*min\s*\)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^[\d.,]+\s*(?:km|m)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex(""",?\s*\d{5}-?\d{3}"""), "")
            .replace(Regex(""",?\s*Brasil\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .trimEnd(',', ' ')

        val chunks = text.split(" - ").map { it.trim() }.filter { it.isNotEmpty() }
        for (chunk in chunks.reversed()) {
            val candidate = chunk.substringBefore(",").trim().trim(',', ' ')
            if (isBairroCandidate(candidate)) return candidate
        }
        return ""
    }

    private fun isBairroCandidate(candidate: String): Boolean {
        val c = candidate.trim()
        if (c.length < 2 || c.length > 40) return false
        if (c.any { it.isDigit() }) return false
        if (Regex("""\d{5}-?\d{3}""").containsMatchIn(c)) return false
        val lower = c.lowercase()
        if (STREET_PREFIXES.any { lower.startsWith(it) }) return false
        if (PLACE_WORDS.any { lower.startsWith(it) }) return false
        if (CITY_NAMES.any { lower == it }) return false
        if (lower.startsWith("ji-paran")) return false
        return true
    }

    fun matchNeighborhood(
        addressText: String,
        rules: List<NeighborhoodRuleEntity>
    ): MatchedNeighborhood {
        val bairro = extractBairro(addressText)
        if (bairro.isBlank()) {
            val normalizedAddress = TextNormalizer.normalize(addressText)
            val byAddress = rules.firstOrNull {
                it.normalizedName.isNotBlank() &&
                    Regex("(^|\\\\s)" + Regex.escape(it.normalizedName) + "(\\\\s|$)")
                        .containsMatchIn(normalizedAddress)
            }
            return if (byAddress != null) {
                val risk = runCatching { NeighborhoodRisk.valueOf(byAddress.riskLevel) }
                    .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
                MatchedNeighborhood(name = byAddress.name, risk = risk)
            } else {
                MatchedNeighborhood(name = "", risk = NeighborhoodRisk.DESCONHECIDO)
            }
        }
        val normalized = TextNormalizer.normalize(bairro)
        val matched = rules
            .sortedByDescending { it.normalizedName.length }
            .firstOrNull { it.normalizedName == normalized }
            ?: rules.firstOrNull {
                it.normalizedName.isNotBlank() &&
                    (normalized.contains(it.normalizedName) || it.normalizedName.contains(normalized))
            }
        return if (matched != null) {
            val risk = runCatching { NeighborhoodRisk.valueOf(matched.riskLevel) }
                .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
            MatchedNeighborhood(name = if (bairro.isNotBlank()) bairro else matched.name, risk = risk)
        } else {
            MatchedNeighborhood(name = bairro, risk = NeighborhoodRisk.DESCONHECIDO)
        }
    }

    fun evaluateOffer(
        offer: ParsedRideOffer,
        config: RideEvaluationConfig,
        fuelCostPerKmBrl: Double,
        maintenanceCostPerKmBrl: Double,
        dailyFixedCostPerRideBrl: Double,
        neighborhoodRules: List<NeighborhoodRuleEntity>,
        referencePerKm: Double? = null,
        referencePerHour: Double? = null
    ): RideEvaluationResult {
        val hasDistance = (offer.tripDistanceKm + offer.pickupDistanceKm) > 0.0
        val totalKm = (offer.tripDistanceKm + offer.pickupDistanceKm).coerceAtLeast(0.0)
        // O parser já soma os minutos do embarque e da viagem em
        // offer.durationMinutes. Somar o embarque de novo aqui inflava o
        // denominador e derrubava o R$/h de ofertas boas.
        val totalMinutes = offer.durationMinutes.coerceAtLeast(0)

        val perKm = if (hasDistance && totalKm > 0.0) offer.fareBrl / totalKm else 0.0
        val perHour = if (totalMinutes > 0) offer.fareBrl / (totalMinutes / 60.0) else 0.0
        val perMinute = if (totalMinutes > 0) offer.fareBrl / totalMinutes else 0.0

        // Conferencia independente: o card imprime o R$/km. Se a conta do app
        // nao bater com o que a plataforma mostrou, a leitura esta errada
        // (pernas trocadas/perdidas) e o robo nao pode aceitar.
        val displayedRate = offer.displayedRatePerKm
        // A plataforma costuma imprimir o R$/km APENAS da viagem (sem o
        // deslocamento ate o embarque). Comparar so com o total recusava
        // ofertas boas quando o embarque era relevante. Aceita se bater com
        // o total OU com a viagem.
        val dataConsistent = if (displayedRate != null && displayedRate > 0.0 && totalKm > 0.0) {
            val totalDelta = kotlin.math.abs(perKm - displayedRate) / displayedRate
            val tripOnlyRate = if (offer.tripDistanceKm > 0.0) {
                offer.fareBrl / offer.tripDistanceKm
            } else {
                0.0
            }
            val tripDelta = if (tripOnlyRate > 0.0) {
                kotlin.math.abs(tripOnlyRate - displayedRate) / displayedRate
            } else {
                Double.MAX_VALUE
            }
            totalDelta <= 0.12 || tripDelta <= 0.12
        } else {
            true
        }

        var cost = 0.0
        if (config.includeFuelCost) {
            cost += totalKm * fuelCostPerKmBrl.coerceAtLeast(0.0)
        }
        if (config.includeMaintenanceCost) {
            cost += totalKm * maintenanceCostPerKmBrl.coerceAtLeast(0.0)
        }
        if (config.includeFixedCost) {
            cost += dailyFixedCostPerRideBrl.coerceAtLeast(0.0)
        }

        val netProfit = offer.fareBrl - cost
        val marginPct = if (offer.fareBrl > 0.0) (netProfit / offer.fareBrl) * 100.0 else 0.0

        val originMatch = matchNeighborhood(offer.originText, neighborhoodRules)
        val destinationMatch = matchNeighborhood(offer.destinationText, neighborhoodRules)

        val profitReference = profitReferenceFor(
            config = config,
            costBrl = cost,
            totalKm = totalKm,
            totalMinutes = totalMinutes
        )
        val hasReference = referencePerKm != null && referencePerHour != null &&
            referencePerKm > 0.0 && referencePerHour > 0.0
        val baseGrade = when {
            config.evaluationCriterion == EvaluationCriterion.AUTOMATIC && hasReference ->
                gradeAutomatic(
                    perKm = perKm,
                    perHour = perHour,
                    referencePerKm = referencePerKm!!,
                    referencePerHour = referencePerHour!!,
                    platform = offer.platform
                )
            config.evaluationCriterion == EvaluationCriterion.PROFIT_REFERENCE &&
                profitReference != null ->
                gradeByReference(
                    perKm,
                    perHour,
                    profitReference.first,
                    profitReference.second
                )
            hasReference ->
                gradeByReference(perKm, perHour, referencePerKm!!, referencePerHour!!)
            else -> gradeFor(
                perKm = perKm,
                perHour = perHour,
                totalMinutes = totalMinutes,
                marginPct = marginPct,
                netProfit = netProfit,
                config = config
            )
        }

        // A nota principal segue o critério escolhido (automático, manual,
        // curta/longa, lucro...). Bairro de risco e embarque longo continuam
        // valendo como alerta e como gate do robô, mas não rebaixam a nota:
        // era isso que fazia a mesma oferta aparecer como "Média" aqui e
        // "Boa/Ótima" no RodaPro.
        val finalGrade = baseGrade

        val (approved, reason) = evaluateAutoAccept(
            offer = offer,
            perKm = perKm,
            perHour = perHour,
            destinationRisk = destinationMatch.risk,
            destinationName = destinationMatch.name,
            dataConsistent = dataConsistent,
            config = config
        )

        val score = computeRentabilityScore(
            perKm = perKm,
            perHour = perHour,
            marginPct = marginPct,
            destinationRisk = destinationMatch.risk,
            pickupDistanceKm = offer.pickupDistanceKm,
            config = config
        )
        val returnLabel = computeReturnPotential(
            destinationRisk = destinationMatch.risk,
            score = score
        )
        val alertMessage = buildSmartAlertMessage(
            offer = offer,
            perKm = perKm,
            destinationMatch = destinationMatch,
            grade = finalGrade,
            config = config
        )

        return RideEvaluationResult(
            earningsPerKm = perKm,
            earningsPerHour = perHour,
            earningsPerMinute = perMinute,
            totalDistanceKm = totalKm,
            estimatedCostBrl = cost,
            costPerKmBrl = if (totalKm > 0.0) cost / totalKm else 0.0,
            estimatedNetProfitBrl = netProfit,
            profitMarginPercent = marginPct,
            semaphoreGrade = finalGrade,
            originNeighborhood = originMatch,
            destinationNeighborhood = destinationMatch,
            autoAcceptApproved = approved,
            autoAcceptReason = reason,
            rentabilityScore = score,
            returnPotentialLabel = returnLabel,
            smartAlertMessage = alertMessage
        )
    }

    private fun computeRentabilityScore(
        perKm: Double,
        perHour: Double,
        marginPct: Double,
        destinationRisk: NeighborhoodRisk,
        pickupDistanceKm: Double,
        config: RideEvaluationConfig
    ): Int {
        val kmRatio = (perKm / config.greatPerKmBrl.coerceAtLeast(1.0)).coerceIn(0.0, 1.15)
        val hrRatio = (perHour / (config.targetPerHourBrl * 1.45).coerceAtLeast(10.0)).coerceIn(0.0, 1.15)
        val marginRatio = (marginPct / 80.0).coerceIn(0.0, 1.0)
        val raw = (kmRatio * 42.0) + (hrRatio * 34.0) + (marginRatio * 24.0)
        val neighborhoodAdjustment = when (destinationRisk) {
            NeighborhoodRisk.BOM -> 6.0
            NeighborhoodRisk.MEDIO -> -8.0
            NeighborhoodRisk.RUIM -> -28.0
            NeighborhoodRisk.DESCONHECIDO -> 0.0
        }
        // Deslocamento longo ate o embarque corrói o lucro: pune a nota.
        val pickupCap = config.robotMaxPickupKm
        val pickupPenalty = if (pickupCap > 0.0 && pickupDistanceKm > pickupCap) {
            (((pickupDistanceKm - pickupCap) / pickupCap) * 14.0).coerceIn(0.0, 32.0)
        } else {
            0.0
        }
        return (raw + neighborhoodAdjustment - pickupPenalty).toInt().coerceIn(8, 99)
    }

    private fun computeReturnPotential(
        destinationRisk: NeighborhoodRisk,
        score: Int
    ): String = when {
        destinationRisk == NeighborhoodRisk.RUIM -> "Baixo"
        destinationRisk == NeighborhoodRisk.BOM && score >= 68 -> "Alto"
        destinationRisk == NeighborhoodRisk.DESCONHECIDO && score >= 82 -> "Alto"
        score >= 52 -> "Médio"
        else -> "Baixo"
    }

    private fun buildSmartAlertMessage(
        offer: ParsedRideOffer,
        perKm: Double,
        destinationMatch: MatchedNeighborhood,
        grade: SemaphoreGrade,
        config: RideEvaluationConfig
    ): String? = when {
        destinationMatch.risk == NeighborhoodRisk.RUIM ->
            "Área de risco (${destinationMatch.name.ifBlank { "destino" }})"
        offer.pickupDistanceKm > config.robotMaxPickupKm ->
            "Deslocamento longo até embarque (${"%.1f".format(offer.pickupDistanceKm).replace('.', ',')} km)"
        destinationMatch.risk == NeighborhoodRisk.MEDIO ->
            "Destino com demanda moderada"
        perKm < config.badPerKmBrl * 0.6 ->
            "Catástrofe: a corrida paga para trabalhar"
        perKm < config.badPerKmBrl ->
            "R$/km abaixo do ideal da operação"
        grade == SemaphoreGrade.OTIMA && destinationMatch.risk == NeighborhoodRisk.BOM ->
            "Zona favorável • Retorno alto"
        else -> null
    }

    /** Severidade real, independente da ordem de declaração do enum. */
    fun severity(grade: SemaphoreGrade): Int = when (grade) {
        SemaphoreGrade.OTIMA -> 0
        SemaphoreGrade.BOA -> 1
        SemaphoreGrade.MEDIA -> 2
        SemaphoreGrade.RUIM -> 3
        SemaphoreGrade.CATASTROFE -> 4
    }

    fun worseGrade(a: SemaphoreGrade, b: SemaphoreGrade): SemaphoreGrade =
        if (severity(a) >= severity(b)) a else b

    /**
     * Nota do semáforo para uma oferta já lida. Usada tanto no aceite quanto
     * na lista de Corridas, para o histórico não ficar com cores diferentes
     * das que o motorista vê no card.
     */
    fun gradeFor(
        perKm: Double,
        perHour: Double,
        totalMinutes: Int,
        marginPct: Double,
        netProfit: Double,
        config: RideEvaluationConfig
    ): SemaphoreGrade {
        val kmGrade = gradeByPerKm(perKm, config)
        val hrGrade = if (totalMinutes > 0) gradeByPerHour(perHour, config) else kmGrade
        return when (config.evaluationCriterion) {
            EvaluationCriterion.PER_KM -> kmGrade
            EvaluationCriterion.PER_HOUR -> hrGrade
            EvaluationCriterion.NET_PROFIT,
            EvaluationCriterion.PROFIT_REFERENCE -> gradeByMargin(marginPct, netProfit, config)
            EvaluationCriterion.AUTOMATIC -> worseGrade(kmGrade, hrGrade)
            EvaluationCriterion.MINIMUM_PER_KM ->
                if (config.robotMinPerKmBrl > 0.0) {
                    gradeByRatio(perKm / config.robotMinPerKmBrl)
                } else {
                    kmGrade
                }
        }
    }

    /**
     * Nota por referência de mercado, igual ao RodaPro: 100% da referência já
     * é boa, 85% ainda é média e abaixo disso é ruim. Vale o pior dos dois.
     */
    fun gradeByRatio(ratio: Double): SemaphoreGrade = when {
        ratio >= 1.25 -> SemaphoreGrade.OTIMA
        ratio >= 1.00 -> SemaphoreGrade.BOA
        ratio >= 0.85 -> SemaphoreGrade.MEDIA
        else -> SemaphoreGrade.RUIM
    }

    /**
     * Régua do modo automático do RodaPro: 90% da referência já é boa,
     * 70% ainda é média; abaixo disso é ruim.
     */
    fun gradeByAutomaticRatio(ratio: Double): SemaphoreGrade = when {
        ratio >= 1.25 -> SemaphoreGrade.OTIMA
        ratio >= 0.90 -> SemaphoreGrade.BOA
        ratio >= 0.70 -> SemaphoreGrade.MEDIA
        else -> SemaphoreGrade.RUIM
    }

    fun isUberOr99(platform: RidePlatform): Boolean =
        platform == RidePlatform.UBER || platform == RidePlatform.NINE_NINE

    /**
     * Uber/99 comparam só o R$/km com a média recente; os demais apps usam
     * a referência fixa de 2,00/km e 50,00/h e valem o pior critério.
     */
    fun gradeAutomatic(
        perKm: Double,
        perHour: Double,
        referencePerKm: Double,
        referencePerHour: Double,
        platform: RidePlatform
    ): SemaphoreGrade {
        val kmGrade = gradeByAutomaticRatio(perKm / referencePerKm)
        if (isUberOr99(platform) || referencePerHour <= 0.0) return kmGrade
        val hourGrade = gradeByAutomaticRatio(perHour / referencePerHour)
        return worseGrade(kmGrade, hourGrade)
    }

    /**
     * Modo Lucro do RodaPro: transforma o custo por km e a margem desejada
     * em referências de R$/km e R$/h.
     */
    fun profitReferenceFor(
        config: RideEvaluationConfig,
        costBrl: Double,
        totalKm: Double,
        totalMinutes: Int
    ): Pair<Double, Double>? {
        if (costBrl <= 0.0 || totalKm <= 0.0 || totalMinutes <= 0) return null
        val margin = (config.targetProfitMarginPercent / 100.0).coerceIn(0.01, 0.90)
        val costPerKm = costBrl / totalKm
        val speedKmh = totalKm / (totalMinutes / 60.0)
        val referenceKm = costPerKm / (1.0 - margin)
        val referenceHour = costPerKm * speedKmh / (1.0 - margin)
        if (referenceKm <= 0.0 || referenceHour <= 0.0) return null
        return referenceKm to referenceHour
    }

    fun gradeByReference(
        perKm: Double,
        perHour: Double,
        referencePerKm: Double,
        referencePerHour: Double
    ): SemaphoreGrade {
        val kmGrade = gradeByRatio(perKm / referencePerKm)
        val hourGrade = gradeByRatio(perHour / referencePerHour)
        return worseGrade(kmGrade, hourGrade)
    }

    private fun gradeByPerKm(perKm: Double, config: RideEvaluationConfig): SemaphoreGrade = when {
        perKm >= config.greatPerKmBrl -> SemaphoreGrade.OTIMA
        perKm >= config.goodPerKmBrl -> SemaphoreGrade.BOA
        perKm >= config.badPerKmBrl -> SemaphoreGrade.MEDIA
        perKm >= config.badPerKmBrl * 0.6 -> SemaphoreGrade.RUIM
        else -> SemaphoreGrade.CATASTROFE
    }

    private fun gradeByPerHour(perHour: Double, config: RideEvaluationConfig): SemaphoreGrade = when {
        perHour >= config.targetPerHourBrl * 1.45 -> SemaphoreGrade.OTIMA
        perHour >= config.targetPerHourBrl -> SemaphoreGrade.BOA
        perHour >= config.targetPerHourBrl * 0.72 -> SemaphoreGrade.MEDIA
        perHour >= config.targetPerHourBrl * 0.5 -> SemaphoreGrade.RUIM
        else -> SemaphoreGrade.CATASTROFE
    }

    private fun gradeByMargin(
        marginPct: Double,
        netProfit: Double,
        config: RideEvaluationConfig
    ): SemaphoreGrade {
        val target = config.targetProfitMarginPercent.coerceIn(5.0, 90.0)
        return when {
            netProfit <= 0.0 || marginPct < target * 0.5 -> SemaphoreGrade.CATASTROFE
            marginPct < target -> SemaphoreGrade.RUIM
            marginPct >= target * 2.0 -> SemaphoreGrade.OTIMA
            marginPct >= target * 1.5 -> SemaphoreGrade.BOA
            else -> SemaphoreGrade.MEDIA
        }
    }

    private fun evaluateAutoAccept(
        offer: ParsedRideOffer,
        perKm: Double,
        perHour: Double,
        destinationRisk: NeighborhoodRisk,
        destinationName: String,
        dataConsistent: Boolean,
        config: RideEvaluationConfig
    ): Pair<Boolean, String> {
        if (!config.autoAcceptEnabled) {
            return false to "Robô de aceite automático desativado."
        }
        if (!dataConsistent) {
            return false to "Recusada: leitura do card não confere com o R$/km mostrado na plataforma."
        }
        // Blindagem contra leitura incompleta do card (ex.: RápidoCar mostra o
        // deslocamento em outra linha e o leitor pode perder essa parte).
        val totalKm = offer.tripDistanceKm + offer.pickupDistanceKm
        if (totalKm < 1.0) {
            return false to "Recusada: distância lida incompleta (menos de 1 km). Semáforo exibido para decisão manual."
        }
        if (offer.pickupDistanceKm <= 0.0 && offer.tripDistanceKm < 2.0) {
            return false to "Recusada: não foi possível ler o deslocamento até o passageiro."
        }
        if (config.robotBlockBadNeighborhood && destinationRisk == NeighborhoodRisk.RUIM) {
            val label = destinationName.ifBlank { "destino" }
            return false to "Recusada pelo robô: bairro \"$label\" classificado como RUIM."
        }
        if (offer.fareBrl < config.robotMinFareBrl) {
            return false to "Recusada: valor abaixo do mínimo configurado."
        }
        if (offer.pickupDistanceKm <= 0.0) {
            return false to "Recusada: nao foi possivel ler o deslocamento ate o passageiro."
        }
        if (offer.pickupDistanceKm > config.robotMaxPickupKm) {
            return false to "Recusada: ${"%.1f".format(offer.pickupDistanceKm)} km de deslocamento (limite configurado ${"%.1f".format(config.robotMaxPickupKm)} km)."
        }
        // Regra de ouro: buscar o passageiro mais longe do que a propria
        // viagem nao compensa, MAS se o R$/km global for realmente bom a
        // corrida paga o deslocamento. Antes a regra era fixa e recusava
        // ofertas boas (ex.: embarque 2,0 km / viagem 2,0 km com R$ 12).
        // O limite de embarque configurado continua valendo acima.
        if (offer.pickupDistanceKm > 1.5 &&
            offer.pickupDistanceKm >= offer.tripDistanceKm &&
            perKm < config.goodPerKmBrl
        ) {
            return false to "Recusada: deslocamento (${"%.1f".format(offer.pickupDistanceKm)} km) maior que a viagem (${"%.1f".format(offer.tripDistanceKm)} km) sem R$/km que compense."
        }
        // O card da plataforma costuma mostrar o R$/km APENAS da viagem. O
        // embarque ja tem limite proprio, entao o minimo de R$/km usa o
        // melhor dos dois calculos para nao recusar oferta boa.
        val tripOnlyPerKm = if (offer.tripDistanceKm > 0.0) {
            offer.fareBrl / offer.tripDistanceKm
        } else {
            0.0
        }
        val effectivePerKm = maxOf(perKm, tripOnlyPerKm)
        if ((offer.tripDistanceKm + offer.pickupDistanceKm) > 0.0 && effectivePerKm < config.robotMinPerKmBrl) {
            return false to "Recusada: R$/km (${"%.2f".format(effectivePerKm)}) abaixo do minimo."
        }
        if (perHour > 0.0 && perHour < config.robotMinPerHourBrl) {
            return false to "Recusada: R$/h (${"%.0f".format(perHour)}) abaixo do mínimo."
        }
        return true to "Aprovada pelo robô: atende metas de R$/km, R$/h e segurança do bairro."
    }
}
