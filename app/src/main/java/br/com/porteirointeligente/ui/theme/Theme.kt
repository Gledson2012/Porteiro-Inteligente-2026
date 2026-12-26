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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalIsDarkBrutalTheme = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = BrutalYellow,
    onPrimary = BrutalInk,
    primaryContainer = BrutalYellowDark,
    onPrimaryContainer = BrutalYellow,
    secondary = BrutalMint,
    onSecondary = BrutalInk,
    secondaryContainer = BrutalMintDark,
    onSecondaryContainer = BrutalMint,
    tertiary = BrutalCyan,
    onTertiary = BrutalInk,
    tertiaryContainer = BrutalCyanDark,
    onTertiaryContainer = BrutalCyan,
    error = BrutalCoral,
    onError = BrutalInk,
    errorContainer = BrutalCoralDark,
    onErrorContainer = Color(0xFFFFD6D6),
    background = SurfaceDark,
    onBackground = TextOnDark,
    surface = SurfaceContainerDark,
    onSurface = TextOnDark,
    surfaceContainerLowest = SurfaceDark,
    surfaceContainerLow = SurfaceContainerLowD,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = Color(0xFF2F3342),
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    inverseSurface = SurfaceLight,
    inverseOnSurface = TextOnLight,
    inversePrimary = BrutalCobalt,
    surfaceTint = Color.Transparent
)

private val LightColorScheme = lightColorScheme(
    primary = BrutalCobalt,
    onPrimary = Color.White,
    primaryContainer = BrutalYellow,
    onPrimaryContainer = BrutalInk,
    secondary = BrutalMintDeep,
    onSecondary = Color.White,
    secondaryContainer = BrutalMintLight,
    onSecondaryContainer = BrutalInk,
    tertiary = BrutalCyanDeep,
    onTertiary = Color.White,
    tertiaryContainer = BrutalCyanLight,
    onTertiaryContainer = BrutalInk,
    error = BrutalCoralDeep,
    onError = Color.White,
    errorContainer = BrutalCoralLight,
    onErrorContainer = BrutalInk,
    background = SurfaceLight,
    onBackground = TextOnLight,
    surface = SurfaceContainer,
    onSurface = TextOnLight,
    surfaceContainerLowest = SurfaceContainer,
    surfaceContainerLow = SurfaceContainerLowL,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceElevatedLight,
    surfaceContainerHighest = Color(0xFFE0D7BF),
    surfaceVariant = SurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    inverseSurface = SurfaceDark,
    inverseOnSurface = TextOnDark,
    inversePrimary = BrutalYellow,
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

    CompositionLocalProvider(LocalIsDarkBrutalTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
