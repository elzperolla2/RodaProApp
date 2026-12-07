package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.rodanorteDaySessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rodanorte_day_session"
)

/**
 * Marca onde comeca o "dia" exibido nas telas.
 *
 * Ao encerrar o turno a marca avanca para o fim da jornada: a visao do dia zera
 * (corridas, ofertas e km) para o motorista comecar um novo dia, mas NADA e
 * apagado do banco. O historico completo continua em [RideDao.observeRides].
 */
class DaySessionStore(private val context: Context) {

    private val dayViewStartKey = longPreferencesKey("day_view_start_millis")
    private val pendingShiftCloseKey = longPreferencesKey("pending_shift_close_journey_id")
    private val pendingBackupReasonKey = androidx.datastore.preferences.core
        .stringPreferencesKey("pending_backup_reason")
    private val pendingTouchedCleanupKey = androidx.datastore.preferences.core
        .booleanPreferencesKey("pending_touched_cleanup")
    private val touchedImportJourneyKey = longPreferencesKey("touched_import_journey_id")

    val dayViewStartMillisFlow: Flow<Long> =
        context.rodanorteDaySessionDataStore.data.map { prefs ->
            prefs[dayViewStartKey] ?: 0L
        }

    suspend fun getDayViewStartMillis(): Long = dayViewStartMillisFlow.first()

    suspend fun setDayViewStartMillis(millis: Long) {
        if (millis <= 0L) return
        context.rodanorteDaySessionDataStore.edit { prefs ->
            prefs[dayViewStartKey] = millis
        }
    }

    suspend fun setPendingShiftClose(journeyId: Long) {
        if (journeyId <= 0L) return
        context.rodanorteDaySessionDataStore.edit { prefs ->
            prefs[pendingShiftCloseKey] = journeyId
        }
    }

    suspend fun getPendingShiftClose(): Long =
        context.rodanorteDaySessionDataStore.data.map { it[pendingShiftCloseKey] ?: 0L }.first()

    suspend fun clearPendingShiftClose() {
        context.rodanorteDaySessionDataStore.edit { it.remove(pendingShiftCloseKey) }
    }

    suspend fun setPendingBackup(reason: String) {
        context.rodanorteDaySessionDataStore.edit { it[pendingBackupReasonKey] = reason }
    }

    suspend fun getPendingBackup(): String? =
        context.rodanorteDaySessionDataStore.data.map { it[pendingBackupReasonKey] }.first()

    suspend fun clearPendingBackup() {
        context.rodanorteDaySessionDataStore.edit { it.remove(pendingBackupReasonKey) }
    }

    suspend fun setPendingTouchedCleanup() {
        context.rodanorteDaySessionDataStore.edit { it[pendingTouchedCleanupKey] = true }
    }

    suspend fun getPendingTouchedCleanup(): Boolean =
        context.rodanorteDaySessionDataStore.data
            .map { it[pendingTouchedCleanupKey] ?: false }
            .first()

    suspend fun clearPendingTouchedCleanup() {
        context.rodanorteDaySessionDataStore.edit { it.remove(pendingTouchedCleanupKey) }
    }

    /**
     * Turno para o qual as ofertas TOCADAS já foram importadas do snapshot.
     * Evita reimportar uma tocada que o motorista apagou de propósito.
     */
    suspend fun getTouchedImportJourney(): Long =
        context.rodanorteDaySessionDataStore.data
            .map { it[touchedImportJourneyKey] ?: 0L }
            .first()

    suspend fun setTouchedImportJourney(journeyId: Long) {
        if (journeyId <= 0L) return
        context.rodanorteDaySessionDataStore.edit { prefs ->
            prefs[touchedImportJourneyKey] = journeyId
        }
    }
}
