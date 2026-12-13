package com.example.ui.sections

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.wrapContentSize
import com.example.domain.rides.NeighborhoodRisk
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RidePlatform
import com.example.domain.rides.MatchedNeighborhood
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
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaDimens
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

// Tokens do design system.
private val CardScreenBg = MidnightBg
private val CardCardBg = CardNavy
private val CardCardBorder = BorderNavy
private val CardAccent = RodaYellow
private val CardGreen = Color(0xFF00C853)

/** Abas da tela do Cartão da corrida. */
private enum class CardTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    APARÊNCIA("Aparência", Icons.Filled.Layers),
    POSIÇÃO("Posição", Icons.Filled.LocationOn),
    COMPORTAMENTO("Comportamento", Icons.Filled.Tune)
}

/** Estado da prévia (Recusar/Atenção/Aceitar). */
private enum class PreviewGrade(val label: String, val grade: SemaphoreGrade) {
    RECUSAR("Recusar", SemaphoreGrade.RUIM),
    ATENCAO("Atenção", SemaphoreGrade.MEDIA),
    ACEITAR("Aceitar", SemaphoreGrade.OTIMA)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardSettingsScreen(
    config: RideEvaluationConfig,
    overlayPermissionGranted: Boolean,
    onUpdateConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Estado das abas
    var selectedTab by rememberSaveable { mutableStateOf(CardTab.APARÊNCIA) }

    // Estado da prévia fixa
    var previewGrade by remember { mutableStateOf(PreviewGrade.ACEITAR) }

    // Estado para área de arrasto (Posição)
    var dragAreaSize by remember { mutableStateOf(IntSize.Zero) }

    // Estado para ajuste fino recolhível
    var showFineAdjustment by rememberSaveable { mutableStateOf(false) }

    // Estado para dialog de confirmação "Restaurar padrão"
    var showRestoreConfirm by remember { mutableStateOf(false) }

    // Estado para debounce de sliders (salvar ao soltar)
    var pendingOpacity by remember { mutableStateOf<Int?>(null) }
    var pendingSize by remember { mutableStateOf<Int?>(null) }
    var pendingDuration by remember { mutableStateOf<Int?>(null) }
    var pendingQuietStart by remember { mutableStateOf<Int?>(null) }
    var pendingQuietEnd by remember { mutableStateOf<Int?>(null) }

    BackHandler { onBack() }

    Scaffold(
        containerColor = CardScreenBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = "Cartão da corrida",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("card_settings_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CardScreenBg)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(CardScreenBg)
        ) {
            // ========== PRÉVIA FIXA NO TOPO (STICKY) ==========
            StickyPreviewSection(
                config = config,
                previewGrade = previewGrade,
                onGradeChange = { previewGrade = it },
                overlayPermissionGranted = overlayPermissionGranted,
                onTestOverlay = {
                    if (overlayPermissionGranted) {
                        RodaNorteOverlayService.showPreviewSample(context, config, previewGrade.grade)
                    } else {
                        SystemPermissionsHelper.openOverlaySettings(context)
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // ========== ABAS ==========
            TabRowSection(
                tabs = CardTab.values(),
                selectedTab = selectedTab,
                onTabChange = { selectedTab = it }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // ========== CONTEÚDO DA ABA SELECIONADA ==========
            when (selectedTab) {
                CardTab.APARÊNCIA -> AparenciaTabContent(
                    config = config,
                    onUpdate = onUpdateConfig,
                    previewGrade = previewGrade.grade,
                    onPreviewGradeChange = { sg: SemaphoreGrade -> previewGrade = PreviewGrade.values().first { it.grade == sg } },
                    showRestoreConfirm = { showRestoreConfirm = true },
                    pendingOpacity = pendingOpacity,
                    onPendingOpacityChange = { pendingOpacity = it },
                    pendingSize = pendingSize,
                    onPendingSizeChange = { pendingSize = it }
                )

                CardTab.POSIÇÃO -> PosicaoTabContent(
                    config = config,
                    onUpdatePosition = { x, y ->
                        onUpdateConfig { it.copy(overlayPositionXPercent = x, overlayPositionYPercent = y) }
                    },
                    dragAreaSize = dragAreaSize,
                    onDragAreaSizeChange = { dragAreaSize = it },
                    showFineAdjustment = showFineAdjustment,
                    onShowFineAdjustmentChange = { showFineAdjustment = it }
                )

                CardTab.COMPORTAMENTO -> ComportamentoTabContent(
                    config = config,
                    onUpdate = onUpdateConfig,
                    previewGrade = previewGrade.grade,
                    onPreviewGradeChange = { sg: SemaphoreGrade -> previewGrade = PreviewGrade.values().first { it.grade == sg } },
                    pendingDuration = pendingDuration,
                    onPendingDurationChange = { pendingDuration = it },
                    pendingQuietStart = pendingQuietStart,
                    onPendingQuietStartChange = { pendingQuietStart = it },
                    pendingQuietEnd = pendingQuietEnd,
                    onPendingQuietEndChange = { pendingQuietEnd = it }
                )
            }
        }
    }

    // Dialog de confirmação "Restaurar padrão"
    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            containerColor = NightNavy,
            title = { Text("Restaurar padrão", color = TextPrimary) },
            text = {
                Text(
                    text = "Isso vai voltar o modelo, opacidade, tamanho, métricas e exibição do lucro para os valores de fábrica. Sua posição e comportamentos (duração, vibração, silêncio) não mudam.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateConfig { it.copy(
                            overlayStyle = SemaphoreOverlayStyle.PAINEL_VELOCIMETRO,
                            overlayOpacityPercent = 85,
                            overlayScalePercent = 75,
                            overlayShowPerKm = true,
                            overlayShowPerHour = true,
                            overlayShowProfit = true,
                            overlayShowPerMinute = false,
                            profitDisplayMode = ProfitDisplayMode.NET_VALUE
                        ) }
                        showRestoreConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CardAccent, contentColor = MidnightBg)
                ) {
                    Text("Confirmar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }
}

/* ==================== PRÉVIA FIXA (STICKY) ==================== */

@Composable
private fun StickyPreviewSection(
    config: RideEvaluationConfig,
    previewGrade: PreviewGrade,
    onGradeChange: (PreviewGrade) -> Unit,
    overlayPermissionGranted: Boolean,
    onTestOverlay: () -> Unit
) {
    val gradeColors = mapOf(
        PreviewGrade.RECUSAR to AlertRed,
        PreviewGrade.ATENCAO to AlertAmber,
        PreviewGrade.ACEITAR to ProfitGreen
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardCardBg,
        border = BorderStroke(1.dp, CardCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_preview_sticky")
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Seletor Recusar / Atenção / Aceitar
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ver prévia como:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                PreviewGrade.entries.forEach { pg ->
                    val selected = previewGrade == pg
                    val color = gradeColors[pg]!!
                    FilterChip(
                        selected = selected,
                        onClick = { onGradeChange(pg) },
                        label = {
                            Text(
                                text = pg.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (selected) MidnightBg else color,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = color,
                            selectedLabelColor = MidnightBg,
                            containerColor = CardScreenBg,
                            labelColor = color
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .testTag("card_preview_grade_${pg.name.lowercase()}")
                    )
                }
                }
            }

            // Card de prévia real
            val previewEval = buildPreviewEvaluation(previewGrade.grade, config.autoAcceptEnabled)
            val previewFare = when (previewGrade.grade) {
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

            // Botão "Testar na tela"
            Button(
                onClick = onTestOverlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("card_test_overlay_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (overlayPermissionGranted) CardGreen else TextMuted.copy(alpha = 0.5f),
                    contentColor = if (overlayPermissionGranted) Color.White else TextPrimary
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (overlayPermissionGranted) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = null,
                        tint = if (overlayPermissionGranted) Color.White else TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (overlayPermissionGranted) "Testar na tela" else "Permitir sobreposição para testar",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (overlayPermissionGranted) Color.White else TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/* ==================== LINHA DE ABAS ==================== */

@Composable
private fun TabRowSection(
    tabs: Array<CardTab>,
    selectedTab: CardTab,
    onTabChange: (CardTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardCardBg,
        border = BorderStroke(1.dp, CardCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("card_tab_row")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tabs.forEach { tab ->
                val selected = selectedTab == tab
                val tint by animateColorAsState(
                    targetValue = if (selected) CardAccent else TextMuted,
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onTabChange(tab) }
                        .testTag("card_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/* ==================== ABA: APARÊNCIA ==================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AparenciaTabContent(
    config: RideEvaluationConfig,
    onUpdate: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    previewGrade: SemaphoreGrade,
    onPreviewGradeChange: (SemaphoreGrade) -> Unit,
    showRestoreConfirm: () -> Unit,
    pendingOpacity: Int?,
    onPendingOpacityChange: (Int?) -> Unit,
    pendingSize: Int?,
    onPendingSizeChange: (Int?) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(CardScreenBg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Modelo do cartão
        item { CardSectionTitle("MODELO DO CARTÃO") }
        item {
            CardModelSelector(
                config = config,
                onUpdate = onUpdate,
                previewGrade = previewGrade,
                onPreviewGradeChange = onPreviewGradeChange
            )
        }

        // Opacidade e Tamanho (sliders)
        item { CardSectionTitle("APARÊNCIA") }
        item {
            CardSlider(
                label = "Opacidade",
                value = config.overlayOpacityPercent,
                min = 65,
                max = 100,
                step = 5,
                unit = "%",
                showValue = true,
                onValueChange = { v ->
                    onUpdate { it.copy(overlayOpacityPercent = v) }
                    onPendingOpacityChange(v)
                },
                testTag = "card_opacity_slider"
            )
        }
        item {
            CardSlider(
                label = "Tamanho",
                value = config.overlayScalePercent,
                min = 40,
                max = 110,
                step = 5,
                unit = "%",
                showValue = true,
                onValueChange = { v ->
                    onUpdate { it.copy(overlayScalePercent = v) }
                    onPendingSizeChange(v)
                },
                testTag = "card_size_slider"
            )
        }

        // O que mostrar no cartão
        item { CardSectionTitle("O QUE MOSTRAR NO CARTÃO") }
        item {
            CardToggleRow(
                title = "Ganho por km (R$/km)",
                checked = config.overlayShowPerKm,
                onCheckedChange = { enabled -> onUpdate { cfg -> cfg.copy(overlayShowPerKm = enabled) } },
                testTag = "card_toggle_per_km"
            )
        }
        item {
            CardToggleRow(
                title = "Ganho por hora (R$/h)",
                checked = config.overlayShowPerHour,
                onCheckedChange = { enabled -> onUpdate { cfg -> cfg.copy(overlayShowPerHour = enabled) } },
                testTag = "card_toggle_per_hour"
            )
        }
        item {
            CardToggleRow(
                title = "Lucro líquido",
                checked = config.overlayShowProfit,
                onCheckedChange = { enabled -> onUpdate { cfg -> cfg.copy(overlayShowProfit = enabled) } },
                testTag = "card_toggle_profit"
            )
        }
        item {
            CardToggleRow(
                title = "Ganho por minuto (R$/min)",
                checked = config.overlayShowPerMinute,
                onCheckedChange = { enabled -> onUpdate { cfg -> cfg.copy(overlayShowPerMinute = enabled) } },
                testTag = "card_toggle_per_minute"
            )
        }

        // Exibição do lucro
        item { CardSectionTitle("EXIBIÇÃO DO LUCRO") }
        item {
            CardChipGroup(
                options = ProfitDisplayMode.entries.map { it.label },
                selectedIndex = ProfitDisplayMode.entries.indexOf(config.profitDisplayMode),
                onSelect = { idx ->
                    onUpdate { it.copy(profitDisplayMode = ProfitDisplayMode.entries[idx]) }
                },
                testTagPrefix = "card_profit_display"
            )
        }

        // Restaurar padrão
        item { CardSectionTitle("RESTAURAR") }
        item {
            OutlinedButton(
                onClick = showRestoreConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("card_restore_defaults"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CardCardBorder)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, tint = CardAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restaurar padrão", color = CardAccent, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CardSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        ),
        color = TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, bottom = 4.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardModelSelector(
    config: RideEvaluationConfig,
    onUpdate: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    previewGrade: SemaphoreGrade,
    onPreviewGradeChange: (SemaphoreGrade) -> Unit
) {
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
                        color = if (selected) CardCardBorder else CardScreenBg,
                        border = BorderStroke(1.5.dp, if (selected) CardAccent else CardCardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdate { it.copy(overlayStyle = style) } }
                            .testTag("card_model_${style.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = style.shortLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    ),
                                    color = if (selected) CardAccent else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = style.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) CardAccent.copy(alpha = 0.8f) else TextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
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

@Composable
private fun CardSlider(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    unit: String,
    showValue: Boolean,
    onValueChange: (Int) -> Unit,
    testTag: String
) {
    val displayValue = "$value$unit"
    Column(modifier = Modifier.fillMaxWidth()) {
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
            if (showValue) {
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = CardAccent
                )
            }
        }
        Slider(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
                value = (value - min).toFloat(),
                onValueChange = { f ->
                    val stepped = (min + Math.round(f / step) * step).coerceIn(min, max)
                    onValueChange(stepped)
                },
                valueRange = 0f..(max - min).toFloat(),
                steps = ((max - min) / step),
                colors = SliderDefaults.colors(
                    thumbColor = CardAccent,
                    activeTrackColor = CardAccent,
                    inactiveTrackColor = CardCardBorder.copy(alpha = 0.5f)
                )
        )
    }
}

@Composable
private fun CardToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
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
                checkedTrackColor = CardGreen
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardChipGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    testTagPrefix: String
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            FilterChip(
                selected = selected,
                onClick = { onSelect(idx) },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CardAccent,
                    selectedLabelColor = CardScreenBg,
                    containerColor = CardScreenBg,
                    labelColor = TextSecondary
                ),
                modifier = Modifier.testTag("${testTagPrefix}_$idx")
            )
        }
    }
}

/* ==================== ABA: POSIÇÃO ==================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PosicaoTabContent(
    config: RideEvaluationConfig,
    onUpdatePosition: (Int, Int) -> Unit,
    dragAreaSize: IntSize,
    onDragAreaSizeChange: (IntSize) -> Unit,
    showFineAdjustment: Boolean,
    onShowFineAdjustmentChange: (Boolean) -> Unit
) {
    val posX = config.overlayPositionXPercent
    val posY = config.overlayPositionYPercent

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(CardScreenBg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Presets rápidos
        item { CardSectionTitle("PRESETS RÁPIDOS") }
        item {
            CardPresetChips(
                currentX = posX,
                currentY = posY,
                onSelect = onUpdatePosition
            )
        }

        // Área visual arrastável
        item { CardSectionTitle("ARRASTAR NA TELA") }
        item {
            CardDragArea(
                config = config,
                currentX = posX,
                currentY = posY,
                onPositionChange = onUpdatePosition,
                onSizeChange = onDragAreaSizeChange
            )
        }

        // Ajuste fino (recolhível)
        item {
            CardCollapsibleSection(
                title = "Ajuste fino (X / Y %)",
                expanded = showFineAdjustment,
                onToggle = onShowFineAdjustmentChange
            ) {
                CardStepper(
                    label = "Horizontal (X)",
                    value = posX,
                    unit = "%",
                    min = 0,
                    max = 100,
                    step = 5,
                    onValueChange = { v -> onUpdatePosition(v, posY) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                CardStepper(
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardPresetChips(
    currentX: Int,
    currentY: Int,
    onSelect: (Int, Int) -> Unit
) {
    val presets = listOf(
        Triple("Topo", 50, 12),
        Triple("Centro", 50, 44),
        Triple("Acima Aceitar", 50, 68),
        Triple("Sup. Dir.", 96, 12),
        Triple("Inf. Dir.", 96, 78)
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { (label, px, py) ->
            val active = abs(currentX - px) <= 3 && abs(currentY - py) <= 3
            FilterChip(
                selected = active,
                onClick = { onSelect(px, py) },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CardAccent,
                    selectedLabelColor = CardScreenBg,
                    containerColor = CardScreenBg,
                    labelColor = TextSecondary
                ),
                modifier = Modifier.testTag("card_preset_${label.lowercase().replace(" ", "_")}")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardDragArea(
    config: RideEvaluationConfig,
    currentX: Int,
    currentY: Int,
    onPositionChange: (Int, Int) -> Unit,
    onSizeChange: (IntSize) -> Unit
) {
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

    var dragSize by remember { mutableStateOf(IntSize.Zero) }
    // Arrasto por DELTA a partir da posição atual (sem o pulo de centralizar
    // no dedo, que tornava o controle impossível).
    val currentXState by rememberUpdatedState(currentX)
    val currentYState by rememberUpdatedState(currentY)
    var dragStartX by remember { mutableStateOf(0) }
    var dragStartY by remember { mutableStateOf(0) }
    var dragAccX by remember { mutableStateOf(0f) }
    var dragAccY by remember { mutableStateOf(0f) }
    val scaleFactor = config.overlayScalePercent.coerceIn(40, 110) / 100f

    fun updateFromOffset(offsetX: Float, offsetY: Float, widthPx: Int, heightPx: Int) {
        if (widthPx <= 0 || heightPx <= 0) return
        val boxW = widthPx * overlayFractionW * scaleFactor
        val boxH = heightPx * overlayFractionH * scaleFactor
        val availW = (widthPx - boxW).coerceAtLeast(1f)
        val availH = (heightPx - boxH).coerceAtLeast(1f)
        val xPct = (((offsetX - boxW / 2f) / availW) * 100f).roundToInt().coerceIn(0, 100)
        val yPct = (((offsetY - boxH / 2f) / availH) * 100f).roundToInt().coerceIn(0, 100)
        onPositionChange(xPct, yPct)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, CardCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_drag_area_container")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.714f) // 100/140
                .clip(RoundedCornerShape(12.dp))
                .background(MidnightBg)
                .onSizeChanged { size ->
                    dragSize = size
                    onSizeChange(size)
                }
                .pointerInput(config.overlayStyle) {
                    detectTapGestures { tap -> updateFromOffset(tap.x, tap.y, dragSize.width, dragSize.height) }
                }
                .pointerInput(config.overlayStyle) {
                    detectDragGestures(
                        onDragStart = {
                            dragStartX = currentXState
                            dragStartY = currentYState
                            dragAccX = 0f
                            dragAccY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (dragSize.width <= 0 || dragSize.height <= 0) return@detectDragGestures
                            dragAccX += dragAmount.x
                            dragAccY += dragAmount.y
                            val availW = (dragSize.width * (1f - overlayFractionW * scaleFactor)).coerceAtLeast(1f)
                            val availH = (dragSize.height * (1f - overlayFractionH * scaleFactor)).coerceAtLeast(1f)
                            val nx = (dragStartX + dragAccX / availW * 100f).roundToInt().coerceIn(0, 100)
                            val ny = (dragStartY + dragAccY / availH * 100f).roundToInt().coerceIn(0, 100)
                            onPositionChange(nx, ny)
                        }
                    )
                }
                .testTag("card_drag_area")
        ) {
            val padW = constraints.maxWidth.toFloat()
            val padH = constraints.maxHeight.toFloat()
            val markerWPx = padW * overlayFractionW * scaleFactor
            val markerHPx = padH * overlayFractionH * scaleFactor
            val availWPx = (padW - markerWPx).coerceAtLeast(0f)
            val availHPx = (padH - markerHPx).coerceAtLeast(0f)
            val xPx = ((currentX / 100f) * availWPx).roundToInt()
            val yPx = ((currentY / 100f) * availHPx).roundToInt()

            Column(
                modifier = Modifier.fillMaxSize().padding(6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(CardCardBorder.copy(alpha = 0.5f))
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = CardCardBorder.copy(alpha = 0.3f),
                    border = BorderStroke(1.dp, CardCardBorder.copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Área do botão Aceitar",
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
                color = CardAccent.copy(alpha = 0.16f),
                border = BorderStroke(1.2.dp, CardAccent)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(1.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = config.overlayStyle.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = CardAccent,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "X:$currentX% Y:$currentY%",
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

@Composable
private fun CardCollapsibleSection(
    title: String,
    expanded: Boolean,
    onToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle(!expanded) }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = TextSecondary
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.Remove else Icons.Filled.Add,
                contentDescription = null,
                tint = CardAccent,
                modifier = Modifier.size(20.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun CardStepper(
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
                    tint = if (value > min) CardAccent else TextMuted
                )
            }
            Text(
                text = "$value$unit",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = CardAccent,
                modifier = Modifier.width(52.dp),
                textAlign = TextAlign.Center
            )
            IconButton(
                onClick = { if (value < max) onValueChange(value + step) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Aumentar",
                    tint = if (value < max) CardAccent else TextMuted
                )
            }
        }
    }
}

/* ==================== ABA: COMPORTAMENTO ==================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComportamentoTabContent(
    config: RideEvaluationConfig,
    onUpdate: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    previewGrade: SemaphoreGrade,
    onPreviewGradeChange: (SemaphoreGrade) -> Unit,
    pendingDuration: Int?,
    onPendingDurationChange: (Int?) -> Unit,
    pendingQuietStart: Int?,
    onPendingQuietStartChange: (Int?) -> Unit,
    pendingQuietEnd: Int?,
    onPendingQuietEndChange: (Int?) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(CardScreenBg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Duração do cartão
        item { CardSectionTitle("DURAÇÃO DO CARTÃO") }
        item {
            CardSlider(
                label = "Tempo na tela",
                value = config.overlayDurationSeconds,
                min = 5,
                max = 60,
                step = 5,
                unit = "s",
                showValue = true,
                onValueChange = { v ->
                    onUpdate { it.copy(overlayDurationSeconds = v) }
                    onPendingDurationChange(v)
                },
                testTag = "card_duration_slider"
            )
        }

        // Modo de registro
        item { CardSectionTitle("MODO DE REGISTRO") }
        item {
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
                    modifier = Modifier.weight(1f).testTag("card_mode_auto")
                )
                RegistrationModeChip(
                    title = "Por toque",
                    subtitle = "Toque no cartão para registrar",
                    icon = Icons.Filled.DragIndicator,
                    selected = config.registrationMode == OverlayRegistrationMode.TAP_TO_REGISTER,
                    onClick = { onUpdate { it.copy(registrationMode = OverlayRegistrationMode.TAP_TO_REGISTER) } },
                    modifier = Modifier.weight(1f).testTag("card_mode_tap")
                )
            }
        }

        // Feedback
        item { CardSectionTitle("FEEDBACK") }
        item {
            CardToggleRow(
                title = "Vibrar ao aparecer",
                checked = config.overlayVibrate,
                onCheckedChange = { enabled -> onUpdate { cfg -> cfg.copy(overlayVibrate = enabled) } },
                testTag = "card_toggle_vibrate"
            )
        }

        // Horário silencioso
        item {
            CardToggleRow(
                title = "Horário silencioso",
                checked = config.notificationQuietEnabled,
                onCheckedChange = { enabled -> onUpdate { cfg -> cfg.copy(notificationQuietEnabled = enabled) } },
                testTag = "card_toggle_quiet_hours"
            )
        }
        item {
            AnimatedVisibility(visible = config.notificationQuietEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardSlider(
                        label = "Início do silêncio",
                        value = config.notificationQuietStartHour,
                        min = 0,
                        max = 23,
                        step = 1,
                        unit = "h",
                        showValue = true,
                        onValueChange = { v ->
                            onUpdate { it.copy(notificationQuietStartHour = v) }
                            onPendingQuietStartChange(v)
                        },
                        testTag = "card_quiet_start_slider"
                    )
                    CardSlider(
                        label = "Fim do silêncio",
                        value = config.notificationQuietEndHour,
                        min = 0,
                        max = 23,
                        step = 1,
                        unit = "h",
                        showValue = true,
                        onValueChange = { v ->
                            onUpdate { it.copy(notificationQuietEndHour = v) }
                            onPendingQuietEndChange(v)
                        },
                        testTag = "card_quiet_end_slider"
                    )
                }
            }
        }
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
        shape = RoundedCornerShape(10.dp),
        color = if (selected) CardCardBorder else CardScreenBg,
        border = BorderStroke(1.2.dp, if (selected) CardAccent else CardCardBorder),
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
            Icon(icon, contentDescription = null, tint = CardAccent, modifier = Modifier.size(16.dp))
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

/* ==================== DADOS FIXOS DE SIMULAÇÃO ==================== */

private fun buildPreviewEvaluation(grade: SemaphoreGrade, autoAcceptEnabled: Boolean): RideEvaluationResult = when (grade) {
    SemaphoreGrade.CATASTROFE -> RideEvaluationResult(
        earningsPerKm = 0.95,
        earningsPerHour = 15.0,
        earningsPerMinute = 0.25,
        totalDistanceKm = 9.4,
        estimatedCostBrl = 7.50,
        costPerKmBrl = 0.80,
        estimatedNetProfitBrl = -2.0,
        profitMarginPercent = -21.0,
        semaphoreGrade = SemaphoreGrade.CATASTROFE,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Bairro Norte", NeighborhoodRisk.RUIM),
        autoAcceptApproved = false,
        autoAcceptReason = "Prejuízo estimado",
        rentabilityScore = 15,
        returnPotentialLabel = "Muito baixo",
        smartAlertMessage = "Prejuízo certo",
        grossPerKmBrl = 0.95,
        netPerKmBrl = -0.21,
        netPerHourBrl = -3.3,
        pickupMinutes = 5,
        tripMinutes = 15,
        totalMinutes = 20,
        timeEstimated = false,
        fuelCostBrl = 4.0,
        variableCostBrl = 2.5,
        fixedCostBrl = 1.0,
        platformFeeBrl = 0.0
    )
    SemaphoreGrade.EXTRAORDINARIA -> RideEvaluationResult(
        earningsPerKm = 3.85,
        earningsPerHour = 85.0,
        earningsPerMinute = 1.42,
        totalDistanceKm = 7.2,
        estimatedCostBrl = 4.90,
        costPerKmBrl = 0.68,
        estimatedNetProfitBrl = 23.0,
        profitMarginPercent = 82.0,
        semaphoreGrade = SemaphoreGrade.EXTRAORDINARIA,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Zona Sul", NeighborhoodRisk.BOM),
        autoAcceptApproved = autoAcceptEnabled,
        autoAcceptReason = if (autoAcceptEnabled) "Extraordinária - aceita automática" else "Extraordinária",
        rentabilityScore = 98,
        returnPotentialLabel = "Muito alto",
        smartAlertMessage = "Corrida excepcional",
        grossPerKmBrl = 3.85,
        netPerKmBrl = 3.17,
        netPerHourBrl = 70.0,
        pickupMinutes = 3,
        tripMinutes = 12,
        totalMinutes = 15,
        timeEstimated = false,
        fuelCostBrl = 3.0,
        variableCostBrl = 1.4,
        fixedCostBrl = 0.5,
        platformFeeBrl = 0.0
    )
    SemaphoreGrade.OTIMA -> RideEvaluationResult(
        earningsPerKm = 3.10,
        earningsPerHour = 65.0,
        earningsPerMinute = 1.08,
        totalDistanceKm = 6.7,
        estimatedCostBrl = 4.55,
        costPerKmBrl = 0.68,
        estimatedNetProfitBrl = 16.25,
        profitMarginPercent = 78.0,
        semaphoreGrade = SemaphoreGrade.OTIMA,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Jardim América", NeighborhoodRisk.BOM),
        autoAcceptApproved = autoAcceptEnabled,
        autoAcceptReason = if (autoAcceptEnabled) "Ótima - aceita automática" else "Ótima",
        rentabilityScore = 88,
        returnPotentialLabel = "Alto",
        smartAlertMessage = null,
        grossPerKmBrl = 3.10,
        netPerKmBrl = 2.42,
        netPerHourBrl = 51.0,
        pickupMinutes = 4,
        tripMinutes = 14,
        totalMinutes = 18,
        timeEstimated = false,
        fuelCostBrl = 2.8,
        variableCostBrl = 1.25,
        fixedCostBrl = 0.5,
        platformFeeBrl = 0.0
    )
    SemaphoreGrade.BOA -> RideEvaluationResult(
        earningsPerKm = 2.45,
        earningsPerHour = 48.0,
        earningsPerMinute = 0.80,
        totalDistanceKm = 5.4,
        estimatedCostBrl = 3.67,
        costPerKmBrl = 0.68,
        estimatedNetProfitBrl = 9.53,
        profitMarginPercent = 72.0,
        semaphoreGrade = SemaphoreGrade.BOA,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Nova Esperança", NeighborhoodRisk.BOM),
        autoAcceptApproved = autoAcceptEnabled,
        autoAcceptReason = if (autoAcceptEnabled) "Boa - aceita automática" else "Boa",
        rentabilityScore = 74,
        returnPotentialLabel = "Médio-Alto",
        smartAlertMessage = null,
        grossPerKmBrl = 2.45,
        netPerKmBrl = 1.77,
        netPerHourBrl = 35.0,
        pickupMinutes = 5,
        tripMinutes = 13,
        totalMinutes = 18,
        timeEstimated = false,
        fuelCostBrl = 2.3,
        variableCostBrl = 0.9,
        fixedCostBrl = 0.47,
        platformFeeBrl = 0.0
    )
    SemaphoreGrade.MEDIA -> RideEvaluationResult(
        earningsPerKm = 1.95,
        earningsPerHour = 35.0,
        earningsPerMinute = 0.58,
        totalDistanceKm = 6.6,
        estimatedCostBrl = 4.49,
        costPerKmBrl = 0.68,
        estimatedNetProfitBrl = 8.41,
        profitMarginPercent = 65.0,
        semaphoreGrade = SemaphoreGrade.MEDIA,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Bairro Industrial", NeighborhoodRisk.MEDIO),
        autoAcceptApproved = false,
        autoAcceptReason = "Média - requer avaliação",
        rentabilityScore = 55,
        returnPotentialLabel = "Médio",
        smartAlertMessage = "Avalie antes de aceitar",
        grossPerKmBrl = 1.95,
        netPerKmBrl = 1.27,
        netPerHourBrl = 23.0,
        pickupMinutes = 7,
        tripMinutes = 14,
        totalMinutes = 21,
        timeEstimated = false,
        fuelCostBrl = 2.8,
        variableCostBrl = 1.2,
        fixedCostBrl = 0.49,
        platformFeeBrl = 0.0
    )
    SemaphoreGrade.RUIM -> RideEvaluationResult(
        earningsPerKm = 1.15,
        earningsPerHour = 22.0,
        earningsPerMinute = 0.37,
        totalDistanceKm = 8.2,
        estimatedCostBrl = 5.58,
        costPerKmBrl = 0.68,
        estimatedNetProfitBrl = 3.82,
        profitMarginPercent = 41.0,
        semaphoreGrade = SemaphoreGrade.RUIM,
        originNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.BOM),
        destinationNeighborhood = MatchedNeighborhood("Distante", NeighborhoodRisk.RUIM),
        autoAcceptApproved = false,
        autoAcceptReason = "Ruim - não recomendada",
        rentabilityScore = 30,
        returnPotentialLabel = "Baixo",
        smartAlertMessage = "Evite se possível",
        grossPerKmBrl = 1.15,
        netPerKmBrl = 0.47,
        netPerHourBrl = 9.0,
        pickupMinutes = 8,
        tripMinutes = 16,
        totalMinutes = 24,
        timeEstimated = false,
        fuelCostBrl = 3.5,
        variableCostBrl = 1.5,
        fixedCostBrl = 0.58,
        platformFeeBrl = 0.0
    )
}