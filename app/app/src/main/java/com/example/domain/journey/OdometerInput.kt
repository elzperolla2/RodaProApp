package com.example.domain.journey

/**
 * Leitura e validacao de odometro digitado pelo motorista.
 *
 * O teclado numerico do Android e o habito brasileiro geram entradas como
 * "193.166" (cento e noventa e tres mil, cento e sessenta e seis km) que o
 * parse ingenuo (`toDoubleOrNull`) lia como 193,166 km. Isso gerava turnos com
 * centenas de milhares de km e valores negativos absurdos no painel.
 */
object OdometerInput {

    /** Limite de sanidade para o odometro de um veiculo de passeio. */
    const val MAX_PLAUSIBLE_ODOMETER_KM: Double = 2_000_000.0

    /** Nenhum turno de aplicativo roda mais que isso em um dia. */
    const val MAX_PLAUSIBLE_SHIFT_DISTANCE_KM: Double = 1_500.0

    /**
     * Converte o texto digitado em km.
     *
     * Regras:
     * - "193.166" / "193,166" / "193 166" -> 193166.0 (separador de milhar)
     * - "1.234.567" -> 1234567.0
     * - "193.166,5" / "193,166.5" -> 193166.5 (o ultimo separador e o decimal)
     * - "45,2" / "45.2" -> 45.2 (casa decimal)
     * - "1234.567" -> 1234.567 (prefixo com 4+ digitos: e casa decimal)
     */
    fun parseKm(raw: String): Double? {
        val cleaned = raw
            .trim()
            .replace(" ", "")
            .replace("km", "", ignoreCase = true)
            .removePrefix("+")
        if (cleaned.isEmpty()) return null
        if (cleaned.any { !it.isDigit() && it != '.' && it != ',' }) return null

        val lastDot = cleaned.lastIndexOf('.')
        val lastComma = cleaned.lastIndexOf(',')
        val normalized = when {
            lastDot >= 0 && lastComma >= 0 -> {
                // O separador mais a direita e o decimal.
                val decimal = if (lastComma > lastDot) ',' else '.'
                val thousands = if (decimal == ',') '.' else ','
                cleaned.replace(thousands.toString(), "").replace(decimal, '.')
            }
            lastComma >= 0 -> normalizeSingleSeparator(cleaned, ',')
            lastDot >= 0 -> normalizeSingleSeparator(cleaned, '.')
            else -> cleaned
        }

        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    }

    private fun normalizeSingleSeparator(text: String, separator: Char): String {
        val occurrences = text.count { it == separator }
        if (occurrences > 1) {
            // "1.234.567" -> separador de milhar repetido.
            return text.replace(separator.toString(), "")
        }
        val parts = text.split(separator)
        if (parts.size != 2 || parts[0].isEmpty() || parts[1].isEmpty()) return text
        val prefix = parts[0]
        val suffix = parts[1]
        val looksLikeThousands = prefix.length <= 3 &&
            suffix.length == 3 &&
            prefix.all { it.isDigit() } &&
            suffix.all { it.isDigit() }
        return if (looksLikeThousands) prefix + suffix else text.replace(separator, '.')
    }

    /** Motivo de recusa do odometro inicial, ou null quando esta plausivel. */
    fun validateInitialKm(value: Double): String? = when {
        !value.isFinite() || value < 0.0 ->
            "Informe a quilometragem atual válida em km."
        value > MAX_PLAUSIBLE_ODOMETER_KM ->
            "Quilometragem inicial implausível (${formatKm(value)} km). " +
                "Confira o odômetro do veículo antes de abrir o turno."
        else -> null
    }

    /** Motivo de recusa da distancia de um turno, ou null quando plausivel. */
    fun validateShiftDistanceKm(distanceKm: Double): String? = when {
        !distanceKm.isFinite() || distanceKm < 0.0 ->
            "Distância do turno inválida. Confira os odômetros inicial e final."
        distanceKm > MAX_PLAUSIBLE_SHIFT_DISTANCE_KM ->
            "Distância de ${formatKm(distanceKm)} km é implausível para um turno " +
                "(máximo ${formatKm(MAX_PLAUSIBLE_SHIFT_DISTANCE_KM)} km). " +
                "Confira o odômetro inicial e o final."
        else -> null
    }

    private fun formatKm(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        val whole = rounded.toLong()
        val decimals = kotlin.math.round((rounded - whole) * 10.0).toInt()
        val grouped = whole.toString()
            .reversed()
            .chunked(3)
            .joinToString(".")
            .reversed()
        return if (decimals == 0) grouped else "$grouped,$decimals"
    }
}
