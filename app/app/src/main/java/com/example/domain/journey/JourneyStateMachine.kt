package com.example.domain.journey

import com.example.data.local.JourneyDistanceSource
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.SyncStatus

sealed class JourneyTransitionResult {
    data class Success(val journey: JourneyEntity) : JourneyTransitionResult()
    data class InvalidTransition(val reason: String) : JourneyTransitionResult()
}

/**
 * Finite state machine enforcing valid driver shift transitions:
 * IDLE -> ACTIVE -> PAUSED -> ACTIVE -> FINISHED
 *
 * A PAUSED journey CANNOT be finished directly without resuming to ACTIVE first.
 */
class JourneyStateMachine {

    fun parseStatus(raw: String?): JourneyStatus {
        return raw?.let { runCatching { JourneyStatus.valueOf(it) }.getOrNull() } ?: JourneyStatus.IDLE
    }

    fun startJourney(
        current: JourneyEntity?,
        driverId: String,
        initialOdometerKm: Double,
        dailyFixedCostBrl: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): JourneyTransitionResult {
        val currentStatus = parseStatus(current?.status)
        if (currentStatus == JourneyStatus.ACTIVE || currentStatus == JourneyStatus.PAUSED) {
            return JourneyTransitionResult.InvalidTransition(
                "Já existe uma jornada aberta (${if (currentStatus == JourneyStatus.ACTIVE) "Ativa" else "Pausada"})."
            )
        }
        OdometerInput.validateInitialKm(initialOdometerKm)?.let { reason ->
            return JourneyTransitionResult.InvalidTransition(reason)
        }
        return JourneyTransitionResult.Success(
            JourneyEntity(
                driverId = driverId,
                status = JourneyStatus.ACTIVE.name,
                startOdometerKm = initialOdometerKm,
                startedAtMillis = nowMillis,
                fixedDailyCostBrl = dailyFixedCostBrl.coerceAtLeast(0.0),
                syncStatus = SyncStatus.PENDING_SYNC.name,
                gpsDistanceKm = 0.0,
                distanceSource = JourneyDistanceSource.ODOMETRO.name
            )
        )
    }

    fun pauseJourney(
        current: JourneyEntity?,
        nowMillis: Long = System.currentTimeMillis()
    ): JourneyTransitionResult {
        if (current == null || parseStatus(current.status) != JourneyStatus.ACTIVE) {
            return JourneyTransitionResult.InvalidTransition(
                "Somente uma jornada ativa pode ser pausada."
            )
        }
        return JourneyTransitionResult.Success(
            current.copy(
                status = JourneyStatus.PAUSED.name,
                pausedAtMillis = nowMillis,
                syncStatus = SyncStatus.PENDING_SYNC.name
            )
        )
    }

    fun resumeJourney(
        current: JourneyEntity?,
        nowMillis: Long = System.currentTimeMillis()
    ): JourneyTransitionResult {
        if (current == null || parseStatus(current.status) != JourneyStatus.PAUSED) {
            return JourneyTransitionResult.InvalidTransition(
                "Somente uma jornada pausada pode ser retomada."
            )
        }
        val pausedDuration = current.pausedAtMillis?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L
        return JourneyTransitionResult.Success(
            current.copy(
                status = JourneyStatus.ACTIVE.name,
                pausedAtMillis = null,
                totalPausedMillis = current.totalPausedMillis + pausedDuration,
                syncStatus = SyncStatus.PENDING_SYNC.name
            )
        )
    }

    fun finishJourney(
        current: JourneyEntity?,
        finalOdometerKm: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): JourneyTransitionResult {
        return finishJourneyWithMode(
            current = current,
            useGpsDistance = false,
            manualFinalOdometerKm = finalOdometerKm,
            nowMillis = nowMillis
        )
    }

    fun finishJourneyWithMode(
        current: JourneyEntity?,
        useGpsDistance: Boolean,
        manualFinalOdometerKm: Double?,
        nowMillis: Long = System.currentTimeMillis()
    ): JourneyTransitionResult {
        if (current == null) {
            return JourneyTransitionResult.InvalidTransition("Nenhuma jornada em andamento para encerrar.")
        }
        val status = parseStatus(current.status)
        if (status == JourneyStatus.PAUSED) {
            return JourneyTransitionResult.InvalidTransition(
                "Uma jornada pausada não pode ser encerrada diretamente. Retome a jornada antes de encerrá-la."
            )
        }
        if (status != JourneyStatus.ACTIVE) {
            return JourneyTransitionResult.InvalidTransition(
                "A jornada precisa estar ativa para ser encerrada."
            )
        }

        val resolvedFinalOdometer: Double
        val resolvedDistance: Double
        val source: JourneyDistanceSource

        if (useGpsDistance) {
            resolvedDistance = current.gpsDistanceKm.coerceAtLeast(0.0)
            OdometerInput.validateShiftDistanceKm(resolvedDistance)?.let { reason ->
                return JourneyTransitionResult.InvalidTransition(
                    "$reason Sem GPS confiável, encerre digitando o odômetro final."
                )
            }
            resolvedFinalOdometer = current.startOdometerKm + resolvedDistance
            source = JourneyDistanceSource.GPS_AUTOMATICO
        } else {
            val finalOdo = manualFinalOdometerKm
                ?: return JourneyTransitionResult.InvalidTransition("Informe o odômetro final.")
            if (!finalOdo.isFinite() || finalOdo > OdometerInput.MAX_PLAUSIBLE_ODOMETER_KM) {
                return JourneyTransitionResult.InvalidTransition(
                    "Quilometragem final implausível. Confira o odômetro do veículo."
                )
            }
            if (finalOdo < current.startOdometerKm) {
                return JourneyTransitionResult.InvalidTransition(
                    "A quilometragem final deve ser maior ou igual à inicial (${current.startOdometerKm} km)."
                )
            }
            resolvedFinalOdometer = finalOdo
            resolvedDistance = finalOdo - current.startOdometerKm
            OdometerInput.validateShiftDistanceKm(resolvedDistance)?.let { reason ->
                return JourneyTransitionResult.InvalidTransition(
                    "$reason Você pode corrigir o odômetro inicial em Histórico de Turnos."
                )
            }
            source = JourneyDistanceSource.ODOMETRO
        }

        return JourneyTransitionResult.Success(
            current.copy(
                status = JourneyStatus.FINISHED.name,
                endOdometerKm = resolvedFinalOdometer,
                endedAtMillis = nowMillis,
                distanceKm = resolvedDistance,
                distanceSource = source.name,
                syncStatus = SyncStatus.PENDING_SYNC.name
            )
        )
    }

    /**
     * Corrige os odometros de uma jornada ja encerrada (ex.: turno aberto com km
     * errado). Mantem a jornada no historico, recalcula a distancia e marca para
     * sincronizar de novo.
     */
    fun correctFinishedJourney(
        current: JourneyEntity?,
        startOdometerKm: Double,
        endOdometerKm: Double
    ): JourneyTransitionResult {
        if (current == null) {
            return JourneyTransitionResult.InvalidTransition("Jornada não encontrada.")
        }
        if (parseStatus(current.status) != JourneyStatus.FINISHED) {
            return JourneyTransitionResult.InvalidTransition(
                "Só é possível corrigir uma jornada já encerrada."
            )
        }
        OdometerInput.validateInitialKm(startOdometerKm)?.let { reason ->
            return JourneyTransitionResult.InvalidTransition(reason)
        }
        if (!endOdometerKm.isFinite() ||
            endOdometerKm > OdometerInput.MAX_PLAUSIBLE_ODOMETER_KM
        ) {
            return JourneyTransitionResult.InvalidTransition(
                "Quilometragem final implausível. Confira o odômetro do veículo."
            )
        }
        if (endOdometerKm < startOdometerKm) {
            return JourneyTransitionResult.InvalidTransition(
                "A quilometragem final deve ser maior ou igual à inicial."
            )
        }
        val distance = endOdometerKm - startOdometerKm
        OdometerInput.validateShiftDistanceKm(distance)?.let { reason ->
            return JourneyTransitionResult.InvalidTransition(reason)
        }
        return JourneyTransitionResult.Success(
            current.copy(
                startOdometerKm = startOdometerKm,
                endOdometerKm = endOdometerKm,
                distanceKm = distance,
                distanceSource = JourneyDistanceSource.ODOMETRO.name,
                syncStatus = SyncStatus.PENDING_SYNC.name
            )
        )
    }
}
