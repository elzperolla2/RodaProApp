package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.MaintenanceCategory
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.maintenance.MaintenanceAlertStatus
import com.example.domain.maintenance.MaintenanceItemEvaluation
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.RodaScreenHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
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
fun MaintenanceScreen(
    uiState: SectionsUiState,
    snackbarHostState: SnackbarHostState,
    onAddMaintenanceItem: (String, MaintenanceCategory, Double, Double, String) -> Unit,
    onRecordMaintenanceService: (MaintenanceItemEntity, Double, Double, String) -> Unit,
    onDeleteMaintenanceItem: (Long) -> Unit,
    onLoadSuggestedTemplates: () -> Unit,
    // "Editar veículo" é atalho exato para o grupo 1 de Ajustes.
    onNavigateToCarGroup: () -> Unit,
    // Seta de voltar quando empilhada (Início/grupo 1) ou no celular;
    // nulo na aba do rail (tablet).
    onNavigateBack: (() -> Unit)? = null,
    onClearFeedback: () -> Unit
) {
    val summary = uiState.maintenanceSummary
    val indicators = uiState.vehicleIndicators
    val isEv = indicators.propulsionType == VehiclePropulsionType.ELECTRIC

    var showAddDialog by remember { mutableStateOf(false) }
    var serviceTargetItem by remember { mutableStateOf<MaintenanceItemEntity?>(null) }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("maintenance_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Live GPS Odometer
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onNavigateBack != null) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.size(48.dp).testTag("maintenance_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
            RodaScreenHeader(
                title = "Manutenção",
                subtitle = "Odômetro GPS: ${RodaFormatters.km(summary.liveVehicleOdometerKm)}",
                icon = Icons.Filled.Build,
                iconTint = RodaYellow,
                trailingContent = {
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp).testTag("maintenance_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Novo", maxLines = 1)
                    }
                }
            )
                }
            }
        }

        // Alert Banner when items are due or soon
        if (summary.overdueCount > 0 || summary.warningCount > 0) {
            item {
                val hasOverdue = summary.overdueCount > 0
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (hasOverdue) AlertRedContainer else AlertAmberContainer,
                    border = BorderStroke(1.dp, if (hasOverdue) AlertRed else AlertAmber)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (hasOverdue) AlertRed else AlertAmber
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = buildString {
                                if (summary.overdueCount > 0) {
                                    append("${summary.overdueCount} revisão(ões) vencida(s)")
                                }
                                if (summary.overdueCount > 0 && summary.warningCount > 0) append(" • ")
                                if (summary.warningCount > 0) {
                                    append("${summary.warningCount} próxima(s) do limite")
                                }
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Cost per KM breakdown & EV Propulsion card
        item {
            RodaNorteCard(modifier = Modifier.testTag("maintenance_cost_breakdown_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isEv) Icons.Filled.Bolt else Icons.Filled.Build,
                            contentDescription = null,
                            tint = if (isEv) ProfitGreen else RodaPurple,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("COMPOSIÇÃO DO CUSTO POR KM", style = MaterialTheme.typography.labelLarge, color = RodaPurple)
                            Text(
                                text = "Motorização: ${indicators.propulsionType.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                    TextButton(onClick = onNavigateToCarGroup, modifier = Modifier.testTag("maintenance_edit_vehicle_button")) {
                        Text("Editar veículo", color = RodaYellow)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                CostBreakdownRow(
                    label = if (isEv) "Energia elétrica (R$/kWh)" else "Combustível (R$/L)",
                    value = indicators.fuelCostPerKmBrl?.let { "${RodaFormatters.brl(it)}/km" } ?: "Sem base ainda"
                )
                CostBreakdownRow(
                    label = "Manutenção preventiva estimada",
                    value = "${RodaFormatters.brl(indicators.maintenanceCostPerKmBrl)}/km"
                )
                CostBreakdownRow(
                    label = "Pneus e rodízio",
                    value = "${RodaFormatters.brl(indicators.tireCostPerKmBrl)}/km"
                )
                CostBreakdownRow(
                    label = "Depreciação do veículo",
                    value = "${RodaFormatters.brl(indicators.depreciationPerKmBrl)}/km"
                )

                HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custo operacional total/km",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = indicators.costPerKmBrl?.let { "${RodaFormatters.brl(it)}/km" } ?: "--",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RodaYellow
                    )
                }

                if (summary.totalSpentBrl > 0.0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            append("Total já investido em serviços: ${RodaFormatters.brl(summary.totalSpentBrl)}")
                            summary.measuredMaintenanceCostPerKmBrl?.let {
                                append(" (${RodaFormatters.brl(it)}/km real)")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ProfitGreen
                    )
                }
            }
        }

        // Empty state OR Maintenance Items list
        if (summary.evaluatedItems.isEmpty()) {
            item {
                RodaNorteCard(modifier = Modifier.testTag("maintenance_empty_card")) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.Build,
                            contentDescription = null,
                            tint = RodaPurple,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "Nenhum item de manutenção monitorado",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Monitore óleo, pneus, freios ou bateria EV pelo odômetro/GPS. Carregue o plano preventivo recomendado para ${indicators.propulsionType.displayName} ou adicione manualmente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onLoadSuggestedTemplates,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("maintenance_load_templates_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RodaPurple, contentColor = TextPrimary)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Carregar Plano (${indicators.propulsionType.displayName})")
                        }
                    }
                }
            }
        } else {
            items(summary.evaluatedItems, key = { it.item.id }) { eval ->
                MaintenanceEvaluationCard(
                    evaluation = eval,
                    onRecordService = { serviceTargetItem = eval.item },
                    onDelete = { onDeleteMaintenanceItem(eval.item.id) }
                )
            }
        }

        // Recent maintenance service logs
        if (uiState.maintenanceLogs.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Histórico de Serviços Realizados", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
            }
            items(uiState.maintenanceLogs.take(15), key = { it.id }) { log ->
                RodaNorteCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(log.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            RodaFormatters.brl(log.costBrl),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RodaYellow
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "${RodaFormatters.km(log.odometerKm)} • ${RodaFormatters.dateOnly(log.timestampMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    if (log.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(log.notes, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showAddDialog) {
        AddMaintenanceItemDialog(
            defaultOdometerKm = summary.liveVehicleOdometerKm,
            isElectricDefault = isEv,
            onConfirm = { title, category, intervalKm, lastOdo, notes ->
                showAddDialog = false
                onAddMaintenanceItem(title, category, intervalKm, lastOdo, notes)
            },
            onDismiss = { showAddDialog = false }
        )
    }

    serviceTargetItem?.let { item ->
        RecordServiceDialog(
            item = item,
            defaultOdometerKm = summary.liveVehicleOdometerKm,
            onConfirm = { costBrl, currentOdo, notes ->
                serviceTargetItem = null
                onRecordMaintenanceService(item, costBrl, currentOdo, notes)
            },
            onDismiss = { serviceTargetItem = null }
        )
    }
}

@Composable
private fun CostBreakdownRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
    }
}

@Composable
private fun MaintenanceEvaluationCard(
    evaluation: MaintenanceItemEvaluation,
    onRecordService: () -> Unit,
    onDelete: () -> Unit
) {
    val item = evaluation.item
    val statusColor = when (evaluation.status) {
        MaintenanceAlertStatus.EM_DIA -> ProfitGreen
        MaintenanceAlertStatus.ATENCAO -> AlertAmber
        MaintenanceAlertStatus.VENCIDA -> AlertRed
    }
    val statusBg = when (evaluation.status) {
        MaintenanceAlertStatus.EM_DIA -> ProfitGreenContainer
        MaintenanceAlertStatus.ATENCAO -> AlertAmberContainer
        MaintenanceAlertStatus.VENCIDA -> AlertRedContainer
    }
    val catLabel = runCatching { MaintenanceCategory.valueOf(item.category).displayName }
        .getOrDefault(item.category)

    RodaNorteCard(
        borderColor = if (evaluation.status == MaintenanceAlertStatus.EM_DIA) BorderNavy else statusColor.copy(alpha = 0.65f),
        modifier = Modifier.testTag("maintenance_item_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "$catLabel • A cada ${RodaFormatters.km(item.intervalKm)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            StatusPill(
                text = evaluation.status.label,
                dotColor = statusColor,
                containerColor = statusBg,
                textColor = statusColor
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { evaluation.wearRatio.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = statusColor,
            trackColor = MidnightBg
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Rodado: ${RodaFormatters.km(evaluation.kmSinceLastService)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Text(
                text = if (evaluation.kmRemaining <= 0.0) {
                    "Vencida há ${RodaFormatters.km(-evaluation.kmRemaining)}"
                } else {
                    "Faltam ${RodaFormatters.km(evaluation.kmRemaining)}"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = statusColor
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRecordService,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ProfitGreen),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ProfitGreen),
                modifier = Modifier.height(48.dp).testTag("maintenance_service_btn_${item.id}")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Registrar Troca / Serviço")
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remover item", tint = AlertRed)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddMaintenanceItemDialog(
    defaultOdometerKm: Double,
    isElectricDefault: Boolean,
    onConfirm: (String, MaintenanceCategory, Double, Double, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember {
        mutableStateOf(if (isElectricDefault) MaintenanceCategory.BATERIA_EV else MaintenanceCategory.MOTOR)
    }
    var intervalKm by remember { mutableStateOf("10000") }
    var lastOdo by remember {
        mutableStateOf(if (defaultOdometerKm > 0.0) "%.0f".format(defaultOdometerKm) else "0")
    }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Novo Item Preventivo", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Item (ex: Óleo do Motor / Pneus)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("maint_add_title_input"),
                    colors = dialogFieldColors()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MaintenanceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaPurple,
                                selectedLabelColor = TextPrimary,
                                containerColor = CardNavy,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = intervalKm,
                        onValueChange = { intervalKm = it; error = null },
                        label = { Text("Intervalo (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = dialogFieldColors()
                    )
                    OutlinedTextField(
                        value = lastOdo,
                        onValueChange = { lastOdo = it; error = null },
                        label = { Text("Última troca (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = dialogFieldColors()
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observação (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val intVal = intervalKm.replace(',', '.').toDoubleOrNull()
                    val lastVal = lastOdo.replace(',', '.').toDoubleOrNull()
                    when {
                        title.isBlank() -> error = "Informe o nome do item."
                        intVal == null || intVal <= 0.0 -> error = "Intervalo inválido."
                        lastVal == null || lastVal < 0.0 -> error = "Odômetro inválido."
                        else -> onConfirm(title, selectedCategory, intVal, lastVal, notes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                modifier = Modifier.testTag("maint_add_confirm_button")
            ) {
                Text("Adicionar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun RecordServiceDialog(
    item: MaintenanceItemEntity,
    defaultOdometerKm: Double,
    onConfirm: (Double, Double, String) -> Unit,
    onDismiss: () -> Unit
) {
    var costInput by remember { mutableStateOf("") }
    var odoInput by remember {
        mutableStateOf(
            if (defaultOdometerKm > 0.0) "%.0f".format(defaultOdometerKm)
            else "%.0f".format(item.lastServiceOdometerKm)
        )
    }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Registrar: ${item.title}", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = costInput,
                    onValueChange = { costInput = it; error = null },
                    label = { Text("Valor gasto (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("maint_service_cost_input"),
                    colors = dialogFieldColors()
                )
                OutlinedTextField(
                    value = odoInput,
                    onValueChange = { odoInput = it; error = null },
                    label = { Text("Odômetro atual (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Oficina / Peça (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cost = costInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val odo = odoInput.replace(',', '.').toDoubleOrNull()
                    when {
                        cost < 0.0 -> error = "Valor inválido."
                        odo == null || odo < 0.0 -> error = "Informe o odômetro válido."
                        else -> onConfirm(cost, odo, notes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg),
                modifier = Modifier.testTag("maint_service_confirm_button")
            ) {
                Text("Salvar Serviço")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
