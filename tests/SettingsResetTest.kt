package com.cronch.wpkeyboard

import android.content.SharedPreferences
import java.lang.reflect.Proxy

private class ResetMemory {
    val data = mutableMapOf<String, Any?>()
    var commits = 0
    val prefs: SharedPreferences = Proxy.newProxyInstance(SharedPreferences::class.java.classLoader,
        arrayOf(SharedPreferences::class.java)) { _, m, a ->
        val key = a?.firstOrNull() as? String
        when (m.name) {
            "contains" -> data.containsKey(key)
            "getAll" -> data.toMap()
            "getString", "getInt","getBoolean","getLong","getFloat","getStringSet" -> data[key] ?: a?.get(1)
            "edit" -> editor()
            else -> null
        }
    } as SharedPreferences
    private fun editor(): SharedPreferences.Editor {
        val put = mutableMapOf<String,Any?>(); val removed=mutableSetOf<String>()
        return Proxy.newProxyInstance(SharedPreferences.Editor::class.java.classLoader,
            arrayOf(SharedPreferences.Editor::class.java)) { proxy,m,a ->
            when(m.name) {
                "putString","putInt","putBoolean","putLong","putFloat","putStringSet" -> { put[a!![0] as String]=a[1];proxy }
                "remove" -> { removed.add(a!![0] as String);proxy }
                "clear" -> error("Reset must never clear personal storage")
                "apply","commit" -> { removed.forEach{data.remove(it)};data.putAll(put);if(m.name=="commit"){commits++;true}else null }
                else -> null
            }
        } as SharedPreferences.Editor
    }
}

fun main() {
    val m=ResetMemory();val p=m.prefs
    val a="qfertyuiop/asdwghjkl/zxcvbnm"
    val b="poiuytrewq/lkjhgfdsa/mnbvcxz"
    fun select(mode: KbUiMode) { p.edit().putString(Prefs.UI_MODE,mode.id).apply() }
    fun key(mode: KbUiMode,k:String)=LayoutProfiles.key(mode,k)
    fun ok(s:String?)=check(s==null){s.orEmpty()}
    // Mutate every visible adjustment in each mode, and set legacy fallbacks.
    val changes=mapOf(Prefs.KEY_HEIGHT to 2,Prefs.ONE_HAND to 1,Prefs.CURSOR_NUB to false,
        Prefs.ADJ_HEIGHT to 144,Prefs.ADJ_GAP to 6,Prefs.ADJ_GAP_EXACT to true,
        Prefs.ADJ_LABEL to 125,Prefs.ADJ_BOTTOM to 24,Prefs.ADJ_STRIP to 58,
        Prefs.ADJ_TOOLBAR to false,Prefs.ADJ_POPUP_ON to false,Prefs.ADJ_POPUP to 140,
        Prefs.ADJ_BORDERS to true,Prefs.ADJ_NUB_SIZE to 145,Prefs.ADJ_NUB_ALPHA to 55,
        Prefs.ADJ_SPACE_WIDE to true,Prefs.ADJ_CURSOR_SPEED to 145,Prefs.NUB_SIDE to NubSide.RIGHT.id,
        Prefs.KEY_OVERRIDES to "q:1",Prefs.ROW_HEIGHTS to "top:120",
        Prefs.W10_REFERENCE_SIZE to 0,Prefs.NUMBER_ROW to false,Prefs.ARCHAEOLOGY_COMMA to true,
        Prefs.SPACEBAR_MODE to SpacebarMode.LANGUAGE.id,Prefs.BOTTOM_EMOJI_KEY to BottomEmojiKey.COMMA.id)
    for(mode in KbUiMode.values()) for((k,v) in changes) {m.data[key(mode,k)]=v;m.data[k]=v}
    select(KbUiMode.WP81)
    ok(Prefs.saveAndApplyCustomLayout(p,"My saved",a))
    ok(Prefs.editAndApplyCustomLayout(p,"My saved","Renamed",b))
    check(Prefs.activeCustomRows(p)==b && Prefs.activeCustomLayoutName(p)=="Renamed")
    check(Prefs.customLayoutPresets(p)==listOf(NamedCustomLayout("Renamed",b)))
    check(Prefs.editAndApplyCustomLayout(p,"Renamed","Colemak",a)!=null)
    select(KbUiMode.LUMIA);ok(Prefs.saveAndApplyCustomLayout(p,"Other",a))
    select(KbUiMode.WP81)
    val data=mapOf(Prefs.CLIP_HISTORY to "stored text",Prefs.CLIP_IMAGES to "stored image",
        Prefs.LEARNED to "learned",Prefs.learnedKey(KbLanguage.FR) to "fr learned",
        Prefs.CLIP_HISTORY_RESET_EPOCH to 4L,Prefs.LEARNED_RESET_EPOCH to 9L,
        Prefs.RECENT_EMOJI to "🐔",Prefs.UNICODE_RECENTS to "Ω",Prefs.CUSTOM_COLORS to "saved color",
        "unrelated_future_data" to "keep")
    m.data.putAll(data)
    m.data[Prefs.TOOLBAR_MASTER]=false
    val before=m.commits
    ok(Prefs.resetCurrentKeyboard(p))
    check(m.commits==before+1)
    check(Prefs.uiMode(p)==KbUiMode.WP81)
    check(Prefs.adjHeight(p)==Adjust.HEIGHT_DEF && Prefs.adjGap(p)==Adjust.GAP_DEF && !Prefs.adjGapExact(p))
    check(Prefs.adjLabel(p)==Adjust.LABEL_DEF && Prefs.adjBottom(p)==Adjust.BOTTOM_DEF)
    check(Prefs.adjStrip(p)==Adjust.STRIP_DEF && Prefs.adjToolbar(p))
    check(Prefs.numberRow(p) && Prefs.oneHand(p)==0 && Prefs.nubSide(p)==NubSide.LEFT)
    check(Prefs.keyOverrides(p).isEmpty() && Prefs.rowHeights(p).isEmpty())
    check(Prefs.activeCustomRows(p)==CustomLayoutCatalog.qwerty && Prefs.customLayoutPresets(p).single().name=="Renamed")
    check(!Prefs.toolbarMaster(p)) // shared choices excluded by this-profile action
    check(m.data[key(KbUiMode.LUMIA,Prefs.ADJ_STRIP)]==58)
    check(data.all{m.data[it.key]==it.value})
    m.data.putAll(mapOf(Prefs.STYLE to KbStyle.MODERN.id,Prefs.THEME to KbTheme.LIGHT.id,
        Prefs.ACCENT_CUSTOM to true,Prefs.GRADIENT_ACCENT to true,Prefs.TOOLBAR_ORDER to "TB_EDIT",
        Prefs.TOOLBAR_HIDDEN to "TB_VOICE",Prefs.TOOLBAR_EMOJI to false,Prefs.LONG_PRESS to 2,
        Prefs.AUTOCORRECT_MODE to AutocorrectMode.AUTOFIX.id,Prefs.RETURN_AFTER_PUNCT to true,
        Prefs.VOICE_GPU to true,Prefs.CLIP_HISTORY_ON to false,Prefs.LEARN to false,
        Prefs.languageSuggestionKey(KbLanguage.FR) to false,Prefs.LANGUAGE_ACTIVE to "fr",
        Prefs.LANGUAGES_ENABLED to "en,fr"))
    // Imported active row not previously named is preserved before reset.
    m.data[key(KbUiMode.WP75,Prefs.CUSTOM_LETTERS)]=a
    val beforeAll=m.commits
    ok(Prefs.resetAllKeyboardSettings(p))
    check(m.commits==beforeAll+1)
    check(Prefs.uiMode(p)==KbUiMode.LUMIA && Prefs.style(p)==KbStyle.WP && Prefs.theme(p)==KbTheme.BLUE)
    check(Prefs.toolbarMaster(p) && Prefs.toolbarEmoji(p) && Prefs.autocorrectMode(p)==AutocorrectMode.SUGGEST)
    check(!p.getBoolean(Prefs.VOICE_GPU,false) && Prefs.activeLanguage(p)==KbLanguage.EN)
    check(Prefs.suggestionsForLanguage(p,KbLanguage.FR) && Prefs.clipHistoryOn(p) && Prefs.learn(p))
    check(Prefs.longPressDelayMs(p)==350L && !Prefs.gradientAccent(p))
    check(data.all{m.data[it.key]==it.value})
    for(mode in KbUiMode.values()) {
        select(mode)
        check(Prefs.adjHeight(p)==Adjust.HEIGHT_DEF && Prefs.adjStrip(p)==Adjust.STRIP_DEF && Prefs.adjToolbar(p))
        check(Prefs.adjBottom(p)==Adjust.BOTTOM_DEF && Prefs.adjLabel(p)==Adjust.LABEL_DEF && !Prefs.adjGapExact(p))
        check(Prefs.activeCustomRows(p)==CustomLayoutCatalog.qwerty && Prefs.numberRow(p))
        check(changes.keys.none{m.data.containsKey(key(mode,it))})
    }
    select(KbUiMode.WP81);check(Prefs.customLayoutPresets(p).single().rows==b)
    select(KbUiMode.LUMIA);check(Prefs.customLayoutPresets(p).single().rows==a)
    select(KbUiMode.WP75);check(Prefs.customLayoutPresets(p).single().rows==a)
    check(Prefs.resetAllKeyboardSettings(p)==null) // idempotent defaults
    check(data.all{m.data[it.key]==it.value})
    val draft=CustomLayoutDraft(CustomLayoutCatalog.qwerty)
    check(draft.tap(0,1)&&draft.tap(1,3)&&draft.encoded==a)
    check(draft.tap(0,1)&&draft.tap(0,1)&&draft.selected==null)
    check(!draft.tap(4,0) && !draft.load("invalid"))
    check(draft.load(CustomLayoutCatalog.colemak))
    check(draft.tap(0,9)&&!draft.tap(2,0))
    check(draft.encoded==CustomLayoutCatalog.colemak)
    check(draft.tap(0,8)&&CustomLetters.valid(draft.encoded))
    println("PASS current/all defaults, legacy fallback removal, every mode, one transaction, saved data preservation, edit/rename and visual swap")
}
