package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryNeonCyan,
    secondary = SecondaryNebulaPurple,
    tertiary = ActiveActiveGreen,
    background = BackgroundObsidian,
    surface = SurfaceCard,
    onPrimary = BackgroundObsidian,
    onSecondary = StarWhite,
    onBackground = StarWhite,
    onSurface = StarWhite,
    error = AlertCoral
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40,
    background = StarWhite,
    surface = Color(0xFFECEFF4),
    onPrimary = StarWhite,
    onSecondary = BackgroundObsidian,
    onBackground = BackgroundObsidian,
    onSurface = BackgroundObsidian,
    error = AlertCoral
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Use beautiful, battery-saving dark cosmic theme by default
    dynamicColor: Boolean = false, 
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
