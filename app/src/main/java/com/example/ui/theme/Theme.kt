package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForgeOrange,
    onPrimary = Color.White,
    primaryContainer = ForgeOrangeSoft,
    onPrimaryContainer = ForgeOrangeDeep,
    secondary = StudioAmber,
    onSecondary = Color.White,
    secondaryContainer = StudioAmberSoft,
    onSecondaryContainer = StudioAmberDark,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldSuccessSoft,
    onTertiaryContainer = EmeraldSuccessDark,
    background = StudioCanvas,
    onBackground = StudioInk,
    surface = StudioWhite,
    onSurface = StudioInk,
    surfaceVariant = StudioSubsurface,
    onSurfaceVariant = StudioSlate,
    outline = StudioBorder,
    outlineVariant = StudioBorder,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonErrorSoft,
    onErrorContainer = CrimsonError
)

private val DarkColorScheme = darkColorScheme(
    primary = ForgeOrangeDark,
    onPrimary = Color(0xFF2B1100),
    primaryContainer = Color(0xFF4D2000),
    onPrimaryContainer = ForgeOrangeSoft,
    secondary = StudioAmber,
    onSecondary = Color(0xFF261700),
    secondaryContainer = Color(0xFF452B00),
    onSecondaryContainer = StudioAmberSoft,
    tertiary = EmeraldSuccess,
    onTertiary = Color(0xFF00291B),
    tertiaryContainer = Color(0xFF004731),
    onTertiaryContainer = EmeraldSuccessSoft,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSubsurface,
    onSurfaceVariant = DarkSlate,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = Color(0xFFF87171),
    onError = Color(0xFF3F0707),
    errorContainer = Color(0xFF5C0E0E),
    onErrorContainer = CrimsonErrorSoft
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HtaProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}
