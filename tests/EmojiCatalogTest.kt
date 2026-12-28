package com.cronch.wpkeyboard

import java.io.File

/** Source/host regression: exact official sets, names, filter contract and grid reachability.
 * Not a device glyph/IME instrumentation test. Optional argument: official pinned emoji-test.txt. */
fun main(args: Array<String>) {
    val sections = EmojiData.categories.filterNot { it.id == "ascii" }
    val glyphs = sections.flatMap { it.emojis }
    check(EmojiData.unicodeVersion == "18.0" && EmojiData.rgiCount == 3972)
    check(glyphs.size == 3972 && glyphs.toSet().size == 3972)
    check(sections.map { it.emojis.size } == listOf(148, 161, 2439, 353, 132, 221, 518))
    check(sections.first { it.id == "people" }.emojis.take(2) == listOf("👀", "👁️"))
    check(sections.first { it.id == "symbols" }.emojis.take(24) == EmojiData.standaloneHearts)
    check(sections.first { it.id == "smileys" }.emojis.none { it in EmojiData.standaloneHearts })
    check(listOf("🥰","😍","😘","😻").all { it in sections.first { it.id == "smileys" }.emojis })
    check(EmojiData.sectionIds == listOf("favorites", "smileys", "animals_nature", "people", "celebrations_objects", "food_plants", "transport_places", "symbols", "ascii"))
    check(EmojiData.tabCount(true) == 10 && EmojiData.tabCount(false) == 9)
    check(EmojiData.asciiFaces.contains(":-)") && EmojiData.asciiFaces.size >= 140)
    // Representative keycap, standalone component, mixed-tone handshake, family,
    // profession, subdivision flag and newly assigned Unicode 18 face/tone.
    check(listOf("1️⃣", "🏻", "🫱🏻‍🫲🏿", "👨‍👩‍👧‍👦", "👩🏽‍⚕️", "🇺🇸",
        "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F", "🫫", "🫹🏽").all { it in glyphs })
    check(EmojiAnnotations.namesByGlyph.keys == glyphs.toSet())
    check(EmojiAnnotations.namesByGlyph.all { (glyph, name) -> EmojiKeywords.map["emoji $name"] == glyph })
    check(EmojiKeywords.suggestions("eyes", true) == listOf("👀"))
    check(EmojiKeywords.suggestions("eyeballs", true) == listOf("👀"))
    check(EmojiKeywords.suggestions("eye", true) == listOf("👁️"))
    check(EmojiKeywords.suggestions("eyeball", true) == listOf("👁️"))
    check(EmojiKeywords.suggestions("eyes", false).isEmpty())
    check(EmojiKeywords.suggestions("pizza", true) == listOf("🍕"))
    check(EmojiKeywords.suggestions("pengu", true) == listOf("🐧"))
    // The filter receives the same configured glyph paint as drawing. API<23
    // never calls the modern probe. Only simple FE0F variation fallback allowed.
    check(EmojiData.canShow("👀", 36) { it == "👀" })
    check(EmojiData.canShow("👁️", 36) { it == "👁" })
    check(!EmojiData.canShow("👁️", 36) { false })
    check(!EmojiData.canShow("👩🏽‍⚕️", 36) { it != "👩🏽‍⚕️" })
    check(EmojiData.canShow("👀", 22) { error("hasGlyph unavailable on old Android") })
    check(!EmojiData.canShow("👩🏽‍⚕️", 22) { error("hasGlyph unavailable on old Android") })
    check(EmojiData.canShow(":-)", 36) { false })
    // Dedicated gutter cannot steal the last column's center, even at narrow widths.
    for (width in listOf(96f, 160f, 240f, 360f, 1080f)) for (cols in listOf(4, 8)) {
        val cells = EmojiGridGeometry.cellAreaWidth(width, 16f)
        val columnWidth = cells / cols
        for (col in 0 until cols) check(EmojiGridGeometry.columnAt((col + .5f) * columnWidth, width, 16f, cols) == col)
        check(EmojiGridGeometry.columnAt(cells + 1f, width, 16f, cols) == null)
        check(EmojiGridGeometry.columnAt(-1f, width, 16f, cols) == null)
    }
    if (args.isNotEmpty()) {
        val expected = File(args[0]).readLines().mapNotNull { line ->
            val data = line.substringBefore('#').split(';')
            if (data.size != 2 || data[1].trim() !in setOf("fully-qualified", "component")) null else
                data[0].trim().split(Regex("\\s+")).joinToString("") { String(Character.toChars(it.toInt(16))) }
        }
        check(expected.size == 3972 && expected.toSet() == glyphs.toSet())
        println("PASS exact official emoji-test.txt RGI set equality: ${expected.size} glyphs")
    }
    println("PASS Emoji 18.0 catalog, CLDR 49 names/aliases, eye access, legacy/filter contract, dedicated scroll gutter and existing tabs")
}
