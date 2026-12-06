package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.service.SystemPermissionsHelper
import com.example.service.SystemPermissionsSnapshot
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun SettingsSemaforoRobotPage(
    uiState: SectionsUiState,
    permissionsSnapshot: SystemPermissionsSnapshot,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onUnlockRobot: () -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onTogglePlatformMode: (String, PlatformBotMode) -> Unit,
    onToggleMonitoredPlatform: (String) -> Unit,
    onOpenOverlayStyle: () -> Unit
) {
    val context = LocalContext.current
    val config = uiState.overlayRobotConfig

    var minPerKmDraft by remember(config.robotMinPerKmBrl) { mutableStateOf("%.2f".format(config.robotMinPerKmBrl)) }
    var minPerHourDraft by remember(config.robotMinPerHourBrl) { mutableStateOf("%.0f".format(config.robotMinPerHourBrl)) }
    var minFareDraft by remember(config.robotMinFareBrl) { mutableStateOf("%.2f".format(config.robotMinFareBrl)) }
    var maxPickupDraft by remember(config.robotMaxPickupKm) { mutableStateOf("%.1f".format(config.robotMaxPickupKm)) }
    var minRatingDraft by remember(config.robotMinPassengerRating) {
        mutableStateOf("%.2f".format(config.robotMinPassengerRating))
    }

    var showRobotNumericDialog by remember { mutableStateOf(false) }
    var showCaptureLog by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (uiState.robotRuntime.isHardLocked) {
            RobotHardLockBanner(runtime = uiState.robotRuntime, onUnlockClick = onUnlockRobot)
        }

        // 1. Atalho "Estilo do cartão"
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable { onOpenOverlayStyle() }
                .testTag("robot_open_overlay_style_card"),
            shape = RoundedCornerShape(18.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionIconBadge(icon = Icons.Filled.Layers, tint = ProfitGreen, size = 42.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Estilo do cartão", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text(
                        text = "${config.overlayStyle.shortLabel} • Escala ${config.overlayScalePercent}% • ${config.overlayBottomSlots.size} campos",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Abrir Estilo do cartão", tint = TextMuted)
            }
        }

        // 2. Grade simétrica 2 colunas de Aplicativos monitorados pelo Robô
        RodaNorteCard(modifier = Modifier.testTag("settings_platform_catalog_card")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionIconBadge(icon = Icons.Filled.DirectionsCar, tint = ProfitGreen, size = 36.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Plataformas & Aplicativos do Robô", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text("Ative os apps monitorados e alterne entre Auto ou Manual", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            val pairs = remember { PlatformCatalog.allSpecs.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pairs.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { spec ->
                            SemaforoPlatformTile(
                                spec = spec,
                                monitored = config.isPlatformMonitored(spec.id),
                                mode = PlatformCatalog.effectiveMode(spec, config.platformModeOverrides),
                                onToggleMonitored = { onToggleMonitoredPlatform(spec.id) },
                                onToggleMode = { next -> onTogglePlatformMode(spec.id, next) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 3. Robô de Aceite & Janela separada de Regras Numéricas
        RodaNorteCard(modifier = Modifier.testTag("settings_robot_card")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    QuickActionIconBadge(icon = Icons.Filled.SmartToy, tint = RodaYellow, size = 36.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Robô de Aceite Automático", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                        Text(
                            if (config.autoAcceptEnabled) "Ativo • Só aceita ofertas 100% dentro das regras" else "Desativado • Apenas leitura visual",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (config.autoAcceptEnabled) ProfitGreen else TextMuted
                        )
                    }
                }
                Switch(
                    checked = config.autoAcceptEnabled,
                    onCheckedChange = { enabled -> onUpdateOverlayConfig { it.copy(autoAcceptEnabled = enabled) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = ProfitGreen),
                    modifier = Modifier.testTag("settings_robot_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = BorderNavy)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mostrar só corridas boas", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        if (config.onlyGoodOffers) {
                            "Card e notificação apenas para BOA/ÓTIMA"
                        } else {
                            "Mostra todas as ofertas detectadas"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (config.onlyGoodOffers) ProfitGreen else TextMuted
                    )
                }
                Switch(
                    checked = config.onlyGoodOffers,
                    onCheckedChange = { enabled ->
                        onUpdateOverlayConfig { it.copy(onlyGoodOffers = enabled) }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = ProfitGreen),
                    modifier = Modifier.testTag("settings_only_good_offers_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = BorderNavy)
            Spacer(modifier = Modifier.height(10.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Margem de lucro desejada",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        "${config.targetProfitMarginPercent.toInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = RodaYellow
                    )
                }
                Text(
                    "Usada no critério Lucro. Acima dela a corrida é boa.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Slider(
                    value = config.targetProfitMarginPercent.toFloat(),
                    onValueChange = { value ->
                        onUpdateOverlayConfig { it.copy(targetProfitMarginPercent = value.toDouble()) }
                    },
                    valueRange = 10f..80f,
                    steps = 13,
                    modifier = Modifier.testTag("settings_profit_margin_slider")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = BorderNavy)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bolha Flutuante (48dp)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("Verde = ativo • Vermelho = travado • Segure p/ ocultar", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
                Switch(
                    checked = config.floatingBotBubbleEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !permissionsSnapshot.overlayGranted) {
                            SystemPermissionsHelper.openOverlaySettings(context)
                        } else {
                            onToggleFloatingBubble(enabled)
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaYellow),
                    modifier = Modifier.testTag("settings_floating_bot_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = BorderNavy)
            Spacer(modifier = Modifier.height(10.dp))

            Text("REGRAS ESTRITAS DE BLOQUEIO", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(modifier = Modifier.height(6.dp))
            RobotRuleSwitchRow(
                title = "Bloquear bairros classificados como RUIM",
                checked = config.robotBlockBadNeighborhood,
                tag = "settings_block_bad_switch",
                onCheckedChange = { c -> onUpdateOverlayConfig { it.copy(robotBlockBadNeighborhood = c) } }
            )
            RobotRuleSwitchRow(
                title = "Bloquear áreas não mapeadas",
                checked = config.robotBlockUnknownNeighborhood,
                tag = "settings_block_unknown_switch",
                onCheckedChange = { c -> onUpdateOverlayConfig { it.copy(robotBlockUnknownNeighborhood = c) } }
            )
            RobotRuleSwitchRow(
                title = "Exigir km e tempo completos na oferta",
                checked = config.robotRequireCompleteOfferData,
                tag = "settings_require_complete_offer_switch",
                onCheckedChange = { c -> onUpdateOverlayConfig { it.copy(robotRequireCompleteOfferData = c) } }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("LIMITES DO ROBÔ", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                TextButton(
                    onClick = { showRobotNumericDialog = true },
                    modifier = Modifier.testTag("settings_robot_edit_limits_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Editar limites", color = RodaYellow, style = MaterialTheme.typography.labelMedium)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RobotNumericLimitPill("Mín. R$/km", "R$ $minPerKmDraft", ProfitGreen, Modifier.weight(1f))
                    RobotNumericLimitPill("Mín. R$/hora", "R$ $minPerHourDraft", ProfitGreen, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RobotNumericLimitPill("Valor mín.", "R$ $minFareDraft", RodaYellow, Modifier.weight(1f))
                    RobotNumericLimitPill("Embarque máx.", "$maxPickupDraft km", Color(0xFF38BDF8), Modifier.weight(1f))
                    RobotNumericLimitPill("Nota mín.", "★ $minRatingDraft", RodaPurpleBorder, Modifier.weight(1f))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    onUpdateOverlayConfig { curr ->
                        curr.copy(
                            robotMinPerKmBrl = minPerKmDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMinPerKmBrl,
                            robotMinPerHourBrl = minPerHourDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMinPerHourBrl,
                            robotMinFareBrl = minFareDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMinFareBrl,
                            robotMaxPickupKm = maxPickupDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMaxPickupKm,
                            robotMinPassengerRating = minRatingDraft.replace(',', '.').toDoubleOrNull()?.coerceIn(3.0, 5.0)
                                ?: curr.robotMinPassengerRating
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_save_robot_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Salvar Configurações do Robô", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
            }
        }

        // 4. Captura ADM & Log
        val runtime = uiState.robotRuntime
        val captureAuthorized = config.adminScreenCaptureAuthorized
        RodaNorteCard(
            modifier = Modifier.testTag("settings_capture_status_card"),
            borderColor = if (captureAuthorized) ProfitGreen.copy(alpha = 0.55f) else AlertRed.copy(alpha = 0.65f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    QuickActionIconBadge(icon = Icons.Filled.Shield, tint = if (captureAuthorized) ProfitGreen else AlertRed, size = 34.dp)
                    Column {
                        Text("Captura de Prints & Leitor", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                        Text(
                            text = if (captureAuthorized) "Ativa em segundo plano • Decisão ADM" else "Suspensa pelo Painel ADM",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (captureAuthorized) ProfitGreen else AlertRed
                        )
                    }
                }
                StatusPill(
                    text = if (captureAuthorized) "ATIVA • ADM" else "BLOQ. ADM",
                    dotColor = if (captureAuthorized) ProfitGreen else AlertRed,
                    containerColor = if (captureAuthorized) ProfitGreenContainer else AlertRedContainer,
                    textColor = if (captureAuthorized) ProfitGreen else AlertRed
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RobotNumericLimitPill("Vistas", runtime.totalOffersSeenToday.toString(), TextPrimary, Modifier.weight(1f))
                RobotNumericLimitPill("Auto-Aceitas", runtime.totalAutoAcceptedToday.toString(), ProfitGreen, Modifier.weight(1f))
                RobotNumericLimitPill("Bloq. Gate", runtime.totalBlockedByGatesToday.toString(), if (runtime.totalBlockedByGatesToday > 0) AlertAmber else TextMuted, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showCaptureLog = !showCaptureLog },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_capture_log_toggle"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, RodaPurpleBorder)
            ) {
                Text(if (showCaptureLog) "Ocultar Log (${runtime.captureEvents.size})" else "Ver Log de Capturas (${runtime.captureEvents.size})", color = TextPrimary)
            }
            if (showCaptureLog) {
                Spacer(modifier = Modifier.height(8.dp))
                if (runtime.captureEvents.isEmpty()) {
                    Text("Nenhuma captura registrada ainda.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        runtime.captureEvents.take(10).forEach { ev ->
                            val evColor = when (ev.action) {
                                "AUTO_ACEITA" -> ProfitGreen
                                "BLOQUEADA_GATE", "BLOQUEADA_HARDLOCK", "BLOQUEADA_ADMIN" -> AlertRed
                                else -> RodaYellow
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = MidnightBg, border = BorderStroke(1.dp, evColor.copy(alpha = 0.4f))) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${ev.platformName} • ${ev.action}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = evColor)
                                        Text(RodaFormatters.timeOnly(ev.timestampMillis), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
                                    if (ev.reason.isNotBlank()) {
                                        Text(ev.reason, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRobotNumericDialog) {
        RobotNumericRulesDialog(
            initialMinPerKm = minPerKmDraft,
            initialMinPerHour = minPerHourDraft,
            initialMinFare = minFareDraft,
            initialMaxPickup = maxPickupDraft,
            initialMinRating = minRatingDraft,
            onDismiss = { showRobotNumericDialog = false },
            onApply = { nKm, nHr, nFare, nPick, nRat ->
                minPerKmDraft = nKm
                minPerHourDraft = nHr
                minFareDraft = nFare
                maxPickupDraft = nPick
                minRatingDraft = nRat
                showRobotNumericDialog = false
            }
        )
    }
}
