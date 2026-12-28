package com.cronch.wpkeyboard

/** Focused engine-independent fixtures for the contextual tap region helper. */
fun main() {
    data class Key(val id: String, val l: Float, val t: Float, val r: Float, val b: Float)
    var count = 0
    fun verify(condition: Boolean, label: String) {
        check(condition) { label }; count++
    }
    fun resolve(raw: Key?, keys: List<Key>, x: Float, y: Float, hints: Set<Char>,
                enabled: Boolean = true, unit: Float = 100f): Key? =
        adaptiveContextTap(x, y, raw, keys, unit, hints, enabled,
            Key::id, Key::l, Key::t, Key::r, Key::b)
    val a = Key("a", 0f, 0f, 90f, 90f)
    val s = Key("s", 100f, 0f, 190f, 90f)
    val q = Key("q", 0f, -100f, 90f, -10f)
    val z = Key("z", 0f, 100f, 90f, 190f)
    val d = Key("d", 200f, 0f, 290f, 90f)
    val shift = Key("SHIFT", -100f, 0f, -10f, 90f)
    val keys = listOf(a, s, q, z, d, shift)
    verify(resolve(a, keys, 87f, 45f, setOf('s')) == s, "hinted adjacent right edge")
    verify(resolve(s, keys, 103f, 45f, setOf('a')) == a, "hinted adjacent left edge")
    verify(resolve(a, keys, 45f, 3f, setOf('q')) == q, "hinted adjacent upper edge")
    verify(resolve(a, keys, 45f, 87f, setOf('z')) == z, "hinted adjacent lower edge")
    verify(resolve(a, keys, 45f, 45f, setOf('s','q','z')) == a, "center invariant")
    verify(resolve(a, keys, 77f, 45f, setOf('s')) == a, "inside beyond band")
    verify(resolve(a, keys, 87f, 45f, setOf('a','s')) == a, "raw hint wins")
    verify(resolve(a, keys, 87f, 45f, emptySet()) == a, "no hints")
    verify(resolve(a, keys, 87f, 45f, setOf('s'), false) == a, "disabled secure/field route")
    verify(resolve(a, keys, 87f, 45f, setOf('d')) == a, "never jump across a key")
    verify(resolve(shift, keys, -11f, 45f, setOf('a')) == shift, "function raw protected")
    verify(resolve(a, keys, 2f, 45f, setOf('s')) == a, "function neighbor not remapped")
    verify(resolve(null, keys, 95f, 45f, setOf('s')) == null, "gap stays caller decision")
    verify(resolve(a, keys, Float.NaN, 45f, setOf('s')) == a, "invalid coordinate")
    verify(resolve(a, keys, 87f, 45f, setOf('s'), unit = 0f) == a, "invalid pitch")
    verify(resolve(a, keys, 95f, 45f, setOf('s')) == a, "not within raw")
    verify(resolve(a, keys, 87f, 3f, setOf('s','q')) == a, "equidistant corner keeps key")
    verify(resolve(a, keys, 89f, 3f, setOf('s','q')) == s, "clear corner winner")
    verify(resolve(a, keys.reversed(), 87f, 3f, setOf('s','q')) == a, "tie independent of list order")
    verify(resolve(a, keys.reversed(), 89f, 3f, setOf('s','q')) == s, "clear winner independent of list order")
    val diagon = Key("x", 100f,100f, 190f,190f)
    verify(resolve(a, keys + diagon, 88f,88f, setOf('x')) == a, "no diagonal corner attraction")
    val wideGap = Key("s", 110f,0f,200f,90f)
    verify(resolve(a, listOf(a,wideGap), 89f,45f,setOf('s')) == a,"wide gutter protected")
    val thin = Key("s",100f,0f,120f,90f)
    verify(resolve(a, listOf(a,thin), 85f,45f,setOf('s')) == a, "narrow candidate clips expansion")
    verify(resolve(a, listOf(a,thin), 88f,45f,setOf('s')) == thin, "narrow edge remains eligible")
    val malformed = Key("s", 100f,0f,90f,90f)
    verify(resolve(a, listOf(a,malformed), 89f,45f,setOf('s')) == a, "malformed candidate ignored")
    val upper = Key("S", 100f,0f,190f,90f)
    verify(resolve(a, listOf(a,upper), 89f,45f,setOf('s')) == upper, "case-independent letter hint")
    val punctuation = Key(",",100f,0f,190f,90f)
    verify(resolve(a, listOf(a,punctuation),89f,45f,setOf(',')) == a, "nonletter candidate not remapped")
    for (unit in listOf(24f, 36f, 55f, 72f, 100f, 144f)) {
        val ox = unit * .7f; val oy = unit * 1.7f
        val raw = Key("m",ox,oy,ox+unit*.9f,oy+unit*1.35f)
        val next = Key("n",ox+unit,oy,ox+unit*1.9f,oy+unit*1.35f)
        verify(resolve(raw,listOf(raw,next),ox+unit*.85f,oy+unit*.6f,setOf('n'),unit=unit) == next,"scaled edge at $unit")
        verify(resolve(raw,listOf(raw,next),ox+unit*.45f,oy+unit*.6f,setOf('n'),unit=unit) == raw,"scaled center at $unit")
    }
    // Ensure fast paths never traverse candidates or allocate per-key wrappers.
    var codeCalls = 0
    fun countResolve(x:Float,hints:Set<Char>,enabled:Boolean):Key? = adaptiveContextTap(x,45f,a,keys,100f,hints,enabled,
        { codeCalls++; it.id }, Key::l, Key::t, Key::r, Key::b)
    verify(countResolve(45f,setOf('s'),true)==a && codeCalls==1,"center fast path")
    codeCalls = 0
    verify(countResolve(87f,emptySet(),true)==a && codeCalls==0,"no hints fast path")
    verify(countResolve(87f,setOf('s'),false)==a && codeCalls==0,"disabled fast path")
    println("PASS: $count adaptive tap-region fixtures")
}
