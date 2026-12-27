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
    println("PASS: independent profile adjustment, migration fallback, reset, letter layout, and language-specific correction wiring")
}
