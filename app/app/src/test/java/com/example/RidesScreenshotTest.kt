package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.example.core.network.PlatformLogoCache
import com.example.core.network.PlatformLogoDto
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.PlatformSpec
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotRuntimeState
import com.example.domain.rides.SmartRideAdvisor
import com.example.ui.sections.RidesScreen
import com.example.ui.sections.SectionsUiState
import com.example.ui.theme.RodaNorteTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Prints da tela Corridas (antes/depois da reformulação) sem emulador,
 * Robolectric GraphicsMode NATIVE 411x891, mesmo padrão dos Ajustes.
 * Prefixo via variável de ambiente RIDES_PRINTS_PREFIX (antes|depois),
 * rodar com --no-daemon para o worker herdar o ambiente.
 * Fixture: 30 corridas realistas calibradas pelo motor (SmartRideAdvisor),
 * dayViewStartMillis=0, logos semeadas no PlatformLogoCache com PNG gerado.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class RidesScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val prefix: String = System.getenv("RIDES_PRINTS_PREFIX") ?: "depois"

    private val outDir: File = File(
        System.getProperty("prints.dir")
            ?: File(System.getProperty("user.dir"), "../../prints").canonicalPath
    ).apply { mkdirs() }

    // Regressão visual (Roborazzi): só grava/confere baseline quando a
    // tarefa record/verify do Roborazzi liga as propriedades
    // roborazzi.test; na suíte normal é no-op. Baseline é sempre a tela
    // aprovada (prefixo "depois"), independente de RIDES_PRINTS_PREFIX.
    private fun captureRoborazziBaseline(name: String, bitmap: Bitmap) {
        val roborazziActive = listOf(
            "roborazzi.test.record",
            "roborazzi.test.verify",
            "roborazzi.test.compare"
        ).any { System.getProperty(it) == "true" }
        if (roborazziActive) {
            // Caminho explícito (working dir do teste = módulo app):
            // baselines versionadas em src/test/screenshots.
            bitmap.captureRoboImage(File("src/test/screenshots/corridas-$name.png"))
            println("ROBORAZZI corridas-$name")
        }
    }

    private fun capture(name: String) {
        composeRule.mainClock.advanceTimeBy(500)
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val view = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888
        )
        view.draw(Canvas(bitmap))
        FileOutputStream(File(outDir, "$prefix-corridas-$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("PRINT $prefix-corridas-$name ${bitmap.width}x${bitmap.height}")
        captureRoborazziBaseline(name, bitmap)
    }

    private fun captureSheet(name: String) {
        composeRule.mainClock.advanceTimeBy(1500)
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        composeRule.mainClock.advanceTimeBy(500)
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        // O bottom sheet vive em janela própria (Dialog): desenha a decorView
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        val activityView = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            activityView.width.coerceAtLeast(1), activityView.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        activityView.draw(canvas)
        val dialogView = dialog?.window?.decorView
        if (dialogView != null) {
            dialogView.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(bitmap.width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(bitmap.height, android.view.View.MeasureSpec.EXACTLY)
            )
            dialogView.layout(0, 0, bitmap.width, bitmap.height)
        }
        if (dialogView != null && dialogView.width > 0 && dialogView.height > 0) {
            val location = IntArray(2)
            dialogView.getLocationOnScreen(location)
            canvas.save()
            canvas.translate(location[0].toFloat(), location[1].toFloat())
            dialogView.draw(canvas)
            canvas.restore()
            println("PRINT sheet dialog ${dialogView.width}x${dialogView.height} at ${location[0]},${location[1]}")
        } else {
            println("PRINT sheet SEM janela de dialogo detectada")
        }
        FileOutputStream(File(outDir, "$prefix-corridas-$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("PRINT $prefix-corridas-$name ${bitmap.width}x${bitmap.height} (sheet)")
        captureRoborazziBaseline(name, bitmap)
    }

    private fun setRidesContent(state: SectionsUiState, fontScale: Float = 1f) {
        seedPlatformsAndLogos()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale)
                ) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0B0A14))) {
                        RidesScreen(
                            uiState = state,
                            snackbarHostState = remember { SnackbarHostState() },
                            onRegisterRide = { _, _, _, _, _, _, _, _, _, _ -> },
                            onAcceptTouchedRide = {},
                            onDeleteRide = {},
                            onSimulateOfferText = {},
                            onSimulateOfferStructured = { _, _, _, _, _, _, _ -> },
                            onDismissDetectedPreview = {},
                            onClearFeedback = {},
                            onUnlockRobot = {}
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
    }

    @Test
    fun captureTocadasComBanner() {
        setRidesContent(fixtureState(hardLocked = true))
        capture("tocadas-banner")
    }

    @Test
    fun captureAceitas() {
        setRidesContent(fixtureState(hardLocked = false))
        composeRule.onNodeWithTag("rides_tab_registradas").performClick()
        capture("aceitas")
    }

    @Test
    fun captureDetalheSheet() {
        setRidesContent(fixtureState(hardLocked = false))
        composeRule.onNodeWithTag("ride_item_101").performClick()
        captureSheet("detalhe-sheet")
    }

    @Test
    fun captureVazio() {
        setRidesContent(
            SectionsUiState(
                overlayRobotConfig = RideEvaluationConfig(),
                dayViewStartMillis = 0L
            )
        )
        capture("vazio")
    }

    @Test
    fun captureFonteAmpliada() {
        setRidesContent(fixtureState(hardLocked = true), fontScale = 1.3f)
        capture("fonte-ampliada")
    }

    // ---------- Fixture ----------

    private fun seedPlatformsAndLogos() {
        val specs = listOf(
            PlatformSpec("uber", "Uber", RidePlatform.UBER, "com.ubercab.driver", listOf("uber"), PlatformBotMode.AUTO),
            PlatformSpec("99", "99", RidePlatform.NINE_NINE, "com.taxis99.driver", listOf("99"), PlatformBotMode.AUTO),
            PlatformSpec("indrive", "inDrive", RidePlatform.INDRIVE, "sinet.startup.inDriver", listOf("indrive"), PlatformBotMode.MANUAL),
            PlatformSpec("urbano", "Urbano", RidePlatform.URBANO, "br.com.urbano.driver", listOf("urbano"), PlatformBotMode.AUTO),
            PlatformSpec("rapidoc", "RápidoC", RidePlatform.RAPIDOC, "br.com.rapidoc.driver", listOf("rapidoc"), PlatformBotMode.AUTO),
            PlatformSpec("urban66", "Urban66", RidePlatform.URBAN66, "br.com.urban66.driver", listOf("urban66"), PlatformBotMode.AUTO)
        )
        PlatformCatalog.setRemoteSpecs(specs)
        // Logos geradas (PNG base64) só para o print: círculo da cor da
        // plataforma com a inicial. No aparelho vem do painel/cache real.
        val colors = mapOf(
            "com.ubercab.driver" to (AndroidColor.rgb(20, 20, 28) to "U"),
            "com.taxis99.driver" to (AndroidColor.rgb(244, 208, 20) to "99"),
            "sinet.startup.inDriver" to (AndroidColor.rgb(23, 201, 100) to "iD"),
            "br.com.urbano.driver" to (AndroidColor.rgb(59, 130, 246) to "U"),
            "br.com.rapidoc.driver" to (AndroidColor.rgb(229, 72, 77) to "R"),
            "br.com.urban66.driver" to (AndroidColor.rgb(249, 115, 22) to "66")
        )
        PlatformLogoCache.clear()
        PlatformLogoCache.apply(
            colors.map { (pkg, colorAndLetter) ->
                PlatformLogoDto(
                    packageName = pkg,
                    logoBase64 = logoPngBase64(colorAndLetter.first, colorAndLetter.second)
                )
            }
        )
    }

    private fun logoPngBase64(bgColor: Int, letter: String): String {
        val size = 144
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = bgColor
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.color = if (bgColor == AndroidColor.rgb(244, 208, 20)) {
            AndroidColor.BLACK
        } else {
            AndroidColor.WHITE
        }
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = if (letter.length > 1) 52f else 68f
        paint.isFakeBoldText = true
        val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(letter, size / 2f, y, paint)
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }

    private fun fixtureState(hardLocked: Boolean): SectionsUiState {
        val touched = touchedRides()
        val registered = registeredRides()
        val config = RideEvaluationConfig()
        val baseline = SmartRideAdvisor.baseline(touched + registered, shortMaxKm = config.shortMaxKm, longMinKm = config.longMinKm)
        println("FIXTURE baseline=${baseline?.sampleSize} avgKm=${baseline?.avgPerKm} avgHour=${baseline?.avgPerHour}")
        (touched + registered).forEach { ride ->
            val m = SmartRideAdvisor.metrics(ride, config, baseline)
            println(
                "FIXTURE id=${ride.id} state=${ride.rideState} platform=${ride.platform} " +
                    "gross=${ride.grossAmount} perKm=${"%.2f".format(m.perKm)} perHour=${"%.2f".format(m.perHour)} " +
                    "grade=${m.grade} score=${m.score}"
            )
        }
        return SectionsUiState(
            registeredRides = registered,
            touchedRides = touched,
            dayViewStartMillis = 0L,
            overlayRobotConfig = config,
            robotRuntime = RobotRuntimeState(
                isHardLocked = hardLocked,
                lockedPlatformName = if (hardLocked) "Uber" else null
            )
        )
    }

    private fun at(hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    /**
     * Corrida calibrada: gross = perKm alvo x km total; custo 0,85/km;
     * lucro = bruto - custo. O grau final é do motor (trava por R$/km).
     */
    private fun ride(
        id: Long,
        platform: RidePlatform,
        state: String,
        hour: Int,
        minute: Int,
        pickupKm: Double,
        tripKm: Double,
        minutes: Int,
        perKmTarget: Double,
        origin: String,
        destination: String,
        destNeighborhood: String,
        risk: NeighborhoodRisk = NeighborhoodRisk.BOM
    ): RideEntity {
        val totalKm = pickupKm + tripKm
        val gross = Math.round(perKmTarget * totalKm * 100.0) / 100.0
        val cost = Math.round(0.85 * totalKm * 100.0) / 100.0
        return RideEntity(
            id = id,
            driverId = "driver-print",
            platform = platform.name,
            grossAmount = gross,
            platformFeeAmount = 0.0,
            netPlatformAmount = gross,
            distanceKm = tripKm,
            durationMinutes = minutes,
            estimatedCostBrl = cost,
            estimatedNetProfitBrl = Math.round((gross - cost) * 100.0) / 100.0,
            timestampMillis = at(hour, minute),
            rideState = state,
            pickupDistanceKm = pickupKm,
            originText = origin,
            destinationText = destination,
            originNeighborhood = "Centro",
            destinationNeighborhood = destNeighborhood,
            destinationRisk = risk.name
        )
    }

    private fun touchedRides(): List<RideEntity> = listOf(
        // TOP (EXTRAORDINARIA), BOA, MÉDIA, RUIM, TOP (OTIMA), MÉDIA, BOA, RUIM...
        ride(101, RidePlatform.UBER, "TOCADA", 14, 32, 1.0, 5.0, 14, 4.20, "Av. Marechal Rondon, 1200 - Centro", "Rua das Flores, 450 - Jardim Aurélio Bernardi", "Jardim Aurélio Bernardi"),
        ride(102, RidePlatform.NINE_NINE, "TOCADA", 14, 21, 1.5, 7.5, 22, 2.75, "Rua Seis de Maio, 88 - Centro", "Av. Brasil, 2100 - Bairro União", "Bairro União"),
        ride(103, RidePlatform.INDRIVE, "TOCADA", 14, 9, 2.0, 8.0, 28, 2.35, "Av. Transcontinental, 640 - Casa Preta", "Rua Maringá, 312 - Jardim dos Migrantes", "Jardim dos Migrantes", NeighborhoodRisk.MEDIO),
        ride(104, RidePlatform.UBER, "TOCADA", 13, 57, 2.5, 7.5, 30, 1.70, "Rua Almirante Barroso, 95 - Centro", "Av. JK, 1800 - Parque São Pedro", "Parque São Pedro"),
        ride(105, RidePlatform.URBANO, "TOCADA", 13, 44, 1.2, 6.8, 18, 3.20, "Av. Marechal Rondon, 2330 - Dois de Abril", "Rua Curitiba, 77 - Nova Brasília", "Nova Brasília"),
        ride(106, RidePlatform.NINE_NINE, "TOCADA", 13, 31, 1.8, 6.2, 24, 2.40, "Rua das Palmeiras, 410 - Jardim Presidencial", "Av. Aracaju, 905 - Riachuelo", "Riachuelo", NeighborhoodRisk.MEDIO),
        ride(107, RidePlatform.RAPIDOC, "TOCADA", 13, 18, 1.0, 6.0, 17, 2.85, "Av. Brasil, 540 - Centro", "Rua T-20, 1180 - Nova Brasília", "Nova Brasília"),
        ride(108, RidePlatform.UBER, "TOCADA", 13, 2, 3.0, 9.0, 38, 1.05, "Rua Seis de Maio, 1500 - Jardim Aurélio Bernardi", "Av. Transcontinental, 3200 - Casa Preta", "Casa Preta", NeighborhoodRisk.RUIM),
        ride(109, RidePlatform.URBAN66, "TOCADA", 12, 47, 0.8, 4.2, 12, 3.90, "Av. Marechal Rondon, 800 - Centro", "Rua Porto Velho, 260 - Bairro União", "Bairro União"),
        ride(110, RidePlatform.NINE_NINE, "TOCADA", 12, 33, 1.4, 5.6, 19, 2.60, "Rua Maringá, 900 - Jardim dos Migrantes", "Av. JK, 720 - Centro", "Centro"),
        ride(111, RidePlatform.INDRIVE, "TOCADA", 12, 15, 2.2, 9.8, 34, 2.30, "Av. Aracaju, 150 - Riachuelo", "Rua das Flores, 990 - Jardim Aurélio Bernardi", "Jardim Aurélio Bernardi"),
        ride(112, RidePlatform.UBER, "TOCADA", 11, 58, 1.6, 8.4, 27, 1.85, "Rua Curitiba, 640 - Nova Brasília", "Av. Brasil, 2750 - Parque São Pedro", "Parque São Pedro"),
        ride(113, RidePlatform.URBANO, "TOCADA", 11, 41, 1.1, 5.9, 16, 3.10, "Av. Transcontinental, 210 - Casa Preta", "Rua Seis de Maio, 430 - Centro", "Centro"),
        ride(114, RidePlatform.NINE_NINE, "TOCADA", 11, 26, 1.9, 7.1, 25, 2.45, "Rua T-20, 350 - Nova Brasília", "Av. Marechal Rondon, 1650 - Dois de Abril", "Dois de Abril"),
        ride(115, RidePlatform.RAPIDOC, "TOCADA", 11, 10, 1.3, 6.7, 20, 2.70, "Av. JK, 1100 - Centro", "Rua Almirante Barroso, 720 - Jardim Presidencial", "Jardim Presidencial"),
        ride(116, RidePlatform.UBER, "TOCADA", 10, 52, 2.8, 10.2, 40, 1.55, "Rua Porto Velho, 1300 - Bairro União", "Av. Aracaju, 1880 - Riachuelo", "Riachuelo", NeighborhoodRisk.MEDIO),
        ride(117, RidePlatform.INDRIVE, "TOCADA", 10, 37, 0.9, 5.1, 15, 4.05, "Av. Brasil, 320 - Centro", "Rua das Palmeiras, 815 - Jardim Presidencial", "Jardim Presidencial"),
        ride(118, RidePlatform.NINE_NINE, "TOCADA", 10, 19, 1.7, 7.3, 26, 2.38, "Rua das Flores, 210 - Jardim Aurélio Bernardi", "Av. Transcontinental, 1450 - Casa Preta", "Casa Preta")
    )

    private fun registeredRides(): List<RideEntity> = listOf(
        ride(201, RidePlatform.UBER, "REGISTRADA", 14, 5, 1.2, 6.8, 19, 3.30, "Av. Marechal Rondon, 990 - Centro", "Rua Curitiba, 512 - Nova Brasília", "Nova Brasília"),
        ride(202, RidePlatform.NINE_NINE, "REGISTRADA", 13, 38, 1.5, 7.5, 23, 2.72, "Rua Seis de Maio, 260 - Centro", "Av. Brasil, 1930 - Bairro União", "Bairro União"),
        ride(203, RidePlatform.URBANO, "REGISTRADA", 13, 5, 1.0, 5.0, 14, 4.10, "Av. JK, 455 - Centro", "Rua Maringá, 1080 - Jardim dos Migrantes", "Jardim dos Migrantes"),
        ride(204, RidePlatform.INDRIVE, "REGISTRADA", 12, 41, 2.0, 8.0, 29, 2.36, "Av. Aracaju, 730 - Riachuelo", "Rua T-20, 640 - Nova Brasília", "Nova Brasília", NeighborhoodRisk.MEDIO),
        ride(205, RidePlatform.UBER, "REGISTRADA", 12, 8, 1.4, 6.6, 21, 2.80, "Rua Almirante Barroso, 150 - Centro", "Av. Transcontinental, 880 - Casa Preta", "Casa Preta"),
        ride(206, RidePlatform.RAPIDOC, "REGISTRADA", 11, 34, 0.8, 4.7, 13, 3.65, "Av. Brasil, 1210 - Centro", "Rua Porto Velho, 390 - Bairro União", "Bairro União"),
        ride(207, RidePlatform.NINE_NINE, "REGISTRADA", 11, 2, 1.8, 8.2, 28, 2.42, "Rua das Palmeiras, 60 - Jardim Presidencial", "Av. Marechal Rondon, 2010 - Dois de Abril", "Dois de Abril"),
        ride(208, RidePlatform.UBER, "REGISTRADA", 10, 28, 1.1, 5.9, 17, 2.95, "Av. Transcontinental, 1750 - Casa Preta", "Rua Seis de Maio, 915 - Centro", "Centro"),
        ride(209, RidePlatform.URBAN66, "REGISTRADA", 9, 57, 1.6, 7.4, 24, 2.66, "Rua Curitiba, 1330 - Nova Brasília", "Av. JK, 2600 - Parque São Pedro", "Parque São Pedro"),
        ride(210, RidePlatform.INDRIVE, "REGISTRADA", 9, 24, 2.4, 9.6, 36, 2.28, "Av. Aracaju, 2040 - Riachuelo", "Rua das Flores, 1750 - Jardim Aurélio Bernardi", "Jardim Aurélio Bernardi", NeighborhoodRisk.MEDIO),
        ride(211, RidePlatform.NINE_NINE, "REGISTRADA", 8, 51, 1.3, 6.2, 20, 3.15, "Rua Maringá, 275 - Jardim dos Migrantes", "Av. Brasil, 860 - Centro", "Centro"),
        ride(212, RidePlatform.UBER, "REGISTRADA", 8, 18, 1.0, 5.5, 16, 2.88, "Av. Marechal Rondon, 340 - Centro", "Rua T-20, 1520 - Nova Brasília", "Nova Brasília")
    )
}
