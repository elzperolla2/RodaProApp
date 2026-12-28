package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.rides.RobotRuntimeState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RobotHardLockBanner(
    runtime: RobotRuntimeState,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = AlertRedContainer.copy(alpha = 0.85f),
    borderColor: Color = AlertRed,
    unlockButtonColor: Color = ProfitGreen,
    /** Variante compacta (só a tela Corridas); false mantém o visual atual. */
    compact: Boolean = false
) {
    if (!runtime.isHardLocked) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("robot_hard_lock_banner"),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.5.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (compact) Modifier.heightIn(min = 62.dp) else Modifier)
                .padding(
                    horizontal = if (compact) 12.dp else 14.dp,
                    vertical = if (compact) 7.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
        ) {
            QuickActionIconBadge(
                icon = Icons.Filled.Lock,
                tint = AlertRed,
                size = if (compact) 32.dp else 40.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                if (compact) {
                    Text(
                        text = "Robô Travado: Corrida em andamento " +
                            "(${runtime.lockedPlatformName ?: "App"})",
                        // 13sp para caber em 2 linhas também com fonte ampliada.
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            lineHeight = 16.sp
                        ),
                        color = TextPrimary,
                        maxLines = 2
                    )
                } else {
                    Text(
                        text = "Robô Travado (Hard-Lock)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = TextPrimary
                    )
                    Text(
                        text = "Corrida em andamento (${runtime.lockedPlatformName ?: "App"}). Toque para liberar novas leituras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            Button(
                onClick = onUnlockClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = unlockButtonColor,
                    contentColor = MidnightBg
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(
                    horizontal = if (compact) 10.dp else 12.dp,
                    vertical = if (compact) 6.dp else 8.dp
                ),
                modifier = Modifier
                    .height(if (compact) 44.dp else 48.dp)
                    .testTag("robot_unlock_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.LockOpen,
                    contentDescription = "Destravar robô",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Destravar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
