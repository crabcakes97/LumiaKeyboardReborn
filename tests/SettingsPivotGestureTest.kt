package com.cronch.wpkeyboard

fun main() {
    var checks = 0
    fun verify(v: Boolean, label: String) { check(v) { label }; checks++ }
    fun gate() = SettingsPivotGesture(12f, 52f)
    for (page in 0..4) for (direction in listOf(-1,1)) {
        val g = gate(); g.begin(page,180f,200f,true)
        verify(!g.move(180f+direction*6f,201f), "small motion leaves tap alone")
        verify(g.move(180f+direction*24f,203f), "horizontal capture before child UP")
        val next = (page - direction).coerceIn(0,4).takeIf { it != page }
        verify(g.release(180f+direction*120f,206f,page,4)==next, "one adjacent page at boundary")
        verify(!g.owned, "release clears")
    }
    gate().apply {
        begin(2,10f,10f,true); verify(!move(12f,50f),"vertical owns stream")
        verify(!move(150f,50f),"vertical lock resists later sideways drift")
        verify(release(150f,50f,2,4)==null,"vertical does not pivot")
    }
    gate().apply {
        begin(2,10f,10f,false); verify(!move(180f,10f),"slider/editor/preview excluded")
        verify(release(180f,10f,2,4)==null,"excluded stream")
    }
    gate().apply {
        begin(2,180f,300f,true); verify(release(50f,305f,2,4)==3,"fast batched UP")
    }
    gate().apply {
        begin(2,180f,300f,true); verify(move(144f,300f),"short horizontal captured, prevents radio click")
        verify(release(144f,300f,2,4)==null,"too short to navigate")
    }
    gate().apply {
        begin(2,180f,300f,true); verify(move(140f,300f),"claim")
        verify(release(20f,300f,3,4)==null,"stale page cannot navigate")
    }
    gate().apply {
        begin(2,180f,300f,true); move(140f,300f); cancel()
        verify(release(20f,300f,2,4)==null,"multi touch/cancel cannot navigate")
    }
    gate().apply {
        begin(2,180f,300f,true); verify(!move(155f,276f),"diagonal not horizontal")
        verify(release(40f,280f,2,4)==null,"diagonal stays locked")
    }
    gate().apply {
        begin(2,180f,300f,true); move(80f,300f)
        verify(release(176f,300f,2,4)==null,"drag returns to start")
    }
    println("PASS: $checks settings pivot gesture checks")
}
