package com.example.ui.sections

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SmartRideAdvisor
import com.example.domain.rides.SmartRideBaseline
import com.example.ui.components.PlatformLogoAvatar
import com.example.ui.components.RodaFormatters
import com.example.ui.components.tactilePress
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CyanGrade = Color(0xFF22D3EE)
private val EmeraldGrade = Color(0xFF26D97F)
private val GoldGrade = Color(0xFFF0C449)
private val CoralGrade = Color(0xFFF05A5B)

internal fun gradeVisualColor(grade: SemaphoreGrade): Color = when (grade) {
    SemaphoreGrade.EXTRAORDINARIA -> CyanGrade
    SemaphoreGrade.OTIMA -> CyanGrade
    SemaphoreGrade.BOA -> EmeraldGrade
    SemaphoreGrade.MEDIA -> GoldGrade
    SemaphoreGrade.RUIM -> CoralGrade
    SemaphoreGrade.CATASTROFE -> CoralGrade
}

internal fun gradeShortBadge(grade: SemaphoreGrade): String = when (grade) {
    SemaphoreGrade.EXTRAORDINARIA -> "TOP"
    SemaphoreGrade.OTIMA -> "ÓTIMA"
    SemaphoreGrade.BOA -> "BOA"
    SemaphoreGrade.MEDIA -> "MÉDIA"
    SemaphoreGrade.RUIM -> "RUIM"
    SemaphoreGrade.CATASTROFE -> "RUIM"
}

@Composable
internal fun RidesRedesignHeader(
    driverName: String,
    cityLabel: String,
    totalOffers: Int,
    acceptedCount: Int,
    totalGrossBrl: Double,
    baseline: SmartRideBaseline?,
    sparklinePoints: List<Float> = emptyList(),
    onReaderClick: () -> Unit,
    onFilterClick: () -> Unit
) {
    val acceptancePct = com.example.domain.financial.PercentageMath
        .roundPercentInt(acceptedCount, totalOffers)
        .coerceIn(0, 100)
    val infiniteTransition = rememberInfiniteTransition(label = "rides_hero_motion")
    val arrowFloat by infiniteTransition.animateFloat(
        initialValue = 1.5f,
        targetValue = -1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_trend_bob"
    )
    val dotPulse by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkline_dot_pulse"
    )
    val sparkSweep by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkline_sweep"
    )
    val ambientGlow by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_border_glow"
    )

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        // Title Row compacto com pill de motorista • cidade igual à referência
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = "Corridas",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        letterSpacing = (-0.3).sp
                    ),
                    color = TextPrimary,
                    maxLines = 1
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF141C25),
                    border = BorderStroke(0.75.dp, BorderNavy.copy(alpha = 0.85f)),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = "$driverName • $cityLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                IconButton(
                    onClick = onFilterClick,
                    modifier = Modifier.testTag("rides_filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FilterList,
                        contentDescription = "Filtrar ofertas",
                        tint = TextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onReaderClick,
                    modifier = Modifier.testTag("rides_reader_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Ler oferta ou simular",
                        tint = TextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Hero Summary Card compacto com borda gradiente ouro -> ciano
        val heroShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(heroShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF211E13),
                            Color(0xFF111A23),
                            Color(0xFF0E1F2A)
                        )
                    )
                )
                .drawBehind {
                    // Halo superior esquerdo dourado
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                RodaYellow.copy(alpha = ambientGlow * 0.45f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.16f, 0f),
                            radius = size.width * 0.34f
                        ),
                        radius = size.width * 0.34f,
                        center = Offset(size.width * 0.16f, 0f)
                    )
                    // Halo inferior direito ciano
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyanGrade.copy(alpha = ambientGlow * 0.42f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.82f, size.height),
                            radius = size.width * 0.36f
                        ),
                        radius = size.width * 0.36f,
                        center = Offset(size.width * 0.82f, size.height)
                    )
                }
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            RodaYellow.copy(alpha = 0.58f + ambientGlow * 0.25f),
                            BorderNavy.copy(alpha = 0.55f),
                            CyanGrade.copy(alpha = 0.42f + ambientGlow * 0.25f)
                        )
                    ),
                    shape = heroShape
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isCompact = maxWidth < 340.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Esquerda: Ofertas Totais
                    Column(
                        modifier = Modifier.weight(0.95f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "OFERTAS TOTAIS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.8.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = TextMuted,
                            maxLines = 1
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = RodaFormatters.brl(totalGrossBrl),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (isCompact) 15.5.sp else 17.5.sp,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = RodaYellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = "Tendência de ofertas",
                                tint = RodaYellow,
                                modifier = Modifier
                                    .size(14.dp)
                                    .graphicsLayer {
                                        translationY = arrowFloat
                                    }
                            )
                        }
                        Text(
                            text = "$totalOffers ofertas • $acceptedCount aceitas ($acceptancePct%)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.sp,
                                lineHeight = 9.5.sp
                            ),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Divisor vertical sutil com fade
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .width(1.dp)
                            .height(34.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        BorderNavy.copy(alpha = 0.9f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Direita: Média dos últimos 30 dias + Sparkline minimalista + 2 pills compactos
                    Column(
                        modifier = Modifier.weight(1.12f),
                        verticalArrangement = Arrangement.spacedBy(3.5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isCompact) "MÉDIA 30 DIAS" else "MÉDIA ÚLTIMOS 30 DIAS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp
                                ),
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Sparkline30Days(
                                points = sparklinePoints,
                                dotPulse = dotPulse,
                                sweepProgress = sparkSweep,
                                modifier = Modifier
                                    .width(if (isCompact) 30.dp else 36.dp)
                                    .height(12.dp)
                            )
                        }

                        if (baseline != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BaselineMetricPill(
                                    icon = Icons.Filled.Route,
                                    text = "${RodaFormatters.brl(baseline.avgPerKm)}/km",
                                    accent = EmeraldGrade,
                                    containerColor = Color(0xFF10241F),
                                    modifier = Modifier.weight(1f)
                                )
                                BaselineMetricPill(
                                    icon = Icons.Filled.Schedule,
                                    text = "${RodaFormatters.brl(baseline.avgPerHour)}/h",
                                    accent = GoldGrade,
                                    containerColor = Color(0xFF231E12),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = CardNavyElevated.copy(alpha = 0.7f),
                                border = BorderStroke(0.75.dp, BorderNavy.copy(alpha = 0.7f))
                            ) {
                                Text(
                                    text = "Coletando histórico (mín. 3)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BaselineMetricPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    accent: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.36f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(9.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    letterSpacing = (-0.3).sp
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Sparkline30Days(
    points: List<Float>,
    dotPulse: Float,
    sweepProgress: Float,
    modifier: Modifier = Modifier
) {
    val drawReveal = remember { Animatable(0f) }
    LaunchedEffect(points) {
        drawReveal.snapTo(0f)
        drawReveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
        )
    }

    Canvas(modifier = modifier) {
        val padX = 1.5.dp.toPx()
        val padY = 1.5.dp.toPx()
        val w = (size.width - padX * 2f).coerceAtLeast(1f)
        val h = (size.height - padY * 2f).coerceAtLeast(1f)

        val effectivePoints = when {
            points.size >= 2 -> points
            points.size == 1 -> listOf(0.55f, 0.55f)
            else -> listOf(0.65f, 0.65f)
        }
        val minV = effectivePoints.minOrNull() ?: 0f
        val maxV = effectivePoints.maxOrNull() ?: 1f
        val span = (maxV - minV).takeIf { it > 0.001f } ?: 1f

        val coords = effectivePoints.mapIndexed { idx, v ->
            val x = padX + (idx.toFloat() / (effectivePoints.size - 1).coerceAtLeast(1)) * w
            val normY = if (maxV - minV > 0.001f) ((v - minV) / span) else 0.5f
            val y = padY + (1f - normY.coerceIn(0.10f, 0.90f)) * h
            Offset(x, y)
        }

        val fullPath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 0 until coords.lastIndex) {
                val p0 = coords[i]
                val p1 = coords[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val measure = PathMeasure().apply { setPath(fullPath, false) }
        val totalLen = measure.length
        if (totalLen <= 0f) return@Canvas

        val revealLen = totalLen * drawReveal.value.coerceIn(0.05f, 1f)
        val visiblePath = Path()
        measure.getSegment(0f, revealLen, visiblePath, true)

        // Preenchimento mínimo sutil sob a curva
        val endPos = measure.getPosition(revealLen)
        val fillPath = Path().apply {
            addPath(visiblePath)
            lineTo(endPos.x, size.height)
            lineTo(coords.first().x, size.height)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    RodaYellow.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                startY = padY,
                endY = size.height
            )
        )

        // Traço fino minimalista dourado
        drawPath(
            path = visiblePath,
            brush = Brush.horizontalGradient(
                listOf(RodaYellow.copy(alpha = 0.58f), Color(0xFFFFDE73))
            ),
            style = Stroke(
                width = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Pulso sutil viajando após revelação
        if (drawReveal.value >= 0.98f && points.size >= 2) {
            val shimmerCenter = totalLen * sweepProgress
            val shimmerStart = (shimmerCenter - totalLen * 0.14f).coerceAtLeast(0f)
            val shimmerEnd = (shimmerCenter + totalLen * 0.14f).coerceAtMost(totalLen)
            if (shimmerEnd > shimmerStart) {
                val shimmerPath = Path()
                measure.getSegment(shimmerStart, shimmerEnd, shimmerPath, true)
                drawPath(
                    path = shimmerPath,
                    color = Color.White.copy(alpha = 0.55f),
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        // Ponto minimalista pulsante na ponta
        drawCircle(
            color = RodaYellow.copy(alpha = 0.30f * dotPulse),
            radius = (2.8f + 0.9f * dotPulse).dp.toPx(),
            center = endPos
        )
        drawCircle(
            color = Color(0xFFFFE58A),
            radius = 1.5.dp.toPx(),
            center = endPos
        )
    }
}

@Composable
internal fun RidesRedesignSegmentedControl(
    acceptedCount: Int,
    touchedCount: Int,
    acceptedSelected: Boolean,
    onAcceptedClick: () -> Unit,
    onTouchedClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(50),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.9f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RedesignSegmentPill(
                label = "Aceitas ($acceptedCount)",
                showBotBadge = false,
                selected = acceptedSelected,
                onClick = onAcceptedClick,
                modifier = Modifier.weight(1f).testTag("rides_tab_registradas")
            )
            RedesignSegmentPill(
                label = "Tocadas ($touchedCount)",
                showBotBadge = true,
                selected = !acceptedSelected,
                onClick = onTouchedClick,
                modifier = Modifier.weight(1f).testTag("rides_tab_tocadas")
            )
        }
    }
}

@Composable
private fun RedesignSegmentPill(
    label: String,
    showBotBadge: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val pillShape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .fillMaxSize()
            .tactilePress(interactionSource, pressedScale = 0.96f)
            .clip(pillShape)
            .background(
                if (selected) {
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFF6D46C),
                            Color(0xFFE3AE2D),
                            Color(0xFFC58D18)
                        )
                    )
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF101923), Color(0xFF0E161F)))
                }
            )
            .border(
                width = 0.9.dp,
                color = if (selected) Color(0xFFFFE58F).copy(alpha = 0.65f) else BorderNavy.copy(alpha = 0.65f),
                shape = pillShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 13.5.sp
                ),
                color = if (selected) MidnightBg else TextPrimary.copy(alpha = 0.9f),
                maxLines = 1
            )
            if (showBotBadge) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = if (selected) ProfitGreen else ProfitGreen.copy(alpha = 0.16f),
                    border = BorderStroke(
                        0.75.dp,
                        if (selected) Color.Transparent else ProfitGreen.copy(alpha = 0.55f)
                    )
                ) {
                    Text(
                        text = "BOT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = if (selected) MidnightBg else ProfitGreen,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RideOfferRedesignCard(
    ride: RideEntity,
    config: RideEvaluationConfig,
    baseline: SmartRideBaseline?,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
    isDeleting: Boolean = false,
    modifier: Modifier = Modifier
) {
    val platform = remember(ride.platform) {
        runCatching { RidePlatform.valueOf(ride.platform) }.getOrNull()
            ?: PlatformCatalog.inferPlatform(null, null, ride.platform)
    }
    val metrics = remember(ride, config, baseline) {
        SmartRideAdvisor.metrics(ride, config, baseline)
    }
    val gradeColor = gradeVisualColor(metrics.grade)
    val badgeText = "${gradeShortBadge(metrics.grade)} ${metrics.score}"
    val isTopTier = metrics.grade == SemaphoreGrade.EXTRAORDINARIA || metrics.grade == SemaphoreGrade.OTIMA
    val isGoodTier = metrics.grade == SemaphoreGrade.BOA
    val isBadTier = metrics.grade == SemaphoreGrade.RUIM || metrics.grade == SemaphoreGrade.CATASTROFE

    val badgeIcon = when {
        isTopTier -> Icons.Filled.Star
        isGoodTier -> Icons.Filled.Check
        metrics.grade == SemaphoreGrade.MEDIA -> Icons.Filled.Remove
        else -> Icons.Filled.Close
    }
    val baseBorderColor = when {
        isTopTier -> CyanGrade.copy(alpha = 0.56f)
        isGoodTier -> EmeraldGrade.copy(alpha = 0.30f)
        isBadTier -> CoralGrade.copy(alpha = 0.32f)
        else -> GoldGrade.copy(alpha = 0.24f)
    }
    val cardGradient = when {
        isTopTier -> Brush.horizontalGradient(listOf(Color(0xFF0E232D), Color(0xFF101926)))
        isGoodTier -> Brush.horizontalGradient(listOf(Color(0xFF0F2020), CardNavy))
        isBadTier -> Brush.horizontalGradient(listOf(Color(0xFF1F161D), CardNavy))
        else -> Brush.horizontalGradient(listOf(Color(0xFF1D1B16), CardNavy))
    }

    val timeText = remember(ride.timestampMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ride.timestampMillis))
    }
    val totalKm = (ride.pickupDistanceKm + ride.distanceKm).coerceAtLeast(ride.distanceKm)
    val ptBr = remember { Locale("pt", "BR") }
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current

    // Animação da barra vermelha carregando ao segurar para apagar
    val holdProgress = remember(ride.id) { Animatable(0f) }
    val deleteProgress = remember(ride.id) { Animatable(0f) }

    LaunchedEffect(interactionSource, isDeleting) {
        var chargeJob: Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    if (!isDeleting) {
                        chargeJob?.cancel()
                        chargeJob = launch {
                            delay(110L)
                            holdProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    chargeJob?.cancel()
                    if (!isDeleting) {
                        launch {
                            holdProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(isDeleting) {
        if (isDeleting) {
            holdProgress.snapTo(0f)
            deleteProgress.snapTo(0f)
            deleteProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        } else {
            deleteProgress.snapTo(0f)
        }
    }

    val dangerProgress = maxOf(holdProgress.value, deleteProgress.value).coerceIn(0f, 1f)
    val borderColor = if (dangerProgress > 0.01f) {
        lerp(baseBorderColor, AlertRed.copy(alpha = 0.90f), dangerProgress)
    } else {
        baseBorderColor
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .tactilePress(interactionSource, pressedScale = 0.975f)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isDeleting,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .testTag("ride_item_${ride.id}"),
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(if (isTopTier || dangerProgress > 0.05f) 1.2.dp else 1.dp, borderColor)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
        ) {
            // Fundo vermelho carregando progressivamente da esquerda para a direita
            if (dangerProgress > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0f to AlertRed.copy(alpha = 0.24f * dangerProgress),
                                    dangerProgress.coerceIn(0.01f, 0.99f) to Color(0xFFFF6B6B).copy(alpha = 0.30f),
                                    (dangerProgress + 0.02f).coerceAtMost(1f) to Color.Transparent,
                                    1f to Color.Transparent
                                )
                            )
                        )
                )
            }

            val isCompact = maxWidth < 360.dp // S23 (384dp) usa o card compacto: métricas inteiras
            val avatarSize = if (isCompact) 35.dp else 38.dp
            val fareSize = if (isCompact) 15.5.sp else 16.5.sp
            val metricSize = if (isCompact) 10.sp else 11.sp
            val badgeWidth = if (isCompact) 78.dp else 84.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = 1f - 0.18f * deleteProgress.value
                    }
                    .padding(horizontal = if (isCompact) 9.dp else 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp)
            ) {
                PlatformLogoAvatar(
                    platform = platform,
                    platformName = platform.displayName,
                    size = avatarSize,
                    borderColor = gradeColor.copy(alpha = if (isTopTier) 0.78f else 0.45f)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Row 1: Fare • HH:mm | Vertically aligned fixed-width Grade Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = RodaFormatters.brl(ride.grossAmount),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = fareSize
                                ),
                                color = if (isTopTier) Color(0xFFF3FDFF) else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "• $timeText",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = TextMuted,
                                maxLines = 1
                            )
                        }

                        Surface(
                            modifier = Modifier.width(badgeWidth),
                            shape = RoundedCornerShape(50),
                            color = gradeColor.copy(alpha = if (isTopTier) 0.20f else 0.14f),
                            border = BorderStroke(1.dp, gradeColor.copy(alpha = if (isTopTier) 0.85f else 0.62f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 5.dp, vertical = 2.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = badgeIcon,
                                    contentDescription = null,
                                    tint = gradeColor,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = if (isCompact) 9.sp else 9.5.sp
                                    ),
                                    color = gradeColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Row 2: R$/km • R$/h | total km • min (compact 2-row card matching reference)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "R$ %.2f/km".format(ptBr, metrics.perKm),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = metricSize
                                ),
                                color = KpiCyan,
                                maxLines = 1
                            )
                            Text("•", color = TextMuted.copy(alpha = 0.7f), fontSize = 9.5.sp)
                            Text(
                                text = "R$ %.2f/h".format(ptBr, metrics.perHour),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = metricSize
                                ),
                                color = RodaYellow,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = if (!isCompact && ride.pickupDistanceKm >= 0.5) {
                                "Emb. %.1f • %.1f km".format(ptBr, ride.pickupDistanceKm, totalKm)
                            } else {
                                "%.1f km • %d min".format(ptBr, totalKm, ride.durationMinutes)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = if (isCompact) 9.5.sp else 10.sp
                            ),
                            color = if (!isCompact && ride.pickupDistanceKm >= 3.0) AlertAmber else TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Barra inferior de carregamento ao segurar / confirmar exclusão
            if (dangerProgress > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(AlertRed.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(dangerProgress)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        AlertRed,
                                        Color(0xFFFF6B6B),
                                        Color(0xFFFFB4B4)
                                    )
                                )
                            )
                    )
                }

                if (dangerProgress >= 0.14f) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AlertRed.copy(alpha = (0.92f * dangerProgress).coerceIn(0.45f, 0.96f)),
                        border = BorderStroke(0.8.dp, Color(0xFFFFB4B4).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                            .graphicsLayer {
                                alpha = ((dangerProgress - 0.12f) / 0.35f).coerceIn(0f, 1f)
                                val scale = 0.90f + 0.10f * dangerProgress
                                scaleX = scale
                                scaleY = scale
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isDeleting) "Apagando..." else "Apagar ${(dangerProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.5.sp
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RideDetailRedesignSheet(
    ride: RideEntity,
    config: RideEvaluationConfig,
    baseline: SmartRideBaseline?,
    cityHint: String = "",
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
    onClassify: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val platform = remember(ride.platform) {
        runCatching { RidePlatform.valueOf(ride.platform) }.getOrNull()
            ?: PlatformCatalog.inferPlatform(null, null, ride.platform)
    }
    val metrics = remember(ride, config, baseline) {
        SmartRideAdvisor.metrics(ride, config, baseline)
    }
    val gradeColor = gradeVisualColor(metrics.grade)
    val timeText = remember(ride.timestampMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ride.timestampMillis))
    }
    val ptBr = remember { Locale("pt", "BR") }
    val isTouched = ride.rideState == RideRecordState.TOCADA.name
    val isTopTier = metrics.grade == SemaphoreGrade.EXTRAORDINARIA || metrics.grade == SemaphoreGrade.OTIMA

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightBg,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PlatformLogoAvatar(
                        platform = platform,
                        platformName = platform.displayName,
                        size = 30.dp
                    )
                    Column {
                        Text(
                            text = platform.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Oferta às $timeText • ID #${ride.id}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = TextMuted
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = gradeColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, gradeColor.copy(alpha = 0.72f))
                    ) {
                        Text(
                            text = "${gradeShortBadge(metrics.grade)} ${metrics.score}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.5.sp
                            ),
                            color = gradeColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Fechar detalhes",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Compact Hero Strip: Value + Net Profit + R$/km • R$/h • Cost
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, if (isTopTier) CyanGrade.copy(alpha = 0.45f) else BorderNavy)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = RodaFormatters.brl(ride.grossAmount),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 28.sp
                            ),
                            color = RodaYellow
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Líquido ${RodaFormatters.brl(metrics.netProfitBrl)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                ),
                                color = if (metrics.netProfitBrl >= 0.0) ProfitGreen else AlertRed
                            )
                            Text(
                                text = "Custo: ${RodaFormatters.brl(ride.estimatedCostBrl)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = TextMuted
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DetailMetricPill(
                            label = "R$/KM",
                            value = "R$ %.2f".format(ptBr, metrics.perKm),
                            valueColor = KpiCyan,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricPill(
                            label = "R$/HORA",
                            value = "R$ %.2f".format(ptBr, metrics.perHour),
                            valueColor = RodaYellow,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricPill(
                            label = "EMBARQUE",
                            value = "%.1f km".format(ptBr, ride.pickupDistanceKm),
                            valueColor = if (ride.pickupDistanceKm >= 3.0) AlertAmber else TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricPill(
                            label = "VIAGEM",
                            value = "%.1f • %dm".format(ptBr, ride.distanceKm, ride.durationMinutes),
                            valueColor = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Real Free Route Map (OpenStreetMap + OSRM + Cache Offline por corrida, zero API key!)
            FreeRideRouteMapCard(
                rideId = ride.id,
                originText = ride.originText,
                destinationText = ride.destinationText.ifBlank { ride.destinationNeighborhood },
                cityHint = cityHint,
                pickupKm = ride.pickupDistanceKm,
                tripKm = ride.distanceKm,
                durationMinutes = ride.durationMinutes,
                gradeColor = gradeColor,
                onOpenMaps = {
                    openMapsRoute(
                        context,
                        ride.originText,
                        ride.destinationText.ifBlank { ride.destinationNeighborhood }
                    )
                }
            )

            // Compact Addresses Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AddressLaunchRow(
                        dotColor = ProfitGreen,
                        label = "Embarque (%.1f km)".format(ptBr, ride.pickupDistanceKm),
                        address = ride.originText.ifBlank { "Endereço não informado" },
                        onOpenMap = { openMapsSingle(context, ride.originText) }
                    )
                    HorizontalDivider(color = BorderNavy.copy(alpha = 0.55f))
                    AddressLaunchRow(
                        dotColor = AlertRed,
                        label = "Destino (%.1f km)".format(ptBr, ride.distanceKm),
                        address = ride.destinationText.ifBlank {
                            ride.destinationNeighborhood.ifBlank { "Destino não informado" }
                        },
                        subtitle = ride.destinationNeighborhood.takeIf { it.isNotBlank() }?.let {
                            "Bairro: $it • Toque para classificar"
                        },
                        onClickText = onClassify,
                        onOpenMap = { openMapsSingle(context, ride.destinationText.ifBlank { ride.destinationNeighborhood }) }
                    )
                }
            }

            // Concise single-summary Verdict Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = gradeColor.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, gradeColor.copy(alpha = 0.36f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SmartToy,
                        contentDescription = null,
                        tint = gradeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = buildString {
                            append(metrics.reason.ifBlank {
                                if (metrics.perKm >= config.targetPerKmBrl) "Acima da meta por km" else "Abaixo da meta por km"
                            })
                            if (ride.pickupDistanceKm >= 3.0) {
                                append(" • Embarque longo")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .background(CardNavy, RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Apagar registro",
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.6f)),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Fechar", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (isTouched) {
                    Button(
                        onClick = onAccept,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg),
                        modifier = Modifier.weight(1.2f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Aceitar", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun AddressLaunchRow(
    dotColor: Color,
    label: String,
    address: String,
    subtitle: String? = null,
    onClickText: (() -> Unit)? = null,
    onOpenMap: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dotColor, CircleShape)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .then(if (onClickText != null) Modifier.clickable(onClick = onClickText) else Modifier)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = dotColor)
            Text(
                text = address,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted)
            }
        }
        IconButton(onClick = onOpenMap) {
            Icon(
                imageVector = Icons.Filled.Directions,
                contentDescription = "Abrir no Google Maps",
                tint = KpiCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun openMapsSingle(context: Context, query: String) {
    if (query.isBlank()) return
    runCatching {
        val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun DetailMetricPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0B131C),
        border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                ),
                color = TextMuted,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun openMapsRoute(context: Context, origin: String, destination: String) {
    if (destination.isBlank()) return
    runCatching {
        val uri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&origin=${Uri.encode(origin)}&destination=${Uri.encode(destination)}"
        )
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
