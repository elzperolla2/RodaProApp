package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RobotCaptureEvent
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotProfiles
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.NightNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal data class RobotLogGroup(val event: RobotCaptureEvent, val count: Int)

/** Agrupa ocorrências idênticas consecutivas (lista vem da mais recente). */
internal fun groupRobotEvents(events: List<RobotCaptureEvent>): List<RobotLogGroup> {
    val groups = mutableListOf<RobotLogGroup>()
    for (event in events) {
        val last = groups.lastOrNull()
        val same = last != null &&
            last.event.action == event.action &&
            last.event.reason == event.reason &&
            last.event.platformName == event.platformName
        if (same && last != null) {
            groups[groups.lastIndex] = last.copy(count = last.count + 1)
        } else {
            groups += RobotLogGroup(event, 1)
        }
    }
    return groups
}

/** Código técnico do log traduzido para português direto. */
internal fun robotActionLabel(action: String): String = when (action) {
    "AUTO_ACEITA" -> "Aceita automaticamente"
    "MANUAL_DETECTADA" -> "Oferta detectada (manual)"
    "BLOQUEADA_GATE" -> "Barrada pelas metas"
    "BLOQUEADA_HARDLOCK" -> "Barrada com o robô travado"
    "BLOQUEADA_ADMIN" -> "Barrada pelo painel ADM"
    "CANDIDATA_PLATAFORMA" -> "Oferta lida"
    "OFERTA_FILTRADA" -> "Fora do filtro"
    "RECUSANDO_EM_VIAGEM", "RECUSADA_EM_VIAGEM" -> "Ignorada: em viagem"
    "PERDIDA" -> "Oferta perdida"
    "ACEITE_ENVIADO" -> "Aceite enviado"
    "ACEITE_CONFIRMADO" -> "Aceite confirmado"
    "ACEITE_NAO_CONFIRMADO" -> "Aceite não confirmado"
    "FALHA_ACEITE" -> "Falha ao aceitar"
    "IGNORADA_ACEITE_EM_ANDAMENTO" -> "Ignorada: aceite em andamento"
    "CARD_FALHOU" -> "Leitura do cartão falhou"
    "TRAVADO" -> "Robô travado"
    "DESTRAVADO", "DESTRAVANDO" -> "Robô destravado"
    "TRAVADO_RESTAURADO" -> "Trava restaurada"
    else -> action.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
}

internal fun robotActionColor(action: String): Color = when {
    action == "AUTO_ACEITA" || action == "ACEITE_CONFIRMADO" -> ProfitGreen
    action.startsWith("BLOQUEADA") || action.startsWith("FALHA") || action == "PERDIDA" -> AlertRed
    else -> RodaYellow
}

@Composable
internal fun RobotLogCard(events: List<RobotCaptureEvent>) {
    RodaNorteCard(modifier = Modifier.testTag("settings_robot_log_card")) {
        if (events.isEmpty()) {
            Text(
                "O robô ainda não tomou nenhuma decisão.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            return@RodaNorteCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            groupRobotEvents(events).forEach { group ->
                val event = group.event
                val accent = robotActionColor(event.action)
                var expanded by rememberSaveable(event.id) { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${event.platformName} • ${robotActionLabel(event.action)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = RodaFormatters.timeOnly(event.timestampMillis) +
                                    if (group.count > 1) " ×${group.count}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        if (event.fareBrl > 0.0 || event.totalKm > 0.0) {
                            Text(
                                "${RodaFormatters.brl(event.fareBrl)} • " +
                                    "${RodaFormatters.km(event.totalKm)} • " +
                                    RodaFormatters.durationMinutes(
                                        event.durationMinutes,
                                        event.etaEstimated
                                    ),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                        if (event.reason.isNotBlank()) {
                            Text(
                                event.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = if (expanded) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pedido de foco no editor oficial (grupo 4): a aba Robô cria um perfil e
 * navega para Ajustes; o grupo lê e consome o id para abrir aquele perfil
 * já expandido. Estado só de processo, sem tocar navegação nem dados.
 */
internal object RobotEditorFocus {
    var pendingRobotId: String? = null
        private set

    fun request(robotId: String) {
        pendingRobotId = robotId
    }

    fun consume(): String? = pendingRobotId.also { pendingRobotId = null }
}

/** Nome de exibição de um id de plataforma vinculado (catálogo ou id). */
internal fun robotPlatformDisplayName(platformId: String): String {
    val normalized = RobotProfiles.normalizePlatformId(platformId)
    return PlatformCatalog.allSpecs
        .firstOrNull { RobotProfiles.normalizePlatformId(it.id) == normalized }
        ?.name
        ?: normalized
}

/** Resumo curto do perfil para listas (pt-BR, sem nome fixo de robô). */
internal fun robotProfileSummary(robot: RobotConfig): String {
    val platforms = RobotProfiles.normalizePlatformIds(robot.platformIds)
    val platformText = if (platforms.isEmpty()) {
        "todas as plataformas"
    } else {
        platforms.joinToString(", ") { robotPlatformDisplayName(it) }
    }
    val tripText = RobotProfiles.normalizeMaxTripKm(robot.maxTripKm)
        ?.let { "viagem até ${settingsDecimal(it, 1)} km" }
        ?: "viagem sem limite"
    val stateText = if (robot.enabled) "Ligado" else "Desligado"
    return "$stateText • $platformText • $tripText • " +
        "mínimo ${settingsMoney(robot.minPerKmBrl)}/km"
}

/** Confirmação de exclusão de perfil, compartilhada grupo 4 / aba Robô. */
@Composable
internal fun RobotProfileDeleteDialog(
    robot: RobotConfig,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Excluir perfil?", color = TextPrimary) },
        text = {
            Text(
                "\"${robot.name}\" sai da lista e para de avaliar ofertas. " +
                    "Os outros perfis continuam como estão.",
                color = TextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("robot_profile_delete_confirm_${robot.id}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AlertRed,
                    contentColor = TextPrimary
                )
            ) {
                Text("Excluir", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}

/**
 * Linha de perfil na aba Robô: ligar/desligar, editar (abre o editor
 * oficial no grupo 4) e excluir com confirmação de quem chama. A regra em
 * si só se edita no grupo 4 (destino único).
 */
@Composable
internal fun RobotProfileRow(
    robot: RobotConfig,
    onEnabledChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(
            1.dp,
            if (robot.enabled) ProfitGreen.copy(alpha = 0.55f) else BorderNavy
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("robot_profile_row_${robot.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 6.dp, end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Linha 1: ícone + nome (largura de verdade) + ligar/desligar.
            // Antes editar/excluir dividiam a linha e o nome longo era
            // cortado sem reticências.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SmartToy,
                    contentDescription = null,
                    tint = if (robot.enabled) RodaYellow else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    robot.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = robot.enabled,
                    onCheckedChange = onEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MidnightBg,
                        checkedTrackColor = ProfitGreen
                    ),
                    modifier = Modifier.testTag("robot_profile_enabled_${robot.id}")
                )
            }
            // Linha 2: resumo + editar/excluir (alvos de 48dp intactos).
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    robotProfileSummary(robot),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("robot_profile_edit_${robot.id}")
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Editar perfil ${robot.name}",
                        tint = RodaYellow
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("robot_profile_delete_${robot.id}")
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Excluir perfil ${robot.name}",
                        tint = AlertRed
                    )
                }
            }
        }
    }
}

/**
 * Editor expansível de UM perfil de robô no grupo 4 (editor oficial), com
 * autosave: cada campo grava sozinho (debounce nos números/texto, imediato
 * em chaves e chips), sem botão Salvar. A gravação parte do perfil atual
 * recebido e preserva id/ordem — nunca reconstrói do zero.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RobotRuleEditor(
    robot: RobotConfig,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    // Transformação aplicada sobre o perfil mais recente da configuração:
    // gravações simultâneas (debounce + chave) não se sobrescrevem.
    onRobotChange: ((RobotConfig) -> RobotConfig) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    canDuplicate: Boolean,
    modifier: Modifier = Modifier
) {
    var advancedExpanded by rememberSaveable(robot.id) { mutableStateOf(false) }
    var customExpanded by rememberSaveable(robot.id) { mutableStateOf(false) }

    fun update(transform: (RobotConfig) -> RobotConfig) {
        onRobotChange(transform)
    }

    SettingsSectionCard(
        modifier = modifier.testTag("settings_robot_editor_${robot.id}"),
        borderColor = if (expanded) RodaYellow.copy(alpha = 0.6f) else BorderNavy
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onExpandedChange(!expanded) }
                .testTag("robot_rule_${robot.id}_header"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SmartToy,
                contentDescription = null,
                tint = if (robot.enabled) RodaYellow else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                robot.name,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = robot.enabled,
                onCheckedChange = { enabled -> update { it.copy(enabled = enabled) } },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MidnightBg,
                    checkedTrackColor = ProfitGreen
                ),
                modifier = Modifier.testTag("robot_rule_${robot.id}_enabled")
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) {
                    "Recolher ${robot.name}"
                } else {
                    "Expandir ${robot.name}"
                },
                tint = TextSecondary
            )
        }

        Text(
            text = robotProfileSummary(robot),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        if (!expanded) return@SettingsSectionCard

        AutosaveTextField(
            label = "Nome do perfil",
            savedValue = robot.name,
            onSave = { value -> update { it.copy(name = value) } },
            helperText = "É este nome que aparece nos motivos e no log do robô.",
            maxLength = 60,
            validate = { value ->
                if (value.isBlank()) "Dê um nome ao perfil." else null
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "robot_rule_${robot.id}_name"
        )

        // Plataformas vinculadas: nenhuma marcada = todas.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Plataformas deste perfil",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary
            )
            val boundIds = RobotProfiles.normalizePlatformIds(robot.platformIds)
            Text(
                text = if (boundIds.isEmpty()) {
                    "Nenhuma marcada = vale para todas as plataformas e " +
                        "continua sujeito à regra global de cada uma."
                } else {
                    "Vale só para: " +
                        boundIds.joinToString(", ") { robotPlatformDisplayName(it) } +
                        ". Perfil vinculado ignora a regra global da plataforma."
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            if (PlatformCatalog.allSpecs.isEmpty()) {
                Text(
                    "Nenhuma plataforma sincronizada ainda. Sem marcação, " +
                        "este perfil vale para todas quando elas chegarem.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlatformCatalog.allSpecs.forEach { spec ->
                        val specId = RobotProfiles.normalizePlatformId(spec.id)
                        val selected = specId in boundIds
                        FilterChip(
                            selected = selected,
                            onClick = {
                                update { current ->
                                    val currentBound =
                                        RobotProfiles.normalizePlatformIds(current.platformIds)
                                    current.copy(
                                        platformIds = if (selected) {
                                            currentBound - specId
                                        } else {
                                            currentBound + specId
                                        }
                                    )
                                }
                            },
                            label = { Text(spec.name, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("robot_rule_${robot.id}_platform_${spec.id}"),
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

        // Regras principais do perfil.
        AutosaveNumberField(
            label = "Distância máxima da viagem (km)",
            savedValue = RobotProfiles.normalizeMaxTripKm(robot.maxTripKm) ?: 0.0,
            onSave = { value ->
                update { it.copy(maxTripKm = RobotProfiles.normalizeMaxTripKm(value)) }
            },
            validate = { value ->
                when {
                    value == null || value == 0.0 -> null
                    value < 0.1 -> "Mínimo de 0,10 km, ou deixe vazio."
                    value > RobotProfiles.MAX_TRIP_KM ->
                        "Máximo de ${settingsDecimal(RobotProfiles.MAX_TRIP_KM, 0)} km."
                    else -> null
                }
            },
            digits = 1,
            emptyAsZero = true,
            placeholder = "Sem limite",
            helperText = "Só a viagem, sem o embarque. Vazio = sem limite. " +
                "Viagem igual ao limite ainda passa.",
            modifier = Modifier.fillMaxWidth(),
            testTag = "robot_rule_${robot.id}_max_trip_km"
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AutosaveNumberField(
                label = "Valor mínimo (R$)",
                savedValue = robot.minFareBrl,
                onSave = { value -> update { it.copy(minFareBrl = value) } },
                validate = rangeValidator(0.0, 500.0, "R$"),
                showZero = true,
                emptyAsZero = true,
                helperText = "Valor bruto mínimo da oferta.",
                modifier = Modifier.weight(1f),
                testTag = "robot_rule_${robot.id}_min_fare"
            )
            AutosaveNumberField(
                label = "R$/km mínimo",
                savedValue = robot.minPerKmBrl,
                onSave = { value -> update { it.copy(minPerKmBrl = value) } },
                validate = rangeValidator(0.50, 20.0, "R$/km"),
                helperText = "Bruto por km total (embarque + viagem).",
                modifier = Modifier.weight(1f),
                testTag = "robot_rule_${robot.id}_per_km"
            )
        }

        // Ações do perfil.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onDuplicate,
                enabled = canDuplicate,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("robot_rule_${robot.id}_duplicate"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Icon(
                    Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Duplicar", color = TextPrimary, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("robot_rule_${robot.id}_delete"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.6f))
            ) {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = AlertRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Excluir", color = AlertRed, fontWeight = FontWeight.Bold)
            }
        }
        if (!canDuplicate) {
            Text(
                "Limite de ${RobotProfiles.MAX_PROFILES} perfis atingido: " +
                    "exclua um perfil para duplicar ou criar outro.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        // Regras avançadas existentes, recolhidas.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { advancedExpanded = !advancedExpanded }
                .testTag("robot_rule_${robot.id}_advanced_header"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Regras avançadas",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                Text(
                    "Lucro, embarque, notas, bairros e limites mais rígidos.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Icon(
                imageVector = if (advancedExpanded) {
                    Icons.Filled.ExpandLess
                } else {
                    Icons.Filled.ExpandMore
                },
                contentDescription = if (advancedExpanded) {
                    "Recolher regras avançadas"
                } else {
                    "Expandir regras avançadas"
                },
                tint = TextSecondary
            )
        }
        if (advancedExpanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutosaveNumberField(
                    label = "Lucro/h mínimo",
                    savedValue = robot.minPerHourBrl,
                    onSave = { value -> update { it.copy(minPerHourBrl = value) } },
                    validate = rangeValidator(1.0, 500.0, "R$/h"),
                    digits = 0,
                    modifier = Modifier.weight(1f),
                    testTag = "robot_rule_${robot.id}_per_hour"
                )
                AutosaveNumberField(
                    label = "Lucro mínimo/corrida",
                    savedValue = robot.minProfitBrl,
                    onSave = { value -> update { it.copy(minProfitBrl = value) } },
                    validate = rangeValidator(0.0, 500.0, "R$"),
                    showZero = true,
                    emptyAsZero = true,
                    modifier = Modifier.weight(1f),
                    testTag = "robot_rule_${robot.id}_min_profit"
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutosaveNumberField(
                    label = "Embarque máx. (km)",
                    savedValue = robot.maxPickupKm,
                    onSave = { value -> update { it.copy(maxPickupKm = value) } },
                    validate = rangeValidator(0.1, 30.0, "km"),
                    digits = 1,
                    modifier = Modifier.weight(1f),
                    testTag = "robot_rule_${robot.id}_max_pickup_km"
                )
                AutosaveNumberField(
                    label = "Embarque máx. (min)",
                    savedValue = robot.maxPickupMinutes.toDouble(),
                    onSave = { value ->
                        update { it.copy(maxPickupMinutes = value.toInt().coerceIn(1, 60)) }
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
                    testTag = "robot_rule_${robot.id}_max_pickup_min"
                )
            }
            AutosaveNumberField(
                label = "Nota mínima do passageiro",
                savedValue = robot.minPassengerRating,
                onSave = { value -> update { it.copy(minPassengerRating = value) } },
                validate = { value ->
                    when {
                        value == null -> "Preencha um valor."
                        value < 0.0 || value > 5.0 -> "A nota vai de 0 a 5."
                        else -> null
                    }
                },
                helperText = "0 desliga. Passageiro sem nota na oferta não é barrado por isso.",
                showZero = true,
                emptyAsZero = true,
                modifier = Modifier.fillMaxWidth(),
                testTag = "robot_rule_${robot.id}_rating"
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Nota mínima da corrida",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                Text(
                    "Só aceita se a nota do semáforo for pelo menos esta. " +
                        "\"Sem trava\" usa só os limites deste perfil.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val options = listOf<Pair<SemaphoreGrade?, String>>(
                        null to "Sem trava",
                        SemaphoreGrade.MEDIA to "Média+",
                        SemaphoreGrade.BOA to "Boa+",
                        SemaphoreGrade.OTIMA to "Excelente+"
                    )
                    options.forEach { (grade, label) ->
                        FilterChip(
                            selected = robot.minAcceptGrade == grade,
                            onClick = { update { it.copy(minAcceptGrade = grade) } },
                            label = { Text(label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(
                                    "robot_rule_${robot.id}_grade_" +
                                        (grade?.name?.lowercase() ?: "none")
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

            CostToggleRow(
                title = "Bloquear bairros RUIM",
                subtitle = "Não aceita destino em bairro classificado Ruim.",
                checked = robot.blockBadNeighborhood,
                onCheckedChange = { checked ->
                    update { it.copy(blockBadNeighborhood = checked) }
                },
                modifier = Modifier.testTag("robot_rule_${robot.id}_block_bad")
            )
            CostToggleRow(
                title = "Bloquear bairro não mapeado",
                subtitle = "Não aceita destino ainda não classificado em Bairros e zonas.",
                checked = robot.blockUnknownNeighborhood,
                onCheckedChange = { checked ->
                    update { it.copy(blockUnknownNeighborhood = checked) }
                },
                modifier = Modifier.testTag("robot_rule_${robot.id}_block_unknown")
            )
            CostToggleRow(
                title = "Exigir distância e tempo completos",
                subtitle = "Não aceita se a leitura da oferta vier incompleta.",
                checked = robot.requireCompleteOfferData,
                onCheckedChange = { checked ->
                    update { it.copy(requireCompleteOfferData = checked) }
                },
                modifier = Modifier.testTag("robot_rule_${robot.id}_require_complete")
            )

            // Limites mais rígidos: recolhidos, substituem os deste perfil.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { customExpanded = !customExpanded }
                    .testTag("robot_rule_${robot.id}_custom_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Limites mais rígidos (opcional)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary
                    )
                    Text(
                        if (robot.useCustomFilters) {
                            "Ligados: substituem os limites deste perfil."
                        } else {
                            "Desligados: valem os limites acima."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Icon(
                    imageVector = if (customExpanded) {
                        Icons.Filled.ExpandLess
                    } else {
                        Icons.Filled.ExpandMore
                    },
                    contentDescription = if (customExpanded) {
                        "Recolher limites mais rígidos"
                    } else {
                        "Expandir limites mais rígidos"
                    },
                    tint = TextSecondary
                )
            }
            if (customExpanded) {
                Text(
                    "Quando ligados, substituem os limites deste perfil " +
                        "(exceto valor mínimo, viagem máxima e nota do " +
                        "passageiro). A regra global da plataforma só vence " +
                        "estes em perfil sem vínculo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                CostToggleRow(
                    title = "Usar limites mais rígidos",
                    checked = robot.useCustomFilters,
                    onCheckedChange = { checked ->
                        update { it.copy(useCustomFilters = checked) }
                    },
                    modifier = Modifier.testTag("robot_rule_${robot.id}_custom_enabled")
                )
                if (robot.useCustomFilters) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutosaveNumberField(
                            label = "R$/km mínimo",
                            savedValue = robot.customMinPerKmBrl,
                            onSave = { value -> update { it.copy(customMinPerKmBrl = value) } },
                            validate = rangeValidator(0.50, 20.0, "R$/km"),
                            modifier = Modifier.weight(1f),
                            testTag = "robot_rule_${robot.id}_custom_per_km"
                        )
                        AutosaveNumberField(
                            label = "Lucro/h mínimo",
                            savedValue = robot.customMinPerHourBrl,
                            onSave = { value -> update { it.copy(customMinPerHourBrl = value) } },
                            validate = rangeValidator(1.0, 500.0, "R$/h"),
                            digits = 0,
                            modifier = Modifier.weight(1f),
                            testTag = "robot_rule_${robot.id}_custom_per_hour"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutosaveNumberField(
                            label = "Lucro mínimo/corrida",
                            savedValue = robot.customMinProfitBrl,
                            onSave = { value -> update { it.copy(customMinProfitBrl = value) } },
                            validate = rangeValidator(0.0, 500.0, "R$"),
                            showZero = true,
                            emptyAsZero = true,
                            modifier = Modifier.weight(1f),
                            testTag = "robot_rule_${robot.id}_custom_min_profit"
                        )
                        AutosaveNumberField(
                            label = "Embarque máx. (km)",
                            savedValue = robot.customMaxPickupKm,
                            onSave = { value -> update { it.copy(customMaxPickupKm = value) } },
                            validate = rangeValidator(0.1, 30.0, "km"),
                            digits = 1,
                            modifier = Modifier.weight(1f),
                            testTag = "robot_rule_${robot.id}_custom_max_pickup_km"
                        )
                    }
                    AutosaveNumberField(
                        label = "Embarque máx. (min)",
                        savedValue = robot.customMaxPickupMinutes.toDouble(),
                        onSave = { value ->
                            update {
                                it.copy(customMaxPickupMinutes = value.toInt().coerceIn(1, 60))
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
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "robot_rule_${robot.id}_custom_max_pickup_min"
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
