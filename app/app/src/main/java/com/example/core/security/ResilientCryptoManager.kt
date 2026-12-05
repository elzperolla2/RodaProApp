package com.example.core.security

import android.content.Context
import android.util.Base64
import android.util.Log
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Usa o Android Keystore quando ele consegue ler o que escreveu. Em emuladores
 * antigos (BlueStacks/Android 9) o Keystore aceita criptografar e recusa
 * descriptografar com "Incompatible purpose"; nesse caso usa uma chave AES
 * local no armazenamento privado do app.
 */
class ResilientCryptoManager(context: Context) : CryptoProvider {
    private val keystore = KeystoreCryptoManager()
    private val fallback = LocalAesCryptoManager(context.applicationContext)

    @Volatile
    private var primaryWorks: Boolean? = null

    private fun usePrimary(): Boolean {
        primaryWorks?.let { return it }
        return synchronized(this) {
            primaryWorks?.let { return it }
            val probe = "rodanorte-crypto-probe"
            val ok = runCatching {
                keystore.decrypt(keystore.encrypt(probe)) == probe
            }.getOrDefault(false)
            if (!ok) {
                Log.w("ResilientCrypto", "Keystore indisponível; usando AES local")
            }
            primaryWorks = ok
            ok
        }
    }

    override fun encrypt(plaintext: String): String {
        return if (usePrimary()) {
            "ks:${keystore.encrypt(plaintext)}"
        } else {
            "fb:${fallback.encrypt(plaintext)}"
        }
    }

    override fun decrypt(encoded: String): String? {
        return when {
            encoded.startsWith("ks:") -> keystore.decrypt(encoded.removePrefix("ks:"))
            encoded.startsWith("fb:") -> fallback.decrypt(encoded.removePrefix("fb:"))
            // Sessões antigas foram gravadas sem prefixo; tenta os dois.
            else -> keystore.decrypt(encoded) ?: fallback.decrypt(encoded)
        }
    }
}

private class LocalAesCryptoManager(context: Context) : CryptoProvider {
    private val prefs = context.getSharedPreferences("rodanorte_local_crypto", Context.MODE_PRIVATE)

    private fun key(): SecretKeySpec {
        val stored = prefs.getString(KEY_ALIAS, null)
        if (stored != null) {
            return SecretKeySpec(Base64.decode(stored, Base64.NO_WRAP), "AES")
        }
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(KEY_ALIAS, Base64.encodeToString(raw, Base64.NO_WRAP)).apply()
        return SecretKeySpec(raw, "AES")
    }

    override fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val buffer = ByteBuffer.allocate(4 + iv.size + cipherText.size)
        buffer.putInt(iv.size)
        buffer.put(iv)
        buffer.put(cipherText)
        return Base64.encodeToString(buffer.array(), Base64.NO_WRAP)
    }

    override fun decrypt(encoded: String): String? = runCatching {
        val buffer = ByteBuffer.wrap(Base64.decode(encoded, Base64.NO_WRAP))
        val ivSize = buffer.int
        if (ivSize <= 0 || ivSize > 32) return null
        val iv = ByteArray(ivSize)
        buffer.get(iv)
        val cipherText = ByteArray(buffer.remaining())
        buffer.get(cipherText)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }.getOrNull()

    private companion object {
        const val KEY_ALIAS = "local_aes_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
    }
}
