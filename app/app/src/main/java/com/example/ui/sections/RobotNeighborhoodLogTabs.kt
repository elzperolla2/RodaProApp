package com.example.ui.sections

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NeighborhoodRuleEntity
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.RobotCaptureEvent
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotRuntimeState
import com.example.ui.components.PlatformLogoAvatar
import com.example.ui.components.RodaFormatters
import com.example.ui.components.neighborhoodRiskColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun normalizeRobotNeighborhood(name: String): String =
    Normalizer.normalize(name.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

/**
 * Aba 3 ("Bairros"): Organização instantânea por categoria e classificação em 1 toque
 * (Bom | Méd | Ruim) direto em cada item, sem abrir formulário ou tela extra.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RobotNeighborhoodsTabContent(
    rules: List<NeighborhoodRuleEntity>,
    robots: List<RobotConfig>,
    onToggleBlockBad: (Boolean) -> Unit,
    onToggleBlockUnknown: (Boolean) -> Unit,
    onUpsertNeighborhoodRule: (Long, String, NeighborhoodRisk, String) -> Unit,
    onDeleteNeighborhoodRule: (Long) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var search by rememberSaveable { mutableStateOf("") }
    var riskFilterIdx by rememberSaveable { mutableIntStateOf(0) }
    var formVisible by rememberSaveable { mutableStateOf(false) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newRisk by rememberSaveable { mutableStateOf(NeighborhoodRisk.RUIM) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<NeighborhoodRuleEntity?>(null) }
    var lastDeleted by remember { mutableStateOf<NeighborhoodRuleEntity?>(null) }

    val targetRobots = remember(robots) {
        robots.filter { it.enabled }.ifEmpty { robots.take(1) }
    }
    val blockBadActive = targetRobots.any { it.blockBadNeighborhood }
    val blockUnknownActive = targetRobots.any { it.blockUnknownNeighborhood }

    val unknownCount = remember(rules) {
        rules.count {
            runCatching { NeighborhoodRisk.valueOf(it.riskLevel) }.getOrNull() == NeighborhoodRisk.DESCONHECIDO
        }
    }
    val badCount = remember(rules) { rules.count { it.riskLevel == NeighborhoodRisk.RUIM.name } }
    val goodCount = remember(rules) { rules.count { it.riskLevel == NeighborhoodRisk.BOM.name } }
    val medCount = remember(rules) { rules.count { it.riskLevel == NeighborhoodRisk.MEDIO.name } }

    val filtered = remember(rules, search, riskFilterIdx) {
        val query = normalizeRobotNeighborhood(search)
        rules
            .filter { rule ->
                val matchesSearch = query.isBlank() || normalizeRobotNeighborhood(rule.name).contains(query)
                val r = runCatching { NeighborhoodRisk.valueOf(rule.riskLevel) }
                    .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
                val matchesTab = when (riskFilterIdx) {
                    1 -> r == NeighborhoodRisk.DESCONHECIDO
                    2 -> r == NeighborhoodRisk.RUIM
                    3 -> r == NeighborhoodRisk.BOM
                    4 -> r == NeighborhoodRisk.MEDIO
                    else -> true
                }
                matchesSearch && matchesTab
            }
            // Não mapeados primeiro, depois Ruins, Médios e Bons em ordem alfabética
            .sortedWith(
                compareBy<NeighborhoodRuleEntity>(
                    {
                        when (runCatching { NeighborhoodRisk.valueOf(it.riskLevel) }.getOrNull()) {
                            NeighborhoodRisk.DESCONHECIDO -> 0
                            NeighborhoodRisk.RUIM -> 1
                            NeighborhoodRisk.MEDIO -> 2
                            NeighborhoodRisk.BOM -> 3
                            null -> 0
                        }
                    },
                    { it.name.lowercase() }
                )
            )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Barra compacta de busca + Novo + filtros rápidos + bloqueios
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, BorderNavy),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("robot_tab_neighborhoods_card")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Buscar bairro (${rules.size})…", color = TextMuted, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(onClick = { search = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Limpar busca",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = semaforoFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("robot_tab_neighborhood_search")
                    )
                    Button(
                        onClick = {
                            formVisible = !formVisible
                            formError = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RodaYellow,
                            contentColor = MidnightBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("robot_tab_new_neighborhood")
                    ) {
                        Icon(
                            imageVector = if (formVisible) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (formVisible) "Fechar" else "Novo",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Cadastro rápido em 1 linha quando aberto
                AnimatedVisibility(visible = formVisible) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardNavyElevated)
                            .padding(10.dp)
                            .testTag("robot_tab_neighborhood_form"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = {
                                newName = it.take(60)
                                formError = null
                            },
                            label = { Text("Nome do bairro ou rua") },
                            singleLine = true,
                            isError = formError != null,
                            supportingText = formError?.let { err -> { Text(err, color = AlertRed) } },
                            shape = RoundedCornerShape(10.dp),
                            colors = semaforoFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("robot_tab_neighborhood_name")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                NeighborhoodRisk.BOM to "Bom",
                                NeighborhoodRisk.MEDIO to "Médio",
                                NeighborhoodRisk.RUIM to "Ruim"
                            ).forEach { (option, label) ->
                                val chipColor = neighborhoodRiskColor(option)
                                FilterChip(
                                    selected = newRisk == option,
                                    onClick = { newRisk = option },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("robot_tab_neighborhood_risk_${option.name.lowercase()}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = chipColor,
                                        selectedLabelColor = MidnightBg,
                                        containerColor = CardNavy,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Button(
                                onClick = {
                                    val cleanName = newName.trim()
                                    val duplicate = rules.any {
                                        normalizeRobotNeighborhood(it.name) == normalizeRobotNeighborhood(cleanName)
                                    }
                                    formError = when {
                                        cleanName.isBlank() -> "Informe o nome."
                                        duplicate -> "Já cadastrado."
                                        else -> null
                                    }
                                    if (formError == null) {
                                        onUpsertNeighborhoodRule(0L, cleanName, newRisk, "")
                                        newName = ""
                                        formVisible = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("robot_tab_save_neighborhood")
                            ) {
                                Text("Salvar", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                // Abas de organização por status
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tabs = listOf(
                        "Todos (${rules.size})",
                        "Não map. ($unknownCount)",
                        "Ruins ($badCount)",
                        "Bons ($goodCount)",
                        "Médios ($medCount)"
                    )
                    tabs.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = riskFilterIdx == idx,
                            onClick = { riskFilterIdx = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaYellow,
                                selectedLabelColor = MidnightBg,
                                containerColor = MidnightBg,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                // Dois bloqueios rápidos em chips na mesma linha
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = blockBadActive,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleBlockBad(!blockBadActive)
                        },
                        leadingIcon = if (blockBadActive) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        label = { Text("Bloq. bairros Ruim", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("robot_neighborhood_block_bad"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AlertRed.copy(alpha = 0.22f),
                            selectedLabelColor = AlertRed,
                            selectedLeadingIconColor = AlertRed,
                            containerColor = MidnightBg,
                            labelColor = TextMuted
                        )
                    )
                    FilterChip(
                        selected = blockUnknownActive,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleBlockUnknown(!blockUnknownActive)
                        },
                        leadingIcon = if (blockUnknownActive) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        label = { Text("Bloq. não mapeado", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("robot_neighborhood_block_unknown"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AlertAmber.copy(alpha = 0.22f),
                            selectedLabelColor = AlertAmber,
                            selectedLeadingIconColor = AlertAmber,
                            containerColor = MidnightBg,
                            labelColor = TextMuted
                        )
                    )
                }
            }
        }

        lastDeleted?.let { deleted ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CardNavyElevated,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "\"${deleted.name}\" excluído.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val restoredRisk = runCatching {
                                NeighborhoodRisk.valueOf(deleted.riskLevel)
                            }.getOrDefault(NeighborhoodRisk.MEDIO)
                            onUpsertNeighborhoodRule(0L, deleted.name, restoredRisk, deleted.notes)
                            lastDeleted = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Desfazer", color = RodaYellow, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.LocationCity, contentDescription = null, tint = TextMuted, modifier = Modifier.size(32.dp))
                    Text(
                        text = if (rules.isEmpty()) "Nenhum bairro mapeado ainda" else "Nenhum bairro neste filtro",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = if (rules.isEmpty()) {
                            "Eles entram automaticamente ao ler ofertas ou toque em Novo."
                        } else {
                            "Tente outra busca ou categoria."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            // Lista compacta com classificação Bom | Méd | Ruim em 1 toque na própria linha!
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                    filtered.forEachIndexed { index, rule ->
                        val ruleRisk = runCatching { NeighborhoodRisk.valueOf(rule.riskLevel) }
                            .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
                        val riskColor = neighborhoodRiskColor(ruleRisk)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(vertical = 3.dp)
                                .testTag("robot_neighborhood_item_${rule.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(riskColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.name,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ruleRisk == NeighborhoodRisk.DESCONHECIDO) {
                                    Text(
                                        text = "Não mapeado • toque ao lado",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = AlertAmber,
                                        maxLines = 1
                                    )
                                }
                            }

                            // 3 botões diretos: Bom | Méd | Ruim (1 toque!)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InstantRiskPill(
                                    label = "Bom",
                                    selected = ruleRisk == NeighborhoodRisk.BOM,
                                    color = ProfitGreen,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpsertNeighborhoodRule(rule.id, rule.name, NeighborhoodRisk.BOM, rule.notes)
                                    },
                                    modifier = Modifier.testTag("robot_neighborhood_${rule.id}_bom")
                                )
                                InstantRiskPill(
                                    label = "Méd",
                                    selected = ruleRisk == NeighborhoodRisk.MEDIO,
                                    color = RodaYellow,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpsertNeighborhoodRule(rule.id, rule.name, NeighborhoodRisk.MEDIO, rule.notes)
                                    },
                                    modifier = Modifier.testTag("robot_neighborhood_${rule.id}_medio")
                                )
                                InstantRiskPill(
                                    label = "Ruim",
                                    selected = ruleRisk == NeighborhoodRisk.RUIM,
                                    color = AlertRed,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpsertNeighborhoodRule(rule.id, rule.name, NeighborhoodRisk.RUIM, rule.notes)
                                    },
                                    modifier = Modifier.testTag("robot_neighborhood_${rule.id}_ruim")
                                )
                            }

                            IconButton(
                                onClick = { pendingDelete = rule },
                                modifier = Modifier.testTag("robot_neighborhood_delete_${rule.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Excluir bairro ${rule.name}",
                                    tint = TextMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        if (index < filtered.lastIndex) {
                            HorizontalDivider(color = BorderNavy.copy(alpha = 0.45f))
                        }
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
                    "\"${rule.name}\" sairá da lista e deixará de ser bloqueado pelo robô.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNeighborhoodRule(rule.id)
                        lastDeleted = rule
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = TextPrimary)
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

@Composable
private fun InstantRiskPill(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) color else MidnightBg)
            .border(
                width = 1.dp,
                color = if (selected) color else BorderNavy,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                fontSize = 10.sp
            ),
            color = if (selected) MidnightBg else TextMuted,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Aba 4 ("Log"): Filtros compactos, ações rápidas no topo e cartões claros por evento.
 */
@Composable
internal fun RobotLogTabContent(
    runtime: RobotRuntimeState,
    onClearLog: () -> Unit
) {
    val context = LocalContext.current
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val events = runtime.captureEvents

    val acceptedCount = remember(events) {
        events.count { it.action == "AUTO_ACEITA" || it.action == "ACEITE_CONFIRMADO" }
    }
    val blockedCount = remember(events) {
        events.count {
            it.action.startsWith("BLOQUEADA") ||
                it.action == "OFERTA_FILTRADA" ||
                it.action.startsWith("RECUS") ||
                it.action.startsWith("FALHA") ||
                it.action == "PERDIDA"
        }
    }
    val seenCount = remember(events) {
        events.count {
            it.action != "AUTO_ACEITA" &&
                it.action != "ACEITE_CONFIRMADO" &&
                !it.action.startsWith("BLOQUEADA") &&
                it.action != "OFERTA_FILTRADA" &&
                !it.action.startsWith("RECUS")
        }
    }

    val filtered = remember(events, filter) {
        when (filter) {
            1 -> events.filter { it.action == "AUTO_ACEITA" || it.action == "ACEITE_CONFIRMADO" }
            2 -> events.filter {
                it.action.startsWith("BLOQUEADA") ||
                    it.action == "OFERTA_FILTRADA" ||
                    it.action.startsWith("RECUS") ||
                    it.action.startsWith("FALHA") ||
                    it.action == "PERDIDA"
            }
            3 -> events.filter {
                it.action != "AUTO_ACEITA" &&
                    it.action != "ACEITE_CONFIRMADO" &&
                    !it.action.startsWith("BLOQUEADA") &&
                    it.action != "OFERTA_FILTRADA" &&
                    !it.action.startsWith("RECUS")
            }
            else -> events
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, BorderNavy),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("robot_tab_log_header_card")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HISTÓRICO (${events.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp
                        ),
                        color = RodaYellow
                    )
                    if (events.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    val text = filtered.take(100).joinToString("\n") { ev ->
                                        "${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ev.timestampMillis))} " +
                                            "[${ev.platformName}] ${robotActionLabel(ev.action)}: ${ev.reason}"
                                    }
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "RodaNorte — Log do Robô")
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Compartilhar log do robô"))
                                },
                                modifier = Modifier.testTag("robot_log_share_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Compartilhar log", tint = RodaYellow, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = onClearLog,
                                modifier = Modifier.testTag("robot_log_clear_button")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Limpar log", tint = AlertRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val filterOptions = listOf(
                        "Todos (${events.size})" to "robot_log_filter_all",
                        "Aceitos ($acceptedCount)" to "robot_log_filter_accepted",
                        "Barrados ($blockedCount)" to "robot_log_filter_blocked",
                        "Vistos ($seenCount)" to "robot_log_filter_seen"
                    )
                    filterOptions.forEachIndexed { idx, (label, tag) ->
                        FilterChip(
                            selected = filter == idx,
                            onClick = { filter = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag(tag),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaYellow,
                                selectedLabelColor = MidnightBg,
                                containerColor = MidnightBg,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }

        if (events.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
                    Text(
                        text = "Nenhuma captura registrada ainda",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Quando ofertas passarem pelo leitor, cada decisão aparecerá aqui.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Nenhum evento neste filtro.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            groupRobotEvents(filtered).forEach { group ->
                RobotEventDetailCard(event = group.event, repeatCount = group.count)
            }
        }
    }
}

@Composable
private fun RobotEventDetailCard(
    event: RobotCaptureEvent,
    repeatCount: Int
) {
    var expanded by rememberSaveable(event.id) { mutableStateOf(false) }

    val (badgeLabel, badgeTextColor, badgeBg) = when {
        event.action == "AUTO_ACEITA" || event.action == "ACEITE_CONFIRMADO" ->
            Triple("AUTO-ACEITO", ProfitGreen, ProfitGreenContainer)
        event.action.startsWith("BLOQUEADA") ||
            event.action == "OFERTA_FILTRADA" ||
            event.action.startsWith("RECUS") ||
            event.action.startsWith("FALHA") ||
            event.action == "PERDIDA" ->
            Triple("BARRADO", AlertRed, AlertRedContainer)
        else ->
            Triple("VISTO", KpiCyan, Color(0xFF122838))
    }

    val perKmText = if (event.fareBrl > 0.0 && event.totalKm > 0.0) {
        " • ${RodaFormatters.brl(event.fareBrl / event.totalKm)}/km"
    } else ""

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, badgeTextColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlatformLogoAvatar(
                platformName = event.platformName,
                size = 30.dp,
                borderColor = badgeTextColor.copy(alpha = 0.5f)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${RodaFormatters.timeOnly(event.timestampMillis)} • ${event.platformName}" +
                            if (repeatCount > 1) " ×$repeatCount" else "",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBg,
                        border = BorderStroke(1.dp, badgeTextColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            ),
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (event.fareBrl > 0.0 || event.totalKm > 0.0) {
                    Text(
                        text = "${RodaFormatters.brl(event.fareBrl)} • " +
                            "${RodaFormatters.km(event.totalKm)}$perKmText • " +
                            RodaFormatters.durationMinutes(event.durationMinutes, event.etaEstimated),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = RodaYellow,
                        maxLines = 1
                    )
                }

                val summaryReason = event.reason.ifBlank { robotActionLabel(event.action) }
                Text(
                    text = summaryReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
