package com.example

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.local.CaptureSource
import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.financial.PeriodMetricsSummary
import com.example.domain.financial.PlatformBreakdown
import com.example.domain.financial.VehicleIndicators
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.RideRecordState
import com.example.ui.sections.DailyChartBar
import com.example.ui.sections.MetricsPeriod
import com.example.ui.sections.MetricsScreen
import com.example.ui.sections.SectionsUiState
import com.example.ui.theme.RodaNorteTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class MetricsChartsTabTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun sampleRide(
        id: Long,
        platform: RidePlatform,
        gross: Double,
        cost: Double,
        neighborhood: String,
        state: RideRecordState,
        minutesAgo: Long
    ): RideEntity = RideEntity(
        id = id,
        driverId = "driver_1",
        journeyId = 1L,
        platform = platform.name,
        grossAmount = gross,
        platformFeeAmount = 0.0,
        netPlatformAmount = gross,
        distanceKm = 6.0,
        durationMinutes = 14,
        captureSource = CaptureSource.AUTO_CAPTURE.name,
        estimatedCostBrl = cost,
        estimatedNetProfitBrl = gross - cost,
        timestampMillis = System.currentTimeMillis() - minutesAgo * 60_000L,
        rideState = state.name,
        pickupDistanceKm = 1.0,
        originText = "Centro",
        destinationText = neighborhood,
        destinationNeighborhood = neighborhood,
        destinationRisk = NeighborhoodRisk.BOM.name
    )

    @Test
    fun `graficos tab renders empty state safely and toggles real vs gross mode`() {
        var realMode by mutableStateOf(true)
        composeRule.setContent {
            RodaNorteTheme {
                MetricsScreen(
                    uiState = SectionsUiState(showRealMetricsMode = realMode),
                    onSelectPeriod = {},
                    onToggleRealMode = { realMode = it }
                )
            }
        }

        composeRule.onNodeWithTag("metrics_subtab_graficos").performClick()
        composeRule.onNodeWithText("Gráficos de Métricas").assertIsDisplayed()
        composeRule.onNodeWithTag("metrics_charts_tab").assertIsDisplayed()
        composeRule.onNodeWithTag("metrics_speedometer_card").assertIsDisplayed()

        composeRule.onNodeWithTag("metrics_charts_mode_toggle").performClick()
        assertFalse(realMode)
        composeRule.onNodeWithText("Modo Bruto").assertIsDisplayed()

        composeRule.onNodeWithTag("metrics_charts_mode_toggle").performClick()
        assertTrue(realMode)
        composeRule.onNodeWithText("Modo Real").assertIsDisplayed()
    }

    @Test
    fun `graficos tab displays all animated chart sections with populated driver data`() {
        val now = System.currentTimeMillis()
        val accepted = listOf(
            sampleRide(1L, RidePlatform.URBANO, 24.0, 4.2, "Centro", RideRecordState.REGISTRADA, 30),
            sampleRide(2L, RidePlatform.RAPIDOC, 31.0, 5.0, "Dois de Abril", RideRecordState.REGISTRADA, 95),
            sampleRide(3L, RidePlatform.UBER, 18.0, 4.5, "Nova Brasília", RideRecordState.REGISTRADA, 180)
        )
        val touched = listOf(
            sampleRide(4L, RidePlatform.NINE_NINE, 7.5, 5.5, "Casa Preta", RideRecordState.TOCADA, 40)
        )
        val breakdowns = listOf(
            PlatformBreakdown("RAPIDOC", "RápidoC", 1, 31.0, 31.0, 5.0, 26.0, 43.8),
            PlatformBreakdown("URBANO", "Urbano", 1, 24.0, 24.0, 4.2, 19.8, 33.4),
            PlatformBreakdown("UBER", "Uber", 1, 18.0, 18.0, 4.5, 13.5, 22.8)
        )
        val metrics = PeriodMetricsSummary(
            label = "Hoje",
            grossRevenueBrl = 73.0,
            netRideEarningsBrl = 73.0,
            estimatedCostsBrl = 19.2,
            realNetProfitBrl = 53.8,
            ridesCount = 3,
            totalDistanceKm = 21.0,
            totalMinutes = 42,
            earningsPerKmBrl = 3.47,
            earningsPerHourBrl = 104.2,
            profitMarginPercent = 73.7,
            averageConsumptionKmPerL = 10.5,
            fixedCostsAccumulatedBrl = 4.0,
            extraExpensesBrl = 1.5,
            platformBreakdowns = breakdowns
        )
        val uiState = SectionsUiState(
            selectedPeriod = MetricsPeriod.WEEKLY,
            showRealMetricsMode = true,
            hasOpenJourney = true,
            periodMetrics = metrics,
            vehicleIndicators = VehicleIndicators(0.65, 10.5, 6.29, null, null),
            dailyChartBars = listOf(
                DailyChartBar("Seg", 140.0, 32.0),
                DailyChartBar("Ter", 190.0, 41.0),
                DailyChartBar("Qua", 220.0, 45.0)
            ),
            registeredRides = accepted,
            touchedRides = touched,
            neighborhoodRules = listOf(
                NeighborhoodRuleEntity(name = "Centro", normalizedName = "centro", riskLevel = NeighborhoodRisk.BOM.name, updatedAtMillis = now)
            )
        )

        composeRule.setContent {
            RodaNorteTheme {
                MetricsScreen(
                    uiState = uiState,
                    onSelectPeriod = {},
                    onToggleRealMode = {}
                )
            }
        }

        composeRule.onNodeWithTag("metrics_subtab_graficos").performClick()
        composeRule.onNodeWithTag("metrics_speedometer_card").assertIsDisplayed()

        // Switch evolution chart style between Curve and Bars
        composeRule.onNodeWithTag("chart_evolution_advanced").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("metrics_evolution_bars").performClick()
        composeRule.onNodeWithTag("metrics_evolution_curve").performClick()

        // Switch gauge page in cockpit card
        composeRule.onNodeWithTag("thermometer_mode_hourly_pace").performScrollTo().performClick()

        // Verify all analytical charts exist and render cleanly
        composeRule.onNodeWithTag("chart_platform_donut").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("chart_hourly_rhythm").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("chart_financial_xray").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("chart_offers_quality_radar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("chart_neighborhood_performance").performScrollTo().assertIsDisplayed()
    }
}
