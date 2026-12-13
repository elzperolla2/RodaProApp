package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun ScoreRingGauge(
    score: Int,
    accent: Color,
    size: Dp = 74.dp,
    badgeLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val clamped = score.coerceIn(0, 100)
    val animatedFraction by animateFloatAsState(
        targetValue = clamped / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "hud_score_ring"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = (size.toPx() * 0.11f).coerceAtLeast(6f)
                drawArc(
                    color = BorderNavy,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to accent,
                        0.65f to RodaYellow,
                        1.0f to accent
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedFraction.coerceAtLeast(0.04f),
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$clamped",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = (size.value * 0.30f).sp
                    ),
                    color = TextPrimary
                )
                Text(
                    text = "/100",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TextMuted
                )
            }
        }
        if (!badgeLabel.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = RodaYellow,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp
                    ),
                    color = MidnightBg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun ReturnPotentialBars(
    potentialLabel: String,
    modifier: Modifier = Modifier
) {
    val activeBars = when (potentialLabel.lowercase()) {
        "alto" -> 3
        "médio", "medio" -> 2
        else -> 1
    }
    val tint = when (activeBars) {
        3 -> ProfitGreen
        2 -> AlertAmber
        else -> AlertRed
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (i in 1..3) {
            val h = (6 + i * 4).dp
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i <= activeBars) tint else BorderNavy)
            )
        }
    }
}

@Composable
fun CompactOrbBeacon(
    gradeLabel: String,
    icon: ImageVector,
    accent: Color,
    pulseAlpha: Float,
    size: Dp = 66.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            drawCircle(
                color = accent.copy(alpha = 0.14f)
            )
            drawArc(
                color = accent.copy(alpha = pulseAlpha),
                startAngle = 120f,
                sweepAngle = 290f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = CircleShape,
                color = accent,
                modifier = Modifier
                    .size(22.dp)
                    .alpha(pulseAlpha.coerceAtLeast(0.7f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MidnightBg,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = gradeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (gradeLabel.length > 6) 9.sp else 11.sp
                ),
                color = accent,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun QuickActionIconBadge(
    icon: ImageVector,
    tint: Color,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun HudVectorGlyph(
    drawableRes: Int,
    tint: Color,
    size: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    Icon(
        painter = painterResource(id = drawableRes),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size)
    )
}

object RodaHudDrawables {
    val car = R.drawable.ic_hud_car
    val pin = R.drawable.ic_hud_pin
    val clock = R.drawable.ic_hud_clock
    val fuel = R.drawable.ic_hud_fuel
    val crown = R.drawable.ic_hud_crown
    val star = R.drawable.ic_hud_star
}
