package com.cronch.wpkeyboard

import java.io.File
import kotlin.math.*
import kotlin.random.Random

// Independent, synthetic benchmark; no keyboard or personal typing logs.
fun main() {
    val words = File("assets/words.txt").useLines { it.take(25025).toList() }
    val list = WordList(words)
    val engine = SwipeEngine(list.swipePool)
    val centers = swipeKeyCenters(KbLanguage.EN)
    val curated = ("hello help held yellow well feel felt fell fill full fool food good gold cold could would should " +
        "there their three through thought though tough enough right night light bright quite quiet quit question " +
        "what when where want went wait with without work word world warm worm were wear weak week walk work " +
        "break bread bring being think thing thank thanks chicken kitchen keyboard phone morning tomorrow " +
        "please people problem practice progress process project prediction someone something sometime sometimes " +
        "different difficult beautiful because another answer little letter better butter bottle battle " +
        "the and you your yours for from are our out over into have has had him her his here how who why " +
        "we will win while wish was way can cant come came game name same some time team text test").split(" ").distinct()
    val sample = words.take(6500).filter { w -> w.length in 3..10 && w.all { it in centers } }
        .shuffled(Random(20261226)).take(85)
    val suites = listOf("curated" to curated, "holdout" to sample)
    fun trace(word: String, seed: Int, noise: Float, cut: Float, offset: Float): List<SwipePoint> {
        val rnd = Random(seed * 7919 + word.sumOf { it.code })
        val form = swipeCollapsed(swipeKeyForm(word, centers)!!)
        val points = form.map { centers[it]!! }
        val dx = (rnd.nextFloat() - .5f) * offset
        val dy = (rnd.nextFloat() - .5f) * offset
        val p = points.mapIndexed { i, c ->
            val prev = points.getOrElse(i-1) { c }
            val next = points.getOrElse(i+1) { c }
            val bend = if (i == 0 || i == points.lastIndex) 0f else cut * (.7f + rnd.nextFloat()*.6f)
            SwipePoint(c.x + ((prev.x + next.x)/2 - c.x)*bend + dx + (rnd.nextFloat()-.5f)*noise,
                       c.y + ((prev.y + next.y)/2 - c.y)*bend + dy + (rnd.nextFloat()-.5f)*noise)
        }
        return resampleSwipePath(p, maxOf(24, word.length*11)).mapIndexed { j, c ->
            SwipePoint(c.x + sin(j * .28f) * noise * .12f, c.y + cos(j * .24f) * noise * .12f)
        }
    }
    for ((suite, ws) in suites) {
        for ((profile, settings) in listOf("normal" to listOf(.15f,.10f,.20f), "fast" to listOf(.27f,.25f,.42f), "rough" to listOf(.40f,.33f,.70f))) {
            var top1 = 0; var top3 = 0; var top8 = 0; var total = 0
            val times = mutableListOf<Double>()
            // Warm-up outside timing.
            engine.decode(trace("hello",1,.15f,.1f,.2f),centers,1f)
            for (w in ws) {
                if (!list.contains(w) || swipeKeyForm(w, centers)?.let(::swipeCollapsed)?.length ?: 0 < 2) continue
                for (seed in 1..2) {
                    val p = trace(w, seed, settings[0], settings[1], settings[2])
                    val start = System.nanoTime()
                    val out = engine.decode(p, centers, 1f).map { it.lowercase() }
                    times += (System.nanoTime()-start)/1e6
                    total++
                    if (out.firstOrNull()==w) top1++
                    if (w in out.take(3)) top3++
                    if (w in out) top8++
                }
            }
            val p95 = times.sorted()[(times.size*.95).toInt().coerceAtMost(times.lastIndex)]
            println("$suite $profile top1=$top1/$total top3=$top3/$total top8=$top8/$total p95=%.2fms".format(p95))
        }
    }
}
