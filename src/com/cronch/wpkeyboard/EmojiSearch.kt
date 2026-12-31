package com.cronch.wpkeyboard

import java.util.Locale

/** Session-local picker query. Never sent to InputConnection or learned words. */
class EmojiSearchState {
    var active = false
        private set
    var query = ""
        private set
    var offset = 0
        private set
    var symbols = false
        private set

    fun open() { active = true; query = ""; offset = 0; symbols = false }
    fun close() { active = false; query = ""; offset = 0; symbols = false }
    fun input(value: String) {
        if (!active || value.isEmpty() || query.length + value.length > 64) return
        query += value; offset = 0
    }
    fun backspace() {
        if (!active || query.isEmpty()) return
        query = query.substring(0, UnicodeGraphemes.left(query, query.length))
        offset = 0
    }
    fun clear() { query = ""; offset = 0 }
    fun toggleSymbols() { if (active) symbols = !symbols }
    fun page(direction: Int, size: Int, count: Int) {
        if (!active || size <= 0) return
        val max = if (count <= 0) 0 else ((count - 1) / size) * size
        offset = (offset + direction.coerceIn(-1, 1) * size).coerceIn(0, max)
    }
    fun visible(size: Int, count: Int): IntRange {
        if (size <= 0 || count <= 0) return IntRange.EMPTY
        val start = offset.coerceIn(0, ((count-1)/size)*size)
        return start until minOf(start + size, count)
    }
}

/** Swipe only inside the results band. A tap or mostly vertical motion
 * never pages accidentally; a release after a horizontal swipe never
 * inserts an emoji. The threshold is expressed in pixels by the view. */
fun emojiSearchSwipeDirection(dx: Float, dy: Float, threshold: Float): Int {
    if (!dx.isFinite() || !dy.isFinite() || !threshold.isFinite() || threshold <= 0f) return 0
    if (kotlin.math.abs(dx) < threshold || kotlin.math.abs(dx) <= kotlin.math.abs(dy)) return 0
    return if (dx < 0f) 1 else -1
}

/** Reverse index keeps all CLDR matches rather than the unique-only suggestion aliases. */
object EmojiPickerSearch {
    private fun normalize(s: String): String = s.lowercase(Locale.ROOT)
        .replace(Regex("[\\p{P}\\s]+"), " ").trim()
    private fun variantKey(s: String): String = s.replace("\uFE0F", "")
    private val asciiAliases = mapOf(
        ":-)" to "smile happy face", ":)" to "smile happy face", ":D" to "laugh happy grin",
        "XD" to "laugh funny grin", "xD" to "laugh funny grin", ":(" to "sad frown",
        ":-(" to "sad frown", "T_T" to "crying tears sad", ";)" to "wink",
        ";-)" to "wink", ":P" to "tongue playful", ":-P" to "tongue playful",
        "<3" to "heart love", "</3" to "broken heart", ":3" to "cute cat",
        "B-)" to "cool sunglasses", "O_O" to "surprised shock",
        "ಠ_ಠ" to "disapproval annoyed", "¯\\_(ツ)_/¯" to "shrug",
        "(╯°□°)╯︵ ┻━┻" to "table flip angry", "( ͡° ͜ʖ ͡°)" to "lenny face",
        "(ಥ﹏ಥ)" to "cry sad tears", "ʕ•ᴥ•ʔ" to "bear face"
    )
    private data class Entry(val glyph: String, val name: String, val keywords: List<String>, val tokens: Set<String>)
    private val entries by lazy {
        val annotations = EmojiAnnotations.searchWordsByGlyph
        val byVariant = annotations.entries.associate { variantKey(it.key) to it.value }
        EmojiData.categories.flatMap { cat -> cat.emojis.map { cat to it } }.distinctBy { it.second }.map { (cat, glyph) ->
            val ascii = cat.id == "ascii"
            val words = annotations[glyph] ?: byVariant[variantKey(glyph)] ?: emptyList()
            val name = if (ascii) normalize(asciiAliases[glyph] ?: "") else normalize(words.firstOrNull() ?: "")
            val keywords = (words.drop(1) + if (ascii) listOf("ascii", "emoticon", "kaomoji", "text face",
                asciiAliases[glyph].orEmpty()) else listOf(cat.label)).map(::normalize).filter(String::isNotBlank)
            val tokens = (listOf(name) + keywords).flatMap { it.split(' ') }.filter(String::isNotBlank).toSet()
            Entry(glyph, name, keywords, tokens)
        }
    }
    /** Limit is applied after font filtering. A punctuation-only query can still match a text face literally. */
    fun search(query: String, supported: (String) -> Boolean = { true }, limit: Int = Int.MAX_VALUE): List<String> {
        if (query.isBlank() || limit <= 0) return emptyList()
        val raw = query.trim()
        val norm = normalize(raw)
        val parts = norm.split(' ').filter(String::isNotBlank)
        val scores = entries.mapNotNull { e ->
            val literal = e.glyph.equals(raw, ignoreCase = true)
            val prefix = EmojiData.isAsciiFace(e.glyph) && e.glyph.startsWith(raw, true)
            val rank = when {
                literal -> 0
                prefix -> 1
                norm.isBlank() -> return@mapNotNull null
                e.name == norm -> 2
                norm in e.keywords -> 3
                e.name.startsWith(norm) -> 4
                e.keywords.any { it.startsWith(norm) } -> 5
                parts.all { q -> e.tokens.any { t -> t.startsWith(q) } } -> 6
                else -> return@mapNotNull null
            }
            e.glyph to rank
        }
        return scores.sortedBy { it.second }.asSequence().map { it.first }.filter(supported).take(limit).toList()
    }
}
