package com.example.ui.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.components.RodaFormatters
import com.example.ui.home.expenseCategoryIcon
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinanceGastosSection(
    expenses: List<ExpenseEntity>,
    onRegisterExpense: (ExpenseCategory, Double, String) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    fuelings: List<FuelingEntity> = emptyList(),
    isElectricVehicle: Boolean = false,
    defaultOdometerKm: Double? = null,
    onRegisterFueling: (
        litersOrKwh: Double,
        totalPaidBrl: Double,
        odometerKm: Double?,
        fuelType: String,
        stationName: String,
        isElectricCharge: Boolean
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteFueling: (Long) -> Unit = {},
    onGoToMetas: (() -> Unit)? = null
) {
    val summary = remember(expenses, fuelings) { computeExpensePeriodSummary(expenses, fuelings) }
    var isFuelingMode by rememberSaveable { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf(ExpenseCategory.CAFE_LANCHE) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var descriptionInput by rememberSaveable { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero de Resumo de Gastos (Hoje | 7 dias | Mês)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("finance_gastos_summary_card")
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(Color(0xFF28162B), CardNavy)))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = Color(0xFFFF6B81),
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "RESUMO DE GASTOS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFF6B81)
                            )
                            Text(
                                text = "Despesas operacionais descontadas do lucro real",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AlertRedContainer,
                        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${expenses.size + fuelings.size} itens",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFF8A9B),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpenseSummaryTile(
                        label = "Hoje",
                        value = RodaFormatters.brl(summary.todayTotal),
                        accent = Color(0xFFFF6B81),
                        modifier = Modifier.weight(1f)
                    )
                    ExpenseSummaryTile(
                        label = "Últimos 7 dias",
                        value = RodaFormatters.brl(summary.weekTotal),
                        accent = AlertAmber,
                        modifier = Modifier.weight(1f)
                    )
                    ExpenseSummaryTile(
                        label = "No mês",
                        value = RodaFormatters.brl(summary.monthTotal),
                        accent = RodaYellow,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Formulário Rápido e Inline de Novo Gasto
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, BorderNavy),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("finance_gastos_form_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = RodaYellow.copy(alpha = 0.16f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = RodaYellow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isFuelingMode) {
                                if (isElectricVehicle) "Registrar Recarga EV" else "Registrar Gasolina / Combustível"
                            } else {
                                "Registrar Novo Gasto"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Lance despesas extras, gasolina, pneus ou manutenção direto aqui",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                // Seletor direto: Despesa Extra | Gasolina / EV
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MidnightBg)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (!isFuelingMode) RodaYellow else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { isFuelingMode = false }
                            .testTag("finance_gastos_mode_expense")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Despesa Extra",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (!isFuelingMode) FontWeight.ExtraBold else FontWeight.SemiBold
                                ),
                                color = if (!isFuelingMode) MidnightBg else TextSecondary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isFuelingMode) ProfitGreen else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { isFuelingMode = true }
                            .testTag("finance_gastos_mode_fueling")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isElectricVehicle) Icons.Filled.ElectricBolt else Icons.Filled.LocalGasStation,
                                contentDescription = null,
                                tint = if (isFuelingMode) MidnightBg else AlertAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isElectricVehicle) "Recarga EV" else "Gasolina / EV",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isFuelingMode) FontWeight.ExtraBold else FontWeight.SemiBold
                                ),
                                color = if (isFuelingMode) MidnightBg else TextSecondary
                            )
                        }
                    }
                }

                if (isFuelingMode) {
                    FinanceFuelingFormContent(
                        isElectricVehicle = isElectricVehicle,
                        defaultOdometerKm = defaultOdometerKm,
                        onRegisterFueling = onRegisterFueling
                    )
                } else {

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        val active = selectedCategory == cat
                        FilterChip(
                            selected = active,
                            onClick = { selectedCategory = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = expenseCategoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(cat.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            },
                            modifier = Modifier.testTag("finance_expense_cat_${cat.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaYellow,
                                selectedLabelColor = MidnightBg,
                                selectedLeadingIconColor = MidnightBg,
                                containerColor = MidnightBg,
                                labelColor = TextSecondary,
                                iconColor = TextMuted
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = BorderNavy,
                                selectedBorderColor = RodaYellow
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { isFuelingMode = true },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isElectricVehicle) Icons.Filled.ElectricBolt else Icons.Filled.LocalGasStation,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(if (isElectricVehicle) "Recarga EV" else "Gasolina / Comb.", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        },
                        modifier = Modifier.testTag("finance_expense_cat_fueling"),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MidnightBg,
                            labelColor = AlertAmber,
                            iconColor = AlertAmber
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = AlertAmber.copy(alpha = 0.45f)
                        )
                    )
                }

                // Atalhos rápidos de valor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("10", "20", "35", "50", "100").forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MidnightBg,
                            border = BorderStroke(
                                1.dp,
                                if (amountInput == preset) RodaYellow else BorderNavy
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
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
                                    color = RodaYellow,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = {
                            amountInput = it
                            validationError = null
                        },
                        label = { Text("Valor (R$)") },
                        placeholder = { Text("Ex: 25,00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = validationError != null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("finance_expense_amount_input"),
                        colors = financeFieldColors()
                    )
                    OutlinedTextField(
                        value = descriptionInput,
                        onValueChange = { descriptionInput = it },
                        label = { Text("Descrição") },
                        placeholder = { Text("Ex: Calibragem, café...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("finance_expense_desc_input"),
                        colors = financeFieldColors()
                    )
                }

                AnimatedVisibility(visible = validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AlertRed
                    )
                }

                Button(
                    onClick = {
                        val parsed = amountInput.replace(',', '.').toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            validationError = "Informe um valor maior que zero."
                        } else {
                            onRegisterExpense(selectedCategory, parsed, descriptionInput.trim())
                            amountInput = ""
                            descriptionInput = ""
                            validationError = null
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RodaYellow,
                        contentColor = MidnightBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("finance_expense_save_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Salvar Gasto",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
                }
            }
        }

        // Distribuição por Categoria (Despesas + Combustível/EV)
        if (expenses.isNotEmpty() || fuelings.isNotEmpty()) {
            val fuelTotal = fuelings.sumOf { it.totalPaid }
            val totalAll = (expenses.sumOf { it.amountBrl } + fuelTotal).coerceAtLeast(0.01)
            val grouped = remember(expenses, fuelings) {
                ExpenseCategory.entries.mapNotNull { cat ->
                    val sum = expenses.filter { it.category == cat.name }.sumOf { it.amountBrl }
                    if (sum > 0.0) cat to sum else null
                }.sortedByDescending { it.second }
            }
            if (grouped.isNotEmpty() || fuelTotal > 0.0) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CardNavy,
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_gastos_breakdown_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PieChart,
                                contentDescription = null,
                                tint = RodaYellow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Gastos por Categoria",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                        if (fuelTotal > 0.0) {
                            val fuelRatio = (fuelTotal / totalAll).toFloat().coerceIn(0f, 1f)
                            val animFuelRatio by animateFloatAsState(
                                targetValue = fuelRatio,
                                animationSpec = tween(550, easing = FastOutSlowInEasing),
                                label = "cat_ratio_fueling"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                            imageVector = if (isElectricVehicle) Icons.Filled.ElectricBolt else Icons.Filled.LocalGasStation,
                                            contentDescription = null,
                                            tint = AlertAmber,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isElectricVehicle) "Recarga EV" else "Gasolina / Combustível",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextPrimary
                                        )
                                    }
                                    Text(
                                        text = "${RodaFormatters.brl(fuelTotal)} (${(fuelRatio * 100f).toInt()}%)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = AlertAmber
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MidnightBg)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animFuelRatio)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Brush.horizontalGradient(listOf(RodaYellow, AlertAmber)))
                                    )
                                }
                            }
                        }
                        grouped.forEach { (cat, sum) ->
                            val ratio = (sum / totalAll).toFloat().coerceIn(0f, 1f)
                            val animRatio by animateFloatAsState(
                                targetValue = ratio,
                                animationSpec = tween(550, easing = FastOutSlowInEasing),
                                label = "cat_ratio_${cat.name}"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                            imageVector = expenseCategoryIcon(cat),
                                            contentDescription = null,
                                            tint = RodaYellow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = cat.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextPrimary
                                        )
                                    }
                                    Text(
                                        text = "${RodaFormatters.brl(sum)} (${(ratio * 100f).toInt()}%)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFFF8A9B)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MidnightBg)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animRatio)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(RodaPurple, Color(0xFFFF6B81))
                                                )
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Histórico Completo de Gastos + Abastecimentos
        val historyEntries = remember(expenses, fuelings) {
            (expenses.map { GastosHistoryEntry.ExtraExpense(it) } +
                fuelings.map { GastosHistoryEntry.Fueling(it) })
                .sortedByDescending { it.sortTimestamp }
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, BorderNavy),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("finance_gastos_list_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Histórico de Lançamentos (${historyEntries.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                if (historyEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MidnightBg)
                            .padding(16.dp)
                            .testTag("finance_gastos_empty_card")
                    ) {
                        Text(
                            text = "Nenhum gasto ou abastecimento registrado ainda. Use o formulário acima para lançar gasolina, café, lavagem, pedágio, pneu ou manutenção.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                } else {
                    historyEntries.forEachIndexed { idx, entry ->
                        when (entry) {
                            is GastosHistoryEntry.ExtraExpense -> {
                                val expense = entry.entity
                                val cat = runCatching { ExpenseCategory.valueOf(expense.category) }
                                    .getOrDefault(ExpenseCategory.OUTROS)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MidnightBg)
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("finance_expense_item_${expense.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = AlertRedContainer,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = expenseCategoryIcon(cat),
                                                contentDescription = cat.displayName,
                                                tint = Color(0xFFFF8A9B),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = expense.description.ifBlank { cat.displayName },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${cat.displayName} • ${RodaFormatters.dateTime(expense.timestampMillis)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "-${RodaFormatters.brl(expense.amountBrl)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color(0xFFFF6B81)
                                    )
                                    IconButton(
                                        onClick = { onDeleteExpense(expense.id) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("finance_delete_expense_${expense.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Remover gasto",
                                            tint = TextMuted
                                        )
                                    }
                                }
                            }

                            is GastosHistoryEntry.Fueling -> {
                                FinanceFuelingHistoryRow(
                                    fueling = entry.entity,
                                    onDeleteFueling = onDeleteFueling
                                )
                            }
                        }
                        if (idx < historyEntries.lastIndex) {
                            Spacer(Modifier.height(2.dp))
                        }
                    }
                }
            }
        }

        if (onGoToMetas != null) {
            OutlinedButton(
                onClick = onGoToMetas,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("finance_gastos_to_metas_button")
            ) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Configurar Metas Financeiras",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = RodaYellow
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinanceMetasConfigSection(
    config: RideEvaluationConfig,
    onUpdateFullGoalConfig: (
        monthlyGoalBrl: Double,
        plannedWorkDays: Int,
        enableCarryover: Boolean,
        targetPerKmBrl: Double,
        targetPerHourBrl: Double
    ) -> Unit
) {
    var monthlyInput by rememberSaveable(config.monthlyGoalBrl) {
        mutableStateOf(formatDecimalInput(config.monthlyGoalBrl))
    }
    var daysInput by rememberSaveable(config.plannedWorkDaysPerMonth) {
        mutableStateOf(config.plannedWorkDaysPerMonth.toString())
    }
    var dailyInput by rememberSaveable(config.dailyGoalBrl, config.monthlyGoalBrl, config.plannedWorkDaysPerMonth) {
        val effDaily = if (config.monthlyGoalBrl > 0.0 && config.plannedWorkDaysPerMonth > 0) {
            config.monthlyGoalBrl / config.plannedWorkDaysPerMonth.toDouble()
        } else {
            config.dailyGoalBrl
        }
        mutableStateOf(formatDecimalInput(effDaily))
    }
    var carryoverEnabled by rememberSaveable(config.enableGoalCarryover) {
        mutableStateOf(config.enableGoalCarryover)
    }
    var perKmInput by rememberSaveable(config.targetPerKmBrl) {
        mutableStateOf(formatDecimalInput(config.targetPerKmBrl))
    }
    var perHourInput by rememberSaveable(config.targetPerHourBrl) {
        mutableStateOf(formatDecimalInput(config.targetPerHourBrl))
    }
    var goalError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(config.monthlyGoalBrl, config.plannedWorkDaysPerMonth, config.enableGoalCarryover, config.targetPerKmBrl, config.targetPerHourBrl) {
        monthlyInput = formatDecimalInput(config.monthlyGoalBrl)
        daysInput = config.plannedWorkDaysPerMonth.toString()
        val effDaily = if (config.monthlyGoalBrl > 0.0 && config.plannedWorkDaysPerMonth > 0) {
            config.monthlyGoalBrl / config.plannedWorkDaysPerMonth.toDouble()
        } else {
            config.dailyGoalBrl
        }
        dailyInput = formatDecimalInput(effDaily)
        carryoverEnabled = config.enableGoalCarryover
        perKmInput = formatDecimalInput(config.targetPerKmBrl)
        perHourInput = formatDecimalInput(config.targetPerHourBrl)
    }

    val safeDays = (daysInput.toIntOrNull() ?: config.plannedWorkDaysPerMonth).coerceIn(1, 31)
    val parsedMonthly = monthlyInput.replace(',', '.').toDoubleOrNull() ?: config.monthlyGoalBrl
    val liveDailyPreview = if (parsedMonthly > 0.0) parsedMonthly / safeDays.toDouble() else config.dailyGoalBrl

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("finance_metas_config_card")
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(Color(0xFF1A1F46), CardNavy)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Configurar Metas & Ritmo",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Personalize sua meta diária, mensal, diluição automática e pisos de ganho",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            // Atalhos de Meta Diária
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Atalhos rápidos de Meta Diária:",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(150, 200, 250, 300, 400).forEach { presetDaily ->
                        val isSelected = kotlin.math.abs(liveDailyPreview - presetDaily) < 1.0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) RodaYellow else MidnightBg,
                            border = BorderStroke(1.dp, if (isSelected) RodaYellow else BorderNavy),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    dailyInput = presetDaily.toString()
                                    monthlyInput = formatDecimalInput(presetDaily * safeDays.toDouble())
                                    goalError = null
                                }
                                .testTag("finance_goal_preset_$presetDaily")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = "R$ $presetDaily/dia",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) MidnightBg else RodaYellow
                                )
                            }
                        }
                    }
                }
            }

            // Meta Diária e Dias/mês sincronizados
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = dailyInput,
                    onValueChange = { next ->
                        dailyInput = next
                        goalError = null
                        val d = next.replace(',', '.').toDoubleOrNull()
                        if (d != null && d > 0.0) {
                            monthlyInput = formatDecimalInput(d * safeDays.toDouble())
                        }
                    },
                    label = { Text("Meta Diária (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("finance_goal_daily_input"),
                    colors = financeFieldColors()
                )
                OutlinedTextField(
                    value = daysInput,
                    onValueChange = { next ->
                        daysInput = next.filter { it.isDigit() }.take(2)
                        goalError = null
                        val nextDays = daysInput.toIntOrNull()?.coerceIn(1, 31)
                        val d = dailyInput.replace(',', '.').toDoubleOrNull()
                        if (nextDays != null && d != null && d > 0.0) {
                            monthlyInput = formatDecimalInput(d * nextDays.toDouble())
                        }
                    },
                    label = { Text("Dias / mês") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("finance_goal_days_input"),
                    colors = financeFieldColors()
                )
            }

            OutlinedTextField(
                value = monthlyInput,
                onValueChange = { next ->
                    monthlyInput = next
                    goalError = null
                    val m = next.replace(',', '.').toDoubleOrNull()
                    if (m != null && m > 0.0) {
                        dailyInput = formatDecimalInput(m / safeDays.toDouble())
                    }
                },
                label = { Text("Meta Mensal Total (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("finance_goal_monthly_input"),
                colors = financeFieldColors()
            )

            // Resumo calculado em tempo real
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MidnightBg,
                border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = null,
                            tint = ProfitGreen,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "$safeDays dias ativos no mês",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = "Base: ${RodaFormatters.brl(liveDailyPreview)}/dia",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = RodaYellow
                    )
                }
            }

            HorizontalDivider(color = BorderNavy)

            // Diluição automática (Carryover)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = RodaPurple,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Diluição Automática de Metas",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "Recalcula a meta dos próximos dias caso você ultrapasse ou fique abaixo hoje.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = carryoverEnabled,
                    onCheckedChange = { carryoverEnabled = it },
                    modifier = Modifier.testTag("finance_goal_carryover_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MidnightBg,
                        checkedTrackColor = ProfitGreen,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = NightNavy
                    )
                )
            }

            HorizontalDivider(color = BorderNavy)

            // Metas de eficiência por KM e Hora
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Pisos de Desempenho (Semáforo & Termômetro)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = perKmInput,
                    onValueChange = { perKmInput = it; goalError = null },
                    label = { Text("Meta R$/km") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("finance_goal_per_km_input"),
                    colors = financeFieldColors()
                )
                OutlinedTextField(
                    value = perHourInput,
                    onValueChange = { perHourInput = it; goalError = null },
                    label = { Text("Meta R$/hora") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("finance_goal_per_hour_input"),
                    colors = financeFieldColors()
                )
            }

            AnimatedVisibility(visible = goalError != null) {
                Text(
                    text = goalError.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertRed
                )
            }

            Button(
                onClick = {
                    val m = monthlyInput.replace(',', '.').toDoubleOrNull()
                    val d = daysInput.toIntOrNull()?.coerceIn(1, 31)
                    val pKm = perKmInput.replace(',', '.').toDoubleOrNull() ?: config.targetPerKmBrl
                    val pHr = perHourInput.replace(',', '.').toDoubleOrNull() ?: config.targetPerHourBrl
                    if (m == null || m <= 0.0 || d == null) {
                        goalError = "Informe valores válidos para meta mensal e dias."
                    } else {
                        goalError = null
                        onUpdateFullGoalConfig(m, d, carryoverEnabled, pKm, pHr)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("finance_save_goals_button")
            ) {
                Text(
                    text = "Salvar Configurações de Metas",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        }
    }
}

@Composable
private fun ExpenseSummaryTile(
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
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun financeFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = RodaYellow,
    unfocusedLabelColor = TextMuted
)

private data class ExpensePeriodSummary(
    val todayTotal: Double,
    val weekTotal: Double,
    val monthTotal: Double
)

private fun computeExpensePeriodSummary(
    expenses: List<ExpenseEntity>,
    fuelings: List<FuelingEntity> = emptyList(),
    nowMillis: Long = System.currentTimeMillis()
): ExpensePeriodSummary {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStart = cal.timeInMillis
    val weekStart = todayStart - (6 * 86_400_000L)
    val monthCal = Calendar.getInstance().apply {
        timeInMillis = todayStart
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val monthStart = monthCal.timeInMillis

    return ExpensePeriodSummary(
        todayTotal = expenses.filter { it.timestampMillis >= todayStart }.sumOf { it.amountBrl } +
            fuelings.filter { it.timestampMillis >= todayStart }.sumOf { it.totalPaid },
        weekTotal = expenses.filter { it.timestampMillis >= weekStart }.sumOf { it.amountBrl } +
            fuelings.filter { it.timestampMillis >= weekStart }.sumOf { it.totalPaid },
        monthTotal = expenses.filter { it.timestampMillis >= monthStart }.sumOf { it.amountBrl } +
            fuelings.filter { it.timestampMillis >= monthStart }.sumOf { it.totalPaid }
    )
}

private fun formatDecimalInput(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale("pt", "BR"), "%.2f", value)
    }
}
