package com.cronch.wpkeyboard

import java.nio.ByteBuffer
import java.util.Locale

/**
 * Read-only compact English continuation index. The stored asset contains
 * aggregate licensed corpus counts, not raw sentences or user data.
 * Only the line offsets reside in managed memory. Lookups allocate at most
 * one bounded row at each backoff depth. Asset initialization is off UI.
 */
class CorpusContextModel private constructor(private val data: ByteBuffer,
                                              private val starts: IntArray) {
    val contextCount: Int get() = starts.size
    private fun compare(row: Int, key: String): Int {
        val from = starts[row]
        var j = 0
        while (from + j < data.limit()) {
            val b = data.get(from + j).toInt() and 255
            if (b == 9 || b == 10) return if (j == key.length) 0 else -1
            if (j >= key.length) return 1
            val d = b - key[j].code
            if (d != 0) return d
            j++
        }
        return 1
    }

    private data class Continuation(val word: String, val count: Int)
    // Only public corpus keys and rows, not typed prefixes or learned words.
    // A small bounded access-order cache avoids repeated binary scans while
    // the user extends the same token. All cached data is already in the asset.
    private val cache = object : LinkedHashMap<String, List<Continuation>>(24, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Continuation>>?) = size > 24
    }
    @Synchronized private fun row(key: String): List<Continuation> =
        cache[key] ?: readRow(key).also { if (it.isNotEmpty()) cache[key] = it }
    private fun readRow(key: String): List<Continuation> {
        var low = 0; var high = starts.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val c = compare(mid, key)
            if (c < 0) low = mid + 1
            else if (c > 0) high = mid - 1
            else {
                val begin = starts[mid] + key.length + 1
                val end = if (mid == starts.lastIndex) data.limit() else starts[mid+1]
                if (end - begin !in 1..512) return emptyList()
                val bytes = ByteArray(end - begin)
                val copy = data.duplicate()
                copy.position(begin); copy.get(bytes)
                return String(bytes, Charsets.US_ASCII).trim().split(' ').mapNotNull { token ->
                    val word = token.substringBefore(':', "")
                    val count = token.substringAfter(':', "").toIntOrNull()
                    if (count != null && count > 0 && trustedContextToken(word)) Continuation(word, count) else null
                }.take(8)
            }
        }
        return emptyList()
    }

    /** Longest available context first, then shorter contexts with distinct candidates. */
    fun suggestions(before: String, prefix: String, limit: Int = 5): List<String> {
        if (limit <= 0 || prefix.length > 32) return emptyList()
        val p = contextCanonical(prefix)
        val prior = if (p.isEmpty()) before
            else if (contextCanonical(before).endsWith(p)) before.dropLast(prefix.length)
            else return emptyList()
        val history = corpusContextTail(prior, 5)
        val out = LinkedHashSet<String>()
        for (n in history.size downTo 1) {
            for (candidate in row(history.takeLast(n).joinToString(" "))) {
                if (candidate.word.startsWith(p) && candidate.word != p) out.add(candidate.word)
                if (out.size >= limit.coerceAtMost(12)) return out.toList()
            }
        }
        return out.toList()
    }
    /**
     * Strong automatic-correction evidence only from a two-or-more-word
     * corpus context. No unigram fallback, no user history, no low-count
     * or close-ranked row. Returns at most one candidate.
     */
    fun strongContinuations(prior: String): List<String> {
        val history = corpusContextTail(prior, 5)
        for (n in history.size downTo 2) {
            val candidates = row(history.takeLast(n).joinToString(" "))
            if (candidates.isEmpty()) continue
            val sorted = candidates.sortedByDescending { it.count }
            val top = sorted.first()
            val runnerUp = sorted.getOrNull(1)?.count ?: 0
            return if (top.count >= 20 && top.count.toLong() >= 3L * runnerUp)
                listOf(top.word) else emptyList()
        }
        return emptyList()
    }
    /** Condition multiword evidence on the observed typo instead of demanding
     * dominance over unrelated next words. Only genuine single edits qualify.
     * Automatic use retains a high corpus support threshold and abstains on
     * close competitors. The caller's WordList still guards known/learned words,
     * sensitive candidates and a closer competing lexical correction. */
    fun correctionContinuations(prior: String, typed: String): List<String> =
        typedContinuations(prior, typed, minimumCount = 20)

    /** Manual strip choices may use lower-count evidence; never auto-commit. */
    fun manualCorrectionContinuations(prior: String, typed: String): List<String> =
        typedContinuations(prior, typed, minimumCount = 8)

    private fun typedContinuations(prior: String, typed: String, minimumCount: Int): List<String> {
        val word = contextCanonical(typed)
        if (word.length !in 4..32 || !trustedContextToken(word)) return strongContinuations(prior)
        val history = corpusContextTail(prior, 5)
        for (n in history.size downTo 2) {
            val candidates = row(history.takeLast(n).joinToString(" "))
            if (candidates.isEmpty()) continue
            // Respect the most specific available row; weak/conflicting evidence
            // must not be promoted by cherry-picking a shorter history.
            val plausible = candidates.filter { singleContextTypo(word, it.word) }
                .sortedByDescending { it.count }
            val top = plausible.firstOrNull() ?: return emptyList()
            val runner = plausible.getOrNull(1)?.count ?: 0
            val global = candidates.maxOf { it.count }
            return if (top.count >= minimumCount && top.count.toLong() >= 3L * runner &&
                top.count.toLong() * 8L >= global) listOf(top.word) else emptyList()
        }
        return emptyList()
    }

    companion object {
        fun fromBuffer(input: ByteBuffer): CorpusContextModel {
            val bytes = input.asReadOnlyBuffer()
            bytes.position(0)
            require(bytes.limit() in 1..16_000_000)
            val found = ArrayList<Int>()
            var begin = 0
            var tab = false
            for (i in 0 until bytes.limit()) {
                when (val b = bytes.get(i).toInt() and 255) {
                    9 -> { require(!tab && i > begin); tab = true }
                    10 -> {
                        require(tab && i - begin <= 512)
                        found.add(begin); begin=i+1; tab=false
                    }
                    in 32..126 -> Unit
                    else -> throw IllegalArgumentException("bad context byte $b")
                }
            }
            require(begin == bytes.limit() && found.isNotEmpty() && found.size <= 150_000)
            // Enforce sorted keys, no duplicate contexts. Only compare the keys,
            // not continuation strings, and discard temporary strings promptly.
            var previous = ""
            for (pos in found) {
                var end = pos
                while (bytes.get(end).toInt() != 9) end++
                val key = ByteArray(end - pos)
                val copy = bytes.duplicate(); copy.position(pos); copy.get(key)
                val now = String(key, Charsets.US_ASCII)
                require(now > previous && now.split(' ').all(::trustedContextToken))
                previous = now
            }
            return CorpusContextModel(bytes, found.toIntArray())
        }
    }
}

/** Exactly one insertion, deletion, substitution or adjacent transposition.
 * Linear and bounded by the corpus token length; ordinary weighted edit
 * distance alone can admit two cheap adjacent substitutions/transpositions. */
internal fun singleContextTypo(a: String, b: String): Boolean {
    if (a == b || kotlin.math.abs(a.length - b.length) > 1) return false
    val first = (0 until minOf(a.length, b.length)).firstOrNull { a[it] != b[it] }
        ?: minOf(a.length, b.length)
    if (a.length == b.length) {
        if (a.regionMatches(first + 1, b, first + 1, a.length - first - 1)) return true
        return first + 1 < a.length && a[first] == b[first+1] && a[first+1] == b[first] &&
            a.regionMatches(first+2,b,first+2,a.length-first-2)
    }
    val short = if (a.length < b.length) a else b
    val long = if (a.length < b.length) b else a
    return short.regionMatches(first,long,first+1,short.length-first)
}

private fun trustedContextToken(word: String): Boolean =
    word.length in 1..32 && word.first() in 'a'..'z' && word.last() in 'a'..'z' &&
        word.all { it in 'a'..'z' || it == '\'' }

/** Normalize both straight and typographic apostrophes for matching only. */
fun contextCanonical(text: String) = text.lowercase(Locale.ROOT).replace('’', '\'')

fun contextHasWordBoundary(prior: String): Boolean {
    if (prior.lastOrNull()?.isWhitespace() != true) return false
    // Whitespace after an Enter must not resurrect a previous sentence.
    return prior.takeLastWhile(Char::isWhitespace).none { it == '\n' || it == '\r' }
}

/** No crossing names, punctuation, invalid tokens or editor/sentence boundaries. */
fun corpusContextTail(prior: String, maxWords: Int): List<String> {
    if (!contextHasWordBoundary(prior)) return emptyList()
    val sentence = prior.trimEnd().takeLastWhile { it !in ".!?;,:\n\r" }
    return contextCanonical(sentence).split(Regex("\\s+"))
        .takeLast(maxWords.coerceIn(1,6)).takeLastWhile(::trustedContextToken)
}

/** Follow user context first, then aggregate corpus, then independent curated fallback. */
fun mergeContextSuggestions(learned: List<String>, corpus: List<String>,
                            curated: List<String>, prefix: String, limit: Int,
                            specificCurated: List<String> = emptyList(),
                            allowed: (String) -> Boolean): List<String> {
    val cap = limit.coerceIn(0,12)
    val canonicalPrefix = contextCanonical(prefix)
    fun eligible(word: String) = contextCanonical(word).let { it.startsWith(canonicalPrefix) && it != canonicalPrefix } && allowed(word)
    val candidates = (learned + corpus + curated).asSequence().filter(::eligible)
        .distinctBy(::contextCanonical).toMutableList()
    // Retain both leading candidates; only a specific phrase may reserve
    // third position. Never evict a deliberate locally learned choice.
    if (cap >= 3 && candidates.size >= 3 &&
        learned.none { it.equals(candidates[2],true) }) {
        val preferred = specificCurated.filter(::eligible)
        if (preferred.isNotEmpty() && candidates.take(3).none { c -> preferred.any { it.equals(c,true) } }) {
            val choice = preferred.first()
            candidates.removeAll { it.equals(choice,true) }
            candidates.add(2,choice)
        }
    }
    return candidates.take(cap)
}


/** Context can resolve near-tied manual corrections, never invent a correction
 * or promote a deteriorated edit candidate. Automatic fixing stays independent. */
fun rankContextCorrections(word: String, corrections: List<String>, context: List<String>,
                           adjacent: (Char, Char) -> Boolean = KeyboardAdjacency::adjacent): List<String> {
    if (corrections.size < 2 || context.isEmpty()) return corrections
    val typed = word.lowercase(Locale.ROOT)
    val top = corrections.first()
    // Keep explicit contraction and canonical-case choices in their existing place.
    if (typed in WordList.contractions || top.equals(word, ignoreCase = true)) return corrections
    val base = weightedEditDistance(typed, top.lowercase(Locale.ROOT), adjacent)
    val contextRank = context.map { it.lowercase(Locale.ROOT) }.distinct()
        .withIndex().associate { it.value to it.index }
    val near = corrections.filter { candidate ->
        weightedEditDistance(typed, candidate.lowercase(Locale.ROOT), adjacent) <= base + .25
    }
    val preferred = near.filter { it.lowercase(Locale.ROOT) in contextRank }
        .minByOrNull { contextRank.getValue(it.lowercase(Locale.ROOT)) } ?: return corrections
    return listOf(preferred) + corrections.filter { it != preferred }
}
