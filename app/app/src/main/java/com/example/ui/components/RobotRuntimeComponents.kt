package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.rides.RobotRuntimeState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.TextPrimary

/** Texto único do banner, idêntico em todas as telas. */
private const val HARD_LOCK_BANNER_TEXT = "Robô Travado (Hard-Lock) • Corrida em andamento"

/**
 * Banner único do Hard-Lock, idêntico em todas as telas (Início, Corridas,
 * Robô e grupo Robô dos Ajustes): faixa fina compacta, ícone de alerta à
 * esquerda, texto fixo de 1-2 linhas e botão verde "Destravar".
 *
 * Sem variante compacta e sem override de cor por tela: a antiga variante
 * da Corridas (fundo/borda próprios da paleta daquela tela) foi removida
 * por ordem da especificação nova de banner único — isso muda o visual da
 * Corridas já aprovada, de propósito e só neste banner.
 *
 * A ação e as testTags são as mesmas de antes. Para o leitor de tela, o
 * texto é anunciado uma única vez (descrição agregada com liveRegion
 * polite ao aparecer); ícone decorativo e o botão anuncia só "Destravar".
 */
@Composable
fun RobotHardLockBanner(
    runtime: RobotRuntimeState,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!runtime.isHardLocked) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("robot_hard_lock_banner"),
        shape = RoundedCornerShape(16.dp),
        // Opaco de propósito: com alpha, o fundo de cada tela mudaria a cor
        // final e o banner deixaria de ser idêntico entre telas.
        color = AlertRedContainer,
        border = BorderStroke(1.dp, AlertRed)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionIconBadge(
                icon = Icons.Filled.Warning,
                tint = AlertRed,
                size = 30.dp
            )
            // Visual em 2 linhas intencionais, cada uma auto-shrink
            // (a 1a nunca quebra empurrando a 2a para fora); o texto
            // exato de sempre fica na semantica agregada.
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics {
                        contentDescription = HARD_LOCK_BANNER_TEXT
                        liveRegion = LiveRegionMode.Polite
                    }
            ) {
                AutoShrinkText(
                    text = "Robô travado (Hard-Lock)",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        letterSpacing = 0.sp
                    ),
                    color = TextPrimary,
                    minFontSizeSp = 10.5f,
                    modifier = Modifier.fillMaxWidth()
                )
                AutoShrinkText(
                    text = "Corrida em andamento",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        letterSpacing = 0.sp
                    ),
                    color = TextPrimary,
                    minFontSizeSp = 10.5f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            // Visual compacto (40dp) dentro de alvo de toque de 48dp.
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onUnlockClick() }
                    .clearAndSetSemantics { contentDescription = "Destravar" }
                    .testTag("robot_unlock_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .background(ProfitGreen, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockOpen,
                        contentDescription = null,
                        tint = MidnightBg,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Destravar",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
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
