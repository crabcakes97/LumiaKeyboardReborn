package com.cronch.wpkeyboard

/** Documented base-selected alternate popups use same model at draw and touch. */
data class KeyAlternates(val choices: List<String>, val selected: Int, val explicitBase: Boolean)
fun keyAlternates(key: KeyDef, shift: ShiftMode): KeyAlternates {
    val opts=ArrayList<String>()
    key.longPressCode?.let { opts.add(it) }
    key.longPress?.let { alt ->
        if (' ' in alt) opts.addAll(alt.split(' ').filter { it.isNotEmpty() })
        else alt.forEach { opts.add(alternateCase(it.toString(),shift)) }
    }
    val base=key.alternateDefault?.let { alternateCase(it,shift) }
    val selected=when {
        opts.isEmpty() -> 0
        base!=null && base in opts -> opts.indexOf(base)
        key.code=="." && "." in opts -> opts.indexOfLast { it=="." }
        else -> 0
    }
    return KeyAlternates(opts,selected,base!=null && base in opts)
}
data class AlternatePopupGeometry(val left: Float, val cellWidth: Float, val count: Int) {
    fun indexAt(x: Float): Int = if (count<=0 || cellWidth<=0f) 0
        else ((x-left)/cellWidth).toInt().coerceIn(0,count-1)
}
fun baseAlternateGeometry(left: Float,width: Float,center: Float,count: Int,
                          selected: Int,desiredCell: Float,inset: Float): AlternatePopupGeometry {
    if(count<=0)return AlternatePopupGeometry(left,0f,0)
    val available=(width-2*inset).coerceAtLeast(1f)
    val cell=minOf(desiredCell,available/count).coerceAtLeast(.01f)
    val popupWidth=cell*count
    val lower=left+inset
    val upper=(left+width-inset-popupWidth).coerceAtLeast(lower)
    return AlternatePopupGeometry((center-(selected+.5f)*cell).coerceIn(lower,upper),cell,count)
}
class BaseAlternateGesture(private val originX:Float, private val initial:Int) {
    private var moved=false
    fun pick(x:Float, threshold:Float, geometry:AlternatePopupGeometry):Int {
        if(kotlin.math.abs(x-originX)>=threshold)moved=true
        return if(moved)geometry.indexAt(x) else initial
    }
}

/** Editor scope is independent of secure-input policy. */
enum class EditorKeyboardScope { NORMAL, URL, EMAIL, NUMBER, PHONE, DATETIME }
fun editorKeyboardScope(inputClass:Int,variation:Int):EditorKeyboardScope=when(inputClass) {
    1 -> when(variation){0x10->EditorKeyboardScope.URL;0x20,0xD0->EditorKeyboardScope.EMAIL;else->EditorKeyboardScope.NORMAL}
    2 -> EditorKeyboardScope.NUMBER
    3 -> EditorKeyboardScope.PHONE
    4 -> EditorKeyboardScope.DATETIME
    else -> EditorKeyboardScope.NORMAL
}
/** Only email receives an explicit @ key. URL keeps its existing geometry.
 * Preserve total key weights and .com/Enter. */
fun emailAddressRow(row:List<KeyDef>):List<KeyDef> {
    if(row.any{it.code=="@"})return row
    if(row.any{it.code==","})return row.map{if(it.code==",")KeyDef("@","@",it.weight)else it}
    val i=row.indexOfFirst{it.code==Layouts.SPACE}
    if(i<0||row[i].weight<=1.0f)return row
    val out=row.toMutableList()
    val weight=minOf(.85f,row[i].weight-.6f)
    out[i]=row[i].copy(weight=row[i].weight-weight)
    out.add(i,KeyDef("@","@",weight))
    return out
}
fun eraPeriodAlternates(lang:KbLanguage,mode:KbUiMode):String {
    val base=Layouts.periodLongPress(lang)
    // The shipped languages all use Latin scripts. 15025 Mobile added
    // ellipsis on period hold after 1511, before the 1709 reference.
    return if(mode==KbUiMode.LUMIA) base.replace(".","")+"…." else base
}
fun defaultEraEmoticonReturn(mode:KbUiMode,style:KbStyle):Boolean =
    style==KbStyle.WP&&mode==KbUiMode.W10M1511

/** Bounded same-editor, same-word-position one-use suppression after verified
 * user undo. No data written to disk; no broad learning or password text. */
class RejectedCorrectionRetry {
    private data class Retry(val editor:String,val word:String,val start:Int)
    private var retry:Retry?=null
    fun record(editor:String?,word:String,start:Int) {
        retry=if(editor!=null&&word.isNotBlank()&&word.length<=64&&start>=0)
            Retry(editor,word,start) else null
    }
    fun clear(){retry=null}
    fun selection(editor:String?,start:Int,end:Int) {
        val r=retry?:return
        if(editor!=r.editor||start!=end||start !in r.start..(r.start+r.word.length+1))clear()
    }
    fun consume(editor:String?,word:String,start:Int):Boolean {
        val r=retry?:return false
        clear()
        return editor==r.editor&&start==r.start&&word==r.word
    }
}
