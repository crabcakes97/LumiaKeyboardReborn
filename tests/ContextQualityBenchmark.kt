package com.cronch.wpkeyboard

import java.io.File
import java.nio.ByteBuffer
import java.util.zip.ZipFile
import kotlin.system.measureNanoTime

/** A deliberately bounded synthetic typo replay on the actual signed payload.
 * Source corpus contexts are not held-out natural typing data; report as such. */
fun main(args: Array<String>) {
    val list: WordList
    val context: CorpusContextModel
    require(args.size in 1..2 && (args.size == 1 || args[1] == "--expect"))
    ZipFile(File(args[0])).use { z ->
        fun data(s: String) = z.getInputStream(z.getEntry("assets/"+s)).use { it.readBytes() }
        list = WordList(data("words.txt").toString(Charsets.UTF_8).lineSequence().filter(String::isNotBlank).toList(),
            prebuiltExtended=ExtendedLexicon.fromBytes(data("extended_blob.bin"),data("extended_offsets.bin")),
            supplemental=SupplementalLexicon.fromBuffers(ByteBuffer.wrap(data("supplemental_blob.lxs")),
                ByteBuffer.wrap(data("supplemental_offsets.lxs"))))
        context=CorpusContextModel.fromBuffer(ByteBuffer.wrap(data("context_en.ctx")))
    }
    check(list.size==5_000_000)
    val phrases = listOf("do you really" to "think", "in the united" to "states",
        "i think you" to "should", "what makes you" to "think",
        "i think we" to "should", "how to speak" to "french",
        "if he could" to "borrow", "the day after" to "tomorrow",
        "early in the" to "morning", "i doubt very" to "seriously",
        "to solve the" to "problem", "tom is never" to "going",
        "the one who was" to "supposed", "the day before" to "yesterday",
        "all over the" to "world", "the middle of the" to "night",
        "when are you" to "going", "where are you" to "going",
        "be interested in" to "doing", "to call the" to "police")
    fun run(prior: String, word: String): PredictionResult = computePrediction(
        PredictionInput(prior+word,word,KbUiMode.LUMIA,KbStyle.WP,KbUiMode.LUMIA,
            KbLanguage.EN,ShiftMode.OFF,true,false,emptyList(),emptyList(),list,context,emptyList(),
            AutocorrectMode.SUGGEST,false,true,false,false,true,true,false,false,KeyboardAdjacency::adjacent))
    var manualTop1=0; var manualTop3=0; var auto=0; var autoWrong=0; var protected=0
    var unknown=0; var explicitStrong=0
    val elapsed=measureNanoTime {
        for((phrase,w) in phrases) {
            val prior="$phrase "
            val typo=w.drop(1)
            val strong=context.strongContinuations(prior)
            check(strong==listOf(w)) { "$phrase expected $w strong=$strong" }
            explicitStrong++
            val result=run(prior,typo).suggestions
            if(result.firstOrNull()?.equals(w,true)==true) manualTop1++
            if(result.take(3).any{it.equals(w,true)}) manualTop3++
            val fix=list.confidentCorrection(typo,allowOffensive=false,strongContext=strong)
            if(fix==w) auto++ else if(fix!=null) autoWrong++
            if(!list.contains(typo)) unknown++ else if(fix==null) protected++
            // Known literal words must not be replaced by contextual guesses.
            check(list.confidentCorrection(w,allowOffensive=false,strongContext=listOf("other"))==null)
            println("$prior typo=$typo target=$w known=${list.contains(typo)} top=${result.take(3)} auto=$fix")
        }
    }
    println("Corpus-derived initial-letter omission replay: n=${phrases.size} strong=$explicitStrong unknown=$unknown manualTop1=$manualTop1 manualTop3=$manualTop3 correctAuto=$auto wrongAuto=$autoWrong protectedKnown=$protected elapsedMs=${elapsed/1e6}")
    var num=0;var corrected=0;var incorrect=0;var abstain=0
    outer@for ((phrase,w) in phrases) {
        val strong=context.strongContinuations("$phrase ")
        for (idx in w.indices) for (replacement in "qxz") {
            val typo=w.substring(0,idx)+replacement+w.substring(idx+1)
            if(typo==w || list.contains(typo) || Slang.isSlang(typo) || TechDict.isTech(typo)) continue
            num++
            val fix=list.confidentCorrection(typo,allowOffensive=false,strongContext=strong)
            if(fix==w)corrected++ else if(fix!=null)incorrect++ else abstain++
            if(num>=60)break@outer
        }
    }
    println("Corpus-derived unknown one-letter substitution replay: n=$num correct=$corrected wrong=$incorrect abstain=$abstain")
    if (args.getOrNull(1) == "--expect") {
        check(manualTop1 == phrases.size && protected == phrases.size && autoWrong == 0)
        check(num==60 && corrected >= 52 && incorrect == 0)
    }
}
