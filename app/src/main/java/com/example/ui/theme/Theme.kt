package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext


private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFA5C5FF),      // Radiant Soft Indigo
    onPrimary = Color(0xFF002F6C),
    primaryContainer = Color(0xFF004494),
    onPrimaryContainer = Color(0xFFD8E2FF),
    secondary = Color(0xFFBCC2FF),    // Warm Violet Accent
    onSecondary = Color(0xFF00159E),
    tertiary = Color(0xFFFFB300),     // Sand Golden Highlight
    onTertiary = Color(0xFF4C2700),
    background = Color(0xFF0A0E1A),   // Deep Velvet Space Navy
    onBackground = Color(0xFFE2E7F5),
    surface = Color(0xFF11172A),       // Elevated Card Space Blue
    onSurface = Color(0xFFE2E7F5),
    surfaceVariant = Color(0xFF20263C),
    onSurfaceVariant = Color(0xFFC4C6D0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1E56B6),      // Deep Sapphire
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E2FF),
    onPrimaryContainer = Color(0xFF001A41),
    secondary = Color(0xFF4455BA),    // Warm Royal Violet
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF8B5000),     // Honey Amber Gold
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF9F9FF),   // Clean Ice-White Blue background
    onBackground = Color(0xFF1A1B20),
    surface = Color(0xFFFFFFFF),       // Clear white cards
    onSurface = Color(0xFF1A1B20),
    surfaceVariant = Color(0xFFE2E2EC),
    onSurfaceVariant = Color(0xFF45464F),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Disable dynamic color by default to guarantee high-contrast premium branding
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

