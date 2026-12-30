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
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.example.ui.components.PlatformLogoResources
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

    private class ActiveOverlayEntry(
        val id: String,
        val root: View,
        val params: WindowManager.LayoutParams,
        val heightPx: Int,
        val widthPx: Int,
        var pulseAnimator: ObjectAnimator? = null,
        var progressAnimator: ValueAnimator? = null,
        var dismissRunnable: Runnable? = null
    )

    private var windowManager: WindowManager? = null
    private val activeOverlays: MutableList<ActiveOverlayEntry> = mutableListOf()
    private var anchorXPercent: Int = 50
    private var anchorYPercent: Int = 14
    private var lastMultiOverlayEnabled: Boolean = true
    private var lastMaxVisibleOverlays: Int = 3
    private var lastDragEnabled: Boolean = true
    private var overlaySequence: Long = 0L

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
        scope.launch {
            runCatching { PlatformLogoResources.warmUpAll(applicationContext) }
        }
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
                if (activeOverlays.isEmpty()) stopSelf()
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

            ACTION_TEST_MULTI_OVERLAY -> {
                if (!Settings.canDrawOverlays(this)) {
                    lastCardError = "Permissão de sobreposição desativada."
                    return START_NOT_STICKY
                }
                showTestMultiOverlayCards(intent)
                return START_NOT_STICKY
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

        val platformName = intent.getStringExtra(EXTRA_PLATFORM) ?: "App"
        val platformPkg = intent.getStringExtra(EXTRA_PLATFORM_PACKAGE)
        val multiEnabled = intent.getBooleanExtra(EXTRA_MULTI_ENABLED, true)
        val maxVisible = intent.getIntExtra(EXTRA_MAX_VISIBLE, 3).coerceIn(2, 3)
        val dragEnabled = intent.getBooleanExtra(EXTRA_DRAG_ENABLED, true)
        lastMultiOverlayEnabled = multiEnabled
        lastMaxVisibleOverlays = maxVisible
        lastDragEnabled = dragEnabled

        val spec = OverlayRenderSpec(
            rideId = intent.getLongExtra(EXTRA_RIDE_ID, -1L),
            platformName = platformName,
            fareBrl = intent.getDoubleExtra(EXTRA_FARE_BRL, 0.0),
            perKm = intent.getDoubleExtra(EXTRA_PER_KM, 0.0),
            perHour = intent.getDoubleExtra(EXTRA_PER_HOUR, 0.0),
            perMinute = intent.getDoubleExtra(EXTRA_PER_MINUTE, 0.0),
            netProfitBrl = intent.getDoubleExtra(EXTRA_NET_PROFIT, 0.0),
            marginPct = intent.getDoubleExtra(EXTRA_MARGIN_PCT, 0.0),
            costBrl = intent.getDoubleExtra(EXTRA_COST_BRL, 0.0),
            costPerKmBrl = intent.getDoubleExtra(EXTRA_COST_PER_KM, 0.0),
            logoBitmap = PlatformLogoResources.resolveBitmap(this, platformName, platformPkg),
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
            scalePercent = intent.getIntExtra(EXTRA_OVERLAY_SCALE, 100).coerceIn(55, 135),
            positionXPercent = intent.getIntExtra(EXTRA_POS_X, 50).coerceIn(0, 100),
            positionYPercent = intent.getIntExtra(EXTRA_POS_Y, 14).coerceIn(0, 100),
            targetPerKmBrl = intent.getDoubleExtra(EXTRA_TARGET_PER_KM, 1.80),
            pickupDistanceKm = intent.getDoubleExtra(EXTRA_PICKUP_KM, 0.9),
            rentabilityScore = intent.getIntExtra(EXTRA_SCORE, 72).coerceIn(0, 100),
            returnPotentialLabel = intent.getStringExtra(EXTRA_RETURN_POTENTIAL) ?: "Médio",
            smartAlertMessage = intent.getStringExtra(EXTRA_SMART_ALERT),
            etaEstimated = intent.getBooleanExtra(EXTRA_ETA_ESTIMATED, false),
            dragEnabled = dragEnabled
        )

        if (intent.getBooleanExtra(EXTRA_VIBRATE, true)) {
            vibrateOffer()
        }
        showSemaphoreCard(spec, multiEnabled = multiEnabled, maxVisible = maxVisible)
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
                    if (activeOverlays.isEmpty()) stopSelf()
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
            // Nunca destrava automaticamente sem confirmação explícita do motorista.
            Toast.makeText(
                this,
                "Robô continua travado. Abra o RodaNorte para confirmar o destravamento.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val wm = windowManager ?: return
        removeUnlockWarning()
        unlockWarningReason = reason.ifBlank { "Destravado pela bolha vermelha" }
        playBeep(ToneGenerator.TONE_PROP_BEEP2)

        val alertRed = Color.parseColor("#EF4444")
        val cardBg = Color.parseColor("#F5141B24")
        val greenBtn = Color.parseColor("#27AE60")
        val noBtnBg = Color.parseColor("#1E293B")
        val yellow = Color.parseColor("#F2C94C")
        val textPrimary = Color.parseColor("#F8FAFC")
        val textSecondary = Color.parseColor("#94A3B8")

        val backdrop = android.widget.FrameLayout(this).apply {
            setBackgroundColor(Color.argb(145, 5, 8, 15))
            isFocusable = true
            isFocusableInTouchMode = true
            isClickable = true
            setOnClickListener {
                cancelUnlockWarning("Robô continua travado")
            }
            setOnKeyListener { _, keyCode, event ->
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK &&
                    event.action == android.view.KeyEvent.ACTION_UP
                ) {
                    cancelUnlockWarning("Robô continua travado")
                    true
                } else {
                    false
                }
            }
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(18), dp(20), dp(16))
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.argb(200, 239, 68, 68))
            }
            isClickable = true // Evita que toque dentro do card feche pelo scrim.
            setOnClickListener { /* consome toque interno */ }
            contentDescription = "Deseja destravar o robô? Escolha Sim ou Não em até 5 segundos."
        }

        val title = TextView(this).apply {
            text = "Deseja destravar o robô?"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTextColor(textPrimary)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        card.addView(title)

        val subtitle = TextView(this).apply {
            text = "Sem confirmação em 5s, o robô continua travado."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(textSecondary)
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(12))
        }
        card.addView(subtitle)

        val countdownRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = com.example.domain.rides.RobotUnlockConfirmationPolicy.UNLOCK_CONFIRM_WINDOW_SECONDS * 1000
            this.progress = max
            progressTintList = android.content.res.ColorStateList.valueOf(yellow)
            progressBackgroundTintList =
                android.content.res.ColorStateList.valueOf(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(0, dp(6), 1f).apply {
                marginEnd = dp(10)
            }
        }
        val countdown = TextView(this).apply {
            text = "${com.example.domain.rides.RobotUnlockConfirmationPolicy.UNLOCK_CONFIRM_WINDOW_SECONDS}s"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(yellow)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.END
        }
        countdownRow.addView(progress)
        countdownRow.addView(countdown)
        card.addView(countdownRow)

        val buttonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val noButton = TextView(this).apply {
            text = "Não"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(textPrimary)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minimumHeight = dp(48)
            background = GradientDrawable().apply {
                setColor(noBtnBg)
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(6)
            }
            isClickable = true
            isFocusable = true
        }
        val yesButton = TextView(this).apply {
            text = "Sim"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(Color.parseColor("#0B0E11"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minimumHeight = dp(48)
            background = GradientDrawable().apply {
                setColor(greenBtn)
                cornerRadius = dp(12).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginStart = dp(6)
            }
            isClickable = true
            isFocusable = true
        }
        buttonsRow.addView(noButton)
        buttonsRow.addView(yesButton)
        card.addView(buttonsRow)

        val cardParams = android.widget.FrameLayout.LayoutParams(
            minOf(dp(320), resources.displayMetrics.widthPixels - dp(32)),
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        backdrop.addView(card, cardParams)

        var confirmState = com.example.domain.rides.RobotUnlockConfirmationPolicy.open(unlockWarningReason)
        noButton.setOnClickListener {
            confirmState = com.example.domain.rides.RobotUnlockConfirmationPolicy.dismissKeepLocked()
            cancelUnlockWarning("Robô continua travado")
        }
        yesButton.setOnClickListener {
            val (next, shouldUnlock) =
                com.example.domain.rides.RobotUnlockConfirmationPolicy.confirmYes(confirmState)
            confirmState = next
            removeUnlockWarning()
            if (shouldUnlock && runtime.isBlockedByHardLock()) {
                RobotUnlock.unlockAndMonitor(this@RodaNorteOverlayService, unlockWarningReason)
                playBeep(ToneGenerator.TONE_PROP_ACK)
                Toast.makeText(
                    this@RodaNorteOverlayService,
                    "Robô destravado",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        runCatching {
            wm.addView(backdrop, params)
            backdrop.requestFocus()
            unlockWarningRoot = backdrop
            unlockCountdownLabel = countdown
            unlockCountdownProgress = progress
        }.onFailure { err ->
            Log.e(TAG, "Falha ao exibir confirmação de destravamento", err)
            // Falha na UI NUNCA pode destravar o robô sozinho.
            Toast.makeText(
                this,
                "Robô continua travado. Abra o RodaNorte para confirmar.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        card.alpha = 0f
        card.scaleX = 0.94f
        card.scaleY = 0.94f
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()

        val tick = object : Runnable {
            override fun run() {
                if (unlockWarningRoot !== backdrop) return
                if (!runtime.isBlockedByHardLock()) {
                    removeUnlockWarning()
                    return
                }
                val (next, result) =
                    com.example.domain.rides.RobotUnlockConfirmationPolicy.tickSecond(confirmState)
                confirmState = next
                unlockCountdownLabel?.text = "${confirmState.remainingSeconds.coerceAtLeast(0)}s"
                subtitle.text = "Sem confirmação em ${confirmState.remainingSeconds.coerceAtLeast(0)}s, o robô continua travado."
                unlockCountdownProgress?.progress = (confirmState.remainingSeconds.coerceAtLeast(0) * 1000)
                if (result == com.example.domain.rides.RobotUnlockConfirmationPolicy.TickResult.TIMED_OUT_KEEP_LOCKED) {
                    // Timeout NUNCA destrava: apenas fecha e mantém travado.
                    cancelUnlockWarning("Tempo esgotado — robô continua travado")
                } else if (result == com.example.domain.rides.RobotUnlockConfirmationPolicy.TickResult.COUNTING) {
                    unlockCountdownLabel?.animate()?.scaleX(1.15f)?.scaleY(1.15f)
                        ?.setDuration(110)?.withEndAction {
                            unlockCountdownLabel?.animate()?.scaleX(1f)?.scaleY(1f)
                                ?.setDuration(130)?.start()
                        }?.start()
                    mainHandler.postDelayed(
                        this,
                        com.example.domain.rides.RobotUnlockConfirmationPolicy.TICK_INTERVAL_MS
                    )
                }
            }
        }
        unlockCountdownRunnable = tick
        mainHandler.postDelayed(
            tick,
            com.example.domain.rides.RobotUnlockConfirmationPolicy.TICK_INTERVAL_MS
        )
    }

    private fun cancelUnlockWarning(message: String = "Robô continua travado") {
        removeUnlockWarning()
        runCatching {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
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

    private fun showTestMultiOverlayCards(intent: Intent) {
        val style = runCatching {
            SemaphoreOverlayStyle.valueOf(
                intent.getStringExtra(EXTRA_OVERLAY_STYLE) ?: SemaphoreOverlayStyle.PILULA_COMPACTA.name
            )
        }.getOrDefault(SemaphoreOverlayStyle.PILULA_COMPACTA)
        val scale = intent.getIntExtra(EXTRA_OVERLAY_SCALE, 100).coerceIn(55, 135)
        val opacity = intent.getIntExtra(EXTRA_OVERLAY_OPACITY, 94).coerceIn(65, 100)
        val posX = intent.getIntExtra(EXTRA_POS_X, 50).coerceIn(0, 100)
        val posY = intent.getIntExtra(EXTRA_POS_Y, 14).coerceIn(0, 100)
        val maxVisible = intent.getIntExtra(EXTRA_MAX_VISIBLE, 3).coerceIn(2, 3)
        val dragEnabled = intent.getBooleanExtra(EXTRA_DRAG_ENABLED, true)
        val showPerKm = intent.getBooleanExtra(EXTRA_SHOW_PER_KM, true)
        val showPerHour = intent.getBooleanExtra(EXTRA_SHOW_PER_HOUR, true)
        val showProfit = intent.getBooleanExtra(EXTRA_SHOW_PROFIT, true)
        val showPerMinute = intent.getBooleanExtra(EXTRA_SHOW_PER_MINUTE, false)

        removeCurrentOverlay()
        val first = OverlayRenderSpec(
            rideId = -1L,
            platformName = "Urbano Norte",
            fareBrl = 18.60,
            perKm = 2.81,
            perHour = 79.71,
            perMinute = 1.33,
            netProfitBrl = 13.19,
            marginPct = 70.9,
            costBrl = 5.41,
            costPerKmBrl = 0.82,
            logoBitmap = PlatformLogoResources.resolveBitmap(this, "Urbano Norte", "br.com.urbanonorte.taxi.drivermachine"),
            distanceKm = 6.6,
            durationMin = 14,
            originDest = "Centro → Nova Brasília",
            neighborhoodLabel = "Nova Brasília",
            grade = SemaphoreGrade.OTIMA,
            risk = NeighborhoodRisk.BOM,
            durationSec = 18,
            profitMode = ProfitDisplayMode.NET_VALUE,
            regMode = OverlayRegistrationMode.AUTO_REGISTER,
            autoAccepted = false,
            style = style,
            opacityPercent = opacity,
            showPerKm = showPerKm,
            showPerHour = showPerHour,
            showProfit = showProfit,
            showPerMinute = showPerMinute,
            scalePercent = scale,
            positionXPercent = posX,
            positionYPercent = posY,
            targetPerKmBrl = 2.20,
            pickupDistanceKm = 1.1,
            rentabilityScore = 88,
            returnPotentialLabel = "Alto",
            dragEnabled = dragEnabled
        )
        showSemaphoreCard(first, multiEnabled = true, maxVisible = maxVisible)

        mainHandler.postDelayed({
            val second = first.copy(
                platformName = "Rápido Car",
                fareBrl = 13.02,
                perKm = 2.77,
                perHour = 78.12,
                perMinute = 1.30,
                netProfitBrl = 9.17,
                marginPct = 70.4,
                costBrl = 3.85,
                logoBitmap = PlatformLogoResources.resolveBitmap(this, "Rápido Car", "br.com.devbase.rapidocar.prestador"),
                distanceKm = 4.7,
                durationMin = 10,
                neighborhoodLabel = "Dois de Abril",
                grade = SemaphoreGrade.MEDIA,
                risk = NeighborhoodRisk.MEDIO,
                rentabilityScore = 72,
                returnPotentialLabel = "Médio",
                positionXPercent = anchorXPercent,
                positionYPercent = anchorYPercent
            )
            showSemaphoreCard(second, multiEnabled = true, maxVisible = maxVisible)
        }, 420L)
    }

    private fun showSemaphoreCard(
        spec: OverlayRenderSpec,
        multiEnabled: Boolean = lastMultiOverlayEnabled,
        maxVisible: Int = lastMaxVisibleOverlays
    ) {
        if (!multiEnabled) {
            removeCurrentOverlay()
        } else {
            val allowed = maxVisible.coerceIn(2, 3)
            while (activeOverlays.size >= allowed) {
                removeOverlayEntry(activeOverlays.first(), reflow = false)
            }
        }
        lastCardRenderedAtMillis = 0L
        lastCardError = null
        anchorXPercent = spec.positionXPercent.coerceIn(0, 100)
        anchorYPercent = spec.positionYPercent.coerceIn(0, 100)

        val cardId = "overlay_${++overlaySequence}"
        val onClose = {
            activeOverlays.firstOrNull { it.id == cardId }?.let { removeOverlayEntry(it, reflow = true) }
            Unit
        }
        val built = try {
            OverlayViewBuilders.build(
                context = this,
                spec = spec.copy(cardKey = cardId),
                onClose = onClose
            )
        } catch (err: Throwable) {
            Log.e(TAG, "Falha ao montar o card no estilo ${spec.style}; usando o basico", err)
            try {
                OverlayViewBuilders.build(
                    context = this,
                    spec = spec.copy(style = SemaphoreOverlayStyle.CLASSICO_VERTICAL, cardKey = cardId),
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
        val requestedScale = spec.scalePercent.coerceIn(55, 135) / 100f
        val naturalWidthPx = dp(built.widthDp)
            .coerceAtMost((dm.widthPixels - dp(8)).coerceAtLeast(dp(160)))
        val maxScale = (dm.widthPixels - dp(8)).toFloat() / naturalWidthPx.toFloat()
        val scale = requestedScale.coerceAtMost(maxScale).coerceAtLeast(0.55f)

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
        content.layoutParams = FrameLayout.LayoutParams(naturalWidthPx, naturalHeightPx)
        content.pivotX = 0f
        content.pivotY = 0f
        content.scaleX = scale
        content.scaleY = scale
        val overlayWidthPx = (naturalWidthPx * scale).toInt().coerceAtLeast(dp(120))
        val overlayHeightPx = ((naturalHeightPx * scale).toInt() + dp(6)).coerceAtLeast(dp(80))

        val availWidth = (dm.widthPixels - overlayWidthPx).coerceAtLeast(0)
        val maxAnchorY = (dm.heightPixels - overlayHeightPx).coerceAtLeast(0)
        val minY = dp(24).coerceAtMost(maxAnchorY)
        val baseX = ((anchorXPercent / 100f) * availWidth).toInt().coerceIn(0, availWidth)
        val baseY = ((anchorYPercent / 100f) * maxAnchorY).toInt().coerceIn(minY, maxAnchorY)
        val stackOffsetY = activeOverlays.sumOf { it.heightPx + dp(10) }
        val targetY = (baseY + stackOffsetY).coerceIn(minY, (dm.heightPixels - overlayHeightPx).coerceAtLeast(minY))

        val params = WindowManager.LayoutParams(
            overlayWidthPx,
            overlayHeightPx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = baseX
            y = targetY
        }

        val entry = ActiveOverlayEntry(
            id = cardId,
            root = wrapper,
            params = params,
            heightPx = overlayHeightPx,
            widthPx = overlayWidthPx
        )

        attachOverlayTouchBehavior(
            entry = entry,
            content = content,
            spec = spec,
            dragEnabled = spec.dragEnabled,
            dmWidth = dm.widthPixels,
            dmHeight = dm.heightPixels
        )

        runCatching {
            windowManager?.addView(wrapper, params)
            activeOverlays.add(entry)
            lastCardRenderedAtMillis = System.currentTimeMillis()
        }.onFailure { err ->
            lastCardError = "Falha ao adicionar o card: ${err.javaClass.simpleName}"
            Log.e(TAG, "Falha ao exibir o card do overlay (addView)", err)
            runCatching {
                Toast.makeText(this, "RodaNorte: não foi possível exibir o card", Toast.LENGTH_LONG).show()
            }
            return
        }

        content.post {
            runCatching {
                val needed = (content.height * scale).toInt() + dp(4)
                if (needed > params.height) {
                    params.height = needed
                    windowManager?.updateViewLayout(wrapper, params)
                }
            }
        }

        mainHandler.postDelayed({
            if (!activeOverlays.contains(entry)) return@postDelayed
            val attached = wrapper.isAttachedToWindow
            val shown = wrapper.isShown
            val visibility = wrapper.windowVisibility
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

        wrapper.alpha = 0.72f
        wrapper.translationY = -12f
        wrapper.scaleX = 0.97f
        wrapper.scaleY = 0.97f
        wrapper.animate()
            .alpha(spec.opacityPercent.coerceIn(65, 100) / 100f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(120)
            .setInterpolator(DecelerateInterpolator())
            .withLayer()
            .start()

        entry.pulseAnimator = ObjectAnimator.ofFloat(built.pulseTarget, View.ALPHA, 1f, 0.50f, 1f).apply {
            duration = 950
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        entry.progressAnimator = ValueAnimator.ofInt(1000, 0).apply {
            duration = spec.durationSec * 1000L
            addUpdateListener { anim ->
                built.progressBar.progress = anim.animatedValue as Int
            }
            start()
        }

        entry.dismissRunnable = Runnable {
            removeOverlayEntry(entry, reflow = true)
        }.also {
            mainHandler.postDelayed(it, spec.durationSec * 1000L)
        }
    }

    private fun attachOverlayTouchBehavior(
        entry: ActiveOverlayEntry,
        content: View,
        spec: OverlayRenderSpec,
        dragEnabled: Boolean,
        dmWidth: Int,
        dmHeight: Int
    ) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startRawX = 0f
        var startRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false

        val touchListener = View.OnTouchListener { _, event ->
            if (!dragEnabled) return@OnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startX = entry.params.x
                    startY = entry.params.y
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY
                    if (!isDragging && (dx * dx + dy * dy) > touchSlop * touchSlop) {
                        isDragging = true
                        entry.root.animate().scaleX(1.02f).scaleY(1.02f).setDuration(100).start()
                    }
                    if (isDragging) {
                        val maxX = (dmWidth - entry.widthPx).coerceAtLeast(0)
                        val maxY = (dmHeight - entry.heightPx).coerceAtLeast(0)
                        val minY = dp(24).coerceAtMost(maxY)
                        entry.params.x = (startX + dx).toInt().coerceIn(0, maxX)
                        entry.params.y = (startY + dy).toInt().coerceIn(minY, maxY)
                        runCatching { windowManager?.updateViewLayout(entry.root, entry.params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) {
                        entry.root.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                        val maxX = (dmWidth - entry.widthPx).coerceAtLeast(1)
                        val maxY = (dmHeight - entry.heightPx).coerceAtLeast(1)
                        val newXPct = ((entry.params.x.toFloat() / maxX) * 100f).toInt().coerceIn(0, 100)
                        val newYPct = ((entry.params.y.toFloat() / maxY) * 100f).toInt().coerceIn(0, 100)
                        anchorXPercent = newXPct
                        anchorYPercent = newYPct
                        // Realign stacked sibling cards under the newly dragged card if this is the top card
                        if (activeOverlays.firstOrNull() === entry) {
                            reflowActiveOverlays()
                        }
                        val app = application as? RodaNorteApp
                        if (app != null) {
                            scope.launch {
                                app.container.overlayRobotConfigStore.update {
                                    it.copy(
                                        overlayPositionXPercent = newXPct,
                                        overlayPositionYPercent = newYPct
                                    )
                                }
                            }
                        }
                        isDragging = false
                        true
                    } else {
                        if (spec.regMode == OverlayRegistrationMode.TAP_TO_REGISTER && spec.rideId > 0L) {
                            scope.launch {
                                val container = (application as? RodaNorteApp)?.container
                                container?.driverRepository
                                    ?.acceptTouchedRide(spec.rideId, autoAcceptedByRobot = false)
                                container?.robotRuntimeController?.beginRide(
                                    platformId = spec.platformName.lowercase(),
                                    platformName = spec.platformName,
                                    fareBrl = spec.fareBrl,
                                    originText = spec.originDest,
                                    destinationText = ""
                                )
                                container?.overlayRobotConfigStore?.update {
                                    it.copy(autoAcceptEnabled = false)
                                }
                            }
                            removeOverlayEntry(entry, reflow = true)
                        }
                        true
                    }
                }
                else -> false
            }
        }

        if (dragEnabled) {
            content.isClickable = true
            content.setOnTouchListener(touchListener)
            entry.root.setOnTouchListener(touchListener)
        } else if (spec.regMode == OverlayRegistrationMode.TAP_TO_REGISTER && spec.rideId > 0L) {
            content.setOnClickListener {
                scope.launch {
                    val container = (application as? RodaNorteApp)?.container
                    container?.driverRepository
                        ?.acceptTouchedRide(spec.rideId, autoAcceptedByRobot = false)
                    container?.robotRuntimeController?.beginRide(
                        platformId = spec.platformName.lowercase(),
                        platformName = spec.platformName,
                        fareBrl = spec.fareBrl,
                        originText = spec.originDest,
                        destinationText = ""
                    )
                    container?.overlayRobotConfigStore?.update {
                        it.copy(autoAcceptEnabled = false)
                    }
                }
                removeOverlayEntry(entry, reflow = true)
            }
        } else {
            content.isClickable = false
        }
    }

    private fun reflowActiveOverlays() {
        val dm = resources.displayMetrics
        var runningOffsetY = 0
        val first = activeOverlays.firstOrNull() ?: return
        val maxAnchorY = (dm.heightPixels - first.heightPx).coerceAtLeast(0)
        val minY = dp(24).coerceAtMost(maxAnchorY)
        val baseY = ((anchorYPercent / 100f) * maxAnchorY).toInt().coerceIn(minY, maxAnchorY)
        activeOverlays.forEachIndexed { idx, entry ->
            val maxX = (dm.widthPixels - entry.widthPx).coerceAtLeast(0)
            val targetX = ((anchorXPercent / 100f) * maxX).toInt().coerceIn(0, maxX)
            val targetY = if (idx == 0) {
                baseY
            } else {
                (baseY + runningOffsetY).coerceIn(minY, (dm.heightPixels - entry.heightPx).coerceAtLeast(minY))
            }
            entry.params.x = targetX
            entry.params.y = targetY
            runCatching { windowManager?.updateViewLayout(entry.root, entry.params) }
            runningOffsetY += entry.heightPx + dp(10)
        }
    }

    private fun removeOverlayEntry(entry: ActiveOverlayEntry, reflow: Boolean) {
        entry.dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        entry.dismissRunnable = null
        entry.pulseAnimator?.cancel()
        entry.pulseAnimator = null
        entry.progressAnimator?.cancel()
        entry.progressAnimator = null
        val removed = activeOverlays.remove(entry)
        runCatching { windowManager?.removeViewImmediate(entry.root) }
        if (removed && reflow && activeOverlays.isNotEmpty()) {
            reflowActiveOverlays()
        }
    }

    private fun removeCurrentOverlay() {
        val snapshot = activeOverlays.toList()
        activeOverlays.clear()
        snapshot.forEach { entry ->
            entry.dismissRunnable?.let { mainHandler.removeCallbacks(it) }
            entry.dismissRunnable = null
            entry.pulseAnimator?.cancel()
            entry.pulseAnimator = null
            entry.progressAnimator?.cancel()
            entry.progressAnimator = null
            runCatching { windowManager?.removeViewImmediate(entry.root) }
        }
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
        private const val ACTION_TEST_MULTI_OVERLAY = "com.example.action.TEST_MULTI_OVERLAY"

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
        private const val EXTRA_MULTI_ENABLED = "overlay_multi_enabled"
        private const val EXTRA_MAX_VISIBLE = "overlay_max_visible"
        private const val EXTRA_DRAG_ENABLED = "overlay_drag_enabled"

        fun syncFloatingBotBubble(context: Context, enabled: Boolean) {
            if (enabled && !Settings.canDrawOverlays(context)) return
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = if (enabled) ACTION_SYNC_FLOATING_BOT else ACTION_HIDE_FLOATING_BOT
            }
            startCompat(context, intent)
        }

        internal fun buildRenderSpecFromOutcome(
            context: Context,
            outcome: DetectedOfferOutcome
        ): OverlayRenderSpec {
            val destNeigh = outcome.evaluation.destinationNeighborhood
            val routeSummary = buildString {
                if (outcome.offer.originText.isNotBlank()) append(outcome.offer.originText)
                if (outcome.offer.destinationText.isNotBlank()) {
                    if (isNotEmpty()) append(" → ")
                    append(outcome.offer.destinationText)
                }
            }
            val neighborhoodSummary = destNeigh.name.ifBlank { "Destino não mapeado" }
            val platformName = outcome.offer.platform.displayName
            val platformPkg = PlatformCatalog.forPlatform(outcome.offer.platform)?.packageName.orEmpty()
            return OverlayRenderSpec(
                rideId = outcome.rideId,
                platformName = platformName,
                fareBrl = outcome.offer.fareBrl,
                perKm = outcome.evaluation.earningsPerKm,
                perHour = outcome.evaluation.earningsPerHour,
                perMinute = outcome.evaluation.earningsPerMinute,
                netProfitBrl = outcome.evaluation.estimatedNetProfitBrl,
                marginPct = outcome.evaluation.profitMarginPercent,
                costBrl = outcome.evaluation.estimatedCostBrl,
                costPerKmBrl = outcome.evaluation.costPerKmBrl,
                logoBitmap = PlatformLogoResources.resolveBitmap(context, platformName, platformPkg),
                distanceKm = outcome.evaluation.totalDistanceKm,
                durationMin = outcome.evaluation.totalMinutes,
                originDest = routeSummary,
                neighborhoodLabel = neighborhoodSummary,
                grade = outcome.evaluation.semaphoreGrade,
                risk = destNeigh.risk,
                durationSec = outcome.config.overlayDurationSeconds.coerceIn(5, 60),
                profitMode = outcome.config.profitDisplayMode,
                regMode = outcome.config.registrationMode,
                autoAccepted = outcome.evaluation.autoAcceptApproved,
                style = outcome.config.overlayStyle,
                opacityPercent = outcome.config.overlayOpacityPercent.coerceIn(65, 100),
                showPerKm = outcome.config.overlayShowPerKm,
                showPerHour = outcome.config.overlayShowPerHour,
                showProfit = outcome.config.overlayShowProfit,
                showPerMinute = outcome.config.overlayShowPerMinute,
                scalePercent = outcome.config.overlayScalePercent.coerceIn(55, 135),
                positionXPercent = outcome.config.overlayPositionXPercent.coerceIn(0, 100),
                positionYPercent = outcome.config.overlayPositionYPercent.coerceIn(0, 100),
                targetPerKmBrl = outcome.config.targetPerKmBrl,
                pickupDistanceKm = outcome.offer.pickupDistanceKm,
                rentabilityScore = outcome.evaluation.rentabilityScore.coerceIn(0, 100),
                returnPotentialLabel = outcome.evaluation.returnPotentialLabel,
                smartAlertMessage = outcome.evaluation.smartAlertMessage,
                etaEstimated = outcome.evaluation.timeEstimated,
                dragEnabled = outcome.config.dragToRepositionEnabled
            )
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

            // Caminho rápido em memória: evita a fila IPC do startService/startForegroundService
            // quando o serviço já está aquecido, exibindo o card praticamente de forma instantânea.
            val live = instance
            if (live != null && live.windowManager != null) {
                val multiEnabled = outcome.config.multiOverlayEnabled
                val maxVisible = outcome.config.maxVisibleOverlays.coerceIn(2, 3)
                val shouldVibrate = outcome.config.overlayVibrate
                val spec = buildRenderSpecFromOutcome(live, outcome)
                live.lastMultiOverlayEnabled = multiEnabled
                live.lastMaxVisibleOverlays = maxVisible
                live.lastDragEnabled = spec.dragEnabled
                val renderNow = {
                    if (shouldVibrate) live.vibrateOffer()
                    live.showSemaphoreCard(spec, multiEnabled = multiEnabled, maxVisible = maxVisible)
                }
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    renderNow()
                } else {
                    live.mainHandler.post(renderNow)
                }
                return true
            }

            val destNeigh = outcome.evaluation.destinationNeighborhood
            val routeSummary = buildString {
                if (outcome.offer.originText.isNotBlank()) append(outcome.offer.originText)
                if (outcome.offer.destinationText.isNotBlank()) {
                    if (isNotEmpty()) append(" → ")
                    append(outcome.offer.destinationText)
                }
            }
            val neighborhoodSummary = destNeigh.name.ifBlank { "Destino não mapeado" }
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = ACTION_SHOW_OFFER
                putExtra(EXTRA_RIDE_ID, outcome.rideId)
                putExtra(EXTRA_PLATFORM, outcome.offer.platform.displayName)
                putExtra(EXTRA_PLATFORM_PACKAGE, PlatformCatalog.forPlatform(outcome.offer.platform)?.packageName.orEmpty())
                putExtra(EXTRA_FARE_BRL, outcome.offer.fareBrl)
                putExtra(EXTRA_PER_KM, outcome.evaluation.earningsPerKm)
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
                putExtra(EXTRA_MULTI_ENABLED, outcome.config.multiOverlayEnabled)
                putExtra(EXTRA_MAX_VISIBLE, outcome.config.maxVisibleOverlays)
                putExtra(EXTRA_DRAG_ENABLED, outcome.config.dragToRepositionEnabled)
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
                putExtra(EXTRA_MULTI_ENABLED, config.multiOverlayEnabled)
                putExtra(EXTRA_MAX_VISIBLE, config.maxVisibleOverlays)
                putExtra(EXTRA_DRAG_ENABLED, config.dragToRepositionEnabled)
                smartAlert?.let { putExtra(EXTRA_SMART_ALERT, it) }
            }
            startCompat(context, intent)
        }

        fun showTestMultiOverlay(context: Context, config: RideEvaluationConfig) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = ACTION_TEST_MULTI_OVERLAY
                putExtra(EXTRA_OVERLAY_STYLE, config.overlayStyle.name)
                putExtra(EXTRA_OVERLAY_OPACITY, config.overlayOpacityPercent)
                putExtra(EXTRA_OVERLAY_SCALE, config.overlayScalePercent)
                putExtra(EXTRA_POS_X, config.overlayPositionXPercent)
                putExtra(EXTRA_POS_Y, config.overlayPositionYPercent)
                putExtra(EXTRA_MAX_VISIBLE, config.maxVisibleOverlays)
                putExtra(EXTRA_DRAG_ENABLED, config.dragToRepositionEnabled)
                putExtra(EXTRA_SHOW_PER_KM, config.overlayShowPerKm)
                putExtra(EXTRA_SHOW_PER_HOUR, config.overlayShowPerHour)
                putExtra(EXTRA_SHOW_PROFIT, config.overlayShowProfit)
                putExtra(EXTRA_SHOW_PER_MINUTE, config.overlayShowPerMinute)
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
            val live = instance
            if (live != null) {
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    live.removeCurrentOverlay()
                } else {
                    live.mainHandler.post { live.removeCurrentOverlay() }
                }
                return
            }
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = ACTION_DISMISS
            }
            startCompat(context, intent)
        }

        fun requestUnlock(context: Context, reason: String) {
            if (!Settings.canDrawOverlays(context)) {
                Toast.makeText(
                    context,
                    "Robô continua travado. Abra o RodaNorte para confirmar o destravamento.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            val intent = Intent(context, RodaNorteOverlayService::class.java).apply {
                action = ACTION_REQUEST_UNLOCK
                putExtra(EXTRA_UNLOCK_REASON, reason)
            }
            if (!startCompat(context, intent)) {
                Toast.makeText(
                    context,
                    "Robô continua travado. Abra o RodaNorte para confirmar o destravamento.",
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
