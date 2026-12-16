package co.tusome.cbe.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import co.tusome.cbe.i18n.AppLanguage

private val TusomeLight = lightColorScheme(
    primary = TusomePalette.PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = TusomePalette.SurfaceSoftBlueLight,
    onPrimaryContainer = TusomePalette.DeepNavy,
    secondary = TusomePalette.SecondaryBlue,
    onSecondary = Color.White,
    secondaryContainer = TusomePalette.InfoContainerLight,
    onSecondaryContainer = TusomePalette.DeepNavy,
    tertiary = TusomePalette.WarmOrange,
    onTertiary = TusomePalette.DeepNavy,
    tertiaryContainer = TusomePalette.WarningContainerLight,
    onTertiaryContainer = TusomePalette.DeepNavy,
    background = TusomePalette.BackgroundLight,
    onBackground = TusomePalette.PrimaryTextLight,
    surface = TusomePalette.SurfaceLight,
    onSurface = TusomePalette.PrimaryTextLight,
    surfaceVariant = TusomePalette.SurfaceNeutralLight,
    onSurfaceVariant = TusomePalette.SecondaryTextLight,
    outline = TusomePalette.OutlineLight,
    error = TusomePalette.Error,
    onError = Color.White,
    errorContainer = TusomePalette.ErrorContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val TusomeDark = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF081F44),
    primaryContainer = TusomePalette.PrimaryBlue,
    onPrimaryContainer = Color(0xFFEAF2FD),
    secondary = Color(0xFF93C5FD),
    onSecondary = TusomePalette.DeepNavy,
    secondaryContainer = TusomePalette.SurfaceElevatedDark,
    onSecondaryContainer = Color(0xFFEAF2FD),
    tertiary = Color(0xFFFBBF24),
    onTertiary = TusomePalette.DeepNavy,
    tertiaryContainer = TusomePalette.WarningContainerDark,
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = TusomePalette.BackgroundDark,
    onBackground = TusomePalette.PrimaryTextDark,
    surface = TusomePalette.SurfaceDark,
    onSurface = TusomePalette.PrimaryTextDark,
    surfaceVariant = TusomePalette.SurfaceElevatedDark,
    onSurfaceVariant = TusomePalette.SecondaryTextDark,
    outline = TusomePalette.OutlineDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = TusomePalette.ErrorContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

object TusomeTheme {
    val colors: TusomeSemanticColors
        @Composable get() = LocalTusomeColors.current
}

@Composable
fun TusomeTheme(
    darkTheme: Boolean = false,
    largeText: Boolean = false,
    reducedMotion: Boolean = false,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(
        LocalTusomeColors provides semanticColors,
        LocalAppLanguage provides language,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) TusomeDark else TusomeLight,
            typography = tusomeTypography(largeText = largeText),
            shapes = TusomeShapes,
            content = content
        )
    }
}
