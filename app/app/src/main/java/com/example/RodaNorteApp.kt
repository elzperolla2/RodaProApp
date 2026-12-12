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
import com.example.core.security.DeviceIdentity
import com.example.core.security.ResilientCryptoManager
import com.example.core.security.SecureSessionStore
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateStatus
import com.example.core.update.UpdateNotificationHelper
import com.example.data.local.DaySessionStore
import com.example.data.local.OverlayRobotConfigStore
import com.example.data.local.RobotLockStore
import com.example.data.local.RodaNorteDatabase
import com.example.data.repository.AuthRepository
import com.example.data.repository.DriverOperationsRepository
import com.example.domain.rides.RobotRuntimeController
import com.example.service.RodaNorteOverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    /**
     * Trava anti reempacotamento: false quando a assinatura do APK não
     * confere com o certificado oficial. O robô de aceite automático se
     * recusa a operar em APK modificado.
     */
    @Volatile
    var releaseSignatureIntact: Boolean = true
    val cryptoManager = ResilientCryptoManager(application)
    val sessionStore = SecureSessionStore(application, cryptoManager)
    val networkMonitor = NetworkMonitor(application)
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
    val routeCalculatorService = FreeRouteCalculatorService(
        panelBaseUrlProvider = { sessionStore.getConfiguredHttpsBaseUrl() }
    )
    val weatherAndEventsService = WeatherAndEventsService(routeCalculatorService)
    val geminiAiService = RodaNorteGeminiAiService()
    val robotRuntimeController = RobotRuntimeController
    val robotLockStore = RobotLockStore(application)

    val database = RodaNorteDatabase.build(application)
    val liveJourneyGpsTracker = LiveJourneyGpsTracker(application, database)

    val authRepository = AuthRepository(
        sessionStore = sessionStore,
        networkMonitor = networkMonitor,
        httpsClientFactory = httpsClientFactory,
        attemptLimiter = AuthAttemptLimiter(),
        deviceHwidProvider = { DeviceIdentity.hwid(application) },
        overlayRobotConfigStore = overlayRobotConfigStore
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
        database = database,
        overlayRobotConfigStore = overlayRobotConfigStore,
        sessionStore = sessionStore,
        networkMonitor = networkMonitor,
        httpsClientFactory = httpsClientFactory,
        daySessionStore = daySessionStore
    )

    /**
     * Fila P1 de prints (prioridade menor que detecção/robô/card):
     * persistente em disco, thread única de prioridade mínima, retentativa
     * com backoff e respeto ao P0. O upload NUNCA está no caminho crítico.
     */
    val printUploadQueue = com.example.data.local.PrintUploadQueue(
        queueDir = java.io.File(application.filesDir, "print_queue"),
        networkOnline = { networkMonitor.hasActiveInternet() },
        uploader = { job, jpeg ->
            if (job.candidatePackage != null) {
                driverRepository.uploadPlatformCandidate(
                    packageName = job.candidatePackage,
                    appLabel = job.candidateAppLabel ?: job.platformName,
                    rawText = job.candidateRawText.orEmpty(),
                    fareBrl = job.fareBrl,
                    totalKm = job.totalKm,
                    durationMinutes = job.durationMinutes,
                    width = job.width,
                    height = job.height,
                    imageJpegBase64 = jpeg,
                    capturedAtMillis = job.capturedAtMillis
                )
            } else {
                driverRepository.uploadScreenCapture(
                    platformName = job.platformName,
                    fareBrl = job.fareBrl,
                    totalKm = job.totalKm,
                    durationMinutes = job.durationMinutes,
                    action = job.action,
                    reason = job.reason,
                    width = job.width,
                    height = job.height,
                    imageJpegBase64 = jpeg,
                    capturedAtMillis = job.capturedAtMillis
                )
            }
        },
        logger = { message -> android.util.Log.w("PrintQueue", message) }
    )
}

class RodaNorteApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // O túnel do painel troca de URL a cada reinício: busca o endereço
        // vigente antes de qualquer chamada de rede (login, update, sync).
        appScope.launch {
            runCatching {
                com.example.core.security.ServerEndpointBootstrapper
                    .refreshConfiguredBaseUrl(container.sessionStore)
            }
            // Dev: sessao master offline ganha token real quando o tunel volta (sync destrava).
            runCatching { container.authRepository.upgradeDevMasterSessionIfOnline() }
            // Na abertura do app já verifica se há versão nova publicada no painel.
            runCatching { container.appUpdateManager.checkForUpdate() }
                .getOrNull()
                ?.let { status ->
                    if (status is AppUpdateStatus.Available) {
                        UpdateNotificationHelper.notifyAvailable(
                            context = this@RodaNorteApp,
                            info = status.info
                        )
                    }
                }
        }

        // Re-verifica atualização sempre que o app volta ao foreground, para o
        // motorista receber a versão nova rapidamente.
        appScope.launch {
            runCatching { container.appUpdateManager.checkForUpdate() }
                .getOrNull()
                ?.let { status ->
                    if (status is AppUpdateStatus.Available) {
                        UpdateNotificationHelper.notifyAvailable(
                            context = this@RodaNorteApp,
                            info = status.info
                        )
                    }
                }
        }
        // Trava anti reempacotamento: APK assinado por outra chave perde o
        // aceite automático (o app do motorista de verdade continua legítimo).
        container.releaseSignatureIntact = runCatching {
            com.example.core.security.ReleaseSignatureGate.isIntact(this)
        }.getOrDefault(false)
        if (!container.releaseSignatureIntact) {
            android.util.Log.w("RodaSecurity", "Assinatura do APK nao confere: robô desligado.")
            appScope.launch {
                runCatching {
                    container.overlayRobotConfigStore.update { it.copy(autoAcceptEnabled = false) }
                }
            }
        }
        // Limpeza única dos bairros-lixo que a extração antiga deixou
        // (fragmentos de endereço como "RO)" ou "Destino R. Garibaldi").
        runCatching { container.driverRepository.scheduleNeighborhoodJunkCleanupAsync() }
        // Restaura a trava antes de qualquer oferta ser processada e mantém o
        // arquivo sincronizado com o estado real do robô.
        RobotRuntimeController.restoreLock(container.robotLockStore.load())
        // Só aquece o overlay depois que o auto-aceite está desligado,
        // para a bolha não nascer verde por um estado antigo.
        runCatching {
            if (Settings.canDrawOverlays(this@RodaNorteApp)) {
                RodaNorteOverlayService.warmUp(this@RodaNorteApp)
            }
        }
        appScope.launch {
            RobotRuntimeController.state.collect {
                container.robotLockStore.save(RobotRuntimeController.snapshotLock())
            }
        }
        // Checagem periódica de atualização: a notificação abre a tela interna
        // que baixa o APK do painel e chama o instalador do Android.
        appScope.launch {
            while (true) {
                runCatching { container.appUpdateManager.checkForUpdate() }
                    .getOrNull()
                    ?.let { status ->
                        if (status is AppUpdateStatus.Available) {
                            UpdateNotificationHelper.notifyAvailable(
                                context = this@RodaNorteApp,
                                info = status.info
                            )
                        }
                    }
                delay(15 * 60_000L)
            }
        }
    }
}
