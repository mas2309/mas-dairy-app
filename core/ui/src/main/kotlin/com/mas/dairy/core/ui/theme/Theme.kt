package com.mas.dairy.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DairyBlue = Color(0xFF1E5AA8)
private val DairyGreen = Color(0xFF2E7D32)

private val LightColors = lightColorScheme(primary = DairyBlue, secondary = DairyGreen)
private val DarkColors = darkColorScheme(primary = Color(0xFF9CC3FF), secondary = Color(0xFF9CD69F))

/** Tema de la app. Colores de alto contraste para usarse al aire libre. */
@Composable
fun DairyTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
