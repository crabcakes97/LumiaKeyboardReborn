package com.cronch.wpkeyboard

import android.content.SharedPreferences
import java.lang.reflect.Proxy

/** JVM fixture for the preference-key wiring; no Android hardware or file I/O. */
private class MemoryPreferences {
    private val values = mutableMapOf<String, Any?>()
    val prefs: SharedPreferences
        get() = Proxy.newProxyInstance(SharedPreferences::class.java.classLoader, arrayOf(SharedPreferences::class.java)) { _, m, a ->
            val key = a?.firstOrNull() as? String
            when (m.name) {
                "contains" -> values.containsKey(key)
                "getAll" -> values.toMap()
                "getInt", "getBoolean", "getString", "getLong", "getFloat", "getStringSet" -> values[key] ?: a?.get(1)
                "edit" -> editor()
                else -> null
            }
        } as SharedPreferences
    private fun editor(): SharedPreferences.Editor {
        val updates = mutableMapOf<String, Any?>()
        val removed = mutableSetOf<String>()
        return Proxy.newProxyInstance(SharedPreferences.Editor::class.java.classLoader, arrayOf(SharedPreferences.Editor::class.java)) { proxy, m, a ->
            when (m.name) {
                "putInt", "putString", "putBoolean", "putLong", "putFloat", "putStringSet" -> { updates[a!![0] as String] = a[1]; proxy }
                "remove" -> { removed.add(a!![0] as String); proxy }
                "clear" -> { removed.addAll(values.keys); proxy }
                "apply", "commit" -> { removed.forEach { values.remove(it) }; values.putAll(updates); if (m.name == "commit") true else null }
                else -> null
            }
        } as SharedPreferences.Editor
    }
}

fun main() {
    val p = MemoryPreferences().prefs
    kotlin.check(Prefs.suggestionsForLanguage(p,KbLanguage.EN) && Prefs.suggestionsForLanguage(p,KbLanguage.FR))
    p.edit().putBoolean(Prefs.languageSuggestionKey(KbLanguage.FR),false).apply()
    kotlin.check(Prefs.suggestionsForLanguage(p,KbLanguage.EN) && !Prefs.suggestionsForLanguage(p,KbLanguage.FR))
    p.edit().putBoolean(Prefs.SUGGESTIONS,false).apply()
    kotlin.check(!Prefs.suggestionsForLanguage(p,KbLanguage.EN) && !Prefs.suggestionsForLanguage(p,KbLanguage.FR))
    p.edit().putBoolean(Prefs.SUGGESTIONS,true).apply()
    kotlin.check(Prefs.suggestionsForLanguage(p,KbLanguage.EN) && !Prefs.suggestionsForLanguage(p,KbLanguage.FR))
    p.edit().remove(Prefs.languageSuggestionKey(KbLanguage.FR)).remove(Prefs.SUGGESTIONS).apply()
    println("PASS: per-writing-language suggestion choice safely inherits global master")
    // Independent dedicated-comma settings for every mode and each style.
    for (mode in KbUiMode.values()) for (style in KbStyle.values()) {
        p.edit().putString(Prefs.UI_MODE,mode.id).putString(Prefs.STYLE,style.id).apply()
        kotlin.check(Prefs.commaChoice(p)==CommaKeyChoice.AUTO)
        Prefs.setCommaChoice(p,if (style==KbStyle.MODERN) CommaKeyChoice.HIDE else CommaKeyChoice.SHOW)
    }
    for (mode in KbUiMode.values()) for (style in KbStyle.values()) {
        p.edit().putString(Prefs.UI_MODE,mode.id).putString(Prefs.STYLE,style.id).apply()
        kotlin.check(Prefs.commaChoice(p)==if (style==KbStyle.MODERN) CommaKeyChoice.HIDE else CommaKeyChoice.SHOW)
    }
    p.edit().remove(Prefs.STYLE).remove(Prefs.UI_MODE).apply()
    println("PASS: 33 independent mode/style dedicated comma choices")

    p.edit().putString(Prefs.UI_MODE,KbUiMode.W10M1511.id).putString(Prefs.STYLE,KbStyle.WP.id).apply()
    kotlin.check(Prefs.emoticonSwitchBack(p))
    p.edit().putBoolean(Prefs.EMOTICON_SWITCH_BACK,false).apply()
    kotlin.check(!Prefs.emoticonSwitchBack(p))
    p.edit().remove(Prefs.EMOTICON_SWITCH_BACK).putString(Prefs.UI_MODE,KbUiMode.LUMIA.id).apply()
    kotlin.check(!Prefs.emoticonSwitchBack(p))
    p.edit().remove(Prefs.UI_MODE).remove(Prefs.STYLE).apply()
    println("PASS: documented 1511 vs later emoticon default, explicit user choice wins")
    // Independent persisted W10 lift never changes the standard padding or another era.
    val q = MemoryPreferences().prefs
    q.edit().putString(Prefs.UI_MODE, KbUiMode.LUMIA.id).apply()
    q.edit().putInt(Prefs.layoutWriteKey(q, Prefs.W10_FLOAT_LIFT), 350)
        .putInt(Prefs.layoutWriteKey(q, Prefs.ADJ_BOTTOM), 12).apply()
    kotlin.check(Prefs.w10FloatLift(q)==350 && Prefs.adjBottom(q)==12)
    q.edit().putString(Prefs.UI_MODE, KbUiMode.W10M1511.id).apply()
    kotlin.check(Prefs.w10FloatLift(q)==0)
    q.edit().putInt(Prefs.layoutWriteKey(q, Prefs.W10_FLOAT_LIFT), 200).apply()
    Prefs.resetAdjustments(q)
    kotlin.check(Prefs.w10FloatLift(q)==0)
    q.edit().putString(Prefs.UI_MODE, KbUiMode.LUMIA.id).apply()
    kotlin.check(Prefs.w10FloatLift(q)==350)
    Prefs.resetAdjustments(q)
    q.edit().remove(Prefs.UI_MODE).apply()
    println("PASS: W10 float placement is independently saved and reset")


    // Existing sound preference IDs must continue to win after a mode change.
    p.edit().putString(Prefs.UI_MODE, KbUiMode.WP78.id).apply()
    kotlin.check(!p.contains(Prefs.SOUND_PACK) && Prefs.soundPack(p)==SoundPack.WP78_WARM &&
        soundPackPreferenceId(Prefs.soundPackChoiceIndex(p)) == SoundPack.WP78_WARM.id)
    p.edit().putString(Prefs.UI_MODE, KbUiMode.LUMIA.id).apply()
    kotlin.check(Prefs.soundPack(p)==SoundPack.WP78_WARM)
    p.edit().putString(Prefs.SOUND_PACK, SoundPack.SOFT.id).apply()
    kotlin.check(Prefs.soundPack(p)==SoundPack.SOFT &&
        soundPackPreferenceId(Prefs.soundPackChoiceIndex(p))==SoundPack.SOFT.id)
    p.edit().putString(Prefs.SOUND_PACK, SoundPack.NONE.id)
        .putString(Prefs.UI_MODE, KbUiMode.WP81.id).apply()
    kotlin.check(Prefs.soundPack(p)==SoundPack.NONE && !keySoundAudible(true, Prefs.soundPack(p), 100))
    p.edit().putString(Prefs.SOUND_PACK, ERA_AUTO_SOUND_ID).apply()
    kotlin.check(Prefs.soundPack(p)==SoundPack.WP78_WARM && Prefs.soundPackChoiceIndex(p)==0)
    p.edit().putString(Prefs.UI_MODE, KbUiMode.WIN8.id).apply()
    kotlin.check(Prefs.soundPack(p)==SoundPack.SOFT)
    p.edit().putString(Prefs.UI_MODE, KbUiMode.WP78.id).apply()
    kotlin.check(Prefs.soundPack(p)==SoundPack.WP78_WARM)
    p.edit().remove(Prefs.UI_MODE).remove(Prefs.SOUND_PACK).apply()
    println("PASS: era automatic warm sound routing and preserved explicit Soft/None preferences")

    kotlin.check(Prefs.clipPhotoGrid(p))
    p.edit().putBoolean(Prefs.CLIP_PHOTO_GRID,false).apply()
    kotlin.check(!Prefs.clipPhotoGrid(p))
    Prefs.resetClipHistory(p)
    kotlin.check(!Prefs.clipPhotoGrid(p))
    p.edit().remove(Prefs.CLIP_PHOTO_GRID).apply()
    kotlin.check(Prefs.clipPhotoGrid(p))
    println("PASS: photo grid default, list selection persistence, clear retains selection")
    kotlin.check(Prefs.toolbarMaster(p) && !Prefs.toolbarConfig(p).customized)
    p.edit().putBoolean(Prefs.TOOLBAR_EMOJI, false).apply()
    kotlin.check("TB_EMOJI" in Prefs.toolbarConfig(p).hidden)
    val changed = Prefs.toolbarConfig(p).toggle("TB_COPY").move("TB_GALLERY", -5)
    Prefs.saveToolbarConfig(p, changed)
    kotlin.check(Prefs.toolbarConfig(p) == changed)
    p.edit().putBoolean(Prefs.TOOLBAR_MASTER, false).apply()
    kotlin.check(!Prefs.toolbarMaster(p) && Prefs.toolbarConfig(p) == changed)
    Prefs.resetToolbarConfig(p)
    kotlin.check(!Prefs.toolbarMaster(p) && Prefs.toolbarConfig(p) == ToolbarConfig.defaults())
    p.edit().remove(Prefs.TOOLBAR_MASTER).apply()
    println("PASS: shortcut legacy migration, show/hide/order persistence, independent master switch and shortcut reset")
    fun select(mode: KbUiMode) { p.edit().putString(Prefs.UI_MODE, mode.id).apply() }
    p.edit().putInt(Prefs.ADJ_GAP, 3).apply()
    select(KbUiMode.WP81)
    kotlin.check(Prefs.adjGap(p) == 3)
    p.edit().putInt(Prefs.layoutWriteKey(p, Prefs.ADJ_GAP), 4).apply()
    Prefs.setCustomLetters(p, CustomLetters.colemakRows.joinToString("/"))
    Prefs.setKeyOverride(p, "a", KeyOverride(widthPct = 120))
    Prefs.setRowHeight(p, "home", 110)
    select(KbUiMode.LUMIA)
    kotlin.check(Prefs.adjGap(p) == 3 && Prefs.customLetters(p) == null &&
        Prefs.keyOverrides(p).isEmpty() && Prefs.rowHeights(p).isEmpty())
    p.edit().putInt(Prefs.layoutWriteKey(p, Prefs.ADJ_GAP), 6).apply()
    Prefs.setRowHeight(p, "home", 90)
    Prefs.resetAdjustments(p)
    kotlin.check(Prefs.adjGap(p) == Adjust.GAP_DEF && Prefs.rowHeights(p).isEmpty())
    select(KbUiMode.WP81)
    kotlin.check(Prefs.adjGap(p) == 4 && Prefs.customLetters(p)?.encoded == CustomLetters.colemakRows.joinToString("/") &&
        Prefs.keyOverrides(p)["a"]?.widthPct == 120 && Prefs.rowHeights(p)["home"] == 110)
    kotlin.check(Prefs.correctionAdjacency(p, KbLanguage.EN)('w','f'))
    kotlin.check(!Prefs.correctionAdjacency(p, KbLanguage.FR)('w','f'))
    select(KbUiMode.W10M1511)
    kotlin.check(Prefs.customLetters(p) == null && Prefs.adjGap(p) == 3)
    // Reset physical Adjust values in one mode; named rows/key choices survive.
    Prefs.setCustomLetters(p, CustomLetters.colemakRows.joinToString("/"))
    Prefs.setBottomEmojiKey(p, BottomEmojiKey.COMMA)
    p.edit().putBoolean(Prefs.TOOLBAR_EMOJI,false)
        .putBoolean(Prefs.layoutWriteKey(p,Prefs.ADJ_GAP_EXACT),true)
        .putInt(Prefs.layoutWriteKey(p,Prefs.ADJ_GAP),8)
        .putInt(Prefs.layoutWriteKey(p,Prefs.KEY_HEIGHT),2)
        .putInt(Prefs.layoutWriteKey(p,Prefs.ONE_HAND),2)
        .putBoolean(Prefs.layoutWriteKey(p,Prefs.CURSOR_NUB),false).apply()
    Prefs.setW10ReferenceSize(p,0)
    Prefs.resetAdjustments(p)
    kotlin.check(!Prefs.adjGapExact(p) && Prefs.adjGap(p)==Adjust.GAP_DEF &&
        Prefs.w10ReferenceSize(p)==2 && Prefs.oneHand(p)==0 && Prefs.cursorNub(p))
    kotlin.check(Prefs.customLetters(p)?.encoded==CustomLetters.colemakRows.joinToString("/") &&
        Prefs.bottomEmojiKey(p)==BottomEmojiKey.COMMA && !Prefs.toolbarEmoji(p))
    select(KbUiMode.WP81)
    kotlin.check(Prefs.adjGap(p)==4 && Prefs.keyOverrides(p)["a"]?.widthPct==120)
    println("PASS: reset reference spacing, size, physical settings; other era and letter/emoji choices preserved")
    p.edit().putString(Prefs.CLIP_HISTORY,"synthetic-not-secret")
        .putString(Prefs.CLIP_IMAGES,"synthetic-image").apply()
    val oldClipEpoch = Prefs.clipHistoryResetEpoch(p)
    val staleTicket = ClipHistoryWriteQueue.generation.incrementAndGet()
    Prefs.resetClipHistory(p)
    kotlin.check(Prefs.clipHistoryResetEpoch(p)==oldClipEpoch+1L &&
        !p.contains(Prefs.CLIP_HISTORY) && !p.contains(Prefs.CLIP_IMAGES))
    kotlin.check(!Prefs.writeClipHistoryIfCurrent(p, staleTicket, oldClipEpoch, "stale"))
    kotlin.check(!Prefs.writeClipImagesIfCurrent(p, oldClipEpoch, "stale-image"))
    kotlin.check(!p.contains(Prefs.CLIP_HISTORY) && !p.contains(Prefs.CLIP_IMAGES))
    val newestTicket = ClipHistoryWriteQueue.generation.incrementAndGet()
    kotlin.check(Prefs.writeClipHistoryIfCurrent(p,newestTicket,Prefs.clipHistoryResetEpoch(p),"new"))
    kotlin.check(p.getString(Prefs.CLIP_HISTORY,null)=="new")
    Prefs.resetClipHistory(p)
    kotlin.check(!p.contains(Prefs.CLIP_HISTORY))
    println("PASS: clipboard history clear invalidates both persisted stores")
    p.edit().putBoolean(Prefs.CRONCH_MODE, true).apply()
    Prefs.setTheme(p, KbTheme.DARK)
    Prefs.setAccent(p, 0xFFAA00FF.toInt())
    kotlin.check(Prefs.accent(p) == 0xFFAA00FF.toInt())
    // Kyle's actual .22 video: purple on WP Dark -> Strawberry Coquette.
    Prefs.setTheme(p, KbTheme.STRAWBERRY)
    kotlin.check(Prefs.theme(p) == KbTheme.STRAWBERRY && !Prefs.accentIsCustom(p))
    kotlin.check(Prefs.accent(p) == themePaletteAccent(KbTheme.STRAWBERRY))
    Prefs.setGradientPair(p, 4)
    kotlin.check(Prefs.gradientAccent(p) && Prefs.gradientPair(p) == Accents.gradientPairs[4].second)
    Prefs.useThemeAccent(p)
    kotlin.check(Prefs.gradientAccent(p) && Prefs.gradientIndex(p) == -1 &&
        Prefs.gradientPair(p) == themeGradientPair(KbTheme.STRAWBERRY))
    Prefs.setAccent(p, 0xFFAA00FF.toInt())
    kotlin.check(!Prefs.gradientAccent(p) && Prefs.accent(p) == 0xFFAA00FF.toInt())
    Prefs.setTheme(p, KbTheme.KITTY)
    kotlin.check(Prefs.accent(p) == themePaletteAccent(KbTheme.KITTY))
    Prefs.setTheme(p, KbTheme.DARK)
    Prefs.setTheme(p, KbTheme.STRAWBERRY)
    kotlin.check(Prefs.setCronchMode(p, false) == KbTheme.DARK && !Prefs.cronchMode(p))
    kotlin.check(Prefs.theme(p) == KbTheme.DARK && KbTheme.STRAWBERRY !in themesForMode(Prefs.cronchMode(p), true))
    select(KbUiMode.WP81)
    kotlin.check(!Prefs.cronchMode(p) && Prefs.layoutReadKey(p, Prefs.CRONCH_MODE) == Prefs.CRONCH_MODE)
    kotlin.check(Prefs.setCronchMode(p, true) == null && Prefs.theme(p) == KbTheme.DARK)
    kotlin.check(KbTheme.STRAWBERRY in themesForMode(Prefs.cronchMode(p), true))
    println("PASS: CRONCH global toggle, fallback, and theme list restoration")
    val wordsEn = LearnedWords().apply { addNow("cronchpolis") }
    val wordsFr = LearnedWords().apply { addNow("francophile") }
    p.edit().putString(Prefs.learnedKey(KbLanguage.EN), wordsEn.encode())
        .putString(Prefs.learnedKey(KbLanguage.FR), wordsFr.encode()).apply()
    Prefs.setLanguages(p,listOf(KbLanguage.EN,KbLanguage.FR),KbLanguage.FR)
    kotlin.check(Prefs.activeLanguage(p)==KbLanguage.FR)
    val activeLearned = Prefs.learnedWords(p, Prefs.activeLanguage(p))
    kotlin.check("francophile" in activeLearned.learned() && "cronchpolis" !in activeLearned.learned())
    activeLearned.addNow("fleuriste")
    p.edit().putString(Prefs.learnedKey(Prefs.activeLanguage(p)), activeLearned.encode()).apply()
    Prefs.setLanguages(p,listOf(KbLanguage.EN,KbLanguage.FR),KbLanguage.EN)
    kotlin.check("cronchpolis" in Prefs.learnedWords(p, Prefs.activeLanguage(p)).learned() &&
        "fleuriste" !in Prefs.learnedWords(p, Prefs.activeLanguage(p)).learned())
    val uriType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
    val pinType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
    kotlin.check(classifyEditorInput(uriType).uriOrEmail && !classifyEditorInput(uriType).password)
    kotlin.check(classifyEditorInput(pinType).password && !classifyEditorInput(pinType).uriOrEmail)
    println("PASS: active language preference and per-language learned store isolation; platform InputType constants")
    println("PASS: video-reproduced theme switching, gradient matching and manual overrides")
    println("PASS: independent profile adjustment, migration fallback, reset, letter layout, and language-specific correction wiring")
}
