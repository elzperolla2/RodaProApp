package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.network.PlatformLogoCache
import com.example.data.local.NeighborhoodRuleEntity
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotPlatformFilter
import com.example.domain.rides.RobotProfiles
import com.example.domain.rides.SemaphoreGrade
import com.example.service.SystemPermissionsSnapshot
import com.example.ui.components.PlatformMonogramTile
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.components.neighborhoodRiskColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.Normalizer

/**
 * Grupo 4 · Robô de aceitação: estado geral, chave geral, plataformas,
 * perfis de robô (editor oficial, múltiplos perfis), regra global por
 * plataforma, bairros e log numa rolagem só, sem abas e sem botão Salvar
 * (autosave imediato/debounce). Basta um perfil aprovar (OR).
 * Cabeçalho e voltar são da casca ([SettingsScreen]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsRobotGroupPage(
    uiState: SectionsUiState,
    permissionsSnapshot: SystemPermissionsSnapshot,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onTogglePlatformMode: (String, PlatformBotMode) -> Unit,
    onUpsertNeighborhoodRule: (Long, String, NeighborhoodRisk, String) -> Unit,
    onDeleteNeighborhoodRule: (Long) -> Unit,
    onUnlockRobot: () -> Unit,
    onNavigateToGroup: (SettingsGroup) -> Unit
) {
    val config = uiState.overlayRobotConfig
    var showAccessibilityDialog by rememberSaveable { mutableStateOf(false) }
    var bubbleWarning by rememberSaveable { mutableStateOf(false) }

    // Lista real de perfis salvos, sem reconstrução fixa: o que está
    // gravado é o que aparece (inclusive nenhum perfil).
    val robots = config.robots
    var expandedRobotId by rememberSaveable {
        mutableStateOf(RobotEditorFocus.consume())
    }
    var pendingDeleteRobot by remember { mutableStateOf<RobotConfig?>(null) }

    // A aba Robô pode pedir para abrir um perfil recém-criado/editado.
    LaunchedEffect(Unit) {
        RobotEditorFocus.consume()?.let { expandedRobotId = it }
    }

    fun updateRobot(robotId: String, transform: (RobotConfig) -> RobotConfig) {
        onUpdateOverlayConfig { current ->
            current.copy(robots = RobotProfiles.update(current.robots, robotId, transform))
        }
    }

    fun addRobot() {
        val profile = RobotProfiles.newProfile(robots) ?: return
        expandedRobotId = profile.id
        onUpdateOverlayConfig { current ->
            current.copy(robots = RobotProfiles.add(current.robots, profile))
        }
    }

    fun duplicateRobot(source: RobotConfig) {
        val copy = RobotProfiles.duplicatedProfile(robots, source.id) ?: return
        expandedRobotId = copy.id
        onUpdateOverlayConfig { current ->
            current.copy(
                robots = RobotProfiles.insertAfter(current.robots, source.id, copy)
            )
        }
    }

    fun deleteRobot(robot: RobotConfig) {
        if (expandedRobotId == robot.id) expandedRobotId = null
        onUpdateOverlayConfig { current ->
            current.copy(robots = RobotProfiles.remove(current.robots, robot.id))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsScreenBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = SettingsBottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (uiState.robotRuntime.isHardLocked) {
            RobotHardLockBanner(
                runtime = uiState.robotRuntime,
                onUnlockClick = onUnlockRobot
            )
        }

        // 4.1 Estado geral: as 4 travas explicadas.
        SettingsSectionCard(
            title = "ESTADO DO ROBÔ",
            modifier = Modifier.testTag("settings_capture_status_card")
        ) {
            val accountOk = uiState.driver?.robotEnabled ?: false
            val captureOk = config.adminScreenCaptureAuthorized
            val anyRobotOn = robots.any { it.enabled }
            RobotLockRow(
                label = "Aceite liberado pela sua conta",
                ok = accountOk,
                okText = "OK",
                missingText = "Não liberado — fale com o suporte"
            )
            RobotLockRow(
                label = "Leitura das ofertas autorizada",
                ok = captureOk,
                okText = if (BuildConfig.DEV_BUILD) "OK (DEV)" else "OK",
                missingText = "Não autorizada pelo painel"
            )
            RobotLockRow(
                label = "Aceitar sozinho ligado",
                ok = config.autoAcceptEnabled,
                okText = "OK",
                missingText = "Desligado",
                actionLabel = "Ligar agora",
                onAction = {
                    onUpdateOverlayConfig { it.copy(autoAcceptEnabled = true) }
                    if (!permissionsSnapshot.accessibilityEnabled) {
                        showAccessibilityDialog = true
                    }
                }
            )
            RobotLockRow(
                label = "Pelo menos um perfil ligado",
                ok = anyRobotOn,
                okText = robots.firstOrNull { it.enabled }
                    ?.let { robot -> "${robot.name} ligado" } ?: "OK",
                missingText = if (robots.isEmpty()) {
                    "Nenhum perfil criado"
                } else {
                    "Nenhum perfil ligado"
                },
                actionLabel = robots.firstOrNull()
                    ?.let { first -> "Ligar ${first.name}" }
                    ?: "Criar perfil",
                onAction = {
                    val first = robots.firstOrNull()
                    if (first != null) {
                        updateRobot(first.id) { it.copy(enabled = true) }
                    } else {
                        addRobot()
                    }
                }
            )
            Text(
                "O robô aceita quando todas as linhas acima estiverem OK e a " +
                    "corrida passar nos limites de pelo menos um perfil. Hoje: " +
                    "${uiState.robotRuntime.totalOffersSeenToday} ofertas vistas, " +
                    "${uiState.robotRuntime.totalAutoAcceptedToday} aceitas sozinho, " +
                    "${uiState.robotRuntime.totalBlockedByGatesToday} barradas.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        // 4.2/4.3 Chave geral e bolha.
        SettingsSectionCard(
            title = "LIGAR E DESLIGAR",
            modifier = Modifier.testTag("settings_robot_card")
        ) {
            CostToggleRow(
                title = "Aceitar corridas sozinho",
                subtitle = "Chave geral. Desligada, nenhum robô aceita, " +
                    "mesmo ligado abaixo.",
                checked = config.autoAcceptEnabled,
                onCheckedChange = { enabled ->
                    onUpdateOverlayConfig { it.copy(autoAcceptEnabled = enabled) }
                    if (enabled && !permissionsSnapshot.accessibilityEnabled) {
                        showAccessibilityDialog = true
                    }
                },
                modifier = Modifier.testTag("settings_robot_switch")
            )
            CostToggleRow(
                title = "Bolha flutuante do robô",
                subtitle = "Botão flutuante para pausar e retomar o robô sem " +
                    "abrir o app. Verde = ativo, vermelho = travado.",
                checked = config.floatingBotBubbleEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && !permissionsSnapshot.overlayGranted) {
                        bubbleWarning = true
                    } else {
                        bubbleWarning = false
                        onToggleFloatingBubble(enabled)
                    }
                },
                modifier = Modifier.testTag("settings_floating_bot_switch")
            )
            if (bubbleWarning) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Para usar a bolha, ative 'Sobrepor outros apps'.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertAmber,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onNavigateToGroup(SettingsGroup.PERMISSIONS) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Ativar", color = RodaYellow, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 4.4 Plataformas: Monitorar + Automático/Só mostrar.
        SettingsSectionCard(
            title = "PLATAFORMAS",
            modifier = Modifier.testTag("settings_robot_platforms_card")
        ) {
            if (PlatformCatalog.allSpecs.isEmpty()) {
                Text(
                    "Nenhuma plataforma sincronizada ainda. Verifique a " +
                        "conexão em Minha conta e aplicativo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            PlatformCatalog.allSpecs.forEachIndexed { index, spec ->
                val monitored = config.isPlatformMonitored(spec.id)
                val mode = PlatformCatalog.effectiveMode(spec, config.platformModeOverrides)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val logo = remember(spec.packageName) {
                            PlatformLogoCache.bitmapFor(spec.packageName)
                        }
                        if (logo != null) {
                            Image(
                                bitmap = logo.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            // Sem logo do painel: monograma compartilhado
                            // único (mesmo de Corridas/Robô).
                            PlatformMonogramTile(
                                platform = spec.platform,
                                size = 28.dp,
                                dimmed = !monitored
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                spec.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Monitorar",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Switch(
                            checked = monitored,
                            onCheckedChange = { enabled ->
                                onUpdateOverlayConfig {
                                    it.withPlatformMonitored(spec.id, enabled)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MidnightBg,
                                checkedTrackColor = ProfitGreen
                            ),
                            modifier = Modifier.testTag("platform_monitored_${spec.id}")
                        )
                    }
                    SettingsSegmented(
                        options = listOf("Automático", "Só mostrar"),
                        selectedIndex = if (mode == PlatformBotMode.AUTO) 0 else 1,
                        onSelect = { selected ->
                            onTogglePlatformMode(
                                spec.id,
                                if (selected == 0) {
                                    PlatformBotMode.AUTO
                                } else {
                                    PlatformBotMode.MANUAL
                                }
                            )
                        },
                        enabled = monitored,
                        testTagPrefix = "platform_mode_btn_${spec.id}"
                    )
                }
                if (index < PlatformCatalog.allSpecs.lastIndex) {
                    HorizontalDivider(color = BorderNavy.copy(alpha = 0.7f))
                }
            }
            Text(
                "Automático: o robô pode aceitar. Só mostrar: só aparece o " +
                    "cartão. Desligar Monitorar para de ler as ofertas dessa plataforma.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        // 4.5 Perfis de robô: editor oficial da lista real.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "PERFIS DO ROBÔ (${robots.size}/${RobotProfiles.MAX_PROFILES})",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = TextSecondary
            )
            Text(
                "Basta um perfil aprovar (OR) para aceitar. Todos " +
                    "desligados = nada é aceito sozinho. Perfil com " +
                    "plataforma vinculada só vale nela e ignora a regra " +
                    "global daquela plataforma; perfil sem vínculo vale " +
                    "para todas e continua sujeito à regra global.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        if (robots.isEmpty()) {
            SettingsSectionCard(
                modifier = Modifier.testTag("settings_robot_profiles_empty")
            ) {
                Text(
                    "Nenhum perfil de robô ainda.",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                Text(
                    "Crie um perfil para o robô avaliar ofertas. Ele nasce " +
                        "desligado, valendo para todas as plataformas e sem " +
                        "limite de distância da viagem.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Button(
                    onClick = { addRobot() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("robot_profile_new_empty"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RodaYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = MidnightBg,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Novo Robô", fontWeight = FontWeight.Bold)
                }
            }
        }
        robots.forEach { robot ->
            RobotRuleEditor(
                robot = robot,
                expanded = expandedRobotId == robot.id,
                onExpandedChange = { expand ->
                    expandedRobotId = if (expand) robot.id else null
                },
                onRobotChange = { transform -> updateRobot(robot.id, transform) },
                onDuplicate = { duplicateRobot(robot) },
                onDelete = { pendingDeleteRobot = robot },
                canDuplicate = RobotProfiles.canAdd(robots),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (robots.isNotEmpty()) {
            Button(
                onClick = { addRobot() },
                enabled = RobotProfiles.canAdd(robots),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("robot_profile_new"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                )
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    tint = MidnightBg,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Novo Robô", fontWeight = FontWeight.Bold)
            }
            if (!RobotProfiles.canAdd(robots)) {
                Text(
                    "Limite de ${RobotProfiles.MAX_PROFILES} perfis atingido. " +
                        "Exclua um perfil para criar outro.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }

        // 4.7 Regra por plataforma (recolhida).
        PlatformRuleSection(
            config = config,
            onUpdateOverlayConfig = onUpdateOverlayConfig
        )

        // 4.8 Bairros e zonas.
        NeighborhoodsSection(
            rules = uiState.neighborhoodRules,
            onUpsertNeighborhoodRule = onUpsertNeighborhoodRule,
            onDeleteNeighborhoodRule = onDeleteNeighborhoodRule
        )

        // 4.9 Log do robô (recolhido, com filtro).
        RobotLogSection(events = uiState.robotRuntime.captureEvents)
    }

    pendingDeleteRobot?.let { robot ->
        RobotProfileDeleteDialog(
            robot = robot,
            onDismiss = { pendingDeleteRobot = null },
            onConfirm = {
                deleteRobot(robot)
                pendingDeleteRobot = null
            }
        )
    }

    if (showAccessibilityDialog) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDialog = false },
            containerColor = NightNavy,
            title = { Text("Falta a acessibilidade", color = TextPrimary) },
            text = {
                Text(
                    "Sem a permissão de acessibilidade o robô não consegue " +
                        "ler nem aceitar ofertas. Quer ativar agora?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityDialog = false
                        onNavigateToGroup(SettingsGroup.PERMISSIONS)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RodaYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Text("Ativar agora", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDialog = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun RobotLockRow(
    label: String,
    ok: Boolean,
    okText: String,
    missingText: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    // Status abaixo do rótulo (antes à direita, espremendo o rótulo
    // quando o status era longo, ex. nome do perfil). Todas as linhas
    // seguem o mesmo desenho: ponto + rótulo + status.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (ok) ProfitGreen else AlertAmber)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (ok) okText else missingText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = if (ok) ProfitGreen else AlertAmber,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!ok && actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onAction,
                modifier = Modifier
                    .widthIn(max = 148.dp)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    actionLabel,
                    color = RodaYellow,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/* ==================== REGRA POR PLATAFORMA ==================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlatformRuleSection(
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selectedPlatformId by rememberSaveable {
        mutableStateOf(PlatformCatalog.allSpecs.firstOrNull()?.id.orEmpty())
    }
    val filter = config.platformRobotFilters[selectedPlatformId]
        ?: RobotPlatformFilter()
    val selectedName = PlatformCatalog.allSpecs
        .firstOrNull { it.id == selectedPlatformId }?.name
        ?: selectedPlatformId

    fun updateFilter(transform: (RobotPlatformFilter) -> RobotPlatformFilter) {
        if (selectedPlatformId.isBlank()) return
        onUpdateOverlayConfig { current ->
            val currentFilter = current.platformRobotFilters[selectedPlatformId]
                ?: RobotPlatformFilter()
            current.copy(
                platformRobotFilters = current.platformRobotFilters +
                    (selectedPlatformId to transform(currentFilter))
            )
        }
    }

    SettingsExpandableSection(
        title = "Regra global por plataforma (opcional)",
        subtitle = "Vale só para perfis sem vínculo com a plataforma",
        expanded = expanded,
        onToggle = { expanded = it },
        modifier = Modifier.testTag("settings_robot_platform_rules_card"),
        testTag = "robot_platform_rules_header"
    ) {
        if (PlatformCatalog.allSpecs.isEmpty()) {
            Text(
                "Nenhuma plataforma sincronizada ainda.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            return@SettingsExpandableSection
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlatformCatalog.allSpecs.forEach { spec ->
                FilterChip(
                    selected = selectedPlatformId == spec.id,
                    onClick = { selectedPlatformId = spec.id },
                    label = { Text(spec.name, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("robot_platform_${spec.id}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RodaYellow,
                        selectedLabelColor = MidnightBg,
                        containerColor = CardNavy,
                        labelColor = TextSecondary
                    )
                )
            }
        }
        CostToggleRow(
            title = "Regra global para $selectedName",
            subtitle = "Substitui R$/km, lucro, embarque e nota mínima só " +
                "dos perfis sem vínculo. Perfil vinculado a $selectedName " +
                "ignora esta regra e usa as regras dele.",
            checked = filter.enabled,
            onCheckedChange = { enabled -> updateFilter { it.copy(enabled = enabled) } },
            modifier = Modifier.testTag("robot_platform_filter_enabled")
        )
        if (filter.enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutosaveNumberField(
                    label = "Embarque máx. (km)",
                    savedValue = filter.maxPickupKm,
                    onSave = { value -> updateFilter { it.copy(maxPickupKm = value) } },
                    validate = rangeValidator(0.1, 30.0, "km"),
                    digits = 1,
                    modifier = Modifier.weight(1f),
                    testTag = "robot_platform_max_km"
                )
                AutosaveNumberField(
                    label = "Embarque máx. (min)",
                    savedValue = filter.maxPickupMinutes.toDouble(),
                    onSave = { value ->
                        updateFilter {
                            it.copy(maxPickupMinutes = value.toInt().coerceIn(1, 60))
                        }
                    },
                    validate = { value ->
                        when {
                            value == null -> "Preencha um valor."
                            value < 1 -> "Mínimo de 1 min."
                            value > 60 -> "Máximo de 60 min."
                            else -> null
                        }
                    },
                    digits = 0,
                    modifier = Modifier.weight(1f),
                    testTag = "robot_platform_max_min"
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutosaveNumberField(
                    label = "R$/km mínimo",
                    savedValue = filter.minPerKmBrl,
                    onSave = { value -> updateFilter { it.copy(minPerKmBrl = value) } },
                    validate = rangeValidator(0.50, 20.0, "R$/km"),
                    modifier = Modifier.weight(1f),
                    testTag = "robot_platform_min_per_km"
                )
                AutosaveNumberField(
                    label = "Lucro mínimo/corrida (R$)",
                    savedValue = filter.minProfitBrl,
                    onSave = { value -> updateFilter { it.copy(minProfitBrl = value) } },
                    validate = rangeValidator(0.0, 500.0, "R$"),
                    showZero = true,
                    emptyAsZero = true,
                    modifier = Modifier.weight(1f),
                    testTag = "robot_platform_min_profit"
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Nota mínima desta plataforma",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        SemaphoreGrade.MEDIA to "Média+",
                        SemaphoreGrade.BOA to "Boa+",
                        SemaphoreGrade.OTIMA to "Excelente+",
                        SemaphoreGrade.EXTRAORDINARIA to "Extraordinária+"
                    ).forEach { (grade, label) ->
                        FilterChip(
                            selected = filter.minGrade == grade,
                            onClick = { updateFilter { it.copy(minGrade = grade) } },
                            label = { Text(label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag(
                                "robot_platform_grade_${grade.name.lowercase()}"
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaYellow,
                                selectedLabelColor = MidnightBg,
                                containerColor = CardNavy,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    }
}

/* ==================== BAIRROS E ZONAS ==================== */

private fun normalizeNeighborhoodName(name: String): String =
    Normalizer.normalize(name.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

@Composable
private fun NeighborhoodsSection(
    rules: List<NeighborhoodRuleEntity>,
    onUpsertNeighborhoodRule: (Long, String, NeighborhoodRisk, String) -> Unit,
    onDeleteNeighborhoodRule: (Long) -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var formVisible by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var risk by rememberSaveable { mutableStateOf(NeighborhoodRisk.RUIM) }
    var note by rememberSaveable { mutableStateOf("") }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<NeighborhoodRuleEntity?>(null) }
    var lastDeleted by remember { mutableStateOf<NeighborhoodRuleEntity?>(null) }

    fun openForm(rule: NeighborhoodRuleEntity?) {
        editingId = rule?.id
        name = rule?.name.orEmpty()
        val ruleRisk = rule?.let {
            runCatching { NeighborhoodRisk.valueOf(it.riskLevel) }.getOrNull()
        }
        risk = when (ruleRisk) {
            null, NeighborhoodRisk.DESCONHECIDO -> NeighborhoodRisk.MEDIO
            else -> ruleRisk
        }
        note = rule?.notes.orEmpty()
        formError = null
        formVisible = true
    }

    val filtered = remember(rules, search) {
        val query = normalizeNeighborhoodName(search)
        if (query.isBlank()) {
            rules
        } else {
            rules.filter { normalizeNeighborhoodName(it.name).contains(query) }
        }
    }

    SettingsSectionCard(
        title = "BAIRROS E ZONAS",
        modifier = Modifier.testTag("settings_neighborhoods_card")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.LocationCity,
                contentDescription = null,
                tint = ProfitGreen
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${rules.size} bairro(s) mapeado(s)",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                Text(
                    "Classifique os bairros de destino. O robô usa isso para " +
                        "bloquear; a nota usa para rebaixar destino Ruim.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            TextButton(
                onClick = { openForm(null) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_neighborhood_new_button")
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(18.dp)
                )
                Text("Novo", color = RodaYellow, fontWeight = FontWeight.Bold)
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Buscar bairro…") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = semaforoFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_neighborhood_search")
        )

        if (lastDeleted != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Bairro '${lastDeleted?.name}' excluído.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        lastDeleted?.let { deleted ->
                            val deletedRisk = runCatching {
                                NeighborhoodRisk.valueOf(deleted.riskLevel)
                            }.getOrDefault(NeighborhoodRisk.MEDIO)
                            onUpsertNeighborhoodRule(
                                0L,
                                deleted.name,
                                deletedRisk,
                                deleted.notes
                            )
                        }
                        lastDeleted = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Desfazer", color = RodaYellow, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (formVisible) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (editingId != null) "Classificar bairro" else "Cadastrar novo bairro",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(60)
                        formError = null
                    },
                    label = { Text("Nome do bairro (ex: Nova Brasília)", maxLines = 1) },
                    singleLine = true,
                    isError = formError != null,
                    supportingText = formError?.let { error ->
                        { Text(error, color = AlertRed) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = semaforoFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_neighborhood_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        NeighborhoodRisk.BOM,
                        NeighborhoodRisk.MEDIO,
                        NeighborhoodRisk.RUIM
                    ).forEach { option ->
                        val optionColor = neighborhoodRiskColor(option)
                        FilterChip(
                            selected = risk == option,
                            onClick = { risk = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = optionColor,
                                selectedLabelColor = MidnightBg,
                                containerColor = MidnightBg,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = { Text("Motivo / observação (opcional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = semaforoFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            formVisible = false
                            editingId = null
                            formError = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                    ) {
                        Text("Cancelar", color = TextMuted)
                    }
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            val duplicate = rules.any { rule ->
                                rule.id != editingId &&
                                    normalizeNeighborhoodName(rule.name) ==
                                    normalizeNeighborhoodName(cleanName)
                            }
                            formError = when {
                                cleanName.isBlank() -> "Dê um nome ao bairro."
                                duplicate -> "Esse bairro já está na lista."
                                else -> null
                            }
                            if (formError == null) {
                                onUpsertNeighborhoodRule(
                                    editingId ?: 0L,
                                    cleanName,
                                    risk,
                                    note.trim()
                                )
                                formVisible = false
                                editingId = null
                                name = ""
                                note = ""
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("settings_add_neighborhood_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RodaYellow,
                            contentColor = MidnightBg
                        )
                    ) {
                        Text(
                            if (editingId != null) "Salvar bairro" else "Adicionar bairro",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (rules.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Filled.LocationCity,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    "Nenhum bairro mapeado ainda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    "Eles entram sozinhos quando o app lê uma oferta, ou " +
                        "cadastre pelo botão Novo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        } else if (filtered.isEmpty()) {
            Text(
                "Nenhum bairro com \"$search\".",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
        filtered.forEach { rule ->
            val ruleRisk = runCatching { NeighborhoodRisk.valueOf(rule.riskLevel) }
                .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
            val isUnknown = ruleRisk == NeighborhoodRisk.DESCONHECIDO
            val riskColor = neighborhoodRiskColor(ruleRisk)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MidnightBg,
                border = BorderStroke(1.dp, riskColor.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { openForm(rule) }
            ) {
                Row(
                    modifier = Modifier.padding(
                        start = 12.dp,
                        top = 6.dp,
                        bottom = 6.dp,
                        end = 2.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            rule.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isUnknown -> "Não mapeado • toque para classificar"
                                rule.notes.isNotBlank() -> "${ruleRisk.label} • ${rule.notes}"
                                else -> ruleRisk.label
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnknown) AlertAmber else riskColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SettingsBadge(
                        text = if (isUnknown) "Não mapeado" else ruleRisk.label,
                        color = if (isUnknown) TextMuted else riskColor
                    )
                    IconButton(
                        onClick = { openForm(rule) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_edit_neighborhood_${rule.id}")
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Classificar bairro ${rule.name}",
                            tint = RodaYellow
                        )
                    }
                    IconButton(
                        onClick = { pendingDelete = rule },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_delete_neighborhood_${rule.id}")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Excluir bairro ${rule.name}",
                            tint = AlertRed
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = NightNavy,
            title = { Text("Excluir bairro?", color = TextPrimary) },
            text = {
                Text(
                    "'${rule.name}' sai da lista e o robô para de bloquear " +
                        "por ele. Dá para cadastrar de novo depois.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNeighborhoodRule(rule.id)
                        lastDeleted = rule
                        if (editingId == rule.id) {
                            formVisible = false
                            editingId = null
                        }
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertRed,
                        contentColor = TextPrimary
                    )
                ) {
                    Text("Excluir", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

/* ==================== LOG DO ROBÔ ==================== */

private enum class RobotLogFilter(val label: String) {
    TODOS("Todos"),
    ACEITAS("Aceitas"),
    RECUSADAS("Recusadas"),
    ERROS("Erros")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RobotLogSection(
    events: List<com.example.domain.rides.RobotCaptureEvent>
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(RobotLogFilter.TODOS) }
    val filtered = remember(events, filter) {
        when (filter) {
            RobotLogFilter.TODOS -> events
            RobotLogFilter.ACEITAS -> events.filter {
                it.action == "AUTO_ACEITA" || it.action == "ACEITE_CONFIRMADO"
            }
            RobotLogFilter.RECUSADAS -> events.filter {
                it.action.startsWith("BLOQUEADA") ||
                    it.action == "OFERTA_FILTRADA" ||
                    it.action.startsWith("RECUS")
            }
            RobotLogFilter.ERROS -> events.filter {
                it.action.startsWith("FALHA") ||
                    it.action == "CARD_FALHOU" ||
                    it.action == "PERDIDA" ||
                    it.action == "ACEITE_NAO_CONFIRMADO"
            }
        }
    }

    SettingsExpandableSection(
        title = "Log do robô",
        subtitle = "Últimas decisões, da mais nova para a mais antiga",
        expanded = expanded,
        onToggle = { expanded = it },
        testTag = "settings_robot_log_header"
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RobotLogFilter.entries.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filter = option },
                    label = { Text(option.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag(
                        "settings_robot_log_filter_${option.name.lowercase()}"
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RodaYellow,
                        selectedLabelColor = MidnightBg,
                        containerColor = CardNavy,
                        labelColor = TextSecondary
                    )
                )
            }
        }
        if (filtered.isEmpty() && events.isNotEmpty()) {
            Text(
                "Nenhum evento neste filtro.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        } else {
            RobotLogCard(events = filtered)
        }
    }
}
