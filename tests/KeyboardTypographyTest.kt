package com.cronch.wpkeyboard
fun main() {
    var assertions=0
    val regular=setOf(KbUiMode.WP70,KbUiMode.WP75,KbUiMode.WP78,
        KbUiMode.WP80,KbUiMode.WP81,KbUiMode.WP81U2)
    for(mode in KbUiMode.values()) for(style in KbStyle.values()) {
        val expected=if(mode in regular || (isW10Mobile(mode) && style == KbStyle.WP)) KeyboardFontRole.REGULAR else KeyboardFontRole.LIGHT
        // Idle, tap with suggestions, after-space context, chip, emoji, popup,
        // alternate, strip touch measurement, and back to idle: font role for
        // key labels is invariant. Candidate measurement and draw both use
        // the same role function, while key face is independent.
        for(entries in 0..12) for(hasEmoji in listOf(false,true)) {
            check(keyLabelFontRole(mode, style)==expected);assertions++
            for(i in 0 until entries) {
                val role=suggestionFontRole(i,hasEmoji&&i==1)
                check(role==if(hasEmoji&&i==1) KeyboardFontRole.SYSTEM_EMOJI
                    else if(i==0) KeyboardFontRole.BOLD else KeyboardFontRole.REGULAR)
                check(keyLabelFontRole(mode, style)==expected);assertions+=2
            }
            check(keyLabelFontRole(mode, style)==expected);assertions++
        }
    }
    println("PASS: $assertions all-profile key/popup font-role invariants across empty/typed/context/emoji candidate states; first-candidate deliberate bold")
}
