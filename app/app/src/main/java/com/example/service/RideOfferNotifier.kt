package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.location.GoogleMapsIntentHelper
import com.example.core.network.PlatformLogoCache
import com.example.data.repository.DetectedOfferOutcome
import com.example.domain.rides.NotificationQuietHours
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.components.RodaFormatters
import java.util.Locale

/**
 * Notificação da oferta mais recente. Usa um único ID para substituir a
 * anterior em vez de empilhar uma notificação por corrida, como o RodaPro.
 * O layout expandido mostra valor, R$/km, R$/h, avaliação, endereços e os
 * atalhos "Ver embarque"/"Ver destino".
 */
object RideOfferNotifier {

    private const val CHANNEL_ID = "rodanorte_ofertas"
    private const val NOTIFICATION_ID = 4700
    private const val LEGACY_NOTIFICATION_END = 5699
    private const val PREFS = "rodanorte_offer_notifications"
    private const val KEY_LEGACY_CLEARED = "legacy_ids_cleared"
    private val BR = Locale("pt", "BR")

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
        if (NotificationQuietHours.isQuietNow(outcome.config)) return

        ensureChannel(context)

        val fare = RodaFormatters.brl(offer.fareBrl)
        val perKm = if (evaluation.earningsPerKm > 0.0) {
            String.format(BR, "%.2f", evaluation.earningsPerKm)
        } else {
            "—"
        }
        // Ganho por hora é líquido (lucro estimado ÷ tempo total), conforme a
        // mesma fórmula usada na classificação e na tela de Corridas.
        val perHour = if (evaluation.totalMinutes > 0) {
            String.format(BR, "%.1f", evaluation.netPerHourBrl)
        } else {
            "—"
        }
        val gradeLabel = when (evaluation.semaphoreGrade) {
            SemaphoreGrade.CATASTROFE -> "Ruim"
            else -> evaluation.semaphoreGrade.label
        }
        val gradeColor = when (evaluation.semaphoreGrade) {
            SemaphoreGrade.OTIMA, SemaphoreGrade.BOA -> Color.parseColor("#059669")
            SemaphoreGrade.MEDIA -> Color.parseColor("#B45309")
            SemaphoreGrade.RUIM, SemaphoreGrade.CATASTROFE -> Color.parseColor("#DC2626")
        }
        val origin = cleanAddress(offer.originText)
        val destination = cleanAddress(offer.destinationText)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val collapsed = RemoteViews(context.packageName, R.layout.notification_offer_collapsed).apply {
            bindHeader(context, this, platformName, gradeLabel, gradeColor)
            setTextViewText(R.id.txt_fare, fare)
            setTextViewText(
                R.id.txt_metrics,
                "R$ $perKm/km • R$ $perHour/h • $gradeLabel"
            )
        }
        val expanded = RemoteViews(context.packageName, R.layout.notification_offer_expanded).apply {
            bindHeader(context, this, platformName, gradeLabel, gradeColor)
            setTextViewText(R.id.txt_fare, fare)
            setTextViewText(R.id.txt_per_km, perKm)
            setTextViewText(R.id.txt_per_hour, perHour)
            setTextViewText(R.id.txt_verdict, gradeLabel)
            setTextColor(R.id.txt_verdict, gradeColor)
            setTextViewText(R.id.txt_origin, origin.ifBlank { "Embarque não informado" })
            setTextViewText(R.id.txt_destination, destination.ifBlank { "Destino não informado" })

            val embarkPi = mapPendingIntent(context, origin, NOTIFICATION_ID * 10 + 1)
            if (embarkPi != null) {
                setOnClickPendingIntent(R.id.btn_embark, embarkPi)
            } else {
                setTextViewText(R.id.btn_embark, "Sem embarque")
            }
            val destPi = mapPendingIntent(context, destination, NOTIFICATION_ID * 10 + 2)
            if (destPi != null) {
                setOnClickPendingIntent(R.id.btn_destination, destPi)
            } else {
                setTextViewText(R.id.btn_destination, "Sem destino")
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setContentIntent(openApp)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)

        val manager = NotificationManagerCompat.from(context)
        // Versões anteriores empilhavam uma notificação por corrida. Limpa
        // essa faixa uma única vez; daqui em diante o ID fixo substitui a
        // oferta anterior e o motorista vê somente a mais recente.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_LEGACY_CLEARED, false)) {
            for (id in NOTIFICATION_ID..LEGACY_NOTIFICATION_END) {
                manager.cancel(id)
            }
            prefs.edit().putBoolean(KEY_LEGACY_CLEARED, true).apply()
        }
        manager.notify(NOTIFICATION_ID, builder.build())
    }

    /** Remove a notificação da oferta atual (aceite, recusa, expiração ou card fechado). */
    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    private fun bindHeader(
        context: Context,
        views: RemoteViews,
        platformName: String,
        gradeLabel: String,
        gradeColor: Int
    ) {
        views.setTextViewText(R.id.txt_app, "RodaNorte")
        views.setTextViewText(R.id.txt_platform, "$platformName • agora")
        views.setTextViewText(R.id.txt_grade, gradeLabel)
        views.setTextColor(R.id.txt_grade, gradeColor)

        // O package da oferta não vem no outcome; tenta pelo nome da plataforma
        // e cai no ícone do app quando não houver logo cadastrada.
        val logo = runCatching {
            PlatformCatalog.allSpecs
                .firstOrNull { it.name.equals(platformName, ignoreCase = true) }
                ?.packageName
                ?.let { PlatformLogoCache.bitmapFor(it) }
        }.getOrNull()
        if (logo != null) {
            views.setImageViewBitmap(R.id.img_platform, logo)
        } else {
            views.setImageViewResource(
                R.id.img_platform,
                context.applicationInfo.icon.takeIf { it != 0 }
                    ?: android.R.drawable.ic_menu_directions
            )
        }
    }

    private fun mapPendingIntent(
        context: Context,
        address: String,
        requestCode: Int
    ): PendingIntent? {
        if (address.isBlank()) return null
        val url = GoogleMapsIntentHelper.buildSearchUrl(address)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun cleanAddress(value: String): String =
        value.replace(Regex("\\s+"), " ").trim()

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
                description = "Última oferta detectada com valor, R$/km, R$/h e atalhos de mapa"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
        )
    }
}
