package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val MetroplayDarkColorScheme = darkColorScheme(
    primary = MetroEmerald,
    onPrimary = MetroOnEmerald,
    primaryContainer = MetroEmeraldContainer,
    onPrimaryContainer = MetroEmerald,
    secondary = MetroGreen,
    onSecondary = MetroOnEmerald,
    secondaryContainer = SurfaceContainerHigh,
    onSecondaryContainer = TextPrimary,
    tertiary = MetroEmerald,
    onTertiary = MetroOnEmerald,
    background = SurfaceVoid,
    onBackground = TextPrimary,
    surface = SurfaceVoid,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SurfaceVoid,
    surfaceContainerLow = SurfaceElevated,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    surfaceContainerHighest = SurfaceContainerHighest,
    outline = OutlineSubtle,
    outlineVariant = OutlineBright,
    error = ErrorRose,
    onError = SurfaceVoid,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorRose
)

val MetroplayShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MetroplayTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            window?.let {
                WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = false
                WindowCompat.getInsetsController(it, view).isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = MetroplayDarkColorScheme,
        typography = MetroplayTypography,
        shapes = MetroplayShapes,
        content = content
    )
}
