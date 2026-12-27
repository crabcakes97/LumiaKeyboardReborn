package com.cronch.wpkeyboard

/** Independent English custom letter permutations, saved separately for each keyboard mode.
 * Keep the bounded 9–10 / 9–10 / 7 letter-row grid and special keys, so the original row geometry is preserved.
 */
class CustomLetters private constructor(val rows: List<String>) {
    val encoded: String get() = rows.joinToString("/")
    private val positions = rows.flatMapIndexed { r, row ->
        row.mapIndexed { c, ch -> ch to (r to c) }
    }.toMap()
    fun adjacent(a: Char, b: Char): Boolean {
        if (a == b) return true
        val pa = positions[a] ?: return false
        val pb = positions[b] ?: return false
        return kotlin.math.abs(pa.first - pb.first) <= 1 &&
            kotlin.math.abs(pa.second - pb.second) <= 1
    }
    fun apply(base: List<List<KeyDef>>): List<List<KeyDef>> {
        if (base.size < 3) return base
        // Letter identity follows the glyph, including accent alternates.
        // Numeric long-holds stay bound to top-row positions.
        val lookup = base.take(3).flatten().filter { it.code.length == 1 && it.code[0] in 'a'..'z' }
            .associateBy { it.code[0] }
        if (lookup.size != 26) return base
        fun letters(row: Int): List<KeyDef> = rows[row].mapIndexed { c, ch ->
            val def = lookup[ch] ?: KeyDef(";", ";", longPress = ":")
            def.copy(weight = 1f, longPressCode = if (row == 0) "1234567890".getOrNull(c)?.toString() else null)
        }
        val shift = base[2].firstOrNull { it.code == Layouts.SHIFT } ?: return base
        val back = base[2].lastOrNull { it.code == Layouts.BACK } ?: return base
        return listOf(letters(0), letters(1), listOf(shift) + letters(2) + listOf(back)) + base.drop(3)
    }
    companion object {
        val defaultRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        val colemakRows = listOf("qwfpgjluy;", "arstdhneio", "zxcvbkm")
        fun parse(raw: String?): CustomLetters? {
            val rows = raw?.lowercase(java.util.Locale.ROOT)?.split('/')?.map { it.trim() } ?: return null
            if (rows.size != 3 || rows[0].length !in 9..10 || rows[1].length !in 9..10 || rows[2].length != 7) return null
            val all = rows.joinToString("")
            if (all.any { it !in 'a'..'z' && it != ';' } || all.count { it == ';' } > 1) return null
            val letters = all.filter { it != ';' }
            if (letters.length != 26 || letters.toSet() != ('a'..'z').toSet()) return null
            if (';' in rows[2]) return null
            return if (rows == defaultRows) null else CustomLetters(rows)
        }
        fun valid(raw: String): Boolean = parse(raw) != null ||
            raw.lowercase(java.util.Locale.ROOT).split('/').map { it.trim() } == defaultRows
    }
}

object LayoutProfiles {
    fun key(mode: KbUiMode, name: String): String = "layout.${mode.id}.$name"
    fun scoped(key: String?): Boolean = key?.startsWith("layout.") == true
}
