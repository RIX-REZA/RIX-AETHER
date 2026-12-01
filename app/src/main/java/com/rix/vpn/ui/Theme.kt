package com.rix.vpn.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.rix.vpn.data.ThemeMode

/**
 * One palette, two skins.
 *
 * Every screen reads colours through [RixColors], whose properties are
 * composable getters over [LocalRixPalette]; that is why adding the light skin
 * did not require touching the ~90 call sites that already said
 * `RixColors.Surface`.
 */
data class RixPalette(
    val isDark: Boolean,
    val background: Color,
    val backgroundLift: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val stroke: Color,
    val teal: Color,
    val tealDeep: Color,
    /** The light end of the accent gradient, for orbs and highlights. */
    val tealLift: Color,
    val text: Color,
    val textMuted: Color,
    val danger: Color,
    val warning: Color,
    /** Text/icon colour drawn on top of the accent. */
    val onAccent: Color,
    /** Opacity of the decorative background wells; lower in light mode. */
    val wellTeal: Float
)

/**
 * The 1.0.9 skin, "aurora": a colder, deeper base and an azure-to-deep-blue
 * accent. 1.0.8 was teal on near-black; the layout is the same, but the
 * gradient reads as light moving through the orb instead of a flat fill, and
 * the muted text has enough contrast on the darker surface to stay legible.
 */
val RixDarkPalette = RixPalette(
    isDark = true,
    background = Color(0xFF05070F),
    backgroundLift = Color(0xFF080C18),
    surface = Color(0xFF0D1324),
    surfaceHigh = Color(0xFF141C31),
    stroke = Color(0xFF23304B),
    teal = Color(0xFF53A6FF),
    tealDeep = Color(0xFF3B5BFF),
    tealLift = Color(0xFF7AD8FF),
    text = Color(0xFFEDF3FF),
    textMuted = Color(0xFF8C9AB8),
    danger = Color(0xFFFF6B81),
    warning = Color(0xFFFFC46B),
    onAccent = Color(0xFF04101F),
    wellTeal = 0.12f
)

val RixLightPalette = RixPalette(
    isDark = false,
    background = Color(0xFFF2F6FC),
    backgroundLift = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFF7FAFF),
    stroke = Color(0xFFD9E3F2),
    teal = Color(0xFF1D6FE8),
    tealDeep = Color(0xFF2F4CE0),
    tealLift = Color(0xFF4FA8FF),
    text = Color(0xFF101A2E),
    textMuted = Color(0xFF5E6C86),
    danger = Color(0xFFD62B4B),
    warning = Color(0xFFA96B05),
    onAccent = Color(0xFFFFFFFF),
    wellTeal = 0.08f
)

val LocalRixPalette = staticCompositionLocalOf { RixDarkPalette }

/**
 * Colour accessor kept as an object so existing call sites stay unchanged.
 *
 * The getters are `@ReadOnlyComposable`, which is legal because each one only
 * reads a composition local; Compose therefore records the dependency and every
 * screen recomposes when the skin changes.
 */
object RixColors {
    val isDark: Boolean @Composable @ReadOnlyComposable get() = LocalRixPalette.current.isDark
    val Background: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.background
    val BackgroundLift: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.backgroundLift
    val Surface: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.surface
    val SurfaceHigh: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.surfaceHigh
    val Stroke: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.stroke
    val Teal: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.teal
    val TealDeep: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.tealDeep
    val TealLift: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.tealLift
    val Text: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.text
    val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.textMuted
    val Danger: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.danger
    val Warning: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.warning
    val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalRixPalette.current.onAccent
}

private fun schemeFor(p: RixPalette) = if (p.isDark) {
    darkColorScheme(
        primary = p.teal,
        onPrimary = p.onAccent,
        primaryContainer = p.tealDeep,
        onPrimaryContainer = p.text,
        secondary = p.teal,
        onSecondary = p.onAccent,
        background = p.background,
        onBackground = p.text,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.surfaceHigh,
        onSurfaceVariant = p.textMuted,
        outline = p.stroke,
        error = p.danger,
        onError = Color(0xFF2A0010)
    )
} else {
    lightColorScheme(
        primary = p.teal,
        onPrimary = p.onAccent,
        primaryContainer = p.tealDeep,
        onPrimaryContainer = Color.White,
        secondary = p.teal,
        onSecondary = p.onAccent,
        background = p.background,
        onBackground = p.text,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.surfaceHigh,
        onSurfaceVariant = p.textMuted,
        outline = p.stroke,
        error = p.danger,
        onError = Color.White
    )
}

private val RixTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

/**
 * Applies the skin, the language and the direction they imply.
 *
 * The direction is pinned rather than left to the device locale: the screens are
 * Persian by default and the phone may well be set to English, which would lay
 * every Persian row out left-to-right. Picking a language now picks the
 * direction with it, so English reads left-to-right and Persian right-to-left.
 * Text that must stay left-to-right whatever the language -- addresses, ports,
 * logs -- opts out locally with `textDirection = TextDirection.Ltr`.
 *
 * Status- and navigation-bar icon colours are flipped with the skin, otherwise
 * light mode would draw white clock glyphs on a white bar.
 */
@Composable
fun RixTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    en: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (dark) RixDarkPalette else RixLightPalette

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    val strings = remember(en) { Strings(en) }

    CompositionLocalProvider(
        LocalRixPalette provides palette,
        LocalStrings provides strings,
        LocalLayoutDirection provides if (en) LayoutDirection.Ltr else LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = schemeFor(palette),
            typography = RixTypography,
            content = content
        )
    }
}