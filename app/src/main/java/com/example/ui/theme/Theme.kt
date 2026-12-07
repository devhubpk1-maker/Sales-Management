package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class DealHeavenThemeContext(
  val mode: ThemeMode,
  val resolvedIsLight: Boolean,
  val accentTheme: AccentTheme,
  val tokens: DealHeavenTokens,
  val fingerprintEnabled: Boolean,
  val setMode: (ThemeMode) -> Unit,
  val setAccent: (AccentTheme) -> Unit,
  val setFingerprintEnabled: (Boolean) -> Unit,
)

val LocalDealHeavenTheme =
  compositionLocalOf<DealHeavenThemeContext> {
    error("useTheme() must be called inside DealHeavenTheme")
  }

@Composable
fun useTheme(): DealHeavenThemeContext = LocalDealHeavenTheme.current

@Composable
fun DealHeavenTheme(
  mode: ThemeMode,
  accentTheme: AccentTheme,
  fingerprintEnabled: Boolean,
  onSetMode: (ThemeMode) -> Unit,
  onSetAccent: (AccentTheme) -> Unit,
  onSetFingerprintEnabled: (Boolean) -> Unit,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val resolvedIsLight =
    when (mode) {
      ThemeMode.LIGHT -> true
      ThemeMode.DARK -> false
      ThemeMode.SYSTEM -> !systemDark
    }

  val tokens = tok(resolvedLight = resolvedIsLight, theme = accentTheme)

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = resolvedIsLight
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = resolvedIsLight
      }
    }
  }

  val colorScheme =
    if (resolvedIsLight) {
      lightColorScheme(
        primary = tokens.accent,
        onPrimary = tokens.onAccent,
        primaryContainer = tokens.accentSoft,
        onPrimaryContainer = tokens.accent,
        background = tokens.bg,
        onBackground = tokens.text,
        surface = tokens.surface,
        onSurface = tokens.text,
        surfaceVariant = tokens.surface2,
        onSurfaceVariant = tokens.muted,
        outline = tokens.line,
        error = tokens.due,
      )
    } else {
      darkColorScheme(
        primary = tokens.accent,
        onPrimary = tokens.onAccent,
        primaryContainer = tokens.accentSoft,
        onPrimaryContainer = tokens.accent,
        background = tokens.bg,
        onBackground = tokens.text,
        surface = tokens.surface,
        onSurface = tokens.text,
        surfaceVariant = tokens.surface2,
        onSurfaceVariant = tokens.muted,
        outline = tokens.line,
        error = tokens.due,
      )
    }

  val themeContext =
    DealHeavenThemeContext(
      mode = mode,
      resolvedIsLight = resolvedIsLight,
      accentTheme = accentTheme,
      tokens = tokens,
      fingerprintEnabled = fingerprintEnabled,
      setMode = onSetMode,
      setAccent = onSetAccent,
      setFingerprintEnabled = onSetFingerprintEnabled,
    )

  CompositionLocalProvider(LocalDealHeavenTheme provides themeContext) {
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
  }
}
