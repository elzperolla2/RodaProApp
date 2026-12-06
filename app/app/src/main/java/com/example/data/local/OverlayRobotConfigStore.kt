package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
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
import com.example.domain.rides.SemaphoreOverlayStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.overlayRobotConfigStore: DataStore<Preferences> by preferencesDataStore(
    name = "rodanorte_overlay_robot_config"
)

class OverlayRobotConfigStore(private val context: Context) {

    private object Keys {
        val OVERLAY_DURATION_SEC = intPreferencesKey("overlay_duration_sec")
        val OVERLAY_STYLE = stringPreferencesKey("overlay_style")
        val OVERLAY_OPACITY_PERCENT = intPreferencesKey("overlay_opacity_percent")
        val OVERLAY_POS_X = intPreferencesKey("overlay_pos_x_percent")
        val OVERLAY_POS_Y = intPreferencesKey("overlay_pos_y_percent")
        val OVERLAY_SCALE_PERCENT = intPreferencesKey("overlay_scale_percent")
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
        val ROBOT_BLOCK_BAD_NEIGHBORHOOD = booleanPreferencesKey("robot_block_bad_neighborhood")
        val FLOATING_BOT_BUBBLE_ENABLED = booleanPreferencesKey("floating_bot_bubble_enabled")
        val ADMIN_SCREEN_CAPTURE_AUTHORIZED = booleanPreferencesKey("admin_screen_capture_authorized")
        val PLATFORM_MODE_OVERRIDES = stringPreferencesKey("platform_mode_overrides")
    }

    val configFlow: Flow<RideEvaluationConfig> = context.overlayRobotConfigStore.data.map { p ->
        RideEvaluationConfig(
            overlayDurationSeconds = (p[Keys.OVERLAY_DURATION_SEC] ?: 25).coerceIn(5, 60),
            overlayStyle = p[Keys.OVERLAY_STYLE]
                ?.let { runCatching { SemaphoreOverlayStyle.valueOf(it) }.getOrNull() }
                ?: SemaphoreOverlayStyle.CLASSICO_VERTICAL,
            overlayOpacityPercent = (p[Keys.OVERLAY_OPACITY_PERCENT] ?: 94).coerceIn(65, 100),
            overlayPositionXPercent = (p[Keys.OVERLAY_POS_X] ?: 50).coerceIn(0, 100),
            overlayPositionYPercent = (p[Keys.OVERLAY_POS_Y] ?: 14).coerceIn(0, 100),
            overlayScalePercent = (p[Keys.OVERLAY_SCALE_PERCENT] ?: 100).coerceIn(75, 110),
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
            includeFixedCost = p[Keys.INCLUDE_FIXED] ?: false,
            targetPerKmBrl = p[Keys.TARGET_PER_KM] ?: 1.80,
            goodPerKmBrl = p[Keys.GOOD_PER_KM] ?: 2.20,
            greatPerKmBrl = p[Keys.GREAT_PER_KM] ?: 2.80,
            badPerKmBrl = p[Keys.BAD_PER_KM] ?: 1.30,
            targetPerHourBrl = p[Keys.TARGET_PER_HOUR] ?: 45.0,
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
            targetProfitMarginPercent = p[Keys.TARGET_PROFIT_MARGIN_PCT] ?: 30.0,
            robotMinPerKmBrl = p[Keys.ROBOT_MIN_PER_KM] ?: 2.00,
            robotMinPerHourBrl = p[Keys.ROBOT_MIN_PER_HOUR] ?: 50.0,
            robotMinFareBrl = p[Keys.ROBOT_MIN_FARE] ?: 10.0,
            robotMaxPickupKm = p[Keys.ROBOT_MAX_PICKUP_KM] ?: 3.0,
            robotBlockBadNeighborhood = p[Keys.ROBOT_BLOCK_BAD_NEIGHBORHOOD] ?: true,
            floatingBotBubbleEnabled = p[Keys.FLOATING_BOT_BUBBLE_ENABLED] ?: false,
            adminScreenCaptureAuthorized = p[Keys.ADMIN_SCREEN_CAPTURE_AUTHORIZED] ?: true,
            platformModeOverrides = PlatformCatalog.parseOverrides(p[Keys.PLATFORM_MODE_OVERRIDES])
        )
    }

    suspend fun getCurrent(): RideEvaluationConfig = configFlow.first()

    suspend fun update(transform: (RideEvaluationConfig) -> RideEvaluationConfig) {
        val current = getCurrent()
        val next = transform(current)
        context.overlayRobotConfigStore.edit { p ->
            p[Keys.OVERLAY_DURATION_SEC] = next.overlayDurationSeconds.coerceIn(5, 60)
            p[Keys.OVERLAY_STYLE] = next.overlayStyle.name
            p[Keys.OVERLAY_OPACITY_PERCENT] = next.overlayOpacityPercent.coerceIn(65, 100)
            p[Keys.OVERLAY_POS_X] = next.overlayPositionXPercent.coerceIn(0, 100)
            p[Keys.OVERLAY_POS_Y] = next.overlayPositionYPercent.coerceIn(0, 100)
            p[Keys.OVERLAY_SCALE_PERCENT] = next.overlayScalePercent.coerceIn(75, 110)
            p[Keys.OVERLAY_SHOW_PER_KM] = next.overlayShowPerKm
            p[Keys.OVERLAY_SHOW_PER_HOUR] = next.overlayShowPerHour
            p[Keys.OVERLAY_SHOW_PROFIT] = next.overlayShowProfit
            p[Keys.OVERLAY_SHOW_PER_MINUTE] = next.overlayShowPerMinute
            p[Keys.OVERLAY_VIBRATE] = next.overlayVibrate
            p[Keys.SHORT_MAX_KM] = next.shortMaxKm.coerceIn(1.0, 30.0)
            p[Keys.LONG_MIN_KM] = next.longMinKm.coerceIn(2.0, 80.0)
            p[Keys.SHORT_REF_PER_KM] = next.shortReferencePerKm.coerceIn(0.0, 50.0)
            p[Keys.SHORT_REF_PER_HOUR] = next.shortReferencePerHour.coerceIn(0.0, 500.0)
            p[Keys.LONG_REF_PER_KM] = next.longReferencePerKm.coerceIn(0.0, 50.0)
            p[Keys.LONG_REF_PER_HOUR] = next.longReferencePerHour.coerceIn(0.0, 500.0)
            p[Keys.REGISTRATION_MODE] = next.registrationMode.name
            p[Keys.PROFIT_DISPLAY_MODE] = next.profitDisplayMode.name
            p[Keys.EVALUATION_CRITERION] = next.evaluationCriterion.name
            p[Keys.INCLUDE_FUEL] = next.includeFuelCost
            p[Keys.INCLUDE_MAINTENANCE] = next.includeMaintenanceCost
            p[Keys.INCLUDE_FIXED] = next.includeFixedCost
            p[Keys.TARGET_PER_KM] = next.targetPerKmBrl
            p[Keys.GOOD_PER_KM] = next.goodPerKmBrl
            p[Keys.GREAT_PER_KM] = next.greatPerKmBrl
            p[Keys.BAD_PER_KM] = next.badPerKmBrl
            p[Keys.TARGET_PER_HOUR] = next.targetPerHourBrl
            p[Keys.DAILY_GOAL] = next.dailyGoalBrl
            p[Keys.MONTHLY_GOAL] = next.monthlyGoalBrl
            p[Keys.PLANNED_WORK_DAYS] = next.plannedWorkDaysPerMonth.coerceIn(1, 31)
            p[Keys.ENABLE_GOAL_CARRYOVER] = next.enableGoalCarryover
            p[Keys.USE_GPS_JOURNEY] = next.useGpsJourneyTracking
            p[Keys.AUTO_ACCEPT_ENABLED] = next.autoAcceptEnabled
            p[Keys.ONLY_GOOD_OFFERS] = next.onlyGoodOffers
            p[Keys.NOTIFICATION_QUIET_ENABLED] = next.notificationQuietEnabled
            p[Keys.NOTIFICATION_QUIET_START] = next.notificationQuietStartHour.coerceIn(0, 23)
            p[Keys.NOTIFICATION_QUIET_END] = next.notificationQuietEndHour.coerceIn(0, 23)
            p[Keys.TARGET_PROFIT_MARGIN_PCT] = next.targetProfitMarginPercent
            p[Keys.ROBOT_MIN_PER_KM] = next.robotMinPerKmBrl
            p[Keys.ROBOT_MIN_PER_HOUR] = next.robotMinPerHourBrl
            p[Keys.ROBOT_MIN_FARE] = next.robotMinFareBrl
            p[Keys.ROBOT_MAX_PICKUP_KM] = next.robotMaxPickupKm
            p[Keys.ROBOT_BLOCK_BAD_NEIGHBORHOOD] = next.robotBlockBadNeighborhood
            p[Keys.FLOATING_BOT_BUBBLE_ENABLED] = next.floatingBotBubbleEnabled
            p[Keys.ADMIN_SCREEN_CAPTURE_AUTHORIZED] = next.adminScreenCaptureAuthorized
            p[Keys.PLATFORM_MODE_OVERRIDES] = PlatformCatalog.serializeOverrides(next.platformModeOverrides)
        }
    }
}
