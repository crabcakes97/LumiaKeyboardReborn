package com.cronch.wpkeyboard

/** Canvas-independent geometry used by both rendering and touch routing. */
data class ClipboardRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    fun contains(x: Float, y: Float) = x >= left && x < right && y >= top && y < bottom
}
enum class ClipboardControl { TEXT, PHOTOS, GIFS, GALLERY, CLEAR, CANCEL, CONFIRM }
sealed class ClipboardConfirmation {
    object ClearText : ClipboardConfirmation()
    object ClearPhotos : ClipboardConfirmation()
    object ClearGifs : ClipboardConfirmation()
    data class DeletePhoto(val id: String) : ClipboardConfirmation()
    fun validFor(tab: ClipboardTab) = when (this) {
        ClearText -> tab == ClipboardTab.TEXT
        ClearPhotos -> tab == ClipboardTab.PHOTOS
        ClearGifs -> tab == ClipboardTab.GIFS
        is DeletePhoto -> tab != ClipboardTab.TEXT
    }
}
data class ClipboardHeaderGeometry(val controls: List<Pair<ClipboardControl, ClipboardRect>>, val height: Float)
fun clipboardHeaderGeometry(width: Float, density: Float, tab: ClipboardTab,
                            confirmation: ClipboardConfirmation?, availableHeight: Float = Float.MAX_VALUE,
                            showGifs: Boolean = true): ClipboardHeaderGeometry {
    val w = width.coerceAtLeast(0f)
    val d = density.coerceAtLeast(.1f)
    val h = 48f * d
    val tabs = listOf(ClipboardControl.TEXT, ClipboardControl.PHOTOS) +
        if (showGifs) listOf(ClipboardControl.GIFS) else emptyList()
    val actions = if (confirmation != null && confirmation.validFor(tab))
        listOf(ClipboardControl.CANCEL, ClipboardControl.CONFIRM)
    else if (tab != ClipboardTab.TEXT) listOf(ClipboardControl.GALLERY, ClipboardControl.CLEAR)
    else listOf(ClipboardControl.CLEAR)
    val all = tabs + actions
    // At narrow widths wrap the controls, preserving 48dp hit regions whenever
    // the panel permits it. Keep the original one-row fallback for short panels.
    val maxColumns = (w / h).toInt().coerceAtLeast(1)
    val wrapped = if (all.size <= maxColumns) listOf(all)
        else tabs.chunked(maxColumns) + actions.chunked(maxColumns)
    val rows = if (availableHeight >= (wrapped.size + 1)*h) wrapped else listOf(all)
    val controls = rows.flatMapIndexed { row, items ->
        items.mapIndexed { i, control ->
            control to ClipboardRect(i*w/items.size, row*h, (i+1)*w/items.size, (row+1)*h)
        }
    }
    return ClipboardHeaderGeometry(controls, rows.size*h)
}
class ClipboardPhotoGrid(width: Float, density: Float) {
    private val d = density.coerceAtLeast(.1f)
    val width = width.coerceAtLeast(0f)
    val columns = (this.width / (84f*d)).toInt().coerceIn(1,4)
    val cellWidth = this.width / columns
    private val gap = minOf(4f*d, cellWidth*.08f)
    val rowHeight = minOf(cellWidth, 140f*d).coerceAtLeast(48f*d)
    fun tile(col: Int): ClipboardRect = ClipboardRect(col*cellWidth+gap, gap,
        (col+1)*cellWidth-gap, rowHeight-gap)
    fun columnAt(x: Float, y: Float, itemCount: Int): Int? {
        if (cellWidth <= 0 || x < 0f || x >= width || y < 0f || y >= rowHeight) return null
        val col = (x/cellWidth).toInt()
        return col.takeIf { it < itemCount && tile(it).contains(x,y) }
    }
}
/** Saved separately even when history changes; only active offset is clamped. */
class ClipboardTabScroll {
    private val values = FloatArray(ClipboardTab.values().size)
    fun save(tab: ClipboardTab, offset: Float) { values[tab.ordinal] = offset.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f }
    fun restore(tab: ClipboardTab) = values[tab.ordinal]
    fun reset(tab: ClipboardTab) { values[tab.ordinal] = 0f }
}
enum class ClipboardTapAction { PASTE_TEXT, DELETE_TEXT, PASTE_PHOTO, DELETE_PHOTO }
data class ClipboardTapTarget(val action: ClipboardTapAction, val value: String)
/** Keep the full 48dp delete target aligned with the drawn card, not its parent. */
fun clipboardListTapAction(photo: Boolean, current: Boolean, x: Float, cardRight: Float,
                           density: Float): ClipboardTapAction =
    if (!current && x >= cardRight - 48f*density) {
        if (photo) ClipboardTapAction.DELETE_PHOTO else ClipboardTapAction.DELETE_TEXT
    } else if (photo) ClipboardTapAction.PASTE_PHOTO else ClipboardTapAction.PASTE_TEXT

fun clipboardConfirmedTap(down: ClipboardTapTarget?, up: ClipboardTapTarget?, moved: Boolean): ClipboardTapTarget? =
    down?.takeIf { !moved && it == up }

/** Two compact lines preview more of the stored text without slicing a grapheme. */
fun clipboardPreviewLines(text: String, width: Float, measure: (String)->Float): List<String> {
    if (text.isEmpty() || width <= 0f) return emptyList()
    if (measure(text) <= width) return listOf(text)
    var pos = 0
    while (pos < text.length) {
        val next = UnicodeGraphemes.right(text,pos)
        if (next <= pos || measure(text.substring(0,next)) > width) break
        pos = next
    }
    if (pos == 0) return listOf(ellipsizeToWidth(text,width,measure))
    val space = text.lastIndexOf(' ',pos-1)
    val split = if (space > pos/2) space else pos
    return listOf(text.substring(0,split).trimEnd(),
        ellipsizeToWidth(text.substring(split).trimStart(),width,measure))
}


/** Actual keyboard's scaled bottom-row geometry is the clipping boundary. */
fun clipboardListBottom(height: Float, headerBottom: Float, scaledRowHeight: Float,
                        bottomPadding: Float, density: Float): Float =
    (height - scaledRowHeight*.92f - bottomPadding - 6f*density).coerceAtLeast(headerBottom)

/** Language list row actions update the same screen in place. */
data class LanguageSelectionState(val enabled: List<KbLanguage>, val active: KbLanguage) {
    fun toggle(lang: KbLanguage): LanguageSelectionState {
        val next = if (lang in enabled) {
            if (enabled.size <= 1) enabled else enabled.filterNot { it == lang }
        } else enabled + lang
        return LanguageSelectionState(next, active.takeIf { it in next } ?: next.first())
    }
    fun activate(lang: KbLanguage): LanguageSelectionState =
        LanguageSelectionState(if (lang in enabled) enabled else enabled + lang, lang)
}

/** Clear only the selected history; system clipboard and pinned text are separate. */
fun clearClipboardTab(tab: ClipboardTab, text: ClipboardHistory, photos: ImageHistory): List<String> =
    when(tab) {
        ClipboardTab.TEXT -> { text.clearHistory(); emptyList() }
        ClipboardTab.PHOTOS, ClipboardTab.GIFS ->
            photos.ordered().filter { clipboardImageBelongs(tab, it.mime) }
                .map { it.id }.also { ids -> ids.forEach { photos.delete(it) } }
    }

/** Distinct photo/GIF histories share a bounded private store, not a network catalog. */
fun clipboardImageBelongs(tab: ClipboardTab, mime: String): Boolean = when (tab) {
    ClipboardTab.TEXT -> false
    ClipboardTab.PHOTOS -> !mime.equals("image/gif", ignoreCase = true)
    ClipboardTab.GIFS -> mime.equals("image/gif", ignoreCase = true)
}

/** Reject mislabeled GIFs and unreasonable logical canvas sizes before transfer.
 * Never decode/re-encode selected GIF bytes: preserve frames and timings. */
fun validLocalGifHeader(bytes: ByteArray): Boolean {
    if (bytes.size < 14 || bytes.size > 24 * 1024 * 1024) return false
    val signature = String(bytes, 0, 6, Charsets.US_ASCII)
    if (signature != "GIF87a" && signature != "GIF89a") return false
    fun u16(offset: Int) = (bytes[offset].toInt() and 255) or
        ((bytes[offset + 1].toInt() and 255) shl 8)
    val w = u16(6); val h = u16(8)
    return w in 1..4096 && h in 1..4096 && w.toLong() * h <= 4_194_304L
}
