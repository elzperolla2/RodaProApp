package com.example.domain.financial

import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType

/**
 * Regras puras da tela de Custos (Fase C): o rascunho agregado que o
 * motorista edita nunca pode apagar o detalhe já gravado (seguro, IPVA,
 * manutenção mensal, pneus/ano, depreciação, km mensal), nem misturar o
 * consumo de combustão com o elétrico.
 */
object VehicleCostPreservation {

    /** Consumo inicial do rascunho, sempre do campo da propulsão atual. */
    fun initialConsumption(profile: VehicleProfileEntity?): Double {
        if (profile == null) return 0.0
        val propulsion = runCatching { VehiclePropulsionType.valueOf(profile.propulsionType) }
            .getOrDefault(VehiclePropulsionType.COMBUSTION)
        return if (propulsion == VehiclePropulsionType.ELECTRIC) {
            profile.referenceEfficiencyKmPerKwh
        } else {
            profile.referenceConsumptionKmPerL
        }
    }

    data class ResolvedCosts(
        val maintenancePerKmBrl: Double,
        val maintenanceMonthlyBrl: Double,
        val tireCostPerKmBrl: Double,
        val tiresYearlyBrl: Double,
        val depreciationPerKmBrl: Double,
        val financingMonthlyBrl: Double,
        val insuranceYearlyBrl: Double,
        val ipvaYearlyBrl: Double,
        val monthlyKm: Double
    )

    /**
     * Traduz os agregados editados (manutenção/km, pneus+desgaste/km, fixo
     * mensal) de volta para as colunas, preservando o detalhe existente:
     * - seguro/IPVA/depreciação são mantidos como estão;
     * - manutenção mensal e pneus/ano, quando existem, são recalculados a
     *   partir do agregado editado (nunca zerados);
     * - o financiamento absorve a diferença do fixo mensal editado;
     * - monthlyKm gravado é preservado; a estimativa só entra sem perfil.
     */
    fun resolve(
        profile: VehicleProfileEntity?,
        maintenancePerKmDraft: Double,
        tiresWearPerKmDraft: Double,
        fixedMonthlyDraft: Double,
        estimatedMonthlyKm: Double
    ): ResolvedCosts {
        val monthlyKm = (profile?.monthlyKm ?: 0.0).takeIf { it > 0.0 }
            ?: estimatedMonthlyKm.coerceAtLeast(100.0)
        val depreciation = (profile?.depreciationPerKmBrl ?: 0.0).coerceAtLeast(0.0)
        val insuranceYearly = (profile?.insuranceYearlyBrl ?: 0.0).coerceAtLeast(0.0)
        val ipvaYearly = (profile?.ipvaYearlyBrl ?: 0.0).coerceAtLeast(0.0)

        val maintenanceDraft = maintenancePerKmDraft.coerceAtLeast(0.0)
        val existingMaintenanceMonthly = (profile?.maintenanceMonthlyBrl ?: 0.0).coerceAtLeast(0.0)
        val maintenanceMonthly = if (existingMaintenanceMonthly > 0.0) {
            maintenanceDraft * monthlyKm
        } else {
            0.0
        }

        val tireOnlyPerKm = (tiresWearPerKmDraft.coerceAtLeast(0.0) - depreciation)
            .coerceAtLeast(0.0)
        val existingTiresYearly = (profile?.tiresYearlyBrl ?: 0.0).coerceAtLeast(0.0)
        val tiresYearly = if (existingTiresYearly > 0.0) {
            tireOnlyPerKm * monthlyKm * 12.0
        } else {
            0.0
        }

        val insuranceIpvaMonthly = (insuranceYearly + ipvaYearly) / 12.0
        val financingMonthly = (fixedMonthlyDraft.coerceAtLeast(0.0) - insuranceIpvaMonthly)
            .coerceAtLeast(0.0)

        return ResolvedCosts(
            maintenancePerKmBrl = maintenanceDraft,
            maintenanceMonthlyBrl = maintenanceMonthly,
            tireCostPerKmBrl = tireOnlyPerKm,
            tiresYearlyBrl = tiresYearly,
            depreciationPerKmBrl = depreciation,
            financingMonthlyBrl = financingMonthly,
            insuranceYearlyBrl = insuranceYearly,
            ipvaYearlyBrl = ipvaYearly,
            monthlyKm = monthlyKm
        )
    }
}
