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
}
