package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JourneyDao {
    @Query("SELECT * FROM journeys WHERE driverId = :driverId ORDER BY startedAtMillis DESC")
    fun observeJourneys(driverId: String): Flow<List<JourneyEntity>>

    @Query("SELECT * FROM journeys WHERE driverId = :driverId ORDER BY startedAtMillis ASC")
    suspend fun getAllJourneysOnce(driverId: String): List<JourneyEntity>

    @Query("SELECT COUNT(*) FROM journeys WHERE driverId = :driverId")
    suspend fun countJourneys(driverId: String): Int

    @Query("SELECT COUNT(*) FROM journeys")
    suspend fun countAllJourneys(): Int

    @Query("SELECT * FROM journeys WHERE driverId = :driverId AND status IN ('ACTIVE', 'PAUSED') ORDER BY startedAtMillis DESC LIMIT 1")
    fun observeCurrentOpenJourney(driverId: String): Flow<JourneyEntity?>

    @Query("SELECT * FROM journeys WHERE driverId = :driverId AND status IN ('ACTIVE', 'PAUSED') ORDER BY startedAtMillis DESC LIMIT 1")
    suspend fun getCurrentOpenJourney(driverId: String): JourneyEntity?

    @Query("SELECT * FROM journeys WHERE status = 'ACTIVE' ORDER BY startedAtMillis DESC LIMIT 1")
    suspend fun getAnyActiveJourney(): JourneyEntity?

    @Query("SELECT * FROM journeys WHERE id = :journeyId LIMIT 1")
    suspend fun getJourneyById(journeyId: Long): JourneyEntity?

    @Query("SELECT * FROM journeys WHERE driverId = :driverId AND syncStatus = 'PENDING_SYNC' ORDER BY startedAtMillis ASC")
    suspend fun getPendingSyncJourneys(driverId: String): List<JourneyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJourney(journey: JourneyEntity): Long

    @Update
    suspend fun updateJourney(journey: JourneyEntity)

    @Query(
        """
        UPDATE journeys 
        SET gpsDistanceKm = gpsDistanceKm + :deltaKm,
            lastGpsLatitude = :lat,
            lastGpsLongitude = :lon,
            gpsPointsCount = gpsPointsCount + 1
        WHERE id = :journeyId AND status = 'ACTIVE'
        """
    )
    suspend fun appendGpsDelta(journeyId: Long, deltaKm: Double, lat: Double, lon: Double)
}

@Dao
interface GpsTrackDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoint(point: GpsTrackPointEntity): Long

    @Query("SELECT * FROM gps_track_points WHERE journeyId = :journeyId ORDER BY timestampMillis ASC")
    suspend fun getPointsForJourney(journeyId: Long): List<GpsTrackPointEntity>
}

@Dao
interface FuelingDao {
    @Query("SELECT * FROM fuelings WHERE driverId = :driverId ORDER BY timestampMillis DESC")
    fun observeFuelings(driverId: String): Flow<List<FuelingEntity>>

    @Query("SELECT * FROM fuelings WHERE driverId = :driverId ORDER BY timestampMillis DESC LIMIT 1")
    fun observeLatestFueling(driverId: String): Flow<FuelingEntity?>

    @Query("SELECT * FROM fuelings WHERE driverId = :driverId ORDER BY timestampMillis DESC")
    suspend fun getFuelingsOnce(driverId: String): List<FuelingEntity>

    @Query("SELECT * FROM fuelings WHERE driverId = :driverId AND syncStatus = 'PENDING_SYNC' ORDER BY timestampMillis ASC")
    suspend fun getPendingSyncFuelings(driverId: String): List<FuelingEntity>

    @Query("SELECT COUNT(*) FROM fuelings")
    suspend fun countAllFuelings(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFueling(fueling: FuelingEntity): Long

    @Query("DELETE FROM fuelings WHERE id = :fuelingId")
    suspend fun deleteFuelingById(fuelingId: Long)
}

@Dao
interface RideDao {
    @Query("SELECT * FROM rides WHERE driverId = :driverId ORDER BY timestampMillis DESC")
    fun observeRides(driverId: String): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides WHERE driverId = :driverId AND rideState = 'REGISTRADA' AND timestampMillis >= :startOfDayMillis ORDER BY timestampMillis DESC")
    fun observeTodayRegisteredRides(driverId: String, startOfDayMillis: Long): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides WHERE id = :rideId LIMIT 1")
    suspend fun getRideById(rideId: Long): RideEntity?

    @Query("SELECT * FROM rides WHERE driverId = :driverId AND rideState IN ('REGISTRADA', 'TOCADA') AND syncStatus = 'PENDING_SYNC' ORDER BY timestampMillis ASC")
    suspend fun getPendingSyncRides(driverId: String): List<RideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRide(ride: RideEntity): Long

    @Query(
        "UPDATE rides SET rideState = 'REGISTRADA', captureSource = :captureSource, " +
            "autoAcceptedByRobot = :autoAccepted, syncStatus = 'PENDING_SYNC' WHERE id = :rideId"
    )
    suspend fun promoteTouchedToRegistered(rideId: Long, captureSource: String, autoAccepted: Boolean)

    /** Viagem estimada por rota (inDrive e afins): atualiza a distância. */
    @Query(
        "UPDATE rides SET distanceKm = :tripKm, notes = :notes, " +
            "syncStatus = 'PENDING_SYNC' WHERE id = :rideId"
    )
    suspend fun updateRideTripDistance(rideId: Long, tripKm: Double, notes: String)

    /** Atualiza rota + tempo + custos + lucro líquido + nota após cálculo em 2º plano. */
    @Query(
        "UPDATE rides SET distanceKm = :tripKm, durationMinutes = :durationMinutes, " +
            "estimatedCostBrl = :estimatedCostBrl, estimatedNetProfitBrl = :estimatedNetProfitBrl, " +
            "qualityRating = :qualityRating, notes = :notes, syncStatus = 'PENDING_SYNC' WHERE id = :rideId"
    )
    suspend fun updateEnrichedRideMetrics(
        rideId: Long,
        tripKm: Double,
        durationMinutes: Int,
        estimatedCostBrl: Double,
        estimatedNetProfitBrl: Double,
        qualityRating: String,
        notes: String
    )

    /** Atualiza oferta TOCADA existente quando chegam nós mais completos (evita spam da inDrive). */
    @Query(
        "UPDATE rides SET grossAmount = :grossAmount, netPlatformAmount = :netPlatformAmount, " +
            "pickupDistanceKm = :pickupDistanceKm, distanceKm = :tripDistanceKm, " +
            "durationMinutes = :durationMinutes, originText = :originText, " +
            "destinationText = :destinationText, originNeighborhood = :originNeighborhood, " +
            "destinationNeighborhood = :destinationNeighborhood, estimatedCostBrl = :estimatedCostBrl, " +
            "estimatedNetProfitBrl = :estimatedNetProfitBrl, qualityRating = :qualityRating, " +
            "timestampMillis = :timestampMillis, notes = :notes, syncStatus = 'PENDING_SYNC' " +
            "WHERE id = :rideId AND rideState = 'TOCADA'"
    )
    suspend fun updateDetectedOfferCoalesced(
        rideId: Long,
        grossAmount: Double,
        netPlatformAmount: Double,
        pickupDistanceKm: Double,
        tripDistanceKm: Double,
        durationMinutes: Int,
        originText: String,
        destinationText: String,
        originNeighborhood: String,
        destinationNeighborhood: String,
        estimatedCostBrl: Double,
        estimatedNetProfitBrl: Double,
        qualityRating: String,
        timestampMillis: Long,
        notes: String
    )

    @Query("DELETE FROM rides WHERE id = :rideId")
    suspend fun deleteRideById(rideId: Long)

    @Query("SELECT * FROM rides WHERE driverId = :driverId")
    suspend fun getAllRidesOnce(driverId: String): List<RideEntity>

    @Query("SELECT COUNT(*) FROM rides WHERE driverId = :driverId")
    suspend fun countRides(driverId: String): Int

    @Query("SELECT COUNT(*) FROM rides")
    suspend fun countAllRides(): Int

    @Query(
        "DELETE FROM rides WHERE driverId = :driverId " +
            "AND rideState = 'TOCADA' AND syncStatus = 'SYNCED'"
    )
    suspend fun deleteSyncedTouchedRides(driverId: String): Int

    /** Só as corridas mais recentes: evita carregar o histórico inteiro a cada oferta. */
    @Query("SELECT * FROM rides WHERE driverId = :driverId ORDER BY timestampMillis DESC LIMIT :limit")
    suspend fun getRecentRidesOnce(driverId: String, limit: Int): List<RideEntity>

    @Query(
        "UPDATE rides SET originNeighborhood = :origin, destinationNeighborhood = :destination, " +
            "syncStatus = 'PENDING_SYNC' WHERE id = :rideId"
    )
    suspend fun updateNeighborhoods(rideId: Long, origin: String, destination: String)
}

@Dao
interface NeighborhoodRuleDao {
    @Query("SELECT * FROM neighborhood_rules ORDER BY name ASC")
    fun observeRules(): Flow<List<NeighborhoodRuleEntity>>

    @Query("SELECT * FROM neighborhood_rules ORDER BY name ASC")
    suspend fun getRulesOnce(): List<NeighborhoodRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: NeighborhoodRuleEntity): Long

    @Query("DELETE FROM neighborhood_rules WHERE id = :ruleId")
    suspend fun deleteRuleById(ruleId: Long)
}

@Dao
interface MapZoneDao {
    @Query("SELECT * FROM map_zones ORDER BY updatedAtMillis DESC")
    fun observeZones(): Flow<List<MapZoneEntity>>

    @Query("SELECT * FROM map_zones ORDER BY updatedAtMillis DESC")
    suspend fun getZonesOnce(): List<MapZoneEntity>

    @Query("SELECT * FROM map_zones WHERE enabled = 1 ORDER BY updatedAtMillis DESC")
    suspend fun getEnabledZonesOnce(): List<MapZoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertZone(zone: MapZoneEntity): Long

    @Query("UPDATE map_zones SET enabled = :enabled, updatedAtMillis = :updatedAtMillis WHERE id = :zoneId")
    suspend fun setZoneEnabled(zoneId: Long, enabled: Boolean, updatedAtMillis: Long)

    @Query("DELETE FROM map_zones WHERE id = :zoneId")
    suspend fun deleteZoneById(zoneId: Long)
}

@Dao
interface VehicleProfileDao {
    @Query("SELECT * FROM vehicle_profiles WHERE driverId = :driverId LIMIT 1")
    fun observeVehicleProfile(driverId: String): Flow<VehicleProfileEntity?>

    @Query("SELECT * FROM vehicle_profiles WHERE driverId = :driverId LIMIT 1")
    suspend fun getVehicleProfileOnce(driverId: String): VehicleProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicleProfile(profile: VehicleProfileEntity)
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_items WHERE driverId = :driverId ORDER BY title ASC")
    fun observeItems(driverId: String): Flow<List<MaintenanceItemEntity>>

    @Query("SELECT * FROM maintenance_logs WHERE driverId = :driverId ORDER BY timestampMillis DESC")
    fun observeLogs(driverId: String): Flow<List<MaintenanceLogEntity>>

    @Query("SELECT * FROM maintenance_items WHERE driverId = :driverId")
    suspend fun getItemsOnce(driverId: String): List<MaintenanceItemEntity>

    @Query("SELECT * FROM maintenance_logs WHERE driverId = :driverId")
    suspend fun getLogsOnce(driverId: String): List<MaintenanceLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: MaintenanceItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<MaintenanceItemEntity>)

    @Update
    suspend fun updateItem(item: MaintenanceItemEntity)

    @Query("DELETE FROM maintenance_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: MaintenanceLogEntity): Long
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE driverId = :driverId ORDER BY createdAtMillis DESC")
    fun observeNotifications(driverId: String): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE driverId = :driverId AND isRead = 0")
    fun observeUnreadCount(driverId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notifications: List<NotificationEntity>)

    @Query("UPDATE notifications SET isRead = 1 WHERE driverId = :driverId")
    suspend fun markAllRead(driverId: String)
}

@Dao
interface MuralDao {
    @Query("SELECT * FROM mural_posts ORDER BY publishedAtMillis DESC")
    fun observePosts(): Flow<List<MuralPostEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(posts: List<MuralPostEntity>)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM driver_expenses WHERE driverId = :driverId ORDER BY timestampMillis DESC")
    fun observeExpenses(driverId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM driver_expenses WHERE driverId = :driverId AND timestampMillis >= :startOfDayMillis ORDER BY timestampMillis DESC")
    fun observeTodayExpenses(driverId: String, startOfDayMillis: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM driver_expenses WHERE driverId = :driverId ORDER BY timestampMillis ASC")
    suspend fun getExpensesOnce(driverId: String): List<ExpenseEntity>

    @Query("SELECT COUNT(*) FROM driver_expenses")
    suspend fun countAllExpenses(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Query("DELETE FROM driver_expenses WHERE id = :expenseId")
    suspend fun deleteExpenseById(expenseId: Long)
}
