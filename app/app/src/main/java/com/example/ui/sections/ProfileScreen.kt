package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.update.AppUpdateManager
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Grupo 7 · Minha conta e aplicativo (Fases D+E): funde o Perfil antigo,
 * "Licença e conexão" e "Atualizações" numa rolagem só, sem duplicar
 * controles. Com [embedded] = true é o conteúdo do grupo dentro da casca
 * de Ajustes; sem, é a rota Perfil, alias do grupo 7, com atalhos exatos
 * para os grupos (metas no grupo 3, nunca em Métricas).
 */
@Composable
fun ProfileScreen(
    uiState: SectionsUiState,
    onNavigateToSettings: () -> Unit,
    onSignOut: () -> Unit,
    onNavigateToMural: () -> Unit = {},
    onNavigateBack: (() -> Unit)? = null,
    embedded: Boolean = false,
    appUpdateManager: AppUpdateManager? = null,
    lastSyncAtMillis: Long? = null,
    onNavigateToGroup: ((SettingsGroup) -> Unit)? = null
) {
    if (embedded) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SettingsScreenBg)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    top = 12.dp,
                    end = 16.dp,
                    bottom = SettingsBottomPadding
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AccountGroupContent(
                uiState = uiState,
                appUpdateManager = appUpdateManager,
                lastSyncAtMillis = lastSyncAtMillis,
                onNavigateToMural = onNavigateToMural,
                onSignOut = onSignOut
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("profile_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onNavigateBack != null) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                }
                Icon(Icons.Filled.Person, contentDescription = null, tint = RodaYellow)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Minha conta e aplicativo",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        item {
            AccountGroupContent(
                uiState = uiState,
                appUpdateManager = appUpdateManager,
                lastSyncAtMillis = lastSyncAtMillis,
                onNavigateToMural = onNavigateToMural,
                onSignOut = onSignOut,
                shortcutRows = {
                    ProfileSectionLinkRow(
                        accent = RodaYellow,
                        label = "METAS",
                        summary = "Mensal ${RodaFormatters.brl(uiState.overlayRobotConfig.monthlyGoalBrl)} • " +
                            "Diária ${RodaFormatters.brl(uiState.overlayRobotConfig.dailyGoalBrl)} " +
                            "(${uiState.overlayRobotConfig.plannedWorkDaysPerMonth}d)",
                        onClick = {
                            onNavigateToGroup?.invoke(SettingsGroup.GOALS)
                                ?: onNavigateToSettings()
                        }
                    )
                    HorizontalDivider(
                        color = BorderNavy,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    ProfileSectionLinkRow(
                        accent = ProfitGreen,
                        label = "PERMISSÕES DO APARELHO",
                        summary = "GPS (${if (uiState.overlayRobotConfig.useGpsJourneyTracking) "ON" else "OFF"}) • " +
                            "Bairros (${uiState.neighborhoodRules.size})" +
                            if (uiState.overlayRobotConfig.autoAcceptEnabled) " • Robô" else "",
                        onClick = {
                            onNavigateToGroup?.invoke(SettingsGroup.PERMISSIONS)
                                ?: onNavigateToSettings()
                        }
                    )
                    HorizontalDivider(
                        color = BorderNavy,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    val vehicleConfigured = uiState.vehicleProfile?.let {
                        listOfNotNull(
                            it.vehicleModel.takeIf { model -> model.isNotBlank() },
                            it.plate.takeIf { plate -> plate.isNotBlank() },
                            uiState.vehicleIndicators.propulsionType.displayName
                        ).joinToString(" • ").ifBlank { "Configurar veículo" }
                    } ?: "Nenhum veículo configurado"
                    ProfileSectionLinkRow(
                        accent = Color(0xFF5D8BFF),
                        label = "MEU CARRO E CUSTOS",
                        summary = vehicleConfigured,
                        onClick = {
                            onNavigateToGroup?.invoke(SettingsGroup.CAR)
                                ?: onNavigateToSettings()
                        }
                    )
                    HorizontalDivider(
                        color = BorderNavy,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    ProfileSectionLinkRow(
                        accent = RodaPurple,
                        label = "AJUSTES",
                        summary = "Todos os grupos de configuração",
                        onClick = onNavigateToSettings
                    )
                }
            )
        }
    }
}

/** Conteúdo único do grupo 7, reusado pela rota Perfil e pela casca. */
@Composable
private fun AccountGroupContent(
    uiState: SectionsUiState,
    appUpdateManager: AppUpdateManager?,
    lastSyncAtMillis: Long?,
    onNavigateToMural: () -> Unit,
    onSignOut: () -> Unit,
    shortcutRows: (@Composable () -> Unit)? = null
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val driver = uiState.driver
    val subscriptionActive = isSubscriptionActive(driver?.subscriptionStatus)
    val subscriptionLabel = subscriptionBadgeLabel(driver?.subscriptionStatus)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (driver == null) {
            SettingsSectionCard(title = "MINHA CONTA") {
                Text(
                    "Você não está conectado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Button(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("profile_sign_in_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RodaYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Text("Entrar", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // 7.1 Cartão do motorista com estado real da assinatura.
            SettingsSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = RodaYellow.copy(alpha = 0.16f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = driver.fullName.trim().firstOrNull()
                                    ?.uppercase() ?: "M",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RodaYellow
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = driver.fullName.ifBlank { "Motorista RodaNorte" },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(driver.city.ifBlank { "Ji-Paraná - RO" })
                                driver.subscriptionPlan
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { append(" • Plano $it") }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusPill(
                            text = if (subscriptionActive) {
                                "Assinatura ativa"
                            } else {
                                "Assinatura $subscriptionLabel"
                            },
                            dotColor = if (subscriptionActive) ProfitGreen else AlertAmber,
                            containerColor = if (subscriptionActive) {
                                ProfitGreenContainer
                            } else {
                                AlertAmber.copy(alpha = 0.16f)
                            },
                            textColor = if (subscriptionActive) ProfitGreen else AlertAmber
                        )
                    }
                }
            }

            // 7.2/7.3 Conta (somente leitura) e servidor.
            SettingsSectionCard(title = "MINHA CONTA") {
                ProfileInfoRow(
                    "Usuário",
                    driver.username.takeIf { it.isNotBlank() }
                        ?.let { "@$it" } ?: "Não informado"
                )
                ProfileInfoRow(
                    "E-mail",
                    driver.email.ifBlank { "Não informado" }
                )
                ProfileInfoRow(
                    "Telefone",
                    driver.phone.ifBlank { "Não informado" }
                )
                ProfileInfoRow(
                    "Plano",
                    driver.subscriptionPlan?.takeIf { it.isNotBlank() }
                        ?: "Não informado"
                )
                ProfileInfoRow("Assinatura", subscriptionLabel)
                HorizontalDivider(color = BorderNavy)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Servidor",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (uiState.isOnline) ProfitGreen else AlertRed)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.isOnline) "Conectado" else "Sem conexão",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = TextPrimary
                    )
                }
                ProfileInfoRow(
                    "Última sincronização",
                    formatLastSync(lastSyncAtMillis)
                )
                if (shortcutRows != null) {
                    HorizontalDivider(color = BorderNavy)
                    shortcutRows()
                }
            }
        }

        // 7.4/7.5 Aplicativo: mural e atualizações.
        SettingsSectionCard(title = "APLICATIVO") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onNavigateToMural() }
                    .testTag("settings_open_mural_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Campaign,
                    contentDescription = null,
                    tint = RodaPurple,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Mural e avisos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        "${uiState.muralPosts.size} comunicados oficiais",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (appUpdateManager != null) {
            AppUpdateSettingsCard(manager = appUpdateManager)
        }

        // 7.6 Segurança da sessão.
        RodaNorteCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = RodaPurple)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Segurança da sessão",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Tokens protegidos localmente por criptografia AES-256-GCM no " +
                    "armazenamento privado do app. Tráfego exclusivamente via HTTPS.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        // 7.7 Sair da conta.
        if (driver != null) {
            OutlinedButton(
                onClick = { showLogoutDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("profile_logout_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AlertRed)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = AlertRed
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Sair da conta",
                    color = AlertRed,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            if (!subscriptionActive) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        tint = AlertAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "Assinatura $subscriptionLabel: alguns recursos podem " +
                            "ficar limitados até regularizar com o suporte.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (uiState.isOnline) ProfitGreen else TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (uiState.isOnline) {
                        "Configurações locais salvas neste aparelho e sincronizadas " +
                            "quando há conexão."
                    } else {
                        "Sem conexão: as configurações continuam salvas neste aparelho."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = NightNavy,
            title = { Text("Sair da conta?", color = TextPrimary) },
            text = {
                Text(
                    "Você volta para a tela de entrada. Suas configurações " +
                        "ficam salvas neste aparelho.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertRed,
                        contentColor = TextPrimary
                    )
                ) {
                    Text("Sair", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

private fun formatLastSync(lastSyncAtMillis: Long?): String {
    if (lastSyncAtMillis == null || lastSyncAtMillis <= 0L) return "—"
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = lastSyncAtMillis }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val pattern = if (sameDay) "'hoje,' HH:mm" else "dd/MM/yyyy 'às' HH:mm"
    return SimpleDateFormat(pattern, Locale("pt", "BR")).format(Date(lastSyncAtMillis))
}

@Composable
private fun ProfileSectionLinkRow(
    accent: Color,
    label: String,
    summary: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = accent,
                modifier = Modifier.width(3.dp).height(28.dp)
            ) {}
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = accent)
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
