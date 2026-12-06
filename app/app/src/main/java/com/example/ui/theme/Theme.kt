package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RodaNorteDarkColorScheme = darkColorScheme(
    primary = RodaYellow,
    onPrimary = MidnightBg,
    primaryContainer = RodaYellowSubtle,
    onPrimaryContainer = RodaYellow,
    secondary = RodaPurple,
    onSecondary = TextPrimary,
    secondaryContainer = RodaPurpleSubtle,
    onSecondaryContainer = TextSecondary,
    tertiary = ProfitGreen,
    onTertiary = MidnightBg,
    tertiaryContainer = ProfitGreenContainer,
    onTertiaryContainer = ProfitGreen,
    background = MidnightBg,
    onBackground = TextPrimary,
    surface = NightNavy,
    onSurface = TextPrimary,
    surfaceVariant = CardNavy,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = NightNavy,
    surfaceContainer = CardNavy,
    surfaceContainerHigh = CardNavyElevated,
    outline = BorderNavy,
    outlineVariant = BorderNavy.copy(alpha = 0.7f),
    error = AlertRed,
    onError = TextPrimary,
    errorContainer = AlertRedContainer,
    onErrorContainer = AlertRed
)

val RodaNorteShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RodaNorteTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RodaNorteDarkColorScheme,
        typography = RodaNorteTypography,
        shapes = RodaNorteShapes,
        content = content
    )
}
