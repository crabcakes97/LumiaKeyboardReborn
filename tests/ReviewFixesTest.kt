package com.cronch.wpkeyboard

fun main() {
    var passed=0
    fun check(name: String, result: Boolean) { require(result) { name }; passed++ }
    val mixed = ImageHistory()
    repeat(12) { i ->
        mixed.add(ClipImageEntry("g$i", "image/gif", i.toLong(), 10))
        mixed.add(ClipImageEntry("p$i", "image/png", i.toLong(), 10))
    }
    check("GIF and photo independently retain twelve", mixed.size == 24)
    check("photo eviction preserves all GIFs",
        mixed.add(ClipImageEntry("p12", "image/jpeg", 13, 10)) == listOf("p0") &&
        mixed.ordered().count { it.mime == "image/gif" } == 12)
    check("GIF eviction preserves all photos",
        mixed.add(ClipImageEntry("g12", "IMAGE/GIF", 14, 10)) == listOf("g0") &&
        mixed.size == 24)
    check("mixed history metadata roundtrip", ImageHistory.decode(mixed.encode()).ordered() == mixed.ordered())
    check("mixed history scoped clear", clearClipboardTab(ClipboardTab.GIFS, ClipboardHistory(), mixed).size == 12 &&
        mixed.size == 12 && mixed.ordered().none { it.mime.equals("image/gif", true) })
    val admission = DictionaryLoadRegistry<String, String>()
    val claimed = java.util.concurrent.atomic.AtomicInteger()
    val callers=(0 until 32).map { Thread { if (admission.claim("EN")) claimed.incrementAndGet() } }
    callers.forEach { it.start() }; callers.forEach { it.join() }
    check("concurrent dictionary claim only once", claimed.get() == 1)
    check("different dictionary can load", admission.claim("FR"))
    admission.complete("EN", "words")
    check("loaded dictionary not started twice", !admission.claim("EN") && admission.get("EN") == "words")
    admission.fail("FR")
    check("failed dictionary can retry", admission.claim("FR"))
    admission.complete("FR", "mots")
    check("language loads independent", admission.get("EN") == "words" && admission.get("FR") == "mots")

    check("cold glide has longer bounded budget", swipeDecodeBudgetMs(false) == 8000L && swipeDecodeBudgetMs(true) == 2000L)
    val gate = OrderedGlideGate()
    val ordered = mutableListOf<String>()
    val loading = gate.begin()
    gate.defer { ordered.add("tap") }
    var decoding = 0L
    gate.complete(loading) { decoding = gate.begin() }
    check("cold dictionary handoff preserves queued tap", ordered.isEmpty() && gate.current(decoding))
    gate.complete(decoding) { ordered.add("swipe") }
    check("cold glide precedes deferred taps", ordered == listOf("swipe", "tap"))
    val pendingSpace = gate.begin()
    gate.defer { ordered.add("later tap") }
    gate.complete(pendingSpace) { ordered.add("literal space") }
    check("space timeout fallback preserves order", SPACE_CORRECTION_BUDGET_MS in 100L..500L &&
        ordered.takeLast(2) == listOf("literal space", "later tap"))
    check("late space result cannot rewrite text", !gate.complete(pendingSpace) { ordered.add("late fix") })
    val snap = GlideEditorSnapshot("hello", "", null, 5, 5)
    check("changed editor text cannot accept old result", !glideEditorUnchanged(snap, snap.copy(before="other")))
    check("ordinary same app scope", wordOrderMemoryScope("app", "en", true, true, false) == "app/en")
    check("scope separates languages and apps", wordOrderMemoryScope("app", "fr", true, true, false) !=
        wordOrderMemoryScope("other", "en", true, true, false))
    check("secure or nonlearning editor never shares memory", wordOrderMemoryScope("app", "en", true, true, true) == null &&
        wordOrderMemoryScope("app", "en", false, true, false) == null &&
        wordOrderMemoryScope("app", "en", true, false, false) == null)
    check("ordinary reopen resets emoji to letters", pageAfterEmojiReopen("EMOJI",1,true,false,false)=="ALPHA")
    check("explicit dismissal wins even with screenshot", pageAfterEmojiReopen("EMOJI",1,true,true,true)=="ALPHA")
    check("same-editor screenshot preserves emoji", pageAfterEmojiReopen("EMOJI",1,true,true,false)=="EMOJI")
    check("different editor cannot inherit emoji", pageAfterEmojiReopen("EMOJI",1,false,true,false)=="ALPHA")
    check("numeric reopen returns numeric pad", pageAfterEmojiReopen("EMOJI",2,true,false,false)=="NUMBER")
    check("clipboard reopen route unchanged", pageAfterEmojiReopen("CLIPBOARD",1,true,false,false)=="CLIPBOARD")
    check("in-window same-editor restart preserves emoji", pageForRestart("EMOJI")=="EMOJI")
    check("new input field resets emoji", pageForNewInput(1,"EMOJI")=="ALPHA")
    println("$passed review fixes checks passed")
}
