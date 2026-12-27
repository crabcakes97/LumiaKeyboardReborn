package com.cronch.wpkeyboard

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Size
import android.view.View
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.LinearLayout
import android.widget.inline.InlinePresentationSpec
import androidx.autofill.inline.UiVersions
import androidx.autofill.inline.common.ImageViewStyle
import androidx.autofill.inline.common.TextViewStyle
import androidx.autofill.inline.common.ViewStyle
import androidx.autofill.inline.v1.InlineSuggestionUi

/**
 * Inline Suggestions autofill (Android 11+, Modern Edition only;
 * build.sh swaps in a stub for Legacy so no modern API or AndroidX
 * class is referenced there).
 *
 * The provider is whatever Kyle chose in Android settings (Google
 * Password Manager or another). The keyboard never chooses or
 * changes the provider and never reads credential values: the
 * provider renders its own suggestion views, tap fills through the
 * provider, long-press shows provider attribution.
 */
object InlineAutofill {

    fun createRequest(
        ctx: Context, uiExtras: Bundle, dark: Boolean, accent: Int,
        maxCount: Int
    ): InlineSuggestionsRequest? {
        if (Build.VERSION.SDK_INT < 30) return null
        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val textColor = if (dark) Color.WHITE else 0xFF111111.toInt()
        val subColor = if (dark) 0xFFBBBBBB.toInt() else 0xFF555555.toInt()
        val chipBg = if (dark) 0xFF2B2B2B.toInt() else 0xFFF2F2F2.toInt()
        // WP flat strip styling: square chip, thin outline feel via
        // flat background, accent-tinted icons, plain text.
        val style = InlineSuggestionUi.newStyleBuilder()
            .setChipStyle(ViewStyle.Builder()
                .setBackgroundColor(chipBg)
                .setPadding(dp(12), dp(6), dp(12), dp(6))
                .build())
            .setSingleIconChipStyle(ViewStyle.Builder()
                .setBackgroundColor(chipBg)
                .setPadding(dp(10), dp(6), dp(10), dp(6))
                .build())
            .setTitleStyle(TextViewStyle.Builder()
                .setTextColor(textColor).setTextSize(15f).build())
            .setSubtitleStyle(TextViewStyle.Builder()
                .setTextColor(subColor).setTextSize(13f).build())
            .setStartIconStyle(ImageViewStyle.Builder()
                .setMaxWidth(dp(20)).setMaxHeight(dp(20)).build())
            .setEndIconStyle(ImageViewStyle.Builder()
                .setMaxWidth(dp(20)).setMaxHeight(dp(20)).build())
            .setSingleIconChipIconStyle(ImageViewStyle.Builder()
                .setMaxWidth(dp(20)).setMaxHeight(dp(20)).build())
            .build()
        val spec = InlinePresentationSpec.Builder(
            Size(dp(60), dp(36)), Size(dp(320), dp(44)))
            .setStyle(UiVersions.newStylesBuilder()
                .addStyle(style).build())
            .build()
        return InlineSuggestionsRequest.Builder(listOf(spec))
            .setMaxSuggestionCount(maxCount)
            .build()
    }

    /** Render opaque provider-owned views. The caller alone decides if this
     * editor/bar/batch remains current. Return true if inflation was requested,
     * not evidence that a view has actually inflated. */
    fun render(
        ctx: Context, response: InlineSuggestionsResponse,
        bar: LinearLayout, accept: (Boolean) -> InlineInflationUpdate?,
        valid: () -> Boolean, onVisibility: (Boolean) -> Unit
    ): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        val suggestions = response.inlineSuggestions
        if (suggestions.isEmpty()) { onVisibility(false); return false }
        val ordered = suggestions.sortedByDescending { it.info.isPinned }
        // Placeholders preserve pinned-first order despite async completions.
        // They remain zero-size/hidden until a provider view has succeeded.
        for (suggestion in ordered) {
            val slot = android.widget.FrameLayout(ctx).apply { visibility = View.GONE }
            bar.addView(slot, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            var completed = false
            fun finish(view: View?) {
                if (completed) return
                completed = true
                if (!valid()) return
                val success = view != null && view.parent == null
                val state = accept(success) ?: return
                if (success) {
                    val lp = android.widget.FrameLayout.LayoutParams(
                        android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.FrameLayout.LayoutParams.WRAP_CONTENT)
                    val density = ctx.resources.displayMetrics.density
                    lp.setMargins((4 * density).toInt(), 0, (4 * density).toInt(), 0)
                    slot.addView(view, lp)
                    slot.visibility = View.VISIBLE
                } else bar.removeView(slot)
                onVisibility(state.showing)
            }
            try {
                suggestion.inflate(ctx, Size(0, 0), ctx.mainExecutor) { view: View? -> finish(view) }
            } catch (_: Exception) { finish(null) }
        }
        return true
    }
}
