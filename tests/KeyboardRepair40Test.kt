package com.cronch.wpkeyboard

/** Simulates the editor contract without claiming Android device validation. */
fun main() {
    var checks = 0
    fun assertThat(test: Boolean) { check(test); checks++ }
    class Editor(var before: String, var composing: Boolean, val after: String = "") {
        var active = true
        var deleteMode = 0
        var commitMode = 0
        var calls = 0
        var finishMode = 0
        fun replace(old: String, new: String) = replaceVerifiedSuffix(old,new,
            { before },{ active },
            { composing = false; if (finishMode == 2) before += "!"; finishMode != 1 },
            { n -> when (deleteMode) {
                1 -> false
                2 -> true // deceptive editor acknowledges but ignores deletion
                else -> { before = before.dropLast(n); true }
            }},
            { value ->
                calls++
                if (commitMode == 1 && calls == 1) false
                else { before += value; true }
            })
    }
    for (live in listOf(false,true)) {
        val e = Editor("look at teh", live, " after")
        assertThat(e.replace("teh","the "))
        assertThat(e.before == "look at the ")
        assertThat(e.after == " after" && !e.composing)
        val start = Editor("teh",live)
        assertThat(start.replace("teh","the ") && start.before == "the ")
        val phrase = Editor("I am very happy",live)
        assertThat(phrase.replace("very happy",":-) ") && phrase.before == "I am :-) ")
    }
    val stale = Editor("look at here",false)
    assertThat(!stale.replace("teh","the ") && stale.before=="look at here" && stale.calls==0)
    for (mode in listOf(1,2)) {
        val rejected = Editor("look at teh",false)
        rejected.deleteMode=mode
        assertThat(!rejected.replace("teh","the ") && rejected.before=="look at teh" && rejected.calls==0)
    }
    for (mode in listOf(1,2)) {
        val finishRejected = Editor("look at teh",true)
        finishRejected.finishMode=mode
        assertThat(!finishRejected.replace("teh","the ") && finishRejected.calls==0)
    }
    val inactive = Editor("teh",false).apply { active=false }
    assertThat(!inactive.replace("teh","the ") && inactive.before=="teh")
    val restore = Editor("look at teh",true).apply { commitMode=1 }
    assertThat(!restore.replace("teh","the ") && restore.before=="look at teh")
    val repeated = Editor("teh teh",false)
    assertThat(repeated.replace("teh","the ") && repeated.before=="teh the ")
    val userWords = listOf("gemini", "germ", "clause", "chat", "copy", "deep", "grow")
    val dict = WordList(userWords,regularNames=RegularEnglishNames.canonical)
    for ((name, display) in RegularEnglishNames.canonical) {
        assertThat(dict.contains(name) && dict.isFrequentWord(name))
        assertThat(dict.suggest(name,emptySet(),emptyList(),10,false,false,false).contains(display))
        assertThat(dict.suggest(name.take(3),emptySet(),emptyList(),10,false,false,false).contains(display))
        assertThat(dict.confidentCorrection(name,allowTech=false,allowSlang=false)==null)
        assertThat(dict.swipePool.any { it.first==display })
        val pred=computePrediction(PredictionInput(name,name,KbUiMode.LUMIA,KbStyle.MODERN,
            KbUiMode.LUMIA,KbLanguage.EN,ShiftMode.OFF,true,false,emptyList(),emptyList(),
            dict,null,emptyList(),AutocorrectMode.SUGGEST,false,false,false,false,false,
            false,false,false,KeyboardAdjacency::adjacent))
        if (name!=display) assertThat(pred.suggestions.contains(display))
    }
    assertThat(dict.swipePool.count { it.first.equals("gemini",true) }==1)
    for (face in EmojiData.asciiFaces) assertThat(EmojiData.isAsciiFace(face) &&
        emoticonInsert(face) == "$face ")
    assertThat(emoticonSwitchBack(true) && !emoticonSwitchBack(false))
    assertThat(!EmojiData.isAsciiFace("🐔"))
    // The optimized two-letter bucket must preserve frequency order.
    val simple = listOf("apple", "ant", "apricot", "apply", "antler", "apt", "air", "ape")
    val base = WordList(simple)
    assertThat(base.suggest("ap",emptySet(),emptyList(),20,false,false,false,
        includeCorrections=false) == listOf("apple","apricot","apply","apt","ape"))
    println("Keyboard repair checks passed: $checks")
}
