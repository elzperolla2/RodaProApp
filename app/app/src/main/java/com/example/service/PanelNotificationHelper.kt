package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.local.NotificationEntity

/**
 * Transforma notificações enviadas pelo painel em notificações do sistema.
 * O app faz polling em /api/v1/notifications; não é push FCM.
 */
object PanelNotificationHelper {

    private const val CHANNEL_ID = "rodanorte_panel"
    private const val PREFS = "rodanorte_panel_notify"
    private const val KEY_LAST_CREATED_AT = "last_created_at"

    fun notify(context: Context, items: List<NotificationEntity>) {
        if (items.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastNotified = prefs.getLong(KEY_LAST_CREATED_AT, 0L)
        val fresh = items
            .filter { it.createdAtMillis > lastNotified }
            .sortedBy { it.createdAtMillis }
        if (fresh.isEmpty()) return

        ensureChannel(context)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        fresh.takeLast(3).forEach { item ->
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(item.title)
                .setContentText(item.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(item.body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()
            runCatching {
                NotificationManagerCompat.from(context).notify(item.id.hashCode(), notification)
            }
        }
        prefs.edit().putLong(KEY_LAST_CREATED_AT, fresh.maxOf { it.createdAtMillis }).apply()
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Avisos do painel RodaNorte",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Comunicados enviados pela operação"
            }
        )
    }
}
