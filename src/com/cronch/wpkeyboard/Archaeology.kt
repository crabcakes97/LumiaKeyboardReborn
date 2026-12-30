package com.cronch.wpkeyboard

/** Default clean-room flat phone profiles; original modern/desktop behavior stays intact. */
object Archaeology {
    fun active(mode: KbUiMode, style: KbStyle): Boolean =
        style == KbStyle.WP && (isWp7Era(mode) || isWp8Era(mode) || isW10Mobile(mode))

    /**
     * Actual selected stock firmware references. The asset name and display bucket
     * are observed metadata, not extracted visual constants or proof of behavior.
     * Older WP7.0/7.5 remain independent generation approximations. 1709
     * is an inspected emulator reference, not a claim of exact stock hardware behavior.
     */
    data class FirmwareReference(val device: String, val os: String,
                                 val suggestionAssetBucket: String?,
                                 val architecture: String? = null,
                                 val textInputFrameworkVersion: String? = null,
                                 val crossVersionResourceDifference: Boolean = false,
                                 val shared81ResourceEvidence: Boolean = false,
                                 val inspectedSettingsLabels: Int? = null,
                                 val componentEvidence: String? = null)
    fun firmwareReference(mode: KbUiMode): FirmwareReference? = when (mode) {
        KbUiMode.WP78 -> FirmwareReference("Lumia 900", "7.10.8858", null,
            inspectedSettingsLabels = 107,
            componentEvidence = "SuggestionsBar resource identifiers match the later family; exact visual dimensions are not established.")
        KbUiMode.WP80 -> FirmwareReference("Lumia 520", "8.00.10211", "480×800",
            inspectedSettingsLabels = 141,
            componentEvidence = "Independent higher-resolution cross-check: Lumia 1020 WP8 GDR2 8.00.10328, 768×1280. Matching settings assets and US English dictionary; distinct suggestion-bar resource bucket. Do not infer key dimensions from resource byte sizes.")
        KbUiMode.WP81 -> FirmwareReference("Lumia 930", "8.10.12397", "1080×1920",
            shared81ResourceEvidence = true)
        KbUiMode.WP81U2 -> FirmwareReference("Lumia 640", "8.10.15148", "720×1280",
            shared81ResourceEvidence = true)
        KbUiMode.W10M1511 -> FirmwareReference("Lumia 950", "10.0.10586 (1511)", "1440×2560",
            architecture = "ARM", textInputFrameworkVersion = "10.0.10586.318",
            crossVersionResourceDifference = true,
            componentEvidence = "PRI semantic references include gesture, correction, cursor, emoji and suggestions; exact visual defaults are not established.")
        KbUiMode.LUMIA -> FirmwareReference("Official Windows 10 Mobile emulator", "10.0.15254.1 (1709)", "1440×2560",
            architecture = "x86", textInputFrameworkVersion = "10.0.15254.1",
            crossVersionResourceDifference = true,
            componentEvidence = "PRI semantic references include gesture, correction, cursor, emoji and suggestions; exact visual defaults are not established.")
        else -> null
    }

    // Original Lumia 950 Nov 2015 three-size comparison (2048px source):
    // small pitch=56, medium=61.4, large=67.7; center within the active region.
    // Measured normalized row heights are about 0.151 of occupied grid width.
    fun w10SizeFraction(index: Int): Float = when (index.coerceIn(0,2)) {
        0 -> 560f / 677f
        1 -> 614f / 677f
        else -> 1f
    }
    fun w10GridGeometry(width: Float, offset: Float, size: Int): Pair<Float,Float> {
        val w = width * w10SizeFraction(size)
        return w to (offset + (width-w)/2f)
    }

    /** The documented 950 size chooser narrows the key grid, not the strip.
     * Preserve the active one-hand surface and any non-reference profile.
     * Returns (width, x). */
    fun stripGeometry(gridWidth: Float, gridX: Float, activeWidth: Float, activeX: Float,
                      w10CompactReference: Boolean): Pair<Float, Float> =
        if (w10CompactReference) activeWidth to activeX else gridWidth to gridX

    /** Original two-stroke space cue, measured on the 2015 Lumia 950 URL
     * screenshot across all three sizes: ~.39 pitch wide, ~.025 pitch per
     * stroke, center ~.125 face height from the top. No graphic copied. */
    data class W10SpaceMark(val width: Float, val centerY: Float,
                            val stroke: Float, val halfSpacing: Float)
    fun w10SpaceMark(pitch: Float, faceWidth: Float, faceHeight: Float): W10SpaceMark {
        val p = pitch.takeIf(Float::isFinite)?.coerceAtLeast(0f) ?: 0f
        val w = faceWidth.takeIf(Float::isFinite)?.coerceAtLeast(0f) ?: 0f
        val h = faceHeight.takeIf(Float::isFinite)?.coerceAtLeast(0f) ?: 0f
        val stroke = minOf(p * 0.025f, h * 0.04f)
        return W10SpaceMark(minOf(p * 0.39f, w * 0.70f), h * 0.125f,
            stroke, stroke)
    }

    /** Reference comparison shows the glyphs scale with the selected grid
     * size (not the full-width strip). Only the W10 flat reference uses this. */
    fun w10KeyScale(w10Reference: Boolean, size: Int): Float =
        if (w10Reference) w10SizeFraction(size) else 1f

    /** Kyle's Windroid comparison: compact modifier glyphs, not smaller touch targets.
     * Preserve all other modes and the user's reference-grid size selection. */
    fun w10ModifierIconScale(reference: Boolean, scaleWithSize: Boolean, size: Int): Float =
        if (reference) 0.76f * w10KeyScale(scaleWithSize, size) else 1f

    /** Constrain original glyph graphics to the key face, with a small margin. */
    fun keyIconFit(preferred: Float, faceWidth: Float, faceHeight: Float,
                   naturalWidth: Float, naturalHeight: Float, inset: Float): Float {
        if (!preferred.isFinite() || preferred <= 0f || naturalWidth <= 0f || naturalHeight <= 0f)
            return 0f
        return minOf(preferred, (faceWidth - inset * 2) / naturalWidth,
            (faceHeight - inset * 2) / naturalHeight).coerceAtLeast(0f)
    }

    /** Actual measured label ink bounds follow the user-selected label size first;
     * only constrain it when it would paint outside the available face. */
    fun w10LabelFit(textWidth: Float, textHeight: Float, faceWidth: Float,
                    faceHeight: Float, inset: Float): Float =
        minOf(1f, if (textWidth > 0f) (faceWidth - 2f * inset).coerceAtLeast(0f) / textWidth else 1f,
            if (textHeight > 0f) (faceHeight - 2f * inset).coerceAtLeast(0f) / textHeight else 1f)

    // Original responsive typography for historical suggestion strips. Scale
    // against actual keyboard pitch, not proprietary constants or hardware DPI.
    data class ClassicStripMetrics(val textDp: Float, val minCellDp: Float, val paddingDp: Float)
    fun classicStripMetrics(mode: KbUiMode, widthDp: Float): ClassicStripMetrics {
        val ref = firmwareReference(mode)
        val scale = (widthDp / 360f).coerceIn(0.85f, 1.12f)
        // WP7.8 uses the compact original text-only strip presentation; later
        // modes retain the emoji and modern toolbar without fixed pixel widths.
        val base = if (ref?.device == "Lumia 900") 15.5f else 16f
        return ClassicStripMetrics(base * scale, 58f * scale, 30f * scale)
    }

    fun contextualPrediction(mode: KbUiMode, style: KbStyle): Boolean =
        style != KbStyle.WP || (active(mode, style) && !isWp7Era(mode))

    fun shapeWriting(mode: KbUiMode): Boolean =
        mode == KbUiMode.WP81 || mode == KbUiMode.WP81U2 || isW10Mobile(mode)

    fun contextualEmoji(mode: KbUiMode): Boolean = shapeWriting(mode)

    // Confirmed Nokia Lumia 800 (7.5) p26, Lumia 900 (7.8) p23,
    // Lumia 520/1020 (8.0), then the 8.1 and W10M families.
    // April 2011 Microsoft keyboard engineering tips cover pre-Mango WP7.
    // Single-symbol glide is not word swipe.
    fun heldSymbolGlide(mode: KbUiMode): Boolean = mode == KbUiMode.WP70 || mode == KbUiMode.WP75 ||
        mode == KbUiMode.WP78 || mode == KbUiMode.WP80 || isWp81Family(mode) || isW10Mobile(mode)

    fun heldLanguageSelector(mode: KbUiMode): Boolean =
        mode == KbUiMode.WP80 || isWp81Family(mode)

    fun spaceMode(mode: KbUiMode, multi: Boolean, chosen: SpacebarMode): SpacebarMode =
        if (isW10Mobile(mode) && multi) SpacebarMode.LANGUAGE else chosen

    fun isWp81Family(mode: KbUiMode): Boolean =
        mode == KbUiMode.WP81 || mode == KbUiMode.WP81U2

    // Microsoft WP8.1 published portrait (Add-word/Fractions) visual
    // reference: 72px pitch, 62px face, 10px gap at 720px keyboard.
    // Manufacturer landscape reference: 53px pitch, 49px face.
    // U2 shares the 8.1 family approximation, not separately measured constants.
    fun gapFraction(mode: KbUiMode, landscape: Boolean = false): Float = when {
        isWp7Era(mode) -> 6f / 48f // Lumia 510 WP7.8 runtime, shared 900-era visual reference
        isWp81Family(mode) -> if (landscape) 4.5f / 53f else 10f / 72f
        isWp8Era(mode) -> 0.11f // Lumia 1020 launch landscape photo, provisional portrait interpolation
        // Lumia 950 manual p50 diagram: approx 56px pitch, 5–6px horizontal
        // gutter at 700dpi. Xiaomi QA showed .21 faces nearly touching.
        // Diagram-informed candidate only; not an extracted Lumia constant.
        isW10Mobile(mode) -> 0.10f
        else -> 0.055f
    }

    /** Independent Android adaptation, not an undocumented Lumia layout constant.
     * Width is actual usable keyboard width in dp (already accounts for one-hand mode).
     * Preserve the familiar normal-width layout and limit vertical stretching. */
    fun adaptiveClassicScale(widthDp: Float): Float =
        if (!widthDp.isFinite() || widthDp <= 0f) 1f else (widthDp / 360f).coerceIn(0.85f, 1.12f)

    fun referenceRowDp(mode: KbUiMode, widthDp: Float, landscape: Boolean, userBaseDp: Float): Float {
        if (!widthDp.isFinite() || widthDp <= 0f) return userBaseDp
        if (isW10Mobile(mode)) {
            val reference = if (landscape) (widthDp * 0.095f).coerceIn(32f,52f)
                else (widthDp * 102f / 677f).coerceIn(38f,72f)
            return (reference * userBaseDp / 56f).coerceIn(if (landscape) 32f else 38f,
                if (landscape) 52f else 78f)
        }
        if (isWp7Era(mode) || mode == KbUiMode.WP80) {
            // WP7.8 real 480px image: 84px row pitch; WP8.0 Nokia
            // 1020 manual diagram: ~27/155. Not vendor layout constants.
            if (landscape) return userBaseDp.coerceAtMost(52f)
            val fraction = if (isWp7Era(mode)) 84f/480f else 27f/155f
            return (widthDp * fraction * userBaseDp / 56f).coerceIn(38f,78f)
        }
        if (!isWp81Family(mode)) return userBaseDp
        val reference = if (landscape) (widthDp * 52f / 530f).coerceIn(32f, 52f)
            else (widthDp * 110f / 720f).coerceIn(44f, 68f)
        // Scale the reference by the existing Small/Normal/Large option.
        // Accessibility lower bound and landcape cap are Android adaptations.
        return (reference * userBaseDp / 56f).coerceIn(if (landscape) 32f else 40f,
            if (landscape) 56f else 78f)
    }

    /** Scale the independently chosen Android font by measured lowercase glyph
     * height, not a proprietary font or a fixed sp across device widths. */
    fun earlyVisualLabelDp(mode: KbUiMode, pitchPx: Float, measuredGlyphPx: Float,
                           probeDp: Float = 20f): Float {
        if (!(isWp7Era(mode) || mode == KbUiMode.WP80) ||
            !pitchPx.isFinite() || pitchPx <= 0f ||
            !measuredGlyphPx.isFinite() || measuredGlyphPx <= 0f) return probeDp
        val xHeight = if (isWp7Era(mode)) 16f/48f else .31f
        return (probeDp * pitchPx * xHeight / measuredGlyphPx).coerceIn(14f,32f)
    }

    fun referenceStripDp(mode: KbUiMode, widthDp: Float, landscape: Boolean, userDp: Float): Float {
        if (!widthDp.isFinite() || widthDp <= 0f || landscape || userDp != Adjust.STRIP_DEF.toFloat()) return userDp
        val reference = if (isWp81Family(mode)) widthDp * 98f / 720f
            else if (isW10Mobile(mode)) widthDp * 88f / 677f
            else if (isWp7Era(mode) || isWp8Era(mode)) userDp * adaptiveClassicScale(widthDp)
            else return userDp
        return reference.coerceIn(Adjust.STRIP_MIN.toFloat(), Adjust.STRIP_MAX.toFloat())
    }

    /** Nominal proportions from guide diagrams and period screenshots, not stock constants. */
    fun bottom(lang: KbLanguage, mode: KbUiMode, multi: Boolean, email: Boolean,
               optionalComma: Boolean, symbols: Boolean = false): List<KeyDef> {
        val old = isWp7Era(mode)
        val modern = isW10Mobile(mode)
        if (modern && email && !symbols) {
            // Actual 2015 Lumia 950 Edge URL screenshot: &123, emoji/language,
            // .com (hold for suffixes), short space, period, return; comma is absent.
            return listOf(KeyDef("&123", Layouts.SYM, 1.5f),
                if (multi) KeyDef(lang.keyLabel, Layouts.ENG, 1f) else KeyDef("", Layouts.EMOJI, 1f),
                Layouts.dotComKey.copy(weight=1.5f),
                KeyDef(lang.displayName, Layouts.SPACE, 3f),
                KeyDef(".", ".", 1.5f, longPress = "," + eraPeriodAlternates(lang,mode)),
                KeyDef("", Layouts.ENTER, 1.5f))
        }
        val row = ArrayList<KeyDef>()
        row += if (symbols) KeyDef("abc", Layouts.ABC, 1.5f) else KeyDef("&123", Layouts.SYM, 1.5f)
        val emoji = KeyDef("", Layouts.EMOJI, 1f)
        val language = KeyDef(lang.keyLabel, Layouts.ENG, 1f)
        val wp80SingleAlpha = mode == KbUiMode.WP80 && !multi && !email && !symbols
        val comma = KeyDef(",", ",", if (modern || wp80SingleAlpha) 1f else .75f,
            longPress = Layouts.commaLongPress(lang))
        val period = KeyDef(".", ".", if (wp80SingleAlpha) 1.5f else 1f,
            longPress = "," + eraPeriodAlternates(lang,mode))
        val enter = KeyDef("", Layouts.ENTER, if (wp80SingleAlpha) 1.75f else 1.5f)
        val includeComma = modern || wp80SingleAlpha || symbols || (optionalComma && multi && isWp8Era(mode))
        if (email) row += Layouts.dotComKey
        else if (modern) row += if (multi) language else emoji
        else {
            if (!old && multi) row += language
            row += emoji
        }
        if ((modern || wp80SingleAlpha) && includeComma) row += comma
        // Early phone keyboard labels the space key; W10M uses language/mark.
        val spaceIndex = row.size
        row += KeyDef(if (modern) lang.displayName else "space", Layouts.SPACE, 1f)
        if (old && multi && !email) row += language
        if (!modern && !wp80SingleAlpha && includeComma) row += comma
        row += period
        row += enter
        val used = row.filterIndexed { i, _ -> i != spaceIndex }.sumOf { it.weight.toDouble() }.toFloat()
        row[spaceIndex] = row[spaceIndex].copy(weight = 10f - used)
        return row
    }

    fun alpha(lang: KbLanguage, mode: KbUiMode, multi: Boolean, email: Boolean,
              comma: Boolean): List<List<KeyDef>> {
        val letters=Layouts.alphaFor(lang,false,email).dropLast(1)
        // Microsoft WP8.1 English O screenshot: Ø Œ Ö Ò Ô Ó O,
        // initial base O, no inherited top-row number 9.
        val mapped=if(isWp81Family(mode)&&lang==KbLanguage.EN) letters.map { row ->
            row.map { if(it.code=="o")it.copy(longPress="øœöòôóo",longPressCode=null,alternateDefault="o")else it }
        } else letters
        return mapped+listOf(bottom(lang,mode,multi,email,comma))
    }

    fun symbols(lang: KbLanguage, mode: KbUiMode, multi: Boolean, email: Boolean,
                comma: Boolean, second: Boolean): List<List<KeyDef>> {
        val original = if (second) Layouts.symbols2 else Layouts.symbols
        val rows = original.dropLast(1).mapIndexed { i, r ->
            when {
                // Primary 8.1 reference shows pounds and backslash.
                // Retain dollar and slash via the independent second page.
                isWp81Family(mode) && !second && i == 0 ->
                    r.map { if (it.code == "1") it.copy(longPress = "1½⅓¼", alternateDefault = "1") else it }
                isWp81Family(mode) && !second && i == 1 -> r.map {
                    when (it.code) {
                        "$" -> it.copy(label = "£", code = "£", longPress = "$€¥₹¢")
                        "/" -> it.copy(label = "\\", code = "\\", longPress = "/|")
                        else -> it
                    }
                }
                isWp81Family(mode) && second -> r.map {
                    when (it.code) {
                        "£" -> it.copy(label = "$", code = "$", longPress = "£€¥₹¢")
                        "\\" -> it.copy(label = "/", code = "/", longPress = "\\|")
                        else -> it
                    }
                }
                else -> r
            }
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
        "looking" to listOf("forward", "for", "at"),
        "on the way" to listOf("home", "back", "there"),
        "i am on my" to listOf("way", "phone", "break"),
        "can you please" to listOf("send", "check", "help"),
        "could you please" to listOf("let", "send", "check"),
        "i would like to" to listOf("know", "see", "try"),
        "i hope you have" to listOf("a", "fun", "time"),
        "it is going to" to listOf("be", "work", "rain"),
        "i will be there" to listOf("soon", "tomorrow", "later"),
        "thank you for" to listOf("helping", "coming", "sharing"),
        "how are" to listOf("you", "things", "they"),
        "what do" to listOf("you", "we", "they"),
        "would you" to listOf("like", "mind", "please"),
        "can we" to listOf("meet", "talk", "go"),
        "i need to" to listOf("go", "check", "work"),
        "where are you" to listOf("now", "going", "from"),
        "what do you" to listOf("think", "mean", "want"),
        "i am going to" to listOf("go", "try", "work"),
        "let me know" to listOf("if", "when", "how"),
        "would you like" to listOf("to", "some", "a"),
        // Original common conversational continuations, independently authored.
        "do you know" to listOf("where", "what", "how"),
        "i do not know" to listOf("why", "what", "how"),
        "i think we should" to listOf("go", "try", "wait"),
        "i was wondering if" to listOf("you", "we", "it"),
        "would it be possible to" to listOf("meet", "change", "try"),
        "i wanted to ask you" to listOf("about", "something", "if"),
        "i just wanted to let you" to listOf("know"),
        "i am looking forward to" to listOf("seeing", "meeting", "hearing"),
        "if you have any" to listOf("questions", "ideas", "time"),
        "i will let you know" to listOf("when", "if", "soon"),
        "i have been thinking about" to listOf("it", "this", "that"),
        "is there anything else" to listOf("you", "we", "that"),
        "i will be back in" to listOf("a", "an", "the"),
        "please make sure that you" to listOf("have", "can", "are"),
        "tell me what you think" to listOf("about", "of"),
        "did not get a chance to" to listOf("see", "check", "reply"),
        "i am not sure if" to listOf("i", "it", "we"),
        "it would be nice to" to listOf("see", "meet", "have"),
        "i can take a look" to listOf("at", "now", "later"),
        "get back to me" to listOf("when", "if", "soon"),
        "we will have to" to listOf("wait", "see", "check"),
        "i do not think that" to listOf("is", "will", "was"),
        "i have no idea" to listOf("what", "why", "how"),
        "what are you going to" to listOf("do", "say", "eat"),
        "do you want me to" to listOf("help", "call", "come"),
        "i hope you are doing" to listOf("well", "okay", "fine"),
        "i will see you" to listOf("later", "tomorrow", "soon"),
        "can you tell me" to listOf("why", "what", "how"),
        "thank you so much for" to listOf("helping", "coming", "sharing"),
        "when you get a chance" to listOf("please", "let", "can")
    )

    /** Only a genuine multiword suffix can reserve a low-priority visible slot.
     * Single-word generic fallbacks cannot displace strong corpus results. */
    fun specificContextWords(mode: KbUiMode, lang: KbLanguage, before: String, prefix: String): List<String> {
        if (isWp7Era(mode) || lang != KbLanguage.EN) return emptyList()
        val prior = if (prefix.isEmpty()) before else if (before.endsWith(prefix, true)) before.dropLast(prefix.length)
            else return emptyList()
        val words = corpusContextTail(prior, 6)
        for (count in words.size downTo 2) {
            val match = contexts[words.takeLast(count).joinToString(" ")] ?: continue
            val result = match.filter { it.startsWith(prefix,true) && !it.equals(prefix,true) }
            if (result.isNotEmpty()) return result.take(3)
        }
        return emptyList()
    }

    fun contextWords(mode: KbUiMode, lang: KbLanguage, before: String, prefix: String): List<String> {
        if (isWp7Era(mode) || lang != KbLanguage.EN) return emptyList()
        val prior = if (prefix.isEmpty()) before else if (before.endsWith(prefix, true))
            before.dropLast(prefix.length) else return emptyList()
        if (prior.lastOrNull()?.isWhitespace() != true) return emptyList()
        val words = contextTail(prior, 6)
        if (words.isEmpty()) return emptyList()
        return (words.size downTo 1).flatMap { count -> contexts[words.takeLast(count).joinToString(" ")].orEmpty() }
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
        left + width * if (side == NubSide.LEFT) 0.25f else NUB_RIGHT_FX

    /** Context hints only from already-visible local completions, never from sensitive fields. */
    fun nextLetters(prefix: String, candidates: List<String>): Set<Char> {
        if (prefix.isEmpty()) return emptySet()
        val p = prefix.lowercase()
        return candidates.asSequence().map { it.lowercase() }
            .filter { it.startsWith(p) && it.length > p.length }
            .map { it[p.length] }.filter { it.isLetter() }.take(5).toSet()
    }

    /** A small next-word cue for ambiguous first-letter touches only. */
    fun initialTapHints(candidates: List<String>): Set<Char> = candidates.asSequence()
        .mapNotNull { it.lowercase().firstOrNull() }.filter { it.isLetter() }.take(3).toSet()

    /** Conservative gap-only tie break; a direct hit on a visible key is never remapped. */
    fun gapScore(distanceSquared: Float, hinted: Boolean, unit: Float): Float =
        (distanceSquared - if (hinted) (unit * 0.06f) * (unit * 0.06f) else 0f)
}


/** Bound to the current sentence; no punctuation/newline crossing. */
private val contextWhitespace = Regex("\\s+")
private fun contextTail(prior: String, maxWords: Int): List<String> {
    if (prior.lastOrNull()?.isWhitespace() != true ||
        prior.lastOrNull() == '\n' || prior.lastOrNull() == '\r') return emptyList()
    val sentence = prior.trimEnd().takeLastWhile { it !in ".!?;\n\r" }
    return sentence.lowercase().replace('’', '\'').split(contextWhitespace).takeLast(maxWords)
        .takeLastWhile { it.isNotEmpty() && it.length <= 24 && it.all { c -> c.isLetter() || c == '\'' } }
}

/** Field-scoped contextual word ranking. Only dictionary-known letters are observed by the caller;
 * clear at editor/language change, when learning is disabled, and on input finish. */
class LocalContextRanker(private val maxContexts: Int = 192, private val maxCandidates: Int = 5) {
    init { require(maxContexts > 0 && maxCandidates > 0) }
    private val counts = linkedMapOf<String, LinkedHashMap<String, Int>>()
    fun clear() = counts.clear()

    private fun keys(prior: String): List<String> {
        if (prior.lastOrNull()?.isWhitespace() != true) return emptyList()
        val words = contextTail(prior, 6)
        return (words.size downTo 1).map { words.takeLast(it).joinToString(" ") }
    }

    private fun prior(before: String, prefix: String): String? =
        if (prefix.isEmpty()) before else if (before.endsWith(prefix, true)) before.dropLast(prefix.length) else null

    fun observe(before: String, word: String, allowed: (String) -> Boolean) {
        val w = word.lowercase().replace('’', '\'')
        if (w.isEmpty() || w.length > 24 || !w.all { it.isLetter() || it == '\'' } || !allowed(w)) return
        val prev = prior(before.trimEnd(), word) ?: return
        for (k in keys(prev).asReversed()) {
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
