package com.example.domain.rides

import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

enum class SemaphoreGrade(val label: String) {
    /** Mantido com o nome antigo para ler registros já salvos. */
    CATASTROFE("Péssima"),
    RUIM("Ruim"),
    MEDIA("Média"),
    BOA("Boa"),
    /** "Ótima" antiga agora aparece como Excelente. */
    OTIMA("Excelente"),
    EXTRAORDINARIA("Extraordinária")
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

/** BOA ou melhor; usado pelo filtro "só corridas boas" do robô. */
fun isGoodOfferGrade(grade: SemaphoreGrade): Boolean =
    when (grade) {
        SemaphoreGrade.EXTRAORDINARIA,
        SemaphoreGrade.OTIMA,
        SemaphoreGrade.BOA -> true
        SemaphoreGrade.MEDIA,
        SemaphoreGrade.RUIM,
        SemaphoreGrade.CATASTROFE -> false
    }

enum class EvaluationDataQuality {
    COMPLETA,
    ESTIMADA,
    INCOMPLETA
}

/** Pontuação 0-100 por critério. A soma sempre fecha em 100. */
data class RideScoreBreakdown(
    val perKm: Int = 0,
    val perHour: Int = 0,
    val netProfit: Int = 0,
    val pickup: Int = 0,
    val totalTime: Int = 0,
    val margin: Int = 0
) {
    fun total(): Int = (perKm + perHour + netProfit + pickup + totalTime + margin).coerceIn(0, 100)
}

data class RideClassification(
    val grade: SemaphoreGrade,
    val score: Int,
    val breakdown: RideScoreBreakdown,
    val reason: String,
    val dataQuality: EvaluationDataQuality
)

/** Regra de aceite específica de uma plataforma; não altera a classificação. */
data class RobotPlatformFilter(
    val enabled: Boolean = false,
    val maxPickupKm: Double = 2.0,
    val maxPickupMinutes: Int = 8,
    val minPerKmBrl: Double = 2.50,
    val minProfitBrl: Double = 8.0,
    val minGrade: SemaphoreGrade = SemaphoreGrade.BOA
)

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
    val includeFixedCost: Boolean = true,
    /** Faixas editáveis do valor bruto por km total (embarque + viagem). */
    val targetPerKmBrl: Double = 2.20,
    val goodPerKmBrl: Double = 2.50,
    val greatPerKmBrl: Double = 3.00,
    val extraordinaryPerKmBrl: Double = 3.50,
    val badPerKmBrl: Double = 1.30,
    val targetPerHourBrl: Double = 40.0,
    val goodPerHourBrl: Double = 65.0,
    val badPerHourBrl: Double = 30.0,
    /** Tempo máximo aceitável para chegar ao embarque. */
    val maxPickupMinutes: Int = 10,
    /**
     * Velocidade média usada para estimar o tempo total pela distância (km/h).
     * Vale para todas as plataformas; 0 desliga e volta a usar o tempo do card.
     */
    val estimatedTimeSpeedKmh: Double = 30.0,
    /** Lucro líquido mínimo esperado por corrida. */
    val minProfitPerRideBrl: Double = 5.0,
    /** Horas trabalhadas por dia, usadas para ratear o custo fixo. */
    val hoursWorkedPerDay: Int = 8,
    /** Outros custos variáveis por km (além de combustível, manutenção e pneus). */
    val otherVariableCostPerKmBrl: Double = 0.0,
    /**
     * Taxa já retida pela plataforma. Deixe 0 quando o valor lido no card já é
     * o repasse do motorista; assim nenhuma taxa é descontada duas vezes.
     */
    val platformFeePercent: Double = 0.0,
    /** Trava de segurança: corrida com prejuízo nunca pode ser BOA/ÓTIMA. */
    val requirePositiveProfit: Boolean = true,
    /** Trava de segurança: embarque acima do limite rebaixa a classificação. */
    val enforcePickupLimits: Boolean = true,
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
    val robotMinPerKmBrl: Double = 2.20,
    val robotMinPerHourBrl: Double = 40.0,
    val robotMinFareBrl: Double = 10.0,
    val robotMaxPickupKm: Double = 3.0,
    /**
     * Filtros próprios do aceite do robô. Quando ligados, podem ser mais
     * rígidos que a central de avaliação sem mudar a classificação da oferta.
     */
    val robotUseCustomFilters: Boolean = false,
    val robotAcceptMaxPickupKm: Double = 2.0,
    val robotAcceptMaxPickupMinutes: Int = 8,
    val robotAcceptMinPerKmBrl: Double = 2.50,
    val robotAcceptMinPerHourBrl: Double = 45.0,
    val robotAcceptMinProfitBrl: Double = 8.0,
    val robotMinAcceptGrade: SemaphoreGrade = SemaphoreGrade.BOA,
    val robotMinPassengerRating: Double = 4.50,
    val robotBlockBadNeighborhood: Boolean = true,
    val robotBlockUnknownNeighborhood: Boolean = false,
    val robotRequireCompleteOfferData: Boolean = true,
    val floatingBotBubbleEnabled: Boolean = false,
    val adminScreenCaptureAuthorized: Boolean = true,
    val referenceFuelPriceBrl: Double = 5.80,
    val targetKmEfficiencyPercent: Double = 80.0,
    val badPassengerRating: Double = 4.30,
    val goodPassengerRating: Double = 4.80,
    val monitoredPlatforms: Set<String> = emptySet(),
    val platformModeOverrides: Map<String, PlatformBotMode> = emptyMap(),
    val platformRobotFilters: Map<String, RobotPlatformFilter> = emptyMap()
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
    val passengerRating: Double? = null,
    /** Tempo só do deslocamento até o embarque, quando o card informa. */
    val pickupDurationMinutes: Int = 0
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
    val smartAlertMessage: String? = null,
    /** Valor bruto por km total (embarque + viagem). */
    val grossPerKmBrl: Double = earningsPerKm,
    val netPerKmBrl: Double = 0.0,
    /** Lucro líquido estimado dividido pelo tempo total. */
    val netPerHourBrl: Double = 0.0,
    val pickupMinutes: Int = 0,
    val tripMinutes: Int = 0,
    val totalMinutes: Int = 0,
    /** true quando o tempo total foi estimado pela distância (regra única). */
    val timeEstimated: Boolean = false,
    val fuelCostBrl: Double = 0.0,
    val variableCostBrl: Double = 0.0,
    val fixedCostBrl: Double = 0.0,
    val platformFeeBrl: Double = 0.0,
    val dataQuality: EvaluationDataQuality = EvaluationDataQuality.COMPLETA,
    val scoreBreakdown: RideScoreBreakdown = RideScoreBreakdown(),
    val classificationReason: String = ""
)

object TextNormalizer {
    // Regexes compiladas uma vez: normalizar era o trecho mais quente do
    // leitor (chamado uma vez por linha em cada gate). Compilar três regexes
    // por chamada custava dezenas de ms por varredura na main thread.
    private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_ALPHANUMERIC = Regex("[^a-z0-9\\s]")
    private val EXTRA_SPACES = Regex("\\s+")

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed
            .replace(COMBINING_MARKS, "")
            .lowercase(Locale.ROOT)
            .replace(NON_ALPHANUMERIC, " ")
            .replace(EXTRA_SPACES, " ")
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
        referencePerHour: Double? = null,
        fixedCostPerHourBrl: Double = 0.0
    ): RideEvaluationResult {
        val totalKm = (offer.tripDistanceKm + offer.pickupDistanceKm).coerceAtLeast(0.0)
        val hasDistance = totalKm > 0.0

        // Regra única de tempo para TODAS as plataformas: como os cards informam
        // o tempo de formas diferentes (às vezes só a viagem, às vezes com
        // trânsito), o cálculo usa a distância a uma velocidade média fixa.
        // Assim o R$/h fica comparável entre os apps e não depende da API do
        // Google. Quando não há distância, cai no tempo do card.
        val speedKmh = config.estimatedTimeSpeedKmh.coerceIn(0.0, 80.0)
        val useDistanceTime = hasDistance && speedKmh > 0.0

        val estimatedPickupMinutes = estimateMinutes(offer.pickupDistanceKm, speedKmh)
        val pickupMinutes = if (useDistanceTime) {
            estimatedPickupMinutes
        } else {
            offer.pickupDurationMinutes.takeIf { it > 0 } ?: estimatedPickupMinutes
        }
        var timeEstimated = useDistanceTime || offer.etaEstimated || offer.pickupDurationMinutes <= 0
        var totalMinutes = if (useDistanceTime) {
            estimateMinutes(totalKm, speedKmh)
        } else {
            offer.durationMinutes.coerceAtLeast(0)
        }
        if (totalMinutes <= 0 && hasDistance) {
            totalMinutes = estimateMinutes(totalKm, speedKmh)
            timeEstimated = true
        }
        var tripMinutes = (totalMinutes - pickupMinutes).coerceAtLeast(0)
        if (tripMinutes <= 0 && offer.tripDistanceKm > 0.0) {
            tripMinutes = estimateMinutes(offer.tripDistanceKm, speedKmh)
            if (totalMinutes <= 0) totalMinutes = pickupMinutes + tripMinutes
            timeEstimated = true
        }
        if (totalMinutes <= 0) totalMinutes = pickupMinutes + tripMinutes
        val hasTime = totalMinutes > 0

        val dataQuality = when {
            !hasDistance || !hasTime ||
                offer.pickupDistanceKm <= 0.0 ||
                // Plataformas como o inDrive escondem a distância da viagem
                // no mapa. Sem ela a nota nasce INCOMPLETA: nunca calculamos
                // R$/km só sobre a distância de busca como se fosse viagem.
                offer.tripDistanceKm <= 0.0 ->
                EvaluationDataQuality.INCOMPLETA
            timeEstimated -> EvaluationDataQuality.ESTIMADA
            else -> EvaluationDataQuality.COMPLETA
        }

        val grossPerKm = if (hasDistance) offer.fareBrl / totalKm else 0.0
        val grossPerHour = if (hasTime) offer.fareBrl / (totalMinutes / 60.0) else 0.0
        val perMinute = if (totalMinutes > 0) offer.fareBrl / totalMinutes else 0.0

        // Conferência independente: o card imprime o R$/km. Se a conta do app
        // não bater com o total OU com a perna da viagem, a leitura está errada
        // e o robô não pode aceitar.
        val displayedRate = offer.displayedRatePerKm
        val dataConsistent = if (displayedRate != null && displayedRate > 0.0 && totalKm > 0.0) {
            val totalDelta = kotlin.math.abs(grossPerKm - displayedRate) / displayedRate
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

        val platformFee = offer.fareBrl *
            (config.platformFeePercent.coerceIn(0.0, 30.0) / 100.0)
        val netFare = (offer.fareBrl - platformFee).coerceAtLeast(0.0)
        val fuelCost = if (config.includeFuelCost) {
            totalKm * fuelCostPerKmBrl.coerceAtLeast(0.0)
        } else {
            0.0
        }
        val variableCost = if (config.includeMaintenanceCost) {
            totalKm * (
                maintenanceCostPerKmBrl.coerceAtLeast(0.0) +
                    config.otherVariableCostPerKmBrl.coerceAtLeast(0.0)
                )
        } else {
            0.0
        }
        val fixedCost = if (config.includeFixedCost) {
            val perHour = if (fixedCostPerHourBrl > 0.0) {
                fixedCostPerHourBrl
            } else {
                dailyFixedCostPerRideBrl
            }
            perHour.coerceAtLeast(0.0) * (totalMinutes / 60.0)
        } else {
            0.0
        }
        val cost = fuelCost + variableCost + fixedCost
        val netProfit = netFare - cost
        val marginPct = if (offer.fareBrl > 0.0) (netProfit / offer.fareBrl) * 100.0 else 0.0
        val netPerKm = if (hasDistance) netProfit / totalKm else 0.0
        val netPerHour = if (hasTime) netProfit / (totalMinutes / 60.0) else 0.0
        val costPerKm = if (hasDistance) cost / totalKm else 0.0

        val originMatch = matchNeighborhood(offer.originText, neighborhoodRules)
        val destinationMatch = matchNeighborhood(offer.destinationText, neighborhoodRules)

        val classification = classifyRide(
            grossFareBrl = offer.fareBrl,
            totalKm = totalKm,
            totalMinutes = totalMinutes,
            pickupKm = offer.pickupDistanceKm,
            pickupMinutes = pickupMinutes,
            netProfitBrl = netProfit,
            costPerKmBrl = costPerKm,
            config = config,
            destinationRisk = destinationMatch.risk,
            dataQuality = dataQuality
        )

        val (approved, reason) = evaluateAutoAccept(
            offer = offer,
            grossPerKm = grossPerKm,
            netPerHour = netPerHour,
            netProfit = netProfit,
            pickupMinutes = pickupMinutes,
            grade = classification.grade,
            destinationRisk = destinationMatch.risk,
            destinationName = destinationMatch.name,
            dataConsistent = dataConsistent,
            dataQuality = dataQuality,
            config = config
        )

        val returnLabel = computeReturnPotential(
            destinationRisk = destinationMatch.risk,
            score = classification.score
        )
        val alertMessage = buildSmartAlertMessage(
            offer = offer,
            perKm = grossPerKm,
            destinationMatch = destinationMatch,
            grade = classification.grade,
            config = config
        )

        return RideEvaluationResult(
            earningsPerKm = grossPerKm,
            earningsPerHour = grossPerHour,
            earningsPerMinute = perMinute,
            totalDistanceKm = totalKm,
            estimatedCostBrl = cost,
            costPerKmBrl = costPerKm,
            estimatedNetProfitBrl = netProfit,
            profitMarginPercent = marginPct,
            semaphoreGrade = classification.grade,
            originNeighborhood = originMatch,
            destinationNeighborhood = destinationMatch,
            autoAcceptApproved = approved,
            autoAcceptReason = reason,
            rentabilityScore = classification.score,
            returnPotentialLabel = returnLabel,
            smartAlertMessage = alertMessage,
            grossPerKmBrl = grossPerKm,
            netPerKmBrl = netPerKm,
            netPerHourBrl = netPerHour,
            pickupMinutes = pickupMinutes,
            tripMinutes = tripMinutes,
            totalMinutes = totalMinutes,
            timeEstimated = timeEstimated,
            fuelCostBrl = fuelCost,
            variableCostBrl = variableCost,
            fixedCostBrl = fixedCost,
            platformFeeBrl = platformFee,
            dataQuality = dataQuality,
            scoreBreakdown = classification.breakdown,
            classificationReason = classification.reason
        )
    }

    private fun estimateMinutes(km: Double, speedKmh: Double = 30.0): Int {
        if (km <= 0.0 || !km.isFinite() || speedKmh <= 0.0) return 0
        return kotlin.math.ceil(km * 60.0 / speedKmh).toInt().coerceAtLeast(1)
    }

    /**
     * Classificador único, usado tanto na oferta ao vivo quanto no histórico.
     * A nota 0-100 mede rentabilidade; as travas de segurança impedem que uma
     * corrida barata ou com prejuízo seja promovida a BOA/ÓTIMA.
     */
    fun classifyRide(
        grossFareBrl: Double,
        totalKm: Double,
        totalMinutes: Int,
        pickupKm: Double,
        pickupMinutes: Int,
        netProfitBrl: Double,
        costPerKmBrl: Double,
        config: RideEvaluationConfig,
        destinationRisk: NeighborhoodRisk = NeighborhoodRisk.DESCONHECIDO,
        dataQuality: EvaluationDataQuality = EvaluationDataQuality.COMPLETA
    ): RideClassification {
        val safeKm = totalKm.coerceAtLeast(0.0)
        val safeMinutes = totalMinutes.coerceAtLeast(0)
        val grossPerKm = if (safeKm > 0.0) grossFareBrl / safeKm else 0.0
        val netPerKm = if (safeKm > 0.0) netProfitBrl / safeKm else 0.0
        val netPerHour = if (safeMinutes > 0) netProfitBrl / (safeMinutes / 60.0) else 0.0
        val marginPct = if (grossFareBrl > 0.0) (netProfitBrl / grossFareBrl) * 100.0 else 0.0

        val targetKm = config.targetPerKmBrl.coerceAtLeast(0.10)
        val goodKm = maxOf(config.goodPerKmBrl, targetKm)
        val greatKm = maxOf(config.greatPerKmBrl, goodKm)
        val extraKm = maxOf(config.extraordinaryPerKmBrl, greatKm)
        val badKm = config.badPerKmBrl.coerceIn(0.0, targetKm)
        val targetHour = config.targetPerHourBrl.coerceAtLeast(1.0)
        val idealNetPerKm = (extraKm - costPerKmBrl).coerceAtLeast(0.10)
        // Pesos oficiais: 25/20/20/15/10/10.
        val perKmPoints = (25.0 * (netPerKm / idealNetPerKm).coerceIn(0.0, 1.0)).roundToInt()
        val hourTarget = (targetHour * 1.4).coerceAtLeast(1.0)
        val perHourPoints = (20.0 * (netPerHour / hourTarget).coerceIn(0.0, 1.0)).roundToInt()
        val profitTarget = (config.minProfitPerRideBrl * 2.0).coerceAtLeast(1.0)
        val netProfitPoints = (20.0 * (netProfitBrl / profitTarget).coerceIn(0.0, 1.0)).roundToInt()

        val maxPickupKm = config.robotMaxPickupKm
        val pickupKmPoints = if (maxPickupKm <= 0.0) {
            7.5
        } else {
            (7.5 * (1.0 - (pickupKm / (maxPickupKm * 2.0)).coerceIn(0.0, 1.0)))
        }
        val maxPickupMin = config.maxPickupMinutes
        val pickupTimePoints = if (maxPickupMin <= 0) {
            7.5
        } else {
            (7.5 * (1.0 - (pickupMinutes.toDouble() / (maxPickupMin * 2.0)).coerceIn(0.0, 1.0)))
        }
        val pickupPoints = (pickupKmPoints + pickupTimePoints).roundToInt().coerceIn(0, 15)

        // Tempo total: 10 pontos até 20 min; zero a partir de 90 min.
        val timePoints = (10.0 * ((90.0 - safeMinutes) / 70.0).coerceIn(0.0, 1.0)).roundToInt()
        val marginTarget = config.targetProfitMarginPercent.coerceAtLeast(1.0)
        val marginPoints = (10.0 * (marginPct / marginTarget).coerceIn(0.0, 1.0)).roundToInt()

        val breakdown = RideScoreBreakdown(
            perKm = perKmPoints.coerceIn(0, 25),
            perHour = perHourPoints.coerceIn(0, 20),
            netProfit = netProfitPoints.coerceIn(0, 20),
            pickup = pickupPoints,
            totalTime = timePoints.coerceIn(0, 10),
            margin = marginPoints.coerceIn(0, 10)
        )
        val score = breakdown.total()

        val scoreGrade = when {
            score >= 92 -> SemaphoreGrade.EXTRAORDINARIA
            score >= 82 -> SemaphoreGrade.OTIMA
            score >= 67 -> SemaphoreGrade.BOA
            score >= 48 -> SemaphoreGrade.MEDIA
            score >= 25 -> SemaphoreGrade.RUIM
            else -> SemaphoreGrade.CATASTROFE
        }

        // Trava 1: faixa do valor bruto por km total. É uma trava, não a nota.
        val grossCap = when {
            grossPerKm <= 0.0 -> SemaphoreGrade.RUIM
            grossPerKm < badKm -> SemaphoreGrade.CATASTROFE
            grossPerKm < targetKm -> SemaphoreGrade.RUIM
            grossPerKm < goodKm -> SemaphoreGrade.MEDIA
            grossPerKm < greatKm -> SemaphoreGrade.BOA
            grossPerKm < extraKm -> SemaphoreGrade.OTIMA
            else -> SemaphoreGrade.EXTRAORDINARIA
        }
        var finalGrade = worseGrade(scoreGrade, grossCap)

        // Trava 2 (não desativável): prejuízo nunca pode ser BOA/ÓTIMA.
        val profitCap = when {
            netProfitBrl <= 0.0 -> SemaphoreGrade.RUIM
            netProfitBrl < config.minProfitPerRideBrl -> SemaphoreGrade.MEDIA
            else -> SemaphoreGrade.EXTRAORDINARIA
        }
        finalGrade = worseGrade(finalGrade, profitCap)

        // Trava 3: ganho por hora abaixo do mínimo não pode ser EXCELENTE.
        val hourCap = when {
            netPerHour <= 0.0 -> SemaphoreGrade.RUIM
            netPerHour < targetHour -> SemaphoreGrade.MEDIA
            else -> SemaphoreGrade.EXTRAORDINARIA
        }
        finalGrade = worseGrade(finalGrade, hourCap)

        // Trava 4: embarque distante rebaixa, mesmo que o R$/km seja bom.
        if (config.enforcePickupLimits) {
            val pickupCap = when {
                maxPickupKm > 0.0 && pickupKm > maxPickupKm * 1.5 -> SemaphoreGrade.RUIM
                maxPickupKm > 0.0 && pickupKm > maxPickupKm -> SemaphoreGrade.MEDIA
                maxPickupMin > 0 && pickupMinutes > maxPickupMin * 1.5 -> SemaphoreGrade.RUIM
                maxPickupMin > 0 && pickupMinutes > maxPickupMin -> SemaphoreGrade.MEDIA
                else -> SemaphoreGrade.EXTRAORDINARIA
            }
            finalGrade = worseGrade(finalGrade, pickupCap)
        }

        // Bairro RUIM é risco operacional: no máximo MÉDIA.
        if (destinationRisk == NeighborhoodRisk.RUIM) {
            finalGrade = worseGrade(finalGrade, SemaphoreGrade.MEDIA)
        }

        // Sem dados confiáveis não inventamos uma nota alta. Tempo de
        // embarque estimado continua marcado, mas não impede uma oferta
        // excelente quando distância e tempo total são confiáveis.
        when (dataQuality) {
            EvaluationDataQuality.INCOMPLETA ->
                finalGrade = worseGrade(finalGrade, SemaphoreGrade.MEDIA)
            EvaluationDataQuality.ESTIMADA,
            EvaluationDataQuality.COMPLETA -> Unit
        }

        return RideClassification(
            grade = finalGrade,
            score = score,
            breakdown = breakdown,
            reason = buildClassificationReason(
                grade = finalGrade,
                grossPerKm = grossPerKm,
                targetPerKm = targetKm,
                netProfit = netProfitBrl,
                minProfit = config.minProfitPerRideBrl,
                netPerHour = netPerHour,
                targetPerHour = targetHour,
                pickupKm = pickupKm,
                maxPickupKm = maxPickupKm,
                pickupMinutes = pickupMinutes,
                maxPickupMinutes = maxPickupMin,
                marginPct = marginPct,
                targetMargin = config.targetProfitMarginPercent,
                destinationRisk = destinationRisk,
                dataQuality = dataQuality
            ),
            dataQuality = dataQuality
        )
    }

    /**
     * Classifica uma corrida já salva no histórico usando exatamente o mesmo
     * classificador da oferta ao vivo. Assim a cor/nota da lista não diverge
     * do card do robô.
     */
    fun classifyStoredRide(
        ride: RideEntity,
        config: RideEvaluationConfig
    ): RideClassification {
        val totalKm = (ride.distanceKm + ride.pickupDistanceKm).coerceAtLeast(0.0)
        val totalMinutes = ride.durationMinutes.coerceAtLeast(0)
        val pickupMinutes = estimateMinutes(ride.pickupDistanceKm)
        val costPerKm = if (totalKm > 0.0) ride.estimatedCostBrl / totalKm else 0.0
        val risk = runCatching { NeighborhoodRisk.valueOf(ride.destinationRisk) }
            .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
        val quality = when {
            totalKm <= 0.0 || totalMinutes <= 0 -> EvaluationDataQuality.INCOMPLETA
            // Embarque 0 significa leitura incompleta (a mesma regra da
            // avaliação ao vivo). Antes virava ESTIMADA e a tela de detalhe
            // dava 99/EXTRAORDINÁRIA para uma oferta que o robô tratou como
            // MÉDIA — a divergência que o motorista viu.
            ride.pickupDistanceKm <= 0.0 -> EvaluationDataQuality.INCOMPLETA
            else -> EvaluationDataQuality.COMPLETA
        }
        return classifyRide(
            grossFareBrl = ride.grossAmount,
            totalKm = totalKm,
            totalMinutes = totalMinutes,
            pickupKm = ride.pickupDistanceKm,
            pickupMinutes = pickupMinutes,
            netProfitBrl = ride.estimatedNetProfitBrl,
            costPerKmBrl = costPerKm,
            config = config,
            destinationRisk = risk,
            dataQuality = quality
        )
    }

    private fun buildClassificationReason(
        grade: SemaphoreGrade,
        grossPerKm: Double,
        targetPerKm: Double,
        netProfit: Double,
        minProfit: Double,
        netPerHour: Double,
        targetPerHour: Double,
        pickupKm: Double,
        maxPickupKm: Double,
        pickupMinutes: Int,
        maxPickupMinutes: Int,
        marginPct: Double,
        targetMargin: Double,
        destinationRisk: NeighborhoodRisk,
        dataQuality: EvaluationDataQuality
    ): String {
        val problems = mutableListOf<String>()
        if (grossPerKm <= 0.0) {
            problems += "sem distância confiável"
        } else if (grossPerKm < targetPerKm) {
            problems += "valor por quilômetro abaixo do mínimo (${"%.2f".format(grossPerKm).replace('.', ',')}/km)"
        }
        if (netProfit <= 0.0) {
            problems += "prejuízo estimado"
        } else if (netProfit < minProfit) {
            problems += "lucro abaixo do mínimo por corrida"
        }
        if (netPerHour < targetPerHour) {
            problems += "ganho por hora abaixo do mínimo"
        }
        if (maxPickupKm > 0.0 && pickupKm > maxPickupKm) {
            problems += "embarque distante"
        } else if (maxPickupMinutes > 0 && pickupMinutes > maxPickupMinutes) {
            problems += "tempo de embarque alto"
        }
        if (destinationRisk == NeighborhoodRisk.RUIM) {
            problems += "bairro de risco"
        }
        if (marginPct < targetMargin && netProfit > 0.0) {
            problems += "margem abaixo do desejado"
        }
        if (dataQuality == EvaluationDataQuality.INCOMPLETA) {
            problems += "dados incompletos"
        } else if (dataQuality == EvaluationDataQuality.ESTIMADA) {
            problems += "avaliação estimada"
        }
        val positive = when (grade) {
            SemaphoreGrade.EXTRAORDINARIA -> "rentabilidade extraordinária"
            SemaphoreGrade.OTIMA -> "excelente rentabilidade"
            SemaphoreGrade.BOA -> "rentável e interessante"
            SemaphoreGrade.MEDIA -> "aceitável, mas exige atenção"
            SemaphoreGrade.RUIM -> "baixa rentabilidade"
            SemaphoreGrade.CATASTROFE -> "rentabilidade péssima"
        }
        val body = if (problems.isEmpty()) positive else problems.joinToString(", ")
        return "${grade.label.uppercase()}: $body."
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
        (grade == SemaphoreGrade.OTIMA || grade == SemaphoreGrade.EXTRAORDINARIA) &&
            destinationMatch.risk == NeighborhoodRisk.BOM ->
            "Zona favorável • Retorno alto"
        else -> null
    }

    /** Severidade real, independente da ordem de declaração do enum. */
    fun severity(grade: SemaphoreGrade): Int = when (grade) {
        SemaphoreGrade.EXTRAORDINARIA -> 0
        SemaphoreGrade.OTIMA -> 1
        SemaphoreGrade.BOA -> 2
        SemaphoreGrade.MEDIA -> 3
        SemaphoreGrade.RUIM -> 4
        SemaphoreGrade.CATASTROFE -> 5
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
        val base = when (config.evaluationCriterion) {
            EvaluationCriterion.PER_KM -> kmGrade
            EvaluationCriterion.PER_HOUR -> hrGrade
            EvaluationCriterion.NET_PROFIT,
            EvaluationCriterion.PROFIT_REFERENCE -> gradeByMargin(marginPct, netProfit, config)
            EvaluationCriterion.AUTOMATIC -> worseGrade(kmGrade, hrGrade)
            EvaluationCriterion.MINIMUM_PER_KM -> kmGrade
        }
        // Mesmas travas do classificador novo: valor bruto baixo e prejuízo
        // não podem resultar em BOA/ÓTIMA.
        val grossCap = when {
            perKm <= 0.0 -> SemaphoreGrade.RUIM
            perKm < config.badPerKmBrl -> SemaphoreGrade.CATASTROFE
            perKm < config.targetPerKmBrl -> SemaphoreGrade.RUIM
            perKm < config.goodPerKmBrl -> SemaphoreGrade.MEDIA
            perKm < config.greatPerKmBrl -> SemaphoreGrade.BOA
            perKm < config.extraordinaryPerKmBrl -> SemaphoreGrade.OTIMA
            else -> SemaphoreGrade.EXTRAORDINARIA
        }
        val profitCap = when {
            netProfit <= 0.0 -> SemaphoreGrade.RUIM
            netProfit < config.minProfitPerRideBrl -> SemaphoreGrade.MEDIA
            else -> SemaphoreGrade.EXTRAORDINARIA
        }
        return worseGrade(worseGrade(base, grossCap), profitCap)
    }

    /**
     * Nota por referência de mercado, igual ao RodaPro: 100% da referência já
     * é boa, 85% ainda é média e abaixo disso é ruim. Vale o pior dos dois.
     */
    fun gradeByRatio(ratio: Double): SemaphoreGrade = when {
        ratio >= 1.50 -> SemaphoreGrade.EXTRAORDINARIA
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
        ratio >= 1.50 -> SemaphoreGrade.EXTRAORDINARIA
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
        perKm >= config.extraordinaryPerKmBrl -> SemaphoreGrade.EXTRAORDINARIA
        perKm >= config.greatPerKmBrl -> SemaphoreGrade.OTIMA
        perKm >= config.goodPerKmBrl -> SemaphoreGrade.BOA
        perKm >= config.badPerKmBrl -> SemaphoreGrade.MEDIA
        perKm >= config.badPerKmBrl * 0.6 -> SemaphoreGrade.RUIM
        else -> SemaphoreGrade.CATASTROFE
    }

    private fun gradeByPerHour(perHour: Double, config: RideEvaluationConfig): SemaphoreGrade = when {
        perHour >= config.targetPerHourBrl * 2.0 -> SemaphoreGrade.EXTRAORDINARIA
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
            marginPct >= target * 2.5 -> SemaphoreGrade.EXTRAORDINARIA
            marginPct >= target * 2.0 -> SemaphoreGrade.OTIMA
            marginPct >= target * 1.5 -> SemaphoreGrade.BOA
            else -> SemaphoreGrade.MEDIA
        }
    }

    private fun evaluateAutoAccept(
        offer: ParsedRideOffer,
        grossPerKm: Double,
        netPerHour: Double,
        netProfit: Double,
        pickupMinutes: Int,
        grade: SemaphoreGrade,
        destinationRisk: NeighborhoodRisk,
        destinationName: String,
        dataConsistent: Boolean,
        dataQuality: EvaluationDataQuality,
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
        if (config.robotRequireCompleteOfferData && dataQuality == EvaluationDataQuality.INCOMPLETA) {
            return false to "Recusada: dados da oferta incompletos."
        }
        if (config.robotBlockBadNeighborhood && destinationRisk == NeighborhoodRisk.RUIM) {
            val label = destinationName.ifBlank { "destino" }
            return false to "Recusada pelo robô: bairro \"$label\" classificado como RUIM."
        }
        if (config.robotBlockUnknownNeighborhood && destinationRisk == NeighborhoodRisk.DESCONHECIDO) {
            return false to "Recusada pelo robô: bairro de destino não mapeado."
        }
        val rating = offer.passengerRating
        if (config.robotMinPassengerRating > 0.0 &&
            rating != null &&
            rating < config.robotMinPassengerRating
        ) {
            return false to "Recusada: nota do passageiro ${"%.2f".format(rating)} abaixo do mínimo (${"%.2f".format(config.robotMinPassengerRating)})."
        }
        if (offer.fareBrl < config.robotMinFareBrl) {
            return false to "Recusada: valor abaixo do mínimo configurado."
        }
        if (offer.pickupDistanceKm <= 0.0) {
            return false to "Recusada: nao foi possivel ler o deslocamento ate o passageiro."
        }

        val platformKey = PlatformCatalog.forPlatform(offer.platform)?.id
            ?: offer.platform.name.lowercase()
        val platformFilter = config.platformRobotFilters[platformKey]?.takeIf { it.enabled }
        val custom = platformFilter != null || config.robotUseCustomFilters
        val minPerKm = platformFilter?.minPerKmBrl
            ?: if (config.robotUseCustomFilters) config.robotAcceptMinPerKmBrl else config.targetPerKmBrl
        val minPerHour = if (custom) config.robotAcceptMinPerHourBrl else config.targetPerHourBrl
        val minProfit = platformFilter?.minProfitBrl
            ?: if (config.robotUseCustomFilters) config.robotAcceptMinProfitBrl else config.minProfitPerRideBrl
        val maxPickupKm = platformFilter?.maxPickupKm
            ?: if (config.robotUseCustomFilters) config.robotAcceptMaxPickupKm else config.robotMaxPickupKm
        val maxPickupMinutes = platformFilter?.maxPickupMinutes
            ?: if (config.robotUseCustomFilters) config.robotAcceptMaxPickupMinutes else config.maxPickupMinutes
        val minGrade = platformFilter?.minGrade ?: config.robotMinAcceptGrade
        val checkPickup = custom || config.enforcePickupLimits

        if (checkPickup && offer.pickupDistanceKm > maxPickupKm) {
            return false to "Recusada: ${"%.1f".format(offer.pickupDistanceKm)} km de deslocamento (limite ${"%.1f".format(maxPickupKm)} km)."
        }
        if (checkPickup && maxPickupMinutes > 0 && pickupMinutes > maxPickupMinutes) {
            return false to "Recusada: embarque estimado em $pickupMinutes min (limite $maxPickupMinutes min)."
        }
        // Regra de ouro: buscar o passageiro mais longe do que a propria
        // viagem nao compensa, a menos que o R$/km total pague o deslocamento.
        if (offer.pickupDistanceKm > 1.5 &&
            offer.pickupDistanceKm >= offer.tripDistanceKm &&
            grossPerKm < config.goodPerKmBrl
        ) {
            return false to "Recusada: deslocamento (${"%.1f".format(offer.pickupDistanceKm)} km) maior que a viagem (${"%.1f".format(offer.tripDistanceKm)} km) sem R$/km que compense."
        }
        // O classificador único é a porta de entrada. O robô pode exigir
        // MÉDIA, BOA (padrão) ou ÓTIMA/EXTRAORDINÁRIA.
        if (severity(grade) > severity(minGrade)) {
            return false to "Recusada: classificação ${grade.label} abaixo de ${minGrade.label}."
        }
        if (grossPerKm <= 0.0 || grossPerKm < minPerKm) {
            return false to "Recusada: R$/km total (${"%.2f".format(grossPerKm)}) abaixo do mínimo (${"%.2f".format(minPerKm)})."
        }
        if (netPerHour <= 0.0 || netPerHour < minPerHour) {
            return false to "Recusada: lucro/h (${"%.0f".format(netPerHour)}) abaixo do mínimo (${"%.0f".format(minPerHour)})."
        }
        if (netProfit < minProfit) {
            return false to "Recusada: lucro estimado (${"%.2f".format(netProfit)}) abaixo do mínimo por corrida (${"%.2f".format(minProfit)})."
        }
        return true to "Aprovada pelo robô: ${grade.label}, R$/km, lucro e filtros de segurança aprovados."
    }
}
