package com.example.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.network.AdminCreateDriverRequestDto
import com.example.core.network.AdminDriverAccountDto
import com.example.core.security.DriverProfile
import com.example.data.local.OverlayRobotConfigStore
import com.example.data.repository.AuthRepository
import com.example.ui.components.ApiConnectivityStatus
import com.example.ui.components.ServerConnectivityUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URI

data class AdminUiState(
    val adminProfile: DriverProfile? = null,
    val configuredHttpsUrl: String = "",
    val isOnline: Boolean = true,
    val serverConnectivity: ServerConnectivityUiState = ServerConnectivityUiState(),
    val isLoadingOverview: Boolean = false,
    val totalDrivers: Int = 0,
    val activeDrivers: Int = 0,
    val totalRidesSynced: Int = 0,
    val totalJourneysSynced: Int = 0,
    val totalMuralPosts: Int = 0,
    val databaseMode: String = "Servidor Local / Nova Base",
    val screenCaptureAuthorized: Boolean = true,
    val drivers: List<AdminDriverAccountDto> = emptyList(),
    val isSubmittingAction: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false
)

class AdminViewModel(
    private val authRepository: AuthRepository,
    private val overlayRobotConfigStore: OverlayRobotConfigStore? = null
) : ViewModel() {

    private val _local = MutableStateFlow(AdminUiState())

    private val captureAuthorizedFlow = overlayRobotConfigStore?.configFlow
        ?.map { it.adminScreenCaptureAuthorized }
        ?: flowOf(true)

    val uiState: StateFlow<AdminUiState> = combine(
        _local,
        authRepository.activeSessionFlow,
        authRepository.configuredHttpsBaseUrlFlow,
        authRepository.isOnlineFlow,
        captureAuthorizedFlow
    ) { local, session, url, online, captureAuthorized ->
        local.copy(
            adminProfile = session?.driver,
            configuredHttpsUrl = url,
            isOnline = online,
            screenCaptureAuthorized = if (overlayRobotConfigStore != null) captureAuthorized else local.screenCaptureAuthorized
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AdminUiState()
    )

    init {
        viewModelScope.launch {
            combine(
                authRepository.configuredHttpsBaseUrlFlow,
                authRepository.isOnlineFlow
            ) { url, online -> url.trim() to online }
                .distinctUntilChanged()
                .collect { (url, online) ->
                    checkServerAndLoadOverview(url, online)
                }
        }
    }

    fun retryConnectionAndRefresh() {
        viewModelScope.launch {
            val url = authRepository.configuredHttpsBaseUrlFlow.first().trim()
            val online = authRepository.isOnlineFlow.first()
            checkServerAndLoadOverview(url, online)
        }
    }

    private suspend fun checkServerAndLoadOverview(baseUrl: String, hasNetwork: Boolean) {
        if (baseUrl.isBlank()) {
            _local.update {
                it.copy(
                    serverConnectivity = ServerConnectivityUiState(
                        status = ApiConnectivityStatus.NOT_CONFIGURED,
                        detailMessage = "Informe a URL HTTPS do túnel para conectar o Painel ADM à sua nova base."
                    ),
                    isLoadingOverview = false
                )
            }
            return
        }
        val host = runCatching { URI(baseUrl).host.orEmpty() }.getOrDefault("").ifBlank { baseUrl }
        if (!hasNetwork) {
            _local.update {
                it.copy(
                    serverConnectivity = ServerConnectivityUiState(
                        status = ApiConnectivityStatus.OFFLINE,
                        serverUrl = baseUrl,
                        hostLabel = host,
                        detailMessage = "Sem internet no aparelho."
                    ),
                    isLoadingOverview = false
                )
            }
            return
        }

        _local.update {
            it.copy(
                serverConnectivity = ServerConnectivityUiState(
                    status = ApiConnectivityStatus.CHECKING,
                    serverUrl = baseUrl,
                    hostLabel = host,
                    detailMessage = "Verificando $host..."
                ),
                isLoadingOverview = true
            )
        }

        val ping = authRepository.testServerConnection(baseUrl)
        _local.update {
            it.copy(
                serverConnectivity = ServerConnectivityUiState(
                    status = if (ping.reachable) ApiConnectivityStatus.ONLINE else ApiConnectivityStatus.OFFLINE,
                    serverUrl = baseUrl,
                    hostLabel = host,
                    latencyMs = ping.latencyMs.takeIf { ping.reachable },
                    detailMessage = ping.message
                )
            )
        }

        if (!ping.reachable) {
            _local.update { it.copy(isLoadingOverview = false) }
            return
        }

        authRepository.fetchAdminOverview()
            .onSuccess { overview ->
                overlayRobotConfigStore?.update { curr ->
                    curr.copy(adminScreenCaptureAuthorized = overview.globalScreenCaptureEnabled)
                }
                _local.update {
                    it.copy(
                        isLoadingOverview = false,
                        totalDrivers = overview.totalDrivers,
                        activeDrivers = overview.activeDrivers,
                        totalRidesSynced = overview.totalRidesSynced,
                        totalJourneysSynced = overview.totalJourneysSynced,
                        totalMuralPosts = overview.totalMuralPosts,
                        databaseMode = overview.databaseMode,
                        screenCaptureAuthorized = overview.globalScreenCaptureEnabled,
                        drivers = overview.drivers
                    )
                }
            }
            .onFailure { err ->
                _local.update {
                    it.copy(
                        isLoadingOverview = false,
                        feedbackMessage = err.localizedMessage ?: "Erro ao carregar resumo ADM.",
                        feedbackIsError = true
                    )
                }
            }
    }

    fun toggleGlobalScreenCapture(authorized: Boolean) {
        viewModelScope.launch {
            val previousDrivers = _local.value.drivers
            val previousAuthorized = _local.value.screenCaptureAuthorized
            overlayRobotConfigStore?.update { curr ->
                curr.copy(adminScreenCaptureAuthorized = authorized)
            }
            _local.update { curr ->
                curr.copy(
                    screenCaptureAuthorized = authorized,
                    drivers = curr.drivers.map { d -> d.copy(screenCaptureAuthorized = authorized) }
                )
            }
            authRepository.updateAdminCapturePolicy(driverId = null, authorized = authorized)
                .onSuccess { msg ->
                    _local.update { it.copy(feedbackMessage = msg, feedbackIsError = false) }
                }
                .onFailure { err ->
                    // Reverte o estado otimista: nada foi confirmado pelo servidor.
                    overlayRobotConfigStore?.update { curr ->
                        curr.copy(adminScreenCaptureAuthorized = previousAuthorized)
                    }
                    _local.update {
                        it.copy(
                            screenCaptureAuthorized = previousAuthorized,
                            drivers = previousDrivers,
                            feedbackMessage = "Política de captura NÃO foi aplicada: " +
                                (err.localizedMessage ?: "falha de rede ou servidor."),
                            feedbackIsError = true
                        )
                    }
                }
        }
    }

    fun toggleDriverScreenCapture(driverId: String, authorized: Boolean) {
        viewModelScope.launch {
            val activeDriverId = authRepository.activeSessionFlow.first()?.driver?.id
            val isActiveDriver = activeDriverId == driverId
            val previousDrivers = _local.value.drivers
            val previousAuthorized = _local.value.screenCaptureAuthorized
            if (isActiveDriver) {
                overlayRobotConfigStore?.update { curr ->
                    curr.copy(adminScreenCaptureAuthorized = authorized)
                }
            }
            _local.update { curr ->
                curr.copy(
                    drivers = curr.drivers.map { d ->
                        if (d.id == driverId) d.copy(screenCaptureAuthorized = authorized) else d
                    }
                )
            }
            authRepository.updateAdminCapturePolicy(driverId = driverId, authorized = authorized)
                .onSuccess { msg ->
                    _local.update { it.copy(feedbackMessage = msg, feedbackIsError = false) }
                }
                .onFailure { err ->
                    if (isActiveDriver) {
                        overlayRobotConfigStore?.update { curr ->
                            curr.copy(adminScreenCaptureAuthorized = previousAuthorized)
                        }
                    }
                    _local.update {
                        it.copy(
                            drivers = previousDrivers,
                            feedbackMessage = "Política de captura do motorista NÃO foi aplicada: " +
                                (err.localizedMessage ?: "falha de rede ou servidor."),
                            feedbackIsError = true
                        )
                    }
                }
        }
    }

    fun createDriver(
        fullName: String,
        username: String,
        email: String,
        password: String,
        city: String,
        plan: String
    ) {
        if (fullName.isBlank() || email.isBlank() || password.length < 4) {
            _local.update {
                it.copy(
                    feedbackMessage = "Preencha nome, e-mail e senha (mín. 4 caracteres).",
                    feedbackIsError = true
                )
            }
            return
        }
        viewModelScope.launch {
            _local.update { it.copy(isSubmittingAction = true) }
            authRepository.createDriverAccount(
                AdminCreateDriverRequestDto(
                    fullName = fullName.trim(),
                    username = username.trim().ifBlank { email.substringBefore("@").trim() },
                    email = email.trim(),
                    password = password,
                    city = city.trim().ifBlank { "Ji-Paraná - RO" },
                    subscriptionPlan = plan.trim().ifBlank { "Pro" }
                )
            ).onSuccess { created ->
                _local.update {
                    it.copy(
                        isSubmittingAction = false,
                        drivers = listOf(created) + it.drivers.filterNot { d -> d.id == created.id },
                        totalDrivers = it.totalDrivers + 1,
                        activeDrivers = it.activeDrivers + 1,
                        feedbackMessage = "Motorista ${created.fullName} criado com base isolada (${created.id}).",
                        feedbackIsError = false
                    )
                }
            }.onFailure { err ->
                _local.update {
                    it.copy(
                        isSubmittingAction = false,
                        feedbackMessage = err.localizedMessage ?: "Falha ao cadastrar motorista.",
                        feedbackIsError = true
                    )
                }
            }
        }
    }

    fun publishMural(title: String, content: String, priority: String) {
        if (title.isBlank() || content.isBlank()) {
            _local.update {
                it.copy(
                    feedbackMessage = "Informe título e conteúdo do comunicado.",
                    feedbackIsError = true
                )
            }
            return
        }
        viewModelScope.launch {
            _local.update { it.copy(isSubmittingAction = true) }
            authRepository.publishAdminMuralPost(title, content, priority)
                .onSuccess { msg ->
                    _local.update {
                        it.copy(
                            isSubmittingAction = false,
                            totalMuralPosts = it.totalMuralPosts + 1,
                            feedbackMessage = msg,
                            feedbackIsError = false
                        )
                    }
                }
                .onFailure { err ->
                    _local.update {
                        it.copy(
                            isSubmittingAction = false,
                            feedbackMessage = err.localizedMessage ?: "Erro ao publicar comunicado.",
                            feedbackIsError = true
                        )
                    }
                }
        }
    }

    fun saveServerUrl(url: String) {
        viewModelScope.launch {
            runCatching { authRepository.setConfiguredHttpsBaseUrl(url) }
                .onSuccess {
                    _local.update {
                        it.copy(
                            feedbackMessage = "URL HTTPS do servidor ADM atualizada.",
                            feedbackIsError = false
                        )
                    }
                }
                .onFailure { err ->
                    _local.update {
                        it.copy(
                            feedbackMessage = err.localizedMessage ?: "URL inválida (use https://).",
                            feedbackIsError = true
                        )
                    }
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun clearFeedback() {
        _local.update { it.copy(feedbackMessage = null) }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val overlayRobotConfigStore: OverlayRobotConfigStore? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdminViewModel(authRepository, overlayRobotConfigStore) as T
        }
    }
}
