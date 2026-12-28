package com.example.ui.update

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.RodaNorteApp
import com.example.core.update.AppInstallResult
import com.example.core.update.AppReleaseInfo
import com.example.core.update.AppUpdateManager
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaNorteTheme
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

/**
 * Tela de atualização disparada pela notificação. Baixa o APK pelo backend do
 * próprio app, valida SHA-256 e abre o instalador do Android.
 */
class UpdateActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val info = readInfo(intent)
        val manager = (application as? RodaNorteApp)?.container?.appUpdateManager
        if (info == null || manager == null || info.version <= manager.installedVersionCode()) {
            finish()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            RodaNorteTheme {
                UpdateScreen(info = info, manager = manager, onClose = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Tela do próprio app: a bolha flutuante não anexa por cima da
        // atualização (mesmo sinal da MainActivity).
        setOwnAppInForeground(true)
    }

    override fun onPause() {
        setOwnAppInForeground(false)
        super.onPause()
    }

    private fun setOwnAppInForeground(foreground: Boolean) {
        runCatching {
            (application as? RodaNorteApp)?.container?.robotRuntimeController
                ?.setOwnAppInForeground(foreground)
        }
    }

    companion object {
        private const val EXTRA_VERSION = "update_version"
        private const val EXTRA_FILE_NAME = "update_file_name"
        private const val EXTRA_SIZE = "update_size"
        private const val EXTRA_SHA = "update_sha"
        private const val EXTRA_CHANGELOG = "update_changelog"
        private const val EXTRA_FORCE = "update_force"
        private const val EXTRA_URL = "update_url"

        fun intent(context: Context, info: AppReleaseInfo): Intent =
            Intent(context, UpdateActivity::class.java).apply {
                putExtra(EXTRA_VERSION, info.version)
                putExtra(EXTRA_FILE_NAME, info.fileName)
                putExtra(EXTRA_SIZE, info.sizeBytes)
                putExtra(EXTRA_SHA, info.sha256)
                putExtra(EXTRA_CHANGELOG, info.changelog)
                putExtra(EXTRA_FORCE, info.forceUpdate)
                putExtra(EXTRA_URL, info.downloadUrl)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        private fun readInfo(intent: Intent?): AppReleaseInfo? {
            val data = intent ?: return null
            val version = data.getIntExtra(EXTRA_VERSION, 0)
            if (version <= 0) return null
            return AppReleaseInfo(
                version = version,
                fileName = data.getStringExtra(EXTRA_FILE_NAME).orEmpty(),
                sizeBytes = data.getLongExtra(EXTRA_SIZE, 0L),
                sha256 = data.getStringExtra(EXTRA_SHA).orEmpty(),
                changelog = data.getStringExtra(EXTRA_CHANGELOG).orEmpty(),
                forceUpdate = data.getBooleanExtra(EXTRA_FORCE, false),
                downloadUrl = data.getStringExtra(EXTRA_URL).orEmpty()
            )
        }
    }
}

@Composable
private fun UpdateScreen(
    info: AppReleaseInfo,
    manager: AppUpdateManager,
    onClose: () -> Unit
) {
    val progress by manager.downloadProgress.collectAsStateWithLifecycle()
    var status by remember { mutableStateOf("Preparando atualização...") }
    var error by remember { mutableStateOf<String?>(null) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var permissionNeeded by remember { mutableStateOf(false) }

    LaunchedEffect(info.version) {
        status = "Baixando versão ${info.version}..."
        manager.download(info).onSuccess { file ->
            downloadedFile = file
            status = "Download concluído. Abrindo instalador..."
            when (val result = manager.install(file)) {
                AppInstallResult.Started -> {
                    status = "Instalador aberto. Siga as instruções do Android."
                }
                AppInstallResult.PermissionRequired -> {
                    permissionNeeded = true
                    status = "Permita instalar apps desconhecidos para concluir."
                }
                is AppInstallResult.Failed -> {
                    error = result.message
                    status = "Atualização não concluída."
                }
            }
        }.onFailure { err ->
            error = err.message ?: "Falha ao baixar a atualização."
            status = "Atualização não concluída."
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MidnightBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Atualização do RodaNorte",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Versão ${info.version}",
                style = MaterialTheme.typography.titleMedium,
                color = RodaYellow
            )
            if (info.changelog.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = info.changelog,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(20.dp))
            if (error == null) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = ProfitGreen,
                    trackColor = CardNavy
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "$progress%",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
                Spacer(Modifier.height(12.dp))
            }
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = if (error == null) TextPrimary else AlertRed,
                textAlign = TextAlign.Center
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = AlertRed,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(20.dp))
            if (permissionNeeded) {
                Button(
                    onClick = { manager.openInstallPermissionSettings() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RodaYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Text("Abrir permissão para instalar")
                }
                Spacer(Modifier.height(10.dp))
            }
            downloadedFile?.let { file ->
                Button(
                    onClick = {
                        when (val result = manager.install(file)) {
                            AppInstallResult.Started -> {
                                error = null
                                permissionNeeded = false
                                status = "Instalador aberto. Siga as instruções do Android."
                            }
                            AppInstallResult.PermissionRequired -> {
                                permissionNeeded = true
                                status = "Permita instalar apps desconhecidos para concluir."
                            }
                            is AppInstallResult.Failed -> {
                                error = result.message
                                status = "Atualização não concluída."
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ProfitGreen,
                        contentColor = MidnightBg
                    )
                ) {
                    Text("Instalar agora")
                }
                Spacer(Modifier.height(10.dp))
            }
            TextButton(onClick = onClose) {
                Text("Fechar", color = TextSecondary)
            }
        }
    }
}
