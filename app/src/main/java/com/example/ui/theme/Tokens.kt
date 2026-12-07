package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val key: String, val label: String) {
  LIGHT("light", "Light"),
  DARK("dark", "Dark"),
  SYSTEM("system", "System");

  companion object {
    fun fromKey(key: String?): ThemeMode =
      entries.firstOrNull { it.key == key } ?: SYSTEM
  }
}

enum class AccentTheme(val key: String, val label: String) {
  EMERALD("emerald", "Emerald"),
  SAPPHIRE("sapphire", "Sapphire"),
  GOLD("gold", "Gold"),
  ROSE("rose", "Rose");

  companion object {
    fun fromKey(key: String?): AccentTheme =
      entries.firstOrNull { it.key == key } ?: GOLD
  }
}

private data class AccentPaletteSpec(
  val darkHex: Long,
  val darkRgb: Triple<Int, Int, Int>,
  val lightHex: Long,
  val lightRgb: Triple<Int, Int, Int>,
  val deepHex: Long,
  val neutralDark: Triple<Long, Long, Long>,
  val neutralLight: Pair<Long, Long>,
)

private val PAL: Map<AccentTheme, AccentPaletteSpec> =
  mapOf(
    AccentTheme.GOLD to
      AccentPaletteSpec(
        darkHex = 0xFFE8B454,
        darkRgb = Triple(232, 180, 84),
        lightHex = 0xFF9A6A12,
        lightRgb = Triple(154, 106, 18),
        deepHex = 0xFF7A520C,
        neutralDark = Triple(0xFF100E0A, 0xFF1A1712, 0xFF231F17),
        neutralLight = Pair(0xFFFAF7F1, 0xFFF2ECE1),
      ),
    AccentTheme.EMERALD to
      AccentPaletteSpec(
        darkHex = 0xFF2DD4BF,
        darkRgb = Triple(45, 212, 191),
        lightHex = 0xFF0F7C6E,
        lightRgb = Triple(15, 124, 110),
        deepHex = 0xFF0A5E54,
        neutralDark = Triple(0xFF0A100F, 0xFF121A18, 0xFF18231F),
        neutralLight = Pair(0xFFF3F7F5, 0xFFE7F0EC),
      ),
    AccentTheme.SAPPHIRE to
      AccentPaletteSpec(
        darkHex = 0xFF60A5FA,
        darkRgb = Triple(96, 165, 250),
        lightHex = 0xFF1D5FD1,
        lightRgb = Triple(29, 95, 209),
        deepHex = 0xFF16479E,
        neutralDark = Triple(0xFF0A0D14, 0xFF121722, 0xFF19202D),
        neutralLight = Pair(0xFFF3F5FA, 0xFFE6ECF6),
      ),
    AccentTheme.ROSE to
      AccentPaletteSpec(
        darkHex = 0xFFFB7185,
        darkRgb = Triple(251, 113, 133),
        lightHex = 0xFFC8174A,
        lightRgb = Triple(200, 23, 74),
        deepHex = 0xFF951038,
        neutralDark = Triple(0xFF120A0D, 0xFF1C1216, 0xFF26181E),
        neutralLight = Pair(0xFFFAF4F6, 0xFFF4E6EB),
      ),
  )

private fun rgba(rgb: Triple<Int, Int, Int>, alpha: Float): Color =
  Color(red = rgb.first / 255f, green = rgb.second / 255f, blue = rgb.third / 255f, alpha = alpha)

data class DealHeavenTokens(
  val isLight: Boolean,
  val accentTheme: AccentTheme,
  val bg: Color,
  val surface: Color,
  val surface2: Color,
  val line: Color,
  val field: Color,
  val text: Color,
  val muted: Color,
  val soft: Color,
  val profit: Color,
  val profitSoft: Color,
  val profitLine: Color,
  val due: Color,
  val dueSoft: Color,
  val dueLine: Color,
  val warn: Color,
  val warnSoft: Color,
  val glass: Color,
  val glassHi: Color,
  val glassEdge: Color,
  val shadowColor: Color,
  val paper: Color,
  val paperText: Color,
  val paperMuted: Color,
  val paperLine: Color,
  val accent: Color,
  val accentSoft: Color,
  val accentLine: Color,
  val onAccent: Color,
  val heroBgBrush: Brush,
  val heroBgBase: Color,
  val heroText: Color,
  val heroMuted: Color,
  val heroPill: Color,
  val bar: Color,
)

fun accentPreviewColor(theme: AccentTheme, isLight: Boolean): Color {
  val p = PAL[theme] ?: PAL.getValue(AccentTheme.GOLD)
  return Color(if (isLight) p.lightHex else p.darkHex)
}

fun tok(resolvedLight: Boolean, theme: AccentTheme): DealHeavenTokens {
  val p = PAL[theme] ?: PAL.getValue(AccentTheme.GOLD)
  val pHex = if (resolvedLight) p.lightHex else p.darkHex
  val pRgb = if (resolvedLight) p.lightRgb else p.darkRgb

  val profitRgb = if (resolvedLight) Triple(11, 125, 86) else Triple(52, 211, 153)
  val dueRgb = if (resolvedLight) Triple(184, 57, 42) else Triple(240, 133, 122)
  val warnRgb = if (resolvedLight) Triple(143, 90, 0) else Triple(242, 184, 75)

  val accent = Color(pHex)
  val heroBgBase = if (resolvedLight) accent else Color(p.neutralDark.second)
  val heroBgBrush =
    if (resolvedLight) {
      Brush.linearGradient(colors = listOf(accent, Color(p.deepHex)))
    } else {
      Brush.linearGradient(colors = listOf(rgba(pRgb, 0.30f), rgba(pRgb, 0.10f)))
    }

  return if (resolvedLight) {
    DealHeavenTokens(
      isLight = true,
      accentTheme = theme,
      bg = Color(p.neutralLight.first),
      surface = Color(0xFFFFFFFF),
      surface2 = Color(p.neutralLight.second),
      line = rgba(pRgb, 0.16f),
      field = Color(0xFFFFFFFF),
      text = Color(0xFF17191C),
      muted = Color(0xFF5B6168),
      soft = Color(0xFF2E3236),
      profit = Color(0xFF0B7D56),
      profitSoft = rgba(profitRgb, 0.12f),
      profitLine = rgba(profitRgb, 0.35f),
      due = Color(0xFFB8392A),
      dueSoft = rgba(dueRgb, 0.10f),
      dueLine = rgba(dueRgb, 0.40f),
      warn = Color(0xFF8F5A00),
      warnSoft = rgba(warnRgb, 0.14f),
      glass = Color(red = 1f, green = 1f, blue = 1f, alpha = 0.72f),
      glassHi = Color(red = 1f, green = 1f, blue = 1f, alpha = 0.95f),
      glassEdge = Color(red = 20 / 255f, green = 30 / 255f, blue = 25 / 255f, alpha = 0.10f),
      shadowColor = rgba(pRgb, 0.45f),
      paper = Color(0xFFFFFFFF),
      paperText = Color(0xFF17191C),
      paperMuted = Color(0xFF5B6168),
      paperLine = Color(red = 20 / 255f, green = 30 / 255f, blue = 25 / 255f, alpha = 0.12f),
      accent = accent,
      accentSoft = rgba(pRgb, 0.12f),
      accentLine = rgba(pRgb, 0.55f),
      onAccent = Color(0xFFFFFFFF),
      heroBgBrush = heroBgBrush,
      heroBgBase = heroBgBase,
      heroText = Color(0xFFFFFFFF),
      heroMuted = Color(red = 1f, green = 1f, blue = 1f, alpha = 0.82f),
      heroPill = Color(red = 1f, green = 1f, blue = 1f, alpha = 0.20f),
      bar = rgba(pRgb, 0.18f),
    )
  } else {
    DealHeavenTokens(
      isLight = false,
      accentTheme = theme,
      bg = Color(p.neutralDark.first),
      surface = Color(p.neutralDark.second),
      surface2 = Color(p.neutralDark.third),
      line = Color(red = 1f, green = 1f, blue = 1f, alpha = 0.08f),
      field = Color(p.neutralDark.first),
      text = Color(0xFFECEEF0),
      muted = Color(0xFF9CA3A8),
      soft = Color(0xFFCDD2D6),
      profit = Color(0xFF34D399),
      profitSoft = rgba(profitRgb, 0.12f),
      profitLine = rgba(profitRgb, 0.35f),
      due = Color(0xFFF0857A),
      dueSoft = rgba(dueRgb, 0.10f),
      dueLine = rgba(dueRgb, 0.40f),
      warn = Color(0xFFF2B84B),
      warnSoft = rgba(warnRgb, 0.14f),
      glass = Color(red = 40 / 255f, green = 44 / 255f, blue = 48 / 255f, alpha = 0.62f),
      glassHi = Color(red = 1f, green = 1f, blue = 1f, alpha = 0.16f),
      glassEdge = Color(red = 0f, green = 0f, blue = 0f, alpha = 0.45f),
      shadowColor = Color(red = 0f, green = 0f, blue = 0f, alpha = 0.75f),
      paper = Color(0xFFF7F4EC),
      paperText = Color(0xFF1B2420),
      paperMuted = Color(0xFF5C6B63),
      paperLine = Color(red = 27 / 255f, green = 36 / 255f, blue = 32 / 255f, alpha = 0.14f),
      accent = accent,
      accentSoft = rgba(pRgb, 0.15f),
      accentLine = rgba(pRgb, 0.55f),
      onAccent = Color(0xFF0C0E10),
      heroBgBrush = heroBgBrush,
      heroBgBase = heroBgBase,
      heroText = Color(0xFFECEEF0),
      heroMuted = Color(0xFFB9C0C5),
      heroPill = Color(red = 1f, green = 1f, blue = 1f, alpha = 0.10f),
      bar = rgba(pRgb, 0.22f),
    )
  }
}
