package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ai.MapsHotspotSuggestion
import com.example.core.location.GoogleMapsIntentHelper
import com.example.domain.financial.DriverHeatmapAnalyticsEngine
import com.example.domain.financial.DriverHeatmapReport
import com.example.domain.financial.HeatmapMetricMode
import com.example.domain.financial.HeatmapPeriodFilter
import com.example.domain.financial.HourlySlotPerformance
import com.example.domain.financial.NeighborhoodHeatStat
import com.example.ui.components.AiAnalyticsUiState
import com.example.ui.components.AiDriverInsightsCard
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.neighborhoodRiskColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val ThermalEmpty = Color(0xFF141B38)
private val ThermalCold = Color(0xFF0EA5E9)
private val ThermalWarm = Color(0xFFF59E0B)
private val ThermalHot = Color(0xFFF97316)
private val ThermalPeak = Color(0xFF10F5A0)
private val MapsSurfaceTop = Color(0xFF151E46)
private val MapsSurfaceBottom = Color(0xFF0B1028)

@Composable
fun DriverHeatmapAnalyticsContent(
    report: DriverHeatmapReport,
    onSelectPeriod: (HeatmapPeriodFilter) -> Unit,
    onSelectMetricMode: (HeatmapMetricMode) -> Unit,
    aiState: AiAnalyticsUiState? = null,
    onGenerateAiInsights: (() -> Unit)? = null,
    driverCityLabel: String = "Ji-Paraná, RO",
    mapsHotspotsState: MapsHotspotsUiState = MapsHotspotsUiState(),
    onDiscoverMapsHotspots: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedCell by remember(report.period, report.metricMode) {
        mutableStateOf(
            report.matrix.flatten()
                .filter { it.ridesCount > 0 }
                .maxByOrNull { it.intensity }
        )
    }

    val peakCell = remember(report.matrix) {
        report.matrix.flatten()
            .filter { it.ridesCount > 0 }
            .maxByOrNull { it.intensity }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("driver_heatmap_section"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1) Spotlight "Zona de Ouro" com atalho direto para abrir no Google Maps
        if (peakCell != null || report.bestNeighborhoods.isNotEmpty() || report.complexStats.bestPlatformLabel != null) {
            val bestNb = report.bestNeighborhoods.firstOrNull()?.name
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CardNavy,
                border = BorderStroke(1.2.dp, RodaYellow.copy(alpha = 0.65f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("heatmap_golden_opportunity_card")
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF2B2259), Color(0xFF161E44), MapsSurfaceBottom)
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = RodaYellow.copy(alpha = 0.2f),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = RodaYellow,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "ZONA DE OURO DETECTADA",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = RodaYellow,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ThermalPeak.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ThermalPeak.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    GoogleMapsIntentHelper.openPlaceInGoogleMaps(
                                        context = context,
                                        placeQuery = bestNb ?: "Centro",
                                        cityContext = driverCityLabel
                                    )
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Filled.Navigation, contentDescription = null, tint = ThermalPeak, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "Ir no Maps",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ThermalPeak
                                )
                            }
                        }
                    }

                    val bestWindow = peakCell?.let {
                        "${DriverHeatmapAnalyticsEngine.DAY_FULL_LABELS[it.dayIndex]} • ${DriverHeatmapAnalyticsEngine.SLOT_LONG_LABELS[it.slotIndex]}"
                    } ?: report.bestTimeSlots.firstOrNull()?.slotLabel ?: "Em formação"
                    val bestApp = report.complexStats.bestPlatformLabel ?: "Todos apps"
                    Text(
                        text = "$bestWindow  •  ${bestNb ?: "Diversos bairros"}  •  $bestApp",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeatmapPillStat(
                            label = "Pico R$/h",
                            value = peakCell?.let { RodaFormatters.brl(it.avgPerHourBrl) } ?: "--",
                            color = ThermalPeak,
                            modifier = Modifier.weight(1f)
                        )
                        HeatmapPillStat(
                            label = "Pico R$/km",
                            value = peakCell?.let { RodaFormatters.brl(it.avgPerKmBrl) } ?: "--",
                            color = ThermalCold,
                            modifier = Modifier.weight(1f)
                        )
                        HeatmapPillStat(
                            label = "Corridas",
                            value = "${peakCell?.ridesCount ?: 0}",
                            color = RodaYellow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2) Card Principal do Mapa de Calor Térmico (Visual Plasma de Alto Contraste)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MapsSurfaceBottom,
            border = BorderStroke(1.dp, Color(0xFF28346A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(MapsSurfaceTop, MapsSurfaceBottom)))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ThermalHot.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, ThermalHot.copy(alpha = 0.5f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = ThermalHot,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mapa de Calor do Motorista",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "${report.complexStats.analyzedRidesCount} corridas analisadas • $driverCityLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Filtros de Período
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HeatmapPeriodFilter.entries.forEach { period ->
                        val active = report.period == period
                        FilterChip(
                            selected = active,
                            onClick = { onSelectPeriod(period) },
                            label = {
                                Text(
                                    period.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("heatmap_period_${period.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaYellow,
                                selectedLabelColor = MidnightBg,
                                containerColor = MidnightBg,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Filtros de Métrica
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HeatmapMetricMode.entries.forEach { mode ->
                        val active = report.metricMode == mode
                        FilterChip(
                            selected = active,
                            onClick = { onSelectMetricMode(mode) },
                            label = {
                                Text(
                                    mode.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("heatmap_metric_${mode.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ThermalCold,
                                selectedLabelColor = MidnightBg,
                                containerColor = MidnightBg,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Cabeçalho de faixas horárias (00h..20h)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(36.dp))
                    DriverHeatmapAnalyticsEngine.SLOT_LABELS.forEach { slot ->
                        Text(
                            text = slot,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Matriz 7x6 térmica vibrante
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.matrix.forEach { row ->
                        val dayShort = row.firstOrNull()?.dayShort.orEmpty()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = dayShort,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = TextPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.width(31.dp)
                            )
                            row.forEach { cell ->
                                val isSelected = selectedCell?.dayIndex == cell.dayIndex &&
                                    selectedCell?.slotIndex == cell.slotIndex
                                val hasData = cell.ridesCount > 0
                                val bgColor = vividThermalColor(cell.intensity, hasData)
                                val borderColor = when {
                                    isSelected -> Color.White
                                    hasData && cell.intensity >= 0.8f -> ThermalPeak
                                    hasData -> bgColor.copy(alpha = 0.9f)
                                    else -> Color(0xFF232D58)
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(bgColor)
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = borderColor,
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                        .clickable { selectedCell = cell },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (hasData) {
                                        Text(
                                            text = "${cell.ridesCount}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (cell.intensity >= 0.45f) MidnightBg else Color.White
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF33417A))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Barra de legenda térmica contínua (Frio -> Morno -> Quente -> Fervendo)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ThermalEmpty, ThermalCold, ThermalWarm, ThermalHot, ThermalPeak)
                                )
                            )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Sem dados", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = TextMuted)
                        Text("Frio", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = ThermalCold)
                        Text("Morno", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = ThermalWarm)
                        Text("Quente", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = ThermalHot)
                        Text("Fervendo", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), fontSize = 10.sp, color = ThermalPeak)
                    }
                }

                // Detalhe da célula selecionada
                selectedCell?.let { cell ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MidnightBg,
                        border = BorderStroke(1.dp, ThermalCold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("heatmap_selected_cell_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${DriverHeatmapAnalyticsEngine.DAY_FULL_LABELS[cell.dayIndex]} • ${DriverHeatmapAnalyticsEngine.SLOT_LONG_LABELS[cell.slotIndex]}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = RodaYellow
                            )
                            if (cell.ridesCount == 0) {
                                Text(
                                    text = "Nenhuma corrida registrada nessa faixa no período selecionado. Toque em qualquer bloco colorido acima para detalhar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    HeatmapMiniStat("Corridas", "${cell.ridesCount}", TextPrimary)
                                    HeatmapMiniStat("Lucro", RodaFormatters.brl(cell.totalNetProfitBrl), ThermalPeak)
                                    HeatmapMiniStat("R$/km", RodaFormatters.brl(cell.avgPerKmBrl), ThermalCold)
                                    HeatmapMiniStat("R$/hora", RodaFormatters.brl(cell.avgPerHourBrl), RodaYellow)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3) Explorador de Pontos Quentes no Google Maps (com IA Gemini + abertura 1 toque no Maps)
        GoogleMapsHotspotsCard(
            cityLabel = driverCityLabel,
            state = mapsHotspotsState,
            onDiscoverClick = onDiscoverMapsHotspots,
            onOpenMapsQuery = { query ->
                GoogleMapsIntentHelper.openPlaceInGoogleMaps(
                    context = context,
                    placeQuery = query,
                    cityContext = driverCityLabel
                )
            }
        )

        // 4) Melhores Horários vs Horários Fracos
        RodaNorteCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AccessTime, contentDescription = null, tint = ThermalCold, modifier = Modifier.size(18.dp))
                Text(
                    text = "Melhores e Piores Horários",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (report.bestTimeSlots.isEmpty()) {
                Text(
                    text = "Registre suas corridas (com data e hora) para descobrir automaticamente os horários de ouro e os horários fracos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                Text("HORÁRIOS MAIS LUCRATIVOS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = ThermalPeak)
                Spacer(modifier = Modifier.height(6.dp))
                report.bestTimeSlots.forEach { slot ->
                    TimeSlotPerformanceRow(slot = slot, positive = true)
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (report.worstTimeSlots.isNotEmpty()) {
                    HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 6.dp))
                    Text("HORÁRIOS COM MENOR RETORNO", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AlertAmber)
                    Spacer(modifier = Modifier.height(6.dp))
                    report.worstTimeSlots.forEach { slot ->
                        TimeSlotPerformanceRow(slot = slot, positive = false)
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }

        // 5) Ranking de Bairros com botão 1 toque "Google Maps"
        RodaNorteCard(modifier = Modifier.testTag("heatmap_neighborhoods_card")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = ThermalPeak, modifier = Modifier.size(18.dp))
                Text(
                    text = "Ranking de Bairros (Melhores × Piores)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (report.bestNeighborhoods.isEmpty()) {
                Text(
                    text = "Ao registrar ou capturar corridas com origem/destino, o app cruza lucro/km e nível de risco para ranquear seus melhores e piores bairros.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.ThumbUp, contentDescription = null, tint = ThermalPeak, modifier = Modifier.size(15.dp))
                    Text("MELHORES BAIRROS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = ThermalPeak)
                }
                Spacer(modifier = Modifier.height(6.dp))
                report.bestNeighborhoods.forEach { nb ->
                    NeighborhoodHeatRow(
                        stat = nb,
                        highlightGood = true,
                        onOpenInMaps = {
                            GoogleMapsIntentHelper.openPlaceInGoogleMaps(
                                context = context,
                                placeQuery = nb.name,
                                cityContext = driverCityLabel
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (report.worstNeighborhoods.isNotEmpty()) {
                    HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.ThumbDown, contentDescription = null, tint = AlertRed, modifier = Modifier.size(15.dp))
                        Text("PIORES BAIRROS / ATENÇÃO", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AlertRed)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    report.worstNeighborhoods.forEach { nb ->
                        NeighborhoodHeatRow(
                            stat = nb,
                            highlightGood = false,
                            onOpenInMaps = {
                                GoogleMapsIntentHelper.openPlaceInGoogleMaps(
                                    context = context,
                                    placeQuery = nb.name,
                                    cityContext = driverCityLabel
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }

        // 6) Estatísticas Avançadas do Motorista
        val stats = report.complexStats
        RodaNorteCard(modifier = Modifier.testTag("complex_driver_stats_card")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Insights, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(18.dp))
                Text(
                    text = "Estatísticas Avançadas do Motorista",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComplexStatBox(
                    title = "Ticket Médio",
                    value = if (stats.analyzedRidesCount > 0) RodaFormatters.brl(stats.avgTicketBrl) else "--",
                    accent = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                ComplexStatBox(
                    title = "Lucro/Corrida",
                    value = if (stats.analyzedRidesCount > 0) RodaFormatters.brl(stats.avgNetProfitPerRideBrl) else "--",
                    accent = ThermalPeak,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComplexStatBox(
                    title = "Dist. / Tempo Méd.",
                    value = if (stats.analyzedRidesCount > 0) {
                        "${RodaFormatters.km(stats.avgDistanceKm)} • ${stats.avgDurationMin.toInt()}min"
                    } else "--",
                    accent = ThermalCold,
                    modifier = Modifier.weight(1f)
                )
                ComplexStatBox(
                    title = "Taxa Aceitação",
                    value = stats.acceptanceRatePct?.let { "${"%.0f".format(it)}%" } ?: "--",
                    accent = RodaYellow,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComplexStatBox(
                    title = "Melhor Dia",
                    value = stats.bestWeekdayLabel?.let { "$it (${RodaFormatters.brl(stats.bestWeekdayProfitBrl)})" } ?: "--",
                    accent = RodaYellow,
                    modifier = Modifier.weight(1f)
                )
                ComplexStatBox(
                    title = "Melhor App (R$/km)",
                    value = if (stats.bestPlatformLabel != null && stats.bestPlatformPerKmBrl != null) {
                        "${stats.bestPlatformLabel} (${RodaFormatters.brl(stats.bestPlatformPerKmBrl)})"
                    } else "--",
                    accent = ThermalPeak,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (aiState != null && onGenerateAiInsights != null) {
            AiDriverInsightsCard(
                aiState = aiState,
                onGenerateInsights = onGenerateAiInsights
            )
        }
    }
}

@Composable
private fun GoogleMapsHotspotsCard(
    cityLabel: String,
    state: MapsHotspotsUiState,
    onDiscoverClick: (() -> Unit)?,
    onOpenMapsQuery: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MapsSurfaceBottom,
        border = BorderStroke(1.2.dp, ThermalCold.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("heatmap_google_maps_card")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF102446), MapsSurfaceBottom)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ThermalCold.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, ThermalCold.copy(alpha = 0.5f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Map,
                            contentDescription = null,
                            tint = ThermalCold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Google Maps • Zonas Quentes (IA)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Polos de alta demanda em $cityLabel com rota em 1 toque",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            if (onDiscoverClick != null) {
                Button(
                    onClick = onDiscoverClick,
                    enabled = !state.isLoading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ThermalCold,
                        contentColor = MidnightBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("heatmap_discover_maps_button")
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MidnightBg
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mapeando zonas quentes com IA...", fontWeight = FontWeight.ExtraBold)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.report == null) "Buscar Pontos Quentes no Google Maps" else "Atualizar Pontos Quentes agora",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            state.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AlertRedContainer,
                    border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFF96A8),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            val report = state.report
            if (report != null) {
                if (report.summary.isNotBlank()) {
                    Text(
                        text = report.summary,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = RodaYellow
                    )
                }
                report.hotspots.forEach { hotspot ->
                    MapsHotspotItemCard(
                        hotspot = hotspot,
                        onOpenMaps = { onOpenMapsQuery(hotspot.mapsSearchQuery.ifBlank { hotspot.name }) }
                    )
                }
            } else if (!state.isLoading) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightBg.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMapsQuery("Centro comercial e rodoviária") }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Explore, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Abrir mapa de $cityLabel direto no Google Maps",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.Filled.Navigation, contentDescription = "Abrir Google Maps", tint = ThermalCold, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MapsHotspotItemCard(
    hotspot: MapsHotspotSuggestion,
    onOpenMaps: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, ThermalPeak.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hotspot.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${hotspot.neighborhood} • ${hotspot.peakWindow}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RodaYellow
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ThermalPeak.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, ThermalPeak.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "QUENTE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = ThermalPeak,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = hotspot.demandReason,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ThermalCold.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, ThermalCold.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenMaps() }
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Navigation, contentDescription = null, tint = ThermalCold, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Abrir no Google Maps",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ThermalCold
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeSlotPerformanceRow(
    slot: HourlySlotPerformance,
    positive: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, if (positive) ThermalPeak.copy(alpha = 0.4f) else AlertAmber.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.slotLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = "${slot.ridesCount} corridas • ${RodaFormatters.brl(slot.avgPerKmBrl)}/km",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${RodaFormatters.brl(slot.avgPerHourBrl)}/h",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (positive) ThermalPeak else AlertAmber
                )
                Text(
                    text = RodaFormatters.brl(slot.totalProfitBrl),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun NeighborhoodHeatRow(
    stat: NeighborhoodHeatStat,
    highlightGood: Boolean,
    onOpenInMaps: () -> Unit
) {
    val riskColor = neighborhoodRiskColor(stat.riskLevel)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, if (highlightGood) ThermalPeak.copy(alpha = 0.4f) else AlertRed.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${stat.ridesCount} corridas • ${stat.riskLevel.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = riskColor
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ThermalCold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ThermalCold.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenInMaps() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Navigation, contentDescription = "Abrir bairro no Maps", tint = ThermalCold, modifier = Modifier.size(12.dp))
                            Text("Maps", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = ThermalCold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (highlightGood) ProfitGreenContainer else AlertRedContainer
                    ) {
                        Text(
                            text = "${stat.heatScore}/100",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (highlightGood) ThermalPeak else AlertRed,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Média: ${RodaFormatters.brl(stat.avgPerKmBrl)}/km", style = MaterialTheme.typography.labelSmall, color = ThermalCold)
                Text("${RodaFormatters.brl(stat.avgPerHourBrl)}/h", style = MaterialTheme.typography.labelSmall, color = RodaYellow)
                Text("Lucro: ${RodaFormatters.brl(stat.totalProfitBrl)}", style = MaterialTheme.typography.labelSmall, color = ThermalPeak)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(BorderNavy)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((stat.heatScore / 100f).coerceIn(0.08f, 1f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                if (highlightGood) listOf(ThermalCold, ThermalPeak) else listOf(ThermalWarm, AlertRed)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun HeatmapPillStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                ),
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeatmapMiniStat(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = color)
    }
}

@Composable
private fun ComplexStatBox(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun vividThermalColor(intensity: Float, hasData: Boolean): Color {
    if (!hasData || intensity <= 0f) return ThermalEmpty
    return when {
        intensity < 0.25f -> ThermalCold.copy(alpha = 0.65f)
        intensity < 0.50f -> ThermalCold
        intensity < 0.72f -> ThermalWarm
        intensity < 0.88f -> ThermalHot
        else -> ThermalPeak
    }
}
