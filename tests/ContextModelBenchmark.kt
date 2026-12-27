package com.cronch.wpkeyboard
import java.io.File
import java.io.RandomAccessFile
import kotlin.system.measureNanoTime

fun main() {
    val f=File("lexicon/context_en.ctx")
    val model=RandomAccessFile(f,"r").use {
        CorpusContextModel.fromBuffer(it.channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY,0,it.length()))
    }
    check(model.contextCount==129864)
    val contexts=listOf("thank you for ", "i would like to ", "could you please ", "I have been working ",
        "do you know where ", "i am going to ", "i will get back to ", "what do you think ", "when you get ")
    var found=0
    for(c in contexts) {
        val result=model.suggestions(c,"")
        if(result.isNotEmpty())found++
        println("$c -> ${result.joinToString()}")
    }
    check(found>=8)
    val ms=measureNanoTime {
        repeat(500) { for(c in contexts)model.suggestions(c,"") }
    }/1e6
    println("PASS mapped model contexts=${model.contextCount} bytes=${f.length()} lookups=4500 totalMs=$ms averageMs=${ms/4500}")
}
