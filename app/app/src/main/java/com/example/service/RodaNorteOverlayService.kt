package com.example.service

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.example.core.network.PlatformLogoCache
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import com.example.RodaNorteApp
import com.example.data.repository.DetectedOfferOutcome
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SemaphoreOverlayStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class RodaNorteOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var overlayRoot: View? = null
    private var dismissRunnable: Runnable? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var progressAnimator: ValueAnimator? = null

    private var floatingBotOverlay: FloatingBotBubbleOverlay? = null
    private var bubbleObserverJob: Job? = null
    /** Reanexação agendada da bolha ao sair do app (ver applyBubbleVisibility). */
    private var pendingBubbleAttach: Runnable? = null
    private var pendingBubbleVisualState: BotBubbleColorState = BotBubbleColorState.GRAY
    private var pendingBubbleMapsActive: Boolean = false
    private var unlockWarningRoot: View? = null
    private var unlockCountdownRunnable: Runnable? = null
    private var unlockCountdownLabel: TextView? = null
    private var unlockCountdownProgress: ProgressBar? = null
    private var unlockWarningReason: String = ""
    private var unlockWarningAnimator: ObjectAnimator? = null
    private var botNoticeRoot: View? = null
    private var botNoticeRunnable: Runnable? = null
    private var lastAutoAcceptEnabled: Boolean? = null
    /** true depois do startForeground; evita republicar a notificação do serviço. */
    private var foregroundStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startBubbleStateObserver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Só força a promoção quando o serviço veio de um startForegroundService
        // (obrigatório chamar startForeground) ou quando ainda não está em
        // primeiro plano. Nos demais intents usamos startService e não
        // republicamos a notificação que o motorista pode ter dispensado.
        val forcePromote = pendingForegroundStart
        pendingForegroundStart = false
        if (!startForegroundSafely(forcePromote)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent == null) return START_NOT_STICKY

        when (intent.action) {
            ACTION_WARM_UP -> {
                // Só aquece o serviço: mantém a notificação pronta para o
                // primeiro card aparecer sem atraso de criação de serviço.
                return START_STICKY
            }

            ACTION_DISMISS -> {
                // Fecha só o card do overlay. A notificação da oferta é o
                // registro da ÚLTIMA oferta e fica no shade até a próxima
                // substituí-la (ou o motorista dispensar).
                removeCurrentOverlay()
                // NAO encerra o servico: no Android 15 reiniciar um foreground
                // service em segundo plano pode ser bloqueado e o proximo card
                // nao apareceria. O servico fica aquecido para a proxima oferta.
                return START_STICKY
            }

            ACTION_HIDE_FLOATING_BOT -> {
                detachFloatingBotBubble()
                if (overlayRoot == null) stopSelf()
                return START_NOT_STICKY
            }

            ACTION_SYNC_FLOATING_BOT -> {
                if (Settings.canDrawOverlays(this)) {
                    syncBubbleNow()
                }
                return START_STICKY
            }

            ACTION_REQUEST_UNLOCK -> {
                showUnlockWarning(intent.getStringExtra(EXTRA_UNLOCK_REASON).orEmpty())
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            lastCardError = "Permissão de sobreposição desativada."
            Log.e(TAG, "Card nao exibido: permissao de sobreposicao desativada.")
            return START_NOT_STICKY
        }
        lastCardError = null
        lastCardRenderedAtMillis = 0L
        lastCardRequestedAtMillis = System.currentTimeMillis()

        val spec = OverlayRenderSpec(
            rideId = intent.getLongExtra(EXTRA_RIDE_ID, -1L),
            platformName = intent.getStringExtra(EXTRA_PLATFORM) ?: "App",
            fareBrl = intent.getDoubleExtra(EXTRA_FARE_BRL, 0.0),
            perKm = intent.getDoubleExtra(EXTRA_PER_KM, 0.0),
            perHour = intent.getDoubleExtra(EXTRA_PER_HOUR, 0.0),
            perMinute = intent.getDoubleExtra(EXTRA_PER_MINUTE, 0.0),
            netProfitBrl = intent.getDoubleExtra(EXTRA_NET_PROFIT, 0.0),
            marginPct = intent.getDoubleExtra(EXTRA_MARGIN_PCT, 0.0),
            costBrl = intent.getDoubleExtra(EXTRA_COST_BRL, 0.0),
            costPerKmBrl = intent.getDoubleExtra(EXTRA_COST_PER_KM, 0.0),
            logoBitmap = PlatformLogoCache.bitmapFor(intent.getStringExtra(EXTRA_PLATFORM_PACKAGE)),
            distanceKm = intent.getDoubleExtra(EXTRA_DISTANCE_KM, 0.0),
            durationMin = intent.getIntExtra(EXTRA_DURATION_MIN, 0),
            originDest = intent.getStringExtra(EXTRA_ROUTE).orEmpty(),
            neighborhoodLabel = intent.getStringExtra(EXTRA_NEIGHBORHOOD).orEmpty(),
            grade = runCatching {
                SemaphoreGrade.valueOf(intent.getStringExtra(EXTRA_GRADE) ?: SemaphoreGrade.MEDIA.name)
            }.getOrDefault(SemaphoreGrade.MEDIA),
            risk = runCatching {
                NeighborhoodRisk.valueOf(intent.getStringExtra(EXTRA_RISK) ?: NeighborhoodRisk.DESCONHECIDO.name)
            }.getOrDefault(NeighborhoodRisk.DESCONHECIDO),
            durationSec = intent.getIntExtra(EXTRA_DURATION_SEC, 25).coerceIn(5, 60),
            profitMode = runCatching {
                ProfitDisplayMode.valueOf(intent.getStringExtra(EXTRA_PROFIT_MODE) ?: ProfitDisplayMode.NET_VALUE.name)
            }.getOrDefault(ProfitDisplayMode.NET_VALUE),
            regMode = runCatching {
                OverlayRegistrationMode.valueOf(
                    intent.getStringExtra(EXTRA_REG_MODE) ?: OverlayRegistrationMode.AUTO_REGISTER.name
                )
            }.getOrDefault(OverlayRegistrationMode.AUTO_REGISTER),
            autoAccepted = intent.getBooleanExtra(EXTRA_AUTO_ACCEPTED, false),
            style = runCatching {
                SemaphoreOverlayStyle.valueOf(
                    intent.getStringExtra(EXTRA_OVERLAY_STYLE) ?: SemaphoreOverlayStyle.CLASSICO_VERTICAL.name
                )
            }.getOrDefault(SemaphoreOverlayStyle.CLASSICO_VERTICAL),
            opacityPercent = intent.getIntExtra(EXTRA_OVERLAY_OPACITY, 94).coerceIn(65, 100),
            showPerKm = intent.getBooleanExtra(EXTRA_SHOW_PER_KM, true),
            showPerHour = intent.getBooleanExtra(EXTRA_SHOW_PER_HOUR, true),
            showProfit = intent.getBooleanExtra(EXTRA_SHOW_PROFIT, true),
            showPerMinute = intent.getBooleanExtra(EXTRA_SHOW_PER_MINUTE, false),
            scalePercent = intent.getIntExtra(EXTRA_OVERLAY_SCALE, 100).coerceIn(60, 110),
            positionXPercent = intent.getIntExtra(EXTRA_POS_X, 50).coerceIn(0, 100),
            positionYPercent = intent.getIntExtra(EXTRA_POS_Y, 14).coerceIn(0, 100),
            targetPerKmBrl = intent.getDoubleExtra(EXTRA_TARGET_PER_KM, 1.80),
            pickupDistanceKm = intent.getDoubleExtra(EXTRA_PICKUP_KM, 0.9),
            rentabilityScore = intent.getIntExtra(EXTRA_SCORE, 72).coerceIn(0, 100),
            returnPotentialLabel = intent.getStringExtra(EXTRA_RETURN_POTENTIAL) ?: "Médio",
            smartAlertMessage = intent.getStringExtra(EXTRA_SMART_ALERT),
            etaEstimated = intent.getBooleanExtra(EXTRA_ETA_ESTIMATED, false)
        )

        if (intent.getBooleanExtra(EXTRA_VIBRATE, true)) {
            vibrateOffer()
        }
        showSemaphoreCard(spec)
        return START_NOT_STICKY
    }

    private fun vibrateOffer() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(
                        180L,
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                vibrator?.vibrate(180L)
            }
        }
    }

    private fun startBubbleStateObserver() {
        val app = application as? RodaNorteApp ?: return
        val container = app.container
        bubbleObserverJob?.cancel()
        bubbleObserverJob = scope.launch {
            combine(
                container.overlayRobotConfigStore.configFlow,
                container.robotRuntimeController.state,
                container.authRepository.activeSessionFlow
            ) { config, runtime, session ->
                Triple(config, runtime, session?.driver?.robotEnabled ?: true)
            }.collect { (config, runtime, robotEnabled) ->
                mainHandler.post {
                    val previousAuto = lastAutoAcceptEnabled
                    lastAutoAcceptEnabled = config.autoAcceptEnabled
                    if (previousAuto != null && previousAuto != config.autoAcceptEnabled) {
                        if (config.autoAcceptEnabled) {
                            showBotNotice("BOT ATIVADO\nSeguindo as regras", positive = true)
                        } else if (!runtime.isHardLocked) {
                            showBotNotice("BOT DESATIVADO\nApenas leitura", positive = false)
                        }
                    }
                    if (!Settings.canDrawOverlays(this@RodaNorteOverlayService)) return@post
                    val visualState = when {
                        runtime.isHardLocked -> BotBubbleColorState.RED
                        config.autoAcceptEnabled -> BotBubbleColorState.GREEN
                        else -> BotBubbleColorState.GRAY
                    }
                    // Dentro do próprio RodaNorte a bolha se esconde: ela
                    // tampava sino/engrenagem e o toque nela ligava o
                    // auto-aceite. Preferência e auto-aceite não mudam.
                    applyBubbleVisibility(
                        shouldShow = BotBubblePolicy.shouldShowBubble(
                            preferenceEnabled = config.floatingBotBubbleEnabled,
                            robotEnabled = robotEnabled,
                            ownAppInForeground = runtime.ownAppInForeground
                        ),
                        visualState = visualState,
                        mapsActive = runtime.mapsForeground
                    )
                }
            }
        }
    }

    private fun syncBubbleNow() {
        val app = application as? RodaNorteApp ?: return
        val container = app.container
        scope.launch {
            val config = container.overlayRobotConfigStore.getCurrent()
            val runtime = container.robotRuntimeController.state.value
            val robotEnabled = container.authRepository.activeSessionFlow.firstOrNull()?.driver?.robotEnabled ?: true
            mainHandler.post {
                val visualState = when {
                    runtime.isHardLocked -> BotBubbleColorState.RED
                    config.autoAcceptEnabled -> BotBubbleColorState.GREEN
                    else -> BotBubbleColorState.GRAY
                }
                applyBubbleVisibility(
                    shouldShow = BotBubblePolicy.shouldShowBubble(
                        preferenceEnabled = config.floatingBotBubbleEnabled,
                        robotEnabled = robotEnabled,
                        ownAppInForeground = runtime.ownAppInForeground
                    ),
                    visualState = visualState,
                    mapsActive = runtime.mapsForeground
                )
            }
        }
    }

    /**
     * Único caminho de mostrar/esconder a bolha. Esconder é imediato (entrou
     * no próprio app ou desligou a preferência). Mostrar, quando ela ainda
     * não está anexada, espera a transição de saída do app terminar para não
     * piscar por cima do RodaNorte; já anexada, só atualiza o estado.
     */
    private fun applyBubbleVisibility(
        shouldShow: Boolean,
        visualState: BotBubbleColorState,
        mapsActive: Boolean
    ) {
        if (!shouldShow) {
            detachFloatingBotBubble()
            return
        }
        if (floatingBotOverlay?.isAttached() == true) {
            cancelPendingBubbleAttach()
            attachOrUpdateFloatingBot(visualState, mapsActive)
            return
        }
        pendingBubbleVisualState = visualState
        pendingBubbleMapsActive = mapsActive
        if (pendingBubbleAttach != null) return
        val runnable = Runnable {
            pendingBubbleAttach = null
            // Confere de novo na hora de anexar: o motorista pode ter
            // voltado ao RodaNorte dentro do atraso.
            val runtime = (application as? RodaNorteApp)
                ?.container?.robotRuntimeController?.state?.value
            if (runtime?.ownAppInForeground == true) return@Runnable
            if (!Settings.canDrawOverlays(this)) return@Runnable
            attachOrUpdateFloatingBot(pendingBubbleVisualState, pendingBubbleMapsActive)
        }
        pendingBubbleAttach = runnable
        mainHandler.postDelayed(runnable, BUBBLE_REATTACH_DELAY_MS)
    }

    private fun cancelPendingBubbleAttach() {
        pendingBubbleAttach?.let { mainHandler.removeCallbacks(it) }
        pendingBubbleAttach = null
    }

    private fun attachOrUpdateFloatingBot(visualState: BotBubbleColorState, mapsActive: Boolean) {
        val wm = windowManager ?: return
        val app = application as? RodaNorteApp ?: return
        val container = app.container

        if (floatingBotOverlay == null) {
            floatingBotOverlay = FloatingBotBubbleOverlay(
                context = this,
                windowManager = wm,
                onShortTap = { tappedState ->
                    when (tappedState) {
                        BotBubbleColorState.RED -> {
                            RodaNorteOverlayService.requestUnlock(
                                this,
                                "Destravado pela bolha vermelha"
                            )
                        }
                        BotBubbleColorState.GREEN -> {
                            scope.launch {
                                container.overlayRobotConfigStore.update { it.copy(autoAcceptEnabled = false) }
                            }
                        }
                        BotBubbleColorState.GRAY -> {
                            scope.launch {
                                container.overlayRobotConfigStore.update { it.copy(autoAcceptEnabled = true) }
                            }
                        }
                    }
                },
                onHoldStopCompleted = {
                    scope.launch {
                        container.overlayRobotConfigStore.update {
                            it.copy(
                                autoAcceptEnabled = false,
                                floatingBotBubbleEnabled = false
                            )
                        }
                    }
                    detachFloatingBotBubble()
                    Toast.makeText(this, "Bot parado e botão oculto", Toast.LENGTH_SHORT).show()
                    if (overlayRoot == null) stopSelf()
                }
            )
        }
        floatingBotOverlay?.attachOrUpdate(visualState, mapsActive)
        container.robotRuntimeController.setFloatingBubbleAttached(floatingBotOverlay?.isAttached() == true)
    }

    private fun detachFloatingBotBubble() {
        cancelPendingBubbleAttach()
        floatingBotOverlay?.detach()
        (application as? RodaNorteApp)?.container?.robotRuntimeController?.setFloatingBubbleAttached(false)
    }

    private fun showUnlockWarning(reason: String) {
        val runtime = (application as? RodaNorteApp)?.container?.robotRuntimeController ?: return
        if (!runtime.isBlockedByHardLock()) return
        if (!Settings.canDrawOverlays(this)) {
            RobotUnlock.unlockAndMonitor(this, reason.ifBlank { "Destravado (sem permissão de overlay)" })
            Toast.makeText(
                this,
                "BOT DESTRAVADO — monitorando novas corridas",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val wm = windowManager ?: return
        removeUnlockWarning()
        unlockWarningReason = reason.ifBlank { "Corrida finalizada" }
        playBeep(ToneGenerator.TONE_PROP_BEEP2)

        val danger = Color.parseColor("#F59E0B")
        val yellow = Color.parseColor("#F5B800")
        val textSecondary = Color.parseColor("#94A3B8")
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2131A2E"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(2), danger)
            }
            isClickable = true
            contentDescription = "O bot será destravado em 5 segundos e voltará a monitorar. Toque para manter travado."
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "BOT SERÁ DESTRAVADO"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(danger)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
        }
        val countdown = TextView(this).apply {
            text = "5s"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTextColor(yellow)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.END
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(countdown, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        card.addView(header)

        val reasonView = TextView(this).apply {
            text = unlockWarningReason
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(textSecondary)
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(2), 0, dp(6))
        }
        card.addView(reasonView)

        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 5000
            this.progress = 5000
            progressTintList = android.content.res.ColorStateList.valueOf(yellow)
            progressBackgroundTintList =
                android.content.res.ColorStateList.valueOf(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(4)
            )
        }
        card.addView(progress)

        val hint = TextView(this).apply {
            text = "Toque para manter travado. Sem toque, o bot volta a monitorar."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setTextColor(textSecondary)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        card.addView(hint)

        card.setOnClickListener { cancelUnlockWarning() }

        val params = WindowManager.LayoutParams(
            minOf(dp(300), resources.displayMetrics.widthPixels - dp(24)),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(96)
        }

        runCatching {
            wm.addView(card, params)
            unlockWarningRoot = card
            unlockCountdownLabel = countdown
            unlockCountdownProgress = progress
        }.onFailure { err ->
            Log.e(TAG, "Falha ao exibir aviso de destravamento", err)
            RobotUnlock.unlockAndMonitor(this, unlockWarningReason)
            Toast.makeText(
                this,
                "BOT DESTRAVADO — monitorando novas corridas",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        card.alpha = 0f
        card.translationY = -dp(18).toFloat()
        card.animate().alpha(1f).translationY(0f).setDuration(220).start()

        var remaining = 5
        val tick = object : Runnable {
            override fun run() {
                if (unlockWarningRoot !== card) return
                if (!runtime.isBlockedByHardLock()) {
                    removeUnlockWarning()
                    return
                }
                remaining -= 1
                unlockCountdownLabel?.text = "${remaining.coerceAtLeast(0)}s"
                unlockCountdownProgress?.progress = (remaining.coerceAtLeast(0) * 1000)
                if (remaining <= 0) {
                    // Destrava e volta a monitorar: o aviso "BOT ATIVADO" sai
                    // do observador da configuração, que vê o auto-aceite ligar.
                    RobotUnlock.unlockAndMonitor(this@RodaNorteOverlayService, unlockWarningReason)
                    playBeep(ToneGenerator.TONE_PROP_ACK)
                    mainHandler.postDelayed({ removeUnlockWarning() }, 350L)
                } else {
                    unlockCountdownLabel?.animate()?.scaleX(1.18f)?.scaleY(1.18f)
                        ?.setDuration(120)?.withEndAction {
                            unlockCountdownLabel?.animate()?.scaleX(1f)?.scaleY(1f)
                                ?.setDuration(140)?.start()
                        }?.start()
                    mainHandler.postDelayed(this, 1000L)
                }
            }
        }
        unlockCountdownRunnable = tick
        mainHandler.postDelayed(tick, 1000L)
    }

    private fun cancelUnlockWarning() {
        removeUnlockWarning()
        runCatching {
            Toast.makeText(this, "Trava mantida no bot", Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeUnlockWarning() {
        unlockCountdownRunnable?.let { mainHandler.removeCallbacks(it) }
        unlockCountdownRunnable = null
        unlockWarningAnimator?.cancel()
        unlockWarningAnimator = null
        unlockCountdownLabel?.animate()?.cancel()
        unlockCountdownLabel = null
        unlockCountdownProgress = null
        unlockWarningRoot?.let { view ->
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        unlockWarningRoot = null
    }

    private fun playBeep(tone: Int) {
        runCatching {
            val generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            generator.startTone(tone, 180)
            mainHandler.postDelayed({ runCatching { generator.release() } }, 320L)
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun startForegroundSafely(force: Boolean = false): Boolean {
        if (foregroundStarted && !force) return true
        return try {
            val notification: Notification = ServiceStatusNotifier.build(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    ServiceStatusNotifier.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(ServiceStatusNotifier.NOTIFICATION_ID, notification)
            }
            foregroundStarted = true
            true
        } catch (err: Throwable) {
            lastCardError = "Serviço em primeiro plano recusado pelo Android: ${err.javaClass.simpleName}"
            Log.e(
                TAG,
                "startForeground falhou (sdk=${Build.VERSION.SDK_INT}, " +
                    "canDrawOverlays=${Settings.canDrawOverlays(this)})",
                err
            )
            false
        }
    }

    private fun showSemaphoreCard(spec: OverlayRenderSpec) {
        removeCurrentOverlay()
        lastCardRenderedAtMillis = 0L
        lastCardError = null

        val onClose = { removeCurrentOverlay() }
        val built = try {
            OverlayViewBuilders.build(
                context = this,
                spec = spec,
                onClose = onClose
            )
        } catch (err: Throwable) {
            Log.e(TAG, "Falha ao montar o card no estilo ${spec.style}; usando o basico", err)
            try {
                OverlayViewBuilders.build(
                    context = this,
                    spec = spec.copy(style = SemaphoreOverlayStyle.CLASSICO_VERTICAL),
                    onClose = onClose
                )
            } catch (fallbackErr: Throwable) {
                Log.e(TAG, "Falha ao montar o card mesmo no estilo basico", fallbackErr)
                lastCardError = "Falha ao montar o card: ${fallbackErr.javaClass.simpleName}"
                runCatching {
                    Toast.makeText(this, "RodaNorte: falha ao montar o card", Toast.LENGTH_LONG).show()
                }
                return
            }
        }
        val content = built.root
        val dm = resources.displayMetrics
        // O card é SEMPRE montado na largura natural do modelo (onde todos os
        // elementos cabem) e o ajuste de tamanho reduz o card inteiro de forma
        // proporcional, como um zoom. Assim nenhum texto é reflowado, cortado
        // ou escondido: letras e elementos continuam presentes em qualquer %.
        val requestedScale = spec.scalePercent.coerceIn(40, 110) / 100f
        val naturalWidthPx = dp(built.widthDp)
            .coerceAtMost((dm.widthPixels - dp(4)).coerceAtLeast(dp(160)))
        val maxScale = (dm.widthPixels - dp(4)).toFloat() / naturalWidthPx.toFloat()
        val scale = requestedScale.coerceAtMost(maxScale).coerceAtLeast(0.5f)

        if (spec.regMode == OverlayRegistrationMode.TAP_TO_REGISTER && spec.rideId > 0L) {
            content.setOnClickListener {
                scope.launch {
                    (application as? RodaNorteApp)?.container?.driverRepository
                        ?.acceptTouchedRide(spec.rideId, autoAcceptedByRobot = false)
                }
                removeCurrentOverlay()
            }
        } else {
            content.isClickable = false
        }

        val wrapper = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }
        content.layoutParams = FrameLayout.LayoutParams(naturalWidthPx, FrameLayout.LayoutParams.WRAP_CONTENT)
        wrapper.addView(content)
        wrapper.measure(
            MeasureSpec.makeMeasureSpec(naturalWidthPx, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        val naturalHeightPx = content.measuredHeight.takeIf { it > 0 } ?: dp(320)
        // Depois de medir, fixa o layout do conteúdo no tamanho natural: a
        // janela é menor, mas o card é desenhado no tamanho cheio e reduzido
        // pelo scale. Nenhum texto quebra/é cortado por causa do tamanho.
        content.layoutParams = FrameLayout.LayoutParams(naturalWidthPx, naturalHeightPx)
        content.pivotX = 0f
        content.pivotY = 0f
        content.scaleX = scale
        content.scaleY = scale
        val contentHeight = (naturalHeightPx * scale).toInt() + dp(6)

        val overlayWidthPx = (naturalWidthPx * scale).toInt().coerceAtLeast(dp(120))
        val overlayHeightPx = contentHeight.coerceAtLeast(dp(80))
        val estimatedHeightPx = overlayHeightPx
        val availWidth = (dm.widthPixels - overlayWidthPx).coerceAtLeast(0)
        val maxY = (dm.heightPixels - estimatedHeightPx).coerceAtLeast(0)
        val minY = dp(24).coerceAtMost(maxY)
        val availHeight = maxY

        // Posição fixa conforme configuração exata do usuário (arraste desabilitado).
        val params = WindowManager.LayoutParams(
            overlayWidthPx,
            overlayHeightPx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((spec.positionXPercent / 100f) * availWidth).toInt().coerceIn(0, availWidth)
            y = ((spec.positionYPercent / 100f) * availHeight).toInt().coerceIn(minY, maxY)
        }

        // A raiz da janela é o wrapper já reduzido; o card interno é escalado
        // uniformemente para caber sem reflow de texto.
        val root = wrapper

        runCatching {
            windowManager?.addView(root, params)
            overlayRoot = root
            lastCardRenderedAtMillis = System.currentTimeMillis()
        }.onFailure { err ->
            lastCardError = "Falha ao adicionar o card: ${err.javaClass.simpleName}"
            Log.e(TAG, "Falha ao exibir o card do overlay (addView)", err)
            runCatching {
                Toast.makeText(this, "RodaNorte: não foi possível exibir o card", Toast.LENGTH_LONG).show()
            }
            return
        }

        // O measure inicial pode ficar curto quando um texto quebra de linha
        // (ex.: bairro/rota longos) e cortar o rodapé/progresso. Depois do
        // layout real, cresce a janela se o conteúdo escalado passou do tamanho.
        content.post {
            runCatching {
                val needed = (content.height * scale).toInt() + dp(2)
                if (needed > params.height) {
                    params.height = needed
                    windowManager?.updateViewLayout(root, params)
                }
            }
        }

        // Confirma se a janela realmente ficou visivel. Apps da plataforma
        // podem esconder overlays (HIDE_OVERLAY_WINDOWS) sem dar erro, e nesse
        // caso o addView "funciona" mas o motorista nao ve nada.
        mainHandler.postDelayed({
            val attached = root.isAttachedToWindow
            val shown = root.isShown
            val visibility = root.windowVisibility
            if (!attached || !shown || visibility != View.VISIBLE) {
                lastCardRenderedAtMillis = 0L
                lastCardError = "A plataforma ocultou o card (proteção contra overlay)."
                Log.e(
                    TAG,
                    "Card adicionado mas NAO visivel (attached=$attached shown=$shown " +
                        "windowVisibility=$visibility). O app da plataforma pode estar ocultando overlays."
                )
            }
        }, 500)

        root.alpha = 0f
        root.translationY = -28f
        root.scaleX = 0.94f
        root.scaleY = 0.94f
        root.animate()
            // Opacidade do slider vale de verdade (antes sempre 1f): o fundo
            // dos builders agora é sólido e quem manda é o alpha da janela.
            .alpha(spec.opacityPercent.coerceIn(65, 100) / 100f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(260)
            .setInterpolator(DecelerateInterpolator())
            .start()

        pulseAnimator = ObjectAnimator.ofFloat(built.pulseTarget, View.ALPHA, 1f, 0.50f, 1f).apply {
            duration = 950
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        progressAnimator = ValueAnimator.ofInt(1000, 0).apply {
            duration = spec.durationSec * 1000L
            addUpdateListener { anim ->
                built.progressBar.progress = anim.animatedValue as Int
            }
            start()
        }

        dismissRunnable = Runnable {
            // Oferta expirou: só o card do overlay sai. A notificação fica
            // como registro da última oferta até a próxima chegar.
            removeCurrentOverlay()
        }.also {
            mainHandler.postDelayed(it, spec.durationSec * 1000L)
        }
    }

    private fun removeCurrentOverlay() {
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        dismissRunnable = null
        pulseAnimator?.cancel()
        pulseAnimator = null
        progressAnimator?.cancel()
        progressAnimator = null
        overlayRoot?.let { view ->
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        overlayRoot = null
        // A notificação-card NÃO é cancelada aqui: ela é o registro da última
        // oferta e só sai quando outra oferta a substitui (ou quando o próprio
        // motorista a dispensa). Antes ela era cancelada junto com o card e o
        // motorista nunca a encontrava na barra de notificações.
    }

    /**
     * Aviso rápido de ativação/desativação. Nunca ativa o robô: só informa o
     * que o motorista acabou de fazer.
     */
    private fun showBotNotice(text: String, positive: Boolean) {
        val wm = windowManager ?: return
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, text.replace('\n', ' '), Toast.LENGTH_SHORT).show()
            return
        }
        val accent = if (positive) {
            Color.parseColor("#22C55E")
        } else {
            Color.parseColor("#F59E0B")
        }
        val background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(Color.parseColor("#F20B1220"))
            setStroke(dp(1), accent)
        }
        val view = TextView(this).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(accent)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            this.background = background
            elevation = dp(6).toFloat()
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(72)
        }
        removeBotNotice()
        runCatching {
            wm.addView(view, params)
            botNoticeRoot = view
        }.onFailure {
            Toast.makeText(this, text.replace('\n', ' '), Toast.LENGTH_SHORT).show()
            return
        }
        view.alpha = 0f
        view.translationY = -dp(12).toFloat()
        view.animate().alpha(1f).translationY(0f).setDuration(180L).start()
        val runnable = Runnable { removeBotNotice() }
        botNoticeRunnable = runnable
        mainHandler.postDelayed(runnable, 2_300L)
    }

    private fun removeBotNotice() {
        botNoticeRunnable?.let { mainHandler.removeCallbacks(it) }
        botNoticeRunnable = null
        val view = botNoticeRoot ?: return
        botNoticeRoot = null
        runCatching { windowManager?.removeViewImmediate(view) }
    }

    override fun onDestroy() {
        isRunning = false
        instance = null
        foregroundStarted = false
        pendingForegroundStart = false
        bubbleObserverJob?.cancel()
        detachFloatingBotBubble()
        removeCurrentOverlay()
        removeUnlockWarning()
        removeBotNotice()
        // A notificação é compartilhada com o GPS da jornada: se ele ainda
        // estiver ativo, deixa o item no lugar em vez de apagar os dois.
        val mode = if (RodaNorteLocationService.isRunning) {
            STOP_FOREGROUND_DETACH
        } else {
            STOP_FOREGROUND_REMOVE
        }
        runCatching { stopForeground(mode) }
        scope.cancel()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val TAG = "RodaNorteOverlay"

        /** Espera da transição de saída do app antes de reanexar a bolha. */
        private const val BUBBLE_REATTACH_DELAY_MS = 300L
        private const val ACTION_SHOW_OFFER = "com.example.action.SHOW_OFFER"
        private const val ACTION_WARM_UP = "com.example.action.WARM_UP"
        private const val ACTION_DISMISS = "com.example.action.DISMISS"
        private const val ACTION_SYNC_FLOATING_BOT = "com.example.action.SYNC_FLOATING_BOT"
        private const val ACTION_HIDE_FLOATING_BOT = "com.example.action.HIDE_FLOATING_BOT"
        private const val ACTION_REQUEST_UNLOCK = "com.example.action.REQUEST_UNLOCK"

        /** Última vez que um card foi realmente desenhado na tela. */
        @Volatile
        var lastCardRenderedAtMillis: Long = 0L
            private set

        /** Momento do último pedido de card (para saber se a tentativa atual falhou). */
        @Volatile
        var lastCardRequestedAtMillis: Long = 0L
            private set

        /** Motivo legível quando o card não chegou a ficar visível. */
        @Volatile
        var lastCardError: String? = null
            private set

        private const val EXTRA_RIDE_ID = "ride_id"
        private const val EXTRA_PLATFORM = "platform"
        private const val EXTRA_PLATFORM_PACKAGE = "platform_package"
        private const val EXTRA_FARE_BRL = "fare_brl"
        private const val EXTRA_PER_KM = "per_km"
        private const val EXTRA_PER_HOUR = "per_hour"
        private const val EXTRA_PER_MINUTE = "per_minute"
        private const val EXTRA_SHOW_PER_KM = "show_per_km"
        private const val EXTRA_SHOW_PER_HOUR = "show_per_hour"
        private const val EXTRA_SHOW_PROFIT = "show_profit"
        private const val EXTRA_SHOW_PER_MINUTE = "show_per_minute"
        private const val EXTRA_VIBRATE = "overlay_vibrate"
        private const val EXTRA_NET_PROFIT = "net_profit"
        private const val EXTRA_MARGIN_PCT = "margin_pct"
        private const val EXTRA_COST_BRL = "cost_brl"
        private const val EXTRA_COST_PER_KM = "cost_per_km"
        private const val EXTRA_DISTANCE_KM = "distance_km"
        private const val EXTRA_DURATION_MIN = "duration_min"
        private const val EXTRA_ROUTE = "route"
        private const val EXTRA_NEIGHBORHOOD = "neighborhood"
        private const val EXTRA_GRADE = "grade"
        private const val EXTRA_RISK = "risk"
        private const val EXTRA_DURATION_SEC = "duration_sec"
        private const val EXTRA_PROFIT_MODE = "profit_mode"
        private const val EXTRA_REG_MODE = "reg_mode"
        private const val EXTRA_AUTO_ACCEPTED = "auto_accepted"
        private const val EXTRA_OVERLAY_STYLE = "overlay_style"
        private const val EXTRA_OVERLAY_OPACITY = "overlay_opacity"
        private const val EXTRA_OVERLAY_SCALE = "overlay_scale"
        private const val EXTRA_UNLOCK_REASON = "unlock_reason"
        private const val EXTRA_POS_X = "overlay_pos_x"
        private const val EXTRA_POS_Y = "overlay_pos_y"
        private const val EXTRA_TARGET_PER_KM = "target_per_km"
        private const val EXTRA_PICKUP_KM = "pickup_km"
        private const val EXTRA_SCORE = "rentability_score"
        private const val EXTRA_RETURN_POTENTIAL = "return_potential"
        private const val EXTRA_SMART_ALERT = "smart_alert"
        private const val EXTRA_ETA_ESTIMATED = "eta_estimated"

        fun syncFloatingBotBubble(context: Context, enabled: Boolean) {
            if (enabled && !Settings.canDrawOverlays(context)) return
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = if (enabled) ACTION_SYNC_FLOATING_BOT else ACTION_HIDE_FLOATING_BOT
            }
            startCompat(context, intent)
        }

        fun showOffer(context: Context, outcome: DetectedOfferOutcome): Boolean {
            if (!Settings.canDrawOverlays(context)) {
                lastCardError = "Permissão de sobreposição desativada."
                Log.e(TAG, "Sem permissao de sobreposicao: card nao exibido (${outcome.offer.platform.displayName})")
                return false
            }
            lastCardRenderedAtMillis = 0L
            lastCardError = null
            lastCardRequestedAtMillis = System.currentTimeMillis()
            val destNeigh = outcome.evaluation.destinationNeighborhood
            val routeSummary = buildString {
                if (outcome.offer.originText.isNotBlank()) append(outcome.offer.originText)
                if (outcome.offer.destinationText.isNotBlank()) {
                    if (isNotEmpty()) append(" → ")
                    append(outcome.offer.destinationText)
                }
            }
            // Nunca usar o bairro de embarque como se fosse o destino: quando o
            // destino nao foi identificado, o card mostra que falta mapear.
            val neighborhoodSummary = destNeigh.name.ifBlank { "Destino não mapeado" }
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = ACTION_SHOW_OFFER
                putExtra(EXTRA_RIDE_ID, outcome.rideId)
                putExtra(EXTRA_PLATFORM, outcome.offer.platform.displayName)
                putExtra(EXTRA_PLATFORM_PACKAGE, PlatformCatalog.forPlatform(outcome.offer.platform)?.packageName.orEmpty())
                putExtra(EXTRA_FARE_BRL, outcome.offer.fareBrl)
                putExtra(EXTRA_PER_KM, outcome.evaluation.earningsPerKm)
                // R$/h BRUTO, igual ao R$/km do card e à fórmula documentada
                // (valor / tempo). O lucro líquido continua no campo "Lucro" e
                // é ele que decide a nota e os filtros do robô.
                putExtra(EXTRA_PER_HOUR, outcome.evaluation.earningsPerHour)
                putExtra(EXTRA_PER_MINUTE, outcome.evaluation.earningsPerMinute)
                putExtra(EXTRA_SHOW_PER_KM, outcome.config.overlayShowPerKm)
                putExtra(EXTRA_SHOW_PER_HOUR, outcome.config.overlayShowPerHour)
                putExtra(EXTRA_SHOW_PROFIT, outcome.config.overlayShowProfit)
                putExtra(EXTRA_SHOW_PER_MINUTE, outcome.config.overlayShowPerMinute)
                putExtra(EXTRA_VIBRATE, outcome.config.overlayVibrate)
                putExtra(EXTRA_NET_PROFIT, outcome.evaluation.estimatedNetProfitBrl)
                putExtra(EXTRA_MARGIN_PCT, outcome.evaluation.profitMarginPercent)
                putExtra(EXTRA_COST_BRL, outcome.evaluation.estimatedCostBrl)
                putExtra(EXTRA_COST_PER_KM, outcome.evaluation.costPerKmBrl)
                putExtra(EXTRA_DISTANCE_KM, outcome.evaluation.totalDistanceKm)
                // Mostra o mesmo tempo usado no R$/h (estimado pela distância).
                putExtra(EXTRA_DURATION_MIN, outcome.evaluation.totalMinutes)
                putExtra(EXTRA_ROUTE, routeSummary)
                putExtra(EXTRA_NEIGHBORHOOD, neighborhoodSummary)
                putExtra(EXTRA_GRADE, outcome.evaluation.semaphoreGrade.name)
                putExtra(EXTRA_RISK, destNeigh.risk.name)
                putExtra(EXTRA_DURATION_SEC, outcome.config.overlayDurationSeconds)
                putExtra(EXTRA_PROFIT_MODE, outcome.config.profitDisplayMode.name)
                putExtra(EXTRA_REG_MODE, outcome.config.registrationMode.name)
                putExtra(EXTRA_AUTO_ACCEPTED, outcome.evaluation.autoAcceptApproved)
                putExtra(EXTRA_OVERLAY_STYLE, outcome.config.overlayStyle.name)
                putExtra(EXTRA_OVERLAY_OPACITY, outcome.config.overlayOpacityPercent)
                putExtra(EXTRA_OVERLAY_SCALE, outcome.config.overlayScalePercent)
                putExtra(EXTRA_POS_X, outcome.config.overlayPositionXPercent)
                putExtra(EXTRA_POS_Y, outcome.config.overlayPositionYPercent)
                putExtra(EXTRA_TARGET_PER_KM, outcome.config.targetPerKmBrl)
                putExtra(EXTRA_PICKUP_KM, outcome.offer.pickupDistanceKm)
                putExtra(EXTRA_SCORE, outcome.evaluation.rentabilityScore)
                putExtra(EXTRA_RETURN_POTENTIAL, outcome.evaluation.returnPotentialLabel)
                putExtra(EXTRA_ETA_ESTIMATED, outcome.evaluation.timeEstimated)
                outcome.evaluation.smartAlertMessage?.let { putExtra(EXTRA_SMART_ALERT, it) }
            }
            return startCompat(context, intent)
        }

        fun showPreviewSample(
            context: Context,
            config: RideEvaluationConfig,
            grade: SemaphoreGrade
        ) {
            if (!Settings.canDrawOverlays(context)) return
            val fare: Double
            val perKm: Double
            val perHour: Double
            val profit: Double
            val marginPct: Double
            val risk: NeighborhoodRisk
            val score: Int
            val returnLabel: String
            val smartAlert: String?
            when (grade) {
                SemaphoreGrade.CATASTROFE -> {
                    fare = 8.90; perKm = 0.95; perHour = 19.0; profit = -1.20; marginPct = -13.5
                    risk = NeighborhoodRisk.RUIM; score = 12; returnLabel = "Baixo"
                    smartAlert = "Catástrofe: paga para trabalhar"
                }
                SemaphoreGrade.EXTRAORDINARIA -> {
                    fare = 27.90; perKm = 4.10; perHour = 103.0; profit = 23.80; marginPct = 85.3
                    risk = NeighborhoodRisk.BOM; score = 97; returnLabel = "Alto"
                    smartAlert = "Oferta extraordinária • Retorno alto"
                }
                SemaphoreGrade.OTIMA -> {
                    fare = 20.80; perKm = 3.35; perHour = 85.5; profit = 16.50; marginPct = 79.3
                    risk = NeighborhoodRisk.BOM; score = 92; returnLabel = "Alto"
                    smartAlert = "Zona favorável • Retorno alto"
                }
                SemaphoreGrade.BOA -> {
                    fare = 13.20; perKm = 2.45; perHour = 62.0; profit = 9.40; marginPct = 71.2
                    risk = NeighborhoodRisk.MEDIO; score = 78; returnLabel = "Médio"
                    smartAlert = "Destino com demanda moderada"
                }
                SemaphoreGrade.MEDIA -> {
                    fare = 12.90; perKm = 1.72; perHour = 41.0; profit = 7.70; marginPct = 59.7
                    risk = NeighborhoodRisk.MEDIO; score = 58; returnLabel = "Médio"
                    smartAlert = "Destino com demanda moderada"
                }
                SemaphoreGrade.RUIM -> {
                    fare = 9.45; perKm = 1.05; perHour = 24.5; profit = 2.55; marginPct = 27.0
                    risk = NeighborhoodRisk.RUIM; score = 26; returnLabel = "Baixo"
                    smartAlert = "Área de risco (São Pedro)"
                }
            }
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = ACTION_SHOW_OFFER
                putExtra(EXTRA_RIDE_ID, -1L)
                putExtra(EXTRA_PLATFORM, "Uber")
                putExtra(EXTRA_FARE_BRL, fare)
                putExtra(EXTRA_PER_KM, perKm)
                putExtra(EXTRA_PER_HOUR, perHour)
                putExtra(EXTRA_PER_MINUTE, fare / 14.0)
                putExtra(EXTRA_SHOW_PER_KM, config.overlayShowPerKm)
                putExtra(EXTRA_SHOW_PER_HOUR, config.overlayShowPerHour)
                putExtra(EXTRA_SHOW_PROFIT, config.overlayShowProfit)
                putExtra(EXTRA_SHOW_PER_MINUTE, config.overlayShowPerMinute)
                putExtra(EXTRA_VIBRATE, false)
                putExtra(EXTRA_NET_PROFIT, profit)
                putExtra(EXTRA_MARGIN_PCT, marginPct)
                putExtra(EXTRA_DISTANCE_KM, 6.2)
                putExtra(EXTRA_DURATION_MIN, 14)
                putExtra(EXTRA_ROUTE, "Av. Brasil → Nova Brasília")
                putExtra(EXTRA_NEIGHBORHOOD, if (grade == SemaphoreGrade.RUIM) "São Pedro" else "Nova Brasília")
                putExtra(EXTRA_GRADE, grade.name)
                putExtra(EXTRA_RISK, risk.name)
                putExtra(EXTRA_DURATION_SEC, config.overlayDurationSeconds.coerceAtMost(15))
                putExtra(EXTRA_PROFIT_MODE, config.profitDisplayMode.name)
                putExtra(EXTRA_REG_MODE, config.registrationMode.name)
                putExtra(
                    EXTRA_AUTO_ACCEPTED,
                    config.autoAcceptEnabled &&
                        (grade == SemaphoreGrade.OTIMA || grade == SemaphoreGrade.EXTRAORDINARIA)
                )
                putExtra(EXTRA_OVERLAY_STYLE, config.overlayStyle.name)
                putExtra(EXTRA_OVERLAY_OPACITY, config.overlayOpacityPercent)
                putExtra(EXTRA_OVERLAY_SCALE, config.overlayScalePercent)
                putExtra(EXTRA_POS_X, config.overlayPositionXPercent)
                putExtra(EXTRA_POS_Y, config.overlayPositionYPercent)
                putExtra(EXTRA_TARGET_PER_KM, config.targetPerKmBrl)
                putExtra(EXTRA_PICKUP_KM, 0.9)
                putExtra(EXTRA_SCORE, score)
                putExtra(EXTRA_RETURN_POTENTIAL, returnLabel)
                putExtra(EXTRA_ETA_ESTIMATED, false)
                smartAlert?.let { putExtra(EXTRA_SMART_ALERT, it) }
            }
            startCompat(context, intent)
        }

        fun warmUp(context: Context) {
            runCatching {
                val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                    action = ACTION_WARM_UP
                }
                startCompat(context, intent)
            }
        }

        /** Remove o card atual (se visivel) para nao interceptar o toque do robo. */
        fun dismissIfShowing(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = ACTION_DISMISS
            }
            startCompat(context, intent)
        }

        fun requestUnlock(context: Context, reason: String) {
            if (!Settings.canDrawOverlays(context)) {
                RobotUnlock.unlockAndMonitor(context, reason)
                Toast.makeText(
                    context,
                    "BOT DESTRAVADO — monitorando novas corridas",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = ACTION_REQUEST_UNLOCK
                putExtra(EXTRA_UNLOCK_REASON, reason)
            }
            if (!startCompat(context, intent)) {
                RobotUnlock.unlockAndMonitor(context, reason)
                Toast.makeText(
                    context,
                    "BOT DESTRAVADO — monitorando novas corridas",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        @Volatile
        var isRunning: Boolean = false
            private set

        /**
         * true quando o próximo onStartCommand veio de startForegroundService e
         * precisa chamar startForeground (exigência de 5 s do Android).
         */
        @Volatile
        private var pendingForegroundStart = false

        @Volatile
        private var instance: RodaNorteOverlayService? = null

        /** Mostra o aviso de estado do robô na instância viva do overlay. */
        fun showBotStateNotice(context: Context, text: String, positive: Boolean) {
            val live = instance
            if (live != null) {
                live.mainHandler.post { live.showBotNotice(text, positive) }
            } else {
                Toast.makeText(context, text.replace('\n', ' '), Toast.LENGTH_SHORT).show()
            }
        }

        private fun startCompat(context: Context, intent: Intent): Boolean {
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val alreadyForeground = instance?.foregroundStarted == true
                    if (alreadyForeground) {
                        // Já está em primeiro plano: startService cumpre o
                        // intent sem a exigência de startForeground e, portanto,
                        // sem republicar a notificação do serviço que o motorista
                        // pode ter dispensado no Android 13+.
                        context.startService(intent)
                    } else {
                        pendingForegroundStart = true
                        context.startForegroundService(intent)
                    }
                } else {
                    context.startService(intent)
                }
                true
            } catch (err: Throwable) {
                Log.e(TAG, "Falha ao iniciar overlay (${intent.action})", err)
                // Fallback: serviço comum, caso o Android bloqueie o
                // startForegroundService em segundo plano.
                runCatching { context.startService(intent) }
                    .onSuccess { return true }
                    .onFailure {
                        lastCardError =
                            "Android recusou o serviço do card: ${it.javaClass.simpleName}"
                        Log.e(TAG, "Fallback startService também falhou", it)
                    }
                false
            }
        }
    }
}
