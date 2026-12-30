package com.smartcontrol.next.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.smartcontrol.next.data.prefs.ThemeMode

val BrandEmerald = Color(0xFF00A870)
val BrandEmeraldDark = Color(0xFF2EE09A)
val BrandEmeraldContainerLight = Color(0xFFE5F7F0)
val BrandEmeraldContainerDark = Color(0xFF14352B)
val BrandTeal = Color(0xFF0B8A9F)
val AmberWarn = Color(0xFFE08C00)
val CrimsonError = Color(0xFFD93F4C)

private val LightColors = lightColorScheme(
    primary = BrandEmerald,
    onPrimary = Color.White,
    primaryContainer = BrandEmeraldContainerLight,
    onPrimaryContainer = Color(0xFF004F33),
    secondary = BrandTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1F3F6),
    onSecondaryContainer = Color(0xFF003B45),
    background = Color(0xFFF4F6F8),
    onBackground = Color(0xFF111820),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111820),
    surfaceVariant = Color(0xFFEAEEF2),
    onSurfaceVariant = Color(0xFF5D6A77),
    outlineVariant = Color(0xFFDDE3E9),
    error = CrimsonError,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = BrandEmeraldDark,
    onPrimary = Color(0xFF003824),
    primaryContainer = BrandEmeraldContainerDark,
    onPrimaryContainer = Color(0xFFA7F3D5),
    secondary = Color(0xFF66D1E2),
    onSecondary = Color(0xFF00363E),
    secondaryContainer = Color(0xFF12363D),
    onSecondaryContainer = Color(0xFFB7ECF5),
    background = Color(0xFF0D1114),
    onBackground = Color(0xFFE8EEF2),
    surface = Color(0xFF161C21),
    onSurface = Color(0xFFE8EEF2),
    surfaceVariant = Color(0xFF20282F),
    onSurfaceVariant = Color(0xFF93A1AF),
    outlineVariant = Color(0xFF2B353E),
    error = Color(0xFFFF7A85),
    onError = Color(0xFF470811)
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun SmartControlTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
