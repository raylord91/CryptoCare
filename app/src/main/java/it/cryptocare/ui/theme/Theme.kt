package it.cryptocare.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.cryptocare.model.AccessibilitySettings
import it.cryptocare.model.AppThemeMode

private val CryptoCareLightColors = lightColorScheme(
    primary = SsnBlue,
    onPrimary = Color.White,
    primaryContainer = SsnBlueContainer,
    onPrimaryContainer = OnSsnBlueContainer,
    secondary = CroceGreen,
    onSecondary = Color.White,
    secondaryContainer = CroceGreenContainer,
    onSecondaryContainer = OnCroceGreenContainer,
    tertiary = WarmAmber,
    onTertiary = Color.White,
    tertiaryContainer = WarmAmberContainer,
    onTertiaryContainer = OnWarmAmberContainer,
    error = EmergencyRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = IceBackground,
    onBackground = TextPrimary,
    surface = PureWhiteSurface,
    onSurface = TextPrimary,
    surfaceVariant = SoftSsnSurface,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle
)

private val CryptoCareHighContrastLightColors = lightColorScheme(
    primary = HighContrastBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC2E0FC),
    onPrimaryContainer = Color(0xFF000000),
    secondary = HighContrastGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB5E8D5),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF6B3200),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9B0),
    onTertiaryContainer = Color(0xFF000000),
    error = HighContrastErrorLight,
    onError = Color.White,
    errorContainer = Color(0xFFFFD6D6),
    onErrorContainer = Color(0xFF000000),
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE6EEF6),
    onSurfaceVariant = Color(0xFF101E2B),
    outline = HighContrastOutlineLight
)

private val CryptoCareDarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFD6E9FA),
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = Color(0xFFCDEFE2),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF3A2000),
    tertiaryContainer = Color(0xFF573300),
    onTertiaryContainer = Color(0xFFFFE5C7),
    error = EmergencyRedBright,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline
)

private val CryptoCareHighContrastDarkColors = darkColorScheme(
    primary = HighContrastPrimaryDark,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF004E8C),
    onPrimaryContainer = Color.White,
    secondary = HighContrastSecondaryDark,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF005C42),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFFFFD54F),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF6B3E00),
    onTertiaryContainer = Color.White,
    error = Color(0xFFFF8A8A),
    onError = Color.Black,
    errorContainer = Color(0xFF8C0000),
    onErrorContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF080E14),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF14212E),
    onSurfaceVariant = Color(0xFFEAF2FA),
    outline = HighContrastOutlineDark
)

val CryptoCareShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalAccessibilitySettings = staticCompositionLocalOf { AccessibilitySettings() }

@Composable
fun accessibleMinTouchHeight(baseHeight: Dp = 48.dp): Dp {
    val a11y = LocalAccessibilitySettings.current
    return if (a11y.largeTouchTargets) maxOf(baseHeight, 58.dp) else maxOf(baseHeight, 48.dp)
}

@Composable
fun CryptoCareTheme(
    accessibility: AccessibilitySettings = AccessibilitySettings(),
    content: @Composable () -> Unit
) {
    val darkTheme = when (accessibility.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colorScheme = when {
        accessibility.highContrastMode && darkTheme -> CryptoCareHighContrastDarkColors
        accessibility.highContrastMode && !darkTheme -> CryptoCareHighContrastLightColors
        darkTheme -> CryptoCareDarkColors
        else -> CryptoCareLightColors
    }

    val currentDensity = LocalDensity.current
    val effectiveDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * accessibility.fontScale).coerceIn(0.85f, 1.65f)
    )

    CompositionLocalProvider(
        LocalAccessibilitySettings provides accessibility,
        LocalDensity provides effectiveDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CryptoCareTypography,
            shapes = CryptoCareShapes,
            content = content
        )
    }
}
