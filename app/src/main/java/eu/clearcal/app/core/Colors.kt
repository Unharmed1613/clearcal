package eu.clearcal.app.core

/** For calendars, and for events of calendars that exist only on the phone. */
val PALETTE: List<Int> = ColorName.entries.filter { it != ColorName.GRAY }.map { it.color }

/** What TalkBack calls a color. [below]: the hue in degrees where the next name starts. */
enum class ColorName(val color: Int, val below: Int) {
    RED(0xFFA4161A.toInt(), 10),
    ORANGE(0xFFC2570C.toInt(), 38),
    YELLOW(0xFFB08900.toInt(), 70),
    GREEN(0xFF2E7D32.toInt(), 160),
    TURQUOISE(0xFF00796B.toInt(), 190),
    BLUE(0xFF2D628C.toInt(), 245),
    VIOLET(0xFF5E4B9C.toInt(), 300),
    PINK(0xFF8E3B6E.toInt(), 345),
    GRAY(0xFF616161.toInt(), 0),
}

/** By hue, whatever the brightness. */
fun colorName(color: Int): ColorName {
    val hue = hue(color) ?: return ColorName.GRAY
    return ColorName.entries.firstOrNull { hue < it.below } ?: ColorName.RED
}

/** In degrees. null: gray. */
private fun hue(color: Int): Double? {
    val r = (color shr 16 and 0xFF) / 255.0
    val g = (color shr 8 and 0xFF) / 255.0
    val b = (color and 0xFF) / 255.0
    val max = maxOf(r, g, b)
    val range = max - minOf(r, g, b)
    if (range < 0.1) return null
    val sector = when (max) {
        r -> (g - b) / range
        g -> (b - r) / range + 2
        else -> (r - g) / range + 4
    }
    return (sector * 60 + 360) % 360
}
