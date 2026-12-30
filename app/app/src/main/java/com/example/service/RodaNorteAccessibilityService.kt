package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.AppContainer
import com.example.RodaNorteApp
import com.example.data.local.PrintJob
import com.example.data.local.RidePlatform
import com.example.data.repository.DetectedOfferOutcome
import com.example.core.location.GoogleFirstGeocoder
import com.example.domain.rides.LatLonPoint
import com.example.domain.rides.MapZoneEvaluator
import com.example.domain.rides.OfferGateResult
import com.example.domain.rides.OfferWindowPolicy
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.PlatformSpec
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.RobotRuntimeController
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.TextNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/**
 * Serviço de Acessibilidade padrão RodaPro:
 * - Settle de 650ms antes de ler os nós da tela
 * - Catálogo dinâmico de plataformas (Uber, 99, inDrive, La Move, RápidoCar, Urban66 + cadastradas no painel)
 * - 4 camadas anti-falso-positivo (pós-aceite, inicial/carteira, oferta real, hard-lock)
 * - Dedupe por assinatura (900ms / 60s)
 * - Atuação dupla (ACTION_CLICK + fallback dispatchGesture no centro do botão)
 * - Probe pós-oferta (1000ms / 150s) para detectar aceite manual e acionar Hard-Lock
 */
class RodaNorteAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rideWatchRunnable: Runnable? = null
    /** Recusa automática de oferta durante a navegação, uma por plataforma. */
    private val duringRideRejectRunnables = mutableMapOf<String, Runnable>()
    /** Ultimo instante em que o app de navegação (Maps ou Waze) esteve em primeiro plano. */
    @Volatile
    private var lastMapsForegroundAt: Long = 0L
    /** Qual app de navegação estava em primeiro plano por último (com.google.android.apps.maps ou com.waze). */
    @Volatile
    private var lastNavigationPackage: String = MAPS_PACKAGE

    /** Estado da tela: com o aparelho apagado/bloqueado não há card para ler. */
    private val powerManager: PowerManager? by lazy {
        getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    private val keyguardManager: KeyguardManager? by lazy {
        getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }

    /** Evita rajada de capturas de tela em aparelhos fracos. */
    @Volatile
    private var lastCaptureAtMillis: Long = 0L

    /** Throttle do envio de candidatos (por package, 60s). */
    private val lastCandidateSentAtByPackage = mutableMapOf<String, Long>()

    /** Settle por pacote: ofertas de plataformas diferentes nao se cancelam. */
    private val pendingSettleRunnables = mutableMapOf<String, Runnable>()
    /** Ultimo texto lido por pacote (caso a tela mude antes do settle). */
    private val pendingNodeTexts = mutableMapOf<String, List<String>>()
    /** Quando cada texto de [pendingNodeTexts] foi coletado (fallback com TTL). */
    private val pendingNodeTextsAt = mutableMapOf<String, Long>()
    /**
     * Probes independentes: uma oferta por plataforma pode estar pendente.
     * Copy-on-write porque o serviço lê/escreve a lista em IO e no main thread.
     */
    private val pendingOffers = java.util.concurrent.CopyOnWriteArrayList<PendingOfferProbe>()

    private data class PendingOfferProbe(
        val spec: PlatformSpec,
        val outcome: DetectedOfferOutcome,
        val startedAt: Long,
        val autoAccepted: Boolean = false,
        val timeoutMs: Long = PENDING_TIMEOUT_MS,
        var runnable: Runnable? = null,
        /** ID do robô que processou esta oferta (para logging). */
        val robotId: String? = null
    )

    @Volatile
    private var lastGateBlockedLogAt: Long = 0L

    /** Throttle por plataforma (nao global). */
    private val lastProcessedAtByPlatform = mutableMapOf<String, Long>()
    /**
     * Ultima varredura completa da arvore por package. Eventos de conteudo
     * (mapa, cronometro, animacao) chegam em rajada; sem esse teto cada um
     * custava uma varredura inteira da tela e travava o aparelho.
     */
    private val lastTreeReadAtByPackage = mutableMapOf<String, Long>()
    /**
     * Label do app por package. Resolver o label e IPC do PackageManager e
     * era feito a cada 5 s pelo vigia de fim de corrida — inclusive com o
     * Google Maps em primeiro plano. O label de um app instalado nao muda.
     */
    private val appLabelCache = mutableMapOf<String, String?>()
    /** Dedupe por assinatura de oferta (nao global). */
    private val offerSignatureTimestamps = mutableMapOf<String, Long>()
    private data class ActiveOfferFingerprint(
        val platformId: String,
        val fareBrl: Double,
        val originKey: String,
        val destKey: String,
        val originLen: Int,
        val destLen: Int,
        val tripKm: Double,
        val pickupKm: Double,
        @Volatile var rideId: Long,
        @Volatile var lastSeenAt: Long
    )
    private sealed class OfferEmissionDecision {
        data object Ignore : OfferEmissionDecision()
        data object New : OfferEmissionDecision()
        data class UpdateExisting(val rideId: Long) : OfferEmissionDecision()
    }
    private val activeOfferByPlatform = java.util.concurrent.ConcurrentHashMap<String, ActiveOfferFingerprint>()
    private val enrichedRouteRideIds = java.util.concurrent.ConcurrentHashMap<Long, Boolean>()
    /**
     * Momento do PRIMEIRO evento da rajada atual por pacote: o settle tem
     * teto (SETTLE_MS) contado daqui, nao do ultimo evento. Sem isso a
     * leitura era adiada indefinidamente enquanto o card montava.
     */
    private val firstBurstEventAtByPkg = mutableMapOf<String, Long>()

    /**
     * Timestamps de latencia da oferta em processamento (medicao obrigatoria
     * do fluxo card). Escrito em main e em IO; campos volatile.
     */
    private class OfferPerf(val platformId: String) {
        @Volatile var eventAt = 0L
        @Volatile var detectAt = 0L
        @Volatile var evalAt = 0L
        @Volatile var overlayReqAt = 0L
        @Volatile var cardShownAt = 0L
        fun summary(): String {
            fun d(t: Long) = if (t > 0 && eventAt > 0) "+${t - eventAt}ms" else "—"
            val total = if (cardShownAt > 0 && eventAt > 0) cardShownAt - eventAt else -1
            return "$platformId evt${d(eventAt)} det${d(detectAt)} eval${d(evalAt)} " +
                "req${d(overlayReqAt)} shown${d(cardShownAt)}" +
                if (total >= 0) " TOTAL=${total}ms" else ""
        }
        fun partial(): String {
            fun d(t: Long) = if (t > 0 && eventAt > 0) "+${t - eventAt}ms" else "—"
            return "perf evt${d(eventAt)} det${d(detectAt)} eval${d(evalAt)}"
        }
    }

    @Volatile
    private var adminCaptureAuthorizedCache: Boolean = true

    /**
     * Configuração completa em memória, atualizada pelo collector. Evita uma
     * leitura de DataStore no caminho crítico de cada oferta.
     */
    @Volatile
    private var robotConfigCache: com.example.domain.rides.RideEvaluationConfig? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = application as? RodaNorteApp ?: return
        // Garante o overlay aquecido mesmo quando o serviço de acessibilidade
        // sobe sozinho depois de um reinício do processo.
        if (Settings.canDrawOverlays(this)) {
            RodaNorteOverlayService.warmUp(this)
        }
        scope.launch {
            app.container.overlayRobotConfigStore.configFlow.collect { cfg ->
                adminCaptureAuthorizedCache = cfg.adminScreenCaptureAuthorized
                robotConfigCache = cfg
            }
        }
        // P1: retoma prints que ficaram pendentes (app fechado no meio do
        // envio) e reage à internet voltando. Nada disso toca o caminho
        // crítico do robô.
        app.container.printUploadQueue.kickDrain()
        scope.launch {
            app.container.networkMonitor.isOnline.collect { online ->
                if (online) app.container.printUploadQueue.kickDrain()
            }
        }
    }

    private fun isMonitoredNow(platformId: String): Boolean =
        // Fase C: respeita também as plataformas explicitamente desligadas.
        robotConfigCache?.isPlatformMonitored(platformId) ?: true

    /**
     * Só estes eventos podem anunciar oferta nova. Scroll, foco, hover e
     * clique nunca mudam o card da oferta e custavam uma varredura completa.
     */
    private fun isOfferEventType(type: Int): Boolean = when (type) {
        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
        AccessibilityEvent.TYPE_WINDOWS_CHANGED,
        AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED,
        AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> true
        else -> false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val eventType = event?.eventType ?: return
        val eventPkg = event.packageName?.toString().orEmpty()
        // Eventos do proprio RodaNorte (card do semaforo, bolha, barra de
        // progresso animada) nao trazem oferta. Lia-los disparava uma varredura
        // completa da arvore do app de corrida a cada frame da animacao, o que
        // travava o aparelho justamente com o robo ligado.
        if (eventPkg == packageName) return
        // Tipos que nunca anunciam uma oferta nova (scroll, foco, hover,
        // clique) saem antes de qualquer leitura da arvore.
        if (!isOfferEventType(eventType)) return
        val now = System.currentTimeMillis()
        // Foco do robô: plataformas de corrida e o Google Maps/Waze. Qualquer outro
        // app (Instagram, YouTube, jogos como Clash Royale, bancos, lojas)
        // deixa de ser lido. Antes, app desconhecido caía no caminho de
        // "candidato": varria a árvore, tentava parsear e tirava print a cada
        // R$ na tela — o que travava o aparelho fora do expediente.
        if (eventPkg == MAPS_PACKAGE || eventPkg == WAZE_PACKAGE) {
            lastMapsForegroundAt = now
            lastNavigationPackage = eventPkg
            (application as? RodaNorteApp)?.container?.robotRuntimeController
                ?.setMapsForeground(true)
            return
        }
        if (OfferWindowPolicy.isBlockedPackage(eventPkg)) {
            if (!eventPkg.startsWith("com.android.systemui") &&
                !eventPkg.contains("permissioncontroller") &&
                !eventPkg.contains("inputmethod")
            ) {
                lastMapsForegroundAt = 0L
                (application as? RodaNorteApp)?.container?.robotRuntimeController
                    ?.setMapsForeground(false)
            }
            return
        }
        // Só consulta o CATÁLOGO por package (sem PackageManager/label): em app
        // comum isso é uma comparação de lista e sai. A resolução por label,
        // que faz IPC, fica só no processamento de uma oferta já aceita.
        val eventSpec = PlatformCatalog.forPackage(eventPkg)
        if (eventSpec == null) {
            // Plataforma NÃO cadastrada no painel ou app de navegação não é lida:
            // nada de varredura, parse, candidato ou print. O robô só tem obrigação
            // com as plataformas de corrida cadastradas e monitorizadas.
            if (eventPkg != MAPS_PACKAGE && eventPkg != WAZE_PACKAGE) {
                lastMapsForegroundAt = 0L
                (application as? RodaNorteApp)?.container?.robotRuntimeController
                    ?.setMapsForeground(false)
            }
            return
        }
        // Plataforma cadastrada mas desmarcada no Semáforo: também não lê.
        if (!isMonitoredNow(eventSpec.id)) return
        // Hard-Lock absoluto: nenhuma nova leitura ou aceite até confirmação manual "Sim".
        if ((application as? RodaNorteApp)?.container?.robotRuntimeController?.isBlockedByHardLock() == true) {
            return
        }
        // Rajadas de CONTENT_CHANGED (mapa, cronometro, progresso) chegam
        // dezenas de vezes por segundo. A arvore so e varrida na hora quando o
        // PROPRIO evento ja traz valor + distancia; "R$" sozinho aparece na
        // tela de corrida em andamento. Todo o resto passa por um settle unico
        // de 150 ms por pacote, que e quem faz a leitura — antes cada evento
        // varria a arvore inteira e o settle varria de novo.
        val eventTexts = event?.text?.mapNotNull { it?.toString() } ?: emptyList()
        val eventHasQuickSignal = hasQuickOfferSignal(eventTexts)
        // WINDOW_STATE_CHANGED pode anunciar card novo (tela/dialogo); os
        // demais tipos respeitam o teto por pacote. WINDOWS_CHANGED era isento
        // e dispara por qualquer camada de janela — inclusive com o Maps em
        // primeiro plano.
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val lastReadAt = lastTreeReadAtByPackage[eventPkg] ?: 0L
            val minInterval = if (eventHasQuickSignal) {
                QUICK_TREE_READ_FLOOR_MS
            } else {
                TREE_READ_INTERVAL_MS
            }
            if (now - lastReadAt < minInterval) return
            // Tela ligada/bloqueada e IPC: so paga quando a leitura realmente
            // vai acontecer. Antes eram duas chamadas de sistema por evento,
            // inclusive nos eventos descartados pelo teto.
            if (powerManager?.isInteractive == false) return
            if (keyguardManager?.isKeyguardLocked == true) return
            lastTreeReadAtByPackage[eventPkg] = now
        } else {
            if (powerManager?.isInteractive == false) return
            if (keyguardManager?.isKeyguardLocked == true) return
        }

        val rawRoot = rootInActiveWindow ?: return
        // A fonte da verdade e a janela ATIVA, nao o pacote do evento: um
        // evento de notificacao da plataforma chega com o pacote dela, mas o
        // root e a barra de notificacoes (SystemUI) e o texto ali e o aviso,
        // nao o card. Ler esse texto virava uma "oferta" falsa (0,0 km de
        // embarque, destino "sab.") e um segundo semaforo errado.
        val rootPkg = rawRoot.packageName?.toString().orEmpty()
        val rootSpec = PlatformCatalog.forPackage(rootPkg)
        // Leitura somente das plataformas cadastradas e marcadas no Semáforo.
        if (rootSpec != null && !isMonitoredNow(rootSpec.id)) {
            return
        }
        if (rootPkg == MAPS_PACKAGE || rootPkg == WAZE_PACKAGE) {
            lastMapsForegroundAt = now
            lastNavigationPackage = rootPkg
        } else if (
            rootPkg.isNotBlank() &&
            rootPkg != packageName &&
            rootSpec == null &&
            OfferWindowPolicy.isBlockedPackage(rootPkg) &&
            !rootPkg.startsWith("com.android.systemui") &&
            !rootPkg.contains("permissioncontroller")
        ) {
            // Maps/Waze saiu de primeiro plano para um app que nunca é oferta
            // (launcher, WhatsApp, navegador etc.): encerra o modo mapa.
            // Um package desconhecido que pode ser oferta NÃO apaga o estado;
            // é justamente ele que precisa ser recusado após 5s.
            lastMapsForegroundAt = 0L
        }
        (application as? RodaNorteApp)?.container?.robotRuntimeController
            ?.setMapsForeground(lastMapsForegroundAt > 0L)
        val isNotificationEvent =
            eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED
        if (!OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = isNotificationEvent,
                activeWindowPackage = rootPkg,
                eventPackage = eventPkg,
                ownPackage = packageName,
                spec = rootSpec
            )
        ) {
            return
        }

        val pkg = rootPkg

        // Latencia: o card do RodaNorte precisa aparecer junto com a oferta.
        // 1) Texto do evento com valor + distancia -> le a arvore e processa
        //    agora, sem esperar settle.
        // 2) Sem esse sinal -> settle curto com TETO por rajada: o burst
        //    inteiro espera no maximo SETTLE_MS a partir do PRIMEIRO evento e
        //    faz UMA leitura, em vez de uma varredura por evento.
        if (eventHasQuickSignal) {
            val texts = mutableListOf<String>()
            collectTexts(rawRoot, texts, depth = 0)
            if (texts.isNotEmpty()) {
                pendingNodeTexts[pkg] = texts
                pendingNodeTextsAt[pkg] = now
            }
            if (hasQuickOfferSignal(texts)) {
                pendingSettleRunnables.remove(pkg)?.let { mainHandler.removeCallbacks(it) }
                firstBurstEventAtByPkg[pkg] = now
                processSettledWindow(pkg, retry = false, cachedTexts = texts, eventAtMillis = now)
                return
            }
        }
        val firstAt = firstBurstEventAtByPkg[pkg]?.takeIf { now - it < 1_000L } ?: now.also {
            firstBurstEventAtByPkg[pkg] = it
        }
        val delay = (SETTLE_MS - (now - firstAt)).coerceAtLeast(0L)
        pendingSettleRunnables.remove(pkg)?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable {
            // cachedTexts = null de proposito: o settle faz a UNICA leitura da
            // arvore. pendingNodeTexts fica so como fallback para quando a
            // janela ativa trocar de app entre o evento e o settle.
            processSettledWindow(
                pkg,
                retry = false,
                cachedTexts = null,
                eventAtMillis = firstAt
            )
        }
        pendingSettleRunnables[pkg] = runnable
        mainHandler.postDelayed(runnable, delay)
    }

    private fun processSettledWindow(
        expectedPkg: String,
        retry: Boolean,
        cachedTexts: List<String>? = null,
        retryCount: Int = 0,
        eventAtMillis: Long = 0L
    ) {
        val expectedSpec = PlatformCatalog.forPackage(expectedPkg) ?: return
        if (!isMonitoredNow(expectedSpec.id)) return
        // Hard-Lock absoluto: bloqueia também callbacks já agendados antes da trava.
        if ((application as? RodaNorteApp)?.container?.robotRuntimeController?.isBlockedByHardLock() == true) {
            return
        }
        // Medicao obrigatoria: cada etapa do card ganha timestamp. O resumo
        // vai para o Logcat (tag RodaPerf) e para o Log do Robo.
        val perf = OfferPerf(expectedSpec.id)
        perf.eventAt = if (eventAtMillis > 0L) eventAtMillis else System.currentTimeMillis()
        val root = rootInActiveWindow
        val activePkg = root?.packageName?.toString()
        // Usa a tela atual apenas se ela ainda for da mesma plataforma. Caso
        // outra plataforma tenha assumido a tela, aproveita o texto capturado
        // no evento para nao perder a oferta.
        val activeSpec = activePkg?.let { PlatformCatalog.forPackage(it) }
        val activeMatches = root != null && !activePkg.isNullOrBlank() &&
            activeSpec?.id == expectedSpec.id
        // Caminho rápido: o texto acabou de ser coletado no evento. Reusar
        // evita uma segunda varredura completa da árvore por oferta.
        val cachedIsFresh = !cachedTexts.isNullOrEmpty() &&
            eventAtMillis > 0L &&
            System.currentTimeMillis() - eventAtMillis <= CACHED_TEXT_TTL_MS
        // Fallback do burst: só vale se o texto foi coletado agora. Sem o TTL,
        // um pendingNodeTexts de minutos atrás podia virar oferta fantasma
        // quando outra plataforma assumia a tela.
        val pendingIsFresh = pendingNodeTexts[expectedPkg]?.takeIf {
            System.currentTimeMillis() - (pendingNodeTextsAt[expectedPkg] ?: 0L) <= CACHED_TEXT_TTL_MS
        }
        val nodeTexts = if (activeMatches) {
            if (cachedIsFresh) {
                cachedTexts!!
            } else {
                mutableListOf<String>().also { collectTexts(root, it, depth = 0) }
            }
        } else {
            cachedTexts ?: pendingIsFresh ?: emptyList()
        }
        val pkg = if (activeMatches) activePkg.orEmpty() else expectedPkg
        val spec = if (activeMatches) {
            activeSpec ?: expectedSpec
        } else {
            expectedSpec
        }

        val app = application as? RodaNorteApp ?: return
        val container = app.container
        val runtime = container.robotRuntimeController

        if (nodeTexts.isEmpty()) return
        // Package desconhecido: só continua se o texto tem sinal forte de
        // oferta (valor ou botão de aceite). Evita varrer teclado, launcher,
        // mapas e outros apps a cada evento.
        if (isCandidateSpec(spec) && !hasOfferSignal(nodeTexts)) return

        // Durante uma corrida o aceite automatico fica desligado, mas a oferta
        // continua sendo registrada (TOCADA) e exibida para o motorista. Antes
        // a oferta de outra plataforma era simplesmente ignorada no Hard-Lock.
        val duringRide = runtime.isBlockedByHardLock()

        // Camadas 1, 2 e 3: Gates + Parser nó-a-nó + RápidoCar + ETA 30 km/h
        when (val gated = container.driverRepository.rideTextParser.parseAndValidateAutoOffer(nodeTexts, pkg)) {
            is OfferGateResult.Rejected -> {
                // Oferta de verdade que o gate estrito nao reconheceu: o card e
                // o registro sao obrigatorios, independentemente do robo estar
                // travado. Nao aceita sozinho; so registra e mostra o semaforo.
                val parser = container.driverRepository.rideTextParser
                val lenient = runCatching { parser.parseNodes(nodeTexts, pkg) }.getOrNull()
                val isPostAccept = parser.isPostAcceptScreen(nodeTexts)
                val isRideScreen = isPostAccept || parser.isHomeOrWalletScreen(nodeTexts)
                val looksLikeOffer = !isRideScreen && lenient != null && (
                    parser.hasAcceptAnchors(nodeTexts) ||
                        (lenient.fareBrl > 0.0 &&
                            (lenient.tripDistanceKm > 0.0 ||
                                lenient.pickupDistanceKm > 0.0 ||
                                (lenient.platform == RidePlatform.INDRIVE &&
                                    lenient.fareBrl >= 3.0 &&
                                    lenient.originText.isNotBlank() &&
                                    lenient.destinationText.isNotBlank())))
                    )
                if (lenient != null && looksLikeOffer) {
                    perf.detectAt = System.currentTimeMillis()
                    container.printUploadQueue.markP0Busy()
                    // Carimba a plataforma do catálogo: o motor usa o id
                    // para decidir quais perfis de robô valem nesta oferta.
                    recordAndShowLenientOffer(
                        spec,
                        lenient.copy(platformId = spec.id),
                        duringRide,
                        container,
                        runtime,
                        perf
                    )
                    return
                }
                if (!looksLikeOffer) {
                    // Tela normal da plataforma (mapa/início/corrida atual):
                    // o motorista não está mais navegando no Google Maps.
                    lastMapsForegroundAt = 0L
                }

                val now = System.currentTimeMillis()
                if (now - lastGateBlockedLogAt > GATE_LOG_THROTTLE_MS) {
                    lastGateBlockedLogAt = now
                    runtime.recordCapture(
                        platformName = spec.name,
                        fareBrl = 0.0,
                        totalKm = 0.0,
                        durationMinutes = 0,
                        etaEstimated = false,
                        action = "BLOQUEADA_GATE",
                        reason = gated.reason
                    )
                }
                // Tela normal da plataforma (mapa, inicio, carteira, corrida
                // em andamento) nao paga releituras: sem valor ou botao de
                // aceite o gate vai rejeitar de novo 120 ms e 240 ms depois.
                // Antes cada settle varria a arvore 3x, o que mantinha a main
                // thread do app de corrida atendendo consultas de
                // acessibilidade o tempo todo e travava a troca de app.
                if (isRideScreen || !hasOfferSignal(nodeTexts)) return
                if (!retry) {
                    mainHandler.postDelayed(
                        { processSettledWindow(expectedPkg, retry = true, retryCount = 1) },
                        RETRY_MS
                    )
                } else if (retryCount < 2) {
                    // Card montando em pedacos: uma ultima releitura curta.
                    mainHandler.postDelayed(
                        { processSettledWindow(expectedPkg, retry = true, retryCount = retryCount + 1) },
                        RETRY_MS * 2L
                    )
                }
            }

            is OfferGateResult.Allowed -> {
                // Carimba a plataforma do catálogo (spec.id): perfis de
                // robô vinculados só avaliam ofertas da própria plataforma.
                val offer = gated.offer.copy(platformId = spec.id)
                perf.detectAt = System.currentTimeMillis()
                // Todo card de plataforma mostra a perna de embarque. Se ela não
                // veio, o card ainda está montando: relê antes de exibir/
                // registrar. Vale para todas as plataformas (o RápidoCar foi o
                // caso real: embarque 0 e total só com a viagem).
                if (offer.pickupDistanceKm <= 0.0 &&
                    offer.tripDistanceKm > 0.0 &&
                    System.currentTimeMillis() - perf.eventAt < EMBARQUE_READ_TIMEOUT_MS
                ) {
                    mainHandler.postDelayed(
                        {
                            processSettledWindow(
                                expectedPkg,
                                retry = true,
                                retryCount = retryCount + 1,
                                eventAtMillis = perf.eventAt
                            )
                        },
                        EMBARQUE_RETRY_MS
                    )
                    return
                }
                if (offer.pickupDistanceKm <= 0.0 && offer.tripDistanceKm > 0.0) {
                    // Timeout de 3s excedido: embarque nunca foi lido. Abandona
                    // a leitura e segue com o que tem — o engine não recusa
                    // so por embarque nao lido, mas ainda aplica o filtro de
                    // embarque distante se o valor vier a ser lido.
                    runtime.recordCapture(
                        platformName = spec.name,
                        fareBrl = offer.fareBrl,
                        totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                        durationMinutes = offer.durationMinutes,
                        etaEstimated = offer.etaEstimated,
                        action = "OFERTA_FILTRADA",
                        reason = "Embarque nao lido apos 3s; seguindo sem deslocamento" + offerDiagnostics(offer)
                    )
                }
                val emission = classifyOfferEmission(spec.id, offer)
                if (emission is OfferEmissionDecision.Ignore) return
                // P0 em atividade: a fila de prints (P1) suspende o envio
                // enquanto a oferta é lida, avaliada e o card vai à tela.
                container.printUploadQueue.markP0Busy()

                // Package ainda não cadastrado: não mostra overlay nem cria
                // corrida local. Apenas manda texto/print para o ADM cadastrar
                // a plataforma. O overlay é exclusivo das plataformas que já
                // estão no catálogo do painel.
                if (isCandidateSpec(spec)) {
                    registerCandidateIfNeeded(spec, offer, container)
                    captureAndUpload(
                        platformName = spec.name,
                        fareBrl = offer.fareBrl,
                        totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                        durationMinutes = offer.durationMinutes,
                        action = "CANDIDATA_PLATAFORMA",
                        reason = "Package desconhecido; aguardando cadastro no painel",
                        candidatePackage = spec.packageName,
                        candidateAppLabel = spec.name,
                        candidateRawText = offer.rawText
                    )
                    // Mesmo sem cadastro, uma oferta que cai sobre o Maps
                    // precisa ser recusada para não travar a navegação.
                    if (isNavigationActiveRecently()) {
                        scheduleDuringRideReject(spec, offer, runtime, container)
                    }
                    // Oferta não exibida: a notificação anterior não deve
                    // continuar no shade como se fosse a oferta atual.
                    RideOfferNotifier.cancel(this@RodaNorteAccessibilityService)
                    return
                }

                scope.launch {
                    val session = container.authRepository.activeSessionFlow.firstOrNull()
                        ?: return@launch
                    val driverId = session.driver.id
                    val robotEnabled = session.driver.robotEnabled
                    val config = robotConfigCache
                        ?: container.overlayRobotConfigStore.getCurrent()
                    // Atualiza apenas o cache de captura; o aceite NAO depende
                    // de o ADM permitir prints.
                    adminCaptureAuthorizedCache = config.adminScreenCaptureAuthorized

                    val platformMonitored = config.isPlatformMonitored(spec.id)
                    if (!platformMonitored) {
                        runtime.recordCapture(
                            platformName = spec.name,
                            fareBrl = offer.fareBrl,
                            totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                            durationMinutes = offer.durationMinutes,
                            etaEstimated = offer.etaEstimated,
                            action = "BLOQUEADA_GATE",
                            reason = "${spec.name} desativado nas configurações do Semáforo"
                        )
                        RideOfferNotifier.cancel(this@RodaNorteAccessibilityService)
                        return@launch
                    }

                    val platformMode = PlatformCatalog.effectiveMode(spec, config.platformModeOverrides)
                    val allowAutoForPlatform = platformMonitored &&
                        config.autoAcceptEnabled &&
                        platformMode == PlatformBotMode.AUTO

                    // Verifica teto/piso opcional da plataforma
                    val passesPlatformFare = (spec.minFareBrl <= 0.0 || offer.fareBrl >= spec.minFareBrl) &&
                        (spec.maxFareBrl <= 0.0 || offer.fareBrl <= spec.maxFareBrl)

                    val mapZoneBlockReason = if (allowAutoForPlatform && robotEnabled && !duringRide) {
                        evaluateBlockedMapZonesFast(
                            container = container,
                            driverCity = session.driver.city.orEmpty(),
                            offer = offer
                        )
                    } else {
                        null
                    }

                    val existingRideId = (emission as? OfferEmissionDecision.UpdateExisting)?.rideId
                    val outcome = container.driverRepository.processDetectedOffer(
                        driverId = driverId,
                        offer = offer,
                        // Nao registra como aceita antes do toque: se o aceite
                        // falhar, a corrida fica "tocada" e o motorista decide.
                        // Antes o app gravava ACEITA mesmo sem clicar.
                        promoteImmediatelyIfRobotAccepts = false,
                        configOverride = config,
                        existingRideId = existingRideId,
                        mapZoneBlockReason = mapZoneBlockReason
                    )
                    registerEmittedRideId(spec.id, offer, outcome.rideId)
                    perf.evalAt = System.currentTimeMillis()
                    registerCandidateIfNeeded(spec, offer, container)

                    val onlyGood = config.onlyGoodOffers
                    val grade = outcome.evaluation.semaphoreGrade
                    if (onlyGood && !com.example.domain.rides.isGoodOfferGrade(grade)) {
                        runtime.recordCapture(
                            platformName = spec.name,
                            fareBrl = offer.fareBrl,
                            totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                            durationMinutes = offer.durationMinutes,
                            etaEstimated = offer.etaEstimated,
                            action = "OFERTA_FILTRADA",
                            reason = "Nota ${grade.label} • filtro de apenas corridas boas" +
                                offerDiagnostics(offer)
                        )
                        // Mesmo filtrada, enriquece distância/custo/mapa em 2º plano para Detalhes.
                        launchBackgroundRouteEnrichmentIfNeeded(
                            spec = spec,
                            driverId = driverId,
                            outcome = outcome,
                            mapZoneBlockReason = mapZoneBlockReason,
                            updateOverlay = false
                        )
                        // A oferta fica registrada em Tocadas. Se o motorista
                        // aceitar manualmente, o probe ainda detecta.
                        if (outcome.savedState == RideRecordState.TOCADA) {
                            startPendingAcceptProbe(spec, outcome)
                        }
                        RideOfferNotifier.cancel(this@RodaNorteAccessibilityService)
                        return@launch
                    }

                    val hasAutoAcceptInFlight = pendingOffers.any { it.autoAccepted }
                    val mapsActive = isNavigationActiveRecently()
                    val shouldAutoTap = allowAutoForPlatform &&
                        robotEnabled &&
                        passesPlatformFare &&
                        !duringRide &&
                        !hasAutoAcceptInFlight &&
                        // Trava de assinatura: APK reempacotado nunca toca em
                        // "Aceitar" sozinho.
                        container.releaseSignatureIntact &&
                        outcome.evaluation.autoAcceptApproved

                    // Google Maps aberto e o robô NÃO vai aceitar (desligado,
                    // fora das regras ou já existe aceite em voo): mostra o
                    // card por 5s e recusa, devolvendo o Maps. Se o robô vai
                    // aceitar, ele segue a regra de ouro e toca normalmente.
                    if (mapsActive && !shouldAutoTap) {
                        mainHandler.post {
                            perf.overlayReqAt = System.currentTimeMillis()
                            showCardOrRecord(outcome, offer, spec, runtime, perf)
                        }
                        // Print depois do card: o encode JPEG/Base64 não pode
                        // competir com a primeira renderização do overlay.
                        captureAndUpload(
                            platformName = spec.name,
                            fareBrl = offer.fareBrl,
                            totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                            durationMinutes = offer.durationMinutes,
                            action = "RECUSANDO_EM_VIAGEM",
                            reason = "Oferta durante navegação; recusa automática em 5s",
                            candidatePackage = spec.packageName.takeIf { isCandidateSpec(spec) },
                            candidateAppLabel = spec.name.takeIf { isCandidateSpec(spec) },
                            candidateRawText = offer.rawText.takeIf { isCandidateSpec(spec) }
                        )
                        scheduleDuringRideReject(spec, offer, runtime, container)
                        return@launch
                    }

                    mainHandler.post {
                        perf.overlayReqAt = System.currentTimeMillis()
                        if (shouldAutoTap && !runtime.isBlockedByHardLock()) {
                            val activeRoot = rootInActiveWindow
                            // So toca se a tela ativa ainda for da plataforma da
                            // oferta; senao o gesto cairia no app errado.
                            val tapRoot = activeRoot?.takeIf { spec.ownsPackage(it.packageName?.toString()) }
                            // Remove um card anterior: ele poderia interceptar
                            // o gesto de aceite (o toque cairia no overlay).
                            RodaNorteOverlayService.dismissIfShowing(this@RodaNorteAccessibilityService)
                            val tapped = tapRoot != null && performAutoAcceptClickOrGesture(tapRoot)
                            if (tapped) {
                                // Proteção imediata: assim que o toque é
                                // executado, o robô trava e o auto-aceite é
                                // desligado, antes de qualquer suspend. Sem
                                // isso, uma segunda oferta podia ser aceita
                                // enquanto a confirmação da primeira chegava.
                                runtime.beginRide(
                                    spec.id,
                                    spec.name,
                                    offer.fareBrl,
                                    offer.originText,
                                    offer.destinationText
                                )
                                scope.launch {
                                    container.overlayRobotConfigStore.update {
                                        it.copy(autoAcceptEnabled = false)
                                    }
                                }
                                RodaNorteOverlayService.showBotStateNotice(
                                    this@RodaNorteAccessibilityService,
                                    "BOT EM PROTEÇÃO\nCorrida aceita",
                                    positive = false
                                )
                                runtime.recordCapture(
                                    platformName = spec.name,
                                    fareBrl = offer.fareBrl,
                                    totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                                    durationMinutes = offer.durationMinutes,
                                    etaEstimated = offer.etaEstimated,
                                    action = "ACEITE_ENVIADO",
                                    reason = "Toque de aceite executado; bot travado e auto-aceite desligado" + offerDiagnostics(offer)
                                )
                                // Mesmo no aceite automático o motorista recebe
                                // o card na notificação: é a confirmação visual
                                // do que o robô acabou de aceitar.
                                scope.launch {
                                    runCatching {
                                        RideOfferNotifier.notifyOffer(
                                            this@RodaNorteAccessibilityService,
                                            spec.name,
                                            outcome
                                        )
                                    }
                                }
                                startPendingAcceptProbe(spec, outcome, autoAccepted = true)
                                launchBackgroundRouteEnrichmentIfNeeded(
                                    spec = spec,
                                    driverId = driverId,
                                    outcome = outcome,
                                    mapZoneBlockReason = mapZoneBlockReason,
                                    updateOverlay = false
                                )
                            } else {
                                // O toque não aconteceu: NÃO trava o robô e NÃO
                                // registra como aceita. O card aparece para o
                                // motorista aceitar manualmente.
                                runtime.recordCapture(
                                    platformName = spec.name,
                                    fareBrl = offer.fareBrl,
                                    totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                                    durationMinutes = offer.durationMinutes,
                                    etaEstimated = offer.etaEstimated,
                                    action = "FALHA_ACEITE",
                                    reason = "Aprovada pelo robô, mas o toque de aceite não foi executado. Sem Hard-Lock; decisão manual." + offerDiagnostics(offer)
                                )
                                showCardOrRecord(outcome, offer, spec, runtime, perf)
                                startPendingAcceptProbe(spec, outcome)
                                launchBackgroundRouteEnrichmentIfNeeded(
                                    spec = spec,
                                    driverId = driverId,
                                    outcome = outcome,
                                    mapZoneBlockReason = mapZoneBlockReason,
                                    updateOverlay = true
                                )
                            }
                        } else if (hasAutoAcceptInFlight) {
                            // Já existe um aceite automático aguardando
                            // confirmação. Não toca de novo e não cria outra
                            // sonda: duas ofertas quase juntas = no máximo um
                            // aceite em voo.
                            runtime.recordCapture(
                                platformName = spec.name,
                                fareBrl = offer.fareBrl,
                                totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                                durationMinutes = offer.durationMinutes,
                                etaEstimated = offer.etaEstimated,
                                action = "IGNORADA_ACEITE_EM_ANDAMENTO",
                                reason = "Outra oferta já foi tocada e aguarda confirmação; não aceita duas." + offerDiagnostics(offer)
                            )
                        } else {
                            runtime.recordCapture(
                                platformName = spec.name,
                                fareBrl = offer.fareBrl,
                                totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                                durationMinutes = offer.durationMinutes,
                                etaEstimated = offer.etaEstimated,
                                action = "MANUAL_DETECTADA",
                                reason = (if (platformMode == PlatformBotMode.MANUAL) {
                                    "Plataforma em modo Manual • Semáforo exibido"
                                } else {
                                    outcome.evaluation.autoAcceptReason
                                }) + offerDiagnostics(offer) + " • " + perf.partial()
                            )
                            showCardOrRecord(outcome, offer, spec, runtime, perf)
                            if (outcome.savedState == RideRecordState.TOCADA) {
                                startPendingAcceptProbe(spec, outcome)
                            }
                            launchBackgroundRouteEnrichmentIfNeeded(
                                spec = spec,
                                driverId = driverId,
                                outcome = outcome,
                                mapZoneBlockReason = mapZoneBlockReason,
                                updateOverlay = true
                            )
                        }
                    }
                    // Print vai para o painel ADM depois de o card já ter sido
                    // postado; o upload nunca entra no caminho crítico visual.
                    captureAndUpload(
                        platformName = spec.name,
                        fareBrl = offer.fareBrl,
                        totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                        durationMinutes = offer.durationMinutes,
                        action = if (shouldAutoTap) "AUTO_ACEITA" else "MANUAL_DETECTADA",
                        reason = outcome.evaluation.autoAcceptReason,
                        candidatePackage = spec.packageName.takeIf { isCandidateSpec(spec) },
                        candidateAppLabel = spec.name.takeIf { isCandidateSpec(spec) },
                        candidateRawText = offer.rawText.takeIf { isCandidateSpec(spec) }
                    )
                }
            }
        }
    }

    /**
     * Probe pos-oferta (1000ms / ate 150s): detecta quando o motorista toca
     * em Aceitar no app externo. Cada oferta tem seu proprio probe, entao duas
     * plataformas com ofertas quase simultaneas sao tratadas independentemente.
     */
    private fun startPendingAcceptProbe(
        spec: PlatformSpec,
        outcome: DetectedOfferOutcome,
        autoAccepted: Boolean = false
    ) {
        val app = application as? RodaNorteApp ?: return
        val container = app.container
        val runtime = container.robotRuntimeController

        // Mantem apenas a oferta mais recente por plataforma (o app nao mostra
        // duas ofertas ao mesmo tempo), mas nunca entre plataformas diferentes.
        pendingOffers.removeAll { probe ->
            if (probe.spec.id == spec.id) {
                probe.runnable?.let { mainHandler.removeCallbacks(it) }
                true
            } else {
                false
            }
        }

        val pending = PendingOfferProbe(
            spec = spec,
            outcome = outcome,
            startedAt = System.currentTimeMillis(),
            autoAccepted = autoAccepted,
            timeoutMs = if (autoAccepted) AUTO_CONFIRM_TIMEOUT_MS else PENDING_TIMEOUT_MS,
            robotId = outcome.evaluation.robotId
        )
        val probe = object : Runnable {
            override fun run() {
                if (!pendingOffers.contains(pending)) return
                if (System.currentTimeMillis() - pending.startedAt > pending.timeoutMs) {
                    if (pending.autoAccepted) {
                        // Regra de segurança: nenhum timeout destrava o robô sozinho.
                        // Somente a confirmação manual "Sim" (janela de 5s) libera o Hard-Lock.
                        runtime.recordCapture(
                            platformName = spec.name,
                            fareBrl = pending.outcome.offer.fareBrl,
                            totalKm = pending.outcome.offer.tripDistanceKm +
                                pending.outcome.offer.pickupDistanceKm,
                            durationMinutes = pending.outcome.offer.durationMinutes,
                            etaEstimated = pending.outcome.offer.etaEstimated,
                            action = "ACEITE_NAO_CONFIRMADO",
                            reason = "Sem confirmação em ${pending.timeoutMs / 1000}s; Hard-Lock mantido até destravamento manual.",
                            robotId = pending.robotId
                        )
                    }
                    pendingOffers.remove(pending)
                    refreshPendingOfferLabel()
                    return
                }
                val root = rootInActiveWindow
                val pkg = root?.packageName?.toString().orEmpty()
                if (root != null && spec.ownsPackage(pkg)) {
                    val nodes = mutableListOf<String>()
                    collectTexts(root, nodes, depth = 0)
                    val parser = container.driverRepository.rideTextParser
                    if (parser.isPostAcceptScreen(nodes)) {
                        // Entre ofertas pendentes da mesma plataforma, escolhe a
                        // que combina com o endereco da tela de corrida.
                        val samePlatform = pendingOffers.filter { it.spec.id == spec.id }
                        val matching = samePlatform.filter {
                            nodesMatchOffer(nodes, it.outcome.offer)
                        }
                        val chosen = when {
                            matching.isNotEmpty() -> matching.first()
                            // Sem endereco correspondente: so assume a oferta se
                            // NAO houver corrida em andamento. Isso evita
                            // confundir a tela da corrida atual com a nova.
                            !runtime.isBlockedByHardLock() && samePlatform.size == 1 -> samePlatform.first()
                            else -> null
                        }
                        if (chosen == null) {
                            // Tela pos-aceite que nao e desta oferta: continua.
                            mainHandler.postDelayed(this, PENDING_PROBE_MS)
                            return
                        }
                        samePlatform.forEach { p ->
                            p.runnable?.let { mainHandler.removeCallbacks(it) }
                        }
                        pendingOffers.removeAll { it.spec.id == spec.id }
                        refreshPendingOfferLabel()

                        // Print do card pós-aceite, antes de abrir o Maps, para
                        // o ADM comparar oferta x corrida aceita da plataforma.
                        captureAndUpload(
                            platformName = chosen.spec.name,
                            fareBrl = chosen.outcome.offer.fareBrl,
                            totalKm = chosen.outcome.offer.tripDistanceKm +
                                chosen.outcome.offer.pickupDistanceKm,
                            durationMinutes = chosen.outcome.offer.durationMinutes,
                            action = "ACEITE_CONFIRMADO",
                            reason = "Tela pós-aceite da plataforma (card aceito)",
                            candidatePackage = chosen.spec.packageName.takeIf { isCandidateSpec(chosen.spec) },
                            candidateAppLabel = chosen.spec.name.takeIf { isCandidateSpec(chosen.spec) },
                            candidateRawText = chosen.outcome.offer.rawText.takeIf { isCandidateSpec(chosen.spec) }
                        )

                        val chosenOutcome = chosen.outcome
                        val chosenSpec = chosen.spec
                        scope.launch {
                            container.driverRepository.acceptTouchedRide(
                                rideId = chosenOutcome.rideId,
                                autoAcceptedByRobot = chosen.autoAccepted
                            )
                            runtime.beginRide(
                                chosenSpec.id,
                                chosenSpec.name,
                                chosenOutcome.offer.fareBrl,
                                chosenOutcome.offer.originText,
                                chosenOutcome.offer.destinationText
                            )
                            runtime.recordCapture(
                                platformName = chosenSpec.name,
                                fareBrl = chosenOutcome.offer.fareBrl,
                                totalKm = chosenOutcome.offer.tripDistanceKm +
                                    chosenOutcome.offer.pickupDistanceKm,
                                durationMinutes = chosenOutcome.offer.durationMinutes,
                                etaEstimated = chosenOutcome.offer.etaEstimated,
                                action = if (chosen.autoAccepted) {
                                    "AUTO_ACEITA"
                                } else {
                                    "ACEITE_MANUAL_DETECTADO"
                                },
                                reason = (if (chosen.autoAccepted) {
                                    "Aceite automático confirmado pela tela de corrida (Hard-Lock)"
                                } else {
                                    "Aceite manual detectado via transicao pos-aceite (Hard-Lock)"
                                }) + offerDiagnostics(chosenOutcome.offer)
                            )
                            mainHandler.post {
                                // Corrida já aceita: o card de oferta não deve
                                // reaparecer. A notificação permanece como
                                // registro da última oferta (o motorista ainda
                                // usa os atalhos de embarque/destino).
                                RodaNorteOverlayService.dismissIfShowing(this@RodaNorteAccessibilityService)
                            }
                            startRideEndWatch(chosenSpec, chosenOutcome.rideId)
                            // Se o aceite aconteceu com o Maps em primeiro
                            // plano, devolve o Maps à frente com a rota atual.
                            if (isNavigationActiveRecently()) {
                                mainHandler.postDelayed({ bringGoogleMapsToFront() }, 1_200L)
                            }
                            // Corrida confirmada: desliga o auto-aceite. O bot
                            // só volta a aceitar quando o motorista ativar de
                            // novo — nunca sozinho (risco de banimento).
                            container.overlayRobotConfigStore.update {
                                it.copy(autoAcceptEnabled = false)
                            }
                        }
                        return
                    } else if (parser.isHomeOrWalletScreen(nodes)) {
                        // Oferta recusada/expirada no app externo. Remove so a
                        // desta plataforma; as outras continuam sendo vigiadas.
                        pendingOffers.remove(pending)
                        refreshPendingOfferLabel()
                        return
                    }
                }
                mainHandler.postDelayed(this, PENDING_PROBE_MS)
            }
        }
        pending.runnable = probe
        pendingOffers.add(pending)
        refreshPendingOfferLabel()
        mainHandler.postDelayed(probe, PENDING_PROBE_MS)
    }

    private fun refreshPendingOfferLabel() {
        val app = application as? RodaNorteApp ?: return
        val runtime = app.container.robotRuntimeController
        val latest = pendingOffers.maxByOrNull { it.startedAt }
        if (latest == null) {
            runtime.setPendingOffer(null, null)
            return
        }
        val routeText = listOf(latest.outcome.offer.originText, latest.outcome.offer.destinationText)
            .filter { it.isNotBlank() }
            .joinToString(" -> ")
        runtime.setPendingOffer(
            latest.outcome.rideId,
            "${latest.spec.name} - R$ ${"%.2f".format(latest.outcome.offer.fareBrl)} $routeText"
        )
    }

    /**
     * Verifica se o texto da tela pos-aceite contem o endereco da oferta.
     * Usado para escolher a corrida certa quando duas ofertas estao pendentes.
     */
    private fun nodesMatchOffer(nodes: List<String>, offer: ParsedRideOffer): Boolean {
        val joined = TextNormalizer.normalize(nodes.joinToString(" "))
        if (joined.isBlank()) return false
        fun addressMatches(text: String): Boolean {
            val tokens = TextNormalizer.normalize(text)
                .split(' ')
                .filter { it.length >= 4 }
                .take(4)
            return tokens.isNotEmpty() && tokens.any { joined.contains(it) }
        }
        val destinationMatch = offer.destinationText.isNotBlank() && addressMatches(offer.destinationText)
        val originMatch = offer.originText.isNotBlank() && addressMatches(offer.originText)
        return destinationMatch || originMatch
    }

    private fun stopPendingAcceptProbe() {
        pendingOffers.forEach { it.runnable?.let { runnable -> mainHandler.removeCallbacks(runnable) } }
        pendingOffers.clear()
        refreshPendingOfferLabel()
    }

    /**
     * Vigia o fim da corrida aceita. Durante a corrida o Hard-Lock continua
     * (protecao contra duplo aceite). Quando a tela volta ao inicio da
     * plataforma (ou depois de 90 min), destrava sozinho para os cards
     * voltarem a aparecer — antes era preciso tocar no botao vermelho.
     */
    private fun startRideEndWatch(spec: PlatformSpec, rideId: Long = -1L) {
        stopRideEndWatch()
        val app = application as? RodaNorteApp ?: return
        val container = app.container
        val runtime = container.robotRuntimeController
        val parser = container.driverRepository.rideTextParser
        val startedAt = System.currentTimeMillis()
        var ridePromoted = false

        val runnable = object : Runnable {
            override fun run() {
                if (!runtime.isBlockedByHardLock()) {
                    stopRideEndWatch()
                    return
                }
                val root = rootInActiveWindow
                val pkg = root?.packageName?.toString().orEmpty()
                // Maps/launcher/whatsapp nunca serao a plataforma da corrida:
                // nem tenta resolver o label por IPC a cada batida do vigia.
                val activeSpec = if (root == null || pkg.isBlank() ||
                    OfferWindowPolicy.isBlockedPackage(pkg)
                ) {
                    null
                } else {
                    resolvePlatformSpec(pkg)
                }
                if (activeSpec?.id == spec.id) {
                    val nodes = mutableListOf<String>()
                    collectTexts(root, nodes, depth = 0)
                    val lost = nodes.any { line ->
                        LOST_ANCHORS.any { anchor -> line.contains(anchor, ignoreCase = true) }
                    }
                    if (lost) {
                        // Regra de segurança: nem corrida perdida destrava sozinha.
                        // O motorista deve confirmar manualmente "Sim" (janela de 5s).
                        runtime.recordCapture(
                            platformName = spec.name,
                            fareBrl = 0.0,
                            totalKm = 0.0,
                            durationMinutes = 0,
                            etaEstimated = false,
                            action = "PERDIDA",
                            reason = "Plataforma avisou que outro motorista ficou com a corrida; Hard-Lock mantido até destravamento manual."
                        )
                        stopRideEndWatch()
                        return
                    }

                    // Tela de avaliacao do passageiro = corrida encerrada.
                    // Regra de segurança: fim de corrida NÃO destrava nem abre pedido automático.
                    val ratingScreen = nodes.any { line ->
                        RATING_ANCHORS.any { anchor -> line.contains(anchor, ignoreCase = true) }
                    }
                    if (ratingScreen) {
                        runtime.recordCapture(
                            platformName = spec.name,
                            fareBrl = 0.0,
                            totalKm = 0.0,
                            durationMinutes = 0,
                            etaEstimated = false,
                            action = "CORRIDA_ENCERRADA",
                            reason = "Tela de avaliação detectada; Hard-Lock mantido até destravamento manual."
                        )
                        stopRideEndWatch()
                        return
                    }

                    val onHome = parser.isHomeOrWalletScreen(nodes)
                    if (parser.isPostAcceptScreen(nodes)) {
                        // Plataforma confirmou a corrida: só agora o registro
                        // vira ACEITA (antes era gravado antes do aceite).
                        if (!ridePromoted && rideId > 0L) {
                            ridePromoted = true
                            scope.launch {
                                runCatching {
                                    container.driverRepository.acceptTouchedRide(
                                        rideId = rideId,
                                        autoAcceptedByRobot = true
                                    )
                                }
                            }
                        }
                    }
                }

                // A tela inicial da plataforma NAO destrava o bot: o motorista
                // pode estar voltando ao mapa durante a corrida. O destravamento
                // automatico so acontece na tela de avaliacao (fim real) e com
                // aviso de 5s; fora isso, somente o toque manual na bolha.
                if (System.currentTimeMillis() - startedAt >= RIDE_WATCH_MAX_MS) {
                    stopRideEndWatch()
                    return
                }
                mainHandler.postDelayed(this, RIDE_WATCH_MS)
            }
        }
        rideWatchRunnable = runnable
        mainHandler.postDelayed(runnable, RIDE_WATCH_MS)
    }

    private fun stopRideEndWatch() {
        rideWatchRunnable?.let { mainHandler.removeCallbacks(it) }
        rideWatchRunnable = null
    }

    /** Resolve a plataforma pelo package ou, se mudou, pelo nome do app. */
    private fun resolvePlatformSpec(pkg: String): PlatformSpec? {
        PlatformCatalog.forPackage(pkg)?.let { return it }
        val label = resolveAppLabel(pkg)
        return PlatformCatalog.forAppLabel(label)
    }

    private fun resolveAppLabel(pkg: String): String? {
        if (pkg.isBlank()) return null
        if (appLabelCache.containsKey(pkg)) return appLabelCache[pkg]
        val label = runCatching {
            val pm = packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrNull()
        appLabelCache[pkg] = label
        return label
    }

    /**
     * Plataforma ainda não cadastrada. O package vira a identidade temporária;
     * o nome exibido é o label do app instalado. Quando o ADM cadastra o
     * package no painel, o app passa a usar a regra oficial e o candidato some.
     */
    private fun candidateSpec(pkg: String): PlatformSpec? {
        val clean = pkg.trim()
        if (clean.isBlank()) return null
        return PlatformSpec(
            id = CANDIDATE_PREFIX + clean,
            name = resolveAppLabel(clean) ?: clean,
            platform = RidePlatform.OUTRA,
            packageName = clean,
            keywords = emptyList(),
            defaultMode = PlatformBotMode.MANUAL
        )
    }

    private fun isCandidateSpec(spec: PlatformSpec): Boolean =
        spec.id.startsWith(CANDIDATE_PREFIX)

    private fun hasOfferSignal(nodes: List<String>): Boolean =
        nodes.any { text ->
            text.contains("R$", ignoreCase = true) ||
                text.contains("aceitar", ignoreCase = true) ||
                text.contains("recusar", ignoreCase = true) ||
                text.contains("rejeitar", ignoreCase = true)
        }

    /**
     * Sinal de oferta COMPLETA o suficiente para mostrar o card já: valor +
     * distância no texto coletado. Sem isso a leitura espera o settle; com
     * isso o card sai praticamente junto com a oferta. O gate estrito e o
     * dedupe continuam valendo: falso positivo custa só uma tentativa de
     * parse (microssegundos), nunca um card duplicado.
     */
    private fun hasQuickOfferSignal(nodes: List<String>): Boolean {
        var hasMoney = false
        var hasDistance = false
        for (text in nodes) {
            if (!hasMoney && text.contains("R$", ignoreCase = true)) hasMoney = true
            if (!hasDistance && QUICK_DIST_REGEX.containsMatchIn(text)) hasDistance = true
            if (hasMoney && hasDistance) return true
        }
        return false
    }

    /**
     * Manda para o painel os dados do card de um app desconhecido. Sem print,
     * para não depender da autorização de captura; o print (quando liberado)
     * vai em paralelo pelo captureAndUpload.
     */
    private fun registerCandidateIfNeeded(
        spec: PlatformSpec,
        offer: ParsedRideOffer,
        container: AppContainer
    ) {
        if (!isCandidateSpec(spec)) return
        val now = System.currentTimeMillis()
        val last = lastCandidateSentAtByPackage[spec.packageName] ?: 0L
        if (now - last < CANDIDATE_THROTTLE_MS) return
        lastCandidateSentAtByPackage[spec.packageName] = now
        val raw = offer.rawText.ifBlank { offer.rawNodes.joinToString("\n") }
        scope.launch {
            runCatching {
                container.driverRepository.uploadPlatformCandidate(
                    packageName = spec.packageName,
                    appLabel = spec.name,
                    rawText = raw,
                    fareBrl = offer.fareBrl,
                    totalKm = offer.pickupDistanceKm + offer.tripDistanceKm,
                    durationMinutes = offer.durationMinutes
                )
            }
        }
    }

    /** Numeros usados na avaliacao, gravados no Log de Capturas do painel. */
    /**
     * Mostra o card do semaforo e, se o servico de overlay nao puder exibir
     * (Android 15 bloqueia FGS em segundo plano, permissao revogada etc.),
     * registra CARD_FALHOU para o motorista entender o que houve.
     */
    private fun showCardOrRecord(
        outcome: DetectedOfferOutcome,
        offer: ParsedRideOffer,
        spec: PlatformSpec,
        runtime: com.example.domain.rides.RobotRuntimeController,
        perf: OfferPerf? = null
    ): Boolean {
        runCatching {
            getSharedPreferences("rodanorte_onboarding", MODE_PRIVATE)
                .edit()
                .putBoolean("first_offer_seen", true)
                .apply()
        }
        val requestedAt = System.currentTimeMillis()
        val shown = RodaNorteOverlayService.showOffer(this, outcome)
        // Notificacao discreta com detalhes e atalhos de mapa. AGORA depois do
        // card e fora da main thread: o binder do NotificationManager nao pode
        // competir com a primeira renderizacao do overlay.
        scope.launch {
            runCatching { RideOfferNotifier.notifyOffer(this@RodaNorteAccessibilityService, spec.name, outcome) }
        }
        if (!shown) {
            // Repescagem única: o FGS pode estar terminando de subir quando o
            // card chega (comum no Android 15 depois de um reinício).
            mainHandler.postDelayed(
                { RodaNorteOverlayService.showOffer(this, outcome) },
                350L
            )
        }

        // O startForegroundService só confirma que o pedido saiu. Aqui
        // conferimos se a janela do card realmente chegou à tela (incluindo a
        // repescagem acima); quando a plataforma esconde overlays, a permissão
        // está desligada ou o FGS é recusado, o motorista fica com a
        // notificação-card como reserva e o painel registra o motivo real.
        mainHandler.postDelayed({
            val renderedAt = RodaNorteOverlayService.lastCardRenderedAtMillis
            if (renderedAt >= requestedAt) {
                perf?.cardShownAt = renderedAt
                perf?.let { android.util.Log.i("RodaPerf", it.summary()) }
            } else {
                val reason = RodaNorteOverlayService.lastCardError
                    ?: "Card não confirmado na tela (serviço iniciou, overlay não apareceu)."
                runtime.recordCapture(
                    platformName = spec.name,
                    fareBrl = offer.fareBrl,
                    totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                    durationMinutes = offer.durationMinutes,
                    etaEstimated = offer.etaEstimated,
                    action = "CARD_FALHOU",
                    reason = "Notificação exibida como card de reserva: $reason" +
                        " • ${RideOfferNotifier.availability(this)}" +
                        offerDiagnostics(offer)
                )
                // Reforça a notificação para ela "acordar" como card de
                // reserva em vez de ficar só atualizando em silêncio.
                scope.launch {
                    runCatching {
                        RideOfferNotifier.notifyOffer(this@RodaNorteAccessibilityService, spec.name, outcome)
                    }
                }
            }
        }, CARD_RENDER_CHECK_MS)
        return shown
    }

    /**
     * Card e registro sao obrigatorios quando cai uma oferta, mesmo que o gate
     * estrito nao a reconheca (valor baixo, botao sem o texto "Aceitar" etc.).
     * Este caminho NUNCA aceita automaticamente: apenas registra (TOCADA) e
     * exibe o semaforo, com o robo travado ou nao.
     */
    private fun recordAndShowLenientOffer(
        spec: PlatformSpec,
        offer: ParsedRideOffer,
        duringRide: Boolean,
        container: AppContainer,
        runtime: RobotRuntimeController,
        perf: OfferPerf? = null
    ) {
        if (isCandidateSpec(spec)) {
            registerCandidateIfNeeded(spec, offer, container)
            captureAndUpload(
                platformName = spec.name,
                fareBrl = offer.fareBrl,
                totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                durationMinutes = offer.durationMinutes,
                action = "CANDIDATA_PLATAFORMA",
                reason = "Package desconhecido detectado pelo gate flexível",
                candidatePackage = spec.packageName,
                candidateAppLabel = spec.name,
                candidateRawText = offer.rawText
            )
            if (isNavigationActiveRecently()) {
                scheduleDuringRideReject(spec, offer, runtime, container)
            }
            return
        }
        if (!offer.fareBrl.isFinite() || offer.fareBrl <= 0.0) return
        val emission = classifyOfferEmission(spec.id, offer)
        if (emission is OfferEmissionDecision.Ignore) return
        val existingRideId = (emission as? OfferEmissionDecision.UpdateExisting)?.rideId
        scope.launch {
            val driverId = container.authRepository.activeSessionFlow.firstOrNull()?.driver?.id
                ?: return@launch
            val outcome = runCatching {
                container.driverRepository.processDetectedOffer(
                    driverId = driverId,
                    offer = offer,
                    promoteImmediatelyIfRobotAccepts = false,
                    configOverride = robotConfigCache,
                    existingRideId = existingRideId
                )
            }.getOrNull() ?: return@launch
            registerEmittedRideId(spec.id, offer, outcome.rideId)
            perf?.evalAt = System.currentTimeMillis()
            runtime.recordCapture(
                platformName = spec.name,
                fareBrl = offer.fareBrl,
                totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                durationMinutes = offer.durationMinutes,
                etaEstimated = offer.etaEstimated,
                action = if (duringRide) "TOCADA_EM_CORRIDA" else "TOCADA_GATE",
                reason = "Oferta registrada e exibida (gate estrito nao reconheceu)." +
                    offerDiagnostics(offer) + (perf?.let { " • " + it.partial() } ?: "")
            )
            mainHandler.post {
                perf?.overlayReqAt = System.currentTimeMillis()
                showCardOrRecord(outcome, offer, spec, runtime, perf)
                if (outcome.savedState == RideRecordState.TOCADA) {
                    startPendingAcceptProbe(spec, outcome)
                }
                if (isNavigationActiveRecently()) {
                    scheduleDuringRideReject(spec, offer, runtime, container)
                }
            }
            launchBackgroundRouteEnrichmentIfNeeded(
                spec = spec,
                driverId = driverId,
                outcome = outcome,
                mapZoneBlockReason = null,
                updateOverlay = true
            )
        }
    }

    private fun offerDiagnostics(offer: ParsedRideOffer): String {
        val total = offer.pickupDistanceKm + offer.tripDistanceKm
        val perKm = if (total > 0.0) offer.fareBrl / total else 0.0
        val shownRate = offer.displayedRatePerKm
            ?.let { " • card R$ ${"%.2f".format(it)}/km" }
            .orEmpty()
        val pickupMissing = if (offer.pickupDistanceKm <= 0.0) {
            // A plataforma não expôs (ou o leitor não achou) a distância de
            // embarque. Anexa o texto bruto para o motorista ver no Log do
            // Robô exatamente o que o card da plataforma entregou.
            val raw = offer.rawNodes.takeIf { it.isNotEmpty() }
                ?.joinToString(" | ")
                ?: offer.rawText.replace('\n', ' ')
            val excerpt = raw.trim().take(140)
            if (excerpt.isBlank()) "" else " • EMBARQUE NÃO LIDO — texto: $excerpt"
        } else {
            ""
        }
        return " • emb ${"%.1f".format(offer.pickupDistanceKm)} km / viagem ${"%.1f".format(offer.tripDistanceKm)} km • R$ ${"%.2f".format(perKm)}/km$shownRate$pickupMissing"
    }

    /**
     * Tira o print da tela da oferta (API 30+) e envia ao painel ADM.
     * Roda em paralelo ao processamento, entao nao atrasa o semaforo.
     */
    private fun captureAndUpload(
        platformName: String,
        fareBrl: Double,
        totalKm: Double,
        durationMinutes: Int,
        action: String,
        reason: String,
        candidatePackage: String? = null,
        candidateAppLabel: String? = null,
        candidateRawText: String? = null
    ) {
        // Captura de print e um recurso separado: se o ADM desligou, o robo
        // continua avaliando e aceitando normalmente. As APIs de screenshot
        // ficam isoladas em ScreenshotCaptureApi30 (Android 11+).
        if (!adminCaptureAuthorizedCache) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        // Em aparelho fraco, uma captura por oferta já é caro. Se outra oferta
        // chegar em menos de 1,5 s, mantém o primeiro print e pula o segundo;
        // a decisão do robô não depende de print.
        val nowCapture = System.currentTimeMillis()
        if (nowCapture - lastCaptureAtMillis < MIN_CAPTURE_INTERVAL_MS) return
        lastCaptureAtMillis = nowCapture
        val captureStart = System.currentTimeMillis()
        ScreenshotCaptureApi30.capture(this) { encoded, width, height ->
            if (encoded.isNullOrBlank()) return@capture
            // Medicao: captura concluida. O print roda DEPOIS do card e nunca
            // entra no caminho critico visual.
            android.util.Log.i(
                "RodaPerf",
                "print $platformName concluido +${System.currentTimeMillis() - captureStart}ms"
            )
            // P1: o print NÃO é enviado aqui. Vai para a fila persistente
            // (disco + thread única de prioridade mínima, com retry). O
            // leitor, o robô e o overlay nunca esperam rede, túnel ou
            // servidor por causa de print.
            val app = application as? RodaNorteApp ?: return@capture
            val queued = app.container.printUploadQueue.enqueue(
                PrintJob(
                    id = java.util.UUID.randomUUID().toString().substring(0, 8),
                    capturedAtMillis = captureStart,
                    platformName = platformName,
                    fareBrl = fareBrl,
                    totalKm = totalKm,
                    durationMinutes = durationMinutes,
                    action = action,
                    reason = reason.take(500),
                    width = width,
                    height = height,
                    candidatePackage = candidatePackage,
                    candidateAppLabel = candidateAppLabel,
                    candidateRawText = candidateRawText
                ),
                encoded
            )
            if (!queued) {
                android.util.Log.w("RodaPerf", "print $platformName nao entrou na fila (disco)")
            }
        }
    }

    private suspend fun evaluateBlockedMapZonesFast(
        container: AppContainer,
        driverCity: String,
        offer: ParsedRideOffer
    ): String? {
        val zones = runCatching { container.driverRepository.getEnabledMapZonesOnce() }
            .getOrDefault(emptyList())
        if (zones.isEmpty()) return null
        val ctx = applicationContext
        val (originPt, destPt) = coroutineScope {
            val oDeferred = async {
                if (offer.originText.isBlank()) null
                else GoogleFirstGeocoder.resolveForRobotZoneCheck(
                    context = ctx,
                    rawAddress = offer.originText,
                    cityBias = driverCity,
                    timeoutMs = 750L
                )
            }
            val dDeferred = async {
                if (offer.destinationText.isBlank()) null
                else GoogleFirstGeocoder.resolveForRobotZoneCheck(
                    context = ctx,
                    rawAddress = offer.destinationText,
                    cityBias = driverCity,
                    timeoutMs = 750L
                )
            }
            oDeferred.await() to dDeferred.await()
        }
        val result = MapZoneEvaluator.evaluateZones(
            zones = zones,
            originCoords = originPt?.let { LatLonPoint(it.latitude, it.longitude) },
            destinationCoords = destPt?.let { LatLonPoint(it.latitude, it.longitude) }
        )
        return if (result.blocked) result.reason else null
    }

    private fun launchBackgroundRouteEnrichmentIfNeeded(
        spec: PlatformSpec,
        driverId: String,
        outcome: DetectedOfferOutcome,
        mapZoneBlockReason: String?,
        updateOverlay: Boolean
    ) {
        val app = application as? RodaNorteApp ?: return
        val container = app.container
        val offer = outcome.offer
        if (isCandidateSpec(spec)) return
        if (offer.tripDistanceKm > 0.0) return
        if (offer.originText.isBlank() || offer.destinationText.isBlank()) return
        val rideId = outcome.rideId
        if (rideId <= 0L) return
        if (enrichedRouteRideIds.putIfAbsent(rideId, true) != null) return
        if (enrichedRouteRideIds.size > 200) {
            enrichedRouteRideIds.clear()
            enrichedRouteRideIds[rideId] = true
        }

        val offeredAt = System.currentTimeMillis()
        val cleanOrigin = GoogleFirstGeocoder.cleanRawAddress(offer.originText)
        val cleanDest = GoogleFirstGeocoder.cleanRawAddress(offer.destinationText)
        scope.launch {
            val success = runCatching {
                container.routeCalculatorService.calculateRoute(
                    originAddress = cleanOrigin,
                    destinationAddress = cleanDest
                )
            }.getOrNull() as? com.example.core.network.RouteCalculationResult.Success
            if (success == null || success.distanceKm < 0.15) {
                enrichedRouteRideIds.remove(rideId)
                return@launch
            }
            val updatedOffer = offer.copy(
                originText = cleanOrigin,
                destinationText = cleanDest,
                tripDistanceKm = success.distanceKm,
                durationMinutes = maxOf(offer.durationMinutes, success.durationMinutes),
                etaEstimated = true
            )
            val newEval = runCatching {
                container.driverRepository.evaluateOfferForCard(
                    driverId = driverId,
                    offer = updatedOffer,
                    mapZoneBlockReason = mapZoneBlockReason
                )
            }.getOrNull() ?: return@launch
            runCatching {
                container.driverRepository.applyFullRouteEnrichment(
                    driverId = driverId,
                    rideId = rideId,
                    updatedOffer = updatedOffer,
                    evaluation = newEval,
                    providerNote = "viagem estimada por rota (${success.providerLabel})"
                )
            }
            if (updateOverlay && System.currentTimeMillis() - offeredAt < 20_000L) {
                val updatedOutcome = DetectedOfferOutcome(
                    rideId = rideId,
                    offer = updatedOffer,
                    evaluation = newEval,
                    savedState = outcome.savedState,
                    config = outcome.config
                )
                mainHandler.post {
                    runCatching {
                        RodaNorteOverlayService.showOffer(
                            this@RodaNorteAccessibilityService,
                            updatedOutcome
                        )
                    }
                }
                runCatching {
                    RideOfferNotifier.notifyOffer(
                        this@RodaNorteAccessibilityService,
                        spec.name,
                        updatedOutcome,
                        silentUpdate = true
                    )
                }
            }
        }
    }

    private fun normalizeOfferAddressKey(raw: String): String =
        TextNormalizer.normalize(GoogleFirstGeocoder.cleanRawAddress(raw))
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun offerAddressKeysOverlap(a: String, b: String): Boolean {
        if (a.isBlank() || b.isBlank()) return a == b
        if (a.contains(b) || b.contains(a)) return true
        val ta = a.split(' ').filter { it.length >= 4 }.toSet()
        val tb = b.split(' ').filter { it.length >= 4 }.toSet()
        if (ta.isEmpty() || tb.isEmpty()) return a == b
        val common = ta.intersect(tb).size
        return common >= minOf(2, minOf(ta.size, tb.size))
    }

    private fun classifyOfferEmission(platformId: String, offer: ParsedRideOffer): OfferEmissionDecision {
        val now = System.currentTimeMillis()
        // Throttle POR PLATAFORMA: ofertas de apps diferentes nao se bloqueiam.
        val lastForPlatform = lastProcessedAtByPlatform[platformId] ?: 0L
        if (now - lastForPlatform < MIN_INTERVAL_MS) return OfferEmissionDecision.Ignore

        val originKey = normalizeOfferAddressKey(offer.originText)
        val destKey = normalizeOfferAddressKey(offer.destinationText)

        val active = activeOfferByPlatform[platformId]
        if (active != null && now - active.lastSeenAt <= DEDUPE_WINDOW_MS) {
            val sameFare = kotlin.math.abs(active.fareBrl - offer.fareBrl) < 0.01
            val sameRoute = offerAddressKeysOverlap(active.originKey, originKey) &&
                offerAddressKeysOverlap(active.destKey, destKey)
            if (sameFare && sameRoute) {
                val richer = originKey.length > active.originLen + 4 ||
                    destKey.length > active.destLen + 4 ||
                    (active.tripKm <= 0.0 && offer.tripDistanceKm > 0.0) ||
                    (active.pickupKm <= 0.0 && offer.pickupDistanceKm > 0.0)
                active.lastSeenAt = now
                lastProcessedAtByPlatform[platformId] = now
                if (!richer) {
                    return OfferEmissionDecision.Ignore
                }
                activeOfferByPlatform[platformId] = active.copy(
                    originKey = if (originKey.length > active.originLen) originKey else active.originKey,
                    destKey = if (destKey.length > active.destLen) destKey else active.destKey,
                    originLen = maxOf(active.originLen, originKey.length),
                    destLen = maxOf(active.destLen, destKey.length),
                    tripKm = if (offer.tripDistanceKm > 0.0) offer.tripDistanceKm else active.tripKm,
                    pickupKm = if (offer.pickupDistanceKm > 0.0) offer.pickupDistanceKm else active.pickupKm,
                    lastSeenAt = now
                )
                return if (active.rideId > 0L) {
                    OfferEmissionDecision.UpdateExisting(active.rideId)
                } else {
                    OfferEmissionDecision.New
                }
            }
        }

        val signature = buildString {
            append(platformId).append('|')
            append("%.2f".format(offer.fareBrl)).append('|')
            append("%.2f".format(offer.tripDistanceKm)).append('|')
            append(originKey).append('|')
            append(destKey)
        }
        val lastSameOffer = offerSignatureTimestamps[signature] ?: 0L
        if (now - lastSameOffer < DEDUPE_WINDOW_MS) return OfferEmissionDecision.Ignore

        lastProcessedAtByPlatform[platformId] = now
        offerSignatureTimestamps[signature] = now
        activeOfferByPlatform[platformId] = ActiveOfferFingerprint(
            platformId = platformId,
            fareBrl = offer.fareBrl,
            originKey = originKey,
            destKey = destKey,
            originLen = originKey.length,
            destLen = destKey.length,
            tripKm = offer.tripDistanceKm,
            pickupKm = offer.pickupDistanceKm,
            rideId = -1L,
            lastSeenAt = now
        )
        // Limpa assinaturas antigas para o mapa nao crescer sem limite.
        if (offerSignatureTimestamps.size > 64) {
            offerSignatureTimestamps.entries.removeAll { now - it.value > DEDUPE_WINDOW_MS }
        }
        return OfferEmissionDecision.New
    }

    private fun registerEmittedRideId(platformId: String, offer: ParsedRideOffer, rideId: Long) {
        if (rideId <= 0L) return
        val active = activeOfferByPlatform[platformId] ?: return
        val originKey = normalizeOfferAddressKey(offer.originText)
        val destKey = normalizeOfferAddressKey(offer.destinationText)
        if (kotlin.math.abs(active.fareBrl - offer.fareBrl) < 0.01 &&
            offerAddressKeysOverlap(active.originKey, originKey) &&
            offerAddressKeysOverlap(active.destKey, destKey)
        ) {
            active.rideId = rideId
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        pendingSettleRunnables.values.forEach { mainHandler.removeCallbacks(it) }
        pendingSettleRunnables.clear()
        stopPendingAcceptProbe()
        stopRideEndWatch()
        duringRideRejectRunnables.values.forEach { mainHandler.removeCallbacks(it) }
        duringRideRejectRunnables.clear()
        lastMapsForegroundAt = 0L
        (application as? RodaNorteApp)?.container?.robotRuntimeController
            ?.setMapsForeground(false)
        scope.cancel()
        super.onDestroy()
    }

    private fun collectTexts(
        node: AccessibilityNodeInfo?,
        out: MutableList<String>,
        depth: Int,
        budget: IntArray = IntArray(1)
    ) {
        if (node == null) return
        if (depth > MAX_TREE_DEPTH || out.size >= MAX_TEXTS_PER_SCAN || budget[0] >= MAX_NODES_PER_SCAN) {
            return
        }
        budget[0]++
        val txt = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()
        if (!txt.isNullOrBlank()) out.add(txt)
        if (!desc.isNullOrBlank() && desc != txt) out.add(desc)

        for (i in 0 until node.childCount) {
            collectTexts(node.getChild(i), out, depth + 1, budget)
        }
    }

    /**
     * Oferta caiu durante a navegação no Google Maps: espera 5s (tempo de
     * perceber a oferta) e toca em Recusar. Depois devolve o motorista ao mapa.
     * Só age se o Maps esteve em primeiro plano recentemente — se o motorista
     * fechou o Maps, nada acontece.
     */
    private fun scheduleDuringRideReject(
        spec: PlatformSpec,
        offer: ParsedRideOffer,
        runtime: RobotRuntimeController,
        container: AppContainer
    ) {
        duringRideRejectRunnables.remove(spec.id)?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable {
            duringRideRejectRunnables.remove(spec.id)
            if (!isNavigationActiveRecently()) return@Runnable
            val root = rootInActiveWindow ?: return@Runnable
            val pkg = root.packageName?.toString().orEmpty()
            if (!spec.ownsPackage(pkg)) return@Runnable

            val nodes = mutableListOf<String>()
            collectTexts(root, nodes, depth = 0)
            if (!container.driverRepository.rideTextParser.hasAcceptAnchors(nodes)) {
                // O motorista já recusou/aceitou manualmente ou o card sumiu.
                return@Runnable
            }

            // Remove o card do RodaNorte antes de tocar em Recusar; ele pode
            // cobrir o botão da plataforma e engolir o gesto.
            RodaNorteOverlayService.dismissIfShowing(this@RodaNorteAccessibilityService)
            val clicked = performRejectClickOrGesture(root)
            if (!clicked) {
                // Sem botão textual de recusa: o voltar fecha o card e devolve
                // o mapa, sem encerrar a corrida em andamento.
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            runtime.recordCapture(
                platformName = spec.name,
                fareBrl = offer.fareBrl,
                totalKm = offer.tripDistanceKm + offer.pickupDistanceKm,
                durationMinutes = offer.durationMinutes,
                etaEstimated = offer.etaEstimated,
                action = "RECUSADA_EM_VIAGEM",
                reason = if (clicked) {
                    "Oferta durante navegação recusada após 5s; voltando ao Google Maps"
                } else {
                    "Oferta durante navegação fechada pelo voltar após 5s; voltando ao Google Maps"
                }
            )
            mainHandler.postDelayed({ bringGoogleMapsToFront() }, 700L)
        }
        duringRideRejectRunnables[spec.id] = runnable
        mainHandler.postDelayed(runnable, REJECT_DELAY_MS)
    }

    private fun isNavigationActiveRecently(): Boolean {
        val seenAt = lastMapsForegroundAt
        if (seenAt <= 0L) return false
        return System.currentTimeMillis() - seenAt <= NAVIGATION_RECENT_MS
    }

    private fun performRejectClickOrGesture(root: AccessibilityNodeInfo): Boolean {
        val denyKeywords = listOf("recusar", "rejeitar", "decline")
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var bounds: Rect? = null

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val label = "${node.text?.toString().orEmpty()} ${node.contentDescription?.toString().orEmpty()}"
                .lowercase()
                .trim()
            if (label.isNotBlank() && denyKeywords.any { label.contains(it) }) {
                var target: AccessibilityNodeInfo? = node
                while (target != null && !target.isClickable) {
                    target = target.parent
                }
                val rect = Rect()
                (target ?: node).getBoundsInScreen(rect)
                if (!rect.isEmpty && rect.width() > 10 && rect.height() > 10) {
                    bounds = rect
                }
                if (target != null && target.isEnabled &&
                    target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                ) {
                    return true
                }
                var parent = node.parent
                var depth = 0
                while (parent != null && depth < 4) {
                    val pRect = Rect()
                    parent.getBoundsInScreen(pRect)
                    if (!pRect.isEmpty && pRect.width() > rect.width() + 20) {
                        bounds = pRect
                        break
                    }
                    parent = parent.parent
                    depth++
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val target = bounds ?: return false
        val path = Path().apply {
            moveTo(target.exactCenterX(), target.exactCenterY())
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 45L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    /**
     * Traz a tarefa existente do app de navegação (Google Maps ou Waze) para a
     * frente sem pedir uma nova navegação. O intent `google.navigation:` abria
     * o diálogo "Sair da navegação?"; o launch intent apenas reordena a tarefa.
     */
    private fun bringNavigationAppToFront() {
        // Detecta qual app de navegação estava em primeiro plano por último
        val navPackage = when (lastNavigationPackage) {
            WAZE_PACKAGE -> WAZE_PACKAGE
            else -> MAPS_PACKAGE
        }
        val intent = packageManager.getLaunchIntentForPackage(navPackage)?.apply {
            // O launch intent padrão traz RESET_TASK_IF_NEEDED, que pode voltar
            // o app para a tela inicial e perder a navegação em andamento.
            // flags &= ~RESET funciona no minSdk 24 (removeFlags é API 26).
            this.flags = this.flags and Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED.inv()
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT
            )
        } ?: return
        if (runCatching { startActivity(intent); true }.getOrDefault(false)) {
            lastMapsForegroundAt = System.currentTimeMillis()
        }
    }

    /** Mantido para compatibilidade - chama bringNavigationAppToFront. */
    private fun bringGoogleMapsToFront() = bringNavigationAppToFront()

    private fun performAutoAcceptClickOrGesture(root: AccessibilityNodeInfo): Boolean {        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val acceptKeywords = listOf(
            "aceitar", "accept", "pegar corrida", "confirmar corrida", "confirmar",
            "deslize", "arraste", "slide", "arrastar"
        )
        val denyKeywords = listOf("recusar", "rejeitar", "decline", "cancelar")
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        var handleBounds: Rect? = null
        var trackBounds: Rect? = null

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val label = "${node.text?.toString().orEmpty()} ${node.contentDescription?.toString().orEmpty()}"
                .lowercase()
                .trim()
            if (label.isNotBlank() &&
                acceptKeywords.any { label.contains(it) } &&
                denyKeywords.none { label.contains(it) }
            ) {
                var target: AccessibilityNodeInfo? = node
                while (target != null && !target.isClickable) {
                    target = target.parent
                }
                val rect = Rect()
                (target ?: node).getBoundsInScreen(rect)
                if (!rect.isEmpty && rect.width() > 10 && rect.height() > 10) {
                    handleBounds = rect
                }
                if (target != null && target.isEnabled &&
                    target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                ) {
                    return true
                }
                var parent = node.parent
                var depth = 0
                while (parent != null && depth < 3) {
                    val pRect = Rect()
                    parent.getBoundsInScreen(pRect)
                    if (pRect.width() > rect.width() + 20) {
                        trackBounds = pRect
                        break
                    }
                    parent = parent.parent
                    depth++
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val handle = handleBounds ?: return false
        val endX = ((trackBounds?.right?.toFloat()?.minus(14f * density))
            ?: (handle.centerX() + screenWidth * 0.55f))
            .coerceAtMost(screenWidth - 4f * density)
        val startX = handle.centerX().toFloat()
        val y = handle.centerY().toFloat()

        // Plataformas com "deslize para aceitar": arrasta o botao ate o fim.
        if (kotlin.math.abs(endX - startX) > 40f * density) {
            val path = Path().apply {
                moveTo(startX, y)
                lineTo(endX, y)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 380L))
                .build()
            if (dispatchGesture(gesture, null, null)) return true
        }

        // Fallback: toque no centro.
        val tapPath = Path().apply { moveTo(startX, y) }
        val tapGesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(tapPath, 0L, 45L))
            .build()
        return dispatchGesture(tapGesture, null, null)
    }

    companion object {
        const val SETTLE_MS = 150L
        /** Teto de varredura da árvore por rajada de eventos do mesmo app. */
        const val TREE_READ_INTERVAL_MS = 700L
        /**
         * Mesmo com sinal de oferta no evento (valor + distância), duas
         * leituras em menos de 300 ms não mudam nada: a tela ainda está
         * montando. Evita varrer a árvore a cada frame de contador animado.
         */
        const val QUICK_TREE_READ_FLOOR_MS = 300L
        /** Orçamento duro de nós por varredura: limita IPC na main thread. */
        const val MAX_NODES_PER_SCAN = 600
        const val MAX_TEXTS_PER_SCAN = 120
        const val MAX_TREE_DEPTH = 16
        // Releitura rapida: cards que montam em pedacos precisam de uma nova
        // chance logo, nao 300ms depois. 120ms + 240ms cobre o pior caso sem
        // segurar o semaforo.
        const val RETRY_MS = 120L
        // Quando o embarque ainda nao foi lido (card carregando aos poucos),
        // o robo nao abandona de imediato: tenta reler por ate 3 segundos
        // antes de seguir com o que tem (embarque 0). O engine nao recusa mais
        // so por embarque nao lido, mas ainda aplica o filtro de embarque
        // distante se o valor vier a ser lido.
        const val EMBARQUE_READ_TIMEOUT_MS = 3000L
        const val EMBARQUE_RETRY_MS = 200L
        const val MIN_INTERVAL_MS = 300L
        /**
         * A mesma oferta pode ficar na tela por minutos e o embarque muda
         * enquanto o motorista se aproxima. 5 min evita registrar a mesma
         * oferta de novo (o caso real tinha 3 min entre as leituras).
         */
        const val DEDUPE_WINDOW_MS = 5 * 60_000L
        // Sinal rápido de distância para o caminho imediato do card.
        private val QUICK_DIST_REGEX = Regex(
            """\d+(?:[.,]\d+)?\s*(?:km|metros?|m(?![a-zA-Z/]))""",
            RegexOption.IGNORE_CASE
        )
        const val PENDING_PROBE_MS = 600L
        const val PENDING_TIMEOUT_MS = 150_000L
        const val AUTO_CONFIRM_TIMEOUT_MS = 12_000L
        const val RIDE_WATCH_MS = 5_000L
        const val RIDE_WATCH_MAX_MS = 4 * 60 * 60 * 1000L
        const val REJECT_DELAY_MS = 5_000L
        const val CARD_RENDER_CHECK_MS = 1_000L
        /** Vale reusar o texto coletado no evento se ele é desta rajada. */
        const val CACHED_TEXT_TTL_MS = 750L
        /** Intervalo mínimo entre prints de ofertas (aparelho fraco). */
        const val MIN_CAPTURE_INTERVAL_MS = 1_500L
        const val NAVIGATION_RECENT_MS = 5 * 60 * 1000L
        const val MAPS_PACKAGE = "com.google.android.apps.maps"
        const val WAZE_PACKAGE = "com.waze"
        const val CANDIDATE_PREFIX = "candidate:"
        const val CANDIDATE_THROTTLE_MS = 60_000L
        private val RATING_ANCHORS = listOf(
            "avalie o passageiro", "avaliar passageiro", "avaliacao do passageiro",
            "como foi a viagem", "como foi sua viagem", "enviar avaliacao", "enviar avaliação",
            "obrigado por viajar", "obrigado por dirigir", "toque nas estrelas",
            "quantas estrelas", "sua avaliacao", "sua avaliação"
        )
        private val LOST_ANCHORS = listOf(
            "melhor posicionado", "outro motorista", "corrida cancelada",
            "oferta expirou", "nao foi possivel"
        )
        private const val GATE_LOG_THROTTLE_MS = 2500L
    }
}
