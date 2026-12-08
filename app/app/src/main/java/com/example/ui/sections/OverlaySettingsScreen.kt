package com.example.ui.sections

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.Divider
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults

import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.SemaphoreOverlayCard
import com.example.ui.components.semaphoreAccentColor
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.RodaDimens
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

// Tokens do design system.
private val OverlayScreenBg = MidnightBg
private val OverlayCardBg = CardNavy
private val OverlayCardBorder = BorderNavy
private val OverlayAccent = RodaYellow

@Composable
private fun overlaySliderColors() = SliderDefaults.colors(
    thumbColor = OverlayAccent,
    activeTrackColor = OverlayAccent,
    inactiveTrackColor = OverlayCardBorder
)

/** Abas da tela de configurações do Overlay. */
enum class OverlayTab(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    VISUAL("Visual", Icons.Filled.Palette),
    COMPORTAMENTO("Comportamento", Icons.Filled.Tune),
    POSICAO("Posição", Icons.Filled.DragIndicator),
    AVANCADO("Avançado", Icons.Filled.Settings)
}

/**
 * Tela de configuração do Overlay & Semáforo organizada em abas.
 * Visual: modelo, opacidade, tamanho
 * Comportamento: métricas, vibração, silêncio, lucro
 * Posição: presets, arrastar, X/Y
 * Avançado: tempo, registro, preview
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OverlaySettingsScreen(
    config: RideEvaluationConfig,
    overlayPermissionGranted: Boolean,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var previewGrade by remember { mutableStateOf(SemaphoreGrade.OTIMA) }
    var showPreviewDrawer by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(OverlayTab.VISUAL) }

    BackHandler { onBack() }

    Scaffold(
        containerColor = OverlayScreenBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = {
                        Text(
                            text = "Overlay & Semáforo",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("settings_overlay_back")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = TextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = OverlayScreenBg)
                )
                // Tab row - FilterChips horizontais
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = OverlayScreenBg,
                    border = BorderStroke(1.dp, OverlayCardBorder.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OverlayTab.values().forEach { tab ->
                            val selected = selectedTab == tab
                            FilterChip(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_tab_${tab.name.lowercase()}"),
                                label = {
                                    Row(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(tab.icon, contentDescription = null, tint = if (selected) OverlayAccent else TextMuted, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                            ),
                                            color = if (selected) OverlayAccent else TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OverlayAccent.copy(alpha = 0.15f),
                                    selectedLabelColor = OverlayAccent,
                                    containerColor = OverlayScreenBg,
                                    labelColor = TextSecondary,
                                    disabledContainerColor = OverlayCardBorder.copy(alpha = 0.3f),
                                    disabledLabelColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OverlayScreenBg)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showPreviewDrawer = !showPreviewDrawer },
                    modifier = Modifier
                        .weight(1f)
                        .height(RodaDimens.ButtonHeroHeight)
                        .testTag("settings_toggle_preview_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OverlayCardBorder)
                ) {
                    Icon(
                        imageVector = if (showPreviewDrawer) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPreviewDrawer) "Fechar preview" else "Ver preview local",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Preview",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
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
                        .weight(1.2f)
                        .height(RodaDimens.ButtonHeroHeight)
                        .testTag("settings_test_floating_overlay_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OverlayAccent,
                        contentColor = OverlayScreenBg
                    )
                ) {
                    Icon(
                        imageVector = if (overlayPermissionGranted) Icons.Filled.Traffic else Icons.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Testar Overlay",
                        color = OverlayScreenBg,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OverlayScreenBg)
                .testTag("settings_overlay_screen"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                when (selectedTab) {
                    OverlayTab.VISUAL -> VisualTabContent(config = config, onUpdate = onUpdateOverlayConfig)
                    OverlayTab.COMPORTAMENTO -> ComportamentoTabContent(config = config, onUpdate = onUpdateOverlayConfig)
                    OverlayTab.POSICAO -> PosicaoTabContent(config = config, onUpdatePosition = { x, y ->
                        onUpdateOverlayConfig { it.copy(overlayPositionXPercent = x.coerceIn(0, 100), overlayPositionYPercent = y.coerceIn(0, 100)) }
                    })
                    OverlayTab.AVANCADO -> AvancadoTabContent(
                        config = config,
                        onUpdate = onUpdateOverlayConfig,
                        previewGrade = previewGrade,
                        onPreviewGradeChange = { previewGrade = it },
                        onShowPreviewDrawerChange = { showPreviewDrawer = it },
                        showPreviewDrawer = showPreviewDrawer,
                        context = context,
                        overlayPermissionGranted = overlayPermissionGranted
                    )
                }
            }
        }

        if (showPreviewDrawer) {
            ModalBottomSheet(
                onDismissRequest = { showPreviewDrawer = false },
                containerColor = OverlayCardBg
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp)
                ) {
                    OverlayLocalPreviewSection(
                        config = config,
                        previewGrade = previewGrade,
                        onGradeChange = { previewGrade = it }
                    )
                }
            }
        }
    }
}

/** Container de seção padrão - mais compacto. */
@Composable
private fun SettingsSection(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = OverlayCardBg,
        border = BorderStroke(1.dp, OverlayCardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = TextSecondary
        )
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

/** Linha label + valor + slider alinhados. */
@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    steps: Int? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = OverlayAccent
            )
        }
        Slider(
            modifier = Modifier
                .width(140.dp)
                .testTag("slider_${label.lowercase().replace(" ", "_")}"),
            enabled = enabled,
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps ?: 0,
            colors = overlaySliderColors()
        )
    }
}

/** Toggle row padronizado. */
@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MidnightBg,
                checkedTrackColor = OverlayAccent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

/** ==================== ABA VISUAL ==================== */
@Composable
private fun VisualTabContent(
    config: RideEvaluationConfig,
    onUpdate: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit
) {
    SettingsSection {
        SectionHeader("Modelo do Card", "Escolha o estilo visual do semáforo")

        // Grid 2x3 de estilos
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SemaphoreOverlayStyle.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { style ->
                        val selected = config.overlayStyle == style
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) OverlayCardBorder.copy(alpha = 0.3f) else OverlayScreenBg,
                            border = BorderStroke(1.5.dp, if (selected) OverlayAccent else OverlayCardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdate { it.copy(overlayStyle = style) } }
                                .testTag("settings_style_${style.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = style.shortLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    ),
                                    color = if (selected) OverlayAccent else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Opacidade e Tamanho - sliders alinhados
        SettingsDivider()
        SectionHeader("Aparência", "Opacidade e escala do card")

        SliderRow(
            label = "Opacidade",
            valueText = "${config.overlayOpacityPercent}%",
            value = config.overlayOpacityPercent.toFloat(),
            range = 65f..100f,
            onValueChange = { v -> onUpdate { it.copy(overlayOpacityPercent = v.roundToInt().coerceIn(65, 100)) } }
        )

        SliderRow(
            label = "Tamanho",
            valueText = "${config.overlayScalePercent}%",
            value = config.overlayScalePercent.toFloat(),
            range = 60f..110f,
            steps = 6,
            onValueChange = { v -> onUpdate { it.copy(overlayScalePercent = v.roundToInt().coerceIn(60, 110)) } }
        )

        Text(
            text = "Escala uniforme do card — nenhum elemento removido, como zoom.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 2
        )
    }
}

/** ==================== ABA COMPORTAMENTO ==================== */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComportamentoTabContent(
    config: RideEvaluationConfig,
    onUpdate: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit
) {
    SettingsSection {
        SectionHeader("Métricas no Card", "O que aparece no semáforo")

        ToggleRow(
            title = "Ganho por km (R$/km)",
            subtitle = "Valor total ÷ km totais",
            checked = config.overlayShowPerKm,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayShowPerKm = enabled) } },
            testTag = "settings_show_rkm"
        )
        ToggleRow(
            title = "Ganho por hora (R$/h)",
            subtitle = "Valor total ÷ tempo estimado",
            checked = config.overlayShowPerHour,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayShowPerHour = enabled) } },
            testTag = "settings_show_rh"
        )
        ToggleRow(
            title = "Lucro líquido",
            subtitle = "Valor − custos estimados",
            checked = config.overlayShowProfit,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayShowProfit = enabled) } },
            testTag = "settings_show_profit"
        )
        ToggleRow(
            title = "Ganho por minuto (R$/min)",
            subtitle = "Útil para corridas curtas",
            checked = config.overlayShowPerMinute,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayShowPerMinute = enabled) } },
            testTag = "settings_show_rpm"
        )

        SettingsDivider()
        SectionHeader("Feedback", "Vibração e notificações")

        ToggleRow(
            title = "Vibrar ao aparecer",
            subtitle = "Pulso curto na nova oferta",
            checked = config.overlayVibrate,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayVibrate = enabled) } },
            testTag = "settings_vibrate"
        )

        ToggleRow(
            title = "Silenciar notificações",
            subtitle = "Oferta no card, sem aviso na barra",
            checked = config.notificationQuietEnabled,
            onCheckedChange = { enabled -> onUpdate { it.copy(notificationQuietEnabled = enabled) } },
            testTag = "settings_notification_quiet"
        )

        AnimatedVisibility(visible = config.notificationQuietEnabled) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SliderRow(
                    label = "Início do silêncio",
                    valueText = "${config.notificationQuietStartHour}h",
                    value = config.notificationQuietStartHour.toFloat(),
                    range = 0f..23f,
                    steps = 23,
                    onValueChange = { v -> onUpdate { it.copy(notificationQuietStartHour = v.toInt().coerceIn(0, 23)) } }
                )
                SliderRow(
                    label = "Fim do silêncio",
                    valueText = "${config.notificationQuietEndHour}h",
                    value = config.notificationQuietEndHour.toFloat(),
                    range = 0f..23f,
                    steps = 23,
                    onValueChange = { v -> onUpdate { it.copy(notificationQuietEndHour = v.toInt().coerceIn(0, 23)) } }
                )
            }
        }

        SettingsDivider()
        SectionHeader("Exibição do Lucro", "Como mostrar o valor líquido")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProfitDisplayMode.entries.forEach { mode ->
                val selected = config.profitDisplayMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onUpdate { it.copy(profitDisplayMode = mode) } },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f).testTag("settings_profit_${mode.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OverlayAccent,
                        selectedLabelColor = MidnightBg,
                        containerColor = OverlayScreenBg,
                        labelColor = TextSecondary
                    )
                )
            }
        }
    }
}

/** ==================== ABA POSIÇÃO ==================== */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PosicaoTabContent(
    config: RideEvaluationConfig,
    onUpdatePosition: (Int, Int) -> Unit
) {
    val posX = config.overlayPositionXPercent
    val posY = config.overlayPositionYPercent
    val style = config.overlayStyle

    SettingsSection {
        SectionHeader("Presets Rápidos", "Toque para posicionar")

        val presets = listOf(
            Triple("Topo", 50, 12),
            Triple("Centro", 50, 44),
            Triple("Acima Aceitar", 50, 68),
            Triple("Sup. Dir.", 96, 12),
            Triple("Inf. Dir.", 96, 78)
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            maxItemsInEachRow = 3
        ) {
            presets.forEach { (label, px, py) ->
                val active = abs(posX - px) <= 3 && abs(posY - py) <= 3
                FilterChip(
                    selected = active,
                    onClick = { onUpdatePosition(px, py) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("settings_preset_${px}_${py}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OverlayAccent,
                        selectedLabelColor = MidnightBg,
                        containerColor = OverlayScreenBg,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        SettingsDivider()
        SectionHeader("Arrastar na Tela", "Visualize e posicione livremente")

        // Visualizador compacto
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
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg,
                border = BorderStroke(1.dp, OverlayCardBorder)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .size(width = 100.dp, height = 140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MidnightBg)
                        .onSizeChanged { padSize = it }
                        .pointerInput(style) {
                            detectTapGestures { tap -> updateFromOffset(tap.x, tap.y, padSize.width, padSize.height) }
                        }
                        .pointerInput(style) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                updateFromOffset(change.position.x, change.position.y, padSize.width, padSize.height)
                            }
                        }
                        .testTag("settings_position_pad")
                ) {
                    val padW = constraints.maxWidth.toFloat()
                    val padH = constraints.maxHeight.toFloat()
                    val markerWPx = padW * overlayFractionW
                    val markerHPx = padH * overlayFractionH
                    val availWPx = (padW - markerWPx).coerceAtLeast(0f)
                    val availHPx = (padH - markerHPx).coerceAtLeast(0f)
                    val xPx = ((posX / 100f) * availWPx).roundToInt()
                    val yPx = ((posY / 100f) * availHPx).roundToInt()

                    Column(
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(OverlayCardBorder.copy(alpha = 0.5f))
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = OverlayCardBorder.copy(alpha = 0.3f),
                            border = BorderStroke(1.dp, OverlayCardBorder.copy(alpha = 0.6f))
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Área do Botão Aceitar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    fontSize = 7.sp
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .offset { IntOffset(xPx, yPx) }
                            .size(width = markerWPx.dp, height = markerHPx.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = OverlayAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.2.dp, OverlayAccent)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(1.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = style.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = OverlayAccent,
                                fontSize = 8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "X:$posX% Y:$posY%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                fontSize = 7.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        SettingsDivider()
        SectionHeader("Ajuste Fino", "Sliders X e Y alinhados")

        SliderRow(
            label = "Horizontal (X)",
            valueText = "$posX%",
            value = posX.toFloat(),
            range = 0f..100f,
            onValueChange = { v -> onUpdatePosition(v.roundToInt(), posY) }
        )

        SliderRow(
            label = "Vertical (Y)",
            valueText = "$posY%",
            value = posY.toFloat(),
            range = 0f..100f,
            onValueChange = { v -> onUpdatePosition(posX, v.roundToInt()) }
        )
    }
}

/** ==================== ABA AVANÇADO ==================== */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvancadoTabContent(
    config: RideEvaluationConfig,
    onUpdate: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    previewGrade: SemaphoreGrade,
    onPreviewGradeChange: (SemaphoreGrade) -> Unit,
    onShowPreviewDrawerChange: (Boolean) -> Unit,
    showPreviewDrawer: Boolean,
    context: android.content.Context,
    overlayPermissionGranted: Boolean
) {
    SettingsSection {
        SectionHeader("Tempo na Tela", "Duração do card do semáforo")

        SliderRow(
            label = "Duração",
            valueText = "${config.overlayDurationSeconds}s",
            value = config.overlayDurationSeconds.toFloat(),
            range = 5f..60f,
            onValueChange = { v -> onUpdate { it.copy(overlayDurationSeconds = v.roundToInt().coerceIn(5, 60)) } }
        )

        SettingsDivider()
        SectionHeader("Modo de Registro", "Como a corrida entra no histórico")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RegistrationModeChip(
                title = "Auto-registrar",
                subtitle = "Ao aceitar a corrida",
                icon = Icons.Filled.Bolt,
                selected = config.registrationMode == OverlayRegistrationMode.AUTO_REGISTER,
                onClick = { onUpdate { it.copy(registrationMode = OverlayRegistrationMode.AUTO_REGISTER) } },
                modifier = Modifier.weight(1f).testTag("settings_mode_auto")
            )
            RegistrationModeChip(
                title = "Por toque",
                subtitle = "Toque no card para registrar",
                icon = Icons.Filled.DragIndicator,
                selected = config.registrationMode == OverlayRegistrationMode.TAP_TO_REGISTER,
                onClick = { onUpdate { it.copy(registrationMode = OverlayRegistrationMode.TAP_TO_REGISTER) } },
                modifier = Modifier.weight(1f).testTag("settings_mode_tap")
            )
        }

        SettingsDivider()
        SectionHeader("Preview Local", "Teste visual do semáforo")

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SemaphoreGrade.entries.forEach { g ->
                val gColor = semaphoreAccentColor(g)
                FilterChip(
                    selected = previewGrade == g,
                    onClick = { onPreviewGradeChange(g) },
                    label = { Text(g.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = gColor.copy(alpha = 0.22f),
                        selectedLabelColor = gColor,
                        containerColor = OverlayScreenBg,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val previewEval = buildPreviewEvaluation(previewGrade, config.autoAcceptEnabled)
        val previewFare = when (previewGrade) {
            SemaphoreGrade.CATASTROFE -> 8.90
            SemaphoreGrade.EXTRAORDINARIA -> 27.90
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

        SettingsDivider()
        SectionHeader("Ações", "Teste e permissões")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onShowPreviewDrawerChange(!showPreviewDrawer) },
                modifier = Modifier.weight(1f).height(44.dp).testTag("settings_preview_toggle"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, OverlayCardBorder)
            ) {
                Icon(
                    imageVector = if (showPreviewDrawer) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (showPreviewDrawer) "Fechar preview" else "Ver preview",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Preview", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }

            Button(
                onClick = {
                    if (overlayPermissionGranted) {
                        RodaNorteOverlayService.showPreviewSample(context, config, previewGrade)
                    } else {
                        SystemPermissionsHelper.openOverlaySettings(context)
                    }
                },
                modifier = Modifier.weight(1.2f).height(44.dp).testTag("settings_test_overlay"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OverlayAccent,
                    contentColor = OverlayScreenBg
                )
            ) {
                Icon(
                    imageVector = if (overlayPermissionGranted) Icons.Filled.Traffic else Icons.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Testar Overlay", color = OverlayScreenBg, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

/** Chip de modo de registro - mais compacto. */
@Composable
private fun RegistrationModeChip(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) OverlayCardBorder else OverlayScreenBg,
        border = BorderStroke(1.2.dp, if (selected) OverlayAccent else OverlayCardBorder),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = OverlayAccent, modifier = Modifier.size(16.dp))
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            }
        }
    }
}

/** Divisor visual entre seções. */
@Composable
private fun SettingsDivider() {
    Spacer(modifier = Modifier.height(4.dp))
    Divider(
        color = OverlayCardBorder.copy(alpha = 0.3f),
        thickness = 1.dp
    )
    Spacer(modifier = Modifier.height(4.dp))
}

/** Preview local não destrutivo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverlayLocalPreviewSection(
    config: RideEvaluationConfig,
    previewGrade: SemaphoreGrade,
    onGradeChange: (SemaphoreGrade) -> Unit
) {
    SectionHeader("Preview do Semáforo", "Escolha a nota para simular")

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SemaphoreGrade.entries.forEach { g ->
            val gColor = semaphoreAccentColor(g)
            FilterChip(
                selected = previewGrade == g,
                onClick = { onGradeChange(g) },
                label = { Text(g.label, style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = gColor.copy(alpha = 0.22f),
                    selectedLabelColor = gColor,
                    containerColor = OverlayScreenBg,
                    labelColor = TextSecondary
                )
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    val previewEval = buildPreviewEvaluation(previewGrade, config.autoAcceptEnabled)
    val previewFare = when (previewGrade) {
        SemaphoreGrade.CATASTROFE -> 8.90
        SemaphoreGrade.EXTRAORDINARIA -> 27.90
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

/** Dados fixos de simulação por nota do semáforo. */
internal fun buildPreviewEvaluation(grade: SemaphoreGrade, autoAcceptEnabled: Boolean): RideEvaluationResult = when (grade) {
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
    SemaphoreGrade.EXTRAORDINARIA -> RideEvaluationResult(
        earningsPerKm = 4.10,
        earningsPerHour = 103.00,
        earningsPerMinute = 1.72,
        totalDistanceKm = 6.8,
        estimatedCostBrl = 4.10,
        estimatedNetProfitBrl = 23.80,
        profitMarginPercent = 85.3,
        semaphoreGrade = SemaphoreGrade.EXTRAORDINARIA,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Nova Brasília", NeighborhoodRisk.BOM),
        autoAcceptApproved = autoAcceptEnabled,
        autoAcceptReason = if (autoAcceptEnabled) "Aprovada: oferta extraordinária" else "Robô desativado",
        rentabilityScore = 97,
        returnPotentialLabel = "Alto",
        smartAlertMessage = "Oferta extraordinária • Retorno alto"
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