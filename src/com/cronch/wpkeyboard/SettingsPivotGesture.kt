package com.cronch.wpkeyboard

import kotlin.math.abs

/** A page gesture must be owned before any child receives UP. Vertical scrolling
 * and horizontal controls keep their own streams. No velocity-only fling gate:
 * deliberate slow page drags and a final batched displacement work as well. */
class SettingsPivotGesture(private val slopPx: Float, private val minTravelPx: Float,
                           private val dominance: Float = 1.45f) {
    enum class Axis { NONE, HORIZONTAL, OTHER }
    private var axis = Axis.OTHER
    private var x0 = 0f
    private var y0 = 0f
    private var initialPage = -1
    val owned: Boolean get() = axis == Axis.HORIZONTAL

    fun begin(page: Int, x: Float, y: Float, allowed: Boolean) {
        initialPage = page
        x0 = x; y0 = y
        axis = if (allowed && x.isFinite() && y.isFinite()) Axis.NONE else Axis.OTHER
    }
    fun move(x: Float, y: Float): Boolean {
        if (axis == Axis.NONE && x.isFinite() && y.isFinite()) {
            val dx = abs(x - x0); val dy = abs(y - y0)
            if (maxOf(dx,dy) > slopPx.coerceAtLeast(1f)) {
                axis = if (dx > dy * dominance) Axis.HORIZONTAL else Axis.OTHER
            }
        }
        return owned
    }
    fun release(x: Float, y: Float, currentPage: Int, lastPage: Int): Int? {
        move(x,y)
        val dx = x - x0; val dy = y - y0
        val result = if (owned && initialPage == currentPage && x.isFinite() && y.isFinite() &&
            abs(dx) >= minTravelPx && abs(dx) > abs(dy)*dominance) {
            val next = (currentPage + if (dx < 0) 1 else -1).coerceIn(0,lastPage)
            next.takeIf { it != currentPage }
        } else null
        cancel()
        return result
    }
    fun cancel() { axis = Axis.OTHER; initialPage = -1 }
}
