package com.geely.online.service
import kotlin.math.roundToInt

internal object NavigationDistance {
    private val distance = Regex(
        """(?<![\d.,])(\d+(?:[.,]\d+)?)\s*(км|km|м|m)(?![\p{L}])""",
        RegexOption.IGNORE_CASE
    )
    private val separator = Regex("""^\s*[-–—]\s*""")

    fun meters(text: String): Int? {
        val (number, unit) = distance.find(text.replace('\u00a0', ' '))?.destructured ?: return null
        val scale = if (unit.equals("km", true) || unit.equals("км", true)) 1000 else 1
        val meters = (number.replace(',', '.').toDoubleOrNull() ?: return null) * scale
        return meters.takeIf { it in 0.0..Int.MAX_VALUE.toDouble() }?.let { it.roundToInt() }
    }

    /** 2GIS usually writes "distance — road"; preserve hyphens within a road name. */
    fun road(text: String): String {
        val normalized = text.replace('\u00a0', ' ')
        val match = distance.find(normalized) ?: return ""
        val suffix = normalized.substring(match.range.last + 1)
        return separator.find(suffix)?.let { suffix.substring(it.range.last + 1).trim() }.orEmpty()
    }

    fun rounded(meters: Int): Int = if (meters in 10..5000) ((meters + 5) / 10) * 10 else meters
}
