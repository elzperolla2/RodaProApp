package com.example.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RideEntity
import com.example.ui.components.AutoShrinkText
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.GaugeCyan
import com.example.ui.theme.GaugeNeonGreen
import com.example.ui.theme.GaugeOrange
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cockpit da Início: gauge semicircular de lucro REAL por km, pílula de
 * ritmo e sparkline de R$/h das últimas corridas do dia.
 *
 * Escala do gauge (a mesma já usada na avaliação): -2 a +4 R$/km.
 * Sem dado honesto: visor "--", ponteiro neutro (centro da escala, 1,0)
 * e ritmo neutro — nunca número inventado.
 */

// ---------------------------------------------------------------------------
// Lógica pura (coberta por HomeCockpitGaugeTest)
// ---------------------------------------------------------------------------

/** Fração 0..1 do ponteiro na escala -2..+4 R$/km, com clamp nas pontas. */
internal fun cockpitGaugeFraction(profitPerKmBrl: Double): Float =
    ((profitPerKmBrl + 2.0) / 6.0).toFloat().coerceIn(0f, 1f)

/** Fração neutra quando não há dado: centro da escala (1,0 R$/km). */
internal const val COCKPIT_GAUGE_NEUTRAL_FRACTION = 0.5f

enum class CockpitRitmo(val label: String) {
    ALTO("Alto"),
    BOM("Bom"),
    MEDIO("Médio"),
    BAIXO("Baixo"),
    SEM_DADO("—")
}

/**
 * Ritmo do lucro real/km contra a meta R$/km já configurada
 * (RideEvaluationConfig.targetPerKmBrl): Alto ≥1,35×, Bom ≥0,9×,
 * Médio ≥0,6×, abaixo disso "Baixo" honesto. Sem dado/meta: neutro.
 */
internal fun cockpitRitmo(profitPerKmBrl: Double?, targetPerKmBrl: Double): CockpitRitmo {
    if (profitPerKmBrl == null || targetPerKmBrl <= 0.0) return CockpitRitmo.SEM_DADO
    val ratio = profitPerKmBrl / targetPerKmBrl
    return when {
        ratio >= 1.35 -> CockpitRitmo.ALTO
        ratio >= 0.9 -> CockpitRitmo.BOM
        ratio >= 0.6 -> CockpitRitmo.MEDIO
        else -> CockpitRitmo.BAIXO
    }
}

/**
 * Pontos reais de R$/h das últimas até 5 corridas do dia (repasse líquido
 * da corrida dividido pelas horas dela, mesma base da Média R$/h).
 * Corrida sem duração não vira ponto; ordem cronológica preservada.
 */
internal fun cockpitSparklinePerHour(dayRides: List<RideEntity>): List<Double> =
    dayRides
        .sortedBy { it.timestampMillis }
        .filter { it.durationMinutes > 0 }
        .takeLast(5)
        .map { ride -> ride.netPlatformAmount / (ride.durationMinutes / 60.0) }

/**
 * Normaliza os pontos para coordenadas 0..1 (x cronológico, y invertido:
 * 0 = topo). Menos de 2 pontos: lista vazia (sem linha inventada).
 * Série constante: linha no meio (y = 0,5).
 */
internal fun cockpitSparklineNormalized(values: List<Double>): List<Pair<Float, Float>> {
    if (values.size < 2) return emptyList()
    val min = values.min()
    val max = values.max()
    val range = max - min
    return values.mapIndexed { index, value ->
        val x = index.toFloat() / (values.size - 1).toFloat()
        val y = if (range <= 0.0) 0.5f else 1f - ((value - min) / range).toFloat()
        x to y
    }
}

// ---------------------------------------------------------------------------
// Gauge + visor + ritmo + sparkline (coluna direita do Cockpit)
// ---------------------------------------------------------------------------

/**
 * Coluna direita do Cockpit. [pulse] é o ÚNICO infiniteTransition da tela
 * (criado em HomeScreen e compartilhado com o ponto do cabeçalho): aqui ele
 * alimenta só o glow do ponteiro e o ponto da pílula de ritmo, lido apenas
 * na fase de desenho. Sem turno vivo ou com redução de movimento, [pulse]
 * chega constante e nada pulsa.
 */
@Composable
internal fun HomeCockpitGaugeColumn(
    profitPerKmBrl: Double?,
    targetPerKmBrl: Double,
    perHourBrl: Double?,
    sparklineValues: List<Double>,
    pulse: State<Float>,
    reducedMotion: Boolean,
    gaugeHeight: Dp,
    modifier: Modifier = Modifier
) {
    val ritmo = cockpitRitmo(profitPerKmBrl, targetPerKmBrl)
    val description = buildString {
        append("Lucro por quilômetro: ")
        append(
            profitPerKmBrl?.let { "${RodaFormatters.brl(it)} por km" }
                ?: "sem dados ainda"
        )
        append(". Ritmo: ")
        append(if (ritmo == CockpitRitmo.SEM_DADO) "sem dados" else ritmo.label.lowercase())
        append(". Média por hora: ")
        append(perHourBrl?.let { "${RodaFormatters.brl(it)} por hora" } ?: "sem dados ainda")
        append(".")
    }

    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(gaugeHeight + 6.dp)) {
            CockpitGaugeCanvas(
                profitPerKmBrl = profitPerKmBrl,
                pulse = pulse,
                reducedMotion = reducedMotion,
                modifier = Modifier.fillMaxWidth().height(gaugeHeight)
            )
            // Visor central sobre a base do arco (mockup): valor final,
            // nunca o valor intermediário da animação do ponteiro.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    // Visor estreito e levemente abaixo da base do arco:
                    // arco, ticks e ponteiro ficam visíveis ao redor.
                    .widthIn(max = 112.dp)
                    .background(MidnightBg.copy(alpha = 0.82f), RoundedCornerShape(10.dp))
                    .border(
                        1.dp,
                        (if (profitPerKmBrl != null && profitPerKmBrl >= 0.0) {
                            GaugeNeonGreen
                        } else {
                            GaugeCyan
                        }).copy(alpha = 0.65f),
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AutoShrinkText(
                    text = profitPerKmBrl?.let { "${RodaFormatters.brl(it)}/km" } ?: "--",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        lineHeight = 16.sp
                    ),
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Lucro/km",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp
                    ),
                    color = GaugeCyan,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RitmoPill(ritmo = ritmo, pulse = pulse, modifier = Modifier.weight(1.15f))
            SparklinePill(
                values = sparklineValues,
                perHourBrl = perHourBrl,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CockpitGaugeCanvas(
    profitPerKmBrl: Double?,
    pulse: State<Float>,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val targetFraction = profitPerKmBrl?.let { cockpitGaugeFraction(it) }
        ?: COCKPIT_GAUGE_NEUTRAL_FRACTION
    // Ponteiro: tween 500ms FastOutSlowIn, sem spring/overshoot (valor de
    // dinheiro não pode passar do ponto). Redução de movimento: snap.
    // O State é lido só dentro do Canvas (fase de desenho).
    val needleFraction = animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = 500, easing = FastOutSlowInEasing)
        },
        label = "cockpit_gauge_needle"
    )
    val hasData = profitPerKmBrl != null

    Canvas(modifier = modifier) {
        val strokeWidth = 11.dp.toPx()
        val radiusX = (size.width / 2f - strokeWidth).coerceAtLeast(1f)
        val radiusY = (size.height - strokeWidth).coerceAtLeast(1f)
        val center = Offset(size.width / 2f, size.height - strokeWidth / 2f)
        val arcTopLeft = Offset(center.x - radiusX, center.y - radiusY)
        val arcSize = Size(radiusX * 2f, radiusY * 2f)

        // Trilho apagado atrás do gradiente.
        drawArc(
            color = BorderNavy.copy(alpha = 0.55f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        // Arco em gradiente vermelho/laranja → amarelo → ciano → verde neon,
        // sem números externos (mockup).
        drawArc(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    AlertRed,
                    GaugeOrange,
                    RodaYellow,
                    GaugeCyan,
                    GaugeNeonGreen
                ),
                startX = arcTopLeft.x,
                endX = arcTopLeft.x + arcSize.width
            ),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round
            ),
            alpha = if (hasData) 1f else 0.45f
        )

        // Ticks da escala sobre o arco (visíveis fora do visor).
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { tickFraction ->
            val tickAngle = PI * (1.0 - tickFraction.toDouble())
            val inner = Offset(
                x = center.x + (radiusX * 0.94f * cos(tickAngle)).toFloat(),
                y = center.y - (radiusY * 0.94f * sin(tickAngle)).toFloat()
            )
            val outer = Offset(
                x = center.x + (radiusX * 1.04f * cos(tickAngle)).toFloat(),
                y = center.y - (radiusY * 1.04f * sin(tickAngle)).toFloat()
            )
            drawLine(
                color = TextPrimary.copy(alpha = 0.75f),
                start = inner,
                end = outer,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Ponteiro com glow suave (pulso compartilhado da tela).
        val fraction = needleFraction.value
        val angleRad = PI * (1.0 - fraction.toDouble())
        val tip = Offset(
            x = center.x + (radiusX * 0.86f * cos(angleRad)).toFloat(),
            y = center.y - (radiusY * 0.86f * sin(angleRad)).toFloat()
        )
        val glowAlpha = if (hasData) 0.20f + 0.25f * pulse.value else 0.10f
        drawLine(
            color = GaugeCyan.copy(alpha = glowAlpha),
            start = center,
            end = tip,
            strokeWidth = 7.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = if (hasData) GaugeCyan else TextMuted,
            start = center,
            end = tip,
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(color = MidnightBg, radius = 5.dp.toPx(), center = center)
        drawCircle(
            color = if (hasData) GaugeCyan else TextMuted,
            radius = 5.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

@Composable
private fun RitmoPill(
    ritmo: CockpitRitmo,
    pulse: State<Float>,
    modifier: Modifier = Modifier
) {
    val accent = when (ritmo) {
        CockpitRitmo.ALTO, CockpitRitmo.BOM -> ProfitGreen
        CockpitRitmo.MEDIO -> AlertAmber
        CockpitRitmo.BAIXO -> AlertRed
        CockpitRitmo.SEM_DADO -> TextMuted
    }
    Row(
        modifier = modifier
            .height(28.dp)
            .background(MidnightBg.copy(alpha = 0.55f), RoundedCornerShape(50))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .graphicsLayer {
                    // Pulso só com turno vivo (pulse constante fora disso);
                    // lido na fase de desenho, sem recompor a pílula.
                    alpha = if (ritmo == CockpitRitmo.SEM_DADO) 0.6f else pulse.value
                }
                .background(accent, CircleShape)
        )
        Spacer(modifier = Modifier.width(5.dp))
        // Rótulo completo ("Ritmo baixo"), auto-shrink p/ 360dp/fonte.
        AutoShrinkText(
            text = if (ritmo == CockpitRitmo.SEM_DADO) {
                "Ritmo —"
            } else {
                "Ritmo ${ritmo.label.lowercase()}"
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                lineHeight = 12.sp
            ),
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SparklinePill(
    values: List<Double>,
    perHourBrl: Double?,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val points = remember(values) { cockpitSparklineNormalized(values) }
    // Reveal da linha em 600ms via PathMeasure só na primeira vez:
    // dado novo NÃO reinicia a animação (parte do valor atual, que já
    // é 1f depois do primeiro reveal). Redução de movimento: completa.
    val reveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            reveal.snapTo(1f)
        } else if (reveal.value < 1f) {
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
            )
        }
    }

    Row(
        modifier = modifier
            .height(28.dp)
            .background(MidnightBg.copy(alpha = 0.55f), RoundedCornerShape(50))
            .border(1.dp, BorderNavy, RoundedCornerShape(50))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (points.isNotEmpty()) {
            Canvas(modifier = Modifier.width(12.dp).height(14.dp)) {
                val pad = 2.dp.toPx()
                val path = Path().apply {
                    points.forEachIndexed { index, (x, y) ->
                        val px = pad + x * (size.width - pad * 2f)
                        val py = pad + y * (size.height - pad * 2f)
                        if (index == 0) moveTo(px, py) else lineTo(px, py)
                    }
                }
                val measure = PathMeasure()
                measure.setPath(path, false)
                val segment = Path()
                measure.getSegment(
                    0f,
                    measure.length * reveal.value.coerceIn(0f, 1f),
                    segment,
                    true
                )
                drawPath(
                    path = segment,
                    color = GaugeNeonGreen,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
                if (reveal.value >= 1f) {
                    val (lastX, lastY) = points.last()
                    drawCircle(
                        color = GaugeNeonGreen,
                        radius = 2.dp.toPx(),
                        center = Offset(
                            pad + lastX * (size.width - pad * 2f),
                            pad + lastY * (size.height - pad * 2f)
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.width(5.dp))
        }
        // Com unidade ("R$ X/h"), auto-shrink p/ não truncar em
        // 360dp/fonte ampliada.
        AutoShrinkText(
            text = perHourBrl?.let { "${RodaFormatters.brl(it)}/h" } ?: "--",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                lineHeight = 12.sp
            ),
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
    }
}
