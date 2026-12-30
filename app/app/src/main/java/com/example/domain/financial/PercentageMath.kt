package com.example.domain.financial

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Helper puro para arredondamento consistente de percentuais inteiros.
 * Usa o método dos maiores restos (Hamilton) quando uma lista de fatias
 * precisa somar exatamente 100%.
 */
object PercentageMath {

    fun roundPercentInt(numerator: Double, denominator: Double): Int {
        if (!numerator.isFinite() || !denominator.isFinite() || denominator <= 0.0) return 0
        return ((numerator / denominator) * 100.0).roundToInt()
    }

    fun roundPercentInt(numerator: Int, denominator: Int): Int {
        if (denominator <= 0) return 0
        return ((numerator.toDouble() / denominator.toDouble()) * 100.0).roundToInt()
    }

    /**
     * Distribui 100 pontos percentuais inteiros entre contagens/valores não negativos
     * garantindo soma exata de 100% quando a soma total for positiva.
     */
    fun largestRemainderPercents(values: List<Double>): List<Int> {
        if (values.isEmpty()) return emptyList()
        val sanitized = values.map { if (it.isFinite() && it > 0.0) it else 0.0 }
        val total = sanitized.sum()
        if (total <= 0.0) return List(values.size) { 0 }

        val raw = sanitized.map { (it / total) * 100.0 }
        val floors = raw.map { floor(it).toInt() }.toMutableList()
        val remainder = (100 - floors.sum()).coerceAtLeast(0)

        if (remainder > 0) {
            val rankedIndices = raw.indices
                .sortedWith(
                    compareByDescending<Int> { raw[it] - floors[it] }
                        .thenByDescending { sanitized[it] }
                        .thenBy { it }
                )
            for (i in 0 until remainder) {
                val targetIdx = rankedIndices[i % rankedIndices.size]
                floors[targetIdx] += 1
            }
        }
        return floors
    }

    fun largestRemainderIntPercents(counts: List<Int>): List<Int> =
        largestRemainderPercents(counts.map { it.coerceAtLeast(0).toDouble() })
}
