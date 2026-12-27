package com.cronch.wpkeyboard

/** Independent scale choices, not recovered Microsoft measurements. */
object MetroSliderMetrics {
    const val THUMB_WIDTH_DP = 12f
    const val THUMB_HEIGHT_DP = 24f
    const val TRACK_HEIGHT_DP = 4f
    const val TOUCH_HEIGHT_DP = 48f
    const val EDGE_PADDING_DP = 12f
}
private fun metroMix(from: Int, to: Int, amount: Float): Int {
    val t = amount.coerceIn(0f,1f)
    fun ch(s: Int): Int = (((from ushr s) and 255)*(1f-t) + ((to ushr s) and 255)*t).toInt()
    return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}
data class MetroSliderColors(val thumb: Int, val active: Int, val inactive: Int)
fun metroSliderColors(accent: Int, foreground: Int, muted: Int,
                      enabled: Boolean, pressed: Boolean): MetroSliderColors {
    if (!enabled) {
        val disabled = (muted and 0x00ffffff) or 0x88000000.toInt()
        return MetroSliderColors(disabled,disabled,(muted and 0x00ffffff) or 0x44000000)
    }
    return MetroSliderColors(if (pressed) metroMix(accent,foreground,.28f) else accent,
        accent,muted)
}
fun metroFooterStack(availableWidth: Int, horizontalPadding: Int, creditWidth: Int, linkWidth: Int): Boolean =
    creditWidth.toLong() + linkWidth.toLong() + horizontalPadding.toLong() > availableWidth.toLong()
