package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

data class PlayerColorOption(
  val label: String,
  val hex: String,
  val color: Color,
)

object PlayerColorPalette {
  val options: List<PlayerColorOption> =
    listOf(
      PlayerColorOption("Ambra", "#F5A623", Color(0xFFF5A623)),
      PlayerColorOption("Smeraldo", "#34D399", Color(0xFF34D399)),
      PlayerColorOption("Corallo", "#FB7185", Color(0xFFFB7185)),
      PlayerColorOption("Azzurro", "#60A5FA", Color(0xFF60A5FA)),
      PlayerColorOption("Viola", "#A78BFA", Color(0xFFA78BFA)),
      PlayerColorOption("Turchese", "#2DD4BF", Color(0xFF2DD4BF)),
      PlayerColorOption("Arancio", "#FB923C", Color(0xFFFB923C)),
      PlayerColorOption("Lime", "#A3E635", Color(0xFFA3E635)),
      PlayerColorOption("Rosa", "#F472B6", Color(0xFFF472B6)),
      PlayerColorOption("Ciano", "#22D3EE", Color(0xFF22D3EE)),
    )

  fun defaultColorForPlayer(playerId: Long): Color {
    val index = (abs(playerId) % options.size).toInt()
    return options[index].color
  }

  fun resolvePlayerColor(playerId: Long, colorHex: String?): Color {
    val parsed = parseHexColor(colorHex)
    return parsed ?: defaultColorForPlayer(playerId)
  }

  fun parseHexColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val clean = hex.trim().removePrefix("#")
    val rgb = clean.toLongOrNull(16) ?: return null
    return when (clean.length) {
      6 -> Color(0xFF000000L or rgb)
      8 -> Color(rgb)
      else -> null
    }
  }
}
