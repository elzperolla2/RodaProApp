package com.example.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.update.AppInstallResult
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateStatus
import com.example.ui.components.RodaNorteCard
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AppUpdateSettingsCard(manager: AppUpdateManager) {
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var checking by remember { mutableStateOf(true) }
    // Estado compartilhado: se a checagem em segundo plano já achou versão
    // nova, o card mostra na hora, sem esperar nova consulta.
    val sharedStatus by manager.updateStatus.collectAsStateWithLifecycle()
    var status by remember { mutableStateOf<AppUpdateStatus?>(null) }
    val effectiveStatus = status ?: sharedStatus
    var downloading by remember { mutableStateOf(false) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var permissionTick by remember { mutableStateOf(0) }

    val progress by manager.downloadProgress.collectAsStateWithLifecycle()
    val canInstall = remember(permissionTick) { manager.canInstallPackages() }

    fun checkNow(force: Boolean = false) {
        if (checking || downloading) return
        scope.launch {
            checking = true
            actionError = null
            downloadedFile = null
            status = manager.checkForUpdate(force = force)
            checking = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionTick++
                // Voltar para a tela/app recheca (antes só relia a permissão,
                // e a atualização publicada com a tela aberta não aparecia).
                checkNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        checking = true
        status = manager.checkForUpdate()
        checking = false
    }

    RodaNorteCard(modifier = Modifier.testTag("settings_update_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = RodaYellow
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Atualizações do App",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Versão instalada: v${manager.installedVersionName()} (${manager.installedVersionCode()})",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            checking -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = RodaYellow,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Verificando atualização...", color = TextSecondary)
                }
            }

            effectiveStatus is AppUpdateStatus.UpToDate -> {
                Text(
                    "Você está na versão mais recente. ✅",
                    color = ProfitGreen,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            effectiveStatus is AppUpdateStatus.Error -> {
                Text(
                    (effectiveStatus as AppUpdateStatus.Error).message,
                    color = AlertRed,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            effectiveStatus is AppUpdateStatus.Available -> {
                val info = (effectiveStatus as AppUpdateStatus.Available).info
                Text(
                    "Nova versão ${info.versionName.ifBlank { info.version.toString() }} (${info.version}) disponível",
                    color = RodaYellow,
                    style = MaterialTheme.typography.titleSmall
                )
                if (info.changelog.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        info.changelog,
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Tamanho: ${formatApkSize(info.sizeBytes)}" +
                        if (info.forceUpdate) " · atualização obrigatória" else "",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )

                if (downloading) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = RodaYellow,
                        trackColor = MidnightBg
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Baixando... $progress%",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!canInstall) {
                    Text(
                        "Permita \"Instalar apps desconhecidos\" para o RodaNorte concluir a atualização.",
                        color = AlertAmber,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { manager.openInstallPermissionSettings() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Abrir permissão de instalação", color = TextPrimary)
                    }
                } else if (downloadedFile != null) {
                    Button(
                        onClick = {
                            val file = downloadedFile
                            if (file != null) {
                                when (val result = manager.install(file)) {
                                    AppInstallResult.Started -> actionError = null
                                    AppInstallResult.PermissionRequired -> {
                                        manager.openInstallPermissionSettings()
                                        actionError =
                                            "Autorize a instalação e toque novamente em Instalar."
                                    }
                                    is AppInstallResult.Failed -> actionError = result.message
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RodaYellow,
                            contentColor = MidnightBg
                        )
                    ) {
                        Text("Instalar atualização")
                    }
                } else {
                    Button(
                        onClick = {
                            if (downloading) return@Button
                            scope.launch {
                                if (!manager.canInstallPackages()) {
                                    manager.openInstallPermissionSettings()
                                    actionError =
                                        "Autorize a instalação e toque novamente em Baixar."
                                    return@launch
                                }
                                actionError = null
                                downloading = true
                                val result = manager.download(info)
                                downloading = false
                                result
                                    .onSuccess { file ->
                                        downloadedFile = file
                                        when (val result = manager.install(file)) {
                                            AppInstallResult.Started -> actionError = null
                                            AppInstallResult.PermissionRequired -> {
                                                manager.openInstallPermissionSettings()
                                                actionError =
                                                    "APK baixado. Autorize a instalação e toque em Instalar atualização."
                                            }
                                            is AppInstallResult.Failed -> actionError = result.message
                                        }
                                    }
                                    .onFailure { err ->
                                        actionError = err.localizedMessage
                                            ?: "Falha ao baixar a atualização."
                                    }
                            }
                        },
                        enabled = !downloading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RodaYellow,
                            contentColor = MidnightBg
                        )
                    ) {
                        Text(if (downloading) "Baixando..." else "Baixar e instalar")
                    }
                }
            }
        }

        actionError?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(message, color = AlertRed, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = { checkNow(force = true) },
                enabled = !checking && !downloading
            ) {
                Text("Verificar atualização", color = RodaYellow)
            }
        }
    }
}

private fun formatApkSize(bytes: Long): String {
    if (bytes <= 0) return "tamanho desconhecido"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(java.util.Locale.US, "%.1f MB", mb)
}
