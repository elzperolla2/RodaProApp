package com.example

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.example.ui.sections.FinanceCalendarScreen
import com.example.ui.sections.MaintenanceScreen
import com.example.ui.sections.SettingsGroup
import com.example.core.update.AppReleaseInfo
import com.example.core.update.AppUpdateStatus
import com.example.ui.sections.SettingsScreen
import com.example.ui.theme.RodaNorteTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Captura prints reais das telas de Ajustes (7 grupos das Fases D+E),
 * Manutenção e Financeiro/calendário sem emulador, usando os gráficos
 * nativos do Robolectric. Trazido da branch prints/configuracoes e
 * adaptado às telas novas.
 * Saída: pasta definida por -Dprints.dir ou ../../prints (raiz do repo).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class SettingsScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val outDir: File = File(
        System.getProperty("prints.dir")
            ?: File(System.getProperty("user.dir"), "build/prints").canonicalPath
    ).apply { mkdirs() }

    private fun capture(name: String) {
        composeRule.mainClock.advanceTimeBy(500)
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val view = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888
        )
        view.draw(android.graphics.Canvas(bitmap))
        FileOutputStream(File(outDir, "$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("PRINT $name ${bitmap.width}x${bitmap.height}")
        // Regressão visual (Roborazzi): só grava/confere baseline quando a
        // tarefa recordRoborazzi*/verifyRoborazzi* liga roborazzi.test.*;
        // na suíte normal é no-op.
        val roborazziActive = listOf(
            "roborazzi.test.record",
            "roborazzi.test.verify",
            "roborazzi.test.compare"
        ).any { System.getProperty(it) == "true" }
        if (roborazziActive) {
            // Caminho explícito (working dir do teste = módulo app):
            // baselines versionadas em src/test/screenshots.
            bitmap.captureRoboImage(File("src/test/screenshots/$name.png"))
            println("ROBORAZZI $name")
        }
    }

    private fun scrollDown(times: Int = 2) {
        repeat(times) {
            composeRule.onRoot().performTouchInput {
                swipe(
                    start = center.copy(y = center.y + 600f),
                    end = center.copy(y = center.y - 600f),
                    durationMillis = 300
                )
            }
            composeRule.mainClock.advanceTimeBy(1000)
        }
    }

    @Test
    fun captureSettingsGroupsMaintenanceAndFinance() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val updateManager = SettingsTestFixtures.updateManager(context)
        val uiState = SettingsTestFixtures.uiState()

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B1021))
                ) {
                    SettingsScreen(
                        uiState = uiState,
                        snackbarHostState = remember { SnackbarHostState() },
                        onUpdateOverlayConfig = {},
                        onUpsertNeighborhoodRule = { _, _, _, _ -> },
                        onDeleteNeighborhoodRule = {},
                        onSaveVehicleProfile = { _, _, _, _, _, _ -> },
                        onClearFeedback = {},
                        appUpdateManager = updateManager,
                        onNavigateToMaintenance = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)

        capture("depois-01-ajustes-inicial")

        val groups = listOf(
            SettingsGroup.CAR to "depois-02-grupo1-meu-carro-e-custos",
            SettingsGroup.EVALUATION to "depois-03-grupo2-avaliacao-de-corridas",
            SettingsGroup.GOALS to "depois-04-grupo3-metas",
            SettingsGroup.ROBOT to "depois-05-grupo4-robo-de-aceitacao",
            SettingsGroup.CARD to "depois-06-grupo5-cartao-da-corrida",
            SettingsGroup.PERMISSIONS to "depois-07-grupo6-permissoes",
            SettingsGroup.ACCOUNT to "depois-08-grupo7-minha-conta"
        )
        fun waitForTag(tag: String) {
            repeat(20) {
                if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) {
                    return
                }
                composeRule.mainClock.advanceTimeBy(100)
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                composeRule.waitForIdle()
            }
        }

        for ((group, file) in groups) {
            waitForTag(group.testTag)
            composeRule.onNodeWithTag(group.testTag).performClick()
            waitForTag("settings_detail_back_button")
            capture(file)
            if (group == SettingsGroup.ROBOT || group == SettingsGroup.CARD) {
                scrollDown(1)
                capture("$file-meio")
                scrollDown(2)
            } else {
                scrollDown(2)
            }
            capture("$file-rolado")
            composeRule.onNodeWithTag("settings_detail_back_button").performClick()
            composeRule.mainClock.advanceTimeByFrame()
            waitForTag("settings_group_list")
        }

    }

    @Test
    fun captureUpdateAvailableBanner() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val updateManager = SettingsTestFixtures.updateManager(context)
        updateManager.seedStatusForTest(
            AppUpdateStatus.Available(
                AppReleaseInfo(
                    version = 459,
                    versionName = "3.7.35",
                    fileName = "RodaNorte-DEV-459.apk",
                    sizeBytes = 26_500_000L,
                    sha256 = "0".repeat(64),
                    changelog = "Nova versão disponível.",
                    forceUpdate = false,
                    downloadUrl = "/api/v1/app/latest-dev.apk"
                )
            )
        )
        val uiState = SettingsTestFixtures.uiState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                    SettingsScreen(
                        uiState = uiState,
                        snackbarHostState = remember { SnackbarHostState() },
                        onUpdateOverlayConfig = {},
                        onUpsertNeighborhoodRule = { _, _, _, _ -> },
                        onDeleteNeighborhoodRule = {},
                        onSaveVehicleProfile = { _, _, _, _, _, _ -> },
                        onClearFeedback = {},
                        appUpdateManager = updateManager,
                        onNavigateToMaintenance = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        capture("depois-ota-ajustes-com-aviso")
        composeRule.onNodeWithTag("settings_update_banner").performClick()
        composeRule.mainClock.advanceTimeBy(500)
        scrollDown(3)
        capture("depois-ota-grupo7-atualizacoes")
    }

    @Test
    fun captureMaintenance() {
        val uiState = SettingsTestFixtures.uiState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                    MaintenanceScreen(
                        uiState = uiState,
                        snackbarHostState = remember { SnackbarHostState() },
                        onAddMaintenanceItem = { _, _, _, _, _ -> },
                        onRecordMaintenanceService = { _, _, _, _ -> },
                        onDeleteMaintenanceItem = {},
                        onLoadSuggestedTemplates = {},
                        onNavigateToCarGroup = {},
                        onNavigateBack = {},
                        onClearFeedback = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        capture("depois-09-manutencao")
        scrollDown(2)
        capture("depois-09-manutencao-rolado")
    }

    @Test
    fun captureFinanceCalendar() {
        val uiState = SettingsTestFixtures.uiState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                    FinanceCalendarScreen(
                        uiState = uiState,
                        snackbarHostState = remember { SnackbarHostState() },
                        onSelectCalendarDay = {},
                        onPreviousCalendarMonth = {},
                        onNextCalendarMonth = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        capture("depois-10-financeiro-calendario")
        scrollDown(2)
        capture("depois-10-financeiro-calendario-rolado")
    }
}
