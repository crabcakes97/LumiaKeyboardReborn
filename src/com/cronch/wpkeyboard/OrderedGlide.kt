package com.cronch.wpkeyboard

/**
 * Main-thread sequencing for asynchronously decoded glides. Typed/command
 * actions accepted while a glide is outstanding replay in order after the
 * matching result, not ahead of the word. An editor lifecycle change discards
 * its outstanding glide and queued interactions instead of writing elsewhere.
 */
class OrderedGlideGate(private val maxQueued: Int = 64) {
    init { require(maxQueued > 0) }
    private var serial = 0L
    private var active: Long? = null
    private val queued = java.util.ArrayDeque<() -> Unit>()
    private var draining = false
    val pending: Boolean get() = active != null

    fun begin(): Long {
        check(active == null)
        val token = ++serial
        active = token
        return token
    }
    fun current(token: Long): Boolean = active == token

    /** Defer only while awaiting a swipe. Overflow cancels that one glide,
     * never silently drops accepted tap actions; drain until the next glide. */
    fun defer(action: () -> Unit): Boolean {
        if (!pending) return false
        queued.addLast(action)
        if (queued.size >= maxQueued) {
            active = null
            drain()
        }
        return true
    }

    fun complete(token: Long, apply: () -> Unit): Boolean {
        if (!current(token)) return false
        active = null
        try { apply() } finally { drain() }
        return true
    }

    private fun drain() {
        if (draining) return
        draining = true
        try {
            while (!pending && queued.isNotEmpty()) queued.removeFirst().invoke()
        } finally {
            draining = false
        }
    }

    fun clear() {
        active = null
        queued.clear()
        // Token numbers are never reused even after clear.
    }
}

/** Immutable comparison of editor text around the cursor and selected range.
 * Used only locally; avoid applying a delayed glide to a changed field. */
data class GlideEditorSnapshot(val before: String?, val after: String?, val selected: String?,
                               val absoluteSelectionStart: Int? = null,
                               val absoluteSelectionEnd: Int? = null)

fun glideEditorUnchanged(original: GlideEditorSnapshot, current: GlideEditorSnapshot): Boolean =
    original == current && (original.before != null || original.after != null)

/** Retain chronological samples, including the final release position.
 * Ordinary traces are never resampled here; pathological long gestures are
 * bounded to protect input latency and memory. */
class GlideTrace(private val maxPoints: Int = 2048) {
    init { require(maxPoints >= 4) }
    private val points = ArrayList<SwipePoint>()
    val size: Int get() = points.size
    val view: List<SwipePoint> get() = points
    fun clear() = points.clear()
    fun add(point: SwipePoint, minDistance: Float, forceEnd: Boolean = false) {
        if (!point.x.isFinite() || !point.y.isFinite()) return
        val last = points.lastOrNull()
        if (last == point) return
        if (last != null && !forceEnd &&
            kotlin.math.hypot(point.x-last.x,point.y-last.y) <= minDistance) return
        if (points.size >= maxPoints) {
            // Preserve the path start, most recent sample and arc distribution.
            val reduced = resampleSwipePath(points, maxPoints/2)
            points.clear(); points.addAll(reduced)
        }
        points.add(point)
    }
    fun snapshot(): List<SwipePoint> = points.toList()
}

/** Last-pointer events are tied to the tracked glide owner. */
fun glideOwnerLifted(ownerId: Int, liftedId: Int, cancelled: Boolean): Boolean =
    !cancelled && ownerId >= 0 && ownerId == liftedId

/** Independent non-spatial page transition. Keeping key faces at their hit
 * coordinates makes an immediate tap safe throughout the animation. */
fun pageFadeAlpha(elapsedMs: Long, durationMs: Long = 180L, maxAlpha: Int = 65): Int =
    if (elapsedMs < 0L || elapsedMs >= durationMs || durationMs <= 0) 0
    else (maxAlpha.coerceIn(0,255) * (1f - elapsedMs.toFloat()/durationMs)).toInt()


// Cold startup includes building the dictionary's decoder index; retain
// a bounded budget while preserving the short warmed-up deadline.
fun swipeDecodeBudgetMs(warm: Boolean): Long = if (warm) 2000L else 8000L
const val SPACE_CORRECTION_BUDGET_MS = 350L

/** Scope in-memory word-order counts to an ordinary, learning-enabled app and language. */
fun wordOrderMemoryScope(packageName: String?, language: String, eligible: Boolean,
                         learning: Boolean, secure: Boolean): String? =
    packageName?.takeIf { it.isNotBlank() && eligible && learning && !secure }?.let { "$it/$language" }
