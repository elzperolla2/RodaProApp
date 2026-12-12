package com.example.data.repository

import com.example.BuildConfig
import com.example.core.network.AdminCreateDriverRequestDto
import com.example.core.network.AdminDriverAccountDto
import com.example.core.network.AdminOverviewResponseDto
import com.example.core.network.AdminPublishMuralRequestDto
import com.example.core.network.AdminUpdateCapturePolicyRequestDto
import com.example.core.network.HttpsClientFactory
import com.example.core.network.LicenseCheckRequestDto
import com.example.core.network.LoginRequestDto
import com.example.core.network.NetworkMonitor
import com.example.core.network.PasswordRecoveryRequestDto
import com.example.core.network.RegisterRequestDto
import com.example.core.network.ReportRequestDto
import com.example.core.network.ResetAccessRequestDto
import com.example.core.network.TunnelPingResult
import com.example.core.security.AttemptLimitState
import com.example.core.security.AuthAttemptLimiter
import com.example.core.security.AuthenticatedSession
import com.example.core.security.DriverProfile
import com.example.core.security.RememberedLogin
import com.example.core.security.SecureSessionStore
import com.example.core.security.UserAccountRole
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import javax.net.ssl.SSLException

sealed class AuthResult {
    data class Success(val session: AuthenticatedSession) : AuthResult()
    data class InvalidCredentials(
        val remainingAttempts: Int,
        val lockoutSeconds: Long?,
        val serverMessage: String? = null
    ) : AuthResult()
    data class LockedOut(val remainingSeconds: Long) : AuthResult()
    data object Offline : AuthResult()
    data object BackendNotConfigured : AuthResult()
    data class Error(val message: String) : AuthResult()
}

sealed class PasswordRecoveryResult {
    data class Accepted(val message: String, val channel: String?) : PasswordRecoveryResult()
    data object BackendEndpointUnavailable : PasswordRecoveryResult()
    data object Offline : PasswordRecoveryResult()
    data object BackendNotConfigured : PasswordRecoveryResult()
    data class Error(val message: String) : PasswordRecoveryResult()
}

/** Resultado da verificação da chave RA-... antes de criar/entrar na conta. */
sealed class LicenseCheckResult {
    data class Valid(
        val keyPrefix: String,
        val plan: String,
        val expiryTs: Long?,
        val seats: Int,
        val boundDevices: Int,
        val boundToThisDevice: Boolean,
        val needsRegistration: Boolean,
        val driverUsername: String?,
        val driverFullName: String?,
        val deviceConflict: Boolean = false,
        val deviceOwnerUsername: String? = null,
        val deviceOwnerFullName: String? = null
    ) : LicenseCheckResult()
    data object Offline : LicenseCheckResult()
    data object BackendNotConfigured : LicenseCheckResult()
    data class Error(val message: String) : LicenseCheckResult()
}

/**
 * Estado de bloqueio (kill-switch) devolvido pelo heartbeat. Quando presente, o
 * app deve travar a interface ate o administrador liberar o acesso.
 */
data class AccessBlockInfo(
    val code: String,
    val message: String
)

class AuthRepository(
    private val sessionStore: SecureSessionStore,
    private val networkMonitor: NetworkMonitor,
    private val httpsClientFactory: HttpsClientFactory,
    private val attemptLimiter: AuthAttemptLimiter = AuthAttemptLimiter(),
    private val deviceHwidProvider: () -> String = { "" },
    private val overlayRobotConfigStore: com.example.data.local.OverlayRobotConfigStore? = null
) {
    val activeSessionFlow: Flow<AuthenticatedSession?> = sessionStore.activeSessionFlow
    val attemptStateFlow: Flow<AttemptLimitState> = sessionStore.attemptStateFlow
    val configuredHttpsBaseUrlFlow: Flow<String> = sessionStore.configuredHttpsBaseUrlFlow
    val isOnlineFlow: Flow<Boolean> = networkMonitor.isOnline

    private val _accessBlockFlow = MutableStateFlow<AccessBlockInfo?>(null)

    /** Kill-switch: diferente de nulo quando o painel revogou/suspendeu o acesso. */
    val accessBlockFlow: StateFlow<AccessBlockInfo?> = _accessBlockFlow.asStateFlow()

    fun currentAccessBlock(): AccessBlockInfo? = _accessBlockFlow.value

    fun clearAccessBlock() {
        _accessBlockFlow.value = null
    }

    /**
     * Aplica a politica de captura do ADM (painel: device_flags.diagnostic_on).
     * Sem isto o gate local nascia false e so a tela ADM (endpoint inexistente)
     * o ligava — robo travado para sempre. No dev a captura e sempre liberada.
     */
    private suspend fun applyCapturePolicy(authorized: Boolean?) {
        val value = authorized ?: return
        if (BuildConfig.DEV_BUILD) return
        runCatching { overlayRobotConfigStore?.setAdminScreenCaptureAuthorized(value) }
    }

    /**
     * Falha de rede com mensagem util: o backend free dorme e leva ~1 minuto
     * para acordar, entao um timeout nao significa que o servidor caiu.
     */
    private fun ioFailureMessage(error: IOException, fallback: String): String =
        if (error is SocketTimeoutException) {
            "O servidor RodaNorte está acordando (plano gratuito). Aguarde cerca de 1 minuto e tente novamente."
        } else {
            fallback
        }

    suspend fun setConfiguredHttpsBaseUrl(url: String) {
        sessionStore.setConfiguredHttpsBaseUrl(url)
    }

    suspend fun getRememberedLogin(): RememberedLogin? = sessionStore.getRememberedLogin()

    suspend fun saveRememberedLogin(identifier: String, password: String) {
        sessionStore.saveRememberedLogin(identifier, password)
    }

    suspend fun clearRememberedLogin() {
        sessionStore.clearRememberedLogin()
    }

    suspend fun updateDriverRegion(
        city: String,
        latitude: Double? = null,
        longitude: Double? = null,
        detectedAddress: String? = null
    ) {
        sessionStore.updateDriverRegion(
            city = city,
            latitude = latitude,
            longitude = longitude,
            detectedAddress = detectedAddress
        )
    }

    suspend fun testServerConnection(url: String): TunnelPingResult {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            return TunnelPingResult(
                reachable = false,
                httpCode = null,
                latencyMs = 0L,
                message = "Informe a URL HTTPS do seu túnel local antes de testar."
            )
        }
        if (!httpsClientFactory.isValidHttpsUrl(trimmed)) {
            return TunnelPingResult(
                reachable = false,
                httpCode = null,
                latencyMs = 0L,
                message = "A URL deve começar com https:// (ex: https://xxxx.trycloudflare.com ou ngrok)."
            )
        }
        if (!networkMonitor.hasActiveInternet()) {
            return TunnelPingResult(
                reachable = false,
                httpCode = null,
                latencyMs = 0L,
                message = "Sem conexão com a internet no aparelho."
            )
        }
        return withContext(Dispatchers.IO) {
            httpsClientFactory.pingServer(trimmed)
        }
    }

    suspend fun loginWithCredentials(
        identifier: String,
        password: String,
        licenseKey: String? = null,
        portalRole: UserAccountRole = UserAccountRole.DRIVER
    ): AuthResult {
        val trimmedIdentifier = identifier.trim()
        val trimmedLicenseKey = licenseKey?.trim().orEmpty()
        if (trimmedIdentifier.isEmpty() || password.isEmpty()) {
            return AuthResult.Error("Preencha usuário/e-mail e senha para entrar.")
        }

        val now = System.currentTimeMillis()
        val currentAttempts = sessionStore.attemptStateFlow.first()
        if (currentAttempts.isLocked(now)) {
            return AuthResult.LockedOut(currentAttempts.remainingLockoutSeconds(now))
        }

        // Development-only separated test credentials (Driver vs Admin portals strictly isolated).
        // Flavor dev (release) tambem aceita: e a versao separada do desenvolvedor, offline-first.
        if (BuildConfig.DEBUG || BuildConfig.DEV_BUILD) {
            if (portalRole == UserAccountRole.ADMIN && isAdminTestIdentifier(trimmedIdentifier)) {
                return handleDevTestLogin(
                    password = password,
                    currentAttempts = currentAttempts,
                    now = now,
                    session = AuthenticatedSession(
                        accessToken = "dev-admin-session-$now",
                        refreshToken = "dev-admin-refresh-$now",
                        expiresAtMillis = now + if (BuildConfig.DEV_BUILD) 10L * 365L * 24L * 60L * 60L * 1000L else 24L * 60L * 60L * 1000L,
                        driver = DriverProfile(
                            id = "admin_dev_01",
                            fullName = "Administrador RodaNorte",
                            username = "admin",
                            email = ADMIN_TEST_EMAIL,
                            phone = "(69) 99999-0001",
                            city = "Ji-Paraná - RO",
                            subscriptionPlan = "Painel ADM",
                            subscriptionStatus = "Ativo",
                            accountOrigin = "Administração RodaNorte (Dev)",
                            role = UserAccountRole.ADMIN
                        )
                    ),
                    wrongPasswordMsg = "Senha incorreta para o acesso ADM de teste."
                )
            }
            if (portalRole == UserAccountRole.DRIVER && isMasterTestIdentifier(trimmedIdentifier)) {
                // Release dev com internet: tenta o login real primeiro (token Ed25519 do
                // painel, destrava a sincronizacao). Sem sucesso (tunel off / aparelho
                // nao vinculado), cai para a sessao local offline logo abaixo.
                if (BuildConfig.DEV_BUILD && !BuildConfig.DEBUG && networkMonitor.hasActiveInternet()) {
                    val real = loginViaServer(trimmedIdentifier, password, trimmedLicenseKey, portalRole, currentAttempts, now)
                    if (real is AuthResult.Success) return real
                }
                return handleDevTestLogin(
                    password = password,
                    currentAttempts = currentAttempts,
                    now = now,
                    session = AuthenticatedSession(
                        accessToken = "dev-master-session-$now",
                        refreshToken = "dev-master-refresh-$now",
                        expiresAtMillis = now + if (BuildConfig.DEV_BUILD) 10L * 365L * 24L * 60L * 60L * 1000L else 24L * 60L * 60L * 1000L,
                        driver = DriverProfile(
                            id = "master_dev_01",
                            fullName = "Master RodaNorte",
                            username = "master",
                            email = MASTER_TEST_EMAIL,
                            phone = "(69) 99999-0000",
                            city = "Ji-Paraná - RO",
                            subscriptionPlan = "Master Teste",
                            subscriptionStatus = "Ambiente Dev",
                            accountOrigin = "Credencial Master (Desenvolvimento)",
                            role = UserAccountRole.DRIVER
                        )
                    ),
                    wrongPasswordMsg = "Senha incorreta para o acesso Master de teste."
                )
            }
            if (portalRole == UserAccountRole.ADMIN && isMasterTestIdentifier(trimmedIdentifier)) {
                return AuthResult.Error(
                    "Esta conta pertence ao Portal do Motorista. Selecione a aba Motorista ou use uma conta ADM."
                )
            }
            if (portalRole == UserAccountRole.DRIVER && isAdminTestIdentifier(trimmedIdentifier)) {
                return AuthResult.Error(
                    "Esta conta pertence ao Painel ADM. Selecione a aba Administração para acessar."
                )
            }
        }

        return loginViaServer(trimmedIdentifier, password, trimmedLicenseKey, portalRole, currentAttempts, now)
    }

    /**
     * Release dev: se a sessao master local (token "dev-master-...") foi criada
     * offline e a conexao voltou, refaz o login real uma vez. Sucesso troca o
     * token pelo Ed25519 do painel e o flush de pendencias sincroniza sozinho.
     * Falha qualquer uma mantem a sessao local (nunca desloga o desenvolvedor).
     */
    suspend fun upgradeDevMasterSessionIfOnline() {
        if (!BuildConfig.DEV_BUILD || BuildConfig.DEBUG) return
        if (BuildConfig.DEV_MASTER_PASSWORD.isBlank()) return
        val saved = sessionStore.getEncryptedVaultSession() ?: return
        if (!saved.accessToken.startsWith("dev-master-session-")) return
        if (!networkMonitor.hasActiveInternet()) return
        runCatching {
            loginWithCredentials(
                identifier = MASTER_TEST_EMAIL,
                password = BuildConfig.DEV_MASTER_PASSWORD,
                portalRole = UserAccountRole.DRIVER
            )
        }
    }

    private suspend fun loginViaServer(
        trimmedIdentifier: String,
        password: String,
        trimmedLicenseKey: String,
        portalRole: UserAccountRole,
        currentAttempts: AttemptLimitState,
        now: Long
    ): AuthResult {
        if (!networkMonitor.hasActiveInternet()) {
            return AuthResult.Offline
        }

        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank()) {
            return AuthResult.BackendNotConfigured
        }
        if (!httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return AuthResult.Error("URL do servidor inválida. Apenas conexões HTTPS são permitidas.")
        }

        return try {
            val api = httpsClientFactory.createService(baseUrl)
            val response = api.login(
                LoginRequestDto(
                    identifier = trimmedIdentifier,
                    password = password,
                    portalType = portalRole.name,
                    licenseKey = trimmedLicenseKey.ifBlank { null },
                    hwid = deviceHwidProvider().ifBlank { null }
                )
            )
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return AuthResult.Error("Resposta vazia do servidor de autenticação.")
                val returnedRole = when (body.driver.role?.uppercase()) {
                    "ADMIN" -> UserAccountRole.ADMIN
                    else -> UserAccountRole.DRIVER
                }
                if (returnedRole != portalRole) {
                    return AuthResult.Error(
                        if (portalRole == UserAccountRole.ADMIN) {
                            "Acesso negado: esta credencial é de Motorista e não pode entrar no Painel ADM."
                        } else {
                            "Acesso separado: esta credencial é de Administrador. Entre pela aba Administração."
                        }
                    )
                }

                persistLoginResponse(body, now)
            } else {
                val errorMsg = httpsClientFactory.parseErrorMessage(response.errorBody()?.string())
                when (response.code()) {
                    401, 403 -> {
                        val updated = attemptLimiter.recordFailure(currentAttempts, now)
                        sessionStore.updateAttemptState(updated)
                        if (updated.isLocked(now)) {
                            AuthResult.LockedOut(updated.remainingLockoutSeconds(now))
                        } else {
                            AuthResult.InvalidCredentials(
                                remainingAttempts = updated.remainingAttempts(),
                                lockoutSeconds = null,
                                serverMessage = errorMsg
                            )
                        }
                    }
                    429 -> AuthResult.Error(
                        errorMsg ?: "Muitas tentativas no servidor. Aguarde alguns instantes."
                    )
                    else -> AuthResult.Error(
                        errorMsg ?: "Falha na autenticação (HTTP ${response.code()})."
                    )
                }
            }
        } catch (ssl: SSLException) {
            AuthResult.Error("Falha de segurança TLS/HTTPS ao validar o servidor: ${ssl.localizedMessage ?: "certificado inválido"}")
        } catch (_: JsonDataException) {
            AuthResult.Error("Resposta JSON inesperada do servidor local. Verifique o formato retornado por /api/v1/auth/login.")
        } catch (_: JsonEncodingException) {
            AuthResult.Error("O túnel retornou uma página HTML em vez de JSON. Confirme se o servidor local está ativo.")
        } catch (e: IOException) {
            AuthResult.Error(
                ioFailureMessage(
                    e,
                    "Não foi possível conectar ao servidor RodaNorte. Verifique se o túnel HTTPS e o servidor local estão ativos."
                )
            )
        } catch (e: Exception) {
            AuthResult.Error(e.localizedMessage ?: "Erro inesperado ao autenticar.")
        }
    }

    private suspend fun persistLoginResponse(
        body: com.example.core.network.LoginResponseDto,
        now: Long
    ): AuthResult {
        val returnedRole = when (body.driver.role?.uppercase()) {
            "ADMIN" -> UserAccountRole.ADMIN
            else -> UserAccountRole.DRIVER
        }
        val profile = DriverProfile(
            id = body.driver.id,
            fullName = body.driver.fullName,
            username = body.driver.username,
            email = body.driver.email,
            phone = body.driver.phone.orEmpty(),
            city = body.driver.city ?: "Ji-Paraná - RO",
            subscriptionPlan = body.driver.subscriptionPlan,
            subscriptionStatus = body.driver.subscriptionStatus,
            accountOrigin = body.driver.accountOrigin ?: "Administrador RodaNorte",
            role = returnedRole,
            robotEnabled = body.driver.robotEnabled ?: true
        )
        val session = AuthenticatedSession(
            accessToken = body.accessToken,
            refreshToken = body.refreshToken,
            expiresAtMillis = now + (body.expiresInSeconds * 1000L),
            driver = profile
        )
        sessionStore.saveAuthenticatedSession(session)
        applyCapturePolicy(body.driver.screenCaptureAuthorized)
        sessionStore.updateAttemptState(attemptLimiter.reset())
        clearAccessBlock()
        return AuthResult.Success(session)
    }

    /**
     * Valida a chave RA-... gerada no painel. Não cria conta: apenas informa se
     * este aparelho já está vinculado e se o usuário precisa definir usuário+senha.
     */
    suspend fun checkLicenseKey(licenseKey: String): LicenseCheckResult {
        val trimmedKey = licenseKey.trim()
        if (trimmedKey.isEmpty()) {
            return LicenseCheckResult.Error("Informe a chave de licença gerada no painel.")
        }
        if (!networkMonitor.hasActiveInternet()) return LicenseCheckResult.Offline

        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank()) return LicenseCheckResult.BackendNotConfigured
        if (!httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return LicenseCheckResult.Error("URL do servidor inválida. Apenas HTTPS é permitido.")
        }

        return try {
            val response = httpsClientFactory.createService(baseUrl).checkLicense(
                LicenseCheckRequestDto(
                    licenseKey = trimmedKey,
                    hwid = deviceHwidProvider()
                )
            )
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return LicenseCheckResult.Error("Resposta vazia do servidor.")
                if (!body.valid) {
                    return LicenseCheckResult.Error("Chave de licença inválida.")
                }
                LicenseCheckResult.Valid(
                    keyPrefix = body.keyPrefix,
                    plan = body.plan,
                    expiryTs = body.expiryTs,
                    seats = body.seats,
                    boundDevices = body.boundDevices,
                    boundToThisDevice = body.boundToThisDevice,
                    needsRegistration = body.needsRegistration,
                    driverUsername = body.driver?.username?.ifBlank { null },
                    driverFullName = body.driver?.fullName?.ifBlank { null },
                    deviceConflict = body.deviceConflict,
                    deviceOwnerUsername = body.deviceOwner?.username?.ifBlank { null },
                    deviceOwnerFullName = body.deviceOwner?.fullName?.ifBlank { null }
                )
            } else {
                LicenseCheckResult.Error(
                    httpsClientFactory.parseErrorMessage(response.errorBody()?.string())
                        ?: "Falha ao validar a chave (HTTP ${response.code()})."
                )
            }
        } catch (ssl: SSLException) {
            LicenseCheckResult.Error(
                "Falha de segurança TLS/HTTPS: ${ssl.localizedMessage ?: "certificado inválido"}"
            )
        } catch (_: JsonDataException) {
            LicenseCheckResult.Error("Resposta inesperada do servidor ao validar a chave.")
        } catch (_: JsonEncodingException) {
            LicenseCheckResult.Error("O servidor retornou HTML em vez de JSON.")
        } catch (e: IOException) {
            LicenseCheckResult.Error(
                ioFailureMessage(e, "Não foi possível conectar ao servidor RodaNorte.")
            )
        } catch (e: Exception) {
            LicenseCheckResult.Error(e.localizedMessage ?: "Erro inesperado ao validar a chave.")
        }
    }

    /**
     * Cria (ou redefine) a conta do motorista a partir da chave. No primeiro uso
     * o usuário escolhe usuário + senha; numa reativação a mesma chave redefine
     * a senha mantendo o histórico do painel.
     */
    suspend fun registerWithLicenseKey(
        licenseKey: String,
        username: String,
        password: String,
        fullName: String,
        email: String,
        phone: String
    ): AuthResult {
        val trimmedKey = licenseKey.trim()
        val trimmedUser = username.trim().lowercase()
        if (trimmedKey.isEmpty()) {
            return AuthResult.Error("Informe a chave de licença gerada no painel.")
        }
        if (trimmedUser.length < 3) {
            return AuthResult.Error("Escolha um usuário com pelo menos 3 caracteres.")
        }
        if (password.length < 6) {
            return AuthResult.Error("A senha deve ter ao menos 6 caracteres.")
        }
        if (!networkMonitor.hasActiveInternet()) return AuthResult.Offline

        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank()) return AuthResult.BackendNotConfigured
        if (!httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return AuthResult.Error("URL do servidor inválida. Apenas HTTPS é permitido.")
        }

        return try {
            val response = httpsClientFactory.createService(baseUrl).registerWithLicense(
                RegisterRequestDto(
                    licenseKey = trimmedKey,
                    hwid = deviceHwidProvider(),
                    username = trimmedUser,
                    password = password,
                    fullName = fullName.trim(),
                    email = email.trim().lowercase(),
                    phone = phone.trim()
                )
            )
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return AuthResult.Error("Resposta vazia ao criar a conta.")
                persistLoginResponse(body, System.currentTimeMillis())
            } else {
                val message = httpsClientFactory.parseErrorMessage(response.errorBody()?.string())
                when (response.code()) {
                    409 -> AuthResult.Error(message ?: "Esse usuário já está em uso.")
                    403 -> AuthResult.Error(
                        message ?: "Esta licença não pode ser vinculada a este aparelho."
                    )
                    400 -> AuthResult.Error(message ?: "Dados inválidos para criar a conta.")
                    else -> AuthResult.Error(
                        message ?: "Falha ao criar a conta (HTTP ${response.code()})."
                    )
                }
            }
        } catch (ssl: SSLException) {
            AuthResult.Error(
                "Falha de segurança TLS/HTTPS: ${ssl.localizedMessage ?: "certificado inválido"}"
            )
        } catch (_: JsonDataException) {
            AuthResult.Error("Resposta inesperada do servidor ao criar a conta.")
        } catch (_: JsonEncodingException) {
            AuthResult.Error("O servidor retornou HTML em vez de JSON.")
        } catch (e: IOException) {
            AuthResult.Error(
                ioFailureMessage(e, "Não foi possível conectar ao servidor RodaNorte.")
            )
        } catch (e: Exception) {
            AuthResult.Error(e.localizedMessage ?: "Erro inesperado ao criar a conta.")
        }
    }

    /** Reset pelo próprio usuário: libera este aparelho e revoga as sessões. */
    suspend fun resetAccessWithLicenseKey(licenseKey: String): Result<Unit> {
        val trimmedKey = licenseKey.trim()
        if (trimmedKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe a chave de licença."))
        }
        if (!networkMonitor.hasActiveInternet()) {
            return Result.failure(IOException("Sem conexão com a internet."))
        }
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank()) {
            return Result.failure(IllegalStateException("Servidor HTTPS não configurado."))
        }
        if (!httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return Result.failure(IllegalArgumentException("A URL do servidor deve ser HTTPS."))
        }

        return try {
            val response = httpsClientFactory.createService(baseUrl).resetAccess(
                ResetAccessRequestDto(
                    licenseKey = trimmedKey,
                    hwid = deviceHwidProvider()
                )
            )
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(
                    IOException(
                        httpsClientFactory.parseErrorMessage(response.errorBody()?.string())
                            ?: "Falha ao resetar o acesso (HTTP ${response.code()})."
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(
                IOException(e.localizedMessage ?: "Erro ao resetar o acesso deste aparelho.")
            )
        }
    }

    private suspend fun handleDevTestLogin(
        password: String,
        currentAttempts: AttemptLimitState,
        now: Long,
        session: AuthenticatedSession,
        wrongPasswordMsg: String
    ): AuthResult {
        return if (verifyMasterTestPassword(password)) {
            sessionStore.saveAuthenticatedSession(session)
            sessionStore.updateAttemptState(attemptLimiter.reset())
            clearAccessBlock()
            AuthResult.Success(session)
        } else {
            val updated = attemptLimiter.recordFailure(currentAttempts, now)
            sessionStore.updateAttemptState(updated)
            if (updated.isLocked(now)) {
                AuthResult.LockedOut(updated.remainingLockoutSeconds(now))
            } else {
                AuthResult.InvalidCredentials(
                    remainingAttempts = updated.remainingAttempts(),
                    lockoutSeconds = null,
                    serverMessage = wrongPasswordMsg
                )
            }
        }
    }

    suspend fun fetchAdminOverview(): Result<AdminOverviewResponseDto> = withContext(Dispatchers.IO) {
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return@withContext Result.failure(
                IllegalStateException("Configure a URL HTTPS do servidor/túnel local para gerenciar a base ADM.")
            )
        }
        if (!networkMonitor.hasActiveInternet()) {
            return@withContext Result.failure(IllegalStateException("Sem conexão com a internet."))
        }
        try {
            val resp = httpsClientFactory.createService(baseUrl).getAdminOverview()
            if (resp.isSuccessful && resp.body() != null) {
                Result.success(resp.body()!!)
            } else {
                val msg = httpsClientFactory.parseErrorMessage(resp.errorBody()?.string())
                    ?: "Servidor retornou HTTP ${resp.code()} ao consultar /api/v1/admin/overview."
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createDriverAccount(
        request: AdminCreateDriverRequestDto
    ): Result<AdminDriverAccountDto> = withContext(Dispatchers.IO) {
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return@withContext Result.failure(
                IllegalStateException("Configure o servidor HTTPS/túnel antes de cadastrar motoristas na nova base.")
            )
        }
        if (!networkMonitor.hasActiveInternet()) {
            return@withContext Result.failure(IllegalStateException("Sem conexão com a internet."))
        }
        try {
            val resp = httpsClientFactory.createService(baseUrl).createDriverAccount(request)
            if (resp.isSuccessful && resp.body() != null) {
                Result.success(resp.body()!!)
            } else {
                val msg = httpsClientFactory.parseErrorMessage(resp.errorBody()?.string())
                    ?: "Não foi possível cadastrar motorista (HTTP ${resp.code()})."
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishAdminMuralPost(
        title: String,
        content: String,
        priority: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return@withContext Result.failure(
                IllegalStateException("Configure o servidor HTTPS/túnel para publicar avisos no mural.")
            )
        }
        if (!networkMonitor.hasActiveInternet()) {
            return@withContext Result.failure(IllegalStateException("Sem conexão com a internet."))
        }
        try {
            val resp = httpsClientFactory.createService(baseUrl).publishMuralPost(
                AdminPublishMuralRequestDto(
                    title = title.trim(),
                    content = content.trim(),
                    priority = priority
                )
            )
            if (resp.isSuccessful) {
                Result.success("Comunicado publicado para todos os motoristas.")
            } else {
                val msg = httpsClientFactory.parseErrorMessage(resp.errorBody()?.string())
                    ?: "Falha ao publicar comunicado (HTTP ${resp.code()})."
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAdminCapturePolicy(
        driverId: String?,
        authorized: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        val label = if (authorized) "liberada (sempre ativa)" else "bloqueada pelo ADM"
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl) || !networkMonitor.hasActiveInternet()) {
            return@withContext Result.success("Captura de prints $label no modo local ADM.")
        }
        try {
            val resp = httpsClientFactory.createService(baseUrl).updateAdminCapturePolicy(
                AdminUpdateCapturePolicyRequestDto(
                    driverId = driverId,
                    screenCaptureAuthorized = authorized
                )
            )
            if (resp.isSuccessful) {
                Result.success("Política ADM aplicada: captura $label.")
            } else {
                val msg = httpsClientFactory.parseErrorMessage(resp.errorBody()?.string())
                    ?: "Erro HTTP ${resp.code()} ao atualizar captura ADM."
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestPasswordRecovery(identifier: String): PasswordRecoveryResult {
        val trimmed = identifier.trim()
        if (trimmed.isEmpty()) {
            return PasswordRecoveryResult.Error("Informe seu usuário ou e-mail cadastrado pelo administrador.")
        }
        if (!networkMonitor.hasActiveInternet()) {
            return PasswordRecoveryResult.Offline
        }
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank()) {
            return PasswordRecoveryResult.BackendNotConfigured
        }
        if (!httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return PasswordRecoveryResult.Error("O endpoint de recuperação exige HTTPS.")
        }

        return try {
            val api = httpsClientFactory.createService(baseUrl)
            val response = api.requestPasswordRecovery(PasswordRecoveryRequestDto(trimmed))
            when {
                response.isSuccessful -> {
                    val body = response.body()
                    PasswordRecoveryResult.Accepted(
                        message = body?.message
                            ?: "Solicitação registrada no servidor. Siga as instruções enviadas pelo canal configurado.",
                        channel = body?.recoveryChannel
                    )
                }
                response.code() == 404 || response.code() == 501 -> {
                    PasswordRecoveryResult.BackendEndpointUnavailable
                }
                else -> {
                    val msg = httpsClientFactory.parseErrorMessage(response.errorBody()?.string())
                    PasswordRecoveryResult.Error(
                        msg ?: "Não foi possível processar a recuperação (HTTP ${response.code()})."
                    )
                }
            }
        } catch (_: JsonEncodingException) {
            PasswordRecoveryResult.Error("O túnel retornou HTML em vez de JSON. Verifique se o servidor local está ativo.")
        } catch (e: IOException) {
            PasswordRecoveryResult.Error(
                ioFailureMessage(e, "Erro de comunicação HTTPS com o servidor de recuperação.")
            )
        } catch (e: Exception) {
            PasswordRecoveryResult.Error(e.localizedMessage ?: "Erro ao solicitar recuperação.")
        }
    }

    /**
     * Heartbeat (~1 min) em /api/v1/report. O servidor sempre responde (mesmo
     * com acesso revogado) para que o app trave na hora e se desbloqueie sozinho
     * quando o ADM liberar. Em falha de rede preserva o ultimo estado conhecido.
     */
    suspend fun reportHeartbeat(): AccessBlockInfo? = withContext(Dispatchers.IO) {
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() ||
            !httpsClientFactory.isValidHttpsUrl(baseUrl) ||
            !networkMonitor.hasActiveInternet()
        ) {
            return@withContext _accessBlockFlow.value
        }

        try {
            val response = httpsClientFactory.createService(baseUrl).report(
                ReportRequestDto(
                    appVersion = BuildConfig.VERSION_NAME,
                    versionCode = BuildConfig.VERSION_CODE.toLong()
                )
            )
            if (response.isSuccessful) {
                val body = response.body()
                val block = if (body?.blocked == true) {
                    AccessBlockInfo(
                        code = body.blockCode ?: "BLOCKED",
                        message = body.blockMessage
                            ?: "Acesso bloqueado pelo administrador RodaNorte."
                    )
                } else {
                    null
                }
                _accessBlockFlow.value = block

                body?.robotEnabled?.let { enabled ->
                    runCatching { sessionStore.updateRobotEnabled(enabled) }
                }
                applyCapturePolicy(body?.screenCaptureAuthorized)

                val rotated = body?.token
                if (block == null && !rotated.isNullOrBlank()) {
                    runCatching {
                        sessionStore.updateTokens(
                            accessToken = rotated,
                            refreshToken = null,
                            expiresAtMillis = System.currentTimeMillis() + 3_600_000L
                        )
                    }
                }
                block
            } else if (response.code() == 401) {
                // Sessao invalida no servidor (ex.: reset feito pelo usuario em
                // outro aparelho). Volta ao login em vez de ficar sem dados.
                signOut()
                null
            } else if (response.code() == 403) {
                val block = AccessBlockInfo(
                    code = "BLOCKED",
                    message = httpsClientFactory.parseErrorMessage(response.errorBody()?.string())
                        ?: "Acesso bloqueado pelo administrador RodaNorte."
                )
                _accessBlockFlow.value = block
                block
            } else {
                _accessBlockFlow.value
            }
        } catch (_: Exception) {
            _accessBlockFlow.value
        }
    }

    /** Renova o token de acesso sem pedir login (corrige a queda apos ~1h). */
    suspend fun refreshTokens(): Boolean {
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) return false
        if (!networkMonitor.hasActiveInternet()) return false
        val refresh = sessionStore.getDecryptedRefreshToken() ?: return false
        return runCatching {
            val response = httpsClientFactory.createService(baseUrl)
                .refreshSession(com.example.core.network.RefreshTokenRequestDto(refresh))
            if (!response.isSuccessful) return@runCatching false
            val body = response.body() ?: return@runCatching false
            sessionStore.updateTokens(
                accessToken = body.accessToken,
                refreshToken = body.refreshToken,
                expiresAtMillis = System.currentTimeMillis() + body.expiresInSeconds * 1000L
            )
            true
        }.getOrDefault(false)
    }
    /**
     * Saída da conta: encerra a sessão no servidor e limpa os tokens do
     * aparelho. O conceito de "manter cofre biométrico" saiu junto com a
     * biometria — sair é sair.
     */
    suspend fun signOut() {
        clearAccessBlock()
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isNotBlank() && httpsClientFactory.isValidHttpsUrl(baseUrl) && networkMonitor.hasActiveInternet()) {
            runCatching {
                httpsClientFactory.createService(baseUrl).logout()
            }
        }
        sessionStore.signOut()
    }

    companion object {
        const val MASTER_TEST_EMAIL = "master@rodanorte.dev"
        const val ADMIN_TEST_EMAIL = "admin@rodanorte.dev"
        private const val MASTER_TEST_USER = "master"
        private const val ADMIN_TEST_USER = "admin"
        private const val MASTER_PASSWORD_SHA256 =
            "43ae0f88dbf5a2a4b6b9161158a4621358ae88f0fea3a7a2f3f23cef6f776bef"

        fun isMasterTestIdentifier(identifier: String): Boolean {
            val normalized = identifier.trim().lowercase()
            return normalized == MASTER_TEST_EMAIL || normalized == MASTER_TEST_USER
        }

        fun isAdminTestIdentifier(identifier: String): Boolean {
            val normalized = identifier.trim().lowercase()
            return normalized == ADMIN_TEST_EMAIL || normalized == ADMIN_TEST_USER
        }

        fun verifyMasterTestPassword(password: String): Boolean {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(password.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            return digest == MASTER_PASSWORD_SHA256
        }
    }
}
