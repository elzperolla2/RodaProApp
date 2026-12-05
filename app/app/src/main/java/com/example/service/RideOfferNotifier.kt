package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.core.location.GoogleMapsIntentHelper
import com.example.data.repository.DetectedOfferOutcome
import com.example.ui.components.RodaFormatters

/**
 * Notificação discreta de oferta detectada. O card flutuante continua sendo o
 * alerta principal; esta notificação guarda os detalhes e oferece ações de mapa.
 */
object RideOfferNotifier {

    private const val CHANNEL_ID = "rodanorte_ofertas"
    private const val BASE_ID = 4700

    fun notifyOffer(
        context: Context,
        platformName: String,
        outcome: DetectedOfferOutcome
    ) {
        val offer = outcome.offer
        val evaluation = outcome.evaluation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        ensureChannel(context)
        val fare = RodaFormatters.brl(offer.fareBrl)
        val totalKm = offer.pickupDistanceKm + offer.tripDistanceKm
        val duration = RodaFormatters.durationMinutes(offer.durationMinutes, offer.etaEstimated)
        val perKm = "R$ ${"%.2f".format(evaluation.earningsPerKm).replace('.', ',')}/km"
        val perHour = if (offer.durationMinutes > 0) {
            "R$ ${"%.0f".format(evaluation.earningsPerHour)}/h"
        } else {
            "—/h"
        }
        val summary = "${"%.1f".format(totalKm).replace('.', ',')} km • $duration • $perKm • $perHour"
        val details = buildString {
            if (offer.originText.isNotBlank()) appendLine("Embarque: ${offer.originText}")
            if (offer.destinationText.isNotBlank()) appendLine("Destino: ${offer.destinationText}")
            append("$fare • $summary")
        }

        val notificationId = if (outcome.rideId > 0L) {
            BASE_ID + (outcome.rideId % 1000).toInt()
        } else {
            BASE_ID + Math.abs((offer.originText + offer.destinationText).hashCode()) % 1000
        }
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle("Corrida detectada • $platformName • $fare")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details.trim()))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(openApp)

        val routeUrl = GoogleMapsIntentHelper.buildMultiStopRouteUrl(
            pickup = offer.originText,
            destination = offer.destinationText
        )
        if (routeUrl != null) {
            builder.addAction(
                android.R.drawable.ic_menu_directions,
                "Rota completa",
                PendingIntent.getActivity(
                    context,
                    notificationId * 10 + 1,
                    Intent(Intent.ACTION_VIEW, Uri.parse(routeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        }
        if (offer.originText.isNotBlank()) {
            builder.addAction(
                android.R.drawable.ic_menu_myplaces,
                "Embarque",
                PendingIntent.getActivity(
                    context,
                    notificationId * 10 + 2,
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(GoogleMapsIntentHelper.buildSearchUrl(offer.originText))
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        }
        if (offer.destinationText.isNotBlank()) {
            builder.addAction(
                android.R.drawable.ic_menu_mylocation,
                "Destino",
                PendingIntent.getActivity(
                    context,
                    notificationId * 10 + 3,
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(GoogleMapsIntentHelper.buildSearchUrl(offer.destinationText))
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Ofertas de corrida",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Oferta detectada com valor, endereços e atalho de rota"
                setSound(null, null)
                enableVibration(false)
            }
        )
    }
}
