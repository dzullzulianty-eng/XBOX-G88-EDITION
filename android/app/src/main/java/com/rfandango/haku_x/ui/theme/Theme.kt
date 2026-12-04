package com.rfandango.haku_x.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.rfandango.haku_x.data.AppPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Xbx16's restrained neon palette: midnight surfaces with cyan and violet accents. */
private val Xbx16LightColors = lightColorScheme(
  primary = Color(0xFF006B7A),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFB6F3FA),
  onPrimaryContainer = Color(0xFF00363E),
  secondary = Color(0xFF7042A8),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFEBDDFF),
  onSecondaryContainer = Color(0xFF28104A),
  background = Color(0xFFF4F7FC),
  onBackground = Color(0xFF101827),
  surface = Color(0xFFFAFCFF),
  onSurface = Color(0xFF101827),
  surfaceVariant = Color(0xFFE8EEF7),
  onSurfaceVariant = Color(0xFF4D5B70),
  surfaceContainerLowest = Color.White,
  surfaceContainerLow = Color(0xFFF7FAFF),
  surfaceContainer = Color(0xFFF0F4FA),
  surfaceContainerHigh = Color(0xFFE9EFF7),
  surfaceContainerHighest = Color(0xFFE1E9F3),
  outline = Color(0xFF9AAABD),
  outlineVariant = Color(0xFFD2DCE8),
  error = Color(0xFFB32646),
)

/** The main Xbx16 look: dark, calm surfaces; neon cyan for focus and violet for secondary actions. */
private val Xbx16DarkColors = darkColorScheme(
  primary = Color(0xFF4DEBFF),
  onPrimary = Color(0xFF002B33),
  primaryContainer = Color(0xFF064653),
  onPrimaryContainer = Color(0xFFBDF7FF),
  secondary = Color(0xFFD0A5FF),
  onSecondary = Color(0xFF32114F),
  secondaryContainer = Color(0xFF482365),
  onSecondaryContainer = Color(0xFFF0D9FF),
  background = Color(0xFF080D18),
  onBackground = Color(0xFFE9F4FA),
  surface = Color(0xFF0E1625),
  onSurface = Color(0xFFE9F4FA),
  surfaceVariant = Color(0xFF1B293A),
  onSurfaceVariant = Color(0xFFB0C2D3),
  surfaceContainerLowest = Color(0xFF060A12),
  surfaceContainerLow = Color(0xFF0B1320),
  surfaceContainer = Color(0xFF111C2C),
  surfaceContainerHigh = Color(0xFF172437),
  surfaceContainerHighest = Color(0xFF203047),
  outline = Color(0xFF597187),
  outlineVariant = Color(0xFF2D4055),
  error = Color(0xFFFF8195),
)

/**
 * The app's theme setting (AppPrefs.theme: the phone's, light or dark), held for the screens to
 * follow as it changes (the settings set it).
 */
object AppTheme {
  private val _mode = MutableStateFlow(AppPrefs.THEME_DARK)
  val mode: StateFlow<String> = _mode

  fun load(context: Context) {
    _mode.value = AppPrefs(context).theme
  }

  fun set(context: Context, value: String) {
    AppPrefs(context).theme = value
    _mode.value = value
  }

  /** Dark, for the setting and the phone's own night mode (systemDark). */
  fun isDark(mode: String, systemDark: Boolean) =
    mode == AppPrefs.THEME_DARK || (mode == AppPrefs.THEME_SYSTEM && systemDark)

  /** Dark, as a view-based screen starts (the game's activity: its menus): the setting, read now. */
  fun isDark(context: Context) = isDark(
    AppPrefs(context).theme,
    (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES,
  )
}

/** Dark, as the theme setting is now (Compose: followed as it or the phone's night mode changes). */
@Composable
fun appInDarkTheme(): Boolean {
  val mode by AppTheme.mode.collectAsState()
  return AppTheme.isDark(mode, isSystemInDarkTheme())
}

/**
 * What has a controller's (or keyboard's) focus stands out: its highlight at 24 %, Material's 10 % is
 * hard to find on a handheld's screen. Presses and the rest are Material's.
 */
@OptIn(ExperimentalMaterial3Api::class)
private val FocusRipple = RippleDefaults.RippleAlpha.let {
  RippleConfiguration(
    rippleAlpha = RippleAlpha(
      draggedAlpha = it.draggedAlpha,
      focusedAlpha = 0.24f,
      hoveredAlpha = it.hoveredAlpha,
      pressedAlpha = it.pressedAlpha,
    ),
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HakuXTheme(dark: Boolean = appInDarkTheme(), content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = if (dark) Xbx16DarkColors else Xbx16LightColors) {
    CompositionLocalProvider(LocalRippleConfiguration provides FocusRipple, content = content)
  }
}
