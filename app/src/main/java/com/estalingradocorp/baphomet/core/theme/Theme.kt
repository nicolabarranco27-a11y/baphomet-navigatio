package com.estalingradocorp.baphomet.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = BaphometBlueTech,
    onPrimary = BaphometWhite,
    primaryContainer = BaphometBlueCorporate,
    onPrimaryContainer = BaphometWhite,
    secondary = BaphometGraySecondary,
    onSecondary = BaphometBlack,
    background = BaphometBlack,
    onBackground = BaphometWhite,
    surface = BaphometCharcoal,
    onSurface = BaphometWhite,
    surfaceVariant = BaphometBlueCorporate,
    onSurfaceVariant = BaphometGraySecondary,
    outline = BaphometGraySecondary
)

private val LightColors = lightColorScheme(
    primary = BaphometBlueCorporate,
    onPrimary = BaphometWhite,
    primaryContainer = BaphometBlueTech,
    onPrimaryContainer = BaphometWhite,
    secondary = BaphometBlueCorporate,
    onSecondary = BaphometWhite,
    background = BaphometWhite,
    onBackground = BaphometBlack,
    surface = BaphometWhite,
    onSurface = BaphometBlack,
    surfaceVariant = BaphometGraySecondary,
    onSurfaceVariant = BaphometBlueCorporate,
    outline = BaphometGraySecondary
)

@Composable
fun BaphometTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = BaphometTypography,
        content = content
    )
}
