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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Traffic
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
import androidx.compose.material3.TextButton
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
private val OverlayGreen = Color(0xFF00C853)

/** Páginas da configuração do Overlay (estilo RotaPro: Início + sub-telas). */
private enum class OverlayPage { INICIO, ESTILO, POSICAO, AVANCADO }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverlaySettingsScreen(
    config: RideEvaluationConfig,
    overlayPermissionGranted: Boolean,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf(OverlayPage.INICIO) }
    var previewGrade by remember { mutableStateOf(SemaphoreGrade.OTIMA) }
    var showPreviewDrawer by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        if (page == OverlayPage.INICIO) onBack() else page = OverlayPage.INICIO
    }

    val title = when (page) {
        OverlayPage.INICIO -> "Overlay & Semáforo"
        OverlayPage.ESTILO -> "Estilo do Cartão"
        OverlayPage.POSICAO -> "Posição na Tela"
        OverlayPage.AVANCADO -> "Avançado"
    }

    Scaffold(
        containerColor = OverlayScreenBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { if (page == OverlayPage.INICIO) onBack() else page = OverlayPage.INICIO },
                        modifier = Modifier.testTag("settings_overlay_back")
                    ) {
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
            if (page == OverlayPage.INICIO) {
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
                            containerColor = OverlayGreen,
                            contentColor = Color.White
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
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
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
            when (page) {
                OverlayPage.INICIO -> item {
                    InicioContent(
                        config = config,
                        onNavigate = { page = it },
                        overlayPermissionGranted = overlayPermissionGranted
                    )
                }
                OverlayPage.ESTILO -> item {
                    EstiloContent(
                        config = config,
                        onUpdate = onUpdateOverlayConfig,
                        previewGrade = previewGrade,
                        onPreviewGradeChange = { previewGrade = it }
                    )
                }
                OverlayPage.POSICAO -> item {
                    PosicaoContent(
                        config = config,
                        onUpdatePosition = { x, y ->
                            onUpdateOverlayConfig { it.copy(overlayPositionXPercent = x, overlayPositionYPercent = y) }
                        }
                    )
                }
                OverlayPage.AVANCADO -> item {
                    AvancadoContent(
                        config = config,
                        onUpdate = onUpdateOverlayConfig,
                        previewGrade = previewGrade,
                        onPreviewGradeChange = { previewGrade = it },
                        showPreviewDrawer = showPreviewDrawer,
                        onShowPreviewDrawerChange = { showPreviewDrawer = it },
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

/* ==================== INÍCIO (estilo RotaPro) ==================== */

@Composable
private fun InicioContent(
    config: RideEvaluationConfig,
    onNavigate: (OverlayPage) -> Unit,
    overlayPermissionGranted: Boolean
) {
    var previewGrade by remember { mutableStateOf(SemaphoreGrade.OTIMA) }

    // Pré-visualização do cartão com ações (estilo da tela de referência)
    RodaProSection("PRÉVIA DO CARTÃO") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionChipOverlay(
                label = "Recusar",
                grade = SemaphoreGrade.RUIM,
                selected = previewGrade == SemaphoreGrade.RUIM,
                onClick = { previewGrade = SemaphoreGrade.RUIM },
                modifier = Modifier.weight(1f)
            )
            ActionChipOverlay(
                label = "Atenção",
                grade = SemaphoreGrade.MEDIA,
                selected = previewGrade == SemaphoreGrade.MEDIA,
                onClick = { previewGrade = SemaphoreGrade.MEDIA },
                modifier = Modifier.weight(1f)
            )
            ActionChipOverlay(
                label = "Aceitar",
                grade = SemaphoreGrade.OTIMA,
                selected = previewGrade == SemaphoreGrade.OTIMA,
                onClick = { previewGrade = SemaphoreGrade.OTIMA },
                modifier = Modifier.weight(1f)
            )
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

    // Cartão Overlay & Semáforo (estilo RotaPro: título + switch + resumo + ajustes)
    RodaProCard(
        title = "Overlay & Semáforo",
        subtitle = if (overlayPermissionGranted) "Visível fora do app" else "Permissão necessária",
        switchChecked = overlayPermissionGranted,
        onSwitchChange = null,
        summary = "${config.overlayStyle.shortLabel} • ${config.overlayOpacityPercent}% • ${config.overlayDurationSeconds}s",
        onAjustesClick = { onNavigate(OverlayPage.ESTILO) },
        ajustesLabel = "Estilo do Cartão"
    )

    // Cartão Posição
    RodaProCard(
        title = "Posição na Tela",
        subtitle = "Onde o cartão aparece",
        switchChecked = null,
        onSwitchChange = null,
        summary = "X ${config.overlayPositionXPercent}% • Y ${config.overlayPositionYPercent}%",
        onAjustesClick = { onNavigate(OverlayPage.POSICAO) },
        ajustesLabel = "Ajustar Posição"
    )

    // Cartão Métricas (toggle simples)
    RodaProCard(
        title = "Métricas no Cartão",
        subtitle = "O que aparece no semáforo",
        switchChecked = null,
        onSwitchChange = null,
        summary = buildString {
            if (config.overlayShowPerKm) append("R$/km ")
            if (config.overlayShowPerHour) append("R$/h ")
            if (config.overlayShowProfit) append("Lucro ")
            if (config.overlayShowPerMinute) append("R$/min")
            if (isEmpty()) append("Nenhuma")
        },
        onAjustesClick = { onNavigate(OverlayPage.ESTILO) },
        ajustesLabel = "Escolher Métricas"
    )

    // Cartão Avançado
    RodaProCard(
        title = "Avançado",
        subtitle = "Tempo, registro e preview",
        switchChecked = null,
        onSwitchChange = null,
        summary = "Registro: ${if (config.registrationMode == OverlayRegistrationMode.AUTO_REGISTER) "Auto" else "Por toque"} • Vibração: ${if (config.overlayVibrate) "Sim" else "Não"}",
        onAjustesClick = { onNavigate(OverlayPage.AVANCADO) },
        ajustesLabel = "Abrir Avançado"
    )
}

/** Cartão no estilo RotaPro: título + switch + resumo + botão de ajustes. */
@Composable
private fun RodaProCard(
    title: String,
    subtitle: String,
    switchChecked: Boolean?,
    onSwitchChange: ((Boolean) -> Unit)?,
    summary: String,
    onAjustesClick: () -> Unit,
    ajustesLabel: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = OverlayCardBg,
        border = BorderStroke(1.dp, OverlayCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Linha 1: título + switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                if (switchChecked != null && onSwitchChange != null) {
                    Switch(
                        checked = switchChecked,
                        onCheckedChange = onSwitchChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = OverlayGreen
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Linha 2: resumo + botão ajustes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(
                    onClick = onAjustesClick,
                    modifier = Modifier.testTag("settings_ajustes_${title.lowercase().replace(" ", "_")}")
                ) {
                    Text(
                        text = ajustesLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = OverlayAccent
                    )
                    Icon(
                        imageVector = Icons.Filled.ArrowForward,
                        contentDescription = null,
                        tint = OverlayAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/* ==================== ESTILO DO CARTÃO (sub-tela) ==================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EstiloContent(
    config: RideEvaluationConfig,
    onUpdate: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    previewGrade: SemaphoreGrade,
    onPreviewGradeChange: (SemaphoreGrade) -> Unit
) {
    // Seção: Ver a prévia como
    RodaProSection("VER A PRÉVIA COMO") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                SemaphoreGrade.RUIM to "Recusar",
                SemaphoreGrade.MEDIA to "Atenção",
                SemaphoreGrade.OTIMA to "Aceitar"
            ).forEach { (grade, label) ->
                val selected = previewGrade == grade
                FilterChip(
                    selected = selected,
                    onClick = { onPreviewGradeChange(grade) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OverlayAccent,
                        selectedLabelColor = OverlayScreenBg,
                        containerColor = OverlayScreenBg,
                        labelColor = TextSecondary
                    )
                )
            }
        }
    }

    // Seção: Modelo do cartão
    RodaProSection("MODELO DO CARTÃO") {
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
                            color = if (selected) OverlayCardBorder else OverlayScreenBg,
                            border = BorderStroke(1.5.dp, if (selected) OverlayAccent else OverlayCardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdate { it.copy(overlayStyle = style) } }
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
    }

    // Seção: Opacidade e Tamanho (steppers estilo RotaPro)
    RodaProSection("APARÊNCIA") {
        RodaProStepper(
            label = "Opacidade",
            value = config.overlayOpacityPercent,
            unit = "%",
            min = 65,
            max = 100,
            step = 5,
            onValueChange = { v -> onUpdate { it.copy(overlayOpacityPercent = v) } }
        )
        RodaProStepper(
            label = "Tamanho",
            value = config.overlayScalePercent,
            unit = "%",
            min = 60,
            max = 110,
            step = 5,
            onValueChange = { v -> onUpdate { it.copy(overlayScalePercent = v) } }
        )
        Text(
            text = "Escala uniforme do card — nenhum elemento removido, como zoom.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 2
        )
    }

    // Seção: Métricas no cartão
    RodaProSection("MÉTRICAS NO CARTÃO") {
        RodaProToggle(
            title = "Ganho por km (R$/km)",
            checked = config.overlayShowPerKm,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayShowPerKm = enabled) } }
        )
        RodaProToggle(
            title = "Ganho por hora (R$/h)",
            checked = config.overlayShowPerHour,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayShowPerHour = enabled) } }
        )
        RodaProToggle(
            title = "Lucro líquido",
            checked = config.overlayShowProfit,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayShowProfit = enabled) } }
        )
        RodaProToggle(
            title = "Ganho por minuto (R$/min)",
            checked = config.overlayShowPerMinute,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayShowPerMinute = enabled) } }
        )
    }

    // Seção: Exibição do lucro
    RodaProSection("EXIBIÇÃO DO LUCRO") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfitDisplayMode.entries.forEach { mode ->
                val selected = config.profitDisplayMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onUpdate { it.copy(profitDisplayMode = mode) } },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OverlayAccent,
                        selectedLabelColor = OverlayScreenBg,
                        containerColor = OverlayScreenBg,
                        labelColor = TextSecondary
                    )
                )
            }
        }
    }

    // Seção: Restaurar padrão
    RodaProSection("RESTAURAR") {
        OutlinedButton(
            onClick = {
                onUpdate {
                    it.copy(
                        overlayStyle = SemaphoreOverlayStyle.PAINEL_VELOCIMETRO,
                        overlayOpacityPercent = 100,
                        overlayScalePercent = 100,
                        overlayShowPerKm = true,
                        overlayShowPerHour = true,
                        overlayShowProfit = true,
                        overlayShowPerMinute = false,
                        profitDisplayMode = ProfitDisplayMode.NET_VALUE
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, OverlayCardBorder)
        ) {
            Text("Restaurar padrão", color = TextSecondary, fontWeight = FontWeight.SemiBold)
        }
    }
}

/* ==================== POSIÇÃO (sub-tela) ==================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PosicaoContent(
    config: RideEvaluationConfig,
    onUpdatePosition: (Int, Int) -> Unit
) {
    val posX = config.overlayPositionXPercent
    val posY = config.overlayPositionYPercent

    // Seção: Presets rápidos
    RodaProSection("PRESETS RÁPIDOS") {
        val presets = listOf(
            Triple("Topo", 50, 12),
            Triple("Centro", 50, 44),
            Triple("Acima Aceitar", 50, 68),
            Triple("Sup. Dir.", 96, 12),
            Triple("Inf. Dir.", 96, 78)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { (label, px, py) ->
                val active = abs(posX - px) <= 3 && abs(posY - py) <= 3
                FilterChip(
                    selected = active,
                    onClick = { onUpdatePosition(px, py) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OverlayAccent,
                        selectedLabelColor = OverlayScreenBg,
                        containerColor = OverlayScreenBg,
                        labelColor = TextSecondary
                    )
                )
            }
        }
    }

    // Seção: Arrastar na tela
    RodaProSection("ARRASTAR NA TELA") {
        var padSize by remember { mutableStateOf(IntSize.Zero) }
        val overlayFractionW = when (config.overlayStyle) {
            SemaphoreOverlayStyle.BOLHA_FLUTUANTE_MINIMAL -> 0.56f
            SemaphoreOverlayStyle.PILULA_COMPACTA -> 0.72f
            else -> 0.80f
        }
        val overlayFractionH = when (config.overlayStyle) {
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
                        .pointerInput(config.overlayStyle) {
                            detectTapGestures { tap -> updateFromOffset(tap.x, tap.y, padSize.width, padSize.height) }
                        }
                        .pointerInput(config.overlayStyle) {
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
                                text = config.overlayStyle.shortLabel,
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
    }

    // Seção: Ajuste fino (steppers)
    RodaProSection("AJUSTE FINO") {
        RodaProStepper(
            label = "Horizontal (X)",
            value = posX,
            unit = "%",
            min = 0,
            max = 100,
            step = 5,
            onValueChange = { v -> onUpdatePosition(v, posY) }
        )
        RodaProStepper(
            label = "Vertical (Y)",
            value = posY,
            unit = "%",
            min = 0,
            max = 100,
            step = 5,
            onValueChange = { v -> onUpdatePosition(posX, v) }
        )
    }
}

/* ==================== AVANÇADO (sub-tela) ==================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvancadoContent(
    config: RideEvaluationConfig,
    onUpdate: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    previewGrade: SemaphoreGrade,
    onPreviewGradeChange: (SemaphoreGrade) -> Unit,
    showPreviewDrawer: Boolean,
    onShowPreviewDrawerChange: (Boolean) -> Unit,
    context: android.content.Context,
    overlayPermissionGranted: Boolean
) {
    // Seção: Tempo na tela
    RodaProSection("TEMPO NA TELA") {
        RodaProStepper(
            label = "Duração do cartão",
            value = config.overlayDurationSeconds,
            unit = "s",
            min = 5,
            max = 60,
            step = 5,
            onValueChange = { v -> onUpdate { it.copy(overlayDurationSeconds = v) } }
        )
    }

    // Seção: Modo de registro
    RodaProSection("MODO DE REGISTRO") {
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
    }

    // Seção: Feedback
    RodaProSection("FEEDBACK") {
        RodaProToggle(
            title = "Vibrar ao aparecer",
            checked = config.overlayVibrate,
            onCheckedChange = { enabled -> onUpdate { it.copy(overlayVibrate = enabled) } }
        )
        RodaProToggle(
            title = "Silenciar notificações",
            checked = config.notificationQuietEnabled,
            onCheckedChange = { enabled -> onUpdate { it.copy(notificationQuietEnabled = enabled) } }
        )
        AnimatedVisibility(visible = config.notificationQuietEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RodaProStepper(
                    label = "Início do silêncio",
                    value = config.notificationQuietStartHour,
                    unit = "h",
                    min = 0,
                    max = 23,
                    step = 1,
                    onValueChange = { v -> onUpdate { it.copy(notificationQuietStartHour = v) } }
                )
                RodaProStepper(
                    label = "Fim do silêncio",
                    value = config.notificationQuietEndHour,
                    unit = "h",
                    min = 0,
                    max = 23,
                    step = 1,
                    onValueChange = { v -> onUpdate { it.copy(notificationQuietEndHour = v) } }
                )
            }
        }
    }

    // Seção: Preview local
    RodaProSection("PREVIEW LOCAL") {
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
    }

    // Seção: Ações
    RodaProSection("AÇÕES") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onShowPreviewDrawerChange(!showPreviewDrawer) },
                modifier = Modifier.weight(1f).height(44.dp),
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
                modifier = Modifier.weight(1.2f).height(44.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OverlayGreen,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = if (overlayPermissionGranted) Icons.Filled.Traffic else Icons.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Testar Overlay", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

/* ==================== COMPONENTES RODAPRO ==================== */

/** Seção no estilo RotaPro: título em caixa alta + conteúdo. */
@Composable
private fun RodaProSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(OverlayCardBg, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = TextSecondary
        )
        content()
    }
}

/** Toggle no estilo RotaPro: título à esquerda, switch à direita. */
@Composable
private fun RodaProToggle(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = OverlayGreen
            )
        )
    }
}

/** Stepper no estilo RotaPro: label + valor + botões − / +. */
@Composable
private fun RodaProStepper(
    label: String,
    value: Int,
    unit: String,
    min: Int,
    max: Int,
    step: Int,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { if (value > min) onValueChange(value - step) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = "Diminuir",
                    tint = if (value > min) OverlayAccent else TextMuted
                )
            }
            Text(
                text = "$value$unit",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = OverlayAccent,
                modifier = Modifier.width(52.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(
                onClick = { if (value < max) onValueChange(value + step) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Aumentar",
                    tint = if (value < max) OverlayAccent else TextMuted
                )
            }
        }
    }
}

/** Chip de modo de registro. */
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

/* ==================== PREVIEW LOCAL ==================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverlayLocalPreviewSection(
    config: RideEvaluationConfig,
    previewGrade: SemaphoreGrade,
    onGradeChange: (SemaphoreGrade) -> Unit
) {
    RodaProSection("Preview do Semáforo") {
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
}

/** Dados fixos de simulação por nota do semáforo. */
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

/** Chip de ação da prévia do cartão (Recusar / Atenção / Aceitar). */
@Composable
private fun ActionChipOverlay(
    label: String,
    grade: SemaphoreGrade,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gColor = semaphoreAccentColor(grade)
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = gColor,
            selectedLabelColor = OverlayScreenBg,
            containerColor = OverlayScreenBg,
            labelColor = if (selected) gColor else TextSecondary
        ),
        modifier = modifier.height(40.dp)
    )
}