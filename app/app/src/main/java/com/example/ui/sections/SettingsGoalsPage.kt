package com.example.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.PtBrNumber
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Grupo 3 · Metas (Fases D+E), sem botão Salvar: mensal e diária se
 * recalculam pelos dias trabalhados e gravam juntas com debounce;
 * os dias usam a mesma fonte única do grupo 1
 * ([onUpdatePlannedWorkDays]). Meta 0 = sem meta, sem erro falso.
 * Cabeçalho e voltar são da casca ([SettingsScreen]).
 */
@Composable
internal fun SettingsGoalsPage(
    config: RideEvaluationConfig,
    monthlyAnalytics: MonthlyGoalAnalytics?,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onUpdatePlannedWorkDays: (Int) -> Unit
) {
    val days = config.plannedWorkDaysPerMonth.coerceIn(1, 31)
    var monthlyText by remember {
        mutableStateOf(settingsDecimal(config.monthlyGoalBrl))
    }
    var dailyText by remember {
        mutableStateOf(settingsDecimal(config.dailyGoalBrl))
    }

    fun saveGoals(monthly: Double, daily: Double) {
        onUpdateOverlayConfig { current ->
            current.copy(monthlyGoalBrl = monthly, dailyGoalBrl = daily)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsScreenBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = SettingsBottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsSectionCard(title = "SUA META") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = RodaYellow)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Defina o alvo financeiro para calcular o ritmo diário",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            AutosaveNumberField(
                label = "Meta mensal (R$/mês)",
                text = monthlyText,
                onTextChange = { next ->
                    monthlyText = next
                    val parsed = PtBrNumber.parseOrNull(next)
                        ?: if (next.isBlank()) 0.0 else null
                    if (parsed != null && parsed in 0.0..500_000.0) {
                        dailyText = settingsDecimal(parsed / days)
                    }
                },
                savedValue = config.monthlyGoalBrl,
                onSave = { monthly -> saveGoals(monthly, monthly / days) },
                validate = { value ->
                    when {
                        value == null -> "Preencha um valor."
                        value < 0.0 -> "Mínimo de 0,00 R$/mês."
                        value > 500_000.0 -> "Máximo de 500.000,00 R$/mês."
                        else -> null
                    }
                },
                showZero = true,
                emptyAsZero = true,
                helperText = if (config.monthlyGoalBrl <= 0.0) {
                    "0 desliga as metas na tela inicial e no calendário."
                } else {
                    "Quanto você quer faturar no mês."
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "settings_goal_monthly"
            )
            AutosaveNumberField(
                label = "Meta diária (R$/dia)",
                text = dailyText,
                onTextChange = { next ->
                    dailyText = next
                    val parsed = PtBrNumber.parseOrNull(next)
                        ?: if (next.isBlank()) 0.0 else null
                    if (parsed != null && parsed in 0.0..20_000.0) {
                        monthlyText = settingsDecimal(parsed * days)
                    }
                },
                savedValue = config.dailyGoalBrl,
                onSave = { daily -> saveGoals(daily * days, daily) },
                validate = { value ->
                    when {
                        value == null -> "Preencha um valor."
                        value < 0.0 -> "Mínimo de 0,00 R$/dia."
                        value > 20_000.0 -> "Máximo de 20.000,00 R$/dia."
                        else -> null
                    }
                },
                showZero = true,
                emptyAsZero = true,
                helperText = "Editar uma recalcula a outra pelos dias trabalhados no mês.",
                modifier = Modifier.fillMaxWidth(),
                testTag = "settings_goal_daily"
            )
            SettingsStepperRow(
                label = "Dias trabalhados no mês",
                valueText = "$days",
                onMinus = { onUpdatePlannedWorkDays(days - 1) },
                onPlus = { onUpdatePlannedWorkDays(days + 1) },
                minusEnabled = days > 1,
                plusEnabled = days < 31,
                helperText = "É o mesmo campo de Meu carro e custos. " +
                    "A meta mensal fica e a diária recalcula.",
                testTag = "settings_goal_days"
            )
        }

        SettingsSectionCard(title = "RITMO") {
            CostToggleRow(
                title = "Diluição automática de metas",
                subtitle = "Se um dia render menos, a diferença é redistribuída " +
                    "nos dias restantes do mês (e o contrário também).",
                checked = config.enableGoalCarryover,
                onCheckedChange = { checked ->
                    onUpdateOverlayConfig { it.copy(enableGoalCarryover = checked) }
                },
                modifier = Modifier.testTag("settings_goal_carryover")
            )
            val monthly = PtBrNumber.parseOrZero(monthlyText)
            val daily = PtBrNumber.parseOrZero(dailyText)
            if (monthly > 0.0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.TrendingUp,
                        contentDescription = null,
                        tint = ProfitGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Base calculada: ${settingsMoney(daily)}/dia útil • " +
                            "${settingsMoney(monthly)}/mês em $days dias",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = ProfitGreen
                    )
                }
            }
            // Resumo de produtividade do mês, quando há dados.
            val analytics = monthlyAnalytics
            if (analytics != null && config.monthlyGoalBrl > 0.0) {
                val remaining = analytics.remainingMonthlyTargetBrl
                val remainingDays = analytics.remainingWorkDaysIncludingToday
                Text(
                    text = when {
                        remaining <= 0.0 ->
                            "Neste mês: meta já alcançada " +
                                "(${settingsMoney(analytics.monthEarnedGrossBrl)} faturados)."
                        remainingDays > 0 ->
                            "Neste mês: faltam ${settingsMoney(remaining)} em " +
                                "$remainingDays dias úteis → " +
                                "${settingsMoney(remaining / remainingDays)}/dia."
                        else ->
                            "Neste mês: faltam ${settingsMoney(remaining)} " +
                                "e não restam dias úteis planejados."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.testTag("settings_goal_month_summary")
                )
            }
            if (config.monthlyGoalBrl <= 0.0) {
                Text(
                    "Sem meta definida: a tela inicial e o calendário não " +
                        "mostram ritmo. Informe um valor acima para ativar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}
