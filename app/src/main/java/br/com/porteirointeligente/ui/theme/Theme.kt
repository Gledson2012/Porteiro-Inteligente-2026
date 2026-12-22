package br.com.porteirointeligente.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = ConciergeAmberDark,
    onPrimary = Color(0xFF1A1205),
    primaryContainer = ConciergeAmberContainerD,
    onPrimaryContainer = ConciergeAmberOnContainerD,
    secondary = ConciergeEmeraldDark,
    onSecondary = Color(0xFF061A12),
    secondaryContainer = ConciergeEmeraldContainerD,
    onSecondaryContainer = ConciergeEmeraldOnContainerD,
    tertiary = ConciergeSlateBlueDark,
    onTertiary = Color(0xFF081A2A),
    tertiaryContainer = ConciergeSlateBlueContainerD,
    onTertiaryContainer = ConciergeSlateBlueOnContainerD,
    error = Color(0xFFE56B6F),
    onError = Color(0xFF2B080B),
    errorContainer = Color(0xFF3A161A),
    onErrorContainer = Color(0xFFFFD6D9),
    background = SurfaceDark,
    onBackground = TextOnDark,
    surface = SurfaceContainerDark,
    onSurface = TextOnDark,
    surfaceContainerLowest = SurfaceDark,
    surfaceContainerLow = SurfaceContainerLowD,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = Color(0xFF252D3B),
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    inverseSurface = SurfaceLight,
    inverseOnSurface = TextOnLight,
    inversePrimary = ConciergeAmberLight,
    surfaceTint = Color.Transparent
)

private val LightColorScheme = lightColorScheme(
    primary = ConciergeAmberLight,
    onPrimary = Color.White,
    primaryContainer = ConciergeAmberContainerL,
    onPrimaryContainer = ConciergeAmberOnContainerL,
    secondary = ConciergeEmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = ConciergeEmeraldContainerL,
    onSecondaryContainer = ConciergeEmeraldOnContainerL,
    tertiary = ConciergeSlateBlueLight,
    onTertiary = Color.White,
    tertiaryContainer = ConciergeSlateBlueContainerL,
    onTertiaryContainer = ConciergeSlateBlueOnContainerL,
    error = Color(0xFFC23B47),
    onError = Color.White,
    errorContainer = RoseLight,
    onErrorContainer = Color(0xFF6B141D),
    background = SurfaceLight,
    onBackground = TextOnLight,
    surface = SurfaceContainer,
    onSurface = TextOnLight,
    surfaceContainerLowest = SurfaceContainer,
    surfaceContainerLow = SurfaceContainerLowL,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceElevatedLight,
    surfaceContainerHighest = Color(0xFFE4E1D7),
    surfaceVariant = SurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    inverseSurface = SurfaceDark,
    inverseOnSurface = TextOnDark,
    inversePrimary = ConciergeAmberDark,
    surfaceTint = Color.Transparent
)

@Composable
fun PorteiroInteligenteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
