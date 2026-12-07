package com.example.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.security.AttemptLimitState
import com.example.core.security.BiometricAuthHelper
import com.example.core.security.BiometricHardwareStatus
import com.example.data.repository.AuthRepository
import com.example.data.repository.AuthResult
import com.example.data.repository.LicenseCheckResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val licenseKey: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isOnline: Boolean = true,
    val isBiometricEnabled: Boolean = false,
    val biometricIdentifier: String? = null,
    val biometricHardwareStatus: BiometricHardwareStatus = BiometricHardwareStatus.UNAVAILABLE,
    val attemptState: AttemptLimitState = AttemptLimitState(),
    val lockoutRemainingSeconds: Long = 0L,
    val configuredBaseUrl: String = "",
    val isServerConfigOpen: Boolean = false,
    val serverUrlDraft: String = "",
    val serverUrlError: String? = null,
    val isTestingServer: Boolean = false,
    val serverTestFeedback: String? = null,
    val serverTestSuccess: Boolean = false,
    // null = verificando; true = servidor respondeu; false = sem resposta.
    val serverReachable: Boolean? = null,
    // Fluxo novo: chave -> valida -> cria usuário/senha -> entra.
    val isLicenseVerified: Boolean = false,
    val licenseNeedsRegistration: Boolean = false,
    // Quem já tem conta pode entrar com usuário/senha em vez de criar outra.
    val isExistingAccountLogin: Boolean = false,
    // Entrada direta, sem chave, para quem já vinculou este celular.
    val isKeylessLogin: Boolean = false,
    val verifiedKeyPrefix: String = "",
    val verifiedDriverUsername: String = "",
    val verifiedDriverName: String = "",
    val deviceConflict: Boolean = false,
    val deviceConflictOwner: String = "",
    val registrationFullName: String = "",
    val registrationEmail: String = "",
    val registrationPhone: String = "",
    val registrationUsername: String = "",
    val registrationPassword: String = "",
    val registrationPasswordConfirm: String = "",
    val isRegistering: Boolean = false,
    val registrationError: String? = null,
    // Reset / desconexão pelo próprio usuário (esqueceu a senha).
    val isResetDialogOpen: Boolean = false,
    val resetLicenseKey: String = "",
    val isResettingAccess: Boolean = false,
    val resetFeedback: String? = null,
    val resetIsError: Boolean = false
)

/** Ação principal do botão amarelo da tela de licença. */
enum class LoginPrimaryAction {
    VERIFY_LICENSE,
    CREATE_ACCOUNT,
    LOGIN,
    REVALIDATE
}

/**
 * O cadastro só aparece quando a chave foi validada e o aparelho ainda não tem
 * conta. Se o motorista já tem usuário/senha, ele troca para o login.
 */
val LoginUiState.showsRegistrationForm: Boolean
    get() = isLicenseVerified && licenseNeedsRegistration && !deviceConflict && !isExistingAccountLogin

/** Formulário de usuário + senha: aparelho já vinculado, login sem chave ou "já tenho conta". */
val LoginUiState.showsCredentialForm: Boolean
    get() = if (deviceConflict) {
        false
    } else if (!isLicenseVerified) {
        isKeylessLogin
    } else {
        !licenseNeedsRegistration || isExistingAccountLogin
    }

val LoginUiState.primaryAction: LoginPrimaryAction
    get() = when {
        deviceConflict -> LoginPrimaryAction.REVALIDATE
        !isLicenseVerified && !isKeylessLogin -> LoginPrimaryAction.VERIFY_LICENSE
        showsRegistrationForm -> LoginPrimaryAction.CREATE_ACCOUNT
        else -> LoginPrimaryAction.LOGIN
    }

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val biometricAuthHelper: BiometricAuthHelper,
    private val onSessionReady: suspend (driverId: String) -> Unit = {}
) : ViewModel() {

    private val _localState = MutableStateFlow(
        LoginUiState(biometricHardwareStatus = biometricAuthHelper.checkHardwareStatus())
    )
    private var countdownJob: Job? = null

    val uiState: StateFlow<LoginUiState> = combine(
        _localState,
        authRepository.isOnlineFlow,
        authRepository.isBiometricEnabledFlow,
        authRepository.biometricIdentifierFlow,
        authRepository.attemptStateFlow,
        authRepository.configuredHttpsBaseUrlFlow
    ) { values ->
        val local = values[0] as LoginUiState
        val isOnline = values[1] as Boolean
        val bioEnabled = values[2] as Boolean
        val bioIdentifier = values[3] as String?
        val attempts = values[4] as AttemptLimitState
        val baseUrl = values[5] as String

        local.copy(
            isOnline = isOnline,
            isBiometricEnabled = bioEnabled,
            biometricIdentifier = bioIdentifier,
            attemptState = attempts,
            configuredBaseUrl = baseUrl,
            biometricHardwareStatus = biometricAuthHelper.checkHardwareStatus()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = _localState.value
    )

    init {
        viewModelScope.launch {
            authRepository.attemptStateFlow.collect { attempts ->
                startCountdownIfLocked(attempts)
            }
        }
        viewModelScope.launch {
            // Bolinha discreta na tela de login: verifica o servidor na abertura
            // e revalida a cada 30s para refletir queda/retorno do túnel.
            while (true) {
                refreshServerHealth()
                delay(30_000L)
            }
        }
    }

    private suspend fun refreshServerHealth() {
        val url = authRepository.configuredHttpsBaseUrlFlow.first()
        val reachable = runCatching {
            authRepository.testServerConnection(url).reachable
        }.getOrDefault(false)
        _localState.update { it.copy(serverReachable = reachable) }
    }

    private fun startCountdownIfLocked(attempts: AttemptLimitState) {
        countdownJob?.cancel()
        val now = System.currentTimeMillis()
        if (!attempts.isLocked(now)) {
            _localState.update { it.copy(lockoutRemainingSeconds = 0L) }
            return
        }
        countdownJob = viewModelScope.launch {
            while (true) {
                val remaining = attempts.remainingLockoutSeconds(System.currentTimeMillis())
                _localState.update { it.copy(lockoutRemainingSeconds = remaining) }
                if (remaining <= 0L) break
                delay(1000L)
            }
        }
    }

    fun onIdentifierChanged(value: String) {
        _localState.update { it.copy(identifier = value, errorMessage = null, infoMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _localState.update { it.copy(password = value, errorMessage = null, infoMessage = null) }
    }

    fun onLicenseKeyChanged(value: String) {
        _localState.update {
            it.copy(
                licenseKey = value,
                isLicenseVerified = false,
                licenseNeedsRegistration = false,
                isExistingAccountLogin = false,
                isKeylessLogin = false,
                deviceConflict = false,
                deviceConflictOwner = "",
                verifiedKeyPrefix = "",
                verifiedDriverUsername = "",
                verifiedDriverName = "",
                registrationError = null,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    fun togglePasswordVisibility() {
        _localState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun revalidateLicenseKey() {
        if (_localState.value.isLoading) return
        verifyLicenseKey()
    }

    fun submitLogin() {
        val snapshot = _localState.value
        if (snapshot.isLoading) return
        if (!snapshot.isLicenseVerified && !snapshot.isKeylessLogin) {
            verifyLicenseKey()
            return
        }
        if (snapshot.isLicenseVerified &&
            snapshot.licenseNeedsRegistration &&
            !snapshot.isExistingAccountLogin
        ) {
            submitRegistration()
            return
        }
        if (snapshot.identifier.isBlank() || snapshot.password.isBlank()) {
            _localState.update {
                it.copy(
                    errorMessage = if (snapshot.isKeylessLogin) {
                        "Informe o usuário e a senha da sua conta para entrar."
                    } else {
                        "Informe o usuário e a senha da conta que você já usa."
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            _localState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (
                val result = authRepository.loginWithCredentials(
                    identifier = snapshot.identifier,
                    password = snapshot.password,
                    licenseKey = if (snapshot.isKeylessLogin) null else snapshot.licenseKey
                )
            ) {
                is AuthResult.Success -> {
                    viewModelScope.launch {
                        runCatching { onSessionReady(result.session.driver.id) }
                    }
                    _localState.update {
                        it.copy(
                            isLoading = false,
                            password = "",
                            errorMessage = null
                        )
                    }
                }
                is AuthResult.InvalidCredentials -> {
                    val detail = buildString {
                        append(result.serverMessage ?: "Usuário ou senha inválidos.")
                        append(" Restam ${result.remainingAttempts} tentativa(s).")
                    }
                    _localState.update { it.copy(isLoading = false, errorMessage = detail) }
                }
                is AuthResult.LockedOut -> {
                    _localState.update {
                        it.copy(
                            isLoading = false,
                            lockoutRemainingSeconds = result.remainingSeconds,
                            errorMessage = "Muitas tentativas inválidas. Aguarde ${result.remainingSeconds}s para tentar novamente."
                        )
                    }
                }
                AuthResult.Offline -> {
                    _localState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Sem conexão com a internet. Conecte-se para validar suas credenciais."
                        )
                    }
                }
                AuthResult.BackendNotConfigured -> {
                    _localState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Servidor HTTPS não configurado. Toque em \"Servidor HTTPS\" para informar o endereço do backend RodaNorte."
                        )
                    }
                }
                is AuthResult.Error -> {
                    _localState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    /** "Já tenho conta": troca o cadastro pelo login com usuário + senha. */
    fun switchToExistingAccountLogin() {
        _localState.update {
            it.copy(
                isExistingAccountLogin = true,
                registrationError = null,
                errorMessage = null
            )
        }
    }

    /** Volta para a criação de conta usando a chave que já foi validada. */
    fun switchToRegistration() {
        _localState.update {
            it.copy(
                isExistingAccountLogin = false,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    /** Entrada direta sem chave para quem já vinculou este celular à conta. */
    fun switchToKeylessLogin() {
        _localState.update {
            it.copy(
                isKeylessLogin = true,
                licenseKey = "",
                isLicenseVerified = false,
                licenseNeedsRegistration = false,
                isExistingAccountLogin = false,
                deviceConflict = false,
                deviceConflictOwner = "",
                registrationError = null,
                password = "",
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    /** Volta para a ativação do aparelho com a chave de licença. */
    fun switchToLicenseActivation() {
        _localState.update {
            it.copy(
                isKeylessLogin = false,
                password = "",
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    // ---------------------------------------------------------------------
    // Resgate da chave: valida -> cria usuário + senha (confirmação) -> entra
    // ---------------------------------------------------------------------

    fun verifyLicenseKey() {
        val snapshot = _localState.value
        if (snapshot.isLoading) return
        if (snapshot.licenseKey.isBlank()) {
            _localState.update {
                it.copy(
                    errorMessage = "Informe a chave de licença gerada no painel.",
                    infoMessage = null
                )
            }
            return
        }

        viewModelScope.launch {
            _localState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    infoMessage = null,
                    isLicenseVerified = false,
                    licenseNeedsRegistration = false,
                    isExistingAccountLogin = false,
                    isKeylessLogin = false,
                    registrationError = null
                )
            }
            when (val result = authRepository.checkLicenseKey(snapshot.licenseKey)) {
                is LicenseCheckResult.Valid -> {
                    val owner = result.deviceOwnerFullName?.takeIf { it.isNotBlank() }
                        ?: result.deviceOwnerUsername?.takeIf { it.isNotBlank() }
                        ?: "outra conta"
                    _localState.update {
                        it.copy(
                            isLoading = false,
                            isLicenseVerified = true,
                            licenseNeedsRegistration = result.needsRegistration && !result.deviceConflict,
                            isExistingAccountLogin = false,
                            isKeylessLogin = false,
                            deviceConflict = result.deviceConflict,
                            deviceConflictOwner = if (result.deviceConflict) owner else "",
                            verifiedKeyPrefix = result.keyPrefix,
                            verifiedDriverUsername = result.driverUsername.orEmpty(),
                            verifiedDriverName = result.driverFullName.orEmpty(),
                            registrationFullName = result.driverFullName.orEmpty(),
                            identifier = result.driverUsername ?: it.identifier,
                            registrationUsername = result.driverUsername.orEmpty(),
                            password = "",
                            registrationPassword = "",
                            registrationPasswordConfirm = "",
                            infoMessage = when {
                                result.deviceConflict ->
                                    "Este aparelho já está vinculado a outra conta."
                                result.needsRegistration ->
                                    "Chave ${result.keyPrefix} validada. Crie seu usuário e senha para ativar este aparelho."
                                else ->
                                    "Chave ${result.keyPrefix} validada. Entre com seu usuário e senha."
                            }
                        )
                    }
                }
                LicenseCheckResult.Offline -> {
                    _localState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Sem conexão com a internet. Conecte-se para validar a chave."
                        )
                    }
                }
                LicenseCheckResult.BackendNotConfigured -> {
                    _localState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Servidor não configurado. Toque em \"Configurar servidor HTTPS\" abaixo para informar o endereço do backend RodaNorte."
                        )
                    }
                }
                is LicenseCheckResult.Error -> {
                    _localState.update {
                        it.copy(isLoading = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun onRegistrationUsernameChanged(value: String) {
        _localState.update {
            it.copy(
                registrationUsername = value.lowercase(),
                registrationError = null
            )
        }
    }

    fun onRegistrationFullNameChanged(value: String) {
        _localState.update {
            it.copy(registrationFullName = value, registrationError = null)
        }
    }

    fun onRegistrationEmailChanged(value: String) {
        _localState.update {
            it.copy(registrationEmail = value, registrationError = null)
        }
    }

    fun onRegistrationPhoneChanged(value: String) {
        _localState.update {
            it.copy(registrationPhone = value, registrationError = null)
        }
    }

    fun onRegistrationPasswordChanged(value: String) {
        _localState.update {
            it.copy(registrationPassword = value, registrationError = null)
        }
    }

    fun onRegistrationPasswordConfirmChanged(value: String) {
        _localState.update {
            it.copy(registrationPasswordConfirm = value, registrationError = null)
        }
    }

    fun submitRegistration() {
        val snapshot = _localState.value
        if (snapshot.isRegistering) return
        if (!snapshot.isLicenseVerified) {
            verifyLicenseKey()
            return
        }

        val username = snapshot.registrationUsername.trim().lowercase()
        val fullName = snapshot.registrationFullName.trim()
        val email = snapshot.registrationEmail.trim().lowercase()
        val phone = snapshot.registrationPhone.trim()
        if (fullName.length < 3) {
            _localState.update {
                it.copy(registrationError = "Informe seu nome completo.")
            }
            return
        }
        if (!Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email)) {
            _localState.update {
                it.copy(registrationError = "Informe um e-mail válido.")
            }
            return
        }
        if (phone.filter(Char::isDigit).length < 10) {
            _localState.update {
                it.copy(registrationError = "Informe o WhatsApp com DDD.")
            }
            return
        }
        if (!Regex("^[a-z0-9._-]{3,32}$").matches(username)) {
            _localState.update {
                it.copy(
                    registrationError =
                        "Usuário deve ter 3 a 32 caracteres (letras, números, ponto, hífen ou _)."
                )
            }
            return
        }
        if (snapshot.registrationPassword.length < 8 ||
            !snapshot.registrationPassword.any(Char::isLetter) ||
            !snapshot.registrationPassword.any(Char::isDigit)
        ) {
            _localState.update {
                it.copy(registrationError = "A senha deve ter ao menos 8 caracteres, com letras e números.")
            }
            return
        }
        if (snapshot.registrationPassword != snapshot.registrationPasswordConfirm) {
            _localState.update {
                it.copy(registrationError = "As senhas não conferem. Digite novamente.")
            }
            return
        }

        viewModelScope.launch {
            _localState.update {
                it.copy(
                    isRegistering = true,
                    isLoading = true,
                    registrationError = null,
                    errorMessage = null
                )
            }
            when (
                val result = authRepository.registerWithLicenseKey(
                    licenseKey = snapshot.licenseKey,
                    username = username,
                    password = snapshot.registrationPassword,
                    fullName = fullName,
                    email = email,
                    phone = phone
                )
            ) {
                is AuthResult.Success -> {
                    viewModelScope.launch {
                        runCatching { onSessionReady(result.session.driver.id) }
                    }
                    _localState.update {
                        it.copy(
                            isRegistering = false,
                            isLoading = false,
                            password = "",
                            registrationPassword = "",
                            registrationPasswordConfirm = "",
                            registrationFullName = "",
                            registrationEmail = "",
                            registrationPhone = "",
                            registrationError = null
                        )
                    }
                }
                is AuthResult.InvalidCredentials -> {
                    _localState.update {
                        it.copy(
                            isRegistering = false,
                            isLoading = false,
                            registrationError = result.serverMessage
                                ?: "Não foi possível criar a conta."
                        )
                    }
                }
                is AuthResult.LockedOut -> {
                    _localState.update {
                        it.copy(
                            isRegistering = false,
                            isLoading = false,
                            lockoutRemainingSeconds = result.remainingSeconds,
                            registrationError =
                                "Muitas tentativas. Aguarde ${result.remainingSeconds}s."
                        )
                    }
                }
                AuthResult.Offline -> {
                    _localState.update {
                        it.copy(
                            isRegistering = false,
                            isLoading = false,
                            registrationError = "Sem conexão com a internet."
                        )
                    }
                }
                AuthResult.BackendNotConfigured -> {
                    _localState.update {
                        it.copy(
                            isRegistering = false,
                            isLoading = false,
                            registrationError = "Servidor não configurado."
                        )
                    }
                }
                is AuthResult.Error -> {
                    val conflict = result.message.contains("vinculado a outra conta", ignoreCase = true) ||
                        result.message.contains("já está vinculado", ignoreCase = true)
                    _localState.update {
                        it.copy(
                            isRegistering = false,
                            isLoading = false,
                            deviceConflict = conflict || it.deviceConflict,
                            deviceConflictOwner = if (conflict && it.deviceConflictOwner.isBlank()) {
                                "outra conta"
                            } else {
                                it.deviceConflictOwner
                            },
                            licenseNeedsRegistration = if (conflict) false else it.licenseNeedsRegistration,
                            registrationError = if (conflict) null else result.message
                        )
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Reset / desconexão pelo próprio usuário (esqueceu a senha)
    // ---------------------------------------------------------------------

    fun openResetDialog() {
        _localState.update {
            it.copy(
                isResetDialogOpen = true,
                resetLicenseKey = it.licenseKey,
                resetFeedback = null,
                resetIsError = false
            )
        }
    }

    fun closeResetDialog() {
        _localState.update { it.copy(isResetDialogOpen = false) }
    }

    fun onResetLicenseKeyChanged(value: String) {
        _localState.update { it.copy(resetLicenseKey = value, resetFeedback = null) }
    }

    fun submitResetAccess() {
        val snapshot = _localState.value
        if (snapshot.isResettingAccess) return
        if (snapshot.resetLicenseKey.isBlank()) {
            _localState.update {
                it.copy(
                    resetFeedback = "Informe a chave de licença para liberar este aparelho.",
                    resetIsError = true
                )
            }
            return
        }

        viewModelScope.launch {
            _localState.update {
                it.copy(isResettingAccess = true, resetFeedback = null, resetIsError = false)
            }
            authRepository.resetAccessWithLicenseKey(snapshot.resetLicenseKey)
                .onSuccess {
                    runCatching { authRepository.signOut(keepBiometricVault = false) }
                    _localState.update {
                        it.copy(
                            isResettingAccess = false,
                            isResetDialogOpen = false,
                            isLicenseVerified = false,
                            licenseNeedsRegistration = false,
                            isExistingAccountLogin = false,
                            isKeylessLogin = false,
                            verifiedKeyPrefix = "",
                            verifiedDriverUsername = "",
                            verifiedDriverName = "",
                            identifier = "",
                            password = "",
                            licenseKey = "",
                            registrationUsername = "",
                            registrationPassword = "",
                            registrationPasswordConfirm = "",
                            registrationFullName = "",
                            registrationEmail = "",
                            registrationPhone = "",
                            registrationError = null,
                            resetFeedback = null,
                            errorMessage = null,
                            infoMessage =
                                "Aparelho desconectado. Digite a chave novamente para criar um novo acesso."
                        )
                    }
                }
                .onFailure { error ->
                    _localState.update {
                        it.copy(
                            isResettingAccess = false,
                            resetFeedback = error.localizedMessage
                                ?: "Não foi possível resetar o acesso.",
                            resetIsError = true
                        )
                    }
                }
        }
    }

    fun onBiometricAuthSucceeded() {
        viewModelScope.launch {
            _localState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = authRepository.unlockSessionWithBiometrics()) {
                is AuthResult.Success -> {
                    _localState.update { it.copy(isLoading = false, password = "") }
                }
                is AuthResult.Error -> {
                    _localState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
                else -> {
                    _localState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun onBiometricUnavailableOrNotEnabled() {
        val current = uiState.value
        val msg = when {
            current.biometricHardwareStatus == BiometricHardwareStatus.UNAVAILABLE ->
                "Este dispositivo não possui sensor biométrico compatível."
            current.biometricHardwareStatus == BiometricHardwareStatus.NONE_ENROLLED ->
                "Nenhuma digital ou face cadastrada nas configurações do aparelho."
            !current.isBiometricEnabled ->
                "A biometria só pode ser habilitada após um primeiro login bem-sucedido com usuário e senha."
            else -> null
        }
        _localState.update { it.copy(infoMessage = msg) }
    }

    fun onBiometricError(message: String) {
        _localState.update { it.copy(errorMessage = message) }
    }

    fun openServerConfigDialog() {
        _localState.update {
            it.copy(
                isServerConfigOpen = true,
                serverUrlDraft = uiState.value.configuredBaseUrl,
                serverUrlError = null,
                isTestingServer = false,
                serverTestFeedback = null,
                serverTestSuccess = false
            )
        }
    }

    fun closeServerConfigDialog() {
        _localState.update {
            it.copy(
                isServerConfigOpen = false,
                serverUrlError = null,
                isTestingServer = false,
                serverTestFeedback = null
            )
        }
    }

    fun onServerUrlDraftChanged(url: String) {
        _localState.update {
            it.copy(
                serverUrlDraft = url,
                serverUrlError = null,
                serverTestFeedback = null
            )
        }
    }

    fun testServerUrl() {
        val draft = _localState.value.serverUrlDraft.trim()
        if (_localState.value.isTestingServer) return
        viewModelScope.launch {
            _localState.update {
                it.copy(
                    isTestingServer = true,
                    serverUrlError = null,
                    serverTestFeedback = null
                )
            }
            val result = authRepository.testServerConnection(draft)
            _localState.update {
                it.copy(
                    isTestingServer = false,
                    serverTestFeedback = result.message,
                    serverTestSuccess = result.reachable
                )
            }
        }
    }

    fun saveServerUrl() {
        val draft = _localState.value.serverUrlDraft.trim()
        if (draft.isNotEmpty() && !draft.startsWith("https://", ignoreCase = true)) {
            _localState.update {
                it.copy(serverUrlError = "Apenas URLs HTTPS são aceitas por segurança (ex: ngrok ou Cloudflare Tunnel).")
            }
            return
        }
        viewModelScope.launch {
            runCatching { authRepository.setConfiguredHttpsBaseUrl(draft) }
                .onSuccess {
                    _localState.update {
                        it.copy(
                            isServerConfigOpen = false,
                            serverUrlError = null,
                            serverTestFeedback = null,
                            infoMessage = if (draft.isEmpty()) {
                                "Configuração do servidor limpa."
                            } else {
                                "Servidor HTTPS / túnel configurado com sucesso."
                            }
                        )
                    }
                    viewModelScope.launch { refreshServerHealth() }
                }
                .onFailure { err ->
                    _localState.update {
                        it.copy(serverUrlError = err.localizedMessage ?: "URL inválida.")
                    }
                }
        }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val biometricAuthHelper: BiometricAuthHelper,
        private val onSessionReady: suspend (driverId: String) -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LoginViewModel(authRepository, biometricAuthHelper, onSessionReady) as T
        }
    }
}
