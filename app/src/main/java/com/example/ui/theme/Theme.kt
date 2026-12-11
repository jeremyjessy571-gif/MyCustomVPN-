package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
  primary = CyberTeal,
  onPrimary = OnCyberTeal,
  primaryContainer = Color(0xFF043B34),
  onPrimaryContainer = Color(0xFF9DFCE9),
  secondary = ElectricSky,
  onSecondary = Color(0xFF002030),
  secondaryContainer = Color(0xFF0B2F4A),
  onSecondaryContainer = Color(0xFFC5EBFF),
  tertiary = SignalAmber,
  onTertiary = Color(0xFF2B1900),
  error = SignalCoral,
  onError = Color(0xFF33000B),
  background = ObsidianVoid,
  onBackground = TextPrimary,
  surface = ObsidianSurface,
  onSurface = TextPrimary,
  surfaceVariant = ObsidianContainer,
  onSurfaceVariant = TextSecondary,
  surfaceContainerLowest = ObsidianVoid,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = ObsidianContainer,
  surfaceContainerHigh = ObsidianContainerHigh,
  outline = ObsidianOutline,
  outlineVariant = Color(0xFF1A2B40),
)

private val LightColorScheme = lightColorScheme(
  primary = LightPrimary,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFC9F6EC),
  onPrimaryContainer = Color(0xFF00211B),
  secondary = LightSecondary,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFD8F0FF),
  onSecondaryContainer = Color(0xFF001E30),
  tertiary = SignalAmber,
  error = Color(0xFFDC2626),
  background = LightCanvas,
  onBackground = LightTextPrimary,
  surface = LightSurface,
  onSurface = LightTextPrimary,
  surfaceVariant = LightContainer,
  onSurfaceVariant = LightTextSecondary,
  surfaceContainer = LightContainer,
  outline = Color(0xFFC3D4E4),
)

@Composable
fun JantitTunnelTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    content = content,
  )
}
