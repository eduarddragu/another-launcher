package dev.eduarddragu.anotherlauncher.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors =
  lightColorScheme(
    primary = Light.accent,
    onPrimary = Light.background,
    primaryContainer = Light.accentContainer,
    onPrimaryContainer = Light.text,
    secondary = Light.butter,
    onSecondary = Light.background,
    secondaryContainer = Light.accentContainer,
    onSecondaryContainer = Light.text,
    background = Light.background,
    onBackground = Light.text,
    surface = Light.background,
    onSurface = Light.text,
    surfaceVariant = Light.subtle,
    onSurfaceVariant = Light.muted,
    surfaceContainerLowest = Light.background,
    surfaceContainerLow = Light.subtle,
    surfaceContainer = Light.subtle,
    surfaceContainerHigh = Light.subtle,
    surfaceContainerHighest = Light.border,
    outline = Light.borderStrong,
    outlineVariant = Light.border,
    surfaceTint = Color.Transparent,
  )

private val DarkColors =
  darkColorScheme(
    primary = Dark.accent,
    onPrimary = Dark.background,
    primaryContainer = Dark.accentContainer,
    onPrimaryContainer = Dark.text,
    secondary = Dark.butter,
    onSecondary = Dark.background,
    secondaryContainer = Dark.accentContainer,
    onSecondaryContainer = Dark.text,
    background = Dark.background,
    onBackground = Dark.text,
    surface = Dark.background,
    onSurface = Dark.text,
    surfaceVariant = Dark.subtle,
    onSurfaceVariant = Dark.muted,
    surfaceContainerLowest = Dark.background,
    surfaceContainerLow = Dark.subtle,
    surfaceContainer = Dark.subtle,
    surfaceContainerHigh = Dark.subtle,
    surfaceContainerHighest = Dark.borderStrong,
    outline = Dark.borderStrong,
    outlineVariant = Dark.borderStrong,
    surfaceTint = Color.Transparent,
  )

/** Controls are medium, every tile is large. */
private val AppShapes = Shapes(extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(24.dp))

private val LightType = typography(dark = false)
private val DarkType = typography(dark = true)

/** Fixed brand palette: dynamic (wallpaper) colors are deliberately off. */
@Composable
fun LauncherTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, typography = if (darkTheme) DarkType else LightType, shapes = AppShapes, content = content)
}
