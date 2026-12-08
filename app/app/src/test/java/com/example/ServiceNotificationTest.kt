package com.example

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.service.ServiceStatusNotifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * No Android 13+ o motorista pode deslizar e esconder a notificação do serviço
 * em primeiro plano. Para isso ela não pode ser "ongoing"; o card da oferta
 * continua sendo a única notificação que aparece sozinha.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServiceNotificationTest {

    @Test
    fun serviceNotificationIsDismissibleAndSilent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notification = ServiceStatusNotifier.build(context)

        assertFalse(
            "notificação do serviço não pode ser fixa (ongoing)",
            notification.flags and Notification.FLAG_ONGOING_EVENT != 0
        )
        assertEquals("RodaNorte", notification.extras.getCharSequence(NotificationCompat.EXTRA_TITLE).toString())
        assertEquals(
            "Monitorando ofertas • deslize para ocultar",
            notification.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString()
        )
    }
}
