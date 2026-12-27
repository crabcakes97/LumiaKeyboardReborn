package com.cronch.wpkeyboard
import java.io.File
import kotlin.math.*
import kotlin.random.Random

/** Independent synthetic word/path corpus. Never imports real typing or personal data. */
fun main(args: Array<String>) {
    val words = File("assets/words.txt").useLines { it.take(25025).toList() }
    val list = WordList(words)
    val seed = args.getOrNull(0)?.toInt() ?: 783901
    val partition = args.getOrNull(1) ?: "dev"
    val layout=args.getOrNull(3) ?: "grid"
    val custom=if(layout=="colemak") CustomLetters.parse(CustomLetters.colemakRows.joinToString("/")) else null
    val centers = swipeKeyCenters(KbLanguage.EN,custom).mapValues { (_,p) ->
        if(layout=="grid") p else SwipePoint(p.x,p.y*1.51f)
    }
    val valid = words.take(10000).filter { w -> w.length in 3..11 &&
        w.all { it in centers } && swipeCollapsed(w).length >= 2 }
        .distinct()
    val shuffled = valid.shuffled(Random(491709))
    val n = if (partition == "dev") 160 else 300
    val ws = if (partition == "dev") shuffled.take(n) else shuffled.drop(160).take(n)
    val cases = ArrayList<Triple<String,String,List<SwipePoint>>>()
    for ((profile, st) in listOf("normal" to listOf(.15f,.10f,.20f), "fast" to listOf(.27f,.25f,.42f), "rough" to listOf(.40f,.33f,.70f))) {
        for ((idx, word) in ws.withIndex()) {
            val rnd = Random(seed + idx * 7919 + profile.hashCode())
            val pts = swipeCollapsed(word).map { centers.getValue(it) }
            val dx = (rnd.nextFloat()-.5f)*st[2]; val dy = (rnd.nextFloat()-.5f)*st[2]
            val bent = pts.mapIndexed { i,c ->
                val prev=pts.getOrElse(i-1){c}; val next=pts.getOrElse(i+1){c}
                val cut=if(i==0||i==pts.lastIndex)0f else st[1]*(.7f+rnd.nextFloat()*.6f)
                SwipePoint(c.x+((prev.x+next.x)/2-c.x)*cut+dx+(rnd.nextFloat()-.5f)*st[0],
                    c.y+((prev.y+next.y)/2-c.y)*cut+dy+(rnd.nextFloat()-.5f)*st[0])
            }
            val path=resampleSwipePath(bent,maxOf(24,word.length*11)).mapIndexed {j,c->
                SwipePoint(c.x+sin(j*.28f)*st[0]*.12f,c.y+cos(j*.24f)*st[0]*.12f)
            }
            cases.add(Triple(profile,word,path))
        }
    }
    val variants = listOf(
        "baseline" to SwipeRanking(0.20,1.0,0.55,0.0,48),
        "geometry" to SwipeRanking(0.08,1.6,0.55,0.14,64),
        "shape" to SwipeRanking(0.05,2.0,0.45,0.25,64),
        "balanced" to SwipeRanking(0.10,1.4,0.45,0.14,64),
        "lowrank" to SwipeRanking(0.035,1.6,0.38,0.12,64),
        "higheranchor" to SwipeRanking(0.05,1.5,0.75,0.12,64),
        "offset" to SwipeRanking(0.08,1.6,0.55,0.14,64,0.45,false,4),
        "elastic" to SwipeRanking(0.08,1.6,0.55,0.14,64,0.45,true,4),
        "elastic-lowrank" to SwipeRanking(0.04,2.0,0.50,0.1,64,0.45,true,4)
    )
    val only=args.getOrNull(2)
    for ((label,tuning) in variants.filter { only==null||it.first in only.split(",") }) {
        val engine=SwipeEngine(list.swipePool,tuning)
        val result=linkedMapOf<String,IntArray>()
        val times=ArrayList<Double>()
        engine.decode(cases.first().third,centers,1f)
        for ((profile,w,path) in cases) {
            val t=System.nanoTime()
            val out=engine.decode(path,centers,1f).map{it.lowercase()}
            times.add((System.nanoTime()-t)/1e6)
            val r=result.getOrPut(profile){IntArray(3)}
            r[0]++; if(out.firstOrNull()==w)r[1]++; if(w in out.take(3))r[2]++
        }
        val total=result.values.sumOf{it[0]};val top1=result.values.sumOf{it[1]};val top3=result.values.sumOf{it[2]}
        val p95=times.sorted()[(times.size*.95).toInt().coerceAtMost(times.lastIndex)]
        println("$partition $layout $label "+result.entries.joinToString(" "){(p,r)->"$p ${r[1]}/${r[0]} top3=${r[2]}/${r[0]}"}+" aggregate top1=$top1/$total top3=$top3/$total p95=%.2fms".format(p95))
    }
}
