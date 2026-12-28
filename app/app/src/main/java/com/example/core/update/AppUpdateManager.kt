package com.example.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.core.network.HttpsClientFactory
import com.example.core.security.SecureSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class AppReleaseInfo(
    val version: Int,
    val versionName: String = "",
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val changelog: String,
    val forceUpdate: Boolean,
    val downloadUrl: String
)

sealed interface AppUpdateStatus {
    data object UpToDate : AppUpdateStatus
    data class Available(val info: AppReleaseInfo) : AppUpdateStatus
    data class Error(val message: String) : AppUpdateStatus
}

/** Resultado de abrir o instalador do Android, sem confundir permissão com falha. */
sealed interface AppInstallResult {
    data object Started : AppInstallResult
    data object PermissionRequired : AppInstallResult
    data class Failed(val message: String) : AppInstallResult
}

/**
 * Auto-atualizacao do app usando a release OTA publicada no painel.
 * - consulta GET /api/v1/app/latest
 * - baixa o APK por HTTPS (mesmo cliente/token do backend)
 * - valida SHA-256 (quando informado) e abre o instalador do Android
 */
class AppUpdateManager(
    private val context: Context,
    private val sessionStore: SecureSessionStore,
    private val httpsClientFactory: HttpsClientFactory,
    private val refreshBaseUrl: suspend () -> Unit = {}
) {
    private val _downloadProgress = MutableStateFlow(0)
    private val _updateStatus = MutableStateFlow<AppUpdateStatus?>(null)

    /** Último resultado conhecido, compartilhado por banner, card e notificação. */
    val updateStatus: StateFlow<AppUpdateStatus?> = _updateStatus.asStateFlow()

    @Volatile private var lastCheckAtMillis: Long = 0L

    /** Progresso do download em porcentagem (0..100). */
    val downloadProgress: StateFlow<Int> = _downloadProgress.asStateFlow()

    fun installedVersionCode(): Int = BuildConfig.VERSION_CODE

    fun installedVersionName(): String = BuildConfig.VERSION_NAME

    suspend fun checkForUpdate(force: Boolean = false): AppUpdateStatus {
        val now = System.currentTimeMillis()
        val cached = _updateStatus.value
        if (cached != null && !AppUpdatePolicy.shouldRecheck(lastCheckAtMillis, now, force)) {
            return cached
        }
        val status = fetchUpdateStatus()
        lastCheckAtMillis = System.currentTimeMillis()
        _updateStatus.value = status
        return status
    }

    /** Para prints/testes: semeia o estado compartilhado sem rede. */
    internal fun seedStatusForTest(status: AppUpdateStatus?) {
        _updateStatus.value = status
        lastCheckAtMillis = System.currentTimeMillis()
    }

    private suspend fun fetchUpdateStatus(): AppUpdateStatus = withContext(Dispatchers.IO) {
        // Dev consulta o canal DEV do painel; prod, o canal dos motoristas,
        // com a mesma frequência e o mesmo aviso (paridade DEV = final).
        var baseUrl = sessionStore.getConfiguredHttpsBaseUrl().trim()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            // Endereço velho/ausente: tenta redescobrir antes de desistir.
            runCatching { refreshBaseUrl() }
            baseUrl = sessionStore.getConfiguredHttpsBaseUrl().trim()
        }
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return@withContext AppUpdateStatus.Error(
                "Servidor não configurado neste aparelho; atualização indisponível."
            )
        }

        try {
            val api = httpsClientFactory.createService(baseUrl)
            val response = if (BuildConfig.DEV_BUILD) api.getLatestDevRelease() else api.getLatestRelease()
            if (!response.isSuccessful) {
                return@withContext AppUpdateStatus.Error(
                    if (response.code() == 404) {
                        if (BuildConfig.DEV_BUILD) {
                            "Nenhuma versão DEV publicada no painel ainda."
                        } else {
                            "Nenhuma versão publicada no painel ainda."
                        }
                    } else {
                        "Falha ao verificar atualização (HTTP ${response.code()}). Toque em Verificar atualização para tentar de novo."
                    }
                )
            }
            val dto = response.body()
                ?: return@withContext AppUpdateStatus.Error("Resposta vazia do servidor.")
            if (!AppUpdatePolicy.isNewer(dto.version, BuildConfig.VERSION_CODE)) {
                return@withContext AppUpdateStatus.UpToDate
            }

            AppUpdateStatus.Available(
                AppReleaseInfo(
                    version = dto.version,
                    versionName = dto.versionName,
                    fileName = dto.fileName,
                    sizeBytes = dto.sizeBytes,
                    sha256 = dto.sha256,
                    changelog = dto.changelog,
                    forceUpdate = dto.forceUpdate,
                    downloadUrl = AppUpdatePolicy.resolveDownloadUrl(
                        dto.downloadUrl, BuildConfig.DEV_BUILD
                    )
                )
            )
        } catch (e: Exception) {
            AppUpdateStatus.Error(
                "Não foi possível verificar a atualização. Confira a internet e toque em Verificar atualização."
            )
        }
    }

    suspend fun download(info: AppReleaseInfo): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { it.delete() }

            val safeName = info.fileName
                .ifBlank { "RodaPro-${info.version}.apk" }
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
            val dest = File(updatesDir, safeName)

            _downloadProgress.value = 0
            httpsClientFactory.downloadFile(
                baseUrl = baseUrl,
                pathOrUrl = AppUpdatePolicy.resolveDownloadUrl(info.downloadUrl, BuildConfig.DEV_BUILD),
                dest = dest
            ) { read, total ->
                if (total > 0) {
                    _downloadProgress.value =
                        ((read * 100) / total).toInt().coerceIn(0, 100)
                }
            }

            if (info.sha256.isNotBlank()) {
                val digest = MessageDigest.getInstance("SHA-256").digest(dest.readBytes())
                val hex = digest.joinToString("") { "%02x".format(it) }
                require(hex.equals(info.sha256, ignoreCase = true)) {
                    "Arquivo baixado está corrompido (SHA-256 não confere)."
                }
            }

            _downloadProgress.value = 100
            dest
        }.also { result ->
            if (result.isFailure) _downloadProgress.value = 0
        }
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun install(file: File): AppInstallResult {
        if (!file.exists() || file.length() <= 0L) {
            return AppInstallResult.Failed("O APK baixado não existe mais. Baixe novamente.")
        }
        if (!canInstallPackages()) return AppInstallResult.PermissionRequired
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AppInstallResult.Started
        }.getOrElse { err ->
            AppInstallResult.Failed(
                err.localizedMessage ?: "Não foi possível abrir o instalador do Android."
            )
        }
    }
}
