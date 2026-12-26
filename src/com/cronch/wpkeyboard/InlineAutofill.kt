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

    /**
     * Render provider suggestions into [bar]. Pinned first
     * suggestion goes first. Returns true if anything is showing.
     */
    fun render(
        ctx: Context, response: InlineSuggestionsResponse,
        bar: LinearLayout, onEmpty: () -> Unit
    ): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        bar.removeAllViews()
        val suggestions = response.inlineSuggestions
        if (suggestions.isEmpty()) { onEmpty(); return false }
        val ordered = suggestions.sortedByDescending { it.info.isPinned }
        var shown = 0
        for (suggestion in ordered) {
            val size = Size(0, 0)
            suggestion.inflate(ctx, size, ctx.mainExecutor) { view: View? ->
                if (view != null) {
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT)
                    val density = ctx.resources.displayMetrics.density
                    lp.setMargins((4 * density).toInt(), 0,
                        (4 * density).toInt(), 0)
                    bar.addView(view, lp)
                    shown++
                }
            }
        }
        return true
    }
}
