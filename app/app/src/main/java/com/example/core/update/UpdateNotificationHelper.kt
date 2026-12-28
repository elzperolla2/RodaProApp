package com.example.core.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.ui.update.UpdateActivity

/**
 * Notificação de atualização disponível. A atualização é feita pelo fluxo do
 * próprio app (download + instalador do Android), sem Play Store.
 */
object UpdateNotificationHelper {

    private const val CHANNEL_ID = "rodanorte_updates"
    private const val PREFS = "rodanorte_update_notify"
    private const val KEY_LAST_NOTIFIED = "last_version"
    private const val KEY_LAST_NOTIFIED_AT = "last_version_at"
    private const val BASE_ID = 6100

    fun notifyAvailable(context: Context, info: AppReleaseInfo) {
        if (info.version <= 0) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        // Não repete a cada checagem, mas reavisa depois de 6 h se a versão
        // continua sem instalar (ex.: notificação dispensada ou permissão
        // concedida depois) — antes, uma vez avisado, nunca mais avisava.
        if (!AppUpdatePolicy.shouldNotify(
                version = info.version,
                lastNotifiedVersion = prefs.getInt(KEY_LAST_NOTIFIED, 0),
                lastNotifiedAtMillis = prefs.getLong(KEY_LAST_NOTIFIED_AT, 0L),
                nowMillis = now
            )
        ) return

        ensureChannel(context)
        val id = BASE_ID + (info.version % 1000)
        val pending = PendingIntent.getActivity(
            context,
            id,
            UpdateActivity.intent(context, info),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Atualização RodaNorte ${info.versionName.ifBlank { info.version.toString() }} disponível")
            .setContentText("Toque para baixar e instalar")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    info.changelog.ifBlank { "Nova versão disponível. Toque para atualizar." }
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
            prefs.edit().putInt(KEY_LAST_NOTIFIED, info.version).putLong(KEY_LAST_NOTIFIED_AT, now).apply()
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Atualizações do RodaNorte",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisos de nova versão do app"
            }
        )
    }
}
