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

    /**
     * Quantidade a lançar no abastecimento. Usa a quantidade digitada quando
     * válida; se o campo estiver em branco e for combustão, estima pelo total
     * pago e pelo preço de referência (R$/L) configurado no app. Recarga
     * elétrica não tem preço de referência por kWh, então exige a quantidade.
     *
     * Retornar null significa "não lance": a UI mostra o aviso, nunca grava um
     * abastecimento com quantidade inventada.
     */
    fun resolveAmount(
        typedAmount: Double?,
        totalPaidBrl: Double,
        referenceUnitPriceBrl: Double,
        isElectric: Boolean
    ): Double? {
        if (typedAmount != null && typedAmount.isFinite() && typedAmount > 0.0) return typedAmount
        if (isElectric) return null
        return amountFromTotalAndUnitPrice(totalPaidBrl, referenceUnitPriceBrl)
    }
}
