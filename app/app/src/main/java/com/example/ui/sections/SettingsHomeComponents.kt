package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.components.tactilePress
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal val SettingsScreenBg = Color(0xFF0A0F14)
private val SettingsCardBg = Color(0xFF101822)
private val SettingsCardBorder = Color(0xFF213142)

/**
 * Os 7 grupos oficiais de Ajustes organizados em 3 níveis hierárquicos:
 * - Operação & Automação: Robô, Overlays
 * - Financeiro & Estratégia: Avaliação, Metas, Veículo e custos
 * - Segurança & Sistema: Permissões, Conta e aplicativo
 */
enum class SettingsGroup(
    val title: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String,
    val sectionTitle: String
) {
    ROBOT(
        "Robô & Plataformas",
        Icons.Filled.SmartToy,
        ProfitGreen,
        "settings_item_robot",
        "OPERAÇÃO & AUTOMAÇÃO"
    ),
    CARD(
        "Overlays & Cartões",
        Icons.Filled.Layers,
        RodaYellow,
        "settings_item_overlay",
        "OPERAÇÃO & AUTOMAÇÃO"
    ),
    EVALUATION(
        "Avaliação & Semáforo",
        Icons.Filled.Calculate,
        RodaYellow,
        "settings_group_evaluation",
        "FINANCEIRO & ESTRATÉGIA"
    ),
    GOALS(
        "Metas & Turno",
        Icons.Filled.Flag,
        Color(0xFFF2A93B),
        "settings_item_metas",
        "FINANCEIRO & ESTRATÉGIA"
    ),
    CAR(
        "Veículo & Custos",
        Icons.Filled.DirectionsCar,
        Color(0xFF38BDF8),
        "settings_item_vehicle",
        "FINANCEIRO & ESTRATÉGIA"
    ),
    PERMISSIONS(
        "Permissões do aparelho",
        Icons.Filled.Shield,
        AlertAmber,
        "settings_item_permissions",
        "SEGURANÇA & SISTEMA"
    ),
    ACCOUNT(
        "Conta & Aplicativo",
        Icons.Filled.Person,
        RodaPurple,
        "settings_group_account",
        "SEGURANÇA & SISTEMA"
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
            .heightIn(min = 58.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar",
                tint = TextPrimary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Central do motorista • salvamento automático",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Banner visual Obsidian/Gold/Emerald no topo de Ajustes. */
@Composable
internal fun SettingsHeroBanner(
    driverName: String,
    activeCountLabel: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp),
        shape = RoundedCornerShape(20.dp),
        color = SettingsCardBg,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    RodaYellow.copy(alpha = 0.45f),
                    SettingsCardBorder,
                    ProfitGreen.copy(alpha = 0.35f)
                )
            )
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_settings_hero),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MidnightBg.copy(alpha = 0.90f),
                                MidnightBg.copy(alpha = 0.65f),
                                MidnightBg.copy(alpha = 0.40f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = RodaYellow.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.42f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = RodaYellow,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "PAINEL DE CONTROLE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            ),
                            color = RodaYellow
                        )
                    }
                }
                Text(
                    text = driverName.ifBlank { "RodaNorte Cockpit" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeCountLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Tela inicial: 3 seções hierárquicas limpas com selos de status reais e toque tátil. */
@Composable
internal fun SettingsGroupList(
    rows: List<SettingsGroupRowData>,
    onSelect: (SettingsGroup) -> Unit
) {
    val sectionOrder = listOf(
        "OPERAÇÃO & AUTOMAÇÃO",
        "FINANCEIRO & ESTRATÉGIA",
        "SEGURANÇA & SISTEMA"
    )
    val rowsBySection = sectionOrder.mapNotNull { section ->
        val items = rows
            .filter { it.group.sectionTitle == section }
            .sortedBy { it.group.ordinal }
        if (items.isEmpty()) null else section to items
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_group_list"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        rowsBySection.forEach { (sectionTitle, sectionRows) ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = sectionTitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    ),
                    color = TextMuted,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SettingsCardBg,
                    border = BorderStroke(1.dp, SettingsCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        sectionRows.forEachIndexed { index, row ->
                            SettingsGroupRow(row = row, onClick = { onSelect(row.group) })
                            if (index < sectionRows.lastIndex) {
                                HorizontalDivider(
                                    color = SettingsCardBorder.copy(alpha = 0.65f),
                                    thickness = 0.8.dp,
                                    modifier = Modifier.padding(start = 64.dp, end = 12.dp)
                                )
                            }
                        }
                    }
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
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .tactilePress(interactionSource, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag(group.testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = group.accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, group.accent.copy(alpha = 0.32f)),
            modifier = Modifier.size(40.dp)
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
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = TextMuted.copy(alpha = 0.8f),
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
                subtitle = if (config.monthlyGoalBrl <= 0.0) {
                    "Sem meta definida"
                } else {
                    "${settingsMoney(config.monthlyGoalBrl)}/mês • " +
                        "${settingsMoney(dailyGoal)}/dia"
                }
            ),
            SettingsGroupRowData(
                group = SettingsGroup.ROBOT,
                subtitle = "${PlatformCatalog.allSpecs.count { config.isPlatformMonitored(it.id) }} " +
                    "plataformas • $neighborhoodCount bairros",
                badgeText = if (robotOn) "Ativo" else "Desligado",
                badgeColor = if (robotOn) ProfitGreen else TextMuted
            ),
            SettingsGroupRowData(
                group = SettingsGroup.CARD,
                subtitle = overlaySubtitle
            ),
            SettingsGroupRowData(
                group = SettingsGroup.PERMISSIONS,
                subtitle = if (permissionsOk) "Tudo pronto" else "Falta liberar",
                badgeText = if (permissionsOk) "OK" else "Atenção",
                badgeColor = if (permissionsOk) KpiCyan else AlertAmber
            ),
            SettingsGroupRowData(
                group = SettingsGroup.ACCOUNT,
                subtitle = if (isOnline) "Conectado" else "Sem conexão",
                badgeText = subscriptionStatus,
                badgeColor = if (isSubscriptionActive(subscriptionStatus)) ProfitGreen else AlertAmber
            )
        ),
        onSelect = onSelect
    )
}
