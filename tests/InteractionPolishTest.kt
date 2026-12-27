package com.cronch.wpkeyboard
fun main() {
    var n=0
    fun ok(v:Boolean) { check(v);n++ }
    for (mode in KbUiMode.values()) for (style in KbStyle.values()) {
        ok(quickShiftSupported(mode,style)==(isWp7Era(mode)&&style==KbStyle.WP))
    }
    val g=QuickShiftGlide()
    g.down(true,3);ok(!g.move(3,1,5f,12f)&&g.candidate)
    ok(g.finish(3,true,"q",KbLanguage.EN)==null) // a tap remains an ordinary shift
    g.down(true,3);ok(g.move(3,1,13f,12f)&&g.active)
    ok(g.finish(3,true,"q",KbLanguage.EN)=="Q");ok(!g.active&&!g.candidate)
    g.down(true,3);g.move(3,1,13f,12f);g.extraPointer()
    ok(g.finish(3,true,"q",KbLanguage.EN)==null)
    g.down(true,3);g.move(3,1,13f,12f)
    ok(g.finish(4,true,"q",KbLanguage.EN)==null)
    g.down(true,3);g.move(3,1,13f,12f)
    ok(g.finish(3,false,"q",KbLanguage.EN)==null)
    g.down(true,3);g.move(3,1,13f,12f)
    ok(g.finish(3,true,Layouts.SPACE,KbLanguage.EN)==null)
    g.down(true,3);g.move(3,1,13f,12f);g.reset()
    ok(g.finish(3,true,"q",KbLanguage.EN)==null)
    ok(quickShiftLetter("i",KbLanguage.TR)=="İ")
    ok(quickShiftLetter("é",KbLanguage.FR)=="É")
    ok(quickShiftLetter(null,KbLanguage.EN)==null)
    for (w in listOf("dont","don’t","café","é","can't","a".repeat(64))) ok(selectedWordToken(w))
    for (w in listOf("","two words","hello!","one\ntwo","123","a".repeat(65),"'abc","abc'")) ok(!selectedWordToken(w))
    val c=SelectedWordCandidates("editor-a",5,9,"dont",listOf("dont","don't","+dont"))
    ok(c.permits("editor-a",5,9,"dont","don't"))
    ok(c.permits("editor-a",9,5,"dont","don't"))
    ok(c.permits("editor-a",5,9,"dont","+dont"))
    ok(!c.permits("editor-b",5,9,"dont","don't"))
    ok(!c.permits("editor-a",4,8,"dont","don't"))
    ok(!c.permits("editor-a",5,5,"dont","don't"))
    ok(!c.permits("editor-a",5,9,"done","don't"))
    ok(!c.permits("editor-a",5,9,"dont","other"))
    for (scope in EditorKeyboardScope.values()) for (page in listOf("ALPHA","SYM","SYM2","NUMBER","EMOJI")) {
        for (text in listOf("!",".",":","…","?!","(", "1","123","abc","@", " ", "+")) {
            val expected = scope==EditorKeyboardScope.NORMAL && page in listOf("SYM","SYM2") &&
                text in listOf("!",".",":","…","?!","(","@")
            ok(returnAfterPunctuation(true,page,scope,false,text)==expected)
            ok(!returnAfterPunctuation(false,page,scope,false,text))
            ok(!returnAfterPunctuation(true,page,scope,true,text))
        }
    }
    println("PASS: $n historical Shift glide, cancellation and guarded selected-word assertions")
}
