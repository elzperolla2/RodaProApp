package com.example.domain.rides

import com.example.core.time.RodaTime

/**
 * Silêncio de notificações no estilo RodaPro: 22h–7h por padrão.
 * O intervalo pode atravessar a meia-noite.
 */
object NotificationQuietHours {

    fun isQuiet(hour: Int, startHour: Int, endHour: Int): Boolean {
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        if (start == end) return false
        val h = hour.coerceIn(0, 23)
        return if (start < end) {
            h >= start && h < end
        } else {
            h >= start || h < end
        }
    }

    fun isQuietNow(config: RideEvaluationConfig): Boolean {
        if (!config.notificationQuietEnabled) return false
        val hour = RodaTime.hourOfDay(System.currentTimeMillis())
        return isQuiet(
            hour = hour,
            startHour = config.notificationQuietStartHour,
            endHour = config.notificationQuietEndHour
        )
    }
}
