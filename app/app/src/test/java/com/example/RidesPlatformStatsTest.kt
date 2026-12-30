package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import com.example.data.local.CaptureSource
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.RideRecordState
import com.example.ui.sections.PlatformRankCriterion
import com.example.ui.sections.PlatformStatMetricMode
import com.example.ui.sections.RidesScreen
import com.example.ui.sections.SectionsUiState
import com.example.ui.sections.computeRidesPlatformStats
import com.example.ui.theme.RodaNorteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class RidesPlatformStatsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun sampleRide(
        id: Long,
        platform: String,
        gross: Double,
        state: RideRecordState,
        tripKm: Double = 5.0
    ): RideEntity = RideEntity(
        id = id,
        driverId = "driver_1",
        journeyId = 1L,
        platform = platform,
        grossAmount = gross,
        platformFeeAmount = 0.0,
        netPlatformAmount = gross,
        distanceKm = tripKm,
        durationMinutes = 12,
        captureSource = CaptureSource.AUTO_CAPTURE.name,
        estimatedCostBrl = 4.0,
        estimatedNetProfitBrl = gross - 4.0,
        timestampMillis = System.currentTimeMillis() - id * 60_000L,
        rideState = state.name,
        pickupDistanceKm = 1.0,
        originText = "Centro",
        destinationText = "Dois de Abril"
    )

    @Test
    fun `computeRidesPlatformStats ranks both by best per km and by most volume per platform`() {
        // Urbano tem mais volume (3 tocadas, ~R$ 3,05/km), RápidoC paga melhor por km (1 corrida de R$ 27 / 6km = R$ 4,50/km)
        val touched = listOf(
            sampleRide(1, RidePlatform.URBANO.name, 18.0, RideRecordState.TOCADA, tripKm = 5.0),
            sampleRide(2, "Urbano Norte", 22.0, RideRecordState.TOCADA, tripKm = 5.0),
            sampleRide(3, RidePlatform.URBANO.name, 15.0, RideRecordState.TOCADA, tripKm = 5.0),
            sampleRide(4, RidePlatform.RAPIDOC.name, 27.0, RideRecordState.TOCADA, tripKm = 5.0),
            sampleRide(5, "99", 12.0, RideRecordState.TOCADA, tripKm = 5.0)
        )
        val registered = listOf(
            sampleRide(10, RidePlatform.RAPIDOC.name, 25.0, RideRecordState.REGISTRADA),
            sampleRide(11, RidePlatform.RAPIDOC.name, 28.0, RideRecordState.REGISTRADA),
            sampleRide(12, RidePlatform.URBANO.name, 20.0, RideRecordState.REGISTRADA)
        )

        val bestPerKm = computeRidesPlatformStats(
            registered,
            touched,
            PlatformStatMetricMode.TOCADAS,
            PlatformRankCriterion.BEST_PER_KM
        )
        assertNotNull(bestPerKm.leader)
        assertEquals(RidePlatform.RAPIDOC, bestPerKm.leader!!.platform)
        assertEquals(4.50, bestPerKm.leader!!.avgPerKmBrl, 0.01)

        val mostVolume = computeRidesPlatformStats(
            registered,
            touched,
            PlatformStatMetricMode.TOCADAS,
            PlatformRankCriterion.MOST_VOLUME
        )
        assertEquals(5, mostVolume.totalTouched)
        assertEquals(3, mostVolume.totalAccepted)
        assertNotNull(mostVolume.leader)
        assertEquals(RidePlatform.URBANO, mostVolume.leader!!.platform)
        assertEquals(3, mostVolume.leader!!.activeCount)
        assertEquals(1, mostVolume.leader!!.acceptedCount)
        assertEquals(60f, mostVolume.leader!!.sharePercent, 0.01f)

        val acceptedSummary = computeRidesPlatformStats(
            registered,
            touched,
            PlatformStatMetricMode.ACEITAS,
            PlatformRankCriterion.MOST_VOLUME
        )
        assertNotNull(acceptedSummary.leader)
        assertEquals(RidePlatform.RAPIDOC, acceptedSummary.leader!!.platform)
        assertEquals(2, acceptedSummary.leader!!.activeCount)
    }

    @Test
    fun `RidesScreen renders clear 1º and 2º ranked platform podium strip and filters without breaking tabs`() {
        val touched = listOf(
            sampleRide(101, RidePlatform.URBANO.name, 18.60, RideRecordState.TOCADA),
            sampleRide(102, RidePlatform.URBANO.name, 16.50, RideRecordState.TOCADA),
            sampleRide(103, RidePlatform.RAPIDOC.name, 13.02, RideRecordState.TOCADA)
        )
        val registered = listOf(
            sampleRide(201, RidePlatform.RAPIDOC.name, 24.00, RideRecordState.REGISTRADA)
        )

        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize()) {
                    RidesScreen(
                        uiState = SectionsUiState(
                            registeredRides = registered,
                            touchedRides = touched,
                            dayViewStartMillis = 0L
                        ),
                        snackbarHostState = remember { SnackbarHostState() },
                        onRegisterRide = { _, _, _, _, _, _, _, _, _, _ -> },
                        onAcceptTouchedRide = {},
                        onDeleteRide = {},
                        onSimulateOfferText = {},
                        onSimulateOfferStructured = { _, _, _, _, _, _, _ -> },
                        onDismissDetectedPreview = {},
                        onClearFeedback = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val cardNode = composeRule.onNodeWithTag("rides_platform_stats_card").assertIsDisplayed()
        val cardBoundsBefore = cardNode.fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        val cardHeightDp = (cardBoundsBefore.bottom - cardBoundsBefore.top) / density
        org.junit.Assert.assertTrue("Expected discreet podium card <= 80dp, got $cardHeightDp", cardHeightDp <= 80f)

        composeRule.onNodeWithTag("rides_tab_registradas").assertIsDisplayed()
        composeRule.onNodeWithTag("rides_tab_tocadas").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_stat_row_urbano").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_stat_row_rapidoc").assertIsDisplayed()
        composeRule.onNodeWithText("1º").assertIsDisplayed()
        composeRule.onNodeWithText("2º").assertIsDisplayed()
        composeRule.onNodeWithText("Urbano").assertIsDisplayed()
        composeRule.onNodeWithText("RápidoC").assertIsDisplayed()

        // Alterna critério entre R$/km e Qtd
        composeRule.onNodeWithTag("platform_stats_mode_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("platform_stats_mode_toggle").performClick()
        composeRule.waitForIdle()

        // Tocar no card de Urbano filtra a lista e exibe chip de limpar filtro
        composeRule.onNodeWithTag("platform_stat_row_urbano").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rides_clear_platform_filter").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("ride_item_103").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("ride_item_101").assertIsDisplayed()

        // Limpa filtro
        composeRule.onNodeWithTag("rides_clear_platform_filter").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ride_item_103").assertIsDisplayed()
    }

    @Test
    fun `scrolling ride offers keeps header summary and platform stats fixed at top`() {
        val touched = (1L..16L).map { idx ->
            sampleRide(
                id = idx,
                platform = if (idx % 2L == 0L) RidePlatform.URBANO.name else RidePlatform.RAPIDOC.name,
                gross = 15.0 + idx,
                state = RideRecordState.TOCADA
            )
        }
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize()) {
                    RidesScreen(
                        uiState = SectionsUiState(
                            registeredRides = emptyList(),
                            touchedRides = touched,
                            dayViewStartMillis = 0L
                        ),
                        snackbarHostState = remember { SnackbarHostState() },
                        onRegisterRide = { _, _, _, _, _, _, _, _, _, _ -> },
                        onAcceptTouchedRide = {},
                        onDeleteRide = {},
                        onSimulateOfferText = {},
                        onSimulateOfferStructured = { _, _, _, _, _, _, _ -> },
                        onDismissDetectedPreview = {},
                        onClearFeedback = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val statsTopBefore = composeRule.onNodeWithTag("rides_platform_stats_card")
            .fetchSemanticsNode().boundsInRoot.top
        val tabsTopBefore = composeRule.onNodeWithTag("rides_tab_tocadas")
            .fetchSemanticsNode().boundsInRoot.top

        composeRule.onNodeWithTag("rides_offers_list").performScrollToIndex(14)
        composeRule.waitForIdle()

        val statsTopAfter = composeRule.onNodeWithTag("rides_platform_stats_card")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        val tabsTopAfter = composeRule.onNodeWithTag("rides_tab_tocadas")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top

        assertEquals(statsTopBefore, statsTopAfter, 1f)
        assertEquals(tabsTopBefore, tabsTopAfter, 1f)
    }
}
