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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import kotlin.math.min
import kotlin.math.sin

/**
 * Cockpit da Início: gauge semicircular de lucro REAL por km, pílula de
 * ritmo e sparkline de R$/h das últimas corridas do dia.
 *
 * Escala do gauge (a mesma já usada na avaliação): -2 a +4 R$/km.
 * Sem dado honesto: visor "--", ponteiro neutro (centro da escala, 1,0)
 * e ritmo neutro — nunca número inventado.
 *
 * Geometria (correção da DEV 461, gauge achatado no aparelho real):
 * semicírculo de verdade, proporção 2:1, UM único raio
 * R = (diâmetro − traço) / 2 para arco, ticks e ponteiro — nunca raios
 * X/Y separados. Diâmetro capado e centrado na coluna (normal ~156dp,
 * compacto ~124dp, piso de 120dp). Visor com no máximo 60% do diâmetro,
 * cantos dentro da corda do arco sem tocar o traço. Ponteiro real
 * (triângulo branco com glow ciano sutil) apontando o ponto exato do
 * Lucro/km; sem números externos ao arco.
 */

// ---------------------------------------------------------------------------
// Lógica pura (coberta por HomeCockpitGaugeTest)
// ---------------------------------------------------------------------------

/** Fração 0..1 do ponteiro na escala -2..+4 R$/km, com clamp nas pontas. */
internal fun cockpitGaugeFraction(profitPerKmBrl: Double): Float =
    ((profitPerKmBrl + 2.0) / 6.0).toFloat().coerceIn(0f, 1f)

/** Fração neutra quando não há dado: centro da escala (1,0 R$/km). */
internal const val COCKPIT_GAUGE_NEUTRAL_FRACTION = 0.5f

/** Ângulo do ponteiro em graus: 180° (esquerda) → 90° (topo) → 0° (direita). */
internal fun cockpitNeedleAngleDegrees(fraction: Float): Float =
    180f - 180f * fraction.coerceIn(0f, 1f)

/** Traço do arco do gauge, em dp. */
internal const val COCKPIT_GAUGE_STROKE_DP = 12f

/** Piso do diâmetro do gauge: abaixo disso o arco vira mancha ilegível. */
internal const val COCKPIT_GAUGE_MIN_DIAMETER_DP = 120f

/**
 * Geometria do gauge a partir da largura disponível da coluna e do teto
 * do modo (156dp normal, 124dp compacto): diâmetro = menor entre os
 * dois, respeitando o piso de 120dp; raio único derivado do diâmetro;
 * visor com 58% do diâmetro (abaixo do teto de 60%).
 */
internal data class CockpitGaugeGeometry(
    val diameterDp: Float,
    val radiusDp: Float,
    val displayWidthDp: Float
)

internal fun cockpitGaugeGeometry(
    availableWidthDp: Float,
    maxDiameterDp: Float,
    strokeDp: Float = COCKPIT_GAUGE_STROKE_DP
): CockpitGaugeGeometry {
    val diameter = min(availableWidthDp, maxDiameterDp)
        .coerceAtLeast(min(COCKPIT_GAUGE_MIN_DIAMETER_DP, maxDiameterDp))
    return CockpitGaugeGeometry(
        diameterDp = diameter,
        radiusDp = (diameter - strokeDp) / 2f,
        displayWidthDp = diameter * 0.58f
    )
}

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
    val minValue = values.min()
    val maxValue = values.max()
    val range = maxValue - minValue
    return values.mapIndexed { index, value ->
        val x = index.toFloat() / (values.size - 1).toFloat()
        val y = if (range <= 0.0) 0.5f else 1f - ((value - minValue) / range).toFloat()
        x to y
    }
}

// ---------------------------------------------------------------------------
// Gauge + visor + ritmo + sparkline (coluna direita do Cockpit)
// ---------------------------------------------------------------------------

/**
 * Gauge na coluna direita do Cockpit. [pulse] é o ÚNICO
 * infiniteTransition da tela (criado em HomeScreen e compartilhado com
 * o ponto do cabeçalho): aqui ele alimenta só o glow do ponteiro, lido
 * apenas na fase de desenho. Sem turno vivo ou com redução de
 * movimento, [pulse] chega constante e nada pulsa. [maxGaugeDiameter]
 * capa o diâmetro do semicírculo (156dp normal, 124dp compacto); ele é
 * centrado na coluna.
 */
@Composable
internal fun HomeCockpitGaugeColumn(
    profitPerKmBrl: Double?,
    pulse: State<Float>,
    reducedMotion: Boolean,
    maxGaugeDiameter: Dp,
    modifier: Modifier = Modifier
) {
    val description = "Lucro por quilômetro: " +
        (profitPerKmBrl?.let { "${RodaFormatters.brl(it)} por km" }
            ?: "sem dados ainda") + "."

    Box(
        modifier = modifier.clearAndSetSemantics { contentDescription = description }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val geometry = cockpitGaugeGeometry(
                availableWidthDp = maxWidth.value,
                maxDiameterDp = maxGaugeDiameter.value
            )
            val diameter = geometry.diameterDp.dp
            val compactGauge = geometry.diameterDp < 140f
            // Área do gauge: semicírculo (diâmetro/2) + respiro abaixo da
            // base para o visor descer sem encostar nos cantos do arco.
            val gaugeAreaHeight = diameter / 2 + if (compactGauge) 18.dp else 14.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gaugeAreaHeight)
            ) {
                CockpitGaugeCanvas(
                    profitPerKmBrl = profitPerKmBrl,
                    pulse = pulse,
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .width(diameter)
                        .aspectRatio(2f)
                )
                // Visor central sobre a base do arco: valor FINAL (nunca o
                // intermediário da animação), unidade no rótulo "Lucro/km",
                // largura de 58% do diâmetro e borda fina ciano/verde.
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(geometry.displayWidthDp.dp)
                        // Opaco: sem fantasma do ponteiro atras do valor.
                        .background(MidnightBg, RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            (if (profitPerKmBrl != null && profitPerKmBrl >= 0.0) {
                                GaugeNeonGreen
                            } else {
                                GaugeCyan
                            }).copy(alpha = 0.65f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(
                            horizontal = 8.dp,
                            vertical = if (compactGauge) 4.dp else 5.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AutoShrinkText(
                        text = profitPerKmBrl?.let { RodaFormatters.brl(it) } ?: "--",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (compactGauge) 13.5.sp else 15.sp,
                            lineHeight = if (compactGauge) 16.sp else 17.sp,
                            letterSpacing = 0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                        minFontSizeSp = 11f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AutoShrinkText(
                        text = "Lucro/km",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (compactGauge) 9.5.sp else 10.5.sp,
                            lineHeight = if (compactGauge) 11.5.sp else 12.sp,
                            letterSpacing = 0.sp
                        ),
                        color = GaugeCyan,
                        textAlign = TextAlign.Center,
                        minFontSizeSp = 8f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Pílulas gêmeas Ritmo | R$/h em linha de largura total do Cockpit,
 * logo abaixo da linha principal: mesma largura (weight 1/1), mesma
 * altura (32dp) e mesma fonte com o mesmo piso de auto-shrink. Na
 * coluna estreita do gauge, sparkline de 26dp + "R$ X/h" + "Ritmo
 * médio" só cabiam encolhidos até ilegíveis; em largura total os
 * rótulos ficam completos e legíveis também em 360dp/fonte 1,3.
 */
@Composable
internal fun HomeCockpitPillsRow(
    profitPerKmBrl: Double?,
    targetPerKmBrl: Double,
    perHourBrl: Double?,
    sparklineValues: List<Double>,
    pulse: State<Float>,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    dense: Boolean = false
) {
    val ritmo = cockpitRitmo(profitPerKmBrl, targetPerKmBrl)
    val description = buildString {
        append("Ritmo: ")
        append(if (ritmo == CockpitRitmo.SEM_DADO) "sem dados" else ritmo.label.lowercase())
        append(". Média por hora: ")
        append(perHourBrl?.let { "${RodaFormatters.brl(it)} por hora" } ?: "sem dados ainda")
        append(".")
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RitmoPill(ritmo = ritmo, pulse = pulse, dense = dense, modifier = Modifier.weight(1f))
        SparklinePill(
            values = sparklineValues,
            perHourBrl = perHourBrl,
            reducedMotion = reducedMotion,
            dense = dense,
            modifier = Modifier.weight(1f)
        )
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
        // UM único raio: R = min((largura − traço)/2, altura − traço).
        // Com aspectRatio(2f) os dois termos coincidem e o arco é um
        // semicírculo de verdade, sem achatamento.
        val strokeWidth = COCKPIT_GAUGE_STROKE_DP.dp.toPx()
        val radius = min(
            (size.width - strokeWidth) / 2f,
            size.height - strokeWidth
        ).coerceAtLeast(1f)
        val center = Offset(size.width / 2f, size.height - strokeWidth / 2f)
        val arcTopLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)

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
        // sem números externos.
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
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            alpha = if (hasData) 1f else 0.45f
        )

        // Ticks da escala sobre o arco, no mesmo raio único.
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { tickFraction ->
            val tickAngle = PI * (1.0 - tickFraction.toDouble())
            val inner = Offset(
                x = center.x + (radius * 0.88f * cos(tickAngle)).toFloat(),
                y = center.y - (radius * 0.88f * sin(tickAngle)).toFloat()
            )
            val outer = Offset(
                x = center.x + (radius * 1.02f * cos(tickAngle)).toFloat(),
                y = center.y - (radius * 1.02f * sin(tickAngle)).toFloat()
            )
            drawLine(
                color = TextPrimary.copy(alpha = 0.8f),
                start = inner,
                end = outer,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Ponteiro REAL: triângulo branco de ponta arredondada (círculo na
        // ponta) com comprimento de 0,74R, glow ciano sutil (alpha
        // 0,12–0,20 conforme o pulso do turno vivo) e cubo central.
        // Aponta o ponto exato do Lucro/km na escala.
        val fraction = needleFraction.value
        val angleRad = PI * (1.0 - fraction.toDouble())
        val direction = Offset(cos(angleRad).toFloat(), -sin(angleRad).toFloat())
        val perpendicular = Offset(-direction.y, direction.x)
        val tip = center + direction * (radius * 0.74f)
        val baseCenter = center - direction * 6.dp.toPx()
        val baseHalfWidth = 3.dp.toPx()
        val glowAlpha = if (hasData) 0.12f + 0.08f * pulse.value else 0.08f
        drawLine(
            color = GaugeCyan.copy(alpha = glowAlpha),
            start = baseCenter,
            end = tip,
            strokeWidth = 9.dp.toPx(),
            cap = StrokeCap.Round
        )
        val needlePath = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(
                baseCenter.x + perpendicular.x * baseHalfWidth,
                baseCenter.y + perpendicular.y * baseHalfWidth
            )
            lineTo(
                baseCenter.x - perpendicular.x * baseHalfWidth,
                baseCenter.y - perpendicular.y * baseHalfWidth
            )
            close()
        }
        drawPath(
            path = needlePath,
            color = if (hasData) TextPrimary else TextMuted
        )
        // Ponta arredondada e visível mesmo quando o visor cobre a base
        // do ponteiro nas pontas da escala.
        drawCircle(
            color = if (hasData) GaugeCyan else TextMuted,
            radius = 3.dp.toPx(),
            center = tip
        )
        drawCircle(color = MidnightBg, radius = 5.5.dp.toPx(), center = center)
        drawCircle(
            color = if (hasData) GaugeCyan else TextMuted,
            radius = 5.5.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

@Composable
private fun RitmoPill(
    ritmo: CockpitRitmo,
    pulse: State<Float>,
    modifier: Modifier = Modifier,
    dense: Boolean = false
) {
    val accent = when (ritmo) {
        CockpitRitmo.ALTO, CockpitRitmo.BOM -> ProfitGreen
        CockpitRitmo.MEDIO -> AlertAmber
        CockpitRitmo.BAIXO -> AlertRed
        CockpitRitmo.SEM_DADO -> TextMuted
    }
    Row(
        modifier = modifier
            .height(if (dense) 26.dp else 32.dp)
            .background(MidnightBg.copy(alpha = 0.55f), RoundedCornerShape(50))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .graphicsLayer {
                    // Pulso suave 0,65 → 1,0 só com turno vivo (pulse
                    // constante fora disso); lido na fase de desenho,
                    // sem recompor a pílula.
                    alpha = if (ritmo == CockpitRitmo.SEM_DADO) {
                        0.6f
                    } else {
                        0.65f + 0.35f * ((pulse.value - 0.45f) / 0.55f)
                            .coerceIn(0f, 1f)
                    }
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
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.sp
            ),
            color = TextSecondary,
            textAlign = TextAlign.Center,
            minFontSizeSp = 9.5f,
            // Sem weight: conjunto ponto+texto centrado como um todo.
            fillWidth = false
        )
    }
}

@Composable
private fun SparklinePill(
    values: List<Double>,
    perHourBrl: Double?,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    dense: Boolean = false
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
            .height(if (dense) 26.dp else 32.dp)
            .background(MidnightBg.copy(alpha = 0.55f), RoundedCornerShape(50))
            .border(1.dp, BorderNavy, RoundedCornerShape(50))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (points.isNotEmpty()) {
            // Sparkline legível de 26x14dp, com respiro interno para a
            // linha e o ponto final nunca serem cortados.
            Canvas(modifier = Modifier.width(26.dp).height(14.dp)) {
                val pad = 2.5.dp.toPx()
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
        // 360dp/fonte ampliada. Mesma fonte/piso da pílula de Ritmo.
        AutoShrinkText(
            text = perHourBrl?.let { "${RodaFormatters.brl(it)}/h" } ?: "--",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.sp,
                fontFeatureSettings = "tnum"
            ),
            color = TextSecondary,
            textAlign = TextAlign.Center,
            minFontSizeSp = 9.5f,
            // Sem weight: conjunto sparkline+texto centrado como um todo.
            fillWidth = false
        )
    }
}
