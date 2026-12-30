package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.network.DemandImpactLevel
import com.example.core.network.WeatherConditionType
import com.example.core.network.WeatherForecastReport
import com.example.core.time.RodaTime
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.ui.components.tactilePress
import com.example.ui.sections.RadarUiState
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private fun weatherIconFor(condition: WeatherConditionType): Pair<ImageVector, Color> = when (condition) {
    WeatherConditionType.CLEAR -> Icons.Filled.WbSunny to RodaYellow
    WeatherConditionType.PARTLY_CLOUDY -> Icons.Filled.WbCloudy to RodaYellow
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> Icons.Filled.Cloud to TextSecondary
    WeatherConditionType.DRIZZLE, WeatherConditionType.RAIN -> Icons.Filled.WaterDrop to KpiCyan
    WeatherConditionType.HEAVY_RAIN, WeatherConditionType.THUNDERSTORM -> Icons.Filled.Thunderstorm to AlertAmber
}

private fun formatShiftClock(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSeconds / 3600L
    val m = (totalSeconds % 3600L) / 60L
    val s = totalSeconds % 60L
    return "%02d:%02d:%02d".format(h, m, s)
}

private fun formatPauseShort(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val h = totalMinutes / 60L
    val m = totalMinutes % 60L
    return if (h > 0L) "${h}h ${m.toString().padStart(2, '0')}m" else "${m}m"
}

/**
 * Linha unificada do Cockpit: `CONTROLE DO TURNO` (esquerda) + `PREVISÃO DO TEMPO`
 * compacta (direita), seguindo o estilo Obsidian-Slate + Ouro + Ciano do app.
 */
@Composable
internal fun CockpitShiftAndWeatherRow(
    status: JourneyStatus,
    openJourney: JourneyEntity?,
    activeElapsedMillis: Long,
    totalPausedMillis: Long = openJourney?.totalPausedMillis ?: 0L,
    gpsKm: Double,
    manualKm: Double,
    radarState: RadarUiState,
    cityFallback: String,
    onEditManualKmClick: () -> Unit,
    onStartShiftClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onWeatherClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val isShiftRunning = status == JourneyStatus.ACTIVE || status == JourneyStatus.PAUSED
    val weather = radarState.weather
    val activeCity = weather?.cityLabel?.takeIf { it.isNotBlank() }
        ?: radarState.activeCity.takeIf { it.isNotBlank() }
        ?: cityFallback

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Esquerda: Controle do Turno
        Surface(
            modifier = Modifier
                .weight(0.64f)
                .fillMaxHeight()
                .clickable(onClick = onHistoryClick)
                .testTag("home_journey_card"),
            shape = RoundedCornerShape(20.dp),
            color = CardNavy,
            border = BorderStroke(
                1.dp,
                when (status) {
                    JourneyStatus.ACTIVE -> ProfitGreen.copy(alpha = 0.42f)
                    JourneyStatus.PAUSED -> RodaYellow.copy(alpha = 0.36f)
                    else -> Color(0xFF283747)
                }
            )
        ) {
            if (isShiftRunning) {
                val pillColor = if (status == JourneyStatus.ACTIVE) ProfitGreen else AlertAmber
                val pillLabel = if (status == JourneyStatus.ACTIVE) "ATIVO" else "PAUSADO"
                val startTimeText = openJourney?.let {
                    RodaTime.formatTimeOnly(it.startedAtMillis)
                } ?: "--:--"
                val totalKm = (gpsKm + manualKm).coerceAtLeast(gpsKm)
                val pausedMs = totalPausedMillis.coerceAtLeast(0L)
                val pauseLabel = if (pausedMs >= 60_000L) "Pausa ${formatPauseShort(pausedMs)}" else "Direto"
                val manualInteraction = remember { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF141E29), Color(0xFF0E151E))))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CONTROLE DO TURNO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp,
                                fontSize = 9.5.sp
                            ),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = pillColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(Modifier.size(5.dp).background(pillColor, CircleShape))
                                Text(
                                    text = pillLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 8.5.sp
                                    ),
                                    color = pillColor
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Tempo de Turno
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            shape = RoundedCornerShape(13.dp),
                            color = Color(0xFF131D28),
                            border = BorderStroke(1.dp, Color(0xFF243444))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Tempo Ativo",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = TextMuted
                                )
                                Text(
                                    text = formatShiftClock(activeElapsedMillis),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp
                                    ),
                                    color = if (status == JourneyStatus.ACTIVE) ProfitGreen else AlertAmber,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$startTimeText • $pauseLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Distância Total
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            shape = RoundedCornerShape(13.dp),
                            color = Color(0xFF131D28),
                            border = BorderStroke(1.dp, Color(0xFF243444))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SatelliteAlt,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Distância",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = TextMuted
                                )
                                Text(
                                    text = "%.1f km".format(Locale("pt", "BR"), totalKm),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp
                                    ),
                                    color = KpiCyan,
                                    maxLines = 1
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF2B2313),
                                    border = BorderStroke(0.8.dp, RodaYellow.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .tactilePress(manualInteraction, 0.92f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable(
                                            interactionSource = manualInteraction,
                                            indication = null,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onEditManualKmClick()
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "+%.1f".format(Locale("pt", "BR"), manualKm),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = RodaYellow,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Ajustar KM manual",
                                            tint = RodaYellow,
                                            modifier = Modifier.size(9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val startInteraction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF141E29), Color(0xFF0E151E))))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "CONTROLE DO TURNO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp,
                                fontSize = 9.5.sp
                            ),
                            color = TextMuted
                        )
                        Text(
                            text = "Pronto para rodar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Rastreie km e tempo via GPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 2
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = RodaYellow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .tactilePress(startInteraction, 0.94f)
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = startInteraction,
                                indication = null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onStartShiftClick()
                                }
                            )
                            .testTag("start_journey_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = MidnightBg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Iniciar Turno",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MidnightBg
                            )
                        }
                    }
                }
            }
        }

        // Direita: Previsão do Tempo Compacta
        val weatherInteraction = remember { MutableInteractionSource() }
        val (iconVec, iconColor) = weather?.let { weatherIconFor(it.currentCondition) }
            ?: (Icons.Filled.WbCloudy to RodaYellow)
        val rainProb = weather?.rainDemandInsight?.peakProbabilityPct
            ?: weather?.next24Hours?.firstOrNull()?.precipitationProbabilityPct
            ?: 0

        Surface(
            modifier = Modifier
                .weight(0.36f)
                .fillMaxHeight()
                .tactilePress(weatherInteraction, 0.95f)
                .clip(RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = weatherInteraction,
                    indication = null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onWeatherClick()
                    }
                )
                .testTag("home_weather_card"),
            shape = RoundedCornerShape(20.dp),
            color = CardNavy,
            border = BorderStroke(
                1.dp,
                Brush.verticalGradient(
                    listOf(KpiCyan.copy(alpha = 0.42f), BorderNavy)
                )
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF152230), Color(0xFF0E151E))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "TEMPO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            fontSize = 9.5.sp
                        ),
                        color = TextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF1B2A38),
                        border = BorderStroke(0.6.dp, BorderNavy)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = KpiCyan,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = activeCity.substringBefore(" -").take(11),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (radarState.isLoadingWeather && weather == null) {
                    CircularProgressIndicator(
                        color = KpiCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = iconVec,
                            contentDescription = "Condição do tempo",
                            tint = iconColor,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = weather?.let { "${it.currentTempC.roundToInt()}°C" } ?: "--°C",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = weather?.currentDescription ?: "Ver clima",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = KpiCyan.copy(alpha = 0.14f),
                    border = BorderStroke(0.7.dp, KpiCyan.copy(alpha = 0.38f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WaterDrop,
                            contentDescription = null,
                            tint = KpiCyan,
                            modifier = Modifier.size(9.dp)
                        )
                        Text(
                            text = "Chuva: $rainProb%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = KpiCyan,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tela dedicada de `Previsão do Tempo` aberta ao tocar no card do tempo no Início,
 * exibindo dados reais de [WeatherForecastReport] com visual Obsidian-Slate.
 */
@Composable
internal fun HomeWeatherForecastDialog(
    radarState: RadarUiState,
    cityFallback: String,
    onRefresh: () -> Unit,
    onOpenFullRadar: () -> Unit,
    onDismiss: () -> Unit
) {
    val weather = radarState.weather
    val activeCity = weather?.cityLabel?.takeIf { it.isNotBlank() }
        ?: radarState.activeCity.takeIf { it.isNotBlank() }
        ?: cityFallback

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MidnightBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("home_weather_detail_dialog")
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = CardNavy,
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("weather_dialog_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar ao Início",
                            tint = TextPrimary
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Previsão do Tempo",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = KpiCyan, modifier = Modifier.size(12.dp))
                        Text(activeCity, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = CardNavy,
                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.55f))
                ) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(48.dp).testTag("weather_dialog_refresh")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Atualizar previsão",
                            tint = RodaYellow
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (weather == null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CardNavy,
                            border = BorderStroke(1.dp, BorderNavy),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (radarState.isLoadingWeather) {
                                    CircularProgressIndicator(color = RodaYellow)
                                    Text("Buscando previsão ao vivo...", color = TextSecondary)
                                } else {
                                    Icon(Icons.Filled.Cloud, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
                                    Text(
                                        text = radarState.weatherError ?: "Previsão ainda não carregada. Toque em atualizar.",
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val (heroIcon, heroColor) = weatherIconFor(weather.currentCondition)
                    val rainNowPct = weather.rainDemandInsight.peakProbabilityPct

                    // Hero Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = CardNavy,
                            border = BorderStroke(
                                1.1.dp,
                                Brush.horizontalGradient(listOf(RodaYellow.copy(alpha = 0.65f), KpiCyan.copy(alpha = 0.45f)))
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(Brush.verticalGradient(listOf(Color(0xFF1A2734), CardNavy)))
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Icon(
                                        imageVector = heroIcon,
                                        contentDescription = null,
                                        tint = heroColor,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "${weather.currentTempC.roundToInt()}°C",
                                            style = MaterialTheme.typography.displayMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 42.sp
                                            ),
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Sensação térmica: ${weather.apparentTempC.roundToInt()}°C",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RodaYellow
                                        )
                                    }
                                }

                                Text(
                                    text = weather.currentDescription,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )

                                val favorColor = if (weather.rainDemandInsight.hasUpcomingRain) AlertAmber else ProfitGreen
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = favorColor.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, favorColor.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = if (weather.rainDemandInsight.hasUpcomingRain) {
                                            "Chuva prevista • demanda pode subir"
                                        } else {
                                            "Condições favoráveis para rodar"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = favorColor,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WeatherMetricChip(Icons.Filled.WaterDrop, "Chuva: $rainNowPct%", KpiCyan, Modifier.weight(1f))
                                    WeatherMetricChip(Icons.Filled.Cloud, "Umidade: ${weather.humidityPct}%", KpiCyan, Modifier.weight(1f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WeatherMetricChip(Icons.Filled.Air, "Vento: ${weather.windSpeedKmh.roundToInt()} km/h", TextSecondary, Modifier.weight(1f))
                                    WeatherMetricChip(
                                        Icons.Filled.WaterDrop,
                                        "Volume: %.1f mm".format(Locale("pt", "BR"), weather.currentRainMm),
                                        RodaYellow,
                                        Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Impacto Operacional
                    item {
                        val impactColor = when (weather.rainDemandInsight.impactLevel) {
                            DemandImpactLevel.ALTA -> RodaYellow
                            DemandImpactLevel.MODERADA -> AlertAmber
                            DemandImpactLevel.NORMAL -> ProfitGreen
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = CardNavy,
                            border = BorderStroke(1.dp, BorderNavy),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = impactColor, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "IMPACTO OPERACIONAL DO TEMPO",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.6.sp
                                        ),
                                        color = TextSecondary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = impactColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, impactColor.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = weather.rainDemandInsight.headline,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = impactColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Text(
                                    text = weather.rainDemandInsight.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    // Previsão por Hora
                    if (weather.next24Hours.isNotEmpty()) {
                        item {
                            Text(
                                text = "PREVISÃO POR HORA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.7.sp
                                ),
                                color = TextSecondary
                            )
                        }
                        item {
                            val peakProb = weather.next24Hours.maxOfOrNull { it.precipitationProbabilityPct } ?: 0
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(weather.next24Hours.take(12)) { _, slot ->
                                    val isPeak = peakProb >= 40 && slot.precipitationProbabilityPct == peakProb
                                    val (sIcon, sColor) = weatherIconFor(slot.condition)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isPeak) Color(0xFF281D16) else CardNavy,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isPeak) AlertAmber.copy(alpha = 0.8f) else BorderNavy
                                        ),
                                        modifier = Modifier.width(68.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(slot.hourLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                            Icon(sIcon, contentDescription = null, tint = sColor, modifier = Modifier.size(20.dp))
                                            Text(
                                                text = "${slot.temperatureC.roundToInt()}°C",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.ExtraBold
                                                ),
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = "${slot.precipitationProbabilityPct}%",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (isPeak) AlertAmber else KpiCyan
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Próximos 7 dias
                    if (weather.dailyForecast.isNotEmpty()) {
                        item {
                            Text(
                                text = "PRÓXIMOS 7 DIAS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.7.sp
                                ),
                                color = TextSecondary
                            )
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CardNavy,
                                border = BorderStroke(1.dp, BorderNavy),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    weather.dailyForecast.forEachIndexed { idx, day ->
                                        val (dIcon, dColor) = weatherIconFor(day.condition)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(dIcon, contentDescription = null, tint = dColor, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = day.dayLabel,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                color = TextPrimary,
                                                modifier = Modifier.width(74.dp),
                                                maxLines = 1
                                            )
                                            Text(
                                                text = day.summary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${day.maxTempC.roundToInt()}° / ${day.minTempC.roundToInt()}°",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = "${day.maxRainProbPct}%",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (day.maxRainProbPct >= 50) KpiCyan else TextMuted,
                                                modifier = Modifier.width(34.dp),
                                                textAlign = TextAlign.End
                                            )
                                        }
                                        if (idx < weather.dailyForecast.lastIndex) {
                                            HorizontalDivider(color = BorderNavy.copy(alpha = 0.5f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardNavyElevated,
                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onDismiss() }
                        .testTag("weather_dialog_back_home")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            tint = RodaYellow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Voltar ao Painel",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = KpiCyan.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, KpiCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onOpenFullRadar()
                        }
                        .testTag("weather_dialog_open_radar")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Eventos",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = KpiCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherMetricChip(
    icon: ImageVector,
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = CardNavyElevated,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
