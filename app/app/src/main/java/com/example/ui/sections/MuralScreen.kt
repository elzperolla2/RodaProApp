package com.example.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MuralScreen(
    uiState: SectionsUiState,
    snackbarHostState: SnackbarHostState,
    onSyncMural: () -> Unit,
    onClearFeedback: () -> Unit,
    onNavigateBack: (() -> Unit)? = null
) {
    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("mural_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onNavigateBack != null) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("mural_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
                        }
                    }
                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = RodaYellow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mural e Avisos", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                }
                Button(
                    onClick = onSyncMural,
                    enabled = !uiState.isSyncingMural,
                    colors = ButtonDefaults.buttonColors(containerColor = RodaPurple, contentColor = TextPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp).testTag("mural_sync_button")
                ) {
                    if (uiState.isSyncingMural) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TextPrimary, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Atualizar")
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Comunicados oficiais da operação RodaNorte e histórico de notificações.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }

        if (uiState.muralPosts.isEmpty() && uiState.notifications.isEmpty()) {
            item {
                RodaNorteCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Nenhum comunicado publicado",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Os comunicados e alertas oficiais carregados do servidor HTTPS RodaNorte aparecerão aqui.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }

        if (uiState.muralPosts.isNotEmpty()) {
            item {
                Text("Comunicados Oficiais", style = MaterialTheme.typography.titleMedium, color = RodaYellow)
            }
            items(uiState.muralPosts, key = { it.id }) { post ->
                RodaNorteCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = post.priority,
                            dotColor = if (post.priority.equals("ALTA", true)) AlertAmber else RodaPurple,
                            containerColor = if (post.priority.equals("ALTA", true)) AlertAmberContainer else RodaPurpleSubtle,
                            textColor = TextPrimary
                        )
                        Text(
                            RodaFormatters.dateTime(post.publishedAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(post.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(post.content, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "${post.authorName} • ${post.authorRole}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        if (uiState.notifications.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Notificações Recebidas", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
            }
            items(uiState.notifications, key = { it.id }) { notif ->
                RodaNorteCard {
                    Text(notif.title, style = MaterialTheme.typography.titleSmall, color = RodaYellow)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(notif.body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(RodaFormatters.dateTime(notif.createdAtMillis), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
    }
}
