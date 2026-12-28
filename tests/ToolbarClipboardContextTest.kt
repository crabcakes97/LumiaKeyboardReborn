package com.cronch.wpkeyboard

fun main() {
    val defaults = ToolbarConfig.defaults()
    check("TB_TRANSLATE" !in ToolbarConfig.ids)
    val old = ToolbarConfig.decode("TB_TRANSLATE,TB_VOICE,TB_COPY", "TB_TRANSLATE", true)
    check(old.order.take(2) == listOf("TB_VOICE", "TB_COPY") && "TB_TRANSLATE" !in old.hidden)
    check(defaults.order == ToolbarConfig.ids)
    val m = ToolbarConfig.decode("TB_COPY,TB_COPY,unknown,TB_GALLERY",
        "TB_COPY,unknown", true)
    check(m.order.take(2) == listOf("TB_COPY","TB_GALLERY"))
    check(m.order.toSet() == ToolbarConfig.ids.toSet() && m.order.size == ToolbarConfig.ids.size)
    check(m.hidden == setOf("TB_COPY"))
    val selected = m.toggle("TB_COPY").move("TB_GALLERY", -1)
    check(selected.visible().first() == "TB_GALLERY")
    val shown = selected.visible().toSet()
    for (kind in ToolbarStripKind.values()) for (width in 80..800 step 4) {
        val layout = ToolbarConfig.layout(width.toFloat(), kind, true, selected, shown)
        val right = layout.right
        check(right.last() == "TB_ELLIPSIS")
        check(right.dropLast(1).all { it in shown && it != "TB_VOICE" })
        check(right.dropLast(1) == selected.visible().filter { it != "TB_VOICE" }.take(right.size-1))
        check(layout.buttonDp * (right.size + (if (layout.mic) 1 else 0)) <=
            width - minOf(72f, width*.4f) + .001f)
    }
    check(ToolbarConfig.layout(320f, ToolbarStripKind.FLAT, true,
        defaults.copy(hidden=defaults.order.toSet(),customized=true),
        defaults.order.toSet()).right == listOf("TB_ELLIPSIS"))
    check(clipboardSections(ClipboardTab.TEXT,true,true,true,true) ==
        listOf(ClipboardSection.CURRENT, ClipboardSection.PINNED, ClipboardSection.HISTORY))
    check(clipboardSections(ClipboardTab.PHOTOS,true,true,true,true) == listOf(ClipboardSection.PHOTOS))
    check(clipboardSections(ClipboardTab.PHOTOS,true,true,true,false).isEmpty())
    check(clipboardSections(ClipboardTab.GIFS,true,true,true,true) == listOf(ClipboardSection.PHOTOS))
    check(clipboardSections(ClipboardTab.GIFS,true,true,true,false).isEmpty())
    check(clipboardSections(ClipboardTab.TEXT,false,false,false,true).isEmpty())
    val noAdj: (Char,Char)->Boolean = { _,_ -> false }
    check(rankContextCorrections("cot", listOf("cat","cut","completely"), listOf("cut"), noAdj).first()=="cut")
    check(rankContextCorrections("cot", listOf("cat","cut","completely"), listOf("completely"), noAdj).first()=="cat")
    check(rankContextCorrections("dont", listOf("don't","done"), listOf("done"), noAdj).first()=="don't")
    val words = WordList(listOf("the","cat","cut","cot","hello","ill","id","cant","rawr","dont","xoxo","mimic","mimics"), 6)
    check(words.confidentCorrection("ill") == null)
    check(words.confidentCorrection("mimics") == null)
    check(words.confidentCorrection("RAWr") == null)
    check(words.confidentCorrection("RAWr", allowSlang=false) == null)
    check(words.corrections("xD").isEmpty() && words.corrections("XD").isEmpty())
    check(words.corrections("rawr").isEmpty())
    check(Slang.isSlang("xD") && Slang.isSlang("rawr") && Slang.isSlang(":3"))
    check(":3" in EmojiData.asciiFaces)
    println("PASS: shortcut order/visibility/overflow and geometry, independent clipboard tabs, conservative context correction and opt-in lexicon")
}
