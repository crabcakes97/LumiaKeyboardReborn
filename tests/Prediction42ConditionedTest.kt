package com.cronch.wpkeyboard

import java.nio.ByteBuffer
fun main() {
    val corpus = CorpusContextModel.fromBuffer(ByteBuffer.wrap((
        "a big\tthing:100 world:45 word:5\n"+
        "a close\tthing:100 world:45 word:25\n"+
        "a little\tthing:90 hello:12\n"+
        "a low\tthing:100 hello:7\n"+
        "big\tworld:100\n").toByteArray(Charsets.US_ASCII)))
    check(corpus.strongContinuations("a big ").isEmpty())
    check(corpus.correctionContinuations("a big ","wrold")==listOf("world"))
    check(corpus.correctionContinuations("a close ","wold").isEmpty())
    check(corpus.correctionContinuations("a little ","ello").isEmpty())
    check(corpus.manualCorrectionContinuations("a little ","ello")==listOf("hello"))
    check(corpus.manualCorrectionContinuations("a low ","ello").isEmpty())
    check(corpus.correctionContinuations("big ","wrold").isEmpty())
    check(corpus.correctionContinuations("a big. ","wrold").isEmpty())
    check(corpus.correctionContinuations("a big\n ","wrold").isEmpty())
    check(corpus.correctionContinuations("a big ","world").isEmpty())
    check(singleContextTypo("wrold","world"));check(singleContextTypo("ello","hello"));check(singleContextTypo("hello","helloo"))
    check(singleContextTypo("wprld","world"));check(!singleContextTypo("xxrld","world"));check(!singleContextTypo("hheelllo","hello"));check(!singleContextTypo("hello","hello"))
    val words=WordList(listOf("hello","world","word","thing","other","wold","gonna"))
    check(words.confidentCorrection("wrold",strongContext=corpus.correctionContinuations("a big ","wrold"))=="world")
    check(words.confidentCorrection("wold",strongContext=listOf("world"))==null)
    check(words.confidentCorrection("wrold",learned=setOf("wrold"),strongContext=listOf("world"))==null)
    check(words.confidentCorrection("gonna",strongContext=listOf("thing"))==null)
    check(words.confidentCorrection("WORLD",strongContext=listOf("word"))==null)
    println("PASS 22 conditioned-context support/ambiguity/boundary, genuine single edit and literal/learned/slang guards")
}
