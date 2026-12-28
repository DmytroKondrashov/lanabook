package com.dmitrykondar.lanabook.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.dmitrykondar.lanabook.model.Yarn

// Core palette — see "Style foundations" on the design canvas.
internal object LightTokens {
  val ground = Color(0xFFFAF8F5)
  val surface = Color(0xFFFFFFFF)
  val surface2 = Color(0xFFF1EDE7)
  val line = Color(0xFFE6E1DA)
  val outline = Color(0xFFD9D3CB)
  val ink = Color(0xFF1D1B20)
  val ink2 = Color(0xFF5E5863)
  val thread = Color(0xFF4353C4)
  val threadSoft = Color(0xFFE2E5FA)
  val onThreadSoft = Color(0xFF1F2A7A)
  val threadLine = Color(0xFFC5CBEF)
  val error = Color(0xFFB3261E)
}

internal object DarkTokens {
  val ground = Color(0xFF131217)
  val surface = Color(0xFF1D1C22)
  val surface2 = Color(0xFF24232A)
  val line = Color(0xFF2F2D35)
  val outline = Color(0xFF45424B)
  val ink = Color(0xFFECE8EF)
  val ink2 = Color(0xFFB3ADB8)
  val thread = Color(0xFFAEB7FF)
  val onThread = Color(0xFF18206B)
  val threadSoft = Color(0xFF2E3780)
  val onThreadSoft = Color(0xFFDDE1FF)
  val threadLine = Color(0xFF3C4380)
  val error = Color(0xFFF2B8B5)
}

/** A yarn's soft fill and the ink that reads on it. */
@Immutable data class YarnColors(val fill: Color, val ink: Color)

private val lightYarns =
  mapOf(
    Yarn.SAGE to YarnColors(Color(0xFFDDEFE2), Color(0xFF24603A)),
    Yarn.SKY to YarnColors(Color(0xFFDCEBFA), Color(0xFF1D4F80)),
    Yarn.SAFFRON to YarnColors(Color(0xFFFCEFC9), Color(0xFF7A5300)),
    Yarn.BLUSH to YarnColors(Color(0xFFFCE3E0), Color(0xFF8A2E25)),
    Yarn.LILAC to YarnColors(Color(0xFFECE3F7), Color(0xFF5A3486)),
    Yarn.CLAY to YarnColors(Color(0xFFF5E4D7), Color(0xFF7A3F17)),
  )

private val darkYarns =
  mapOf(
    Yarn.SAGE to YarnColors(Color(0xFF1F3327), Color(0xFFA9DDB8)),
    Yarn.SKY to YarnColors(Color(0xFF1C2C3D), Color(0xFFA8CCF2)),
    Yarn.SAFFRON to YarnColors(Color(0xFF3A2F12), Color(0xFFF2D27E)),
    Yarn.BLUSH to YarnColors(Color(0xFF3D2220), Color(0xFFF6B9B1)),
    Yarn.LILAC to YarnColors(Color(0xFF2E2540), Color(0xFFD3BDF2)),
    Yarn.CLAY to YarnColors(Color(0xFF3A281C), Color(0xFFEFC3A0)),
  )

/** Colours the Material scheme has no slot for. */
@Immutable
data class LanaColors(val threadLine: Color, val ink2: Color, val line: Color, val isDark: Boolean) {
  fun yarn(yarn: Yarn): YarnColors = (if (isDark) darkYarns else lightYarns).getValue(yarn)
}

internal val LightLana = LanaColors(LightTokens.threadLine, LightTokens.ink2, LightTokens.line, isDark = false)
internal val DarkLana = LanaColors(DarkTokens.threadLine, DarkTokens.ink2, DarkTokens.line, isDark = true)

val Yarn.label: String
  get() = name.lowercase().replaceFirstChar { it.uppercase() }

@Composable @ReadOnlyComposable fun Yarn.colors(): YarnColors = LanabookTheme.colors.yarn(this)
