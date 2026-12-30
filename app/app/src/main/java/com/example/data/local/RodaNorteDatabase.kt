package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        JourneyEntity::class,
        GpsTrackPointEntity::class,
        FuelingEntity::class,
        RideEntity::class,
        NeighborhoodRuleEntity::class,
        VehicleProfileEntity::class,
        MaintenanceItemEntity::class,
        MaintenanceLogEntity::class,
        NotificationEntity::class,
        MuralPostEntity::class,
        ExpenseEntity::class,
        MapZoneEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class RodaNorteDatabase : RoomDatabase() {
    abstract fun journeyDao(): JourneyDao
    abstract fun gpsTrackDao(): GpsTrackDao
    abstract fun fuelingDao(): FuelingDao
    abstract fun rideDao(): RideDao
    abstract fun neighborhoodRuleDao(): NeighborhoodRuleDao
    abstract fun mapZoneDao(): MapZoneDao
    abstract fun vehicleProfileDao(): VehicleProfileDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun notificationDao(): NotificationDao
    abstract fun muralDao(): MuralDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rides ADD COLUMN rideState TEXT NOT NULL DEFAULT 'REGISTRADA'")
                db.execSQL("ALTER TABLE rides ADD COLUMN pickupDistanceKm REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE rides ADD COLUMN originText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rides ADD COLUMN destinationText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rides ADD COLUMN originNeighborhood TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rides ADD COLUMN destinationNeighborhood TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rides ADD COLUMN destinationRisk TEXT NOT NULL DEFAULT 'DESCONHECIDO'")
                db.execSQL("ALTER TABLE rides ADD COLUMN qualityRating TEXT NOT NULL DEFAULT 'MEDIA'")
                db.execSQL("ALTER TABLE rides ADD COLUMN autoAcceptedByRobot INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS neighborhood_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        normalizedName TEXT NOT NULL,
                        riskLevel TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE journeys ADD COLUMN gpsDistanceKm REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE journeys ADD COLUMN distanceSource TEXT NOT NULL DEFAULT 'ODOMETRO'")
                db.execSQL("ALTER TABLE journeys ADD COLUMN lastGpsLatitude REAL")
                db.execSQL("ALTER TABLE journeys ADD COLUMN lastGpsLongitude REAL")
                db.execSQL("ALTER TABLE journeys ADD COLUMN gpsPointsCount INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE fuelings ADD COLUMN isElectricCharge INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN propulsionType TEXT NOT NULL DEFAULT 'COMBUSTION'")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN currentOdometerKm REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN batteryCapacityKwh REAL NOT NULL DEFAULT 60.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN referenceEfficiencyKmPerKwh REAL NOT NULL DEFAULT 6.5")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN tireCostPerKmBrl REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN depreciationPerKmBrl REAL NOT NULL DEFAULT 0.0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS gps_track_points (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        journeyId INTEGER NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        speedMps REAL NOT NULL,
                        accuracyMeters REAL NOT NULL,
                        timestampMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS maintenance_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        driverId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        intervalKm REAL NOT NULL,
                        lastServiceOdometerKm REAL NOT NULL,
                        lastServiceCostBrl REAL NOT NULL,
                        lastServiceAtMillis INTEGER NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS maintenance_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        driverId TEXT NOT NULL,
                        maintenanceItemId INTEGER,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        odometerKm REAL NOT NULL,
                        costBrl REAL NOT NULL,
                        timestampMillis INTEGER NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS driver_expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        driverId TEXT NOT NULL,
                        journeyId INTEGER,
                        category TEXT NOT NULL,
                        description TEXT NOT NULL,
                        amountBrl REAL NOT NULL,
                        timestampMillis INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN fuelPricePerLiterBrl REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN financingMonthlyBrl REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN insuranceYearlyBrl REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN ipvaYearlyBrl REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN workDaysPerMonth INTEGER NOT NULL DEFAULT 26")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN maintenanceMonthlyBrl REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN tiresYearlyBrl REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vehicle_profiles ADD COLUMN monthlyKm REAL NOT NULL DEFAULT 3000.0")
                // Preserva quem já tinha custo por km: converte para mensal/anual.
                db.execSQL("UPDATE vehicle_profiles SET maintenanceMonthlyBrl = maintenanceCostPerKmBrl * 3000.0")
                db.execSQL("UPDATE vehicle_profiles SET tiresYearlyBrl = tireCostPerKmBrl * 3000.0 * 12.0")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Plataformas antigas que não existem mais viram "Outra".
                db.execSQL(
                    "UPDATE rides SET platform = 'OUTRA' WHERE UPPER(platform) NOT IN " +
                        "('UBER','NINE_NINE','INDRIVE','LAMOVE','URBAN66','RAPIDOC','PARTICULAR','OUTRA')"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS map_zones (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        shapeType TEXT NOT NULL,
                        blockMode TEXT NOT NULL,
                        pointsSerialized TEXT NOT NULL,
                        centerLat REAL NOT NULL,
                        centerLon REAL NOT NULL,
                        enabled INTEGER NOT NULL DEFAULT 1,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): RodaNorteDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                RodaNorteDatabase::class.java,
                "rodanorte_local.db"
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8
                )
                .build()
        }
    }
}
