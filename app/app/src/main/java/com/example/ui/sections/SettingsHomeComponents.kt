package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

/**
 * Os 7 grupos oficiais de Ajustes (Fases D+E), na ordem da tela inicial.
 * Destino único por funcionalidade; atalhos de outras telas abrem o grupo
 * por `initialGroup`/`onNavigateToGroup` do [SettingsScreen].
 */
enum class SettingsGroup(
    val title: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String
) {
    CAR(
        "Meu carro e custos",
        Icons.Filled.DirectionsCar,
        ProfitGreen,
        "settings_item_vehicle"
    ),
    EVALUATION(
        "Avaliação de corridas",
        Icons.Filled.Calculate,
        RodaYellow,
        "settings_group_evaluation"
    ),
    GOALS(
        "Metas",
        Icons.Filled.Flag,
        RodaYellow,
        "settings_item_metas"
    ),
    ROBOT(
        "Robô de aceitação",
        Icons.Filled.SmartToy,
        RodaYellow,
        "settings_item_robot"
    ),
    CARD(
        "Cartão da corrida",
        Icons.Filled.Layers,
        RodaPurple,
        "settings_item_overlay"
    ),
    PERMISSIONS(
        "Permissões do aparelho",
        Icons.Filled.Shield,
        AlertAmber,
        "settings_item_permissions"
    ),
    ACCOUNT(
        "Minha conta e aplicativo",
        Icons.Filled.Person,
        Color(0xFF38BDF8),
        "settings_group_account"
    )
}

/** Uma linha da tela inicial: grupo, subtítulo dinâmico e selo opcional. */
internal data class SettingsGroupRowData(
    val group: SettingsGroup,
    val subtitle: String,
    val badgeText: String? = null,
    val badgeColor: Color = TextMuted
)

@Composable
fun SettingsHomeHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("settings_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar",
                tint = TextPrimary
            )
        }
        Text(
            text = "Configurações",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Tela inicial: exatamente as 7 linhas dos grupos, sem busca nem cartões. */
@Composable
internal fun SettingsGroupList(
    rows: List<SettingsGroupRowData>,
    onSelect: (SettingsGroup) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SettingsCardBg,
        border = BorderStroke(1.dp, SettingsCardBorder),
        modifier = Modifier.fillMaxWidth().testTag("settings_group_list")
    ) {
        Column {
            rows.forEachIndexed { index, row ->
                SettingsGroupRow(row = row, onClick = { onSelect(row.group) })
                if (index < rows.lastIndex) {
                    HorizontalDivider(
                        color = SettingsCardBorder.copy(alpha = 0.7f),
                        thickness = 1.dp,
                        // Alinha com o início do texto: 14 + 36 + 12 = 62dp.
                        modifier = Modifier.padding(start = 62.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupRow(
    row: SettingsGroupRowData,
    onClick: () -> Unit
) {
    val group = row.group
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(group.testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = group.accent.copy(alpha = 0.16f),
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = group.icon,
                contentDescription = null,
                tint = group.accent,
                modifier = Modifier.padding(9.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.size(2.dp))
            Text(
                text = row.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (row.badgeText != null) {
            Spacer(modifier = Modifier.width(8.dp))
            SettingsBadge(text = row.badgeText, color = row.badgeColor)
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

/**
 * Compatibilidade com os previews existentes: monta as 7 linhas a partir
 * dos valores que eles já passam. A tela real usa [SettingsGroupList] com
 * subtítulos calculados no [SettingsScreen].
 */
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
    onSelect: (SettingsGroup) -> Unit
) {
    val dailyGoal = config.dailyGoalBrl.takeIf { it > 0.0 }
        ?: (config.monthlyGoalBrl / config.plannedWorkDaysPerMonth.coerceAtLeast(1))
            .coerceAtLeast(0.0)
    val robotOn = robotEnabled && config.autoAcceptEnabled
    SettingsGroupList(
        rows = listOf(
            SettingsGroupRowData(
                group = SettingsGroup.CAR,
                subtitle = if (vehicleCostPerKm != null && vehicleCostPerKm > 0.0) {
                    "Custo ${settingsMoney(vehicleCostPerKm)}/km"
                } else {
                    "Informe preço e consumo do carro"
                }
            ),
            SettingsGroupRowData(
                group = SettingsGroup.EVALUATION,
                subtitle = "Mínimo ${settingsMoney(config.targetPerKmBrl)}/km • " +
                    "Bom ${settingsMoney(config.goodPerKmBrl)}/km"
            ),
            SettingsGroupRowData(
                group = SettingsGroup.GOALS,
                subtitle = "${settingsMoney(dailyGoal)}/dia • " +
                    "${settingsMoney(config.monthlyGoalBrl)}/mês"
            ),
            SettingsGroupRowData(
                group = SettingsGroup.ROBOT,
                subtitle = if (robotOn) {
                    "${PlatformCatalog.allSpecs.size} plataformas • " +
                        "$neighborhoodCount bairros mapeados"
                } else {
                    "Desligado • ${PlatformCatalog.allSpecs.size} plataformas"
                },
                badgeText = if (robotOn) "Ligado" else "Desligado",
                badgeColor = if (robotOn) ProfitGreen else TextMuted
            ),
            SettingsGroupRowData(
                group = SettingsGroup.CARD,
                subtitle = overlaySubtitle
            ),
            SettingsGroupRowData(
                group = SettingsGroup.PERMISSIONS,
                subtitle = if (permissionsOk) "5 de 5 ativas" else "Permissões pendentes",
                badgeText = if (permissionsOk) "OK" else "Pendente",
                badgeColor = if (permissionsOk) ProfitGreen else AlertAmber
            ),
            SettingsGroupRowData(
                group = SettingsGroup.ACCOUNT,
                subtitle = buildString {
                    append(if (isOnline) "Servidor conectado" else "Sem conexão")
                    append(" • Assinatura ")
                    append(if (isSubscriptionActive(subscriptionStatus)) "ativa" else "pendente")
                }
            )
        ),
        onSelect = onSelect
    )
}
