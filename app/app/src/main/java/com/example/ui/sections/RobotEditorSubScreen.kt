package com.example.ui.sections

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.rides.RobotConfig
import com.example.ui.theme.NightNavy
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

private val PtBrLocale = Locale("pt", "BR")

/**
 * Editor Obsidian Dark Mode de UM robô — 100% sliders animados e sem teclado
 * numérico. Todas as 7 faixas essenciais (incluindo nota do passageiro),
 * seletor segmentado de nota com indicador dourado deslizante e chips de trava
 * ficam acessíveis diretamente na tela com persistência automática ao soltar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RobotEditorSubScreen(
    robot: RobotConfig,
    robotNumber: Int,
    canDelete: Boolean,
    onRobotChange: ((RobotConfig) -> RobotConfig) -> Unit,
    onDeleteRobot: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val haptics = LocalHapticFeedback.current
    var strictExpanded by rememberSaveable(robot.id) { mutableStateOf(false) }
    var confirmDelete by rememberSaveable(robot.id) { mutableStateOf(false) }

    val displayTitle = if (robot.name.isBlank() || !robot.name.contains("Robô", ignoreCase = true)) {
        "Robô $robotNumber"
    } else {
        robot.name.substringBefore(" —").substringBefore(" -").trim().ifBlank { "Robô $robotNumber" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RobotObsidianBg)
            .testTag("robot_editor_screen")
    ) {
        // Cabeçalho compacto com switch padronizado (direita = ON, esquerda = OFF)
        Surface(
            color = RobotObsidianBg,
            border = BorderStroke(0.5.dp, RobotCardBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("robot_editor_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar para robôs",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (robot.enabled) "Ativo • salvamento automático" else "Desligado • salvamento automático",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (robot.enabled) RobotGreen else TextMuted,
                        maxLines = 1
                    )
                }
                if (canDelete) {
                    IconButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.testTag("robot_editor_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Excluir robô",
                            tint = RobotCoral
                        )
                    }
                }
                Switch(
                    checked = robot.enabled,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRobotChange { it.copy(enabled = enabled) }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = RobotObsidianBg,
                        checkedTrackColor = RobotGreen,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = RobotTrackBg,
                        uncheckedBorderColor = RobotCardBorder
                    ),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("robot_editor_enabled")
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Bloco 1: Limites Mínimos (4 sliders animados)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RobotCardBg,
                border = BorderStroke(
                    1.dp,
                    if (robot.enabled) RobotGreen.copy(alpha = 0.35f) else RobotCardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "LIMITES MÍNIMOS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = RobotGold
                    )

                    AnimatedMetricSlider(
                        label = "Valor mínimo",
                        value = robot.minFareBrl.toFloat().coerceIn(5f, 50f),
                        valueRange = 5f..50f,
                        step = 1f,
                        accentColor = RobotGold,
                        formatValue = { "R$ %.2f".format(PtBrLocale, it) },
                        formatTooltip = { "R$ ${it.roundToInt()}" },
                        minLabel = "R$ 5",
                        maxLabel = "R$ 50",
                        onValueChangeFinished = { v ->
                            onRobotChange { it.copy(minFareBrl = v.roundToInt().toDouble()) }
                        },
                        testTag = "robot_editor_min_fare"
                    )

                    AnimatedMetricSlider(
                        label = "R$/km mínimo",
                        value = robot.minPerKmBrl.toFloat().coerceIn(1.0f, 5.0f),
                        valueRange = 1.0f..5.0f,
                        step = 0.05f,
                        accentColor = RobotGreen,
                        formatValue = { "R$ %.2f".format(PtBrLocale, it) },
                        formatTooltip = { "R$ %.2f/km".format(PtBrLocale, it) },
                        minLabel = "R$ 1,00",
                        maxLabel = "R$ 5,00",
                        onValueChangeFinished = { v ->
                            val rounded = (v * 20f).roundToInt() / 20.0
                            onRobotChange { it.copy(minPerKmBrl = rounded) }
                        },
                        testTag = "robot_editor_min_per_km"
                    )

                    AnimatedMetricSlider(
                        label = "R$/h líquido",
                        value = robot.minPerHourBrl.toFloat().coerceIn(15f, 100f),
                        valueRange = 15f..100f,
                        step = 5f,
                        accentColor = RobotCyan,
                        formatValue = { "R$ ${it.roundToInt()}/h" },
                        minLabel = "R$ 15",
                        maxLabel = "R$ 100",
                        onValueChangeFinished = { v ->
                            onRobotChange { it.copy(minPerHourBrl = v.roundToInt().toDouble()) }
                        },
                        testTag = "robot_editor_min_per_hour"
                    )

                    AnimatedMetricSlider(
                        label = "Lucro mínimo",
                        value = robot.minProfitBrl.toFloat().coerceIn(2f, 30f),
                        valueRange = 2f..30f,
                        step = 1f,
                        accentColor = RobotGreen,
                        formatValue = { "R$ %.2f".format(PtBrLocale, it) },
                        formatTooltip = { "R$ ${it.roundToInt()}" },
                        minLabel = "R$ 2",
                        maxLabel = "R$ 30",
                        onValueChangeFinished = { v ->
                            onRobotChange { it.copy(minProfitBrl = v.roundToInt().toDouble()) }
                        },
                        testTag = "robot_editor_min_profit"
                    )
                }
            }

            // Bloco 2: Embarque Máximo (2 sliders animados)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RobotCardBg,
                border = BorderStroke(1.dp, RobotCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "EMBARQUE MÁXIMO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = RobotGold
                    )

                    AnimatedMetricSlider(
                        label = "Distância máx.",
                        value = robot.maxPickupKm.toFloat().coerceIn(0.5f, 8.0f),
                        valueRange = 0.5f..8.0f,
                        step = 0.5f,
                        accentColor = RobotCyan,
                        formatValue = { "%.1f km".format(PtBrLocale, it) },
                        minLabel = "0,5 km",
                        maxLabel = "8 km",
                        onValueChangeFinished = { v ->
                            val rounded = (v * 2f).roundToInt() / 2.0
                            onRobotChange { it.copy(maxPickupKm = rounded) }
                        },
                        testTag = "robot_editor_max_pickup_km"
                    )

                    AnimatedMetricSlider(
                        label = "Tempo máx.",
                        value = robot.maxPickupMinutes.toFloat().coerceIn(2f, 25f),
                        valueRange = 2f..25f,
                        step = 1f,
                        accentColor = RobotGold,
                        formatValue = { "${it.roundToInt()} min" },
                        minLabel = "2 min",
                        maxLabel = "25 min",
                        onValueChangeFinished = { v ->
                            onRobotChange { it.copy(maxPickupMinutes = v.roundToInt().coerceIn(2, 25)) }
                        },
                        testTag = "robot_editor_max_pickup_min"
                    )
                }
            }

            // Bloco 3: Nota mínima (seletor segmentado deslizante) + Travas animadas
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RobotCardBg,
                border = BorderStroke(1.dp, RobotCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "NOTA MÍNIMA E TRAVAS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = RobotGold
                    )

                    AnimatedSegmentedGradeSelector(
                        selectedGrade = robot.minAcceptGrade,
                        onSelect = { grade -> onRobotChange { it.copy(minAcceptGrade = grade) } }
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedLockToggleChip(
                            label = "Dados completos",
                            checked = robot.requireCompleteOfferData,
                            activeColor = RobotGold,
                            onClick = {
                                onRobotChange { it.copy(requireCompleteOfferData = !it.requireCompleteOfferData) }
                            },
                            testTag = "robot_editor_require_complete"
                        )
                        AnimatedLockToggleChip(
                            label = "Bloq. bairro Ruim",
                            checked = robot.blockBadNeighborhood,
                            activeColor = RobotCoral,
                            onClick = {
                                onRobotChange { it.copy(blockBadNeighborhood = !it.blockBadNeighborhood) }
                            },
                            testTag = "robot_editor_block_bad"
                        )
                        AnimatedLockToggleChip(
                            label = "Bloq. não mapeado",
                            checked = robot.blockUnknownNeighborhood,
                            activeColor = RobotGold,
                            onClick = {
                                onRobotChange { it.copy(blockUnknownNeighborhood = !it.blockUnknownNeighborhood) }
                            },
                            testTag = "robot_editor_block_unknown"
                        )
                    }
                }
            }

            // Bloco 4: Passageiro mínimo visível diretamente (fora do accordion!)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RobotCardBg,
                border = BorderStroke(1.dp, RobotCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedMetricSlider(
                        label = "Passageiro mínimo",
                        value = robot.minPassengerRating.toFloat().coerceIn(4.00f, 5.00f),
                        valueRange = 4.00f..5.00f,
                        step = 0.05f,
                        accentColor = RobotGold,
                        formatValue = { "≥ %.2f ★".format(PtBrLocale, it) },
                        formatTooltip = { "%.2f ★".format(PtBrLocale, it) },
                        minLabel = "4,00",
                        maxLabel = "5,00",
                        leadingBadge = {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = RobotGold,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        onValueChangeFinished = { v ->
                            val rounded = (v * 20f).roundToInt() / 20.0
                            onRobotChange { it.copy(minPassengerRating = rounded) }
                        },
                        testTag = "robot_editor_rating"
                    )
                }
            }

            // Bloco 5: Modo rígido opcional (também 100% sliders — zero digitação)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RobotCardBg,
                border = BorderStroke(
                    1.dp,
                    if (robot.useCustomFilters) RobotGold.copy(alpha = 0.55f) else RobotCardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { strictExpanded = !strictExpanded }
                            .testTag("robot_editor_custom_header"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = RobotGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Modo rígido (opcional)",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (robot.useCustomFilters) "Sobrescreve limites principais" else "Toque para ajustar travas extras",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (robot.useCustomFilters) RobotGold else TextMuted
                            )
                        }
                        Icon(
                            imageVector = if (strictExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (strictExpanded) "Recolher modo rígido" else "Expandir modo rígido",
                            tint = TextSecondary
                        )
                    }

                    AnimatedVisibility(visible = strictExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = RobotCardBorder.copy(alpha = 0.6f))
                            CostToggleRow(
                                title = "Usar limites mais rígidos",
                                subtitle = "Substitui R$/km, R$/h, lucro e embarque acima.",
                                checked = robot.useCustomFilters,
                                onCheckedChange = { checked ->
                                    onRobotChange { it.copy(useCustomFilters = checked) }
                                },
                                modifier = Modifier.testTag("robot_editor_custom_enabled")
                            )
                            if (robot.useCustomFilters) {
                                AnimatedMetricSlider(
                                    label = "R$/km rígido",
                                    value = robot.customMinPerKmBrl.toFloat().coerceIn(1.0f, 5.0f),
                                    valueRange = 1.0f..5.0f,
                                    step = 0.05f,
                                    accentColor = RobotGreen,
                                    formatValue = { "R$ %.2f".format(PtBrLocale, it) },
                                    minLabel = "R$ 1,00",
                                    maxLabel = "R$ 5,00",
                                    onValueChangeFinished = { v ->
                                        onRobotChange { it.copy(customMinPerKmBrl = (v * 20f).roundToInt() / 20.0) }
                                    }
                                )
                                AnimatedMetricSlider(
                                    label = "R$/h rígido",
                                    value = robot.customMinPerHourBrl.toFloat().coerceIn(15f, 100f),
                                    valueRange = 15f..100f,
                                    step = 5f,
                                    accentColor = RobotCyan,
                                    formatValue = { "R$ ${it.roundToInt()}/h" },
                                    minLabel = "R$ 15",
                                    maxLabel = "R$ 100",
                                    onValueChangeFinished = { v ->
                                        onRobotChange { it.copy(customMinPerHourBrl = v.roundToInt().toDouble()) }
                                    }
                                )
                                AnimatedMetricSlider(
                                    label = "Lucro rígido",
                                    value = robot.customMinProfitBrl.toFloat().coerceIn(2f, 30f),
                                    valueRange = 2f..30f,
                                    step = 1f,
                                    accentColor = RobotGreen,
                                    formatValue = { "R$ %.2f".format(PtBrLocale, it) },
                                    minLabel = "R$ 2",
                                    maxLabel = "R$ 30",
                                    onValueChangeFinished = { v ->
                                        onRobotChange { it.copy(customMinProfitBrl = v.roundToInt().toDouble()) }
                                    }
                                )
                                AnimatedMetricSlider(
                                    label = "Embarque km rígido",
                                    value = robot.customMaxPickupKm.toFloat().coerceIn(0.5f, 8.0f),
                                    valueRange = 0.5f..8.0f,
                                    step = 0.5f,
                                    accentColor = RobotCyan,
                                    formatValue = { "%.1f km".format(PtBrLocale, it) },
                                    minLabel = "0,5 km",
                                    maxLabel = "8 km",
                                    onValueChangeFinished = { v ->
                                        onRobotChange { it.copy(customMaxPickupKm = (v * 2f).roundToInt() / 2.0) }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBack()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = RobotGold,
                    contentColor = RobotObsidianBg
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("robot_editor_done_button")
            ) {
                Text(
                    text = "Concluir",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = NightNavy,
            title = { Text("Excluir $displayTitle?", color = TextPrimary) },
            text = {
                Text(
                    "As regras deste robô personalizado serão removidas.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDeleteRobot()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RobotCoral, contentColor = TextPrimary)
                ) {
                    Text("Excluir", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}
