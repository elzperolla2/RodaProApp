package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.update.AppUpdateManager
import com.example.ui.components.RodaFormatters
import com.example.ui.components.StatusPill
import com.example.ui.components.tactilePress
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.KpiCyan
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

private val ProfileCardBg = Color(0xFF101822)
private val ProfileCardBorder = Color(0xFF213142)

/**
 * Grupo 7 · Conta & Aplicativo (redesign Obsidian/Gold/Emerald):
 * Banner hero com arte dedicada, avatar luminoso, linhas agrupadas no estilo iOS/Apple
 * com ícones squircle, status de servidor/assinatura e atalhos rápidos.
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
                    top = 10.dp,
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
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onNavigateBack != null) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Perfil do motorista",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Conta, licença, servidor e atalhos",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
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
                    ProfileGroupedCard(title = "ATALHOS RÁPIDOS") {
                        ProfileNavRow(
                            icon = Icons.Filled.Flag,
                            accent = RodaYellow,
                            title = "Metas & Turno",
                            subtitle = "Diária ${RodaFormatters.brl(uiState.overlayRobotConfig.dailyGoalBrl)} • " +
                                "Mensal ${RodaFormatters.brl(uiState.overlayRobotConfig.monthlyGoalBrl)}",
                            onClick = {
                                onNavigateToGroup?.invoke(SettingsGroup.GOALS)
                                    ?: onNavigateToSettings()
                            }
                        )
                        ProfileDivider()
                        val vehicleConfigured = uiState.vehicleProfile?.let {
                            listOfNotNull(
                                it.vehicleModel.takeIf { model -> model.isNotBlank() },
                                it.plate.takeIf { plate -> plate.isNotBlank() }
                            ).joinToString(" • ").ifBlank { uiState.vehicleIndicators.propulsionType.displayName }
                        } ?: "Configurar veículo"
                        ProfileNavRow(
                            icon = Icons.Filled.DirectionsCar,
                            accent = KpiCyan,
                            title = "Veículo & Custos",
                            subtitle = vehicleConfigured,
                            onClick = {
                                onNavigateToGroup?.invoke(SettingsGroup.CAR)
                                    ?: onNavigateToSettings()
                            }
                        )
                        ProfileDivider()
                        ProfileNavRow(
                            icon = Icons.Filled.Shield,
                            accent = ProfitGreen,
                            title = "Permissões do aparelho",
                            subtitle = "GPS (${if (uiState.overlayRobotConfig.useGpsJourneyTracking) "ON" else "OFF"}) • " +
                                "${uiState.neighborhoodRules.size} bairros mapeados",
                            onClick = {
                                onNavigateToGroup?.invoke(SettingsGroup.PERMISSIONS)
                                    ?: onNavigateToSettings()
                            }
                        )
                        ProfileDivider()
                        ProfileNavRow(
                            icon = Icons.Filled.Settings,
                            accent = RodaPurple,
                            title = "Todos os ajustes",
                            subtitle = "Robô, overlays, semáforo e sistema",
                            onClick = onNavigateToSettings
                        )
                    }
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
    val haptics = LocalHapticFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (driver == null) {
            ProfileGroupedCard(title = "MINHA CONTA") {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Você não está conectado neste aparelho.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Button(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("profile_sign_in_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RodaYellow,
                            contentColor = MidnightBg
                        )
                    ) {
                        Text("Entrar na conta", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        } else {
            // Hero Banner de Identidade do Motorista
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = ProfileCardBg,
                border = BorderStroke(
                    1.2.dp,
                    Brush.horizontalGradient(
                        listOf(
                            RodaYellow.copy(alpha = 0.62f),
                            ProfileCardBorder,
                            if (subscriptionActive) ProfitGreen.copy(alpha = 0.50f) else AlertAmber.copy(alpha = 0.45f)
                        )
                    )
                )
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_profile_banner),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        MidnightBg.copy(alpha = 0.35f),
                                        MidnightBg.copy(alpha = 0.78f),
                                        ProfileCardBg.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MidnightBg,
                                border = BorderStroke(
                                    2.dp,
                                    Brush.linearGradient(listOf(RodaYellow, ProfitGreen))
                                ),
                                modifier = Modifier.size(62.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(RodaYellow.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = driver.fullName.trim().firstOrNull()?.uppercase() ?: "M",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = RodaYellow
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = driver.fullName.ifBlank { "Motorista RodaNorte" },
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (subscriptionActive) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = "Conta verificada",
                                            tint = KpiCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = driver.username.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "Motorista",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RodaYellow
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = driver.city.ifBlank { "Ji-Paraná - RO" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (subscriptionActive) "Assinatura ativa" else "Assinatura $subscriptionLabel",
                                dotColor = if (subscriptionActive) ProfitGreen else AlertAmber,
                                containerColor = if (subscriptionActive) {
                                    ProfitGreenContainer
                                } else {
                                    AlertAmber.copy(alpha = 0.16f)
                                },
                                textColor = if (subscriptionActive) ProfitGreen else AlertAmber
                            )
                            driver.subscriptionPlan?.takeIf { it.isNotBlank() }?.let { plan ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = RodaYellow.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.42f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = null,
                                            tint = RodaYellow,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = plan.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = RodaYellow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dados da conta agrupados
            ProfileGroupedCard(title = "DADOS DA CONTA") {
                ProfileIconInfoRow(
                    icon = Icons.Filled.AlternateEmail,
                    accent = RodaYellow,
                    label = "Usuário",
                    value = driver.username.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "Não informado"
                )
                ProfileDivider()
                ProfileIconInfoRow(
                    icon = Icons.Filled.MailOutline,
                    accent = KpiCyan,
                    label = "E-mail",
                    value = driver.email.ifBlank { "Não informado" }
                )
                ProfileDivider()
                ProfileIconInfoRow(
                    icon = Icons.Filled.Phone,
                    accent = ProfitGreen,
                    label = "Telefone",
                    value = driver.phone.ifBlank { "Não informado" }
                )
                ProfileDivider()
                ProfileIconInfoRow(
                    icon = Icons.Filled.Badge,
                    accent = RodaPurple,
                    label = "Plano",
                    value = driver.subscriptionPlan?.takeIf { it.isNotBlank() } ?: "Padrão"
                )
            }

            // Status do servidor
            ProfileGroupedCard(title = "CONEXÃO & SINCRONIZAÇÃO") {
                ProfileIconInfoRow(
                    icon = if (uiState.isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    accent = if (uiState.isOnline) ProfitGreen else AlertRed,
                    label = "Servidor",
                    value = if (uiState.isOnline) "Conectado" else "Sem conexão",
                    valueColor = if (uiState.isOnline) ProfitGreen else AlertRed
                )
                ProfileDivider()
                ProfileIconInfoRow(
                    icon = Icons.Filled.Sync,
                    accent = KpiCyan,
                    label = "Última sincronização",
                    value = formatLastSync(lastSyncAtMillis)
                )
            }

            if (shortcutRows != null) {
                shortcutRows()
            }
        }

        // Aplicativo: mural e atualizações
        ProfileGroupedCard(title = "APLICATIVO") {
            ProfileNavRow(
                icon = Icons.Filled.Campaign,
                accent = RodaPurple,
                title = "Mural e avisos",
                subtitle = "${uiState.muralPosts.size} comunicados oficiais",
                onClick = onNavigateToMural,
                testTag = "settings_open_mural_button"
            )
        }

        if (appUpdateManager != null) {
            AppUpdateSettingsCard(manager = appUpdateManager)
        }

        // Segurança da sessão
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ProfileCardBg,
            border = BorderStroke(1.dp, ProfileCardBorder)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RodaPurple.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, RodaPurple.copy(alpha = 0.30f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = RodaPurple,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "Segurança da sessão",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        "Tokens protegidos localmente por AES-256-GCM no armazenamento privado do app. Tráfego exclusivo via HTTPS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Sair da conta
        if (driver != null) {
            val logoutInteraction = remember { MutableInteractionSource() }
            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    showLogoutDialog = true
                },
                interactionSource = logoutInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .tactilePress(logoutInteraction, pressedScale = 0.97f)
                    .testTag("profile_logout_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.72f))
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
                        fontWeight = FontWeight.ExtraBold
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
                        "Assinatura $subscriptionLabel: alguns recursos podem ficar limitados até regularizar com o suporte.",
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
                        "Configurações locais salvas neste aparelho e sincronizadas automaticamente."
                    } else {
                        "Sem conexão: suas configurações continuam salvas neste aparelho."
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
            title = { Text("Sair da conta?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Você volta para a tela de entrada. Suas preferências continuam salvas neste aparelho.",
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

@Composable
private fun ProfileGroupedCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp
            ),
            color = TextMuted,
            modifier = Modifier.padding(start = 6.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ProfileCardBg,
            border = BorderStroke(1.dp, ProfileCardBorder)
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun ProfileDivider() {
    HorizontalDivider(
        color = ProfileCardBorder.copy(alpha = 0.65f),
        thickness = 0.8.dp,
        modifier = Modifier.padding(start = 60.dp, end = 12.dp)
    )
}

@Composable
private fun ProfileIconInfoRow(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(8.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.2f)
        )
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .tactilePress(interaction, pressedScale = 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(8.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp)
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
