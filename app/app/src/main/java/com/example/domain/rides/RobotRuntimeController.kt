package com.example.domain.rides

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class RobotCaptureEvent(
    val id: Long,
    val timestampMillis: Long,
    val platformName: String,
    val fareBrl: Double,
    val totalKm: Double,
    val durationMinutes: Int,
    val etaEstimated: Boolean,
    val action: String,
    val reason: String
)

data class RobotRuntimeState(
    val isHardLocked: Boolean = false,
    val lockedPlatformId: String? = null,
    val lockedPlatformName: String? = null,
    val lockedAtMillis: Long? = null,
    val lockedOriginText: String = "",
    val lockedDestinationText: String = "",
    val pendingOfferRideId: Long? = null,
    val pendingOfferSummary: String? = null,
    val floatingBubbleAttached: Boolean = false,
    val totalOffersSeenToday: Int = 0,
    val totalAutoAcceptedToday: Int = 0,
    val totalBlockedByGatesToday: Int = 0,
    val captureEvents: List<RobotCaptureEvent> = emptyList()
)

/**
 * Controlador de runtime do robô com Hard-Lock pós-aceite (padrão RodaPro).
 *
 * Invariante:
 * - [beginRide] trava o robô após qualquer aceite (automático ou manual detectado).
 * - [endRide] é propositalmente um NO-OP: trocas de tela jamais destravam o robô sozinhas.
 * - Somente [forceUnlock] (ação explícita do motorista no botão flutuante vermelho ou UI) destrava.
 */
class RobotRuntimeController {

    private val eventIdSeq = AtomicLong(1L)
    private val _state = MutableStateFlow(RobotRuntimeState())
    val state: StateFlow<RobotRuntimeState> = _state.asStateFlow()

    fun beginRide(
        platformId: String,
        platformName: String,
        fareBrl: Double? = null,
        originText: String = "",
        destinationText: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ) {
        _state.update { curr ->
            val fareTxt = fareBrl?.let { "R$ ${"%.2f".format(it).replace('.', ',')}" } ?: "Corrida"
            val lockEvent = RobotCaptureEvent(
                id = eventIdSeq.getAndIncrement(),
                timestampMillis = nowMillis,
                platformName = platformName,
                fareBrl = fareBrl ?: 0.0,
                totalKm = 0.0,
                durationMinutes = 0,
                etaEstimated = false,
                action = "TRAVADO",
                reason = "Hard-lock ativado ($fareTxt em $platformName). Destrave manual obrigatório."
            )
            curr.copy(
                isHardLocked = true,
                lockedPlatformId = platformId,
                lockedPlatformName = platformName,
                lockedAtMillis = nowMillis,
                lockedOriginText = originText,
                lockedDestinationText = destinationText,
                pendingOfferRideId = null,
                pendingOfferSummary = null,
                captureEvents = (listOf(lockEvent) + curr.captureEvents).take(MAX_RING_EVENTS)
            )
        }
    }

    /**
     * NO-OP proposital (regra de segurança RodaPro §5.4 / §16.1):
     * nenhuma transição automática de janela/tela pode destravar o robô.
     */
    fun endRide() = Unit

    fun forceUnlock(
        reason: String = "Destravado manualmente pelo motorista",
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val wasLocked = _state.value.isHardLocked
        _state.update { curr ->
            val unlockEvent = RobotCaptureEvent(
                id = eventIdSeq.getAndIncrement(),
                timestampMillis = nowMillis,
                platformName = curr.lockedPlatformName ?: "Robô",
                fareBrl = 0.0,
                totalKm = 0.0,
                durationMinutes = 0,
                etaEstimated = false,
                action = "DESTRAVADO",
                reason = reason
            )
            curr.copy(
                isHardLocked = false,
                lockedPlatformId = null,
                lockedPlatformName = null,
                lockedAtMillis = null,
                pendingOfferRideId = null,
                pendingOfferSummary = null,
                captureEvents = if (wasLocked) {
                    (listOf(unlockEvent) + curr.captureEvents).take(MAX_RING_EVENTS)
                } else {
                    curr.captureEvents
                }
            )
        }
        return wasLocked
    }

    fun isBlockedByHardLock(): Boolean = _state.value.isHardLocked

    fun setFloatingBubbleAttached(attached: Boolean) {
        _state.update { it.copy(floatingBubbleAttached = attached) }
    }

    fun setPendingOffer(rideId: Long?, summary: String?) {
        _state.update {
            it.copy(
                pendingOfferRideId = rideId,
                pendingOfferSummary = summary
            )
        }
    }

    fun recordCapture(
        platformName: String,
        fareBrl: Double,
        totalKm: Double,
        durationMinutes: Int,
        etaEstimated: Boolean,
        action: String,
        reason: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        _state.update { curr ->
            val event = RobotCaptureEvent(
                id = eventIdSeq.getAndIncrement(),
                timestampMillis = nowMillis,
                platformName = platformName,
                fareBrl = fareBrl,
                totalKm = totalKm,
                durationMinutes = durationMinutes,
                etaEstimated = etaEstimated,
                action = action,
                reason = reason
            )
            curr.copy(
                totalOffersSeenToday = curr.totalOffersSeenToday + if (action == "BLOQUEADA_GATE") 0 else 1,
                totalAutoAcceptedToday = curr.totalAutoAcceptedToday + if (action == "AUTO_ACEITA") 1 else 0,
                totalBlockedByGatesToday = curr.totalBlockedByGatesToday + if (action == "BLOQUEADA_GATE") 1 else 0,
                captureEvents = (listOf(event) + curr.captureEvents).take(MAX_RING_EVENTS)
            )
        }
    }

    companion object {
        const val MAX_RING_EVENTS = 50
    }
}
