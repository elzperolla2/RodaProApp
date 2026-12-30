package com.example.ui.sections

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

// Obsidian Dark Mode tokens specified for Robot Configuration
internal val RobotObsidianBg = Color(0xFF0B0E11)
internal val RobotCardBg = Color(0xFF141B24)
internal val RobotCardBorder = Color(0xFF222E3C)
internal val RobotGold = Color(0xFFF2C94C)
internal val RobotGreen = Color(0xFF27AE60)
internal val RobotCyan = Color(0xFF2D9CDB)
internal val RobotCoral = Color(0xFFEB5757)
internal val RobotTrackBg = Color(0xFF202B38)

private fun snapToStep(value: Float, min: Float, max: Float, step: Float): Float {
    val safeStep = step.coerceAtLeast(0.001f)
    val clamped = value.coerceIn(min, max)
    val stepsCount = ((clamped - min) / safeStep).roundToInt()
    return (min + stepsCount * safeStep).coerceIn(min, max)
}

/**
 * Slider horizontal customizado no padrão Obsidian Dark Mode com:
 * - Track 6.dp arredondado com preenchimento em gradiente e marcações (ticks) discretas
 * - Thumb circular 24.dp -> 30.dp (spring MediumLow) e halo radial (alpha 0 -> 0.35f)
 * - Tooltip flutuante animada acima do thumb durante arraste/toque
 * - Vibração tátil (TextHandleMove) a cada novo passo cruzado
 * - Auto-persistência em [onValueChangeFinished] ao soltar o dedo
 */
@Composable
internal fun AnimatedMetricSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    accentColor: Color,
    formatValue: (Float) -> String,
    minLabel: String,
    maxLabel: String,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    formatTooltip: (Float) -> String = formatValue,
    leadingBadge: (@Composable () -> Unit)? = null,
    testTag: String = ""
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val span = (maxVal - minVal).coerceAtLeast(0.001f)

    var localValue by remember(value) { mutableFloatStateOf(snapToStep(value, minVal, maxVal, step)) }
    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val interactionSource = remember { MutableInteractionSource() }
    val sourceDragged by interactionSource.collectIsDraggedAsState()
    val sourcePressed by interactionSource.collectIsPressedAsState()
    val active = isDragging || sourceDragged || sourcePressed

    val thumbSize by animateDpAsState(
        targetValue = if (active) 30.dp else 24.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "slider_thumb_size"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (active) 0.35f else 0f,
        animationSpec = tween(durationMillis = if (active) 120 else 220),
        label = "slider_halo_alpha"
    )

    val fraction = ((localValue - minVal) / span).coerceIn(0f, 1f)
    val tickCount = remember(minVal, maxVal, step) {
        val rawSteps = ((maxVal - minVal) / step).roundToInt()
        when {
            rawSteps <= 10 -> rawSteps.coerceAtLeast(2)
            rawSteps <= 20 -> 5
            else -> 6
        }
    }

    fun updateFromPx(xPx: Float) {
        val rawFrac = (xPx / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val snapped = snapToStep(minVal + rawFrac * span, minVal, maxVal, step)
        if (kotlin.math.abs(snapped - localValue) > step * 0.25f) {
            localValue = snapped
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(localValue, valueRange)
                setProgress { target ->
                    val snapped = snapToStep(target, minVal, maxVal, step)
                    localValue = snapped
                    onValueChangeFinished(snapped)
                    true
                }
            },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Rótulo à esquerda + valor animado em destaque à direita
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                leadingBadge?.invoke()
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedContent(
                targetState = formatValue(localValue),
                transitionSpec = {
                    (fadeIn(tween(110)) + slideInVertically { it / 3 }) togetherWith
                        (fadeOut(tween(90)) + slideOutVertically { -it / 3 })
                },
                label = "slider_value_anim"
            ) { formatted ->
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp
                    ),
                    color = accentColor,
                    maxLines = 1
                )
            }
        }

        // Trilho interativo (48.dp de área de toque garantida) + bolha flutuante
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(minVal, maxVal, step) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isDragging = true
                        updateFromPx(down.position.x)
                        var currentId = down.id
                        var released = false
                        while (!released) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == currentId }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                released = true
                            } else {
                                currentId = change.id
                                updateFromPx(change.position.x)
                                change.consume()
                            }
                        }
                        isDragging = false
                        onValueChangeFinished(localValue)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Track 6.dp + preenchimento em gradiente + ticks discretos
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .align(Alignment.Center)
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = RobotTrackBg,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = r
                )
                val fillW = (size.width * fraction).coerceIn(0f, size.width)
                if (fillW > 2f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.58f), accentColor),
                            startX = 0f,
                            endX = fillW.coerceAtLeast(4f)
                        ),
                        topLeft = Offset.Zero,
                        size = Size(fillW, size.height),
                        cornerRadius = r
                    )
                }
                // Ticks discretos sobre o trilho
                for (i in 1 until tickCount) {
                    val tx = size.width * (i.toFloat() / tickCount.toFloat())
                    drawLine(
                        color = Color.White.copy(alpha = if (tx <= fillW) 0.25f else 0.14f),
                        start = Offset(tx, size.height * 0.2f),
                        end = Offset(tx, size.height * 0.8f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            // Halo + Thumb circular animado
            val thumbPx = with(density) { thumbSize.toPx() }
            val haloSize = 48.dp
            val haloPx = with(density) { haloSize.toPx() }
            val centerXPx = (fraction * trackWidthPx).coerceIn(thumbPx / 2f, (trackWidthPx - thumbPx / 2f).coerceAtLeast(thumbPx / 2f))

            Box(
                modifier = Modifier
                    .offset { IntOffset((centerXPx - haloPx / 2f).roundToInt(), 0) }
                    .size(haloSize)
                    .align(Alignment.CenterStart),
                contentAlignment = Alignment.Center
            ) {
                if (haloAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = haloAlpha),
                                        accentColor.copy(alpha = haloAlpha * 0.28f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = accentColor,
                    border = BorderStroke(2.5.dp, RobotCardBg),
                    shadowElevation = if (active) 6.dp else 2.dp,
                    modifier = Modifier.size(thumbSize)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(if (active) 6.dp else 5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                }
            }

            // Tooltip/bolha flutuante acima do thumb enquanto arrasta
            val tooltipWidthPx = with(density) { 96.dp.toPx() }
            val clampedTooltipX = (centerXPx - tooltipWidthPx / 2f)
                .coerceIn(0f, (trackWidthPx - tooltipWidthPx).coerceAtLeast(0f))
            Box(
                modifier = Modifier
                    .zIndex(10f)
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            clampedTooltipX.roundToInt(),
                            with(density) { (-30).dp.roundToPx() }
                        )
                    }
                    .width(96.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = active,
                    enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.78f) + slideInVertically { it / 2 },
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.85f) + slideOutVertically { it / 3 }
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1D2733),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = formatTooltip(localValue),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.5.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Limites mín / máx discretos
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = minLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextMuted
            )
            Text(
                text = maxLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextMuted
            )
        }
    }
}

/**
 * Seletor segmentado `Livre | Média+ | Boa+ | Ótima+` com indicador dourado
 * deslizante animado (`animateDpAsState` para `offsetX`).
 */
@Composable
internal fun AnimatedSegmentedGradeSelector(
    selectedGrade: SemaphoreGrade?,
    onSelect: (SemaphoreGrade?) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val options = remember {
        listOf<Pair<SemaphoreGrade?, String>>(
            null to "Livre",
            SemaphoreGrade.MEDIA to "Média+",
            SemaphoreGrade.BOA to "Boa+",
            SemaphoreGrade.OTIMA to "Excelente+"
        )
    }
    val selectedIndex = options.indexOfFirst { it.first == selectedGrade }.coerceAtLeast(0)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = RobotObsidianBg,
        border = BorderStroke(1.dp, RobotCardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp)
        ) {
            val segmentWidth = maxWidth / options.size.toFloat()
            val indicatorOffsetX by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "grade_indicator_offset"
            )

            // Indicador dourado deslizante
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffsetX)
                    .width(segmentWidth)
                    .height(44.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFFF5D56A), RobotGold)
                        )
                    )
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                options.forEach { (grade, label) ->
                    val isSelected = selectedGrade == grade
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) RobotObsidianBg else TextSecondary,
                        animationSpec = tween(160),
                        label = "grade_text_color"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(grade)
                            }
                            .testTag("robot_editor_grade_${grade?.name?.lowercase() ?: "none"}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            ),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Chip de trava com animação suave de borda/fundo (`animateColorAsState`) e háptica.
 */
@Composable
internal fun AnimatedLockToggleChip(
    label: String,
    checked: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val bgColor by animateColorAsState(
        targetValue = if (checked) activeColor.copy(alpha = 0.20f) else Color(0xFF1A232E),
        animationSpec = tween(180),
        label = "lock_chip_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) activeColor.copy(alpha = 0.72f) else RobotCardBorder,
        animationSpec = tween(180),
        label = "lock_chip_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (checked) activeColor else TextMuted,
        animationSpec = tween(180),
        label = "lock_chip_content"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            AnimatedVisibility(visible = checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
