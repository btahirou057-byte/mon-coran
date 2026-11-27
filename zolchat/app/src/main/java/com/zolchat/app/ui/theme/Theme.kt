package com.zolchat.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = ZolDarkGreen,
    onPrimary = ZolWhite,
    primaryContainer = Color(0xFFCFEFE0),
    onPrimaryContainer = ZolDarkGreen,
    secondary = ZolGreen,
    onSecondary = ZolWhite,
    secondaryContainer = Color(0xFFD7F7E3),
    onSecondaryContainer = Color(0xFF00391F),
    background = ZolBackground,
    onBackground = ZolText,
    surface = ZolWhite,
    onSurface = ZolText,
    surfaceVariant = Color(0xFFE8EDE6),
    onSurfaceVariant = ZolGrey,
    outline = Color(0xFFC5CCC4),
    error = Color(0xFFD93025),
)

private val DarkColors = darkColorScheme(
    primary = ZolGreen,
    onPrimary = Color(0xFF00251A),
    primaryContainer = ZolDarkGreen,
    onPrimaryContainer = ZolWhite,
    secondary = ZolGreen,
    onSecondary = Color(0xFF00251A),
    secondaryContainer = ZolBubbleMineDark,
    onSecondaryContainer = ZolNightText,
    background = ZolNight,
    onBackground = ZolNightText,
    surface = ZolNightSurface,
    onSurface = ZolNightText,
    surfaceVariant = ZolNightSurface2,
    onSurfaceVariant = Color(0xFF9AA8A1),
    outline = Color(0xFF33443D),
    error = Color(0xFFFF6B5E),
)

/** Couleurs propres aux bulles de discussion, qui changent avec le thème. */
data class ChatColors(
    val bubbleMine: Color,
    val bubbleOther: Color,
    val chatBackground: Color,
    val topBar: Color,
    val onTopBar: Color,
)

val LocalChatColors = compositionLocalOf {
    ChatColors(ZolBubbleMine, ZolBubbleOther, Color(0xFFECE9E1), ZolDarkGreen, ZolWhite)
}

private val ZolTypography = Typography(
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontSize = 11.sp),
)

@Composable
fun ZolChatTheme(themeMode: String = "system", content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkColors else LightColors
    val chatColors = if (dark) {
        ChatColors(ZolBubbleMineDark, ZolBubbleOtherDark, ZolNight, ZolNightSurface, ZolNightText)
    } else {
        ChatColors(ZolBubbleMine, ZolBubbleOther, Color(0xFFECE9E1), ZolDarkGreen, ZolWhite)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = chatColors.topBar.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = colors.background.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalChatColors provides chatColors) {
        MaterialTheme(colorScheme = colors, typography = ZolTypography, content = content)
    }
}
