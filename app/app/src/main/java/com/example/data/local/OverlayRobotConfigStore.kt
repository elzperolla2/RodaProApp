package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.rides.EvaluationCriterion
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotPlatformFilter
import com.example.domain.rides.RobotProfiles
import com.example.domain.rides.SemaphoreOverlayStyle
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.overlayRobotConfigStore: DataStore<Preferences> by preferencesDataStore(
    name = "rodanorte_overlay_robot_config"
)

class OverlayRobotConfigStore(private val context: Context) {

    private object Keys {
        /** Versão do schema de avaliação; 2 = faixas 2,20 / 2,50 / 3,00. */
        val CONFIG_VERSION = intPreferencesKey("config_version")
        val OVERLAY_DURATION_SEC = intPreferencesKey("overlay_duration_sec")
        val OVERLAY_STYLE = stringPreferencesKey("overlay_style")
        val OVERLAY_OPACITY_PERCENT = intPreferencesKey("overlay_opacity_percent")
        val OVERLAY_POS_X = intPreferencesKey("overlay_pos_x_percent")
        val OVERLAY_POS_Y = intPreferencesKey("overlay_pos_y_percent")
        val OVERLAY_SCALE_PERCENT = intPreferencesKey("overlay_scale_percent")
        val OVERLAY_MULTI_ENABLED = booleanPreferencesKey("overlay_multi_enabled")
        val OVERLAY_MAX_VISIBLE = intPreferencesKey("overlay_max_visible")
        val OVERLAY_DRAG_ENABLED = booleanPreferencesKey("overlay_drag_enabled")
        val OVERLAY_SHOW_PER_KM = booleanPreferencesKey("overlay_show_per_km")
        val OVERLAY_SHOW_PER_HOUR = booleanPreferencesKey("overlay_show_per_hour")
        val OVERLAY_SHOW_PROFIT = booleanPreferencesKey("overlay_show_profit")
        val OVERLAY_SHOW_PER_MINUTE = booleanPreferencesKey("overlay_show_per_minute")
        val OVERLAY_VIBRATE = booleanPreferencesKey("overlay_vibrate")
        val SHORT_MAX_KM = doublePreferencesKey("short_max_km")
        val LONG_MIN_KM = doublePreferencesKey("long_min_km")
        val SHORT_REF_PER_KM = doublePreferencesKey("short_ref_per_km")
        val SHORT_REF_PER_HOUR = doublePreferencesKey("short_ref_per_hour")
        val LONG_REF_PER_KM = doublePreferencesKey("long_ref_per_km")
        val LONG_REF_PER_HOUR = doublePreferencesKey("long_ref_per_hour")
        val REGISTRATION_MODE = stringPreferencesKey("registration_mode")
        val PROFIT_DISPLAY_MODE = stringPreferencesKey("profit_display_mode")
        val EVALUATION_CRITERION = stringPreferencesKey("evaluation_criterion")
        val INCLUDE_FUEL = booleanPreferencesKey("include_fuel")
        val INCLUDE_MAINTENANCE = booleanPreferencesKey("include_maintenance")
        val INCLUDE_FIXED = booleanPreferencesKey("include_fixed")
        val TARGET_PER_KM = doublePreferencesKey("target_per_km")
        val GOOD_PER_KM = doublePreferencesKey("good_per_km")
        val GREAT_PER_KM = doublePreferencesKey("great_per_km")
        /** Faixa Extraordinária (Fases D+E, chave aditiva; ausente = 3,50). */
        val EXTRAORDINARY_PER_KM = doublePreferencesKey("extraordinary_per_km")
        val BAD_PER_KM = doublePreferencesKey("bad_per_km")
        val TARGET_PER_HOUR = doublePreferencesKey("target_per_hour")
        val DAILY_GOAL = doublePreferencesKey("daily_goal")
        val MONTHLY_GOAL = doublePreferencesKey("monthly_goal")
        val PLANNED_WORK_DAYS = intPreferencesKey("planned_work_days")
        val ENABLE_GOAL_CARRYOVER = booleanPreferencesKey("enable_goal_carryover")
        val USE_GPS_JOURNEY = booleanPreferencesKey("use_gps_journey")
        val AUTO_ACCEPT_ENABLED = booleanPreferencesKey("auto_accept_enabled")
        val ONLY_GOOD_OFFERS = booleanPreferencesKey("only_good_offers")
        val NOTIFICATION_QUIET_ENABLED = booleanPreferencesKey("notification_quiet_enabled")
        val NOTIFICATION_QUIET_START = intPreferencesKey("notification_quiet_start")
        val NOTIFICATION_QUIET_END = intPreferencesKey("notification_quiet_end")
        val TARGET_PROFIT_MARGIN_PCT = doublePreferencesKey("target_profit_margin_pct")
        val ROBOT_MIN_PER_KM = doublePreferencesKey("robot_min_per_km")
        val ROBOT_MIN_PER_HOUR = doublePreferencesKey("robot_min_per_hour")
        val ROBOT_MIN_FARE = doublePreferencesKey("robot_min_fare")
        val ROBOT_MAX_PICKUP_KM = doublePreferencesKey("robot_max_pickup_km")
        val ROBOT_USE_CUSTOM_FILTERS = booleanPreferencesKey("robot_use_custom_filters")
        val ROBOT_ACCEPT_MAX_PICKUP_KM = doublePreferencesKey("robot_accept_max_pickup_km")
        val ROBOT_ACCEPT_MAX_PICKUP_MINUTES = intPreferencesKey("robot_accept_max_pickup_minutes")
        val ROBOT_ACCEPT_MIN_PER_KM = doublePreferencesKey("robot_accept_min_per_km")
        val ROBOT_ACCEPT_MIN_PER_HOUR = doublePreferencesKey("robot_accept_min_per_hour")
        val ROBOT_ACCEPT_MIN_PROFIT = doublePreferencesKey("robot_accept_min_profit")
        val ROBOT_MIN_ACCEPT_GRADE = stringPreferencesKey("robot_min_accept_grade")
        val ROBOT_MIN_PASSENGER_RATING = doublePreferencesKey("robot_min_passenger_rating")
        val ROBOT_BLOCK_UNKNOWN_NEIGHBORHOOD = booleanPreferencesKey("robot_block_unknown_neighborhood")
        val ROBOT_REQUIRE_COMPLETE_DATA = booleanPreferencesKey("robot_require_complete_data")
        val MAX_PICKUP_MINUTES = intPreferencesKey("max_pickup_minutes")
        val ESTIMATED_TIME_SPEED_KMH = doublePreferencesKey("estimated_time_speed_kmh")
        val MIN_PROFIT_PER_RIDE = doublePreferencesKey("min_profit_per_ride")
        val HOURS_WORKED_PER_DAY = intPreferencesKey("hours_worked_per_day")
        val OTHER_VARIABLE_COST_PER_KM = doublePreferencesKey("other_variable_cost_per_km")
        val PLATFORM_FEE_PERCENT = doublePreferencesKey("platform_fee_percent")
        val REQUIRE_POSITIVE_PROFIT = booleanPreferencesKey("require_positive_profit")
        val ENFORCE_PICKUP_LIMITS = booleanPreferencesKey("enforce_pickup_limits")
        val ROBOT_BLOCK_BAD_NEIGHBORHOOD = booleanPreferencesKey("robot_block_bad_neighborhood")
        val FLOATING_BOT_BUBBLE_ENABLED = booleanPreferencesKey("floating_bot_bubble_enabled")
        val ADMIN_SCREEN_CAPTURE_AUTHORIZED = booleanPreferencesKey("admin_screen_capture_authorized")
        val PLATFORM_MODE_OVERRIDES = stringPreferencesKey("platform_mode_overrides")
        val PLATFORM_ROBOT_FILTERS = stringPreferencesKey("platform_robot_filters")
        val MONITORED_PLATFORMS = stringPreferencesKey("monitored_platforms")
        /** Plataformas desligadas explicitamente (Fase C, chave aditiva). */
        val DISABLED_PLATFORMS = stringPreferencesKey("disabled_platforms")
        /** Robôs configurados (JSON). Versão 3+. */
        val ROBOTS_JSON = stringPreferencesKey("robots_json")
        /** Log avançado do robô (JSON, últimos 200 eventos). */
        val ROBOT_LOG_JSON = stringPreferencesKey("robot_log_json")
    }

    private val backupMoshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val platformFilterType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        RobotPlatformFilter::class.java
    )
    private val platformFilterAdapter = backupMoshi.adapter<Map<String, RobotPlatformFilter>>(platformFilterType)
    private val robotConfigType = Types.newParameterizedType(
        List::class.java,
        RobotConfig::class.java
    )
    private val robotConfigAdapter = backupMoshi.adapter<List<RobotConfig>>(robotConfigType)
    private val robotLogType = Types.newParameterizedType(
        List::class.java,
        com.example.domain.rides.RobotCaptureEvent::class.java
    )
    private val robotLogAdapter = backupMoshi.adapter<List<com.example.domain.rides.RobotCaptureEvent>>(robotLogType)

    /**
     * Serializa todas as gravações da configuração. Sem isso, duas escritas
     * simultâneas liam o mesmo snapshot e a segunda apagava a primeira
     * (inclusive revertendo a liberação de captura vinda do painel).
     */
    private val writeMutex = Mutex()

    val configFlow: Flow<RideEvaluationConfig> =
        context.overlayRobotConfigStore.data.map { p -> parsePreferences(p) }

    // internal (não private) para o teste cobrir leitura de chave ausente
    // e coerções de leitura sem depender da ordem dos testes no DataStore.
    internal fun parsePreferences(p: Preferences): RideEvaluationConfig {
        val rawTargetKm = p[Keys.TARGET_PER_KM] ?: 2.20
        val rawGoodKm = p[Keys.GOOD_PER_KM] ?: 2.50
        val rawGreatKm = p[Keys.GREAT_PER_KM] ?: 3.00
        val configVersion = p[Keys.CONFIG_VERSION] ?: 1
        val legacyDefaultBands = kotlin.math.abs(rawTargetKm - 1.80) < 0.01 &&
            kotlin.math.abs(rawGoodKm - 2.20) < 0.01 &&
            kotlin.math.abs(rawGreatKm - 2.80) < 0.01
        // Instalações antigas ficavam presas em 1,80/2,20/2,80. Migra só
        // quando os três valores ainda são exatamente o padrão antigo;
        // faixas personalizadas pelo motorista são preservadas.
        val migrateBands = configVersion < 2 && legacyDefaultBands
        val targetKm = if (migrateBands) 2.20 else rawTargetKm
        val goodKm = if (migrateBands) 2.50 else rawGoodKm
        val greatKm = if (migrateBands) 3.00 else rawGreatKm

        // Migração para robôs (versão 3+): lê JSON ou cria a partir dos campos legados
        // Saneamento de leitura dos perfis (múltiplos perfis): preserva
        // todos os perfis atuais e a ordem, garantindo id único, nome não
        // vazio, vínculos canônicos e faixas válidas. JSON antigo sem
        // platformIds/maxTripKm lê genérico sem teto (migração idêntica).
        val robots = RobotProfiles.sanitize(
            p[Keys.ROBOTS_JSON]
                ?.let { text -> runCatching { robotConfigAdapter.fromJson(text) }.getOrNull() }
                ?: migrateFromLegacyRobots(p, targetKm, goodKm, greatKm)
        )

        return RideEvaluationConfig(
            overlayDurationSeconds = (p[Keys.OVERLAY_DURATION_SEC] ?: 25).coerceIn(5, 60),
            overlayStyle = p[Keys.OVERLAY_STYLE]
                ?.let { runCatching { SemaphoreOverlayStyle.valueOf(it) }.getOrNull() }
                ?: SemaphoreOverlayStyle.CLASSICO_VERTICAL,
            overlayOpacityPercent = (p[Keys.OVERLAY_OPACITY_PERCENT] ?: 94).coerceIn(65, 100),
            overlayPositionXPercent = (p[Keys.OVERLAY_POS_X] ?: 50).coerceIn(0, 100),
            overlayPositionYPercent = (p[Keys.OVERLAY_POS_Y] ?: 14).coerceIn(0, 100),
            overlayScalePercent = (p[Keys.OVERLAY_SCALE_PERCENT] ?: 100).coerceIn(55, 135),
            multiOverlayEnabled = p[Keys.OVERLAY_MULTI_ENABLED] ?: true,
            maxVisibleOverlays = (p[Keys.OVERLAY_MAX_VISIBLE] ?: 3).coerceIn(2, 3),
            dragToRepositionEnabled = p[Keys.OVERLAY_DRAG_ENABLED] ?: true,
            overlayShowPerKm = p[Keys.OVERLAY_SHOW_PER_KM] ?: true,
            overlayShowPerHour = p[Keys.OVERLAY_SHOW_PER_HOUR] ?: true,
            overlayShowProfit = p[Keys.OVERLAY_SHOW_PROFIT] ?: true,
            overlayShowPerMinute = p[Keys.OVERLAY_SHOW_PER_MINUTE] ?: false,
            overlayVibrate = p[Keys.OVERLAY_VIBRATE] ?: true,
            shortMaxKm = (p[Keys.SHORT_MAX_KM] ?: 5.0).coerceIn(1.0, 30.0),
            longMinKm = (p[Keys.LONG_MIN_KM] ?: 15.0).coerceIn(2.0, 80.0),
            shortReferencePerKm = (p[Keys.SHORT_REF_PER_KM] ?: 0.0).coerceIn(0.0, 50.0),
            shortReferencePerHour = (p[Keys.SHORT_REF_PER_HOUR] ?: 0.0).coerceIn(0.0, 500.0),
            longReferencePerKm = (p[Keys.LONG_REF_PER_KM] ?: 0.0).coerceIn(0.0, 50.0),
            longReferencePerHour = (p[Keys.LONG_REF_PER_HOUR] ?: 0.0).coerceIn(0.0, 500.0),
            registrationMode = p[Keys.REGISTRATION_MODE]
                ?.let { runCatching { OverlayRegistrationMode.valueOf(it) }.getOrNull() }
                ?: OverlayRegistrationMode.AUTO_REGISTER,
            profitDisplayMode = p[Keys.PROFIT_DISPLAY_MODE]
                ?.let { runCatching { ProfitDisplayMode.valueOf(it) }.getOrNull() }
                ?: ProfitDisplayMode.NET_VALUE,
            evaluationCriterion = p[Keys.EVALUATION_CRITERION]
                ?.let { runCatching { EvaluationCriterion.valueOf(it) }.getOrNull() }
                ?: EvaluationCriterion.AUTOMATIC,
            includeFuelCost = p[Keys.INCLUDE_FUEL] ?: true,
            includeMaintenanceCost = p[Keys.INCLUDE_MAINTENANCE] ?: true,
            includeFixedCost = if (configVersion < 2) true else p[Keys.INCLUDE_FIXED] ?: true,
            targetPerKmBrl = targetKm,
            goodPerKmBrl = goodKm,
            greatPerKmBrl = greatKm,
            extraordinaryPerKmBrl = (p[Keys.EXTRAORDINARY_PER_KM] ?: 3.50)
                .coerceIn(greatKm.coerceAtMost(50.0), 50.0),
            badPerKmBrl = p[Keys.BAD_PER_KM] ?: 1.30,
            targetPerHourBrl = p[Keys.TARGET_PER_HOUR] ?: 40.0,
            dailyGoalBrl = p[Keys.DAILY_GOAL] ?: 200.0,
            monthlyGoalBrl = p[Keys.MONTHLY_GOAL] ?: 5200.0,
            plannedWorkDaysPerMonth = (p[Keys.PLANNED_WORK_DAYS] ?: 26).coerceIn(1, 31),
            enableGoalCarryover = p[Keys.ENABLE_GOAL_CARRYOVER] ?: true,
            useGpsJourneyTracking = p[Keys.USE_GPS_JOURNEY] ?: true,
            autoAcceptEnabled = p[Keys.AUTO_ACCEPT_ENABLED] ?: false,
            onlyGoodOffers = p[Keys.ONLY_GOOD_OFFERS] ?: false,
            notificationQuietEnabled = p[Keys.NOTIFICATION_QUIET_ENABLED] ?: true,
            notificationQuietStartHour = (p[Keys.NOTIFICATION_QUIET_START] ?: 22).coerceIn(0, 23),
            notificationQuietEndHour = (p[Keys.NOTIFICATION_QUIET_END] ?: 7).coerceIn(0, 23),
            targetProfitMarginPercent = (p[Keys.TARGET_PROFIT_MARGIN_PCT] ?: 30.0).coerceIn(1.0, 90.0),
            // Fase C: estes 8 campos eram gravados mas nunca relidos; o valor
            // salvo voltava ao padrão a cada abertura do app.
            maxPickupMinutes = (p[Keys.MAX_PICKUP_MINUTES] ?: 10).coerceIn(1, 60),
            estimatedTimeSpeedKmh = (p[Keys.ESTIMATED_TIME_SPEED_KMH] ?: 30.0).coerceIn(0.0, 80.0),
            minProfitPerRideBrl = (p[Keys.MIN_PROFIT_PER_RIDE] ?: 5.0).coerceIn(0.0, 200.0),
            hoursWorkedPerDay = (p[Keys.HOURS_WORKED_PER_DAY] ?: 8).coerceIn(1, 24),
            otherVariableCostPerKmBrl = (p[Keys.OTHER_VARIABLE_COST_PER_KM] ?: 0.0).coerceIn(0.0, 10.0),
            platformFeePercent = (p[Keys.PLATFORM_FEE_PERCENT] ?: 0.0).coerceIn(0.0, 30.0),
            requirePositiveProfit = p[Keys.REQUIRE_POSITIVE_PROFIT] ?: true,
            enforcePickupLimits = p[Keys.ENFORCE_PICKUP_LIMITS] ?: true,
            robots = robots,
            floatingBotBubbleEnabled = p[Keys.FLOATING_BOT_BUBBLE_ENABLED] ?: false,
            // Prod: so o painel autoriza (login/heartbeat). Dev: sempre liberado local
            // (ferramenta offline do desenvolvedor; o gate BLOQ.ADM travava o robo sempre,
            // e builds antigas ja gravaram false — por isso forca na leitura, nao so default).
            adminScreenCaptureAuthorized = if (com.example.BuildConfig.DEV_BUILD) true else (p[Keys.ADMIN_SCREEN_CAPTURE_AUTHORIZED] ?: false),
            platformModeOverrides = PlatformCatalog.parseOverrides(p[Keys.PLATFORM_MODE_OVERRIDES]),
            platformRobotFilters = p[Keys.PLATFORM_ROBOT_FILTERS]
                ?.let { text -> runCatching { platformFilterAdapter.fromJson(text) }.getOrNull() }
                ?: emptyMap(),
            monitoredPlatforms = parsePlatformIdSet(p[Keys.MONITORED_PLATFORMS]),
            disabledPlatforms = parsePlatformIdSet(p[Keys.DISABLED_PLATFORMS])
        )
    }

    private fun parsePlatformIdSet(raw: String?): Set<String> = raw
        ?.split(',')
        ?.map { it.trim().lowercase() }
        ?.filter { it.isNotEmpty() }
        ?.toSet()
        ?: emptySet()

    private fun serializePlatformIdSet(ids: Set<String>): String = ids
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSortedSet()
        .joinToString(",")

    suspend fun loadRobotLog(): List<com.example.domain.rides.RobotCaptureEvent> =
        context.overlayRobotConfigStore.data.first()[Keys.ROBOT_LOG_JSON]
            ?.let { runCatching { robotLogAdapter.fromJson(it) }.getOrNull() }
            ?: emptyList()

    suspend fun saveRobotLog(events: List<com.example.domain.rides.RobotCaptureEvent>) {
        writeMutex.withLock {
        context.overlayRobotConfigStore.edit { prefs ->
            prefs[Keys.ROBOT_LOG_JSON] = robotLogAdapter.toJson(
                events.take(com.example.domain.rides.RobotRuntimeController.MAX_RING_EVENTS)
            )
        }
        }
    }

    /** Politica de captura vinda do painel (login/heartbeat): grava o gate local do robo. */
    suspend fun setAdminScreenCaptureAuthorized(authorized: Boolean) {
        writeMutex.withLock {
            context.overlayRobotConfigStore.edit { prefs ->
                prefs[Keys.ADMIN_SCREEN_CAPTURE_AUTHORIZED] = authorized
            }
        }
    }

    /** Migra configuração legada (campos individuais do robô) para lista de robôs. */
    private fun migrateFromLegacyRobots(
        p: Preferences,
        targetKm: Double,
        goodKm: Double,
        greatKm: Double
    ): List<RobotConfig> {
        val robot1 = RobotConfig(
            id = "robot_short",
            name = "Robô 1 - Corridas Curtas",
            enabled = p[Keys.AUTO_ACCEPT_ENABLED] ?: false,
            minPerKmBrl = targetKm,
            minPerHourBrl = p[Keys.TARGET_PER_HOUR] ?: 40.0,
            minProfitBrl = p[Keys.MIN_PROFIT_PER_RIDE] ?: 5.0,
            minFareBrl = p[Keys.ROBOT_MIN_FARE] ?: 10.0,
            maxPickupKm = p[Keys.ROBOT_MAX_PICKUP_KM] ?: 3.0,
            maxPickupMinutes = p[Keys.MAX_PICKUP_MINUTES] ?: 10,
            minPassengerRating = (p[Keys.ROBOT_MIN_PASSENGER_RATING] ?: 4.50).coerceIn(0.0, 5.0),
            blockBadNeighborhood = p[Keys.ROBOT_BLOCK_BAD_NEIGHBORHOOD] ?: true,
            blockUnknownNeighborhood = p[Keys.ROBOT_BLOCK_UNKNOWN_NEIGHBORHOOD] ?: false,
            requireCompleteOfferData = p[Keys.ROBOT_REQUIRE_COMPLETE_DATA] ?: true,
            requireExactCardRead = true,
            useCustomFilters = p[Keys.ROBOT_USE_CUSTOM_FILTERS] ?: false,
            customMinPerKmBrl = (p[Keys.ROBOT_ACCEPT_MIN_PER_KM] ?: 2.50).coerceIn(0.0, 20.0),
            customMinPerHourBrl = (p[Keys.ROBOT_ACCEPT_MIN_PER_HOUR] ?: 45.0).coerceIn(0.0, 500.0),
            customMinProfitBrl = (p[Keys.ROBOT_ACCEPT_MIN_PROFIT] ?: 8.0).coerceIn(0.0, 500.0),
            customMaxPickupKm = (p[Keys.ROBOT_ACCEPT_MAX_PICKUP_KM] ?: 2.0).coerceIn(0.1, 30.0),
            customMaxPickupMinutes = (p[Keys.ROBOT_ACCEPT_MAX_PICKUP_MINUTES] ?: 8).coerceIn(1, 60)
        )

        val robot2 = RobotConfig(
            id = "robot_long",
            name = "Robô 2 - Corridas Longas",
            enabled = false, // Robô 2 desativado por padrão na migração
            minPerKmBrl = 1.80,
            minPerHourBrl = 35.0,
            minProfitBrl = 15.0,
            minFareBrl = 25.0,
            maxPickupKm = 4.0,
            maxPickupMinutes = 12,
            minPassengerRating = 4.50,
            blockBadNeighborhood = true,
            blockUnknownNeighborhood = false,
            requireCompleteOfferData = true,
            requireExactCardRead = true,
            useCustomFilters = false,
            customMinPerKmBrl = 2.00,
            customMinPerHourBrl = 40.0,
            customMinProfitBrl = 12.0,
            customMaxPickupKm = 3.0,
            customMaxPickupMinutes = 10
        )

        return listOf(robot1, robot2)
    }

    suspend fun getCurrent(): RideEvaluationConfig = configFlow.first()

    /**
     * Gravação atômica, parcial e serializada (Fase C):
     * - o Mutex impede duas escritas simultâneas de se sobrescreverem;
     * - a transformação parte das Preferences atuais, lidas dentro do edit,
     *   nunca de um snapshot velho (a liberação de captura do painel, por
     *   exemplo, não é revertida por um ajuste concorrente do motorista);
     * - só as chaves cujo valor mudou são escritas.
     * Erros de escrita propagam para o chamador em vez de sumir.
     */
    suspend fun update(transform: (RideEvaluationConfig) -> RideEvaluationConfig) {
        writeMutex.withLock {
            context.overlayRobotConfigStore.edit { p ->
                val current = parsePreferences(p)
                val next = transform(current)
            putChanged(p, Keys.OVERLAY_DURATION_SEC, next.overlayDurationSeconds.coerceIn(5, 60))
            putChanged(p, Keys.OVERLAY_STYLE, next.overlayStyle.name)
            putChanged(p, Keys.OVERLAY_OPACITY_PERCENT, next.overlayOpacityPercent.coerceIn(65, 100))
            putChanged(p, Keys.OVERLAY_POS_X, next.overlayPositionXPercent.coerceIn(0, 100))
            putChanged(p, Keys.OVERLAY_POS_Y, next.overlayPositionYPercent.coerceIn(0, 100))
            putChanged(p, Keys.OVERLAY_SCALE_PERCENT, next.overlayScalePercent.coerceIn(55, 135))
            putChanged(p, Keys.OVERLAY_MULTI_ENABLED, next.multiOverlayEnabled)
            putChanged(p, Keys.OVERLAY_MAX_VISIBLE, next.maxVisibleOverlays.coerceIn(2, 3))
            putChanged(p, Keys.OVERLAY_DRAG_ENABLED, next.dragToRepositionEnabled)
            putChanged(p, Keys.OVERLAY_SHOW_PER_KM, next.overlayShowPerKm)
            putChanged(p, Keys.OVERLAY_SHOW_PER_HOUR, next.overlayShowPerHour)
            putChanged(p, Keys.OVERLAY_SHOW_PROFIT, next.overlayShowProfit)
            putChanged(p, Keys.OVERLAY_SHOW_PER_MINUTE, next.overlayShowPerMinute)
            putChanged(p, Keys.OVERLAY_VIBRATE, next.overlayVibrate)
            putChanged(p, Keys.SHORT_MAX_KM, next.shortMaxKm.coerceIn(1.0, 30.0))
            putChanged(p, Keys.LONG_MIN_KM, next.longMinKm.coerceIn(2.0, 80.0))
            putChanged(p, Keys.SHORT_REF_PER_KM, next.shortReferencePerKm.coerceIn(0.0, 50.0))
            putChanged(p, Keys.SHORT_REF_PER_HOUR, next.shortReferencePerHour.coerceIn(0.0, 500.0))
            putChanged(p, Keys.LONG_REF_PER_KM, next.longReferencePerKm.coerceIn(0.0, 50.0))
            putChanged(p, Keys.LONG_REF_PER_HOUR, next.longReferencePerHour.coerceIn(0.0, 500.0))
            putChanged(p, Keys.REGISTRATION_MODE, next.registrationMode.name)
            putChanged(p, Keys.PROFIT_DISPLAY_MODE, next.profitDisplayMode.name)
            putChanged(p, Keys.EVALUATION_CRITERION, next.evaluationCriterion.name)
            putChanged(p, Keys.INCLUDE_FUEL, next.includeFuelCost)
            putChanged(p, Keys.INCLUDE_MAINTENANCE, next.includeMaintenanceCost)
            putChanged(p, Keys.INCLUDE_FIXED, next.includeFixedCost)
            val safeTargetKm = next.targetPerKmBrl.coerceIn(0.50, 20.0)
            val safeGoodKm = maxOf(next.goodPerKmBrl, safeTargetKm).coerceIn(0.50, 30.0)
            val safeGreatKm = maxOf(next.greatPerKmBrl, safeGoodKm).coerceIn(0.50, 50.0)
            putChanged(p, Keys.TARGET_PER_KM, safeTargetKm)
            putChanged(p, Keys.GOOD_PER_KM, safeGoodKm)
            putChanged(p, Keys.GREAT_PER_KM, safeGreatKm)
            putChanged(
                p,
                Keys.EXTRAORDINARY_PER_KM,
                maxOf(next.extraordinaryPerKmBrl, safeGreatKm).coerceIn(safeGreatKm, 50.0)
            )
            putChanged(p, Keys.BAD_PER_KM, next.badPerKmBrl.coerceIn(0.0, safeTargetKm))
            putChanged(p, Keys.TARGET_PER_HOUR, next.targetPerHourBrl.coerceIn(1.0, 500.0))
            putChanged(p, Keys.DAILY_GOAL, next.dailyGoalBrl)
            putChanged(p, Keys.MONTHLY_GOAL, next.monthlyGoalBrl)
            putChanged(p, Keys.PLANNED_WORK_DAYS, next.plannedWorkDaysPerMonth.coerceIn(1, 31))
            putChanged(p, Keys.ENABLE_GOAL_CARRYOVER, next.enableGoalCarryover)
            putChanged(p, Keys.USE_GPS_JOURNEY, next.useGpsJourneyTracking)
            putChanged(p, Keys.AUTO_ACCEPT_ENABLED, next.autoAcceptEnabled)
            putChanged(p, Keys.ONLY_GOOD_OFFERS, next.onlyGoodOffers)
            putChanged(p, Keys.NOTIFICATION_QUIET_ENABLED, next.notificationQuietEnabled)
            putChanged(p, Keys.NOTIFICATION_QUIET_START, next.notificationQuietStartHour.coerceIn(0, 23))
            putChanged(p, Keys.NOTIFICATION_QUIET_END, next.notificationQuietEndHour.coerceIn(0, 23))
            putChanged(p, Keys.TARGET_PROFIT_MARGIN_PCT, next.targetProfitMarginPercent.coerceIn(1.0, 90.0))
            // Robôs (versão 3+): salva como JSON, saneado (id único, nome,
            // vínculos canônicos, faixas). Campos novos são aditivos no
            // JSON, então backup antigo e novo continuam compatíveis.
            val safeRobots = RobotProfiles.sanitize(next.robots)
            putChanged(p, Keys.ROBOTS_JSON, robotConfigAdapter.toJson(safeRobots))
            // Mantém campos legados para compatibilidade (usa primeiro robô habilitado)
            val firstRobot = safeRobots.firstOrNull { it.enabled } ?: safeRobots.firstOrNull()
            // Espelhos legados: uma escrita por chave, cada uma com um único
            // dono. Antes robot_min_per_hour e min_profit_per_ride eram
            // escritos duas vezes e a segunda escrita vencia em silêncio
            // (min_profit_per_ride é do grupo 2; o lucro mínimo do robô mora
            // em robots_json). Os valores finais gravados não mudam.
            putChanged(p, Keys.ROBOT_MIN_PER_KM, safeTargetKm)
            putChanged(p, Keys.ROBOT_MIN_PER_HOUR, firstRobot?.minPerHourBrl ?: 40.0)
            putChanged(p, Keys.ROBOT_MIN_FARE, firstRobot?.minFareBrl ?: 10.0)
            putChanged(p, Keys.ROBOT_MAX_PICKUP_KM, firstRobot?.maxPickupKm ?: 3.0)
            putChanged(p, Keys.ROBOT_USE_CUSTOM_FILTERS, firstRobot?.useCustomFilters ?: false)
            putChanged(p, Keys.ROBOT_ACCEPT_MAX_PICKUP_KM, firstRobot?.customMaxPickupKm ?: 2.0)
            putChanged(p, Keys.ROBOT_ACCEPT_MAX_PICKUP_MINUTES, firstRobot?.customMaxPickupMinutes ?: 8)
            putChanged(p, Keys.ROBOT_ACCEPT_MIN_PER_KM, firstRobot?.customMinPerKmBrl ?: 2.50)
            putChanged(p, Keys.ROBOT_ACCEPT_MIN_PER_HOUR, firstRobot?.customMinPerHourBrl ?: 45.0)
            putChanged(p, Keys.ROBOT_ACCEPT_MIN_PROFIT, firstRobot?.customMinProfitBrl ?: 8.0)
            // Espelho legado da nota mínima: grava a do primeiro robô quando
            // há trava; sem trava (null) não apaga nem força BOA — o valor
            // antigo fica como está. A leitura atual não usa esta chave nem
            // a migra para o robô (o BOA gravado à força em toda gravação
            // antiga não pode virar trava nova sem o motorista pedir).
            firstRobot?.minAcceptGrade?.let { grade ->
                putChanged(p, Keys.ROBOT_MIN_ACCEPT_GRADE, grade.name)
            }
            putChanged(p, Keys.ROBOT_MIN_PASSENGER_RATING, firstRobot?.minPassengerRating ?: 4.50)
            putChanged(p, Keys.ROBOT_BLOCK_UNKNOWN_NEIGHBORHOOD, firstRobot?.blockUnknownNeighborhood ?: false)
            putChanged(p, Keys.ROBOT_REQUIRE_COMPLETE_DATA, firstRobot?.requireCompleteOfferData ?: true)
            putChanged(p, Keys.MAX_PICKUP_MINUTES, next.maxPickupMinutes.coerceIn(1, 60))
            putChanged(p, Keys.ESTIMATED_TIME_SPEED_KMH, next.estimatedTimeSpeedKmh.coerceIn(0.0, 80.0))
            putChanged(p, Keys.MIN_PROFIT_PER_RIDE, next.minProfitPerRideBrl.coerceIn(0.0, 200.0))
            putChanged(p, Keys.HOURS_WORKED_PER_DAY, next.hoursWorkedPerDay.coerceIn(1, 24))
            putChanged(p, Keys.OTHER_VARIABLE_COST_PER_KM, next.otherVariableCostPerKmBrl.coerceIn(0.0, 10.0))
            putChanged(p, Keys.PLATFORM_FEE_PERCENT, next.platformFeePercent.coerceIn(0.0, 30.0))
            putChanged(p, Keys.REQUIRE_POSITIVE_PROFIT, next.requirePositiveProfit)
            putChanged(p, Keys.ENFORCE_PICKUP_LIMITS, next.enforcePickupLimits)
            putChanged(p, Keys.ROBOT_BLOCK_BAD_NEIGHBORHOOD, firstRobot?.blockBadNeighborhood ?: true)
            putChanged(p, Keys.FLOATING_BOT_BUBBLE_ENABLED, next.floatingBotBubbleEnabled)
            putChanged(p, Keys.ADMIN_SCREEN_CAPTURE_AUTHORIZED, next.adminScreenCaptureAuthorized)
            putChanged(p, Keys.PLATFORM_MODE_OVERRIDES, PlatformCatalog.serializeOverrides(next.platformModeOverrides))
            putChanged(p, Keys.PLATFORM_ROBOT_FILTERS, platformFilterAdapter.toJson(next.platformRobotFilters))
            putChanged(p, Keys.MONITORED_PLATFORMS, serializePlatformIdSet(next.monitoredPlatforms))
            putChanged(p, Keys.DISABLED_PLATFORMS, serializePlatformIdSet(next.disabledPlatforms))
            // Versão 3 = suporte a múltiplos robôs
            putChanged(p, Keys.CONFIG_VERSION, 3)
            }
        }
    }

    /** Escreve a chave só quando o valor realmente mudou. */
    private fun <T> putChanged(prefs: MutablePreferences, key: Preferences.Key<T>, value: T) {
        if (prefs[key] != value) {
            prefs[key] = value
        }
    }
}
