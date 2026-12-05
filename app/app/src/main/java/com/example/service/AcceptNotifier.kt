package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.repository.DetectedOfferOutcome
import com.example.ui.components.RodaFormatters

object AcceptNotifier {

    private const val CHANNEL_ID = "rodanorte_robot_accepts"
    private const val NOTIFICATION_BASE_ID = 4600

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Aceites do Robô & Detecções",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifica imediatamente quando uma corrida é aceita automaticamente ou detectada"
                    enableVibration(true)
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    fun notifyAccepted(
        context: Context,
        outcome: DetectedOfferOutcome,
        isManualDetected: Boolean = false
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.w("RodaNorteAccept", "POST_NOTIFICATIONS negada: confirmacao nao exibida")
                return
            }
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Log.w("RodaNorteAccept", "Notificacoes desativadas pelo usuario: confirmacao nao exibida")
            return
        }

        ensureChannel(context)
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val openAppIntent = PendingIntent.getActivity(
            context,
            101,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val offer = outcome.offer
        val eval = outcome.evaluation
        val fareText = RodaFormatters.brl(offer.fareBrl)
        val perKmText = "R$ ${"%.2f".format(eval.earningsPerKm).replace('.', ',')}/km"
        val perHourText = if (offer.durationMinutes > 0) {
            "R$ ${"%.0f".format(eval.earningsPerHour)}/h"
        } else {
            "—/h"
        }
        val etaText = RodaFormatters.durationMinutes(offer.durationMinutes, offer.etaEstimated)
        val routeText = buildString {
            if (offer.originText.isNotBlank()) append(offer.originText)
            if (offer.destinationText.isNotBlank()) {
                if (isNotEmpty()) append(" → ")
                append(offer.destinationText)
            }
        }.ifBlank { eval.destinationNeighborhood.name.ifBlank { "Rota capturada" } }

        val titlePrefix = if (isManualDetected) "Corrida aceita (Manual)" else "Robô aceitou corrida"
        val title = "$titlePrefix • ${offer.platform.displayName} • $fareText"
        val summary = "$perKmText • $perHourText • $etaText • $routeText"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$summary\nRobô travado em Hard-Lock. Toque na bolha vermelha para destravar."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        val id = if (outcome.rideId > 0L) {
            NOTIFICATION_BASE_ID + (outcome.rideId % 1000).toInt()
        } else {
            NOTIFICATION_BASE_ID + (System.currentTimeMillis() % 1000).toInt()
        }
        runCatching { mgr.notify(id, notification) }
            .onFailure { Log.e("RodaNorteAccept", "Falha ao exibir confirmacao de aceite", it) }
    }
}
