package com.example.domain.maintenance

import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.MaintenanceCategory
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.MaintenanceLogEntity
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType

enum class MaintenanceAlertStatus(val label: String) {
    EM_DIA("Em dia"),
    ATENCAO("Próxima"),
    VENCIDA("Vencida")
}

data class MaintenanceItemEvaluation(
    val item: MaintenanceItemEntity,
    val kmSinceLastService: Double,
    val kmRemaining: Double,
    val wearRatio: Float,
    val status: MaintenanceAlertStatus
)

data class MaintenanceSummary(
    val liveVehicleOdometerKm: Double,
    val totalSpentBrl: Double,
    val measuredMaintenanceCostPerKmBrl: Double?,
    val overdueCount: Int,
    val warningCount: Int,
    val evaluatedItems: List<MaintenanceItemEvaluation>
)

class MaintenanceEngine {

    fun computeLiveOdometerKm(
        vehicleProfile: VehicleProfileEntity?,
        journeys: List<JourneyEntity>
    ): Double {
        val profileOdo = vehicleProfile?.currentOdometerKm ?: 0.0
        val activeJourneyOdo = journeys
            .firstOrNull {
                it.status == JourneyStatus.ACTIVE.name || it.status == JourneyStatus.PAUSED.name
            }
            ?.let { it.startOdometerKm + it.gpsDistanceKm }
            ?: 0.0
        val finishedMaxOdo = journeys
            .mapNotNull { it.endOdometerKm }
            .maxOrNull() ?: 0.0
        return maxOf(profileOdo, activeJourneyOdo, finishedMaxOdo)
    }

    fun evaluate(
        items: List<MaintenanceItemEntity>,
        logs: List<MaintenanceLogEntity>,
        vehicleProfile: VehicleProfileEntity?,
        journeys: List<JourneyEntity>
    ): MaintenanceSummary {
        val liveOdo = computeLiveOdometerKm(vehicleProfile, journeys)
        val totalSpent = logs.sumOf { it.costBrl }

        val evaluated = items.map { item ->
            val interval = item.intervalKm.coerceAtLeast(100.0)
            val kmSince = (liveOdo - item.lastServiceOdometerKm).coerceAtLeast(0.0)
            val kmRemaining = interval - kmSince
            val ratio = (kmSince / interval).toFloat().coerceIn(0f, 1.25f)
            val status = when {
                kmRemaining <= 0.0 -> MaintenanceAlertStatus.VENCIDA
                ratio >= 0.80f || kmRemaining <= 500.0 -> MaintenanceAlertStatus.ATENCAO
                else -> MaintenanceAlertStatus.EM_DIA
            }
            MaintenanceItemEvaluation(
                item = item,
                kmSinceLastService = kmSince,
                kmRemaining = kmRemaining,
                wearRatio = ratio,
                status = status
            )
        }.sortedBy { it.kmRemaining }

        val minLogOdo = logs.minOfOrNull { it.odometerKm }
        val maxSpanKm = if (minLogOdo != null && liveOdo > minLogOdo) {
            liveOdo - minLogOdo
        } else {
            journeys.sumOf { maxOf(it.distanceKm, it.gpsDistanceKm) }
        }
        val measuredCostPerKm = if (totalSpent > 0.0 && maxSpanKm > 100.0) {
            totalSpent / maxSpanKm
        } else {
            null
        }

        return MaintenanceSummary(
            liveVehicleOdometerKm = liveOdo,
            totalSpentBrl = totalSpent,
            measuredMaintenanceCostPerKmBrl = measuredCostPerKm,
            overdueCount = evaluated.count { it.status == MaintenanceAlertStatus.VENCIDA },
            warningCount = evaluated.count { it.status == MaintenanceAlertStatus.ATENCAO },
            evaluatedItems = evaluated
        )
    }

    fun suggestedTemplates(
        driverId: String,
        currentOdometerKm: Double,
        propulsionType: VehiclePropulsionType
    ): List<MaintenanceItemEntity> {
        val common = listOf(
            MaintenanceItemEntity(
                driverId = driverId,
                title = "Rodízio e alinhamento de pneus",
                category = MaintenanceCategory.PNEUS.name,
                intervalKm = 10000.0,
                lastServiceOdometerKm = currentOdometerKm,
                notes = "Calibragem semanal e balanceamento"
            ),
            MaintenanceItemEntity(
                driverId = driverId,
                title = "Pastilhas e sistema de freios",
                category = MaintenanceCategory.FREIOS.name,
                intervalKm = if (propulsionType == VehiclePropulsionType.ELECTRIC) 35000.0 else 20000.0,
                lastServiceOdometerKm = currentOdometerKm,
                notes = if (propulsionType == VehiclePropulsionType.ELECTRIC) {
                    "Menor desgaste devido à frenagem regenerativa"
                } else {
                    "Inspeção de pastilhas, discos e fluido"
                }
            ),
            MaintenanceItemEntity(
                driverId = driverId,
                title = "Filtro de ar-condicionado (cabine)",
                category = MaintenanceCategory.GERAL.name,
                intervalKm = 15000.0,
                lastServiceOdometerKm = currentOdometerKm,
                notes = "Essencial para conforto dos passageiros"
            )
        )

        val specific = when (propulsionType) {
            VehiclePropulsionType.ELECTRIC -> listOf(
                MaintenanceItemEntity(
                    driverId = driverId,
                    title = "Fluido de arrefecimento da bateria HV",
                    category = MaintenanceCategory.BATERIA_EV.name,
                    intervalKm = 40000.0,
                    lastServiceOdometerKm = currentOdometerKm,
                    notes = "Verificação térmica da bateria e inversor"
                ),
                MaintenanceItemEntity(
                    driverId = driverId,
                    title = "Óleo da caixa redutora (EV)",
                    category = MaintenanceCategory.BATERIA_EV.name,
                    intervalKm = 60000.0,
                    lastServiceOdometerKm = currentOdometerKm,
                    notes = "Troca preventiva da transmissão elétrica"
                )
            )
            VehiclePropulsionType.HYBRID -> listOf(
                MaintenanceItemEntity(
                    driverId = driverId,
                    title = "Troca de óleo e filtro (Motor Híbrido)",
                    category = MaintenanceCategory.MOTOR.name,
                    intervalKm = 10000.0,
                    lastServiceOdometerKm = currentOdometerKm,
                    notes = "Óleo sintético especificado pelo fabricante"
                ),
                MaintenanceItemEntity(
                    driverId = driverId,
                    title = "Arrefecimento do inversor/bateria",
                    category = MaintenanceCategory.BATERIA_EV.name,
                    intervalKm = 40000.0,
                    lastServiceOdometerKm = currentOdometerKm,
                    notes = "Limpeza da ventilação da bateria híbrida"
                )
            )
            VehiclePropulsionType.COMBUSTION -> listOf(
                MaintenanceItemEntity(
                    driverId = driverId,
                    title = "Troca de óleo e filtro de óleo",
                    category = MaintenanceCategory.MOTOR.name,
                    intervalKm = 10000.0,
                    lastServiceOdometerKm = currentOdometerKm,
                    notes = "Monitoramento automático pelo GPS/odômetro"
                ),
                MaintenanceItemEntity(
                    driverId = driverId,
                    title = "Revisão de suspensão e amortecedores",
                    category = MaintenanceCategory.SUSPENSAO.name,
                    intervalKm = 25000.0,
                    lastServiceOdometerKm = currentOdometerKm,
                    notes = "Pivôs, bieletas e buchas"
                )
            )
        }
        return specific + common
    }
}
