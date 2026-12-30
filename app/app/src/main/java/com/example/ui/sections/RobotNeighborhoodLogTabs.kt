package com.example.ui.sections

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MapZoneEntity
import com.example.domain.rides.MapZoneBlockMode
import com.example.domain.rides.MapZoneShape
import com.example.domain.rides.RobotCaptureEvent
import com.example.domain.rides.RobotRuntimeState
import com.example.ui.components.PlatformLogoAvatar
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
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

/**
 * Aba 3 ("Zonas"): Substitui o bloqueio manual por bairros por zonas desenhadas no mapa
 * (Quadrado, Hexágono ou Livre) com verificação por coordenadas Google-First.
 */
@Composable
internal fun RobotMapZonesTabContent(
    zones: List<MapZoneEntity>,
    onOpenMapEditor: (Long?) -> Unit,
    onToggleZoneEnabled: (Long, Boolean) -> Unit,
    onDeleteZone: (Long) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<MapZoneEntity?>(null) }
    val activeCount = remember(zones) { zones.count { it.enabled } }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, if (activeCount > 0) AlertRed.copy(alpha = 0.45f) else BorderNavy),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("robot_tab_zones_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AlertRed.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.4f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = null,
                                tint = AlertRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Zonas de bloqueio no mapa",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "$activeCount ativa(s) de ${zones.size} desenhada(s) • conferência via Google",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                Button(
                    onClick = { onOpenMapEditor(null) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RodaYellow,
                        contentColor = MidnightBg
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("robot_open_map_zones_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (zones.isEmpty()) "Abrir Mapa e Desenhar Zona" else "Abrir Mapa de Zonas",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
            }
        }

        if (zones.isEmpty()) {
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
                    Icon(Icons.Filled.Map, contentDescription = null, tint = TextMuted, modifier = Modifier.size(32.dp))
                    Text(
                        text = "Nenhuma zona desenhada no mapa",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Toque em Abrir Mapa para desenhar quadrados, hexágonos ou áreas livres e bloquear embarque, desembarque ou ambos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                    zones.forEachIndexed { index, zone ->
                        val mode = runCatching { MapZoneBlockMode.valueOf(zone.blockMode) }
                            .getOrDefault(MapZoneBlockMode.BOTH)
                        val shape = runCatching { MapZoneShape.valueOf(zone.shapeType) }
                            .getOrDefault(MapZoneShape.SQUARE)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenMapEditor(zone.id) }
                                .padding(vertical = 4.dp)
                                .testTag("robot_zone_item_${zone.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (zone.enabled) AlertRed else TextMuted)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = zone.name,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    color = if (zone.enabled) TextPrimary else TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${shape.label} • ${mode.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (zone.enabled) AlertRed else TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (zone.enabled) AlertRed.copy(alpha = 0.16f) else MidnightBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (zone.enabled) AlertRed.copy(alpha = 0.5f) else BorderNavy
                                )
                            ) {
                                Text(
                                    text = mode.shortBadge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp
                                    ),
                                    color = if (zone.enabled) AlertRed else TextMuted,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = zone.enabled,
                                onCheckedChange = { checked -> onToggleZoneEnabled(zone.id, checked) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MidnightBg,
                                    checkedTrackColor = ProfitGreen
                                ),
                                modifier = Modifier.testTag("robot_zone_toggle_${zone.id}")
                            )
                            IconButton(
                                onClick = { pendingDelete = zone },
                                modifier = Modifier.testTag("robot_zone_delete_${zone.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Excluir zona ${zone.name}",
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (index < zones.lastIndex) {
                            HorizontalDivider(color = BorderNavy.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { zone ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = NightNavy,
            title = { Text("Excluir zona?", color = TextPrimary) },
            text = {
                Text(
                    "\"${zone.name}\" será removida do mapa e não bloqueará mais ofertas do robô.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteZone(zone.id)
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
                                        "${com.example.core.time.RodaTime.formatTimeWithSeconds(ev.timestampMillis)} " +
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
