package com.mahadigiweb.rakshak.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NavyBackground = Color(0xFF070D1A)
val NavySurface = Color(0xFF0E172A)
val NavySurfaceVariant = Color(0xFF17233B)
val ElectricBlue = Color(0xFF2563EB)
val ElectricBlueLight = Color(0xFF60A5FA)
val EmeraldAccent = Color(0xFF10B981)
val AmberWarning = Color(0xFFF59E0B)
val CrimsonAlert = Color(0xFFEF4444)

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    secondary = EmeraldAccent,
    onSecondary = Color(0xFF052E16),
    background = NavyBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = NavySurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    error = CrimsonAlert
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFDC2626)
)

@Composable
fun RakshakTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content
    )
}
