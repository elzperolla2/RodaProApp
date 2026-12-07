package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.example.RodaNorteApp
import com.example.core.location.LiveJourneyGpsTracker

/**
 * Serviço de apoio em primeiro plano para manter o rastreamento GPS ativo mesmo com a tela bloqueada.
 *
 * Blindado contra ForegroundServiceDidNotStartInTimeException (Android 12–16 / SDK 34–36):
 * - Inicia o LiveJourneyGpsTracker in-process imediatamente (zero risco de crash).
 * - Usa startService() quando o app está em primeiro plano e só promove para startForeground()
 *   quando todas as permissões estão válidas; se o SO bloquear FGS, o tracker in-process
 *   continua contabilizando 100% dos km sem nunca encerrar o app.
 *
 * A notificação é compartilhada com o RodaNorteOverlayService (ver
 * [ServiceStatusNotifier]): um único item "RodaNorte • Ativo" em vez de uma
 * notificação por serviço.
 */
class RodaNorteLocationService : Service() {

    private var isPromotedToForeground = false

    override fun onCreate() {
        super.onCreate()
        isRunning = true
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as? RodaNorteApp
        if (intent?.action == ACTION_STOP) {
            app?.container?.liveJourneyGpsTracker?.stopTracking(resetSessionCounters = false)
            stopServiceSafely()
            return START_NOT_STICKY
        }

        if (!SystemPermissionsHelper.hasLocationPermission(this)) {
            stopServiceSafely()
            return START_NOT_STICKY
        }

        // 1) Promove para Foreground Service com segurança máxima
        isPromotedToForeground = startForegroundSafely()

        // 2) Delega captura real para o LiveJourneyGpsTracker único (evita contagem duplicada!)
        app?.container?.liveJourneyGpsTracker?.startTracking()

        return START_STICKY
    }

    private fun startForegroundSafely(): Boolean {
        return try {
            val notification = ServiceStatusNotifier.build(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    ServiceStatusNotifier.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(ServiceStatusNotifier.NOTIFICATION_ID, notification)
            }
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "FGS localização negado pelo sistema; mantendo tracker in-process ativo.", e)
            false
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Android 12+ restringiu startForeground neste momento; mantendo tracker in-process.", e)
            false
        } catch (t: Throwable) {
            Log.w(TAG, "Falha ao promover serviço GPS para foreground; mantendo tracker in-process.", t)
            false
        }
    }

    private fun stopServiceSafely() {
        if (isPromotedToForeground) {
            // Se o Semáforo continua em primeiro plano, mantém a notificação
            // compartilhada; removê-la aqui apagaria o item dos dois serviços.
            val mode = if (RodaNorteOverlayService.isRunning) {
                STOP_FOREGROUND_DETACH
            } else {
                STOP_FOREGROUND_REMOVE
            }
            runCatching { stopForeground(mode) }
            isPromotedToForeground = false
        }
        stopSelf()
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    companion object {
        private const val TAG = "RodaNorteLocationSvc"
        private const val ACTION_START = "com.example.action.START_GPS_TRACKING"
        private const val ACTION_STOP = "com.example.action.STOP_GPS_TRACKING"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context): Boolean {
            val app = context.applicationContext as? RodaNorteApp
            val trackerStarted = app?.container?.liveJourneyGpsTracker?.startTracking() ?: false

            if (!SystemPermissionsHelper.hasLocationPermission(context)) {
                return false
            }

            // Usa startService() (nunca dispara ForegroundServiceDidNotStartInTimeException
            // caso o Android bloqueie o FGS enquanto uma permissão/dialog está fechando!)
            val intent = Intent(context, RodaNorteLocationService::class.java).apply {
                action = ACTION_START
            }
            val serviceStarted = try {
                context.startService(intent)
                true
            } catch (e: SecurityException) {
                Log.w(TAG, "Permissão recusada ao iniciar serviço GPS; tracker in-process ativo.", e)
                false
            } catch (e: IllegalStateException) {
                Log.w(TAG, "App em transição ao iniciar serviço GPS; tracker in-process ativo.", e)
                false
            } catch (t: Throwable) {
                Log.w(TAG, "Erro ao iniciar RodaNorteLocationService; tracker in-process ativo.", t)
                false
            }
            return trackerStarted || serviceStarted
        }

        fun stop(context: Context, resetCounters: Boolean = false) {
            val app = context.applicationContext as? RodaNorteApp
            app?.container?.liveJourneyGpsTracker?.stopTracking(resetSessionCounters = resetCounters)
            val intent = Intent(context, RodaNorteLocationService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }

        fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double =
            LiveJourneyGpsTracker.haversineKm(lat1, lon1, lat2, lon2)
    }
}
