package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.rides.RobotRuntimeState
import com.example.domain.rides.RobotUnlockConfirmationPolicy
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults

const val HARD_LOCK_BANNER_TEXT = "Robô Travado (Hard-Lock) • Corrida em andamento"

/**
 * Faixa fina e compacta de Hard-Lock, idêntica em todas as telas onde aparece.
 * Ao tocar em "Destravar", abre a confirmação de segurança de 5 segundos por padrão;
 * nenhum toque acidental ou timeout libera o robô sozinho.
 */
@Composable
fun RobotHardLockBanner(
    runtime: RobotRuntimeState,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
    requireConfirmation: Boolean = true
) {
    if (!runtime.isHardLocked) return

    var confirmState by remember { mutableStateOf(RobotUnlockConfirmationPolicy.State()) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("robot_hard_lock_banner"),
        shape = RoundedCornerShape(14.dp),
        color = AlertRedContainer.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.9f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AlertRed.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Robô travado",
                    tint = AlertRed,
                    modifier = Modifier.size(15.dp)
                )
            }

            Text(
                text = HARD_LOCK_BANNER_TEXT,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    lineHeight = 13.5.sp
                ),
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp)
            )

            // Alvo tátil mínimo de 48.dp com pílula visual compacta para manter a faixa fina.
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        onClickLabel = "Destravar robô",
                        onClick = {
                            if (requireConfirmation) {
                                confirmState = RobotUnlockConfirmationPolicy.open()
                            } else {
                                onUnlockClick()
                            }
                        }
                    )
                    .padding(horizontal = 4.dp, vertical = 7.dp)
                    .testTag("robot_unlock_button"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ProfitGreen
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LockOpen,
                            contentDescription = "Destravar robô",
                            tint = MidnightBg,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Destravar",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            ),
                            color = MidnightBg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }

    if (confirmState.isVisible) {
        RobotUnlockConfirmDialog(
            state = confirmState,
            onTick = {
                val (next, result) = RobotUnlockConfirmationPolicy.tickSecond(confirmState)
                confirmState = next
                if (result == RobotUnlockConfirmationPolicy.TickResult.TIMED_OUT_KEEP_LOCKED) {
                    // Timeout fecha o diálogo e mantém travado.
                }
            },
            onConfirmYes = {
                val (next, shouldUnlock) = RobotUnlockConfirmationPolicy.confirmYes(confirmState)
                confirmState = next
                if (shouldUnlock && runtime.isHardLocked) {
                    onUnlockClick()
                }
            },
            onDismissNo = {
                confirmState = RobotUnlockConfirmationPolicy.dismissKeepLocked()
            }
        )
    }
}

/**
 * Diálogo de segurança de destravamento com contagem regressiva de 5 segundos.
 * Somente "Sim" dentro dos 5s destrava; "Não", voltar, tocar fora ou expirar mantém travado.
 */
@Composable
fun RobotUnlockConfirmDialog(
    state: RobotUnlockConfirmationPolicy.State,
    onTick: () -> Unit,
    onConfirmYes: () -> Unit,
    onDismissNo: () -> Unit
) {
    if (!state.isVisible) return

    LaunchedEffect(state.isVisible) {
        while (true) {
            delay(RobotUnlockConfirmationPolicy.TICK_INTERVAL_MS)
            onTick()
        }
    }

    val targetProgress = (state.remainingSeconds.toFloat() / RobotUnlockConfirmationPolicy.UNLOCK_CONFIRM_WINDOW_SECONDS.toFloat())
        .coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 300),
        label = "unlock_countdown_progress"
    )

    Dialog(
        onDismissRequest = onDismissNo,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("robot_unlock_confirm_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.75f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(AlertRed.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = AlertRed,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = "Deseja destravar o robô?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Sem confirmação em ${state.remainingSeconds}s, o robô continuará travado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = RodaYellow,
                        trackColor = BorderNavy,
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Text(
                        text = "${state.remainingSeconds}s",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = RodaYellow,
                        modifier = Modifier.testTag("unlock_confirm_countdown")
                    )
                }

                Text(
                    text = "Contagem de segurança • nenhuma decisão mantém bloqueado",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismissNo,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderNavy),
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("unlock_confirm_no_button")
                    ) {
                        Text(
                            text = "Não",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }

                    Button(
                        onClick = onConfirmYes,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ProfitGreen,
                            contentColor = MidnightBg
                        ),
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("unlock_confirm_yes_button")
                    ) {
                        Text(
                            text = "Sim",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }
            }
        }
    }
}
