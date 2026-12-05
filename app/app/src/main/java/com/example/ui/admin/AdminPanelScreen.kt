package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.network.AdminDriverAccountDto
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.ServerConnectivityBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AdminPanelScreen(
    uiState: AdminUiState,
    onRetryConnection: () -> Unit,
    onCreateDriver: (String, String, String, String, String, String) -> Unit,
    onPublishMural: (String, String, String) -> Unit,
    onSaveServerUrl: (String) -> Unit,
    onSignOut: () -> Unit,
    onClearFeedback: () -> Unit,
    onToggleGlobalCapture: (Boolean) -> Unit = {},
    onToggleDriverCapture: (String, Boolean) -> Unit = { _, _ -> }
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateDriverDialog by remember { mutableStateOf(false) }
    var showPublishMuralDialog by remember { mutableStateOf(false) }
    var showServerUrlDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    Scaffold(
        containerColor = MidnightBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MidnightBg)
                .testTag("admin_panel_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cabeçalho Exclusivo ADM
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = RodaPurpleSubtle,
                            border = BorderStroke(1.dp, RodaPurple),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = RodaYellow,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Painel ADM",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary
                                )
                                StatusPill(
                                    text = "ISOLADO",
                                    dotColor = RodaYellow,
                                    containerColor = RodaPurpleSubtle,
                                    textColor = RodaYellow
                                )
                            }
                            Text(
                                text = uiState.adminProfile?.email ?: "admin@rodanorte.dev",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onRetryConnection,
                            modifier = Modifier.testTag("admin_refresh_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Atualizar painel ADM", tint = RodaYellow)
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("admin_logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sair do Painel ADM", tint = AlertRed)
                        }
                    }
                }
            }

            // Banner de conectividade com o servidor / nova base de dados
            item {
                ServerConnectivityBanner(
                    state = uiState.serverConnectivity,
                    onRetry = onRetryConnection,
                    onConfigureClick = { showServerUrlDialog = true }
                )
            }

            // Aviso de arquitetura limpa e isolada
            item {
                RodaNorteCard(borderColor = RodaPurpleBorder) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Sessão Administrativa Separada",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Base ativa: ${uiState.databaseMode}. Cada motorista possui chave de isolamento própria (driverId) — o painel ADM gerencia contas e avisos sem cruzar corridas ou ganhos entre motoristas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Controle ADM exclusivo da Captura de Prints (sempre ativa no app do motorista)
            item {
                val captureOn = uiState.screenCaptureAuthorized
                RodaNorteCard(
                    modifier = Modifier.testTag("admin_capture_policy_card"),
                    borderColor = if (captureOn) ProfitGreen.copy(alpha = 0.65f) else AlertRed.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Captura de Prints & Leitor",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                StatusPill(
                                    text = if (captureOn) "SEMPRE ATIVA" else "BLOQUEADA",
                                    dotColor = if (captureOn) ProfitGreen else AlertRed,
                                    containerColor = if (captureOn) ProfitGreenContainer else Color(0x33FF4757),
                                    textColor = if (captureOn) ProfitGreen else AlertRed
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Decisão exclusiva do Painel ADM: quando autorizada, a leitura automática permanece sempre ativa para o motorista.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = captureOn,
                            onCheckedChange = onToggleGlobalCapture,
                            modifier = Modifier.testTag("admin_capture_policy_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MidnightBg,
                                checkedTrackColor = ProfitGreen,
                                uncheckedTrackColor = Color(0xFF2B2F4A)
                            )
                        )
                    }
                }
            }

            // Indicadores macro do servidor
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminMetricTile(
                        label = "Motoristas",
                        value = "${uiState.totalDrivers}",
                        sub = "${uiState.activeDrivers} ativos",
                        accent = RodaYellow,
                        modifier = Modifier.weight(1f)
                    )
                    AdminMetricTile(
                        label = "Corridas Sync",
                        value = "${uiState.totalRidesSynced}",
                        sub = "${uiState.totalJourneysSynced} jornadas",
                        accent = ProfitGreen,
                        modifier = Modifier.weight(1f)
                    )
                    AdminMetricTile(
                        label = "Mural",
                        value = "${uiState.totalMuralPosts}",
                        sub = "avisos",
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Ações administrativas principais
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showCreateDriverDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("admin_create_driver_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Novo Motorista", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = { showPublishMuralDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("admin_publish_mural_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RodaPurpleBorder)
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aviso Mural", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showServerUrlDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_config_server_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    Icon(Icons.Filled.Dns, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.configuredHttpsUrl.isBlank()) {
                            "Configurar URL HTTPS da Nova Base / Túnel"
                        } else {
                            "Alterar Servidor HTTPS (${uiState.serverConnectivity.hostLabel})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Lista de Motoristas provisionados
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Group, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Motoristas Cadastrados",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                    if (uiState.isLoadingOverview) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = RodaYellow, strokeWidth = 2.dp)
                    }
                }
            }

            if (uiState.drivers.isEmpty()) {
                item {
                    RodaNorteCard {
                        Text(
                            text = "Nenhum motorista listado do servidor ainda.",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Conecte sua API local via túnel HTTPS e toque em \"Novo Motorista\" para provisionar contas com acesso isolado por motorista.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            } else {
                items(uiState.drivers, key = { it.id }) { driver ->
                    AdminDriverAccountCard(
                        driver = driver,
                        onToggleCapture = { authorized -> onToggleDriverCapture(driver.id, authorized) }
                    )
                }
            }
        }
    }

    if (showCreateDriverDialog) {
        CreateDriverDialog(
            isSubmitting = uiState.isSubmittingAction,
            onConfirm = { name, user, email, pass, city, plan ->
                showCreateDriverDialog = false
                onCreateDriver(name, user, email, pass, city, plan)
            },
            onDismiss = { showCreateDriverDialog = false }
        )
    }

    if (showPublishMuralDialog) {
        PublishMuralDialog(
            isSubmitting = uiState.isSubmittingAction,
            onConfirm = { title, content, priority ->
                showPublishMuralDialog = false
                onPublishMural(title, content, priority)
            },
            onDismiss = { showPublishMuralDialog = false }
        )
    }

    if (showServerUrlDialog) {
        AdminServerUrlDialog(
            currentUrl = uiState.configuredHttpsUrl,
            onSave = { url ->
                showServerUrlDialog = false
                onSaveServerUrl(url)
            },
            onDismiss = { showServerUrlDialog = false }
        )
    }
}

@Composable
private fun AdminMetricTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = accent
            )
            Text(sub, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun AdminDriverAccountCard(
    driver: AdminDriverAccountDto,
    onToggleCapture: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = driver.fullName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "${driver.email} • @${driver.username}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                StatusPill(
                    text = driver.subscriptionStatus,
                    dotColor = ProfitGreen,
                    containerColor = ProfitGreenContainer,
                    textColor = ProfitGreen
                )
            }
            HorizontalDivider(color = BorderNavy)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Cidade: ${driver.city}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(
                    "ID isolado: ${driver.id} • ${driver.ridesCount} corridas",
                    style = MaterialTheme.typography.labelSmall,
                    color = RodaYellow
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (driver.screenCaptureAuthorized) {
                        "Captura de prints: Liberada (ADM)"
                    } else {
                        "Captura de prints: Bloqueada (ADM)"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (driver.screenCaptureAuthorized) ProfitGreen else AlertRed
                )
                Switch(
                    checked = driver.screenCaptureAuthorized,
                    onCheckedChange = onToggleCapture,
                    modifier = Modifier.testTag("admin_driver_capture_switch_${driver.id}"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MidnightBg,
                        checkedTrackColor = ProfitGreen
                    )
                )
            }
        }
    }
}

@Composable
private fun CreateDriverDialog(
    isSubmitting: Boolean,
    onConfirm: (String, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Ji-Paraná - RO") }
    var plan by remember { mutableStateOf("Pro") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Cadastrar Motorista (Base Isolada)", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Nome completo") },
                    singleLine = true,
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("admin_driver_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("E-mail de acesso") },
                    singleLine = true,
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("admin_driver_email_input")
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Usuário (opcional)") },
                    singleLine = true,
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Senha inicial (mín. 4 caracteres)") },
                    singleLine = true,
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("admin_driver_password_input")
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("Cidade / Região foco") },
                    singleLine = true,
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = plan,
                    onValueChange = { plan = it },
                    label = { Text("Plano") },
                    singleLine = true,
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(fullName, username, email, password, city, plan) },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
            ) {
                Text("Criar Conta")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun PublishMuralDialog(
    isSubmitting: Boolean,
    onConfirm: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("ALTA") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Publicar Aviso no Mural", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título do comunicado") },
                    singleLine = true,
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Mensagem para os motoristas") },
                    minLines = 3,
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("NORMAL", "ALTA").forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, content, priority) },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
            ) {
                Text("Publicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun AdminServerUrlDialog(
    currentUrl: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(currentUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Servidor HTTPS / Nova Base ADM", color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("URL HTTPS do túnel ou API") },
                placeholder = { Text("https://seu-tunel.trycloudflare.com/", color = TextMuted) },
                singleLine = true,
                colors = adminFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun adminFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = RodaYellow,
    unfocusedLabelColor = TextSecondary
)
