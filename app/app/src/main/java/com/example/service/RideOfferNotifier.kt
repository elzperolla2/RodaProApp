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
 * Notificação-card da oferta mais recente.
 *
 * - ID fixo: a oferta nova substitui a anterior em vez de empilhar.
 * - Canal de importância alta: o card aparece como heads-up mesmo quando o
 *   overlay é bloqueado pela plataforma (proteção contra overlay), que é o
 *   cenário em que a notificação vira o card principal.
 * - Layout próprio espelhando o card do Semáforo: plataforma, valor, R$/km,
 *   R$/h, lucro, rota e atalhos de mapa.
 */
object RideOfferNotifier {

    private const val CHANNEL_ID = "rodanorte_ofertas_v2"
    private const val CHANNEL_ID_LEGACY = "rodanorte_ofertas"
    private const val NOTIFICATION_ID = 4700
    private const val LEGACY_NOTIFICATION_END = 5699
    private const val PREFS = "rodanorte_offer_notifications"
    private const val KEY_LEGACY_CLEARED = "legacy_ids_cleared"
    private val BR = Locale("pt", "BR")

    fun notifyOffer(
        context: Context,
        platformName: String,
        outcome: DetectedOfferOutcome,
        /** Reexibição com dados melhores (rota estimada): não toca de novo. */
        silentUpdate: Boolean = false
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
        // Horário de silêncio: o card continua aparecendo (o motorista pode
        // estar com o overlay bloqueado), mas sem som/vibração.
        val quiet = NotificationQuietHours.isQuietNow(outcome.config)

        ensureChannel(context)

        val fare = RodaFormatters.brl(offer.fareBrl)
        val perKm = if (evaluation.earningsPerKm > 0.0) {
            String.format(BR, "%.2f", evaluation.earningsPerKm)
        } else {
            "—"
        }
        // Ganho por hora BRUTO (valor ÷ tempo total), igual ao R$/km do card.
        // O lucro líquido aparece em "Lucro" e é o que a nota usa.
        val perHour = if (evaluation.totalMinutes > 0) {
            String.format(BR, "%.1f", evaluation.earningsPerHour)
        } else {
            "—"
        }
        val netProfit = RodaFormatters.brl(evaluation.estimatedNetProfitBrl)
        val distanceKm = evaluation.totalDistanceKm
        val distanceLabel = if (distanceKm > 0.0) {
            String.format(BR, "%.1f km", distanceKm)
        } else {
            "—"
        }
        val timeLabel = if (evaluation.totalMinutes > 0) {
            if (evaluation.timeEstimated) {
                "~${evaluation.totalMinutes} min"
            } else {
                "${evaluation.totalMinutes} min"
            }
        } else {
            "—"
        }
        val gradeLabel = evaluation.semaphoreGrade.label
        val gradeColor = gradeColor(evaluation.semaphoreGrade)
        val profitColor = if (evaluation.estimatedNetProfitBrl >= 0.0) {
            Color.parseColor("#00E676")
        } else {
            Color.parseColor("#FF5252")
        }
        val origin = cleanAddress(offer.originText)
        val destination = cleanAddress(offer.destinationText)
        val routeSummary = listOf(origin, destination)
            .filter { it.isNotBlank() }
            .joinToString(" → ")
            .ifBlank { "Embarque e destino não informados" }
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
                "R$ $perKm/km • R$ $perHour/h • $distanceLabel • $timeLabel"
            )
            setTextViewText(R.id.txt_route, routeSummary)
        }
        val expanded = RemoteViews(context.packageName, R.layout.notification_offer_expanded).apply {
            bindHeader(context, this, platformName, gradeLabel, gradeColor)
            setTextViewText(R.id.txt_fare, fare)
            setTextViewText(R.id.txt_per_km, perKm)
            setTextViewText(R.id.txt_per_hour, perHour)
            setTextViewText(R.id.txt_profit, netProfit)
            setTextColor(R.id.txt_profit, profitColor)
            setTextViewText(
                R.id.txt_distance_time,
                "$distanceLabel • $timeLabel • $gradeLabel"
            )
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
            // Título/texto padrão: alguns fabricantes ignoram o layout
            // customizado no modo compacto. Com estes campos o motorista
            // sempre vê valor e métricas, mesmo no pior caso.
            .setContentTitle("Oferta • $platformName")
            .setContentText("$fare • R$ $perKm/km • R$ $perHour/h")
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setContentIntent(openApp)
            .setPriority(
                if (quiet) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH
            )
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(silentUpdate)
            .setSilent(quiet)
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)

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
        // Cancelar antes de publicar força o heads-up a cada nova oferta; só
        // atualizar o mesmo ID poderia deixar a notificação muda no shade.
        // Na reexibição silenciosa (rota estimada) não cancela: atualiza o
        // card no lugar, sem alertar de novo.
        if (!silentUpdate) {
            manager.cancel(NOTIFICATION_ID)
        }
        manager.notify(NOTIFICATION_ID, builder.build())
    }

    /** Remove a notificação da oferta atual (aceite, recusa, expiração). */
    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    /**
     * Diagnóstico para o Log do Robô: diz se a notificação-card realmente pode
     * aparecer. Sem isso, quando o card do overlay falha e a notificação também
     * está bloqueada, o painel não tinha como saber que o motorista ficou sem
     * nenhum dos dois.
     */
    fun availability(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return "permissão de notificação negada"
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return "notificações do app desativadas"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = manager?.getNotificationChannel(CHANNEL_ID)
            if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
                return "canal 'Ofertas de corrida' desativado"
            }
        }
        return "notificação publicada"
    }

    private fun gradeColor(grade: SemaphoreGrade): Int = when (grade) {
        SemaphoreGrade.EXTRAORDINARIA -> Color.parseColor("#00E5FF")
        SemaphoreGrade.OTIMA -> Color.parseColor("#00E676")
        SemaphoreGrade.BOA -> Color.parseColor("#4ADE80")
        SemaphoreGrade.MEDIA -> Color.parseColor("#FFB300")
        SemaphoreGrade.RUIM -> Color.parseColor("#FF5252")
        SemaphoreGrade.CATASTROFE -> Color.parseColor("#FF5252")
    }

    private fun bindHeader(
        context: Context,
        views: RemoteViews,
        platformName: String,
        gradeLabel: String,
        gradeColor: Int
    ) {
        views.setTextViewText(R.id.txt_app, "RodaNorte")
        // A notificação fica no shade como registro da última oferta, então o
        // texto não pode dizer "agora" para sempre. O horário relativo fica a
        // cargo do próprio Android (setWhen).
        views.setTextViewText(R.id.txt_platform, "$platformName • oferta")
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
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Ofertas de corrida",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Card da última oferta com valor, R$/km, R$/h, lucro e atalhos de mapa"
                    enableVibration(true)
                    setShowBadge(true)
                }
            )
        }
        // Canal antigo (importância baixa): removê-lo evita dois canais com o
        // mesmo assunto nas configurações do Android.
        runCatching { manager.deleteNotificationChannel(CHANNEL_ID_LEGACY) }
    }
}
