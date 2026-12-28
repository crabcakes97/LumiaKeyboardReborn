package com.cronch.wpkeyboard

import java.io.File
import java.util.zip.ZipFile
import java.nio.ByteBuffer

/** Host prediction worker timings against the exact release's five-million-word payload.
 * Does not measure Android editor IPC, rendering, or end-to-end phone latency. */
fun main(args: Array<String>) {
    val list: WordList
    val context: CorpusContextModel
    ZipFile(File(args.single())).use { z ->
        fun data(s: String) = z.getInputStream(z.getEntry("assets/"+s)).use { it.readBytes() }
        val extended = ExtendedLexicon.fromBytes(data("extended_blob.bin"),data("extended_offsets.bin"))
        val supplemental = SupplementalLexicon.fromBuffers(
            ByteBuffer.wrap(data("supplemental_blob.lxs")),ByteBuffer.wrap(data("supplemental_offsets.lxs")))
        list = WordList(data("words.txt").toString(Charsets.UTF_8).lineSequence().filter(String::isNotBlank).toList(),
            prebuiltExtended=extended,supplemental=supplemental)
        context = CorpusContextModel.fromBuffer(ByteBuffer.wrap(data("context_en.ctx")))
    }
    check(list.size == 5_000_000)
    val phrases = listOf("i am going to work", "thank you for helping", "the chicken is ready",
        "this keyboard feels great", "android recovery source build", "i'm testing rapid typing")
    val samples = phrases.flatMap { p ->
        (1..p.length).map { index -> p.substring(0,index) }
    }
    fun run(before:String): PredictionResult {
        val word = currentWord(before)
        return computePrediction(PredictionInput(before,word,KbUiMode.LUMIA,KbStyle.MODERN,KbUiMode.LUMIA,
            KbLanguage.EN,ShiftMode.OFF,true,false,emptyList(),emptyList(),list,context,emptyList(),
            AutocorrectMode.SUGGEST,false,true,false,false,true,true,true,true,KeyboardAdjacency::adjacent))
    }
    samples.forEach { run(it) }
    val times = ArrayList<Long>()
    repeat(3) {
        for (s in samples) {
            val t = System.nanoTime(); run(s); times.add(System.nanoTime()-t)
        }
    }
    times.sort()
    fun percentile(p: Double)=times[(p*(times.size-1)).toInt()]/1e6
    println("Words=${list.size}; ${times.size} warmed synthetic keystroke-prefix prediction computations.")
    println("Host background computation p50=${percentile(.5)} ms p95=${percentile(.95)} ms max=${times.last()/1e6} ms. Not Android latency.")
}
