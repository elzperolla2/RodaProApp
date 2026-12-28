package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RidePlatform
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.TextPrimary

/**
 * Monograma ÚNICO de plataforma (mapa explícito num lugar só): Corridas,
 * Robô → Plataformas e Ajustes grupo 4 exibem exatamente o mesmo texto
 * e a mesma cor de fundo ([platformBadgeColor]) para cada plataforma.
 */
fun platformMonogram(platform: RidePlatform): String = when (platform) {
    RidePlatform.UBER -> "U"
    RidePlatform.NINE_NINE -> "99"
    RidePlatform.INDRIVE -> "iD"
    RidePlatform.URBANO -> "UN"
    RidePlatform.RAPIDOC -> "RC"
    RidePlatform.URBAN66 -> "66"
    RidePlatform.LAMOVE -> "LM"
    RidePlatform.PARTICULAR -> "P"
    RidePlatform.OUTRA -> "?"
    RidePlatform.WAZE -> "W"
}

/** Cor do texto do monograma sobre [platformBadgeColor]. */
fun platformMonogramContentColor(platform: RidePlatform): Color = when (platform) {
    RidePlatform.NINE_NINE, RidePlatform.INDRIVE -> MidnightBg
    else -> TextPrimary
}

/**
 * Selo com o monograma compartilhado. [dimmed] mantém o mesmo texto/cor
 * base com fundo apagado (plataforma desativada), sem inventar outro
 * monograma.
 */
@Composable
fun PlatformMonogramBadge(
    platform: RidePlatform,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    dimmed: Boolean = false,
    announcePlatform: Boolean = false
) {
    val bg = if (dimmed) {
        platformBadgeColor(platform).copy(alpha = 0.35f)
    } else {
        platformBadgeColor(platform)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .then(
                if (announcePlatform) {
                    Modifier.clearAndSetSemantics {
                        contentDescription = "Plataforma ${platform.displayName}"
                    }
                } else {
                    Modifier.clearAndSetSemantics { }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = platformMonogram(platform),
            fontSize = when {
                size >= 44.dp -> 15.sp
                size >= 32.dp -> 13.sp
                else -> 11.sp
            },
            fontWeight = FontWeight.ExtraBold,
            color = platformMonogramContentColor(platform),
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Variante quadrada arredondada usada nas listas do Robô/grupo 4. */
@Composable
fun PlatformMonogramTile(
    platform: RidePlatform,
    size: Dp,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false
) {
    PlatformMonogramBadge(
        platform = platform,
        size = size,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        dimmed = dimmed
    )
}
