package com.example.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.location.LiveGpsTelemetry
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.ui.components.AutoShrinkText
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaFormatters
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Card Turno & Odômetro: cabeçalho, timer e KM VIA GPS | KM MANUAL só
 * com título + valor — metadados técnicos (pontos GPS, velocidade,
 * precisão) fora da Início. Links de permissão/GPS aparecem só quando
 * necessários, numa linha. Pausar/Encerrar (ou Abrir Turno) ficam no
 * rodapé fixo da tela (HomeScreen), não dentro deste card. Padding de
 * card 14h/12v e título de 16sp, como os demais blocos.
 */
@Composable
internal fun JourneyControlCard(
    status: JourneyStatus,
    openJourney: JourneyEntity?,
    activeElapsedMillis: Long,
    gpsTrackingEnabled: Boolean,
    gpsPermissionGranted: Boolean,
    isLocationProviderEnabled: Boolean,
    liveGpsTelemetry: LiveGpsTelemetry,
    compact: Boolean,
    dense: Boolean = false,
    onRequestGpsPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onUpdateManualKmClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("home_journey_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 14.dp,
                vertical = if (dense) 8.dp else 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(
                if (dense) 6.dp else 8.dp
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    QuickActionIconBadge(
                        icon = Icons.Filled.DirectionsCar,
                        tint = RodaYellow,
                        size = if (dense) 30.dp else 34.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            "Turno & Odômetro",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                lineHeight = 19.sp,
                                letterSpacing = 0.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        if (!compact && !dense) {
                            Text(
                                text = openJourney?.let {
                                    "Inicial: ${RodaFormatters.km(it.startOdometerKm)}"
                                } ?: "GPS ao vivo + odômetro manual",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    letterSpacing = 0.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                when (status) {
                    JourneyStatus.ACTIVE ->
                        StatusPill("Ativa", ProfitGreen, ProfitGreenContainer, ProfitGreen)
                    JourneyStatus.PAUSED ->
                        StatusPill("Pausada", AlertAmber, AlertAmberContainer, AlertAmber)
                    JourneyStatus.IDLE, JourneyStatus.FINISHED ->
                        StatusPill("Aguardando", TextMuted, MidnightBg, TextSecondary)
                }
            }

            if (openJourney != null &&
                (status == JourneyStatus.ACTIVE || status == JourneyStatus.PAUSED)
            ) {
                val liveGpsKm = maxOf(
                    openJourney.gpsDistanceKm,
                    liveGpsTelemetry.sessionGpsKm
                )
                val manualKm = openJourney.distanceKm
                val gpsReady = gpsTrackingEnabled && gpsPermissionGranted &&
                    isLocationProviderEnabled

                if (dense) {
                    // Denso (463): timer e os dois KM numa linha só de
                    // 3 caixas gêmeas (mesmos dados e toques), para a
                    // Início caber sem rolar na escala real.
                    DenseJourneyLiveRow(
                        status = status,
                        startedAtMillis = openJourney.startedAtMillis,
                        activeElapsedMillis = activeElapsedMillis,
                        liveGpsKm = liveGpsKm,
                        manualKm = manualKm,
                        gpsReady = gpsReady,
                        onUpdateManualKmClick = onUpdateManualKmClick
                    )
                } else {
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("journey_live_timer_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg.copy(alpha = 0.85f),
                    border = BorderStroke(
                        1.dp,
                        if (status == JourneyStatus.ACTIVE) {
                            ProfitGreen.copy(alpha = 0.45f)
                        } else {
                            AlertAmber.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 38.dp else 40.dp)
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = if (status == JourneyStatus.ACTIVE) {
                                    ProfitGreen
                                } else {
                                    AlertAmber
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Início às ${RodaFormatters.timeOnly(openJourney.startedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    lineHeight = 15.sp,
                                    letterSpacing = 0.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = formatHmsDuration(activeElapsedMillis),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                                fontSize = 19.sp,
                                lineHeight = 22.sp,
                                letterSpacing = 0.sp
                            ),
                            color = if (status == JourneyStatus.ACTIVE) {
                                ProfitGreen
                            } else {
                                AlertAmber
                            },
                            maxLines = 1,
                            modifier = Modifier.testTag("journey_live_timer")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().testTag("home_dual_km_monitor"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MidnightBg,
                        border = BorderStroke(
                            1.dp,
                            if (gpsReady && status == JourneyStatus.ACTIVE) {
                                ProfitGreen.copy(alpha = 0.6f)
                            } else {
                                AlertAmber.copy(alpha = 0.45f)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.GpsFixed,
                                    contentDescription = null,
                                    tint = if (gpsReady) ProfitGreen else AlertAmber,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    "KM VIA GPS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        letterSpacing = 0.sp
                                    ),
                                    color = if (gpsReady) ProfitGreen else AlertAmber,
                                    maxLines = 1
                                )
                            }
                            Text(
                                "+${RodaFormatters.km(liveGpsKm)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    lineHeight = 21.sp,
                                    letterSpacing = 0.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                                modifier = Modifier.testTag("journey_gps_km_value")
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onUpdateManualKmClick() }
                            .semantics {
                                role = Role.Button
                                contentDescription =
                                    "Km manual: mais ${RodaFormatters.km(manualKm)}. " +
                                        "Toque para atualizar o odômetro"
                            }
                            .testTag("journey_manual_km_card"),
                        shape = RoundedCornerShape(14.dp),
                        color = MidnightBg,
                        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "KM MANUAL",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        letterSpacing = 0.sp
                                    ),
                                    color = RodaYellow,
                                    maxLines = 1
                                )
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = null,
                                    tint = RodaYellow,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                "+${RodaFormatters.km(manualKm)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    lineHeight = 21.sp,
                                    letterSpacing = 0.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                                modifier = Modifier.testTag("journey_manual_km_value")
                            )
                        }
                    }
                }

                }

                // Link de GPS só quando necessário, compacto (1 linha,
                // alvo de 48dp de altura sem empurrar o restante: entra
                // no lugar do respiro e a tela degrada o clima).
                if (gpsTrackingEnabled && !gpsPermissionGranted) {
                    GpsFixLink(
                        text = "Permitir GPS para contar os km →",
                        onClick = onRequestGpsPermission
                    )
                } else if (gpsTrackingEnabled && !isLocationProviderEnabled) {
                    GpsFixLink(
                        text = "Ligar o GPS do Android →",
                        onClick = onOpenLocationSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun GpsFixLink(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .semantics { role = Role.Button }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                lineHeight = 15.sp,
                letterSpacing = 0.sp
            ),
            color = RodaYellow,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Linha viva do turno no modo denso: Início+timer | KM VIA GPS |
 * KM MANUAL em 3 caixas da mesma altura (48dp), mesmos dados, mesmos
 * testTags e mesmo toque de editar o km manual do layout normal.
 */
@Composable
private fun DenseJourneyLiveRow(
    status: JourneyStatus,
    startedAtMillis: Long,
    activeElapsedMillis: Long,
    liveGpsKm: Double,
    manualKm: Double,
    gpsReady: Boolean,
    onUpdateManualKmClick: () -> Unit
) {
    val timerAccent = if (status == JourneyStatus.ACTIVE) {
        ProfitGreen
    } else {
        AlertAmber
    }
    Row(
        modifier = Modifier.fillMaxWidth().testTag("home_dual_km_monitor"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.weight(1.2f).height(48.dp)
                .testTag("journey_live_timer_card"),
            shape = RoundedCornerShape(14.dp),
            color = MidnightBg.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, timerAccent.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = timerAccent,
                        modifier = Modifier.size(12.dp)
                    )
                    AutoShrinkText(
                        text = "Início às ${RodaFormatters.timeOnly(startedAtMillis)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            letterSpacing = 0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = TextSecondary,
                        minFontSizeSp = 9f,
                        modifier = Modifier.weight(1f)
                    )
                }
                AutoShrinkText(
                    text = formatHmsDuration(activeElapsedMillis),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                        fontSize = 16.5.sp,
                        lineHeight = 19.sp,
                        letterSpacing = 0.sp
                    ),
                    color = timerAccent,
                    minFontSizeSp = 12f,
                    modifier = Modifier.fillMaxWidth().testTag("journey_live_timer")
                )
            }
        }
        Surface(
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(14.dp),
            color = MidnightBg,
            border = BorderStroke(
                1.dp,
                if (gpsReady && status == JourneyStatus.ACTIVE) {
                    ProfitGreen.copy(alpha = 0.6f)
                } else {
                    AlertAmber.copy(alpha = 0.45f)
                }
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Filled.GpsFixed,
                        contentDescription = null,
                        tint = if (gpsReady) ProfitGreen else AlertAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    AutoShrinkText(
                        text = "KM VIA GPS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            letterSpacing = 0.sp
                        ),
                        color = if (gpsReady) ProfitGreen else AlertAmber,
                        minFontSizeSp = 8.5f,
                        modifier = Modifier.weight(1f)
                    )
                }
                AutoShrinkText(
                    text = "+${RodaFormatters.km(liveGpsKm)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        lineHeight = 19.sp,
                        letterSpacing = 0.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = TextPrimary,
                    minFontSizeSp = 11f,
                    modifier = Modifier.fillMaxWidth().testTag("journey_gps_km_value")
                )
            }
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { onUpdateManualKmClick() }
                .semantics {
                    role = Role.Button
                    contentDescription =
                        "Km manual: mais ${RodaFormatters.km(manualKm)}. " +
                            "Toque para atualizar o odômetro"
                }
                .testTag("journey_manual_km_card"),
            shape = RoundedCornerShape(14.dp),
            color = MidnightBg,
            border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutoShrinkText(
                        text = "KM MANUAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            letterSpacing = 0.sp
                        ),
                        color = RodaYellow,
                        minFontSizeSp = 8.5f,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = null,
                        tint = RodaYellow,
                        modifier = Modifier.size(13.dp)
                    )
                }
                AutoShrinkText(
                    text = "+${RodaFormatters.km(manualKm)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        lineHeight = 19.sp,
                        letterSpacing = 0.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = TextPrimary,
                    minFontSizeSp = 11f,
                    modifier = Modifier.fillMaxWidth().testTag("journey_manual_km_value")
                )
            }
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
