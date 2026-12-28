package com.example.ui.sections

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.PtBrNumber
import com.example.domain.financial.VehicleCostPreservation
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

/** Respiro inferior uniforme dos grupos (barra inferior continua visível). */
internal val SettingsBottomPadding = 96.dp

internal fun settingsDecimal(value: Double, digits: Int = 2): String =
    String.format(Locale("pt", "BR"), "%.${digits}f", value)

internal fun settingsMoney(value: Double): String = "R$ ${settingsDecimal(value)}"

/** Texto inicial de campo: zero vira vazio, salvo quando [showZero]. */
internal fun settingsInput(value: Double, digits: Int = 2, showZero: Boolean = false): String =
    if (value > 0.0 || showZero) settingsDecimal(value, digits) else ""

/** Assinatura ativa de verdade (sem selo verde fixo para status diverso). */
internal fun isSubscriptionActive(status: String?): Boolean {
    val normalized = status?.trim()?.lowercase().orEmpty()
    return normalized.contains("ativ") || normalized.contains("active") ||
        normalized.contains("dev")
}

internal fun subscriptionBadgeLabel(status: String?): String =
    status?.trim()?.takeIf { it.isNotEmpty() }
        ?: "Pendente"

/**
 * Valores agregados do veículo como a tela mostra (mesma precedência do
 * motor): manutenção mensal vence manutenção/km, pneus/ano vence pneus/km
 * e a depreciação soma em pneus/desgaste. O fixo legado (diário) é
 * convertido pelos dias planejados da configuração, nunca pelos dias
 * antigos gravados no perfil.
 */
internal fun profileMaintenancePerKm(profile: VehicleProfileEntity?): Double {
    val monthlyKmBase = (profile?.monthlyKm ?: 0.0).takeIf { it > 0.0 } ?: 3000.0
    val fromMonthly = (profile?.maintenanceMonthlyBrl ?: 0.0)
        .takeIf { it > 0.0 }?.div(monthlyKmBase)
    return fromMonthly ?: (profile?.maintenanceCostPerKmBrl ?: 0.0)
}

internal fun profileTiresWearPerKm(profile: VehicleProfileEntity?): Double {
    val monthlyKmBase = (profile?.monthlyKm ?: 0.0).takeIf { it > 0.0 } ?: 3000.0
    val tirePerKm = (profile?.tiresYearlyBrl ?: 0.0)
        .takeIf { it > 0.0 }?.div(12.0)?.div(monthlyKmBase)
        ?: (profile?.tireCostPerKmBrl ?: 0.0)
    return tirePerKm + (profile?.depreciationPerKmBrl ?: 0.0)
}

internal fun profileFixedMonthly(
    profile: VehicleProfileEntity?,
    plannedWorkDaysPerMonth: Int
): Double {
    val detailed = (profile?.financingMonthlyBrl ?: 0.0) +
        ((profile?.insuranceYearlyBrl ?: 0.0) + (profile?.ipvaYearlyBrl ?: 0.0)) / 12.0
    if (detailed > 0.0) return detailed
    return (profile?.dailyFixedCostBrl ?: 0.0) *
        plannedWorkDaysPerMonth.coerceIn(1, 31)
}

internal data class VehicleCostSummary(
    val fuelPerKm: Double,
    val variablePerKm: Double,
    val fixedPerHour: Double,
    val totalPerKm: Double,
    /** Preço e consumo informados: sem isso o custo exibido é "—". */
    val calculable: Boolean
)

/**
 * Custo por km exibido, respeitando as chaves "Considerar…" do grupo 2:
 * variável = combustível (se ligado) + manutenção/pneus/outros (se ligado);
 * fixo/h rateado por dias×horas (se ligado), convertido a 30 km/h.
 */
internal fun computeVehicleCostSummary(
    fuelPrice: Double,
    consumption: Double,
    maintenancePerKm: Double,
    tiresWearPerKm: Double,
    otherVariablePerKm: Double,
    fixedMonthly: Double,
    days: Int,
    hoursPerDay: Int,
    config: RideEvaluationConfig
): VehicleCostSummary {
    val fuelPerKm = if (consumption > 0.0) fuelPrice / consumption else 0.0
    val variable = (if (config.includeFuelCost) fuelPerKm else 0.0) +
        (if (config.includeMaintenanceCost) {
            maintenancePerKm + tiresWearPerKm + otherVariablePerKm
        } else {
            0.0
        })
    val fixedPerHour = if (config.includeFixedCost && fixedMonthly > 0.0) {
        fixedMonthly / (days.coerceIn(1, 31) * hoursPerDay.coerceAtLeast(1)).toDouble()
    } else {
        0.0
    }
    return VehicleCostSummary(
        fuelPerKm = fuelPerKm,
        variablePerKm = variable,
        fixedPerHour = fixedPerHour,
        totalPerKm = variable + fixedPerHour / 30.0,
        calculable = fuelPrice > 0.0 && consumption > 0.0
    )
}

/** Resumo a partir dos valores salvos (subtítulo da tela inicial). */
internal fun savedVehicleCostSummary(
    profile: VehicleProfileEntity?,
    config: RideEvaluationConfig
): VehicleCostSummary = computeVehicleCostSummary(
    fuelPrice = profile?.fuelPricePerLiterBrl ?: 0.0,
    consumption = VehicleCostPreservation.initialConsumption(profile),
    maintenancePerKm = profileMaintenancePerKm(profile),
    tiresWearPerKm = profileTiresWearPerKm(profile),
    otherVariablePerKm = config.otherVariableCostPerKmBrl,
    fixedMonthly = profileFixedMonthly(profile, config.plannedWorkDaysPerMonth),
    days = config.plannedWorkDaysPerMonth,
    hoursPerDay = config.hoursWorkedPerDay,
    config = config
)

internal fun vehiclePropulsionOf(profile: VehicleProfileEntity?): VehiclePropulsionType =
    profile?.propulsionType
        ?.let { runCatching { VehiclePropulsionType.valueOf(it) }.getOrNull() }
        ?: VehiclePropulsionType.COMBUSTION

/** Cabeçalho padronizado de grupo: voltar, título e "✓ Salvo" temporário. */
@Composable
internal fun SettingsGroupHeader(
    title: String,
    showSaved: Boolean,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().background(SettingsScreenBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).testTag("settings_detail_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = TextPrimary
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            AnimatedVisibility(visible = showSaved) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 12.dp).testTag("settings_saved_indicator")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = ProfitGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Salvo",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = ProfitGreen
                    )
                }
            }
        }
        HorizontalDivider(color = BorderNavy)
    }
}

/** Cartão de seção dos grupos (raio 16dp, fundo e borda do tema). */
@Composable
internal fun SettingsSectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    borderColor: Color = BorderNavy,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp
                    ),
                    color = TextSecondary
                )
            }
            content()
        }
    }
}

/** Seção expansível recolhida (sem abas dentro de grupo). */
@Composable
internal fun SettingsExpandableSection(
    title: String,
    expanded: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTag: String? = null,
    content: @Composable () -> Unit
) {
    SettingsSectionCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onToggle(!expanded) }
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Recolher $title" else "Expandir $title",
                tint = TextSecondary
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
            }
        }
    }
}

/** Selo pequeno (Ligado/Desligado, OK/Pendente, classe de bairro). */
@Composable
internal fun SettingsBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/** Linha de stepper − valor + (botões de 48dp). */
@Composable
internal fun SettingsStepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    minusEnabled: Boolean = true,
    plusEnabled: Boolean = true,
    helperText: String? = null,
    testTag: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onMinus,
                enabled = minusEnabled,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = "Diminuir $label",
                    tint = if (minusEnabled) RodaYellow else TextMuted
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = TextPrimary,
                modifier = Modifier.width(64.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(
                onClick = onPlus,
                enabled = plusEnabled,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Aumentar $label",
                    tint = if (plusEnabled) RodaYellow else TextMuted
                )
            }
        }
        if (helperText != null) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

/** Segmented de 2+ opções (propulsão, Automático/Só mostrar, lucro). */
@Composable
internal fun SettingsSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTagPrefix: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected && enabled) RodaYellow else MidnightBg,
                border = BorderStroke(
                    1.dp,
                    if (selected && enabled) RodaYellow else BorderNavy
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled) { onSelect(index) }
                    .then(
                        if (testTagPrefix != null) {
                            Modifier.testTag("${testTagPrefix}_$index")
                        } else {
                            Modifier
                        }
                    )
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = when {
                            selected && enabled -> MidnightBg
                            enabled -> TextSecondary
                            else -> TextMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Campo numérico com autosave: debounce de 800ms, flush ao perder o foco e
 * ao sair da tela. Valor inválido não grava e mostra erro inline. O texto
 * acompanha [savedValue] quando o campo não está em edição (carga inicial,
 * restauração de padrões, outro grupo gravando o mesmo campo).
 */
@Composable
internal fun AutosaveNumberField(
    label: String,
    text: String,
    onTextChange: (String) -> Unit,
    savedValue: Double,
    onSave: (Double) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    digits: Int = 2,
    showZero: Boolean = false,
    emptyAsZero: Boolean = false,
    helperText: String? = null,
    placeholder: String = "",
    validate: (Double?) -> String? = { null }
) {
    var focused by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    val parsed = PtBrNumber.parseOrNull(text)
    val effective = parsed ?: if (emptyAsZero && text.isBlank()) 0.0 else null
    val error = if (dirty) validate(effective) else null
    val onSaveState by rememberUpdatedState(onSave)
    val pendingSave: (() -> Unit)? = if (
        dirty && error == null && effective != null && abs(effective - savedValue) > 1e-9
    ) {
        { onSaveState(effective) }
    } else {
        null
    }
    val pendingSaveState by rememberUpdatedState(pendingSave)

    LaunchedEffect(savedValue) {
        if (!focused && !dirty) {
            val current = PtBrNumber.parseOrNull(text)
            val matches = current != null && abs(current - savedValue) <= 1e-9
            val blankZero = text.isBlank() && savedValue == 0.0
            if (!matches && !blankZero) {
                onTextChange(settingsInput(savedValue, digits, showZero))
            }
        }
    }

    // error/effective nas chaves: se a validação mudar (ex.: faixa vizinha
    // editada), o debounce reavalia em vez de ficar preso no estado velho.
    LaunchedEffect(text, dirty, error, effective) {
        if (dirty && error == null && effective != null) {
            if (abs(effective - savedValue) <= 1e-9) {
                dirty = false
            } else {
                delay(800)
                onSaveState(effective)
                dirty = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { pendingSaveState?.invoke() }
    }

    OutlinedTextField(
        value = text,
        onValueChange = { next ->
            val filtered = next.filter { it.isDigit() || it == ',' || it == '.' }
            dirty = true
            onTextChange(filtered)
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        placeholder = { Text(placeholder, color = TextMuted) },
        singleLine = true,
        isError = error != null,
        supportingText = when {
            error != null -> {
                { Text(error, color = AlertRed) }
            }
            helperText != null -> {
                { Text(helperText, color = TextMuted) }
            }
            else -> null
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        colors = semaforoFieldColors(),
        modifier = modifier
            .onFocusChanged { state ->
                val wasFocused = focused
                focused = state.isFocused
                if (wasFocused && !state.isFocused) {
                    pendingSaveState?.invoke()
                    if (error == null) dirty = false
                }
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    )
}

/** Versão sem texto hoisted, para campos que o pai não precisa ler. */
@Composable
internal fun AutosaveNumberField(
    label: String,
    savedValue: Double,
    onSave: (Double) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    digits: Int = 2,
    showZero: Boolean = false,
    emptyAsZero: Boolean = false,
    helperText: String? = null,
    placeholder: String = "",
    validate: (Double?) -> String? = { null }
) {
    var text by remember { mutableStateOf(settingsInput(savedValue, digits, showZero)) }
    AutosaveNumberField(
        label = label,
        text = text,
        onTextChange = { text = it },
        savedValue = savedValue,
        onSave = onSave,
        modifier = modifier,
        testTag = testTag,
        digits = digits,
        showZero = showZero,
        emptyAsZero = emptyAsZero,
        helperText = helperText,
        placeholder = placeholder,
        validate = validate
    )
}

/** Campo de texto com o mesmo autosave (modelo, placa). */
@Composable
internal fun AutosaveTextField(
    label: String,
    savedValue: String,
    onSave: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    helperText: String? = null,
    placeholder: String = "",
    maxLength: Int = Int.MAX_VALUE,
    uppercase: Boolean = false,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    validate: (String) -> String? = { null }
) {
    var text by remember { mutableStateOf(savedValue) }
    var focused by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    val error = if (dirty) validate(text.trim()) else null
    val onSaveState by rememberUpdatedState(onSave)
    val pendingSave: (() -> Unit)? = if (dirty && error == null && text.trim() != savedValue) {
        { onSaveState(text.trim()) }
    } else {
        null
    }
    val pendingSaveState by rememberUpdatedState(pendingSave)

    LaunchedEffect(savedValue) {
        if (!focused && !dirty && text != savedValue) {
            text = savedValue
        }
    }

    LaunchedEffect(text, dirty) {
        if (dirty && error == null) {
            if (text.trim() == savedValue) {
                dirty = false
            } else {
                delay(800)
                onSaveState(text.trim())
                dirty = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { pendingSaveState?.invoke() }
    }

    OutlinedTextField(
        value = text,
        onValueChange = { next ->
            dirty = true
            text = (if (uppercase) next.uppercase() else next).take(maxLength)
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        placeholder = { Text(placeholder, color = TextMuted) },
        singleLine = true,
        isError = error != null,
        supportingText = when {
            error != null -> {
                { Text(error, color = AlertRed) }
            }
            helperText != null -> {
                { Text(helperText, color = TextMuted) }
            }
            else -> null
        },
        keyboardOptions = KeyboardOptions(capitalization = capitalization),
        shape = RoundedCornerShape(12.dp),
        colors = semaforoFieldColors(),
        modifier = modifier
            .onFocusChanged { state ->
                val wasFocused = focused
                focused = state.isFocused
                if (wasFocused && !state.isFocused) {
                    pendingSaveState?.invoke()
                    if (error == null) dirty = false
                }
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    )
}

/** Validação de faixa simples com mensagens da especificação. */
internal fun rangeValidator(
    min: Double,
    max: Double,
    unit: String,
    allowEmpty: Boolean = false
): (Double?) -> String? = { value ->
    when {
        value == null -> if (allowEmpty) null else "Preencha um valor."
        value < min -> "Mínimo de ${settingsDecimal(min)} $unit."
        value > max -> "Máximo de ${settingsDecimal(max)} $unit."
        else -> null
    }
}
