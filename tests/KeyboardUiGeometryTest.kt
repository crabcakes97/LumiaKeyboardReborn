package com.cronch.wpkeyboard

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import kotlin.math.abs

/** Uses exact production layout and fit helpers, not screenshots or a simulated Android UI. */
private class UiPrefs {
    private val data = mutableMapOf<String, Any?>()
    val prefs = Proxy.newProxyInstance(SharedPreferences::class.java.classLoader,
        arrayOf(SharedPreferences::class.java)) { _, method, args ->
        val key = args?.firstOrNull() as? String
        when (method.name) {
            "contains" -> data.containsKey(key)
            "getString", "getBoolean" -> data[key] ?: args!![1]
            "edit" -> {
                val updates = mutableMapOf<String, Any?>()
                Proxy.newProxyInstance(SharedPreferences.Editor::class.java.classLoader,
                    arrayOf(SharedPreferences.Editor::class.java)) { proxy, m, a ->
                    when (m.name) {
                        "putString", "putBoolean" -> { updates[a!![0] as String] = a[1]; proxy }
                        "apply" -> { data.putAll(updates); null }
                        else -> error("Unexpected Editor method " + m.name)
                    }
                }
            }
            else -> error("Unexpected SharedPreferences method " + method.name)
        }
    } as SharedPreferences
}

fun main() {
    var checks = 0
    fun verify(condition: Boolean) { check(condition); checks++ }

    // Same visible action list drives drawing, hit zones and suggestion boundaries.
    val flat = toolbarStripLayout(400f, ToolbarStripKind.FLAT, true, true, false)
    verify(flat.right == listOf("TB_EMOJI", "TB_CLIPBOARD", "TB_EDIT") && flat.buttonDp == 32f)
    val circles = toolbarStripLayout(400f, ToolbarStripKind.CIRCLES, true, true, false)
    verify(circles.right == listOf("TB_COPY", "TB_PASTE", "TB_EMOJI", "TB_CLIPBOARD", "TB_EDIT", "TB_ELLIPSIS"))
    val modern = toolbarStripLayout(400f, ToolbarStripKind.MODERN, true, true, false)
    verify(modern.right == listOf("TB_EMOJI", "TB_CLIPBOARD", "TB_EDIT", "TB_ELLIPSIS"))
    for (kind in ToolbarStripKind.values()) for (width in listOf(48f, 120f, 180f, 240f, 320f, 400f, 800f))
        for (mic in listOf(false, true)) for (emoji in listOf(false, true)) {
            val layout = toolbarStripLayout(width, kind, mic, emoji, flatNeedsOverflow = !emoji)
            verify(layout.right.distinct().size == layout.right.size)
            verify(("TB_EMOJI" in layout.right) == emoji)
            verify(emoji || "TB_ELLIPSIS" in layout.right)
            verify(layout.buttonDp > 0f)
            val left = if (mic) layout.buttonDp else 0f
            val right = width - layout.right.size * layout.buttonDp
            verify(right >= left && right - left >= minOf(72f, width * 0.4f) - 0.001f)
            // Each right-button center lies in its own contiguous slot and never in suggestions.
            layout.right.forEachIndexed { i, action ->
                val x = right + (i + 0.5f) * layout.buttonDp
                val hit = layout.right[((x - right) / layout.buttonDp).toInt()]
                verify(hit == action && x > right && x < width)
            }
        }
    verify(toolbarStripLayout(400f, ToolbarStripKind.CIRCLES, true, false, true).right ==
        circles.right.filterNot { it == "TB_EMOJI" })
    verify(toolbarStripLayout(400f, ToolbarStripKind.MODERN, true, false, true).right ==
        modern.right.filterNot { it == "TB_EMOJI" })

    // No invented slot or replacement of ENG/.com: preserve all other keys and row sum.
    for (mode in KbUiMode.values()) for (multi in listOf(true, false)) for (email in listOf(true, false))
        for (lang in KbLanguage.values()) {
            val rows = when {
                mode == KbUiMode.PC -> Layouts.pcRows(lang)
                Archaeology.active(mode, KbStyle.WP) -> Archaeology.alpha(lang, mode, multi, email, true)
                else -> Layouts.alphaFor(lang, false, email)
            }
            for (choice in BottomEmojiKey.values()) {
                val changed = if (mode == KbUiMode.PC) rows else replaceBottomEmojiKey(rows, choice, lang.keyLabel)
                val originalBottom = rows.last()
                val bottom = changed.last()
                verify(changed.dropLast(1) == rows.dropLast(1) && bottom.size == originalBottom.size)
                verify(bottom.sumOf { it.weight.toDouble() } == originalBottom.sumOf { it.weight.toDouble() })
                if (mode == KbUiMode.PC || choice == BottomEmojiKey.EMOJI ||
                    originalBottom.count { it.code == Layouts.EMOJI } != 1) verify(changed == rows)
                else {
                    verify(bottom.count { it.code == Layouts.BOTTOM_EMOJI_SLOT } == 1)
                    originalBottom.forEachIndexed { i, key ->
                        if (key.code != Layouts.EMOJI) verify(key == bottom[i])
                        else verify(bottom[i].weight == key.weight && bottom[i].code == Layouts.BOTTOM_EMOJI_SLOT)
                    }
                }
            }
        }

    // Global display option independent of per-mode replacement and emoji suggestions preference.
    val p = UiPrefs().prefs
    verify(Prefs.toolbarEmoji(p)); verify(Prefs.emojiSuggestions(p))
    p.edit().putBoolean(Prefs.TOOLBAR_EMOJI, false).apply()
    verify(!Prefs.toolbarEmoji(p) && Prefs.emojiSuggestions(p))
    p.edit().putString(Prefs.UI_MODE, KbUiMode.WP81.id).apply()
    verify(Prefs.bottomEmojiKey(p) == BottomEmojiKey.EMOJI)
    Prefs.setBottomEmojiKey(p, BottomEmojiKey.COMMA)
    p.edit().putString(Prefs.UI_MODE, KbUiMode.LUMIA.id).apply()
    verify(Prefs.bottomEmojiKey(p) == BottomEmojiKey.EMOJI)
    Prefs.setBottomEmojiKey(p, BottomEmojiKey.LANGUAGE)
    p.edit().putString(Prefs.UI_MODE, KbUiMode.WP81.id).apply()
    verify(Prefs.bottomEmojiKey(p) == BottomEmojiKey.COMMA && !Prefs.toolbarEmoji(p))
    p.edit().putString(Prefs.UI_MODE, KbUiMode.LUMIA.id).apply()
    verify(Prefs.bottomEmojiKey(p) == BottomEmojiKey.LANGUAGE)
    verify(BottomEmojiKey.fromId("unknown-future-value") == BottomEmojiKey.EMOJI)

    // Fit full bottom row and inverse-map its center: child uses natural local H.
    for (sizes in listOf(listOf(1080,1600,980,960), listOf(2160,900,1200,640),
        listOf(720,480,650,700), listOf(320,1000,120,100), listOf(1100,900,1100,280))) {
        val (w,h,aw,ah) = sizes
        val fit = keyboardPreviewFit(w,h,aw,ah)
        verify(fit.scale in 0f..1f && fit.width <= aw && fit.height <= ah)
        verify(w * fit.scale <= fit.width + 0.001f && h * fit.scale <= fit.height + 0.001f)
        val x = w * 0.55f; val y = h * 0.96f
        val offset = (aw-fit.width)/2f
        val actualX = offset + x*fit.scale; val actualY = y*fit.scale
        verify(actualY < fit.height && actualX < aw)
        val hit = previewHit(actualX, actualY, fit.scale, offset, 0f)
        verify(abs(hit.first-x) < 0.001f && abs(hit.second-y) < 0.001f)
    }
    verify(keyboardPreviewFit(400, 500, 400, 1000).scale == 1f)
    verify(keyboardPreviewFit(0, 0, 0, 0).height == 0)
    println("PASS: $checks geometry, toolbar visibility, bottom-slot and preview assertions")
}
