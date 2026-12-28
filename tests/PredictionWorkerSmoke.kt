package com.cronch.wpkeyboard
import java.io.File
fun main() {
    val list = WordList(File("assets/words.txt").useLines { it.take(25025).toList() })
    fun p(before:String, word:String, offensive:Boolean=true): PredictionResult =
        computePrediction(PredictionInput(before,word,KbUiMode.LUMIA,KbStyle.WP,KbUiMode.LUMIA,
            KbLanguage.EN,ShiftMode.OFF,true,true,emptyList(),emptyList(),list,null,emptyList(),
            AutocorrectMode.SUGGEST,true,true,offensive,offensive,true,true,false,true,KeyboardAdjacency::adjacent))
    val cases = listOf("ch" to "change", "ni" to "nice", "hel" to "hello", "th" to "the")
    for ((prefix,wanted) in cases) {
        val result=p(prefix,prefix)
        println("$prefix: ${result.suggestions.take(5)}")
        check(wanted in result.suggestions)
        if (prefix == "ch" || prefix == "ni") check(result.suggestions.none { Profanity.deliberateOnly(it) })
        check(result.suggestions.filter(Profanity::deliberateOnly).all { Profanity.predictionAllowed(it,true,true,prefix) })
    }
    val next=p("thank you for ","")
    println("thank you for: ${next.suggestions}")
    check("helping" in next.suggestions)
    val random="qwertyuiopasdfghjklzxcvbnm".repeat(8)
    val t=System.nanoTime(); repeat(20) { p(random,random) }
    println("long-token worker average ms=${(System.nanoTime()-t)/20.0/1e6}")
    println("Worker smoke passed")
}
