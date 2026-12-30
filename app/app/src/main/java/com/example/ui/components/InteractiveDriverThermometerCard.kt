package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.financial.PeriodMetricsSummary
import com.example.domain.financial.VehicleIndicators
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.theme.CardNavy
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan

private val HudCrimson = Color(0xFFF05A5B)
private val HudAmber = RodaYellow
private val HudSky = KpiCyan
private val HudNeonGreen = ProfitGreen
private val HudRail = Color(0xFF1D2936)
private val HudSurfaceTop = Color(0xFF141E29)
private val HudSurfaceBottom = Color(0xFF0B1117)

private enum class ThermometerGaugeMode(
    val shortTitle: String,
    val fullTitle: String,
    val icon: ImageVector,
    val accent: Color
) {
    DAY_THERMOMETER(
        shortTitle = "Termômetro",
        fullTitle = "TERMÔMETRO REAL DO DIA",
        icon = Icons.Filled.LocalFireDepartment,
        accent = HudAmber
    ),
    HOURLY_PACE(
        shortTitle = "R$/Hora",
        fullTitle = "VELOCÍMETRO DE RITMO (R$/H)",
        icon = Icons.Filled.Timer,
        accent = HudSky
    ),
    COST_MARGIN(
        shortTitle = "Custos",
        fullTitle = "BALANÇO LUCRO × CUSTOS",
        icon = Icons.Filled.AccountBalanceWallet,
        accent = HudNeonGreen
    ),
    KM_EFFICIENCY(
        shortTitle = "Eficiência",
        fullTitle = "EFICIÊNCIA DE KM RODADO",
        icon = Icons.Filled.Route,
        accent = HudSky
    )
}

/**
 * Calcula o valor efetivo do Termômetro de R$/km do dia considerando a zona NEGATIVA:
 * - Se o motorista abriu o dia e ainda não fez corridas (ou o lucro real está negativo frente aos
 *   custos fixos + gastos extras + custo/km), o ponteiro entra automaticamente na ZONA NEGATIVA (-2,0 a 0).
 */
internal fun computeEffectiveDayPerKmWithNegativeZone(
    metrics: PeriodMetricsSummary?,
    vehicleIndicators: VehicleIndicators,
    hasOpenJourney: Boolean,
    isRealMode: Boolean
): Pair<Double, Double> {
    val costPerKm = vehicleIndicators.costPerKmBrl ?: 0.65
    val fixedAccum = metrics?.fixedCostsAccumulatedBrl ?: 0.0
    val extraExpenses = (
        (metrics?.extraExpensesBrl ?: 0.0) - (metrics?.overlappingExpensesSavedBrl ?: 0.0)
        ).coerceAtLeast(0.0)
    val totalCosts = (metrics?.estimatedCostsBrl ?: 0.0).coerceAtLeast(fixedAccum + extraExpenses)
    val netEarned = metrics?.netRideEarningsBrl ?: 0.0
    val realBalance = if (metrics != null) {
        metrics.realNetProfitBrl
    } else if (hasOpenJourney) {
        -(fixedAccum + extraExpenses).coerceAtLeast(costPerKm * 10.0)
    } else {
        0.0
    }

    val totalKm = metrics?.totalDistanceKm ?: 0.0
    val ridesCount = metrics?.ridesCount ?: 0

    val perKmValue = when {
        ridesCount > 0 && totalKm > 0.0 -> {
            if (isRealMode) realBalance / totalKm else netEarned / totalKm
        }
        hasOpenJourney && totalKm > 0.0 -> {
            -((totalCosts.coerceAtLeast(totalKm * costPerKm)) / totalKm)
        }
        hasOpenJourney -> {
            val baseDeficit = fixedAccum + extraExpenses
            val deficitRef = if (baseDeficit > 0.0) -(baseDeficit / 40.0).coerceIn(0.40, 2.0) else -costPerKm
            deficitRef.coerceIn(-2.0, -0.25)
        }
        totalCosts > 0.0 && ridesCount == 0 -> {
            -(totalCosts / 40.0).coerceIn(0.25, 2.0)
        }
        else -> 0.0
    }
    return perKmValue to realBalance
}

@Composable
fun InteractiveDriverThermometerCard(
    metrics: PeriodMetricsSummary?,
    vehicleIndicators: VehicleIndicators,
    targetPerKm: Double,
    dailyGoalBrl: Double,
    hasOpenJourney: Boolean,
    isRealMode: Boolean,
    onOpenJourneyClick: (() -> Unit)? = null
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { ThermometerGaugeMode.entries.size })
    val scope = rememberCoroutineScope()
    val currentMode = ThermometerGaugeMode.entries[pagerState.currentPage]
    var showBalanceInsteadOfPerKm by remember { mutableStateOf(false) }

    val (effectivePerKm, realDayBalance) = remember(metrics, vehicleIndicators, hasOpenJourney, isRealMode) {
        computeEffectiveDayPerKmWithNegativeZone(metrics, vehicleIndicators, hasOpenJourney, isRealMode)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "thermometer_pulse")
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.50f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hub_pulse"
    )
    val arcOrbitSweep by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc_orbit_sweep"
    )

    val pageSweep = remember(pagerState.currentPage) { Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(pagerState.currentPage) {
        pageSweep.snapTo(0f)
        pageSweep.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
        )
    }

    val cardShape = RoundedCornerShape(20.dp)
    Surface(
        shape = cardShape,
        color = CardNavy,
        border = BorderStroke(
            1.1.dp,
            Brush.horizontalGradient(
                listOf(
                    currentMode.accent.copy(alpha = 0.55f),
                    BorderNavy.copy(alpha = 0.65f),
                    HudSky.copy(alpha = 0.42f)
                )
            )
        ),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("metrics_speedometer_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(HudSurfaceTop, HudSurfaceBottom)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Cabeçalho com setas de navegação rápida (48dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                        scope.launch { pagerState.animateScrollToPage(prev) }
                    },
                    enabled = pagerState.currentPage > 0,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("thermometer_prev_mode")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Modo anterior do velocímetro",
                        tint = if (pagerState.currentPage > 0) TextPrimary else TextMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = currentMode.accent.copy(alpha = 0.16f),
                            border = BorderStroke(0.75.dp, currentMode.accent.copy(alpha = 0.45f)),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    currentMode.icon,
                                    contentDescription = null,
                                    tint = currentMode.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Text(
                            text = currentMode.fullTitle,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Arraste ou toque para alternar medidores",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        val next = (pagerState.currentPage + 1).coerceAtMost(ThermometerGaugeMode.entries.lastIndex)
                        scope.launch { pagerState.animateScrollToPage(next) }
                    },
                    enabled = pagerState.currentPage < ThermometerGaugeMode.entries.lastIndex,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("thermometer_next_mode")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Próximo modo do velocímetro",
                        tint = if (pagerState.currentPage < ThermometerGaugeMode.entries.lastIndex) TextPrimary else TextMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Seletor rápido dos 4 medidores no padrão Obsidian-Slate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ThermometerGaugeMode.entries.forEachIndexed { idx, mode ->
                    val active = pagerState.currentPage == idx
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) mode.accent.copy(alpha = 0.18f) else MidnightBg.copy(alpha = 0.90f),
                        border = BorderStroke(
                            width = if (active) 1.2.dp else 0.85.dp,
                            color = if (active) mode.accent.copy(alpha = 0.85f) else HudRail
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                            .testTag("thermometer_mode_${mode.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(vertical = 6.dp, horizontal = 6.dp)
                        ) {
                            // Auto-shrink com padding interno de 6dp:
                            // "Termometro" inteiro, nunca reticencias.
                            AutoShrinkText(
                                text = mode.shortTitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = if (active) mode.accent else TextSecondary,
                                textAlign = TextAlign.Center,
                                minFontSizeSp = 8.5f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("thermometer_horizontal_pager")
            ) { page ->
                val reveal = if (pagerState.currentPage == page) pageSweep.value else 1f
                when (ThermometerGaugeMode.entries[page]) {
                    ThermometerGaugeMode.DAY_THERMOMETER -> {
                        DayThermometerPage(
                            effectivePerKm = effectivePerKm,
                            realDayBalance = realDayBalance,
                            targetPerKm = targetPerKm,
                            dailyGoalBrl = dailyGoalBrl,
                            hasOpenJourney = hasOpenJourney,
                            ridesCount = metrics?.ridesCount ?: 0,
                            costPerKmBrl = vehicleIndicators.costPerKmBrl ?: 0.65,
                            showBalanceMode = showBalanceInsteadOfPerKm,
                            pulseGlow = pulseGlow,
                            entryReveal = reveal,
                            onToggleSubMode = { showBalanceInsteadOfPerKm = !showBalanceInsteadOfPerKm },
                            onOpenJourneyClick = onOpenJourneyClick
                        )
                    }

                    ThermometerGaugeMode.HOURLY_PACE -> {
                        HourlyPaceSpeedometerPage(
                            metrics = metrics,
                            dailyGoalBrl = dailyGoalBrl,
                            isRealMode = isRealMode,
                            pulseGlow = pulseGlow,
                            entryReveal = reveal
                        )
                    }

                    ThermometerGaugeMode.COST_MARGIN -> {
                        CostVsProfitGaugePage(
                            metrics = metrics,
                            hasOpenJourney = hasOpenJourney,
                            pulseGlow = pulseGlow,
                            entryReveal = reveal,
                            arcOrbitSweep = arcOrbitSweep
                        )
                    }

                    ThermometerGaugeMode.KM_EFFICIENCY -> {
                        KmEfficiencyGaugePage(
                            metrics = metrics,
                            vehicleIndicators = vehicleIndicators,
                            pulseGlow = pulseGlow,
                            entryReveal = reveal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Indicadores de página
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(ThermometerGaugeMode.entries.size) { index ->
                    val selected = pagerState.currentPage == index
                    val modeColor = ThermometerGaugeMode.entries[index].accent
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (selected) 22.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (selected) modeColor else HudRail)
                    )
                }
            }
        }
    }
}

@Composable
private fun DayThermometerPage(
    effectivePerKm: Double,
    realDayBalance: Double,
    targetPerKm: Double,
    dailyGoalBrl: Double,
    hasOpenJourney: Boolean,
    ridesCount: Int,
    costPerKmBrl: Double,
    showBalanceMode: Boolean,
    pulseGlow: Float,
    entryReveal: Float,
    onToggleSubMode: () -> Unit,
    onOpenJourneyClick: (() -> Unit)? = null
) {
    // Escala com ZONA NEGATIVA real e ponto ZERO cravado exatamente em 33,33% (240°)
    val targetFraction = if (showBalanceMode) {
        val minNeg = -(dailyGoalBrl * 0.4).coerceAtLeast(60.0)
        val maxPos = dailyGoalBrl.coerceAtLeast(150.0)
        if (realDayBalance < 0.0) {
            (0.3333f + (realDayBalance / abs(minNeg)).toFloat() * 0.3333f).coerceIn(0f, 0.3333f)
        } else {
            (0.3333f + (realDayBalance / maxPos).toFloat() * 0.6667f).coerceIn(0.3333f, 1f)
        }
    } else {
        // -2.0 -> 0.0, 0.0 -> 0.3333, +4.0 -> 1.0
        ((effectivePerKm + 2.0) / 6.0).toFloat().coerceIn(0f, 1f)
    }

    val zeroFrac = 0.3333f
    val rawAnimatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "day_thermometer_needle"
    )
    val animatedFraction = zeroFrac + (rawAnimatedFraction - zeroFrac) * entryReveal

    val isNegative = if (showBalanceMode) realDayBalance < -0.01 else effectivePerKm < -0.01
    val isTurbo = if (showBalanceMode) realDayBalance >= dailyGoalBrl * 1.2 else effectivePerKm >= targetPerKm * 1.35
    val isAboveTarget = if (showBalanceMode) realDayBalance >= dailyGoalBrl else effectivePerKm >= targetPerKm

    val statusColor by animateColorAsState(
        targetValue = when {
            isNegative -> HudCrimson
            isTurbo -> HudNeonGreen
            isAboveTarget -> HudSky
            effectivePerKm > 0.0 || realDayBalance > 0.0 -> HudAmber
            else -> HudSky
        },
        animationSpec = tween(320),
        label = "thermometer_status_color"
    )

    val badgeLabel = when {
        isNegative -> "NO VERMELHO"
        isTurbo -> "TURBO LUCRO"
        isAboveTarget -> "NO ALVO"
        ridesCount > 0 -> "AQUECENDO"
        hasOpenJourney -> "TURNO ABERTO"
        else -> "PRONTO P/ RODAR"
    }

    val scaleLabels = remember(showBalanceMode) {
        if (showBalanceMode) {
            listOf("-R$" to 0f, "Neg" to (1f / 6f), "0" to (2f / 6f), "25%" to (3f / 6f), "50%" to (4f / 6f), "75%" to (5f / 6f), "Meta" to 1f)
        } else {
            listOf("-2" to 0f, "-1" to (1f / 6f), "0" to (2f / 6f), "+1" to (3f / 6f), "+2" to (4f / 6f), "+3" to (5f / 6f), "4+" to 1f)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Chip de alternância + badge de temperatura do turno
        Row(
            modifier = Modifier.fillMaxWidth(),
            // SpaceBetween sem Spacer com peso: o badge usa a largura
            // do texto, nunca espremido ate virar reticencias.
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = statusColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.60f))
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = statusColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MidnightBg,
                border = BorderStroke(1.dp, HudRail),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { onToggleSubMode() }
                    .testTag("thermometer_submode_toggle")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = HudAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (showBalanceMode) "Ver R$/km" else "Ver Saldo R$",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        val scaleTextPaint = remember {
            Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        }
        val needlePath = remember { Path() }

        // Mostrador automotivo luminoso com escala radial matematicamente alinhada
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp),
            contentAlignment = Alignment.Center
        ) {
            // Largura derivada do espaço disponível (antes 292dp fixos:
            // em 360dp sobravam ~4dp de cada lado e os rótulos "-R$"/"Meta"
            // vazavam da caixa). sidePad reserva a margem dos rótulos.
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                val strokeWidth = 20.dp.toPx()
                val topPad = 30.dp.toPx()
                val sidePad = 42.dp.toPx()
                val diameter = minOf(size.width - sidePad * 2f, (size.height - topPad - 18.dp.toPx()) * 2f)
                val radius = diameter / 2f
                val center = Offset(size.width / 2f, topPad + radius)
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(diameter, diameter)

                // Brilho radial ambiente atrás do mostrador
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(statusColor.copy(alpha = 0.16f * pulseGlow), Color.Transparent),
                        center = Offset(center.x, center.y - radius * 0.25f),
                        radius = radius * 1.1f
                    ),
                    radius = radius * 1.1f,
                    center = Offset(center.x, center.y - radius * 0.25f)
                )

                // Trilho base nítido (alto contraste contra o fundo escuro)
                drawArc(
                    color = HudRail,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Faixas guia luminosas de referência (sempre visíveis e claras!)
                // 1) Zona Negativa: 180° -> 240° (Vermelho vivo)
                drawArc(
                    color = HudCrimson.copy(alpha = 0.42f),
                    startAngle = 180f,
                    sweepAngle = 60f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.62f, cap = StrokeCap.Butt)
                )
                // 2) Zona Aquecimento: 240° -> 295° (Amarelo/Ouro)
                drawArc(
                    color = HudAmber.copy(alpha = 0.34f),
                    startAngle = 240f,
                    sweepAngle = 55f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.62f, cap = StrokeCap.Butt)
                )
                // 3) Zona Meta / Alvo: 295° -> 335° (Ciano)
                drawArc(
                    color = HudSky.copy(alpha = 0.34f),
                    startAngle = 295f,
                    sweepAngle = 40f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.62f, cap = StrokeCap.Butt)
                )
                // 4) Zona Turbo Lucro: 335° -> 360° (Verde Neon)
                drawArc(
                    color = HudNeonGreen.copy(alpha = 0.42f),
                    startAngle = 335f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.62f, cap = StrokeCap.Butt)
                )

                // Arco ativo luminoso partindo do ZERO (240°)
                val zeroAngle = 240f
                val needleDeg = 180f + (180f * animatedFraction)
                if (needleDeg < zeroAngle - 0.8f) {
                    val sweep = zeroAngle - needleDeg
                    // Aura neon externa
                    drawArc(
                        color = HudCrimson.copy(alpha = 0.32f * pulseGlow),
                        startAngle = needleDeg,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth + 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.horizontalGradient(listOf(HudCrimson, Color(0xFFFF758F))),
                        startAngle = needleDeg,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth * 0.86f, cap = StrokeCap.Round)
                    )
                } else if (needleDeg > zeroAngle + 0.8f) {
                    val sweep = needleDeg - zeroAngle
                    drawArc(
                        color = statusColor.copy(alpha = 0.28f * pulseGlow),
                        startAngle = zeroAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth + 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.horizontalGradient(listOf(HudAmber, HudSky, HudNeonGreen)),
                        startAngle = zeroAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth * 0.86f, cap = StrokeCap.Round)
                    )
                }

                // Marcações (ticks) de precisão internos
                for (tick in 0..24) {
                    val frac = tick / 24f
                    val angleRad = PI + frac * PI
                    val isMajor = tick % 4 == 0
                    val isZeroTick = tick == 8 // 8/24 = 1/3 = exato 240°!
                    val rOuter = radius - strokeWidth * 0.62f
                    val rInner = rOuter - when {
                        isZeroTick -> 15.dp.toPx()
                        isMajor -> 10.dp.toPx()
                        else -> 5.dp.toPx()
                    }
                    val p1 = Offset(
                        center.x + (rOuter * cos(angleRad)).toFloat(),
                        center.y + (rOuter * sin(angleRad)).toFloat()
                    )
                    val p2 = Offset(
                        center.x + (rInner * cos(angleRad)).toFloat(),
                        center.y + (rInner * sin(angleRad)).toFloat()
                    )
                    drawLine(
                        color = when {
                            isZeroTick -> HudAmber
                            tick < 8 -> HudCrimson
                            tick >= 20 -> HudNeonGreen
                            isMajor -> TextPrimary.copy(alpha = 0.9f)
                            else -> TextSecondary.copy(alpha = 0.45f)
                        },
                        start = p1,
                        end = p2,
                        strokeWidth = if (isZeroTick) 3.2.dp.toPx() else if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Rótulos da escala posicionados por coordenadas polares exatas (100% alinhados aos ticks!)
                val labelRadius = radius + strokeWidth * 0.5f + 14.dp.toPx()
                scaleLabels.forEachIndexed { idx, (label, frac) ->
                    val angleRad = PI + frac * PI
                    val lx = center.x + (labelRadius * cos(angleRad)).toFloat()
                    val ly = center.y + (labelRadius * sin(angleRad)).toFloat() + 4.dp.toPx()
                    val isZeroLabel = idx == 2
                    scaleTextPaint.textSize = if (isZeroLabel) 13.sp.toPx() else 11.sp.toPx()
                    scaleTextPaint.color = when {
                        isZeroLabel -> HudAmber.toArgb()
                        idx < 2 -> HudCrimson.toArgb()
                        idx == scaleLabels.lastIndex -> HudNeonGreen.toArgb()
                        else -> TextPrimary.copy(alpha = 0.88f).toArgb()
                    }
                    drawContext.canvas.nativeCanvas.drawText(label, lx, ly, scaleTextPaint)
                }

                // Ponteiro esportivo em polígonos afunilados (tapered needle) com brilho
                val needleRad = PI + animatedFraction * PI
                val perpRad = needleRad + PI / 2.0
                val tipDist = radius - strokeWidth * 0.18f
                val tailDist = 14.dp.toPx()
                val baseHalfWidth = 5.5.dp.toPx()

                val tip = Offset(
                    center.x + (tipDist * cos(needleRad)).toFloat(),
                    center.y + (tipDist * sin(needleRad)).toFloat()
                )
                val baseLeft = Offset(
                    center.x - (tailDist * cos(needleRad)).toFloat() + (baseHalfWidth * cos(perpRad)).toFloat(),
                    center.y - (tailDist * sin(needleRad)).toFloat() + (baseHalfWidth * sin(perpRad)).toFloat()
                )
                val baseRight = Offset(
                    center.x - (tailDist * cos(needleRad)).toFloat() - (baseHalfWidth * cos(perpRad)).toFloat(),
                    center.y - (tailDist * sin(needleRad)).toFloat() - (baseHalfWidth * sin(perpRad)).toFloat()
                )

                needlePath.reset()
                needlePath.moveTo(tip.x, tip.y)
                needlePath.lineTo(baseLeft.x, baseLeft.y)
                needlePath.lineTo(baseRight.x, baseRight.y)
                needlePath.close()
                // Brilho do ponteiro
                drawLine(
                    color = statusColor.copy(alpha = 0.45f * pulseGlow),
                    start = center,
                    end = tip,
                    strokeWidth = 9.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawPath(path = needlePath, color = Color.White)

                // Eixo metálico central com anel luminoso
                drawCircle(
                    color = statusColor.copy(alpha = 0.28f * pulseGlow),
                    radius = 22.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = HudSurfaceBottom,
                    radius = 14.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = statusColor,
                    radius = 12.dp.toPx(),
                    center = center,
                    style = Stroke(width = 3.5.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = 4.dp.toPx(),
                    center = center
                )
            }
        }

        // Leitura digital principal bem nítida
        val readoutText = if (showBalanceMode) {
            val prefix = if (realDayBalance > 0.0) "+" else ""
            "$prefix${RodaFormatters.brl(realDayBalance)}"
        } else {
            val formatted = "%.2f".format(abs(effectivePerKm)).replace('.', ',')
            when {
                effectivePerKm < -0.005 -> "-R$ $formatted"
                effectivePerKm > 0.005 -> "+R$ $formatted"
                else -> "R$ 0,00"
            }
        }
        Text(
            text = readoutText,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = if (isNegative) HudCrimson else TextPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .testTag("thermometer_main_readout")
        )
        Text(
            text = if (showBalanceMode) {
                "Saldo real líquido do dia (após fixos, km e gastos)"
            } else {
                "R$/km real • custo base ${RodaFormatters.brl(costPerKmBrl)}/km • meta ${RodaFormatters.brl(targetPerKm)}/km"
            },
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Banner explicativo de status
        val (pillBg, pillText, pillColor) = when {
            isNegative && ridesCount == 0 && hasOpenJourney -> Triple(
                AlertRedContainer,
                "Dia aberto no vermelho (${RodaFormatters.brl(realDayBalance)}) • Faça corridas para virar o ponteiro para o positivo!",
                Color(0xFFFF96A8)
            )
            isNegative -> Triple(
                AlertRedContainer,
                "No negativo (${RodaFormatters.brl(realDayBalance)}) • Faltam ${RodaFormatters.brl(abs(realDayBalance))} para empatar os custos de hoje",
                Color(0xFFFF96A8)
            )
            isTurbo -> Triple(
                ProfitGreenContainer,
                "Ritmo Turbo! Muito acima da meta (${RodaFormatters.brl(targetPerKm)}/km)",
                HudNeonGreen
            )
            isAboveTarget -> Triple(
                Color(0xFF0E2B44),
                "No Alvo! Lucro por km acima da sua meta (${RodaFormatters.brl(targetPerKm)}/km)",
                HudSky
            )
            ridesCount > 0 -> Triple(
                AlertAmberContainer,
                "Positivo! Acelere para bater a meta de ${RodaFormatters.brl(targetPerKm)}/km",
                HudAmber
            )
            else -> Triple(
                MidnightBg,
                "Abra sua jornada ou registre corridas para acender o termômetro real",
                TextSecondary
            )
        }

        val showEmptyJourneyCta = !hasOpenJourney && ridesCount == 0 && onOpenJourneyClick != null

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = pillBg,
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (showEmptyJourneyCta) {
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenJourneyClick?.invoke() }
                    } else {
                        Modifier
                    }
                )
                .testTag("thermometer_status_pill")
        ) {
            Text(
                text = pillText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = pillColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            )
        }

        if (showEmptyJourneyCta) {
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { onOpenJourneyClick?.invoke() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("thermometer_open_journey_cta")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Abrir Jornada Agora",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        }
    }
}

@Composable
private fun HourlyPaceSpeedometerPage(
    metrics: PeriodMetricsSummary?,
    dailyGoalBrl: Double,
    isRealMode: Boolean,
    pulseGlow: Float,
    entryReveal: Float
) {
    val totalMinutes = metrics?.totalMinutes ?: 0
    val earned = if (isRealMode) metrics?.realNetProfitBrl ?: 0.0 else metrics?.netRideEarningsBrl ?: 0.0
    val perHour = if (totalMinutes > 0) earned / (totalMinutes / 60.0) else 0.0
    val targetPerHour = (dailyGoalBrl / 8.0).coerceAtLeast(35.0)
    val maxScale = (targetPerHour * 2.0).coerceAtLeast(100.0)
    val frac = (perHour / maxScale).toFloat().coerceIn(0f, 1f)

    val rawAnimatedFrac by animateFloatAsState(
        targetValue = frac,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "hourly_pace_needle"
    )
    val animatedFrac = rawAnimatedFrac * entryReveal
    val accent = when {
        perHour < 0.0 -> HudCrimson
        perHour >= targetPerHour -> HudNeonGreen
        perHour > 0.0 -> HudSky
        else -> HudSky
    }

    val paceTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val paceNeedlePath = remember { Path() }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.fillMaxWidth().height(206.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(260.dp, 200.dp)) {
                val stroke = 18.dp.toPx()
                val diameter = minOf(size.width - 56.dp.toPx(), size.height - 26.dp.toPx())
                val radius = diameter / 2f
                val center = Offset(size.width / 2f, size.height * 0.56f)
                val tl = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(diameter, diameter)

                // Brilho ambiente
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.16f * pulseGlow), Color.Transparent),
                        center = center,
                        radius = radius * 1.05f
                    ),
                    radius = radius * 1.05f,
                    center = center
                )

                // Trilho base nítido de 240° (150° -> 390°)
                drawArc(
                    color = HudRail,
                    startAngle = 150f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )

                // Faixas guia coloridas permanentes (para nunca parecer "apagado" em R$ 0,00!)
                drawArc(
                    color = HudSky.copy(alpha = 0.32f),
                    startAngle = 150f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = stroke * 0.58f, cap = StrokeCap.Butt)
                )
                drawArc(
                    color = HudNeonGreen.copy(alpha = 0.36f),
                    startAngle = 270f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = stroke * 0.58f, cap = StrokeCap.Butt)
                )

                // Arco preenchido ativo
                if (animatedFrac > 0.01f) {
                    drawArc(
                        color = accent.copy(alpha = 0.3f * pulseGlow),
                        startAngle = 150f,
                        sweepAngle = 240f * animatedFrac,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = stroke + 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to HudSky,
                            0.5f to HudAmber,
                            1.0f to HudNeonGreen,
                            center = center
                        ),
                        startAngle = 150f,
                        sweepAngle = 240f * animatedFrac,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round)
                    )
                }

                // Ticks e números de velocidade R$/h ao redor do mostrador
                paceTextPaint.textSize = 10.5.sp.toPx()
                for (i in 0..16) {
                    val f = i / 16f
                    val deg = 150.0 + 240.0 * f
                    val rad = Math.toRadians(deg)
                    val isMajor = i % 4 == 0
                    val rOut = radius - stroke * 0.62f
                    val rIn = rOut - if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                    drawLine(
                        color = if (isMajor) TextPrimary.copy(alpha = 0.9f) else TextSecondary.copy(alpha = 0.45f),
                        start = Offset(center.x + (rOut * cos(rad)).toFloat(), center.y + (rOut * sin(rad)).toFloat()),
                        end = Offset(center.x + (rIn * cos(rad)).toFloat(), center.y + (rIn * sin(rad)).toFloat()),
                        strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    if (isMajor) {
                        val valLabel = (maxScale * f).toInt().toString()
                        val rTxt = radius + stroke * 0.55f + 11.dp.toPx()
                        paceTextPaint.color = if (i == 16) HudNeonGreen.toArgb() else TextPrimary.copy(alpha = 0.85f).toArgb()
                        drawContext.canvas.nativeCanvas.drawText(
                            valLabel,
                            center.x + (rTxt * cos(rad)).toFloat(),
                            center.y + (rTxt * sin(rad)).toFloat() + 4.dp.toPx(),
                            paceTextPaint
                        )
                    }
                }

                // Pino dourado de meta R$/h
                val targetAngleRad = Math.toRadians(150.0 + 240.0 * (targetPerHour / maxScale).coerceIn(0.0, 1.0))
                val m1 = Offset(center.x + ((radius - stroke * 0.8f) * cos(targetAngleRad)).toFloat(), center.y + ((radius - stroke * 0.8f) * sin(targetAngleRad)).toFloat())
                val m2 = Offset(center.x + ((radius + stroke * 0.45f) * cos(targetAngleRad)).toFloat(), center.y + ((radius + stroke * 0.45f) * sin(targetAngleRad)).toFloat())
                drawLine(color = HudAmber, start = m1, end = m2, strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)

                // Ponteiro esportivo afunilado
                val needleRad = Math.toRadians(150.0 + 240.0 * animatedFrac)
                val perpRad = needleRad + PI / 2.0
                val tip = Offset(center.x + ((radius - stroke * 0.25f) * cos(needleRad)).toFloat(), center.y + ((radius - stroke * 0.25f) * sin(needleRad)).toFloat())
                val tail = 12.dp.toPx()
                val hw = 4.8.dp.toPx()
                paceNeedlePath.reset()
                paceNeedlePath.moveTo(tip.x, tip.y)
                paceNeedlePath.lineTo(center.x - (tail * cos(needleRad)).toFloat() + (hw * cos(perpRad)).toFloat(), center.y - (tail * sin(needleRad)).toFloat() + (hw * sin(perpRad)).toFloat())
                paceNeedlePath.lineTo(center.x - (tail * cos(needleRad)).toFloat() - (hw * cos(perpRad)).toFloat(), center.y - (tail * sin(needleRad)).toFloat() - (hw * sin(perpRad)).toFloat())
                paceNeedlePath.close()
                drawLine(color = accent.copy(alpha = 0.45f * pulseGlow), start = center, end = tip, strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
                drawPath(path = paceNeedlePath, color = Color.White)
                drawCircle(color = HudSurfaceBottom, radius = 12.dp.toPx(), center = center)
                drawCircle(color = accent, radius = 10.dp.toPx(), center = center, style = Stroke(width = 3.2.dp.toPx()))
                drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = center)
            }
        }

        Text(
            text = RodaFormatters.brl(perHour),
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold),
            color = TextPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        )
        Text(
            text = "por hora • meta dourada ${RodaFormatters.brl(targetPerHour)}/h",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        val remaining = (dailyGoalBrl - earned).coerceAtLeast(0.0)
        val etaLabel = when {
            remaining <= 0.0 && dailyGoalBrl > 0.0 -> "Meta diária de ${RodaFormatters.brl(dailyGoalBrl)} batida!"
            perHour > 5.0 -> {
                val hrs = remaining / perHour
                val h = hrs.toInt()
                val m = ((hrs - h) * 60).toInt()
                "Nesse ritmo, faltam ~${h}h${"%02d".format(m)} para bater ${RodaFormatters.brl(dailyGoalBrl)}"
            }
            else -> "Registre corridas para projetar o tempo até sua meta diária"
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MidnightBg,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = etaLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun CostVsProfitGaugePage(
    metrics: PeriodMetricsSummary?,
    hasOpenJourney: Boolean,
    pulseGlow: Float,
    entryReveal: Float,
    arcOrbitSweep: Float
) {
    val revenue = (metrics?.netRideEarningsBrl ?: 0.0).coerceAtLeast(0.0)
    val costs = (metrics?.estimatedCostsBrl ?: 0.0).coerceAtLeast(0.0)
    val extraExpenses = (metrics?.extraExpensesBrl ?: 0.0).coerceAtLeast(0.0)
    val profit = metrics?.realNetProfitBrl ?: if (hasOpenJourney) -costs else 0.0
    val marginPct = if (revenue > 0.0) ((profit / revenue) * 100.0) else if (costs > 0.0) -100.0 else 0.0

    val rawProfitSweep by animateFloatAsState(
        targetValue = if (revenue > 0.0) (profit.coerceAtLeast(0.0) / revenue).toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "profit_ring_sweep"
    )
    val rawCostSweep by animateFloatAsState(
        targetValue = if (revenue > 0.0) (costs / revenue).toFloat().coerceIn(0f, 1f) else if (costs > 0.0) 1f else 0f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "cost_ring_sweep"
    )
    val profitSweep = rawProfitSweep * entryReveal
    val costSweep = rawCostSweep * entryReveal

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(188.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(172.dp)) {
                val outerStroke = 16.dp.toPx()
                val innerStroke = 11.dp.toPx()

                // Anel externo: Lucro Líquido
                drawArc(
                    color = HudRail,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                )
                // Brilho orbital sutil no anel mesmo quando zerado
                val orbitStart = -90f + arcOrbitSweep * 360f
                drawArc(
                    color = HudNeonGreen.copy(alpha = 0.20f * pulseGlow),
                    startAngle = orbitStart,
                    sweepAngle = 42f,
                    useCenter = false,
                    style = Stroke(width = outerStroke * 0.45f, cap = StrokeCap.Round)
                )
                if (profitSweep > 0.01f) {
                    drawArc(
                        color = HudNeonGreen.copy(alpha = 0.25f * pulseGlow),
                        startAngle = -90f,
                        sweepAngle = 360f * profitSweep,
                        useCenter = false,
                        style = Stroke(width = outerStroke + 6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(HudSky, HudNeonGreen)),
                        startAngle = -90f,
                        sweepAngle = 360f * profitSweep,
                        useCenter = false,
                        style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                    )
                }

                // Anel interno: Custos Totais (Fixo + Combustível/EV + Manutenção + Gastos Extras)
                val inset = 22.dp.toPx()
                val innerSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val innerTopLeft = Offset(inset, inset)
                drawArc(
                    color = HudRail.copy(alpha = 0.7f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                )
                if (costSweep > 0.01f) {
                    drawArc(
                        color = if (profit < 0.0) HudCrimson.copy(alpha = 0.78f + 0.22f * pulseGlow) else HudAmber,
                        startAngle = -90f,
                        sweepAngle = 360f * costSweep,
                        useCenter = false,
                        topLeft = innerTopLeft,
                        size = innerSize,
                        style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("MARGEM REAL", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = TextSecondary)
                Text(
                    text = "${"%.0f".format(marginPct)}%",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (marginPct >= 0.0) HudNeonGreen else HudCrimson
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniThermometerPill(
                label = "Lucro Real",
                value = RodaFormatters.brl(profit),
                accent = if (profit >= 0.0) HudNeonGreen else HudCrimson,
                modifier = Modifier.weight(1f)
            )
            MiniThermometerPill(
                label = "Custos Totais",
                value = RodaFormatters.brl(costs),
                accent = HudAmber,
                modifier = Modifier.weight(1f)
            )
            MiniThermometerPill(
                label = "Gastos Extras",
                value = RodaFormatters.brl(extraExpenses),
                accent = if (extraExpenses > 0.0) HudCrimson else TextSecondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KmEfficiencyGaugePage(
    metrics: PeriodMetricsSummary?,
    vehicleIndicators: VehicleIndicators,
    pulseGlow: Float,
    entryReveal: Float
) {
    val totalKm = metrics?.totalDistanceKm ?: 0.0
    val journeyKm = (metrics?.journeyDistanceKm ?: 0.0).coerceAtLeast(0.0)
    // Sem km de jornada registrados nao existe base para separar km produtivo
    // de km vazio. Antes o app assumia 0 km vazio e mostrava 100%.
    val hasJourneyData = journeyKm > 0.0
    val emptyKm = (metrics?.emptyKm ?: 0.0).coerceAtLeast(0.0)
    val productiveKm = if (hasJourneyData) (totalKm - emptyKm).coerceAtLeast(0.0) else 0.0
    val prodPct = if (hasJourneyData && totalKm > 0.0) {
        (productiveKm / totalKm * 100.0).coerceIn(0.0, 100.0)
    } else {
        null
    }
    val costPerKm = vehicleIndicators.costPerKmBrl ?: 0.65
    val emptyLossBrl = emptyKm * costPerKm

    val rawAnimatedPct by animateFloatAsState(
        targetValue = ((prodPct ?: 0.0) / 100.0).toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "km_efficiency_arc"
    )
    val animatedPct = rawAnimatedPct * entryReveal
    val accent = when {
        prodPct == null -> HudSky
        prodPct >= 78.0 -> HudNeonGreen
        prodPct >= 60.0 -> HudAmber
        else -> HudCrimson
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.fillMaxWidth().height(185.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(238.dp, 165.dp)) {
                val stroke = 20.dp.toPx()
                val d = minOf(size.width - stroke, (size.height - 12.dp.toPx()) * 2f)
                val tl = Offset((size.width - d) / 2f, 16.dp.toPx())
                val arcSize = Size(d, d)

                drawArc(
                    color = HudRail,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = HudSky.copy(alpha = 0.22f * pulseGlow),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = stroke * 0.52f, cap = StrokeCap.Round)
                )
                if (animatedPct > 0.01f) {
                    drawArc(
                        color = accent.copy(alpha = 0.3f * pulseGlow),
                        startAngle = 180f,
                        sweepAngle = 180f * animatedPct,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = stroke + 7.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.horizontalGradient(listOf(HudSky, HudAmber, accent)),
                        startAngle = 180f,
                        sweepAngle = 180f * animatedPct,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = stroke * 0.88f, cap = StrokeCap.Round)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 44.dp)
            ) {
                Text(
                    text = prodPct?.let { "${"%.0f".format(it)}%" } ?: "—",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (prodPct != null) accent else TextPrimary
                )
                Text(
                    text = if (hasJourneyData) {
                        "KM produtivo com passageiro"
                    } else {
                        "Registre a jornada para medir o km vazio"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniThermometerPill(
                label = "Km Total",
                value = RodaFormatters.km(totalKm),
                accent = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            MiniThermometerPill(
                label = "Km Vazio",
                value = if (hasJourneyData) RodaFormatters.km(emptyKm) else "—",
                accent = if (!hasJourneyData) TextSecondary else if (emptyKm > 5.0) AlertAmber else HudNeonGreen,
                modifier = Modifier.weight(1f)
            )
            MiniThermometerPill(
                label = "Custo Vazio",
                value = if (hasJourneyData) "-${RodaFormatters.brl(emptyLossBrl)}" else "—",
                accent = if (hasJourneyData && emptyLossBrl > 0.0) HudCrimson else TextSecondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MiniThermometerPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, HudRail),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                ),
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
