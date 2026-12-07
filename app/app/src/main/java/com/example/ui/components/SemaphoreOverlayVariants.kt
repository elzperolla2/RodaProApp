package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RidePlatform
import com.example.core.network.PlatformLogoCache
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.OverlaySlot
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationResult
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * MODELO 2: Completo Animado — Score /100, Potencial de Retorno, métricas com ícones e Origem → Destino
 */
@Composable
internal fun CompleteAnimatedOverlay(
    platform: RidePlatform,
    fareBrl: Double,
    pickupDistanceKm: Double,
    durationMinutes: Int,
    originText: String,
    destinationText: String,
    evaluation: RideEvaluationResult,
    config: RideEvaluationConfig,
    accent: Color,
    badgeBg: Color,
    pulseAlpha: Float,
    progress: Float,
    profitText: String,
    cardAlpha: Float,
    modifier: Modifier,
    onTapRegister: (() -> Unit)?,
    onDismiss: (() -> Unit)?
) {
    val destNeigh = evaluation.destinationNeighborhood
    val riskColor = neighborhoodRiskColor(destNeigh.risk)
    val tripDist = (evaluation.totalDistanceKm - pickupDistanceKm).coerceAtLeast(0.1)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = NightNavy.copy(alpha = cardAlpha),
        border = BorderStroke(1.8.dp, accent.copy(alpha = 0.85f)),
        tonalElevation = 10.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradeStatusPill(evaluation.semaphoreGrade, accent, badgeBg, pulseAlpha)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        HudVectorGlyph(RodaHudDrawables.star, RodaYellow, 14.dp)
                        Text(
                            text = "Rentabilidade: ${evaluation.rentabilityScore}/100",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (config.overlayShowPlatformLogo) PlatformChip(platform)
                    if (onDismiss != null) DismissIcon(onDismiss)
                }
            }

            // Motivo da cor direto no card ("MÉDIA: lucro abaixo do mínimo
            // por corrida"). Sem isso o motorista vê 88 laranja e não sabe
            // por quê.
            if (evaluation.classificationReason.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = evaluation.classificationReason,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accent.copy(alpha = 0.95f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Coluna 1: Valor + Lucro + Margem
                Column(modifier = Modifier.weight(1.05f)) {
                    Text(
                        text = RodaFormatters.brl(fareBrl),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp),
                        color = accent,
                        maxLines = 1
                    )
                    if (config.overlayShowProfit) {
                        Text(
                            text = "Lucro: $profitText",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (evaluation.estimatedNetProfitBrl >= 0.0) ProfitGreen else AlertRed,
                            maxLines = 1
                        )
                        Text(
                            text = "Margem: ${"%.0f".format(evaluation.profitMarginPercent)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                // Coluna 2: Telemetria detalhada com ícones gerados
                Column(
                    modifier = Modifier.weight(1.1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (config.overlayShowPerKm) {
                        IconMetricRow(RodaHudDrawables.fuel, "R$/km", "R$ ${"%.2f".format(evaluation.earningsPerKm).replace('.', ',')}", TextPrimary)
                    }
                    if (config.overlayShowPerHour) {
                        IconMetricRow(RodaHudDrawables.clock, "R$/h", if (evaluation.earningsPerHour > 0) "R$ ${"%.0f".format(evaluation.earningsPerHour)}" else "—", TextPrimary)
                    }
                    if (config.overlayShowPerMinute) {
                        IconMetricRow(RodaHudDrawables.clock, "R$/min", if (evaluation.earningsPerMinute > 0) "R$ ${"%.2f".format(evaluation.earningsPerMinute).replace('.', ',')}" else "—", TextPrimary)
                    }
                    IconMetricRow(RodaHudDrawables.car, "Embarque", "${"%.1f".format(pickupDistanceKm).replace('.', ',')} km", TextSecondary)
                    val durShort = if (durationMinutes > 0) "${durationMinutes}m" else "—"
                    IconMetricRow(RodaHudDrawables.clock, "Viagem", "${"%.1f".format(tripDist).replace('.', ',')}km ($durShort)", TextSecondary)
                }

                // Coluna 3: Destino + Potencial de Retorno
                Surface(
                    modifier = Modifier.weight(0.95f),
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, riskColor.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            HudVectorGlyph(RodaHudDrawables.pin, riskColor, 12.dp)
                            Text("Destino", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = riskColor)
                        }
                        Text(
                            text = destNeigh.name.ifBlank { destinationText.ifBlank { "Monitorado" } },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Retorno", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            ReturnPotentialBars(evaluation.returnPotentialLabel)
                            Text(
                                text = evaluation.returnPotentialLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = riskColor
                            )
                        }
                    }
                }
            }

            if (originText.isNotBlank() || destinationText.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderNavy)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        HudVectorGlyph(RodaHudDrawables.pin, RodaYellow, 13.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = listOf(originText, destinationText).filter { it.isNotBlank() }.joinToString(" → "),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ReturnPotentialBars(evaluation.returnPotentialLabel)
                }
            }

            if (config.overlayBottomSlots.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                OverlaySlotBoxesRow(
                    slots = config.overlayBottomSlots,
                    fareBrl = fareBrl,
                    durationMinutes = durationMinutes,
                    destinationText = destinationText,
                    evaluation = evaluation,
                    profitText = profitText,
                    accent = accent
                )
            }

            if (config.autoAcceptEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                RobotStatusRow(evaluation)
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(50)),
                color = accent,
                trackColor = BorderNavy
            )
            if (onTapRegister != null && config.registrationMode == OverlayRegistrationMode.TAP_TO_REGISTER) {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Toque no card para registrar", style = MaterialTheme.typography.labelSmall, color = RodaYellow)
            }
        }
    }
}

/**
 * MODELO 3: Premium Animado — Borda dourada luminosa + anel de rentabilidade 0–100 + retorno
 */
@Composable
internal fun PremiumAnimatedOverlay(
    platform: RidePlatform,
    fareBrl: Double,
    pickupDistanceKm: Double,
    durationMinutes: Int,
    destinationText: String,
    evaluation: RideEvaluationResult,
    config: RideEvaluationConfig,
    accent: Color,
    pulseAlpha: Float,
    progress: Float,
    profitText: String,
    cardAlpha: Float,
    modifier: Modifier,
    onDismiss: (() -> Unit)?
) {
    val goldBorder = if (
        evaluation.semaphoreGrade == SemaphoreGrade.OTIMA ||
        evaluation.semaphoreGrade == SemaphoreGrade.EXTRAORDINARIA
    ) {
        RodaYellow
    } else {
        accent
    }
    val scoreBadge = when {
        evaluation.rentabilityScore >= 92 -> "Extraordinária"
        evaluation.rentabilityScore >= 82 -> "Excelente"
        evaluation.rentabilityScore >= 67 -> "Boa"
        evaluation.rentabilityScore >= 48 -> "Moderada"
        else -> "Baixa"
    }
    val destLabel = evaluation.destinationNeighborhood.name.ifBlank { destinationText.ifBlank { "Monitorado" } }
    val tripDist = (evaluation.totalDistanceKm - pickupDistanceKm).coerceAtLeast(0.1)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MidnightBg.copy(alpha = cardAlpha),
        border = BorderStroke(2.dp, goldBorder.copy(alpha = 0.92f)),
        tonalElevation = 12.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            goldBorder.copy(alpha = 0.16f),
                            MidnightBg.copy(alpha = cardAlpha),
                            accent.copy(alpha = 0.10f)
                        )
                    )
                )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudVectorGlyph(RodaHudDrawables.crown, RodaYellow, 18.dp)
                        Text(
                            text = if (evaluation.rentabilityScore >= 75) "Alta Rentabilidade" else "Análise Premium",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (config.overlayShowPlatformLogo) PlatformChip(platform)
                        if (onDismiss != null) DismissIcon(onDismiss)
                    }
                }

                // Motivo da cor direto no card ("MÉDIA: lucro abaixo do
                // mínimo por corrida"). Sem isso o motorista vê 88 laranja e
                // não sabe por quê.
                if (evaluation.classificationReason.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = evaluation.classificationReason,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = accent.copy(alpha = 0.95f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ScoreRingGauge(
                        score = evaluation.rentabilityScore,
                        accent = accent,
                        size = 76.dp,
                        badgeLabel = scoreBadge
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = RodaFormatters.brl(fareBrl),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 26.sp),
                            color = TextPrimary
                        )
                        if (config.overlayShowProfit) {
                            Text(
                                text = "Lucro: $profitText",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (evaluation.estimatedNetProfitBrl >= 0.0) ProfitGreen else AlertRed
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            ReturnPotentialBars(evaluation.returnPotentialLabel)
                            Text(
                                text = "Retorno ${evaluation.returnPotentialLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (config.overlayShowPerKm) {
                            Text(
                                text = "R$ ${"%.2f".format(evaluation.earningsPerKm).replace('.', ',')}/km",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                        if (config.overlayShowPerHour) {
                            Text(
                                text = "R$ ${"%.2f".format(evaluation.earningsPerHour).replace('.', ',')}/h",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextSecondary
                            )
                        }
                        if (config.overlayShowPerMinute) {
                            Text(
                                text = "R$ ${"%.2f".format(evaluation.earningsPerMinute).replace('.', ',')}/min",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = goldBorder.copy(alpha = 0.25f))
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudVectorGlyph(RodaHudDrawables.car, TextSecondary, 13.dp)
                        Text("${"%.1f".format(pickupDistanceKm).replace('.', ',')}km", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        HudVectorGlyph(RodaHudDrawables.clock, TextSecondary, 13.dp)
                        val durLabel = if (durationMinutes > 0) "${durationMinutes}min" else "—"
                        Text("$durLabel • ${"%.1f".format(tripDist).replace('.', ',')}km", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        HudVectorGlyph(RodaHudDrawables.pin, neighborhoodRiskColor(evaluation.destinationNeighborhood.risk), 13.dp)
                        Text(destLabel, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary, maxLines = 1)
                    }
                }

                if (config.autoAcceptEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    RobotStatusRow(evaluation)
                }

                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(50)),
                    color = goldBorder,
                    trackColor = BorderNavy
                )
            }
        }
    }
}

/**
 * MODELO 6: Minimalista Barra — Uma linha limpa sem poluição visual
 */
@Composable
internal fun MinimalistBarOverlay(
    platform: RidePlatform,
    fareBrl: Double,
    pickupDistanceKm: Double,
    durationMinutes: Int,
    destinationText: String,
    evaluation: RideEvaluationResult,
    config: RideEvaluationConfig,
    accent: Color,
    badgeBg: Color,
    pulseAlpha: Float,
    progress: Float,
    profitText: String,
    cardAlpha: Float,
    modifier: Modifier,
    onDismiss: (() -> Unit)?
) {
    val destLabel = evaluation.destinationNeighborhood.name.ifBlank {
        destinationText.ifBlank { platform.displayName }
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(30.dp),
        color = MidnightBg.copy(alpha = cardAlpha),
        border = BorderStroke(1.8.dp, accent.copy(alpha = 0.9f)),
        tonalElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GradeStatusPill(evaluation.semaphoreGrade, accent, badgeBg, pulseAlpha)

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = RodaFormatters.brl(fareBrl),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                    if (config.overlayShowPerKm) {
                        Text(
                            text = "R$ ${"%.2f".format(evaluation.earningsPerKm).replace('.', ',')}/km",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (config.overlayShowProfit) {
                        Text(
                            text = profitText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (evaluation.estimatedNetProfitBrl >= 0.0) ProfitGreen else AlertRed
                        )
                    }
                    val durShort = if (durationMinutes > 0) "${durationMinutes}m" else "—"
                    Text(
                        text = "${"%.1f".format(pickupDistanceKm).replace('.', ',')}km • $durShort",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.ThumbUp, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                        Text(
                            text = destLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (onDismiss != null) {
                    DismissIcon(onDismiss)
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(50)),
                color = accent,
                trackColor = BorderNavy
            )
        }
    }
}

@Composable
private fun IconMetricRow(
    drawableRes: Int,
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HudVectorGlyph(drawableRes, TextMuted, 12.dp)
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted)
        }
        Text(value, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = valueColor, maxLines = 1)
    }
}

@Composable
internal fun RobotStatusRow(evaluation: RideEvaluationResult) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            Icons.Filled.SmartToy,
            contentDescription = null,
            tint = if (evaluation.autoAcceptApproved) ProfitGreen else AlertRed,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = evaluation.autoAcceptReason,
            style = MaterialTheme.typography.labelSmall,
            color = if (evaluation.autoAcceptApproved) ProfitGreen else AlertRed,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun PlatformChip(platform: RidePlatform) {
    val packageName = PlatformCatalog.forPlatform(platform)?.packageName
    val logo = remember(packageName) { PlatformLogoCache.bitmapFor(packageName) }
    if (logo != null) {
        Image(
            bitmap = logo.asImageBitmap(),
            contentDescription = platform.displayName,
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
        )
        return
    }
    val platBg = platformBadgeColor(platform)
    val platText = if (platform == RidePlatform.NINE_NINE) MidnightBg else TextPrimary
    Surface(shape = RoundedCornerShape(8.dp), color = platBg) {
        Text(
            text = platform.displayName,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = platText,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun DismissIcon(onDismiss: () -> Unit) {
    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
        Icon(
            Icons.Filled.Close,
            contentDescription = "Fechar semáforo",
            tint = TextMuted,
            modifier = Modifier.size(15.dp)
        )
    }
}

/**
 * Linha de caixinhas com os slots inferiores configurados no cartão do semáforo.
 */
@Composable
internal fun OverlaySlotBoxesRow(
    slots: List<OverlaySlot>,
    fareBrl: Double,
    durationMinutes: Int,
    destinationText: String,
    evaluation: RideEvaluationResult,
    profitText: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        slots.forEach { slot ->
            val (label, value) = when (slot) {
                OverlaySlot.FARE -> slot.label to RodaFormatters.brl(fareBrl)
                OverlaySlot.PROFIT -> slot.label to profitText
                OverlaySlot.PER_KM -> slot.label to "R$ ${"%.2f".format(evaluation.earningsPerKm).replace('.', ',')}/km"
                OverlaySlot.PER_HOUR -> slot.label to "R$ ${"%.0f".format(evaluation.earningsPerHour)}/h"
                OverlaySlot.PICKUP_KM -> slot.label to "${"%.1f".format(evaluation.totalDistanceKm).replace('.', ',')}km"
                OverlaySlot.TRIP_KM -> slot.label to if (durationMinutes > 0) "${durationMinutes}min" else "—"
                OverlaySlot.DESTINATION -> slot.label to evaluation.destinationNeighborhood.name.ifBlank {
                    destinationText.ifBlank { "Monitorado" }
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = MidnightBg.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = TextMuted,
                        maxLines = 1
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
