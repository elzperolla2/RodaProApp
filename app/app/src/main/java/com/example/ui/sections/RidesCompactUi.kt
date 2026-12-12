package com.example.ui.sections

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Traffic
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.components.platformBadgeColor
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

private val CompactCard = Color(0xFF131A2E)
private val CompactDivider = Color(0xFF1E293B)
private val TextSlate = Color(0xFF94A3B8)
private val CompactGreen = Color(0xFF10B981)
private val CompactAmber = Color(0xFFF59E0B)
private val CompactRed = Color(0xFFEF4444)

@Composable
internal fun RidesCompactHeader(
    totalDetected: Int,
    totalGrossBrl: Double,
    baseline: SmartRideBaseline?,
    onReaderClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = RodaYellow.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.35f))
        ) {
            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.DirectionsCar,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Corridas",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "$totalDetected ofertas detectadas",
                fontSize = 12.sp,
                color = TextSlate
            )
            if (baseline != null) {
                Text(
                    // Sem prefixo "R$ " no segundo valor: em tela estreita a
                    // linha inteira caía no "…" antes de mostrar o /h.
                    text = "Média ${baseline.sampleSize}: ${brlPlain(baseline.avgPerKm)}/km • " +
                        brlPlain(baseline.avgPerHour).removePrefix("R$ ") + "/h",
                    fontSize = 9.sp,
                    color = TextSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onReaderClick, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = Icons.Filled.Traffic,
                contentDescription = "Ler oferta / simulador",
                tint = TextMuted,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = RodaFormatters.brl(totalGrossBrl),
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ProfitGreen
        )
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
            .height(46.dp)
            .background(CompactCard, RoundedCornerShape(50))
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
            modifier = Modifier.weight(1f).testTag("rides_tab_tocadas")
        )
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (selected) RodaYellow else Color.Transparent,
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MidnightBg else TextSlate,
            maxLines = 1
        )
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
    val grade = metrics.grade
    val accent = compactGradeColor(grade)
    val perKm = metrics.perKm.takeIf { it > 0.0 }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "ride-arrow"
    )
    val narrow = LocalConfiguration.current.screenWidthDp < 420
    val gap = if (narrow) 4.dp else 8.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick)
            .testTag("ride_item_${ride.id}"),
        shape = RoundedCornerShape(14.dp),
        color = CompactCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.88f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            PlatformMiniBadge(
                platform = platform,
                width = if (narrow) 54.dp else 76.dp,
                fontSize = if (narrow) 8.sp else 10.sp,
                compactLabel = narrow
            )
            Text(
                text = RodaFormatters.brl(ride.grossAmount),
                fontSize = if (narrow) 13.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = RodaFormatters.timeOnly(ride.timestampMillis),
                fontSize = if (narrow) 9.sp else 12.sp,
                color = TextSlate,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = perKmLabel(perKm),
                fontSize = if (narrow) 11.sp else 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = if (narrow) 64.dp else 110.dp)
            )
            VerdictPill(grade = grade, accent = accent, compact = narrow, score = metrics.score)
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = TextSlate,
                modifier = Modifier
                    .size(if (narrow) 15.dp else 18.dp)
                    .graphicsLayer { rotationZ = arrowRotation }
            )
        }
    }
}

@Composable
private fun PlatformMiniBadge(
    platform: RidePlatform,
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp = 84.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 10.sp,
    compactLabel: Boolean = false
) {
    val accent = platformBadgeColor(platform)
    val textColor = when (platform) {
        RidePlatform.UBER -> TextPrimary
        RidePlatform.NINE_NINE -> RodaYellow
        RidePlatform.OUTRA -> TextSecondary
        else -> accent
    }
    Surface(
        modifier = modifier
            .width(width)
            .height(28.dp),
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.20f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compactLabel) 3.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val packageName = PlatformCatalog.forPlatform(platform)?.packageName
            val logo = remember(packageName) { PlatformLogoCache.bitmapFor(packageName) }
            if (logo != null) {
                Image(
                    bitmap = logo.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(13.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.DirectionsCar,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                // Em tela estreita o monograma (RC, iD, U6) garante que o
                // valor da corrida tenha espaço: "RápidoC." truncava o card
                // inteiro e o R$ sumia.
                text = if (compactLabel) monogramOf(platform) else shortPlatformName(platform),
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun monogramOf(platform: RidePlatform): String = when (platform) {
    RidePlatform.UBER -> "Uber"
    RidePlatform.NINE_NINE -> "99"
    RidePlatform.INDRIVE -> "iD"
    RidePlatform.LAMOVE -> "LM"
    RidePlatform.RAPIDOC -> "RC"
    RidePlatform.URBAN66 -> "U6"
    RidePlatform.URBANO -> "Urb"
    RidePlatform.WAZE -> "Wz"
    RidePlatform.PARTICULAR -> "Part"
    RidePlatform.OUTRA -> "Outra"
}

@Composable
private fun VerdictPill(
    grade: SemaphoreGrade,
    accent: Color,
    compact: Boolean = false,
    score: Int = 0
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent
    ) {
        Text(
            // No card da lista "EXCELENTE 96" comia ~90dp e o valor da
            // corrida sumia. Rótulo curto só na linha compacta; o card
            // expandido continua com o nome completo da categoria.
            text = if (score > 0) {
                "${if (compact) rowGradeLabel(grade) else gradeShortLabel(grade)} $score"
            } else {
                if (compact) rowGradeLabel(grade) else gradeShortLabel(grade)
            },
            fontSize = if (compact) 8.sp else 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            modifier = Modifier.padding(
                horizontal = if (compact) 5.dp else 8.dp,
                vertical = 3.dp
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun rowGradeLabel(grade: SemaphoreGrade): String = when (grade) {
    SemaphoreGrade.EXTRAORDINARIA -> "EXTRA"
    SemaphoreGrade.OTIMA -> "EXC."
    SemaphoreGrade.BOA -> "BOA"
    SemaphoreGrade.MEDIA -> "MÉDIA"
    SemaphoreGrade.RUIM -> "RUIM"
    SemaphoreGrade.CATASTROFE -> "PÉSS."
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
    val accent = compactGradeColor(grade)
    val risk = runCatching { NeighborhoodRisk.valueOf(ride.destinationRisk) }
        .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
    val totalKm = metrics.totalKm
    val perKm = metrics.perKm
    val totalMinutes = metrics.totalMinutes
    val perHour = metrics.perHour
    val perMin = metrics.perMinute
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
    val narrow = LocalConfiguration.current.screenWidthDp < 420

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CompactCard,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = BorderNavy) }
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlatformMiniBadge(
                    platform = platform,
                    width = if (narrow) 68.dp else 84.dp,
                    fontSize = if (narrow) 9.sp else 10.sp
                )
                Text(
                    text = RodaFormatters.timeOnly(ride.timestampMillis),
                    fontSize = if (narrow) 10.sp else 12.sp,
                    color = TextSlate
                )
                DetailVerdictPill(grade = grade, accent = accent)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar",
                        tint = TextSlate,
                        modifier = Modifier.size(18.dp)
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
                        color = TextPrimary
                    )
                    Text(
                        text = "Lucro líq.: ${RodaFormatters.brl(ride.estimatedNetProfitBrl)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ProfitGreen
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
                    text = metrics.reason.ifBlank {
                        "${gradeShortLabel(grade)}: ${RodaFormatters.brl(ride.estimatedNetProfitBrl)} de lucro estimado."
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            metrics.baseline?.let { base ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightBg
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Média das últimas ${base.sampleSize} corridas",
                                fontSize = 9.sp,
                                color = TextSlate
                            )
                            Text(
                                text = "${brlPlain(base.avgPerKm)}/km • ${brlPlain(base.avgPerHour)}/h",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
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
                                fontSize = 9.sp,
                                color = TextSlate,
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
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Text(
                                text = "${signedPercent(metrics.relativePerKm)} km • " +
                                    "${signedPercent(metrics.relativePerHour)} h",
                                fontSize = 9.sp,
                                color = TextSlate
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RouteLine(
                        dotColor = ProfitGreen,
                        label = "Embarque:",
                        address = origin,
                        mapQuery = originMapQuery
                    )
                    RouteLine(
                        dotColor = AlertRed,
                        label = "Destino:",
                        address = destination,
                        mapQuery = destinationMapQuery
                    )
                    HorizontalDivider(color = CompactDivider)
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
                            modifier = Modifier.widthIn(min = 104.dp)
                        ) {
                            Text(
                                text = "Classificar >",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (ride.destinationNeighborhood.isNotBlank()) RodaYellow else TextMuted,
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
                    .height(52.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { openFullRoute(context, originMapQuery.orEmpty(), destinationMapQuery.orEmpty()) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CompactDivider),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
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
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (touched) ProfitGreen else RodaYellow,
                        contentColor = MidnightBg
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
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Apagar registro",
                    fontSize = 11.sp,
                    color = TextSlate
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun DetailVerdictPill(grade: SemaphoreGrade, accent: Color) {
    val label = when (grade) {
        SemaphoreGrade.EXTRAORDINARIA -> "EXTRAORDINÁRIA"
        SemaphoreGrade.OTIMA -> "EXCELENTE • COMPENSA"
        SemaphoreGrade.BOA -> "BOA • COMPENSA"
        SemaphoreGrade.MEDIA -> "MÉDIA • ATENÇÃO"
        SemaphoreGrade.RUIM -> "RUIM"
        SemaphoreGrade.CATASTROFE -> "PÉSSIMA"
    }
    Surface(shape = RoundedCornerShape(50), color = accent) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1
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
        color = MidnightBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 9.sp,
                color = TextSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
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
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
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
                            .clickable { openAddressOnMap(context, mapQuery) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = "Abrir " + label.removeSuffix(":").lowercase() + " no Maps",
                            tint = ProfitGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Text(
                    text = address,
                    fontSize = 12.sp,
                    color = TextPrimary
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
        containerColor = CompactCard,
        title = {
            Text(
                text = "Classificar bairro",
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Como você classifica ${ride.destinationNeighborhood.ifBlank { "este bairro" }}?",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                listOf(
                    NeighborhoodRisk.BOM,
                    NeighborhoodRisk.MEDIO,
                    NeighborhoodRisk.RUIM
                ).forEach { risk ->
                    OutlinedButton(
                        onClick = { onSelect(risk) },
                        modifier = Modifier.fillMaxWidth(),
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
                Text("Cancelar", color = TextSlate)
            }
        }
    )
}

private fun platformOf(raw: String): RidePlatform {
    runCatching { RidePlatform.valueOf(raw) }.getOrNull()?.let { return it }
    RidePlatform.entries.firstOrNull { it.displayName.equals(raw, ignoreCase = true) }?.let { return it }
    return RidePlatform.OUTRA
}

private fun shortPlatformName(platform: RidePlatform): String = when (platform) {
    RidePlatform.UBER -> "Uber"
    RidePlatform.NINE_NINE -> "99"
    RidePlatform.RAPIDOC -> "RápidoC."
    RidePlatform.URBANO -> "Urbano"
    RidePlatform.INDRIVE -> "InDrive"
    RidePlatform.URBAN66 -> "Urban66"
    RidePlatform.LAMOVE -> "La Move"
    RidePlatform.WAZE -> "Waze"
    RidePlatform.PARTICULAR -> "Particular"
    RidePlatform.OUTRA -> "Outra"
}

private fun gradeShortLabel(grade: SemaphoreGrade): String = when (grade) {
    SemaphoreGrade.EXTRAORDINARIA -> "EXTRA"
    SemaphoreGrade.OTIMA -> "EXCELENTE"
    SemaphoreGrade.BOA -> "BOA"
    SemaphoreGrade.MEDIA -> "MÉDIA"
    SemaphoreGrade.RUIM -> "RUIM"
    SemaphoreGrade.CATASTROFE -> "PÉSSIMA"
}

private fun compactGradeColor(grade: SemaphoreGrade): Color = when (grade) {
    SemaphoreGrade.EXTRAORDINARIA -> Color(0xFF22D3EE)
    SemaphoreGrade.OTIMA, SemaphoreGrade.BOA -> CompactGreen
    SemaphoreGrade.MEDIA -> CompactAmber
    SemaphoreGrade.RUIM, SemaphoreGrade.CATASTROFE -> CompactRed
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

private fun brlPlain(value: Double): String =
    String.format(Locale("pt", "BR"), "R$ %.2f", value).replace('.', ',')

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
