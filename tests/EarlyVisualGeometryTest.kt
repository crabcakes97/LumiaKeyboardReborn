package com.cronch.wpkeyboard
import kotlin.math.abs
fun main() {
    var checks=0
    fun verify(b:Boolean,label:String){check(b){label};checks++}
    fun close(a:Float,b:Float)=abs(a-b)<.015f
    val early=listOf(KbUiMode.WP70,KbUiMode.WP75,KbUiMode.WP78)
    for (mode in early) {
        verify(close(Archaeology.gapFraction(mode)*48f,6f),"WP7 gutter")
        verify(close(Archaeology.referenceRowDp(mode,360f,false,56f),63f),"WP7 portrait")
        verify(close(Archaeology.earlyVisualLabelDp(mode,48f,16f),20f),"WP7 glyph target")
        verify(close(Archaeology.earlyVisualLabelDp(mode,96f,32f),20f),"scaled pixel density")
        verify(!Archaeology.shapeWriting(mode),"era behavior stays tap first")
        verify(Archaeology.referenceRowDp(mode,360f,false,64f)>63f,"height override")
    }
    verify(close(Archaeology.referenceRowDp(KbUiMode.WP80,360f,false,56f),360f*27f/155f),"1020 diagram row")
    verify(close(Archaeology.gapFraction(KbUiMode.WP80),.11f),"1020 provisional photo gutters")
    verify(close(Archaeology.earlyVisualLabelDp(KbUiMode.WP80,100f,31f),20f),"1020 provisional glyph target")
    for(mode in listOf(KbUiMode.WP81,KbUiMode.WP81U2)) {
        verify(close(Archaeology.gapFraction(mode),10f/72f),"8.1 unchanged")
        verify(close(Archaeology.referenceRowDp(mode,360f,false,56f),55f),"8.1 unchanged")
        verify(Archaeology.referenceRowDp(mode,360f,false,64f)>55f,"8.1 user height override")
        verify(Archaeology.referenceRowDp(mode,360f,false,48f)<55f,"8.1 smaller height override")
        verify(Archaeology.referenceRowDp(mode,800f,true,56f)<=56f,"8.1 landscape cap")
        verify(close(Archaeology.earlyVisualLabelDp(mode,36f,10f),20f),"8.1 untouched font")
    }
    val mode=KbUiMode.WP80; val lang=KbLanguage.EN
    val a=Archaeology.alpha(lang,mode,false,false,false)
    val b=a.last(); val codes=b.map {it.code}
    verify(codes==listOf(Layouts.SYM,Layouts.EMOJI,",",Layouts.SPACE,".",Layouts.ENTER),"1020 documented comma before space")
    verify(close(b.sumOf{it.weight.toDouble()}.toFloat(),10f),"bottom total")
    val hidden=applyCommaChoice(a,CommaKeyChoice.HIDE,lang,mode,false)
    verify(hidden.last().none{it.code==","},"explicit Hide preserved")
    verify(hidden.last().first{it.code=="."}.longPress!!.contains(','),"comma accessible")
    val shown=applyCommaChoice(hidden,CommaKeyChoice.SHOW,lang,mode,false)
    verify(shown.last().map{it.code}==codes,"explicit Show position")
    verify(close(shown.last().sumOf{it.weight.toDouble()}.toFloat(),10f),"show total")
    verify(!Archaeology.shapeWriting(mode),"8.0 remains tap first")
    println("PASS: $checks early-era visual reference checks")
}
