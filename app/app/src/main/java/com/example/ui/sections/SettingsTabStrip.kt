package com.example.ui.sections

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.RodaDimens
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextSecondary

/**
 * Faixa de abas compacta no estilo Settings: substitui painéis recolhíveis
 * para evitar rolagem dentro das telas de configuração.
 *
 * Padronizada pelo design system: 40dp de altura visível, seleção animada
 * (150ms) e os mesmos tokens de cor de todas as outras abas do app.
 */
@Composable
internal fun SettingsTabStrip(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(RodaDimens.SpaceXS),
            horizontalArrangement = Arrangement.spacedBy(RodaDimens.SpaceXS)
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val tabColor by animateColorAsState(
                    targetValue = if (selected) RodaYellow else Color.Transparent,
                    animationSpec = tween(durationMillis = 150),
                    label = "settings_tab_bg_$index"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) MidnightBg else TextSecondary,
                    animationSpec = tween(durationMillis = 150),
                    label = "settings_tab_label_$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(RodaDimens.TabHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tabColor)
                        .clickable { onSelect(index) }
                        .testTag("${testTagPrefix}_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
