package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.example.core.security.DriverProfile
import com.example.data.local.MapZoneEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.MapZoneBlockMode
import com.example.domain.rides.MapZoneShape
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.PlatformSpec
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotCaptureEvent
import com.example.domain.rides.RobotRuntimeController
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.sections.RobotScreen
import com.example.ui.theme.RodaNorteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class RobotScreenRedesignTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun seedPlatformsAndRuntime() {
        PlatformCatalog.setRemoteSpecs(
            listOf(
                PlatformSpec("uber", "Uber", RidePlatform.UBER, "com.ubercab.driver", listOf("uber"), PlatformBotMode.AUTO),
                PlatformSpec("99", "99 Motorista", RidePlatform.NINE_NINE, "com.taxis99.driver", listOf("99"), PlatformBotMode.MANUAL),
                PlatformSpec("indrive", "inDrive", RidePlatform.INDRIVE, "sinet.startup.inDriver", listOf("indrive"), PlatformBotMode.AUTO),
                PlatformSpec("urbanonorte", "Urbano Norte", RidePlatform.URBANO, "com.urbanonorte.driver", listOf("urbano"), PlatformBotMode.MANUAL),
                PlatformSpec("rapidocar", "RápidoCar", RidePlatform.RAPIDOC, "com.rapidocar.driver", listOf("rapidocar"), PlatformBotMode.MANUAL),
                PlatformSpec("urban66", "Urban66", RidePlatform.URBAN66, "com.urban66.driver", listOf("urban66"), PlatformBotMode.MANUAL)
            )
        )
        RobotRuntimeController.clearEvents()
        RobotRuntimeController.restoreEvents(
            listOf(
                RobotCaptureEvent(
                    id = 101L,
                    timestampMillis = System.currentTimeMillis(),
                    platformName = "Uber",
                    fareBrl = 18.50,
                    totalKm = 7.2,
                    durationMinutes = 16,
                    etaEstimated = false,
                    action = "AUTO_ACEITA",
                    reason = "Aceita pelo Robô 1"
                ),
                RobotCaptureEvent(
                    id = 102L,
                    timestampMillis = System.currentTimeMillis() - 60_000L,
                    platformName = "99 Motorista",
                    fareBrl = 9.00,
                    totalKm = 9.0,
                    durationMinutes = 20,
                    etaEstimated = true,
                    action = "BLOQUEADA_GATE",
                    reason = "R$/km abaixo do mínimo"
                )
            )
        )
    }

    @Test
    fun `robot hub and editor fit cleanly on single screen without scrolling`() {
        var latestConfig by mutableStateOf(RideEvaluationConfig(autoAcceptEnabled = true))

        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize()) {
                    RobotScreen(
                        config = latestConfig,
                        robotRuntimeController = RobotRuntimeController,
                        snackbarHostState = remember { SnackbarHostState() },
                        onUpdateOverlayConfig = { transform -> latestConfig = transform(latestConfig) },
                        onToggleFloatingBubble = { en -> latestConfig = latestConfig.copy(floatingBotBubbleEnabled = en) },
                        onUnlockRobot = {},
                        driver = DriverProfile(
                            id = "drv-1",
                            fullName = "Motorista Teste",
                            username = "motorista.teste",
                            email = "m@teste.com",
                            city = "Ji-Paraná - RO",
                            subscriptionPlan = "Mensal",
                            subscriptionStatus = "ativa",
                            robotEnabled = true
                        )
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Aba Robôs inteira visível sem rolar: abas + chave geral + botão Novo Robô
        composeRule.onNodeWithTag("robot_tab_robots").assertIsDisplayed()
        composeRule.onNodeWithTag("robot_tab_platforms").assertIsDisplayed()
        composeRule.onNodeWithTag("robot_tab_zones").assertIsDisplayed()
        composeRule.onNodeWithTag("robot_tab_log").assertIsDisplayed()
        composeRule.onNodeWithTag("robot_main_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("robot_add_new_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(3, latestConfig.robots.size)
        composeRule.onNodeWithTag("robot_editor_screen").assertIsDisplayed()

        // Nenhum campo de texto numérico pode restar na tela do editor do robô
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)

        // Editor 100% sliders: distância máx., nota mínima e botão Concluir
        composeRule.onNodeWithTag("robot_editor_max_pickup_km")
            .performScrollTo()
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(4.5f) }
        composeRule.waitForIdle()
        assertEquals(4.5, latestConfig.robots.last().maxPickupKm, 0.01)

        composeRule.onNodeWithTag("robot_editor_grade_boa")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(SemaphoreGrade.BOA, latestConfig.robots.last().minAcceptGrade)

        // Passageiro mínimo visível diretamente (fora do accordion)
        composeRule.onNodeWithTag("robot_editor_rating")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("robot_editor_done_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("robot_screen").assertIsDisplayed()
    }

    @Test
    fun `compact platforms map zones and log filters work on one screen`() {
        var latestConfig by mutableStateOf(RideEvaluationConfig(autoAcceptEnabled = true))
        var zones by mutableStateOf(
            listOf(
                MapZoneEntity(
                    id = 1L,
                    name = "Area Central Restrita",
                    shapeType = MapZoneShape.SQUARE.name,
                    blockMode = MapZoneBlockMode.DROPOFF.name,
                    pointsSerialized = "-10.8800,-61.9500;-10.8800,-61.9400;-10.8900,-61.9400;-10.8900,-61.9500",
                    centerLat = -10.8850,
                    centerLon = -61.9450,
                    enabled = true
                ),
                MapZoneEntity(
                    id = 2L,
                    name = "Distrito Norte",
                    shapeType = MapZoneShape.HEXAGON.name,
                    blockMode = MapZoneBlockMode.BOTH.name,
                    pointsSerialized = "-10.8600,-61.9500;-10.8600,-61.9400;-10.8700,-61.9400",
                    centerLat = -10.8650,
                    centerLon = -61.9450,
                    enabled = false
                )
            )
        )
        var lastToggledMode: Pair<String, PlatformBotMode>? = null
        var clearedLog = false

        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize()) {
                    RobotScreen(
                        config = latestConfig,
                        robotRuntimeController = RobotRuntimeController,
                        snackbarHostState = remember { SnackbarHostState() },
                        onUpdateOverlayConfig = { transform -> latestConfig = transform(latestConfig) },
                        onToggleFloatingBubble = {},
                        onUnlockRobot = {},
                        onClearRobotLog = { clearedLog = true },
                        mapZones = zones,
                        onTogglePlatformMode = { id, mode ->
                            lastToggledMode = id to mode
                            latestConfig = latestConfig.copy(
                                platformModeOverrides = latestConfig.platformModeOverrides + (id to mode)
                            )
                        },
                        onUpsertMapZone = { zone ->
                            val nextId = if (zone.id == 0L) (zones.maxOfOrNull { it.id } ?: 0L) + 1L else zone.id
                            zones = zones.filterNot { it.id == zone.id } + zone.copy(id = nextId)
                        },
                        onToggleMapZoneEnabled = { id, enabled ->
                            zones = zones.map { if (it.id == id) it.copy(enabled = enabled) else it }
                        },
                        onDeleteMapZone = { id ->
                            zones = zones.filterNot { it.id == id }
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Aba Plataformas: todas as 6 plataformas + Regras por plataforma visíveis sem rolar
        composeRule.onNodeWithTag("robot_tab_platforms").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("platform_monitored_uber").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_monitored_urban66").assertIsDisplayed()
        composeRule.onNodeWithTag("robot_tab_platform_rules_header").assertIsDisplayed()

        composeRule.onNodeWithTag("robot_tab_platform_manual_uber").performClick()
        composeRule.waitForIdle()
        assertEquals("uber" to PlatformBotMode.MANUAL, lastToggledMode)

        composeRule.onNodeWithTag("robot_tab_platform_rules_header").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("robot_tab_platform_filter_enabled").assertIsDisplayed()

        // Aba Zonas: listagem, toggle ativo/inativo e abertura do editor interativo no mapa
        composeRule.onNodeWithTag("robot_tab_zones").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("robot_tab_zones_card").assertIsDisplayed()
        composeRule.onNodeWithTag("robot_zone_item_1").assertIsDisplayed()
        composeRule.onNodeWithTag("robot_zone_toggle_1").performClick()
        composeRule.waitForIdle()
        assertFalse(zones.first { it.id == 1L }.enabled)

        // Abre editor de mapa de zonas com ferramentas Mover, Quadrado, Hexagono e Livre
        composeRule.onNodeWithTag("robot_open_map_zones_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("map_zone_editor_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("zone_tool_move").assertIsDisplayed()
        composeRule.onNodeWithTag("zone_tool_square").assertIsDisplayed()
        composeRule.onNodeWithTag("zone_tool_hexagon").assertIsDisplayed()
        composeRule.onNodeWithTag("zone_tool_freehand").assertIsDisplayed()
        composeRule.onNodeWithTag("map_zone_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("map_zone_gps_button").assertIsDisplayed()
        composeRule.onNodeWithTag("map_zone_editor_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("robot_screen").assertIsDisplayed()

        // Aba Log: filtros Aceitos/Barrados e limpar no cabeçalho sem rolagem
        composeRule.onNodeWithTag("robot_tab_log").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("robot_log_filter_accepted").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Aceita pelo Robô 1").assertExists()
        assertEquals(0, composeRule.onAllNodesWithText("R$/km abaixo do mínimo").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("robot_log_filter_blocked").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("R$/km abaixo do mínimo").assertExists()

        composeRule.onNodeWithTag("robot_log_clear_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(clearedLog)
    }
}
