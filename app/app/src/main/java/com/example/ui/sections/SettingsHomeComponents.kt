package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal val SettingsScreenBg = Color(0xFF0B1021)
private val SettingsCardBg = Color(0xFF131A2E)
private val SettingsCardBorder = Color(0xFF1E293B)

enum class SettingsSection(val label: String) {
    OPERATION("OPERAÇÃO & SEMÁFORO"),
    VEHICLE("FINANCEIRO & VEÍCULO"),
    SYSTEM("SISTEMA")
}

enum class SettingsPage(
    val section: SettingsSection,
    val title: String,
    val icon: ImageVector,
    val accent: Color
) {
    OVERLAY(
        SettingsSection.OPERATION,
        "Overlay & Semáforo",
        Icons.Filled.Layers,
        RodaPurple
    ),
    ROBOT(
        SettingsSection.OPERATION,
        "Robô & Filtros de Corrida",
        Icons.Filled.SmartToy,
        RodaYellow
    ),
    NEIGHBORHOODS(
        SettingsSection.OPERATION,
        "Bairros & Zonas",
        Icons.Filled.LocationCity,
        Color(0xFF38BDF8)
    ),
    VEHICLE(
        SettingsSection.VEHICLE,
        "Consumo & Combustível",
        Icons.Filled.LocalGasStation,
        ProfitGreen
    ),
    PERMISSIONS(
        SettingsSection.SYSTEM,
        "Permissões do Aparelho",
        Icons.Filled.Shield,
        AlertAmber
    ),
    LICENSE(
        SettingsSection.SYSTEM,
        "Licença & Conexão",
        Icons.Filled.Https,
        Color(0xFF22D3EE)
    )
}

@Composable
fun SettingsHomeHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar",
                tint = TextPrimary
            )
        }
        Text(
            text = "Configurações",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = TextPrimary
        )
    }
}

@Composable
fun SettingsHomeSections(
    overlaySubtitle: String,
    neighborhoodCount: Int,
    consumptionKmPerLiter: Double?,
    config: RideEvaluationConfig,
    permissionsOk: Boolean,
    onUpdateFullGoalConfig: (
        monthlyGoalBrl: Double,
        plannedWorkDays: Int,
        enableCarryover: Boolean,
        targetPerKmBrl: Double,
        targetPerHourBrl: Double
    ) -> Unit,
    onSelect: (SettingsPage) -> Unit
) {
    val operationItems = listOf(
        SettingsPage.OVERLAY to overlaySubtitle,
        SettingsPage.ROBOT to "Regras de R$/km e plataformas",
        SettingsPage.NEIGHBORHOODS to "Classificação de regiões • $neighborhoodCount cadastrado(s)"
    )
    val vehicleItems = listOf(
        SettingsPage.VEHICLE to if (consumptionKmPerLiter != null && consumptionKmPerLiter > 0.0) {
            "${String.format("%.1f", consumptionKmPerLiter).replace('.', ',')} km/L • Custos operacionais"
        } else {
            "Média km/L e custos operacionais"
        }
    )
    val systemItems = listOf(
        SettingsPage.PERMISSIONS to "Acessibilidade e sobreposição de tela",
        SettingsPage.LICENSE to "Status do servidor e chave ativa"
    )

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionGroup("OPERAÇÃO & SEMÁFORO", operationItems, onSelect)
            SettingsPerformanceFloorsCard(
                config = config,
                onSave = onUpdateFullGoalConfig
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionGroup("FINANCEIRO & VEÍCULO", vehicleItems, onSelect)
            SettingsPaceAndDilutionCard(
                config = config,
                onSave = onUpdateFullGoalConfig
            )
        }
        SettingsSectionGroup("SISTEMA", systemItems, onSelect, permissionsOk = permissionsOk)
    }
}

@Composable
private fun SettingsPerformanceFloorsCard(
    config: RideEvaluationConfig,
    onSave: (Double, Int, Boolean, Double, Double) -> Unit
) {
    var perKm by remember(config.targetPerKmBrl) {
        mutableStateOf("%.2f".format(config.targetPerKmBrl).replace('.', ','))
    }
    var perHour by remember(config.targetPerHourBrl) {
        mutableStateOf("%.2f".format(config.targetPerHourBrl).replace('.', ','))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SettingsCardBg,
        border = BorderStroke(1.dp, SettingsCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_performance_floors_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Pisos de Desempenho",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Metas usadas pelo semáforo e pelo robô.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = perKm,
                    onValueChange = { perKm = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                    label = {
                        Text(
                            text = "Meta R$/km",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    prefix = { Text("R$ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = settingsFinanceFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("settings_target_per_km_input")
                )
                OutlinedTextField(
                    value = perHour,
                    onValueChange = { perHour = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                    label = {
                        Text(
                            text = "Meta R$/hora",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    prefix = { Text("R$ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = settingsFinanceFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("settings_target_per_hour_input")
                )
            }
            Button(
                onClick = {
                    val km = perKm.replace(',', '.').toDoubleOrNull()
                        ?: config.targetPerKmBrl
                    val hour = perHour.replace(',', '.').toDoubleOrNull()
                        ?: config.targetPerHourBrl
                    onSave(
                        config.monthlyGoalBrl,
                        config.plannedWorkDaysPerMonth,
                        config.enableGoalCarryover,
                        km,
                        hour
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_save_performance_floors")
            ) {
                Text(
                    text = "Salvar pisos",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SettingsPaceAndDilutionCard(
    config: RideEvaluationConfig,
    onSave: (Double, Int, Boolean, Double, Double) -> Unit
) {
    var days by remember(config.plannedWorkDaysPerMonth) {
        mutableStateOf(config.plannedWorkDaysPerMonth.coerceIn(1, 31).toString())
    }
    var carryover by remember(config.enableGoalCarryover) {
        mutableStateOf(config.enableGoalCarryover)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SettingsCardBg,
        border = BorderStroke(1.dp, SettingsCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_pace_dilution_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ritmo e Diluição",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = days,
                    onValueChange = { next -> days = next.filter { it.isDigit() }.take(2) },
                    label = {
                        Text(
                            text = "Dias ativos/mês",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = settingsFinanceFieldColors(),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(56.dp)
                        .testTag("settings_work_days_input")
                )
                Column(
                    modifier = Modifier.weight(1.1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Diluição Automática de Metas",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = carryover,
                            onCheckedChange = { carryover = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MidnightBg,
                                checkedTrackColor = RodaYellow
                            ),
                            modifier = Modifier.testTag("settings_goal_carryover_switch")
                        )
                    }
                    Text(
                        text = "Recalcula os próximos dias conforme o saldo",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Button(
                onClick = {
                    onSave(
                        config.monthlyGoalBrl,
                        (days.toIntOrNull() ?: config.plannedWorkDaysPerMonth).coerceIn(1, 31),
                        carryover,
                        config.targetPerKmBrl,
                        config.targetPerHourBrl
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_save_pace_dilution")
            ) {
                Text(
                    text = "Salvar ritmo",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun settingsFinanceFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedContainerColor = MidnightBg,
    unfocusedContainerColor = MidnightBg,
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = SettingsCardBorder,
    focusedLabelColor = RodaYellow,
    unfocusedLabelColor = TextMuted,
    cursorColor = RodaYellow,
    focusedPrefixColor = TextPrimary,
    unfocusedPrefixColor = TextMuted
)

@Composable
private fun SettingsSectionGroup(
    title: String,
    items: List<Pair<SettingsPage, String>>,
    onSelect: (SettingsPage) -> Unit,
    permissionsOk: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            ),
            color = TextMuted,
            modifier = Modifier.padding(start = 2.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SettingsCardBg,
            border = BorderStroke(1.dp, SettingsCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                items.forEachIndexed { index, (page, subtitle) ->
                    SettingsRow(
                        page = page,
                        subtitle = subtitle,
                        permissionsOk = permissionsOk,
                        onClick = { onSelect(page) }
                    )
                    if (index < items.lastIndex) {
                        HorizontalDivider(
                            color = SettingsCardBorder.copy(alpha = 0.7f),
                            thickness = 1.dp,
                            modifier = Modifier.padding(start = 64.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    page: SettingsPage,
    subtitle: String,
    permissionsOk: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("settings_item_${page.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = page.accent.copy(alpha = 0.16f),
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                tint = page.accent,
                modifier = Modifier.padding(9.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = page.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.size(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (page == SettingsPage.PERMISSIONS) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (permissionsOk) ProfitGreen.copy(alpha = 0.16f) else AlertAmber.copy(alpha = 0.16f),
                border = BorderStroke(
                    1.dp,
                    if (permissionsOk) ProfitGreen.copy(alpha = 0.55f) else AlertAmber.copy(alpha = 0.55f)
                )
            ) {
                Text(
                    text = if (permissionsOk) "OK" else "Pendente",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (permissionsOk) ProfitGreen else AlertAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun SettingsDetailHeader(page: SettingsPage, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().background(SettingsScreenBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_detail_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = TextPrimary
                )
            }
            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider(color = SettingsCardBorder)
        Spacer(modifier = Modifier.padding(top = 4.dp))
    }
}
