package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class ApiConnectivityStatus {
    ONLINE,
    OFFLINE,
    CHECKING,
    NOT_CONFIGURED
}

data class ServerConnectivityUiState(
    val status: ApiConnectivityStatus = ApiConnectivityStatus.NOT_CONFIGURED,
    val serverUrl: String = "",
    val hostLabel: String = "",
    val latencyMs: Long? = null,
    val detailMessage: String = "Configure a URL do túnel HTTPS para sincronizar.",
    val lastCheckedMillis: Long? = null
)

@Composable
fun ServerConnectivityBanner(
    state: ServerConnectivityUiState,
    onRetry: () -> Unit,
    onConfigureClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "api_status_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "api_dot_alpha"
    )

    val accentColor = when (state.status) {
        ApiConnectivityStatus.ONLINE -> ProfitGreen
        ApiConnectivityStatus.OFFLINE -> AlertRed
        ApiConnectivityStatus.CHECKING -> RodaPurple
        ApiConnectivityStatus.NOT_CONFIGURED -> AlertAmber
    }
    val containerTint = when (state.status) {
        ApiConnectivityStatus.ONLINE -> ProfitGreenContainer.copy(alpha = 0.42f)
        ApiConnectivityStatus.OFFLINE -> AlertRedContainer.copy(alpha = 0.45f)
        ApiConnectivityStatus.CHECKING -> RodaPurpleSubtle.copy(alpha = 0.45f)
        ApiConnectivityStatus.NOT_CONFIGURED -> AlertAmberContainer.copy(alpha = 0.35f)
    }
    val statusTitle = when (state.status) {
        ApiConnectivityStatus.ONLINE -> "API Local Online"
        ApiConnectivityStatus.OFFLINE -> "API Local Offline"
        ApiConnectivityStatus.CHECKING -> "Verificando API..."
        ApiConnectivityStatus.NOT_CONFIGURED -> "API não configurada"
    }
    val statusBadgeText = when (state.status) {
        ApiConnectivityStatus.ONLINE -> state.latencyMs?.let { "${it}ms" } ?: "ONLINE"
        ApiConnectivityStatus.OFFLINE -> "OFFLINE"
        ApiConnectivityStatus.CHECKING -> "TESTANDO"
        ApiConnectivityStatus.NOT_CONFIGURED -> "LOCAL"
    }
    val statusIcon = when (state.status) {
        ApiConnectivityStatus.ONLINE -> Icons.Filled.CloudDone
        ApiConnectivityStatus.OFFLINE -> Icons.Filled.CloudOff
        ApiConnectivityStatus.CHECKING, ApiConnectivityStatus.NOT_CONFIGURED -> Icons.Filled.SettingsEthernet
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_server_connectivity_banner"),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(containerTint)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Indicador visual de status (Online / Offline / Checking)
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MidnightBg.copy(alpha = 0.72f), CircleShape)
                    .semantics { contentDescription = statusTitle },
                contentAlignment = Alignment.Center
            ) {
                if (state.status == ApiConnectivityStatus.CHECKING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = RodaYellow,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = statusTitle,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(
                                if (state.status == ApiConnectivityStatus.ONLINE ||
                                    state.status == ApiConnectivityStatus.OFFLINE
                                ) pulseAlpha else 1f
                            )
                            .background(accentColor, CircleShape)
                    )
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.18f),
                        modifier = Modifier.testTag("home_server_status_badge")
                    ) {
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = when {
                        state.status == ApiConnectivityStatus.ONLINE && state.hostLabel.isNotBlank() ->
                            state.hostLabel
                        else -> state.detailMessage
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.status == ApiConnectivityStatus.OFFLINE) TextPrimary.copy(alpha = 0.85f) else TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (state.status == ApiConnectivityStatus.NOT_CONFIGURED) {
                TextButton(
                    onClick = onConfigureClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_server_configure_button")
                ) {
                    Text(
                        text = "Configurar",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = RodaYellow
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onRetry,
                    enabled = state.status != ApiConnectivityStatus.CHECKING,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.status == ApiConnectivityStatus.OFFLINE) RodaYellow else accentColor.copy(alpha = 0.6f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (state.status == ApiConnectivityStatus.OFFLINE) RodaYellow else TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_server_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Tentar novamente",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (state.status == ApiConnectivityStatus.OFFLINE) "Tentar" else "Ping",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
