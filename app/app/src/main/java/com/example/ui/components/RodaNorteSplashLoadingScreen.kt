package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.sin

private val SplashBaseNavy = Color(0xFF070922)
private val WaterLight = Color(0xFF67E8F9)
private val WaterMid = Color(0xFF0EA5E9)
private val WaterDeep = Color(0xFF0369A1)
private val SteelLight = Color(0xFFF8FAFC)
private val SteelMid = Color(0xFFCBD5E1)
private val SteelDark = Color(0xFF64748B)

@Composable
fun RodaNorteSplashLoadingScreen(
    progress: Float,
    statusMessage: String,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SplashBaseNavy, SplashBaseNavy, MidnightBg)
                )
            )
            .testTag("splash_loading_screen")
    ) {
        HighwayCurveBackdrop(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            RodaNorteAnimatedTowersLoader(
                fillProgress = clampedProgress,
                size = 196.dp,
                modifier = Modifier.testTag("splash_towers_animation")
            )

            Spacer(modifier = Modifier.height(14.dp))

            RodaNorteWordmark(fontSize = 38.sp)

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "TELEMETRIA & SEMÁFORO • RONDÔNIA",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 290.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(BorderNavy.copy(alpha = 0.85f))
                        .testTag("splash_progress_bar")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = clampedProgress.coerceAtLeast(0.06f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(RodaPurple, RodaYellow, ProfitGreen)
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF0E1336),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderNavy)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    color = if (clampedProgress >= 0.9f) ProfitGreen else RodaYellow,
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${(clampedProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = RodaYellow
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(44.dp))
        }

        Text(
            text = "Três Caixas d'Água • Porto Velho",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        )
    }
}

/**
 * Animated loading graphic built directly around the three water towers of Porto Velho ("caixas d'água").
 * Water fills each tank sequentially with animated wave crests while spire beacons and the golden highway pulse.
 */
@Composable
fun RodaNorteAnimatedTowersLoader(
    fillProgress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp
) {
    val cd = stringResource(R.string.cd_brand_logo)
    val transition = rememberInfiniteTransition(label = "towers_loader")

    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "water_wave_phase"
    )

    val beaconPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1650, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_cycle"
    )

    val glowScale by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    Canvas(
        modifier = modifier
            .size(width = size * 1.18f, height = size)
            .semantics { contentDescription = cd }
    ) {
        val w = this.size.width
        val h = this.size.height

        // Atmospheric radial glow behind the three water towers
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    RodaPurple.copy(alpha = 0.24f),
                    WaterMid.copy(alpha = 0.14f),
                    RodaYellow.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = Offset(w * 0.50f, h * 0.44f),
                radius = w * 0.52f * glowScale
            ),
            radius = w * 0.52f * glowScale,
            center = Offset(w * 0.50f, h * 0.44f)
        )

        // Draw back-to-front so center hero tower rises cleanly above flanking towers
        val leftFill = ((fillProgress * 1.35f) - 0.00f).coerceIn(0.18f, 0.90f)
        val rightFill = ((fillProgress * 1.35f) - 0.18f).coerceIn(0.18f, 0.90f)
        val centerFill = ((fillProgress * 1.35f) - 0.09f).coerceIn(0.22f, 0.94f)

        val leftPulse = beaconIntensity(beaconPhase, 0f)
        val centerPulse = beaconIntensity(beaconPhase, 1f)
        val rightPulse = beaconIntensity(beaconPhase, 2f)

        drawAnimatedWaterTower(
            cx = w * 0.25f,
            topY = h * 0.19f,
            tankW = w * 0.20f,
            tankH = h * 0.28f,
            baseY = h * 0.77f,
            legSpread = w * 0.125f,
            fillFraction = leftFill,
            wavePhase = wavePhase,
            beaconColor = ProfitGreen,
            beaconIntensity = leftPulse
        )

        drawAnimatedWaterTower(
            cx = w * 0.75f,
            topY = h * 0.21f,
            tankW = w * 0.195f,
            tankH = h * 0.27f,
            baseY = h * 0.71f,
            legSpread = w * 0.12f,
            fillFraction = rightFill,
            wavePhase = wavePhase + 1.4f,
            beaconColor = RodaPurple,
            beaconIntensity = rightPulse
        )

        drawAnimatedWaterTower(
            cx = w * 0.50f,
            topY = h * 0.07f,
            tankW = w * 0.25f,
            tankH = h * 0.32f,
            baseY = h * 0.74f,
            legSpread = w * 0.15f,
            fillFraction = centerFill,
            wavePhase = wavePhase + 0.7f,
            beaconColor = RodaYellow,
            beaconIntensity = centerPulse
        )

        // Dynamic sweeping golden highway arc beneath the three towers
        val roadHighlightProgress = (beaconPhase / 3f)
        drawSweepingHighwayArc(w, h, roadHighlightProgress)
    }
}

private fun beaconIntensity(cyclePhase: Float, index: Float): Float {
    val dist = kotlin.math.abs(cyclePhase - index)
    val wrapped = minOf(dist, 3f - dist)
    return (1f - wrapped * 0.85f).coerceIn(0.25f, 1f)
}

private fun DrawScope.drawAnimatedWaterTower(
    cx: Float,
    topY: Float,
    tankW: Float,
    tankH: Float,
    baseY: Float,
    legSpread: Float,
    fillFraction: Float,
    wavePhase: Float,
    beaconColor: Color,
    beaconIntensity: Float
) {
    val roofPeakY = topY + tankH * 0.09f
    val roofBaseY = topY + tankH * 0.30f
    val tankBotY = topY + tankH * 0.88f
    val bowlDepth = tankH * 0.16f
    val legTopY = tankBotY + bowlDepth * 0.45f

    // 1. Metallic steel cross-braced legs
    val legStroke = Stroke(width = tankW * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val braceStroke = Stroke(width = tankW * 0.075f, cap = StrokeCap.Round)
    val legBrush = Brush.verticalGradient(
        colors = listOf(SteelMid, SteelDark),
        startY = legTopY,
        endY = baseY
    )

    val topLeftX = cx - tankW * 0.34f
    val topRightX = cx + tankW * 0.34f
    val botLeftX = cx - legSpread
    val botRightX = cx + legSpread

    // Outer & center columns
    drawLine(legBrush, Offset(topLeftX, legTopY), Offset(botLeftX, baseY), strokeWidth = legStroke.width, cap = StrokeCap.Round)
    drawLine(legBrush, Offset(topRightX, legTopY), Offset(botRightX, baseY), strokeWidth = legStroke.width, cap = StrokeCap.Round)
    drawLine(legBrush, Offset(cx, legTopY + bowlDepth * 0.2f), Offset(cx, baseY - tankH * 0.08f), strokeWidth = braceStroke.width, cap = StrokeCap.Round)

    // Mid horizontal + X-bracing
    val midY = legTopY + (baseY - legTopY) * 0.46f
    val midLeftX = topLeftX + (botLeftX - topLeftX) * 0.46f
    val midRightX = topRightX + (botRightX - topRightX) * 0.46f
    drawLine(SteelMid.copy(alpha = 0.85f), Offset(midLeftX, midY), Offset(midRightX, midY), strokeWidth = braceStroke.width, cap = StrokeCap.Round)
    drawLine(SteelDark, Offset(topLeftX, legTopY + 4f), Offset(midRightX, midY), strokeWidth = braceStroke.width * 0.85f, cap = StrokeCap.Round)
    drawLine(SteelDark, Offset(topRightX, legTopY + 4f), Offset(midLeftX, midY), strokeWidth = braceStroke.width * 0.85f, cap = StrokeCap.Round)
    drawLine(SteelDark, Offset(midLeftX, midY), Offset(botRightX, baseY * 0.96f), strokeWidth = braceStroke.width * 0.85f, cap = StrokeCap.Round)
    drawLine(SteelDark, Offset(midRightX, midY), Offset(botLeftX, baseY * 0.96f), strokeWidth = braceStroke.width * 0.85f, cap = StrokeCap.Round)

    // 2. Cylindrical tank + rounded bowl silhouette
    val tankPath = Path().apply {
        moveTo(cx - tankW * 0.50f, roofBaseY)
        lineTo(cx - tankW * 0.50f, tankBotY)
        quadraticTo(cx, tankBotY + bowlDepth * 1.45f, cx + tankW * 0.50f, tankBotY)
        lineTo(cx + tankW * 0.50f, roofBaseY)
        close()
    }

    // Metallic cylinder shell shading
    drawPath(
        path = tankPath,
        brush = Brush.horizontalGradient(
            colors = listOf(SteelMid, SteelLight, SteelMid, Color(0xFF94A3B8)),
            startX = cx - tankW * 0.50f,
            endX = cx + tankW * 0.50f
        )
    )

    // 3. Clipped animated rising water wave inside the tank!
    clipPath(tankPath) {
        val totalTankVertical = (tankBotY + bowlDepth) - roofBaseY
        val waterTopY = (tankBotY + bowlDepth * 0.6f) - (totalTankVertical * fillFraction)
        val waveAmplitude = tankH * 0.045f
        val wavePath = Path().apply {
            val leftX = cx - tankW * 0.55f
            val rightX = cx + tankW * 0.55f
            moveTo(leftX, tankBotY + bowlDepth * 1.6f)
            lineTo(leftX, waterTopY)
            val steps = 16
            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                val px = leftX + (rightX - leftX) * frac
                val py = waterTopY + sin(wavePhase + frac * 2.4f * PI.toFloat()) * waveAmplitude
                lineTo(px, py)
            }
            lineTo(rightX, tankBotY + bowlDepth * 1.6f)
            close()
        }

        drawPath(
            path = wavePath,
            brush = Brush.verticalGradient(
                colors = listOf(WaterLight, WaterMid, WaterDeep),
                startY = waterTopY - waveAmplitude,
                endY = tankBotY + bowlDepth
            )
        )

        // Bright water surface crest shimmer
        val crestPath = Path().apply {
            val leftX = cx - tankW * 0.52f
            val rightX = cx + tankW * 0.52f
            val steps = 16
            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                val px = leftX + (rightX - leftX) * frac
                val py = waterTopY + sin(wavePhase + frac * 2.4f * PI.toFloat()) * waveAmplitude
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
        }
        drawPath(
            path = crestPath,
            color = Color.White.copy(alpha = 0.72f),
            style = Stroke(width = tankW * 0.045f, cap = StrokeCap.Round)
        )
    }

    // Crisp midnight outline + structural walkway gallery ring
    drawPath(
        path = tankPath,
        color = SplashBaseNavy,
        style = Stroke(width = tankW * 0.06f, join = StrokeJoin.Round)
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(SteelDark, SteelLight, SteelDark)),
        topLeft = Offset(cx - tankW * 0.58f, tankBotY - tankH * 0.04f),
        size = Size(tankW * 1.16f, tankH * 0.11f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = SplashBaseNavy,
        topLeft = Offset(cx - tankW * 0.58f, tankBotY - tankH * 0.04f),
        size = Size(tankW * 1.16f, tankH * 0.11f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
        style = Stroke(width = tankW * 0.045f)
    )

    // 4. Conical architectural roof + overhang
    val roofPath = Path().apply {
        moveTo(cx - tankW * 0.62f, roofBaseY + tankH * 0.02f)
        lineTo(cx, roofPeakY)
        lineTo(cx + tankW * 0.62f, roofBaseY + tankH * 0.02f)
        close()
    }
    drawPath(
        path = roofPath,
        brush = Brush.horizontalGradient(
            colors = listOf(SteelMid, SteelLight, SteelDark),
            startX = cx - tankW * 0.62f,
            endX = cx + tankW * 0.62f
        )
    )
    drawPath(
        path = roofPath,
        color = SplashBaseNavy,
        style = Stroke(width = tankW * 0.055f, join = StrokeJoin.Round)
    )

    // 5. Spire antenna + animated pulsing beacon tip
    val beaconCenter = Offset(cx, topY)
    drawLine(
        color = SteelLight,
        start = Offset(cx, roofPeakY),
        end = beaconCenter,
        strokeWidth = tankW * 0.06f,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = beaconColor.copy(alpha = 0.34f * beaconIntensity),
        radius = tankW * (0.14f + 0.06f * beaconIntensity),
        center = beaconCenter
    )
    drawCircle(
        color = beaconColor.copy(alpha = 0.75f + 0.25f * beaconIntensity),
        radius = tankW * 0.065f,
        center = beaconCenter
    )
}

private fun DrawScope.drawSweepingHighwayArc(w: Float, h: Float, pulseFraction: Float) {
    // Violet shadow rim under the golden road
    val violetRim = Path().apply {
        moveTo(w * 0.11f, h * 0.87f)
        quadraticTo(w * 0.58f, h * 0.74f, w * 0.90f, h * 0.56f)
        quadraticTo(w * 0.58f, h * 0.78f, w * 0.14f, h * 0.89f)
        close()
    }
    drawPath(violetRim, color = RodaPurple.copy(alpha = 0.85f))

    // Main golden sweeping highway ribbon
    val goldRoad = Path().apply {
        moveTo(w * 0.08f, h * 0.86f)
        quadraticTo(w * 0.56f, h * 0.71f, w * 0.91f, h * 0.53f)
        quadraticTo(w * 0.89f, h * 0.57f, w * 0.87f, h * 0.60f)
        quadraticTo(w * 0.55f, h * 0.76f, w * 0.15f, h * 0.88f)
        close()
    }
    drawPath(
        path = goldRoad,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFFF59E0B), RodaYellow, Color(0xFFFDE047), Color(0xFFF59E0B)),
            startX = w * 0.08f,
            endX = w * 0.91f
        )
    )

    // Center divider dark groove matching the new emblem
    val divider = Path().apply {
        moveTo(w * 0.12f, h * 0.865f)
        quadraticTo(w * 0.56f, h * 0.73f, w * 0.885f, h * 0.555f)
    }
    drawPath(
        path = divider,
        color = SplashBaseNavy.copy(alpha = 0.82f),
        style = Stroke(width = h * 0.015f, cap = StrokeCap.Round)
    )

    // Traveling light spark along the highway curve
    val t = pulseFraction.coerceIn(0f, 1f)
    val inv = 1f - t
    val p0 = Offset(w * 0.12f, h * 0.865f)
    val p1 = Offset(w * 0.56f, h * 0.73f)
    val p2 = Offset(w * 0.885f, h * 0.555f)
    val sparkCenter = Offset(
        x = inv * inv * p0.x + 2f * inv * t * p1.x + t * t * p2.x,
        y = inv * inv * p0.y + 2f * inv * t * p1.y + t * t * p2.y
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.65f),
        radius = w * 0.032f,
        center = sparkCenter
    )
}
