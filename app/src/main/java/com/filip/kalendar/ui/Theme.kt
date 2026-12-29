package com.filip.kalendar.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Suzdržana plavo-siva podloga, da boje kategorija budu jedino što se ističe
private val Light = lightColorScheme(
    primary = Color(0xFF24507A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E4F3),
    onPrimaryContainer = Color(0xFF0B2A45),
    secondaryContainer = Color(0xFFDDE5ED),
    onSecondaryContainer = Color(0xFF1B2A38),
    background = Color(0xFFFAFBFC),
    onBackground = Color(0xFF19212A),
    surface = Color(0xFFFAFBFC),
    onSurface = Color(0xFF19212A),
    onSurfaceVariant = Color(0xFF566270),
    surfaceContainerHigh = Color(0xFFF0F3F6),
    outlineVariant = Color(0xFFDCE2E8),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9CC4EA),
    onPrimary = Color(0xFF07304F),
    primaryContainer = Color(0xFF274A69),
    onPrimaryContainer = Color(0xFFD5E4F3),
    secondaryContainer = Color(0xFF2C3946),
    onSecondaryContainer = Color(0xFFDDE5ED),
    background = Color(0xFF11161B),
    onBackground = Color(0xFFE2E7EC),
    surface = Color(0xFF11161B),
    onSurface = Color(0xFFE2E7EC),
    onSurfaceVariant = Color(0xFFA4B0BC),
    surfaceContainerHigh = Color(0xFF1E262E),
    outlineVariant = Color(0xFF2B353F),
)

@Composable
fun KalendarTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
