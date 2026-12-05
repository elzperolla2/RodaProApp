package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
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

@Composable
fun ProfileScreen(
    uiState: SectionsUiState,
    onNavigateToSettings: () -> Unit,
    onNavigateToMetrics: () -> Unit,
    onSignOut: (Boolean) -> Unit,
    onNavigateToMural: () -> Unit = {},
    onNavigateBack: (() -> Unit)? = null
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val driver = uiState.driver
    val config = uiState.overlayRobotConfig

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("profile_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (onNavigateBack != null) Arrangement.Start else Arrangement.Center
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = if (onNavigateBack != null) Modifier.weight(1f) else Modifier,
                        horizontalArrangement = if (onNavigateBack != null) Arrangement.Start else Arrangement.Center
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = RodaYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = driver?.fullName ?: "Motorista RodaNorte",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                StatusPill(
                    text = driver?.subscriptionStatus?.uppercase() ?: "ATIVO",
                    dotColor = ProfitGreen,
                    containerColor = ProfitGreenContainer,
                    textColor = ProfitGreen
                )
            }
        }

        // Assinatura ativa box
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ProfitGreenContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ProfitGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Assinatura Ativa", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ProfitGreen)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = driver?.subscriptionPlan?.let { "Plano $it • Conta provisionada pelo Admin" }
                            ?: "Conta provisionada pelo Admin",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Profile summary cards
        item {
            RodaNorteCard {
                ProfileSectionLinkRow(
                    accent = RodaPurple,
                    label = "MINHA CONTA",
                    summary = "${driver?.fullName ?: "Motorista"} • ${driver?.city ?: "Ji-Paraná - RO"}",
                    onClick = onNavigateToSettings
                )
                HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 8.dp))
                ProfileSectionLinkRow(
                    accent = RodaYellow,
                    label = "METAS & TRABALHO",
                    summary = "Mensal ${RodaFormatters.brl(config.monthlyGoalBrl)} • Diária ${RodaFormatters.brl(config.dailyGoalBrl)} (${config.plannedWorkDaysPerMonth}d)",
                    onClick = onNavigateToMetrics
                )
                HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 8.dp))
                ProfileSectionLinkRow(
                    accent = ProfitGreen,
                    label = "RECURSOS ATIVOS",
                    summary = buildString {
                        append("Semáforo • GPS (${if (config.useGpsJourneyTracking) "ON" else "OFF"}) • Bairros (${uiState.neighborhoodRules.size})")
                        if (config.autoAcceptEnabled) append(" • Robô")
                    },
                    onClick = onNavigateToSettings
                )
                HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 8.dp))
                val vehicleConfigured = uiState.vehicleProfile?.let {
                    listOfNotNull(
                        it.vehicleModel.takeIf { m -> m.isNotBlank() },
                        it.plate.takeIf { p -> p.isNotBlank() },
                        uiState.vehicleIndicators.propulsionType.displayName
                    ).joinToString(" • ").ifBlank { "Configurar veículo" }
                } ?: "Nenhum veículo configurado"
                ProfileSectionLinkRow(
                    accent = Color(0xFF5D8BFF),
                    label = "VEÍCULO",
                    summary = vehicleConfigured,
                    onClick = onNavigateToSettings
                )
                HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 8.dp))
                ProfileSectionLinkRow(
                    accent = RodaYellow,
                    label = "MURAL & AVISOS",
                    summary = "${uiState.muralPosts.size} comunicados oficiais",
                    onClick = onNavigateToMural
                )
                HorizontalDivider(color = BorderNavy, modifier = Modifier.padding(vertical = 8.dp))
                ProfileInfoRow("Usuário", "@${driver?.username.orEmpty()}")
                ProfileInfoRow("E-mail", driver?.email.orEmpty())
                ProfileInfoRow("Telefone", driver?.phone?.ifBlank { "Não informado" } ?: "Não informado")
            }
        }

        item {
            RodaNorteCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = RodaPurple)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Segurança da Sessão", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Tokens protegidos localmente por criptografia AES-256-GCM no armazenamento privado do app. Tráfego exclusivamente via HTTPS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        item {
            Button(
                onClick = { showLogoutDialog = true },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("profile_logout_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AlertRed,
                    contentColor = TextPrimary
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sair da conta", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = NightNavy,
            title = { Text("Encerrar Sessão", color = TextPrimary) },
            text = {
                Text(
                    "Deseja manter sua biometria vinculada para o próximo acesso ou remover completamente os tokens deste aparelho?",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onSignOut(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
                ) {
                    Text("Sair (Manter biometria)")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onSignOut(false)
                    }
                ) {
                    Text("Limpar tudo", color = AlertRed)
                }
            }
        )
    }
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
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = accent)
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
    }
}
