package com.dmitrykondar.lanabook.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.dmitrykondar.lanabook.model.Yarn

// Core palette — see "v2 · Softer" on the design canvas.
internal object LightTokens {
  val ground = Color(0xFFFBF7FB)
  val surface = Color(0xFFFFFFFF)
  val surface2 = Color(0xFFF3EDF5)
  val line = Color(0xFFEBE3EE)
  val outline = Color(0xFFD6CCDA)
  val ink = Color(0xFF2A2433)
  val ink2 = Color(0xFF6E6478)
  val thread = Color(0xFF5E5CE6)
  val threadSoft = Color(0xFFECEBFF)
  val onThreadSoft = Color(0xFF3B37A8)
  /** The stitched thread line on Today. */
  val threadLine = Color(0xFFC9C3F4)
  val error = Color(0xFFB3261E)
}

internal object DarkTokens {
  val ground = Color(0xFF16141C)
  val surface = Color(0xFF211E29)
  val surface2 = Color(0xFF2A2633)
  val line = Color(0xFF352F3F)
  val outline = Color(0xFF4A4453)
  val ink = Color(0xFFF1ECF6)
  val ink2 = Color(0xFFBDB3C8)
  val thread = Color(0xFFA9A8FF)
  val onThread = Color(0xFF1E1B6B)
  val threadSoft = Color(0xFF34306E)
  val onThreadSoft = Color(0xFFE4E3FF)
  val threadLine = Color(0xFF4A4580)
  val error = Color(0xFFF2B8B5)
}

/** A yarn's soft fill and the ink that reads on it. */
@Immutable data class YarnColors(val fill: Color, val ink: Color)

private val lightYarns =
  mapOf(
    // Stored names stay as in v1 (no migration); v2 shows them as mint, sky, butter, rose, lavender, peach.
    Yarn.SAGE to YarnColors(Color(0xFFD9F5E5), Color(0xFF1F6B43)),
    Yarn.SKY to YarnColors(Color(0xFFDDEEFF), Color(0xFF215A8C)),
    Yarn.SAFFRON to YarnColors(Color(0xFFFFF1C7), Color(0xFF7A5300)),
    Yarn.BLUSH to YarnColors(Color(0xFFFFE0EA), Color(0xFF97294F)),
    Yarn.LILAC to YarnColors(Color(0xFFEDE4FF), Color(0xFF5B3A9E)),
    Yarn.CLAY to YarnColors(Color(0xFFFFE2D6), Color(0xFF8C3B1C)),
  )

private val darkYarns =
  mapOf(
    Yarn.SAGE to YarnColors(Color(0xFF1C3A2A), Color(0xFFA6E9C3)),
    Yarn.SKY to YarnColors(Color(0xFF1C3047), Color(0xFFAFD4FF)),
    Yarn.SAFFRON to YarnColors(Color(0xFF3F3415), Color(0xFFF7DC86)),
    Yarn.BLUSH to YarnColors(Color(0xFF43212D), Color(0xFFFFB7CC)),
    Yarn.LILAC to YarnColors(Color(0xFF30264A), Color(0xFFD6C4FF)),
    Yarn.CLAY to YarnColors(Color(0xFF43281D), Color(0xFFFFC2A8)),
  )

/** Colours the Material scheme has no slot for. */
@Immutable
data class LanaColors(val threadLine: Color, val ink2: Color, val line: Color, val isDark: Boolean) {
  fun yarn(yarn: Yarn): YarnColors = (if (isDark) darkYarns else lightYarns).getValue(yarn)
}

internal val LightLana = LanaColors(LightTokens.threadLine, LightTokens.ink2, LightTokens.line, isDark = false)
internal val DarkLana = LanaColors(DarkTokens.threadLine, DarkTokens.ink2, DarkTokens.line, isDark = true)

/** The colour's name as people see it (v2 names; the stored enum keeps its v1 name). */
val Yarn.label: String
  get() =
    when (this) {
      Yarn.SAGE -> "Mint"
      Yarn.SKY -> "Sky"
      Yarn.SAFFRON -> "Butter"
      Yarn.BLUSH -> "Rose"
      Yarn.LILAC -> "Lavender"
      Yarn.CLAY -> "Peach"
    }

@Composable @ReadOnlyComposable fun Yarn.colors(): YarnColors = LanabookTheme.colors.yarn(this)
