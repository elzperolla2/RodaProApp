package com.example.ui.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.ui.home.CorrectJourneyOdometerDialog
import com.example.domain.financial.CalendarDayStatus
import com.example.domain.financial.CalendarDaySummary
import com.example.domain.financial.MonthCalendarReport
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.components.platformBadgeColor
import com.example.ui.components.semaphoreAccentColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PerformanceCalendarSection(
    report: MonthCalendarReport,
    selectedDayOfMonth: Int,
    monthOffset: Int,
    isRealMode: Boolean,
    preferGrossPrimary: Boolean = false,
    onSelectDay: (Int) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onSelectYesterday: () -> Unit = {},
    onSelectToday: () -> Unit = {},
    onCorrectJourneyOdometer: (Long, Double, Double) -> Unit = { _, _, _ -> }
) {
    val selectedDay = report.days.firstOrNull { it.dayOfMonth == selectedDayOfMonth }
        ?: report.days.firstOrNull()
    var showDayHistory by remember(monthOffset) { mutableStateOf(false) }
    var journeyToCorrect by remember { mutableStateOf<JourneyEntity?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PerformanceCalendarGridCard(
            report = report,
            selectedDayOfMonth = selectedDayOfMonth,
            monthOffset = monthOffset,
            isRealMode = isRealMode,
            onSelectDay = { day ->
                if (day == selectedDayOfMonth) {
                    showDayHistory = !showDayHistory
                } else {
                    onSelectDay(day)
                    showDayHistory = false
                }
            },
            onPreviousMonth = {
                showDayHistory = false
                onPreviousMonth()
            },
            onNextMonth = {
                showDayHistory = false
                onNextMonth()
            },
            onPreviousDay = {
                showDayHistory = false
                onPreviousDay()
            },
            onNextDay = {
                showDayHistory = false
                onNextDay()
            },
            onSelectYesterday = {
                showDayHistory = false
                onSelectYesterday()
            },
            onSelectToday = {
                showDayHistory = false
                onSelectToday()
            }
        )

        if (selectedDay != null) {
            SelectedDayPerformanceReportCard(
                day = selectedDay,
                isRealMode = isRealMode,
                showHistory = showDayHistory,
                onToggleHistory = { showDayHistory = !showDayHistory },
                onCorrectJourney = { journeyToCorrect = it }
            )
        }

        journeyToCorrect?.let { journey ->
            CorrectJourneyOdometerDialog(
                journey = journey,
                onConfirm = { startKm, endKm ->
                    onCorrectJourneyOdometer(journey.id, startKm, endKm)
                    journeyToCorrect = null
                },
                onDismiss = { journeyToCorrect = null }
            )
        }
    }
}

@Composable
fun PerformanceCalendarGridCard(
    report: MonthCalendarReport,
    selectedDayOfMonth: Int,
    monthOffset: Int,
    isRealMode: Boolean,
    onSelectDay: (Int) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onPreviousDay: (() -> Unit)? = null,
    onNextDay: (() -> Unit)? = null,
    onSelectYesterday: (() -> Unit)? = null,
    onSelectToday: (() -> Unit)? = null
) {
    RodaNorteCard(
        modifier = Modifier.testTag("metrics_calendar_section"),
        borderColor = RodaPurpleBorder.copy(alpha = 0.55f)
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPreviousMonth,
                    modifier = Modifier.size(48.dp).testTag("calendar_prev_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Mês anterior",
                        tint = RodaYellow
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = RodaPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = report.monthTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }

                IconButton(
                    onClick = onNextMonth,
                    enabled = monthOffset < 0,
                    modifier = Modifier.size(48.dp).testTag("calendar_next_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Próximo mês",
                        tint = if (monthOffset < 0) RodaYellow else TextMuted.copy(alpha = 0.35f)
                    )
                }
            }

            if (onPreviousDay != null && onNextDay != null && onSelectYesterday != null && onSelectToday != null) {
                Spacer(modifier = Modifier.height(6.dp))
                CalendarDayQuickNavBar(
                    isCurrentDayToday = report.days.firstOrNull { it.dayOfMonth == selectedDayOfMonth }?.isToday == true,
                    onPreviousDay = onPreviousDay,
                    onSelectYesterday = onSelectYesterday,
                    onSelectToday = onSelectToday,
                    onNextDay = onNextDay
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Resumo enxuto do mês selecionado
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CalendarMonthKpi(
                        label = "Dias trab.",
                        value = "${report.workedDaysCount}",
                        color = TextPrimary
                    )
                    CalendarMonthKpi(
                        label = "Na meta",
                        value = "${report.goalMetDaysCount}",
                        color = ProfitGreen
                    )
                    CalendarMonthKpi(
                        label = if (isRealMode) "Lucro mês" else "Bruto mês",
                        value = RodaFormatters.brl(report.totalMonthSelectedBrl),
                        color = RodaYellow
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Cabeçalho dos dias da semana (Dom -> Sáb)
            val weekLabels = listOf("D", "S", "T", "Q", "Q", "S", "S")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekLabels.forEach { w ->
                    Text(
                        text = w,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Grade de 7 colunas sem scroll aninhado
            val slots: List<CalendarDaySummary?> = List(report.firstDaySundayOffset) { null } + report.days
            val rows = slots.chunked(7)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        // Espaço menor entre células: mais largura para o
                        // valor do dia em 11sp não cortar em 360dp.
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (col in 0 until 7) {
                            val daySummary = week.getOrNull(col)
                            if (daySummary == null) {
                                Spacer(modifier = Modifier.weight(1f).height(58.dp))
                            } else {
                                CalendarDayCell(
                                    day = daySummary,
                                    selected = daySummary.dayOfMonth == selectedDayOfMonth,
                                    onClick = { onSelectDay(daySummary.dayOfMonth) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Legenda discreta e dica do duplo toque
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendItem("Meta batida", ProfitGreen)
                Spacer(modifier = Modifier.width(12.dp))
                CalendarLegendItem("Parcial", AlertAmber)
                Spacer(modifier = Modifier.width(12.dp))
                CalendarLegendItem("Negativo", AlertRed)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "1º toque: valores do dia • 2º toque no mesmo dia: histórico de corridas",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
}

@Composable
fun CalendarDayQuickNavBar(
    isCurrentDayToday: Boolean,
    onPreviousDay: () -> Unit,
    onSelectYesterday: () -> Unit,
    onSelectToday: () -> Unit,
    onNextDay: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(1.25f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onPreviousDay() }
                .testTag("calendar_prev_day_button"),
            shape = RoundedCornerShape(10.dp),
            color = MidnightBg,
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Row(
                modifier = Modifier.height(48.dp).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Dia anterior",
                    tint = RodaYellow,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Dia anterior",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1
                )
            }
        }

        Surface(
            modifier = Modifier
                .weight(0.85f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelectYesterday() }
                .testTag("calendar_yesterday_button"),
            shape = RoundedCornerShape(10.dp),
            color = RodaPurpleSubtle,
            border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.6f))
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.height(48.dp).padding(horizontal = 6.dp)
            ) {
                Text(
                    text = "Ontem",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = RodaYellow,
                    maxLines = 1
                )
            }
        }

        Surface(
            modifier = Modifier
                .weight(0.85f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelectToday() }
                .testTag("calendar_today_button"),
            shape = RoundedCornerShape(10.dp),
            color = if (isCurrentDayToday) RodaYellow.copy(alpha = 0.18f) else CardNavy,
            border = BorderStroke(1.dp, if (isCurrentDayToday) RodaYellow else BorderNavy)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.height(48.dp).padding(horizontal = 6.dp)
            ) {
                Text(
                    text = "Hoje",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isCurrentDayToday) RodaYellow else TextSecondary,
                    maxLines = 1
                )
            }
        }

        Surface(
            modifier = Modifier
                .weight(1.1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !isCurrentDayToday) { onNextDay() }
                .testTag("calendar_next_day_button"),
            shape = RoundedCornerShape(10.dp),
            color = MidnightBg,
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Row(
                modifier = Modifier.height(48.dp).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Próximo",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isCurrentDayToday) TextMuted.copy(alpha = 0.45f) else TextPrimary,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Próximo dia",
                    tint = if (isCurrentDayToday) TextMuted.copy(alpha = 0.45f) else RodaYellow,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun CalendarMonthKpi(
    label: String,
    value: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun CalendarDayCell(
    day: CalendarDaySummary,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = when (day.status) {
        CalendarDayStatus.GOAL_MET -> ProfitGreen
        CalendarDayStatus.PARTIAL -> AlertAmber
        CalendarDayStatus.NEGATIVE -> AlertRed
        CalendarDayStatus.NONE -> TextMuted
    }
    val cellBg = when {
        selected -> RodaPurple.copy(alpha = 0.25f)
        day.status == CalendarDayStatus.GOAL_MET -> ProfitGreenContainer.copy(alpha = 0.55f)
        day.status == CalendarDayStatus.PARTIAL -> AlertAmberContainer.copy(alpha = 0.5f)
        // Alpha menor no vermelho: o valor AlertRed sobre o fundo precisa
        // ficar >= 4,5:1 (com 0,5 media 4,48:1).
        day.status == CalendarDayStatus.NEGATIVE -> AlertRedContainer.copy(alpha = 0.35f)
        else -> MidnightBg.copy(alpha = 0.6f)
    }
    val borderColor = when {
        selected -> RodaYellow
        day.isToday -> RodaPurple
        day.status != CalendarDayStatus.NONE -> statusColor.copy(alpha = 0.45f)
        else -> BorderNavy
    }

    Surface(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !day.isFuture) { onClick() }
            .semantics(mergeDescendants = true) {
                contentDescription = calendarDayContentDescription(day, selected)
            }
            .testTag("calendar_day_${day.dayOfMonth}"),
        shape = RoundedCornerShape(12.dp),
        color = when {
            day.isFuture -> MidnightBg
            day.status == CalendarDayStatus.NONE -> CardNavyElevated
            else -> cellBg
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (day.status == CalendarDayStatus.NONE && !selected) BorderNavy else borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected || day.isToday) FontWeight.ExtraBold else FontWeight.Bold
                    ),
                    color = when {
                        day.isFuture -> TextSecondary.copy(alpha = 0.85f)
                        selected -> RodaYellow
                        day.isToday -> TextPrimary
                        day.status == CalendarDayStatus.NONE -> TextPrimary.copy(alpha = 0.92f)
                        else -> TextPrimary
                    }
                )
                if (day.status != CalendarDayStatus.NONE) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                }
            }

            if (day.ridesCount > 0 || day.distanceKm > 0.0) {
                Text(
                    text = compactBrl(day.selectedMetricValueBrl),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    // Selecionado: branco (>= 12:1 sobre o fundo de seleção);
                    // o status continua no ponto, na borda e no fundo.
                    color = if (selected) TextPrimary else statusColor,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun CalendarLegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

@Composable
fun SelectedDayPerformanceReportCard(
    day: CalendarDaySummary,
    isRealMode: Boolean,
    showHistory: Boolean = false,
    onToggleHistory: () -> Unit = {},
    onCorrectJourney: ((JourneyEntity) -> Unit)? = null
) {
    val pillColor = when (day.status) {
        CalendarDayStatus.GOAL_MET -> ProfitGreen
        CalendarDayStatus.PARTIAL -> AlertAmber
        CalendarDayStatus.NEGATIVE -> AlertRed
        CalendarDayStatus.NONE -> TextMuted
    }
    val pillBg = when (day.status) {
        CalendarDayStatus.GOAL_MET -> ProfitGreenContainer
        CalendarDayStatus.PARTIAL -> AlertAmberContainer
        CalendarDayStatus.NEGATIVE -> AlertRedContainer
        CalendarDayStatus.NONE -> MidnightBg
    }
    val pillText = when (day.status) {
        CalendarDayStatus.GOAL_MET -> "Meta batida (${"%.0f".format(day.goalAttainmentPercent)}%)"
        CalendarDayStatus.PARTIAL -> "${"%.0f".format(day.goalAttainmentPercent)}% da meta"
        CalendarDayStatus.NEGATIVE -> "Prejuízo no dia"
        CalendarDayStatus.NONE -> "Sem registros"
    }

    RodaNorteCard(modifier = Modifier.testTag("calendar_day_report_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (day.isToday) "Relatório de Hoje" else "Relatório de ${day.shortDateLabel}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = day.fullDateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            StatusPill(
                text = pillText,
                dotColor = pillColor,
                containerColor = pillBg,
                textColor = pillColor
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (day.ridesCount == 0 && day.distanceKm <= 0.0 && day.journeys.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg,
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Nenhuma corrida ou jornada registrada em ${day.shortDateLabel}. Toque em outro dia colorido no calendário para abrir o relatório.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        } else {
            // 1º toque: Resumo financeiro e valores do dia
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayReportKpiTile(
                    label = if (isRealMode) "Lucro líquido" else "Repasse bruto",
                    value = RodaFormatters.brl(day.selectedMetricValueBrl),
                    sub = "Bruto ${RodaFormatters.brl(day.grossRevenueBrl)}",
                    valueColor = if (day.selectedMetricValueBrl >= 0.0) ProfitGreen else AlertRed,
                    modifier = Modifier.weight(1f)
                )
                DayReportKpiTile(
                    label = "Corridas",
                    value = "${day.ridesCount}",
                    sub = RodaFormatters.durationMinutes(day.workedMinutes),
                    valueColor = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayReportKpiTile(
                    label = "Distância & R$/km",
                    value = RodaFormatters.km(day.distanceKm),
                    sub = day.earningsPerKmBrl?.let { "${RodaFormatters.brl(it)}/km" } ?: "--",
                    valueColor = RodaYellow,
                    modifier = Modifier.weight(1f)
                )
                DayReportKpiTile(
                    label = "Custos & R$/hora",
                    value = RodaFormatters.brl(day.estimatedCostsBrl),
                    sub = day.earningsPerHourBrl?.let { "${RodaFormatters.brl(it)}/h" } ?: "--",
                    valueColor = AlertAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            if (day.platformBreakdowns.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    day.platformBreakdowns.take(4).forEach { plat ->
                        val pEnum = runCatching { RidePlatform.valueOf(plat.platformKey) }.getOrDefault(RidePlatform.OUTRA)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CardNavyElevated,
                            border = BorderStroke(1.dp, platformBadgeColor(pEnum).copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "${plat.displayName}: ${plat.ridesCount} (${RodaFormatters.brl(plat.netEarningsBrl)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (day.rides.isNotEmpty() || day.journeys.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (showHistory) RodaPurpleSubtle else MidnightBg,
                    border = BorderStroke(
                        1.dp,
                        if (showHistory) RodaYellow.copy(alpha = 0.55f) else RodaPurpleBorder.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleHistory() }
                        .testTag("calendar_toggle_day_history_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                            Column {
                                val historyCountLabel = buildString {
                                    append("${day.rides.size} corridas")
                                    if (day.journeys.isNotEmpty()) {
                                        append(" • ${day.journeys.size} turno(s)")
                                    }
                                }
                                Text(
                                    text = if (showHistory) {
                                        "Histórico do dia ($historyCountLabel)"
                                    } else {
                                        "Abrir histórico do dia ($historyCountLabel)"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (showHistory) {
                                        "Toque novamente no dia ou aqui para recolher"
                                    } else {
                                        "Toque novamente no dia ${day.dayOfMonth} ou aqui para detalhar"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showHistory) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showHistory) "Recolher histórico do dia" else "Abrir histórico do dia",
                            tint = RodaYellow
                        )
                    }
                }

                // 2º toque no mesmo dia: expande o histórico detalhado de corridas do dia
                AnimatedVisibility(
                    visible = showHistory,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("calendar_day_history_panel"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HorizontalDivider(color = BorderNavy)
                        Spacer(modifier = Modifier.height(4.dp))
                        if (day.journeys.isNotEmpty()) {
                            Text(
                                text = "TURNOS DO DIA (${day.journeys.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RodaYellow
                            )
                            day.journeys.forEach { journey ->
                                DayJourneyMiniRow(
                                    journey = journey,
                                    onCorrect = onCorrectJourney?.let { callback ->
                                        { callback(journey) }
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(
                            text = "HISTÓRICO COMPLETO DE ${day.shortDateLabel} (${day.rides.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RodaYellow
                        )
                        day.rides.take(15).forEach { ride ->
                            CalendarRideMiniRow(ride = ride)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayJourneyMiniRow(journey: JourneyEntity, onCorrect: (() -> Unit)? = null) {
    val distanceKm = maxOf(journey.distanceKm, journey.gpsDistanceKm)
    val isFinished = journey.status == JourneyStatus.FINISHED.name
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFinished) "Turno encerrado" else "Turno ${journey.status.lowercase()}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = "Inicial ${RodaFormatters.km(journey.startOdometerKm)} • Final ${
                        journey.endOdometerKm?.let { RodaFormatters.km(it) } ?: "em aberto"
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "Rodado: ${RodaFormatters.km(distanceKm)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ProfitGreen
                )
            }
            if (isFinished && onCorrect != null) {
                TextButton(
                    onClick = onCorrect,
                    modifier = Modifier.testTag("calendar_correct_journey_${journey.id}")
                ) {
                    Text("Corrigir km", color = RodaYellow, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun DayReportKpiTile(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = valueColor,
                maxLines = 1
            )
            Text(sub, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun CalendarRideMiniRow(ride: RideEntity) {
    val plat = runCatching { RidePlatform.valueOf(ride.platform) }.getOrDefault(RidePlatform.OUTRA)
    val grade = runCatching { SemaphoreGrade.valueOf(ride.qualityRating) }.getOrDefault(SemaphoreGrade.MEDIA)
    val gradeColor = semaphoreAccentColor(grade)
    val totalKm = ride.distanceKm + ride.pickupDistanceKm
    val perKm = if (totalKm > 0.0) ride.netPlatformAmount / totalKm else null

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(gradeColor))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = plat.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = RodaFormatters.timeOnly(ride.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    val route = if (ride.originText.isNotBlank() || ride.destinationText.isNotBlank()) {
                        "${ride.originText.ifBlank { "Embarque" }} → ${ride.destinationText.ifBlank { "Destino" }}"
                    } else {
                        "${RodaFormatters.km(totalKm)} • ${RodaFormatters.durationMinutes(ride.durationMinutes)}"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Route, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = route,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = RodaFormatters.brl(ride.netPlatformAmount),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = ProfitGreen
                )
                if (perKm != null) {
                    Text(
                        text = "${"%.2f".format(perKm).replace('.', ',')}/km",
                        style = MaterialTheme.typography.labelSmall,
                        color = gradeColor
                    )
                }
            }
        }
    }
}

private fun calendarDayContentDescription(day: CalendarDaySummary, selected: Boolean): String {
    val statusLabel = when (day.status) {
        CalendarDayStatus.GOAL_MET -> "meta batida"
        CalendarDayStatus.PARTIAL -> "parcial"
        CalendarDayStatus.NEGATIVE -> "negativo"
        CalendarDayStatus.NONE -> "sem registros"
    }
    val valueLabel = if (day.ridesCount > 0 || day.distanceKm > 0.0) {
        ", valor do dia ${RodaFormatters.brl(day.selectedMetricValueBrl)}"
    } else {
        ""
    }
    val selectedLabel = if (selected) ", selecionado" else ""
    val todayLabel = if (day.isToday) ", hoje" else ""
    return "Dia ${day.dayOfMonth}, $statusLabel$valueLabel$todayLabel$selectedLabel"
}

private fun compactBrl(value: Double): String {
    val rounded = kotlin.math.round(value).toInt()
    return if (rounded >= 0) "$rounded" else "-${kotlin.math.abs(rounded)}"
}
