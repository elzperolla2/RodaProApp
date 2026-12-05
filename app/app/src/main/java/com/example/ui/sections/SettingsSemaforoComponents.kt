package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformSpec
import com.example.ui.components.platformBadgeColor
import com.example.ui.theme.AlertAmber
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
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal enum class SemaforoRangeMetric(
    val title: String,
    val unitSuffix: String
) {
    PER_KM("Ganho por Km (R$/km)", ""),
    PER_HOUR("Ganho por Hora (R$/h)", ""),
    PASSENGER_RATING("Nota do Passageiro (★)", "★")
}

@Composable
internal fun SemaforoPlatformTile(
    spec: PlatformSpec,
    monitored: Boolean,
    mode: PlatformBotMode,
    onToggleMonitored: () -> Unit,
    onToggleMode: (PlatformBotMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAuto = monitored && mode == PlatformBotMode.AUTO
    val brandTint = platformBadgeColor(spec.platform)
    val monogram = when (spec.id) {
        "uber" -> "Uber"
        "99" -> "99"
        "indrive" -> "iD"
        "lamove" -> "LM"
        "rapidocar" -> "RC"
        "urban66" -> "U6"
        else -> "UN"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (monitored) MidnightBg else MidnightBg.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (monitored) 1.4.dp else 1.dp,
            color = if (monitored) ProfitGreen.copy(alpha = 0.72f) else BorderNavy
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleMonitored() }
                    .testTag("semaforo_app_toggle_${spec.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (monitored) brandTint else BorderNavy,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = monogram,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (spec.id == "99" || spec.id == "indrive") MidnightBg else TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = spec.name,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (monitored) TextPrimary else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (monitored) ProfitGreen else BorderNavy),
                    contentAlignment = Alignment.Center
                ) {
                    if (monitored) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "${spec.name} ativo",
                            tint = MidnightBg,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            FilterChip(
                selected = isAuto,
                enabled = monitored,
                onClick = {
                    val next = if (mode == PlatformBotMode.AUTO) PlatformBotMode.MANUAL else PlatformBotMode.AUTO
                    onToggleMode(next)
                },
                label = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (!monitored) "DESATIVADO" else mode.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .testTag("platform_mode_btn_${spec.id}"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ProfitGreen,
                    selectedLabelColor = MidnightBg,
                    containerColor = CardNavy,
                    labelColor = TextSecondary,
                    disabledContainerColor = MidnightBg,
                    disabledLabelColor = TextMuted
                )
            )
        }
    }
}

@Composable
internal fun SemaforoTriColorLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SemaforoLegendChip(
            color = AlertRed,
            label = "Ruim",
            hint = "Rejeitar",
            modifier = Modifier.weight(1f)
        )
        SemaforoLegendChip(
            color = AlertAmber,
            label = "Média",
            hint = "Avaliar",
            modifier = Modifier.weight(1f)
        )
        SemaforoLegendChip(
            color = ProfitGreen,
            label = "Boa",
            hint = "Aceitar",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SemaforoLegendChip(
    color: Color,
    label: String,
    hint: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "$label · $hint",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Slider tricolor claro e simétrico:
 * - Esquerda (Ruim) = Vermelho
 * - Centro (Média) = Âmbar
 * - Direita (Boa) = Verde
 */
@Composable
internal fun SemaforoRangeSliderCard(
    icon: ImageVector,
    title: String,
    badLabel: String,
    goodLabel: String,
    summaryText: String,
    values: ClosedFloatingPointRange<Float>,
    valueRange: ClosedFloatingPointRange<Float>,
    sliderTag: String,
    editButtonTag: String,
    onValuesChange: (ClosedFloatingPointRange<Float>) -> Unit,
    onEditClick: () -> Unit
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val lowFrac = ((values.start - valueRange.start) / span).coerceIn(0f, 1f)
    val highFrac = ((values.endInclusive - valueRange.start) / span).coerceIn(lowFrac, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, BorderNavy),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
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
                        shape = RoundedCornerShape(8.dp),
                        color = CardNavy,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AlertRedContainer,
                        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = badLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFF8A9B),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ProfitGreenContainer,
                        border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = goodLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ProfitGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(48.dp).testTag(editButtonTag)
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Editar $title manualmente",
                            tint = RodaYellow,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .height(22.dp)
                ) {
                    val trackH = 8.dp.toPx()
                    val cy = size.height / 2f
                    val top = cy - trackH / 2f
                    val totalW = size.width
                    val lowX = totalW * lowFrac
                    val highX = totalW * highFrac

                    // Zona esquerda: Ruim (Vermelho)
                    if (lowX > 1f) {
                        drawRoundRect(
                            color = AlertRed,
                            topLeft = Offset(0f, top),
                            size = Size(lowX, trackH),
                            cornerRadius = CornerRadius(trackH, trackH)
                        )
                    }
                    // Zona central: Média (Amarelo / Âmbar)
                    if (highX - lowX > 1f) {
                        drawRect(
                            color = AlertAmber,
                            topLeft = Offset(lowX, top),
                            size = Size((highX - lowX).coerceAtLeast(0f), trackH)
                        )
                    }
                    // Zona direita: Boa (Verde)
                    if (totalW - highX > 1f) {
                        drawRoundRect(
                            color = ProfitGreen,
                            topLeft = Offset(highX, top),
                            size = Size((totalW - highX).coerceAtLeast(0f), trackH),
                            cornerRadius = CornerRadius(trackH, trackH)
                        )
                    }

                    // Marcadores circulares com borda vermelha (Ruim) e verde (Boa)
                    val thumbRadius = 9.dp.toPx()
                    drawCircle(color = TextPrimary, radius = thumbRadius, center = Offset(lowX, cy))
                    drawCircle(color = AlertRed, radius = thumbRadius, center = Offset(lowX, cy), style = Stroke(width = 2.8.dp.toPx()))

                    drawCircle(color = TextPrimary, radius = thumbRadius, center = Offset(highX, cy))
                    drawCircle(color = ProfitGreen, radius = thumbRadius, center = Offset(highX, cy), style = Stroke(width = 2.8.dp.toPx()))
                }

                RangeSlider(
                    value = values,
                    onValueChange = onValuesChange,
                    valueRange = valueRange,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.Transparent,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth().testTag(sliderTag)
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CardNavy.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun RobotRuleSwitchRow(
    title: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaPurple),
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
internal fun RobotNumericLimitPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, BorderNavy),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun RobotNumericRulesDialog(
    initialMinPerKm: String,
    initialMinPerHour: String,
    initialMinFare: String,
    initialMaxPickup: String,
    initialMinRating: String,
    onDismiss: () -> Unit,
    onApply: (String, String, String, String, String) -> Unit
) {
    var minPerKm by remember { mutableStateOf(initialMinPerKm) }
    var minPerHour by remember { mutableStateOf(initialMinPerHour) }
    var minFare by remember { mutableStateOf(initialMinFare) }
    var maxPickup by remember { mutableStateOf(initialMaxPickup) }
    var minRating by remember { mutableStateOf(initialMinRating) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Limites Estritos do Robô", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "O robô só aceita corridas que cumpram todos estes mínimos simultaneamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minPerKm,
                        onValueChange = { minPerKm = it },
                        label = { Text("Mín. R$/km") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = semaforoFieldColors()
                    )
                    OutlinedTextField(
                        value = minPerHour,
                        onValueChange = { minPerHour = it },
                        label = { Text("Mín. R$/h") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = semaforoFieldColors()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minFare,
                        onValueChange = { minFare = it },
                        label = { Text("Valor mín. (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = semaforoFieldColors()
                    )
                    OutlinedTextField(
                        value = maxPickup,
                        onValueChange = { maxPickup = it },
                        label = { Text("Embarque máx (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = semaforoFieldColors()
                    )
                }
                OutlinedTextField(
                    value = minRating,
                    onValueChange = { minRating = it },
                    label = { Text("Nota mínima do passageiro (★)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_robot_min_rating_input"),
                    colors = semaforoFieldColors()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(minPerKm, minPerHour, minFare, maxPickup, minRating) }) {
                Text("Aplicar", color = ProfitGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextMuted)
            }
        }
    )
}

@Composable
internal fun RangeEditDialog(
    metric: SemaforoRangeMetric,
    initialLow: Float,
    initialHigh: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float, Float) -> Unit
) {
    var lowText by remember { mutableStateOf("%.2f".format(initialLow.toDouble())) }
    var highText by remember { mutableStateOf("%.2f".format(initialHigh.toDouble())) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text(metric.title, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = lowText,
                    onValueChange = { lowText = it },
                    label = { Text("Abaixo disso é Ruim (vermelho) ${metric.unitSuffix}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = semaforoFieldColors()
                )
                OutlinedTextField(
                    value = highText,
                    onValueChange = { highText = it },
                    label = { Text("Acima disso é Boa (verde) ${metric.unitSuffix}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = semaforoFieldColors()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val low = lowText.replace(',', '.').toFloatOrNull() ?: initialLow
                val high = highText.replace(',', '.').toFloatOrNull() ?: initialHigh
                onConfirm(low, high)
            }) {
                Text("Aplicar", color = ProfitGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextMuted)
            }
        }
    )
}

@Composable
internal fun semaforoFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ProfitGreen,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = ProfitGreen,
    unfocusedLabelColor = TextMuted
)

@Composable
internal fun CostToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaPurple)
        )
    }
}
