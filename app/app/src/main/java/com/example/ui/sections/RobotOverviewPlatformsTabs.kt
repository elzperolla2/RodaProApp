package com.example.ui.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.security.DriverProfile
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotPlatformFilter
import com.example.domain.rides.RobotRuntimeState
import com.example.domain.rides.SemaphoreGrade
import com.example.service.SystemPermissionsSnapshot
import com.example.ui.components.PlatformLogoAvatar
import com.example.ui.components.StatusPill
import com.example.ui.components.tactilePress
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardGlassEnd
import com.example.ui.theme.CardGlassStart
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.EmeraldCardStart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.RodaYellowBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Aba 1 ("Robôs"): Painel limpo, sem rolagem excessiva — combina status ADM +
 * contadores do dia, controles principais e lista compacta de robôs em 1 tela.
 */
@Composable
internal fun RobotProfilesTabContent(
    driver: DriverProfile?,
    config: RideEvaluationConfig,
    runtime: RobotRuntimeState,
    robots: List<RobotConfig>,
    permissionsSnapshot: SystemPermissionsSnapshot,
    onToggleMainSwitch: (Boolean) -> Unit,
    onToggleBubbleSwitch: (Boolean) -> Unit,
    onToggleRobotEnabled: (String, Boolean) -> Unit,
    onOpenRobotEditor: (String) -> Unit,
    onAddCustomRobot: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val captureAuthorized = config.adminScreenCaptureAuthorized
    val accountAuthorized = driver?.robotEnabled ?: true
    val ok = captureAuthorized && accountAuthorized
    val enabledCount = robots.count { it.enabled }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Status ADM + KPIs diários unificados em um único card compacto
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, if (ok) ProfitGreen.copy(alpha = 0.35f) else AlertRed.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("robot_adm_status_card")
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            if (ok) listOf(EmeraldCardStart, CardGlassEnd)
                            else listOf(AlertRedContainer.copy(alpha = 0.55f), CardGlassEnd)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Status de captura",
                            tint = if (ok) ProfitGreen else AlertRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                !accountAuthorized -> "Conta sem liberação"
                                !captureAuthorized -> "Leitura suspensa pelo painel"
                                else -> driver?.fullName?.substringBefore(" ")?.let { "$it • Leitura ativa" } ?: "Leitura ativa"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = if (ok) TextPrimary else AlertRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = if (ok) "ATIVA · ADM" else "BLOQ. ADM",
                        dotColor = if (ok) ProfitGreen else AlertRed,
                        containerColor = if (ok) ProfitGreenContainer else AlertRedContainer,
                        textColor = if (ok) ProfitGreen else AlertRed
                    )
                }

                HorizontalDivider(color = BorderNavy.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactInlineMetric("Vistas", runtime.totalOffersSeenToday.toString(), KpiCyan)
                    CompactInlineMetric("Aceitas", runtime.totalAutoAcceptedToday.toString(), ProfitGreen)
                    CompactInlineMetric(
                        "Barradas",
                        runtime.totalBlockedByGatesToday.toString(),
                        if (runtime.totalBlockedByGatesToday > 0) AlertAmber else TextMuted
                    )
                }

                if (!permissionsSnapshot.accessibilityEnabled || !permissionsSnapshot.overlayGranted) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AlertAmberContainer.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = AlertAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (!permissionsSnapshot.accessibilityEnabled) {
                                    "Falta ativar Acessibilidade"
                                } else {
                                    "Falta permissão de Sobrepor apps"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertAmber,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onOpenPermissions,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("robot_missing_perm_button")
                            ) {
                                Text("Ativar", color = RodaYellow, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Controles Principais compactos
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardNavy,
            border = BorderStroke(
                width = 1.dp,
                color = if (config.autoAcceptEnabled) ProfitGreen.copy(alpha = 0.55f) else BorderNavy
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(CardGlassStart, CardGlassEnd)))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.SmartToy,
                            contentDescription = null,
                            tint = if (config.autoAcceptEnabled) ProfitGreen else RodaYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Aceitar corridas sozinho",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = if (config.autoAcceptEnabled) "Ativo • aceita conforme os robôs abaixo" else "Desligado • só semáforo",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (config.autoAcceptEnabled) ProfitGreen else TextMuted
                            )
                        }
                    }
                    Switch(
                        checked = config.autoAcceptEnabled,
                        onCheckedChange = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleMainSwitch(enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = RobotObsidianBg,
                            checkedTrackColor = RobotGreen,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = RobotTrackBg,
                            uncheckedBorderColor = RobotCardBorder
                        ),
                        modifier = Modifier.testTag("robot_main_switch")
                    )
                }

                HorizontalDivider(color = BorderNavy.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bolha flutuante do robô",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Atalho rápido na tela • verde = ativo",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Switch(
                        checked = config.floatingBotBubbleEnabled,
                        onCheckedChange = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleBubbleSwitch(enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = RobotObsidianBg,
                            checkedTrackColor = RobotGold,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = RobotTrackBg,
                            uncheckedBorderColor = RobotCardBorder
                        ),
                        modifier = Modifier.testTag("robot_bubble_switch")
                    )
                }
            }
        }

        // Cabeçalho Meus Robôs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MEUS ROBÔS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                ),
                color = TextSecondary
            )
            Text(
                text = "$enabledCount/${robots.size} ativo(s) • toque para editar",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = if (enabledCount > 0) ProfitGreen else TextMuted
            )
        }

        robots.forEachIndexed { idx, robot ->
            RobotProfileSummaryCard(
                robot = robot,
                robotNumber = idx + 1,
                onToggleEnabled = { enabled ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleRobotEnabled(robot.id, enabled)
                },
                onEditClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenRobotEditor(robot.id)
                }
            )
        }

        OutlinedButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onAddCustomRobot()
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, RodaYellowBorder),
            contentPadding = PaddingValues(vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("robot_add_new_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = RodaYellow,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Adicionar Novo Robô",
                style = MaterialTheme.typography.labelLarge,
                color = RodaYellow
            )
        }
    }
}

@Composable
private fun CompactInlineMetric(
    label: String,
    value: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
    }
}

@Composable
private fun RobotProfileSummaryCard(
    robot: RobotConfig,
    robotNumber: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onEditClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val effPerKm = if (robot.useCustomFilters) robot.customMinPerKmBrl else robot.minPerKmBrl
    val effPickupKm = if (robot.useCustomFilters) robot.customMaxPickupKm else robot.maxPickupKm
    val displayTitle = when {
        robot.name.isBlank() || robot.name.equals("Robô", ignoreCase = true) -> "Robô $robotNumber"
        robot.name.startsWith("Robô $robotNumber", ignoreCase = true) -> "Robô $robotNumber"
        robot.name.contains("Corridas Curtas", ignoreCase = true) ||
            robot.name.contains("Corridas Longas", ignoreCase = true) ||
            robot.name.contains("Personalizado", ignoreCase = true) -> "Robô $robotNumber"
        else -> robot.name
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RobotCardBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (robot.enabled) RobotGold.copy(alpha = 0.65f) else RobotCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(interactionSource)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onEditClick
            )
            .testTag("robot_card_${robot.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Switch(
                checked = robot.enabled,
                onCheckedChange = onToggleEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = RobotObsidianBg,
                    checkedTrackColor = RobotGreen,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = RobotTrackBg,
                    uncheckedBorderColor = RobotCardBorder
                ),
                modifier = Modifier.testTag("robot_card_switch_${robot.id}")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 14.sp),
                    color = if (robot.enabled) TextPrimary else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RobotSummaryMetricChip(
                        text = "${settingsMoney(effPerKm)}/km",
                        accent = if (robot.enabled) RobotGreen else TextSecondary
                    )
                    RobotSummaryMetricChip(
                        text = "Mín R$ ${robot.minFareBrl.toInt()}",
                        accent = if (robot.enabled) RobotGold else TextSecondary
                    )
                    RobotSummaryMetricChip(
                        text = "${settingsDecimal(effPickupKm, 1)} km",
                        accent = if (robot.enabled) RobotCyan else TextSecondary
                    )
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = if (robot.enabled) RobotGold.copy(alpha = 0.8f) else TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "Editar $displayTitle",
                tint = RobotGold,
                modifier = Modifier
                    .size(22.dp)
                    .testTag("robot_card_edit_${robot.id}")
            )
        }
    }
}

@Composable
private fun RobotSummaryMetricChip(
    text: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = RobotObsidianBg,
        border = BorderStroke(0.6.dp, RobotCardBorder)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/**
 * Aba 2 ("Plataformas"): Lista super compacta de 1 linha por plataforma para
 * visualizar TODAS de uma só vez, com pílulas AUTO / SÓ VER + Switch na mesma linha.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RobotPlatformsTabContent(
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onTogglePlatformMode: (String, PlatformBotMode) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val specs = PlatformCatalog.allSpecs
    val monitoredCount = specs.count { config.isPlatformMonitored(it.id) }
    var rulesExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedPlatformId by rememberSaveable {
        mutableStateOf(specs.firstOrNull()?.id.orEmpty())
    }
    val activeOverrideCount = config.platformRobotFilters.count { it.value.enabled }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, BorderNavy),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("robot_tab_platforms_card")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PLATAFORMAS ($monitoredCount/${specs.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp
                        ),
                        color = RodaYellow
                    )
                    Text(
                        text = "AUTO = aceita • SÓ VER = semáforo",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextMuted
                    )
                }

                specs.forEachIndexed { index, spec ->
                    val monitored = config.isPlatformMonitored(spec.id)
                    val mode = PlatformCatalog.effectiveMode(spec, config.platformModeOverrides)
                    val isAuto = monitored && mode == PlatformBotMode.AUTO

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("platform_monitored_${spec.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlatformLogoAvatar(
                            platform = spec.platform,
                            platformName = spec.name,
                            packageName = spec.packageName,
                            size = 28.dp,
                            borderColor = if (isAuto) ProfitGreen else BorderNavy
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.name,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = if (monitored) TextPrimary else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!monitored) {
                                Text(
                                    text = "Desativada",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = TextMuted
                                )
                            }
                        }

                        if (monitored) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MidnightBg)
                                    .padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompactModeChip(
                                    text = "AUTO",
                                    selected = isAuto,
                                    selectedColor = RodaYellow,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTogglePlatformMode(spec.id, PlatformBotMode.AUTO)
                                    },
                                    modifier = Modifier.testTag("robot_tab_platform_auto_${spec.id}")
                                )
                                CompactModeChip(
                                    text = "SÓ VER",
                                    selected = !isAuto,
                                    selectedColor = KpiCyan,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTogglePlatformMode(spec.id, PlatformBotMode.MANUAL)
                                    },
                                    modifier = Modifier.testTag("robot_tab_platform_manual_${spec.id}")
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        Switch(
                            checked = monitored,
                            onCheckedChange = { enabled ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateOverlayConfig { it.withPlatformMonitored(spec.id, enabled) }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MidnightBg,
                                checkedTrackColor = ProfitGreen
                            ),
                            modifier = Modifier.testTag("robot_tab_platform_switch_${spec.id}")
                        )
                    }

                    if (index < specs.lastIndex) {
                        HorizontalDivider(color = BorderNavy.copy(alpha = 0.5f))
                    }
                }
            }
        }

        // Regras por plataforma recolhidas em 1 linha compacta
        val filter = config.platformRobotFilters[selectedPlatformId] ?: RobotPlatformFilter()
        val selectedName = specs.firstOrNull { it.id == selectedPlatformId }?.name ?: selectedPlatformId

        fun updateFilter(transform: (RobotPlatformFilter) -> RobotPlatformFilter) {
            if (selectedPlatformId.isBlank()) return
            onUpdateOverlayConfig { current ->
                val cur = current.platformRobotFilters[selectedPlatformId] ?: RobotPlatformFilter()
                current.copy(
                    platformRobotFilters = current.platformRobotFilters + (selectedPlatformId to transform(cur))
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardNavy,
            border = BorderStroke(
                1.dp,
                if (activeOverrideCount > 0) RodaYellow.copy(alpha = 0.5f) else BorderNavy
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("robot_tab_platform_rules_card")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { rulesExpanded = !rulesExpanded }
                        .testTag("robot_tab_platform_rules_header"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = RodaYellow,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (activeOverrideCount > 0) {
                            "Regras por plataforma ($activeOverrideCount ativa(s))"
                        } else {
                            "Regras por plataforma (opcional)"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (rulesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (rulesExpanded) "Recolher regras" else "Expandir regras",
                        tint = TextSecondary
                    )
                }

                AnimatedVisibility(visible = rulesExpanded && specs.isNotEmpty()) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            specs.forEach { spec ->
                                val hasRule = config.platformRobotFilters[spec.id]?.enabled == true
                                FilterChip(
                                    selected = selectedPlatformId == spec.id,
                                    onClick = { selectedPlatformId = spec.id },
                                    label = {
                                        Text(
                                            text = if (hasRule) "${spec.name} •" else spec.name,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RodaYellow,
                                        selectedLabelColor = MidnightBg,
                                        containerColor = CardNavyElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        CostToggleRow(
                            title = "Regra própria para $selectedName",
                            subtitle = "Substitui R$/km, lucro, embarque e nota só neste app.",
                            checked = filter.enabled,
                            onCheckedChange = { enabled -> updateFilter { it.copy(enabled = enabled) } },
                            modifier = Modifier.testTag("robot_tab_platform_filter_enabled")
                        )

                        if (filter.enabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AutosaveNumberField(
                                    label = "Embarque (km)",
                                    savedValue = filter.maxPickupKm,
                                    onSave = { v -> updateFilter { it.copy(maxPickupKm = v) } },
                                    validate = rangeValidator(0.1, 30.0, "km"),
                                    digits = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                AutosaveNumberField(
                                    label = "Embarque (min)",
                                    savedValue = filter.maxPickupMinutes.toDouble(),
                                    onSave = { v ->
                                        updateFilter { it.copy(maxPickupMinutes = v.toInt().coerceIn(1, 60)) }
                                    },
                                    validate = { v ->
                                        when {
                                            v == null -> "Preencha um valor."
                                            v < 1 -> "Mín. 1 min."
                                            v > 60 -> "Máx. 60 min."
                                            else -> null
                                        }
                                    },
                                    digits = 0,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AutosaveNumberField(
                                    label = "R$/km mínimo",
                                    savedValue = filter.minPerKmBrl,
                                    onSave = { v -> updateFilter { it.copy(minPerKmBrl = v) } },
                                    validate = rangeValidator(0.50, 20.0, "R$/km"),
                                    modifier = Modifier.weight(1f)
                                )
                                AutosaveNumberField(
                                    label = "Lucro mín. (R$)",
                                    savedValue = filter.minProfitBrl,
                                    onSave = { v -> updateFilter { it.copy(minProfitBrl = v) } },
                                    validate = rangeValidator(0.0, 500.0, "R$"),
                                    showZero = true,
                                    emptyAsZero = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    SemaphoreGrade.MEDIA to "Média+",
                                    SemaphoreGrade.BOA to "Boa+",
                                    SemaphoreGrade.OTIMA to "Ótima+",
                                    SemaphoreGrade.EXTRAORDINARIA to "Extra+"
                                ).forEach { (grade, label) ->
                                    FilterChip(
                                        selected = filter.minGrade == grade,
                                        onClick = { updateFilter { it.copy(minGrade = grade) } },
                                        label = { Text(label, maxLines = 1, softWrap = false) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RodaYellow,
                                            selectedLabelColor = MidnightBg,
                                            containerColor = CardNavyElevated,
                                            labelColor = TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactModeChip(
    text: String,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) selectedColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.sp
            ),
            color = if (selected) MidnightBg else TextMuted,
            maxLines = 1,
            softWrap = false
        )
    }
}
