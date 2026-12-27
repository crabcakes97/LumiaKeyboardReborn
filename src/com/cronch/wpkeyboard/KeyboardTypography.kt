package com.cronch.wpkeyboard

/** Independent font roles for the renderer. Key face depends only on its era,
 * never on the suggestion, clipboard, toolbar, emoji, or popup state. */
enum class KeyboardFontRole { LIGHT, REGULAR, BOLD, SYSTEM_EMOJI }
fun keyLabelFontRole(mode: KbUiMode): KeyboardFontRole =
    if (isWp7Era(mode) || isWp8Era(mode)) KeyboardFontRole.REGULAR else KeyboardFontRole.LIGHT
fun suggestionFontRole(index: Int, isEmoji: Boolean): KeyboardFontRole = when {
    isEmoji -> KeyboardFontRole.SYSTEM_EMOJI
    index == 0 -> KeyboardFontRole.BOLD
    else -> KeyboardFontRole.REGULAR
}
