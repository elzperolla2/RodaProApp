package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.financial.CalendarDayStatus
import com.example.domain.financial.CalendarDaySummary
import com.example.domain.financial.FuelingMath
import com.example.domain.financial.MonthCalendarReport
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteTowersEmblem
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import java.util.Calendar
import kotlin.math.roundToInt

// Tokens do design system (antes hex duplicados).
private val FinBg = MidnightBg
private val FinCard = CardNavy
private val FinBorder = BorderNavy
private val FinYellow = RodaYellow
private val FinGreen = ProfitGreen
private val FinAmber = AlertAmber
private val FinRed = AlertRed
private val FinTextSecondary = TextMuted

enum class FinanceSubTab(val label: String, val tag: String, val icon: ImageVector) {
    AGENDA("Agenda", "finance_subtab_agenda", Icons.Filled.CalendarMonth),
    GASTOS("Gastos", "finance_subtab_gastos", Icons.Filled.ReceiptLong),
    METAS("Metas", "finance_subtab_metas", Icons.Filled.Flag)
}

private enum class ExpenseQuickCategory(
    val label: String,
    val icon: ImageVector,
    val expenseCategory: ExpenseCategory?
) {
    FUEL("Combustível / EV", Icons.Filled.LocalGasStation, null),
    CAFE("Café / Lanche", Icons.Filled.LocalCafe, ExpenseCategory.CAFE_LANCHE),
    WASH("Lavagem / Água", Icons.Filled.LocalCarWash, ExpenseCategory.AGUA_LAVAGEM),
    MAINTENANCE("Manutenção", Icons.Filled.Build, ExpenseCategory.MANUTENCAO),
    TIRES("Pneus / Borrach.", Icons.Filled.TireRepair, ExpenseCategory.PNEUS),
    TOLL("Pedágio / Outros", Icons.Filled.Toll, ExpenseCategory.PEDAGIO_ESTAC)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceCalendarScreen(
    uiState: SectionsUiState,
    snackbarHostState: SnackbarHostState,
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
    onClearFeedback: () -> Unit = {},
    onUpdateFullGoalConfig: (Double, Int, Boolean, Double, Double) -> Unit = { m, d, c, _, _ ->
        onUpdateMonthlyGoalConfig(m, d, c)
    },
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToSettings: () -> Unit = {},
    onCorrectJourneyOdometer: (Long, Double, Double) -> Unit = { _, _, _ -> }
) {
    val config = uiState.overlayRobotConfig
    var selectedTab by rememberSaveable { mutableStateOf(FinanceSubTab.AGENDA) }
    var showGoalSheet by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    Scaffold(
        containerColor = FinBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { FinanceTopBar() }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            FinanceSegmentedTabs(
                selected = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("finance_calendar_screen"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    FinanceSubTab.AGENDA -> {
                        val report = uiState.calendarReport
                        if (report == null) {
                            item { FinanceLoadingCard("Carregando agenda financeira...") }
                        } else {
                            item { AgendaHeroCard(report = report, config = config) }
                            item {
                                AgendaCalendarCard(
                                    report = report,
                                    selectedDayOfMonth = uiState.selectedCalendarDay,
                                    monthOffset = uiState.calendarMonthOffset,
                                    onSelectDay = onSelectCalendarDay,
                                    onPreviousMonth = onPreviousCalendarMonth,
                                    onNextMonth = onNextCalendarMonth,
                                    onSelectYesterday = onSelectYesterday,
                                    onSelectToday = onSelectToday
                                )
                            }
                            item {
                                AgendaDayReportCard(
                                    day = report.days.firstOrNull {
                                        it.dayOfMonth == uiState.selectedCalendarDay
                                    } ?: report.days.firstOrNull()
                                )
                            }
                        }
                    }

                    FinanceSubTab.GASTOS -> {
                        item {
                            FinanceExpensesTab(
                                expenses = uiState.expenses,
                                fuelings = uiState.fuelings,
                                isElectricVehicle = uiState.vehicleIndicators.propulsionType ==
                                    VehiclePropulsionType.ELECTRIC,
                                referenceFuelPriceBrl = config.referenceFuelPriceBrl,
                                defaultOdometerKm = uiState.vehicleProfile?.currentOdometerKm
                                    ?.takeIf { it > 0.0 },
                                onRegisterExpense = onRegisterExpense,
                                onRegisterFueling = onRegisterFueling,
                                onDeleteExpense = onDeleteExpense,
                                onDeleteFueling = onDeleteFueling
                            )
                        }
                    }

                    FinanceSubTab.METAS -> {
                        item {
                            FinanceGoalsTab(
                                analytics = uiState.monthlyAnalytics,
                                config = config,
                                onEditGoal = { showGoalSheet = true }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGoalSheet) {
        GoalAdjustSheet(
            config = config,
            analytics = uiState.monthlyAnalytics,
            sheetState = sheetState,
            onDismiss = { showGoalSheet = false },
            onSave = { monthly, days, carryover ->
                onUpdateFullGoalConfig(
                    monthly,
                    days,
                    carryover,
                    config.targetPerKmBrl,
                    config.targetPerHourBrl
                )
                showGoalSheet = false
            },
            onNavigateToSettings = {
                showGoalSheet = false
                onNavigateToSettings()
            }
        )
    }
}

@Composable
private fun FinanceTopBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RodaNorteTowersEmblem(size = 38.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Financeiro",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            ),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FinanceSegmentedTabs(
    selected: FinanceSubTab,
    onSelect: (FinanceSubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = FinCard,
        border = BorderStroke(1.dp, FinBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("finance_subtabs_row")
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FinanceSubTab.entries.forEach { tab ->
                val active = selected == tab
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) FinYellow else Color.Transparent)
                        .clickable { onSelect(tab) }
                        .testTag(tab.tag),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (active) FinBg else FinTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (active) FinBg else Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// =========================================================================
// AGENDA
// =========================================================================

@Composable
private fun AgendaHeroCard(
    report: MonthCalendarReport,
    config: RideEvaluationConfig
) {
    val monthGross = report.totalMonthGrossBrl.takeIf { it > 0.0 }
        ?: report.days.sumOf { it.grossRevenueBrl }
    val monthNet = report.totalMonthRealNetBrl.takeIf { it != 0.0 }
        ?: report.days.sumOf { it.realNetProfitBrl }
    val goal = config.monthlyGoalBrl.coerceAtLeast(1.0)
    val progress = (monthGross / goal).toFloat().coerceIn(0f, 1f)

    FinanceCard(testTag = "finance_billing_hero_card", contentPadding = 10.dp, spacing = 6.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FATURAMENTO BRUTO • ${report.monthTitle.uppercase()}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FinTextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = FinBorder,
                modifier = Modifier.testTag("finance_hero_goal_badge")
            ) {
                Text(
                    text = "Meta ${(progress * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = FinYellow,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Text(
            text = RodaFormatters.brl(monthGross),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = "Saldo líquido real: ${RodaFormatters.brl(monthNet)}",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (monthNet >= 0.0) FinGreen else FinRed,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(FinBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (progress >= 1f) FinGreen else FinYellow)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FinanceMiniKpi(
                icon = Icons.Filled.CalendarMonth,
                label = "Dias ativos",
                value = "${report.workedDaysCount} (${report.goalMetDaysCount} meta)",
                modifier = Modifier.weight(1f)
            )
            FinanceMiniKpi(
                icon = Icons.Filled.Route,
                label = "Corridas • Km",
                value = "${report.totalMonthRides} • ${financeKm(report.totalMonthDistanceKm)}",
                modifier = Modifier.weight(1f)
            )
            FinanceMiniKpi(
                icon = Icons.Filled.EmojiEvents,
                label = "Melhor dia",
                value = report.bestDayOfMonth?.let { "Dia $it" } ?: "--",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FinanceMiniKpi(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FinBg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = FinTextSecondary,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = FinTextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AgendaCalendarCard(
    report: MonthCalendarReport,
    selectedDayOfMonth: Int,
    monthOffset: Int,
    onSelectDay: (Int) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectYesterday: () -> Unit,
    onSelectToday: () -> Unit
) {
    FinanceCard(
        testTag = "finance_agenda_calendar_card",
        contentPadding = 10.dp,
        spacing = 6.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier.size(40.dp).testTag("finance_calendar_prev_month")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Mês anterior",
                    tint = FinYellow
                )
            }
            Text(
                text = report.monthTitle,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(
                onClick = onNextMonth,
                enabled = monthOffset < 0,
                modifier = Modifier.size(40.dp).testTag("finance_calendar_next_month")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Próximo mês",
                    tint = if (monthOffset < 0) FinYellow else FinTextSecondary.copy(alpha = 0.35f)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            FinanceQuickPill(
                label = "Ontem",
                onClick = onSelectYesterday,
                testTag = "finance_calendar_yesterday"
            )
            Spacer(modifier = Modifier.width(4.dp))
            FinanceQuickPill(
                label = "Hoje",
                active = true,
                onClick = onSelectToday,
                testTag = "finance_calendar_today"
            )
        }

        val weekLabels = listOf("D", "S", "T", "Q", "Q", "S", "S")
        Row(modifier = Modifier.fillMaxWidth()) {
            weekLabels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FinTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val slots: List<CalendarDaySummary?> =
            List(report.firstDaySundayOffset) { null } + report.days
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            slots.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (col in 0 until 7) {
                        val day = week.getOrNull(col)
                        if (day == null) {
                            Spacer(modifier = Modifier.weight(1f).height(36.dp))
                        } else {
                            AgendaDayCell(
                                day = day,
                                selected = day.dayOfMonth == selectedDayOfMonth,
                                onClick = { onSelectDay(day.dayOfMonth) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FinanceLegendDot("Meta", FinGreen)
            FinanceLegendDot("Parcial", FinAmber)
            FinanceLegendDot("Negativo", FinRed)
        }
    }
}

@Composable
private fun AgendaDayCell(
    day: CalendarDaySummary,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = when (day.status) {
        CalendarDayStatus.GOAL_MET -> FinGreen
        CalendarDayStatus.PARTIAL -> FinAmber
        CalendarDayStatus.NEGATIVE -> FinRed
        CalendarDayStatus.NONE -> Color.Transparent
    }
    val shape = RoundedCornerShape(10.dp)
    Surface(
        shape = shape,
        color = if (tint == Color.Transparent) FinBg else tint.copy(alpha = 0.14f),
        border = if (day.isToday) BorderStroke(1.5.dp, FinYellow) else null,
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("finance_calendar_day_${day.dayOfMonth}")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (day.isToday || selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (day.isFuture) FinTextSecondary.copy(alpha = 0.55f) else Color.White,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun FinanceQuickPill(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    active: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) FinYellow else FinBg,
        border = if (active) null else BorderStroke(1.dp, FinBorder),
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (active) FinBg else Color.White,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun FinanceLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = FinTextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun AgendaDayReportCard(day: CalendarDaySummary?) {
    FinanceCard(testTag = "finance_agenda_day_report", contentPadding = 12.dp, spacing = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Relatório de Hoje",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = day?.fullDateLabel.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = FinTextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = FinBg,
                border = BorderStroke(1.dp, FinBorder)
            ) {
                Text(
                    text = if (day == null || day.ridesCount == 0) {
                        "Sem registros"
                    } else {
                        "${day.ridesCount} corrida(s)"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = FinTextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (day == null || day.ridesCount == 0) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = FinBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsCar,
                        contentDescription = null,
                        tint = FinTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Nenhuma corrida registrada neste dia.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FinTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Bruto ${RodaFormatters.brl(day.grossRevenueBrl)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = FinTextSecondary,
                    maxLines = 1
                )
                Text(
                    text = "Lucro ${RodaFormatters.brl(day.realNetProfitBrl)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (day.realNetProfitBrl >= 0) FinGreen else FinRed,
                    maxLines = 1
                )
            }
            day.rides.take(5).forEach { ride ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ride.platform,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = RodaFormatters.brl(ride.grossAmount),
                        style = MaterialTheme.typography.labelSmall,
                        color = FinGreen,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

// =========================================================================
// GASTOS
// =========================================================================

@Composable
private fun FinanceExpensesTab(
    expenses: List<ExpenseEntity>,
    fuelings: List<FuelingEntity>,
    isElectricVehicle: Boolean,
    referenceFuelPriceBrl: Double,
    defaultOdometerKm: Double?,
    onRegisterExpense: (ExpenseCategory, Double, String) -> Unit,
    onRegisterFueling: (Double, Double, Double?, String, String, Boolean) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onDeleteFueling: (Long) -> Unit
) {
    var selectedCategory by rememberSaveable { mutableStateOf(ExpenseQuickCategory.CAFE) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var descriptionInput by rememberSaveable { mutableStateOf("") }
    var litersInput by rememberSaveable { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val summary = remember(expenses, fuelings) {
        financeExpenseSummary(expenses, fuelings)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FinanceCard(testTag = "finance_gastos_summary_card") {
            Text(
                text = "RESUMO DE GASTOS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FinTextSecondary,
                maxLines = 1,
                softWrap = false
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FinanceExpenseTile("Hoje", summary.todayBrl, Modifier.weight(1f))
                FinanceExpenseTile("7 Dias", summary.weekBrl, Modifier.weight(1f))
                FinanceExpenseTile("No mês", summary.monthBrl, Modifier.weight(1f))
            }
        }

        FinanceCard(testTag = "finance_gastos_form_card") {
            Text(
                text = "Novo Gasto",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )

            ExpenseQuickCategory.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { category ->
                        ExpenseCategoryButton(
                            category = category,
                            selected = selectedCategory == category,
                            onClick = {
                                selectedCategory = category
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (selectedCategory == ExpenseQuickCategory.FUEL) {
                OutlinedTextField(
                    value = litersInput,
                    onValueChange = { litersInput = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                    label = {
                        Text(
                            text = if (isElectricVehicle) {
                                "kWh recarregados"
                            } else {
                                "Litros (opcional)"
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = financeFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("finance_expense_liters_input")
                )
                Text(
                    text = if (isElectricVehicle) {
                        "Informe quantos kWh foram recarregados para lançar a recarga."
                    } else {
                        "Sem os litros, a quantidade é estimada pela média de " +
                            "R$ ${"%.2f".format(referenceFuelPriceBrl).replace('.', ',')}/L."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = FinTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("20", "50", "100", "150").forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (amountInput == preset) FinYellow else FinBg,
                        border = if (amountInput == preset) null else BorderStroke(1.dp, FinBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                amountInput = preset
                                validationError = null
                            }
                            .testTag("finance_expense_preset_$preset")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "R$ $preset",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (amountInput == preset) FinBg else FinYellow,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        validationError = null
                    },
                    label = {
                        Text(
                            text = "Valor (R$)",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = financeFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("finance_expense_amount_input")
                )
                OutlinedTextField(
                    value = descriptionInput,
                    onValueChange = { descriptionInput = it },
                    label = {
                        Text(
                            text = "Descrição",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = financeFieldColors(),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(56.dp)
                        .testTag("finance_expense_desc_input")
                )
            }

            validationError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = FinRed,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = {
                    val amount = amountInput.replace(',', '.').toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        validationError = "Informe um valor maior que zero."
                        return@Button
                    }
                    if (selectedCategory == ExpenseQuickCategory.FUEL) {
                        val typedQuantity = litersInput.replace(',', '.').toDoubleOrNull()
                        // Quantidade digitada ou, para combustível, estimada pela
                        // referência de R$/L já configurada no app (a mesma do
                        // custo por km). Recarga elétrica exige os kWh.
                        val quantity = FuelingMath.resolveAmount(
                            typedAmount = typedQuantity,
                            totalPaidBrl = amount,
                            referenceUnitPriceBrl = referenceFuelPriceBrl,
                            isElectric = isElectricVehicle
                        )
                        if (quantity == null || quantity <= 0.0) {
                            validationError = if (isElectricVehicle) {
                                "Informe os kWh recarregados."
                            } else {
                                "Informe os litros abastecidos."
                            }
                            return@Button
                        }
                        onRegisterFueling(
                            quantity,
                            amount,
                            defaultOdometerKm,
                            if (isElectricVehicle) "Energia Elétrica" else "Gasolina Comum",
                            descriptionInput.trim(),
                            isElectricVehicle
                        )
                        litersInput = ""
                    } else {
                        val category = selectedCategory.expenseCategory ?: ExpenseCategory.OUTROS
                        onRegisterExpense(category, amount, descriptionInput.trim())
                    }
                    amountInput = ""
                    descriptionInput = ""
                    validationError = null
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FinYellow,
                    contentColor = FinBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("finance_expense_save_button")
            ) {
                Text(
                    text = "+ Salvar Gasto",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val history = remember(expenses, fuelings) { financeExpenseHistory(expenses, fuelings) }
        FinanceCard(testTag = "finance_gastos_history_card") {
            Text(
                text = "Histórico (${history.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
            if (history.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FinBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = FinTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Nenhum gasto lançado neste mês.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FinTextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                history.take(10).forEach { item ->
                    FinanceExpenseHistoryRow(
                        item = item,
                        onDelete = {
                            if (item.isFueling) {
                                onDeleteFueling(item.id)
                            } else {
                                onDeleteExpense(item.id)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FinanceExpenseTile(label: String, value: Double, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FinBg,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = FinTextSecondary,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = RodaFormatters.brl(value),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FinRed,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExpenseCategoryButton(
    category: ExpenseQuickCategory,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) FinYellow else FinBg,
        border = if (selected) null else BorderStroke(1.dp, FinBorder),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("finance_expense_cat_${category.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = if (selected) FinBg else FinTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = category.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) FinBg else Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class FinanceExpenseHistoryItem(
    val id: Long,
    val title: String,
    val subtitle: String,
    val amountBrl: Double,
    val timestampMillis: Long,
    val isFueling: Boolean
)

@Composable
private fun FinanceExpenseHistoryRow(
    item: FinanceExpenseHistoryItem,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${item.subtitle} • ${financeShortDate(item.timestampMillis)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = FinTextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "- ${RodaFormatters.brl(item.amountBrl)}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = FinRed,
            maxLines = 1,
            softWrap = false
        )
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp).testTag("finance_expense_delete_${item.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Remover gasto",
                tint = FinTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private data class FinanceExpenseSummary(
    val todayBrl: Double,
    val weekBrl: Double,
    val monthBrl: Double
)

private fun financeExpenseSummary(
    expenses: List<ExpenseEntity>,
    fuelings: List<FuelingEntity>
): FinanceExpenseSummary {
    val now = System.currentTimeMillis()
    val todayStart = financeStartOfDay(now)
    val weekStart = todayStart - 6L * 86_400_000L
    val monthStart = financeStartOfMonth(now)

    val today = expenses.filter { it.timestampMillis >= todayStart }.sumOf { it.amountBrl } +
        fuelings.filter { it.timestampMillis >= todayStart }.sumOf { it.totalPaid }
    val week = expenses.filter { it.timestampMillis >= weekStart }.sumOf { it.amountBrl } +
        fuelings.filter { it.timestampMillis >= weekStart }.sumOf { it.totalPaid }
    val month = expenses.filter { it.timestampMillis >= monthStart }.sumOf { it.amountBrl } +
        fuelings.filter { it.timestampMillis >= monthStart }.sumOf { it.totalPaid }
    return FinanceExpenseSummary(today, week, month)
}

private fun financeExpenseHistory(
    expenses: List<ExpenseEntity>,
    fuelings: List<FuelingEntity>
): List<FinanceExpenseHistoryItem> {
    val monthStart = financeStartOfMonth(System.currentTimeMillis())
    val expenseItems = expenses
        .filter { it.timestampMillis >= monthStart }
        .map { expense ->
            val category = runCatching { ExpenseCategory.valueOf(expense.category) }
                .getOrDefault(ExpenseCategory.OUTROS)
            FinanceExpenseHistoryItem(
                id = expense.id,
                title = category.displayName,
                subtitle = expense.description.trim().takeIf {
                    it.isNotBlank() && !it.equals(category.displayName, ignoreCase = true)
                } ?: "Despesa",
                amountBrl = expense.amountBrl,
                timestampMillis = expense.timestampMillis,
                isFueling = false
            )
        }
    val fuelingItems = fuelings
        .filter { it.timestampMillis >= monthStart }
        .map { fueling ->
            FinanceExpenseHistoryItem(
                id = fueling.id,
                title = if (fueling.isElectricCharge) "Recarga EV" else "Combustível",
                subtitle = fueling.stationName.ifBlank {
                    "${financeDecimal(fueling.liters, 1)} ${if (fueling.isElectricCharge) "kWh" else "L"}"
                },
                amountBrl = fueling.totalPaid,
                timestampMillis = fueling.timestampMillis,
                isFueling = true
            )
        }
    return (expenseItems + fuelingItems).sortedByDescending { it.timestampMillis }
}

// =========================================================================
// METAS
// =========================================================================

@Composable
private fun FinanceGoalsTab(
    analytics: MonthlyGoalAnalytics?,
    config: RideEvaluationConfig,
    onEditGoal: () -> Unit
) {
    val todayTarget = analytics?.adjustedDailyGoalTodayBrl
        ?: (config.monthlyGoalBrl / config.plannedWorkDaysPerMonth.coerceAtLeast(1))
    val todayEarned = analytics?.todayEarnedBrl ?: 0.0
    val baseDaily = analytics?.baseDailyGoalBrl ?: todayTarget
    val adjustment = todayTarget - baseDaily
    val todayPercent = if (todayTarget > 0.0) (todayEarned / todayTarget).toFloat().coerceIn(0f, 1f) else 0f
    val monthGoal = analytics?.monthlyGoalBrl ?: config.monthlyGoalBrl
    val monthEarned = analytics?.monthEarnedGrossBrl ?: 0.0
    val monthPercent = if (monthGoal > 0.0) (monthEarned / monthGoal).toFloat().coerceIn(0f, 1f) else 0f
    val plannedDays = analytics?.plannedWorkDaysPerMonth
        ?: config.plannedWorkDaysPerMonth.coerceIn(1, 31)
    val workedDays = analytics?.workedDaysCount ?: 0
    val remainingDays = analytics?.remainingWorkDaysIncludingToday
        ?: (plannedDays - workedDays).coerceAtLeast(1)
    val projection = analytics?.projectedMonthEndBrl ?: 0.0
    val dailyAverage = analytics?.currentDailyAverageBrl ?: 0.0
    val nextDaysGoal = analytics?.projectedNextDaysGoalBrl ?: todayTarget
    val nextDaysCount = (remainingDays - 1).coerceAtLeast(0)
    val paceLabel = analytics?.paceStatus?.label ?: "Atenção"
    val paceColor = when (analytics?.paceStatus?.name) {
        "ACIMA_DO_RITMO", "NO_RITMO" -> FinGreen
        "ABAIXO" -> FinRed
        else -> FinAmber
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FinanceCard(testTag = "finance_goal_today_card") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "META DE HOJE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FinTextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = paceColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "• $paceLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = paceColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onEditGoal,
                    modifier = Modifier.size(48.dp).testTag("finance_goal_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Ajustar meta",
                        tint = FinYellow
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = RodaFormatters.brl(todayTarget),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Faltam ${RodaFormatters.brl((todayTarget - todayEarned).coerceAtLeast(0.0))}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = FinTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Base ${RodaFormatters.brl(baseDaily)}/dia " +
                            "(${if (adjustment >= 0) "+" else "-"}${RodaFormatters.brl(kotlin.math.abs(adjustment))} ajuste)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FinYellow,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GoalProgressRing(
                    progress = todayPercent,
                    centerLabel = "${(todayPercent * 100).roundToInt()}%",
                    caption = "hoje"
                )
            }
        }

        FinanceCard(testTag = "finance_goal_month_card") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "META DO MÊS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FinTextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${RodaFormatters.brl(monthEarned)} / ${RodaFormatters.brl(monthGoal)}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(FinBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(monthPercent)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(FinYellow)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Atingido: ${financePercent(monthPercent)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Dias: $workedDays/$plannedDays ($remainingDays rest.)",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = FinTextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Projeção: ${RodaFormatters.brl(projection)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Média/dia: ${RodaFormatters.brl(dailyAverage)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = FinTextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = FinBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = null,
                        tint = FinYellow,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Fechando hoje em ${RodaFormatters.brl(todayEarned)} → " +
                            "Próx. $nextDaysCount dias: ${RodaFormatters.brl(nextDaysGoal)}/dia",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = FinTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalProgressRing(
    progress: Float,
    centerLabel: String,
    caption: String
) {
    Box(
        modifier = Modifier.size(76.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = FinBorder,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (progress > 0f) {
                drawArc(
                    color = FinGreen,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = FinTextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalAdjustSheet(
    config: RideEvaluationConfig,
    analytics: MonthlyGoalAnalytics?,
    sheetState: androidx.compose.material3.SheetState,
    onDismiss: () -> Unit,
    onSave: (monthlyBrl: Double, days: Int, carryover: Boolean) -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val plannedDays = analytics?.plannedWorkDaysPerMonth
        ?: config.plannedWorkDaysPerMonth.coerceIn(1, 31)
    var dailyInput by remember(config.dailyGoalBrl, plannedDays) {
        mutableStateOf(financeDecimal(config.dailyGoalBrl, 2))
    }
    var monthlyInput by remember(config.monthlyGoalBrl) {
        mutableStateOf(financeDecimal(config.monthlyGoalBrl, 2))
    }

    fun syncMonthlyFromDaily() {
        val daily = dailyInput.replace(',', '.').toDoubleOrNull() ?: return
        if (daily > 0.0) {
            monthlyInput = financeDecimal(daily * plannedDays, 2)
        }
    }

    fun syncDailyFromMonthly() {
        val monthly = monthlyInput.replace(',', '.').toDoubleOrNull() ?: return
        if (monthly > 0.0) {
            dailyInput = financeDecimal(monthly / plannedDays, 2)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FinCard,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Ajustar Meta Financeira",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("150", "200", "250", "300").forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FinBg,
                        border = BorderStroke(1.dp, FinBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                dailyInput = preset
                                syncMonthlyFromDaily()
                            }
                            .testTag("finance_goal_preset_$preset")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "R$ $preset",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = FinYellow,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = dailyInput,
                    onValueChange = {
                        dailyInput = it
                        syncMonthlyFromDaily()
                    },
                    label = {
                        Text(
                            text = "Meta Diária (R$)",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = financeFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("finance_goal_daily_input")
                )
                OutlinedTextField(
                    value = monthlyInput,
                    onValueChange = {
                        monthlyInput = it
                        syncDailyFromMonthly()
                    },
                    label = {
                        Text(
                            text = "Meta Mensal (R$)",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = financeFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("finance_goal_monthly_input")
                )
            }

            Button(
                onClick = {
                    val monthly = monthlyInput.replace(',', '.').toDoubleOrNull()
                    if (monthly == null || monthly <= 0.0) return@Button
                    onSave(monthly, plannedDays, config.enableGoalCarryover)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FinYellow,
                    contentColor = FinBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("finance_goal_save_button")
            ) {
                Text(
                    text = "Salvar Meta",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false
                )
            }

            TextButton(
                onClick = onNavigateToSettings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Configurar pisos de R$/km e diluição em Configurações →",
                    style = MaterialTheme.typography.labelSmall,
                    color = FinTextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// =========================================================================
// COMPONENTES COMPARTILHADOS
// =========================================================================

@Composable
private fun FinanceCard(
    modifier: Modifier = Modifier,
    testTag: String? = null,
    contentPadding: Dp = 16.dp,
    spacing: Dp = 12.dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = FinCard,
        border = BorderStroke(1.dp, FinBorder),
        modifier = modifier
            .fillMaxWidth()
            .let { base -> if (testTag != null) base.testTag(testTag) else base }
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content
        )
    }
}

@Composable
private fun FinanceLoadingCard(text: String) {
    FinanceCard {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = FinTextSecondary
        )
    }
}

@Composable
private fun financeFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedContainerColor = FinBg,
    unfocusedContainerColor = FinBg,
    focusedBorderColor = FinYellow,
    unfocusedBorderColor = FinBorder,
    focusedLabelColor = FinYellow,
    unfocusedLabelColor = FinTextSecondary,
    cursorColor = FinYellow
)

private fun financeDecimal(value: Double, digits: Int): String =
    if (value <= 0.0) "" else String.format("%.${digits}f", value).replace('.', ',')

private fun financeKm(value: Double): String {
    val text = if (value >= 100.0) "%.0f".format(value) else "%.1f".format(value)
    return "${text.replace('.', ',')}km"
}

private fun financePercent(value: Float): String =
    "${"%.1f".format(value * 100f).replace('.', ',')}%"

private fun financeShortDate(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return "%02d/%02d".format(cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1)
}

private fun financeStartOfDay(millis: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun financeStartOfMonth(millis: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
