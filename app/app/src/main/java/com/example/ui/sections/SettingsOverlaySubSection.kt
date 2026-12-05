package com.example.ui.sections

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCompact
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RidePlatform
import com.example.domain.rides.EvaluationCriterion
import com.example.domain.rides.MatchedNeighborhood
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationResult
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SemaphoreOverlayStyle
import com.example.service.RodaNorteOverlayService
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.SemaphoreOverlayCard
import com.example.ui.components.semaphoreAccentColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

enum class OverlayConfigSubTab(val label: String) {
    ESTILO("Visual"),
    POSICAO("Posição"),
    REGRAS("Regras")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsOverlaySubSection(
    config: RideEvaluationConfig,
    overlayPermissionGranted: Boolean,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit
) {
    val context = LocalContext.current
    var selectedSubTab by rememberSaveable { mutableStateOf(OverlayConfigSubTab.ESTILO) }
    var previewGrade by remember { mutableStateOf(SemaphoreGrade.OTIMA) }
    var showPreviewDrawer by rememberSaveable { mutableStateOf(false) }

    var expandTimingAndMode by rememberSaveable { mutableStateOf(true) }
    var expandProfitAndCriteria by rememberSaveable { mutableStateOf(false) }
    var expandCosts by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        RodaNorteCard(modifier = Modifier.testTag("settings_overlay_behavior_card")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickActionIconBadge(icon = Icons.Filled.Layers, tint = RodaPurple, size = 32.dp)
                    Column {
                        Text("Overlay & Semáforo", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "${config.overlayStyle.shortLabel} • ${config.overlayOpacityPercent}% • X:${config.overlayPositionXPercent}% Y:${config.overlayPositionYPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = RodaYellow
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MidnightBg,
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OverlayConfigSubTab.entries.forEach { tab ->
                        val selected = selectedSubTab == tab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { selectedSubTab = tab }
                                .testTag("settings_overlay_subtab_${tab.name.lowercase()}"),
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) RodaPurple else Color.Transparent
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) TextPrimary else TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedContent(
                targetState = selectedSubTab,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                },
                label = "settings_overlay_subtab_anim"
            ) { activeSubTab ->
                when (activeSubTab) {
                    OverlayConfigSubTab.ESTILO -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "ESCOLHA O MODELO DO OVERLAY",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SemaphoreOverlayStyle.entries.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { style ->
                                            OverlayStyleOptionCard(
                                                style = style,
                                                selected = config.overlayStyle == style,
                                                onClick = { onUpdateOverlayConfig { it.copy(overlayStyle = style) } },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("settings_overlay_style_${style.name.lowercase()}")
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MidnightBg.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, BorderNavy)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = config.overlayStyle.displayName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = RodaYellow
                                    )
                                    Text(
                                        text = "— ${config.overlayStyle.subtitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Opacidade do overlay", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                    Text(
                                        "${config.overlayOpacityPercent}%",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = RodaYellow
                                    )
                                }
                                Slider(
                                    value = config.overlayOpacityPercent.toFloat(),
                                    onValueChange = { v ->
                                        onUpdateOverlayConfig { it.copy(overlayOpacityPercent = v.roundToInt().coerceIn(65, 100)) }
                                    },
                                    valueRange = 65f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = RodaYellow,
                                        activeTrackColor = RodaPurple,
                                        inactiveTrackColor = BorderNavy
                                    ),
                                    modifier = Modifier.testTag("settings_overlay_opacity_slider")
                                )
                            }
                        }
                    }

                    OverlayConfigSubTab.POSICAO -> {
                        OverlayPositionPickerSection(
                            posXPercent = config.overlayPositionXPercent,
                            posYPercent = config.overlayPositionYPercent,
                            style = config.overlayStyle,
                            onUpdatePosition = { xPct, yPct ->
                                onUpdateOverlayConfig {
                                    it.copy(
                                        overlayPositionXPercent = xPct.coerceIn(0, 100),
                                        overlayPositionYPercent = yPct.coerceIn(0, 100)
                                    )
                                }
                            }
                        )
                    }

                    OverlayConfigSubTab.REGRAS -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExpandableOptionPanel(
                                icon = Icons.Filled.Timer,
                                tint = ProfitGreen,
                                title = "Tempo na tela & Modo de registro",
                                summary = "${config.overlayDurationSeconds}s • ${config.registrationMode.label}",
                                expanded = expandTimingAndMode,
                                onToggle = { expandTimingAndMode = !expandTimingAndMode },
                                testTag = "settings_rules_timing_toggle"
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Tempo na tela", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                    Text(
                                        "${config.overlayDurationSeconds}s",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ProfitGreen
                                    )
                                }
                                Slider(
                                    value = config.overlayDurationSeconds.toFloat(),
                                    onValueChange = { value ->
                                        onUpdateOverlayConfig { it.copy(overlayDurationSeconds = value.roundToInt().coerceIn(5, 60)) }
                                    },
                                    valueRange = 5f..60f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = ProfitGreen,
                                        activeTrackColor = RodaPurple,
                                        inactiveTrackColor = BorderNavy
                                    ),
                                    modifier = Modifier.testTag("settings_overlay_duration_slider")
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("MODO DE REGISTRO", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ModeOptionCard(
                                        icon = Icons.Filled.Bolt,
                                        iconTint = RodaYellow,
                                        title = "Auto-registrar",
                                        subtitle = "Registra ao aceitar",
                                        selected = config.registrationMode == OverlayRegistrationMode.AUTO_REGISTER,
                                        onClick = {
                                            onUpdateOverlayConfig { it.copy(registrationMode = OverlayRegistrationMode.AUTO_REGISTER) }
                                        },
                                        modifier = Modifier.weight(1f).testTag("settings_mode_auto_register")
                                    )
                                    ModeOptionCard(
                                        icon = Icons.Filled.TouchApp,
                                        iconTint = AlertAmber,
                                        title = "Por toque",
                                        subtitle = "Toque no overlay",
                                        selected = config.registrationMode == OverlayRegistrationMode.TAP_TO_REGISTER,
                                        onClick = {
                                            onUpdateOverlayConfig { it.copy(registrationMode = OverlayRegistrationMode.TAP_TO_REGISTER) }
                                        },
                                        modifier = Modifier.weight(1f).testTag("settings_mode_tap_register")
                                    )
                                }
                            }

                            ExpandableOptionPanel(
                                icon = Icons.Filled.AttachMoney,
                                tint = RodaYellow,
                                title = "Exibição de lucro & Critério",
                                summary = "${config.profitDisplayMode.label} • ${config.evaluationCriterion.label}",
                                expanded = expandProfitAndCriteria,
                                onToggle = { expandProfitAndCriteria = !expandProfitAndCriteria },
                                testTag = "settings_rules_profit_toggle"
                            ) {
                                Text("EXIBIÇÃO DO LUCRO", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ProfitDisplayOptionCard(
                                        badgeSymbol = "%",
                                        title = "Percentual",
                                        sample = "+49%",
                                        selected = config.profitDisplayMode == ProfitDisplayMode.PERCENTAGE,
                                        onClick = {
                                            onUpdateOverlayConfig { it.copy(profitDisplayMode = ProfitDisplayMode.PERCENTAGE) }
                                        },
                                        modifier = Modifier.weight(1f).testTag("settings_profit_percent")
                                    )
                                    ProfitDisplayOptionCard(
                                        badgeSymbol = "R$",
                                        title = "Valor líquido",
                                        sample = "+R$ 7,82",
                                        selected = config.profitDisplayMode == ProfitDisplayMode.NET_VALUE,
                                        onClick = {
                                            onUpdateOverlayConfig { it.copy(profitDisplayMode = ProfitDisplayMode.NET_VALUE) }
                                        },
                                        modifier = Modifier.weight(1f).testTag("settings_profit_net")
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("CRITÉRIO DE AVALIAÇÃO", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    EvaluationCriterion.entries.forEach { criterion ->
                                        FilterChip(
                                            selected = config.evaluationCriterion == criterion,
                                            onClick = {
                                                onUpdateOverlayConfig { it.copy(evaluationCriterion = criterion) }
                                            },
                                            label = { Text(criterion.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = RodaPurple,
                                                selectedLabelColor = TextPrimary,
                                                containerColor = MidnightBg,
                                                labelColor = TextSecondary
                                            )
                                        )
                                    }
                                }
                            }

                            val activeCostsCount = listOf(
                                config.includeFuelCost,
                                config.includeMaintenanceCost,
                                config.includeFixedCost
                            ).count { it }
                            ExpandableOptionPanel(
                                icon = Icons.Filled.Tune,
                                tint = RodaPurple,
                                title = "Custos considerados",
                                summary = "$activeCostsCount de 3 custos ativos",
                                expanded = expandCosts,
                                onToggle = { expandCosts = !expandCosts },
                                testTag = "settings_rules_costs_toggle"
                            ) {
                                CostToggleRow(
                                    title = "Combustível / Recarga",
                                    checked = config.includeFuelCost,
                                    onCheckedChange = { checked -> onUpdateOverlayConfig { it.copy(includeFuelCost = checked) } }
                                )
                                CostToggleRow(
                                    title = "Manutenção / km",
                                    checked = config.includeMaintenanceCost,
                                    onCheckedChange = { checked -> onUpdateOverlayConfig { it.copy(includeMaintenanceCost = checked) } }
                                )
                                CostToggleRow(
                                    title = "Custos fixos diários",
                                    checked = config.includeFixedCost,
                                    onCheckedChange = { checked -> onUpdateOverlayConfig { it.copy(includeFixedCost = checked) } }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Botão limpo para abrir o Preview ao Vivo + Teste do Overlay Flutuante (zero poluição quando fechado)
        RodaNorteCard(modifier = Modifier.testTag("settings_overlay_preview_card")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showPreviewDrawer = !showPreviewDrawer },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_toggle_preview_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    border = BorderStroke(1.dp, RodaPurpleBorder)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showPreviewDrawer) "Ocultar" else "Ver Preview",
                        color = TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        if (overlayPermissionGranted) {
                            RodaNorteOverlayService.showPreviewSample(context, config, previewGrade)
                        } else {
                            SystemPermissionsHelper.openOverlaySettings(context)
                        }
                    },
                    modifier = Modifier
                        .weight(1.05f)
                        .height(48.dp)
                        .testTag("settings_test_floating_overlay_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (overlayPermissionGranted) ProfitGreen else RodaYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Icon(
                        imageVector = if (overlayPermissionGranted) Icons.Filled.Traffic else Icons.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (overlayPermissionGranted) "Testar Overlay" else "Ativar Overlay",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AnimatedVisibility(
                visible = showPreviewDrawer,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SIMULAR NOTA DO SEMÁFORO", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            config.overlayStyle.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RodaYellow
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SemaphoreGrade.entries.forEach { g ->
                            val gColor = semaphoreAccentColor(g)
                            FilterChip(
                                selected = previewGrade == g,
                                onClick = { previewGrade = g },
                                label = { Text(g.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = gColor.copy(alpha = 0.22f),
                                    selectedLabelColor = gColor,
                                    containerColor = MidnightBg,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    val previewEval = buildPreviewEvaluation(previewGrade, config.autoAcceptEnabled)
                    val previewFare = when (previewGrade) {
                        SemaphoreGrade.CATASTROFE -> 8.90
                        SemaphoreGrade.OTIMA -> 20.80
                        SemaphoreGrade.BOA -> 13.20
                        SemaphoreGrade.MEDIA -> 12.90
                        SemaphoreGrade.RUIM -> 9.45
                    }
                    SemaphoreOverlayCard(
                        platform = RidePlatform.UBER,
                        fareBrl = previewFare,
                        pickupDistanceKm = 0.9,
                        durationMinutes = 14,
                        originText = "Av. Brasil • Centro",
                        destinationText = "Rua Paraná • ${previewEval.destinationNeighborhood.name}",
                        evaluation = previewEval,
                        config = config,
                        animateCountdown = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExpandableOptionPanel(
    icon: ImageVector,
    tint: Color,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String? = null,
    content: @Composable () -> Unit
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "expand_arrow"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .let { base -> if (testTag != null) base.testTag(testTag) else base },
        shape = RoundedCornerShape(16.dp),
        color = MidnightBg.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (expanded) RodaPurpleBorder else BorderNavy)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionIconBadge(icon = icon, tint = tint, size = 34.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (expanded) RodaYellow else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Recolher opções" else "Abrir opções",
                    tint = TextSecondary,
                    modifier = Modifier.rotate(arrowRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                ) {
                    content()
                }
            }
        }
    }
}

private fun buildPreviewEvaluation(grade: SemaphoreGrade, autoAcceptEnabled: Boolean): RideEvaluationResult = when (grade) {
    SemaphoreGrade.CATASTROFE -> RideEvaluationResult(
        earningsPerKm = 0.95,
        earningsPerHour = 19.00,
        earningsPerMinute = 0.32,
        totalDistanceKm = 10.4,
        estimatedCostBrl = 8.10,
        estimatedNetProfitBrl = -1.20,
        profitMarginPercent = -13.5,
        semaphoreGrade = SemaphoreGrade.CATASTROFE,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("São Pedro", NeighborhoodRisk.RUIM),
        autoAcceptApproved = false,
        autoAcceptReason = "Recusada: paga para trabalhar",
        rentabilityScore = 12,
        returnPotentialLabel = "Baixo",
        smartAlertMessage = "Catástrofe: paga para trabalhar"
    )
    SemaphoreGrade.OTIMA -> RideEvaluationResult(
        earningsPerKm = 3.35,
        earningsPerHour = 85.50,
        earningsPerMinute = 1.42,
        totalDistanceKm = 6.2,
        estimatedCostBrl = 4.30,
        estimatedNetProfitBrl = 16.50,
        profitMarginPercent = 79.3,
        semaphoreGrade = SemaphoreGrade.OTIMA,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Nova Brasília", NeighborhoodRisk.BOM),
        autoAcceptApproved = autoAcceptEnabled,
        autoAcceptReason = if (autoAcceptEnabled) "Aprovada: meta e bairro BOM" else "Robô desativado",
        rentabilityScore = 92,
        returnPotentialLabel = "Alto",
        smartAlertMessage = "Zona favorável • Retorno alto"
    )
    SemaphoreGrade.BOA -> RideEvaluationResult(
        earningsPerKm = 2.45,
        earningsPerHour = 62.00,
        earningsPerMinute = 1.03,
        totalDistanceKm = 5.4,
        estimatedCostBrl = 3.80,
        estimatedNetProfitBrl = 9.40,
        profitMarginPercent = 71.2,
        semaphoreGrade = SemaphoreGrade.BOA,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Casa Preta", NeighborhoodRisk.MEDIO),
        autoAcceptApproved = autoAcceptEnabled,
        autoAcceptReason = if (autoAcceptEnabled) "Aprovada pelo robô" else "Robô desativado",
        rentabilityScore = 78,
        returnPotentialLabel = "Médio",
        smartAlertMessage = "Destino com demanda moderada"
    )
    SemaphoreGrade.MEDIA -> RideEvaluationResult(
        earningsPerKm = 1.72,
        earningsPerHour = 41.00,
        earningsPerMinute = 0.68,
        totalDistanceKm = 7.5,
        estimatedCostBrl = 5.20,
        estimatedNetProfitBrl = 7.70,
        profitMarginPercent = 59.7,
        semaphoreGrade = SemaphoreGrade.MEDIA,
        originNeighborhood = MatchedNeighborhood("Dom Bosco", NeighborhoodRisk.MEDIO),
        destinationNeighborhood = MatchedNeighborhood("Jorge Teixeira", NeighborhoodRisk.MEDIO),
        autoAcceptApproved = false,
        autoAcceptReason = "Abaixo da meta mínima do robô",
        rentabilityScore = 58,
        returnPotentialLabel = "Médio",
        smartAlertMessage = "Destino com demanda moderada"
    )
    SemaphoreGrade.RUIM -> RideEvaluationResult(
        earningsPerKm = 1.05,
        earningsPerHour = 24.50,
        earningsPerMinute = 0.41,
        totalDistanceKm = 9.0,
        estimatedCostBrl = 6.90,
        estimatedNetProfitBrl = 2.55,
        profitMarginPercent = 27.0,
        semaphoreGrade = SemaphoreGrade.RUIM,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("São Pedro", NeighborhoodRisk.RUIM),
        autoAcceptApproved = false,
        autoAcceptReason = "Bloqueada: bairro RUIM e R$/km baixo",
        rentabilityScore = 26,
        returnPotentialLabel = "Baixo",
        smartAlertMessage = "Área de risco (São Pedro)"
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverlayPositionPickerSection(
    posXPercent: Int,
    posYPercent: Int,
    style: SemaphoreOverlayStyle,
    onUpdatePosition: (Int, Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_overlay_position_section")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(16.dp))
            Text(
                "POSIÇÃO FIXA NA TELA",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Escolha um atalho rápido ou toque na mini-tela para travar a posição.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(8.dp))

        val presets = listOf(
            Triple("Topo", 50, 12),
            Triple("Centro", 50, 44),
            Triple("Acima Aceitar", 50, 68),
            Triple("Sup. Dir.", 96, 12),
            Triple("Inf. Dir.", 96, 78)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            presets.forEach { (label, px, py) ->
                val active = kotlin.math.abs(posXPercent - px) <= 3 && kotlin.math.abs(posYPercent - py) <= 3
                FilterChip(
                    selected = active,
                    onClick = { onUpdatePosition(px, py) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("settings_overlay_preset_${px}_${py}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RodaYellow,
                        selectedLabelColor = MidnightBg,
                        containerColor = MidnightBg,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        var padSize by remember { mutableStateOf(IntSize.Zero) }
        val overlayFractionW = when (style) {
            SemaphoreOverlayStyle.BOLHA_FLUTUANTE_MINIMAL -> 0.56f
            SemaphoreOverlayStyle.PILULA_COMPACTA -> 0.72f
            else -> 0.80f
        }
        val overlayFractionH = when (style) {
            SemaphoreOverlayStyle.BOLHA_FLUTUANTE_MINIMAL,
            SemaphoreOverlayStyle.PILULA_COMPACTA -> 0.14f
            else -> 0.22f
        }

        fun updateFromOffset(offsetX: Float, offsetY: Float, widthPx: Int, heightPx: Int) {
            if (widthPx <= 0 || heightPx <= 0) return
            val boxW = widthPx * overlayFractionW
            val boxH = heightPx * overlayFractionH
            val availW = (widthPx - boxW).coerceAtLeast(1f)
            val availH = (heightPx - boxH).coerceAtLeast(1f)
            val xPct = (((offsetX - boxW / 2f) / availW) * 100f).roundToInt().coerceIn(0, 100)
            val yPct = (((offsetY - boxH / 2f) / availH) * 100f).roundToInt().coerceIn(0, 100)
            onUpdatePosition(xPct, yPct)
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightBg,
                border = BorderStroke(2.dp, RodaPurpleBorder)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .size(width = 172.dp, height = 250.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MidnightBg)
                        .onSizeChanged { padSize = it }
                        .pointerInput(style) {
                            detectTapGestures { tap ->
                                updateFromOffset(tap.x, tap.y, padSize.width, padSize.height)
                            }
                        }
                        .pointerInput(style) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                updateFromOffset(change.position.x, change.position.y, padSize.width, padSize.height)
                            }
                        }
                        .testTag("settings_overlay_position_pad")
                ) {
                    val padW = constraints.maxWidth.toFloat()
                    val padH = constraints.maxHeight.toFloat()
                    val markerW = maxWidth * overlayFractionW
                    val markerH = maxHeight * overlayFractionH
                    val markerWPx = padW * overlayFractionW
                    val markerHPx = padH * overlayFractionH
                    val availWPx = (padW - markerWPx).coerceAtLeast(0f)
                    val availHPx = (padH - markerHPx).coerceAtLeast(0f)
                    val xPx = ((posXPercent / 100f) * availWPx).roundToInt()
                    val yPx = ((posYPercent / 100f) * availHPx).roundToInt()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(BorderNavy.copy(alpha = 0.55f))
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BorderNavy.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.6f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Área do Botão Aceitar (Uber/99)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .offset { IntOffset(xPx, yPx) }
                            .size(width = markerW, height = markerH),
                        shape = RoundedCornerShape(10.dp),
                        color = RodaPurple.copy(alpha = 0.28f),
                        border = BorderStroke(2.dp, RodaYellow)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = style.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RodaYellow,
                                fontSize = 10.sp
                            )
                            Text(
                                text = "X:$posXPercent% Y:$posYPercent%",
                                style = MaterialTheme.typography.labelSmall,
                                color = ProfitGreen,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Horizontal (Esq. ↔ Dir.)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                "$posXPercent%",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = RodaYellow
            )
        }
        Slider(
            value = posXPercent.toFloat(),
            onValueChange = { v -> onUpdatePosition(v.roundToInt(), posYPercent) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = RodaYellow,
                activeTrackColor = RodaPurple,
                inactiveTrackColor = BorderNavy
            ),
            modifier = Modifier.testTag("settings_overlay_pos_x_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Vertical (Topo ↔ Base)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                "$posYPercent%",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = ProfitGreen
            )
        }
        Slider(
            value = posYPercent.toFloat(),
            onValueChange = { v -> onUpdatePosition(posXPercent, v.roundToInt()) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = ProfitGreen,
                activeTrackColor = RodaPurple,
                inactiveTrackColor = BorderNavy
            ),
            modifier = Modifier.testTag("settings_overlay_pos_y_slider")
        )
    }
}

@Composable
private fun ModeOptionCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) RodaPurpleSubtle else MidnightBg,
        border = BorderStroke(1.5.dp, if (selected) RodaPurple else BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(5.dp))
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}

@Composable
private fun ProfitDisplayOptionCard(
    badgeSymbol: String,
    title: String,
    sample: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) RodaPurpleSubtle else MidnightBg,
        border = BorderStroke(1.5.dp, if (selected) RodaPurple else BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                badgeSymbol,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (selected) RodaYellow else TextSecondary
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
            Text(sample, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}

@Composable
private fun OverlayStyleOptionCard(
    style: SemaphoreOverlayStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, tint) = when (style) {
        SemaphoreOverlayStyle.PILULA_COMPACTA -> Icons.Filled.Speed to ProfitGreen
        SemaphoreOverlayStyle.CARD_ROTA_EXPANSIVO -> Icons.Filled.Route to Color(0xFF38BDF8)
        SemaphoreOverlayStyle.PAINEL_VELOCIMETRO -> Icons.Filled.WorkspacePremium to RodaYellow
        SemaphoreOverlayStyle.CLASSICO_VERTICAL -> Icons.Filled.ViewCompact to RodaPurple
        SemaphoreOverlayStyle.BOLHA_FLUTUANTE_MINIMAL -> Icons.Filled.NotificationsActive to AlertAmber
        SemaphoreOverlayStyle.FAROL_HORIZ_NEON -> Icons.Filled.ViewAgenda to ProfitGreen
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) RodaPurpleSubtle else MidnightBg,
        border = BorderStroke(1.5.dp, if (selected) RodaYellow else BorderNavy)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickActionIconBadge(
                icon = icon,
                tint = if (selected) RodaYellow else tint,
                size = 30.dp
            )
            Text(
                text = style.shortLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                ),
                color = if (selected) RodaYellow else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CostToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaPurple)
        )
    }
}
