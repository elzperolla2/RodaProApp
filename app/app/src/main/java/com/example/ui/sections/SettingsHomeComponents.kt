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
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

internal val SettingsScreenBg = Color(0xFF0B1021)
private val SettingsCardBg = Color(0xFF131A2E)
private val SettingsCardBorder = Color(0xFF1E293B)

enum class SettingsSection(val label: String) {
    OPERATION("OPERAÇÃO & SEMÁFORO"),
    VEHICLE("CUSTOS & METAS"),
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
        "Custos e Avaliação de Corridas",
        Icons.Filled.Calculate,
        ProfitGreen
    ),
    METAS(
        SettingsSection.VEHICLE,
        "Metas & Ritmo",
        Icons.Filled.Flag,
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
    ),
    UPDATES(
        SettingsSection.SYSTEM,
        "Atualizações do App",
        Icons.Filled.SystemUpdate,
        Color(0xFF38BDF8)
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
    vehicleCostPerKm: Double?,
    config: RideEvaluationConfig,
    permissionsOk: Boolean,
    robotEnabled: Boolean,
    isOnline: Boolean,
    subscriptionStatus: String?,
    onSelect: (SettingsPage) -> Unit
) {
    val br = java.util.Locale("pt", "BR")
    val dailyGoal = config.dailyGoalBrl.takeIf { it > 0.0 }
        ?: (config.monthlyGoalBrl / config.plannedWorkDaysPerMonth.coerceAtLeast(1)).coerceAtLeast(0.0)
    val operationItems = listOf(
        SettingsPage.OVERLAY to overlaySubtitle,
        SettingsPage.ROBOT to if (robotEnabled) {
            "${PlatformCatalog.allSpecs.size} plataformas • regras e bloqueios"
        } else {
            "Robô desativado • ${PlatformCatalog.allSpecs.size} plataformas"
        },
        SettingsPage.NEIGHBORHOODS to "$neighborhoodCount mapeados"
    )
    val vehicleItems = listOf(
        SettingsPage.VEHICLE to buildString {
            if (vehicleCostPerKm != null && vehicleCostPerKm > 0.0) {
                append("Variável R$ ")
                append(String.format(br, "%.2f", vehicleCostPerKm))
                append("/km")
            } else {
                append("Custo a definir")
            }
            append(" • mínimo R$ ")
            append(String.format(br, "%.2f", config.targetPerKmBrl))
            append("/km")
            append(" • ideal R$ ")
            append(String.format(br, "%.2f", config.greatPerKmBrl))
            append("/km")
        },
        SettingsPage.METAS to buildString {
            append("R$ ")
            append(String.format(br, "%.2f", dailyGoal))
            append("/dia • ")
            append(config.plannedWorkDaysPerMonth.coerceIn(1, 31))
            append(" dias • Diluição ")
            append(if (config.enableGoalCarryover) "ativa" else "inativa")
        }
    )
    val systemItems = listOf(
        SettingsPage.PERMISSIONS to "Acessibilidade e sobreposição de tela",
        SettingsPage.LICENSE to buildString {
            append("Servidor ")
            append(if (isOnline) "ativo" else "offline")
            append(" • Chave ")
            append(if (subscriptionStatus != null) "validada" else "pendente")
        },
        SettingsPage.UPDATES to "Verificar, baixar e instalar novas versões"
    )

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSectionGroup("OPERAÇÃO & SEMÁFORO", operationItems, onSelect)
        SettingsSectionGroup("CUSTOS & METAS", vehicleItems, onSelect)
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
                            // Alinha com o início do texto: 14 (padding) +
                            // 36 (ícone) + 12 (espaço) = 62dp.
                            modifier = Modifier.padding(start = 62.dp)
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
