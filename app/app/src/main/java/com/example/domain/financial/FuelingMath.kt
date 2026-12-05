package com.example.domain.financial

/**
 * Regra pura do abastecimento: o motorista informa o total pago e o preço por
 * litro/kWh; a quantidade é calculada aqui. Valores inválidos retornam null
 * (a UI decide como avisar), nunca um número inventado.
 */
object FuelingMath {

    fun amountFromTotalAndUnitPrice(
        totalPaidBrl: Double,
        unitPriceBrl: Double
    ): Double? {
        if (!totalPaidBrl.isFinite() || !unitPriceBrl.isFinite()) return null
        if (totalPaidBrl <= 0.0 || unitPriceBrl <= 0.0) return null
        return totalPaidBrl / unitPriceBrl
    }
}
