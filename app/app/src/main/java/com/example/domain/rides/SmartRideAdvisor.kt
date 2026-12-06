package com.example.domain.rides

import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform

data class SmartRideBaseline(
    val sampleSize: Int,
    val avgPerKm: Double,
    val avgPerHour: Double,
    val shortPerKm: Double = avgPerKm,
    val shortPerHour: Double = avgPerHour,
    val longPerKm: Double = avgPerKm,
    val longPerHour: Double = avgPerHour,
    val shortMaxKm: Double = 5.0,
    val longMinKm: Double = 15.0,
    val last7DayPerKm: Double? = null,
    val last7DaySamples: Int = 0
) {
}

data class SmartRideMetrics(
    val totalKm: Double,
    val totalMinutes: Int,
    val perKm: Double,
    val perHour: Double,
    val perMinute: Double,
    val absoluteGrade: SemaphoreGrade,
    val grade: SemaphoreGrade,
    val baseline: SmartRideBaseline?,
    val relativePerKm: Double?,
    val relativePerHour: Double?
)

/**
 * Compara a oferta com as últimas 30 corridas lidas. A nota do semáforo
 * continua usando os limites absolutos; o comparativo só ajusta um degrau
 * quando a oferta está claramente acima/abaixo do que a região vem pagando.
 */
object SmartRideAdvisor {

    private const val DEFAULT_WINDOW = 30
    private const val MIN_BASELINE_SAMPLES = 3
    private const val DEFAULT_REF_KM = 2.00
    private const val DEFAULT_REF_HOUR = 50.0
    private const val SHORT_MAX_KM = 5.0
    private const val LONG_MIN_KM = 15.0
    private val engine = RideEvaluationEngine()

    fun totalKm(ride: RideEntity): Double =
        (ride.distanceKm + ride.pickupDistanceKm).coerceAtLeast(0.0)

    /**
     * O parser já soma embarque + viagem em durationMinutes. Não somar o
     * embarque de novo; isso era o que fazia o R$/h da lista divergir do card.
     */
    fun totalMinutes(ride: RideEntity): Int =
        ride.durationMinutes.coerceAtLeast(1)

    fun baseline(
        rides: List<RideEntity>,
        window: Int = DEFAULT_WINDOW,
        shortMaxKm: Double = SHORT_MAX_KM,
        longMinKm: Double = LONG_MIN_KM,
        nowMillis: Long = System.currentTimeMillis()
    ): SmartRideBaseline? {
        val shortLimit = shortMaxKm.coerceIn(0.1, 50.0)
        val longLimit = longMinKm.coerceAtLeast(shortLimit + 0.1)
        val sevenDayStart = nowMillis - 7L * 24L * 60L * 60L * 1000L
        val sevenDayValid = rides.asSequence()
            .filter { it.grossAmount > 0.0 && totalKm(it) > 0.0 }
            .filter { it.timestampMillis >= sevenDayStart }
            .filter { totalMinutes(it) > 0 }
            .toList()
        val sevenDayPerKm = if (sevenDayValid.isNotEmpty()) {
            sevenDayValid.sumOf { it.grossAmount / totalKm(it) } / sevenDayValid.size
        } else {
            null
        }
        val valid = rides.asSequence()
            .filter { it.grossAmount > 0.0 }
            .filter { totalKm(it) > 0.0 }
            .sortedByDescending { it.timestampMillis }
            .take(window)
            .filter { totalMinutes(it) > 0 }
            .toList()
        if (valid.size < MIN_BASELINE_SAMPLES) return null
        fun perKm(ride: RideEntity): Double = ride.grossAmount / totalKm(ride)
        fun perHour(ride: RideEntity): Double =
            ride.grossAmount / (totalMinutes(ride) / 60.0)
        val avgPerKm = valid.sumOf(::perKm) / valid.size
        val avgPerHour = valid.sumOf(::perHour) / valid.size
        val short = valid.filter { totalKm(it) <= shortLimit }
        val long = valid.filter { totalKm(it) >= longLimit }
        val shortPerKm = if (short.size >= MIN_BASELINE_SAMPLES) {
            short.sumOf(::perKm) / short.size
        } else {
            avgPerKm
        }
        val shortPerHour = if (short.size >= MIN_BASELINE_SAMPLES) {
            short.sumOf(::perHour) / short.size
        } else {
            avgPerHour
        }
        val longPerKm = if (long.size >= MIN_BASELINE_SAMPLES) {
            long.sumOf(::perKm) / long.size
        } else {
            avgPerKm
        }
        val longPerHour = if (long.size >= MIN_BASELINE_SAMPLES) {
            long.sumOf(::perHour) / long.size
        } else {
            avgPerHour
        }
        return SmartRideBaseline(
            sampleSize = valid.size,
            avgPerKm = avgPerKm,
            avgPerHour = avgPerHour,
            shortPerKm = shortPerKm,
            shortPerHour = shortPerHour,
            longPerKm = longPerKm,
            longPerHour = longPerHour,
            shortMaxKm = shortLimit,
            longMinKm = longLimit,
            last7DayPerKm = sevenDayPerKm,
            last7DaySamples = sevenDayValid.size
        )
    }

    /**
     * Referência efetiva da oferta: usa os valores fixos configurados (como o
     * RodaPro) quando eles existem; senão cai na média curta/longa do
     * histórico. Faixas também vêm da configuração.
     */
    fun referenceFor(
        config: RideEvaluationConfig,
        baseline: SmartRideBaseline?,
        totalKm: Double
    ): Pair<Double, Double> {
        val shortLimit = config.shortMaxKm.coerceIn(0.1, 50.0)
        val longLimit = config.longMinKm.coerceAtLeast(shortLimit + 0.1)
        val shortKm = config.shortReferencePerKm.takeIf { it > 0.0 }
            ?: baseline?.shortPerKm?.takeIf { it > 0.0 }
            ?: DEFAULT_REF_KM
        val shortHour = config.shortReferencePerHour.takeIf { it > 0.0 }
            ?: baseline?.shortPerHour?.takeIf { it > 0.0 }
            ?: DEFAULT_REF_HOUR
        val longKm = config.longReferencePerKm.takeIf { it > 0.0 }
            ?: baseline?.longPerKm?.takeIf { it > 0.0 }
            ?: DEFAULT_REF_KM
        val longHour = config.longReferencePerHour.takeIf { it > 0.0 }
            ?: baseline?.longPerHour?.takeIf { it > 0.0 }
            ?: DEFAULT_REF_HOUR
        return when {
            totalKm <= shortLimit -> shortKm to shortHour
            totalKm >= longLimit -> longKm to longHour
            else -> {
                val span = (longLimit - shortLimit).coerceAtLeast(0.001)
                val t = ((totalKm - shortLimit) / span).coerceIn(0.0, 1.0)
                (shortKm + (longKm - shortKm) * t) to
                    (shortHour + (longHour - shortHour) * t)
            }
        }
    }

    fun isUberOr99(platform: String): Boolean {
        val normalized = platform.trim().uppercase()
        return normalized == "UBER" ||
            normalized == "NINE_NINE" ||
            normalized == "99" ||
            normalized.contains("UBER") ||
            normalized.contains("99")
    }

    /**
     * Referência do modo automático: Uber/99 usam a média dos últimos 7 dias;
     * os demais usam o piso fixo de R$ 2,00/km e R$ 50,00/h.
     */
    fun automaticReferenceFor(
        platform: String,
        baseline: SmartRideBaseline?
    ): Pair<Double, Double> {
        val sevenDay = baseline?.last7DayPerKm
        if (isUberOr99(platform) &&
            baseline != null &&
            baseline.last7DaySamples >= MIN_BASELINE_SAMPLES &&
            sevenDay != null &&
            sevenDay > 0.0
        ) {
            return sevenDay to DEFAULT_REF_HOUR
        }
        return DEFAULT_REF_KM to DEFAULT_REF_HOUR
    }

    fun metrics(
        ride: RideEntity,
        config: RideEvaluationConfig,
        baseline: SmartRideBaseline?
    ): SmartRideMetrics {
        val km = totalKm(ride)
        val minutes = totalMinutes(ride)
        val perKm = if (km > 0.0) ride.grossAmount / km else 0.0
        val perHour = if (minutes > 0) ride.grossAmount / (minutes / 60.0) else 0.0
        val perMinute = if (minutes > 0) ride.grossAmount / minutes else 0.0
        val marginPct = if (ride.grossAmount > 0.0) {
            (ride.estimatedNetProfitBrl / ride.grossAmount) * 100.0
        } else {
            0.0
        }
        val risk = runCatching { NeighborhoodRisk.valueOf(ride.destinationRisk) }
            .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
        val base = engine.gradeFor(
            perKm = perKm,
            perHour = perHour,
            totalMinutes = minutes,
            marginPct = marginPct,
            netProfit = ride.estimatedNetProfitBrl,
            config = config
        )
        val absolute = when {
            risk == NeighborhoodRisk.RUIM -> SemaphoreGrade.RUIM
            ride.pickupDistanceKm > config.robotMaxPickupKm * 2 -> SemaphoreGrade.RUIM
            ride.pickupDistanceKm > config.robotMaxPickupKm -> SemaphoreGrade.MEDIA
            else -> base
        }

        // Referência dinâmica: média das últimas 30 corridas, ajustada por
        // distância (curta paga mais por km, longa paga menos). Valores fixos
        // configurados têm prioridade, como no RodaPro. Sem histórico, usa a
        // referência fixa de mercado: R$ 2,00/km e R$ 50,00/h.
        val reference = when (config.evaluationCriterion) {
            EvaluationCriterion.AUTOMATIC ->
                automaticReferenceFor(ride.platform, baseline)
            EvaluationCriterion.PROFIT_REFERENCE ->
                engine.profitReferenceFor(
                    config = config,
                    costBrl = ride.estimatedCostBrl,
                    totalKm = km,
                    totalMinutes = minutes
                ) ?: referenceFor(config, baseline, km)
            else -> referenceFor(config, baseline, km)
        }
        val referenceKm = reference.first.takeIf { it > 0.0 } ?: DEFAULT_REF_KM
        val referenceHour = reference.second.takeIf { it > 0.0 } ?: DEFAULT_REF_HOUR
        val relativeKm = if (referenceKm > 0.0) perKm / referenceKm else null
        val relativeHour = if (referenceHour > 0.0) perHour / referenceHour else null
        val referenceGrade = when (config.evaluationCriterion) {
            EvaluationCriterion.PER_KM ->
                relativeKm?.let(engine::gradeByRatio) ?: absolute
            EvaluationCriterion.PER_HOUR ->
                relativeHour?.let(engine::gradeByRatio) ?: absolute
            EvaluationCriterion.NET_PROFIT -> absolute
            EvaluationCriterion.AUTOMATIC ->
                engine.gradeAutomatic(
                    perKm = perKm,
                    perHour = perHour,
                    referencePerKm = referenceKm,
                    referencePerHour = referenceHour,
                    platform = runCatching { RidePlatform.valueOf(ride.platform) }
                        .getOrDefault(RidePlatform.OUTRA)
                )
            EvaluationCriterion.MINIMUM_PER_KM ->
                if (config.robotMinPerKmBrl > 0.0) {
                    engine.gradeByRatio(perKm / config.robotMinPerKmBrl)
                } else {
                    absolute
                }
            EvaluationCriterion.PROFIT_REFERENCE ->
                engine.gradeByReference(perKm, perHour, referenceKm, referenceHour)
        }
        val finalGrade = when {
            risk == NeighborhoodRisk.RUIM -> SemaphoreGrade.RUIM
            ride.pickupDistanceKm > config.robotMaxPickupKm * 2 -> SemaphoreGrade.RUIM
            ride.pickupDistanceKm > config.robotMaxPickupKm ->
                worse(referenceGrade, SemaphoreGrade.MEDIA)
            else -> referenceGrade
        }
        return SmartRideMetrics(
            totalKm = km,
            totalMinutes = minutes,
            perKm = perKm,
            perHour = perHour,
            perMinute = perMinute,
            absoluteGrade = absolute,
            grade = finalGrade,
            baseline = baseline,
            relativePerKm = relativeKm,
            relativePerHour = relativeHour
        )
    }

    private fun worse(a: SemaphoreGrade, b: SemaphoreGrade): SemaphoreGrade =
        if (engine.severity(a) >= engine.severity(b)) a else b
}
