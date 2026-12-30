package com.example.ui.sections

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.network.PlatformIconCache
import com.example.core.network.PlatformLogoCache
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SmartRideAdvisor
import com.example.domain.rides.SmartRideBaseline
import com.example.ui.components.RodaFormatters
import com.example.ui.components.neighborhoodRiskColor
import com.example.ui.components.PlatformMonogramBadge
import java.util.Locale

/**
 * Paleta LOCAL da tela Corridas (especificação do Eliezer). Não é o tema
 * global do app: vale só aqui e na cor da barra de navegação inferior.
 */
internal object RidesPalette {
    val Background = Color(0xFF0B0A14)
    val Card = Color(0xFF151422)
    val Yellow = Color(0xFFF4D014)
    val Purple = Color(0xFF241C40)
    val Green = Color(0xFF17C964)
    val GreenBright = Color(0xFF1BD160)
    val NavBackground = Color(0xFF0E0D18)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFF9A97AD)
    val OnYellow = Color(0xFF141005)
    val Divider = Color(0xFF262238)
}

@Composable
internal fun RidesCompactHeader(
    totalDetected: Int,
    acceptedCount: Int,
    totalGrossBrl: Double,
    baseline: SmartRideBaseline?,
    onReaderClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = RidesPalette.Yellow
            ) {
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsCar,
                        contentDescription = null,
                        tint = RidesPalette.OnYellow,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Corridas",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = RidesPalette.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$totalDetected ofertas • $acceptedCount aceitas",
                    fontSize = 12.sp,
                    color = RidesPalette.TextMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = brlNoBreak(totalGrossBrl),
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = RidesPalette.GreenBright,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(8.dp))
            // Botão de filtros/ajustes da especificação: mantém a função atual
            // (leitor de oferta / simulador), sem inventar filtro novo.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = onReaderClick)
                    .testTag("rides_reader_button")
                    .semantics { contentDescription = "Ler oferta ou simular corrida" },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = RidesPalette.Purple,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = RidesPalette.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
        if (baseline != null) {
            // Linha própria alinhada ao título: na coluna estreita ao lado do
            // total o "R$/h" caía no corte.
            Text(
                text = "Média ${baseline.sampleSize}: ${brlPlain(baseline.avgPerKm)}/km • " +
                    "${brlPlain(baseline.avgPerHour)}/h",
                fontSize = 11.5.sp,
                color = RidesPalette.TextMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 48.dp, top = 3.dp)
            )
        }
    }
}

@Composable
internal fun RidesSegmentedControl(
    acceptedCount: Int,
    touchedCount: Int,
    acceptedSelected: Boolean,
    onAcceptedClick: () -> Unit,
    onTouchedClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(RidesPalette.Purple, RoundedCornerShape(50))
            .padding(4.dp)
    ) {
        SegmentTab(
            label = "Aceitas ($acceptedCount)",
            selected = acceptedSelected,
            onClick = onAcceptedClick,
            modifier = Modifier.weight(1f).testTag("rides_tab_registradas")
        )
        SegmentTab(
            label = "Tocadas ($touchedCount)",
            selected = !acceptedSelected,
            onClick = onTouchedClick,
            showBotChip = true,
            modifier = Modifier.weight(1f).testTag("rides_tab_tocadas")
        )
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBotChip: Boolean = false
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) RidesPalette.Yellow else Color.Transparent,
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // O rótulo trunca antes do selo BOT, que fica dentro da aba.
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) RidesPalette.OnYellow else RidesPalette.TextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (showBotChip) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .height(26.dp)
                        .background(RidesPalette.Green, RoundedCornerShape(50))
                        .padding(horizontal = 8.dp)
                        .clearAndSetSemantics {
                            contentDescription = "Robô monitorando as ofertas tocadas"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "BOT",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RidesPalette.OnYellow,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun RideCompactRow(
    ride: RideEntity,
    expanded: Boolean,
    config: RideEvaluationConfig,
    baseline: SmartRideBaseline?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val platform = platformOf(ride.platform)
    val metrics = remember(ride, config, baseline) {
        SmartRideAdvisor.metrics(ride, config, baseline)
    }
    val display = RideDisplayGrade.from(metrics.grade)
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "ride-arrow"
    )
    val description = "Corrida ${platform.displayName}, ${RodaFormatters.brl(ride.grossAmount)}, " +
        "às ${RodaFormatters.timeOnly(ride.timestampMillis)}, " +
        "${perKmLabel(metrics.perKm.takeIf { it > 0.0 })} e ${perHourLabel(metrics.perHour)}, " +
        "classificação ${display.label}" +
        (if (metrics.score > 0) ", nota ${metrics.score}" else "") +
        ". Toque para ver detalhes."

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clickable(onClick = onClick)
            .testTag("ride_item_${ride.id}")
            .semantics(mergeDescendants = true) { contentDescription = description },
        shape = RoundedCornerShape(16.dp),
        color = RidesPalette.Card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Barra lateral na cor da classificação.
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(display.color)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlatformLogoCircle(platform = platform, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = brlNoBreak(ride.grossAmount),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = RidesPalette.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = RodaFormatters.timeOnly(ride.timestampMillis),
                            fontSize = 12.sp,
                            color = RidesPalette.TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${perKmLabel(metrics.perKm.takeIf { it > 0.0 })} • " +
                            perHourLabel(metrics.perHour),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = display.color,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                RideGradeBadge(display = display, score = metrics.score)
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = RidesPalette.TextMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = arrowRotation }
                )
            }
        }
    }
}

/**
 * Badge uniforme de classificação: mesma largura/altura mínimas, fonte e
 * raio para RUIM/MÉDIA/BOA/TOP (cabe "MÉDIA 100" sem truncar); cresce com
 * fonte ampliada em vez de cortar o texto.
 */
@Composable
internal fun RideGradeBadge(
    display: RideDisplayGrade,
    score: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .widthIn(min = 82.dp)
            .heightIn(min = 26.dp)
            .background(display.color, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = display.badgeText(score),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = display.onColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Logo circular da plataforma, nesta ordem:
 * 1. ícone oficial do app instalado, pelo package da spec do catálogo
 *    remoto (PlatformIconCache, com respiro p/ adaptive icon não cortar);
 * 2. logo cadastrada no painel (PlatformLogoCache);
 * 3. monograma colorido (offline / sem spec).
 *
 * OUTRA e PARTICULAR nunca usam spec: não têm plataforma própria no
 * catálogo, e pegar a spec de outra plataforma exibiria a logo errada —
 * sem spec exata, monograma. Nenhum package é embutido no app.
 */
@Composable
internal fun PlatformLogoCircle(
    platform: RidePlatform,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    // false quando o nome já é anunciado ao lado (detalhes da corrida),
    // para o leitor de tela não repetir a plataforma.
    announcePlatform: Boolean = true
) {
    val context = LocalContext.current
    val spec = if (platform == RidePlatform.OUTRA || platform == RidePlatform.PARTICULAR) {
        null
    } else {
        PlatformCatalog.forPlatform(platform)
    }
    val packageName = spec?.packageName
    // (bitmap, é ícone oficial?) — o oficial já traz respiro e entra com
    // Fit; a logo do painel preenche o círculo com Crop, como antes.
    val logo = remember(packageName) {
        PlatformIconCache.bitmapFor(context, packageName)?.let { it to true }
            ?: PlatformLogoCache.bitmapFor(packageName)?.let { it to false }
    }
    val description = if (announcePlatform) "Plataforma ${platform.displayName}" else null
    if (logo != null) {
        Image(
            bitmap = logo.first.asImageBitmap(),
            contentDescription = description,
            contentScale = if (logo.second) ContentScale.Fit else ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        // Monograma compartilhado único (mesmo mapa/cor do Robô e grupo 4).
        PlatformMonogramBadge(
            platform = platform,
            size = size,
            modifier = modifier,
            announcePlatform = announcePlatform
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RideDetailsBottomSheet(
    ride: RideEntity,
    config: RideEvaluationConfig,
    baseline: SmartRideBaseline?,
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
    onClassify: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val platform = platformOf(ride.platform)
    val metrics = remember(ride, config, baseline) {
        SmartRideAdvisor.metrics(ride, config, baseline)
    }
    val grade = metrics.grade
    val display = RideDisplayGrade.from(grade)
    val accent = display.color
    val risk = runCatching { NeighborhoodRisk.valueOf(ride.destinationRisk) }
        .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
    val totalKm = metrics.totalKm
    val perKm = metrics.perKm
    val totalMinutes = metrics.totalMinutes
    val netPerHour = if (totalMinutes > 0) {
        ride.estimatedNetProfitBrl / (totalMinutes / 60.0)
    } else {
        0.0
    }
    val touched = ride.rideState == RideRecordState.TOCADA.name
    val rawOrigin = cleanAddress(ride.originText)
        .takeUnless { isDistanceOnlyAddress(it) }
        .orEmpty()
    val originMapQuery = rawOrigin.takeIf { it.isNotBlank() }
    val origin = rawOrigin.ifBlank {
        ride.originNeighborhood.takeIf { it.isNotBlank() }?.let { "Bairro $it" }
            ?: if (ride.pickupDistanceKm > 0.0) {
                "Embarque a ${RodaFormatters.km(ride.pickupDistanceKm)} • endereço não exibido pela plataforma"
            } else {
                "Embarque não informado"
            }
    }
    val rawDestination = cleanAddress(ride.destinationText)
        .takeUnless { isDistanceOnlyAddress(it) }
        .orEmpty()
    val destinationMapQuery = rawDestination.takeIf { it.isNotBlank() }
    val destination = rawDestination.ifBlank {
        ride.destinationNeighborhood.takeIf { it.isNotBlank() }?.let { "Bairro $it" }
            ?: "Destino não exibido pela plataforma"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RidesPalette.Card,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = RidesPalette.TextMuted) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlatformLogoCircle(platform = platform, size = 40.dp, announcePlatform = false)
                Column {
                    Text(
                        text = platform.displayName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = RidesPalette.TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = RodaFormatters.timeOnly(ride.timestampMillis),
                        fontSize = 12.sp,
                        color = RidesPalette.TextMuted
                    )
                }
                DetailVerdictPill(display = display)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar detalhes da corrida",
                        tint = RidesPalette.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = perKmLabel(perKm),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = RodaFormatters.brl(ride.grossAmount),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = RidesPalette.TextPrimary
                    )
                    Text(
                        text = "Lucro líq.: ${RodaFormatters.brl(ride.estimatedNetProfitBrl)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RidesPalette.GreenBright
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCell(
                    label = "Embarque",
                    value = RodaFormatters.km(ride.pickupDistanceKm),
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "Viagem",
                    value = RodaFormatters.km(ride.distanceKm),
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "Total",
                    value = RodaFormatters.km(totalKm),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCell(
                    label = "Tempo total",
                    value = RodaFormatters.durationMinutes(totalMinutes),
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "Lucro / Hora",
                    value = "${brlPlain(netPerHour)}/h",
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "Pontuação",
                    value = "${metrics.score}/100",
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
            ) {
                Text(
                    text = displayClassificationReason(metrics.reason, grade).ifBlank {
                        "${display.label}: ${RodaFormatters.brl(ride.estimatedNetProfitBrl)} de lucro estimado."
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RidesPalette.TextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            metrics.baseline?.let { base ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = RidesPalette.Background
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Média de ${base.sampleSize} corridas · 30 dias",
                                fontSize = 10.sp,
                                color = RidesPalette.TextMuted
                            )
                            Text(
                                text = "${brlPlain(base.avgPerKm)}/km • ${brlPlain(base.avgPerHour)}/h",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = RidesPalette.TextPrimary
                            )
                            val reference = SmartRideAdvisor.referenceFor(
                                config = config,
                                baseline = base,
                                totalKm = metrics.totalKm
                            )
                            Text(
                                text = "Ref. ${RodaFormatters.km(metrics.totalKm)}: " +
                                    "${brlPlain(reference.first)}/km • " +
                                    "${brlPlain(reference.second)}/h",
                                fontSize = 10.sp,
                                color = RidesPalette.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = comparisonLabel(
                                    metrics.relativePerKm,
                                    metrics.relativePerHour
                                ),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Text(
                                text = "${signedPercent(metrics.relativePerKm)} km • " +
                                    "${signedPercent(metrics.relativePerHour)} h",
                                fontSize = 10.sp,
                                color = RidesPalette.TextMuted
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = RidesPalette.Background
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RouteLine(
                        dotColor = RidesPalette.Green,
                        label = "Embarque:",
                        address = origin,
                        mapQuery = originMapQuery
                    )
                    RouteLine(
                        dotColor = RideDisplayGrade.RUIM.color,
                        label = "Destino:",
                        address = destination,
                        mapQuery = destinationMapQuery
                    )
                    HorizontalDivider(color = RidesPalette.Divider)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val riskColor = neighborhoodRiskColor(risk)
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                            color = riskColor.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, riskColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "Bairro: ${ride.destinationNeighborhood.ifBlank { "Não identificado" }} • ${zoneLabel(risk)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = riskColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onClassify,
                            enabled = ride.destinationNeighborhood.isNotBlank(),
                            modifier = Modifier
                                .widthIn(min = 104.dp)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Classificar >",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (ride.destinationNeighborhood.isNotBlank()) {
                                    RidesPalette.Yellow
                                } else {
                                    RidesPalette.TextMuted
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { openFullRoute(context, originMapQuery.orEmpty(), destinationMapQuery.orEmpty()) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, RidesPalette.Purple),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = RidesPalette.TextPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.AltRoute,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rota completa", fontSize = 12.sp, maxLines = 1)
                }
                Button(
                    onClick = if (touched) onAccept else onDismiss,
                    modifier = Modifier
                        .weight(1.4f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (touched) RidesPalette.Green else RidesPalette.Yellow,
                        contentColor = RidesPalette.OnYellow
                    )
                ) {
                    Text(
                        text = if (touched) "Aceitar / Registrar Corrida" else "Corrida já registrada",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            TextButton(
                onClick = onDelete,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = RidesPalette.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Apagar registro",
                    fontSize = 11.sp,
                    color = RidesPalette.TextMuted
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun DetailVerdictPill(display: RideDisplayGrade) {
    val label = when (display) {
        RideDisplayGrade.TOP -> "TOP • COMPENSA"
        RideDisplayGrade.BOA -> "BOA • COMPENSA"
        RideDisplayGrade.MEDIA -> "MÉDIA • ATENÇÃO"
        RideDisplayGrade.RUIM -> "RUIM"
    }
    Box(
        modifier = Modifier
            .heightIn(min = 30.dp)
            .background(display.color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = display.onColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = RidesPalette.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = RidesPalette.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = RidesPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RouteLine(
    dotColor: Color,
    label: String,
    address: String,
    mapQuery: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 30.dp)
                .size(8.dp)
                .background(dotColor, RoundedCornerShape(50))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = dotColor
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (mapQuery != null) {
                    val context = LocalContext.current
                    // Alvo de toque de 48dp com ícone de 18dp: área confortável
                    // sem inflar o card visualmente.
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { openAddressOnMap(context, mapQuery) }
                            .semantics {
                                contentDescription =
                                    "Abrir " + label.removeSuffix(":").lowercase() + " no Maps"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = null,
                            tint = RidesPalette.Green,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Text(
                    text = address,
                    fontSize = 12.sp,
                    color = RidesPalette.TextPrimary
                )
            }
        }
    }
}

@Composable
internal fun NeighborhoodClassifyDialog(
    ride: RideEntity,
    onSelect: (NeighborhoodRisk) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RidesPalette.Card,
        title = {
            Text(
                text = "Classificar bairro",
                color = RidesPalette.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Como você classifica ${ride.destinationNeighborhood.ifBlank { "este bairro" }}?",
                    color = RidesPalette.TextMuted,
                    fontSize = 12.sp
                )
                listOf(
                    NeighborhoodRisk.BOM,
                    NeighborhoodRisk.MEDIO,
                    NeighborhoodRisk.RUIM
                ).forEach { risk ->
                    OutlinedButton(
                        onClick = { onSelect(risk) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, neighborhoodRiskColor(risk).copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = zoneLabel(risk),
                            color = neighborhoodRiskColor(risk),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = RidesPalette.TextMuted)
            }
        }
    )
}

private fun platformOf(raw: String): RidePlatform {
    runCatching { RidePlatform.valueOf(raw) }.getOrNull()?.let { return it }
    RidePlatform.entries.firstOrNull { it.displayName.equals(raw, ignoreCase = true) }?.let { return it }
    return RidePlatform.OUTRA
}

private fun zoneLabel(risk: NeighborhoodRisk): String = when (risk) {
    NeighborhoodRisk.BOM -> "Zona Boa"
    NeighborhoodRisk.MEDIO -> "Zona Média"
    NeighborhoodRisk.RUIM -> "Zona Ruim"
    NeighborhoodRisk.DESCONHECIDO -> "Zona Não Mapeada"
}

private fun comparisonLabel(relativeKm: Double?, relativeHour: Double?): String {
    if (relativeKm == null || relativeHour == null) return "Sem base"
    val average = (relativeKm + relativeHour) / 2.0
    return when {
        average >= 1.25 -> "MUITO ACIMA"
        average >= 1.00 -> "ACIMA DA MÉDIA"
        average >= 0.85 -> "ABAIXO DA MÉDIA"
        else -> "MUITO ABAIXO"
    }
}

private fun cleanAddress(value: String): String =
    value.replace(Regex("\\s+"), " ").trim()

private fun signedPercent(relative: Double?): String {
    if (relative == null) return "—"
    val percent = ((relative - 1.0) * 100.0).toInt()
    return if (percent >= 0) "+$percent%" else "$percent%"
}

private fun perKmLabel(perKm: Double?): String =
    if (perKm == null || perKm <= 0.0) "—/km" else "${brlPlain(perKm)}/km"

private fun perHourLabel(perHour: Double): String =
    if (perHour <= 0.0) "—/h" else "${brlPlain(perHour)}/h"

private fun brlPlain(value: Double): String =
    String.format(Locale("pt", "BR"), "R\$\u00A0%,.2f", value)

/** Valor principal/total sem quebra entre "R$" e o número (espaço fixo). */
private fun brlNoBreak(value: Double): String =
    RodaFormatters.brl(value).replace("R$ ", "R\$\u00A0")

private fun isDistanceOnlyAddress(value: String): Boolean {
    val text = value.trim()
    if (text.isEmpty()) return true
    return Regex(
        """^[\d.,]+\s*(km|m|metros?)\s*(\(\s*\d+\s*min(?:utos?)?\s*\))?$""",
        RegexOption.IGNORE_CASE
    ).matches(text)
}

private fun openAddressOnMap(context: Context, query: String) {
    val uri = Uri.parse(
        "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query.trim())
    )
    val maps = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(maps); true }.getOrDefault(false)) return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        )
    }
}

private fun openFullRoute(context: Context, origin: String, destination: String) {
    val dest = destination.trim()
    val pickup = origin.trim()
    if (dest.isBlank() && pickup.isBlank()) return
    val url = buildString {
        append("https://www.google.com/maps/dir/?api=1")
        if (dest.isBlank()) {
            // Sem desembarque conhecido: navega até o embarque.
            append("&destination=").append(Uri.encode(pickup))
        } else {
            // Sem origin: o Maps parte da localização atual do motorista.
            // O embarque entra como waypoint e o desembarque como destino.
            if (pickup.isNotBlank()) {
                append("&waypoints=").append(Uri.encode(pickup))
            }
            append("&destination=").append(Uri.encode(dest))
        }
        append("&travelmode=driving")
    }
    val uri = Uri.parse(url)
    val maps = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(maps); true }.getOrDefault(false)) return
    val web = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(web) }
}
