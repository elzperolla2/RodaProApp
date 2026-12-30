package com.example.domain.rides

import com.example.core.time.RodaTime
import com.example.data.local.RideEntity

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
    val relativePerHour: Double?,
    val score: Int = 0,
    val reason: String = "",
    val netProfitBrl: Double = 0.0,
    val classification: RideClassification? = null
)

/**
 * Compara a oferta com as últimas 30 corridas lidas. A nota do semáforo
 * continua usando os limites absolutos; o comparativo só ajusta um degrau
 * quando a oferta está claramente acima/abaixo do que a região vem pagando.
 */
object SmartRideAdvisor {

    private const val DEFAULT_WINDOW = 30
    private const val DEFAULT_CALENDAR_DAYS = 30
    private const val MIN_BASELINE_SAMPLES = 3
    private const val DEFAULT_REF_KM = 2.00
    private const val DEFAULT_REF_HOUR = 50.0
    private const val SHORT_MAX_KM = 5.0
    private const val LONG_MIN_KM = 15.0
    const val MIN_COMPLETE_TRIP_KM = 0.1
    const val MIN_COMPLETE_TOTAL_KM = 0.2
    const val MAX_PLAUSIBLE_PER_KM_BRL = 25.0
    private val engine = RideEvaluationEngine()

    fun totalKm(ride: RideEntity): Double =
        (ride.distanceKm.coerceAtLeast(0.0) + ride.pickupDistanceKm.coerceAtLeast(0.0))

    /**
     * Indica se a corrida/oferta tem dados completos e plausíveis para entrar em médias,
     * rankings, sparklines e heatmaps (mantendo-a visível na lista do motorista).
     */
    fun isCompleteForStats(ride: RideEntity): Boolean {
        if (!ride.grossAmount.isFinite() || ride.grossAmount <= 0.0) return false
        if (!ride.distanceKm.isFinite() || ride.distanceKm < MIN_COMPLETE_TRIP_KM) return false
        val km = totalKm(ride)
        if (!km.isFinite() || km < MIN_COMPLETE_TOTAL_KM) return false
        val perKm = ride.grossAmount / km
        if (!perKm.isFinite() || perKm > MAX_PLAUSIBLE_PER_KM_BRL) return false
        return true
    }

    /**
     * O parser já soma embarque + viagem em durationMinutes. Não somar o
     * embarque de novo; não forçar 0 -> 1 minuto para não distorcer R$/h.
     */
    fun totalMinutes(ride: RideEntity): Int =
        ride.durationMinutes.coerceAtLeast(0)

    private fun weightedPerKm(rides: List<RideEntity>): Double {
        val sumGross = rides.sumOf { it.grossAmount }
        val sumKm = rides.sumOf(::totalKm)
        return if (sumKm >= MIN_COMPLETE_TOTAL_KM) sumGross / sumKm else 0.0
    }

    private fun weightedPerHour(rides: List<RideEntity>): Double {
        val timed = rides.filter { totalMinutes(it) > 0 }
        if (timed.isEmpty()) return 0.0
        val sumGross = timed.sumOf { it.grossAmount }
        val sumHours = timed.sumOf { totalMinutes(it) } / 60.0
        return if (sumHours > 0.0) sumGross / sumHours else 0.0
    }

    fun baseline(
        rides: List<RideEntity>,
        window: Int = DEFAULT_WINDOW,
        shortMaxKm: Double = SHORT_MAX_KM,
        longMinKm: Double = LONG_MIN_KM,
        nowMillis: Long = System.currentTimeMillis()
    ): SmartRideBaseline? {
        val shortLimit = shortMaxKm.coerceIn(0.1, 50.0)
        val longLimit = longMinKm.coerceAtLeast(shortLimit + 0.1)
        val completeRides = rides.filter(::isCompleteForStats)

        val sevenDayStart = RodaTime.rollingDaysStartMillis(7, nowMillis)
        val sevenDayValid = completeRides.filter { it.timestampMillis >= sevenDayStart }
        val sevenDayPerKm = weightedPerKm(sevenDayValid).takeIf { sevenDayValid.isNotEmpty() && it > 0.0 }

        val thirtyDayStart = RodaTime.rollingDaysStartMillis(DEFAULT_CALENDAR_DAYS, nowMillis)
        val valid = completeRides
            .filter { it.timestampMillis >= thirtyDayStart }
            .sortedByDescending { it.timestampMillis }
            .let { list -> if (window != DEFAULT_WINDOW && window > 0) list.take(window) else list }
        if (valid.size < MIN_BASELINE_SAMPLES) return null

        val avgPerKm = weightedPerKm(valid)
        val avgPerHour = weightedPerHour(valid)
        if (avgPerKm <= 0.0) return null

        val short = valid.filter { totalKm(it) <= shortLimit }
        val long = valid.filter { totalKm(it) >= longLimit }
        val shortPerKm = if (short.size >= MIN_BASELINE_SAMPLES) weightedPerKm(short) else avgPerKm
        val shortPerHour = if (short.count { totalMinutes(it) > 0 } >= MIN_BASELINE_SAMPLES) {
            weightedPerHour(short)
        } else {
            avgPerHour
        }
        val longPerKm = if (long.size >= MIN_BASELINE_SAMPLES) weightedPerKm(long) else avgPerKm
        val longPerHour = if (long.count { totalMinutes(it) > 0 } >= MIN_BASELINE_SAMPLES) {
            weightedPerHour(long)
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
        // Fonte única: o mesmo classificador da oferta ao vivo.
        val classification = engine.classifyStoredRide(ride, config)
        val absolute = classification.grade

        // Referência dinâmica mantida apenas para o comparativo visual da
        // lista; ela não decide mais a nota.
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
        return SmartRideMetrics(
            totalKm = km,
            totalMinutes = minutes,
            perKm = perKm,
            perHour = perHour,
            perMinute = perMinute,
            absoluteGrade = absolute,
            grade = classification.grade,
            baseline = baseline,
            relativePerKm = relativeKm,
            relativePerHour = relativeHour,
            score = classification.score,
            reason = classification.reason,
            netProfitBrl = ride.estimatedNetProfitBrl,
            classification = classification
        )
    }
}
