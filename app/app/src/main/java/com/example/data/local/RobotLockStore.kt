package com.example.data.local

import android.content.Context
import com.example.domain.rides.RobotLockSnapshot

/**
 * Trava do robô persistida em SharedPreferences (síncrona e pequena).
 *
 * A trava não é segredo: guarda apenas a plataforma, o horário e os textos da
 * corrida para impedir um segundo aceite após reinício do serviço/app. O
 * arquivo é privado do app e o backup Android está desativado.
 */
class RobotLockStore(context: Context) {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun load(): RobotLockSnapshot? {
        if (!prefs.getBoolean(KEY_LOCKED, false)) return null
        val platformId = prefs.getString(KEY_PLATFORM_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        return RobotLockSnapshot(
            platformId = platformId,
            platformName = prefs.getString(KEY_PLATFORM_NAME, null).orEmpty(),
            originText = prefs.getString(KEY_ORIGIN, null).orEmpty(),
            destinationText = prefs.getString(KEY_DESTINATION, null).orEmpty(),
            lockedAtMillis = prefs.getLong(KEY_LOCKED_AT, 0L)
        )
    }

    fun save(snapshot: RobotLockSnapshot?) {
        prefs.edit().apply {
            if (snapshot == null) {
                clear()
            } else {
                putBoolean(KEY_LOCKED, true)
                putString(KEY_PLATFORM_ID, snapshot.platformId)
                putString(KEY_PLATFORM_NAME, snapshot.platformName)
                putString(KEY_ORIGIN, snapshot.originText)
                putString(KEY_DESTINATION, snapshot.destinationText)
                putLong(KEY_LOCKED_AT, snapshot.lockedAtMillis)
            }
        }.apply()
    }

    companion object {
        private const val FILE_NAME = "rodanorte_robot_lock"
        private const val KEY_LOCKED = "locked"
        private const val KEY_PLATFORM_ID = "platform_id"
        private const val KEY_PLATFORM_NAME = "platform_name"
        private const val KEY_ORIGIN = "origin"
        private const val KEY_DESTINATION = "destination"
        private const val KEY_LOCKED_AT = "locked_at"
    }
}
