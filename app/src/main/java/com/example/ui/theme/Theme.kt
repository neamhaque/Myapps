package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = OceanPrimary,
    onPrimary = OceanOnPrimary,
    primaryContainer = OceanPrimaryContainer,
    onPrimaryContainer = OceanOnPrimaryContainer,
    secondary = LagoonSecondary,
    onSecondary = LagoonOnSecondary,
    secondaryContainer = LagoonSecondaryContainer,
    onSecondaryContainer = LagoonOnSecondaryContainer,
    tertiary = CoralTertiary,
    onTertiary = CoralOnTertiary,
    tertiaryContainer = CoralTertiaryContainer,
    onTertiaryContainer = CoralOnTertiaryContainer,
    background = MistBackground,
    onBackground = InkOnSurface,
    surface = MistSurface,
    onSurface = InkOnSurface,
    surfaceVariant = MistSurfaceContainer,
    onSurfaceVariant = InkOnSurfaceVariant,
    surfaceContainerLowest = MistSurfaceContainerLowest,
    surfaceContainerLow = MistSurfaceContainerLow,
    surfaceContainer = MistSurfaceContainer,
    surfaceContainerHigh = MistSurfaceContainerHigh,
    outline = MistOutline,
    outlineVariant = MistOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = AquaDarkPrimary,
    onPrimary = AquaDarkOnPrimary,
    primaryContainer = AquaDarkPrimaryContainer,
    onPrimaryContainer = AquaDarkOnPrimaryContainer,
    secondary = SeafoamDarkSecondary,
    onSecondary = SeafoamDarkOnSecondary,
    secondaryContainer = SeafoamDarkSecondaryContainer,
    onSecondaryContainer = SeafoamDarkOnSecondaryContainer,
    tertiary = AmberDarkTertiary,
    onTertiary = AmberDarkOnTertiary,
    tertiaryContainer = AmberDarkTertiaryContainer,
    onTertiaryContainer = AmberDarkOnTertiaryContainer,
    background = AbyssBackground,
    onBackground = StarlightOnSurface,
    surface = AbyssSurface,
    onSurface = StarlightOnSurface,
    surfaceVariant = AbyssSurfaceContainer,
    onSurfaceVariant = StarlightOnSurfaceVariant,
    surfaceContainerLowest = AbyssSurfaceContainerLowest,
    surfaceContainerLow = AbyssSurfaceContainerLow,
    surfaceContainer = AbyssSurfaceContainer,
    surfaceContainerHigh = AbyssSurfaceContainerHigh,
    outline = AbyssOutline,
    outlineVariant = AbyssOutlineVariant
)

val DewdropShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun DewdropTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DewdropTypography,
        shapes = DewdropShapes,
        content = content
    )
}
