package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.sections.SettingsGroup
import com.example.ui.sections.SettingsScreen
import com.example.ui.theme.RodaNorteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fases D+E, Parte 4: navegação dos 7 grupos de Ajustes (abrir pela
 * inicial, voltar fecha o grupo, atalho initialGroup abre o grupo
 * exato) e ausência de controles duplicados/residuais.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class SettingsGroupsNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setSettings(initialGroup: SettingsGroup? = null) {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val updateManager = SettingsTestFixtures.updateManager(context)
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize()) {
                    SettingsScreen(
                        uiState = SettingsTestFixtures.uiState(),
                        snackbarHostState = remember { SnackbarHostState() },
                        onUpdateOverlayConfig = {},
                        onUpsertNeighborhoodRule = { _, _, _, _ -> },
                        onDeleteNeighborhoodRule = {},
                        onSaveVehicleProfile = { _, _, _, _, _, _ -> },
                        onClearFeedback = {},
                        appUpdateManager = updateManager,
                        initialGroup = initialGroup
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun pressBack() {
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
    }

    private fun assertNoResidualControls() {
        // Sem botão Salvar (autosave), sem cartão decorativo antigo e
        // sem busca decorativa na inicial/grupos. "Buscar bairro…" do
        // grupo 4 é busca real de bairro e não casa com estes textos.
        assertEquals(0, composeRule.onAllNodesWithText("Salvar").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Filtro de aceite").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Buscar configurações").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Buscar ajustes").fetchSemanticsNodes().size)
    }

    @Test
    fun `inicial mostra exatamente os 7 grupos sem busca decorativa`() {
        setSettings()
        composeRule.onNodeWithTag("settings_group_list").assertIsDisplayed()
        SettingsGroup.entries.forEach { group ->
            composeRule.onNodeWithTag(group.testTag).assertExists()
            composeRule.onNodeWithText(group.title).assertExists()
        }
        assertEquals(7, SettingsGroup.entries.size)
        assertNoResidualControls()
    }

    @Test
    fun `abrir cada grupo pela inicial e voltar fecha o grupo`() {
        setSettings()
        SettingsGroup.entries.forEach { group ->
            composeRule.onNodeWithTag(group.testTag).performClick()
            composeRule.waitForIdle()
            // Cabeçalho do grupo aberto (título + voltar do detalhe).
            composeRule.onNodeWithTag("settings_detail_back_button").assertIsDisplayed()
            composeRule.onNodeWithText(group.title).assertExists()
            assertNoResidualControls()
            pressBack()
            // Voltou para a inicial: lista dos 7 grupos visível de novo.
            composeRule.onNodeWithTag("settings_group_list").assertIsDisplayed()
        }
    }

    @Test
    fun `initialGroup abre o grupo exato do atalho`() {
        setSettings(initialGroup = SettingsGroup.GOALS)
        composeRule.onNodeWithTag("settings_detail_back_button").assertIsDisplayed()
        composeRule.onNodeWithText(SettingsGroup.GOALS.title).assertExists()
        // Não abriu a inicial nem outro grupo.
        assertEquals(
            0,
            composeRule.onAllNodesWithText(SettingsGroup.ROBOT.title).fetchSemanticsNodes().size
        )
        pressBack()
        composeRule.onNodeWithTag("settings_group_list").assertIsDisplayed()
    }

    @Test
    fun `exibicao do lucro existe so no grupo 5`() {
        // Grupo 2 (avaliação) não tem o controle de exibição do lucro.
        setSettings(initialGroup = SettingsGroup.EVALUATION)
        assertEquals(
            0,
            composeRule.onAllNodesWithText("EXIBIÇÃO DO LUCRO").fetchSemanticsNodes().size
        )
        pressBack()
        composeRule.onNodeWithTag(SettingsGroup.CARD.testTag).performClick()
        composeRule.waitForIdle()
        assertEquals(
            1,
            composeRule.onAllNodesWithText("EXIBIÇÃO DO LUCRO").fetchSemanticsNodes().size
        )
    }
}
