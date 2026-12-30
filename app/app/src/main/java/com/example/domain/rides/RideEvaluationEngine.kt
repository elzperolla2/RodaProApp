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

/** Configuração de um robô de aceite independente. */
data class RobotConfig(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "Robô",
    val enabled: Boolean = true,
    // Critérios de aceite
    val minPerKmBrl: Double = 2.20,
    val minPerHourBrl: Double = 40.0,
    val minProfitBrl: Double = 5.0,
    val minFareBrl: Double = 10.0,
    val maxPickupKm: Double = 3.0,
    val maxPickupMinutes: Int = 10,
    val minPassengerRating: Double = 4.50,
    val blockBadNeighborhood: Boolean = true,
    val blockUnknownNeighborhood: Boolean = false,
    val requireCompleteOfferData: Boolean = true,
    val requireExactCardRead: Boolean = true,
    // Filtros personalizados (mais rígidos que a central)
    val useCustomFilters: Boolean = false,
    val customMinPerKmBrl: Double = 2.50,
    val customMinPerHourBrl: Double = 45.0,
    val customMinProfitBrl: Double = 8.0,
    val customMaxPickupKm: Double = 2.0,
    val customMaxPickupMinutes: Int = 8,
    /**
     * Nota mínima do semáforo para este robô aceitar (Fases D+E, campo
     * aditivo no JSON `robots_json`). `null` = sem trava, comportamento
     * anterior: valem só os limites numéricos acima. Snapshot/JSON antigo
     * sem o campo lê `null` (padrão do construtor, via Moshi).
     */
    val minAcceptGrade: SemaphoreGrade? = null,
    /**
     * Plataformas vinculadas a este perfil (ids canônicos do catálogo,
     * ex.: "uber", "99", "indrive", "rapidocar"). Campo aditivo no JSON
     * `robots_json`/backup: ausente lê conjunto vazio. Vazio = perfil
     * genérico, vale para TODAS as plataformas (migração idêntica ao
     * comportamento anterior) e continua sujeito à regra global da
     * plataforma ([RideEvaluationConfig.platformRobotFilters]). Com
     * vínculo explícito, o perfil só avalia ofertas daquelas plataformas
     * e ignora a regra global delas.
     */
    val platformIds: Set<String> = emptySet(),
    /**
     * Distância máxima da VIAGEM (km, sem o embarque). Campo aditivo:
     * `null` (ou valor inválido) = sem teto, comportamento anterior.
     * Viagem igual ao teto passa; acima recusa. Não confundir com
     * [maxPickupKm], que limita o deslocamento até o passageiro.
     */
    val maxTripKm: Double? = null
) {
    companion object {
        /** Cria robô padrão para corridas curtas (perfil atual). */
        fun shortRidesDefault(): RobotConfig = RobotConfig(
            id = "robot_short",
            name = "Robô 1 - Corridas Curtas",
            enabled = true,
            minPerKmBrl = 2.20,
            minPerHourBrl = 40.0,
            minProfitBrl = 5.0,
            minFareBrl = 10.0,
            maxPickupKm = 3.5,
            maxPickupMinutes = 10,
            minPassengerRating = 4.50,
            blockBadNeighborhood = true,
            blockUnknownNeighborhood = false,
            requireCompleteOfferData = true,
            requireExactCardRead = true,
            useCustomFilters = false,
            customMinPerKmBrl = 2.50,
            customMinPerHourBrl = 45.0,
            customMinProfitBrl = 8.0,
            customMaxPickupKm = 2.0,
            customMaxPickupMinutes = 8
        )

        /** Cria robô padrão para corridas longas/maior valor. */
        fun longRidesDefault(): RobotConfig = RobotConfig(
            id = "robot_long",
            name = "Robô 2 - Corridas Longas",
            enabled = false,
            minPerKmBrl = 1.80,
            minPerHourBrl = 35.0,
            minProfitBrl = 3.0,
            minFareBrl = 5.0,
            maxPickupKm = 4.0,
            maxPickupMinutes = 12,
            minPassengerRating = 4.50,
            blockBadNeighborhood = true,
            blockUnknownNeighborhood = false,
            requireCompleteOfferData = true,
            requireExactCardRead = true,
            useCustomFilters = false,
            customMinPerKmBrl = 2.00,
            customMinPerHourBrl = 40.0,
            customMinProfitBrl = 8.0,
            customMaxPickupKm = 3.0,
            customMaxPickupMinutes = 10
        )
    }
}

/**
 * CRUD e saneamento puros dos perfis de robô (múltiplos perfis).
 *
 * Regras: teto de [MAX_PROFILES] perfis para criar/duplicar; perfil novo
 * e cópia nascem DESLIGADOS (nunca aceitam sozinhos sem o motorista
 * ligar); editar preserva id e ordem; ids são únicos. A leitura de dados
 * salvos ([sanitize]) não colapsa nem descarta perfis existentes — só
 * deduplica id repetido, garante nome não vazio e coage faixas — para a
 * migração dos perfis atuais ser idêntica.
 */
object RobotProfiles {

    const val MAX_PROFILES: Int = 10

    /** Teto de sanidade da distância máxima da viagem (km). */
    const val MAX_TRIP_KM: Double = 500.0

    /**
     * Id canônico de plataforma: minúsculas, sem espaços e com os apelidos
     * conhecidos resolvidos para o id do catálogo (ex.: "nine_nine" e
     * "taxis99" viram "99"; "rapidoc" vira "rapidocar"; "urbano" e
     * "urbano-norte" viram "urbanonorte"). Id desconhecido passa como veio
     * (só aparado/minúsculo), para plataforma nova do painel funcionar sem
     * atualizar o app.
     */
    fun normalizePlatformId(raw: String?): String {
        val clean = raw?.trim()?.lowercase()?.replace(" ", "").orEmpty()
        return when (clean) {
            "nine_nine", "ninenine", "taxis99", "didi", "99pop" -> "99"
            "indriver", "in_driver", "in-drive" -> "indrive"
            "rapidoc", "rapido_car", "rapido-car", "rápidocar", "rapidoccar" -> "rapidocar"
            "urbano", "urbano_norte", "urbano-norte", "urbanonorte" -> "urbanonorte"
            "urban_66", "urban-66" -> "urban66"
            "la_move", "la-move" -> "lamove"
            else -> clean
        }
    }

    /**
     * Id canônico a partir do enum, usado quando a oferta não veio
     * carimbada com o id do catálogo ([ParsedRideOffer.platformId]).
     */
    fun canonicalPlatformId(platform: RidePlatform): String = when (platform) {
        RidePlatform.UBER -> "uber"
        RidePlatform.NINE_NINE -> "99"
        RidePlatform.INDRIVE -> "indrive"
        RidePlatform.LAMOVE -> "lamove"
        RidePlatform.URBAN66 -> "urban66"
        RidePlatform.RAPIDOC -> "rapidocar"
        RidePlatform.URBANO -> "urbanonorte"
        RidePlatform.WAZE -> "waze"
        RidePlatform.PARTICULAR -> "particular"
        RidePlatform.OUTRA -> "outra"
    }

    /** Id da plataforma da oferta: carimbo do serviço ou fallback do enum. */
    fun offerPlatformId(offer: ParsedRideOffer): String {
        val stamped = normalizePlatformId(offer.platformId)
        return stamped.ifBlank { canonicalPlatformId(offer.platform) }
    }

    /**
     * Teto de viagem válido ou `null` (sem teto): nulo, zero/negativo,
     * NaN e infinito não limitam nada.
     */
    fun normalizeMaxTripKm(value: Double?): Double? =
        value?.takeIf { it.isFinite() && it > 0.0 }?.coerceAtMost(MAX_TRIP_KM)

    /** Vínculos normalizados: canônicos, sem vazios nem repetidos. */
    fun normalizePlatformIds(ids: Set<String>): Set<String> =
        ids.map { normalizePlatformId(it) }.filter { it.isNotEmpty() }.toSet()

    /**
     * Perfil elegível para a plataforma: genérico (sem vínculo) vale para
     * todas; vinculado só vale nas plataformas marcadas.
     */
    fun isEligibleFor(robot: RobotConfig, platformId: String): Boolean {
        val bound = normalizePlatformIds(robot.platformIds)
        return bound.isEmpty() || normalizePlatformId(platformId) in bound
    }

    private fun finiteOr(value: Double, fallback: Double): Double =
        if (value.isFinite()) value else fallback

    /**
     * Normaliza um perfil sem mudar a intenção: nome aparado (vazio usa
     * [fallbackName]), vínculos canônicos, teto de viagem válido e faixas
     * numéricas dentro dos limites que a interface já impõe.
     */
    fun normalize(robot: RobotConfig, fallbackName: String = "Robô"): RobotConfig =
        robot.copy(
            name = robot.name.trim().take(60).ifBlank { fallbackName.trim().ifBlank { "Robô" } },
            minPerKmBrl = finiteOr(robot.minPerKmBrl, 2.20).coerceIn(0.0, 20.0),
            minPerHourBrl = finiteOr(robot.minPerHourBrl, 40.0).coerceIn(0.0, 500.0),
            minProfitBrl = finiteOr(robot.minProfitBrl, 5.0).coerceIn(0.0, 500.0),
            minFareBrl = finiteOr(robot.minFareBrl, 10.0).coerceIn(0.0, 500.0),
            maxPickupKm = finiteOr(robot.maxPickupKm, 3.0).coerceIn(0.1, 30.0),
            maxPickupMinutes = robot.maxPickupMinutes.coerceIn(1, 60),
            minPassengerRating = finiteOr(robot.minPassengerRating, 4.50).coerceIn(0.0, 5.0),
            customMinPerKmBrl = finiteOr(robot.customMinPerKmBrl, 2.50).coerceIn(0.0, 20.0),
            customMinPerHourBrl = finiteOr(robot.customMinPerHourBrl, 45.0).coerceIn(0.0, 500.0),
            customMinProfitBrl = finiteOr(robot.customMinProfitBrl, 8.0).coerceIn(0.0, 500.0),
            customMaxPickupKm = finiteOr(robot.customMaxPickupKm, 2.0).coerceIn(0.1, 30.0),
            customMaxPickupMinutes = robot.customMaxPickupMinutes.coerceIn(1, 60),
            platformIds = normalizePlatformIds(robot.platformIds),
            maxTripKm = normalizeMaxTripKm(robot.maxTripKm)
        )

    /**
     * Saneamento de leitura (JSON/backup): preserva todos os perfis e a
     * ordem (não colapsa o segundo robô nem corta acima do teto de
     * criação), mas garante id único e não vazio, nome não vazio e faixas
     * válidas. Id repetido mantém o primeiro e gera id novo para os
     * seguintes, sem perder as regras deles.
     */
    fun sanitize(
        robots: List<RobotConfig>,
        idGenerator: () -> String = { java.util.UUID.randomUUID().toString() }
    ): List<RobotConfig> {
        val seenIds = mutableSetOf<String>()
        return robots.mapIndexed { index, robot ->
            val cleanId = robot.id.trim()
            val uniqueId = if (cleanId.isNotEmpty() && seenIds.add(cleanId)) {
                cleanId
            } else {
                uniqueId(seenIds, idGenerator).also { seenIds.add(it) }
            }
            normalize(
                robot.copy(id = uniqueId),
                fallbackName = "Robô ${index + 1}"
            )
        }
    }

    private fun uniqueId(
        taken: Set<String>,
        idGenerator: () -> String
    ): String {
        repeat(100) {
            val candidate = idGenerator().trim()
            if (candidate.isNotEmpty() && candidate !in taken) return candidate
        }
        var suffix = taken.size + 1
        while ("robot_$suffix" in taken) suffix++
        return "robot_$suffix"
    }

    fun canAdd(robots: List<RobotConfig>): Boolean = robots.size < MAX_PROFILES

    private fun uniqueName(robots: List<RobotConfig>, base: String): String {
        val names = robots.map { it.name.trim().lowercase() }.toSet()
        if (base.lowercase() !in names) return base
        var suffix = 2
        while ("$base $suffix".lowercase() in names) suffix++
        return "$base $suffix"
    }

    /**
     * Perfil novo pronto para entrar na lista: DESLIGADO, genérico (sem
     * vínculo = todas as plataformas) e sem teto de viagem. `null` no
     * teto de perfis.
     */
    fun newProfile(
        robots: List<RobotConfig>,
        idGenerator: () -> String = { java.util.UUID.randomUUID().toString() }
    ): RobotConfig? {
        if (!canAdd(robots)) return null
        return normalize(
            RobotConfig(
                id = uniqueId(robots.map { it.id }.toSet(), idGenerator),
                name = uniqueName(robots, "Novo robô"),
                enabled = false,
                platformIds = emptySet(),
                maxTripKm = null
            )
        )
    }

    /** Acrescenta [profile] se houver vaga e o id ainda não existir. */
    fun add(robots: List<RobotConfig>, profile: RobotConfig): List<RobotConfig> {
        if (!canAdd(robots) || robots.any { it.id == profile.id }) return robots
        return robots + normalize(profile)
    }

    /** Cria e acrescenta; devolve a lista e o perfil criado (ou `null`). */
    fun create(
        robots: List<RobotConfig>,
        idGenerator: () -> String = { java.util.UUID.randomUUID().toString() }
    ): Pair<List<RobotConfig>, RobotConfig?> {
        val profile = newProfile(robots, idGenerator) ?: return robots to null
        return add(robots, profile) to profile
    }

    /**
     * Cópia de um perfil existente: mesmas regras e vínculos, id novo,
     * nome com "(cópia)" e DESLIGADA. `null` sem vaga ou sem origem.
     */
    fun duplicatedProfile(
        robots: List<RobotConfig>,
        sourceId: String,
        idGenerator: () -> String = { java.util.UUID.randomUUID().toString() }
    ): RobotConfig? {
        if (!canAdd(robots)) return null
        val source = robots.firstOrNull { it.id == sourceId } ?: return null
        return normalize(
            source.copy(
                id = uniqueId(robots.map { it.id }.toSet(), idGenerator),
                name = uniqueName(robots, "${source.name.trim()} (cópia)"),
                enabled = false
            )
        )
    }

    /** Insere [profile] logo depois do perfil [sourceId] (ou no fim). */
    fun insertAfter(
        robots: List<RobotConfig>,
        sourceId: String,
        profile: RobotConfig
    ): List<RobotConfig> {
        if (!canAdd(robots) || robots.any { it.id == profile.id }) return robots
        val index = robots.indexOfFirst { it.id == sourceId }
        if (index < 0) return robots + normalize(profile)
        return robots.toMutableList().apply { add(index + 1, normalize(profile)) }
    }

    /** Duplica e insere depois da origem; devolve lista e cópia. */
    fun duplicate(
        robots: List<RobotConfig>,
        sourceId: String,
        idGenerator: () -> String = { java.util.UUID.randomUUID().toString() }
    ): Pair<List<RobotConfig>, RobotConfig?> {
        val copy = duplicatedProfile(robots, sourceId, idGenerator)
            ?: return robots to null
        return insertAfter(robots, sourceId, copy) to copy
    }

    /**
     * Edita um perfil preservando id e posição na lista. Nome em branco
     * mantém o nome atual (a interface também valida antes de salvar).
     */
    fun update(
        robots: List<RobotConfig>,
        robotId: String,
        transform: (RobotConfig) -> RobotConfig
    ): List<RobotConfig> = robots.map { robot ->
        if (robot.id != robotId) {
            robot
        } else {
            normalize(transform(robot).copy(id = robot.id), fallbackName = robot.name)
        }
    }

    /** Exclui um perfil pelo id; os demais mantêm ordem e regras. */
    fun remove(robots: List<RobotConfig>, robotId: String): List<RobotConfig> =
        robots.filterNot { it.id == robotId }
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
    /** Permite empilhar cards simultâneos quando ofertas chegam seguidas. */
    val multiOverlayEnabled: Boolean = true,
    /** Limite de cards empilhados ao mesmo tempo (2 a 3). */
    val maxVisibleOverlays: Int = 3,
    /** Permite segurar e arrastar o card para salvar a posição automaticamente. */
    val dragToRepositionEnabled: Boolean = true,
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
    /** Robôs de aceite configurados pelo motorista. */
    val robots: List<RobotConfig> = listOf(RobotConfig.shortRidesDefault(), RobotConfig.longRidesDefault()),
    val floatingBotBubbleEnabled: Boolean = false,
    val adminScreenCaptureAuthorized: Boolean = true,
    val referenceFuelPriceBrl: Double = 5.80,
    val targetKmEfficiencyPercent: Double = 80.0,
    val badPassengerRating: Double = 4.30,
    val goodPassengerRating: Double = 4.80,
    val monitoredPlatforms: Set<String> = emptySet(),
    /**
     * Plataformas explicitamente desligadas pelo motorista (Fase C).
     * Campo aditivo: snapshot antigo sem ele restaura com conjunto vazio.
     * Separado de [monitoredPlatforms] porque, nas instalações antigas,
     * conjunto monitorado vazio significa "todas" — desligar uma plataforma
     * não pode inverter esse sentido.
     */
    val disabledPlatforms: Set<String> = emptySet(),
    val platformModeOverrides: Map<String, PlatformBotMode> = emptyMap(),
    val platformRobotFilters: Map<String, RobotPlatformFilter> = emptyMap(),
    // ===== CAMPOS LEGADOS NO CONSTRUTOR (para compatibilidade com copy()) =====
    /** @deprecated Use robots.firstOrNull()?.minPerKmBrl */
    @Deprecated("Use robots.firstOrNull()?.minPerKmBrl", ReplaceWith("robots.firstOrNull()?.minPerKmBrl ?: 2.20"))
    val robotMinPerKmBrl: Double = 2.20,
    /** @deprecated Use robots.firstOrNull()?.minPerHourBrl */
    @Deprecated("Use robots.firstOrNull()?.minPerHourBrl", ReplaceWith("robots.firstOrNull()?.minPerHourBrl ?: 40.0"))
    val robotMinPerHourBrl: Double = 40.0,
    /** @deprecated Use robots.firstOrNull()?.minFareBrl */
    @Deprecated("Use robots.firstOrNull()?.minFareBrl", ReplaceWith("robots.firstOrNull()?.minFareBrl ?: 10.0"))
    val robotMinFareBrl: Double = 10.0,
    /** @deprecated Use robots.firstOrNull()?.maxPickupKm */
    @Deprecated("Use robots.firstOrNull()?.maxPickupKm", ReplaceWith("robots.firstOrNull()?.maxPickupKm ?: 3.0"))
    val robotMaxPickupKm: Double = 3.0,
    /** @deprecated Use robots.firstOrNull()?.useCustomFilters */
    @Deprecated("Use robots.firstOrNull()?.useCustomFilters", ReplaceWith("robots.firstOrNull()?.useCustomFilters ?: false"))
    val robotUseCustomFilters: Boolean = false,
    /** @deprecated Use robots.firstOrNull()?.customMaxPickupKm */
    @Deprecated("Use robots.firstOrNull()?.customMaxPickupKm", ReplaceWith("robots.firstOrNull()?.customMaxPickupKm ?: 2.0"))
    val robotAcceptMaxPickupKm: Double = 2.0,
    /** @deprecated Use robots.firstOrNull()?.customMaxPickupMinutes */
    @Deprecated("Use robots.firstOrNull()?.customMaxPickupMinutes", ReplaceWith("robots.firstOrNull()?.customMaxPickupMinutes ?: 8"))
    val robotAcceptMaxPickupMinutes: Int = 8,
    /** @deprecated Use robots.firstOrNull()?.customMinPerKmBrl */
    @Deprecated("Use robots.firstOrNull()?.customMinPerKmBrl", ReplaceWith("robots.firstOrNull()?.customMinPerKmBrl ?: 2.50"))
    val robotAcceptMinPerKmBrl: Double = 2.50,
    /** @deprecated Use robots.firstOrNull()?.customMinPerHourBrl */
    @Deprecated("Use robots.firstOrNull()?.customMinPerHourBrl", ReplaceWith("robots.firstOrNull()?.customMinPerHourBrl ?: 45.0"))
    val robotAcceptMinPerHourBrl: Double = 45.0,
    /** @deprecated Use robots.firstOrNull()?.customMinProfitBrl */
    @Deprecated("Use robots.firstOrNull()?.customMinProfitBrl", ReplaceWith("robots.firstOrNull()?.customMinProfitBrl ?: 8.0"))
    val robotAcceptMinProfitBrl: Double = 8.0,
    /** @deprecated Use robots.firstOrNull()?.minPassengerRating (nota mínima não existe mais por robô) */
    @Deprecated("Use SemaphoreGrade.BOA", ReplaceWith("SemaphoreGrade.BOA"))
    val robotMinAcceptGrade: SemaphoreGrade = SemaphoreGrade.BOA,
    /** @deprecated Use robots.firstOrNull()?.minPassengerRating */
    @Deprecated("Use robots.firstOrNull()?.minPassengerRating", ReplaceWith("robots.firstOrNull()?.minPassengerRating ?: 4.50"))
    val robotMinPassengerRating: Double = 4.50,
    /** @deprecated Use robots.firstOrNull()?.blockBadNeighborhood */
    @Deprecated("Use robots.firstOrNull()?.blockBadNeighborhood", ReplaceWith("robots.firstOrNull()?.blockBadNeighborhood ?: true"))
    val robotBlockBadNeighborhood: Boolean = true,
    /** @deprecated Use robots.firstOrNull()?.blockUnknownNeighborhood */
    @Deprecated("Use robots.firstOrNull()?.blockUnknownNeighborhood", ReplaceWith("robots.firstOrNull()?.blockUnknownNeighborhood ?: false"))
    val robotBlockUnknownNeighborhood: Boolean = false,
    /** @deprecated Use robots.firstOrNull()?.requireCompleteOfferData */
    @Deprecated("Use robots.firstOrNull()?.requireCompleteOfferData", ReplaceWith("robots.firstOrNull()?.requireCompleteOfferData ?: true"))
    val robotRequireCompleteOfferData: Boolean = true,
    /** @deprecated Use robots.firstOrNull()?.requireExactCardRead */
    @Deprecated("Use robots.firstOrNull()?.requireExactCardRead", ReplaceWith("robots.firstOrNull()?.requireExactCardRead ?: true"))
    val robotRequireExactCardRead: Boolean = true,
    /** @deprecated Use robots[1]?.enabled */
    @Deprecated("Use robots.getOrNull(1)?.enabled ?: false", ReplaceWith("robots.getOrNull(1)?.enabled ?: false"))
    val rule2Enabled: Boolean = false,
    /** @deprecated Use robots[1]?.minFareBrl */
    @Deprecated("Use robots.getOrNull(1)?.minFareBrl", ReplaceWith("robots.getOrNull(1)?.minFareBrl ?: 10.0"))
    val rule2MinFareBrl: Double = 10.0,
    /** @deprecated Use robots[1]?.maxPickupKm */
    @Deprecated("Use robots.getOrNull(1)?.maxPickupKm", ReplaceWith("robots.getOrNull(1)?.maxPickupKm ?: 2.0"))
    val rule2MaxPickupKm: Double = 2.0,
    /** @deprecated Use robots[1]?.maxPickupMinutes */
    @Deprecated("Use robots.getOrNull(1)?.maxPickupMinutes", ReplaceWith("robots.getOrNull(1)?.maxPickupMinutes ?: 8"))
    val rule2MaxPickupMinutes: Int = 8,
    /** @deprecated Use robots[1]?.minPerKmBrl */
    @Deprecated("Use robots.getOrNull(1)?.minPerKmBrl", ReplaceWith("robots.getOrNull(1)?.minPerKmBrl ?: 2.50"))
    val rule2MinPerKmBrl: Double = 2.50,
    /** @deprecated Use robots[1]?.minPerHourBrl */
    @Deprecated("Use robots.getOrNull(1)?.minPerHourBrl", ReplaceWith("robots.getOrNull(1)?.minPerHourBrl ?: 45.0"))
    val rule2MinPerHourBrl: Double = 45.0,
    /** @deprecated Use robots[1]?.minProfitBrl */
    @Deprecated("Use robots.getOrNull(1)?.minProfitBrl", ReplaceWith("robots.getOrNull(1)?.minProfitBrl ?: 8.0"))
    val rule2MinProfitBrl: Double = 8.0,
    /** @deprecated Use robots[1]?.minAcceptGrade */
    @Deprecated("Use SemaphoreGrade.BOA", ReplaceWith("SemaphoreGrade.BOA"))
    val rule2MinAcceptGrade: SemaphoreGrade = SemaphoreGrade.BOA,
    /** @deprecated Use robots[1]?.minPassengerRating */
    @Deprecated("Use robots.getOrNull(1)?.minPassengerRating", ReplaceWith("robots.getOrNull(1)?.minPassengerRating ?: 4.50"))
    val rule2MinPassengerRating: Double = 4.50,
    /** @deprecated Use robots[1]?.blockBadNeighborhood */
    @Deprecated("Use robots.getOrNull(1)?.blockBadNeighborhood", ReplaceWith("robots.getOrNull(1)?.blockBadNeighborhood ?: true"))
    val rule2BlockBadNeighborhood: Boolean = true,
    /** @deprecated Use robots[1]?.blockUnknownNeighborhood */
    @Deprecated("Use robots.getOrNull(1)?.blockUnknownNeighborhood", ReplaceWith("robots.getOrNull(1)?.blockUnknownNeighborhood ?: false"))
    val rule2BlockUnknownNeighborhood: Boolean = false,
    /** @deprecated Use robots[1]?.requireCompleteOfferData */
    @Deprecated("Use robots.getOrNull(1)?.requireCompleteOfferData", ReplaceWith("robots.getOrNull(1)?.requireCompleteOfferData ?: true"))
    val rule2RequireCompleteOfferData: Boolean = true
) {
    /** Robôs habilitados para aceite automático. */
    val enabledRobots: List<RobotConfig>
        get() = robots.filter { it.enabled }

    /** Retorna o robô pelo ID, se existir. */
    fun robotById(id: String): RobotConfig? = robots.firstOrNull { it.id == id }

    /** Verifica se uma plataforma está habilitada no monitoramento do semáforo/robô. */
    fun isPlatformMonitored(platformId: String): Boolean {
        val cleanId = platformId.trim().lowercase()
        if (disabledPlatforms.contains(cleanId)) return false
        if (monitoredPlatforms.isEmpty()) return true
        return monitoredPlatforms.contains(cleanId)
    }

    /**
     * Liga/desliga o monitoramento de uma plataforma sem inverter o sentido
     * legado de [monitoredPlatforms] vazio (= todas). AUTO/MANUAL é outro
     * controle e não é tocado aqui.
     */
    fun withPlatformMonitored(platformId: String, enabled: Boolean): RideEvaluationConfig {
        val cleanId = platformId.trim().lowercase()
        if (cleanId.isEmpty()) return this
        return if (enabled) {
            copy(
                disabledPlatforms = disabledPlatforms - cleanId,
                monitoredPlatforms = if (monitoredPlatforms.isEmpty()) {
                    monitoredPlatforms
                } else {
                    monitoredPlatforms + cleanId
                }
            )
        } else {
            copy(
                disabledPlatforms = disabledPlatforms + cleanId,
                monitoredPlatforms = monitoredPlatforms - cleanId
            )
        }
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
    val pickupDurationMinutes: Int = 0,
    /**
     * Id da plataforma no catálogo (`PlatformSpec.id`), carimbado pelo
     * serviço de acessibilidade ao ler a oferta. `null` (simulador,
     * histórico, testes) faz o motor cair no id canônico do enum
     * [platform] — ver [RobotProfiles.canonicalPlatformId].
     */
    val platformId: String? = null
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
    /** ID do robô que aprovou a corrida automaticamente (ou nulo se pelo múltiplos ou rejeitada). */
    val robotId: String? = null,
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

        val (approved, reason, robotId) = evaluateAutoAccept(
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
            robotId = robotId,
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

        // Usa o maxPickupKm do primeiro robô habilitado (compatibilidade com múltiplos robôs)
        val firstRobot = config.enabledRobots.firstOrNull()
        val maxPickupKm = firstRobot?.maxPickupKm ?: config.robotMaxPickupKm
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
        // Lucro absoluto abaixo do mínimo só rebaixa se o ganho/hora também
        // estiver abaixo da meta — corrida curta com R$/h alto é boa.
        val profitCap = when {
            netProfitBrl <= 0.0 -> SemaphoreGrade.RUIM
            netProfitBrl < config.minProfitPerRideBrl && netPerHour < targetHour -> SemaphoreGrade.MEDIA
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

        // Trava 4: embarque distante rebaixa para no máximo MÉDIA (nunca RUIM
        // só pelo deslocamento — quem barra pelo limite é a regra do robô; a
        // nota reflete se a corrida paga bem). Antes, pickup >1,5x o limite
        // derrubava até corrida de R$ 5,43/km para RUIM.
        if (config.enforcePickupLimits) {
            val pickupCap = when {
                maxPickupKm > 0.0 && pickupKm > maxPickupKm -> SemaphoreGrade.MEDIA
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
            // INCOMPLETA só trava a nota quando falta a perna da VIAGEM ou o
            // tempo. Embarque não lido (0,0 km — comum na Rapidocar) não rebaixa:
            // a corrida de R$ 50,02 a R$ 3,05/km aparecia MÉDIA com score 94.
            EvaluationDataQuality.INCOMPLETA ->
                if ((safeKm - pickupKm) <= 0.0 || safeMinutes <= 0) {
                    finalGrade = worseGrade(finalGrade, SemaphoreGrade.MEDIA)
                }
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
        offer.pickupDistanceKm > config.enabledRobots.firstOrNull()?.maxPickupKm ?: config.robotMaxPickupKm ->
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
            netProfit < config.minProfitPerRideBrl && perHour < config.targetPerHourBrl -> SemaphoreGrade.MEDIA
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

    /**
     * Avalia uma oferta contra um robô específico. Retorna true se a oferta
     * passar em TODAS as validações daquele robô.
     */
    /** Resultado da avaliação por robô: inclui ID do robô para rastreabilidade. */
    private fun evaluateRobot(
        robot: RobotConfig,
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
        config: RideEvaluationConfig,
        platformId: String
    ): Triple<Boolean, String, String?> {
        val ruleLabel = robot.name
        if (robot.requireExactCardRead && !dataConsistent) {
            return Triple(false, "[$ruleLabel] Recusada: leitura do card não confere com o R$/km mostrado na plataforma.", robot.id)
        }
        val totalKm = offer.tripDistanceKm + offer.pickupDistanceKm
        if (totalKm < 1.0) {
            return Triple(false, "[$ruleLabel] Recusada: distância lida incompleta (menos de 1 km).", robot.id)
        }
        // Embarque não lido ainda (card demorou a carregar): não recusa por isso.
        // O filtro de embarque distante só dispara quando o valor foi lido (linhas abaixo).
        if (robot.requireCompleteOfferData && dataQuality == EvaluationDataQuality.INCOMPLETA) {
            return Triple(false, "[$ruleLabel] Recusada: dados da oferta incompletos.", robot.id)
        }
        if (robot.blockBadNeighborhood && destinationRisk == NeighborhoodRisk.RUIM) {
            val label = destinationName.ifBlank { "destino" }
            return Triple(false, "[$ruleLabel] Recusada pelo robô: bairro \"$label\" classificado como RUIM.", robot.id)
        }
        if (robot.blockUnknownNeighborhood && destinationRisk == NeighborhoodRisk.DESCONHECIDO) {
            return Triple(false, "[$ruleLabel] Recusada pelo robô: bairro de destino não mapeado.", robot.id)
        }
        val rating = offer.passengerRating
        if (robot.minPassengerRating > 0.0 && rating != null && rating < robot.minPassengerRating) {
            return Triple(false, "[$ruleLabel] Recusada: nota do passageiro ${"%.2f".format(rating)} abaixo do mínimo (${"%.2f".format(robot.minPassengerRating)}).", robot.id)
        }
        if (offer.fareBrl < robot.minFareBrl) {
            return Triple(false, "[$ruleLabel] Recusada: valor R$ ${"%.2f".format(offer.fareBrl)} abaixo do mínimo (R$ ${"%.2f".format(robot.minFareBrl)}).", robot.id)
        }
        // Distância máxima da viagem deste perfil (sem o embarque). Igual
        // ao teto passa; teto inválido/ausente não limita.
        val maxTripKm = RobotProfiles.normalizeMaxTripKm(robot.maxTripKm)
        if (maxTripKm != null && offer.tripDistanceKm > maxTripKm) {
            val ptBr = Locale("pt", "BR")
            return Triple(
                false,
                "[$ruleLabel] Recusada: viagem de " +
                    "${"%.1f".format(ptBr, offer.tripDistanceKm)} km acima do máximo " +
                    "deste perfil (${"%.1f".format(ptBr, maxTripKm)} km).",
                robot.id
            )
        }

        // Precedência da regra global da plataforma: perfil com vínculo
        // explícito a esta plataforma ignora a regra global dela (as
        // regras do perfil são a decisão do motorista para aquela
        // plataforma). Perfil genérico continua sujeito à regra global,
        // como antes dos múltiplos perfis.
        val explicitlyBound = RobotProfiles.normalizePlatformIds(robot.platformIds)
            .isNotEmpty()
        val platformFilter = if (explicitlyBound) {
            null
        } else {
            config.platformRobotFilters.entries
                .firstOrNull { (key, _) ->
                    RobotProfiles.normalizePlatformId(key) == platformId
                }
                ?.value
                ?.takeIf { it.enabled }
        }
        val custom = platformFilter != null || robot.useCustomFilters
        val effMinPerKm = platformFilter?.minPerKmBrl
            ?: if (robot.useCustomFilters) robot.customMinPerKmBrl else robot.minPerKmBrl
        val effMinPerHour = if (robot.useCustomFilters) robot.customMinPerHourBrl else robot.minPerHourBrl
        val effMinProfit = platformFilter?.minProfitBrl
            ?: if (robot.useCustomFilters) robot.customMinProfitBrl else robot.minProfitBrl
        val effMaxPickupKm = platformFilter?.maxPickupKm
            ?: if (robot.useCustomFilters) robot.customMaxPickupKm else robot.maxPickupKm
        val effMaxPickupMinutes = platformFilter?.maxPickupMinutes
            ?: if (robot.useCustomFilters) robot.customMaxPickupMinutes else robot.maxPickupMinutes
        val checkPickup = custom || config.enforcePickupLimits

        if (checkPickup && offer.pickupDistanceKm > effMaxPickupKm) {
            return Triple(false, "[$ruleLabel] Recusada: ${"%.1f".format(offer.pickupDistanceKm)} km de deslocamento (limite ${"%.1f".format(effMaxPickupKm)} km).", robot.id)
        }
        if (checkPickup && effMaxPickupMinutes > 0 && pickupMinutes > effMaxPickupMinutes) {
            return Triple(false, "[$ruleLabel] Recusada: embarque estimado em $pickupMinutes min (limite $effMaxPickupMinutes min).", robot.id)
        }
        if (grossPerKm <= 0.0 || grossPerKm < effMinPerKm) {
            return Triple(false, "[$ruleLabel] Recusada: R$/km total (${"%.2f".format(grossPerKm)}) abaixo do mínimo (${"%.2f".format(effMinPerKm)}).", robot.id)
        }
        if (netPerHour <= 0.0 || netPerHour < effMinPerHour) {
            return Triple(false, "[$ruleLabel] Recusada: lucro/h (${"%.0f".format(netPerHour)}) abaixo do mínimo (${"%.0f".format(effMinPerHour)}).", robot.id)
        }
        if (effMinProfit > 0.0 && netProfit < effMinProfit) {
            return Triple(false, "[$ruleLabel] Recusada: lucro estimado (${"%.2f".format(netProfit)}) abaixo do mínimo por corrida (${"%.2f".format(effMinProfit)}).", robot.id)
        }
        // Nota mínima (Fases D+E). Precedência igual à dos limites numéricos:
        // regra da plataforma (se ligada) substitui a nota mínima do robô;
        // os limites mais rígidos não têm nota própria, então a do robô
        // continua valendo com eles. Sem trava (null e sem regra de
        // plataforma) nada muda. A ordem do enum é crescente de qualidade
        // (CATASTROFE < RUIM < MEDIA < BOA < OTIMA < EXTRAORDINARIA).
        val platformMinGrade = platformFilter?.minGrade
        val effectiveMinGrade = platformMinGrade ?: robot.minAcceptGrade
        if (effectiveMinGrade != null && grade.ordinal < effectiveMinGrade.ordinal) {
            val reason = if (platformMinGrade != null) {
                "[$ruleLabel] Recusada: nota ${grade.label} abaixo do mínimo da regra desta plataforma (${effectiveMinGrade.label})."
            } else {
                "[$ruleLabel] Recusada: nota ${grade.label} abaixo do mínimo deste robô (${effectiveMinGrade.label})."
            }
            return Triple(false, reason, robot.id)
        }
        val pickupInfo = if (offer.pickupDistanceKm > 0.0) {
            ", deslocamento ${"%.1f".format(offer.pickupDistanceKm)} km (máx ${"%.1f".format(effMaxPickupKm)})"
        } else {
            ""
        }
        return Triple(true, "[$ruleLabel] Aprovada: ${grade.label}, R$/km ${"%.2f".format(grossPerKm)} (mín ${"%.2f".format(effMinPerKm)}), lucro/h ${"%.0f".format(netPerHour)} (mín ${"%.0f".format(effMinPerHour)}), lucro R$ ${"%.2f".format(netProfit)} (mín ${"%.2f".format(effMinProfit)})$pickupInfo.", robot.id)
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
    ): Triple<Boolean, String, String?> {
        if (!config.autoAcceptEnabled) {
            return Triple(false, "Robô de aceite automático desativado.", null)
        }

        val enabledRobots = config.enabledRobots
        if (enabledRobots.isEmpty()) {
            return Triple(false, "Nenhum robô habilitado para aceite automático.", null)
        }

        // OR entre perfis: basta UM perfil ligado e elegível para esta
        // plataforma aprovar. Perfil vinculado a outra plataforma nem
        // entra na avaliação nem polui o motivo da recusa.
        val platformId = RobotProfiles.offerPlatformId(offer)
        val eligibleRobots = enabledRobots.filter {
            RobotProfiles.isEligibleFor(it, platformId)
        }
        if (eligibleRobots.isEmpty()) {
            return Triple(
                false,
                "Nenhum perfil de robô ligado vale para ${offer.platform.displayName}.",
                null
            )
        }

        val rejectionReasons = mutableListOf<String>()

        for (robot in eligibleRobots) {
            val result = evaluateRobot(
                robot = robot,
                offer = offer,
                grossPerKm = grossPerKm,
                netPerHour = netPerHour,
                netProfit = netProfit,
                pickupMinutes = pickupMinutes,
                grade = grade,
                destinationRisk = destinationRisk,
                destinationName = destinationName,
                dataConsistent = dataConsistent,
                dataQuality = dataQuality,
                config = config,
                platformId = platformId
            )
            if (result.first) {
                return Triple(result.first, result.second, result.third)
            }
            rejectionReasons.add(result.second)
        }

        // Nenhum robô aprovou: retorna todos os motivos
        return Triple(false, rejectionReasons.joinToString(" | "), null)
    }
}
