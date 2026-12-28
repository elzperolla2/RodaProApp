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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.network.WeatherConditionType
import com.example.data.local.JourneyStatus
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteTowersEmblem
import com.example.ui.sections.RadarUiState
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MetricHeroNumberStyle
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
internal fun HomeHeader(
    driverName: String,
    cityLabel: String,
    journeyStatus: JourneyStatus,
    unreadNotifications: Int,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "header_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "header_dot_alpha"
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
            RodaNorteTowersEmblem(size = 40.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Olá, $driverName",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    when (journeyStatus) {
                        JourneyStatus.ACTIVE -> {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(pulseAlpha)
                                    .background(ProfitGreen, CircleShape)
                            )
                            Text(
                                text = "Em turno • $cityLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ProfitGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        JourneyStatus.PAUSED -> {
                            Box(modifier = Modifier.size(7.dp).background(AlertAmber, CircleShape))
                            Text(
                                text = "Turno pausado • $cityLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AlertAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        else -> {
                            Text(
                                text = cityLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = CircleShape,
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.size(44.dp)
            ) {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifications > 0) {
                                Badge(containerColor = RodaYellow, contentColor = MidnightBg) {
                                    Text(unreadNotifications.toString())
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = "Notificações", tint = TextPrimary)
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = CardNavy,
                border = BorderStroke(1.2.dp, RodaYellow.copy(alpha = 0.65f)),
                modifier = Modifier.size(44.dp)
            ) {
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = "Configurações", tint = RodaYellow)
                }
            }
        }
    }
}

@Composable
internal fun HeroTodayPanelCard(
    uiState: HomeUiState,
    totalTodayWorkedMs: Long,
    onOpenMetrics: () -> Unit,
    onEditGoalClick: () -> Unit,
    onCostPerKmClick: () -> Unit = {}
) {
    val fin = uiState.financialSummary
    val netProfit = fin.coverage.realNetProfitBrl
    val dailyTarget = uiState.monthlyAnalytics?.adjustedDailyGoalTodayBrl ?: uiState.goalConfig.dailyGoalBrl
    val todayEarned = uiState.monthlyAnalytics?.todayEarnedBrl ?: fin.todayNetRideEarningsBrl
    val rawProgress = if (dailyTarget > 0.0) (todayEarned / dailyTarget).toFloat().coerceIn(0f, 1f) else 0f
    val animatedGoalProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "home_daily_goal_progress"
    )
    val goalPct = if (dailyTarget > 0.0) ((todayEarned / dailyTarget) * 100.0).toInt().coerceAtLeast(0) else 0

    val openJourney = uiState.currentOpenJourney
    val liveDistanceKm = maxOf(fin.todayDistanceKm, openJourney?.gpsDistanceKm ?: 0.0, uiState.liveGpsTelemetry.sessionGpsKm)
    val workedHours = totalTodayWorkedMs / 3_600_000.0
    val hasValidTime = totalTodayWorkedMs >= 60_000L
    val perKmToday = if (liveDistanceKm > 0.1) fin.todayNetRideEarningsBrl / liveDistanceKm else null
    val perHourToday = if (hasValidTime && fin.todayNetRideEarningsBrl > 0.0) fin.todayNetRideEarningsBrl / workedHours else null
    val avgPerRide = if (fin.todayRidesCount > 0) fin.todayNetRideEarningsBrl / fin.todayRidesCount else null
    val costPerKm = fin.coverage.accumulatedCostsBrl.coerceAtLeast(0.0) / liveDistanceKm.coerceAtLeast(0.1)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("home_financial_panel"),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.48f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = listOf(Color(0xFF191E48), CardNavy)))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                    Text("Cockpit de Hoje", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextSecondary)
                }
                if (hasValidTime) {
                    Surface(shape = RoundedCornerShape(50), color = RodaPurpleSubtle) {
                        Text(
                            text = formatShortDuration(totalTodayWorkedMs),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RodaPurple,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Faturamento bruto hoje (destaque grande)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("FATURAMENTO BRUTO HOJE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(
                    text = RodaFormatters.brl(fin.todayGrossRevenueBrl),
                    style = MetricHeroNumberStyle,
                    color = if (fin.todayGrossRevenueBrl > 0.0) RodaYellow else TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Líquido real: ${RodaFormatters.brl(netProfit)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            netProfit > 0.0 -> ProfitGreen
                            netProfit < 0.0 -> AlertRed
                            else -> TextSecondary
                        }
                    )
                    if (fin.todayExpensesBrl > 0.0) {
                        Text(
                            text = "• Gastos: -${RodaFormatters.brl(fin.todayExpensesBrl)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFF8A9B)
                        )
                    }
                }
            }

            // Resumo do dia — 4 destaques coloridos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    CockpitDayPill("Ganho/corrida", avgPerRide?.let { RodaFormatters.brl(it) } ?: "--", ProfitGreen)
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Custo/km leva ao grupo 1 (Meu carro e custos).
                    CockpitDayPill(
                        "Custo/km",
                        RodaFormatters.brl(costPerKm),
                        RodaYellow,
                        modifier = Modifier
                            .clickable { onCostPerKmClick() }
                            .testTag("home_cost_per_km_pill")
                    )
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    CockpitDayPill("Corridas", fin.todayRidesCount.toString(), TextPrimary)
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    CockpitDayPill("Lucro/h", perHourToday?.let { "${RodaFormatters.brl(it)}/h" } ?: "--", RodaPurple)
                }
            }

            // Grade de métricas detalhadas
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg.copy(alpha = 0.52f),
                border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.8f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CockpitMetricInline("Corridas", fin.todayRidesCount.toString(), TextPrimary, Alignment.Start, Modifier.weight(1f))
                        CockpitMetricInline("Km rodados", RodaFormatters.km(liveDistanceKm), Color(0xFF38BDF8), Alignment.CenterHorizontally, Modifier.weight(1f))
                    }
                    HorizontalDivider(color = BorderNavy.copy(alpha = 0.65f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CockpitMetricInline("Média R$/km", perKmToday?.let { RodaFormatters.brl(it) } ?: "--", ProfitGreen, Alignment.Start, Modifier.weight(1f))
                        CockpitMetricInline("Média R$/h", perHourToday?.let { "${RodaFormatters.brl(it)}/h" } ?: "--", ProfitGreen, Alignment.CenterHorizontally, Modifier.weight(1f))
                        CockpitMetricInline("Tempo ativo", if (hasValidTime) formatShortDuration(totalTodayWorkedMs) else "--", RodaPurple, Alignment.End, Modifier.weight(1f))
                    }
                }
            }

            val shortfall = (dailyTarget - todayEarned).coerceAtLeast(0.0)
            val barAccent = if (rawProgress >= 1f) ProfitGreen else RodaYellow
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenMetrics() }
                    .testTag("home_today_goal_strip"),
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, if (rawProgress >= 1f) ProfitGreen.copy(alpha = 0.55f) else BorderNavy)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = barAccent, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Meta: ${RodaFormatters.brl(todayEarned)} / ${RodaFormatters.brl(dailyTarget)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(50), color = barAccent.copy(alpha = 0.16f)) {
                                Text(
                                    text = "$goalPct%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = barAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "Editar",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RodaPurple,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onEditGoalClick() }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                        val cy = size.height / 2f
                        val barH = 7.dp.toPx()
                        drawRoundRect(color = BorderNavy, topLeft = Offset(0f, cy - barH / 2f), size = Size(size.width, barH), cornerRadius = CornerRadius(barH, barH))
                        if (animatedGoalProgress > 0f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(RodaPurple, RodaYellow, ProfitGreen)),
                                topLeft = Offset(0f, cy - barH / 2f),
                                size = Size((size.width * animatedGoalProgress).coerceAtLeast(barH), barH),
                                cornerRadius = CornerRadius(barH, barH)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = if (shortfall <= 0.0) "Meta do dia batida!" else "Faltam ${RodaFormatters.brl(shortfall)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (shortfall <= 0.0) ProfitGreen else TextMuted
                        )
                        Text(
                            text = "Ver métricas →",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF38BDF8)
                        )
                    }
                }
            }
        }
    }
}

/** Píldora de destaque do dia com ícone e valor em destaque. */
@Composable
private fun CockpitDayPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MidnightBg.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .border(BorderStroke(0.75.dp, accent.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = TextMuted,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CockpitMetricInline(
    label: String,
    value: String,
    color: Color,
    alignment: Alignment.Horizontal,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            textAlign = when (alignment) {
                Alignment.CenterHorizontally -> TextAlign.Center
                Alignment.End -> TextAlign.End
                else -> TextAlign.Start
            }
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun HomeWeatherMiniCard(
    radarState: RadarUiState,
    onOpenRadar: () -> Unit
) {
    val weather = radarState.weather
    val rainInsight = weather?.rainDemandInsight

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onOpenRadar() }
            .animateContentSize()
            .testTag("home_weather_mini_card"),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(
            1.dp,
            if (rainInsight?.hasUpcomingRain == true) AlertAmber.copy(alpha = 0.55f) else Color(0xFF38BDF8).copy(alpha = 0.32f)
        )
    ) {
        Row(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(Color(0xFF0E1D3D), CardNavy)))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (weather != null) {
                QuickActionIconBadge(icon = weatherMiniIcon(weather.currentCondition), tint = weatherMiniTint(weather.currentCondition), size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${weather.currentTempC.toInt()}°C",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "• ${radarState.activeCity}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF38BDF8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (rainInsight?.hasUpcomingRain == true) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = rainInsight.headline,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RodaYellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text("Alta Demanda", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = AlertAmber)
                        }
                    } else {
                        Text(
                            text = "${weather.currentDescription} • ${weather.humidityPct}% umid. • ${weather.windSpeedKmh.toInt()} km/h",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Abrir Radar", tint = Color(0xFF38BDF8))
            } else {
                QuickActionIconBadge(icon = Icons.Filled.Thunderstorm, tint = Color(0xFF38BDF8), size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Radar Clima & Eventos • ${radarState.activeCity}",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (radarState.isLoadingWeather) "Atualizando previsão..." else "Toque para ver chuva por hora e eventos",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                if (radarState.isLoadingWeather) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF38BDF8), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Abrir Radar", tint = Color(0xFF38BDF8))
                }
            }
        }
    }
}

@Composable
internal fun QuickActionsStrip(
    isEv: Boolean,
    onFuelClick: () -> Unit,
    onExpenseClick: () -> Unit,
    onRidesClick: () -> Unit,
    onMetricsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().testTag("home_quick_actions_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HomeQuickActionTile(
            icon = Icons.Filled.ReceiptLong,
            label = "+ Gasto",
            tint = Color(0xFFFF6B81),
            onClick = onExpenseClick,
            modifier = Modifier.weight(1f).testTag("home_quick_expense_button")
        )
        HomeQuickActionTile(
            icon = Icons.Filled.DirectionsCar,
            label = "Corridas",
            tint = Color(0xFF38BDF8),
            onClick = onRidesClick,
            modifier = Modifier.weight(1f).testTag("home_quick_rides_button")
        )
        HomeQuickActionTile(
            icon = Icons.AutoMirrored.Outlined.TrendingUp,
            label = "Métricas",
            tint = ProfitGreen,
            onClick = onMetricsClick,
            modifier = Modifier.weight(1f).testTag("home_quick_metrics_button")
        )
    }
}

@Composable
private fun HomeQuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 11.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickActionIconBadge(icon = icon, tint = tint, size = 36.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DailyExpensesSummaryCard(
    todayExpensesCount: Int,
    todayExpensesTotalBrl: Double,
    latestExpenseDescription: String?,
    onAddExpenseClick: () -> Unit,
    onViewAllClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onViewAllClick() }
            .testTag("home_expenses_card"),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, if (todayExpensesTotalBrl > 0.0) AlertRed.copy(alpha = 0.45f) else BorderNavy)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                QuickActionIconBadge(icon = Icons.Filled.ReceiptLong, tint = Color(0xFFFF6B81), size = 38.dp)
                Column {
                    Text(
                        text = if (todayExpensesCount > 0) "Gastos Hoje: -${RodaFormatters.brl(todayExpensesTotalBrl)}" else "Gastos Extras do Dia",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = if (todayExpensesCount > 0) "$todayExpensesCount item(ns) • ${latestExpenseDescription ?: "Despesa"}" else "Café, lanche, pneu, lavagem...",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = RodaYellow,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onAddExpenseClick() }.testTag("home_add_expense_quick_button")
            ) {
                Text(
                    text = "+ Gasto",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MidnightBg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }
    }
}

private fun weatherMiniIcon(type: WeatherConditionType): ImageVector = when (type) {
    WeatherConditionType.CLEAR -> Icons.Filled.WbSunny
    WeatherConditionType.PARTLY_CLOUDY -> Icons.Filled.WbCloudy
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> Icons.Filled.Cloud
    WeatherConditionType.DRIZZLE, WeatherConditionType.RAIN, WeatherConditionType.HEAVY_RAIN -> Icons.Filled.WaterDrop
    WeatherConditionType.THUNDERSTORM -> Icons.Filled.Thunderstorm
}

private fun weatherMiniTint(type: WeatherConditionType): Color = when (type) {
    WeatherConditionType.CLEAR -> RodaYellow
    WeatherConditionType.PARTLY_CLOUDY -> Color(0xFF93C5FD)
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> TextSecondary
    WeatherConditionType.DRIZZLE, WeatherConditionType.RAIN, WeatherConditionType.HEAVY_RAIN -> Color(0xFF38BDF8)
    WeatherConditionType.THUNDERSTORM -> RodaPurple
}

private fun formatShortDuration(millis: Long): String {
    val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
    val h = totalMinutes / 60L
    val m = totalMinutes % 60L
    return if (h > 0L) "${h}h ${m.toString().padStart(2, '0')}m" else "${m}min"
}
