package com.example.ui.sections

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ExpenseCategory
import com.example.data.local.VehiclePropulsionType
import com.example.ui.components.GoalProgressDashboardCard
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.RodaScreenHeader
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

enum class FinanceSubTab(
    val label: String,
    val tag: String,
    val icon: ImageVector
) {
    AGENDA("Agenda", "finance_subtab_agenda", Icons.Filled.CalendarMonth),
    GASTOS("Gastos", "finance_subtab_gastos", Icons.Filled.ReceiptLong),
    METAS("Metas", "finance_subtab_metas", Icons.Filled.Flag)
}

/**
 * Aba Financeiro separada das Corridas, organizada em 3 sub-abas: Agenda, Gastos e Metas.
 */
@Composable
fun FinanceCalendarScreen(
    uiState: SectionsUiState,
    onSelectCalendarDay: (Int) -> Unit,
    onPreviousCalendarMonth: () -> Unit,
    onNextCalendarMonth: () -> Unit,
    onUpdateMonthlyGoalConfig: (Double, Int, Boolean) -> Unit,
    onPreviousCalendarDay: () -> Unit = {},
    onNextCalendarDay: () -> Unit = {},
    onSelectYesterday: () -> Unit = {},
    onSelectToday: () -> Unit = {},
    onRegisterExpense: (ExpenseCategory, Double, String) -> Unit = { _, _, _ -> },
    onDeleteExpense: (Long) -> Unit = {},
    onRegisterFueling: (Double, Double, Double?, String, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteFueling: (Long) -> Unit = {},
    onUpdateFullGoalConfig: (Double, Int, Boolean, Double, Double) -> Unit = { m, d, c, _, _ ->
        onUpdateMonthlyGoalConfig(m, d, c)
    },
    onNavigateBack: (() -> Unit)? = null,
    onCorrectJourneyOdometer: (Long, Double, Double) -> Unit = { _, _, _ -> }
) {
    val report = uiState.calendarReport
    val monthly = uiState.monthlyAnalytics
    val config = uiState.overlayRobotConfig
    var selectedSubTab by rememberSaveable { mutableStateOf(FinanceSubTab.AGENDA) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("finance_calendar_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho limpo: Financeiro (sem seletor BRUTO | REAL)
        item {
            RodaScreenHeader(
                title = "Financeiro",
                subtitle = "Agenda, gastos operacionais e metas",
                icon = Icons.Filled.AccountBalanceWallet,
                iconTint = RodaYellow,
                onNavigateBack = onNavigateBack,
                backButtonTag = "finance_calendar_back_button"
            )
        }

        // Sub-abas: Agenda | Gastos | Metas
        item {
            FinanceSubTabBar(
                selected = selectedSubTab,
                expensesCount = uiState.expenses.size + uiState.fuelings.size,
                onSelect = { selectedSubTab = it }
            )
        }

        when (selectedSubTab) {
            FinanceSubTab.AGENDA -> {
                if (report != null) {
                    item {
                        val monthGrossBrl = if (report.totalMonthGrossBrl > 0.0) {
                            report.totalMonthGrossBrl
                        } else {
                            report.days.sumOf { it.grossRevenueBrl }.takeIf { it > 0.0 } ?: report.totalMonthSelectedBrl
                        }
                        val monthRealNetBrl = if (report.totalMonthRealNetBrl != 0.0) {
                            report.totalMonthRealNetBrl
                        } else {
                            report.days.sumOf { it.realNetProfitBrl }.takeIf { it != 0.0 } ?: report.totalMonthSelectedBrl
                        }
                        val monthGoal = config.monthlyGoalBrl.coerceAtLeast(1.0)
                        val progressTarget = (monthGrossBrl / monthGoal).toFloat().coerceIn(0f, 1f)
                        val animatedProgress by animateFloatAsState(
                            targetValue = progressTarget,
                            animationSpec = tween(700, easing = FastOutSlowInEasing),
                            label = "finance_month_progress"
                        )

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CardNavy,
                            border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("finance_billing_hero_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(Brush.verticalGradient(listOf(Color(0xFF1A1F46), CardNavy)))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "FATURAMENTO BRUTO • ${report.monthTitle.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RodaYellow
                                        )
                                        Text(
                                            text = RodaFormatters.brl(monthGrossBrl),
                                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (monthGrossBrl > 0.0) RodaYellow else TextPrimary
                                        )
                                        Text(
                                            text = "Saldo líquido real: ${RodaFormatters.brl(monthRealNetBrl)}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (monthRealNetBrl >= 0.0) ProfitGreen else AlertRed
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MidnightBg,
                                        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.4f))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalAlignment = Alignment.End
                                        ) {
                                            Text("Meta", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                            Text(
                                                text = "${(progressTarget * 100f).toInt()}%",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (progressTarget >= 1f) ProfitGreen else RodaYellow
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MidnightBg)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animatedProgress)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Brush.horizontalGradient(listOf(RodaPurple, RodaYellow, ProfitGreen)))
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BillingMiniKpi(
                                        icon = Icons.Filled.AccountBalanceWallet,
                                        label = "Dias ativos",
                                        value = "${report.workedDaysCount} (${report.goalMetDaysCount} meta)",
                                        accent = ProfitGreen,
                                        modifier = Modifier.weight(1f)
                                    )
                                    BillingMiniKpi(
                                        icon = Icons.Filled.TrendingUp,
                                        label = "Corridas / Km",
                                        value = "${report.totalMonthRides} • ${"%.0f".format(report.totalMonthDistanceKm)}km",
                                        accent = Color(0xFF38BDF8),
                                        modifier = Modifier.weight(1f)
                                    )
                                    BillingMiniKpi(
                                        icon = Icons.Filled.EmojiEvents,
                                        label = "Melhor dia",
                                        value = report.bestDayOfMonth?.let { "Dia $it" } ?: "--",
                                        accent = RodaYellow,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        PerformanceCalendarSection(
                            report = report,
                            selectedDayOfMonth = uiState.selectedCalendarDay,
                            monthOffset = uiState.calendarMonthOffset,
                            isRealMode = true,
                            preferGrossPrimary = true,
                            onSelectDay = onSelectCalendarDay,
                            onPreviousMonth = onPreviousCalendarMonth,
                            onNextMonth = onNextCalendarMonth,
                            onPreviousDay = onPreviousCalendarDay,
                            onNextDay = onNextCalendarDay,
                            onSelectYesterday = onSelectYesterday,
                            onSelectToday = onSelectToday,
                            onCorrectJourneyOdometer = onCorrectJourneyOdometer
                        )
                    }
                } else {
                    item {
                        RodaNorteCard {
                            Text(
                                text = "Carregando financeiro e calendário...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            FinanceSubTab.GASTOS -> {
                item {
                    AnimatedContent(
                        targetState = Unit,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "finance_gastos_anim"
                    ) {
                        FinanceGastosSection(
                            expenses = uiState.expenses,
                            onRegisterExpense = onRegisterExpense,
                            onDeleteExpense = onDeleteExpense,
                            fuelings = uiState.fuelings,
                            isElectricVehicle = uiState.vehicleIndicators.propulsionType == VehiclePropulsionType.ELECTRIC,
                            defaultOdometerKm = uiState.vehicleProfile?.currentOdometerKm?.takeIf { it > 0.0 },
                            onRegisterFueling = onRegisterFueling,
                            onDeleteFueling = onDeleteFueling,
                            onGoToMetas = { selectedSubTab = FinanceSubTab.METAS }
                        )
                    }
                }
            }

            FinanceSubTab.METAS -> {
                if (monthly != null) {
                    item {
                        GoalProgressDashboardCard(
                            analytics = monthly,
                            isRealMode = true,
                            defaultExpandedDetails = true,
                            onEditGoalClick = {}
                        )
                    }
                }
                item {
                    FinanceMetasConfigSection(
                        config = config,
                        onUpdateFullGoalConfig = onUpdateFullGoalConfig
                    )
                }
            }
        }
    }
}

@Composable
private fun FinanceSubTabBar(
    selected: FinanceSubTab,
    expensesCount: Int,
    onSelect: (FinanceSubTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = NightNavy,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("finance_subtabs_row")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            FinanceSubTab.entries.forEach { tab ->
                val active = selected == tab
                val bg by animateColorAsState(
                    targetValue = if (active) RodaYellow else Color.Transparent,
                    animationSpec = tween(200),
                    label = "fin_tab_bg_${tab.name}"
                )
                val fg by animateColorAsState(
                    targetValue = if (active) MidnightBg else TextMuted,
                    animationSpec = tween(200),
                    label = "fin_tab_fg_${tab.name}"
                )
                val labelText = if (tab == FinanceSubTab.GASTOS && expensesCount > 0) {
                    "Gastos ($expensesCount)"
                } else {
                    tab.label
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .clickable { onSelect(tab) }
                        .padding(horizontal = 8.dp)
                        .testTag(tab.tag),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = " $labelText",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                        ),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BillingMiniKpi(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, BorderNavy),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}
