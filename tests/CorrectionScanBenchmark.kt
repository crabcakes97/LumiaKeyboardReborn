package com.cronch.wpkeyboard

import java.io.File
import kotlin.system.measureNanoTime

// Pre-r3 candidate algorithm, using the exact same read-only lexicon bytes.
private fun oldScan(lex: ExtendedLexicon, chars: List<Char>, minLen: Int,
                    maxLen: Int, cap: Int = 600): List<String> {
    fun lowerBound(key: String): Int {
        var lo=0; var hi=lex.size
        while(lo<hi) { val mid=(lo+hi)/2
            if(lex.wordAt(mid).lowercase()<key) lo=mid+1 else hi=mid }
        return lo
    }
    val quota=maxOf(1,(cap+chars.size-1)/chars.size)
    val perChar=chars.map{ArrayList<String>()}
    val index=IntArray(chars.size){lowerBound(chars[it].toString())}
    val done=BooleanArray(chars.size)
    fun fill(ci:Int,want:Int){
        val c=chars[ci]
        while(!done[ci] && perChar[ci].size<want){
            val i=index[ci]
            if(i>=lex.size){done[ci]=true;break}
            val lower=lex.wordAt(i).lowercase()
            if(lower.isEmpty() || lower.first()!=c){done[ci]=true;break}
            index[ci]=i+1
            if(lower.length in minLen..maxLen)perChar[ci].add(lex.wordAt(i))
        }
    }
    for(ci in chars.indices)fill(ci,quota)
    var total=perChar.sumOf{it.size};var round=quota
    while(total<cap && done.any{!it}){
        round+=quota
        for(ci in chars.indices){
            val before=perChar[ci].size
            fill(ci,minOf(round,before+(cap-total)))
            total+=perChar[ci].size-before
            if(total>=cap)break
        }
    }
    val out=ArrayList<String>(minOf(cap,total));var row=0
    while(out.size<cap){
        var added=false
        for(ci in chars.indices)if(row<perChar[ci].size && out.size<cap){
            out.add(perChar[ci][row]);added=true
        }
        if(!added)break
        row++
    }
    return out
}

fun main(args:Array<String>){
    val lex=ExtendedLexicon.fromBytes(File(args[0]).readBytes(),File(args[1]).readBytes())
    val cases=listOf(listOf('a','s','q'),listOf('h','g','j','b'),listOf('g','f','h','v'),listOf('n','m','b'))
    for(chars in cases)for(len in listOf(5,8,12,20,28,40,60,80,120)){
        val min=len-1;val max=len+1
        val a=oldScan(lex,chars,min,max)
        val b=lex.candidates(chars,min,max)
        check(a==b){"Candidate ordering changed for $chars length $len"}
    }
    val sample=cases[1];val lengths=listOf(28,40,60,80)
    repeat(2){for(n in lengths){oldScan(lex,sample,n-1,n+1);lex.candidates(sample,n-1,n+1)}}
    val old=measureNanoTime{repeat(5){for(n in lengths)oldScan(lex,sample,n-1,n+1)}}
    val new=measureNanoTime{repeat(5){for(n in lengths)lex.candidates(sample,n-1,n+1)}}
    println("36 paired candidate checks passed; exact ordered matches.")
    println("Host extended scan, 20 long-token searches old=${old/1e6} ms new=${new/1e6} ms; not device frame timings.")
}
