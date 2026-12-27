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
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = SlateSecondary,
    onSecondary = Color.White,
    secondaryContainer = SlateContainerLight,
    onSecondaryContainer = OnSurfaceLight,
    tertiary = AmberSettlement,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = AmberSettlement,
    error = DeductionRed,
    onError = Color.White,
    errorContainer = DeductionContainerLight,
    onErrorContainer = DeductionRed,
    background = SurfaceBgLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceCardLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineLight.copy(alpha = 0.6f)
)

private val DarkColors = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = Color(0xFF002116),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = Color(0xFF10201B),
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = OnSurfaceDark,
    tertiary = AmberSettlementDark,
    onTertiary = Color(0xFF2B1B00),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberSettlementDark,
    error = DeductionRedDark,
    onError = Color(0xFF2B0000),
    errorContainer = DeductionContainerDark,
    onErrorContainer = DeductionRedDark,
    background = SurfaceBgDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceCardDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineDark.copy(alpha = 0.6f)
)

@Immutable
data class RideLedgerExtras(
    val isDark: Boolean,
    val settlementFg: Color,
    val settlementBg: Color,
    val positiveFg: Color,
    val positiveBg: Color,
    val deductionFg: Color,
    val deductionBg: Color,
    val pathaoFg: Color,
    val pathaoBg: Color,
    val indriveFg: Color,
    val indriveBg: Color,
    val uberFg: Color,
    val uberBg: Color,
    val homuchFg: Color,
    val homuchBg: Color
)

private val LightExtras = RideLedgerExtras(
    isDark = false,
    settlementFg = AmberSettlement,
    settlementBg = AmberContainerLight,
    positiveFg = EmeraldPrimary,
    positiveBg = EmeraldContainerLight,
    deductionFg = DeductionRed,
    deductionBg = DeductionContainerLight,
    pathaoFg = PathaoAccent,
    pathaoBg = PathaoBgLight,
    indriveFg = IndriveAccent,
    indriveBg = IndriveBgLight,
    uberFg = UberAccent,
    uberBg = UberBgLight,
    homuchFg = HomuchAccent,
    homuchBg = HomuchBgLight
)

private val DarkExtras = RideLedgerExtras(
    isDark = true,
    settlementFg = AmberSettlementDark,
    settlementBg = AmberContainerDark,
    positiveFg = EmeraldPrimaryDark,
    positiveBg = EmeraldContainerDark,
    deductionFg = DeductionRedDark,
    deductionBg = DeductionContainerDark,
    pathaoFg = Color(0xFFFB7185),
    pathaoBg = PathaoBgDark,
    indriveFg = IndriveAccentBright,
    indriveBg = IndriveBgDark,
    uberFg = UberAccentDark,
    uberBg = UberBgDark,
    homuchFg = Color(0xFF38BDF8),
    homuchBg = HomuchBgDark
)

val LocalRideLedgerExtras = staticCompositionLocalOf { LightExtras }

val RideLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RideLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val extras = if (darkTheme) DarkExtras else LightExtras

    CompositionLocalProvider(LocalRideLedgerExtras provides extras) {
        MaterialTheme(
            colorScheme = colors,
            typography = RideLedgerTypography,
            shapes = RideLedgerShapes,
            content = content
        )
    }
}
