package com.example.ui.home

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.SportsScore
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.domain.financial.FinancialEngine
import com.example.domain.financial.PercentageMath
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteTowersEmblem
import com.example.ui.components.tactilePress
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiAmber
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.KpiGold
import com.example.ui.theme.KpiIndigo
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.core.time.RodaTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.example.ui.components.AutoShrinkText

private val CockpitGlassTop = Color(0xFF182433)
private val CockpitGlassMid = Color(0xFF111A24)
private val CockpitGlassBottom = Color(0xFF0E141B)
private val GoldCardStart = Color(0xFF473715)
private val GoldCardMid = Color(0xFF2B2211)
private val GoldCardEnd = Color(0xFF1C170F)
private val GoldGlowBorder = Color(0xFFF3C84B)
private val RoseCardStart = Color(0xFF3E1C22)
private val RoseCardEnd = Color(0xFF1D1419)
private val GoldButtonStart = Color(0xFF5A4519)
private val GoldButtonEnd = Color(0xFF31250E)
private val RedButtonStart = Color(0xFFD6454D)
private val RedButtonEnd = Color(0xFF98252D)

@Composable
internal fun CockpitHeader(
    driverName: String,
    roleBadge: String?,
    cityLabel: String,
    journeyStatus: JourneyStatus,
    unreadNotifications: Int,
    onNotificationsClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val pulseTransition = rememberInfiniteTransition(label = "cockpit_header_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cockpit_dot_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = CircleShape,
                color = CardNavy,
                border = BorderStroke(1.5.dp, Color(0xFF2B3C4E)),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    RodaNorteTowersEmblem(size = 42.dp)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                val greeting = buildString {
                    append("Olá, ")
                    append(driverName.ifBlank { "Motorista" })
                    if (!roleBadge.isNullOrBlank()) {
                        append(" ($roleBadge)")
                    }
                }
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        letterSpacing = (-0.2).sp
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val (dotColor, statusText) = when (journeyStatus) {
                        JourneyStatus.ACTIVE -> ProfitGreen to "Em turno • $cityLabel"
                        JourneyStatus.PAUSED -> AlertAmber to "Pausado • $cityLabel"
                        else -> TextMuted to "Fora de turno • $cityLabel"
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(if (journeyStatus == JourneyStatus.ACTIVE) pulseAlpha else 1f)
                            .background(dotColor, CircleShape)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        ),
                        color = if (journeyStatus == JourneyStatus.ACTIVE) ProfitGreen else dotColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        val bellInteraction = remember { MutableInteractionSource() }
        Surface(
            shape = CircleShape,
            color = Color(0xFF141E28),
            border = BorderStroke(1.dp, Color(0xFF283848)),
            modifier = Modifier.tactilePress(bellInteraction, 0.92f)
        ) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNotificationsClick()
                },
                interactionSource = bellInteraction,
                modifier = Modifier.size(48.dp).testTag("home_notifications_button")
            ) {
                BadgedBox(
                    badge = {
                        if (unreadNotifications > 0) {
                            Badge(containerColor = AlertRed, contentColor = TextPrimary) {
                                Text(unreadNotifications.coerceAtMost(9).toString())
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = "Notificações e mural",
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CockpitHeroCard(
    uiState: HomeUiState,
    totalTodayWorkedMs: Long,
    onOpenMetrics: () -> Unit,
    onEditGoalClick: () -> Unit,
    onCostPerKmClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val fin = uiState.financialSummary
    val netProfit = fin.coverage.realNetProfitBrl
    val grossToday = fin.todayNetRideEarningsBrl
    val costsToday = fin.coverage.accumulatedCostsBrl.coerceAtLeast(0.0)
    val dailyTarget = (uiState.monthlyAnalytics?.adjustedDailyGoalTodayBrl ?: uiState.goalConfig.dailyGoalBrl)
        .coerceAtLeast(1.0)
    val todayEarned = if (uiState.useRealGoalMetrics) netProfit else grossToday
    val rawGoalProgress = (todayEarned / dailyTarget).toFloat().coerceIn(0f, 1f)
    val animatedGoalProgress by animateFloatAsState(
        targetValue = rawGoalProgress,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "cockpit_goal_bar"
    )
    val goalPct = PercentageMath.roundPercentInt(todayEarned, dailyTarget).coerceAtLeast(0)
    val remaining = (dailyTarget - todayEarned).coerceAtLeast(0.0)

    val openJourney = uiState.currentOpenJourney
    val liveDistanceKm = maxOf(
        fin.todayDistanceKm,
        openJourney?.gpsDistanceKm ?: 0.0,
        uiState.liveGpsTelemetry.sessionGpsKm
    )
    val workedHours = (totalTodayWorkedMs / 3_600_000.0).coerceAtLeast(0.0)
    val pacePerHour = if (workedHours >= 0.02 && grossToday > 0.0) {
        netProfit / workedHours
    } else 0.0
    val profitPerKm = if (liveDistanceKm > 0.1) netProfit / liveDistanceKm else 0.0
    val financialEngine = remember { FinancialEngine() }
    val configuredCostPerKm = remember(fin.vehicleIndicators, uiState.goalConfig, liveDistanceKm, costsToday) {
        financialEngine.resolveCostPerKm(fin.vehicleIndicators, uiState.goalConfig)
            .takeIf { it > 0.0 }
            ?: if (liveDistanceKm > 0.1) costsToday / liveDistanceKm else 0.0
    }

    val targetGrossPerKm = uiState.goalConfig.targetPerKmBrl.coerceAtLeast(1.50)
    val targetNetPerKm = (targetGrossPerKm - configuredCostPerKm).coerceAtLeast(0.50)
    val gaugeFraction = (profitPerKm / targetNetPerKm).toFloat().coerceIn(0f, 1f)
    val gaugePct = (gaugeFraction * 100f).roundToInt()
    val gaugeStatus = when {
        profitPerKm <= 0.0 && liveDistanceKm <= 0.1 -> "Pronto"
        profitPerKm >= targetNetPerKm -> "Ideal"
        profitPerKm >= targetNetPerKm * 0.7 -> "Bom"
        else -> "Atenção"
    }

    val heroInteraction = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(heroInteraction, 0.985f)
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .clickable(
                interactionSource = heroInteraction,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenMetrics()
                }
            )
            .testTag("home_financial_panel"),
        shape = RoundedCornerShape(24.dp),
        color = CardNavy,
        border = BorderStroke(
            width = 1.15.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF435568),
                    Color(0xFF253545),
                    GoldGlowBorder.copy(alpha = 0.34f)
                )
            )
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(CockpitGlassTop, CockpitGlassMid, CockpitGlassBottom)
                    )
                )
                .drawBehind {
                    // Warm golden ambient glow bleeding softly from the Meta Diária card
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                GoldGlowBorder.copy(alpha = 0.16f),
                                GoldGlowBorder.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.45f, size.height * 0.78f),
                            radius = size.width * 0.65f
                        ),
                        center = Offset(size.width * 0.45f, size.height * 0.78f),
                        radius = size.width * 0.65f
                    )
                }
                .padding(horizontal = 13.dp, vertical = 13.dp)
        ) {
            val isCompact = maxWidth < 365.dp
            val gaugeSize = if (isCompact) 128.dp else 144.dp
            val grossFontSize = if (isCompact) 22.sp else 26.sp
            val netFontSize = if (isCompact) 23.sp else 27.sp

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Header: Wallet + Cockpit de Hoje | Gold-bordered Custo/km pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = RodaYellow,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Cockpit de Hoje",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isCompact) 15.sp else 16.5.sp,
                                letterSpacing = (-0.2).sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val costInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF262012),
                        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .tactilePress(costInteraction, 0.94f)
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = costInteraction,
                                indication = null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCostPerKmClick()
                                }
                            )
                            .testTag("cockpit_cost_per_km_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = null,
                                tint = RodaYellow,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Custo/km: ${RodaFormatters.brl(configuredCostPerKm)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompact) 10.5.sp else 11.5.sp
                                ),
                                color = RodaYellow,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Split Row: Left (FATURAMENTO BRUTO + LÍQUIDO REAL) | Right (Radial Gauge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "FATURAMENTO BRUTO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                fontSize = 10.sp
                            ),
                            color = TextMuted,
                            maxLines = 1
                        )
                        Text(
                            text = RodaFormatters.brl(grossToday),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = grossFontSize,
                                letterSpacing = (-0.6).sp
                            ),
                            color = RodaYellow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "LÍQUIDO REAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                fontSize = 10.sp
                            ),
                            color = TextMuted,
                            maxLines = 1
                        )
                        Text(
                            text = RodaFormatters.brl(netProfit),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = netFontSize,
                                letterSpacing = (-0.6).sp
                            ),
                            color = if (netProfit >= 0.0) ProfitGreen else AlertRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AutoShrinkText(
                            text = "Custos: ${RodaFormatters.brl(costsToday)} • Ritmo: ${RodaFormatters.brl(pacePerHour)}/h",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = if (isCompact) 10.5.sp else 11.5.sp
                            ),
                            color = TextSecondary,
                            minFontSizeSp = 8f
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    ProfitPerKmGauge(
                        valueBrl = profitPerKm,
                        progress = gaugeFraction,
                        statusLabel = gaugeStatus,
                        percent = gaugePct,
                        compact = isCompact,
                        modifier = Modifier.size(gaugeSize)
                    )
                }

                // Warm Gold Translucent META DIÁRIA Card seamlessly glowing with Cockpit rim
                val editInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            // Outer soft amber halo around the Meta Diária border
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        GoldGlowBorder.copy(alpha = 0.24f),
                                        GoldGlowBorder.copy(alpha = 0.06f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                                    radius = size.width * 0.62f
                                ),
                                topLeft = Offset(-6.dp.toPx(), -4.dp.toPx()),
                                size = Size(size.width + 12.dp.toPx(), size.height + 10.dp.toPx()),
                                cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                            )
                        }
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 10.dp,
                                shape = RoundedCornerShape(18.dp),
                                ambientColor = GoldGlowBorder.copy(alpha = 0.55f),
                                spotColor = GoldGlowBorder.copy(alpha = 0.65f)
                            ),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            width = 1.4.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFBE082).copy(alpha = 0.85f),
                                    GoldGlowBorder.copy(alpha = 0.52f),
                                    Color(0xFFD69F29).copy(alpha = 0.68f)
                                )
                            )
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(GoldCardStart, GoldCardMid, GoldCardEnd)
                                    )
                                )
                                .drawBehind {
                                    // Top specular golden highlight inside card matching reference
                                    drawLine(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color(0xFFFFEBA1).copy(alpha = 0.38f),
                                                Color.Transparent
                                            )
                                        ),
                                        start = Offset(18.dp.toPx(), 1.dp.toPx()),
                                        end = Offset(size.width - 18.dp.toPx(), 1.dp.toPx()),
                                        strokeWidth = 1.5.dp.toPx()
                                    )
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                GoldGlowBorder.copy(alpha = 0.22f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.20f, 0f),
                                            radius = size.width * 0.48f
                                        ),
                                        center = Offset(size.width * 0.20f, 0f),
                                        radius = size.width * 0.48f
                                    )
                                }
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = RodaYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "META DIÁRIA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.7.sp,
                                        fontSize = 11.sp
                                    ),
                                    color = RodaYellow
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = RodaYellow.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.42f))
                            ) {
                                Text(
                                    text = "$goalPct% ATINGIDO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp
                                    ),
                                    color = RodaYellow,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = RodaFormatters.brl(todayEarned),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = if (isCompact) 18.sp else 20.sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "de ${RodaFormatters.brl(dailyTarget)}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp
                                    ),
                                    color = TextSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .tactilePress(editInteraction, 0.92f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        interactionSource = editInteraction,
                                        indication = null,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onEditGoalClick()
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("cockpit_edit_goal_button")
                            ) {
                                Text(
                                    text = "Editar",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = RodaYellow
                                )
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Editar meta",
                                    tint = RodaYellow,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        // Glowing Gold Gradient Bar with Tip Knob
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            val fillFrac = animatedGoalProgress.coerceIn(0.02f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF332D22))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFrac)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color(0xFFE09F24), RodaYellow)
                                        )
                                    )
                            )
                            val knobX = (maxWidth - 14.dp) * fillFrac
                            Box(
                                modifier = Modifier
                                    .padding(start = knobX.coerceAtLeast(0.dp))
                                    .size(14.dp)
                                    .shadow(elevation = 6.dp, shape = CircleShape, spotColor = RodaYellow)
                                    .background(RodaYellow, CircleShape)
                                    .padding(3.dp)
                                    .background(Color(0xFFFFF3C4), CircleShape)
                            )
                        }

                        Text(
                            text = if (remaining > 0.0) {
                                "Faltam ${RodaFormatters.brl(remaining)} para o objetivo do dia"
                            } else {
                                "Meta diária concluída! Excelente resultado."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (remaining > 0.0) TextSecondary else ProfitGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfitPerKmGauge(
    valueBrl: Double,
    progress: Float,
    statusLabel: String,
    percent: Int,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "gauge_sweep"
    )
    val startAngle = 140f
    val sweepAngle = 260f

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = (if (compact) 9.dp else 11.dp).toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Segmented dim background arc
            val segColors = listOf(AlertRed, Color(0xFFF29D38), RodaYellow, Color(0xFF7ED957), ProfitGreen)
            val gap = 3.5f
            val segSweep = (sweepAngle - gap * (segColors.size - 1)) / segColors.size
            segColors.forEachIndexed { idx, color ->
                drawArc(
                    color = color.copy(alpha = 0.30f),
                    startAngle = startAngle + idx * (segSweep + gap),
                    sweepAngle = segSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
            }

            // Active luminous arc
            val activeSweep = sweepAngle * animatedProgress.coerceAtLeast(0.06f)
            drawArc(
                brush = Brush.horizontalGradient(
                    colors = listOf(AlertRed, RodaYellow, ProfitGreen)
                ),
                startAngle = startAngle,
                sweepAngle = activeSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Glowing needle indicator
            val needleAngleRad = ((startAngle + sweepAngle * animatedProgress) * PI / 180.0)
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = (size.width - inset * 2f) / 2f
            drawLine(
                color = Color.White,
                start = Offset(
                    x = cx + ((radius - 13.dp.toPx()) * cos(needleAngleRad)).toFloat(),
                    y = cy + ((radius - 13.dp.toPx()) * sin(needleAngleRad)).toFloat()
                ),
                end = Offset(
                    x = cx + ((radius + 5.dp.toPx()) * cos(needleAngleRad)).toFloat(),
                    y = cy + ((radius + 5.dp.toPx()) * sin(needleAngleRad)).toFloat()
                ),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = if (compact) 16.dp else 20.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF102A22),
                border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.48f)),
                modifier = Modifier.size(if (compact) 26.dp else 30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = ProfitGreen,
                        modifier = Modifier.size(if (compact) 15.dp else 17.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = Color(0xFF0C241C),
                border = BorderStroke(1.2.dp, ProfitGreen.copy(alpha = 0.65f)),
                modifier = Modifier.shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(13.dp),
                    ambientColor = ProfitGreen.copy(alpha = 0.45f),
                    spotColor = ProfitGreen.copy(alpha = 0.55f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = if (compact) 9.dp else 11.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "LUCRO / KM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = RodaFormatters.brl(valueBrl),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (compact) 14.sp else 15.5.sp
                        ),
                        color = if (valueBrl >= 0.0) ProfitGreen else AlertRed,
                        maxLines = 1
                    )
                    Text(
                        text = "$statusLabel • $percent%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun CockpitKpiGridRow(
    ridesCount: Int,
    distanceKm: Double,
    activeWorkedMs: Long,
    avgPerHourBrl: Double,
    onRidesClick: () -> Unit,
    onMetricsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CockpitMiniKpiCard(
            label = "Corridas",
            value = "%02d".format(ridesCount),
            sublabel = "concluídas",
            icon = Icons.Outlined.SportsScore,
            accent = KpiIndigo,
            onClick = onRidesClick,
            modifier = Modifier.weight(1f)
        )
        CockpitMiniKpiCard(
            label = "Rodados",
            value = "%.1f km".format(Locale("pt", "BR"), distanceKm),
            sublabel = "via GPS",
            icon = Icons.Filled.Route,
            accent = KpiCyan,
            onClick = onMetricsClick,
            modifier = Modifier.weight(1f)
        )
        CockpitMiniKpiCard(
            label = "Tempo Ativo",
            value = formatCockpitDuration(activeWorkedMs),
            sublabel = "em trânsito",
            icon = Icons.Filled.AccessTime,
            accent = KpiAmber,
            onClick = onMetricsClick,
            modifier = Modifier.weight(1f)
        )
        CockpitMiniKpiCard(
            label = "R$ / Hora",
            value = RodaFormatters.brl(avgPerHourBrl),
            sublabel = "média",
            icon = Icons.Filled.MonetizationOn,
            accent = KpiGold,
            onClick = onMetricsClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CockpitMiniKpiCard(
    label: String,
    value: String,
    sublabel: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .tactilePress(interaction, 0.94f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, Color(0xFF233242))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.09f), Color(0xFF0E151E))
                    )
                )
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
                AutoShrinkText(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = TextSecondary,
                    minFontSizeSp = 7f,
                    modifier = Modifier.weight(1f)
                )
            }
            AutoShrinkText(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                ),
                color = accent,
                minFontSizeSp = 9f
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CockpitShiftStatusCard(
    status: JourneyStatus,
    openJourney: JourneyEntity?,
    activeElapsedMillis: Long,
    gpsKm: Double,
    manualKm: Double,
    onEditManualKmClick: () -> Unit,
    onStartShiftClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val startTimeText = openJourney?.let {
        RodaTime.formatTimeOnly(it.startedAtMillis)
    } ?: "--:--"
    val totalKm = (gpsKm + manualKm).coerceAtLeast(gpsKm)
    val pausedMs = openJourney?.totalPausedMillis ?: 0L
    val pauseLabel = if (pausedMs >= 60_000L) {
        "Pausa: ${formatCockpitDuration(pausedMs)}"
    } else "Sem pausas"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onHistoryClick)
            .testTag("home_journey_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, Color(0xFF283747))
    ) {
        if (status == JourneyStatus.ACTIVE || status == JourneyStatus.PAUSED) {
            val pillColor = if (status == JourneyStatus.ACTIVE) ProfitGreen else AlertAmber
            val pillLabel = if (status == JourneyStatus.ACTIVE) "TURNO ATIVO" else "TURNO PAUSADO"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFF141E29), Color(0xFF0E151E))))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONTROLE DO TURNO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontSize = 11.sp
                        ),
                        color = TextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = pillColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(pillColor, CircleShape)
                            )
                            Text(
                                text = pillLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.5.sp
                                ),
                                color = pillColor
                            )
                        }
                    }
                }

                // 2 side-by-side inner glass tiles matching reference
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Left Tile: Tempo de Turno
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF131D28),
                        border = BorderStroke(1.dp, Color(0xFF243444))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Tempo de Turno",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = TextSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = formatClockDuration(activeElapsedMillis),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp
                                ),
                                color = if (status == JourneyStatus.ACTIVE) ProfitGreen else AlertAmber,
                                maxLines = 1
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF1C2733),
                                border = BorderStroke(1.dp, Color(0xFF2D3E4F))
                            ) {
                                Text(
                                    text = "Início: $startTimeText • $pauseLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Right Tile: Distância Total
                    val manualInteraction = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF131D28),
                        border = BorderStroke(1.dp, Color(0xFF243444))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SatelliteAlt,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Distância Total",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = TextSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = "%.1f km".format(Locale("pt", "BR"), totalKm),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp
                                ),
                                color = KpiCyan,
                                maxLines = 1
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "GPS: +%.1f".format(Locale("pt", "BR"), gpsKm),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.8.sp),
                                    color = TextMuted,
                                    maxLines = 1
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF2B2313),
                                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.48f)),
                                    modifier = Modifier
                                        .tactilePress(manualInteraction, 0.92f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable(
                                            interactionSource = manualInteraction,
                                            indication = null,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onEditManualKmClick()
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "+%.1f".format(Locale("pt", "BR"), manualKm),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.8.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = RodaYellow,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Ajustar KM manual",
                                            tint = RodaYellow,
                                            modifier = Modifier.size(9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val startInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFF141E29), Color(0xFF0E151E))))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RodaYellow.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.35f)),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsCar,
                                contentDescription = null,
                                tint = RodaYellow,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Pronto para iniciar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Ative o turno para rastrear km e tempo",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = RodaYellow,
                    modifier = Modifier
                        .tactilePress(startInteraction, 0.94f)
                        .clip(RoundedCornerShape(50))
                        .clickable(
                            interactionSource = startInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStartShiftClick()
                            }
                        )
                        .testTag("start_journey_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = MidnightBg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Iniciar",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MidnightBg
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CockpitQuickActionsRow(
    maintenanceAlertCount: Int,
    onAddExpenseClick: () -> Unit,
    onOpenMaintenanceClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val expenseInteraction = remember { MutableInteractionSource() }
    val maintInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Rose-tinted Glass Card: Novo Gasto
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(60.dp)
                .tactilePress(expenseInteraction, 0.95f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = expenseInteraction,
                    indication = null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddExpenseClick()
                    }
                )
                .testTag("cockpit_add_expense_button"),
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(listOf(RoseCardStart, RoseCardEnd)))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = Color(0xFFFF7A80),
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Novo Gasto",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Gold-tinted Glass Card: Manutenções
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(60.dp)
                .tactilePress(maintInteraction, 0.95f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = maintInteraction,
                    indication = null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenMaintenanceClick()
                    }
                )
                .testTag("cockpit_maintenance_button"),
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(listOf(GoldCardStart, GoldCardEnd)))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(21.dp)
                )
                Column {
                    Text(
                        text = if (maintenanceAlertCount > 0) {
                            "Manutenções ($maintenanceAlertCount)"
                        } else {
                            "Manutenções"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Óleo, pneus, revisões",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun CockpitShiftControlsRow(
    status: JourneyStatus,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onFinishClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val isPaused = status == JourneyStatus.PAUSED
    val pauseInteraction = remember { MutableInteractionSource() }
    val finishInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .tactilePress(pauseInteraction, 0.95f)
                .clip(RoundedCornerShape(50))
                .clickable(
                    interactionSource = pauseInteraction,
                    indication = null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isPaused) onResumeClick() else onPauseClick()
                    }
                )
                .testTag(if (isPaused) "resume_journey_button" else "pause_journey_button"),
            shape = RoundedCornerShape(50),
            color = Color.Transparent,
            border = BorderStroke(
                1.2.dp,
                if (isPaused) ProfitGreen.copy(alpha = 0.7f) else RodaYellow.copy(alpha = 0.68f)
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (isPaused) {
                                listOf(Color(0xFF174534), Color(0xFF0E2A20))
                            } else {
                                listOf(GoldButtonStart, GoldButtonEnd)
                            }
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = null,
                        tint = if (isPaused) ProfitGreen else RodaYellow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isPaused) "Retomar Turno" else "Pausar Turno",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (isPaused) ProfitGreen else RodaYellow,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .tactilePress(finishInteraction, 0.95f)
                .clip(RoundedCornerShape(50))
                .clickable(
                    interactionSource = finishInteraction,
                    indication = null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onFinishClick()
                    }
                )
                .testTag("finish_journey_button"),
            shape = RoundedCornerShape(50),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color(0xFFFF7A80).copy(alpha = 0.45f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(RedButtonStart, RedButtonEnd))),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Encerrar Turno",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun formatClockDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSeconds / 3600L
    val m = (totalSeconds % 3600L) / 60L
    val s = totalSeconds % 60L
    return "%02d:%02d:%02d".format(h, m, s)
}

private fun formatCockpitDuration(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val h = totalMinutes / 60L
    val m = totalMinutes % 60L
    return if (h > 0L) "${h}h ${m.toString().padStart(2, '0')}m" else "${m}m"
}
