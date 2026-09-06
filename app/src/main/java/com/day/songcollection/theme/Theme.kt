package com.day.songcollection.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class ExtendedColors(
    val bgApp: Color,
    val bgCard: Color,
    val bgCardSub: Color,
    val border: Color,
    val borderSubtle: Color,
    val textMain: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val primary: Color,
    val surfaceSubtle: Color,
    val badgeGoldBg: Color,
    val badgeGoldText: Color,
    val isDark: Boolean
)

val LocalExtendedColors = staticCompositionLocalOf {
    ExtendedColors(
        bgApp = BgAppLight,
        bgCard = BgCardLight,
        bgCardSub = BgCardSubLight,
        border = BorderLight,
        borderSubtle = BorderSubtleLight,
        textMain = TextMainLight,
        textMuted = TextMutedLight,
        textSubtle = TextSubtleLight,
        primary = PrimaryLight,
        surfaceSubtle = SurfaceSubtleLight,
        badgeGoldBg = BadgeGoldBgLight,
        badgeGoldText = BadgeGoldTextLight,
        isDark = false
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    secondary = BrandGreen,
    tertiary = BrandPurple,
    background = BgAppDark,
    surface = BgCardDark,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = TextMainDark,
    onSurface = TextMainDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    secondary = BrandGreen,
    tertiary = BrandPurple,
    background = BgAppLight,
    surface = BgCardLight,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = TextMainLight,
    onSurface = TextMainLight
)

@Composable
fun SongCollectionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        ExtendedColors(
            bgApp = BgAppDark,
            bgCard = BgCardDark,
            bgCardSub = BgCardSubDark,
            border = BorderDark,
            borderSubtle = BorderSubtleDark,
            textMain = TextMainDark,
            textMuted = TextMutedDark,
            textSubtle = TextSubtleDark,
            primary = PrimaryDark,
            surfaceSubtle = SurfaceSubtleDark,
            badgeGoldBg = BadgeGoldBgDark,
            badgeGoldText = BadgeGoldTextDark,
            isDark = true
        )
    } else {
        ExtendedColors(
            bgApp = BgAppLight,
            bgCard = BgCardLight,
            bgCardSub = BgCardSubLight,
            border = BorderLight,
            borderSubtle = BorderSubtleLight,
            textMain = TextMainLight,
            textMuted = TextMutedLight,
            textSubtle = TextSubtleLight,
            primary = PrimaryLight,
            surfaceSubtle = SurfaceSubtleLight,
            badgeGoldBg = BadgeGoldBgLight,
            badgeGoldText = BadgeGoldTextLight,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = extendedColors.bgApp.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

object SongTheme {
    val colors: ExtendedColors
        @Composable
        get() = LocalExtendedColors.current
}
