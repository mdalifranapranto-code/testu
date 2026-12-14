package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = LavenderPrimary,
    onPrimary = PureWhite,
    primaryContainer = LavenderSoft,
    onPrimaryContainer = InkPrimary,
    secondary = PinkAccent,
    onSecondary = PureWhite,
    secondaryContainer = PinkSoft,
    onSecondaryContainer = InkPrimary,
    tertiary = LavenderDeep,
    onTertiary = PureWhite,
    background = LavenderMist,
    onBackground = InkPrimary,
    surface = GlassWhite,
    onSurface = InkPrimary,
    surfaceVariant = LavenderSoft,
    onSurfaceVariant = InkSecondary,
    outline = GlassLavenderStroke,
    error = DangerRose,
    onError = PureWhite,
    errorContainer = DangerRoseSoft,
    onErrorContainer = DangerRose
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkLavender,
    onPrimary = DarkBgBase,
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = DarkInk,
    secondary = DarkPink,
    onSecondary = DarkBgBase,
    secondaryContainer = ColorTokens.DarkPinkContainer,
    onSecondaryContainer = DarkInk,
    background = DarkBgBase,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkLavender.copy(alpha = 0.35f),
    error = DangerRose,
    onError = PureWhite
)

private object ColorTokens {
    val DarkPinkContainer = androidx.compose.ui.graphics.Color(0xFF4A203B)
}

val FocusGuardShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FocusGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FocusGuardTypography,
        shapes = FocusGuardShapes,
        content = content
    )
}
