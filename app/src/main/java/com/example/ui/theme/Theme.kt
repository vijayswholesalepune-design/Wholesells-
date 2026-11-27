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
    primary = DeepNavy,
    onPrimary = Color.White,
    primaryContainer = RoyalBlueLight,
    onPrimaryContainer = DeepNavy,
    secondary = RoyalBlue,
    onSecondary = Color.White,
    secondaryContainer = InfoBlueSoft,
    onSecondaryContainer = DeepNavy,
    tertiary = EmeraldAccent,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = EmeraldDark,
    background = BgLight,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorRedSoft,
    onErrorContainer = ErrorRed
)

private val DarkColorScheme = darkColorScheme(
    primary = RoyalBlueDarkTheme,
    onPrimary = DeepNavy,
    primaryContainer = NavySurface,
    onPrimaryContainer = Color.White,
    secondary = EmeraldDarkTheme,
    onSecondary = DeepNavy,
    secondaryContainer = SurfaceDarkElevated,
    onSecondaryContainer = Color.White,
    tertiary = EmeraldDarkTheme,
    onTertiary = DeepNavy,
    background = BgDark,
    onBackground = Color(0xFFF1F5F9),
    surface = SurfaceDark,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = SurfaceDarkElevated,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF2E4270),
    error = Color(0xFFF87171),
    onError = DeepNavy,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

val SmartTradeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SmartTradeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SmartTradeTypography,
        shapes = SmartTradeShapes,
        content = content
    )
}
