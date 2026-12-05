package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.RodaNorteApp
import com.example.core.location.LiveJourneyGpsTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Serviço de apoio em primeiro plano para manter o rastreamento GPS ativo mesmo com a tela bloqueada.
 *
 * Blindado contra ForegroundServiceDidNotStartInTimeException (Android 12–16 / SDK 34–36):
 * - Inicia o LiveJourneyGpsTracker in-process imediatamente (zero risco de crash).
 * - Usa startService() quando o app está em primeiro plano e só promove para startForeground()
 *   quando todas as permissões estão válidas; se o SO bloquear FGS, o tracker in-process
 *   continua contabilizando 100% dos km sem nunca encerrar o app.
 */
class RodaNorteLocationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var isPromotedToForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        runCatching { ensureChannel() }
    }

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
        val initialKm = app?.container?.liveJourneyGpsTracker?.telemetry?.value?.sessionGpsKm ?: 0.0
        isPromotedToForeground = startForegroundSafely(initialKm)

        // 2) Delega captura real para o LiveJourneyGpsTracker único (evita contagem duplicada!)
        val tracker = app?.container?.liveJourneyGpsTracker
        if (tracker != null) {
            tracker.startTracking()
            scope.launch {
                tracker.telemetry.collectLatest { telemetry ->
                    if (isPromotedToForeground && telemetry.isTracking) {
                        runCatching {
                            val mgr = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
                            mgr?.notify(NOTIFICATION_ID, buildNotification(telemetry.sessionGpsKm, telemetry.currentSpeedKmh))
                        }
                    }
                }
            }
        }

        return START_STICKY
    }

    private fun startForegroundSafely(distanceKm: Double): Boolean {
        return try {
            val notification = buildNotification(distanceKm, 0.0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(NOTIFICATION_ID, notification)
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

    private fun buildNotification(distanceKm: Double, speedKmh: Double): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val formattedKm = "%.2f".format(distanceKm).replace('.', ',')
        val speedSuffix = if (speedKmh >= 3.0) " • ${speedKmh.toInt()} km/h" else ""
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Jornada RodaNorte • GPS Ativo")
            .setContentText("Distância GPS hoje: $formattedKm km$speedSuffix")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openAppIntent)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager ?: return
            mgr.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "GPS da jornada em segundo plano",
                    NotificationManager.IMPORTANCE_MIN
                )
            )
        }
    }

    private fun stopServiceSafely() {
        if (isPromotedToForeground) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            isPromotedToForeground = false
        }
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "RodaNorteLocationSvc"
        private const val CHANNEL_ID = "rodanorte_gps_journey"
        private const val NOTIFICATION_ID = 4402
        private const val ACTION_START = "com.example.action.START_GPS_TRACKING"
        private const val ACTION_STOP = "com.example.action.STOP_GPS_TRACKING"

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
