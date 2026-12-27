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
            def.copy(weight = 1f, longPressCode = if (def.alternateDefault != null) def.longPressCode
                else if (row == 0) "1234567890".getOrNull(c)?.toString() else null)
        }
        val shift = base[2].firstOrNull { it.code == Layouts.SHIFT } ?: return base
        val back = base[2].lastOrNull { it.code == Layouts.BACK } ?: return base
        return listOf(letters(0), letters(1), listOf(shift) + letters(2) + listOf(back)) + base.drop(3)
    }
    companion object {
        val defaultRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        val colemakRows = listOf("qwfpgjluy;", "arstdhneio", "zxcvbkm")
        /** Normalize only harmless row separators/spacing; never silently drop symbols. */
        fun canonical(raw: String?): String? {
            if (raw == null || raw.length > 256) return null
            val rows = raw.lowercase(java.util.Locale.ROOT).split('/')
                .map { it.filterNot { c -> c == ' ' || c == '\t' } }
            return if (validationError(rows) == null) rows.joinToString("/") else null
        }
        private fun validationError(rows: List<String>): String? {
            if (rows.size != 3) return "Enter exactly three letter rows."
            if (rows[0].length !in 9..10) return "Top row needs 9 or 10 letters/keys."
            if (rows[1].length !in 9..10) return "Home row needs 9 or 10 letters/keys."
            if (rows[2].length != 7) return "Bottom letter row needs 7 letters."
            val all = rows.joinToString("")
            if (all.any { it !in 'a'..'z' && it != ';' }) return "Use only English A–Z and an optional semicolon."
            if (';' in rows[2] || all.count { it == ';' } > 1) return "At most one semicolon is allowed in the top or home row."
            val letterCount = IntArray(26)
            for (ch in all) if (ch in 'a'..'z') letterCount[ch - 'a']++
            if (letterCount.all { it == 1 }) return null
            val missing = ('a'..'z').filter { letterCount[it - 'a'] == 0 }.joinToString("").uppercase(java.util.Locale.ROOT)
            val repeated = ('a'..'z').filter { letterCount[it - 'a'] > 1 }.joinToString("").uppercase(java.util.Locale.ROOT)
            if (missing.isNotEmpty() || repeated.isNotEmpty()) return listOfNotNull(
                missing.takeIf { it.isNotEmpty() }?.let { "Missing: $it." },
                repeated.takeIf { it.isNotEmpty() }?.let { "Repeated: $it." }
            ).joinToString(" ")
            return null
        }
        fun validationError(raw: String): String? {
            if (raw.length > 256) return "Layout is too long."
            return validationError(raw.lowercase(java.util.Locale.ROOT).split('/')
                .map { it.filterNot { c -> c == ' ' || c == '\t' } })
        }
        fun parse(raw: String?): CustomLetters? {
            val canonical = canonical(raw) ?: return null
            val rows = canonical.split('/')
            return if (rows == defaultRows) null else CustomLetters(rows)
        }
        fun valid(raw: String): Boolean = canonical(raw) != null
    }
}

/** Private, per-mode named presets. A layout has a unique name AND unique
 * canonical rows, so the active preset can be inferred from the existing
 * CUSTOM_LETTERS key (keeps old renderer and downgrade compatibility).
 * Catalog entries are bounded local text, never executable or uploaded. */
data class NamedCustomLayout(val name: String, val rows: String)

object CustomLayoutCatalog {
    const val MAX_PRESETS = 20
    const val MAX_NAME = 40
    val qwerty = CustomLetters.defaultRows.joinToString("/")
    val colemak = CustomLetters.colemakRows.joinToString("/")
    fun builtinName(rows: String): String? = when (rows) {
        qwerty -> "QWERTY"
        colemak -> "Colemak"
        else -> null
    }
    fun nameKey(name: String): String = name.trim().lowercase(java.util.Locale.ROOT)
    fun validateName(name: String): String? = when {
        name.isBlank() -> "Enter a layout name."
        name.trim().length > MAX_NAME -> "Layout name is limited to $MAX_NAME characters."
        name.any { Character.isISOControl(it) || it == '\u2028' || it == '\u2029' } -> "Use a single-line name."
        nameKey(name) in setOf("qwerty", "colemak", "original", "original english layout") -> "That name belongs to a built-in layout."
        else -> null
    }
    /** Bounded, robust parse. Malformed, duplicate, or built-in entries are ignored. */
    fun decode(raw: String?): List<NamedCustomLayout> {
        if (raw == null || raw.length > MAX_PRESETS * (MAX_NAME + 40) * 2) return emptyList()
        val presets = mutableListOf<NamedCustomLayout>()
        for (line in raw.split('\n')) {
            if (presets.size == MAX_PRESETS) break
            val parts = line.split('\t', limit = 2)
            if (parts.size != 2) continue
            val name = parts[0].trim()
            val rows = CustomLetters.canonical(parts[1]) ?: continue
            if (validateName(name) != null || builtinName(rows) != null || presets.any {
                    nameKey(it.name) == nameKey(name) || it.rows == rows }) continue
            presets.add(NamedCustomLayout(name, rows))
        }
        return presets
    }
    fun encode(presets: List<NamedCustomLayout>): String = presets.joinToString("\n") { "${it.name}\t${it.rows}" }
    /** Preserve pre-catalog manual selections when opening this mode's list. */
    fun withImportedActive(entries: List<NamedCustomLayout>, activeRows: String): List<NamedCustomLayout> {
        if (builtinName(activeRows) != null || entries.any { it.rows == activeRows } || entries.size >= MAX_PRESETS)
            return entries
        if (CustomLetters.canonical(activeRows) == null) return entries
        val name = (1..MAX_PRESETS + 1).map { if (it == 1) "Imported layout" else "Imported layout $it" }
            .first { candidate -> entries.none { nameKey(it.name) == nameKey(candidate) } }
        return entries + NamedCustomLayout(name, activeRows)
    }
}

object LayoutProfiles {
    fun key(mode: KbUiMode, name: String): String = "layout.${mode.id}.$name"
    fun scoped(key: String?): Boolean = key?.startsWith("layout.") == true
}


/** A bounded, reversible editor draft. Swapping two tiles never loses letters. */
class CustomLayoutDraft(raw: String) {
    private var rows = (CustomLetters.canonical(raw) ?: CustomLayoutCatalog.qwerty)
        .split('/').map { it.toMutableList() }
    var selected: Pair<Int, Int>? = null
        private set
    val encoded: String get() = rows.joinToString("/") { it.joinToString("") }
    fun load(raw: String): Boolean {
        val canonical = CustomLetters.canonical(raw) ?: return false
        rows = canonical.split('/').map { it.toMutableList() }
        selected = null
        return true
    }
    fun tap(row: Int, column: Int): Boolean {
        if (row !in rows.indices || column !in rows[row].indices) return false
        val next = row to column
        val first = selected
        if (first == null) { selected = next; return true }
        if (first == next) { selected = null; return true }
        val copy = rows.map { it.toMutableList() }
        val a = copy[first.first][first.second]
        copy[first.first][first.second] = copy[row][column]
        copy[row][column] = a
        if (CustomLetters.canonical(copy.joinToString("/") { it.joinToString("") }) == null) return false
        rows = copy; selected = null
        return true
    }
}
