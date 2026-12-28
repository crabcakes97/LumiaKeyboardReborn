package com.cronch.wpkeyboard

private val englishPronounPattern = Regex("""(?:^|[\s(\[{'"“‘])(i(?:['’](?:m|d|ll|ve))?)$""", RegexOption.IGNORE_CASE)
/** Only a completed English pronoun in prose, not an identifier, handle or path. */
fun englishPronounAtBoundary(before: String, after: String, boundary: String): String? {
    if (boundary.length > 1 || (boundary.isNotEmpty() &&
        !boundary[0].isWhitespace() && boundary[0] !in """.,!?;)]}”" """)) return null
    if (after.firstOrNull()?.let { it.isLetterOrDigit() || it in "_@/\\'-’" } == true) return null
    val token = englishPronounPattern.find(before)?.groupValues?.get(1) ?: return null
    if (!token.startsWith("i")) return null
    return "I" + token.drop(1)
}
fun digitReturnEligible(enabled: Boolean, page: String, scope: EditorKeyboardScope,
                        protected: Boolean, text: String): Boolean =
    enabled && !protected && scope == EditorKeyboardScope.NORMAL &&
        page in setOf("NUMBER", "SYM", "SYM2") && text.length == 1 && text[0] in '0'..'9'
const val NUMBER_RETURN_MAX_MS = 3000
fun clampNumberReturnDelayMs(ms: Int): Int = ms.coerceIn(0, NUMBER_RETURN_MAX_MS)
fun nubSafeGrabRadius(base: Float, extra: Float, nearestCenter: Float, centerMargin: Float): Float =
    (base + extra.coerceAtLeast(0f)).coerceAtMost((nearestCenter - centerMargin).coerceAtLeast(0f))
fun screenshotIdleHintAllowed(enabled: Boolean, wordActive: Boolean, rankingPending: Boolean,
                              selection: Boolean, suggestionsVisible: Boolean): Boolean =
    enabled && !wordActive && !rankingPending && !selection && !suggestionsVisible
