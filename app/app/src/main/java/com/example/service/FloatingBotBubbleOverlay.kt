package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.hypot

enum class BotBubbleColorState {
    GREEN, // Bot ativo e livre
    RED,   // Travado em Hard-Lock pós-aceite
    GRAY   // Pausado / desligado
}

/**
 * Regras puras da bolha, sem Android, para testar em JVM: quando ela aparece
 * e onde ela pode ficar sem tampar status bar/cabeçalho dos apps.
 */
object BotBubblePolicy {

    /** y mínimo da janela da bolha: abaixo da status bar e do cabeçalho. */
    const val MIN_TOP_DP = 72

    /** Respiro mínimo das bordas laterais/inferior durante o arrasto. */
    const val EDGE_MARGIN_DP = 4

    /**
     * A bolha só aparece sobre OUTROS apps. Dentro do próprio RodaNorte ela
     * se esconde (detach), sem mexer na preferência salva nem no auto-aceite:
     * ao sair do app ela volta sozinha se a preferência estiver ligada.
     */
    fun shouldShowBubble(
        preferenceEnabled: Boolean,
        robotEnabled: Boolean,
        ownAppInForeground: Boolean
    ): Boolean = preferenceEnabled && robotEnabled && !ownAppInForeground

    fun clampX(xPx: Int, screenWidthPx: Int, windowPx: Int, edgeMarginPx: Int): Int {
        val maxX = (screenWidthPx - windowPx - edgeMarginPx).coerceAtLeast(0)
        val minX = edgeMarginPx.coerceAtMost(maxX)
        return xPx.coerceIn(minX, maxX)
    }

    fun clampY(
        yPx: Int,
        screenHeightPx: Int,
        windowPx: Int,
        minTopPx: Int,
        edgeMarginPx: Int
    ): Int {
        val maxY = (screenHeightPx - windowPx - edgeMarginPx).coerceAtLeast(0)
        val minY = minTopPx.coerceAtMost(maxY)
        return yPx.coerceIn(minY, maxY)
    }

    /** Posição salva na faixa do cabeçalho/status bar (ex.: sobre a engrenagem). */
    fun isSavedPositionForbidden(savedYPx: Int, minTopPx: Int): Boolean =
        savedYPx in 0 until minTopPx

    /**
     * Posição ao anexar: sem posição salva, ou salva na faixa proibida do
     * topo, volta ao padrão (meio-direita). Nos demais casos mantém a salva,
     * apenas presa às margens (rotação de tela, troca de resolução).
     */
    fun resolveAttachPosition(
        savedXPx: Int,
        savedYPx: Int,
        screenWidthPx: Int,
        screenHeightPx: Int,
        windowPx: Int,
        minTopPx: Int,
        edgeMarginPx: Int,
        defaultXPx: Int,
        defaultYPx: Int
    ): Pair<Int, Int> {
        val useDefault = savedXPx < 0 || savedYPx < 0 ||
            isSavedPositionForbidden(savedYPx, minTopPx)
        val x = if (useDefault) defaultXPx else savedXPx
        val y = if (useDefault) defaultYPx else savedYPx
        return clampX(x, screenWidthPx, windowPx, edgeMarginPx) to
            clampY(y, screenHeightPx, windowPx, minTopPx, edgeMarginPx)
    }

    /** Descrição para o leitor de tela, em português, por estado. */
    fun contentDescription(state: BotBubbleColorState): String = when (state) {
        BotBubbleColorState.GREEN ->
            "Bolha do robô: aceitação automática ligada. Toque para desligar. " +
                "Arraste para mover; arraste até o X para ocultar."
        BotBubbleColorState.RED ->
            "Bolha do robô: travado após o aceite. Toque para destravar. " +
                "Arraste para mover; arraste até o X para ocultar."
        BotBubbleColorState.GRAY ->
            "Bolha do robô: aceitação automática desligada. Toque para ligar. " +
                "Arraste para mover; arraste até o X para ocultar."
    }
}

/**
 * Bolha flutuante do bot.
 * - Toque curto: verde->desliga, cinza->liga, vermelho->abre confirmação de 5s para destravar.
 * - Arrastar: move a bolha. Arrastando aparece um X vermelho no rodapé;
 *   soltar em cima do X desliga o bot (substitui o antigo "segurar 3s",
 *   que movia a bolha sem querer com qualquer tremida).
 */
class FloatingBotBubbleOverlay(
    private val context: Context,
    private val windowManager: WindowManager,
    private val onShortTap: (BotBubbleColorState) -> Unit,
    private val onHoldStopCompleted: () -> Unit
) {
    private var bubbleView: BubbleCanvasView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var dropTarget: DropTargetView? = null
    private var dropParams: WindowManager.LayoutParams? = null
    private var currentState: BotBubbleColorState = BotBubbleColorState.GRAY
    private var currentMapsActive: Boolean = false

    private var savedBubbleX: Int = -1
    private var savedBubbleY: Int = -1

    fun isAttached(): Boolean = bubbleView != null

    fun attachOrUpdate(state: BotBubbleColorState, mapsActive: Boolean = false) {
        currentState = state
        currentMapsActive = mapsActive
        val existing = bubbleView
        if (existing != null) {
            existing.setBubbleState(state, mapsActive)
            return
        }

        val dm = context.resources.displayMetrics
        val bubblePx = dp(REST_WINDOW_DP)
        // Padrão meio-direita. Posição salva na faixa do cabeçalho (onde a
        // bolha tampava sino/engrenagem) também volta para cá ao anexar.
        val defaultX = (dm.widthPixels - bubblePx - dp(12)).coerceAtLeast(0)
        val defaultY = (dm.heightPixels * 0.38f).toInt()
        val (attachX, attachY) = BotBubblePolicy.resolveAttachPosition(
            savedXPx = savedBubbleX,
            savedYPx = savedBubbleY,
            screenWidthPx = dm.widthPixels,
            screenHeightPx = dm.heightPixels,
            windowPx = bubblePx,
            minTopPx = dp(BotBubblePolicy.MIN_TOP_DP),
            edgeMarginPx = dp(BotBubblePolicy.EDGE_MARGIN_DP),
            defaultXPx = defaultX,
            defaultYPx = defaultY
        )
        savedBubbleX = attachX
        savedBubbleY = attachY

        val view = BubbleCanvasView(context).apply {
            setBubbleState(state, mapsActive)
            // Toque do leitor de tela = toque curto; o toque com o dedo
            // continua no OnTouchListener, sem mudança de comportamento.
            onAccessibilityTap = { onShortTap(currentState) }
        }
        val params = baseParams(bubblePx, bubblePx).apply {
            x = attachX
            y = attachY
        }

        attachTouchHandler(view, params)
        runCatching {
            windowManager.addView(view, params)
            bubbleView = view
            layoutParams = params
        }
    }

    fun detach() {
        removeDropTarget()
        val view = bubbleView ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        bubbleView = null
        layoutParams = null
    }

    private fun baseParams(width: Int, height: Int): WindowManager.LayoutParams {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            width,
            height,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
    }

    private fun showDropTarget() {
        if (dropTarget != null) return
        val size = dp(DROP_TARGET_DP)
        val dm = context.resources.displayMetrics
        val view = DropTargetView(context)
        val params = baseParams(size, size).apply {
            x = (dm.widthPixels - size) / 2
            y = (dm.heightPixels - size - dp(48)).coerceAtLeast(0)
        }
        runCatching {
            windowManager.addView(view, params)
            dropTarget = view
            dropParams = params
        }
    }

    private fun removeDropTarget() {
        val view = dropTarget ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        dropTarget = null
        dropParams = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouchHandler(view: BubbleCanvasView, params: WindowManager.LayoutParams) {
        var downRawX = 0f
        var downRawY = 0f
        var startParamX = 0
        var startParamY = 0
        var hasDragged = false
        var overTarget = false

        fun isOverTarget(): Boolean {
            val target = dropTarget ?: return false
            val targetParams = dropParams ?: return false
            val bubbleCenterX = params.x + params.width / 2f
            val bubbleCenterY = params.y + params.height / 2f
            val targetCenterX = targetParams.x + targetParams.width / 2f
            val targetCenterY = targetParams.y + targetParams.height / 2f
            val distance = hypot(bubbleCenterX - targetCenterX, bubbleCenterY - targetCenterY)
            return distance <= (params.width / 2f + targetParams.width / 2f) * 0.9f
        }

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startParamX = params.x
                    startParamY = params.y
                    savedBubbleX = params.x
                    savedBubbleY = params.y
                    hasDragged = false
                    overTarget = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!hasDragged && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        hasDragged = true
                        showDropTarget()
                    }
                    if (hasDragged) {
                        val dm = context.resources.displayMetrics
                        // Nunca entra na faixa da status bar/cabeçalho nem
                        // cola nas bordas: é lá que ficam sino e engrenagem.
                        params.x = BotBubblePolicy.clampX(
                            xPx = startParamX + dx.toInt(),
                            screenWidthPx = dm.widthPixels,
                            windowPx = params.width,
                            edgeMarginPx = dp(BotBubblePolicy.EDGE_MARGIN_DP)
                        )
                        params.y = BotBubblePolicy.clampY(
                            yPx = startParamY + dy.toInt(),
                            screenHeightPx = dm.heightPixels,
                            windowPx = params.height,
                            minTopPx = dp(BotBubblePolicy.MIN_TOP_DP),
                            edgeMarginPx = dp(BotBubblePolicy.EDGE_MARGIN_DP)
                        )
                        runCatching { windowManager.updateViewLayout(view, params) }

                        val nowOver = isOverTarget()
                        if (nowOver != overTarget) {
                            overTarget = nowOver
                            dropTarget?.setActive(overTarget)
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val stopped = hasDragged && overTarget && event.actionMasked == MotionEvent.ACTION_UP
                    removeDropTarget()
                    if (stopped) {
                        onHoldStopCompleted()
                    } else if (!hasDragged && event.actionMasked == MotionEvent.ACTION_UP) {
                        onShortTap(currentState)
                    } else if (hasDragged) {
                        // guarda a posição nova (sem desligar)
                        savedBubbleX = params.x
                        savedBubbleY = params.y
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    companion object {
        const val REST_WINDOW_DP = 48
        const val DROP_TARGET_DP = 76
    }
}

/**
 * Disco discreto de ~39dp dentro da janela de toque de 48dp: ícone de robô
 * na cor do estado + ponto de estado no canto. Sem texto em inglês; o estado
 * também vai na descrição para o leitor de tela (nunca só pela cor).
 */
private class BubbleCanvasView(context: Context) : View(context) {

    private var colorState: BotBubbleColorState = BotBubbleColorState.GRAY
    private var mapsActive: Boolean = false

    /** Toque via leitor de tela; equivale ao toque curto com o dedo. */
    var onAccessibilityTap: (() -> Unit)? = null

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(115, 6, 8, 22)
        style = Paint.Style.FILL
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pinPath = Path()
    private val headRect = RectF()
    private val mouthRect = RectF()

    // Cores fixas resolvidas uma vez: parseColor em onDraw acontecia a cada
    // invalidacao da bolha e alocava sem necessidade.
    private val discColor = Color.argb(238, 15, 23, 42) // azul-noturno do tema
    private val greenColor = Color.parseColor("#00C853")
    private val redColor = Color.parseColor("#EF4444")
    private val grayGlyphColor = Color.parseColor("#CBD5E1")
    private val grayDotColor = Color.parseColor("#94A3B8")
    private val greenBorderColor = Color.parseColor("#00C853")
    private val redBorderColor = Color.parseColor("#EF4444")
    private val grayBorderColor = Color.parseColor("#64748B")
    private val mapsBlueColor = Color.parseColor("#1A73E8")

    init {
        isClickable = true
        contentDescription = BotBubblePolicy.contentDescription(colorState)
    }

    fun setBubbleState(state: BotBubbleColorState, mapsActive: Boolean) {
        if (state != colorState) {
            contentDescription = BotBubblePolicy.contentDescription(state)
        }
        if (state == colorState && mapsActive == this.mapsActive) return
        colorState = state
        this.mapsActive = mapsActive
        invalidate()
    }

    fun cancelHoldAnimation() = Unit

    override fun performClick(): Boolean {
        super.performClick()
        onAccessibilityTap?.invoke()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        // Janela de toque continua 48dp; o disco visual fica em ~39dp.
        val coreRadius = minOf(width, height) / 2f - (4.5f * density)

        val stateColor = when (colorState) {
            BotBubbleColorState.GREEN -> greenColor
            BotBubbleColorState.RED -> redColor
            BotBubbleColorState.GRAY -> grayGlyphColor
        }
        val dotColor = when (colorState) {
            BotBubbleColorState.GREEN -> greenColor
            BotBubbleColorState.RED -> redColor
            BotBubbleColorState.GRAY -> grayDotColor
        }

        canvas.drawCircle(cx, cy + (1.5f * density), coreRadius + (1.5f * density), shadowPaint)
        fillPaint.color = discColor
        canvas.drawCircle(cx, cy, coreRadius, fillPaint)

        borderPaint.strokeWidth = 1.5f * density
        borderPaint.color = when (colorState) {
            BotBubbleColorState.GREEN -> greenBorderColor
            BotBubbleColorState.RED -> redBorderColor
            BotBubbleColorState.GRAY -> grayBorderColor
        }
        canvas.drawCircle(cx, cy, coreRadius - (0.75f * density), borderPaint)

        drawRobotGlyph(canvas, cx, cy, density, stateColor)

        // Ponto de estado no canto superior direito, com anel branco.
        val dotRadius = 4.2f * density
        val dotX = cx + coreRadius * 0.72f
        val dotY = cy - coreRadius * 0.72f
        badgeRingPaint.strokeWidth = 1.4f * density
        badgeRingPaint.color = Color.WHITE
        canvas.drawCircle(dotX, dotY, dotRadius + (0.7f * density), badgeRingPaint)
        badgePaint.color = dotColor
        canvas.drawCircle(dotX, dotY, dotRadius, badgePaint)

        if (mapsActive) {
            // Selo do Google Maps: o robô está acompanhando o deslocamento.
            val badgeRadius = 7.5f * density
            val bx = cx + coreRadius * 0.66f
            val by = cy + coreRadius * 0.60f
            badgeRingPaint.strokeWidth = 1.6f * density
            badgeRingPaint.color = Color.WHITE
            canvas.drawCircle(bx, by, badgeRadius + 1.2f * density, badgeRingPaint)
            badgePaint.color = mapsBlueColor
            canvas.drawCircle(bx, by, badgeRadius, badgePaint)

            val pinRadius = 3.1f * density
            badgePaint.color = Color.WHITE
            canvas.drawCircle(bx, by - (1.2f * density), pinRadius, badgePaint)
            pinPath.reset()
            pinPath.moveTo(bx - (pinRadius * 0.95f), by - (0.4f * density))
            pinPath.lineTo(bx + (pinRadius * 0.95f), by - (0.4f * density))
            pinPath.lineTo(bx, by + (pinRadius * 1.55f))
            pinPath.close()
            canvas.drawPath(pinPath, badgePaint)
            badgePaint.color = mapsBlueColor
            canvas.drawCircle(bx, by - (1.2f * density), pinRadius * 0.40f, badgePaint)
        }
    }

    /** Robô simples: antena, cabeça arredondada, olhos e boca vazados. */
    private fun drawRobotGlyph(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        density: Float,
        color: Int
    ) {
        glyphPaint.color = color
        cutoutPaint.color = discColor

        val headHalfWidth = 8.5f * density
        val headTop = cy - (4.5f * density)
        val headBottom = cy + (8.5f * density)

        // Antena: haste + bolinha.
        glyphPaint.strokeWidth = 1.8f * density
        glyphPaint.style = Paint.Style.STROKE
        canvas.drawLine(cx, headTop, cx, headTop - (4f * density), glyphPaint)
        glyphPaint.style = Paint.Style.FILL
        canvas.drawCircle(cx, headTop - (5.2f * density), 1.9f * density, glyphPaint)

        // Orelhas laterais.
        headRect.set(
            cx - headHalfWidth - (2.4f * density),
            cy - (0.5f * density),
            cx - headHalfWidth,
            cy + (4.5f * density)
        )
        canvas.drawRoundRect(headRect, 1.2f * density, 1.2f * density, glyphPaint)
        headRect.set(
            cx + headHalfWidth,
            cy - (0.5f * density),
            cx + headHalfWidth + (2.4f * density),
            cy + (4.5f * density)
        )
        canvas.drawRoundRect(headRect, 1.2f * density, 1.2f * density, glyphPaint)

        // Cabeça.
        headRect.set(cx - headHalfWidth, headTop, cx + headHalfWidth, headBottom)
        canvas.drawRoundRect(headRect, 4f * density, 4f * density, glyphPaint)

        // Olhos e boca vazados na cor do disco.
        canvas.drawCircle(cx - (4f * density), cy + (0.8f * density), 1.8f * density, cutoutPaint)
        canvas.drawCircle(cx + (4f * density), cy + (0.8f * density), 1.8f * density, cutoutPaint)
        mouthRect.set(
            cx - (3.2f * density),
            cy + (4.6f * density),
            cx + (3.2f * density),
            cy + (6.4f * density)
        )
        canvas.drawRoundRect(mouthRect, 0.9f * density, 0.9f * density, cutoutPaint)
    }
}

/** Alvo vermelho no rodapé: soltar a bolha aqui desliga o bot. */
private class DropTargetView(context: Context) : View(context) {

    private var active = false
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()

    init {
        setBackgroundColor(Color.TRANSPARENT)
    }

    fun setActive(value: Boolean) {
        if (active == value) return
        active = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        val radius = (FloatingBotBubbleOverlay.DROP_TARGET_DP * density / 2f) - (4f * density)

        fill.color = if (active) Color.parseColor("#FF1744") else Color.argb(150, 120, 20, 30)
        canvas.drawCircle(cx, cy, radius, fill)

        ring.strokeWidth = 2.5f * density
        ring.color = if (active) Color.WHITE else Color.argb(180, 255, 205, 210)
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(rect, 0f, 360f, false, ring)

        glyph.textSize = 26f * density
        val textY = cy - ((glyph.descent() + glyph.ascent()) / 2f)
        canvas.drawText("✕", cx, textY, glyph)
    }
}
