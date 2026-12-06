package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class LaptopScoutSemanticColors(
    val isDark: Boolean,
    val trustedGreen: Color,
    val trustedContainer: Color,
    val onTrustedContainer: Color,
    val cautionAmber: Color,
    val cautionContainer: Color,
    val onCautionContainer: Color
)

private val LightSemanticColors = LaptopScoutSemanticColors(
    isDark = false,
    trustedGreen = TrustedGreen,
    trustedContainer = TrustedGreenContainer,
    onTrustedContainer = OnTrustedGreenContainer,
    cautionAmber = CautionAmber,
    cautionContainer = CautionAmberContainer,
    onCautionContainer = OnCautionAmberContainer
)

private val DarkSemanticColors = LaptopScoutSemanticColors(
    isDark = true,
    trustedGreen = TrustedGreenDark,
    trustedContainer = TrustedGreenContainerDark,
    onTrustedContainer = OnTrustedGreenContainerDark,
    cautionAmber = CautionAmberDark,
    cautionContainer = CautionAmberContainerDark,
    onCautionContainer = OnCautionAmberContainerDark
)

val LocalLaptopScoutColors = staticCompositionLocalOf { LightSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = CrimsonRed,
    onPrimary = Color.White,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = OnCrimsonContainer,
    secondary = OrchidPlumLight,
    onSecondary = Color(0xFF1F0004),
    secondaryContainer = CrimsonSecondaryContainer,
    onSecondaryContainer = OnCrimsonSecondaryContainer,
    tertiary = CrimsonRedDeep,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF2D0A0E),
    onTertiaryContainer = Color(0xFFFECACA),
    error = Color(0xFFFF4D6D),
    onError = Color.White,
    errorContainer = Color(0xFF590D22),
    onErrorContainer = Color(0xFFFFCCD5),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = RoyalPurple,
    onPrimary = Color.White,
    primaryContainer = SoftLavenderContainer,
    onPrimaryContainer = OnSoftLavenderContainer,
    secondary = PlumViolet,
    onSecondary = Color.White,
    secondaryContainer = LilacContainer,
    onSecondaryContainer = OnLilacContainer,
    tertiary = OrchidPlum,
    onTertiary = Color.White,
    tertiaryContainer = CreamPlumContainer,
    onTertiaryContainer = OnCreamPlumContainer,
    error = OutOfStockRose,
    onError = Color.White,
    errorContainer = OutOfStockContainer,
    onErrorContainer = OnOutOfStockContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline
)

val LaptopScoutShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LaptopScoutTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalLaptopScoutColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = LaptopScoutShapes,
            content = content
        )
    }
}
