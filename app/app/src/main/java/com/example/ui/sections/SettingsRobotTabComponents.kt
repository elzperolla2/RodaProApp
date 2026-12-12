package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.rides.RobotCaptureEvent
import com.example.domain.rides.RobotConfig
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/** Topo enxuto do robô: leitor em segundo plano, contadores e interruptores. */
@Composable
internal fun RobotTopBar(
    captureAuthorized: Boolean,
    offersSeen: Int,
    autoAccepted: Int,
    blockedByGates: Int,
    autoAcceptEnabled: Boolean,
    floatingBubbleEnabled: Boolean,
    onToggleAutoAccept: (Boolean) -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit
) {
    val accent = if (captureAuthorized) ProfitGreen else AlertRed
    RodaNorteCard(
        modifier = Modifier.testTag("settings_robot_card"),
        borderColor = if (captureAuthorized) ProfitGreen.copy(alpha = 0.55f) else AlertRed.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        "Leitor em segundo plano",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        if (captureAuthorized) "Captura autorizada pelo ADM" else "Captura suspensa pelo ADM",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
            StatusPill(
                text = if (captureAuthorized) "ATIVO" else "BLOQ.",
                dotColor = accent,
                containerColor = if (captureAuthorized) ProfitGreenContainer else Color(0x33FF4757),
                textColor = accent
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Vistas $offersSeen", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                "Auto $autoAccepted",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ProfitGreen
            )
            Text(
                "Barradas $blockedByGates",
                style = MaterialTheme.typography.labelSmall,
                color = if (blockedByGates > 0) AlertAmber else TextMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BorderNavy)
        )
        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.SmartToy,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Robô de Aceite Automático", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
            Switch(
                checked = autoAcceptEnabled,
                onCheckedChange = onToggleAutoAccept,
                colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = ProfitGreen),
                modifier = Modifier.testTag("settings_robot_switch")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Bolha Flutuante", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text(
                    "Verde ativo • vermelho travado",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Switch(
                checked = floatingBubbleEnabled,
                onCheckedChange = onToggleFloatingBubble,
                colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaYellow),
                modifier = Modifier.testTag("settings_floating_bot_switch")
            )
        }
    }
}

/** Arredonda para o passo do slider (evita gravar 2.200000047683716). */
private fun Float.roundCents(): Double = (this * 100.0).roundToInt() / 100.0
private fun Float.roundWhole(): Double = roundToInt().toDouble()
private fun Float.roundHalf(): Double = (this * 2.0).roundToInt() / 2.0

/** Um cartão por robô: o cabeçalho abre o ajuste das metas daquele robô. */
@Composable
internal fun RobotProfileCard(
    robot: RobotConfig,
    expanded: Boolean,
    onExpand: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onUpdate: ((RobotConfig) -> RobotConfig) -> Unit,
    testTag: String
) {
    RodaNorteCard(
        modifier = Modifier.testTag(testTag),
        borderColor = if (expanded) RodaYellow.copy(alpha = 0.6f) else BorderNavy
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onExpand),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SmartToy,
                contentDescription = null,
                tint = if (expanded) RodaYellow else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    robot.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        !robot.enabled -> "Desativado: o aceite ignora este robô"
                        expanded -> "Ajuste das metas aberto"
                        else -> "Toque para ajustar"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (robot.enabled) TextMuted else AlertAmber
                )
            }
            Switch(
                checked = robot.enabled,
                onCheckedChange = onEnabledChange,
                colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = ProfitGreen),
                modifier = Modifier.testTag("${testTag}_enabled")
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = TextSecondary
            )
        }

        if (!expanded) return@RodaNorteCard

        Spacer(modifier = Modifier.height(10.dp))
        // SLIDERS ESSENCIAIS - Definem o aceite automático
        GoalSlider(
            title = "R$/km mínimo",
            valueText = "R$ %.2f".format(robot.minPerKmBrl).replace('.', ','),
            value = robot.minPerKmBrl.toFloat(),
            range = 0.5f..10f,
            step = 0.1f,
            testTag = "robot_min_per_km",
            onValueChange = { v -> onUpdate { it.copy(minPerKmBrl = v.roundCents()) } }
        )
        Spacer(modifier = Modifier.height(8.dp))
        GoalSlider(
            title = "Embarque máx. (km)",
            valueText = "%.1f km".format(robot.maxPickupKm).replace('.', ','),
            value = robot.maxPickupKm.toFloat(),
            range = 0.5f..10f,
            step = 0.5f,
            testTag = "robot_max_pickup_km",
            onValueChange = { v -> onUpdate { it.copy(maxPickupKm = v.roundHalf()) } }
        )
        Spacer(modifier = Modifier.height(8.dp))
        GoalSlider(
            title = "Valor mín. da corrida",
            valueText = "R$ %.0f".format(robot.minFareBrl).replace('.', ','),
            value = robot.minFareBrl.toFloat(),
            range = 0f..100f,
            step = 5f,
            testTag = "robot_min_fare",
            onValueChange = { v -> onUpdate { it.copy(minFareBrl = v.roundWhole()) } }
        )
        Spacer(modifier = Modifier.height(8.dp))
        GoalSlider(
            title = "Lucro/h mín.",
            valueText = "R$ %.0f".format(robot.minPerHourBrl).replace('.', ','),
            value = robot.minPerHourBrl.toFloat(),
            range = 5f..200f,
            step = 5f,
            testTag = "robot_min_per_hour",
            onValueChange = { v -> onUpdate { it.copy(minPerHourBrl = v.roundCents()) } }
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

/** Slider de uma meta: título, valor atual em destaque e ajuste. */
@Composable
private fun GoalSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Text(
            valueText,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = RodaYellow
        )
    }
    Slider(
        value = value.coerceIn(range),
        onValueChange = onValueChange,
        valueRange = range,
        steps = (((range.endInclusive - range.start) / step).roundToInt() - 1).coerceAtLeast(0),
        modifier = Modifier.testTag(testTag),
        colors = SliderDefaults.colors(
            thumbColor = RodaYellow,
            activeTrackColor = RodaYellow,
            inactiveTrackColor = CardNavy,
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent
        )
    )
}

/** Bloco único de segurança/completude. */
@Composable
internal fun RobotSafetyCard(
    blockBadNeighborhood: Boolean,
    blockUnknownNeighborhood: Boolean,
    requireCompleteData: Boolean,
    onBlockBadNeighborhood: (Boolean) -> Unit,
    onBlockUnknownNeighborhood: (Boolean) -> Unit,
    onRequireCompleteData: (Boolean) -> Unit
) {
    RodaNorteCard(modifier = Modifier.testTag("settings_robot_safety_card")) {
        Text(
            "SEGURANÇA DO ACEITE",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        CostToggleRow(
            title = "Bloquear bairros RUIM",
            checked = blockBadNeighborhood,
            onCheckedChange = onBlockBadNeighborhood,
            modifier = Modifier.testTag("settings_block_bad_neighborhood")
        )
        CostToggleRow(
            title = "Bloquear bairro não mapeado",
            checked = blockUnknownNeighborhood,
            onCheckedChange = onBlockUnknownNeighborhood,
            modifier = Modifier.testTag("robot_block_unknown")
        )
        CostToggleRow(
            title = "Exigir distância e tempo completos",
            checked = requireCompleteData,
            onCheckedChange = onRequireCompleteData,
            modifier = Modifier.testTag("robot_require_complete_data")
        )
    }
}

/** Barra de gravação: só fica clicável quando há alterações pendentes. */
@Composable
internal fun RobotSaveBar(pending: Boolean, onSave: () -> Unit) {
    Button(
        onClick = onSave,
        enabled = pending,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("settings_save_robot_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = RodaYellow,
            contentColor = MidnightBg,
            disabledContainerColor = CardNavy,
            disabledContentColor = TextMuted
        )
    ) {
        Text(
            if (pending) "Salvar Configurações" else "Tudo salvo",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            softWrap = false
        )
    }
}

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
                "Nenhuma captura registrada ainda. A leitura funciona sempre que o ADM autorizar.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            return@RodaNorteCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            groupRobotEvents(events).forEach { group ->
                val event = group.event
                val accent = robotActionColor(event.action)
                var expanded by remember(event.id) { mutableStateOf(false) }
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
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
                                "${RodaFormatters.brl(event.fareBrl)} • ${RodaFormatters.km(event.totalKm)} • " +
                                    RodaFormatters.durationMinutes(event.durationMinutes, event.etaEstimated),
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
 * Editor de UMA regra de robô (Robô 1 curtas / Robô 2 longas). Antes só existia
 * o editor legado de "primeiro robô" — o Robô 2 nunca podia ser ligado nem
 * configurado. Cada campo avisa o pai na hora; o Salvar grava a lista inteira.
 */
@Composable
internal fun RobotRuleEditor(
    title: String,
    initial: RobotConfig,
    onRobotChange: (RobotConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var enabled by remember(initial.id) { mutableStateOf(initial.enabled) }
    var minPerKm by remember(initial.id) { mutableStateOf("%.2f".format(initial.minPerKmBrl).replace('.', ',')) }
    var minPerHour by remember(initial.id) { mutableStateOf("%.0f".format(initial.minPerHourBrl)) }
    var minProfit by remember(initial.id) { mutableStateOf("%.2f".format(initial.minProfitBrl).replace('.', ',')) }
    var minFare by remember(initial.id) { mutableStateOf("%.2f".format(initial.minFareBrl).replace('.', ',')) }
    var maxPickupKm by remember(initial.id) { mutableStateOf("%.1f".format(initial.maxPickupKm).replace('.', ',')) }
    var maxPickupMin by remember(initial.id) { mutableStateOf(initial.maxPickupMinutes.toString()) }
    var rating by remember(initial.id) { mutableStateOf("%.2f".format(initial.minPassengerRating).replace('.', ',')) }
    var blockBad by remember(initial.id) { mutableStateOf(initial.blockBadNeighborhood) }
    var blockUnknown by remember(initial.id) { mutableStateOf(initial.blockUnknownNeighborhood) }
    var requireComplete by remember(initial.id) { mutableStateOf(initial.requireCompleteOfferData) }

    fun emit() {
        onRobotChange(
            initial.copy(
                enabled = enabled,
                minPerKmBrl = minPerKm.replace(',', '.').toDoubleOrNull() ?: initial.minPerKmBrl,
                minPerHourBrl = minPerHour.replace(',', '.').toDoubleOrNull() ?: initial.minPerHourBrl,
                minProfitBrl = minProfit.replace(',', '.').toDoubleOrNull() ?: initial.minProfitBrl,
                minFareBrl = minFare.replace(',', '.').toDoubleOrNull() ?: initial.minFareBrl,
                maxPickupKm = maxPickupKm.replace(',', '.').toDoubleOrNull() ?: initial.maxPickupKm,
                maxPickupMinutes = maxPickupMin.toIntOrNull() ?: initial.maxPickupMinutes,
                minPassengerRating = rating.replace(',', '.').toDoubleOrNull() ?: initial.minPassengerRating,
                blockBadNeighborhood = blockBad,
                blockUnknownNeighborhood = blockUnknown,
                requireCompleteOfferData = requireComplete
            )
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = enabled,
                onCheckedChange = { enabled = it; emit() },
                colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = ProfitGreen),
                modifier = Modifier.testTag("robot_rule_${initial.id}_enabled")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = minPerKm, onValueChange = { minPerKm = it; emit() },
                label = { Text("R$/km mínimo") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("robot_rule_${initial.id}_per_km"),
                colors = semaforoFieldColors()
            )
            OutlinedTextField(
                value = minPerHour, onValueChange = { minPerHour = it; emit() },
                label = { Text("Lucro/h mínimo") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("robot_rule_${initial.id}_per_hour"),
                colors = semaforoFieldColors()
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = minProfit, onValueChange = { minProfit = it; emit() },
                label = { Text("Lucro mínimo/corrida") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("robot_rule_${initial.id}_min_profit"),
                colors = semaforoFieldColors()
            )
            OutlinedTextField(
                value = minFare, onValueChange = { minFare = it; emit() },
                label = { Text("Tarifa mínima (R$)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("robot_rule_${initial.id}_min_fare"),
                colors = semaforoFieldColors()
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = maxPickupKm, onValueChange = { maxPickupKm = it; emit() },
                label = { Text("Embarque máx. (km)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("robot_rule_${initial.id}_max_pickup_km"),
                colors = semaforoFieldColors()
            )
            OutlinedTextField(
                value = maxPickupMin, onValueChange = { maxPickupMin = it.filter { ch -> ch.isDigit() }.take(2); emit() },
                label = { Text("Embarque máx. (min)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag("robot_rule_${initial.id}_max_pickup_min"),
                colors = semaforoFieldColors()
            )
        }
        OutlinedTextField(
            value = rating, onValueChange = { rating = it; emit() },
            label = { Text("Nota mínima do passageiro") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("robot_rule_${initial.id}_rating"),
            colors = semaforoFieldColors()
        )
        CostToggleRow(
            title = "Bloquear bairros RUIM",
            checked = blockBad,
            onCheckedChange = { blockBad = it; emit() }
        )
        CostToggleRow(
            title = "Bloquear bairro não mapeado",
            checked = blockUnknown,
            onCheckedChange = { blockUnknown = it; emit() }
        )
        CostToggleRow(
            title = "Exigir distância e tempo completos",
            checked = requireComplete,
            onCheckedChange = { requireComplete = it; emit() }
        )
    }
}
