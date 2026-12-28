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
    val reason: String,
    /** ID do robô que processou esta ação (robot_short, robot_long, etc). Útil para debug com múltiplos robôs. */
    val robotId: String? = null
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
    /**
     * true enquanto o próprio RodaNorte está em primeiro plano (MainActivity
     * resumed). A bolha flutuante se esconde nesse caso: dentro do app ela só
     * tampa o cabeçalho e o toque nela ligaria o auto-aceite sem querer.
     * Nasce false para o processo que sobe em segundo plano (acessibilidade)
     * já mostrar a bolha sobre os outros apps.
     */
    val ownAppInForeground: Boolean = false,
    /** Google Maps em primeiro plano (ou usado há pouco) = motorista em trânsito. */
    val mapsForeground: Boolean = false,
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
data class RobotLockSnapshot(
    val platformId: String,
    val platformName: String,
    val originText: String,
    val destinationText: String,
    val lockedAtMillis: Long
)

object RobotRuntimeController {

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

    /** Fotografia persistível da trava, para sobreviver a reinício do serviço/app. */
    fun snapshotLock(): RobotLockSnapshot? {
        val current = _state.value
        if (!current.isHardLocked) return null
        return RobotLockSnapshot(
            platformId = current.lockedPlatformId.orEmpty(),
            platformName = current.lockedPlatformName.orEmpty(),
            originText = current.lockedOriginText,
            destinationText = current.lockedDestinationText,
            lockedAtMillis = current.lockedAtMillis ?: System.currentTimeMillis()
        )
    }

    /** Restaura a trava salva antes de o serviço começar a processar ofertas. */
    fun restoreLock(snapshot: RobotLockSnapshot?) {
        if (snapshot == null) return
        _state.update { curr ->
            if (curr.isHardLocked) {
                curr
            } else {
                val restored = RobotCaptureEvent(
                    id = eventIdSeq.getAndIncrement(),
                    timestampMillis = System.currentTimeMillis(),
                    platformName = snapshot.platformName.ifBlank { "Robô" },
                    fareBrl = 0.0,
                    totalKm = 0.0,
                    durationMinutes = 0,
                    etaEstimated = false,
                    action = "TRAVADO_RESTAURADO",
                    reason = "Trava restaurada após reinício (${snapshot.lockedAtMillis})."
                )
                curr.copy(
                    isHardLocked = true,
                    lockedPlatformId = snapshot.platformId,
                    lockedPlatformName = snapshot.platformName,
                    lockedAtMillis = snapshot.lockedAtMillis,
                    lockedOriginText = snapshot.originText,
                    lockedDestinationText = snapshot.destinationText,
                    pendingOfferRideId = null,
                    pendingOfferSummary = null,
                    captureEvents = (listOf(restored) + curr.captureEvents).take(MAX_RING_EVENTS)
                )
            }
        }
    }

    fun setFloatingBubbleAttached(attached: Boolean) {
        _state.update { it.copy(floatingBubbleAttached = attached) }
    }

    /**
     * Marca o próprio app em primeiro plano/segundo plano (MainActivity
     * onResume/onPause). Só afeta a visibilidade da bolha flutuante: não
     * mexe em preferência salva nem no auto-aceite.
     */
    fun setOwnAppInForeground(foreground: Boolean) {
        _state.update { curr ->
            if (curr.ownAppInForeground == foreground) curr
            else curr.copy(ownAppInForeground = foreground)
        }
    }

    /** Atualiza o indicador de navegação exibido na bolha do robô. */
    fun setMapsForeground(active: Boolean) {
        _state.update { curr ->
            if (curr.mapsForeground == active) curr else curr.copy(mapsForeground = active)
        }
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
        robotId: String? = null,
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
                reason = reason,
                robotId = robotId
            )
            curr.copy(
                totalOffersSeenToday = curr.totalOffersSeenToday + if (action == "BLOQUEADA_GATE") 0 else 1,
                totalAutoAcceptedToday = curr.totalAutoAcceptedToday + if (action == "AUTO_ACEITA") 1 else 0,
                totalBlockedByGatesToday = curr.totalBlockedByGatesToday + if (action == "BLOQUEADA_GATE") 1 else 0,
                captureEvents = (listOf(event) + curr.captureEvents).take(MAX_RING_EVENTS)
            )
        }
    }

    /** Restaura o log salvo (DataStore) na abertura do app, se ainda vazio. */
    fun restoreEvents(events: List<RobotCaptureEvent>) {
        if (events.isEmpty()) return
        val maxId = events.maxOf { it.id }
        var cur = eventIdSeq.get()
        while (maxId + 1 > cur && !eventIdSeq.compareAndSet(cur, maxId + 1)) {
            cur = eventIdSeq.get()
        }
        _state.update { curr ->
            if (curr.captureEvents.isNotEmpty()) {
                curr
            } else {
                val restored = events.take(MAX_RING_EVENTS)
                curr.copy(
                    captureEvents = restored,
                    totalOffersSeenToday = restored.count { it.action != "BLOQUEADA_GATE" },
                    totalAutoAcceptedToday = restored.count { it.action == "AUTO_ACEITA" },
                    totalBlockedByGatesToday = restored.count { it.action == "BLOQUEADA_GATE" }
                )
            }
        }
    }

    /** Limpa o log visível (o histórico salvo é limpo pelo ViewModel). */
    fun clearEvents() {
        _state.update {
            it.copy(
                captureEvents = emptyList(),
                totalOffersSeenToday = 0,
                totalAutoAcceptedToday = 0,
                totalBlockedByGatesToday = 0
            )
        }
    }

    const val MAX_RING_EVENTS = 250
}
