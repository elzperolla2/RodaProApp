package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/**
 * Texto de uma linha que NUNCA trunca com reticências: mede na largura
 * real disponível (a medição já inclui o fontScale) e reduz a fonte só
 * o necessário, com piso de [minFontSizeSp]. Valor monetário e rótulo
 * curto usam isto em vez de ellipsis.
 */
@Composable
fun AutoShrinkText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    minFontSizeSp: Float = 8f,
    fillWidth: Boolean = true
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val availablePx = with(density) { maxWidth.toPx() }
        val measuredPx = remember(text, style, density) {
            textMeasurer.measure(
                text = text,
                style = style,
                maxLines = 1,
                softWrap = false
            ).size.width.toFloat()
        }
        val scale = if (measuredPx > availablePx && measuredPx > 0f) {
            availablePx / measuredPx
        } else {
            1f
        }
        val baseSp = style.fontSize.value.takeIf { it > 0f } ?: 12f
        val fontSize = (baseSp * scale).coerceAtLeast(minFontSizeSp).sp
        Box(
            modifier = if (fillWidth) {
                Modifier.fillMaxWidth()
            } else {
                Modifier.width(
                    with(density) {
                        minOf(measuredPx, availablePx).toDp()
                    }
                )
            },
            contentAlignment = when (textAlign) {
                TextAlign.Center -> Alignment.Center
                TextAlign.End -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            }
        ) {
            Text(
                text = text,
                style = style.copy(
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.25f
                ),
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                textAlign = textAlign
            )
        }
    }
}
