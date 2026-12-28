package com.example.domain

/**
 * Leitor único de números digitados pelo motorista em pt-BR.
 *
 * Aceita "5.200,00" (ponto de milhar + vírgula decimal), "200,00",
 * "5.200" (milhar sem decimais), "5.20" (ponto decimal de teclado) e
 * inteiros puros. Qualquer outra coisa é inválida e retorna null, para
 * nunca gravar um valor errado a partir de texto quebrado.
 */
object PtBrNumber {

    private val thousandsPattern = Regex("""\d{1,3}(\.\d{3})+""")
    private val groupedIntegerPattern = Regex("""\d{1,3}(\.\d{3})*""")

    fun parseOrNull(text: String): Double? {
        var trimmed = text.trim()
            .removePrefix("R$")
            .trim()
            .replace(" ", "")
        if (trimmed.isEmpty()) return null
        val negative = trimmed.startsWith("-")
        if (negative || trimmed.startsWith("+")) {
            trimmed = trimmed.drop(1)
        }
        if (trimmed.isEmpty() || trimmed.any { !it.isDigit() && it != ',' && it != '.' }) {
            return null
        }
        val normalized = when {
            trimmed.contains(',') -> {
                if (trimmed.count { it == ',' } != 1) return null
                val (integerPart, fractionPart) = trimmed.split(",")
                if (fractionPart.isEmpty() || fractionPart.any { !it.isDigit() }) return null
                val integerDigits = when {
                    integerPart.isEmpty() -> "0"
                    integerPart.all { it.isDigit() } -> integerPart
                    groupedIntegerPattern.matches(integerPart) -> integerPart.replace(".", "")
                    else -> return null
                }
                "$integerDigits.$fractionPart"
            }
            trimmed.contains('.') -> when {
                thousandsPattern.matches(trimmed) -> trimmed.replace(".", "")
                trimmed.count { it == '.' } == 1 -> trimmed
                else -> return null
            }
            else -> trimmed
        }
        val value = normalized.toDoubleOrNull() ?: return null
        return if (negative) -value else value
    }

    /** Campo em branco ou inválido vira 0, como os rascunhos de custo esperam. */
    fun parseOrZero(text: String): Double = parseOrNull(text) ?: 0.0
}
