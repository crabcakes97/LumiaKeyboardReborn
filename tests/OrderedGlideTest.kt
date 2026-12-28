package com.cronch.wpkeyboard

/** Pure sequencing and gesture history regression checks. */
fun main() {
    var checks=0
    fun verify(cond:Boolean) { check(cond); checks++ }
    val events=mutableListOf<String>()
    val gate=OrderedGlideGate()
    val token=gate.begin()
    verify(gate.pending)
    verify(gate.defer { events.add("tap1") })
    verify(gate.defer { events.add("tap2") })
    verify(events.isEmpty())
    verify(!gate.complete(token+1) { events.add("stale") })
    verify(gate.complete(token) { events.add("glide") })
    verify(events==listOf("glide","tap1","tap2") && !gate.pending)
    verify(!gate.complete(token) { events.add("duplicate") })
    // Two glides, then a tap: second decode starts only after first commits.
    events.clear()
    val first=gate.begin()
    var second=0L
    verify(gate.defer { events.add("second starts"); second=gate.begin() })
    verify(gate.defer { events.add("tap follows") })
    verify(gate.complete(first) { events.add("first commits") })
    verify(events==listOf("first commits","second starts") && gate.pending)
    verify(gate.complete(second) { events.add("second commits") })
    verify(events==listOf("first commits","second starts","second commits","tap follows"))
    // Editor swap: never execute stale result or queued old-field actions.
    events.clear()
    val old=gate.begin()
    verify(gate.defer { events.add("old editor") })
    gate.clear()
    val fresh=gate.begin()
    verify(!gate.complete(old) { events.add("wrong editor") })
    verify(gate.complete(fresh) { events.add("fresh editor") })
    verify(events==listOf("fresh editor"))
    // Backpressure: no accepted taps silently disappear and late result is ignored.
    events.clear()
    val bounded=OrderedGlideGate(3)
    val slow=bounded.begin()
    repeat(3){i->verify(bounded.defer { events.add("tap$i") })}
    verify(events==listOf("tap0","tap1","tap2"))
    verify(!bounded.complete(slow){ events.add("late") })
    verify(!bounded.pending)
    val snap=GlideEditorSnapshot("left","right",null,4,4)
    verify(glideEditorUnchanged(snap,snap))
    verify(!glideEditorUnchanged(snap,snap.copy(absoluteSelectionStart=8,absoluteSelectionEnd=8)))
    verify(!glideEditorUnchanged(snap,snap.copy(before="different")))
    verify(!glideEditorUnchanged(snap,snap.copy(after="different")))
    verify(!glideEditorUnchanged(snap,snap.copy(selected="selected")))
    verify(!glideEditorUnchanged(GlideEditorSnapshot(null,null,null),GlideEditorSnapshot(null,null,null)))
    verify(glideEditorUnchanged(GlideEditorSnapshot("","",null), GlideEditorSnapshot("","",null)))
    val trace=GlideTrace(12)
    // Ordered history, dedup near-jitter, physical endpoint always retained.
    for(pt in listOf(SwipePoint(0f,0f),SwipePoint(1f,1f),SwipePoint(4f,0f),SwipePoint(4f,4f)))
        trace.add(pt,2f)
    trace.add(SwipePoint(5f,4f),2f,forceEnd=true)
    verify(trace.snapshot()==listOf(SwipePoint(0f,0f),SwipePoint(4f,0f),SwipePoint(4f,4f),SwipePoint(5f,4f)))
    val snapshot=trace.snapshot(); trace.clear()
    verify(snapshot.size==4 && trace.size==0)
    repeat(1000){i->trace.add(SwipePoint(i.toFloat()*4f,0f),2f)}
    verify(trace.size<=12 && trace.snapshot().first()==SwipePoint(0f,0f) && trace.snapshot().last()==SwipePoint(3996f,0f))
    trace.add(SwipePoint(Float.NaN,0f),0f)
    verify(trace.snapshot().last()==SwipePoint(3996f,0f))
    verify(glideOwnerLifted(7,7,false) && !glideOwnerLifted(7,8,false) && !glideOwnerLifted(7,7,true))
    verify(pageFadeAlpha(0)>pageFadeAlpha(90) && pageFadeAlpha(90)>pageFadeAlpha(179))
    verify(pageFadeAlpha(180)==0 && pageFadeAlpha(-1)==0)
    println("PASS: $checks ordered swipe, stale-editor, batched samples and stationary-transition checks")
}
