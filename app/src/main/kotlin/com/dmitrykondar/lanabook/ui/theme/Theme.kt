package com.dmitrykondar.lanabook.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightScheme =
  lightColorScheme(
    primary = LightTokens.thread,
    onPrimary = Color.White,
    primaryContainer = LightTokens.threadSoft,
    onPrimaryContainer = LightTokens.onThreadSoft,
    secondary = LightTokens.thread,
    onSecondary = Color.White,
    secondaryContainer = LightTokens.threadSoft,
    onSecondaryContainer = LightTokens.onThreadSoft,
    background = LightTokens.ground,
    onBackground = LightTokens.ink,
    surface = LightTokens.ground,
    onSurface = LightTokens.ink,
    surfaceVariant = LightTokens.surface2,
    onSurfaceVariant = LightTokens.ink2,
    surfaceContainerLowest = LightTokens.surface,
    surfaceContainerLow = LightTokens.surface,
    surfaceContainer = LightTokens.surface2,
    surfaceContainerHigh = LightTokens.surface2,
    surfaceContainerHighest = LightTokens.surface2,
    outline = LightTokens.outline,
    outlineVariant = LightTokens.line,
    error = LightTokens.error,
    inverseSurface = LightTokens.ink,
    inverseOnSurface = LightTokens.ground,
    inversePrimary = DarkTokens.thread,
  )

private val DarkScheme =
  darkColorScheme(
    primary = DarkTokens.thread,
    onPrimary = DarkTokens.onThread,
    primaryContainer = DarkTokens.threadSoft,
    onPrimaryContainer = DarkTokens.onThreadSoft,
    secondary = DarkTokens.thread,
    onSecondary = DarkTokens.onThread,
    secondaryContainer = DarkTokens.threadSoft,
    onSecondaryContainer = DarkTokens.onThreadSoft,
    background = DarkTokens.ground,
    onBackground = DarkTokens.ink,
    surface = DarkTokens.ground,
    onSurface = DarkTokens.ink,
    surfaceVariant = DarkTokens.surface2,
    onSurfaceVariant = DarkTokens.ink2,
    surfaceContainerLowest = DarkTokens.surface,
    surfaceContainerLow = DarkTokens.surface,
    surfaceContainer = DarkTokens.surface2,
    surfaceContainerHigh = DarkTokens.surface2,
    surfaceContainerHighest = DarkTokens.surface2,
    outline = DarkTokens.outline,
    outlineVariant = DarkTokens.line,
    error = DarkTokens.error,
    inverseSurface = DarkTokens.ink,
    inverseOnSurface = DarkTokens.ground,
    inversePrimary = LightTokens.thread,
  )

// v2 is rounder throughout: dialogs, sheets, menus and fields pick these up.
private val LanaShapes =
  Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

private val LocalLanaColors = staticCompositionLocalOf { LightLana }

object LanabookTheme {
  val colors: LanaColors
    @Composable @ReadOnlyComposable get() = LocalLanaColors.current
}

@Composable
fun LanabookTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalLanaColors provides if (darkTheme) DarkLana else LightLana) {
    MaterialTheme(
      colorScheme = if (darkTheme) DarkScheme else LightScheme,
      typography = Typography,
      shapes = LanaShapes,
      content = content,
    )
  }
}
