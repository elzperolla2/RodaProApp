package com.example.core.security

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * Identificador estavel do aparelho usado para vincular a licenca RA-... ao
 * device (HWID). Enviamos o SHA-256 hex de ANDROID_ID, no mesmo formato que o
 * painel RodaPro espera (64 caracteres hexadecimais).
 */
object DeviceIdentity {

    @SuppressLint("HardwareIds")
    fun hwid(context: Context): String {
        val baseId = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ANDROID_ID
            )
        }.getOrNull().orEmpty().ifBlank { "rodanorte-unknown-device" }
        // Flavor dev tem HWID proprio: o mesmo celular pode vincular a conta de
        // teste (master_dev_01) sem colidir com o vinculo do app prod (1 conta/aparelho).
        val androidId = if (com.example.BuildConfig.DEV_BUILD) "$baseId-rodanorte-dev" else baseId

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(androidId.toByteArray(Charsets.UTF_8))

        return digest.joinToString("") { "%02x".format(it) }
    }
}
