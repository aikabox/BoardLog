package com.example.data.local

import java.util.Locale

data class CodeStyle(val prefix: String, val width: Int)

object CodeFormatter {
  private val suffixRegex = Regex("^(.*?)(\\d+)$")

  fun extractNumericOrder(code: String, fallback: Int = 0): Int {
    val trimmed = code.trim()
    val match = suffixRegex.find(trimmed)
    return match?.groupValues?.getOrNull(2)?.toIntOrNull() ?: fallback
  }

  fun detectStyle(
    existingCodes: Collection<String>,
    defaultPrefix: String,
    defaultWidth: Int,
  ): CodeStyle {
    var bestPrefix = defaultPrefix
    var bestWidth = defaultWidth
    var maxNumber = -1

    for (raw in existingCodes) {
      val trimmed = raw.trim()
      val match = suffixRegex.find(trimmed) ?: continue
      val prefix = match.groupValues[1]
      val numStr = match.groupValues[2]
      val num = numStr.toIntOrNull() ?: 0
      if (num >= maxNumber) {
        maxNumber = num
        if (prefix.isNotEmpty()) bestPrefix = prefix
        bestWidth = numStr.length.coerceAtLeast(defaultWidth)
      }
    }
    return CodeStyle(bestPrefix, bestWidth)
  }

  fun nextCode(
    existingCodes: Collection<String>,
    defaultPrefix: String,
    defaultWidth: Int,
  ): String {
    if (existingCodes.isEmpty()) {
      return formatCode(defaultPrefix, 1, defaultWidth)
    }
    var bestPrefix = defaultPrefix
    var bestWidth = defaultWidth
    var maxNumber = 0

    for (raw in existingCodes) {
      val trimmed = raw.trim()
      val match = suffixRegex.find(trimmed)
      if (match != null) {
        val prefix = match.groupValues[1]
        val numStr = match.groupValues[2]
        val num = numStr.toIntOrNull() ?: 0
        if (num >= maxNumber) {
          maxNumber = num
          if (prefix.isNotEmpty()) bestPrefix = prefix
          bestWidth = numStr.length.coerceAtLeast(defaultWidth)
        }
      }
    }

    return formatCode(bestPrefix, maxNumber + 1, bestWidth)
  }

  fun formatCode(prefix: String, number: Int, width: Int): String {
    val padded = number.toString().padStart(width, '0')
    return String.format(Locale.ROOT, "%s%s", prefix, padded)
  }
}
