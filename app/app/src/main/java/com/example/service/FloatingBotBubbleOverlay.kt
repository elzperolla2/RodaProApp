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
 * Bolha flutuante do bot.
 * - Toque curto: verde->desliga, cinza->liga, vermelho->destrava.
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
        if (savedBubbleX < 0) savedBubbleX = (dm.widthPixels - bubblePx - dp(12)).coerceAtLeast(0)
        if (savedBubbleY < 0) savedBubbleY = (dm.heightPixels * 0.38f).toInt()

        val view = BubbleCanvasView(context).apply { setBubbleState(state, mapsActive) }
        val params = baseParams(bubblePx, bubblePx).apply {
            x = savedBubbleX
            y = savedBubbleY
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
                        val maxX = (dm.widthPixels - params.width).coerceAtLeast(0)
                        val maxY = (dm.heightPixels - params.height).coerceAtLeast(0)
                        params.x = (startParamX + dx.toInt()).coerceIn(0, maxX)
                        params.y = (startParamY + dy.toInt()).coerceIn(0, maxY)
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

private class BubbleCanvasView(context: Context) : View(context) {

    private var colorState: BotBubbleColorState = BotBubbleColorState.GRAY
    private var mapsActive: Boolean = false

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(115, 6, 8, 22)
        style = Paint.Style.FILL
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pinPath = Path()

    // Cores fixas resolvidas uma vez: parseColor em onDraw acontecia a cada
    // invalidacao da bolha e alocava sem necessidade.
    private val greenColor = Color.parseColor("#00C853")
    private val redColor = Color.parseColor("#EF4444")
    private val grayColor = Color.parseColor("#475569")
    private val greenBorderColor = Color.parseColor("#B9F6CA")
    private val redBorderColor = Color.parseColor("#FECACA")
    private val grayBorderColor = Color.parseColor("#CBD5E1")
    private val mapsBlueColor = Color.parseColor("#1A73E8")

    fun setBubbleState(state: BotBubbleColorState, mapsActive: Boolean) {
        if (state == colorState && mapsActive == this.mapsActive) return
        colorState = state
        this.mapsActive = mapsActive
        invalidate()
    }

    fun cancelHoldAnimation() = Unit

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        val coreRadius = (FloatingBotBubbleOverlay.REST_WINDOW_DP * density / 2f) - (3f * density)

        val (bgColor, label) = when (colorState) {
            BotBubbleColorState.GREEN -> greenColor to "BOT"
            BotBubbleColorState.RED -> redColor to "LOCK"
            BotBubbleColorState.GRAY -> grayColor to "OFF"
        }

        canvas.drawCircle(cx, cy + (1.5f * density), coreRadius + (2f * density), shadowPaint)
        fillPaint.color = bgColor
        canvas.drawCircle(cx, cy, coreRadius, fillPaint)

        borderPaint.strokeWidth = 2f * density
        borderPaint.color = when (colorState) {
            BotBubbleColorState.GREEN -> greenBorderColor
            BotBubbleColorState.RED -> redBorderColor
            BotBubbleColorState.GRAY -> grayBorderColor
        }
        canvas.drawCircle(cx, cy, coreRadius - density, borderPaint)

        glyphPaint.textSize = (if (colorState == BotBubbleColorState.RED) 10.5f else 11.5f) * density
        val textY = cy - ((glyphPaint.descent() + glyphPaint.ascent()) / 2f)
        canvas.drawText(label, cx, textY, glyphPaint)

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
