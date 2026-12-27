package com.cronch.wpkeyboard

import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.nio.file.StandardOpenOption

// Pure JVM validation against the actual packed dictionary (not device QA).
fun main(args: Array<String>) {
    val root = File(args[0])
    val packed = File(args[1])
    fun mapped(file: File) = FileChannel.open(file.toPath(), StandardOpenOption.READ).use {
        it.map(FileChannel.MapMode.READ_ONLY, 0L, it.size())
    }
    val start = System.nanoTime()
    val supplemental = SupplementalLexicon.fromBuffers(
        mapped(File(packed, "supplemental_blob.lxs")),
        mapped(File(packed, "supplemental_offsets.lxs")))
    val ms = (System.nanoTime() - start) / 1_000_000
    check(supplemental.size == 3_000_000)
    val core = File(root, "assets/words.txt").readLines()
    val base = WordList(core)
    val expanded = WordList(core, supplemental = supplemental)
    check(base.coreSize == 2_000_000)
    check(expanded.size == 5_000_000)
    check(base.swipePool == expanded.swipePool)
    var checked = 0
    var prefixes = 0
    val lookups = System.nanoTime()
    File(root, "lexicon/english-supplemental.txt").useLines { lines ->
        lines.forEachIndexed { index, word ->
            if (index % 997 == 0) {
                check(supplemental.contains(word))
                check(supplemental.contains(word.uppercase()))
                check(expanded.contains(word))
                if (word.length >= 6) {
                    val prefix = word.substring(0, 5)
                    val results = supplemental.prefixMatches(prefix, 2)
                    check(results.isNotEmpty() && results.size <= 2)
                    check(results.all { it.startsWith(prefix, ignoreCase = true) && it.length > prefix.length })
                    prefixes++
                }
                checked++
            }
        }
    }
    val elapsed = (System.nanoTime() - lookups) / 1_000_000
    val samples = listOf("the", "you", "hell", "worl", "good", "chick", "teh", "recovry", "andriod", "qwert", "CRONCH", "thier")
    for (s in samples) {
        check(base.corrections(s) == expanded.corrections(s))
        check(base.confidentCorrection(s) == expanded.confidentCorrection(s))
        val original = base.suggest(s)
        val extended = expanded.suggest(s)
        check(extended.take(original.size) == original)
        check(extended.size - original.size <= 2)
    }
    println("Core ${base.coreSize}; supplemental ${supplemental.size}; combined ${expanded.size}")
    println("Mapped validation ${ms}ms; ${checked} sampled membership/case checks; ${prefixes} bounded prefix checks in ${elapsed}ms (host JVM, includes file scan)")
    println("Swipe pool ${base.swipePool.size} exact ranking unchanged; ${samples.size} correction/suggestion comparison cases passed")
}
