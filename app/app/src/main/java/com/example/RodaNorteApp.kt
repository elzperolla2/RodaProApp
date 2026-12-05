package com.example

import android.app.Application
import android.provider.Settings
import com.example.core.ai.RodaNorteGeminiAiService
import com.example.core.location.LiveJourneyGpsTracker
import com.example.core.network.FreeRouteCalculatorService
import com.example.core.network.HttpsClientFactory
import com.example.core.network.NetworkMonitor
import com.example.core.network.WeatherAndEventsService
import com.example.core.security.AuthAttemptLimiter
import com.example.core.security.BiometricAuthHelper
import com.example.core.security.DeviceIdentity
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureSessionStore
import com.example.core.update.AppUpdateManager
import com.example.data.local.DaySessionStore
import com.example.data.local.OverlayRobotConfigStore
import com.example.data.local.RodaNorteDatabase
import com.example.data.repository.AuthRepository
import com.example.data.repository.DriverOperationsRepository
import com.example.domain.rides.RobotRuntimeController
import com.example.service.RodaNorteOverlayService

class AppContainer(application: Application) {
    val cryptoManager = KeystoreCryptoManager()
    val sessionStore = SecureSessionStore(application, cryptoManager)
    val networkMonitor = NetworkMonitor(application)
    val biometricAuthHelper = BiometricAuthHelper(application)
    val overlayRobotConfigStore = OverlayRobotConfigStore(application)
    val daySessionStore = DaySessionStore(application)

    val httpsClientFactory = HttpsClientFactory(
        tokenProvider = { sessionStore.getDecryptedAccessToken() }
    )
    val appUpdateManager = AppUpdateManager(
        context = application,
        sessionStore = sessionStore,
        httpsClientFactory = httpsClientFactory
    )
    val routeCalculatorService = FreeRouteCalculatorService()
    val weatherAndEventsService = WeatherAndEventsService(routeCalculatorService)
    val geminiAiService = RodaNorteGeminiAiService()
    val robotRuntimeController = RobotRuntimeController()

    val database = RodaNorteDatabase.build(application)
    val liveJourneyGpsTracker = LiveJourneyGpsTracker(application, database)

    val authRepository = AuthRepository(
        sessionStore = sessionStore,
        networkMonitor = networkMonitor,
        httpsClientFactory = httpsClientFactory,
        attemptLimiter = AuthAttemptLimiter(),
        deviceHwidProvider = { DeviceIdentity.hwid(application) }
    )

    val driverRepository = DriverOperationsRepository(
        journeyDao = database.journeyDao(),
        gpsTrackDao = database.gpsTrackDao(),
        fuelingDao = database.fuelingDao(),
        rideDao = database.rideDao(),
        neighborhoodRuleDao = database.neighborhoodRuleDao(),
        vehicleProfileDao = database.vehicleProfileDao(),
        maintenanceDao = database.maintenanceDao(),
        notificationDao = database.notificationDao(),
        muralDao = database.muralDao(),
        expenseDao = database.expenseDao(),
        overlayRobotConfigStore = overlayRobotConfigStore,
        sessionStore = sessionStore,
        networkMonitor = networkMonitor,
        httpsClientFactory = httpsClientFactory,
        daySessionStore = daySessionStore
    )
}

class RodaNorteApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Aquece o servico do overlay em background: o primeiro card da
        // plataforma aparece sem pagar a criacao do servico na hora.
        runCatching {
            if (Settings.canDrawOverlays(this)) {
                RodaNorteOverlayService.warmUp(this)
            }
        }
    }
}
