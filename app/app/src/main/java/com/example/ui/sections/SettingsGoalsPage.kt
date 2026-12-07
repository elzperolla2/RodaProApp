package com.example.ui.sections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

private val GoalsCard = CardNavy
private val GoalsBorder = BorderNavy
private val GoalsBg = MidnightBg
private val GoalsYellow = RodaYellow
private val GoalsGreen = ProfitGreen
private val GoalsMuted = TextMuted
private val GoalsText = TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsGoalsPage(
    config: RideEvaluationConfig,
    onSave: (monthlyGoalBrl: Double, plannedWorkDays: Int, enableCarryover: Boolean, targetPerKmBrl: Double, targetPerHourBrl: Double) -> Unit,
    onBack: () -> Unit
) {
    val br = Locale("pt", "BR")
    var dailyDraft by rememberSaveable(config.dailyGoalBrl) {
        mutableStateOf(formatMoney(config.dailyGoalBrl))
    }
    var monthlyDraft by rememberSaveable(config.monthlyGoalBrl) {
        mutableStateOf(formatMoney(config.monthlyGoalBrl))
    }
    var carryover by rememberSaveable(config.enableGoalCarryover) {
        mutableStateOf(config.enableGoalCarryover)
    }

    val days = config.plannedWorkDaysPerMonth.coerceIn(1, 31)
    val daily = parseMoney(dailyDraft) ?: (parseMoney(monthlyDraft) ?: 0.0) / days
    val monthly = parseMoney(monthlyDraft) ?: daily * days
    val effectiveDaily = if (daily > 0.0) daily else monthly / days

    fun updateDaily(value: String) {
        dailyDraft = value.filter { it.isDigit() || it == ',' || it == '.' }
        val parsed = parseMoney(dailyDraft)
        if (parsed != null && parsed > 0.0) {
            monthlyDraft = formatMoney(parsed * days)
        }
    }

    fun updateMonthly(value: String) {
        monthlyDraft = value.filter { it.isDigit() || it == ',' || it == '.' }
        val parsed = parseMoney(monthlyDraft)
        if (parsed != null && parsed > 0.0) {
            dailyDraft = formatMoney(parsed / days)
        }
    }

    BackHandler { onBack() }

    Scaffold(
        containerColor = GoalsBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Metas & Ritmo",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = GoalsText
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_goals_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = GoalsText
                        )
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = GoalsBg)
            )
        },
        bottomBar = {
            Surface(color = GoalsBg) {
                Button(
                    onClick = {
                        val finalDaily = parseMoney(dailyDraft)
                        val finalMonthly = parseMoney(monthlyDraft)
                        val resolvedMonthly = when {
                            finalDaily != null && finalDaily > 0.0 -> finalDaily * days
                            finalMonthly != null && finalMonthly > 0.0 -> finalMonthly
                            else -> config.monthlyGoalBrl
                        }
                        onSave(
                            resolvedMonthly,
                            days,
                            carryover,
                            config.targetPerKmBrl,
                            config.targetPerHourBrl
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(52.dp)
                        .testTag("settings_save_goals_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoalsYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Text(
                        text = "Salvar Metas & Ritmo",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GoalsCard,
                border = BorderStroke(1.dp, GoalsBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Flag, contentDescription = null, tint = GoalsYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                "META FINANCEIRA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp
                                ),
                                color = GoalsMuted
                            )
                            Text(
                                "Defina o alvo financeiro para calcular o ritmo diário",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GoalMoneyField(
                            label = "Meta diária (R$)",
                            value = dailyDraft,
                            onValueChange = ::updateDaily,
                            testTag = "settings_goal_daily",
                            modifier = Modifier.weight(1f)
                        )
                        GoalMoneyField(
                            label = "Meta mensal (R$)",
                            value = monthlyDraft,
                            onValueChange = ::updateMonthly,
                            testTag = "settings_goal_monthly",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightBg,
                        border = BorderStroke(1.dp, GoalsBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_goal_days")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Dias trabalhados / mês",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoalsMuted
                                )
                                Text(
                                    "$days dias",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = GoalsText
                                )
                            }
                            Text(
                                "Ajuste em Custos e Avaliação",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoalsMuted
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GoalsGreen.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, GoalsGreen.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = GoalsGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Base calculada: ${formatMoney(effectiveDaily)}/dia útil",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = GoalsGreen
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GoalsCard,
                border = BorderStroke(1.dp, GoalsBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "RITMO & DILUIÇÃO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        ),
                        color = GoalsMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Diluição automática de metas",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoalsText
                            )
                            Text(
                                "Redistribui saldo ou déficit nos próximos dias",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoalsMuted
                            )
                        }
                        Switch(
                            checked = carryover,
                            onCheckedChange = { carryover = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MidnightBg,
                                checkedTrackColor = GoalsYellow,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = BorderNavy
                            ),
                            modifier = Modifier.testTag("settings_goal_carryover")
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightBg,
                        border = BorderStroke(1.dp, GoalsBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GoalSummary("Meta mensal", formatMoney(monthly), Modifier.weight(1f))
                            GoalSummary("Dias ativos", "$days dias", Modifier.weight(1f))
                            GoalSummary("Base de saída", "${formatMoney(effectiveDaily)}/dia", Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalMoneyField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        prefix = { Text("R$ ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        colors = goalFieldColors(),
        modifier = modifier.testTag(testTag)
    )
}

@Composable
private fun GoalSummary(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = GoalsMuted, maxLines = 1)
        Text(
            value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = GoalsText,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun goalFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = GoalsText,
    unfocusedTextColor = GoalsText,
    focusedContainerColor = MidnightBg,
    unfocusedContainerColor = MidnightBg,
    focusedBorderColor = GoalsYellow,
    unfocusedBorderColor = GoalsBorder,
    focusedLabelColor = GoalsYellow,
    unfocusedLabelColor = GoalsMuted,
    cursorColor = GoalsYellow,
    focusedPrefixColor = GoalsText,
    unfocusedPrefixColor = GoalsMuted
)

private fun parseMoney(text: String): Double? =
    text.replace('.', ',').replace(",", ".").toDoubleOrNull()

private fun formatMoney(value: Double): String =
    String.format(Locale("pt", "BR"), "%.2f", value)
