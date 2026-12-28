package com.example.ui.sections

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.financial.FinanceDashboardSummary
import com.example.domain.financial.FinancePeriodFilter
import com.example.domain.financial.FuelingMath
import com.example.domain.financial.MonthCalendarReport
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.components.RodaFormatters
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.RodaNorteTowersEmblem
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import java.util.Calendar
import java.util.Locale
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
    // Resumo é a cara do Financeiro: dashboard por período, primeira sub-aba.
    RESUMO("Resumo", "finance_subtab_resumo", Icons.Filled.Dashboard),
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
    onPreviousCalendarDay: () -> Unit = {},
    onNextCalendarDay: () -> Unit = {},
    onSelectYesterday: () -> Unit = {},
    onSelectToday: () -> Unit = {},
    onRegisterExpense: (ExpenseCategory, Double, String) -> Unit = { _, _, _ -> },
    onDeleteExpense: (Long) -> Unit = {},
    onRegisterFueling: (Double, Double, Double?, String, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteFueling: (Long) -> Unit = {},
    onClearFeedback: () -> Unit = {},
    onNavigateBack: (() -> Unit)? = null,
    // Metas aqui são somente leitura: editar é atalho para o grupo 3;
    // pisos/diluição, para o grupo 2 (editores únicos em Ajustes).
    onNavigateToGoalsGroup: () -> Unit = {},
    onNavigateToEvaluationGroup: () -> Unit = {},
    onCorrectJourneyOdometer: (Long, Double, Double) -> Unit = { _, _, _ -> },
    // Dashboard do Resumo: controlados pela navegação; os defaults leem o
    // próprio uiState para a tela funcionar antes da ligação do callback.
    financePeriod: FinancePeriodFilter = uiState.financePeriod,
    financeDashboard: FinanceDashboardSummary? = uiState.financeDashboard,
    onSelectFinancePeriod: (FinancePeriodFilter) -> Unit = {}
) {
    val config = uiState.overlayRobotConfig
    var selectedTab by rememberSaveable { mutableStateOf(FinanceSubTab.RESUMO) }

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
        topBar = { FinanceTopBar(onNavigateBack = onNavigateBack) }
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
                    FinanceSubTab.RESUMO -> {
                        item {
                            FinanceDashboardTab(
                                financePeriod = financePeriod,
                                financeDashboard = financeDashboard,
                                onSelectFinancePeriod = onSelectFinancePeriod
                            )
                        }
                    }

                    FinanceSubTab.AGENDA -> {
                        val report = uiState.calendarReport
                        if (report == null) {
                            item { FinanceLoadingCard("Carregando agenda financeira...") }
                        } else {
                            item { AgendaHeroCard(report = report, config = config) }
                            // Calendário oficial único (versão rica, com
                            // corrigir km do turno): o mesmo que ficava
                            // duplicado na sub-aba Agenda de Métricas.
                            item {
                                PerformanceCalendarSection(
                                    report = report,
                                    selectedDayOfMonth = uiState.selectedCalendarDay,
                                    monthOffset = uiState.calendarMonthOffset,
                                    isRealMode = uiState.showRealMetricsMode,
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
                                onEditGoal = onNavigateToGoalsGroup,
                                onOpenEvaluationGroup = onNavigateToEvaluationGroup
                            )
                        }
                    }
                }
            }
        }
    }

}

@Composable
private fun FinanceTopBar(onNavigateBack: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onNavigateBack != null) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.size(48.dp).testTag("finance_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color.White
                )
            }
        }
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
                // Ícone sobre o rótulo: com 4 sub-abas em 360dp e fonte
                // ampliada, lado a lado cortaria o texto.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) FinYellow else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .semantics { this.selected = active }
                        .testTag(tab.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (active) FinBg else FinTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (active) FinBg else Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                    // Indicador além da cor: barra sob o rótulo da aba ativa.
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .width(18.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) FinBg else Color.Transparent)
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
    onEditGoal: () -> Unit,
    onOpenEvaluationGroup: () -> Unit = {}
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

        // Somente leitura: o editor de metas mora no grupo 3 de Ajustes.
        Button(
            onClick = onEditGoal,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = FinYellow,
                contentColor = FinBg
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("finance_goal_open_settings_button")
        ) {
            Text(
                text = "Ajustar metas em Ajustes → Metas",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        TextButton(
            onClick = onOpenEvaluationGroup,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("finance_goal_floors_link")
        ) {
            Text(
                text = "Configurar pisos de R$/km e diluição em Ajustes → Avaliação de corridas",
                style = MaterialTheme.typography.labelSmall,
                color = FinTextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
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


// =========================================================================
// RESUMO (dashboard por período)
// =========================================================================

@Composable
private fun FinanceDashboardTab(
    financePeriod: FinancePeriodFilter,
    financeDashboard: FinanceDashboardSummary?,
    onSelectFinancePeriod: (FinancePeriodFilter) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FinancePeriodChips(
            selected = financePeriod,
            onSelect = onSelectFinancePeriod
        )
        // B1/B3: AnimatedContent por financePeriod, crossfade curto +
        // SizeTransform tween 220 sem spring/clip, alinhado ao topo;
        // com redução de movimento, snap (helper compartilhado).
        val reducedMotion = rememberReducedMotion()
        AnimatedContent(
            targetState = financePeriod,
            transitionSpec = {
                if (reducedMotion) {
                    (fadeIn(animationSpec = snap()) togetherWith
                        fadeOut(animationSpec = snap()))
                        .using(
                            SizeTransform(clip = false) { _, _ -> snap() }
                        )
                } else {
                    (fadeIn(animationSpec = tween(220)) togetherWith
                        fadeOut(animationSpec = tween(160)))
                        .using(
                            SizeTransform(clip = false) { _, _ -> tween(220) }
                        )
                }
            },
            contentAlignment = Alignment.TopStart,
            label = "finance_dashboard_period"
        ) { _ ->
            val dashboard = financeDashboard
            when {
                dashboard == null -> FinanceLoadingCard("Carregando resumo financeiro...")
                !dashboard.hasActivity -> FinanceDashboardEmpty(dashboard)
                else -> FinanceDashboardContent(dashboard)
            }
        }
    }
}

@Composable
private fun FinancePeriodChips(
    selected: FinancePeriodFilter,
    onSelect: (FinancePeriodFilter) -> Unit
) {
    val listState = rememberLazyListState()
    val reducedMotion = rememberReducedMotion()
    // Rolagem automática até o chip selecionado (com peek do anterior).
    LaunchedEffect(selected) {
        val index = FinancePeriodFilter.entries.indexOf(selected)
        if (index >= 0) {
            if (reducedMotion) {
                listState.scrollToItem(index, scrollOffset = -56)
            } else {
                listState.animateScrollToItem(index, scrollOffset = -56)
            }
        }
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("finance_period_chips_row")
        ) {
            items(FinancePeriodFilter.entries) { filter ->
                val active = filter == selected
                // Cor animada em 200ms, sem salto de largura: check
                // sempre reservado, peso da fonte e borda constantes.
                val containerColor by animateColorAsState(
                    targetValue = if (active) FinYellow else FinCard,
                    animationSpec = if (reducedMotion) snap() else tween(200),
                    label = "finance_chip_container_${filter.name}"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (active) FinYellow else FinBorder,
                    animationSpec = if (reducedMotion) snap() else tween(200),
                    label = "finance_chip_border_${filter.name}"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (active) FinBg else Color.White,
                    animationSpec = if (reducedMotion) snap() else tween(200),
                    label = "finance_chip_label_${filter.name}"
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = containerColor,
                    border = BorderStroke(width = 1.5.dp, color = borderColor),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button) { onSelect(filter) }
                        .semantics { this.selected = active }
                        .testTag("finance_period_chip_${filter.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Espaço do check sempre reservado: selecionar
                        // não muda a largura do chip.
                        Box(
                            modifier = Modifier.size(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (active) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = FinBg,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = labelColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        // Fade nas duas bordas: o chip cortado dissolve no fundo da
        // tela em vez de terminar seco, indicando que há mais períodos.
        // Altura fixa igual à do chip: fillMaxHeight aqui mediria 0,
        // pois o item da LazyColumn tem altura ilimitada (era o defeito
        // do fade anterior, que nunca aparecia). Cada lado só surge
        // quando dá para rolar para ele, para nunca cobrir o chip
        // selecionado encostado no início/fim. Sem clickable nem
        // pointerInput: o overlay não bloqueia o toque/rolagem.
        val showStartFade by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 ||
                    listState.firstVisibleItemScrollOffset > 0
            }
        }
        val showEndFade by remember {
            derivedStateOf {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()
                last != null && (last.index < info.totalItemsCount - 1 ||
                    last.offset + last.size > info.viewportEndOffset)
            }
        }
        if (showStartFade) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(24.dp)
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to FinBg,
                                0.45f to FinBg.copy(alpha = 0.82f),
                                1f to FinBg.copy(alpha = 0f)
                            )
                        )
                    )
                    .testTag("finance_period_chips_fade_start")
            )
        }
        if (showEndFade) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(24.dp)
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to FinBg.copy(alpha = 0f),
                                0.55f to FinBg.copy(alpha = 0.82f),
                                1f to FinBg
                            )
                        )
                    )
                    .testTag("finance_period_chips_fade_end")
            )
        }
    }
}

@Composable
private fun FinanceDashboardEmpty(dashboard: FinanceDashboardSummary) {
    FinanceCard(testTag = "finance_dashboard_empty_card") {
        Text(
            text = dashboard.periodLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FinTextSecondary
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Dashboard,
                contentDescription = null,
                tint = FinTextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Sem atividade neste período",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
                Text(
                    text = "Nenhuma corrida, turno ou gasto registrado aqui. " +
                        "Quando houver, o resumo aparece com os valores reais.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = FinTextSecondary
                )
            }
        }
    }
}

@Composable
private fun FinanceDashboardContent(dashboard: FinanceDashboardSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FinanceDashboardHero(dashboard)

        // Grade completa: 2 por linha, valor nunca cortado (quebra e cresce).
        val tiles = listOf(
            FinanceMetricTileData(
                label = "Bruto",
                value = RodaFormatters.brl(dashboard.grossRevenueBrl),
                sub = "valor das plataformas"
            ),
            FinanceMetricTileData(
                label = "Repasse",
                value = RodaFormatters.brl(dashboard.netRideEarningsBrl),
                sub = "líquido das plataformas"
            ),
            FinanceMetricTileData(
                label = "Custos",
                value = RodaFormatters.brl(dashboard.totalCostsBrl),
                sub = "composição abaixo",
                valueColor = FinAmber
            ),
            FinanceMetricTileData(
                label = "Corridas",
                value = dashboard.ridesCount.toString(),
                sub = if (dashboard.ridesCount == 1) "corrida registrada" else "corridas registradas"
            ),
            FinanceMetricTileData(
                label = "Km rodados",
                value = RodaFormatters.km(dashboard.distanceKm),
                sub = "distância do período"
            ),
            FinanceMetricTileData(
                label = "Tempo ativo",
                value = dashboard.tempoAtivoMillis?.let { financeActiveTime(it) } ?: "--",
                sub = if (dashboard.tempoAtivoMillis == null) {
                    "sem turno registrado"
                } else {
                    "turno sem pausas"
                }
            ),
            FinanceMetricTileData(
                label = "Lucro por hora",
                value = dashboard.profitPerHourBrl?.let { "${RodaFormatters.brl(it)}/h" } ?: "--",
                sub = if (dashboard.tempoAtivoMillis == null) {
                    "sem turno registrado"
                } else {
                    "líquido real / tempo ativo"
                },
                valueColor = financeSignedColor(dashboard.profitPerHourBrl)
            ),
            FinanceMetricTileData(
                label = "Lucro por km",
                value = dashboard.profitPerKmBrl?.let { "${RodaFormatters.brl(it)}/km" } ?: "--",
                sub = "líquido real / km",
                valueColor = financeSignedColor(dashboard.profitPerKmBrl)
            ),
            FinanceMetricTileData(
                label = "Lucro por corrida",
                value = dashboard.profitPerRideBrl?.let { RodaFormatters.brl(it) } ?: "--",
                sub = "líquido real / corridas",
                valueColor = financeSignedColor(dashboard.profitPerRideBrl)
            ),
            FinanceMetricTileData(
                label = "Corridas por dia",
                value = financeDecimalPtBr(dashboard.ridesPerDay, 1),
                sub = "média de ${dashboard.daysCount} dia(s)"
            ),
            FinanceMetricTileData(
                label = "Lucro por dia",
                value = RodaFormatters.brl(dashboard.profitPerDayBrl),
                sub = "média de ${dashboard.daysCount} dia(s)",
                valueColor = financeSignedColor(dashboard.profitPerDayBrl)
            ),
            FinanceMetricTileData(
                label = "Variação",
                value = dashboard.variationPercent?.let { financeSignedPercent(it) } ?: "--",
                sub = "vs. ${dashboard.previousPeriodLabel}",
                valueColor = financeSignedColor(dashboard.variationPercent)
            )
        )
        tiles.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { tile ->
                    FinanceMetricTile(tile, Modifier.weight(1f).fillMaxHeight())
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        FinanceCostsBreakdown(dashboard)

        Text(
            text = "Abastecimento entra pelo custo por km, não como gasto de caixa do período.",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = FinTextSecondary
        )
    }
}

@Composable
private fun FinanceDashboardHero(dashboard: FinanceDashboardSummary) {
    FinanceCard(testTag = "finance_dashboard_hero_card", contentPadding = 14.dp, spacing = 6.dp) {
        Text(
            text = "LÍQUIDO REAL • ${dashboard.periodLabel.uppercase()}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FinTextSecondary
        )
        Text(
            text = RodaFormatters.brl(dashboard.realNetProfitBrl),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = financeSignedColor(dashboard.realNetProfitBrl)
        )
        val variation = dashboard.variationPercent
        if (variation == null) {
            Text(
                text = "Sem base de comparação: ${dashboard.previousPeriodLabel} " +
                    "não teve lucro positivo.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = FinTextSecondary
            )
        } else {
            val positive = variation >= 0.0
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (positive) {
                        Icons.Filled.TrendingUp
                    } else {
                        Icons.Filled.TrendingDown
                    },
                    contentDescription = if (positive) "Em alta" else "Em queda",
                    tint = if (positive) FinGreen else FinRed,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${financeSignedPercent(variation)} vs. ${dashboard.previousPeriodLabel}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (positive) FinGreen else FinRed
                )
            }
        }
        if (dashboard.period == FinancePeriodFilter.HOJE) {
            Text(
                text = "Hoje ainda está em andamento; a comparação é com ontem inteiro.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = FinTextSecondary
            )
        }
    }
}

private data class FinanceMetricTileData(
    val label: String,
    val value: String,
    val sub: String,
    val valueColor: Color = Color.White
)

@Composable
private fun FinanceMetricTile(tile: FinanceMetricTileData, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = FinCard,
        border = BorderStroke(1.dp, FinBorder),
        modifier = modifier.testTag("finance_metric_${tile.label.lowercase().replace(' ', '_')}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = tile.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FinTextSecondary
            )
            // Sem reticências: em 360dp/fonte ampliada o valor quebra e o
            // card cresce, nunca corta número.
            Text(
                text = tile.value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = tile.valueColor
            )
            Text(
                text = tile.sub,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = FinTextSecondary
            )
        }
    }
}

@Composable
private fun FinanceCostsBreakdown(dashboard: FinanceDashboardSummary) {
    FinanceCard(testTag = "finance_dashboard_costs_card", contentPadding = 14.dp, spacing = 8.dp) {
        Text(
            text = "COMPOSIÇÃO DOS CUSTOS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FinTextSecondary
        )
        FinanceCostRow("Variável por km", dashboard.variableCostsBrl)
        FinanceCostRow("Fixo rateado", dashboard.fixedCostsBrl)
        FinanceCostRow("Gastos extras", dashboard.extraExpensesBrl)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Total de custos",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = RodaFormatters.brl(dashboard.totalCostsBrl),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = FinAmber
            )
        }
    }
}

@Composable
private fun FinanceCostRow(label: String, valueBrl: Double) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = FinTextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = RodaFormatters.brl(valueBrl),
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White
        )
    }
}

private fun financeSignedColor(value: Double?): Color = when {
    value == null -> FinTextSecondary
    value > 0.0 -> FinGreen
    value < 0.0 -> FinRed
    else -> Color.White
}

private fun financeSignedPercent(value: Double): String =
    String.format(Locale("pt", "BR"), "%+.1f%%", value)

private fun financeDecimalPtBr(value: Double, digits: Int): String =
    String.format(Locale("pt", "BR"), "%.${digits}f", value)

private fun financeActiveTime(millis: Long): String {
    val totalMinutes = (millis / 60_000L).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) {
        "${hours}h ${minutes.toString().padStart(2, '0')}min"
    } else {
        "${minutes}min"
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
