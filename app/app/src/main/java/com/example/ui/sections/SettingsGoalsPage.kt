package com.example.ui.sections

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.PtBrNumber
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.components.tactilePress
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

/**
 * Grupo 3 · Metas & Turno (redesign Obsidian/Gold/Emerald).
 * - Prévia dourada ao vivo com barra de progresso mensal
 * - Atalhos rápidos para definir meta diária em 1 toque
 * - Salvamento automático sem botão Salvar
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
    val haptics = LocalHapticFeedback.current

    fun saveGoals(monthly: Double, daily: Double) {
        onUpdateOverlayConfig { current ->
            current.copy(monthlyGoalBrl = monthly, dailyGoalBrl = daily)
        }
    }

    val liveMonthly = PtBrNumber.parseOrNull(monthlyText) ?: config.monthlyGoalBrl
    val liveDaily = PtBrNumber.parseOrNull(dailyText) ?: config.dailyGoalBrl
    val analytics = monthlyAnalytics
    val earnedMonth = analytics?.monthEarnedGrossBrl ?: 0.0
    val rawProgress = if (liveMonthly > 0.0) (earnedMonth / liveMonthly).toFloat().coerceIn(0f, 1f) else 0f
    val animProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 480),
        label = "goal_monthly_progress"
    )
    val percentInt = (rawProgress * 100f).toInt()
    val presets = remember { listOf(150.0, 200.0, 250.0, 300.0, 400.0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsScreenBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = SettingsBottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Card Dourado com Prévia ao Vivo
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF14181E),
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        RodaYellow.copy(alpha = 0.72f),
                        Color(0xFF8C691F).copy(alpha = 0.40f),
                        RodaYellow.copy(alpha = 0.25f)
                    )
                )
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                RodaYellow.copy(alpha = 0.14f),
                                Color(0xFF111721),
                                Color(0xFF0E141D)
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "META ATIVA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = RodaYellow
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = RodaYellow.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = if (liveMonthly > 0.0) "$percentInt% DO MÊS" else "DESATIVADA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RodaYellow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Por dia útil",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Text(
                                text = settingsMoney(liveDaily.coerceAtLeast(0.0)),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = TextPrimary
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "No mês ($days dias)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Text(
                                text = settingsMoney(liveMonthly.coerceAtLeast(0.0)),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RodaYellow
                            )
                        }
                    }

                    if (liveMonthly > 0.0) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF1F2B38))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animProgress.coerceAtLeast(0.02f))
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFFCA8A04), RodaYellow, Color(0xFFFDE047))
                                            )
                                        )
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Faturado: ${settingsMoney(earnedMonth)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ProfitGreen
                                )
                                val remaining = (liveMonthly - earnedMonth).coerceAtLeast(0.0)
                                Text(
                                    text = if (remaining > 0.0) "Faltam ${settingsMoney(remaining)}" else "Meta batida!",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (remaining > 0.0) TextSecondary else ProfitGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        // Atalhos rápidos de meta diária
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "ATALHOS RÁPIDOS (DIÁRIA)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                ),
                color = TextMuted,
                modifier = Modifier.padding(start = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val selected = abs(liveDaily - preset) < 0.5
                    val interaction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) RodaYellow else Color(0xFF101822),
                        border = BorderStroke(
                            1.dp,
                            if (selected) RodaYellow else BorderNavy
                        ),
                        modifier = Modifier
                            .tactilePress(interaction, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val nextMonthly = preset * days
                                dailyText = settingsDecimal(preset)
                                monthlyText = settingsDecimal(nextMonthly)
                                saveGoals(nextMonthly, preset)
                            }
                            .testTag("settings_goal_preset_${preset.toInt()}")
                    ) {
                        Text(
                            text = "R$ ${preset.toInt()}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (selected) MidnightBg else TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Valores detalhados
        SettingsSectionCard(title = "AJUSTE PERSONALIZADO") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                Text(
                    "Editar uma meta recalcula a outra automaticamente pelos dias úteis.",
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
                helperText = "Atualiza a barra dourada no Cockpit de Hoje.",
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
                helperText = "Compartilhado com Veículo & Custos.",
                testTag = "settings_goal_days"
            )
        }

        // Ritmo e Diluição
        SettingsSectionCard(title = "RITMO INTELIGENTE") {
            CostToggleRow(
                title = "Diluição automática de metas",
                subtitle = "Se um dia render menos, a diferença é redistribuída nos dias restantes do mês (e vice-versa).",
                checked = config.enableGoalCarryover,
                onCheckedChange = { checked ->
                    onUpdateOverlayConfig { it.copy(enableGoalCarryover = checked) }
                },
                modifier = Modifier.testTag("settings_goal_carryover")
            )
            if (liveMonthly > 0.0) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = ProfitGreen.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.30f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.TrendingUp,
                            contentDescription = null,
                            tint = ProfitGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        val summaryText = if (analytics != null && config.monthlyGoalBrl > 0.0) {
                            val remaining = analytics.remainingMonthlyTargetBrl
                            val remainingDays = analytics.remainingWorkDaysIncludingToday
                            when {
                                remaining <= 0.0 ->
                                    "Meta alcançada (${settingsMoney(analytics.monthEarnedGrossBrl)} no mês)!"
                                remainingDays > 0 ->
                                    "Faltam ${settingsMoney(remaining)} em $remainingDays dias → ${settingsMoney(remaining / remainingDays)}/dia."
                                else ->
                                    "Faltam ${settingsMoney(remaining)} sem dias úteis restantes."
                            }
                        } else {
                            "Base: ${settingsMoney(liveDaily)}/dia • ${settingsMoney(liveMonthly)}/mês em $days dias."
                        }
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                            modifier = Modifier.testTag("settings_goal_month_summary")
                        )
                    }
                }
            } else {
                Text(
                    "Sem meta definida: o Cockpit e o calendário ficam sem barra de ritmo. Escolha um atalho ou preencha um valor acima.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}
