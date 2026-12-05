package com.example.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.rodanorteSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rodanorte_secure_session"
)

@Serializable
enum class UserAccountRole(val displayName: String) {
    DRIVER("Motorista"),
    ADMIN("Administrador")
}

@Serializable
data class DriverProfile(
    val id: String,
    val fullName: String,
    val username: String,
    val email: String,
    val phone: String = "",
    val city: String = "Ji-Paraná - RO",
    val subscriptionPlan: String? = null,
    val subscriptionStatus: String? = null,
    val accountOrigin: String = "Administrador RodaNorte",
    val role: UserAccountRole = UserAccountRole.DRIVER,
    val robotEnabled: Boolean = true,
    val focusLatitude: Double? = null,
    val focusLongitude: Double? = null,
    val lastDetectedAddress: String = ""
)

@Serializable
data class AuthenticatedSession(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtMillis: Long,
    val driver: DriverProfile
)

class SecureSessionStore(
    private val context: Context,
    private val cryptoProvider: CryptoProvider
) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val ENCRYPTED_ACCESS_TOKEN = stringPreferencesKey("enc_access_token")
        val ENCRYPTED_REFRESH_TOKEN = stringPreferencesKey("enc_refresh_token")
        val ENCRYPTED_DRIVER_JSON = stringPreferencesKey("enc_driver_json")
        val SESSION_EXPIRES_AT = longPreferencesKey("session_expires_at")
        val ACTIVE_SESSION_LOGGED_IN = booleanPreferencesKey("active_session_logged_in")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val ENCRYPTED_BIOMETRIC_IDENTIFIER = stringPreferencesKey("enc_biometric_identifier")
        val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("lockout_until")
        val HTTPS_BASE_URL = stringPreferencesKey("https_base_url")
    }

    val activeSessionFlow: Flow<AuthenticatedSession?> = context.rodanorteSessionDataStore.data.map { prefs ->
        val isActive = prefs[Keys.ACTIVE_SESSION_LOGGED_IN] ?: false
        if (!isActive) return@map null
        decodeSession(prefs)
    }

    val isBiometricEnabledFlow: Flow<Boolean> = context.rodanorteSessionDataStore.data.map { prefs ->
        val enabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false
        val hasStoredToken = !prefs[Keys.ENCRYPTED_REFRESH_TOKEN].isNullOrBlank() ||
            !prefs[Keys.ENCRYPTED_ACCESS_TOKEN].isNullOrBlank()
        enabled && hasStoredToken
    }

    val biometricIdentifierFlow: Flow<String?> = context.rodanorteSessionDataStore.data.map { prefs ->
        prefs[Keys.ENCRYPTED_BIOMETRIC_IDENTIFIER]?.let { cryptoProvider.decrypt(it) }
    }

    val attemptStateFlow: Flow<AttemptLimitState> = context.rodanorteSessionDataStore.data.map { prefs ->
        AttemptLimitState(
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilMillis = prefs[Keys.LOCKOUT_UNTIL] ?: 0L
        )
    }

    val configuredHttpsBaseUrlFlow: Flow<String> = context.rodanorteSessionDataStore.data.map { prefs ->
        val saved = prefs[Keys.HTTPS_BASE_URL].orEmpty().trim()
        if (saved.isNotEmpty()) saved else BuildConfig.RODANORTE_API_BASE_URL.trim()
    }

    suspend fun getConfiguredHttpsBaseUrl(): String = configuredHttpsBaseUrlFlow.first()

    suspend fun setConfiguredHttpsBaseUrl(url: String) {
        val normalized = url.trim().let { raw ->
            if (raw.isNotEmpty() && !raw.endsWith("/")) "$raw/" else raw
        }
        require(normalized.isEmpty() || normalized.startsWith("https://", ignoreCase = true)) {
            "A URL do servidor deve utilizar HTTPS obrigatoriamente."
        }
        context.rodanorteSessionDataStore.edit { prefs ->
            if (normalized.isEmpty()) {
                prefs.remove(Keys.HTTPS_BASE_URL)
            } else {
                prefs[Keys.HTTPS_BASE_URL] = normalized
            }
        }
    }

    suspend fun saveAuthenticatedSession(session: AuthenticatedSession) {
        val encAccess = cryptoProvider.encrypt(session.accessToken)
        val encRefresh = session.refreshToken?.let { cryptoProvider.encrypt(it) }
        val encDriver = cryptoProvider.encrypt(json.encodeToString(session.driver))
        val encIdentifier = cryptoProvider.encrypt(session.driver.email.ifBlank { session.driver.username })

        context.rodanorteSessionDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_ACCESS_TOKEN] = encAccess
            if (encRefresh != null) {
                prefs[Keys.ENCRYPTED_REFRESH_TOKEN] = encRefresh
            } else {
                prefs.remove(Keys.ENCRYPTED_REFRESH_TOKEN)
            }
            prefs[Keys.ENCRYPTED_DRIVER_JSON] = encDriver
            prefs[Keys.SESSION_EXPIRES_AT] = session.expiresAtMillis
            prefs[Keys.ACTIVE_SESSION_LOGGED_IN] = true
            prefs[Keys.ENCRYPTED_BIOMETRIC_IDENTIFIER] = encIdentifier
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun getDecryptedAccessToken(): String? {
        val prefs = context.rodanorteSessionDataStore.data.first()
        return prefs[Keys.ENCRYPTED_ACCESS_TOKEN]?.let { cryptoProvider.decrypt(it) }
    }

    suspend fun getEncryptedVaultSession(): AuthenticatedSession? {
        val prefs = context.rodanorteSessionDataStore.data.first()
        return decodeSession(prefs)
    }

    /** Refresh token decifrado (para renovar a sessao sem pedir login). */
    suspend fun getDecryptedRefreshToken(): String? {
        return runCatching {
            val stored = context.rodanorteSessionDataStore.data.first()[Keys.ENCRYPTED_REFRESH_TOKEN]
            stored?.let { cryptoProvider.decrypt(it) }?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
    suspend fun updateTokens(
        accessToken: String,
        refreshToken: String?,
        expiresAtMillis: Long
    ) {
        val existing = getEncryptedVaultSession() ?: return
        saveAuthenticatedSession(
            existing.copy(
                accessToken = accessToken,
                refreshToken = refreshToken ?: existing.refreshToken,
                expiresAtMillis = expiresAtMillis
            )
        )
    }

    suspend fun updateRobotEnabled(enabled: Boolean) {
        val existing = getEncryptedVaultSession() ?: return
        if (existing.driver.robotEnabled == enabled) return
        saveAuthenticatedSession(
            existing.copy(driver = existing.driver.copy(robotEnabled = enabled))
        )
    }

    suspend fun updateDriverRegion(
        city: String,
        latitude: Double? = null,
        longitude: Double? = null,
        detectedAddress: String? = null
    ) {
        val existing = getEncryptedVaultSession() ?: return
        val cleanCity = city.trim().ifBlank { existing.driver.city }
        val updatedDriver = existing.driver.copy(
            city = cleanCity,
            focusLatitude = latitude ?: existing.driver.focusLatitude,
            focusLongitude = longitude ?: existing.driver.focusLongitude,
            lastDetectedAddress = detectedAddress?.trim() ?: existing.driver.lastDetectedAddress
        )
        val encDriver = cryptoProvider.encrypt(json.encodeToString(updatedDriver))
        context.rodanorteSessionDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_DRIVER_JSON] = encDriver
        }
    }

    /**
     * Biometric unlock is strictly permitted only if a prior conventional login persisted
     * an encrypted session token in Android Keystore and biometric opt-in was enabled.
     */
    suspend fun setBiometricEnabled(enabled: Boolean): Boolean {
        val prefs = context.rodanorteSessionDataStore.data.first()
        val hasValidPriorAuth = !prefs[Keys.ENCRYPTED_ACCESS_TOKEN].isNullOrBlank() ||
            !prefs[Keys.ENCRYPTED_REFRESH_TOKEN].isNullOrBlank()
        if (enabled && !hasValidPriorAuth) {
            return false
        }
        context.rodanorteSessionDataStore.edit { editPrefs ->
            editPrefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
        return true
    }

    suspend fun restoreSessionViaBiometrics(): AuthenticatedSession? {
        val prefs = context.rodanorteSessionDataStore.data.first()
        val biometricAllowed = prefs[Keys.BIOMETRIC_ENABLED] ?: false
        if (!biometricAllowed) return null
        val session = decodeSession(prefs) ?: return null
        context.rodanorteSessionDataStore.edit { editPrefs ->
            editPrefs[Keys.ACTIVE_SESSION_LOGGED_IN] = true
        }
        return session
    }

    suspend fun signOut(keepBiometricVault: Boolean = true) {
        context.rodanorteSessionDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SESSION_LOGGED_IN] = false
            if (!keepBiometricVault) {
                prefs.remove(Keys.ENCRYPTED_ACCESS_TOKEN)
                prefs.remove(Keys.ENCRYPTED_REFRESH_TOKEN)
                prefs.remove(Keys.ENCRYPTED_DRIVER_JSON)
                prefs.remove(Keys.SESSION_EXPIRES_AT)
                prefs[Keys.BIOMETRIC_ENABLED] = false
                prefs.remove(Keys.ENCRYPTED_BIOMETRIC_IDENTIFIER)
            }
        }
    }

    suspend fun updateAttemptState(state: AttemptLimitState) {
        context.rodanorteSessionDataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = state.failedAttempts
            prefs[Keys.LOCKOUT_UNTIL] = state.lockoutUntilMillis
        }
    }

    private fun decodeSession(prefs: Preferences): AuthenticatedSession? {
        val access = prefs[Keys.ENCRYPTED_ACCESS_TOKEN]?.let { cryptoProvider.decrypt(it) } ?: return null
        val refresh = prefs[Keys.ENCRYPTED_REFRESH_TOKEN]?.let { cryptoProvider.decrypt(it) }
        val driverJson = prefs[Keys.ENCRYPTED_DRIVER_JSON]?.let { cryptoProvider.decrypt(it) } ?: return null
        val expiresAt = prefs[Keys.SESSION_EXPIRES_AT] ?: 0L
        val driver = runCatching { json.decodeFromString<DriverProfile>(driverJson) }.getOrNull() ?: return null
        return AuthenticatedSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtMillis = expiresAt,
            driver = driver
        )
    }
}
