package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class JourneyStatus {
    IDLE,
    ACTIVE,
    PAUSED,
    FINISHED
}

enum class JourneyDistanceSource(val displayName: String) {
    ODOMETRO("Odômetro manual"),
    GPS_AUTOMATICO("GPS automático")
}

enum class RidePlatform(val displayName: String) {
    UBER("Uber"),
    NINE_NINE("99"),
    INDRIVE("inDrive"),
    LAMOVE("La Move"),
    URBAN66("Urban66"),
    RAPIDOC("RápidoC"),
    URBANO("Urbano"),
    WAZE("Waze"),
    PARTICULAR("Particular"),
    OUTRA("Outra")
}

enum class CaptureSource(val displayName: String) {
    MANUAL("Cadastro manual"),
    AUTO_CAPTURE("Captura automática")
}

enum class SyncStatus {
    LOCAL_ONLY,
    PENDING_SYNC,
    SYNCED
}

enum class VehiclePropulsionType(
    val displayName: String,
    val energyUnit: String,
    val efficiencyUnit: String
) {
    COMBUSTION("Combustão", "L", "km/L"),
    HYBRID("Híbrido", "L / kWh", "km/L"),
    ELECTRIC("Elétrico (EV)", "kWh", "km/kWh")
}

enum class MaintenanceCategory(val displayName: String) {
    MOTOR("Motor / Óleo"),
    PNEUS("Pneus / Rodízio"),
    FREIOS("Freios"),
    BATERIA_EV("Sistema Elétrico / Bateria"),
    SUSPENSAO("Suspensão / Alinhamento"),
    GERAL("Revisão Geral")
}

@Entity(tableName = "journeys")
data class JourneyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: String,
    val status: String,
    val startOdometerKm: Double,
    val endOdometerKm: Double? = null,
    val startedAtMillis: Long,
    val pausedAtMillis: Long? = null,
    val totalPausedMillis: Long = 0L,
    val endedAtMillis: Long? = null,
    val distanceKm: Double = 0.0,
    val fixedDailyCostBrl: Double = 0.0,
    val syncStatus: String = SyncStatus.PENDING_SYNC.name,
    val gpsDistanceKm: Double = 0.0,
    val distanceSource: String = JourneyDistanceSource.ODOMETRO.name,
    val lastGpsLatitude: Double? = null,
    val lastGpsLongitude: Double? = null,
    val gpsPointsCount: Int = 0
)

@Entity(tableName = "gps_track_points")
data class GpsTrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val journeyId: Long,
    val latitude: Double,
    val longitude: Double,
    val speedMps: Float = 0f,
    val accuracyMeters: Float = 0f,
    val timestampMillis: Long
)

@Entity(tableName = "fuelings")
data class FuelingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: String,
    val journeyId: Long? = null,
    val liters: Double,
    val totalPaid: Double,
    val pricePerLiter: Double,
    val odometerKm: Double? = null,
    val fuelType: String = "Gasolina Comum",
    val stationName: String = "",
    val timestampMillis: Long,
    val syncStatus: String = SyncStatus.PENDING_SYNC.name,
    val isElectricCharge: Boolean = false
)

@Entity(tableName = "rides")
data class RideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: String,
    val journeyId: Long? = null,
    val platform: String,
    val grossAmount: Double,
    val platformFeeAmount: Double,
    val netPlatformAmount: Double,
    val distanceKm: Double,
    val durationMinutes: Int,
    val captureSource: String = CaptureSource.MANUAL.name,
    val estimatedCostBrl: Double = 0.0,
    val estimatedNetProfitBrl: Double = 0.0,
    val timestampMillis: Long,
    val notes: String = "",
    val syncStatus: String = SyncStatus.PENDING_SYNC.name,
    val rideState: String = "REGISTRADA",
    val pickupDistanceKm: Double = 0.0,
    val originText: String = "",
    val destinationText: String = "",
    val originNeighborhood: String = "",
    val destinationNeighborhood: String = "",
    val destinationRisk: String = "DESCONHECIDO",
    val qualityRating: String = "MEDIA",
    val autoAcceptedByRobot: Boolean = false
)

@Entity(tableName = "neighborhood_rules")
data class NeighborhoodRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val riskLevel: String,
    val notes: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "map_zones")
data class MapZoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shapeType: String,
    val blockMode: String,
    val pointsSerialized: String,
    val centerLat: Double,
    val centerLon: Double,
    val enabled: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "vehicle_profiles")
data class VehicleProfileEntity(
    @PrimaryKey val driverId: String,
    val vehicleModel: String = "",
    val plate: String = "",
    val tankCapacityLiters: Double = 50.0,
    val referenceConsumptionKmPerL: Double = 0.0,
    val dailyFixedCostBrl: Double = 0.0,
    val maintenanceCostPerKmBrl: Double = 0.0,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val propulsionType: String = VehiclePropulsionType.COMBUSTION.name,
    val currentOdometerKm: Double = 0.0,
    val batteryCapacityKwh: Double = 60.0,
    val referenceEfficiencyKmPerKwh: Double = 6.5,
    val tireCostPerKmBrl: Double = 0.0,
    val depreciationPerKmBrl: Double = 0.0,
    // Custo real do veículo (R$/km) montado a partir dos componentes abaixo.
    val fuelPricePerLiterBrl: Double = 0.0,
    val financingMonthlyBrl: Double = 0.0,
    val insuranceYearlyBrl: Double = 0.0,
    val ipvaYearlyBrl: Double = 0.0,
    val workDaysPerMonth: Int = 26,
    // Modelo simples do dia a dia: valores mensais/anuais rateados pelos km.
    val maintenanceMonthlyBrl: Double = 0.0,
    val tiresYearlyBrl: Double = 0.0,
    val monthlyKm: Double = 3000.0
)

@Entity(tableName = "maintenance_items")
data class MaintenanceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: String,
    val title: String,
    val category: String = MaintenanceCategory.GERAL.name,
    val intervalKm: Double,
    val lastServiceOdometerKm: Double,
    val lastServiceCostBrl: Double = 0.0,
    val lastServiceAtMillis: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(tableName = "maintenance_logs")
data class MaintenanceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: String,
    val maintenanceItemId: Long? = null,
    val title: String,
    val category: String,
    val odometerKm: Double,
    val costBrl: Double,
    val timestampMillis: Long,
    val notes: String = ""
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val driverId: String,
    val title: String,
    val body: String,
    val category: String,
    val isRead: Boolean = false,
    val createdAtMillis: Long
)

@Entity(tableName = "mural_posts")
data class MuralPostEntity(
    @PrimaryKey val id: String,
    val authorName: String,
    val authorRole: String,
    val title: String,
    val content: String,
    val priority: String,
    val publishedAtMillis: Long
)

enum class ExpenseCategory(val displayName: String) {
    CAFE_LANCHE("Café / Lanche"),
    AGUA_LAVAGEM("Água / Lavagem"),
    PNEUS("Pneus / Borracharia"),
    MANUTENCAO("Manutenção / Peças"),
    PEDAGIO_ESTAC("Pedágio / Estac."),
    OUTROS("Outros gastos")
}

@Entity(tableName = "driver_expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: String,
    val journeyId: Long? = null,
    val category: String = ExpenseCategory.CAFE_LANCHE.name,
    val description: String = "",
    val amountBrl: Double,
    val timestampMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_SYNC.name
)
