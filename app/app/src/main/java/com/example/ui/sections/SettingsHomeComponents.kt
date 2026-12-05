package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Payments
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
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal val SettingsScreenBg = Color(0xFF0B1021)
private val SettingsCardBg = Color(0xFF131A2E)
private val SettingsCardBorder = Color(0xFF232C45)

enum class SettingsSection(val label: String) {
    OPERATION("OPERAÇÃO & SEMÁFORO"),
    VEHICLE("VEÍCULO & CUSTOS"),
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
    GOALS(
        SettingsSection.VEHICLE,
        "Metas Financeiras",
        Icons.Filled.Payments,
        RodaYellow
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
    dailyGoalBrl: Double,
    targetPerKmBrl: Double,
    permissionsOk: Boolean,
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
        },
        SettingsPage.GOALS to "${RodaFormatters.brl(dailyGoalBrl)}/dia • mín. ${RodaFormatters.brl(targetPerKmBrl)}/km"
    )
    val systemItems = listOf(
        SettingsPage.PERMISSIONS to "Acessibilidade e sobreposição de tela",
        SettingsPage.LICENSE to "Status do servidor e chave ativa"
    )

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSectionGroup("OPERAÇÃO & SEMÁFORO", operationItems, onSelect)
        SettingsSectionGroup("VEÍCULO & CUSTOS", vehicleItems, onSelect)
        SettingsSectionGroup("SISTEMA", systemItems, onSelect, permissionsOk = permissionsOk)
    }
}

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

@Composable
fun SettingsGoalsContent(
    config: RideEvaluationConfig,
    onSave: (monthlyGoalBrl: Double, plannedWorkDays: Int, enableCarryover: Boolean, targetPerKmBrl: Double, targetPerHourBrl: Double) -> Unit
) {
    var monthly by remember(config.monthlyGoalBrl) {
        mutableStateOf(if (config.monthlyGoalBrl > 0) "%.2f".format(config.monthlyGoalBrl).replace('.', ',') else "")
    }
    var days by remember(config.plannedWorkDaysPerMonth) {
        mutableStateOf(config.plannedWorkDaysPerMonth.coerceIn(1, 31).toString())
    }
    var carryover by remember(config.enableGoalCarryover) { mutableStateOf(config.enableGoalCarryover) }
    var perKm by remember(config.targetPerKmBrl) {
        mutableStateOf("%.2f".format(config.targetPerKmBrl).replace('.', ','))
    }
    var perHour by remember(config.targetPerHourBrl) {
        mutableStateOf("%.2f".format(config.targetPerHourBrl).replace('.', ','))
    }
    var error by remember { mutableStateOf<String?>(null) }

    val monthlyValue = monthly.replace(',', '.').toDoubleOrNull()
    val daysValue = days.toIntOrNull()?.coerceIn(1, 31)
    val dailyPreview = if (monthlyValue != null && monthlyValue > 0 && daysValue != null) {
        monthlyValue / daysValue
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SettingsCardBg,
        border = BorderStroke(1.dp, SettingsCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Meta mensal e piso de ganho",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            Text(
                text = "A meta mensal é diluída pelos dias trabalhados. O piso de R$/km e R$/h alimenta o semáforo.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthly,
                    onValueChange = { monthly = it; error = null },
                    label = { Text("Meta mensal (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("settings_goal_monthly_input"),
                    colors = settingsGoalFieldColors()
                )
                OutlinedTextField(
                    value = days,
                    onValueChange = { next ->
                        days = next.filter { it.isDigit() }.take(2)
                        error = null
                    },
                    label = { Text("Dias/mês") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.width(110.dp).testTag("settings_goal_days_input"),
                    colors = settingsGoalFieldColors()
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = perKm,
                    onValueChange = { perKm = it; error = null },
                    label = { Text("Mínimo R$/km") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("settings_goal_per_km_input"),
                    colors = settingsGoalFieldColors()
                )
                OutlinedTextField(
                    value = perHour,
                    onValueChange = { perHour = it; error = null },
                    label = { Text("Mínimo R$/h") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("settings_goal_per_hour_input"),
                    colors = settingsGoalFieldColors()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Diluir saldo automaticamente", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text(
                        "O que faltar em um dia é redistribuído nos próximos.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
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

            if (dailyPreview != null) {
                Text(
                    text = "Meta diária resultante: ${RodaFormatters.brl(dailyPreview)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ProfitGreen
                )
            }
            if (!error.isNullOrBlank()) {
                Text(
                    text = error.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertRed
                )
            }

            Button(
                onClick = {
                    val m = monthly.replace(',', '.').toDoubleOrNull()
                    val d = days.toIntOrNull()
                    val km = perKm.replace(',', '.').toDoubleOrNull()
                    val hour = perHour.replace(',', '.').toDoubleOrNull()
                    if (m == null || m <= 0.0) {
                        error = "Informe uma meta mensal maior que zero."
                    } else if (d == null || d !in 1..31) {
                        error = "Informe os dias trabalhados (1 a 31)."
                    } else if (km == null || km < 0.5) {
                        error = "O mínimo por km deve ser pelo menos R$ 0,50."
                    } else if (hour == null || hour < 10.0) {
                        error = "O mínimo por hora deve ser pelo menos R$ 10,00."
                    } else {
                        error = null
                        onSave(m, d, carryover, km, hour)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_goal_save_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                )
            ) {
                Text("Salvar metas", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun settingsGoalFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MidnightBg,
    unfocusedContainerColor = MidnightBg,
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = BorderNavy,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = RodaYellow,
    focusedLabelColor = RodaYellow,
    unfocusedLabelColor = TextMuted
)
