package com.example

import android.app.NotificationManager
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.RidePlatform
import com.example.data.repository.DetectedOfferOutcome
import com.example.domain.rides.MatchedNeighborhood
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationResult
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.SemaphoreGrade
import com.example.service.RideOfferNotifier
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verificação manual do card de notificação: publica a oferta de exemplo e
 * confere que ela chegou ao NotificationManager. Usado só para inspeção com o
 * `adb` (o card fica no shade depois do teste).
 */
@RunWith(AndroidJUnit4::class)
class OfferNotificationRenderTest {

    @Test
    fun postsOfferCardNotification() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val offer = ParsedRideOffer(
            platform = RidePlatform.UBER,
            fareBrl = 24.90,
            pickupDistanceKm = 1.2,
            tripDistanceKm = 7.8,
            durationMinutes = 18,
            originText = "Av. Brasil, 1200 - Nova Brasília",
            destinationText = "R. Amazonas, 240 - Centro",
            passengerRating = 4.9
        )
        val evaluation = RideEvaluationResult(
            earningsPerKm = 2.77,
            earningsPerHour = 83.0,
            earningsPerMinute = 1.38,
            totalDistanceKm = 9.0,
            estimatedCostBrl = 10.80,
            estimatedNetProfitBrl = 14.10,
            profitMarginPercent = 56.6,
            semaphoreGrade = SemaphoreGrade.OTIMA,
            originNeighborhood = MatchedNeighborhood("Nova Brasília", NeighborhoodRisk.BOM),
            destinationNeighborhood = MatchedNeighborhood("Centro", NeighborhoodRisk.MEDIO),
            autoAcceptApproved = true,
            autoAcceptReason = "Dentro das metas",
            netPerHourBrl = 80.6,
            totalMinutes = 18
        )
        val outcome = DetectedOfferOutcome(
            rideId = 0L,
            offer = offer,
            evaluation = evaluation,
            savedState = RideRecordState.TOCADA,
            config = RideEvaluationConfig()
        )

        RideOfferNotifier.notifyOffer(context, "Uber", outcome)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val posted = manager.activeNotifications.any { it.id == 4700 }
        assertTrue("Notificação da oferta não foi publicada", posted)
    }
}
