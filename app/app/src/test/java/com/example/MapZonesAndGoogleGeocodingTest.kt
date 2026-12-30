package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.location.GoogleFirstGeocoder
import com.example.core.network.HttpsClientFactory
import com.example.core.network.NetworkMonitor
import com.example.core.security.ResilientCryptoManager
import com.example.core.security.SecureSessionStore
import com.example.data.local.DaySessionStore
import com.example.data.local.MapZoneEntity
import com.example.data.local.OverlayRobotConfigStore
import com.example.data.local.RideEntity
import com.example.data.local.RodaNorteDatabase
import com.example.data.repository.DriverOperationsRepository
import com.example.domain.rides.LatLonPoint
import com.example.domain.rides.MapZoneBlockMode
import com.example.domain.rides.MapZoneEvaluator
import com.example.domain.rides.MapZoneShape
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.RideTextAndRouteParser
import com.example.domain.rides.SemaphoreGrade
import com.example.data.local.RidePlatform
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MapZonesAndGoogleGeocodingTest {

    @Test
    fun `map zone evaluator supports square hexagon freehand simplification and block modes`() {
        val square = MapZoneEvaluator.createSquarePolygon(-10.880, -61.960, -10.890, -61.950)
        assertEquals(4, square.size)
        assertTrue(MapZoneEvaluator.containsPoint(square, -10.885, -61.955))
        assertFalse(MapZoneEvaluator.containsPoint(square, -10.870, -61.955))

        val hexagon = MapZoneEvaluator.createHexagonPolygon(-10.885, -61.955, -10.880, -61.955)
        assertEquals(6, hexagon.size)
        assertTrue(MapZoneEvaluator.containsPoint(hexagon, -10.885, -61.955))

        val rawFreehand = (0..30).map { i ->
            LatLonPoint(-10.885 + i * 0.00001, -61.955 + if (i % 5 == 0) 0.001 else 0.0)
        }
        val simplified = MapZoneEvaluator.simplifyFreehandPolygon(rawFreehand, toleranceDeg = 0.00022)
        assertTrue(simplified.size < rawFreehand.size)
        assertTrue(simplified.size >= 3)

        val inside = LatLonPoint(-10.885, -61.955)
        val outside = LatLonPoint(-10.850, -61.910)

        val pickupZone = MapZoneEntity(
            id = 1L,
            name = "Embarque Proibido",
            shapeType = MapZoneShape.SQUARE.name,
            blockMode = MapZoneBlockMode.PICKUP.name,
            pointsSerialized = MapZoneEvaluator.serializePoints(square),
            centerLat = -10.885,
            centerLon = -61.955,
            enabled = true
        )
        assertTrue(MapZoneEvaluator.evaluateZones(listOf(pickupZone), inside, outside).blocked)
        assertFalse(MapZoneEvaluator.evaluateZones(listOf(pickupZone), outside, inside).blocked)

        val dropoffZone = pickupZone.copy(blockMode = MapZoneBlockMode.DROPOFF.name, name = "Desembarque Proibido")
        assertFalse(MapZoneEvaluator.evaluateZones(listOf(dropoffZone), inside, outside).blocked)
        assertTrue(MapZoneEvaluator.evaluateZones(listOf(dropoffZone), outside, inside).blocked)

        val bothZone = pickupZone.copy(blockMode = MapZoneBlockMode.BOTH.name)
        assertTrue(MapZoneEvaluator.evaluateZones(listOf(bothZone), inside, outside).blocked)
        assertTrue(MapZoneEvaluator.evaluateZones(listOf(bothZone), outside, inside).blocked)

        val disabledZone = bothZone.copy(enabled = false)
        assertFalse(MapZoneEvaluator.evaluateZones(listOf(disabledZone), inside, inside).blocked)
    }

    @Test
    fun `google first geocoder cleans inDrive truncated POIs and parses google responses`() {
        val cleaned = GoogleFirstGeocoder.cleanRawAddress("A Tai Max Ji-Paraná (Av. Brasil - Nova Bras…")
        assertEquals("Tai Max Ji-Paraná (Avenida Brasil - Nova Bras)", cleaned)

        val candidates = GoogleFirstGeocoder.extractAddressSearchCandidates(
            "A Tai Max Ji-Paraná (Av. Brasil - Nova Brasília)...",
            "Ji-Paraná - RO"
        )
        assertTrue(candidates.isNotEmpty())
        assertTrue(candidates.any { it.contains("Tai Max Ji-Paraná") })
        assertTrue(candidates.any { it.contains("Avenida Brasil") })

        val geocodeJson = """
            {
              "status": "OK",
              "results": [
                {
                  "types": ["locality", "political"],
                  "formatted_address": "Ji-Paraná - RO, Brasil",
                  "geometry": { "location": { "lat": -10.885, "lng": -61.951 } }
                },
                {
                  "types": ["street_address"],
                  "formatted_address": "Av. Brasil, 1200 - Nova Brasília, Ji-Paraná - RO",
                  "geometry": { "location": { "lat": -10.8781, "lng": -61.9362 } }
                }
              ]
            }
        """.trimIndent()
        val geocodePoint = GoogleFirstGeocoder.parseGoogleGeocodingResponse(geocodeJson, "fallback")
        assertNotNull(geocodePoint)
        assertEquals(-10.8781, geocodePoint!!.latitude, 0.0001)
        assertEquals(-61.9362, geocodePoint.longitude, 0.0001)

        val placesJson = """
            {
              "status": "OK",
              "results": [
                {
                  "name": "Supermercado Tai Max",
                  "formatted_address": "Av. Brasil, 1200 - Nova Brasília, Ji-Paraná - RO, Brasil",
                  "geometry": { "location": { "lat": -10.8777, "lng": -61.9355 } }
                }
              ]
            }
        """.trimIndent()
        val placePoints = GoogleFirstGeocoder.parseGooglePlacesTextSearchResponse(placesJson, limit = 5)
        assertEquals(1, placePoints.size)
        assertTrue(placePoints.first().resolvedLabel.contains("Supermercado Tai Max"))
        assertEquals(-10.8777, placePoints.first().latitude, 0.0001)
    }

    @Test
    fun `database migration 7 to 8 creates map_zones and preserves existing rides`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_7_8_test.db"
        context.deleteDatabase(dbName)

        // Cria schema completo, semeia uma corrida v7 via DAO e remove map_zones com user_version=7
        val seedDb = Room.databaseBuilder(context, RodaNorteDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            seedDb.rideDao().insertRide(
                RideEntity(
                    driverId = "drv1",
                    platform = RidePlatform.INDRIVE.name,
                    grossAmount = 18.0,
                    platformFeeAmount = 0.0,
                    netPlatformAmount = 18.0,
                    distanceKm = 4.5,
                    durationMinutes = 12,
                    timestampMillis = 100_000L,
                    captureSource = "AUTOMATIC_ACCESSIBILITY",
                    estimatedCostBrl = 3.5,
                    estimatedNetProfitBrl = 14.5,
                    notes = "seed"
                )
            )
        }
        val rawSql = seedDb.openHelper.writableDatabase
        rawSql.execSQL("DROP TABLE IF EXISTS map_zones")
        rawSql.execSQL("PRAGMA user_version = 7")
        seedDb.close()

        val migratedDb = Room.databaseBuilder(context, RodaNorteDatabase::class.java, dbName)
            .addMigrations(RodaNorteDatabase.MIGRATION_7_8)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val rides = migratedDb.rideDao().getRecentRidesOnce("drv1", 10)
            assertEquals(1, rides.size)
            assertEquals("INDRIVE", rides.first().platform)

            val insertedId = migratedDb.mapZoneDao().upsertZone(
                MapZoneEntity(
                    name = "Zona Teste",
                    shapeType = MapZoneShape.HEXAGON.name,
                    blockMode = MapZoneBlockMode.BOTH.name,
                    pointsSerialized = "-10.88,-61.95;-10.89,-61.95;-10.89,-61.94",
                    centerLat = -10.886,
                    centerLon = -61.946,
                    enabled = true
                )
            )
            assertTrue(insertedId > 0L)
            assertEquals(1, migratedDb.mapZoneDao().getZonesOnce().size)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `inDrive offer coalesces duplicate readings and updates metrics via background enrichment`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RodaNorteDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val crypto = ResilientCryptoManager(context)
        val sessionStore = SecureSessionStore(context, crypto)
        val configStore = OverlayRobotConfigStore(context)
        val repo = DriverOperationsRepository(
            journeyDao = db.journeyDao(),
            gpsTrackDao = db.gpsTrackDao(),
            fuelingDao = db.fuelingDao(),
            rideDao = db.rideDao(),
            neighborhoodRuleDao = db.neighborhoodRuleDao(),
            vehicleProfileDao = db.vehicleProfileDao(),
            maintenanceDao = db.maintenanceDao(),
            notificationDao = db.notificationDao(),
            muralDao = db.muralDao(),
            expenseDao = db.expenseDao(),
            database = db,
            overlayRobotConfigStore = configStore,
            sessionStore = sessionStore,
            networkMonitor = NetworkMonitor(context),
            httpsClientFactory = HttpsClientFactory { null },
            daySessionStore = DaySessionStore(context),
            appContext = context,
            mapZoneDao = db.mapZoneDao()
        )

        val config = RideEvaluationConfig(autoAcceptEnabled = false)
        val initialOffer = ParsedRideOffer(
            platform = RidePlatform.INDRIVE,
            fareBrl = 19.00,
            pickupDistanceKm = 1.4,
            tripDistanceKm = 0.0,
            durationMinutes = 3,
            originText = "Avenida Brasil, 1200",
            destinationText = "Hospital Municipal (Rua Duque…"
        )
        val outcome1 = repo.processDetectedOffer(
            driverId = "drv1",
            offer = initialOffer,
            promoteImmediatelyIfRobotAccepts = false,
            configOverride = config
        )
        assertEquals(RideRecordState.TOCADA, outcome1.savedState)

        // Segunda leitura da mesma oferta inDrive (texto completo) deve coalescer no mesmo ID, sem duplicar!
        val updatedOffer = initialOffer.copy(
            destinationText = "Hospital Municipal (Rua Duque de Caxias - Centro)"
        )
        val outcome2 = repo.processDetectedOffer(
            driverId = "drv1",
            offer = updatedOffer,
            promoteImmediatelyIfRobotAccepts = false,
            configOverride = config,
            existingRideId = outcome1.rideId
        )
        assertEquals(outcome1.rideId, outcome2.rideId)
        assertEquals(1, db.rideDao().getRecentRidesOnce("drv1", 10).size)

        // Enriquecimento em segundo plano preenche viagem/tempo/custo/lucro/nota no mesmo registro
        val enrichedOffer = updatedOffer.copy(tripDistanceKm = 6.2, durationMinutes = 14)
        val enrichedEval = repo.evaluateOfferForCard("drv1", enrichedOffer)
        repo.applyFullRouteEnrichment(
            driverId = "drv1",
            rideId = outcome1.rideId,
            updatedOffer = enrichedOffer,
            evaluation = enrichedEval,
            providerNote = "viagem estimada via mapa (OSRM)"
        )
        val saved = db.rideDao().getRideById(outcome1.rideId)!!
        assertEquals(6.2, saved.distanceKm, 0.01)
        assertEquals(enrichedEval.totalMinutes, saved.durationMinutes)
        assertEquals(enrichedEval.semaphoreGrade.name, saved.qualityRating)
        assertTrue(saved.notes.contains("viagem estimada"))
        assertNull(db.rideDao().getRideById(-999L))
        db.close()
    }
}
