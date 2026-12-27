package com.cronch.wpkeyboard

import java.io.File

private var checks = 0
private fun assertEqual(expected: Any?, actual: Any?, context: String) {
    checks++
    check(expected == actual) { "$context: expected=$expected actual=$actual" }
}

private fun testCase(text: String, bounds: List<Int>, label: String) {
    for (i in 0..text.length) {
        val left = bounds.lastOrNull { it < i } ?: 0
        val right = bounds.firstOrNull { it > i } ?: text.length
        assertEqual(left, UnicodeGraphemes.left(text, i), "$label left at $i")
        assertEqual(right, UnicodeGraphemes.right(text, i), "$label right at $i")
        val range = if (i == 0) UnicodeGraphemes.Deletion(0, 0)
        else UnicodeGraphemes.Deletion(i - left, if (i in bounds) 0 else right - i)
        assertEqual(range, UnicodeGraphemes.deletion(text.substring(0, i), text.substring(i)),
            "$label delete at $i")
    }
}

fun main(args: Array<String>) {
    // Official Unicode conformance data, all boundary cases including
    // Indic conjunct, Hangul, RI flag and extended pictographic rules.
    val file = File(args.firstOrNull() ?: "GraphemeBreakTest.txt")
    var cases = 0
    file.forEachLine { line ->
        val tokens = line.substringBefore('#').trim().split(Regex("\\s+"))
        if (tokens.isEmpty() || tokens.first().isBlank()) return@forEachLine
        val text = StringBuilder()
        val bounds = ArrayList<Int>()
        tokens.forEach { token ->
            when(token) {
                "÷" -> bounds.add(text.length)
                "×" -> Unit
                else -> text.append(Character.toChars(token.toInt(16)))
            }
        }
        testCase(text.toString(), bounds, "UCD case ${++cases}")
    }
    // Explicit regression examples from the app audit.
    val clusters = listOf("e\u0301", "👍🏽", "🐔", "👩🏽‍💻", "🇺🇸", "👨‍👩‍👦", "\r\n",
        "\u0915\u094D\u0937", "1️⃣", "\u1100\u1161\u11A8", "\u0627\u0654", "🇺🇸🇨🇦")
    for (cluster in clusters) {
        val t = "x" + cluster + "y"
        val bounds = if (cluster == "🇺🇸🇨🇦") listOf(0, 1, 5, 9, 10)
        else listOf(0, 1, 1 + cluster.length, t.length)
        testCase(t, bounds, "Explicit $cluster")
    }
    testCase("x\uD800y\uDC00z", (0..5).toList(), "malformed full")
    assertEqual(UnicodeGraphemes.Deletion(1,0), UnicodeGraphemes.deletion("xa","b",true,true), "known local")
    assertEqual(null, UnicodeGraphemes.deletion("a","b",true,true), "truncated start ambiguity")
    assertEqual(null, UnicodeGraphemes.deletion("\u0301","",true,false), "orphan leading combining")
    assertEqual(null, UnicodeGraphemes.deletion("🇺🇸🇨","🇦",true,false), "RI parity clipped")
    assertEqual(null, UnicodeGraphemes.deletion("\uDC00","a",true,false), "split low surrogate")
    assertEqual(null, UnicodeGraphemes.deletion("a","\uD800",false,true), "split high surrogate")
    assertEqual(null, UnicodeGraphemes.deletion("e", "\u0301",false,true), "truncated after")
    assertEqual(null, UnicodeGraphemes.deletion("x" + "a".repeat(256),"",false,false), "bounded")
    assertEqual(2, UnicodeGraphemes.countBetween("e\u0301🐔x", 0, 4), "column counts clusters not code points")
    assertEqual(2, UnicodeGraphemes.wordRight("e\u0301 🐔", 0), "word right with combining")
    assertEqual(0, UnicodeGraphemes.wordLeft("e\u0301 🐔", 5), "word left over emoji and combining")
    assertEqual(3, UnicodeGraphemes.wordRight("𐐀a 🐔", 0), "supplementary letter")
    assertEqual(null, UnicodeGraphemes.deletion("\uDC00\u200D", "🐔", true, false), "GB11 clipped low surrogate")
    println("PASS: $cases Unicode 16.0.0 conformance cases, $checks boundary, deletion and column assertions")
}
