package com.cronch.wpkeyboard

import java.nio.ByteBuffer
import kotlin.system.measureNanoTime

fun main() {
    val vocabulary = listOf("the", "receive", "address", "because", "definitely", "separate",
        "weird", "their", "teh", "recieve", "adress", "becuase", "definately", "seperate",
        "wierd", "thier", "cat", "bat", "hat", "cot", "cut", "put", "dont", "will", "well")
    val words = WordList(vocabulary)
    val typos = mapOf("teh" to "the", "recieve" to "receive", "adress" to "address",
        "becuase" to "because", "definately" to "definitely", "seperate" to "separate",
        "wierd" to "weird", "thier" to "their")
    for ((bad, good) in typos) {
        check(words.corrections(bad).firstOrNull() == good)
        check(words.confidentCorrection(bad) == good)
        check(words.confidentCorrection(bad, setOf(bad)) == null)
        check(words.confidentCorrection(bad.uppercase()) == null)
        check(words.confidentCorrection(good, strongContext=listOf("cat")) == null)
    }
    check(words.confidentCorrection("crunch", strongContext=listOf("CRONCH")) == null)
    check(words.confidentCorrection("a123", strongContext=listOf("cat")) == null)
    check(words.confidentCorrection("bAt", strongContext=listOf("cat")) == null)
    check(spaceAction(AutocorrectMode.SUGGEST, true) != SpaceAction.APPLY_FIX)
    check(spaceAction(AutocorrectMode.OFF, true) != SpaceAction.APPLY_FIX)
    check(spaceAction(AutocorrectMode.AUTOFIX, true) == SpaceAction.APPLY_FIX)
    val tied = WordList(listOf("cat", "bat"))
    val adjacent: (Char, Char) -> Boolean = { _, _ -> true }
    check(tied.confidentCorrection("dat", adjacent=adjacent) == null)
    check(tied.confidentCorrection("dat", adjacent=adjacent, strongContext=listOf("cat")) == "cat")
    check(tied.confidentCorrection("dat", adjacent=adjacent, strongContext=listOf("bat")) == "bat")
    check(tied.confidentCorrection("dat", adjacent=adjacent, strongContext=listOf("hat")) == null)
    check(tied.confidentCorrection("dat", adjacent=adjacent, strongContext=listOf("cat","bat")) == null)
    // The first-character index omitted this familiar word. Strong context
    // can recover it only with one edit and never rewrite a known literal.
    val dropped = WordList(listOf("hello","world","yellow","fellow","allow"))
    check(dropped.confidentCorrection("ello", strongContext=listOf("hello"))=="hello")
    check(dropped.confidentCorrection("ello", learned=setOf("ello"), strongContext=listOf("hello"))==null)
    check(dropped.confidentCorrection("ello", strongContext=listOf("world"))==null)
    check(dropped.confidentCorrection("HELLO", strongContext=listOf("fellow"))==null)
    check(dropped.confidentCorrection("hello", strongContext=listOf("fellow"))==null)
    val conflicting = WordList(listOf("think", "hunk", "honk", "mink"))
    check(conflicting.confidentCorrection("hink",strongContext=listOf("think"))==null)

    check(dropped.contextualCorrectionCandidate("ello",emptySet(),true,true,KeyboardAdjacency::adjacent,
        listOf("hello"),false)=="hello")
    check(corpusContextTail("a big\n ",5).isEmpty())
    check(!contextHasWordBoundary("first line\r  "))
    val apostropheModel = CorpusContextModel.fromBuffer(ByteBuffer.wrap("you should\tdon't:50 do:5\n".toByteArray(Charsets.US_ASCII)))
    check(apostropheModel.suggestions("you should don’","don’")==listOf("don't"))
    check(mergeContextSuggestions(emptyList(),listOf("don't"),emptyList(),"don’",4){true}==listOf("don't"))
    val bytes = ("a\tcat:99 bat:1\n" +
        "a big\tcat:90 bat:15\n" +
        "a tiny\tbat:30 cat:20\n" +
        "big\tbat:99 cat:1\n").toByteArray(Charsets.US_ASCII)
    val model = CorpusContextModel.fromBuffer(ByteBuffer.wrap(bytes))
    check(model.strongContinuations("a big ") == listOf("cat"))
    check(model.strongContinuations("a tiny ").isEmpty())
    check(model.strongContinuations("big ").isEmpty())
    check(model.strongContinuations("a big\n").isEmpty())
    check(model.strongContinuations("a big. ").isEmpty())
    check(model.suggestions("a big c", "c") == listOf("cat"))
    check(model.suggestions("a big b", "b") == listOf("bat"))
    check(model.suggestions("a big ", "") == listOf("cat", "bat"))
    val elapsed = measureNanoTime {
        repeat(10000) {
            check(model.suggestions("a big c", "c") == listOf("cat"))
            check(model.suggestions("a tiny b", "b") == listOf("bat"))
            check(model.strongContinuations("a big ") == listOf("cat"))
        }
    }
    println("PASS explicit typo/learned/valid/case/mode guards, multiword confidence, 30,000 deterministic cached calls; total ms=${elapsed/1e6}")
}
