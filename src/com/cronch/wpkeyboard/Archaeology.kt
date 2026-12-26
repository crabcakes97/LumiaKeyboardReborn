package com.cronch.wpkeyboard

/** Default clean-room flat phone profiles; original modern/desktop behavior stays intact. */
object Archaeology {
    fun active(mode: KbUiMode, style: KbStyle): Boolean =
        style == KbStyle.WP && (isWp7Era(mode) || isWp8Era(mode) || mode == KbUiMode.LUMIA)

    fun shapeWriting(mode: KbUiMode): Boolean =
        mode == KbUiMode.WP81 || mode == KbUiMode.WP81U2 || mode == KbUiMode.LUMIA

    fun contextualEmoji(mode: KbUiMode): Boolean = shapeWriting(mode)

    fun spaceMode(mode: KbUiMode, multi: Boolean, chosen: SpacebarMode): SpacebarMode =
        if (mode == KbUiMode.LUMIA && multi) SpacebarMode.LANGUAGE else chosen

    fun gapFraction(mode: KbUiMode): Float = when {
        isWp7Era(mode) -> 0.085f
        isWp8Era(mode) -> 0.075f
        else -> 0.055f
    }

    /** Nominal proportions from guide diagrams and period screenshots, not stock constants. */
    fun bottom(lang: KbLanguage, mode: KbUiMode, multi: Boolean, email: Boolean,
               optionalComma: Boolean, symbols: Boolean = false): List<KeyDef> {
        val old = isWp7Era(mode)
        val modern = mode == KbUiMode.LUMIA
        val row = ArrayList<KeyDef>()
        row += if (symbols) KeyDef("abc", Layouts.ABC, 1.5f) else KeyDef("&123", Layouts.SYM, 1.5f)
        val emoji = KeyDef("", Layouts.EMOJI, 1f)
        val language = KeyDef(lang.keyLabel, Layouts.ENG, 1f)
        val comma = KeyDef(",", ",", 0.75f, longPress = Layouts.commaLongPress(lang))
        val period = KeyDef(".", ".", 1f, longPress = "," + Layouts.periodLongPress(lang))
        val enter = KeyDef("", Layouts.ENTER, 1.5f)
        val includeComma = modern || symbols || (optionalComma && multi && isWp8Era(mode))
        if (email) row += Layouts.dotComKey
        else if (modern) row += if (multi) language else emoji
        else {
            if (!old && multi) row += language
            row += emoji
        }
        if (modern && includeComma) row += comma
        // Early phone keyboard labels the space key; W10M uses language/mark.
        val spaceIndex = row.size
        row += KeyDef(if (modern) lang.displayName else "space", Layouts.SPACE, 1f)
        if (old && multi && !email) row += language
        if (!modern && includeComma) row += comma
        row += period
        row += enter
        val used = row.filterIndexed { i, _ -> i != spaceIndex }.sumOf { it.weight.toDouble() }.toFloat()
        row[spaceIndex] = row[spaceIndex].copy(weight = 10f - used)
        return row
    }

    fun alpha(lang: KbLanguage, mode: KbUiMode, multi: Boolean, email: Boolean,
              comma: Boolean): List<List<KeyDef>> = Layouts.alphaFor(lang, false, email)
        .dropLast(1) + listOf(bottom(lang, mode, multi, email, comma))

    fun symbols(lang: KbLanguage, mode: KbUiMode, multi: Boolean, email: Boolean,
                comma: Boolean, second: Boolean): List<List<KeyDef>> {
        val original = if (second) Layouts.symbols2 else Layouts.symbols
        val rows = original.dropLast(1).mapIndexed { i, r ->
            if (i == 2 && mode != KbUiMode.LUMIA && !second)
                r.map { if (it.code == Layouts.SYM2) it.copy(label = "⇧") else it }
            else r
        }
        return rows + listOf(bottom(lang, mode, multi, email, comma, symbols = true))
    }

    // Small original English context seed; no personal text is stored or uploaded.
    // The existing dictionary and Poultry Prediction Engine remain the primary ranking paths.
    private val contexts = mapOf(
        "good" to listOf("morning", "night", "luck"),
        "see" to listOf("you", "ya", "the"),
        "see you" to listOf("soon", "later", "tomorrow"),
        "have" to listOf("a", "fun", "you"),
        "have a" to listOf("great", "nice", "good"),
        "please" to listOf("let", "send", "check"),
        "let me" to listOf("know", "check", "see"),
        "where" to listOf("is", "are", "did"),
        "are you" to listOf("ready", "okay", "coming"),
        "on my" to listOf("way", "phone", "desk"),
        "be" to listOf("right", "safe", "there"),
        "be right" to listOf("back", "there"),
        "nice to" to listOf("meet", "see", "hear"),
        "it was" to listOf("great", "nice", "fun"),
        "talk to" to listOf("you", "me", "them"),
        "looking" to listOf("forward", "for", "at")
    )

    fun contextWords(mode: KbUiMode, lang: KbLanguage, before: String, prefix: String): List<String> {
        if (isWp7Era(mode) || lang != KbLanguage.EN) return emptyList()
        val prior = if (prefix.isEmpty()) before else if (before.endsWith(prefix, true))
            before.dropLast(prefix.length) else return emptyList()
        if (prior.lastOrNull()?.isWhitespace() != true) return emptyList()
        val words = prior.trimEnd().lowercase().split(Regex("\\s+")).takeLast(2)
        if (words.isEmpty() || words.any { w -> w.isEmpty() || !w.all { it.isLetter() } }) return emptyList()
        return (contexts[words.joinToString(" ")].orEmpty() + contexts[words.last()].orEmpty())
            .distinct().filter { it.startsWith(prefix, true) && !it.equals(prefix, true) }.take(3)
    }

    /** The light-theme reference shows an accent core, inner key-tone face and outer gutter-tone ring.
     * Fractions approximate the photographed key pitch; no stock assets or extracted measurements. */
    data class NubGeometry(val core: Float, val inner: Float, val outer: Float, val grab: Float)
    fun nubGeometry(unit: Float, pct: Int): NubGeometry {
        val u = unit.coerceAtLeast(1f)
        val scaled = u * Adjust.clampNub(pct) / 100f
        val outer = (scaled * 0.32f).coerceAtMost(u * 0.42f)
        return NubGeometry(outer * 0.25f, outer * 0.64f, outer,
            (outer + u * 0.045f).coerceAtMost(u * 0.44f))
    }

    fun nubBoundary(left: Float, width: Float, side: NubSide): Float =
        left + width * if (side == NubSide.LEFT) 0.25f else 0.75f

    /** Context hints only from already-visible local completions, never from sensitive fields. */
    fun nextLetters(prefix: String, candidates: List<String>): Set<Char> {
        if (prefix.isEmpty()) return emptySet()
        val p = prefix.lowercase()
        return candidates.asSequence().map { it.lowercase() }
            .filter { it.startsWith(p) && it.length > p.length }
            .map { it[p.length] }.filter { it.isLetter() }.take(5).toSet()
    }

    /** Conservative gap-only tie break; a direct hit on a visible key is never remapped. */
    fun gapScore(distanceSquared: Float, hinted: Boolean, unit: Float): Float =
        (distanceSquared - if (hinted) (unit * 0.04f) * (unit * 0.04f) else 0f)
}


/** Field-scoped contextual word ranking. Only dictionary-known letters are observed by the caller;
 * clear at editor/language change, when learning is disabled, and on input finish. */
class LocalContextRanker(private val maxContexts: Int = 128, private val maxCandidates: Int = 5) {
    init { require(maxContexts > 0 && maxCandidates > 0) }
    private val counts = linkedMapOf<String, LinkedHashMap<String, Int>>()
    fun clear() = counts.clear()

    private fun keys(prior: String): List<String> {
        if (prior.lastOrNull()?.isWhitespace() != true) return emptyList()
        val words = prior.trimEnd().lowercase().split(Regex("\\s+")).takeLast(2)
            .takeLastWhile { it.isNotEmpty() && it.length <= 24 && it.all(Char::isLetter) }
        return if (words.size == 2) listOf(words.joinToString(" "), words.last()) else words
    }

    private fun prior(before: String, prefix: String): String? =
        if (prefix.isEmpty()) before else if (before.endsWith(prefix, true)) before.dropLast(prefix.length) else null

    fun observe(before: String, word: String, allowed: (String) -> Boolean) {
        val w = word.lowercase()
        if (w.isEmpty() || w.length > 24 || !w.all(Char::isLetter) || !allowed(w)) return
        val prev = prior(before.trimEnd(), word) ?: return
        for (k in keys(prev)) {
            if (!k.split(' ').all(allowed)) continue
            val old = counts.remove(k) ?: linkedMapOf()
            if (w !in old && old.size >= maxCandidates) {
                old.minByOrNull { it.value }?.let { old.remove(it.key) }
            }
            old[w] = ((old[w] ?: 0) + 1).coerceAtMost(20)
            counts[k] = old
            while (counts.size > maxContexts) counts.remove(counts.keys.first())
        }
    }

    fun suggest(before: String, prefix: String): List<String> {
        val prev = prior(before, prefix) ?: return emptyList()
        return keys(prev).flatMap { counts[it]?.entries.orEmpty().sortedByDescending { e -> e.value }.map { e -> e.key } }
            .distinct().filter { it.startsWith(prefix, true) && !it.equals(prefix, true) }.take(3)
    }
}
