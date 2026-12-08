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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.TouchApp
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
import com.example.domain.rides.PlatformLauncher
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationResult
import com.example.domain.rides.RobotRuntimeController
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

// Tokens do design system (antes hex duplicados).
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

/**
 * Tela única de configuração do Overlay & Semáforo.
 * Substitui as antigas sub-telas fragmentadas (modelo, posição, tempo, lucro, custos, preview):
 * custos e exibição de lucro/critério ficam em "Veículo, Consumo & Custos".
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

    BackHandler { onBack() }

    Scaffold(
        containerColor = OverlayScreenBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OverlayCard(modifier = Modifier.testTag("settings_overlay_model_card")) {
                    OverlayModelSection(config = config, onUpdateOverlayConfig = onUpdateOverlayConfig)
                }
            }

            item {
                OverlayCard(modifier = Modifier.testTag("settings_overlay_metrics_card")) {
                    OverlayMetricsSection(config = config, onUpdateOverlayConfig = onUpdateOverlayConfig)
                }
            }

            item {
                OverlayCard(modifier = Modifier.testTag("settings_overlay_position_card")) {
                    OverlayPositionSection(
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
            }

            item {
                OverlayCard(modifier = Modifier.testTag("settings_overlay_timing_card")) {
                    OverlayTimingSection(config = config, onUpdateOverlayConfig = onUpdateOverlayConfig)
                }
            }

            item {
                OverlayCard(modifier = Modifier.testTag("settings_overlay_platforms_card")) {
                    OverlayPlatformsSection(
                        config = config,
                        onUpdateOverlayConfig = onUpdateOverlayConfig,
                        context = LocalContext.current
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

@Composable
private fun OverlayCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = OverlayCardBg,
        border = BorderStroke(1.dp, OverlayCardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun OverlaySectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        ),
        color = TextSecondary
    )
}

/** CARD 1: modelo (grid 2x3) e opacidade. */
@Composable
private fun OverlayModelSection(
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit
) {
    OverlaySectionTitle("MODELO & OPACIDADE")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SemaphoreOverlayStyle.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { style ->
                    val selected = config.overlayStyle == style
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) OverlayCardBorder else OverlayScreenBg,
                        border = BorderStroke(1.5.dp, if (selected) OverlayAccent else OverlayCardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdateOverlayConfig { it.copy(overlayStyle = style) } }
                            .testTag("settings_overlay_style_${style.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.shortLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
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

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Opacidade do overlay", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Text(
            text = "${config.overlayOpacityPercent}%",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = OverlayAccent
        )
    }
    Slider(
        value = config.overlayOpacityPercent.toFloat(),
        onValueChange = { v ->
            onUpdateOverlayConfig { it.copy(overlayOpacityPercent = v.roundToInt().coerceIn(65, 100)) }
        },
        valueRange = 65f..100f,
        colors = overlaySliderColors(),
        modifier = Modifier.testTag("settings_overlay_opacity_slider")
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Tamanho do overlay", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Text(
            text = "${config.overlayScalePercent}%",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = OverlayAccent
        )
    }
    Slider(
        value = config.overlayScalePercent.toFloat(),
        onValueChange = { v ->
            onUpdateOverlayConfig { it.copy(overlayScalePercent = v.roundToInt().coerceIn(60, 110)) }
        },
        valueRange = 60f..110f,
        steps = 6,
        colors = overlaySliderColors(),
        modifier = Modifier.testTag("settings_overlay_scale_slider")
    )
    Text(
        text = "Menor = card inteiro proporcional, como um zoom. Nenhum elemento ou letra é removido.",
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

/** CARD 2: o que aparece no card, igual aos interruptores do RodaPro. */
@Composable
private fun OverlayMetricsSection(
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit
) {
    OverlaySectionTitle("O QUE MOSTRAR")

    OverlayToggleRow(
        title = "Ganho por km (R$/km)",
        subtitle = "Valor da corrida dividido pelos km totais",
        checked = config.overlayShowPerKm,
        onCheckedChange = { enabled ->
            onUpdateOverlayConfig { it.copy(overlayShowPerKm = enabled) }
        },
        testTag = "settings_overlay_show_rkm"
    )
    OverlayToggleRow(
        title = "Ganho por hora (R$/h)",
        subtitle = "Valor da corrida dividido pelo tempo",
        checked = config.overlayShowPerHour,
        onCheckedChange = { enabled ->
            onUpdateOverlayConfig { it.copy(overlayShowPerHour = enabled) }
        },
        testTag = "settings_overlay_show_rh"
    )
    OverlayToggleRow(
        title = "Lucro",
        subtitle = "Quanto sobra depois dos custos",
        checked = config.overlayShowProfit,
        onCheckedChange = { enabled ->
            onUpdateOverlayConfig { it.copy(overlayShowProfit = enabled) }
        },
        testTag = "settings_overlay_show_profit"
    )
    OverlayToggleRow(
        title = "Ganho por minuto (R$/min)",
        subtitle = "Detalhe extra para corridas curtas",
        checked = config.overlayShowPerMinute,
        onCheckedChange = { enabled ->
            onUpdateOverlayConfig { it.copy(overlayShowPerMinute = enabled) }
        },
        testTag = "settings_overlay_show_rpm"
    )
    OverlayToggleRow(
        title = "Vibrar ao aparecer",
        subtitle = "Uma vibração curta quando chega oferta nova",
        checked = config.overlayVibrate,
        onCheckedChange = { enabled ->
            onUpdateOverlayConfig { it.copy(overlayVibrate = enabled) }
        },
        testTag = "settings_overlay_vibrate"
    )
    OverlayToggleRow(
        title = "Silenciar notificações",
        subtitle = "A oferta continua no card; a barra não avisa neste horário",
        checked = config.notificationQuietEnabled,
        onCheckedChange = { enabled ->
            onUpdateOverlayConfig { it.copy(notificationQuietEnabled = enabled) }
        },
        testTag = "settings_notification_quiet"
    )
    if (config.notificationQuietEnabled) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Início do silêncio", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                "${config.notificationQuietStartHour}h",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = OverlayAccent
            )
        }
        Slider(
            value = config.notificationQuietStartHour.toFloat(),
            onValueChange = { value ->
                onUpdateOverlayConfig {
                    it.copy(notificationQuietStartHour = value.toInt().coerceIn(0, 23))
                }
            },
            valueRange = 0f..23f,
            steps = 22,
            colors = overlaySliderColors(),
            modifier = Modifier.testTag("settings_notification_quiet_start")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Fim do silêncio", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                "${config.notificationQuietEndHour}h",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = OverlayAccent
            )
        }
        Slider(
            value = config.notificationQuietEndHour.toFloat(),
            onValueChange = { value ->
                onUpdateOverlayConfig {
                    it.copy(notificationQuietEndHour = value.toInt().coerceIn(0, 23))
                }
            },
            valueRange = 0f..23f,
            steps = 22,
            colors = overlaySliderColors(),
            modifier = Modifier.testTag("settings_notification_quiet_end")
        )
    }

    Spacer(modifier = Modifier.height(2.dp))
    Text("Mostrar o lucro como", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProfitDisplayMode.entries.forEach { mode ->
            val selected = config.profitDisplayMode == mode
            FilterChip(
                selected = selected,
                onClick = { onUpdateOverlayConfig { it.copy(profitDisplayMode = mode) } },
                label = { Text(mode.label) },
                modifier = Modifier.testTag("settings_overlay_profit_${mode.name.lowercase()}"),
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

@Composable
private fun OverlayToggleRow(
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

/** CARD 3: posição na tela (atalhos, visualizador compacto e sliders X/Y). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverlayPositionSection(
    posXPercent: Int,
    posYPercent: Int,
    style: SemaphoreOverlayStyle,
    onUpdatePosition: (Int, Int) -> Unit
) {
    OverlaySectionTitle("POSIÇÃO NA TELA")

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
            val active = abs(posXPercent - px) <= 3 && abs(posYPercent - py) <= 3
            FilterChip(
                selected = active,
                onClick = { onUpdatePosition(px, py) },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("settings_overlay_preset_${px}_${py}"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = OverlayAccent,
                    selectedLabelColor = MidnightBg,
                    containerColor = OverlayScreenBg,
                    labelColor = TextSecondary
                )
            )
        }
    }

    Spacer(modifier = Modifier.height(4.dp))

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
            shape = RoundedCornerShape(16.dp),
            color = MidnightBg,
            border = BorderStroke(1.dp, OverlayCardBorder)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .size(width = 112.dp, height = 160.dp)
                    .clip(RoundedCornerShape(14.dp))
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
                val markerWPx = padW * overlayFractionW
                val markerHPx = padH * overlayFractionH
                val availWPx = (padW - markerWPx).coerceAtLeast(0f)
                val availHPx = (padH - markerHPx).coerceAtLeast(0f)
                val xPx = ((posXPercent / 100f) * availWPx).roundToInt()
                val yPx = ((posYPercent / 100f) * availHPx).roundToInt()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(OverlayCardBorder.copy(alpha = 0.6f))
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = OverlayCardBorder.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, OverlayCardBorder.copy(alpha = 0.7f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Área do Botão Aceitar",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                fontSize = 8.sp
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .offset { IntOffset(xPx, yPx) }
                        .size(width = markerWPx.dp, height = markerHPx.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = OverlayAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, OverlayAccent)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = style.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = OverlayAccent,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "X:$posXPercent% Y:$posYPercent%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            fontSize = 8.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(2.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Horizontal (X)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            "$posXPercent%",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = OverlayAccent
        )
    }
    Slider(
        value = posXPercent.toFloat(),
        onValueChange = { v -> onUpdatePosition(v.roundToInt(), posYPercent) },
        valueRange = 0f..100f,
        colors = overlaySliderColors(),
        modifier = Modifier.testTag("settings_overlay_pos_x_slider")
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Vertical (Y)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            "$posYPercent%",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = OverlayAccent
        )
    }
    Slider(
        value = posYPercent.toFloat(),
        onValueChange = { v -> onUpdatePosition(posXPercent, v.roundToInt()) },
        valueRange = 0f..100f,
        colors = overlaySliderColors(),
        modifier = Modifier.testTag("settings_overlay_pos_y_slider")
    )
}

/** CARD 3: tempo na tela e modo de registro. */
@Composable
private fun OverlayTimingSection(
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit
) {
    OverlaySectionTitle("TEMPO & REGISTRO")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Tempo na tela", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Text(
            text = "${config.overlayDurationSeconds}s",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = OverlayAccent
        )
    }
    Slider(
        value = config.overlayDurationSeconds.toFloat(),
        onValueChange = { value ->
            onUpdateOverlayConfig { it.copy(overlayDurationSeconds = value.roundToInt().coerceIn(5, 60)) }
        },
        valueRange = 5f..60f,
        colors = overlaySliderColors(),
        modifier = Modifier.testTag("settings_overlay_duration_slider")
    )

    Spacer(modifier = Modifier.height(2.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        RegistrationModeChip(
            title = "Auto-registrar",
            subtitle = "Ao aceitar",
            icon = Icons.Filled.Bolt,
            selected = config.registrationMode == OverlayRegistrationMode.AUTO_REGISTER,
            onClick = {
                onUpdateOverlayConfig { it.copy(registrationMode = OverlayRegistrationMode.AUTO_REGISTER) }
            },
            modifier = Modifier.weight(1f).testTag("settings_mode_auto_register")
        )
        RegistrationModeChip(
            title = "Por toque",
            subtitle = "No overlay",
            icon = Icons.Filled.TouchApp,
            selected = config.registrationMode == OverlayRegistrationMode.TAP_TO_REGISTER,
            onClick = {
                onUpdateOverlayConfig { it.copy(registrationMode = OverlayRegistrationMode.TAP_TO_REGISTER) }
            },
            modifier = Modifier.weight(1f).testTag("settings_mode_tap_register")
        )
    }
}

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
        shape = RoundedCornerShape(12.dp),
        color = if (selected) OverlayCardBorder else OverlayScreenBg,
        border = BorderStroke(1.5.dp, if (selected) OverlayAccent else OverlayCardBorder),
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = OverlayAccent, modifier = Modifier.size(18.dp))
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            }
        }
    }
}

/** Preview local não destrutivo: renderiza o card do semáforo na tela, sem simular persistência. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverlayLocalPreviewSection(
    config: RideEvaluationConfig,
    previewGrade: SemaphoreGrade,
    onGradeChange: (SemaphoreGrade) -> Unit
) {
    OverlaySectionTitle("PREVIEW LOCAL")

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

    Spacer(modifier = Modifier.height(4.dp))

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

/** Dados fixos de simulação por nota do semáforo (mesmos valores usados antes da unificação). */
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

/** Card com botões para abrir todas as plataformas instaladas e desligar robô/overlay. */
@Composable
private fun OverlayPlatformsSection(
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    context: android.content.Context
) {
    OverlaySectionTitle("PLATAFORMAS & ROBÔ")

    val launcher = remember { PlatformLauncher }
    val installed = remember { launcher.installedPackages(context) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = {
                    launcher.launchAllInstalled(context)
                },
                modifier = Modifier.weight(1f).height(RodaDimens.ButtonHeroHeight).testTag("settings_launch_all_platforms"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OverlayAccent,
                    contentColor = OverlayScreenBg
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Abrir todas as plataformas",
                    color = OverlayScreenBg,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Button(
                onClick = {
                    // Desliga o auto-aceite.
                    onUpdateOverlayConfig { it.copy(autoAcceptEnabled = false) }
                    // Destrava o hard-lock se estiver travado.
                    if (RobotRuntimeController.isBlockedByHardLock()) {
                        RobotRuntimeController.forceUnlock("Desligar tudo: destravado manualmente")
                    }
                    // Fecha o card do overlay na tela.
                    runCatching { RodaNorteOverlayService.dismissIfShowing(context) }
                        .onFailure { android.util.Log.w("OverlayPlatforms", "Falha ao fechar overlay") }
                },
                modifier = Modifier.weight(1f).height(RodaDimens.ButtonHeroHeight).testTag("settings_shutdown_all_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Red,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Desligar robô e overlay",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (installed.isEmpty()) {
            Text(
                text = "Nenhum app de plataforma encontrado instalado.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 2
            )
        } else {
            Text(
                text = "${installed.size} plataforma(s) instalada(s) será(ão) aberta(s): ${installed.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
