package com.watchbrowser

import android.animation.ValueAnimator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext

data class WatchPalette(
    val background: Color = Color.Black,
    val surface: Color,
    val elevated: Color,
    val accent: Color,
    val accentPressed: Color,
    val text: Color,
    val secondary: Color,
    val divider: Color,
    val success: Color,
    val error: Color,
    val privateColor: Color,
    val scrim: Color,
    val onAccent: Color = Color.White,
    val radiusSmall: Int,
    val radiusLarge: Int,
    val panelStyle: ThemeId,
)

val BlackBluePalette = WatchPalette(
    background = Color.Black,
    surface = Color(0xFF14161A),
    elevated = Color(0xFF1E222A),
    accent = Color(0xFF2F80FF),
    accentPressed = Color(0xFF1E63D6),
    text = Color.White,
    secondary = Color(0xFF9AA0A8),
    divider = Color(0xFF2A2E36),
    success = Color(0xFF30D158),
    error = Color(0xFFFF453A),
    privateColor = Color(0xFFBF5AF2),
    scrim = Color.Black.copy(alpha = 0.72f),
    radiusSmall = 18,
    radiusLarge = 22,
    panelStyle = ThemeId.BLACK_BLUE,
)

val OneUiPalette = WatchPalette(
    background = Color.Black,
    surface = Color(0xFF1B1B1B),
    elevated = Color(0xFF242424),
    accent = Color(0xFF4C8DFF),
    accentPressed = Color(0xFF3D70CC),
    text = Color(0xFFF5F5F5),
    secondary = Color(0xFFA6A6A6),
    divider = Color(0xFF333333),
    success = Color(0xFF34C759),
    error = Color(0xFFFF3B30),
    privateColor = Color(0xFFAF52DE),
    scrim = Color.Black.copy(alpha = 0.72f),
    radiusSmall = 22,
    radiusLarge = 26,
    panelStyle = ThemeId.ONE_UI,
)

val LocalPalette = staticCompositionLocalOf { BlackBluePalette }
val LocalStrings = staticCompositionLocalOf { Strings(AppLang.RU) }
val LocalAnimationsEnabled = staticCompositionLocalOf { true }

val TitleStyle: TextStyle
    get() = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 21.sp,
    )

val BodyStyle: TextStyle
    get() = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
    )

val SmallStyle: TextStyle
    get() = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 12.sp,
    )

val TinyStyle: TextStyle
    get() = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        lineHeight = 11.sp,
    )

val ButtonStyle: TextStyle
    get() = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 15.sp,
    )

@Composable
fun WatchTheme(theme: ThemeId, lang: AppLang, content: @Composable () -> Unit) {
    val palette = if (theme == ThemeId.ONE_UI) OneUiPalette else BlackBluePalette
    val strings = remember(lang) { Strings(lang) }
    val context = LocalContext.current
    val animations = remember { runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true) }
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalStrings provides strings,
        LocalAnimationsEnabled provides animations,
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            content()
        }
    }
}
