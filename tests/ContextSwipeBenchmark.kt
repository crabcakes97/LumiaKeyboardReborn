package com.cronch.wpkeyboard
import java.io.File
import java.io.RandomAccessFile
import kotlin.random.Random
import kotlin.math.sin
import kotlin.math.cos

/** Held-out continuation words are supplied from the deterministic Tatoeba
 * digest partition, not shipped in the app or committed to the repo. */
fun main(args: Array<String>) {
    val pairs=File(args[0]).readLines().map{it.split('\t')}.filter{it.size==2}
    val words=File("assets/words.txt").useLines{it.take(25025).toList()}
    val engine=SwipeEngine(WordList(words).swipePool,SwipeRanking.ENGLISH)
    val model=RandomAccessFile("lexicon/context_en.ctx","r").use {
        CorpusContextModel.fromBuffer(it.channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY,0,it.length()))
    }
    val centers=swipeKeyCenters(KbLanguage.EN).mapValues{(_,p)->SwipePoint(p.x,p.y*1.51f)}
    for((profile,noise,cut) in listOf(Triple("normal",.15f,.10f),Triple("fast",.27f,.25f),Triple("rough",.40f,.33f))) {
        var n=0;var top=0;var ctxTop=0;var three=0;var ctxThree=0;var contextHasWord=0
        for((index,pair) in pairs.withIndex()) {
            val (prior,w)=pair
            val form=swipeKeyForm(w,centers)?.let(::swipeCollapsed)?:continue
            if(form.length<2)continue
            val rnd=Random(424241+index*17)
            val pts=form.map{centers.getValue(it)}
            val dx=(rnd.nextFloat()-.5f)*(.20f+noise/2);val dy=(rnd.nextFloat()-.5f)*(.20f+noise/2)
            val path=resampleSwipePath(pts.mapIndexed{i,c->
                val a=pts.getOrElse(i-1){c};val b=pts.getOrElse(i+1){c}
                val bend=if(i==0||i==pts.lastIndex)0f else cut*(.7f+rnd.nextFloat()*.6f)
                SwipePoint(c.x+((a.x+b.x)/2-c.x)*bend+dx+(rnd.nextFloat()-.5f)*noise,
                    c.y+((a.y+b.y)/2-c.y)*bend+dy+(rnd.nextFloat()-.5f)*noise)
            },maxOf(24,w.length*11)).mapIndexed{j,c->SwipePoint(c.x+sin(j*.28f)*noise*.12f,c.y+cos(j*.24f)*noise*.12f)}
            val before=prior+" "
            val suggestions=model.suggestions(before,"",5)
            val plain=engine.decode(path, centers,1f,limit=9).map{it.lowercase()}
            val contextual=engine.decode(path, centers,1f,limit=9,prevWord=swipePreviousWord(before),contextWords=suggestions).map{it.lowercase()}
            n++; if(plain.firstOrNull()==w)top++;if(contextual.firstOrNull()==w)ctxTop++
            if(w in plain.take(3))three++;if(w in contextual.take(3))ctxThree++
            if(w in suggestions)contextHasWord++
        }
        println("$profile n=$n no-context top1=$top top3=$three with-context top1=$ctxTop top3=$ctxThree context-list-contains=$contextHasWord")
    }
}
