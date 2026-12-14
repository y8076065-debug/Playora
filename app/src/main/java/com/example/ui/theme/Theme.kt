package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeVariant(val label: String) {
    WARM_IVORY("Light Glass (Default)"),
    CRISP_ALABASTER("Crisp Alabaster"),
    LAVENDER_MIST("Lavender Mist"),
    SYSTEM("Follow System (Light-First)")
}

enum class AccentPalette(
    val label: String,
    val primary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color
) {
    LAVENDER(
        label = "Soft Lavender",
        primary = PrimaryLavender,
        primaryContainer = SoftLavender,
        secondary = BlueAccent,
        secondaryContainer = SkyBlue
    ),
    SKY_BLUE(
        label = "Sky Blue",
        primary = BlueAccent,
        primaryContainer = SkyBlue,
        secondary = PrimaryLavender,
        secondaryContainer = SoftLavender
    ),
    CORAL_PEACH(
        label = "Peach Coral",
        primary = CoralAccent,
        primaryContainer = Peach,
        secondary = BlueAccent,
        secondaryContainer = SkyBlue
    ),
    SOFT_TEAL(
        label = "Soft Cyan",
        primary = CyanAccent,
        primaryContainer = SoftCyan,
        secondary = PrimaryLavender,
        secondaryContainer = SoftLavender
    )
}

@Immutable
data class PlayoraExtendedColors(
    val skyBlue: Color = SkyBlue,
    val blueAccent: Color = BlueAccent,
    val peach: Color = Peach,
    val coralAccent: Color = CoralAccent,
    val softCyan: Color = SoftCyan,
    val cyanAccent: Color = CyanAccent,
    val softLavender: Color = SoftLavender,
    val secondaryBackground: Color = SecondaryGlassBackground,
    val glassSurface: Color = GlassSurfaceTranslucent,
    val glassSoftSurface: Color = GlassSurfaceSoftTint,
    val glassBorder: Color = GlassBorder,
    val success: Color = SuccessGreen,
    val successContainer: Color = SuccessGreenContainer,
    val warning: Color = WarningAmber,
    val warningContainer: Color = WarningAmberContainer,
    val divider: Color = DividerSubtle,
    val secondaryText: Color = SecondaryText,
    val reducedMotion: Boolean = false,
    val opaqueGlassFallback: Boolean = false
)

val LocalPlayoraExtended = staticCompositionLocalOf { PlayoraExtendedColors() }

val PlayoraShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun PlayoraTheme(
    themeVariant: ThemeVariant = ThemeVariant.WARM_IVORY,
    accentPalette: AccentPalette = AccentPalette.LAVENDER,
    reducedMotion: Boolean = false,
    opaqueGlassFallback: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val backgroundColor = when (themeVariant) {
        ThemeVariant.WARM_IVORY -> IvoryBackground
        ThemeVariant.CRISP_ALABASTER -> AlabasterBackground
        ThemeVariant.LAVENDER_MIST -> LavenderMistBackground
        ThemeVariant.SYSTEM -> if (systemDark) SecondaryGlassBackground else IvoryBackground
    }

    val colorScheme = lightColorScheme(
        primary = accentPalette.primary,
        onPrimary = Color.White,
        primaryContainer = accentPalette.primaryContainer,
        onPrimaryContainer = MainText,
        secondary = accentPalette.secondary,
        onSecondary = Color.White,
        secondaryContainer = accentPalette.secondaryContainer,
        onSecondaryContainer = MainText,
        tertiary = CoralAccent,
        onTertiary = Color.White,
        tertiaryContainer = Peach,
        onTertiaryContainer = MainText,
        background = backgroundColor,
        onBackground = MainText,
        surface = PureSurface,
        onSurface = MainText,
        surfaceVariant = SoftLavenderSurface,
        onSurfaceVariant = SecondaryText,
        surfaceContainerLowest = PureSurface,
        surfaceContainerLow = ElevatedCreamSurface,
        surfaceContainer = SoftLavenderSurface,
        surfaceContainerHigh = SoftLavender,
        outline = GlassBorder,
        outlineVariant = DividerSubtle,
        error = ErrorRed,
        onError = Color.White,
        errorContainer = ErrorRedContainer,
        onErrorContainer = MainText
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }
    }

    val extended = PlayoraExtendedColors(
        reducedMotion = reducedMotion,
        opaqueGlassFallback = opaqueGlassFallback
    )

    CompositionLocalProvider(LocalPlayoraExtended provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PlayoraTypography,
            shapes = PlayoraShapes,
            content = content
        )
    }
}
