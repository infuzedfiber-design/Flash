package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = FiberCyan,
    onPrimary = ObsidianBg,
    primaryContainer = FiberCyanDim,
    onPrimaryContainer = FiberCyan,
    secondary = BrazilEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF0E3323),
    onSecondaryContainer = BrazilEmerald,
    tertiary = CautionAmber,
    onTertiary = ObsidianBg,
    tertiaryContainer = Color(0xFF3A2909),
    onTertiaryContainer = CautionAmber,
    error = AlertRed,
    onError = ObsidianBg,
    errorContainer = Color(0xFF3D131A),
    onErrorContainer = AlertRed,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    outline = SlateOutline,
    outlineVariant = Color(0xFF1F2A38)
)

private val LightColorScheme = lightColorScheme(
    primary = FiberCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF003D33),
    secondary = Color(0xFF0F8A4D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F7E5),
    onSecondaryContainer = Color(0xFF073A20),
    tertiary = Color(0xFFB36B00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE7C2),
    onTertiaryContainer = Color(0xFF422400),
    error = Color(0xFFC62839),
    onError = Color.White,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = Color(0xFFDCE6EE),
    outline = LightOutline,
    outlineVariant = Color(0xFFDCE5ED)
)

@Composable
fun OntFlashTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
