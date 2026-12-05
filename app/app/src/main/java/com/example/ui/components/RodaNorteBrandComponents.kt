package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.TextMuted
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextPrimary
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.ui.theme.ProfitGreen

@Composable
fun RodaNorteTowersEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    val cd = stringResource(R.string.cd_brand_logo)
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = cd },
        contentAlignment = Alignment.Center
    ) {
        // Subtle ambient aura behind the medallion
        Box(
            modifier = Modifier
                .size(size)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            RodaPurple.copy(alpha = 0.28f),
                            RodaYellow.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Box(
            modifier = Modifier
                .size(size * 0.92f)
                .clip(CircleShape)
                .background(Color(0xFF070922))
                .border(
                    width = if (size >= 60.dp) 2.dp else 1.3.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(RodaYellow, RodaPurple, ProfitGreen.copy(alpha = 0.75f))
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.rodanorte_logo_emblem_1794874169796),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer(
                        scaleX = 1.34f,
                        scaleY = 1.34f
                    )
            )
        }
    }
}

@Composable
fun RodaNorteWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 32.sp
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = TextPrimary, fontWeight = FontWeight.ExtraBold)) {
                append("Roda")
            }
            withStyle(SpanStyle(color = RodaYellow, fontWeight = FontWeight.ExtraBold)) {
                append("Norte")
            }
        },
        fontFamily = PlusJakartaSansFontFamily,
        fontSize = fontSize,
        letterSpacing = (-0.5).sp,
        modifier = modifier
    )
}

@Composable
fun HighwayCurveBackdrop(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxWidth().height(92.dp)) {
        drawHighwayCurve()
    }
}

private fun DrawScope.drawHighwayCurve() {
    val w = size.width
    val h = size.height

    val roadSurface = Path().apply {
        moveTo(0f, h)
        lineTo(w, h)
        lineTo(w, h * 0.18f)
        quadraticTo(w * 0.58f, h * 0.45f, w * 0.08f, h)
        close()
    }
    drawPath(
        path = roadSurface,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF151942), Color(0xFF07081A))
        )
    )

    // Outer yellow shoulder curve
    val yellowLine = Path().apply {
        moveTo(w * 0.64f, h)
        quadraticTo(w * 0.68f, h * 0.52f, w * 1.02f, h * 0.25f)
    }
    drawPath(
        path = yellowLine,
        color = RodaYellow,
        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
    )

    // Inner lavender/purple lane line
    val purpleLine = Path().apply {
        moveTo(w * 0.05f, h * 0.98f)
        quadraticTo(w * 0.52f, h * 0.44f, w * 1.0f, h * 0.16f)
    }
    drawPath(
        path = purpleLine,
        color = RodaPurple.copy(alpha = 0.72f),
        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
    )

    // Dashed center line
    val dashSteps = 6
    for (i in 0 until dashSteps) {
        val t1 = i / dashSteps.toFloat()
        val t2 = (i + 0.48f) / dashSteps.toFloat()
        fun quadPoint(t: Float): Offset {
            val inv = 1f - t
            val p0 = Offset(w * 0.36f, h * 0.96f)
            val p1 = Offset(w * 0.58f, h * 0.54f)
            val p2 = Offset(w * 0.98f, h * 0.22f)
            return Offset(
                x = inv * inv * p0.x + 2 * inv * t * p1.x + t * t * p2.x,
                y = inv * inv * p0.y + 2 * inv * t * p1.y + t * t * p2.y
            )
        }
        drawLine(
            color = Color(0xFFB4B6D9).copy(alpha = 0.8f),
            start = quadPoint(t1),
            end = quadPoint(t2),
            strokeWidth = (5.dp.toPx() * (1f - t1 * 0.55f)),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun RodaNorteCard(
    modifier: Modifier = Modifier,
    containerColor: Color = CardNavy,
    borderColor: Color = BorderNavy,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    dotColor: Color,
    containerColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(dotColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RodaScreenHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconTint: Color = RodaYellow,
    onNavigateBack: (() -> Unit)? = null,
    backButtonTag: String = "screen_back_button",
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (onNavigateBack != null) {
                Surface(
                    shape = CircleShape,
                    color = CardNavy,
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.size(48.dp).testTag(backButtonTag)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                }
            } else {
                QuickActionIconBadge(icon = icon, tint = iconTint, size = 38.dp)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailingContent
            )
        }
    }
}

object RodaFormatters {
    private val brLocale = Locale("pt", "BR")
    private val currencyFormat = NumberFormat.getCurrencyInstance(brLocale)
    private val numberFormat = NumberFormat.getNumberInstance(brLocale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    private val twoDecimalsFormat = NumberFormat.getNumberInstance(brLocale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy • HH:mm", brLocale)
    private val timeOnlyFormat = SimpleDateFormat("HH:mm", brLocale)
    private val dateOnlyFormat = SimpleDateFormat("dd/MM/yyyy", brLocale)

    fun brl(value: Double): String = currencyFormat.format(value)
    fun km(value: Double): String = "${numberFormat.format(value)} km"
    fun kmPerLiter(value: Double): String = "${numberFormat.format(value)} km/L"
    fun kmPerKwh(value: Double): String = "${numberFormat.format(value)} km/kWh"
    fun liters(value: Double): String = "${twoDecimalsFormat.format(value)} L"
    fun kwh(value: Double): String = "${twoDecimalsFormat.format(value)} kWh"
    fun energyAmount(value: Double, isElectric: Boolean): String = if (isElectric) kwh(value) else liters(value)
    fun energyEfficiency(value: Double, isElectric: Boolean): String = if (isElectric) kmPerKwh(value) else kmPerLiter(value)
    fun percent(value: Double): String = "${numberFormat.format(value)}%"
    fun dateTime(epochMillis: Long): String = dateTimeFormat.format(Date(epochMillis))
    fun timeOnly(epochMillis: Long): String = timeOnlyFormat.format(Date(epochMillis))
    fun dateOnly(epochMillis: Long): String = dateOnlyFormat.format(Date(epochMillis))

    fun durationMinutes(totalMinutes: Int, estimated: Boolean = false): String {
        if (totalMinutes <= 0) return "—"
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        val core = if (h > 0) "${h}h ${m.toString().padStart(2, '0')}min" else "${m}min"
        return if (estimated) "~$core" else core
    }
}
