package co.tusome.cbe.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import co.tusome.cbe.i18n.AppLanguage

object TusomeSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

val TusomeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class TusomeSemanticColors(
    val isDark: Boolean,
    val deepNavy: Color,
    val softBlueSurface: Color,
    val softOrangeSurface: Color,
    val neutralSurface: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val infoContainer: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val warmAccent: Color,
    val cardBorder: Color
)

val LightSemanticColors = TusomeSemanticColors(
    isDark = false,
    deepNavy = TusomePalette.DeepNavy,
    softBlueSurface = TusomePalette.SurfaceSoftBlueLight,
    softOrangeSurface = TusomePalette.WarningContainerLight,
    neutralSurface = TusomePalette.SurfaceNeutralLight,
    success = TusomePalette.Success,
    onSuccess = Color.White,
    successContainer = TusomePalette.SuccessContainerLight,
    warning = TusomePalette.Warning,
    onWarning = Color.White,
    warningContainer = TusomePalette.WarningContainerLight,
    infoContainer = TusomePalette.InfoContainerLight,
    primaryText = TusomePalette.PrimaryTextLight,
    secondaryText = TusomePalette.SecondaryTextLight,
    warmAccent = TusomePalette.WarmOrange,
    cardBorder = TusomePalette.OutlineLight
)

val DarkSemanticColors = TusomeSemanticColors(
    isDark = true,
    deepNavy = TusomePalette.DeepNavy,
    softBlueSurface = TusomePalette.SurfaceSoftBlueDark,
    softOrangeSurface = TusomePalette.WarningContainerDark,
    neutralSurface = TusomePalette.SurfaceElevatedDark,
    success = Color(0xFF34D399),
    onSuccess = Color(0xFF042F1E),
    successContainer = TusomePalette.SuccessContainerDark,
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF2B1902),
    warningContainer = TusomePalette.WarningContainerDark,
    infoContainer = TusomePalette.InfoContainerDark,
    primaryText = TusomePalette.PrimaryTextDark,
    secondaryText = TusomePalette.SecondaryTextDark,
    warmAccent = Color(0xFFFBBF24),
    cardBorder = TusomePalette.OutlineDark
)

val LocalTusomeColors = compositionLocalOf { LightSemanticColors }
val LocalAppLanguage = compositionLocalOf { AppLanguage.ENGLISH }
val LocalReducedMotion = compositionLocalOf { false }
