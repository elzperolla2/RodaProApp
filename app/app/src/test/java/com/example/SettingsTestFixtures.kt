package com.example

import android.content.Context
import com.example.core.network.HttpsClientFactory
import com.example.core.security.DriverProfile
import com.example.core.security.ResilientCryptoManager
import com.example.core.security.SecureSessionStore
import com.example.core.update.AppUpdateManager
import com.example.data.local.MaintenanceCategory
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.domain.financial.CalendarDayStatus
import com.example.domain.financial.CalendarDaySummary
import com.example.domain.financial.MonthCalendarReport
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.financial.MonthlyPaceStatus
import com.example.domain.financial.VehicleIndicators
import com.example.domain.maintenance.MaintenanceAlertStatus
import com.example.domain.maintenance.MaintenanceItemEvaluation
import com.example.domain.maintenance.MaintenanceSummary
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.PlatformSpec
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.sections.SectionsUiState
import java.util.Calendar

/**
 * Estado realista compartilhado pelos prints e testes de navegação das
 * Fases D+E: valores plausíveis de um motorista, sem zeros em tudo.
 */
internal object SettingsTestFixtures {

    fun updateManager(context: Context): AppUpdateManager = AppUpdateManager(
        context,
        SecureSessionStore(context, ResilientCryptoManager(context)),
        HttpsClientFactory { null }
    )

    fun uiState(): SectionsUiState {
        // Catálogo de plataformas é remoto; nos prints/testes semeia exemplos.
        PlatformCatalog.setRemoteSpecs(
            listOf(
                PlatformSpec("uber", "Uber", RidePlatform.UBER, "com.ubercab.driver", listOf("uber"), PlatformBotMode.AUTO),
                PlatformSpec("99", "99", RidePlatform.NINE_NINE, "com.taxis99.driver", listOf("99"), PlatformBotMode.AUTO),
                PlatformSpec("indrive", "inDrive", RidePlatform.INDRIVE, "sinet.startup.inDriver", listOf("indrive"), PlatformBotMode.MANUAL)
            )
        )
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            floatingBotBubbleEnabled = true,
            dailyGoalBrl = 200.0,
            monthlyGoalBrl = 5200.0,
            plannedWorkDaysPerMonth = 26
        )
        val profile = VehicleProfileEntity(
            driverId = "driver-print",
            vehicleModel = "Chevrolet Onix 1.0",
            plate = "ABC1D23",
            tankCapacityLiters = 44.0,
            referenceConsumptionKmPerL = 11.5,
            dailyFixedCostBrl = 18.0,
            maintenanceCostPerKmBrl = 0.12,
            currentOdometerKm = 86540.0,
            tireCostPerKmBrl = 0.05,
            depreciationPerKmBrl = 0.18,
            fuelPricePerLiterBrl = 6.29,
            financingMonthlyBrl = 850.0,
            insuranceYearlyBrl = 2400.0,
            ipvaYearlyBrl = 1450.0,
            workDaysPerMonth = 26,
            maintenanceMonthlyBrl = 300.0,
            tiresYearlyBrl = 1600.0,
            monthlyKm = 3200.0
        )
        val maintenanceItems = listOf(
            MaintenanceItemEntity(
                id = 1, driverId = "driver-print", title = "Troca de óleo e filtro",
                category = MaintenanceCategory.MOTOR.name,
                intervalKm = 10000.0, lastServiceOdometerKm = 79000.0,
                lastServiceCostBrl = 320.0
            ),
            MaintenanceItemEntity(
                id = 2, driverId = "driver-print", title = "Rodízio e balanceamento",
                category = MaintenanceCategory.PNEUS.name,
                intervalKm = 10000.0, lastServiceOdometerKm = 78000.0,
                lastServiceCostBrl = 120.0
            ),
            MaintenanceItemEntity(
                id = 3, driverId = "driver-print", title = "Pastilhas de freio",
                category = MaintenanceCategory.FREIOS.name,
                intervalKm = 30000.0, lastServiceOdometerKm = 65000.0,
                lastServiceCostBrl = 280.0
            )
        )
        val evaluated = listOf(
            MaintenanceItemEvaluation(maintenanceItems[0], 7540.0, 2460.0, 0.75f, MaintenanceAlertStatus.EM_DIA),
            MaintenanceItemEvaluation(maintenanceItems[1], 8540.0, 1460.0, 0.85f, MaintenanceAlertStatus.ATENCAO),
            MaintenanceItemEvaluation(maintenanceItems[2], 21540.0, 8460.0, 0.72f, MaintenanceAlertStatus.EM_DIA)
        )
        val days = (1..daysInMonth).map { day ->
            val worked = day <= today && day % 7 != 0
            val gross = if (worked) 165.0 + (day * 37 % 110) else 0.0
            CalendarDaySummary(
                dayOfMonth = day,
                fullDateLabel = "$day do mês",
                shortDateLabel = day.toString(),
                isToday = day == today,
                isFuture = day > today,
                ridesCount = if (worked) 14 + day % 9 else 0,
                grossRevenueBrl = gross,
                netEarningsBrl = gross * 0.82,
                estimatedCostsBrl = gross * 0.30,
                realNetProfitBrl = gross * 0.52,
                distanceKm = if (worked) 118.0 + day % 40 else 0.0,
                workedMinutes = if (worked) 480 + day % 120 else 0,
                earningsPerKmBrl = if (worked) 1.85 else null,
                earningsPerHourBrl = if (worked) 31.0 else null,
                dailyGoalTargetBrl = 200.0,
                selectedMetricValueBrl = gross,
                goalAttainmentPercent = gross / 2.0,
                status = when {
                    !worked -> CalendarDayStatus.NONE
                    gross >= 200.0 -> CalendarDayStatus.GOAL_MET
                    else -> CalendarDayStatus.PARTIAL
                },
                rides = emptyList(),
                platformBreakdowns = emptyList()
            )
        }
        return SectionsUiState(
            driver = DriverProfile(
                id = "driver-print",
                fullName = "Motorista Exemplo",
                username = "motorista.exemplo",
                email = "motorista@exemplo.com.br",
                city = "Ji-Paraná - RO",
                subscriptionPlan = "Mensal",
                subscriptionStatus = "ativa"
            ),
            monthlyAnalytics = MonthlyGoalAnalytics(
                monthLabel = "Mês atual",
                monthlyGoalBrl = 5200.0,
                plannedWorkDaysPerMonth = 26,
                baseDailyGoalBrl = 200.0,
                adjustedDailyGoalTodayBrl = 214.0,
                carryoverDeltaBrl = 126.0,
                carryoverEnabled = true,
                monthEarnedGrossBrl = 3380.0,
                monthEarnedNetRealBrl = 2780.0,
                todayEarnedBrl = 142.0,
                remainingMonthlyTargetBrl = 1820.0,
                remainingWorkDaysIncludingToday = 9,
                workedDaysCount = 17,
                monthRidesCount = 286,
                monthDistanceKm = 2240.0,
                monthMinutes = 8640,
                currentDailyAverageBrl = 198.8,
                projectedMonthEndBrl = 5168.0,
                projectedAttainmentPercent = 99.4,
                monthAttainmentPercent = 65.0,
                averagePerKmBrl = 1.51,
                averagePerHourBrl = 23.5,
                bestDaySummary = "Melhor dia: R$ 312,00",
                paceStatus = MonthlyPaceStatus.NO_RITMO
            ),
            calendarReport = MonthCalendarReport(
                year = cal.get(Calendar.YEAR),
                monthZeroBased = cal.get(Calendar.MONTH),
                monthTitle = "Mês atual",
                firstDaySundayOffset = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                }.get(Calendar.DAY_OF_WEEK) - 1,
                days = days,
                workedDaysCount = days.count { it.ridesCount > 0 },
                goalMetDaysCount = days.count { it.status == CalendarDayStatus.GOAL_MET },
                totalMonthSelectedBrl = days.sumOf { it.grossRevenueBrl },
                totalMonthRides = days.sumOf { it.ridesCount },
                totalMonthDistanceKm = days.sumOf { it.distanceKm },
                bestDayOfMonth = days.maxByOrNull { it.grossRevenueBrl }?.dayOfMonth,
                bestDayValueBrl = days.maxOf { it.grossRevenueBrl },
                totalMonthGrossBrl = days.sumOf { it.grossRevenueBrl },
                totalMonthRealNetBrl = days.sumOf { it.realNetProfitBrl }
            ),
            selectedCalendarDay = today,
            vehicleIndicators = VehicleIndicators(
                averageConsumptionKmPerL = 11.5,
                estimatedAutonomyKm = 506.0,
                costPerKmBrl = 1.02,
                latestFuelPricePerL = 6.29,
                dataOriginLabel = "Perfil do veículo",
                fuelCostPerKmBrl = 0.55,
                maintenanceCostPerKmBrl = 0.12,
                tireCostPerKmBrl = 0.05,
                depreciationPerKmBrl = 0.18
            ),
            maintenanceSummary = MaintenanceSummary(
                liveVehicleOdometerKm = 86540.0,
                totalSpentBrl = 3240.0,
                measuredMaintenanceCostPerKmBrl = 0.11,
                overdueCount = 0,
                warningCount = 1,
                evaluatedItems = evaluated
            ),
            maintenanceItems = maintenanceItems,
            neighborhoodRules = listOf(
                NeighborhoodRuleEntity(1, "Centro", "centro", NeighborhoodRisk.BOM.name),
                NeighborhoodRuleEntity(2, "Jardim Aurélio Bernardi", "jardim aurelio bernardi", NeighborhoodRisk.MEDIO.name),
                NeighborhoodRuleEntity(3, "Bairro União", "bairro uniao", NeighborhoodRisk.BOM.name)
            ),
            overlayRobotConfig = config,
            vehicleProfile = profile,
            configuredHttpsUrl = "https://servidor.exemplo.com.br",
            isOnline = true
        )
    }
}
