package com.cronch.wpkeyboard

fun main() {
    fun pronoun(before: String, after: String, boundary: String, expected: String?) {
        check(englishPronounAtBoundary(before, after, boundary) == expected) {
            "Pronoun rule failed: ${before.takeLast(10)}, ${after}, ${boundary}"
        }
    }
    pronoun("i", "", " ", "I")
    pronoun("hello i", "", ".", "I")
    pronoun("and i'm", "", " ", "I'm")
    pronoun("and i’ll", "", "?", "I’ll")
    pronoun("then i'd", "", "", "I'd")
    pronoun("then i've", "", "!", "I've")
    pronoun("i", "tem", " ", null)
    pronoun("hi", "", " ", null)
    pronoun("word_i", "", " ", null)
    pronoun("user@i", "", " ", null)
    pronoun("https://i", "", ".", null)
    pronoun("i", "", "@", null)
    pronoun("i", "", "/", null)
    pronoun("i", "", "'", null)
    pronoun("I", "", " ", null)
    for (page in listOf("NUMBER", "SYM", "SYM2", "ALPHA", "EMOJI")) {
        check(digitReturnEligible(true,page,EditorKeyboardScope.NORMAL,false,"2") ==
            (page in listOf("NUMBER","SYM","SYM2")))
        check(!digitReturnEligible(false,page,EditorKeyboardScope.NORMAL,false,"2"))
        check(!digitReturnEligible(true,page,EditorKeyboardScope.NORMAL,true,"2"))
        check(!digitReturnEligible(true,page,EditorKeyboardScope.NUMBER,false,"2"))
        check(!digitReturnEligible(true,page,EditorKeyboardScope.URL,false,"2"))
        check(!digitReturnEligible(true,page,EditorKeyboardScope.NORMAL,false,"!"))
    }
    check(clampNumberReturnDelayMs(-1) == 0 && clampNumberReturnDelayMs(9000) == 3000)
    check(nubSafeGrabRadius(13f,3.5f,29f,6f) == 16.5f)
    check(nubSafeGrabRadius(13f,3.5f,18f,6f) == 12f)
    check(nubSafeGrabRadius(13f,3.5f,4f,6f) == 0f)
    check(screenshotIdleHintAllowed(true,false,false,false,false))
    check(!screenshotIdleHintAllowed(true,true,false,false,false))
    check(!screenshotIdleHintAllowed(true,false,true,false,false))
    check(!screenshotIdleHintAllowed(true,false,false,true,false))
    check(!screenshotIdleHintAllowed(true,false,false,false,true))
    println("PASS pronoun boundaries, digit page/scope rules, bounded nub tolerance, idle screenshot hint")
}
