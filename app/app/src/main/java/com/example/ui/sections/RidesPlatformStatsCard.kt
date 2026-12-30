package com.example.ui.sections

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.SmartRideAdvisor
import com.example.ui.components.PlatformLogoAvatar
import com.example.ui.components.tactilePress
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.max

private val RankCoral = Color(0xFFEF5350)

internal enum class PlatformStatMetricMode(val label: String) {
    TOCADAS("Tocadas"),
    ACEITAS("Aceitas")
}

internal enum class PlatformRankCriterion(val shortLabel: String) {
    BEST_PER_KM("R$/km"),
    MOST_VOLUME("Qtd")
}

internal data class PlatformRideStat(
    val platform: RidePlatform,
    val displayName: String,
    val touchedCount: Int,
    val acceptedCount: Int,
    val touchedGrossBrl: Double,
    val acceptedGrossBrl: Double,
    val activeCount: Int,
    val secondaryCount: Int,
    val activeGrossBrl: Double,
    val activeTotalKm: Double,
    val avgPerKmBrl: Double,
    val sharePercent: Float
)

internal data class RidesPlatformStatsSummary(
    val stats: List<PlatformRideStat>,
    val totalTouched: Int,
    val totalAccepted: Int,
    val totalActive: Int,
    val leader: PlatformRideStat?
)

internal fun resolveRidePlatform(rawPlatform: String): RidePlatform =
    runCatching { RidePlatform.valueOf(rawPlatform) }.getOrNull()
        ?: PlatformCatalog.inferPlatform(null, null, rawPlatform)

internal fun platformChartAccentColor(platform: RidePlatform): Color = when (platform) {
    RidePlatform.URBANO -> Color(0xFF10B981)
    RidePlatform.RAPIDOC -> Color(0xFFEF4444)
    RidePlatform.URBAN66 -> Color(0xFFF5C400)
    RidePlatform.NINE_NINE -> Color(0xFFFACC15)
    RidePlatform.UBER -> Color(0xFFE2E8F0)
    RidePlatform.INDRIVE -> Color(0xFF84CC16)
    RidePlatform.LAMOVE -> Color(0xFFF97316)
    RidePlatform.WAZE -> Color(0xFF38BDF8)
    RidePlatform.PARTICULAR -> Color(0xFF22D3EE)
    RidePlatform.OUTRA -> Color(0xFF94A3B8)
}

private fun rankTierColor(rank: Int, fallback: Color): Color = when (rank) {
    1 -> ProfitGreen
    2 -> KpiCyan
    3 -> RankCoral
    else -> fallback
}

private fun formatMinimalPerKm(value: Double, includeCurrency: Boolean): String {
    if (value <= 0.0) return "--"
    val num = String.format(Locale("pt", "BR"), "%.2f", value)
    return if (includeCurrency) "R$ $num/km" else "$num/km"
}

private fun formatAvgShort(value: Double): String {
    if (value <= 0.0) return "--"
    return String.format(Locale("pt", "BR"), "%.2f", value)
}

internal fun computeRidesPlatformStats(
    registeredRides: List<RideEntity>,
    touchedRides: List<RideEntity>,
    mode: PlatformStatMetricMode,
    criterion: PlatformRankCriterion = PlatformRankCriterion.BEST_PER_KM
): RidesPlatformStatsSummary {
    data class MutableBucket(
        var touchedCount: Int = 0,
        var acceptedCount: Int = 0,
        var touchedGross: Double = 0.0,
        var acceptedGross: Double = 0.0,
        var touchedKm: Double = 0.0,
        var acceptedKm: Double = 0.0
    )

    val buckets = linkedMapOf<RidePlatform, MutableBucket>()
    touchedRides.forEach { ride ->
        val plat = resolveRidePlatform(ride.platform)
        val b = buckets.getOrPut(plat) { MutableBucket() }
        b.touchedCount += 1
        if (SmartRideAdvisor.isCompleteForStats(ride)) {
            b.touchedGross += ride.grossAmount
            b.touchedKm += SmartRideAdvisor.totalKm(ride)
        }
    }
    registeredRides.forEach { ride ->
        val plat = resolveRidePlatform(ride.platform)
        val b = buckets.getOrPut(plat) { MutableBucket() }
        b.acceptedCount += 1
        if (SmartRideAdvisor.isCompleteForStats(ride)) {
            b.acceptedGross += ride.grossAmount
            b.acceptedKm += SmartRideAdvisor.totalKm(ride)
        }
    }

    val totalTouched = touchedRides.size
    val totalAccepted = registeredRides.size
    val totalActive = if (mode == PlatformStatMetricMode.TOCADAS) totalTouched else totalAccepted

    val comparator = when (criterion) {
        PlatformRankCriterion.BEST_PER_KM ->
            compareByDescending<PlatformRideStat> { it.activeCount > 0 }
                .thenByDescending { it.avgPerKmBrl }
                .thenByDescending { it.activeCount }
                .thenByDescending { it.activeGrossBrl }
                .thenBy { it.displayName }

        PlatformRankCriterion.MOST_VOLUME ->
            compareByDescending<PlatformRideStat> { it.activeCount }
                .thenByDescending { it.avgPerKmBrl }
                .thenByDescending { it.secondaryCount }
                .thenBy { it.displayName }
    }

    val rows = buckets.entries
        .map { (platform, b) ->
            val activeCount = if (mode == PlatformStatMetricMode.TOCADAS) b.touchedCount else b.acceptedCount
            val secondaryCount = if (mode == PlatformStatMetricMode.TOCADAS) b.acceptedCount else b.touchedCount
            val activeGross = if (mode == PlatformStatMetricMode.TOCADAS) b.touchedGross else b.acceptedGross
            val activeKm = if (mode == PlatformStatMetricMode.TOCADAS) b.touchedKm else b.acceptedKm
            val avgPerKm = if (activeKm >= 0.2) activeGross / activeKm else 0.0
            val share = if (totalActive > 0) (activeCount * 100f / totalActive.toFloat()) else 0f
            PlatformRideStat(
                platform = platform,
                displayName = platform.displayName,
                touchedCount = b.touchedCount,
                acceptedCount = b.acceptedCount,
                touchedGrossBrl = b.touchedGross,
                acceptedGrossBrl = b.acceptedGross,
                activeCount = activeCount,
                secondaryCount = secondaryCount,
                activeGrossBrl = activeGross,
                activeTotalKm = activeKm,
                avgPerKmBrl = avgPerKm,
                sharePercent = share
            )
        }
        .filter { it.activeCount > 0 }
        .sortedWith(comparator)

    return RidesPlatformStatsSummary(
        stats = rows,
        totalTouched = totalTouched,
        totalAccepted = totalAccepted,
        totalActive = totalActive,
        leader = rows.firstOrNull()
    )
}

/**
 * Faixa fixa ultracompacta "RANKING POR APP":
 * Exibe até 4 plataformas lado a lado sem rolagem horizontal, com barras
 * minimalistas de 3.dp alinhadas acima de cada card e alternância R$/km ⇄ Qtd.
 */
@Composable
internal fun RidesPlatformStatsCard(
    registeredRides: List<RideEntity>,
    touchedRides: List<RideEntity>,
    activeMode: PlatformStatMetricMode,
    selectedPlatformFilter: RidePlatform?,
    onTogglePlatformFilter: (RidePlatform) -> Unit,
    baselinePerKm: Double? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var criterion by remember { mutableStateOf(PlatformRankCriterion.BEST_PER_KM) }

    val effectiveMode = remember(activeMode, registeredRides.size, touchedRides.size) {
        when {
            activeMode == PlatformStatMetricMode.TOCADAS && touchedRides.isEmpty() && registeredRides.isNotEmpty() ->
                PlatformStatMetricMode.ACEITAS
            activeMode == PlatformStatMetricMode.ACEITAS && registeredRides.isEmpty() && touchedRides.isNotEmpty() ->
                PlatformStatMetricMode.TOCADAS
            else -> activeMode
        }
    }

    val summary = remember(registeredRides, touchedRides, effectiveMode, criterion) {
        computeRidesPlatformStats(
            registeredRides = registeredRides,
            touchedRides = touchedRides,
            mode = effectiveMode,
            criterion = criterion
        )
    }
    if (summary.stats.isEmpty()) return

    val activeTotalKm = remember(summary) { summary.stats.sumOf { it.activeTotalKm } }
    val activeTotalGross = remember(summary) { summary.stats.sumOf { it.activeGrossBrl } }
    val overallAvgPerKm = remember(activeTotalGross, activeTotalKm) {
        if (activeTotalKm >= 0.2) activeTotalGross / activeTotalKm else 0.0
    }
    val trendRefPerKm = remember(baselinePerKm, overallAvgPerKm) {
        overallAvgPerKm.takeIf { it > 0.0 } ?: baselinePerKm ?: 0.0
    }
    val maxMetric = remember(summary, criterion) {
        when (criterion) {
            PlatformRankCriterion.BEST_PER_KM ->
                max(0.1, summary.stats.maxOfOrNull { it.avgPerKmBrl } ?: 0.1)
            PlatformRankCriterion.MOST_VOLUME ->
                max(1.0, (summary.stats.maxOfOrNull { it.activeCount } ?: 1).toDouble())
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "platform_ranking_motion")
    val barShimmerSweep by infiniteTransition.animateFloat(
        initialValue = -0.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "platform_bar_shimmer"
    )
    val leaderGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "platform_leader_glow"
    )
    val trendBob by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = -0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "platform_trend_bob"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rides_platform_stats_card"),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0E1620),
        border = BorderStroke(
            0.9.dp,
            if (selectedPlatformFilter != null) {
                platformChartAccentColor(selectedPlatformFilter).copy(alpha = 0.65f)
            } else {
                BorderNavy.copy(alpha = 0.85f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF0D1620), Color(0xFF101924), Color(0xFF0E151E))
                    )
                )
                .padding(horizontal = 5.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "DISTRIBUIÇÃO & RANKING POR APP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.45.sp,
                    lineHeight = 8.5.sp
                ),
                color = TextMuted.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Botão compacto esquerdo (48dp touch target) — alterna R$/km ⇄ Qtd com média/total real
                RankingCriterionToggle(
                    criterion = criterion,
                    effectiveMode = effectiveMode,
                    overallAvgPerKm = overallAvgPerKm,
                    totalActive = summary.totalActive,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        criterion = if (criterion == PlatformRankCriterion.BEST_PER_KM) {
                            PlatformRankCriterion.MOST_VOLUME
                        } else {
                            PlatformRankCriterion.BEST_PER_KM
                        }
                    }
                )

                // Até 4 plataformas lado a lado sem rolagem; >4 habilita rolagem horizontal
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val useEqualColumns = summary.stats.size <= 4
                    val gap = 3.dp
                    val approxCardWidth = if (useEqualColumns && summary.stats.isNotEmpty()) {
                        (maxWidth - gap * (summary.stats.size - 1)) / summary.stats.size
                    } else {
                        82.dp
                    }
                    val compact4 = approxCardWidth < 96.dp
                    val scrollState = rememberScrollState()

                    Row(
                        modifier = if (useEqualColumns) {
                            Modifier.fillMaxWidth()
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(scrollState)
                        },
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        summary.stats.forEachIndexed { index, stat ->
                            val rank = index + 1
                            val fillFraction = when (criterion) {
                                PlatformRankCriterion.BEST_PER_KM ->
                                    if (stat.avgPerKmBrl > 0.0) {
                                        (stat.avgPerKmBrl / maxMetric).toFloat().coerceIn(0.20f, 1f)
                                    } else 0.14f
                                PlatformRankCriterion.MOST_VOLUME ->
                                    (stat.activeCount.toDouble() / maxMetric).toFloat().coerceIn(0.20f, 1f)
                            }
                            val isUpTrend = if (trendRefPerKm > 0.0) {
                                stat.avgPerKmBrl >= trendRefPerKm - 0.01
                            } else {
                                rank <= 2
                            }
                            val columnModifier = if (useEqualColumns) {
                                Modifier.weight(1f)
                            } else {
                                Modifier.widthIn(min = 78.dp, max = 92.dp)
                            }

                            RankedPlatformColumn(
                                rank = rank,
                                stat = stat,
                                fillFraction = fillFraction,
                                criterion = criterion,
                                compact4 = compact4,
                                isUpTrend = isUpTrend,
                                isFiltered = selectedPlatformFilter == stat.platform,
                                dimmed = selectedPlatformFilter != null && selectedPlatformFilter != stat.platform,
                                leaderGlowAlpha = if (rank == 1) leaderGlowAlpha else 0f,
                                barShimmerSweep = if (rank == 1) barShimmerSweep else -1f,
                                trendBob = trendBob,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePlatformFilter(stat.platform)
                                },
                                modifier = columnModifier
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingCriterionToggle(
    criterion: PlatformRankCriterion,
    effectiveMode: PlatformStatMetricMode,
    overallAvgPerKm: Double,
    totalActive: Int,
    onClick: () -> Unit
) {
    val isPerKm = criterion == PlatformRankCriterion.BEST_PER_KM
    val accent = if (isPerKm) ProfitGreen else RodaYellow
    val modeShort = if (effectiveMode == PlatformStatMetricMode.TOCADAS) "toc" else "ace"
    val bottomMetric = if (isPerKm) {
        if (overallAvgPerKm > 0.0) "R$ ${formatAvgShort(overallAvgPerKm)}/km" else "--/km"
    } else {
        "$totalActive corr"
    }
    val interaction = remember { MutableInteractionSource() }

    // Área clicável de 48dp de altura; superfície visual alinhada exatamente à altura barra+card (39dp)
    Box(
        modifier = Modifier
            .width(56.dp)
            .heightIn(min = 48.dp)
            .tactilePress(interaction, 0.94f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .testTag("platform_stats_mode_toggle"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(0.85.dp, accent.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 39.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 3.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapVert,
                    contentDescription = "Alternar ranking entre R$/km e quantidade",
                    tint = accent,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "${criterion.shortLabel} $modeShort",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 7.4.sp,
                        lineHeight = 8.5.sp,
                        letterSpacing = (-0.25).sp
                    ),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = bottomMetric,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 7.sp,
                        lineHeight = 8.sp,
                        letterSpacing = (-0.3).sp
                    ),
                    color = TextSecondary.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RankedPlatformColumn(
    rank: Int,
    stat: PlatformRideStat,
    fillFraction: Float,
    criterion: PlatformRankCriterion,
    compact4: Boolean,
    isUpTrend: Boolean,
    isFiltered: Boolean,
    dimmed: Boolean,
    leaderGlowAlpha: Float,
    barShimmerSweep: Float,
    trendBob: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val platformAccent = platformChartAccentColor(stat.platform)
    val tierColor = rankTierColor(rank, platformAccent)
    val contentAlpha = if (dimmed) 0.42f else 1f
    val interaction = remember { MutableInteractionSource() }

    val smoothFill by animateFloatAsState(
        targetValue = fillFraction.coerceIn(0.12f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ranked_bar_${stat.platform.name}"
    )

    val cardShape = RoundedCornerShape(7.dp)
    val bgBrush = when {
        isFiltered -> Brush.horizontalGradient(
            listOf(tierColor.copy(alpha = 0.22f), Color(0xFF101B26))
        )
        rank == 1 -> Brush.horizontalGradient(
            listOf(Color(0xFF1F1E14), Color(0xFF121F1E))
        )
        rank == 2 -> Brush.horizontalGradient(
            listOf(Color(0xFF101F28), Color(0xFF111923))
        )
        rank == 3 -> Brush.horizontalGradient(
            listOf(Color(0xFF201419), Color(0xFF131922))
        )
        else -> Brush.horizontalGradient(
            listOf(Color(0xFF141C26), Color(0xFF101822))
        )
    }

    val kmText = formatMinimalPerKm(stat.avgPerKmBrl, includeCurrency = !compact4)
    val mainMetric = when (criterion) {
        PlatformRankCriterion.BEST_PER_KM -> kmText
        PlatformRankCriterion.MOST_VOLUME -> "${stat.activeCount}x"
    }
    val subMetric = when (criterion) {
        PlatformRankCriterion.BEST_PER_KM -> "(${stat.activeCount})"
        PlatformRankCriterion.MOST_VOLUME -> formatMinimalPerKm(stat.avgPerKmBrl, includeCurrency = false)
    }

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .tactilePress(interaction, 0.96f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .testTag("platform_stat_row_${stat.platform.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
    ) {
        // Barra minimalista de 3.dp alinhada logo acima do card
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A2532))
        ) {
            val fillW = (size.width * smoothFill).coerceAtLeast(5.dp.toPx())
            val corner = CornerRadius(size.height / 2f, size.height / 2f)

            drawRoundRect(
                color = tierColor.copy(alpha = 0.92f * contentAlpha),
                topLeft = Offset.Zero,
                size = Size(fillW, size.height),
                cornerRadius = corner
            )

            // Brilho sutil correndo apenas na barra do 1º colocado
            if (rank == 1 && !dimmed && barShimmerSweep >= 0f && fillW > 10.dp.toPx()) {
                val pulseW = (fillW * 0.36f).coerceIn(8.dp.toPx(), 24.dp.toPx())
                val center = barShimmerSweep * fillW
                val start = (center - pulseW / 2f).coerceIn(0f, fillW)
                val end = (center + pulseW / 2f).coerceIn(0f, fillW)
                if (end > start) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.72f),
                                Color.Transparent
                            ),
                            startX = start,
                            endX = end
                        ),
                        topLeft = Offset(start, 0f),
                        size = Size(end - start, size.height),
                        cornerRadius = corner
                    )
                }
            }
        }

        // Minicard compacto para caber 4 apps lado a lado com leitura imediata
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .clip(cardShape)
                .background(bgBrush)
                .border(
                    width = if (rank == 1 || isFiltered) 0.9.dp else 0.65.dp,
                    brush = if (rank == 1 && !isFiltered) {
                        Brush.horizontalGradient(
                            listOf(
                                RodaYellow.copy(alpha = 0.50f + leaderGlowAlpha * 0.25f),
                                ProfitGreen.copy(alpha = 0.42f + leaderGlowAlpha * 0.22f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(
                                tierColor.copy(alpha = if (isFiltered) 0.88f else 0.40f * contentAlpha),
                                tierColor.copy(alpha = if (isFiltered) 0.72f else 0.26f * contentAlpha)
                            )
                        )
                    },
                    shape = cardShape
                )
                .padding(horizontal = if (compact4) 3.5.dp else 5.dp, vertical = 3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(1.5.dp)
            ) {
                // Linha 1: Logo + Posição + Nome
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    PlatformLogoAvatar(
                        platform = stat.platform,
                        platformName = stat.displayName,
                        size = if (compact4) 12.dp else 14.dp,
                        borderColor = tierColor.copy(alpha = 0.70f * contentAlpha)
                    )
                    Text(
                        text = "${rank}º",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 7.2.sp,
                            lineHeight = 8.5.sp
                        ),
                        color = (if (rank == 1) RodaYellow else tierColor).copy(alpha = contentAlpha),
                        maxLines = 1
                    )
                    Text(
                        text = stat.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (rank == 1 || isFiltered) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = if (compact4) 7.6.sp else 8.6.sp,
                            lineHeight = 9.sp,
                            letterSpacing = (-0.25).sp
                        ),
                        color = TextPrimary.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Linha 2: R$/km (ou Qtd) + contagem + seta minimalista
                AnimatedContent(
                    targetState = mainMetric to subMetric,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                    label = "ranked_metric_${stat.platform.name}"
                ) { (mainVal, subVal) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = mainVal,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (compact4) 7.6.sp else 8.4.sp,
                                lineHeight = 9.sp,
                                letterSpacing = (-0.3).sp
                            ),
                            color = tierColor.copy(alpha = contentAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                        ) {
                            Text(
                                text = subVal,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = if (compact4) 6.7.sp else 7.2.sp,
                                    lineHeight = 8.5.sp,
                                    letterSpacing = (-0.25).sp
                                ),
                                color = TextSecondary.copy(alpha = contentAlpha * 0.88f),
                                maxLines = 1
                            )
                            val trendColor = if (isUpTrend) {
                                if (rank == 2) KpiCyan else ProfitGreen
                            } else {
                                RankCoral
                            }
                            Icon(
                                imageVector = if (isUpTrend) {
                                    Icons.AutoMirrored.Filled.TrendingUp
                                } else {
                                    Icons.AutoMirrored.Filled.TrendingDown
                                },
                                contentDescription = if (isUpTrend) "Acima da média" else "Abaixo da média",
                                tint = trendColor.copy(alpha = contentAlpha),
                                modifier = Modifier
                                    .size(8.dp)
                                    .graphicsLayer {
                                        translationY = if (isUpTrend) trendBob * 0.4f else -trendBob * 0.4f
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}
