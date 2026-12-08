package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class EarnIraqExtendedColors(
    val gold: Color,
    val goldBright: Color,
    val goldContainer: Color,
    val onGold: Color,
    val navyHeroStart: Color,
    val navyHeroEnd: Color,
    val purpleAccent: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val cardBorder: Color,
    val asiacell: Color,
    val zain: Color,
    val korek: Color
)

private val DarkExtendedColors = EarnIraqExtendedColors(
    gold = GoldPrimary,
    goldBright = GoldBright,
    goldContainer = GoldContainerDark,
    onGold = NavyDeep,
    navyHeroStart = NavyDeep,
    navyHeroEnd = Color(0xFF341878),
    purpleAccent = PurpleGlow,
    success = SuccessGreen,
    successContainer = SuccessContainerDark,
    warning = WarningAmber,
    warningContainer = WarningContainerDark,
    danger = DangerRed,
    dangerContainer = DangerContainerDark,
    info = InfoCyan,
    infoContainer = InfoContainerDark,
    cardBorder = NavyBorder,
    asiacell = AsiacellCrimson,
    zain = ZainTeal,
    korek = KorekOrange
)

private val LightExtendedColors = EarnIraqExtendedColors(
    gold = GoldDeep,
    goldBright = GoldPrimary,
    goldContainer = GoldContainerLight,
    onGold = Color.White,
    navyHeroStart = NavyDeep,
    navyHeroEnd = PurpleRoyal,
    purpleAccent = PurpleRoyal,
    success = Color(0xFF059669),
    successContainer = SuccessContainerLight,
    warning = Color(0xFFD97706),
    warningContainer = WarningContainerLight,
    danger = Color(0xFFDC2626),
    dangerContainer = DangerContainerLight,
    info = Color(0xFF0284C7),
    infoContainer = InfoContainerLight,
    cardBorder = OutlineLight,
    asiacell = AsiacellCrimson,
    zain = ZainTeal,
    korek = KorekOrange
)

val LocalExtendedColors = staticCompositionLocalOf { DarkExtendedColors }

private val EarnIraqDarkColorScheme = darkColorScheme(
    primary = GoldBright,
    onPrimary = NavyDeep,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = GoldShimmer,
    secondary = PurpleGlow,
    onSecondary = NavyVoid,
    secondaryContainer = PurpleDeepContainer,
    onSecondaryContainer = PurpleSoft,
    tertiary = InfoCyan,
    onTertiary = NavyVoid,
    background = NavyVoid,
    onBackground = InkOnDark,
    surface = NavySurface,
    onSurface = InkOnDark,
    surfaceVariant = NavyCard,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = NavyVoid,
    surfaceContainerLow = NavyDeep,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavyCard,
    surfaceContainerHighest = NavyElevated,
    outline = NavyBorder,
    outlineVariant = Color(0xFF1E2D55),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val EarnIraqLightColorScheme = lightColorScheme(
    primary = PurpleRoyal,
    onPrimary = Color.White,
    primaryContainer = PurpleSoft,
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = GoldDeep,
    onSecondary = Color.White,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = Color(0xFF4A3604),
    tertiary = NavyElevated,
    onTertiary = Color.White,
    background = IvoryCanvas,
    onBackground = InkNavy,
    surface = IvorySurface,
    onSurface = InkNavy,
    surfaceVariant = IvoryCardVariant,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F9FD),
    surfaceContainer = IvorySurface,
    surfaceContainerHigh = IvoryCardVariant,
    surfaceContainerHighest = Color(0xFFE3E7F7),
    outline = OutlineLight,
    outlineVariant = Color(0xFFE2E6F3),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = DangerContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

val EarnIraqShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object EarnIraqTheme {
    val extended: EarnIraqExtendedColors
        @Composable get() = LocalExtendedColors.current
}

@Composable
fun EarnIraqAppTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) EarnIraqDarkColorScheme else EarnIraqLightColorScheme
    val extended = if (useDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalExtendedColors provides extended
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EarnIraqTypography,
            shapes = EarnIraqShapes,
            content = content
        )
    }
}
