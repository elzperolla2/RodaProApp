package com.example.domain.rides

import com.example.data.local.RideEntity

data class SmartRideBaseline(
    val sampleSize: Int,
    val avgPerKm: Double,
    val avgPerHour: Double
)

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
        window: Int = DEFAULT_WINDOW
    ): SmartRideBaseline? {
        val valid = rides.asSequence()
            .filter { it.grossAmount > 0.0 }
            .filter { totalKm(it) > 0.0 }
            .sortedByDescending { it.timestampMillis }
            .take(window)
            .filter { totalMinutes(it) > 0 }
            .toList()
        if (valid.size < MIN_BASELINE_SAMPLES) return null
        val avgPerKm = valid.sumOf { it.grossAmount / totalKm(it) } / valid.size
        val avgPerHour = valid.sumOf {
            it.grossAmount / (totalMinutes(it) / 60.0)
        } / valid.size
        return SmartRideBaseline(
            sampleSize = valid.size,
            avgPerKm = avgPerKm,
            avgPerHour = avgPerHour
        )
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
        val relativeKm = baseline?.takeIf { it.avgPerKm > 0.0 }?.let { perKm / it.avgPerKm }
        val relativeHour = baseline?.takeIf { it.avgPerHour > 0.0 }?.let {
            perHour / it.avgPerHour
        }
        return SmartRideMetrics(
            totalKm = km,
            totalMinutes = minutes,
            perKm = perKm,
            perHour = perHour,
            perMinute = perMinute,
            absoluteGrade = absolute,
            grade = applyBaseline(absolute, relativeKm, relativeHour, baseline),
            baseline = baseline,
            relativePerKm = relativeKm,
            relativePerHour = relativeHour
        )
    }

    private fun applyBaseline(
        grade: SemaphoreGrade,
        relativePerKm: Double?,
        relativePerHour: Double?,
        baseline: SmartRideBaseline?
    ): SemaphoreGrade {
        if (baseline == null || baseline.sampleSize < MIN_BASELINE_SAMPLES) return grade
        val relKm = relativePerKm ?: return grade
        val relHour = relativePerHour ?: return grade
        val average = (relKm + relHour) / 2.0
        return when {
            average >= 1.12 -> better(grade)
            average >= 1.00 && grade == SemaphoreGrade.CATASTROFE -> SemaphoreGrade.RUIM
            average >= 1.00 && grade == SemaphoreGrade.RUIM -> SemaphoreGrade.MEDIA
            average <= 0.82 -> worse(grade)
            else -> grade
        }
    }

    private fun better(grade: SemaphoreGrade): SemaphoreGrade = when (grade) {
        SemaphoreGrade.CATASTROFE -> SemaphoreGrade.RUIM
        SemaphoreGrade.RUIM -> SemaphoreGrade.MEDIA
        SemaphoreGrade.MEDIA -> SemaphoreGrade.BOA
        SemaphoreGrade.BOA -> SemaphoreGrade.OTIMA
        SemaphoreGrade.OTIMA -> SemaphoreGrade.OTIMA
    }

    private fun worse(grade: SemaphoreGrade): SemaphoreGrade = when (grade) {
        SemaphoreGrade.OTIMA -> SemaphoreGrade.BOA
        SemaphoreGrade.BOA -> SemaphoreGrade.MEDIA
        SemaphoreGrade.MEDIA -> SemaphoreGrade.RUIM
        SemaphoreGrade.RUIM -> SemaphoreGrade.CATASTROFE
        SemaphoreGrade.CATASTROFE -> SemaphoreGrade.CATASTROFE
    }
}
