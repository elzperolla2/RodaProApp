package com.example.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.location.LiveGpsTelemetry
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
internal fun JourneyControlCard(
    status: JourneyStatus,
    openJourney: JourneyEntity?,
    activeElapsedMillis: Long,
    gpsTrackingEnabled: Boolean,
    gpsPermissionGranted: Boolean,
    isLocationProviderEnabled: Boolean,
    liveGpsTelemetry: LiveGpsTelemetry,
    onRequestGpsPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onStartClick: () -> Unit,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onFinishClick: () -> Unit,
    onUpdateManualKmClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    RodaNorteCard(modifier = Modifier.animateContentSize().testTag("home_journey_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                QuickActionIconBadge(icon = Icons.Filled.DirectionsCar, tint = RodaYellow, size = 36.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("Turno & Odômetro", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text(
                        text = openJourney?.let { "Inicial: ${RodaFormatters.km(it.startOdometerKm)}" } ?: "GPS ao vivo + odômetro manual",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            when (status) {
                JourneyStatus.ACTIVE -> StatusPill("Ativa", ProfitGreen, ProfitGreenContainer, ProfitGreen)
                JourneyStatus.PAUSED -> StatusPill("Pausada", AlertAmber, AlertAmberContainer, AlertAmber)
                JourneyStatus.IDLE, JourneyStatus.FINISHED -> StatusPill("Aguardando", TextMuted, MidnightBg, TextSecondary)
            }
        }

        if (openJourney != null && (status == JourneyStatus.ACTIVE || status == JourneyStatus.PAUSED)) {
            val liveGpsKm = maxOf(openJourney.gpsDistanceKm, liveGpsTelemetry.sessionGpsKm)
            val livePoints = maxOf(openJourney.gpsPointsCount, liveGpsTelemetry.pointsCount)
            val manualKm = openJourney.distanceKm
            val elapsedHours = activeElapsedMillis / 3_600_000.0
            val shiftDistanceKm = maxOf(liveGpsKm, manualKm)
            val shiftAvgSpeed = if (activeElapsedMillis >= 60_000L && shiftDistanceKm > 0.1) shiftDistanceKm / elapsedHours else null

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                modifier = Modifier.fillMaxWidth().testTag("journey_live_timer_card"),
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, if (status == JourneyStatus.ACTIVE) ProfitGreen.copy(alpha = 0.45f) else AlertAmber.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = if (status == JourneyStatus.ACTIVE) ProfitGreen else AlertAmber, modifier = Modifier.size(16.dp))
                        Column {
                            Text("Início às ${RodaFormatters.timeOnly(openJourney.startedAtMillis)}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = TextSecondary)
                            if (shiftAvgSpeed != null) {
                                Text("Média: ${"%.1f".format(Locale("pt", "BR"), shiftAvgSpeed)} km/h", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                    Text(
                        text = formatHmsDuration(activeElapsedMillis),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                        color = if (status == JourneyStatus.ACTIVE) ProfitGreen else AlertAmber,
                        modifier = Modifier.testTag("journey_live_timer")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth().testTag("home_dual_km_monitor"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg,
                    border = BorderStroke(
                        1.dp,
                        if (gpsTrackingEnabled && gpsPermissionGranted && isLocationProviderEnabled && status == JourneyStatus.ACTIVE) ProfitGreen.copy(alpha = 0.6f)
                        else AlertAmber.copy(alpha = 0.45f)
                    )
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.GpsFixed, contentDescription = null, tint = if (gpsTrackingEnabled && gpsPermissionGranted && isLocationProviderEnabled) ProfitGreen else AlertAmber, modifier = Modifier.size(13.dp))
                            Text("KM VIA GPS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = if (gpsTrackingEnabled && gpsPermissionGranted) ProfitGreen else AlertAmber)
                        }
                        Text("+${RodaFormatters.km(liveGpsKm)}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = TextPrimary, modifier = Modifier.testTag("journey_gps_km_value"))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                            Text(
                                text = when {
                                    liveGpsTelemetry.currentSpeedKmh >= 1.5 -> "${liveGpsTelemetry.currentSpeedKmh.toInt()} km/h • $livePoints pts"
                                    liveGpsTelemetry.accuracyMeters > 0f -> "±${liveGpsTelemetry.accuracyMeters.toInt()}m • $livePoints pts"
                                    else -> "$livePoints pts GPS"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (gpsTrackingEnabled && !gpsPermissionGranted) {
                            Text("Permitir GPS →", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = RodaYellow, modifier = Modifier.clickable { onRequestGpsPermission() })
                        } else if (gpsTrackingEnabled && !isLocationProviderEnabled) {
                            Text("Ligar GPS Android →", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = RodaYellow, modifier = Modifier.clickable { onOpenLocationSettings() })
                        }
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onUpdateManualKmClick() }.testTag("journey_manual_km_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("KM MANUAL", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = RodaYellow)
                            Icon(Icons.Filled.Edit, contentDescription = "Atualizar Km Manual", tint = RodaYellow, modifier = Modifier.size(14.dp))
                        }
                        Text("+${RodaFormatters.km(manualKm)}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = TextPrimary, modifier = Modifier.testTag("journey_manual_km_value"))
                        Text("Toque p/ atualizar", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (status == JourneyStatus.PAUSED) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Turno pausado. Retome para continuar contando ou encerrar.", style = MaterialTheme.typography.labelSmall, color = AlertAmber)
        }

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedContent(
            targetState = status,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
            label = "journey_buttons_transition"
        ) { targetStatus ->
            when (targetStatus) {
                JourneyStatus.IDLE, JourneyStatus.FINISHED -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onStartClick,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("journey_start_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Abrir Turno", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
                        }
                        HistorySquareButton(onClick = onHistoryClick)
                    }
                }
                JourneyStatus.ACTIVE -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onPauseClick,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("journey_pause_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            border = BorderStroke(1.2.dp, AlertAmber),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = AlertAmberContainer.copy(alpha = 0.35f), contentColor = AlertAmber)
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                "Pausar",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Button(
                            onClick = onFinishClick,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("journey_finish_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = TextPrimary)
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                "Encerrar",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        HistorySquareButton(onClick = onHistoryClick)
                    }
                }
                JourneyStatus.PAUSED -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onResumeClick,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("journey_resume_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retomar", fontWeight = FontWeight.ExtraBold)
                        }
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("journey_finish_disabled_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Encerrar", color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySquareButton(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.6f))
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp).testTag("journey_history_button")) {
            Icon(Icons.Filled.History, contentDescription = "Histórico de turnos", tint = RodaPurple)
        }
    }
}

private fun formatHmsDuration(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val h = totalSeconds / 3600L
    val m = (totalSeconds % 3600L) / 60L
    val s = totalSeconds % 60L
    return "%02d:%02d:%02d".format(h, m, s)
}
