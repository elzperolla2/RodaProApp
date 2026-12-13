package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationResult
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SemaphoreOverlayStyle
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
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

fun semaphoreAccentColor(grade: SemaphoreGrade): Color = when (grade) {
    SemaphoreGrade.CATASTROFE -> Color(0xFFB71C1C)
    SemaphoreGrade.EXTRAORDINARIA -> Color(0xFF00E5FF)
    SemaphoreGrade.OTIMA -> ProfitGreen
    SemaphoreGrade.BOA -> Color(0xFF38BDF8)
    SemaphoreGrade.MEDIA -> AlertAmber
    SemaphoreGrade.RUIM -> AlertRed
}

fun semaphoreContainerColor(grade: SemaphoreGrade): Color = when (grade) {
    SemaphoreGrade.CATASTROFE -> AlertRedContainer
    SemaphoreGrade.EXTRAORDINARIA -> Color(0xFF0A2A33)
    SemaphoreGrade.OTIMA -> ProfitGreenContainer
    SemaphoreGrade.BOA -> RodaPurpleSubtle
    SemaphoreGrade.MEDIA -> AlertAmberContainer
    SemaphoreGrade.RUIM -> AlertRedContainer
}

fun platformBadgeColor(platform: RidePlatform): Color = when (platform) {
    RidePlatform.UBER -> Color(0xFF232744)
    RidePlatform.NINE_NINE -> RodaYellow
    RidePlatform.INDRIVE -> ProfitGreen
    RidePlatform.LAMOVE -> Color(0xFF14B8A6)
    RidePlatform.URBAN66 -> Color(0xFFF97316)
    RidePlatform.RAPIDOC -> AlertRed
    RidePlatform.URBANO -> Color(0xFF3B82F6)
    RidePlatform.WAZE -> Color(0xFF3B82F6) // Waze usa cor azul similar ao Urbano
    RidePlatform.PARTICULAR -> RodaPurple
    RidePlatform.OUTRA -> BorderNavy
}

fun neighborhoodRiskColor(risk: NeighborhoodRisk): Color = when (risk) {
    NeighborhoodRisk.BOM -> ProfitGreen
    NeighborhoodRisk.MEDIO -> AlertAmber
    NeighborhoodRisk.RUIM -> AlertRed
    NeighborhoodRisk.DESCONHECIDO -> TextMuted
}

@Composable
fun SemaphoreOverlayCard(
    platform: RidePlatform,
    fareBrl: Double,
    pickupDistanceKm: Double,
    durationMinutes: Int,
    originText: String,
    destinationText: String,
    evaluation: RideEvaluationResult,
    config: RideEvaluationConfig,
    modifier: Modifier = Modifier,
    animateCountdown: Boolean = true,
    onTapRegister: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val accent by animateColorAsState(
        targetValue = semaphoreAccentColor(evaluation.semaphoreGrade),
        animationSpec = tween(250),
        label = "semaphore_accent"
    )
    val badgeBg by animateColorAsState(
        targetValue = semaphoreContainerColor(evaluation.semaphoreGrade),
        animationSpec = tween(250),
        label = "semaphore_badge_bg"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "semaphore_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(820, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    var targetProgress by remember(fareBrl, durationMinutes, config.overlayDurationSeconds, config.overlayStyle) {
        mutableFloatStateOf(1f)
    }
    LaunchedEffect(fareBrl, durationMinutes, config.overlayDurationSeconds, animateCountdown, config.overlayStyle) {
        if (animateCountdown) {
            targetProgress = 1f
            targetProgress = 0f
        }
    }
    val progress by animateFloatAsState(
        targetValue = if (animateCountdown) targetProgress else 0.72f,
        animationSpec = tween(
            durationMillis = if (animateCountdown && targetProgress == 0f) {
                config.overlayDurationSeconds.coerceIn(5, 60) * 1000
            } else {
                120
            },
            easing = LinearEasing
        ),
        label = "overlay_countdown"
    )

    val cardAlpha = (config.overlayOpacityPercent.coerceIn(65, 100) / 100f)
    val profitText = when (config.profitDisplayMode) {
        ProfitDisplayMode.PERCENTAGE ->
            "${if (evaluation.profitMarginPercent >= 0) "+" else ""}${"%.0f".format(evaluation.profitMarginPercent)}%"
        ProfitDisplayMode.NET_VALUE ->
            "${if (evaluation.estimatedNetProfitBrl >= 0) "+" else ""}${RodaFormatters.brl(evaluation.estimatedNetProfitBrl)}"
    }

    val cardModifier = modifier
        .fillMaxWidth()
        .testTag("semaphore_overlay_card")
        .let { base ->
            if (onTapRegister != null && config.overlayStyle != SemaphoreOverlayStyle.BOLHA_FLUTUANTE_MINIMAL) {
                base.clickable { onTapRegister() }
            } else {
                base
            }
        }

    AnimatedContent(
        targetState = config.overlayStyle,
        transitionSpec = {
            (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240)))
                .togetherWith(fadeOut(tween(160)))
        },
        label = "overlay_style_transition"
    ) { activeStyle ->
        when (activeStyle) {
            SemaphoreOverlayStyle.PILULA_COMPACTA -> CompactAnimatedOverlay(
                platform = platform,
                fareBrl = fareBrl,
                pickupDistanceKm = pickupDistanceKm,
                durationMinutes = durationMinutes,
                evaluation = evaluation,
                accent = accent,
                pulseAlpha = pulseAlpha,
                progress = progress,
                profitText = profitText,
                cardAlpha = cardAlpha,
                modifier = cardModifier,
                onDismiss = onDismiss
            )
            SemaphoreOverlayStyle.CARD_ROTA_EXPANSIVO -> CompleteAnimatedOverlay(
                platform = platform,
                fareBrl = fareBrl,
                pickupDistanceKm = pickupDistanceKm,
                durationMinutes = durationMinutes,
                originText = originText,
                destinationText = destinationText,
                evaluation = evaluation,
                config = config,
                accent = accent,
                badgeBg = badgeBg,
                pulseAlpha = pulseAlpha,
                progress = progress,
                profitText = profitText,
                cardAlpha = cardAlpha,
                modifier = cardModifier,
                onTapRegister = onTapRegister,
                onDismiss = onDismiss
            )
            SemaphoreOverlayStyle.PAINEL_VELOCIMETRO -> PremiumAnimatedOverlay(
                platform = platform,
                fareBrl = fareBrl,
                pickupDistanceKm = pickupDistanceKm,
                durationMinutes = durationMinutes,
                destinationText = destinationText,
                evaluation = evaluation,
                config = config,
                accent = accent,
                pulseAlpha = pulseAlpha,
                progress = progress,
                profitText = profitText,
                cardAlpha = cardAlpha,
                modifier = cardModifier,
                onDismiss = onDismiss
            )
            SemaphoreOverlayStyle.CLASSICO_VERTICAL -> VerticalCompactOverlay(
                platform = platform,
                fareBrl = fareBrl,
                pickupDistanceKm = pickupDistanceKm,
                durationMinutes = durationMinutes,
                destinationText = destinationText,
                evaluation = evaluation,
                config = config,
                accent = accent,
                badgeBg = badgeBg,
                pulseAlpha = pulseAlpha,
                progress = progress,
                profitText = profitText,
                cardAlpha = cardAlpha,
                modifier = cardModifier,
                onTapRegister = onTapRegister,
                onDismiss = onDismiss
            )
            SemaphoreOverlayStyle.BOLHA_FLUTUANTE_MINIMAL -> SmartAlertOverlay(
                platform = platform,
                fareBrl = fareBrl,
                pickupDistanceKm = pickupDistanceKm,
                durationMinutes = durationMinutes,
                destinationText = destinationText,
                evaluation = evaluation,
                config = config,
                accent = accent,
                badgeBg = badgeBg,
                pulseAlpha = pulseAlpha,
                progress = progress,
                profitText = profitText,
                cardAlpha = cardAlpha,
                modifier = cardModifier,
                onTapRegister = onTapRegister,
                onDismiss = onDismiss
            )
            SemaphoreOverlayStyle.FAROL_HORIZ_NEON -> MinimalistBarOverlay(
                platform = platform,
                fareBrl = fareBrl,
                pickupDistanceKm = pickupDistanceKm,
                durationMinutes = durationMinutes,
                destinationText = destinationText,
                evaluation = evaluation,
                config = config,
                accent = accent,
                badgeBg = badgeBg,
                pulseAlpha = pulseAlpha,
                progress = progress,
                profitText = profitText,
                cardAlpha = cardAlpha,
                modifier = cardModifier,
                onDismiss = onDismiss
            )
        }
    }
}

/**
 * MODELO 1: Compacto Animado — Minimalista e rápido de ler
 */
@Composable
private fun CompactAnimatedOverlay(
    platform: RidePlatform,
    fareBrl: Double,
    pickupDistanceKm: Double,
    durationMinutes: Int,
    evaluation: RideEvaluationResult,
    accent: Color,
    pulseAlpha: Float,
    progress: Float,
    profitText: String,
    cardAlpha: Float,
    modifier: Modifier,
    onDismiss: (() -> Unit)?
) {
    val gradeIcon = when (evaluation.semaphoreGrade) {
        SemaphoreGrade.EXTRAORDINARIA, SemaphoreGrade.OTIMA, SemaphoreGrade.BOA -> Icons.Rounded.Check
        SemaphoreGrade.MEDIA -> Icons.Filled.Warning
        SemaphoreGrade.RUIM, SemaphoreGrade.CATASTROFE -> Icons.Filled.Close
    }
    val tripDist = (evaluation.totalDistanceKm - pickupDistanceKm).coerceAtLeast(0.1)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = NightNavy.copy(alpha = cardAlpha),
        border = BorderStroke(1.8.dp, accent.copy(alpha = 0.9f)),
        tonalElevation = 10.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.14f), NightNavy.copy(alpha = cardAlpha), accent.copy(alpha = 0.08f))
                    )
                )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CompactOrbBeacon(
                        gradeLabel = evaluation.semaphoreGrade.label,
                        icon = gradeIcon,
                        accent = accent,
                        pulseAlpha = pulseAlpha,
                        size = 64.dp
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = RodaFormatters.brl(fareBrl),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 23.sp
                            ),
                            color = accent,
                            maxLines = 1
                        )
                        Text(
                            text = "R$ ${"%.2f".format(evaluation.earningsPerKm).replace('.', ',')}/km • R$ ${"%.0f".format(evaluation.earningsPerHour)}/h",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                            maxLines = 2
                        )
                    }

                    Row(verticalAlignment = Alignment.Top) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Lucro", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                text = profitText,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (evaluation.estimatedNetProfitBrl >= 0.0) ProfitGreen else AlertRed,
                                maxLines = 1
                            )
                        }
                        if (onDismiss != null) {
                            DismissIcon(onDismiss)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudVectorGlyph(RodaHudDrawables.car, TextSecondary, size = 14.dp)
                        val durTxt = if (durationMinutes > 0) "$durationMinutes min" else "—"
                        Text(
                            text = "Emb. ${"%.1f".format(pickupDistanceKm).replace('.', ',')} km • Viagem ${"%.1f".format(tripDist).replace('.', ',')} km • $durTxt",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    PlatformChip(platform)
                }

                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(50)),
                    color = accent,
                    trackColor = BorderNavy
                )
            }
        }
    }
}

/**
 * MODELO 4: Vertical Compacto — Economiza largura com destaque no destino
 */
@Composable
private fun VerticalCompactOverlay(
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
    onTapRegister: (() -> Unit)?,
    onDismiss: (() -> Unit)?
) {
    val destLabel = evaluation.destinationNeighborhood.name.ifBlank {
        destinationText.ifBlank { "Destino monitorado" }
    }
    val riskColor = neighborhoodRiskColor(evaluation.destinationNeighborhood.risk)

    Row(modifier = modifier, horizontalArrangement = Arrangement.Center) {
        Surface(
            modifier = Modifier.width(250.dp),
            shape = RoundedCornerShape(22.dp),
            color = NightNavy.copy(alpha = cardAlpha),
            border = BorderStroke(2.dp, accent.copy(alpha = 0.85f)),
            tonalElevation = 10.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GradeStatusPill(evaluation.semaphoreGrade, accent, badgeBg, pulseAlpha)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReturnPotentialBars(evaluation.returnPotentialLabel)
                        if (onDismiss != null) DismissIcon(onDismiss)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = RodaFormatters.brl(fareBrl),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 28.sp),
                    color = TextPrimary
                )
                if (config.overlayShowProfit) {
                    Text(
                        text = "$profitText (${"%.0f".format(evaluation.profitMarginPercent)}%)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (evaluation.estimatedNetProfitBrl >= 0.0) ProfitGreen else AlertRed
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (config.overlayShowPerKm) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HudVectorGlyph(RodaHudDrawables.fuel, accent, 14.dp)
                            Text(
                                "R$ ${"%.2f".format(evaluation.earningsPerKm).replace('.', ',')}/km",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                    }
                    if (config.overlayShowPerHour) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HudVectorGlyph(RodaHudDrawables.clock, RodaYellow, 14.dp)
                            Text(
                                "R$ ${"%.2f".format(evaluation.earningsPerHour).replace('.', ',')}/h",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                    if (config.overlayShowPerMinute) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HudVectorGlyph(RodaHudDrawables.clock, TextMuted, 14.dp)
                            Text(
                                "R$ ${"%.2f".format(evaluation.earningsPerMinute).replace('.', ',')}/min",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudVectorGlyph(RodaHudDrawables.car, TextSecondary, 14.dp)
                        val durTxt = if (durationMinutes > 0) "$durationMinutes min" else "—"
                        Text(
                            "Emb. ${"%.1f".format(pickupDistanceKm).replace('.', ',')} km • $durTxt • ${platform.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = riskColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, riskColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            HudVectorGlyph(RodaHudDrawables.pin, riskColor, 14.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = destLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = riskColor, modifier = Modifier.size(16.dp))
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
                    color = accent,
                    trackColor = BorderNavy
                )
            }
        }
    }
}

/**
 * MODELO 5: Inteligente Animado — Alertas de risco/demanda + ações rápidas Avaliar / Aceitar
 */
@Composable
private fun SmartAlertOverlay(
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
    onTapRegister: (() -> Unit)?,
    onDismiss: (() -> Unit)?
) {
    val alertText = evaluation.smartAlertMessage
        ?: "Retorno ${evaluation.returnPotentialLabel.lowercase()} • Score ${evaluation.rentabilityScore}/100"
    val alertColor = when {
        evaluation.semaphoreGrade == SemaphoreGrade.RUIM -> AlertRed
        evaluation.smartAlertMessage?.contains("demanda", ignoreCase = true) == true ||
            evaluation.smartAlertMessage?.contains("longo", ignoreCase = true) == true -> AlertAmber
        else -> accent
    }
    val destLabel = evaluation.destinationNeighborhood.name.ifBlank {
        destinationText.ifBlank { "Destino não mapeado" }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MidnightBg.copy(alpha = cardAlpha),
        border = BorderStroke(2.dp, alertColor.copy(alpha = 0.9f)),
        tonalElevation = 10.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GradeStatusPill(evaluation.semaphoreGrade, accent, badgeBg, pulseAlpha)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlatformChip(platform)
                    if (onDismiss != null) DismissIcon(onDismiss)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = RodaFormatters.brl(fareBrl),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                    if (config.overlayShowProfit) {
                        Text(
                            text = "Lucro: $profitText (${"%.0f".format(evaluation.profitMarginPercent)}%)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (evaluation.estimatedNetProfitBrl >= 0.0) ProfitGreen else AlertRed
                        )
                    }
                    Text(
                        text = if (evaluation.costPerKmBrl > 0.0) {
                            "Custo ${RodaFormatters.brl(evaluation.estimatedCostBrl)} • R$ ${"%.2f".format(evaluation.costPerKmBrl).replace('.', ',')}/km"
                        } else {
                            "Custo do veículo não configurado"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (evaluation.costPerKmBrl > 0.0) TextMuted else AlertAmber
                    )
                }
                ScoreRingGauge(
                    score = evaluation.rentabilityScore,
                    accent = accent,
                    size = 56.dp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = alertColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, alertColor.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = alertColor,
                        modifier = Modifier.size(16.dp).alpha(pulseAlpha.coerceAtLeast(0.65f))
                    )
                    Text(
                        text = alertText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudVectorGlyph(RodaHudDrawables.car, TextSecondary, 13.dp)
                    Text("${"%.1f".format(pickupDistanceKm).replace('.', ',')} km", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    HudVectorGlyph(RodaHudDrawables.clock, TextSecondary, 13.dp)
                    Text(if (durationMinutes > 0) "$durationMinutes min" else "—", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HudVectorGlyph(RodaHudDrawables.pin, neighborhoodRiskColor(evaluation.destinationNeighborhood.risk), 13.dp)
                    Text(destLabel, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary, maxLines = 1)
                }
            }

            if (onTapRegister != null || onDismiss != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDismiss?.invoke() },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderNavy)
                    ) {
                        Text("Ignorar", color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = { onTapRegister?.invoke() ?: onDismiss?.invoke() },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg)
                    ) {
                        Icon(Icons.Filled.ThumbUp, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (config.registrationMode == OverlayRegistrationMode.TAP_TO_REGISTER) "Registrar" else "Aceitar",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(50)),
                color = alertColor,
                trackColor = BorderNavy
            )
        }
    }
}

@Composable
internal fun GradeStatusPill(
    grade: SemaphoreGrade,
    accent: Color,
    badgeBg: Color,
    pulseAlpha: Float
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = badgeBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.85f)),
        modifier = Modifier.alpha(if (grade == SemaphoreGrade.RUIM || grade == SemaphoreGrade.CATASTROFE) pulseAlpha else 1f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val icon = when (grade) {
                SemaphoreGrade.EXTRAORDINARIA, SemaphoreGrade.OTIMA, SemaphoreGrade.BOA -> Icons.Rounded.Check
                SemaphoreGrade.MEDIA -> Icons.Filled.Warning
                SemaphoreGrade.RUIM, SemaphoreGrade.CATASTROFE -> Icons.Filled.Close
            }
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Text(
                text = grade.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}
