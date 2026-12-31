package com.cronch.wpkeyboard

import java.io.File
import kotlin.math.abs

fun main() {
    var checks=0
    fun expect(ok:Boolean, label:String) { check(ok){label}; checks++ }
    for (lang in listOf(KbLanguage.RU,KbLanguage.DE)) {
        val all=Layouts.alphaFor(lang,true).take(3).flatten()
        val alphabet=if(lang==KbLanguage.RU) "абвгдежзийклмнопрстуфхцчшщъыьэюя" else "abcdefghijklmnopqrstuvwxyzäöüß"
        expect(alphabet.all { c -> all.any { it.code==c.toString() } }, "$lang all letters accessible")
        for(mode in KbUiMode.values()) for(email in listOf(false,true)) for(multi in listOf(false,true)) {
            val rows=Archaeology.alpha(lang,mode,multi,email,true)
            expect(rows.take(3).all{ abs(it.sumOf{ k->k.weight.toDouble()}-10.0)<.001 }, "$lang $mode geometry")
            expect(rows.flatten().any{it.code==Layouts.BACK} && rows.flatten().any{it.code==Layouts.SHIFT}, "edit keys")
        }
        val centers=swipeKeyCenters(lang)
        expect(centers.values.all{ it.x in 0f..10f }, "$lang swipe geometry")
        val dictionary=WordList(File("assets/"+lang.asset).readLines(),25025,60000)
        val word=if(lang==KbLanguage.RU) "привет" else "danke"
        expect(dictionary.contains(word),"dictionary $word")
        expect(dictionary.suggest(word.dropLast(1), emptySet(),emptyList(), 20, allowTech=false,allowSlang=false).contains(word),"completion $word")
    }
    val ru=Layouts.alphaFor(KbLanguage.RU,true).flatten()
    expect(ru.first{it.code=="е"}.longPress!!.contains('ё'),"ё accessible")
    expect(keyLabelCase("ё","ё",ShiftMode.ONCE,KbLanguage.RU)=="Ё","Ё")
    expect(keyLabelCase("ß","ß",ShiftMode.ONCE,KbLanguage.DE)=="ẞ","capital sharp s")
    expect(swipeKeyForm("ёлка",swipeKeyCenters(KbLanguage.RU))=="елка","swipe ё")
    val list=WordList(listOf("привет","приветы","пирог","пока"))
    expect(list.corrections("првиет",allowSlang=false,allowTech=false,adjacent=nationalLayoutAdjacency(KbLanguage.RU)).contains("привет"),"Cyrillic transposition correction")
    expect(nationalLayoutAdjacency(KbLanguage.RU)('й','ц'),"Cyrillic physical neighbors")
    expect(KbLanguage.enabledFrom(KbLanguage.encodeEnabled(listOf(KbLanguage.RU,KbLanguage.DE))).toSet()==setOf(KbLanguage.RU,KbLanguage.DE),"persist languages")
    expect(KbLanguage.cycle(listOf(KbLanguage.RU,KbLanguage.DE),KbLanguage.RU)==KbLanguage.DE,"cycle")
    for (pitch in listOf(24f,36f,92f,180f)) {
        val shape=w10NubArrowStyle(pitch,pitch*2f)
        expect(abs(shape.tip/pitch-1.13f)<.001f && abs(shape.head/pitch-.23f)<.001f,"reference arrow ratios")
        expect(shape.shaftStroke>shape.headStroke,"active shaft thicker")
        expect(w10NubArrowStyle(pitch,pitch*.5f).tip<=pitch*.5f,"arrow stays in bounds")
    }
    // Replicate the .41 recording: a delayed editor readback must leave the
    // typo intact, not delete it before confirming a replacement.
    class Editor(var text:String,var start:Int=text.length,var end:Int=text.length) {
        var selectionMode=0; var acceptCommit=true; var commits=0
        fun read()=EditorSuffixReadback(text.take(start),text.substring(start,end),text.drop(end),start,end)
        fun select(a:Int,b:Int):Boolean {
            if(selectionMode==1)return true // fake/delayed acknowledgement
            if(selectionMode==2)return false
            start=a;end=b;return true
        }
        fun commit(value:String):Boolean {
            commits++
            if(!acceptCommit)return false
            text=text.substring(0,start)+value+text.substring(end)
            start+=value.length;end=start;return true
        }
        fun replace(old:String,new:String)=replaceEditorSuffixBySelection(old,new,::read,{true},{true},::select,::commit)
    }
    for (mode in 0..2) {
        val e=Editor("Its alreadt")
        e.selectionMode=mode
        expect(e.replace("alreadt","already ")==(mode==0),"selection acknowledgment $mode")
        expect(e.text==if(mode==0)"Its already " else "Its alreadt","no lost word $mode")
        expect(e.commits==if(mode==0)1 else 0,"no duplicate/phantom commit $mode")
    }
    val denied=Editor("Its alreadt");denied.acceptCommit=false
    expect(!denied.replace("alreadt","already ") && denied.text=="Its alreadt","failed commit retains literal")
    val middle=Editor("Its alreadt today",11,11)
    expect(middle.replace("alreadt","already") && middle.text=="Its already today","preserve following text")
    println("PASS $checks national layout and dictionary checks")
}
