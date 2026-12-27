package com.cronch.wpkeyboard

import android.content.SharedPreferences
import java.lang.reflect.Proxy

/** Real Prefs entrypoints backed by a host SharedPreferences transaction fixture.
 * This verifies persistence semantics and actual key/gesture geometry, not Android touch rendering. */
private class LayoutMemoryPrefs {
    private val values = mutableMapOf<String, Any?>()
    val transactions = mutableListOf<Set<String>>()
    val prefs: SharedPreferences get() = Proxy.newProxyInstance(
        SharedPreferences::class.java.classLoader, arrayOf(SharedPreferences::class.java)
    ) { _, method, arguments ->
        val key = arguments?.firstOrNull() as? String
        when (method.name) {
            "contains" -> values.containsKey(key)
            "getAll" -> values.toMap()
            "getInt", "getBoolean", "getString", "getLong", "getFloat", "getStringSet" -> values[key] ?: arguments?.get(1)
            "edit" -> editor()
            else -> null
        }
    } as SharedPreferences
    private fun editor(): SharedPreferences.Editor {
        val updates = mutableMapOf<String, Any?>()
        val removed = mutableSetOf<String>()
        return Proxy.newProxyInstance(SharedPreferences.Editor::class.java.classLoader,
            arrayOf(SharedPreferences.Editor::class.java)) { proxy, method, args ->
            when (method.name) {
                "putString", "putInt", "putBoolean", "putLong", "putFloat", "putStringSet" -> {
                    updates[args!![0] as String] = args[1]; proxy
                }
                "remove" -> { removed.add(args!![0] as String); proxy }
                "clear" -> { removed.addAll(values.keys); proxy }
                "apply", "commit" -> {
                    removed.forEach { values.remove(it) }; values.putAll(updates)
                    transactions.add(updates.keys.toSet())
                    if (method.name == "commit") true else null
                }
                else -> null
            }
        } as SharedPreferences.Editor
    }
}

fun main() {
    val memory = LayoutMemoryPrefs()
    val p = memory.prefs
    fun select(mode: KbUiMode) { p.edit().putString(Prefs.UI_MODE, mode.id).apply() }
    fun success(error: String?) { check(error == null) { error ?: "unexpected error" } }
    val customA = "qfertyuiop/asdwghjkl/zxcvbnm"
    val customB = "poiuytrewq/lkjhgfdsa/mnbvcxz"
    val manual = " q F e r t y u i o p / a s d W g h j k l / z x c v b n m "
    check(CustomLetters.canonical(manual) == customA)
    check(CustomLetters.validationError("qqertyuiop/asdfghjkl/zxcvbnm")?.contains("Missing: W") == true)
    check(CustomLetters.validationError("qqertyuiop/asdfghjkl/zxcvbnm")?.contains("Repeated: Q") == true)
    check(CustomLetters.validationError("qwertyuiop/asdfghjkl/zxcvbn!")?.contains("only English") == true)
    check(CustomLetters.validationError("qwertyuiop/asdfghjkl/zxcvbn")?.contains("Bottom") == true)
    select(KbUiMode.WP81)
    success(Prefs.saveAndApplyCustomLayout(p, "My custom", manual))
    check(memory.transactions.last() == setOf(Prefs.layoutWriteKey(p, Prefs.CUSTOM_LETTERS),
        Prefs.layoutWriteKey(p, Prefs.CUSTOM_LAYOUT_CATALOG)))
    check(Prefs.customLayoutPresets(p) == listOf(NamedCustomLayout("My custom", customA)))
    check(Prefs.activeCustomLayoutName(p) == "My custom")
    check(Prefs.customLetters(memory.prefs)?.encoded == customA) // reopen prefs view
    val actual = Prefs.customLetters(p)!!.apply(Archaeology.alpha(KbLanguage.EN, KbUiMode.WP81, false, false, false))
    check(actual[0].map { it.code }.joinToString("") == customA.substringBefore('/'))
    check(actual[1].map { it.code }.joinToString("") == "asdwghjkl")
    check(actual[2].first().code == Layouts.SHIFT && actual[2].last().code == Layouts.BACK)
    check(swipeKeyCenters(KbLanguage.EN, Prefs.customLetters(p))['f'] == swipeKeyCenters(KbLanguage.EN)['w'])
    check(Prefs.correctionAdjacency(p, KbLanguage.EN)('q', 'f'))
    check(Prefs.saveAndApplyCustomLayout(p, "my CUSTOM", customB)?.contains("already exists") == true)
    check(Prefs.saveAndApplyCustomLayout(p, "Duplicate", customA)?.contains("already saved") == true)
    check(Prefs.saveAndApplyCustomLayout(p, "Colemak", customB) != null)
    check(Prefs.activeCustomRows(p) == customA)
    success(Prefs.saveAndApplyCustomLayout(p, "Reverse", customB))
    check(Prefs.activeCustomLayoutName(p) == "Reverse" && Prefs.activeCustomRows(p) == customB)
    success(Prefs.applySavedCustomLayout(p, "My custom"))
    check(Prefs.activeCustomRows(p) == customA)
    success(Prefs.deleteSavedCustomLayout(p, "Reverse"))
    check(Prefs.activeCustomRows(p) == customA)
    check(Prefs.customLayoutPresets(p).map { it.name } == listOf("My custom"))
    // Physical size resets do not change letter layouts.
    Prefs.resetAdjustments(p)
    check(Prefs.activeCustomRows(p) == customA && Prefs.activeCustomLayoutName(p) == "My custom")
    select(KbUiMode.LUMIA)
    check(Prefs.customLayoutPresets(p).isEmpty() && Prefs.activeCustomLayoutName(p) == "QWERTY")
    success(Prefs.saveAndApplyCustomLayout(p, "My custom", customB))
    select(KbUiMode.WP81)
    check(Prefs.activeCustomRows(p) == customA)
    success(Prefs.deleteSavedCustomLayout(p, "My custom"))
    check(Prefs.activeCustomLayoutName(p) == "QWERTY" && Prefs.customLetters(p) == null)
    check(Prefs.customLayoutPresets(p).isEmpty())
    check(Prefs.deleteSavedCustomLayout(p, "QWERTY") != null)
    check(Prefs.deleteSavedCustomLayout(p, "Colemak") != null)
    select(KbUiMode.LUMIA)
    check(Prefs.activeCustomRows(p) == customB && Prefs.customLayoutPresets(p).size == 1)
    success(Prefs.applySavedCustomLayout(p, "Colemak"))
    check(Prefs.activeCustomRows(p) == CustomLayoutCatalog.colemak && Prefs.customLayoutPresets(p).size == 1)
    success(Prefs.applySavedCustomLayout(p, "QWERTY"))
    success(Prefs.applySavedCustomLayout(p, "My custom"))
    // Pre-.23 manual rows saved in the existing scoped key automatically migrate.
    select(KbUiMode.WP80)
    Prefs.setCustomLetters(p, customA)
    check(Prefs.customLayoutPresets(p) == listOf(NamedCustomLayout("Imported layout", customA)))
    check(Prefs.customLayoutPresets(p).size == 1)
    check(Prefs.activeCustomLayoutName(p) == "Imported layout")
    success(Prefs.saveAndApplyCustomLayout(p, "", CustomLayoutCatalog.colemak))
    check(Prefs.activeCustomLayoutName(p) == "Colemak" && Prefs.customLayoutPresets(p).size == 1)
    success(Prefs.applySavedCustomLayout(p, "Imported layout"))
    check(Prefs.activeCustomRows(p) == customA)
    // Corrupted catalog: ignore malformed lines and duplicate names and built-ins.
    check(CustomLayoutCatalog.decode("bad\nOne\t$customA\none\t$customB\nColemak\t$customB\nBuilt in\t${CustomLayoutCatalog.qwerty}") == listOf(NamedCustomLayout("One", customA)))
    println("PASS: manual custom rows, visible validation, atomic save/apply, geometry, built-ins, duplicate rejection, mode isolation, migration, physical reset, select and delete")
}
