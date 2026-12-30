package com.example.ui.sections

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.network.DailyWeatherSlot
import com.example.core.network.DemandImpactLevel
import com.example.core.network.HourlyWeatherSlot
import com.example.core.network.LocalEventNewsItem
import com.example.core.network.WeatherAndEventsService
import com.example.core.network.WeatherConditionType
import com.example.core.network.WeatherForecastReport
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.RodaScreenHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RadarUiState(
    val activeCity: String = "Ji-Paraná - RO",
    val detectedAddress: String = "",
    val isDetectingGps: Boolean = false,
    val isLoadingWeather: Boolean = false,
    val isLoadingEvents: Boolean = false,
    val isFilteringEventsWithAi: Boolean = false,
    val aiEventFilterEnabled: Boolean = true,
    val aiEventsHeadline: String? = null,
    val aiEventsRemovedCount: Int = 0,
    val aiEventsFilterError: String? = null,
    val weather: WeatherForecastReport? = null,
    val weatherError: String? = null,
    val rawEvents: List<LocalEventNewsItem> = emptyList(),
    val events: List<LocalEventNewsItem> = emptyList(),
    val eventsError: String? = null
)

private enum class RadarSubFilter(val label: String) {
    CLIMA_PRINCIPAL("Clima & Tudo"),
    SO_CLIMA("Só Chuva/Clima"),
    EVENTOS_IA("Eventos IA")
}

@Composable
fun WeatherEventsScreen(
    radarState: RadarUiState,
    onRefreshRadar: () -> Unit,
    onDetectGpsLocation: () -> Unit,
    onSelectManualCity: (String) -> Unit,
    onToggleAiEventFilter: (Boolean) -> Unit = {},
    onReRunAiEventFilter: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedFilter by rememberSaveable { mutableStateOf(RadarSubFilter.CLIMA_PRINCIPAL) }
    var showCityDialog by remember { mutableStateOf(false) }
    val currentClockLabel = remember {
        com.example.core.time.RodaTime.formatTimeOnly(System.currentTimeMillis())
    }
    val currentHourInt = remember {
        com.example.core.time.RodaTime.hourOfDay(System.currentTimeMillis())
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onDetectGpsLocation()
        }
    }

    LaunchedEffect(radarState.activeCity) {
        if (radarState.weather == null && !radarState.isLoadingWeather) {
            onRefreshRadar()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("radar_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho unificado com ação circular 48dp
        item {
            RodaScreenHeader(
                title = "Clima & Eventos",
                subtitle = "Agora $currentClockLabel • Horários + filtro IA",
                icon = Icons.Filled.Thunderstorm,
                iconTint = Color(0xFF38BDF8),
                trailingContent = {
                    Surface(
                        shape = CircleShape,
                        color = CardNavy,
                        border = BorderStroke(1.dp, BorderNavy)
                    ) {
                        IconButton(
                            onClick = onRefreshRadar,
                            modifier = Modifier.size(48.dp).testTag("radar_refresh_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Atualizar clima e eventos", tint = RodaYellow)
                        }
                    }
                }
            )
        }

        // Filtros segmentados simétricos (weight 1f : 1f : 1f)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NightNavy,
                border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("radar_filter_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RadarSubFilter.entries.forEach { tab ->
                        val selected = selectedFilter == tab
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) RodaPurple else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedFilter = tab }
                                .testTag("radar_filter_${tab.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    ),
                                    color = if (selected) TextPrimary else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // BLOCO PRINCIPAL 1: CLIMA & CHUVA A PARTIR DO HORÁRIO ATUAL
        if (selectedFilter == RadarSubFilter.CLIMA_PRINCIPAL || selectedFilter == RadarSubFilter.SO_CLIMA) {
            if (radarState.isLoadingWeather && radarState.weather == null) {
                item {
                    RodaNorteCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color(0xFF38BDF8), strokeWidth = 2.dp)
                            Text("Detectando clima e chuva a partir de $currentClockLabel para ${radarState.activeCity}...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            } else if (radarState.weatherError != null && radarState.weather == null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AlertRedContainer,
                        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = radarState.weatherError,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            radarState.weather?.let { report ->
                // Reordena a partir da hora atual detectada no aparelho (1º Agora -> Próxima hora -> Seguintes)
                val chronologicalSlots = alignSlotsFromCurrentHour(report.next24Hours, currentHourInt)

                // Hero Principal: Clima Atual + Alerta Estratégico de Chuva
                item {
                    WeatherHeroAndRainAlertCard(
                        report = report,
                        currentClockLabel = currentClockLabel
                    )
                }

                // Linha do Tempo Organizada por Horário (Agora -> +1h -> +2h -> ...)
                if (chronologicalSlots.isNotEmpty()) {
                    item {
                        RodaNorteCard(modifier = Modifier.testTag("radar_chronological_timeline_card")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "LINHA DO TEMPO • A PARTIR DAS ${chronologicalSlots.first().hourLabel}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color(0xFF38BDF8)
                                    )
                                    Text(
                                        text = "Sequência exata das próximas horas para antecipar chuva",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            // Destaque imediato: Agora + Próximas 4 horas em lista limpa vertical
                            chronologicalSlots.take(5).forEachIndexed { idx, slot ->
                                ChronologicalHourRow(
                                    slot = slot,
                                    isCurrentHour = idx == 0,
                                    isNextHour = idx == 1
                                )
                                if (idx < minOf(4, chronologicalSlots.lastIndex)) {
                                    HorizontalDivider(
                                        color = BorderNavy.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }

                            if (chronologicalSlots.size > 5) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "HORAS SEGUINTES (24H)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.testTag("radar_hourly_forecast_row")
                                ) {
                                    itemsIndexed(chronologicalSlots.drop(5), key = { _, it -> it.isoTime }) { _, slot ->
                                        HourlyWeatherPill(slot = slot)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Barra Compacta de Região Foco GPS + Filtros Rápidos
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("radar_region_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("REGIÃO FOCO DO MOTORISTA", style = MaterialTheme.typography.labelSmall, color = Color(0xFF38BDF8))
                            Text(
                                text = radarState.activeCity,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            if (radarState.detectedAddress.isNotBlank()) {
                                Text(
                                    text = "GPS: ${radarState.detectedAddress}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (SystemPermissionsHelper.hasLocationPermission(context)) {
                                    onDetectGpsLocation()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            enabled = !radarState.isDetectingGps,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("radar_detect_gps_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
                        ) {
                            if (radarState.isDetectingGps) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MidnightBg, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Localizando...", style = MaterialTheme.typography.labelMedium)
                            } else {
                                Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Puxar via GPS", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        OutlinedButton(
                            onClick = { showCityDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("radar_change_city_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RodaPurpleBorder)
                        ) {
                            Icon(Icons.Filled.EditLocationAlt, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Trocar Cidade", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }
        }

        // Próximos 3 dias (compacto)
        if ((selectedFilter == RadarSubFilter.CLIMA_PRINCIPAL || selectedFilter == RadarSubFilter.SO_CLIMA) &&
            radarState.weather != null && radarState.weather.dailyForecast.isNotEmpty()
        ) {
            item {
                RodaNorteCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                        Text("PRÓXIMOS 3 DIAS", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    radarState.weather.dailyForecast.forEachIndexed { idx, day ->
                        DailyForecastRow(day = day)
                        if (idx < radarState.weather.dailyForecast.lastIndex) {
                            HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }

        // BLOCO 2: EVENTOS, SHOWS & ALERTAS FILTRADOS PELA IA DO GOOGLE (GEMINI)
        if (selectedFilter == RadarSubFilter.CLIMA_PRINCIPAL || selectedFilter == RadarSubFilter.EVENTOS_IA) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Event, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(20.dp))
                            Column {
                                Text(
                                    text = "Eventos Úteis ao Motorista",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Filtro IA Google • remove notícias sem demanda de corrida",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }

                        FilterChip(
                            selected = radarState.aiEventFilterEnabled,
                            onClick = { onToggleAiEventFilter(!radarState.aiEventFilterEnabled) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (radarState.aiEventFilterEnabled) Icons.Filled.AutoAwesome else Icons.Filled.FilterAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (radarState.aiEventFilterEnabled) "Filtro IA" else "Todos",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("radar_ai_filter_toggle"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaYellow,
                                selectedLabelColor = MidnightBg,
                                selectedLeadingIconColor = MidnightBg,
                                containerColor = CardNavy,
                                labelColor = TextSecondary
                            )
                        )
                    }

                    // Banner de status do Filtro IA (Gemini)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = RodaPurpleSubtle.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().testTag("radar_ai_filter_banner")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = when {
                                            radarState.isFilteringEventsWithAi -> "IA analisando quais eventos geram corridas..."
                                            !radarState.aiEventFilterEnabled -> "Exibindo todas as notícias brutas (${radarState.rawEvents.size})"
                                            radarState.aiEventsRemovedCount > 0 ->
                                                "IA manteve ${radarState.events.size} úteis • descartou ${radarState.aiEventsRemovedCount} irrelevantes"
                                            else -> "Curadoria IA ativa para ${radarState.activeCity}"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                }
                                if (radarState.isFilteringEventsWithAi) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = RodaYellow, strokeWidth = 2.dp)
                                } else {
                                    TextButton(
                                        onClick = onReRunAiEventFilter,
                                        modifier = Modifier.testTag("radar_rerun_ai_filter")
                                    ) {
                                        Text("Refiltrar", color = RodaYellow, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            radarState.aiEventsHeadline?.takeIf { it.isNotBlank() }?.let { headline ->
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }

                            radarState.aiEventsFilterError?.takeIf { it.isNotBlank() }?.let { err ->
                                val friendly = if (
                                    err.contains("app check", ignoreCase = true) ||
                                    err.contains("token", ignoreCase = true)
                                ) {
                                    "Curadoria IA indisponível neste aparelho. Eventos exibidos sem o filtro de IA."
                                } else {
                                    "Curadoria IA indisponível no momento. Eventos exibidos sem o filtro de IA."
                                }
                                Text(
                                    text = friendly,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AlertAmber
                                )
                            }
                        }
                    }
                }
            }

            val displayedEvents = if (radarState.aiEventFilterEnabled) {
                radarState.events
            } else {
                radarState.rawEvents.ifEmpty { radarState.events }
            }

            if (radarState.isLoadingEvents && displayedEvents.isEmpty()) {
                item {
                    RodaNorteCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = RodaYellow, strokeWidth = 2.dp)
                            Text("Buscando shows, feiras e eventos em ${radarState.activeCity}...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            } else if (displayedEvents.isEmpty()) {
                item {
                    RodaNorteCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.Newspaper, contentDescription = null, tint = TextMuted)
                            Column {
                                Text(
                                    text = if (radarState.aiEventFilterEnabled && radarState.rawEvents.isNotEmpty()) {
                                        "A IA descartou as notícias atuais por não gerarem demanda de corrida."
                                    } else {
                                        "Nenhum evento recente encontrado para ${radarState.activeCity}."
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = radarState.eventsError ?: "Você pode desativar o chip 'Filtro IA' acima para ver todas as notícias brutas ou atualizar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            } else {
                items(displayedEvents, key = { it.id }) { eventItem ->
                    LocalEventNewsCard(
                        item = eventItem,
                        onOpenLink = { url ->
                            if (url.startsWith("http")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    if (showCityDialog) {
        SelectCityDialog(
            currentCity = radarState.activeCity,
            onConfirm = { city ->
                showCityDialog = false
                onSelectManualCity(city)
            },
            onDismiss = { showCityDialog = false }
        )
    }
}

/**
 * Ordena os slots horários a partir da hora exata atual do relógio do aparelho
 * (ex: se agora são 14h, o primeiro item é 14:00, depois 15:00, 16:00...).
 */
internal fun alignSlotsFromCurrentHour(
    slots: List<HourlyWeatherSlot>,
    currentHourOfDay: Int
): List<HourlyWeatherSlot> {
    if (slots.isEmpty()) return emptyList()
    val startIdx = slots.indexOfFirst { slot ->
        val slotHour = slot.hourLabel.substringBefore(":").toIntOrNull()
        slotHour != null && slotHour >= currentHourOfDay
    }
    return if (startIdx > 0) slots.drop(startIdx) else slots
}

@Composable
private fun ChronologicalHourRow(
    slot: HourlyWeatherSlot,
    isCurrentHour: Boolean,
    isNextHour: Boolean
) {
    val badgeColor = when {
        slot.isRainWindow -> Color(0xFF38BDF8)
        isCurrentHour -> RodaYellow
        else -> TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isCurrentHour) RodaPurpleSubtle.copy(alpha = 0.45f) else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isCurrentHour) RodaYellow else MidnightBg,
                border = BorderStroke(1.dp, if (isCurrentHour) RodaYellow else BorderNavy)
            ) {
                Text(
                    text = when {
                        isCurrentHour -> "AGORA ${slot.hourLabel}"
                        isNextHour -> "PRÓX. ${slot.hourLabel}"
                        else -> slot.hourLabel
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (isCurrentHour) MidnightBg else TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Icon(
                imageVector = weatherIconFor(slot.condition),
                contentDescription = null,
                tint = weatherTintFor(slot.condition),
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = WeatherAndEventsService.formatTemp(slot.temperatureC),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = if (slot.isRainWindow) "Chuva • Demanda alta" else "Tempo firme",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (slot.isRainWindow) Color(0xFF38BDF8) else TextMuted
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = badgeColor, modifier = Modifier.size(13.dp))
                Text(
                    text = "${slot.precipitationProbabilityPct}%",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = badgeColor
                )
            }
            if (slot.precipitationMm > 0.0) {
                Text(
                    text = "${"%.1f".format(slot.precipitationMm)} mm",
                    style = MaterialTheme.typography.labelSmall,
                    color = RodaYellow
                )
            }
        }
    }
}

@Composable
private fun WeatherHeroAndRainAlertCard(
    report: WeatherForecastReport,
    currentClockLabel: String
) {
    val insight = report.rainDemandInsight
    val alertAccent = when (insight.impactLevel) {
        DemandImpactLevel.ALTA -> RodaYellow
        DemandImpactLevel.MODERADA -> Color(0xFF38BDF8)
        DemandImpactLevel.NORMAL -> ProfitGreen
    }
    val alertBg = when (insight.impactLevel) {
        DemandImpactLevel.ALTA -> AlertAmberContainer
        DemandImpactLevel.MODERADA -> Color(0xFF0F2940)
        DemandImpactLevel.NORMAL -> ProfitGreenContainer
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("radar_weather_hero_card")
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(Color(0xFF132248), CardNavy)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF38BDF8).copy(alpha = 0.18f),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = weatherIconFor(report.currentCondition),
                                contentDescription = report.currentDescription,
                                tint = weatherTintFor(report.currentCondition),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "${report.cityLabel} • $currentClockLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF38BDF8)
                        )
                        Text(
                            text = WeatherAndEventsService.formatTemp(report.currentTempC),
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "${report.currentDescription} • Sensação ${WeatherAndEventsService.formatTemp(report.apparentTempC)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                        Text("${report.humidityPct}%", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Air, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                        Text("${report.windSpeedKmh.toInt()} km/h", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }

            // Alerta estratégico de Demanda por Chuva
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = alertBg,
                border = BorderStroke(1.dp, alertAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().testTag("radar_rain_demand_alert")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = insight.headline,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = alertAccent,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            text = insight.impactLevel.label,
                            dotColor = alertAccent,
                            containerColor = MidnightBg.copy(alpha = 0.7f),
                            textColor = alertAccent
                        )
                    }
                    Text(
                        text = insight.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyWeatherPill(slot: HourlyWeatherSlot) {
    val borderColor = if (slot.isRainWindow) Color(0xFF38BDF8) else BorderNavy
    val bgColor = if (slot.isRainWindow) Color(0xFF102A45) else MidnightBg

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.width(74.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(slot.hourLabel, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
            Icon(
                imageVector = weatherIconFor(slot.condition),
                contentDescription = null,
                tint = weatherTintFor(slot.condition),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = WeatherAndEventsService.formatTemp(slot.temperatureC),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            Text(
                text = "${slot.precipitationProbabilityPct}%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (slot.isRainWindow) Color(0xFF38BDF8) else TextMuted
            )
            if (slot.precipitationMm > 0.0) {
                Text(
                    text = "${"%.1f".format(slot.precipitationMm)}mm",
                    style = MaterialTheme.typography.labelSmall,
                    color = RodaYellow
                )
            }
        }
    }
}

@Composable
private fun DailyForecastRow(day: DailyWeatherSlot) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = weatherIconFor(day.condition),
                contentDescription = null,
                tint = weatherTintFor(day.condition),
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(day.dayLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                Text(day.summary, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                Text("${day.maxRainProbPct}%", style = MaterialTheme.typography.labelMedium, color = Color(0xFF38BDF8))
            }
            Text(
                text = "${day.minTempC.toInt()}° / ${day.maxTempC.toInt()}°",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun LocalEventNewsCard(
    item: LocalEventNewsItem,
    onOpenLink: (String) -> Unit
) {
    val impactColor = when (item.demandImpact) {
        DemandImpactLevel.ALTA -> RodaYellow
        DemandImpactLevel.MODERADA -> Color(0xFF38BDF8)
        DemandImpactLevel.NORMAL -> TextSecondary
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(
            1.dp,
            if (item.aiVerifiedUseful) RodaYellow.copy(alpha = 0.55f)
            else if (item.demandImpact == DemandImpactLevel.ALTA) RodaYellow.copy(alpha = 0.4f)
            else BorderNavy
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onOpenLink(item.url) }
            .testTag("radar_event_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(8.dp), color = RodaPurpleSubtle) {
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RodaPurple,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (item.aiVerifiedUseful) {
                        Surface(shape = RoundedCornerShape(8.dp), color = RodaYellow.copy(alpha = 0.2f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(11.dp))
                                Text("IA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = RodaYellow)
                            }
                        }
                    }
                }
                StatusPill(
                    text = item.demandImpact.label,
                    dotColor = impactColor,
                    containerColor = MidnightBg,
                    textColor = impactColor
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )

            // Dica prática gerada pela IA especificamente para o motorista
            item.aiDriverTip?.takeIf { it.isNotBlank() }?.let { tip ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RodaPurpleSubtle.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("radar_event_ai_tip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(14.dp))
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = TextPrimary
                        )
                    }
                }
            }

            item.detectedTimeHint?.let { hint ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ProfitGreenContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(14.dp))
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ProfitGreen
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.source} • ${item.publishedLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Abrir notícia do evento",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectCityDialog(
    currentCity: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var cityInput by remember { mutableStateOf(currentCity) }
    val quickCities = listOf(
        "Ji-Paraná - RO",
        "Porto Velho - RO",
        "Cacoal - RO",
        "Ariquemes - RO",
        "Vilhena - RO"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Definir Cidade / Região Foco", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "A cidade escolhida foca tanto a previsão do tempo e eventos quanto as buscas da Calculadora de Rotas A→B.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text("Cidade - UF") },
                    placeholder = { Text("Ex.: Ji-Paraná - RO") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("radar_city_dialog_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = BorderNavy,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Text("Atalhos Rondônia:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickCities) { suggestion ->
                        FilterChip(
                            selected = cityInput.equals(suggestion, ignoreCase = true),
                            onClick = { cityInput = suggestion },
                            label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(cityInput.trim()) },
                enabled = cityInput.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
            ) {
                Text("Aplicar Região")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}

private fun weatherIconFor(type: WeatherConditionType): ImageVector = when (type) {
    WeatherConditionType.CLEAR -> Icons.Filled.WbSunny
    WeatherConditionType.PARTLY_CLOUDY -> Icons.Filled.WbCloudy
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> Icons.Filled.Cloud
    WeatherConditionType.DRIZZLE, WeatherConditionType.RAIN, WeatherConditionType.HEAVY_RAIN -> Icons.Filled.WaterDrop
    WeatherConditionType.THUNDERSTORM -> Icons.Filled.Thunderstorm
}

private fun weatherTintFor(type: WeatherConditionType): Color = when (type) {
    WeatherConditionType.CLEAR -> RodaYellow
    WeatherConditionType.PARTLY_CLOUDY -> Color(0xFFFDE047)
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> TextSecondary
    WeatherConditionType.DRIZZLE, WeatherConditionType.RAIN -> Color(0xFF38BDF8)
    WeatherConditionType.HEAVY_RAIN -> Color(0xFF60A5FA)
    WeatherConditionType.THUNDERSTORM -> AlertAmber
}
