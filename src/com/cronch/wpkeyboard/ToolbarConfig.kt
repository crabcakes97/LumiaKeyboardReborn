package com.cronch.wpkeyboard

/** Stable shortcut identities; the order is also the configurable overflow order. */
object ToolbarConfig {
    val actions = listOf(
        "TB_COPY" to "Copy", "TB_PASTE" to "Paste", "TB_CUT" to "Cut",
        "TB_SELECT_ALL" to "Select all", "TB_CLIPBOARD" to "Clipboard",
        "TB_VOICE" to "Voice", "TB_EMOJI" to "Emoji", "TB_EDIT" to "Edit",
        "TB_SETTINGS" to "Settings", "TB_LANGUAGE" to "Language",
        "TB_GALLERY" to "Photos", "TB_UNICODE" to "Symbols", "TB_TRANSLATE" to "Translate")
    val ids = actions.map { it.first }
    data class Config(val order: List<String>, val hidden: Set<String>, val customized: Boolean) {
        fun visible() = order.filterNot { it in hidden }
        fun move(id: String, delta: Int): Config {
            val a = order.indexOf(id)
            if (a < 0) return this
            val b = (a + delta).coerceIn(0, order.lastIndex)
            if (a == b) return this
            val next = order.toMutableList()
            next.removeAt(a); next.add(b, id)
            return copy(order = next, customized = true)
        }
        fun toggle(id: String): Config = if (id !in ids) this else
            copy(hidden = if (id in hidden) hidden - id else hidden + id, customized = true)
    }
    fun decode(order: String?, hidden: String?, legacyEmoji: Boolean): Config {
        val custom = order != null || hidden != null
        val known = order.orEmpty().split(',').filter { it in ids }.distinct()
        return Config(known + ids.filterNot { it in known },
            if (custom) hidden.orEmpty().split(',').filter { it in ids }.toSet()
            else if (legacyEmoji) emptySet() else setOf("TB_EMOJI"), custom)
    }
    fun defaults() = Config(ids, emptySet(), false)

    /** A custom direct strip shows the first available shortcuts, in saved order.
     * Overflow always remains reachable, with enough room reserved for candidates. */
    fun layout(widthDp: Float, kind: ToolbarStripKind, micInMode: Boolean,
               config: Config, available: Set<String>): ToolbarStripLayout {
        val width = widthDp.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
        val nominal = when(kind) { ToolbarStripKind.FLAT -> 32f; ToolbarStripKind.CIRCLES -> 36f; ToolbarStripKind.MODERN -> 40f }
        val visible = config.visible().filter { it in available }
        val mic = micInMode && "TB_VOICE" in visible
        val reserve = minOf(72f, width * .4f)
        val capacity = ((width - reserve) / nominal).toInt().coerceAtLeast(1)
        val direct = visible.filterNot { mic && it == "TB_VOICE" }
            .take((capacity - 1 - if (mic) 1 else 0).coerceIn(0, 5))
        val right = direct + "TB_ELLIPSIS"
        val count = right.size + if (mic) 1 else 0
        return ToolbarStripLayout(mic, right, minOf(nominal, (width - reserve) / count))
    }
}

enum class ClipboardTab { TEXT, PHOTOS }


enum class ClipboardSection { CURRENT, PINNED, HISTORY, PHOTOS }
fun clipboardSections(tab: ClipboardTab, hasCurrent: Boolean, hasPinned: Boolean,
                      hasHistory: Boolean, hasPhotos: Boolean): List<ClipboardSection> = when (tab) {
    ClipboardTab.TEXT -> listOfNotNull(
        ClipboardSection.CURRENT.takeIf { hasCurrent },
        ClipboardSection.PINNED.takeIf { hasPinned },
        ClipboardSection.HISTORY.takeIf { hasHistory })
    ClipboardTab.PHOTOS -> listOfNotNull(ClipboardSection.PHOTOS.takeIf { hasPhotos })
}
