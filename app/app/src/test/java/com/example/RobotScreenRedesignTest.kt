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
import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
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
        composeRule.onNodeWithTag("robot_tab_neighborhoods").assertIsDisplayed()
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
    fun `compact platforms 1-tap neighborhood classification and log filters work on one screen`() {
        var latestConfig by mutableStateOf(RideEvaluationConfig(autoAcceptEnabled = true))
        var rules by mutableStateOf(
            listOf(
                NeighborhoodRuleEntity(1L, "Av. Brasil", "av. brasil", NeighborhoodRisk.RUIM.name, "Perigoso"),
                NeighborhoodRuleEntity(2L, "Nova Brasília", "nova brasilia", NeighborhoodRisk.BOM.name)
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
                        neighborhoodRules = rules,
                        onTogglePlatformMode = { id, mode ->
                            lastToggledMode = id to mode
                            latestConfig = latestConfig.copy(
                                platformModeOverrides = latestConfig.platformModeOverrides + (id to mode)
                            )
                        },
                        onUpsertNeighborhoodRule = { id, name, risk, notes ->
                            val newId = if (id == 0L) (rules.maxOfOrNull { it.id } ?: 0L) + 1L else id
                            rules = rules.filterNot { it.id == id } +
                                NeighborhoodRuleEntity(newId, name, name.lowercase(), risk.name, notes)
                        },
                        onDeleteNeighborhoodRule = { id ->
                            rules = rules.filterNot { it.id == id }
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

        // Aba Bairros: classificação em 1 toque direto na linha (Av. Brasil -> Bom) + Novo bairro
        composeRule.onNodeWithTag("robot_tab_neighborhoods").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("robot_neighborhood_1_bom").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(NeighborhoodRisk.BOM.name, rules.first { it.id == 1L }.riskLevel)

        composeRule.onNodeWithTag("robot_tab_new_neighborhood").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("robot_tab_neighborhood_name").performTextInput("Centro")
        composeRule.onNodeWithTag("robot_tab_neighborhood_risk_ruim").performClick()
        composeRule.onNodeWithTag("robot_tab_save_neighborhood").performClick()
        composeRule.waitForIdle()
        assertTrue(rules.any { it.name == "Centro" && it.riskLevel == NeighborhoodRisk.RUIM.name })

        composeRule.onNodeWithTag("robot_neighborhood_block_bad").performClick()
        composeRule.waitForIdle()
        assertFalse(latestConfig.robots.first().blockBadNeighborhood)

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
