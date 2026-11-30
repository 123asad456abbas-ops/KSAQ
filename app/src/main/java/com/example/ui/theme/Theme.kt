package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme =
  darkColorScheme(
    primary = KaqDarkPrimary,
    onPrimary = KaqDarkOnPrimary,
    primaryContainer = KaqDarkPrimaryContainer,
    onPrimaryContainer = KaqDarkOnPrimaryContainer,
    secondary = KaqDarkSecondary,
    onSecondary = KaqDarkOnSecondary,
    secondaryContainer = KaqDarkSecondaryContainer,
    onSecondaryContainer = KaqDarkOnSecondaryContainer,
    tertiary = KaqDarkTertiary,
    onTertiary = KaqDarkOnTertiary,
    tertiaryContainer = KaqDarkTertiaryContainer,
    onTertiaryContainer = KaqDarkOnTertiaryContainer,
    background = KaqDarkBackground,
    onBackground = KaqDarkOnBackground,
    surface = KaqDarkSurface,
    onSurface = KaqDarkOnSurface,
    surfaceVariant = KaqDarkSurfaceVariant,
    onSurfaceVariant = KaqDarkOnSurfaceVariant,
    surfaceContainerLow = KaqDarkSurfaceContainer,
    surfaceContainer = KaqDarkSurfaceContainer,
    surfaceContainerHigh = KaqDarkSurfaceVariant,
    outline = KaqDarkOutline,
    outlineVariant = KaqDarkOutlineVariant,
    error = KaqDarkError,
    onError = KaqDarkOnError,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = KaqLightPrimary,
    onPrimary = KaqLightOnPrimary,
    primaryContainer = KaqLightPrimaryContainer,
    onPrimaryContainer = KaqLightOnPrimaryContainer,
    secondary = KaqLightSecondary,
    onSecondary = KaqLightOnSecondary,
    secondaryContainer = KaqLightSecondaryContainer,
    onSecondaryContainer = KaqLightOnSecondaryContainer,
    tertiary = KaqLightTertiary,
    onTertiary = KaqLightOnTertiary,
    tertiaryContainer = KaqLightTertiaryContainer,
    onTertiaryContainer = KaqLightOnTertiaryContainer,
    background = KaqLightBackground,
    onBackground = KaqLightOnBackground,
    surface = KaqLightSurface,
    onSurface = KaqLightOnSurface,
    surfaceVariant = KaqLightSurfaceVariant,
    onSurfaceVariant = KaqLightOnSurfaceVariant,
    surfaceContainerLow = KaqLightSurfaceContainer,
    surfaceContainer = KaqLightSurfaceContainer,
    surfaceContainerHigh = KaqLightSurfaceVariant,
    outline = KaqLightOutline,
    outlineVariant = KaqLightOutlineVariant,
    error = KaqLightError,
    onError = KaqLightOnError,
  )

val KaqShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun KaqTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = KaqShapes,
    content = content,
  )
}
