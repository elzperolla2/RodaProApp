package com.example.ui.sections

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.security.BiometricHardwareStatus
import com.example.data.local.VehiclePropulsionType
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.RideEvaluationConfig
import com.example.service.SystemPermissionsHelper
import com.example.service.SystemPermissionsSnapshot
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.neighborhoodRiskColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun SettingsNeighborhoodsSubPage(
    uiState: SectionsUiState,
    onUpsertNeighborhoodRule: (Long, String, NeighborhoodRisk, String) -> Unit,
    onDeleteNeighborhoodRule: (Long) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newRisk by remember { mutableStateOf(NeighborhoodRisk.RUIM) }
    var newNote by remember { mutableStateOf("") }
    var riskFilter by rememberSaveable { mutableStateOf<NeighborhoodRisk?>(null) }

    val filteredRules = remember(uiState.neighborhoodRules, riskFilter) {
        if (riskFilter == null) uiState.neighborhoodRules
        else uiState.neighborhoodRules.filter { it.riskLevel == riskFilter!!.name }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RodaNorteCard(modifier = Modifier.testTag("settings_neighborhoods_card")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AddLocationAlt, contentDescription = null, tint = RodaYellow)
                Text("Cadastrar novo bairro", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Nome do bairro (ex: Nova Brasília)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("settings_neighborhood_name_input"),
                colors = settingsFieldColors()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(NeighborhoodRisk.BOM, NeighborhoodRisk.MEDIO, NeighborhoodRisk.RUIM).forEach { risk ->
                    val riskColor = neighborhoodRiskColor(risk)
                    FilterChip(
                        selected = newRisk == risk,
                        onClick = { newRisk = risk },
                        label = { Text(risk.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = riskColor,
                            selectedLabelColor = MidnightBg,
                            containerColor = MidnightBg,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = newNote,
                onValueChange = { newNote = it },
                label = { Text("Motivo / observação (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = settingsFieldColors()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (newName.isNotBlank()) {
                        onUpsertNeighborhoodRule(0L, newName, newRisk, newNote)
                        newName = ""
                        newNote = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_add_neighborhood_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
            ) {
                Text("Adicionar Bairro", fontWeight = FontWeight.Bold)
            }
        }

        RodaNorteCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationCity, contentDescription = null, tint = ProfitGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bairros Mapeados (${filteredRules.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = riskFilter == null,
                    onClick = { riskFilter = null },
                    label = { Text("Todos", style = MaterialTheme.typography.labelSmall) }
                )
                listOf(NeighborhoodRisk.BOM, NeighborhoodRisk.MEDIO, NeighborhoodRisk.RUIM).forEach { r ->
                    FilterChip(
                        selected = riskFilter == r,
                        onClick = { riskFilter = r },
                        label = { Text(r.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            filteredRules.forEach { rule ->
                val risk = runCatching { NeighborhoodRisk.valueOf(rule.riskLevel) }.getOrDefault(NeighborhoodRisk.MEDIO)
                val rColor = neighborhoodRiskColor(risk)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, rColor.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = if (rule.notes.isNotBlank()) "${risk.label} • ${rule.notes}" else risk.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = rColor
                            )
                        }
                        IconButton(onClick = { onDeleteNeighborhoodRule(rule.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remover bairro", tint = AlertRed)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsVehicleSubPage(
    uiState: SectionsUiState,
    onSaveFullVehicleProfile: (
        String, String, Double, Double, Double, Double,
        VehiclePropulsionType, Double, Double, Double, Double, Double
    ) -> Unit
) {
    val profile = uiState.vehicleProfile
    var propulsionType by remember(profile) {
        mutableStateOf(
            profile?.propulsionType?.let { runCatching { VehiclePropulsionType.valueOf(it) }.getOrNull() }
                ?: VehiclePropulsionType.COMBUSTION
        )
    }
    var model by remember(profile) { mutableStateOf(profile?.vehicleModel ?: "") }
    var plate by remember(profile) { mutableStateOf(profile?.plate ?: "") }
    var currentOdometer by remember(profile) {
        mutableStateOf(profile?.currentOdometerKm?.let { if (it > 0) "%.1f".format(it).replace(',', '.') else "" } ?: "")
    }
    var tankLiters by remember(profile) { mutableStateOf(profile?.tankCapacityLiters?.let { if (it > 0) it.toString() else "50" } ?: "50") }
    var refConsumption by remember(profile) { mutableStateOf(profile?.referenceConsumptionKmPerL?.let { if (it > 0) it.toString() else "" } ?: "") }
    var batteryCapacityKwh by remember(profile) { mutableStateOf(profile?.batteryCapacityKwh?.let { if (it > 0) it.toString() else "60" } ?: "60") }
    var refEfficiencyKwh by remember(profile) { mutableStateOf(profile?.referenceEfficiencyKmPerKwh?.let { if (it > 0) it.toString() else "6.5" } ?: "6.5") }
    var dailyFixed by remember(profile) { mutableStateOf(profile?.dailyFixedCostBrl?.let { if (it > 0) it.toString() else "" } ?: "") }
    var maintenancePerKm by remember(profile) { mutableStateOf(profile?.maintenanceCostPerKmBrl?.let { if (it > 0) it.toString() else "" } ?: "") }
    var tireCostPerKm by remember(profile) { mutableStateOf(profile?.tireCostPerKmBrl?.let { if (it > 0) it.toString() else "" } ?: "") }
    var depreciationPerKm by remember(profile) { mutableStateOf(profile?.depreciationPerKmBrl?.let { if (it > 0) it.toString() else "" } ?: "") }

    RodaNorteCard(modifier = Modifier.testTag("settings_vehicle_card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = RodaPurple)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Veículo, EV & Custos/km", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VehiclePropulsionType.entries.forEach { type ->
                FilterChip(
                    selected = propulsionType == type,
                    onClick = { propulsionType = type },
                    label = { Text(type.displayName) },
                    modifier = Modifier.testTag("settings_propulsion_${type.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (type == VehiclePropulsionType.ELECTRIC) ProfitGreen else RodaYellow,
                        selectedLabelColor = MidnightBg,
                        containerColor = MidnightBg,
                        labelColor = TextSecondary
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Modelo") }, singleLine = true, modifier = Modifier.weight(1.4f), colors = settingsFieldColors())
            OutlinedTextField(value = plate, onValueChange = { plate = it }, label = { Text("Placa") }, singleLine = true, modifier = Modifier.weight(1f), colors = settingsFieldColors())
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = currentOdometer,
            onValueChange = { currentOdometer = it },
            label = { Text("Odômetro atual (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_vehicle_odometer_input"),
            colors = settingsFieldColors()
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (propulsionType != VehiclePropulsionType.ELECTRIC) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = tankLiters, onValueChange = { tankLiters = it }, label = { Text("Tanque (L)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f), colors = settingsFieldColors())
                OutlinedTextField(value = refConsumption, onValueChange = { refConsumption = it }, label = { Text("Consumo (km/L)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f), colors = settingsFieldColors())
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (propulsionType == VehiclePropulsionType.ELECTRIC || propulsionType == VehiclePropulsionType.HYBRID) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = batteryCapacityKwh, onValueChange = { batteryCapacityKwh = it }, label = { Text("Bateria (kWh)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f).testTag("settings_ev_battery_input"), colors = settingsFieldColors())
                OutlinedTextField(value = refEfficiencyKwh, onValueChange = { refEfficiencyKwh = it }, label = { Text("Consumo (km/kWh)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f).testTag("settings_ev_efficiency_input"), colors = settingsFieldColors())
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = dailyFixed, onValueChange = { dailyFixed = it }, label = { Text("Fixo/dia (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f), colors = settingsFieldColors())
            OutlinedTextField(value = maintenancePerKm, onValueChange = { maintenancePerKm = it }, label = { Text("Manut./km (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f), colors = settingsFieldColors())
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = tireCostPerKm, onValueChange = { tireCostPerKm = it }, label = { Text("Pneus/km (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f), colors = settingsFieldColors())
            OutlinedTextField(value = depreciationPerKm, onValueChange = { depreciationPerKm = it }, label = { Text("Deprec./km (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f), colors = settingsFieldColors())
        }
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = {
                onSaveFullVehicleProfile(
                    model, plate,
                    tankLiters.replace(',', '.').toDoubleOrNull() ?: 50.0,
                    refConsumption.replace(',', '.').toDoubleOrNull() ?: 0.0,
                    dailyFixed.replace(',', '.').toDoubleOrNull() ?: 0.0,
                    maintenancePerKm.replace(',', '.').toDoubleOrNull() ?: 0.0,
                    propulsionType,
                    currentOdometer.replace(',', '.').toDoubleOrNull() ?: 0.0,
                    batteryCapacityKwh.replace(',', '.').toDoubleOrNull() ?: 60.0,
                    refEfficiencyKwh.replace(',', '.').toDoubleOrNull() ?: 6.5,
                    tireCostPerKm.replace(',', '.').toDoubleOrNull() ?: 0.0,
                    depreciationPerKm.replace(',', '.').toDoubleOrNull() ?: 0.0
                )
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_vehicle_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
        ) {
            Text("Salvar Parâmetros do Veículo", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun SettingsSystemSubPage(
    uiState: SectionsUiState,
    permissionsSnapshot: SystemPermissionsSnapshot,
    onRequestLocation: () -> Unit,
    onRequestNotifications: () -> Unit,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onUpdateHttpsUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val config = uiState.overlayRobotConfig
    var httpsInput by remember(uiState.configuredHttpsUrl) { mutableStateOf(uiState.configuredHttpsUrl) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RodaNorteCard(modifier = Modifier.testTag("settings_permissions_card")) {
            Text("Permissões do Sistema", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            PermissionStatusRow("Localização GPS (km automático)", permissionsSnapshot.locationGranted, "Permitir", onRequestLocation)
            CostToggleRow(
                title = "Gravar distância por GPS",
                checked = config.useGpsJourneyTracking,
                onCheckedChange = { checked -> onUpdateOverlayConfig { it.copy(useGpsJourneyTracking = checked) } }
            )
            PermissionStatusRow("Overlay (sobrepor outros apps)", permissionsSnapshot.overlayGranted, "Ativar") {
                SystemPermissionsHelper.openOverlaySettings(context)
            }
            PermissionStatusRow("Notificações em segundo plano", permissionsSnapshot.backgroundNotificationsGranted, "Ativar") {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) onRequestNotifications()
                else SystemPermissionsHelper.openNotificationSettings(context)
            }
            PermissionStatusRow("Bateria (otimização desativada)", permissionsSnapshot.batteryOptimizationIgnored, "Liberar") {
                SystemPermissionsHelper.openBatteryOptimizationSettings(context)
            }
            PermissionStatusRow("Acessibilidade (leitura & aceite)", permissionsSnapshot.accessibilityEnabled, "Configurar") {
                SystemPermissionsHelper.openAccessibilitySettings(context)
            }
        }

        RodaNorteCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = RodaYellow)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Autenticação Biométrica", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = when (uiState.biometricHardwareStatus) {
                                BiometricHardwareStatus.AVAILABLE -> "Digital ou face ativa neste aparelho"
                                BiometricHardwareStatus.NONE_ENROLLED -> "Cadastre uma biometria no Android"
                                BiometricHardwareStatus.UNAVAILABLE -> "Sensor indisponível"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
                Switch(
                    checked = uiState.isBiometricEnabled,
                    enabled = uiState.biometricHardwareStatus == BiometricHardwareStatus.AVAILABLE,
                    onCheckedChange = onToggleBiometric,
                    colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaYellow),
                    modifier = Modifier.testTag("settings_biometric_switch")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = BorderNavy)
            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Https, contentDescription = null, tint = ProfitGreen)
                Text("Conexão Backend HTTPS", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = httpsInput,
                onValueChange = { httpsInput = it },
                label = { Text("URL HTTPS do servidor / túnel") },
                placeholder = { Text("https://seu-tunel.trycloudflare.com/") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = settingsFieldColors()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onUpdateHttpsUrl(httpsInput) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Atualizar URL HTTPS", color = TextPrimary)
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (granted) ProfitGreen else AlertAmber,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$label: ${if (granted) "OK" else "Pendente"}",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) TextPrimary else TextSecondary
            )
        }
        if (!granted) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = RodaYellow, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
