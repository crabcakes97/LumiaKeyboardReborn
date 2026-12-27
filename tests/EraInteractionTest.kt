package com.cronch.wpkeyboard
fun main() {
    var assertions=0
    fun checkIt(v:Boolean){check(v);assertions++}
    for(mode in listOf(KbUiMode.WP81,KbUiMode.WP81U2)) {
        val alpha=Archaeology.alpha(KbLanguage.EN,mode,false,false,false)
        val o=alpha.flatten().first{it.code=="o"}
        checkIt(o.longPressCode==null)
        val upper=keyAlternates(o,ShiftMode.ONCE)
        checkIt(upper.choices==listOf("Ø","Œ","Ö","Ò","Ô","Ó","O") && upper.selected==6 && upper.explicitBase)
        val lower=keyAlternates(o,ShiftMode.OFF)
        checkIt(lower.choices==listOf("ø","œ","ö","ò","ô","ó","o")&&lower.selected==6)
        val custom=CustomLetters.parse("qwfpgjluy;/arstdhneio/zxcvbkm")!!.apply(alpha)
        checkIt(custom.flatten().first{it.code=="o"}.alternateDefault=="o" &&
            custom.flatten().first{it.code=="o"}.longPressCode==null)
        val sym=Archaeology.symbols(KbLanguage.EN,mode,false,false,false,false)
        val one=keyAlternates(sym[0][0],ShiftMode.OFF)
        checkIt(one.choices==listOf("1","½","⅓","¼")&&one.selected==0)
        checkIt(sym.flatten().first{it.code=="£"}.longPress!!.contains('¢'))
        checkIt(Archaeology.symbols(KbLanguage.EN,mode,false,false,false,true).flatten().first{it.code=="$"}.longPress!!.contains('¢'))
        for(width in 160..520 step 10) {
            val g=baseAlternateGeometry(0f,width.toFloat(),width*.85f,7,6,44f,2f)
            checkIt(g.left>=2f && g.left+g.cellWidth*7<=width-2f+.001f)
            val touch=BaseAlternateGesture(width*.85f,6)
            checkIt(touch.pick(width*.85f+2,8f,g)==6)
            val target=g.left+g.cellWidth*.5f
            checkIt(touch.pick(target,8f,g)==0)
        }
    }
    checkIt(Archaeology.alpha(KbLanguage.EN,KbUiMode.WP80,false,false,false).flatten().first{it.code=="o"}.longPressCode=="9")
    for(lang in KbLanguage.values()) {
        val p1511=Archaeology.bottom(lang,KbUiMode.W10M1511,false,false,false).first{it.code=="."}
        val p1709=Archaeology.bottom(lang,KbUiMode.LUMIA,false,false,false).first{it.code=="."}
        checkIt('…' !in p1511.longPress!! && '…' in p1709.longPress!!)
        val popup=keyAlternates(p1709,ShiftMode.OFF)
        checkIt(popup.choices[popup.selected]==".")
    }
    checkIt(defaultEraEmoticonReturn(KbUiMode.W10M1511,KbStyle.WP))
    checkIt(!defaultEraEmoticonReturn(KbUiMode.LUMIA,KbStyle.WP))
    checkIt(!defaultEraEmoticonReturn(KbUiMode.WP81,KbStyle.WP))
    checkIt(classifyEditorInput(0x11).scope==EditorKeyboardScope.URL)
    checkIt(classifyEditorInput(0x21).scope==EditorKeyboardScope.EMAIL)
    checkIt(classifyEditorInput(0xd1).scope==EditorKeyboardScope.EMAIL)
    checkIt(classifyEditorInput(3).scope==EditorKeyboardScope.PHONE)
    checkIt(classifyEditorInput(4).scope==EditorKeyboardScope.DATETIME)
    checkIt(classifyEditorInput(0x12).scope==EditorKeyboardScope.NUMBER && classifyEditorInput(0x12).password && !classifyEditorInput(0x12).uriOrEmail)
    checkIt(!classifyEditorInput(0x21).suggestions && !classifyEditorInput(0x11).suggestions)
    for(mode in listOf(KbUiMode.WP70,KbUiMode.WP75,KbUiMode.WP78,KbUiMode.WP80,KbUiMode.WP81,KbUiMode.WP81U2,KbUiMode.W10M1511,KbUiMode.LUMIA)) {
        val row=Archaeology.bottom(KbLanguage.EN,mode,false,true,false)
        val email=emailAddressRow(row)
        checkIt(email.any{it.code=="@"} && email.any{it.code==Layouts.DOTCOM} && email.any{it.code==Layouts.ENTER})
        checkIt(kotlin.math.abs(email.sumOf{it.weight.toDouble()}-row.sumOf{it.weight.toDouble()})<.001)
        checkIt(row.none{it.code=="@"})
    }
    val phone=Layouts.telephonePad.flatten().map{it.code}
    checkIt((("1234567890*#").map{it.toString()}).all{it in phone})
    checkIt( listOf(Layouts.BACK,Layouts.ABC,Layouts.ENTER,"+").all{it in phone})
    checkIt("-" !in phone && "." !in phone && "," !in phone)
    checkIt("." in Layouts.numberPad.flatten().map{it.code})
    val retry=RejectedCorrectionRetry()
    retry.record("editor A","teh",20);retry.selection("editor A",20,20);retry.selection("editor A",23,23)
    checkIt(retry.consume("editor A","teh",20))
    checkIt(!retry.consume("editor A","teh",20))
    retry.record("editor A","teh",20);retry.selection("editor A",50,50)
    checkIt(!retry.consume("editor A","teh",20))
    retry.record("editor A","teh",20);retry.selection("editor A",20,22)
    checkIt(!retry.consume("editor A","teh",20))
    retry.record("editor A","teh",20);checkIt(!retry.consume("editor B","teh",20))
    retry.record("editor A","teh",20);checkIt(!retry.consume("editor A","the",20))
    retry.record("editor A","teh",20);checkIt(!retry.consume("editor A","teh",30))
    println("PASS: $assertions verified era popup base/slide/currency, later ellipsis/emoticon default, Android editor scope and one-use retry assertions")
}
