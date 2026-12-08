package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity

/**
 * Notificação única dos serviços em primeiro plano do RodaNorte.
 *
 * O Android exige uma notificação para cada serviço em primeiro plano, mas não
 * exige uma por serviço: os dois serviços (GPS da jornada e Semáforo) usam o
 * MESMO ID e o MESMO canal, então o motorista vê apenas um item discreto em vez
 * de "GPS Ativo" + "Ativo em segundo plano". O texto é propositalmente mínimo.
 */
object ServiceStatusNotifier {

    const val NOTIFICATION_ID = 4400

    private const val CHANNEL_ID = "rodanorte_servico"
    private const val CHANNEL_LEGACY_GPS = "rodanorte_gps_journey"
    private const val CHANNEL_LEGACY_OVERLAY = "rodanorte_semaphore_overlay"

    fun build(context: Context): Notification {
        ensureChannel(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // A partir do Android 13 o motorista pode deslizar e esconder a
        // notificação do serviço (o Android continua mantendo o serviço em
        // primeiro plano). Por isso NÃO usamos setOngoing(true): assim o shade
        // fica limpo e só a notificação da oferta aparece. Em versões antigas
        // o sistema ainda mantém o item fixo, como antes.
        val contentText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            "Monitorando ofertas • deslize para ocultar"
        } else {
            "Monitorando ofertas"
        }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("RodaNorte")
            .setContentText(contentText)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .build()
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Serviço em segundo plano",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    description = "Mantém o Semáforo e o GPS da jornada ativos"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
            )
        }
        // Canais antigos: cada serviço tinha o seu e o motorista via duas
        // notificações fixas. Removê-los também limpa os itens já publicados.
        runCatching { manager.deleteNotificationChannel(CHANNEL_LEGACY_GPS) }
        runCatching { manager.deleteNotificationChannel(CHANNEL_LEGACY_OVERLAY) }
    }
}
