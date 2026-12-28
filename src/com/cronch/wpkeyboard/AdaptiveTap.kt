package com.cronch.wpkeyboard

import kotlin.math.min

/**
 * Independent, bounded contextual expansion of a likely letter key's invisible
 * touch region. The original visible rectangles remain unchanged. Run only for
 * a direct letter tap that has already passed the caller's field/privacy and
 * gesture routing checks; gap-only fallback remains a separate decision.
 *
 * Returns the original hit unless an unhinted letter is touched very near an
 * edge that shares a seam with a hinted neighboring letter. No functional key
 * can be captured or remapped. A hinted original always wins. The generic,
 * inline accessors allow KeyboardView to use its real KeyRect objects directly,
 * without building wrapper lists or allocating geometry per tap. The normal
 * center/disabled/no-hints paths never iterate the key list.
 *
 * The limits are original conservative tuning values, NOT recovered Lumia
 * constants: no more than 11% of one key pitch or 15% of either adjacent face
 * dimension, across a gutter no wider than 18% of pitch. Diagonal corner pulls
 * are disallowed. In ambiguous multi-neighbor corner ties, keep the original.
 */
inline fun <T> adaptiveContextTap(
    x: Float, y: Float, raw: T?, keys: List<T>, unit: Float,
    hints: Set<Char>, enabled: Boolean,
    code: (T) -> String, left: (T) -> Float, top: (T) -> Float,
    right: (T) -> Float, bottom: (T) -> Float
): T? {
    if (!enabled || raw == null || hints.isEmpty() || !x.isFinite() || !y.isFinite() ||
        !unit.isFinite() || unit <= 0f) return raw
    val original = code(raw).singleOrNull()?.takeIf { it.isLetter() }?.lowercaseChar()
        ?: return raw
    if (original in hints) return raw
    val l = left(raw); val t = top(raw); val r = right(raw); val b = bottom(raw)
    if (!l.isFinite() || !t.isFinite() || !r.isFinite() || !b.isFinite() ||
        r <= l || b <= t || x < l || x > r || y < t || y > b) return raw
    val bandX = min(unit * .11f, (r - l) * .15f)
    val bandY = min(unit * .11f, (b - t) * .15f)
    val nearLeft = x - l <= bandX; val nearRight = r - x <= bandX
    val nearTop = y - t <= bandY; val nearBottom = b - y <= bandY
    if (!nearLeft && !nearRight && !nearTop && !nearBottom) return raw
    // No candidate may leap across a row/key or pull diagonally across a corner.
    val gutter = unit * .18f
    val tieTolerance = unit * .015f
    var best: T? = null
    var bestDistance = Float.POSITIVE_INFINITY
    var secondDistance = Float.POSITIVE_INFINITY
    for (other in keys) {
        if (other == raw) continue
        val candidate = code(other).singleOrNull()?.takeIf { it.isLetter() }?.lowercaseChar()
            ?: continue
        if (candidate == original || candidate !in hints) continue
        val cl = left(other); val ct = top(other); val cr = right(other); val cb = bottom(other)
        if (!cl.isFinite() || !ct.isFinite() || !cr.isFinite() || !cb.isFinite() ||
            cr <= cl || cb <= ct) continue
        val ownBandX = min(bandX, (cr - cl) * .15f)
        val ownBandY = min(bandY, (cb - ct) * .15f)
        var distance = Float.POSITIVE_INFINITY
        // Require an actual overlapping projection through the seam. Touches at
        // one physical corner must not be attracted across both axes at once.
        if (y >= ct && y <= cb) {
            if (nearLeft && x - l <= ownBandX && cr <= l && l - cr <= gutter)
                distance = min(distance, x - cr)
            if (nearRight && r - x <= ownBandX && cl >= r && cl - r <= gutter)
                distance = min(distance, cl - x)
        }
        if (x >= cl && x <= cr) {
            if (nearTop && y - t <= ownBandY && cb <= t && t - cb <= gutter)
                distance = min(distance, y - cb)
            if (nearBottom && b - y <= ownBandY && ct >= b && ct - b <= gutter)
                distance = min(distance, ct - y)
        }
        if (!distance.isFinite()) continue
        if (distance < bestDistance) {
            secondDistance = bestDistance; best = other; bestDistance = distance
        } else if (distance < secondDistance) {
            secondDistance = distance
        }
    }
    return if (secondDistance - bestDistance <= tieTolerance) raw else best ?: raw
}
