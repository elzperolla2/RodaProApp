package com.example.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaNorteCard
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
internal fun SettingsSemaforoColorPage(
    uiState: SectionsUiState,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit
) {
    val config = uiState.overlayRobotConfig

    var badKmDraft by remember(config.badPerKmBrl) { mutableStateOf(config.badPerKmBrl.toFloat().coerceIn(0.5f, 4.8f)) }
    var goodKmDraft by remember(config.goodPerKmBrl) {
        mutableStateOf(config.goodPerKmBrl.toFloat().coerceIn(badKmDraft + 0.1f, 5.0f))
    }
    var badHrDraft by remember(config.badPerHourBrl) { mutableStateOf(config.badPerHourBrl.toFloat().coerceIn(15f, 115f)) }
    var goodHrDraft by remember(config.goodPerHourBrl) {
        mutableStateOf(config.goodPerHourBrl.toFloat().coerceIn(badHrDraft + 2f, 120f))
    }
    var badRatingDraft by remember(config.badPassengerRating) {
        mutableStateOf(config.badPassengerRating.toFloat().coerceIn(3.5f, 4.9f))
    }
    var goodRatingDraft by remember(config.goodPassengerRating) {
        mutableStateOf(config.goodPassengerRating.toFloat().coerceIn(badRatingDraft + 0.05f, 5.0f))
    }

    var editingMetric by remember { mutableStateOf<SemaforoRangeMetric?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RodaNorteCard(modifier = Modifier.testTag("semaforo_color_classification_card")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionIconBadge(icon = Icons.Filled.Traffic, tint = ProfitGreen, size = 36.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Classificação por Cor", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text("Defina os limiares Ruim, Média e Boa para avaliar corridas em 1 segundo", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            SemaforoTriColorLegend()
            Spacer(modifier = Modifier.height(10.dp))

            val badKmFormatted = "R$ ${"%.2f".format(badKmDraft.toDouble()).replace('.', ',')}"
            val goodKmFormatted = "R$ ${"%.2f".format(goodKmDraft.toDouble()).replace('.', ',')}"
            SemaforoRangeSliderCard(
                icon = Icons.Filled.AttachMoney,
                title = "Ganho por Km",
                badLabel = "≤ $badKmFormatted",
                goodLabel = "≥ $goodKmFormatted",
                summaryText = "Ruim < $badKmFormatted • Média até $goodKmFormatted • Boa ≥ $goodKmFormatted",
                values = badKmDraft..goodKmDraft,
                valueRange = 0.50f..5.00f,
                sliderTag = "settings_slider_per_km",
                editButtonTag = "semaforo_edit_per_km_btn",
                onValuesChange = { range ->
                    badKmDraft = range.start.coerceAtMost(range.endInclusive - 0.15f)
                    goodKmDraft = range.endInclusive.coerceAtLeast(badKmDraft + 0.15f)
                },
                onEditClick = { editingMetric = SemaforoRangeMetric.PER_KM }
            )

            Spacer(modifier = Modifier.height(8.dp))
            val badHrInt = badHrDraft.roundToInt()
            val goodHrInt = goodHrDraft.roundToInt()
            SemaforoRangeSliderCard(
                icon = Icons.Filled.Schedule,
                title = "Ganho por Hora",
                badLabel = "≤ R$ $badHrInt",
                goodLabel = "≥ R$ $goodHrInt",
                summaryText = "Ruim < R$ $badHrInt/h • Média até R$ $goodHrInt/h • Boa ≥ R$ $goodHrInt/h",
                values = badHrDraft..goodHrDraft,
                valueRange = 15f..120f,
                sliderTag = "settings_slider_per_hour",
                editButtonTag = "semaforo_edit_per_hour_btn",
                onValuesChange = { range ->
                    badHrDraft = range.start.coerceAtMost(range.endInclusive - 2f)
                    goodHrDraft = range.endInclusive.coerceAtLeast(badHrDraft + 2f)
                },
                onEditClick = { editingMetric = SemaforoRangeMetric.PER_HOUR }
            )

            Spacer(modifier = Modifier.height(8.dp))
            val badRatingFormatted = "%.2f".format(badRatingDraft.toDouble()).replace('.', ',')
            val goodRatingFormatted = "%.2f".format(goodRatingDraft.toDouble()).replace('.', ',')
            SemaforoRangeSliderCard(
                icon = Icons.Filled.Star,
                title = "Nota do Passageiro",
                badLabel = "★ $badRatingFormatted",
                goodLabel = "★ $goodRatingFormatted",
                summaryText = "Ruim < ★$badRatingFormatted • Média até ★$goodRatingFormatted • Boa ≥ ★$goodRatingFormatted",
                values = badRatingDraft..goodRatingDraft,
                valueRange = 3.50f..5.00f,
                sliderTag = "settings_slider_rating",
                editButtonTag = "semaforo_edit_rating_btn",
                onValuesChange = { range ->
                    badRatingDraft = range.start.coerceAtMost(range.endInclusive - 0.10f)
                    goodRatingDraft = range.endInclusive.coerceAtLeast(badRatingDraft + 0.10f)
                },
                onEditClick = { editingMetric = SemaforoRangeMetric.PASSENGER_RATING }
            )

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    val safeBadKm = badKmDraft.toDouble().coerceIn(0.4, 8.0)
                    val safeGoodKm = goodKmDraft.toDouble().coerceAtLeast(safeBadKm + 0.15)
                    val safeBadHr = badHrDraft.toDouble().coerceIn(10.0, 150.0)
                    val safeGoodHr = goodHrDraft.toDouble().coerceAtLeast(safeBadHr + 2.0)
                    val safeBadRating = badRatingDraft.toDouble().coerceIn(3.0, 4.95)
                    val safeGoodRating = goodRatingDraft.toDouble().coerceAtLeast(safeBadRating + 0.05)

                    onUpdateOverlayConfig { curr ->
                        curr.copy(
                            badPerKmBrl = safeBadKm,
                            goodPerKmBrl = safeGoodKm,
                            targetPerKmBrl = safeGoodKm,
                            greatPerKmBrl = maxOf(safeGoodKm + 0.50, curr.greatPerKmBrl),
                            badPerHourBrl = safeBadHr,
                            goodPerHourBrl = safeGoodHr,
                            targetPerHourBrl = safeGoodHr,
                            badPassengerRating = safeBadRating,
                            goodPassengerRating = safeGoodRating
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("semaforo_save_colors_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Salvar Classificação por Cor", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
            }
        }
    }

    editingMetric?.let { metric ->
        val (initLow, initHigh) = when (metric) {
            SemaforoRangeMetric.PER_KM -> badKmDraft to goodKmDraft
            SemaforoRangeMetric.PER_HOUR -> badHrDraft to goodHrDraft
            SemaforoRangeMetric.PASSENGER_RATING -> badRatingDraft to goodRatingDraft
        }
        RangeEditDialog(
            metric = metric,
            initialLow = initLow,
            initialHigh = initHigh,
            onDismiss = { editingMetric = null },
            onConfirm = { newLow, newHigh ->
                when (metric) {
                    SemaforoRangeMetric.PER_KM -> {
                        badKmDraft = newLow.coerceIn(0.4f, 8.0f)
                        goodKmDraft = newHigh.coerceAtLeast(badKmDraft + 0.15f)
                    }
                    SemaforoRangeMetric.PER_HOUR -> {
                        badHrDraft = newLow.coerceIn(10f, 140f)
                        goodHrDraft = newHigh.coerceAtLeast(badHrDraft + 2f)
                    }
                    SemaforoRangeMetric.PASSENGER_RATING -> {
                        badRatingDraft = newLow.coerceIn(3.0f, 4.9f)
                        goodRatingDraft = newHigh.coerceIn(badRatingDraft + 0.05f, 5.0f)
                    }
                }
                editingMetric = null
            }
        )
    }
}
