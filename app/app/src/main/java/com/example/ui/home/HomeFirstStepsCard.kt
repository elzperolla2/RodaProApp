package com.example.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaNorteCard
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class FirstStepItem(
    val id: String,
    val title: String,
    val tip: String,
    val done: Boolean,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

/**
 * Checklist de primeira configuração inspirado no "Primeiros passos" do
 * RodaPro: conta, acessibilidade, bateria, localização, sobreposição e a
 * primeira oferta. Mostra só o próximo passo pendente para não poluir a Home.
 */
@Composable
fun HomeFirstStepsCard(
    steps: List<FirstStepItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (steps.isEmpty()) return
    val doneCount = steps.count { it.done }
    if (doneCount >= steps.size) return
    val next = steps.firstOrNull { !it.done } ?: return

    RodaNorteCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_first_steps_card"),
        containerColor = CardNavyElevated,
        borderColor = RodaYellow.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickActionIconBadge(
                icon = Icons.Filled.Flag,
                tint = RodaYellow,
                size = 38.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Primeiros passos",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "$doneCount de ${steps.size} concluídos",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Ocultar primeiros passos",
                    tint = TextMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { doneCount.toFloat() / steps.size.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = RodaYellow,
            trackColor = MidnightBg
        )

        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            steps.forEach { step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (step.done) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Outlined.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (step.done) ProfitGreen else TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (step.done) ProfitGreen else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!step.done && step.id == next.id && step.actionLabel != null) {
                        TextButton(
                            onClick = { step.onAction?.invoke() },
                            contentPadding = ButtonDefaults.TextButtonContentPadding
                        ) {
                            Text(
                                text = step.actionLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = RodaYellow,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (next.tip.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = next.tip,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            )
        }

        if (next.actionLabel != null && next.onAction != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = next.onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                )
            ) {
                Text(
                    text = next.actionLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
