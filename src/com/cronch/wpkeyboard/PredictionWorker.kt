package com.cronch.wpkeyboard

/** Immutable per-editor snapshot. No framework, mutable view or connection on worker. */
data class PredictionInput(
    val before: String, val word: String, val profile: KbUiMode, val style: KbStyle,
    val contextProfile: KbUiMode, val lang: KbLanguage, val shift: ShiftMode,
    val contextEnabled: Boolean, val canLearnContext: Boolean,
    val localWords: List<String>, val localPreceding: List<String>,
    val list: WordList?, val corpus: CorpusContextModel?, val learned: List<String>,
    val mode: AutocorrectMode, val learn: Boolean, val personalLearningAllowed: Boolean, val allowOffensive: Boolean,
    val allowSlurs: Boolean, val slang: Boolean, val tech: Boolean,
    val cronch: Boolean, val emoji: Boolean, val adjacency: (Char, Char) -> Boolean
)
data class PredictionResult(val suggestions: List<String>, val emojis: List<String>,
    val emojiMatch: EmojiKeywords.Match?, val hints: Set<Char>)

fun computePrediction(input: PredictionInput): PredictionResult {
        val before = input.before
        val word = input.word
        val historical = Archaeology.active(input.profile, input.style)
        val suggestionLocale = java.util.Locale(input.lang.code)
        val contextEnabled = input.contextEnabled
        val canLearnContext = input.canLearnContext
        val contextWords = if (contextEnabled) mergeContextSuggestions(
            if (canLearnContext) input.localWords else emptyList(),
            if (input.lang == KbLanguage.EN) input.corpus?.suggestions(before, word, 12).orEmpty() else emptyList(),
            Archaeology.contextWords(input.contextProfile, input.lang, before, word),
            word, 8, Archaeology.specificContextWords(
                input.contextProfile, input.lang, before, word)) { Profanity.predictionAllowed(it, input.allowOffensive, input.allowSlurs) &&
                MatureLexicon.manualAllowed(it,word,input.allowOffensive) }
        else emptyList()
        if (word.isEmpty()) {
            // After a completed tap-typed word, show only manual context candidates.
            // Swipe alternatives above retain priority; no new learning or auto-commit.
            return PredictionResult(contextWords.map { predictionCase("",it,input.shift,suggestionLocale) },
                emptyList(), null, if (contextEnabled && (input.style != KbStyle.WP || !isWp7Era(input.profile)))
                    Archaeology.initialTapHints(contextWords) else emptySet())
        }
        val list = input.list
        val english = input.lang == KbLanguage.EN
        // Unfiltered dictionary works in every language (1.1.14);
        // slang/tech lists stay English-only.
        val allowOffensive = input.allowOffensive
        val allowSlurs = input.allowSlurs
        val learnedOrdered = if (input.learn) input.learned else emptyList()
        val learnedSet = learnedOrdered.toSet()
        val mode = input.mode
        val slangOn = english && input.slang
        val techOn = english && input.tech
        val adjacency = input.adjacency
        val rawCorrections = if (mode == AutocorrectMode.OFF || list == null) emptyList()
            else list.corrections(word, learnedSet, 6, allowOffensive,
                slangOn, techOn, allowSlurs, adjacency)
        val preceding = if (contextCanonical(before).endsWith(contextCanonical(word))) before.dropLast(word.length) else ""
        val strong = if (contextEnabled && english && mode != AutocorrectMode.OFF && preceding.isNotBlank())
            input.corpus?.manualCorrectionContinuations(preceding,word).orEmpty() else emptyList()
        val fallback = list?.contextualCorrectionCandidate(word, learnedSet, slangOn, techOn, adjacency,
            strong, automatic = false)
        val candidates = if (fallback != null && rawCorrections.none { it.equals(fallback,true) })
            rawCorrections + fallback else rawCorrections
        val correctionContext = if (contextEnabled && candidates.size > 1 && preceding.isNotBlank())
            mergeContextSuggestions(
                if (canLearnContext) input.localPreceding else emptyList(),
                if (english) input.corpus?.suggestions(preceding, "", 8).orEmpty() else emptyList(),
                Archaeology.contextWords(input.contextProfile,
                    input.lang, preceding, ""), "", 8) {
                Profanity.predictionAllowed(it, allowOffensive, allowSlurs) &&
                    !MatureLexicon.containsToken(it)
            } else emptyList()
        val rankedCorrections = rankContextCorrections(word, candidates, correctionContext, adjacency)
        // A dominant phrase may move an original, familiar one-edit candidate
        // ahead of a near tie. Keep explicit dictionary exceptions and valid
        // frequency words out of this path (guarded by WordList).
        val fallbackNear = fallback != null && (rawCorrections.isEmpty() ||
            weightedEditDistance(contextCanonical(word), contextCanonical(fallback), adjacency) <=
            weightedEditDistance(contextCanonical(word), contextCanonical(rawCorrections.first()), adjacency) + .5)
        val corrections = if (fallbackNear) listOf(fallback!!) +
            rankedCorrections.filterNot { it.equals(fallback,true) } else rankedCorrections
        val completions = if (list == null) emptyList()
            else list.suggest(word, learnedSet, learnedOrdered, MAX_STRIP_SUGGESTIONS,
                allowOffensive, slangOn, techOn, allowSlurs,
                includeCorrections = false)
                // Keep canonical-case exact forms (twrp -> TWRP).
                .filter { it != word }
                .map { c ->
                    if (input.shift != ShiftMode.OFF && corrections.isEmpty() &&
                        c == c.lowercase())
                        c.replaceFirstChar { it.uppercaseChar() } else c
                }
        val phrases = phraseSuggestions(word, allowOffensive, slangOn, techOn, allowSlurs)
        // Poultry Prediction Engine: CRONCH first, then emoji/phrase,
        // then normal suggestions if space. Manual tap only.
        val prevWord = (if (before.endsWith(word))
            before.dropLast(word.length) else before).trimEnd()
            .split(Regex("[^\\p{L}']+")).lastOrNull { it.isNotEmpty() }
        val cronch = CronchEngine.suggestions(word, prevWord, input.cronch)
        val cronchEmoji = cronch.firstOrNull { CronchEngine.isEmojiEntry(it) }
        val cronchText = cronch.filter { !CronchEngine.isEmojiEntry(it) }
        // Emoji slot at strip end, e.g. crunch -> CRONCH | cronch | 🐔.
        val asciiFace = AsciiKeywords.face(word)
        var emojiMatch: EmojiKeywords.Match? = null
        val emojis = when {
            cronchEmoji != null -> listOf(cronchEmoji)
            else -> {
                emojiMatch = EmojiKeywords.match(before, word, input.emoji &&
                    (!historical ||
                        Archaeology.contextualEmoji(input.profile)))
                listOfNotNull(emojiMatch?.emoji ?: asciiFace)
            }
        }
        var normal = stripSuggestionsUnfiltered(corrections,
            completions, word, MAX_STRIP_SUGGESTIONS, allowOffensive)
            .filter { n -> cronchText.none { it.equals(n, ignoreCase = true) } }
        // WP: corrected word tapped -> original shown first after it.
        // Manual mode: correction first, original second, swipe for more.
        if (corrections.isNotEmpty() && (list?.contains(word) != true || fallbackNear) &&
            word !in learnedSet) {
            normal = (listOf(corrections.first(), word) +
                normal.filter { it != corrections.first() && it != word })
        }
        if (list != null) normal = preferLiteralCompletions(word,normal,completions,
            list.isFrequentWord(word) || word.lowercase() in learnedSet, list.explicitCorrection(word)) {
            list.isFrequentWord(it) || it.lowercase() in learnedSet
        }
        // The generic strip excludes case-insensitive echoes. Keep the exact
        // ordinary proper-name spelling as an explicit manual candidate.
        val regularExact = listOfNotNull(list?.regularCanonical(word)?.takeIf { it != word })
        val merged = (regularExact + cronchText + contextWords + normal + phrases + completions.filter(Profanity::deliberateOnly))
            .distinctBy { it.lowercase() }.toMutableList()
        // +word add-to-dictionary entry when the word is unknown.
        val known = list?.contains(word) == true ||
            (english && (TechDict.isTech(word) || Slang.isSlang(word) ||
            Profanity.isProfane(word)))
        if (input.learn && input.personalLearningAllowed &&
            offerAddWord(word, known, word in learnedSet)) {
            merged.add("+" + word)
        }
        val eligible = merged.filter {
            MatureLexicon.manualAllowed(it,word,allowOffensive) &&
                (!Profanity.deliberateOnly(it) ||
                    Profanity.predictionAllowed(it, allowOffensive, allowSlurs, word))
        }
        val tail = eligible.filter(Profanity::deliberateOnly).take(2)
        val suggestions = (eligible.filterNot(Profanity::deliberateOnly).take(MAX_STRIP_SUGGESTIONS-tail.size) + tail)
            .map { predictionCase(word,list?.regularCanonical(it) ?: it,input.shift,suggestionLocale) }
            .distinctBy { it.lowercase() }.take(MAX_STRIP_SUGGESTIONS)
        return PredictionResult(suggestions, emojis, emojiMatch,
            if (contextEnabled && (input.style != KbStyle.WP || !isWp7Era(input.profile)))
                Archaeology.nextLetters(word, contextWords + completions) else emptySet())
    }


/** One worker, at most one pending request. New requests replace stale queued work. */
class LatestPredictionWorker {
    private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var pending: (() -> Unit)? = null
    private var running = false
    private var closed = false
    @Synchronized fun submit(job: () -> Unit) {
        if (closed) return
        pending = job
        if (running) return
        running = true
        executor.execute {
            while (true) {
                val next = synchronized(this) {
                    val task = pending; pending = null
                    if (task == null) running = false
                    task
                } ?: break
                try { next() } catch (_: Exception) { /* state remains usable */ }
            }
        }
    }
    @Synchronized fun clear() { pending = null }
    @Synchronized fun close() { closed = true; pending = null; executor.shutdownNow() }
}

/** Only literal prefix continuations survive while recalculating. No stale autocorrect
 * or mature-term suggestions from another token or editor. */
fun pendingLiteralSuggestions(previous: List<String>, prefix: String,
    allowOffensive: Boolean, allowSlurs: Boolean): List<String> =
    if (prefix.isEmpty()) emptyList() else previous.filter {
        it.startsWith(prefix,true) && !it.startsWith("+") &&
            !Profanity.deliberateOnly(it) && !MatureLexicon.containsToken(it) &&
            Profanity.predictionAllowed(it,allowOffensive,allowSlurs,prefix)
    }
