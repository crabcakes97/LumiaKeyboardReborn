package com.cronch.wpkeyboard

// Pure keyboard logic. No Android imports, so it unit-tests on the JVM.
// Original code written from observed Windows Phone keyboard behavior:
// flat QWERTY, shift tap / double-tap caps lock, long-press alternates,
// long-press spacebar cursor drag, suggestion strip, accent themes.

enum class ShiftMode { OFF, ONCE, LOCK }

class ShiftState {
    var mode: ShiftMode = ShiftMode.OFF
        private set
    private var lastTapMs: Long = -10_000L

    /**
     * Tap shift. Double-tap within 400 ms locks caps, but only
     * when the ONCE came from the user's own first tap: tapping
     * shift while auto-capitalize armed ONCE cancels it, never
     * locks (1.1.8: stale lastTapMs + auto-cap ONCE could turn
     * one tap into caps lock, solid shift through a sentence).
     * Tap while locked turns off.
     */
    fun tap(nowMs: Long, wasAutoCap: Boolean = false) {
        mode = when (mode) {
            ShiftMode.OFF -> ShiftMode.ONCE
            ShiftMode.ONCE ->
                if (!wasAutoCap && nowMs - lastTapMs <= 400L)
                    ShiftMode.LOCK else ShiftMode.OFF
            ShiftMode.LOCK -> ShiftMode.OFF
        }
        lastTapMs = if (mode == ShiftMode.ONCE) nowMs else -10_000L
    }

    /** Long-press shift = caps lock (WP). Tap exits via tap(). */
    fun longPressLock() { mode = ShiftMode.LOCK; lastTapMs = -10_000L }

    /** Language change (1.1.7): shift resets off, caps lock stays. */
    fun onLanguageChange() {
        if (mode != ShiftMode.LOCK) mode = ShiftMode.OFF
        lastTapMs = -10_000L
    }

    /** Force a mode (auto-capitalize). Never a user tap: the
     *  double-tap clock resets so a later tap cannot lock. */
    fun force(m: ShiftMode) { mode = m; lastTapMs = -10_000L }

    val isShifted: Boolean get() = mode != ShiftMode.OFF

    /** A letter was typed. ONCE drops back to OFF, LOCK stays. */
    fun consumeLetter() {
        if (mode == ShiftMode.ONCE) mode = ShiftMode.OFF
        lastTapMs = -10_000L
    }
}

/**
 * Live key-label case, like WP: letters show lowercase normally,
 * uppercase while shift-once, caps lock, or auto-capitalize is active,
 * and drop back to lowercase when shift clears. Non-letter labels
 * (&123, abc, punctuation) never change. Pure for tests; the view
 * redraws on every shift-state change so case is never stale.
 */
/** Turkish casing: i -> dotted capital I, dotless i -> I. */
fun turkishUpper(s: String): String = s.map { c ->
    when (c) { 'i' -> 'İ'; 'ı' -> 'I'; else -> c.uppercaseChar() }
}.joinToString("")

fun keyLabelCase(label: String, code: String, shiftMode: ShiftMode,
                 lang: KbLanguage = KbLanguage.EN,
                 mode: KbUiMode = KbUiMode.LUMIA): String =
    if (code.length == 1 && code[0].isLetter() &&
        shiftMode != ShiftMode.OFF)
        if (lang == KbLanguage.TR) turkishUpper(label)
        else if (lang == KbLanguage.DE && code == "ß") "ẞ"
        else label.uppercase()
    else if (code.length == 1 && code[0].isLetter() &&
        lowercaseLabels(mode)) label.lowercase()
    else label

/**
 * Spacebar language label text size (dp): single line always,
 * auto-shrinks from 13dp to fit the spacebar width (approx
 * 0.52em average glyph), floor 8.5dp then ellipsize in view.
 * Fixes "English (US)" colliding with the = mark / wrapping.
 */
fun spaceLabelTextDp(label: String, keyWidthDp: Float): Float {
    if (label.isEmpty() || keyWidthDp <= 0f) return 13f
    val avail = keyWidthDp - 16f
    val estAt13 = label.length * 13f * 0.52f
    if (estAt13 <= avail) return 13f
    return (13f * avail / estAt13).coerceIn(8.5f, 13f)
}

/** Keyboard size presets (WP Small/Medium/Large) -> height/label %. */
enum class KbSizePreset { SMALL, MEDIUM, LARGE, CUSTOM }
fun sizePresetValues(p: KbSizePreset): Pair<Int, Int> = when (p) {
    KbSizePreset.SMALL -> 85 to 90
    KbSizePreset.LARGE -> 120 to 115
    else -> 100 to 100
}
fun sizePresetFor(heightPct: Int, labelPct: Int): KbSizePreset =
    listOf(KbSizePreset.SMALL, KbSizePreset.MEDIUM, KbSizePreset.LARGE)
        .firstOrNull { sizePresetValues(it) == (heightPct to labelPct) }
        ?: KbSizePreset.CUSTOM

/** Spacebar drag mode. Default stays cursor drag (Kyle's current). */
enum class SpacebarMode(val id: String) {
    CURSOR("cursor"), MOVE("move"), LANGUAGE("language");
    companion object {
        fun fromId(id: String?): SpacebarMode =
            values().firstOrNull { it.id == id } ?: CURSOR
    }
}

/** Toolbar style: Auto = 8.1 circles in WP8 mode, else Modern. */
enum class ToolbarStyle(val id: String) {
    AUTO("auto"), MODERN("modern"), CIRCLES81("circles81");
    companion object {
        fun fromId(id: String?): ToolbarStyle =
            values().firstOrNull { it.id == id } ?: AUTO
    }
}
fun circlesToolbar(style: ToolbarStyle, mode: KbUiMode): Boolean =
    style == ToolbarStyle.CIRCLES81 ||
        (style == ToolbarStyle.AUTO && isWp8Era(mode))

/** Toolbar visibility and hit geometry are computed from the same selected action list. */
enum class ToolbarStripKind { FLAT, CIRCLES, MODERN }

data class ToolbarStripLayout(val mic: Boolean, val right: List<String>, val buttonDp: Float)

fun toolbarStripLayout(widthDp: Float, kind: ToolbarStripKind, mic: Boolean,
                       emoji: Boolean, flatNeedsOverflow: Boolean): ToolbarStripLayout {
    val width = widthDp.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val nominal = when (kind) {
        ToolbarStripKind.FLAT -> 32f
        ToolbarStripKind.CIRCLES -> 36f
        ToolbarStripKind.MODERN -> 40f
    }
    val items = when (kind) {
        ToolbarStripKind.CIRCLES -> mutableListOf("TB_COPY", "TB_PASTE", "TB_EMOJI",
            "TB_CLIPBOARD", "TB_EDIT", "TB_ELLIPSIS")
        ToolbarStripKind.FLAT -> mutableListOf("TB_EMOJI", "TB_CLIPBOARD", "TB_EDIT")
        ToolbarStripKind.MODERN -> mutableListOf("TB_EMOJI", "TB_CLIPBOARD",
            "TB_EDIT", "TB_ELLIPSIS")
    }
    if (!emoji) items.remove("TB_EMOJI")
    if (kind == ToolbarStripKind.FLAT && flatNeedsOverflow) items.add("TB_ELLIPSIS")
    val reserve = minOf(72f, width * 0.40f)
    fun count() = items.size + if (mic) 1 else 0
    // On narrow/one-hand layouts move optional actions into the existing menu.
    // Keep a requested emoji icon and a path to every removed action.
    for (optional in listOf("TB_EDIT", "TB_CLIPBOARD", "TB_COPY", "TB_PASTE")) {
        if (nominal * count() <= width - reserve) break
        if (items.remove(optional) && "TB_ELLIPSIS" !in items) items.add("TB_ELLIPSIS")
    }
    val button = if (count() == 0) nominal
        else minOf(nominal, (width - reserve).coerceAtLeast(0f) / count())
    return ToolbarStripLayout(mic, items.toList(), button)
}

/** A layout-specific replacement for an existing ALPHA emoji slot only. */
enum class BottomEmojiKey(val id: String, val displayName: String) {
    EMOJI("emoji", "Emoji (default)"), LANGUAGE("language", "Language"),
    CLIPBOARD("clipboard", "Clipboard"), COMMA("comma", "Comma"), EDIT("edit", "Edit");
    companion object {
        fun fromId(id: String?): BottomEmojiKey = values().firstOrNull { it.id == id } ?: EMOJI
    }
}

/** Preserve default geometry and the dedicated function identity; never alter ENG or .com slots. */
fun replaceBottomEmojiKey(rows: List<List<KeyDef>>, choice: BottomEmojiKey,
                          languageLabel: String): List<List<KeyDef>> {
    if (choice == BottomEmojiKey.EMOJI || rows.isEmpty()) return rows
    val bottom = rows.last()
    if (bottom.count { it.code == Layouts.EMOJI } != 1) return rows
    val label = when (choice) {
        BottomEmojiKey.LANGUAGE -> languageLabel
        BottomEmojiKey.COMMA -> ","
        else -> ""
    }
    return rows.dropLast(1) + listOf(bottom.map { key ->
        if (key.code == Layouts.EMOJI)
            KeyDef(label, Layouts.BOTTOM_EMOJI_SLOT, key.weight)
        else key
    })
}

/** Dedicated comma preference; AUTO preserves the era's default and old settings. */
enum class CommaKeyChoice { AUTO, SHOW, HIDE;
    companion object { fun fromId(id: String?) = values().firstOrNull { it.name == id } ?: AUTO }
}
/** Adjust the dedicated bottom-row comma only. Keep the total row width,
 * email/URL special keys and all symbols; a hidden comma stays on period hold. */
fun applyCommaChoice(rows: List<List<KeyDef>>, choice: CommaKeyChoice,
                     lang: KbLanguage, mode: KbUiMode, scopedAddress: Boolean): List<List<KeyDef>> {
    if (choice == CommaKeyChoice.AUTO || scopedAddress || rows.isEmpty()) return rows
    val bottom = rows.last().toMutableList()
    val space = bottom.indexOfFirst { it.code == Layouts.SPACE }
    val comma = bottom.indexOfFirst { it.code == "," }
    if (space < 0 || (choice == CommaKeyChoice.SHOW) == (comma >= 0)) return rows
    if (choice == CommaKeyChoice.SHOW) {
        val width = .75f
        if (bottom[space].weight - width < .9f) return rows
        bottom[space] = bottom[space].copy(weight = bottom[space].weight - width)
        val index = if (isWp7Era(mode) || mode == KbUiMode.WP81 || mode == KbUiMode.WP81U2) space + 1 else space
        bottom.add(index, KeyDef(",", ",", width, longPress = Layouts.commaLongPress(lang)))
    } else {
        bottom[space] = bottom[space].copy(weight = bottom[space].weight + bottom[comma].weight)
        bottom.removeAt(comma)
        val period = bottom.indexOfFirst { it.code == "." }
        if (period >= 0) {
            val options = bottom[period].longPress.orEmpty()
            if (',' !in options) bottom[period] = bottom[period].copy(longPress = ",$options")
        }
    }
    return rows.dropLast(1) + listOf(bottom)
}

/** Fit a natural child uniformly in the available host bounds. Do not size the
 * child to the already-scaled height: its Canvas must retain all natural rows. */
data class KeyboardPreviewFit(val scale: Float, val width: Int, val height: Int)
fun keyboardPreviewFit(childWidth: Int, childHeight: Int, availableWidth: Int,
                       availableHeight: Int): KeyboardPreviewFit {
    if (childWidth <= 0 || childHeight <= 0 || availableWidth <= 0 || availableHeight <= 0)
        return KeyboardPreviewFit(0f, 0, 0)
    val scale = minOf(1f, availableWidth.toFloat() / childWidth, availableHeight.toFloat() / childHeight)
    return KeyboardPreviewFit(scale,
        kotlin.math.ceil(childWidth * scale).toInt().coerceAtMost(availableWidth),
        kotlin.math.ceil(childHeight * scale).toInt().coerceAtMost(availableHeight))
}

/** Ellipsis menu state: tap dots toggles, tap outside collapses. */
fun ellipsisNext(open: Boolean, tappedEllipsis: Boolean,
                 tappedOutside: Boolean): Boolean = when {
    tappedEllipsis -> !open
    tappedOutside -> false
    else -> open
}

/** 8.1 toolbar action enablement (context-aware, dim when off). */
fun toolbarActionEnabled(action: String, pasteAvailable: Boolean,
                         hasSelection: Boolean,
                         passwordField: Boolean,
                         voiceEnabled: Boolean): Boolean = when (action) {
    "TB_PASTE" -> pasteAvailable && !passwordField
    "TB_CLIPBOARD", "TB_GALLERY" -> !passwordField
    "TB_COPY", "TB_CUT" -> hasSelection && !passwordField
    "TB_SELECT_ALL" -> !passwordField
    "TB_VOICE" -> voiceEnabled && !passwordField
    else -> true
}

/** Key sound volume (1.1.14, Reddit tester: sound too loud).
 *  Percent 0-100, default 50: playback was full volume (1f). */
const val SOUND_VOLUME_DEFAULT = 50
fun clampSoundVolume(pct: Int): Int = pct.coerceIn(0, 100)
fun soundVolumeFraction(pct: Int): Float =
    clampSoundVolume(pct) / 100f
fun keySoundAudible(enabled: Boolean, pack: SoundPack,
                    pct: Int): Boolean =
    enabled && pack != SoundPack.NONE && clampSoundVolume(pct) > 0

/** Synthesized key sound packs (original, no copied sounds). */
enum class SoundPack(val id: String, val displayName: String) {
    NONE("none", "None"), SOFT("soft", "Soft"),
    MECHANICAL("mechanical", "Mechanical"), BUBBLE("bubble", "Bubble"),
    METRO_CLICK("metro_click", "Metro click"),
    WP78_WARM("wp78_warm", "Classic WP warm click (recreated)");
    companion object {
        fun fromId(id: String?): SoundPack =
            values().firstOrNull { it.id == id } ?: SOFT
    }
}

/** Automatic is a preference policy, not an audio pack. A previously
 * stored concrete ID always wins, including None. New/unset preferences
 * use Warm; explicit Era automatic still selects the reference family.
 */
const val ERA_AUTO_SOUND_ID = "era_auto"
fun eraSoundPack(mode: KbUiMode, savedPackId: String?): SoundPack =
    if (savedPackId == null) SoundPack.WP78_WARM
    else if (savedPackId == ERA_AUTO_SOUND_ID) {
        when (mode) {
            // Verified stock 7.8 / 8.0 / 8.1 / Update 2 references have
            // byte-identical named key taps. 1511 changes the PCM rate
            // to 48 kHz, with the same measured audible characteristics.
            KbUiMode.WP78, KbUiMode.WP80, KbUiMode.WP81,
            KbUiMode.WP81U2, KbUiMode.W10M1511 -> SoundPack.WP78_WARM
            else -> SoundPack.SOFT
        }
    } else SoundPack.fromId(savedPackId)

fun soundPackPreferenceLabels(): List<String> =
    listOf("Era automatic") + SoundPack.values().map { it.displayName }

fun soundPackPreferenceIndex(savedPackId: String?): Int =
    if (savedPackId == ERA_AUTO_SOUND_ID) 0
    else 1 + (if (savedPackId == null) SoundPack.WP78_WARM else SoundPack.fromId(savedPackId)).ordinal

fun soundPackPreferenceId(index: Int): String =
    if (index <= 0) ERA_AUTO_SOUND_ID
    else SoundPack.values().getOrNull(index - 1)?.id ?: ERA_AUTO_SOUND_ID

/** Roles are explicit UI events, never inferred from typed word content. */
enum class KeySoundRole { TAP, SPACE, FUNCTION, CANDIDATE, ADD_WORD }

/** A single preloaded cue per event. Other explicit packs retain their original audio. */
enum class WarmCue(val id: String) { SPACE("space"), FUNCTION("function"), ADD_WORD("add_word") }
fun warmCue(pack: SoundPack, role: KeySoundRole): WarmCue? =
    if (pack != SoundPack.WP78_WARM) null else when (role) {
        KeySoundRole.SPACE -> WarmCue.SPACE
        KeySoundRole.FUNCTION, KeySoundRole.CANDIDATE -> WarmCue.FUNCTION
        KeySoundRole.ADD_WORD -> WarmCue.ADD_WORD
        KeySoundRole.TAP -> null
    }

fun keySoundRole(code: String): KeySoundRole = when (code) {
    Layouts.SPACE -> KeySoundRole.SPACE
    Layouts.SHIFT, Layouts.BACK, Layouts.ENTER, Layouts.SYM, Layouts.SYM2,
    Layouts.ABC, Layouts.NUMPAD, Layouts.EMOJI, Layouts.BOTTOM_EMOJI_SLOT,
    Layouts.ENG, "SHIFT_LONG" -> KeySoundRole.FUNCTION
    else -> if (code.startsWith("PC_") || code.startsWith("LANG_PICK:") ||
        code.startsWith("W10_PLACE_")) KeySoundRole.FUNCTION else KeySoundRole.TAP
}

/** Key sound WAV synthesis, shared by keyboard + settings
 *  preview so both play the identical sound. Original PCM. */
object KeySoundSynth {
    fun wav(pack: SoundPack): ByteArray {
        if (pack == SoundPack.WP78_WARM) {
            // Exact Variant A prototype auditioned in private. Entirely
            // synthesized offline by tools/regenerate-wp78-warm-click.py.
            val pcm = ByteArray(WP78_WARM_PCM_HEX.length / 2) { i ->
                val a = Character.digit(WP78_WARM_PCM_HEX[i * 2], 16)
                val b = Character.digit(WP78_WARM_PCM_HEX[i * 2 + 1], 16)
                ((a shl 4) or b).toByte()
            }
            return wavPcm16Mono(44100, pcm)
        }
        val rate = 22050
        val ms = when (pack) {
            SoundPack.MECHANICAL -> 45
            SoundPack.BUBBLE -> 75
            SoundPack.METRO_CLICK -> 26
            else -> 32
        }
        val n = rate * ms / 1000
        val pcm = ByteArray(n * 2)
        var seed = 1234567
        for (i in 0 until n) {
            val t = i.toDouble() / rate
            val decay = Math.exp(-t * when (pack) {
                SoundPack.BUBBLE -> 28.0
                SoundPack.MECHANICAL -> 90.0
                SoundPack.METRO_CLICK -> 155.0
                else -> 110.0
            })
            val v = when (pack) {
                SoundPack.BUBBLE -> Math.sin(2 * Math.PI *
                    (600.0 + 700.0 * i / n) * t)
                SoundPack.MECHANICAL -> {
                    seed = seed * 1103515245 + 12345
                    val noise = ((seed shr 16) and 0x7FFF) /
                        16384.0 - 1.0
                    noise * 0.7 + Math.sin(2 * Math.PI *
                        950.0 * t) * 0.5
                }
                SoundPack.METRO_CLICK -> {
                    // Original short, dry electronic click. No sampled sound.
                    val attack = (t / 0.0007).coerceIn(0.0, 1.0)
                    attack * (0.72 * Math.sin(2 * Math.PI * 1260.0 * t) +
                        0.28 * Math.sin(2 * Math.PI * 2240.0 * t))
                }
                else -> Math.sin(2 * Math.PI * 1750.0 * t)
            }
            val smp = (v * decay * 9000).toInt()
                .coerceIn(-32767, 32767)
            pcm[i * 2] = (smp and 0xFF).toByte()
            pcm[i * 2 + 1] = ((smp shr 8) and 0xFF).toByte()
        }
        return wavPcm16Mono(rate, pcm)
    }

    /** Independent procedural short feedback; no samples from stock sound files.
     * Function and candidate intentionally share one cue because the older
     * stock files are byte-identical. The dictionary action is a unique
     * two-impact effect rather than a preview melody.
     */
    fun wav(cue: WarmCue): ByteArray {
        val rate = 44100
        val n = rate * (if (cue == WarmCue.ADD_WORD) 76 else 24) / 1000
        val pcm = ByteArray(n * 2)
        var seed = 78321 + cue.ordinal * 71
        fun impact(t: Double, f: Double, tau: Double, overtone: Double): Double {
            if (t < 0) return 0.0
            val attack = (t / 0.0005).coerceIn(0.0, 1.0)
            return attack * Math.exp(-t / tau) * (0.91 * Math.sin(2 * Math.PI * f * t) +
                overtone * Math.sin(2 * Math.PI * (f * 1.74) * t + 0.37))
        }
        for (i in 0 until n) {
            val t = i.toDouble() / rate
            seed = seed * 1664525 + 1013904223
            val noise = ((seed ushr 16) and 0xFFFF) / 32768.0 - 1.0
            val v = when (cue) {
                WarmCue.SPACE -> impact(t, 728.0, 0.0034, 0.10)
                WarmCue.FUNCTION -> impact(t, 862.0, 0.0029, 0.12)
                WarmCue.ADD_WORD -> 0.73 * impact(t, 635.0, 0.0048, 0.19) +
                    0.48 * impact(t - 0.038, 1260.0, 0.0042, 0.16)
            }
            val fade = ((n - 1 - i) / (0.002 * rate)).coerceIn(0.0, 1.0)
            val sample = ((v + 0.045 * noise * Math.exp(-t / 0.0011) *
                (t / 0.0004).coerceIn(0.0, 1.0)) * fade * 24000).toInt()
                .coerceIn(-32767, 32767)
            pcm[2 * i] = (sample and 255).toByte()
            pcm[2 * i + 1] = (sample shr 8).toByte()
        }
        return wavPcm16Mono(rate, pcm)
    }

    private fun wavPcm16Mono(rate: Int, pcm: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun str(x: String) = out.write(x.toByteArray(Charsets.US_ASCII))
        fun int32(x: Int) { for (k in 0..3) out.write(x shr (8 * k)) }
        fun int16(x: Int) { for (k in 0..1) out.write(x shr (8 * k)) }
        str("RIFF"); int32(36 + pcm.size); str("WAVEfmt ")
        int32(16); int16(1); int16(1); int32(rate)
        int32(rate * 2); int16(2); int16(16)
        str("data"); int32(pcm.size); out.write(pcm)
        return out.toByteArray()
    }

    // The following independent PCM is generated, not firmware-derived.
    // Reproducibility: regenerate-wp78-warm-click.py (NumPy 2.3.5, SciPy 1.17.0).
    // WAV SHA-256: ffe81f2408a9b62901b3fc803c4ec52d82d9e7248350f8432dc23456b4b538d4.
    private const val WP78_WARM_PCM_HEX =
        "8effaa00090367060e0b5110db146e19be203b2b2c35573c9a42e947cb4a464d7b51655561560a57a556cc4f2d4a6844" +
        "3e3c6834e42d812a372872202514a8096d0301fea2f499e883dde8d435cf85c9c3c4bec248c0edbc63b984b6bdb36db2" +
        "93b4d5b6dfb6f7b416b5edb98fbf0cc3d1c7f3cef6d4cfd9e6def9e5d0edacf4d9fae700690818107916171cf9202324" +
        "c4255926f627f72a8f2ca22ce62b4b2c402ea12f412ffd2e0a30bd304f306f2f372f0e2f222dbb2906267321e51bc016" +
        "9511710cb5074f03bcff72fbcbf52fefc3e895e4d4e156dfbddcc0d9afd5bad25bd21dd2cdd1ffd0efd083d2f8d241d3" +
        "3fd5b9d855dc10dfefe178e63aeb74ed80ef5bf25bf56ff996fcb5fe12029a062d0bef0e6e1224169119701cdc1e2e20" +
        "4221e3229a2451265f271527fd25c724af23ce22e22164200a1e981af61616146911b20e550b3707c9030e00a7fab7f5" +
        "cdf177ef04edf9e80be52be2f7e009e1f2e02be128e218e33ce497e431e55de6f8e6ace7d7e870ea62edaaf01bf303f5" +
        "48f66af72ff913fc15ff7d01df036506bb08440a010bab0bc20cb50e8e10f01176134f144e1477145015f9151c160216" +
        "e014d3123711fe0fb60e7d0d2a0ccc0aa709cf079a051e04200340017afe77fc82fbbffac9f9cef83ff740f67af53af4" +
        "5bf37af2c1f17af115f1c5f05df1d6f19bf16ef1b3f13ff200f302f425f548f602f7b0f76df834f92cfa69fb6bfcfffc" +
        "13feeaff530112023403b2040506d306a9070509670a0d0c240d270de80cfd0c4f0d310d210d320de80ca40ca90b9c0a" +
        "e1092a09ba08eb07a1062905d103cf01ddffb8fe26fe9efdd3fc68fcc1fb82fa0af93bf876f7cff656f640f573f41ff4" +
        "2bf443f465f458f4c2f348f392f348f47cf5b1f604f86ef9a7faa8fb98fcbdfdeafea1005d028903600441051d063c07" +
        "2808860880088c083209f3093f0a3f0ad40926096708a60762072c079e06a505bd044604f00387031803ca0231021a01" +
        "eefffafe65fe17fe8efd10fdeafc66fc1afc06fc7bfb96fae5f9c6f9c2f9d7f9a3f934f914f967f9f3f952fa5bfa59fa" +
        "d4fa9efb23fc84fc32fdc7fd56fe29ff73ffadff690021017b016801af010d020202ee011e028802e302040307034403" +
        "58031803110325033d035f037103620332036303c503df03e203c4034a03e6027a022102cf014d01d500390082fff1fe" +
        "c8fe8bfe0efe95fd34fd08fd22fd2efdd8fc71fc4ffc3bfce8fba8fb6efb5dfbadfbfefb16fc80fc19fd92fdf7fd52fe" +
        "9dfea6fe18ff87ff92ffd8ff4800d60039018101c401a101a901dd01ec0113023f025002a40207036403b7039c034e03" +
        "2e03e902a80270023f024e0230020d02d8019f0161011801a50023000e00e1ffbcffb9ff5bffe7feacfe9ffe79fe33fe" +
        "e2fd8efd3efd04fdf6fcf8fc3cfda0fdcbfdc1fdaafdb0fdc5fdccfde2fd20fe68fe99fe03ff75ffc1ffd8ffe3ff3a00" +
        "63005c007f00dd00f600e600fa00000138017e017e0186019f0194019d01b701b601e001f601f901ea01c901d801a401" +
        "59011701fa00ea0085002600e8ffcaffd4ffc8ff71ff33ff2cfffbfeedfed3fe91fe6bfe59feb1feeffebafeaafed6fe" +
        "25ff1ffff7fe1eff53ff83ff8dff86ff82ff96ffbaffb2ffa3ffa8ffafff83ff49ff39ff64ffbcfff8fff2fffbff1900" +
        "edffe3ff15005300b100da00c500dc000b0145016b013e011c010701e500f400de00d200dd00dd00cb00a6008b005300" +
        "29001d002800fbffabff9bff91ff75ff71ff6eff6aff61ff5cff8dffa6ff89ff5fff24ffedfeb7fe9cfea9fedbfe32ff" +
        "7aff7fff90ffbaffb6ffadffb9ffcafff6ff190019003100530079009f00a1009e00b700ba00ab009f00b300c600aa00" +
        "af00bb00b200b500bc00b500b500b100aa00b500ca00cc00910057002f002b002700f7ffe0ffe2ffc4ff82ff6aff6eff" +
        "6dff70ff78ff70ff4eff51ff46ff39ff5dff87ff9dffa0ff91ffa1ffcaffcbffcfffb3ff8fff92ff8cff90ffaaffc5ff" +
        "cbffd2ffdaffe7ff110011002e004f005a0056004a00460028003200390037002e002e002e001d0021001d0012000800" +
        "f1ff010029002400130029005c0059005e00750070007b00640031000c00e2ffb8ffb9ffa7ff96ffa7ffaeffc7ffebff" +
        "f2ffd7ffbfffa9ff7bff66ff8bffc6ffd8ffd8fff3fff5ffd6ffbeffbaffcbffdbfffdff200031002f0032003f006400" +
        "94007e0073007b006e0063005b00450027002f005000580058005800370020001300fdfffeff0900200044003d001f00" +
        "150017001400fbffeaffeeffeaffdfffd5ffc4ffc3ffb6ffadffb9ffc5ffb2ff93ff7cff6fff8bff98ffa0ffb1ffb1ff" +
        "bcffccffcaffcaffe3fff8ff01000b001f0039003a0037003600250022002c002b001400fdfff2ffe0ffe7fff8fffaff" +
        "efffe5ffefffe5ffe7fffbff0700360043002d0013001100310040003d002a0035003c0038003c003200370035002700" +
        "210012000300edffcfffd1ffe2fffbff13000d0018001b000d002b0032001b00190027001c000f000c0006000400f7ff" +
        "e4ffdcffdaffd9ffdaffdeffddffdcffe7fffafff6fffdff1f001600fbffe7ffe6fff3ffecffe9ffdaffe7ff18002900" +
        "2a002f002c00260023001d000300faffecffd5ffc6ffc7ffe2fff2fff8ffedffe4ffeeff00001c0025001a000e00f6ff" +
        "dcffe2fffafff6ffe3ffd8ffceffcaffd1ffddffd9ffe3ffeefff6ff08000b000b000400000017001400f8ffebffdeff" +
        "d9ffe2ffe2ffd6ffd7ffe0fff2fff7fff9ff0e0026002f00220010000b001400250035003200260024001d0012001500" +
        "140011001c002400240023001100080016001d002c0031001f0015000e000b00fdffeaffeffff1ffe2ffdcffdaffd9ff" +
        "daffd0ffd8ffe2ffe2ffedfff7fffffffdffeeffeefff7ffffff07000200f2ffeaffe8ffdaffcaffcbffd3ffe6ff0000" +
        "1d0023002a00330027001b001700140010000b000a000e0019001e00200028001700fcfff5fffcff0000050006000e00" +
        "0f000000f1ffe7fff0fff7fff4ffe1ffceffd5ffdfffeefff8fff0ffeaffe0ffe6ffeafffaff12001800210023002600" +
        "3000230016001b000b00feff07000300fafff9fff3fff3ffe6ffdeffeefff1ffecffe8ffeeff04001a000f00fbfff6ff" +
        "eeffedfff4fff7fff2ffe9fff5fffdfff6fff9ff090018001d00130004000b000000f0fff8ff00000200fdfffcfffbff" +
        "efffeffff8fffbffecffdfffddffefffffffffff03000b00fbfff8ff11001500170014000a000c000900020004000800" +
        "0800f8fff2fffdff0d0011000600fcffedffe9fff5fffeff0400120016000f0010001200130011001000140010000100" +
        "00000100fbff040011000e00ffffedffe2ffe3ffe9fff3ffedffebfff8fffdfffcfffafff7fff9fff6fff7fffcff0400" +
        "01000000070011001700180018001300080000000200fbffe2ffd9ffdcffdfffddffe2fff1ffffff0c00180021002100" +
        "200025002300200020001f0011000c00140010000600fdfffbfff3ffe9ffeffffafff8fff0ffedffeaffeefff4fff8ff" +
        "fdff06000400f6fff4fffdff0c0016001a0018000f000500000003000300fdffffff0500070005000200000000000000" +
        "020007000500000004000a0007000200fefffdfffbfff8fff4fff1ffedffeffff4fff5fff3fff0ffeefff2fff8fffbff" +
        "fcfffbfffcff020005000700070004000000feff00000100040004000300010000000200010000000000020001000000" +
        "ffffffff000002000200020000000000000001000200020002000200010001000100010000000000000000000000"
}

/**
 * Keyboard UI modes (original code/assets, observable design
 * inspiration only). Lumia = WP10M flat with nub (default).
 * WP8 / Windows 8 Touch / Split / Full PC have NO nub (nub is
 * W10M); cursor via spacebar drag + edit panel there. Win8
 * modes use lowercase key labels. No Segoe fonts bundled
 * (proprietary); system sans weight/spacing approximates.
 */
enum class KbUiMode(val id: String, val displayName: String,
                    val subtitle: String) {
    // Phone lineage, oldest first. Versions whose keyboard was
    // unchanged share rendering; the label is the honest
    // difference (WP-STUDY section 10).
    WP70("wp70", "Windows Phone 7.0", "Metro origin. No copy/paste yet."),
    WP75("wp75", "Windows Phone 7.5 Mango", "Copy/paste arrives."),
    WP78("wp78", "Windows Phone 7.8", "Same keyboard as 7.5."),
    WP80("wp80", "Windows Phone 8.0", "Word Flow prediction; tap typing."),
    WP81("wp81", "Windows Phone 8.1", "Shape writing, emoji strip."),
    WP81U2("wp81u2", "Windows Phone 8.1 Update 2",
        "Same keyboard as 8.1."),
    W10M1511("w10m1511", "Windows 10 Mobile 1511",
        "Lumia 950 reference. Nub, mic, one-hand."),
    // Preserve the original preference ID and behavior; the recovered
    // 1709 image provides a separate reference, not proof of a new skin.
    LUMIA("lumia", "Lumia · Windows 10 Mobile 1709",
        "1709 emulator reference. Shared Windows 10 Mobile rendering."),
    // Desktop lineage.
    WIN8("win8", "Windows 8 Touch", "Tablet style. Lowercase keys."),
    WIN8_SPLIT("win8split", "Windows 8 Split", "Thumb split."),
    PC("pc", "Full PC", "Function row, Ctrl/Alt, arrows.");
    companion object {
        fun fromId(id: String?): KbUiMode = when (id) {
            "wp7" -> WP75 // pre-lineage stored value
            "wp8" -> WP81
            else -> values().firstOrNull { it.id == id } ?: LUMIA
        }
    }
}
fun isWp7Era(mode: KbUiMode): Boolean =
    mode == KbUiMode.WP70 || mode == KbUiMode.WP75 ||
        mode == KbUiMode.WP78
fun isWp8Era(mode: KbUiMode): Boolean =
    mode == KbUiMode.WP80 || mode == KbUiMode.WP81 ||
        mode == KbUiMode.WP81U2
fun isW10Mobile(mode: KbUiMode): Boolean = mode == KbUiMode.LUMIA || mode == KbUiMode.W10M1511
fun nubVisibleInMode(mode: KbUiMode): Boolean = isW10Mobile(mode)
fun lowercaseLabels(mode: KbUiMode): Boolean =
    mode == KbUiMode.WIN8 || mode == KbUiMode.WIN8_SPLIT ||
        isWp7Era(mode)
/** WP7/WP8 era: no mic in strip (voice came with W10M). */
fun micInStrip(mode: KbUiMode): Boolean =
    !isWp7Era(mode) && !isWp8Era(mode)
fun modeKeyGapDp(mode: KbUiMode): Float = when (mode) {
    KbUiMode.WIN8, KbUiMode.WIN8_SPLIT -> 4f
    KbUiMode.PC -> 2f
    KbUiMode.WP80, KbUiMode.WP81, KbUiMode.WP81U2 -> 2f
    KbUiMode.WP70, KbUiMode.WP75, KbUiMode.WP78 -> 3f
    KbUiMode.W10M1511, KbUiMode.LUMIA -> 1f
}
fun modeRowScale(mode: KbUiMode): Float = when (mode) {
    KbUiMode.WIN8 -> 1.12f
    KbUiMode.WIN8_SPLIT -> 1.05f
    KbUiMode.PC -> 0.90f
    else -> 1f
}
/** One key span in split layout, fractions of content width. */
data class SplitKeySpan(val keyIndex: Int, val leftFrac: Float,
                        val widthFrac: Float, val rightHalf: Boolean)

/**
 * Split-mode row layout (1.1.12). The old endpoint transform
 * jumped at the center (0.42 -> 0.58), so any key crossing it
 * (g, v, 5/6) stretched across the gap. Now each key belongs
 * to one half by its center and both halves share one uniform
 * unit: left cluster anchored left (grid stagger kept), right
 * cluster anchored right, constant center gap. A wide key
 * straddling the center (spacebar) becomes two equal halves,
 * one per thumb. [units] are renormalized grid units and
 * [offsetUnits] the row's leading grid offset (A row: 0.5).
 */
fun splitRowSpans(units: List<Float>, offsetUnits: Float,
                  gapFrac: Float = 0.14f): List<SplitKeySpan> {
    if (units.isEmpty()) return emptyList()
    val totalSpan = offsetUnits * 2f + units.sum()
    if (totalSpan <= 0f) return emptyList()
    val unit = (1f - gapFrac.coerceIn(0f, 0.4f)) / totalSpan
    val boundary = totalSpan / 2f
    fun leftMap(pos: Float) = pos * unit
    fun rightMap(pos: Float) = 1f - (totalSpan - pos) * unit
    val spans = ArrayList<SplitKeySpan>()
    var pos = offsetUnits
    for ((i, u) in units.withIndex()) {
        val start = pos; val end = pos + u; val center = (start + end) / 2f
        when {
            u >= 2f && start < boundary && end > boundary -> {
                // Wide straddler: equal halves, gap between them.
                spans.add(SplitKeySpan(i, leftMap(start),
                    (u / 2f) * unit, false))
                spans.add(SplitKeySpan(i,
                    rightMap(end) - (u / 2f) * unit,
                    (u / 2f) * unit, true))
            }
            center <= boundary ->
                spans.add(SplitKeySpan(i, leftMap(start), u * unit, false))
            else ->
                spans.add(SplitKeySpan(i, rightMap(start), u * unit, true))
        }
        pos = end
    }
    return spans
}

/**
 * Spacebar "=" mark visibility (1.1.7): the mark hides whenever a
 * language name (or Cursor) is drawn on the spacebar, so the two
 * never collide at any width or one-hand size.
 */
fun spaceMarkVisible(langLabel: String?, cursorMode: Boolean,
                     replica: Boolean): Boolean =
    replica && !cursorMode && langLabel.isNullOrEmpty()

/** Setup-page top fade height: content fades under pivot header. */
fun setupTopFadeDp(): Int = 18

/** Settings test-box colors (bg to fg ARGB) by chrome lightness. */
fun testBoxColors(lightChrome: Boolean): Pair<Int, Int> =
    if (lightChrome) 0xFFFFFFFF.toInt() to 0xFF000000.toInt()
    else 0xFF1A1A1A.toInt() to 0xFFFFFFFF.toInt()

/** Long-press alternate / popup case follows the same shift state. */
fun alternateCase(alt: String, shiftMode: ShiftMode): String =
    if (alt.length == 1 && alt[0].isLetter() && shiftMode != ShiftMode.OFF)
        alt.uppercase() else alt

data class KeyDef(
    val label: String,
    val code: String,
    val weight: Float = 1f,
    val longPress: String? = null,      // alternates shown in popup, first is default pick
    val longPressCode: String? = null,  // single char committed if popup not slid (top-row numbers)
    val alternateDefault: String? = null // documented explicit base selection, when present
)

object Layouts {
    const val SHIFT = "SHIFT"
    const val BACK = "BACK"
    const val SPACE = "SPACE"
    const val ENTER = "ENTER"
    const val SYM = "SYM"
    const val SYM2 = "SYM2"
    const val ABC = "ABC"
    const val NUMPAD = "NUMPAD"
    const val EMOJI = "EMOJI"
    const val BOTTOM_EMOJI_SLOT = "BOTTOM_EMOJI_SLOT"
    const val ENG = "ENG"
    const val DOTCOM = ".com"

    val alternates: Map<Char, String> = mapOf(
        'a' to "àáâäãåæā",
        'c' to "çćč",
        'd' to "đð",
        'e' to "èéêëēėę",
        'g' to "ğ",
        'i' to "ìíîïīı",
        'l' to "ł",
        'n' to "ñń",
        'o' to "òóôöõøœō",
        'r' to "ř",
        's' to "ßśšş",
        't' to "ťţ",
        'u' to "ùúûüū",
        'y' to "ýÿ",
        'z' to "žźż"
    )

    private fun letterRow(
        letters: String, numbers: String? = null,
        alt: Map<Char, String> = alternates
    ): List<KeyDef> =
        letters.mapIndexed { i, ch ->
            KeyDef(
                label = ch.toString(),
                code = ch.toString(),
                longPress = alt[ch],
                longPressCode = numbers?.getOrNull(i)?.toString()
            )
        }

    private fun bottomRow(leftLabel: String, leftCode: String): List<KeyDef> = listOf(
        // WP10M bottom row: &123, emoji, comma, wide blank spacebar,
        // period, enter. Function ends wider, spacebar dominant.
        KeyDef(leftLabel, leftCode, 1.5f),
        KeyDef("", EMOJI, 1.0f),
        KeyDef(",", ",", 0.75f, longPress = ";:'\""),
        KeyDef("space", SPACE, 4.5f),
        KeyDef(".", ".", 0.75f, longPress = "-!?:."),
        KeyDef("", ENTER, 1.5f)
    )

    val alpha: List<List<KeyDef>> = listOf(
        letterRow("qwertyuiop", "1234567890"),
        letterRow("asdfghjkl"),
        listOf(KeyDef("⇧", SHIFT, 1.5f)) + letterRow("zxcvbnm") + listOf(KeyDef("⌫", BACK, 1.5f)),
        bottomRow("&123", SYM)
    )

    /**
     * WP flat bottom row, from Kyle's reference photo:
     * &123, ENG, comma, wide spacebar, period, enter.
     * ENG switches keyboard (long-press: picker). Emoji moves to a
     * small strip icon in flat mode.
     */
    private fun bottomRowFlat(leftLabel: String, leftCode: String): List<KeyDef> = listOf(
        KeyDef(leftLabel, leftCode, 1.5f),
        KeyDef("ENG", ENG, 1.0f),
        KeyDef(",", ",", 0.75f, longPress = ";:'\""),
        KeyDef("space", SPACE, 4.5f),
        KeyDef(".", ".", 0.75f, longPress = "-!?:."),
        KeyDef("", ENTER, 1.5f)
    )

    val alphaFlat: List<List<KeyDef>> = listOf(
        letterRow("qwertyuiop", "1234567890"),
        letterRow("asdfghjkl"),
        listOf(KeyDef("⇧", SHIFT, 1.5f)) + letterRow("zxcvbnm") + listOf(KeyDef("⌫", BACK, 1.5f)),
        bottomRowFlat("&123", SYM)
    )

    /** Per-language long-press accents, first = most common. */
    private val langAlternates: Map<KbLanguage, Map<Char, String>> = mapOf(
        KbLanguage.RU to mapOf('е' to "ё", 'ь' to "ъ"),
        KbLanguage.ES to mapOf(
            'a' to "áàäâ", 'e' to "éèëê", 'i' to "íìïî", 'o' to "óòöô",
            'u' to "úùüû", 'n' to "ñ", 'c' to "ç", 'y' to "ýÿ"),
        KbLanguage.FR to mapOf(
            'a' to "àâäá", 'e' to "éèêë", 'i' to "îïí", 'o' to "ôöó",
            'u' to "ùûüú", 'c' to "ç", 'y' to "ÿý", 'n' to "ñ",
            'm' to "ù"),
        KbLanguage.DE to mapOf(
            'a' to "äáàâ", 'o' to "öóòô", 'u' to "üúùû", 'e' to "éèê",
            's' to "ß", 'i' to "íìî"),
        KbLanguage.PT to mapOf(
            'a' to "ãáàâä", 'o' to "õóòôö", 'c' to "ç", 'e' to "éèêë",
            'i' to "íìî", 'u' to "úùûü", 'n' to "ñ", 'ç' to "c"),
        KbLanguage.IT to mapOf(
            'a' to "àáâä", 'e' to "èéêë", 'i' to "ìíîï", 'o' to "òóôö",
            'u' to "ùúûü", 'c' to "ç"),
        KbLanguage.NL to mapOf(
            'e' to "éèëê", 'i' to "ïíî", 'o' to "öóô", 'u' to "üúû",
            'a' to "äáàâ", 'c' to "ç"),
        KbLanguage.SV to mapOf(
            'a' to "åäàá", 'o' to "öøô", 'e' to "éè", 'u' to "üú",
            'ö' to "ø"),
        KbLanguage.PL to mapOf(
            'a' to "ą", 'e' to "ę", 'l' to "ł", 'n' to "ń",
            'o' to "ó", 's' to "ś", 'z' to "żź", 'c' to "ć"),
        KbLanguage.TR to mapOf(
            'g' to "ğ", 'u' to "ü", 'o' to "ö", 'c' to "ç",
            'i' to "ı", 's' to "ş", 'a' to "â", 'ı' to "i"),
        KbLanguage.ID to mapOf('e' to "éè")
    )

    /** Comma long-press punctuation per language (1.1.7 audit). */
    fun commaLongPress(lang: KbLanguage): String = when (lang) {
        KbLanguage.ES -> ";:'\"¡"
        KbLanguage.FR -> ";:'\"ù"
        KbLanguage.DE -> ";:'\"ß"
        KbLanguage.PT -> ";:'\"ç"
        KbLanguage.IT -> "';:\""
        else -> ";:'\""
    }

    /** Period long-press punctuation per language (1.1.7 audit). */
    fun periodLongPress(lang: KbLanguage): String = when (lang) {
        KbLanguage.ES -> "-!?¡¿."
        KbLanguage.FR -> "-!?:.§/"
        KbLanguage.DE, KbLanguage.PT, KbLanguage.IT,
        KbLanguage.NL -> "-!?:.€"
        KbLanguage.TR -> "-!?:.₺"
        KbLanguage.PL -> "-!?:.zł"
        else -> "-!?:."
    }

    private fun langBottomRow(lang: KbLanguage, flat: Boolean,
                              email: Boolean): List<KeyDef> = listOf(
        KeyDef("&123", SYM, 1.5f),
        when {
            email -> dotComKey
            flat -> KeyDef(lang.keyLabel, ENG, 1.0f)
            else -> KeyDef("", EMOJI, 1.0f)
        },
        KeyDef(",", ",", 0.75f, longPress = commaLongPress(lang)),
        KeyDef(lang.displayName, SPACE, 4.5f),
        KeyDef(".", ".", 0.75f, longPress = periodLongPress(lang)),
        KeyDef("", ENTER, 1.5f)
    )

    /**
     * Letter rows per language (1.1.7 audit vs authentic mobile
     * layouts, WP 10-unit grid kept, every row sums to 10 units
     * except 9-letter home rows centered with half-unit margins):
     * ES QWERTY + ñ home-row end; FR AZERTY (A/Z and Q/W swapped,
     * M home-row end, apostrophe key fills the W row to 10 units,
     * ù on U/M/comma long-press); DE QWERTZ (dedicated ä ö ü ß); RU ЙЦУКЕН (ё on е hold); PT QWERTY + ç home-row end; IT QWERTY with
     * à è é ì ò ù long-press and apostrophe first on comma.
     */
    fun alphaFor(lang: KbLanguage, flat: Boolean,
                 email: Boolean = false): List<List<KeyDef>> {
        if (lang == KbLanguage.EN && !email)
            return if (flat) alphaFlat else alpha
        val alt = langAlternates[lang] ?: alternates
        val (r1, r2, r3) = when (lang) {
            KbLanguage.ES -> Triple("qwertyuiop", "asdfghjklñ", "zxcvbnm")
            KbLanguage.FR -> Triple("azertyuiop", "qsdfghjklm", "wxcvbn")
            KbLanguage.DE -> Triple("qwertzuiopü", "asdfghjklöä", "yxcvbnmß")
            KbLanguage.RU -> Triple("йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю")
            KbLanguage.PT -> Triple("qwertyuiop", "asdfghjklç", "zxcvbnm")
            KbLanguage.SV -> Triple("qwertyuiop", "asdfghjklö", "zxcvbnm")
            KbLanguage.TR -> Triple("qwertyuiop", "asdfghjklş", "zxcvbnm")
            else -> Triple("qwertyuiop", "asdfghjkl", "zxcvbnm")
        }
        // FR W row has 6 letters: apostrophe (essential in French)
        // fills the row to exactly 10 units instead of stretching.
        val extra = if (lang == KbLanguage.FR)
            listOf(KeyDef("'", "'", 1f, longPress = "’‘")) else emptyList()
        val row3 = listOf(KeyDef("⇧", SHIFT, 1.5f)) +
            letterRow(r3, alt = alt) + extra +
            listOf(KeyDef("⌫", BACK, 1.5f))
        // Preserve the ten-unit grid on wider national alphabets so
        // render, hit-testing, swipe and split layouts share the same centers.
        fun fit(row: List<KeyDef>): List<KeyDef> {
            val sum = row.sumOf { it.weight.toDouble() }.toFloat()
            return if (sum > GRID_UNITS) row.map { it.copy(weight = it.weight * GRID_UNITS / sum) } else row
        }
        return listOf(
            fit(letterRow(r1, "1234567890", alt)),
            fit(letterRow(r2, alt = alt)),
            fit(row3),
            langBottomRow(lang, flat, email)
        )
    }

    // Symbol page 1 matched to WP photos: @#$%&*()-\ row,
    // page-arrow row ! ; : " ? ' _ , abc/emoji/comma/space/./enter.
    // Standard symbols audit (1.1.7): / and = on page 1 (slash
    // one tap from &123), backslash/pipe/plus/underscore page 2.
    // Every standard symbol reachable in <= 2 taps, no duplicates
    // across pages except bottom-row comma/period.
    val symbols: List<List<KeyDef>> = listOf(
        "1234567890".map { KeyDef(it.toString(), it.toString()) },
        listOf("@", "#", "$", "%", "&", "*", "(", ")", "-", "/")
            .map { KeyDef(it, it,
                longPress = when (it) {
                    "/" -> "\\|"
                    "-" -> "_–—"
                    "$" -> "€£¥₹"
                    else -> null
                }) },
        listOf(KeyDef("→", SYM2, 1.5f)) +
            listOf("!", ";", ":", "\"", "?", "'", "=").map { KeyDef(it, it) } +
            listOf(KeyDef("⌫", BACK, 1.5f)),
        bottomRow("abc", ABC)
    )

    /** Email/URL bottom slot: .com key, long-press .org/.edu/.net. */
    val dotComKey = KeyDef(".com", DOTCOM, 1.0f, longPress = ".org .edu .net")

    /** Alpha rows with the ENG/emoji slot swapped for .com (email/URL). */
    fun alphaEmail(flat: Boolean): List<List<KeyDef>> {
        val base = if (flat) alphaFlat else alpha
        val bottom = base.last().map {
            if (it.code == ENG || it.code == EMOJI) dotComKey else it
        }
        return base.dropLast(1) + listOf(bottom)
    }

    val symbols2: List<List<KeyDef>> = listOf(
        listOf("~", "`", "|", "•", "√", "π", "÷", "×", "_", "Δ")
            .map { KeyDef(it, it,
                longPress = if (it == "°") null else null) },
        listOf("£", "¥", "€", "¢", "^", "°", "{", "}", "[", "]")
            .map { KeyDef(it, it,
                longPress = when (it) {
                    "°" -> "℃℉°C°F"
                    "€" -> "₽₿"
                    else -> null
                }) },
        listOf(KeyDef("123", SYM, 1f)) +
            listOf("\\", "©", "®", "™", "✓", "<", ">", "+")
                .map { KeyDef(it, it) } +
            listOf(KeyDef("⌫", BACK, 1f)),
        bottomRow("abc", ABC)
    )

    /** Every standard symbol, for reachability tests/README. */
    val standardSymbols: List<String> = listOf(
        "/", "\\", "|", "~", "`", "^", "_", "=", "+", "<", ">",
        "[", "]", "{", "}", "(", ")", ";", ":", "'", "\"", ",", ".",
        "?", "!", "@", "#", "$", "%", "&", "*", "-")

    // Symbol pages per stock pics: abc / emoji / comma / space /
    // period / enter (ENG is on the letter page).
    val symbolsFlat: List<List<KeyDef>> =
        symbols.dropLast(1) + listOf(bottomRow("abc", ABC))
    val symbols2Flat: List<List<KeyDef>> =
        symbols2.dropLast(1) + listOf(bottomRow("abc", ABC))

    // Number pad (1.1.14): visible abc return key. Before, the
    // bottom row was , / 0 / space / enter with the space key
    // labeled with the language name, so there was no way back
    // to letters. abc sits beside comma; space and enter stay.
    val numberPad: List<List<KeyDef>> = listOf(
        listOf("1", "2", "3").map { KeyDef(it, it) } + KeyDef("⌫", BACK),
        listOf("4", "5", "6", "-").map { KeyDef(it, it) },
        listOf("7", "8", "9", ".").map { KeyDef(it, it) },
        listOf(KeyDef("abc", ABC, 1f), KeyDef(",", ",", 0.75f),
            KeyDef("0", "0", 1f), KeyDef("space", SPACE, 0.75f),
            KeyDef("", ENTER, 1f))
    )

    /** Typical documented phone editor 12-key core, with independent Android
     * utility column. Not a claim of exact original dial-pad proportions. */
    val telephonePad: List<List<KeyDef>> = listOf(
        listOf("1","2","3").map { KeyDef(it,it) } + KeyDef("⌫",BACK),
        listOf("4","5","6","+").map { KeyDef(it,it) },
        listOf("7","8","9").map { KeyDef(it,it) } + KeyDef("abc",ABC),
        listOf("*","0","#").map { KeyDef(it,it) } + KeyDef("",ENTER)
    )

    // Number row (on by default, 1.1.1): long-press gives symbols.
    val numberRow: List<KeyDef> = numberRowFor(KbLanguage.EN)

    /**
     * Number-row long-press symbols per language (1.1.7): French
     * AZERTY digit-row symbols & é " ' ( - è _ ç à, Spanish/German/
     * Portuguese/Italian physical-row sets, English !@#$%^&*().
     */
    fun numberRowFor(lang: KbLanguage): List<KeyDef> {
        val syms = when (lang) {
            KbLanguage.FR -> "&é\"'(-è_çà"
            KbLanguage.ES -> "!\"·$%&/()="
            KbLanguage.DE -> "!\"§$%&/()="
            KbLanguage.PT -> "!\"#$%&/()="
            KbLanguage.IT -> "!\"£$%&/()="
            KbLanguage.SV -> "!\"#$%&/()="
            KbLanguage.TR -> "!'+^%&/()="
            else -> "!@#$%^&*()"
        }
        return "1234567890".mapIndexed { i, ch ->
            KeyDef(ch.toString(), ch.toString(),
                longPress = syms[i].toString())
        }
    }

    // Full PC mode rows (original): function row + bottom row with
    // Ctrl / Alt / CRONCH key / arrows. Codes route to real
    // KeyEvents in the service; CRONCH key opens settings.
    const val PC_ESC = "PC_ESC"
    const val PC_CTRL = "PC_CTRL"
    const val PC_ALT = "PC_ALT"
    const val PC_WIN = "PC_WIN"
    const val PC_LEFT = "PC_LEFT"
    const val PC_RIGHT = "PC_RIGHT"
    fun pcFunctionRow(): List<KeyDef> =
        listOf(KeyDef("Esc", PC_ESC, 10f / 14f)) +
            (1..12).map { KeyDef("F$it", "PC_F$it", 10f / 14f) } +
            listOf(KeyDef("Del", "PC_DEL", 10f / 14f))
    fun pcBottomRow(lang: KbLanguage): List<KeyDef> = listOf(
        KeyDef("Ctrl", PC_CTRL, 1f),
        KeyDef("Alt", PC_ALT, 1f),
        KeyDef("🐔", PC_WIN, 1f),
        KeyDef(",", ",", 0.75f, longPress = commaLongPress(lang)),
        KeyDef(lang.displayName, SPACE, 2.75f),
        KeyDef(".", ".", 0.75f, longPress = periodLongPress(lang)),
        KeyDef("←", PC_LEFT, 0.75f),
        KeyDef("→", PC_RIGHT, 0.75f),
        KeyDef("", ENTER, 1.25f)
    )
    /** PC alpha rows: function + number + letters + PC bottom. */
    fun pcRows(lang: KbLanguage): List<List<KeyDef>> {
        val base = alphaFor(lang, flat = true)
        return listOf(pcFunctionRow(), numberRowFor(lang)) +
            base.dropLast(1) + listOf(pcBottomRow(lang))
    }

}

/** Auto-capitalize: start of field, after newline, or after sentence end + space. */
fun shouldAutoCap(textBefore: String?): Boolean {
    if (textBefore.isNullOrEmpty()) return true
    val t = textBefore
    if (t.endsWith("\n")) return true
    val trimmed = t.trimEnd(' ', '\t')
    if (trimmed.isEmpty()) return true
    val last = trimmed.last()
    if (last == '.' || last == '!' || last == '?') {
        // Only once a space (or field start) separates sentences, like WP.
        return t.length > trimmed.length
    }
    return false
}

/** Current word (letters + apostrophe) immediately before the cursor. */
/**
 * Stale composing check (1.1.11, Kyle video): tap a misspelled
 * earlier word while the last typed word is still composing.
 * The tracker must not edit the old composing region: backspace
 * deleted the t in "front" instead of acting on tapped
 * "lapyop". Composing is live only while it sits immediately
 * before the cursor.
 */
fun composingLive(composing: String, textBefore: String): Boolean =
    composing.isNotEmpty() && textBefore.endsWith(composing)

/** Selection moved outside the editor's composing region. */
fun selectionOutsideComposing(selStart: Int, selEnd: Int,
                              candStart: Int, candEnd: Int): Boolean =
    candStart >= 0 && candEnd >= candStart &&
        (selStart < candStart || selEnd > candEnd)

enum class BackspaceTarget { COMPOSING, SELECTION, SURROUNDING }
fun backspaceTarget(composing: String, textBefore: String,
                    hasSelection: Boolean): BackspaceTarget = when {
    composingLive(composing, textBefore) -> BackspaceTarget.COMPOSING
    hasSelection -> BackspaceTarget.SELECTION
    else -> BackspaceTarget.SURROUNDING
}

/** A matching suffix is not necessarily the whole lexical composing word.
 * D + committed separator deleted + composing O has editor prefix DO. End
 * that suffix in-place so replacement and prediction see the whole prefix.
 */
fun composingWholeWord(composing: String, before: String): Boolean =
    composingLive(composing, before) && currentWord(before) == composing

/** When committed text already contains a word prefix, insert new letters
 * directly rather than creating a misleading suffix-only composing region.
 * Do not guess absolute selection offsets or delete/reinsert old text.
 */
fun composeFreshWordChar(composing: String, before: String): Boolean =
    composing.isNotEmpty() || currentWord(before).isEmpty()

fun currentWord(textBefore: String?): String {
    if (textBefore.isNullOrEmpty()) return ""
    var i = textBefore.length
    while (i > 0) {
        val c = textBefore[i - 1]
        if (c.isLetter() || c == '\'') i-- else break
    }
    return textBefore.substring(i)
}

/**
 * Replace exactly the verified suffix, for editors that silently end the composing
 * region. Never trust commitText replacement semantics or append after failed deletion.
 * The callbacks are also used by host tests modeling strict and non-composing editors.
 */
fun replaceVerifiedSuffix(original: String, replacement: String,
                          readBefore: () -> String?, ready: () -> Boolean,
                          finish: () -> Boolean, delete: (Int) -> Boolean,
                          commit: (String) -> Boolean): Boolean {
    if (original.isEmpty() || !ready()) return false
    val before = readBefore() ?: return false
    if (!before.endsWith(original) || !finish() || !ready() || readBefore() != before)
        return false
    if (!delete(original.length)) return false
    val prefix = before.dropLast(original.length)
    val after = readBefore() ?: return false
    // A longer captured window can expose earlier context after deletion.
    if (after == before || (if (prefix.isEmpty()) after.isNotEmpty() else !after.endsWith(prefix)))
        return false
    if (!ready()) return false
    if (commit(replacement)) return true
    // Restore only when deletion is confirmed and the same editor has not moved.
    if (ready() && readBefore() == after) commit(original)
    return false
}

/** A readback with real editor-relative absolute selection coordinates.
 * Unlike delete-then-commit, selecting cannot remove text if the editor's
 * acknowledgement/readback is delayed. All coordinates are UTF-16 offsets. */
data class EditorSuffixReadback(val before:String,val selected:String,val after:String,
                               val start:Int,val end:Int)
fun replaceEditorSuffixBySelection(original:String,replacement:String,
    read:()->EditorSuffixReadback?, ready:()->Boolean, finish:()->Boolean,
    select:(Int,Int)->Boolean, commit:(String)->Boolean):Boolean {
    if(original.isEmpty() || !ready()) return false
    val initial=read() ?: return false
    if(initial.start!=initial.end || initial.start<original.length ||
        initial.selected.isNotEmpty() || !initial.before.endsWith(original)) return false
    if(!finish() || !ready() || read()!=initial) return false
    val start=initial.start-original.length
    if(!select(start,initial.end) || !ready()) return false
    // Verify the selection itself, not the boolean result of setSelection.
    // No deletion or insertion is attempted after an ignored/delayed request.
    val selected=read() ?: return false
    val prefix=initial.before.dropLast(original.length)
    if(selected.start!=start || selected.end!=initial.end ||
       selected.selected!=original || !selected.before.endsWith(prefix) ||
       selected.after!=initial.after) {
        // If still reporting exactly the old caret, queue a collapse at that
        // same caret to cancel a pending delayed selection, not a moved editor.
        if(ready() && selected==initial) select(initial.end,initial.end)
        return false
    }
    if(!ready()) return false
    if(commit(replacement)) return true
    // A failed commit leaves original selected. Collapse only an exactly
    // unchanged selection; never insert a speculative rollback or duplicate.
    if(ready() && read()==selected) select(initial.end,initial.end)
    return false
}

/** Long-press spacebar cursor drag: whole steps in an accumulated pixel drag. */
fun dragSteps(accumulatedPx: Float, stepPx: Float): Int {
    if (stepPx <= 0f) return 0
    return (accumulatedPx / stepPx).toInt() // truncates toward zero
}

fun editDistanceAtMostOne(a: String, b: String): Boolean {
    if (a == b) return true
    val la = a.length; val lb = b.length
    if (kotlin.math.abs(la - lb) > 1) return false
    if (la == lb) {
        var diff = 0; var first = -1; var second = -1
        for (i in 0 until la) if (a[i] != b[i]) {
            diff++; if (first < 0) first = i else second = i
            if (diff > 2) return false
        }
        if (diff == 1) return true
        // adjacent transposition, e.g. "teh" -> "the"
        return diff == 2 && second == first + 1 &&
            a[first] == b[second] && a[second] == b[first]
    }
    val short = if (la < lb) a else b
    val long = if (la < lb) b else a
    var i = 0; var j = 0; var skipped = false
    while (i < short.length && j < long.length) {
        if (short[i] == long[j]) { i++; j++ }
        else {
            if (skipped) return false
            skipped = true; j++
        }
    }
    return true
}

/** Autocorrect behavior. Default is SUGGEST: manual choose, never force. */
enum class AutocorrectMode(val id: String) {
    OFF("off"), SUGGEST("suggest"), AUTOFIX("autofix");
    companion object {
        fun fromId(id: String?): AutocorrectMode =
            values().firstOrNull { it.id == id } ?: SUGGEST
    }
}

enum class SpaceAction { KEEP_ORIGINAL, APPLY_FIX }

/** What pressing space does to a word that has a correction candidate. */
fun spaceAction(mode: AutocorrectMode, hasCorrection: Boolean): SpaceAction =
    if (mode == AutocorrectMode.AUTOFIX && hasCorrection) SpaceAction.APPLY_FIX
    else SpaceAction.KEEP_ORIGINAL

/** QWERTY adjacency for weighted substitution cost. */
object KeyboardAdjacency {
    private val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
    private val pos = HashMap<Char, Pair<Int, Int>>()
    init {
        rows.forEachIndexed { r, row -> row.forEachIndexed { c, ch -> pos[ch] = r to c } }
    }
    fun adjacent(a: Char, b: Char): Boolean {
        if (a == b) return true
        val pa = pos[a] ?: return false
        val pb = pos[b] ?: return false
        return kotlin.math.abs(pa.first - pb.first) <= 1 &&
            kotlin.math.abs(pa.second - pb.second) <= 1
    }
}

/**
 * Weighted edit distance: adjacent-key substitution and transposition
 * are cheap (common typos), other substitutions and insert/delete cost 1,
 * dropping a doubled letter is cheap.
 */
fun weightedEditDistance(a: String, b: String, adjacent: (Char, Char) -> Boolean = KeyboardAdjacency::adjacent): Double {
    // Rolling rows (1.1.11): same DP and costs, no 2D array
    // allocation per correction candidate.
    val la = a.length; val lb = b.length
    var prev2 = DoubleArray(lb + 1)
    var prev = DoubleArray(lb + 1) { it.toDouble() }
    var cur = DoubleArray(lb + 1)
    for (i in 1..la) {
        cur[0] = i.toDouble()
        for (j in 1..lb) {
            val subCost = when {
                a[i - 1] == b[j - 1] -> 0.0
                adjacent(a[i - 1], b[j - 1]) -> 0.5
                else -> 1.0
            }
            var best = minOf(
                prev[j] + 1.0,          // deletion
                cur[j - 1] + 1.0,       // insertion
                prev[j - 1] + subCost   // substitution / match
            )
            // transposition, e.g. teh -> the, recieve -> receive
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                best = minOf(best, prev2[j - 2] + 0.4)
            }
            // doubled letter typed once or extra: adress -> address shape
            if (i > 1 && a[i - 1] == a[i - 2]) best = minOf(best, prev[j] + 0.5)
            if (j > 1 && b[j - 1] == b[j - 2]) best = minOf(best, cur[j - 1] + 0.5)
            cur[j] = best
        }
        val tmp = prev2; prev2 = prev; prev = cur; cur = tmp
    }
    return if (la == 0) lb.toDouble() else prev[lb]
}

fun applyCase(original: String, candidate: String): String = when {
    original.length > 1 && original.all { !it.isLetter() || it.isUpperCase() } ->
        candidate.uppercase()
    original.firstOrNull()?.isUpperCase() == true ->
        candidate.replaceFirstChar { it.uppercaseChar() }
    else -> candidate
}

/**
 * Suggestion strip brain. Word list is in frequency order (most common
 * first) and ranking uses that order. Completions + corrections merge
 * without duplicates. Corrections are offered, never forced: the caller
 * decides by AutocorrectMode. The strip shows suggestions only; there
 * is no keep/original slot (Kyle, 1.1.1) — space keeps the typed word.
 */
/**
 * Extended dictionary tier as a sorted byte blob (1.1.7, 1M entries
 * Modern): entries sorted by lowercase form, stored as one UTF-8
 * blob + IntArray offsets (~12 MB RAM for ~975k entries vs ~150 MB
 * of String/HashSet/Pair objects). Binary-search contains/prefix,
 * capped correction scans. Canonical case (proper nouns) is kept
 * in the blob; comparisons are case-insensitive. Pure logic.
 */
class ExtendedLexicon private constructor(
    private val blob: ByteArray,
    private val offsets: IntArray
) {
    val size: Int get() = offsets.size - 1
    /** Approximate RAM: blob bytes + offset table. */
    val memoryBytes: Int get() = blob.size + offsets.size * 4

    // UTF-8 byte counts upper-bound the decoded lowercase UTF-16 lengths.
    // Cache the maximum once at construction, not in the key-tap path.
    private val maxEntryBytes: Int = run {
        var longest = 0
        for (i in 0 until size) longest = maxOf(longest, offsets[i+1] - offsets[i])
        longest
    }

    private fun lowerAt(i: Int): String =
        String(blob, offsets[i], offsets[i + 1] - offsets[i],
            Charsets.UTF_8).lowercase()

    private fun mayMatchLength(i: Int, minLen: Int, maxLen: Int): Boolean {
        val start = offsets[i]; val end = offsets[i+1]
        val bytes = end - start
        if (bytes < minLen) return false
        if (bytes <= maxLen) return true
        // ASCII length is exact; non-ASCII still uses the existing decoded
        // lowercase length check, preserving accented and other words.
        for (j in start until end) if (blob[j] < 0) return true
        return false
    }

    fun wordAt(i: Int): String =
        String(blob, offsets[i], offsets[i + 1] - offsets[i],
            Charsets.UTF_8)

    /** First index whose lowercase form is >= [key]. */
    private fun lowerBound(key: String): Int {
        var lo = 0; var hi = size
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (lowerAt(mid) < key) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun contains(wordLower: String): Boolean {
        if (size == 0) return false
        val i = lowerBound(wordLower)
        return i < size && lowerAt(i) == wordLower
    }

    /**
     * Prefix completions in alphabetical order, canonical case.
     * Scan capped so a short/common prefix never walks the tier.
     */
    fun prefixMatches(prefixLower: String, limit: Int,
                      accept: (String) -> Boolean = { true },
                      scanCap: Int = 20_000): List<String> {
        if (size == 0 || limit <= 0) return emptyList()
        val out = ArrayList<String>(limit)
        var i = lowerBound(prefixLower)
        var scanned = 0
        while (i < size && scanned < scanCap && out.size < limit) {
            val lower = lowerAt(i)
            if (!lower.startsWith(prefixLower)) break
            scanned++; i++
            if (lower.length > prefixLower.length) {
                val w = wordAt(i - 1)
                if (accept(w)) out.add(w)
            }
        }
        return out
    }

    /**
     * Correction candidates: entries starting with any of
     * [firstChars] whose length is in [minLen]..[maxLen], total
     * scan capped. Alphabetical within each first-letter range.
     */
    fun candidates(firstChars: Collection<Char>, minLen: Int,
                   maxLen: Int, cap: Int = 600): List<String> {
        // Distributed across first letters (1.1.11): the old
        // alphabetical fill spent the whole cap on the first
        // neighbor letter, so an s-word only searched a-words,
        // and gathered 12,000 to keep 600. Round-robin quotas
        // per letter, cap is the real cap.
        if (size == 0 || cap <= 0 || minLen > maxEntryBytes) return emptyList()
        val chars = firstChars.distinct()
        if (chars.isEmpty()) return emptyList()
        val quota = maxOf(1, (cap + chars.size - 1) / chars.size)
        val perChar = chars.map { ArrayList<String>() }
        val index = IntArray(chars.size) { lowerBound(chars[it].toString()) }
        // Correction callers use a..z. Binary-search each contiguous letter
        // range's end, avoiding a String allocation for every skipped entry.
        val end = IntArray(chars.size) {
            val c = chars[it]
            if (c in 'a'..'z') lowerBound((c + 1).toString()) else size
        }
        val done = BooleanArray(chars.size)
        fun fill(ci: Int, want: Int) {
            val c = chars[ci]
            while (!done[ci] && perChar[ci].size < want) {
                val i = index[ci]
                if (i >= end[ci]) { done[ci] = true; break }
                index[ci] = i + 1
                if (c in 'a'..'z' && !mayMatchLength(i, minLen, maxLen)) continue
                val lower = lowerAt(i)
                if (lower.isEmpty() || lower.first() != c) {
                    done[ci] = true; break
                }
                if (lower.length in minLen..maxLen)
                    perChar[ci].add(wordAt(i))
            }
        }
        for (ci in chars.indices) fill(ci, quota)
        var total = perChar.sumOf { it.size }
        var round = quota
        while (total < cap && done.any { !it }) {
            round += quota
            for (ci in chars.indices) {
                val before = perChar[ci].size
                fill(ci, minOf(round, before + (cap - total)))
                total += perChar[ci].size - before
                if (total >= cap) break
            }
        }
        val out = ArrayList<String>(minOf(cap, total))
        var row = 0
        while (out.size < cap) {
            var added = false
            for (ci in chars.indices) {
                if (row < perChar[ci].size && out.size < cap) {
                    out.add(perChar[ci][row]); added = true
                }
            }
            if (!added) break
            row++
        }
        return out
    }

    companion object {
        /**
         * Prebuilt blob (1.1.11): sorted entries + big-endian
         * int offsets generated at build time, so process start
         * skips sorting/encoding ~2M words. Same contents and
         * order as build() on the same entries.
         */
        fun fromBytes(blob: ByteArray, offsetsBytes: ByteArray):
            ExtendedLexicon {
            val n = offsetsBytes.size / 4
            val offsets = IntArray(n)
            for (i in 0 until n) {
                val o = i * 4
                offsets[i] = ((offsetsBytes[o].toInt() and 0xFF) shl 24) or
                    ((offsetsBytes[o + 1].toInt() and 0xFF) shl 16) or
                    ((offsetsBytes[o + 2].toInt() and 0xFF) shl 8) or
                    (offsetsBytes[o + 3].toInt() and 0xFF)
            }
            return ExtendedLexicon(blob, offsets)
        }

        fun build(entries: List<String>): ExtendedLexicon {
            val sorted = entries.filter { it.isNotBlank() }
                .sortedBy { it.lowercase() }
            val deduped = ArrayList<String>(sorted.size)
            var lastLower: String? = null
            for (e in sorted) {
                val l = e.lowercase()
                if (l != lastLower) { deduped.add(e); lastLower = l }
            }
            var total = 0
            val encoded = deduped.map {
                it.toByteArray(Charsets.UTF_8).also { b -> total += b.size }
            }
            val blob = ByteArray(total)
            val offsets = IntArray(deduped.size + 1)
            var pos = 0
            for ((i, b) in encoded.withIndex()) {
                offsets[i] = pos
                b.copyInto(blob, pos); pos += b.size
            }
            offsets[deduped.size] = pos
            return ExtendedLexicon(blob, offsets)
        }
    }
}

/**
 * Modern-only, read-only supplemental lexicon. Its two assets are stored
 * uncompressed in the APK and mapped from AssetFileDescriptor, not copied
 * into the Java heap. The original frequency/extended tiers remain intact.
 * ASCII spellings sorted case-insensitively by the build-time packer.
 */
class SupplementalLexicon private constructor(
    private val blob: java.nio.ByteBuffer,
    private val offsets: java.nio.ByteBuffer
) {
    val size: Int get() = offsets.capacity() / 4 - 1

    private fun wordAt(index: Int): String {
        val start = offsets.getInt(index * 4)
        val end = offsets.getInt((index + 1) * 4)
        val bytes = ByteArray(end - start)
        val reader = blob.asReadOnlyBuffer()
        reader.position(start)
        reader.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private fun lowerBound(key: String): Int {
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = lo + (hi - lo) / 2
            if (wordAt(mid).lowercase() < key) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun contains(key: String): Boolean {
        val lower = key.lowercase()
        val index = lowerBound(lower)
        return index < size && wordAt(index).lowercase() == lower
    }

    fun prefixMatches(key: String, limit: Int, scanCap: Int = 96): List<String> {
        if (limit <= 0 || key.length < 5) return emptyList()
        val lower = key.lowercase()
        val result = ArrayList<String>(minOf(limit, scanCap))
        var index = lowerBound(lower)
        var scanned = 0
        while (index < size && scanned++ < scanCap && result.size < limit) {
            val word = wordAt(index++)
            val candidate = word.lowercase()
            if (!candidate.startsWith(lower)) break
            if (candidate.length > lower.length) result.add(word)
        }
        return result
    }

    companion object {
        fun fromBuffers(blob: java.nio.ByteBuffer, offsets: java.nio.ByteBuffer): SupplementalLexicon {
            val data = blob.slice().asReadOnlyBuffer()
            val table = offsets.slice().asReadOnlyBuffer().order(java.nio.ByteOrder.BIG_ENDIAN)
            require(table.capacity() >= 4 && table.capacity() % 4 == 0)
            require(table.capacity() / 4 - 1 <= 3_000_000)
            require(table.getInt(0) == 0)
            var previous = 0
            for (index in 1 until table.capacity() / 4) {
                val end = table.getInt(index * 4)
                require(end <= data.capacity() && end > previous && end - previous <= 28)
                previous = end
            }
            require(previous == data.capacity())
            return SupplementalLexicon(data, table)
        }
    }
}

/** Ordinary English dictionary entries, independent of the optional tech bank. */
object RegularEnglishNames {
    val canonical = listOf("ChatGPT", "Gemini", "Claude", "Grok", "DeepSeek", "Copilot")
        .associateBy { it.lowercase() }
}

class WordList(words: List<String>, freqTierSize: Int = FREQ_TIER,
               swipeHeadCap: Int = FREQ_TIER,
               prebuiltExtended: ExtendedLexicon? = null,
               private val supplemental: SupplementalLexicon? = null,
               private val regularNames: Map<String, String> = emptyMap()) {
    /**
     * Frequency tier: the first [FREQ_TIER] entries are common words
     * and rank highest, kept as plain strings. Everything past the
     * tier (Modern: ~975k of the 1M dictionary) lives in the sorted
     * byte-blob [ExtendedLexicon] and only surfaces on longer/exact
     * prefixes and capped near-length correction scans, so everyday
     * suggestions stay clean and RAM stays sane. Loaded once in the
     * background; input list is not retained.
     */
    val freqTier: Int
    private val freqWords: List<String>
    private val swipeHead: List<String>
    private val extended: ExtendedLexicon
    val coreSize: Int get() = freqWords.size + extended.size
    val supplementalSize: Int get() = supplemental?.size ?: 0
    val size: Int get() = coreSize + supplementalSize
    /** Extended-tier RAM estimate, for reports/tests. */
    val extendedMemoryBytes: Int get() = extended.memoryBytes
    val extendedSize: Int get() = extended.size
    /** Common-tier words. Extended-tier entries include corpus typos
     *  (teh), so only freq-tier membership blocks corrections. */
    private val freqSet: Set<String>
    /** Very common words earn an exact-match strip slot (the/and/you);
     *  obscure exact prefixes (hel) do not crowd out completions. */
    private val topSet: Set<String>
    private val freqByFirst: Map<Char, List<Pair<Int, String>>>
    private val freqByPrefix2: Map<String, List<String>>

    init {
        val cleaned = words.map { it.trim() }.filter { it.isNotEmpty() }
        freqTier = minOf(freqTierSize, cleaned.size)
        val freq = ArrayList<String>(freqTier)
        val seenFreq = HashSet<String>()
        for (w in cleaned.take(freqTier)) {
            val l = w.lowercase()
            if (seenFreq.add(l)) freq.add(l)
        }
        for (name in regularNames.keys) if (seenFreq.add(name)) freq.add(name)
        freqWords = freq
        freqSet = seenFreq
        topSet = freq.take(3000).toHashSet()
        freqByFirst = freq.withIndex()
            .groupBy({ it.value.first() }, { it.index to it.value })
        freqByPrefix2 = freq.filter { it.length >= 2 }.groupBy { it.take(2) }
        val seenSwipe = HashSet<String>()
        swipeHead = (cleaned.take(swipeHeadCap).map { it.lowercase() } + regularNames.keys)
            .filter { seenSwipe.add(it) }
        extended = prebuiltExtended ?: ExtendedLexicon.build(
            cleaned.drop(freqTier).filter { it.lowercase() !in seenFreq })
    }

    private val slangCorrectionExtras by lazy {
        Slang.singleWords.filter { it !in freqSet && it.all { c -> c.isLetter() || c == '\'' } }
            .map { freqTier / 8 to it }
    }
    private val techCorrectionExtras by lazy {
        TechDict.singleTerms.filter { it.lowercase() !in freqSet }.map { freqTier / 8 to it }
    }

    fun contains(word: String): Boolean {
        val l = word.lowercase()
        return l in freqSet || extended.contains(l) || supplemental?.contains(l) == true
    }

    fun isFrequentWord(word: String): Boolean = word.lowercase() in freqSet
    fun regularCanonical(word: String): String? = regularNames[word.lowercase()]
    fun explicitCorrection(word: String): Boolean {
        val lower = word.lowercase()
        return lower in standardTypos || lower in contractions || lower == "crunch" || lower == "cronc"
    }

    fun isSupplementalOnly(word: String): Boolean {
        val lower = word.lowercase()
        return lower !in freqSet && !extended.contains(lower) && supplemental?.contains(lower) == true
    }

    /**
     * Swipe candidate pool: frequency tier with rank (Modern's
     * extended 200k tier stays out of glide decoding — shape
     * scoring over corpus typos hurts more than it helps, and
     * Legacy ships this same tier). Other languages: whole list.
     */
    val swipePool: List<Pair<String, Int>> by lazy {
        // Head 60k in frequency order (never the full 2M tier):
        // language packs rank everyday words lower (fr bonjour
        // ~49k), and decode buckets by first/last letter so
        // 60k stays fast.
        swipeHead.mapIndexed { i, w ->
            (regularNames[w] ?: w) to if (i <= FREQ_TIER) i
                else FREQ_TIER + (i - FREQ_TIER) / 3
        }
    }

    companion object {
        const val FREQ_TIER = 25_025
        // Narrow, independently authored typo exceptions. Some corpora contain
        // these misspellings as dictionary entries; user-learned literal words win.
        private val standardTypos = mapOf("teh" to "the", "recieve" to "receive",
            "adress" to "address", "becuase" to "because", "definately" to "definitely",
            "seperate" to "separate", "wierd" to "weird", "thier" to "their")
        val contractions: Map<String, String> = mapOf(
            "dont" to "don't", "cant" to "can't", "wont" to "won't",
            "im" to "I'm", "ive" to "I've", "ill" to "I'll", "id" to "I'd",
            "isnt" to "isn't", "didnt" to "didn't", "doesnt" to "doesn't",
            "havent" to "haven't", "hasnt" to "hasn't", "couldnt" to "couldn't",
            "wouldnt" to "wouldn't", "shouldnt" to "shouldn't",
            "thats" to "that's", "whats" to "what's", "youre" to "you're",
            "theyre" to "they're", "weve" to "we've", "youve" to "you've",
            "aint" to "ain't", "gonna" to "going to", "wanna" to "want to"
        )
    }

    private fun hasInternalCaps(word: String): Boolean =
        word.drop(1).any { it.isUpperCase() } &&
            !word.all { !it.isLetter() || it.isUpperCase() }

    /**
     * Ranked correction candidates for a typed word, best first, with
     * capitalization preserved. Empty for known words, learned words,
     * short words, internal-caps names, and gibberish with no near match.
     */
    fun corrections(
        wordRaw: String,
        learned: Set<String> = emptySet(),
        limit: Int = 3,
        allowOffensive: Boolean = true,
        allowSlang: Boolean = true,
        allowTech: Boolean = true,
        allowSlurs: Boolean = false,
        adjacent: (Char, Char) -> Boolean = KeyboardAdjacency::adjacent
    ): List<String> {
        val word = wordRaw.lowercase()
        if (word.length < 2) return emptyList()
        if (!word.all { it.isLetter() || it == '\'' || it == '_' }) return emptyList()
        if (hasInternalCaps(wordRaw)) return emptyList()
        if (word in learned) return emptyList()
        // Typed profanity/tech/slang is never "corrected" away.
        if (Profanity.deliberateOnly(word)) return emptyList()
        if (allowTech && TechDict.isTech(word)) return emptyList()
        if (allowSlang && Slang.isSlang(word)) return emptyList()
        val out = ArrayList<String>()
        // Other keyboards: "Did you mean crunch?" Us: "No. He meant CRONCH."
        if (word == "crunch" || word == "cronc") out.add("CRONCH")
        contractions[word]?.let { out.add(applyCase(wordRaw, it)) }
        standardTypos[word]?.takeIf { it in freqSet }?.let { out.add(applyCase(wordRaw, it)) }
        if (allowTech) TechDict.aliases[word]?.let {
            if (it !in out) out.add(it)
        }
        // The noisy extended corpus contains real typos (e.g. "teh").
        // Manual suggestions retain the frequency-tier boundary. Auto-fix
        // below checks the full dictionary with narrowly known typo exceptions.
        if (word in freqSet && out.isEmpty()) return emptyList()
        if (word.length < 3) return out.take(limit)
        val threshold = if (word.length <= 3) 1.0 else 1.6
        val scored = ArrayList<Pair<Double, String>>()
        val bucketChars = (('a'..'z').toList() + freqByFirst.keys + word.first()).distinct().sorted().filter {
            it == word.first() || adjacent(it, word.first())
        }
        // Frequency tier always; extended tier only near-length on
        // longer words, so correction search stays fast and clean.
        val extendedPool = if (word.length >= 5)
            extended.candidates(bucketChars, word.length - 1,
                word.length + 1, cap = 600).map { freqTier to it }
        else emptyList()
        val pool = bucketChars.asSequence().flatMap { freqByFirst[it].orEmpty().asSequence() } +
            extendedPool.asSequence() +
            (if (allowSlang) slangCorrectionExtras.asSequence() else emptySequence()) +
            (if (allowTech) techCorrectionExtras.asSequence() else emptySequence())
        for ((idx, w) in pool) {
            val wl = w.lowercase()
            if (wl == word) continue
            if (kotlin.math.abs(wl.length - word.length) > 2) continue
            if (wl.first() != word.first() &&
                !adjacent(wl.first(), word.first())) continue
            if (MatureLexicon.containsToken(wl) ||
                !Profanity.predictionAllowed(wl, allowOffensive, allowSlurs)) continue
            val dist = weightedEditDistance(word, wl, adjacent)
            if (dist <= threshold) {
                val effIdx = when {
                    wl in Profanity.set -> freqTier / 20
                    idx >= freqTier -> freqTier
                    else -> idx
                }
                val freqBonus = 0.3 * (1.0 - effIdx.toDouble() / maxOf(1, freqTier))
                // Canonical-case tech terms keep their case.
                val shown = regularNames[wl] ?: if (allowTech) TechDict.canonical(wl) ?: w else w
                scored.add((dist - freqBonus) to shown)
            }
        }
        scored.sortBy { it.first }
        for ((_, w) in scored) {
            val cased = if (regularNames.containsKey(w.lowercase()) || (TechDict.isTech(w) && w != w.lowercase())) w
                else applyCase(wordRaw, w)
            if (cased !in out && cased.lowercase() != word) out.add(cased)
            if (out.size >= limit) break
        }
        return out.take(limit)
    }

    /** A strong, dictionary-known multiword continuation can recover an
     * initial-character omission/substitution that the first-letter index
     * excluded. It never expands the dictionary or bypasses literal guards.
     * Manual suggestions may include a close extended-tier typo; automatic
     * correction additionally protects every known rare/extended word. */
    fun contextualCorrectionCandidate(
        wordRaw: String, learned: Set<String>, allowSlang: Boolean, allowTech: Boolean,
        adjacent: (Char, Char) -> Boolean, strongContext: List<String>, automatic: Boolean
    ): String? {
        if (strongContext.size != 1 || wordRaw.length !in 4..32 ||
            !wordRaw.all { it in 'a'..'z' || it in 'A'..'Z' || it == '\'' || it == '’' } ||
            hasInternalCaps(wordRaw) || wordRaw.all { !it.isLetter() || it.isUpperCase() }) return null
        val word = contextCanonical(wordRaw)
        if (word in learned || explicitCorrection(word) || isFrequentWord(word) ||
            (automatic && contains(word)) ||
            Profanity.isProfane(word) || Profanity.deliberateOnly(word) || MatureLexicon.containsToken(word) ||
            (allowTech && TechDict.isTech(word)) || (allowSlang && Slang.isSlang(word))) return null
        val candidate = contextCanonical(strongContext.single())
        if (candidate == word || !isFrequentWord(candidate) ||
            candidate.any { it !in 'a'..'z' && it != '\'' } ||
            Profanity.isProfane(candidate) || Profanity.deliberateOnly(candidate) ||
            MatureLexicon.containsToken(candidate)) return null
        // One plausible error only: weighted closeness plus ordinary edit
        // distance excludes two unrelated adjacent substitutions.
        if (weightedEditDistance(word,candidate,adjacent) > 1.0 ||
            weightedEditDistance(word,candidate) { _,_ -> false } > 1.0) return null
        return applyCase(wordRaw,candidate)
    }

    /** Confidence for auto-fix: only a very close top candidate qualifies. */
    fun confidentCorrection(
        wordRaw: String,
        learned: Set<String> = emptySet(),
        allowOffensive: Boolean = true,
        allowSlang: Boolean = true,
        allowTech: Boolean = true,
        allowSlurs: Boolean = false,
        adjacent: (Char, Char) -> Boolean = KeyboardAdjacency::adjacent,
        strongContext: List<String> = emptyList()
    ): String? {
        // CRONCH is offered, never forced, even in auto-fix mode.
        if (wordRaw.lowercase() == "crunch" || wordRaw.lowercase() == "cronc")
            return null
        // Tech/slang/profanity exact words are never auto-fixed away.
        val w0 = wordRaw.lowercase()
        if (Profanity.deliberateOnly(w0)) return null
        if (allowTech && TechDict.isTech(w0)) return null
        if (allowSlang && Slang.isSlang(w0)) return null
        val word = wordRaw.lowercase()
        // Never replace valid words, ambiguous contractions, or deliberate style.
        // Apostrophe variants remain available for explicit selection.
        if (word in learned || hasInternalCaps(wordRaw) ||
            (contains(word) && word !in standardTypos) ||
            word in setOf("cant", "wont", "ill", "id", "im", "ive") ||
            wordRaw.all { !it.isLetter() || it.isUpperCase() }) return null
        standardTypos[word]?.takeIf { it in freqSet }?.let { return applyCase(wordRaw, it) }
        val ranked = corrections(wordRaw, learned, 6, allowOffensive,
            allowSlang, allowTech, allowSlurs, adjacent)
        val contextual = contextualCorrectionCandidate(wordRaw,learned,allowSlang,allowTech,
            adjacent,strongContext,automatic=true)
        val top = ranked.firstOrNull() ?: return contextual
        if (Profanity.deliberateOnly(top)) return null
        if (contractions.containsKey(word))
            return top.takeIf { ' ' !in it }
        val distance = weightedEditDistance(word, top.lowercase(), adjacent)
        if (contextual != null) {
            val contextualDistance = weightedEditDistance(contextCanonical(word), contextCanonical(contextual), adjacent)
            if (contextualDistance <= distance) return contextual
            // A strong phrase contradicts a slightly closer, unrelated fix.
            // Keep the literal instead of gambling on either correction.
            if (contextualDistance <= distance + .5) return null
        }
        if (distance > 1.0 || ' ' in top) return null
        val nextDistance = ranked.drop(1).minOfOrNull {
            weightedEditDistance(word, it.lowercase(), adjacent)
        }
        // Resolve a near tie only when the mapped corpus has a dominant
        // multi-word continuation AND that continuation is an equally close,
        // familiar, non-sensitive candidate. Otherwise preserve literal text.
        if (nextDistance != null && nextDistance - distance < .25 && strongContext.size == 1) {
            val candidate = ranked.firstOrNull { it.equals(strongContext.single(), ignoreCase = true) }
            if (candidate != null && candidate.lowercase() in freqSet &&
                !Profanity.isProfane(candidate) && !MatureLexicon.containsToken(candidate) &&
                ' ' !in candidate && weightedEditDistance(word, candidate.lowercase(), adjacent) <= distance &&
                distance <= 1.0) return applyCase(wordRaw, strongContext.single())
        }
        return top.takeIf { nextDistance == null || nextDistance - distance >= .25 }
    }

    fun suggest(prefixRaw: String, limit: Int = 3): List<String> =
        suggest(prefixRaw, emptySet(), emptyList(), limit)

    /**
     * Strip suggestions while typing: learned first, exact canonical
     * tech/slang, frequency-tier completions, slang/tech/profanity
     * completions, extended-tier completions on longer prefixes,
     * then corrections as filler. Manual tap only, never forced.
     * The original typed word is never a strip entry (exact canonical
     * forms like HyperOS/TWRP are, so Kyle can tap the right case).
     */
    fun suggest(
        prefixRaw: String,
        learned: Set<String>,
        learnedOrdered: List<String>,
        limit: Int = 3,
        allowOffensive: Boolean = true,
        allowSlang: Boolean = true,
        allowTech: Boolean = true,
        allowSlurs: Boolean = false,
        includeCorrections: Boolean = true
    ): List<String> {
        val prefix = prefixRaw.lowercase()
        if (prefix.isEmpty() || limit <= 0) return emptyList()
        val out = ArrayList<String>(limit)
        val deliberateTail = ArrayList<String>(2)
        fun add(raw: String) {
            val w = regularNames[raw.lowercase()] ?: raw
            // Offensive toggle off filters profanity from every source.
            if (!Profanity.predictionAllowed(w, allowOffensive, allowSlurs, prefix) ||
                !MatureLexicon.manualAllowed(w,prefix,allowOffensive)) return
            if (Profanity.deliberateOnly(w)) {
                if (w.length > prefix.length && deliberateTail.size < 2 &&
                    deliberateTail.none { it.equals(w, ignoreCase = true) }) deliberateTail.add(w)
                return
            }
            if (out.size < limit && w.isNotBlank() &&
                out.none { it.equals(w, ignoreCase = true) }) out.add(w)
        }
        if (allowOffensive && prefix.length >= 2) {
            // Collect explicit completions independently of the normal slots.
            for (w in Profanity.singleWords) if (w.startsWith(prefix) &&
                Profanity.deliberateOnly(w)) add(w)
        }
        for (w in learnedOrdered) {
            if (w.length > prefix.length && w.startsWith(prefix)) add(w)
        }
        // Exact canonical forms first: twrp -> TWRP, hyperos -> HyperOS.
        regularNames[prefix]?.let { add(it) }
        // Only suggest the six proper names after at least three typed letters;
        // ordinary short prefixes keep their existing frequency ranking.
        if (prefix.length >= 3) for ((name, canonical) in regularNames) {
            if (name.startsWith(prefix) && name.length > prefix.length) add(canonical)
        }
        if (allowTech) TechDict.canonical(prefix)?.let { add(it) }
        if (allowTech) TechDict.aliases[prefix]?.let { add(it) }
        if (prefix in topSet && prefix.length >= 2) add(prefix)
        if (prefix.length >= 4) {
            for (w in Profanity.legitCompletions(prefix)) add(w)
        }
        if (allowSlang && prefix.length >= 3) {
            if (Slang.isSlang(prefix)) add(prefix)
            var added = 0
            for (w in Slang.singleWords) {
                if (out.size >= limit || added >= 2) break
                if (w.length > prefix.length && w.length - prefix.length <= 3 &&
                    w.startsWith(prefix)) { add(w); added++ }
            }
        }
        if (prefix.startsWith("crun") || prefix == "cronc") add("CRONCH")
        // Frequency-tier completions (common words rank highest).
        val frequentCompletions = if (prefix.length >= 2)
            freqByPrefix2[prefix.take(2)].orEmpty().asSequence()
        else freqByFirst[prefix.first()].orEmpty().asSequence().map { it.second }
        for (w in frequentCompletions) {
            if (out.size >= limit) break
            if (w.length > prefix.length && w.startsWith(prefix)) add(w)
        }
        if (allowTech) {
            for (w in TechDict.completions(prefix, 4)) add(w)
        }
        // Extended 1M tier: longer prefixes only, binary-search
        // prefix range in the blob, profanity/slur gating in add().
        if (prefix.length >= 4 && out.size < limit) {
            // Shorter completions first so legit short words
            // (niggle) are not buried by alphabetical variants.
            val cands = extended.prefixMatches(prefix, limit * 12)
                .sortedWith(compareBy(
                    { if (Profanity.isLegitException(it)) 0 else 1 },
                    { it.length }, { it }))
            for (w in cands) { if (out.size >= limit) break; add(w) }
        }
        // Service already computed corrections for the strip;
        // skip the duplicate scan there (1.1.14 delay audit).
        if (includeCorrections && out.size < limit) {
            for (c in corrections(prefixRaw, learned, limit, allowOffensive,
                allowSlang, allowTech, allowSlurs)) {
                if (c.lowercase() != prefix) add(c)
            }
        }
        // New attested rare forms and place names are explicit, manual-tap
        // fallback completions only: never candidates for swipe or correction.
        // At most two slots, and never before the existing dictionary results.
        if (prefix.length >= 5 && out.size < limit) {
            var added = 0
            // Bounded look-ahead before trimming the rare-word fallback.
            // Shorter completions are more actionable than alphabetical variants.
            for (word in rankSupplementalCompletions(prefixRaw,
                supplemental?.prefixMatches(prefix, 64, 64).orEmpty())) {
                if (out.size >= limit || added >= 2) break
                val before = out.size
                add(word)
                if (out.size > before) added++
            }
        }
        val visibleTail = deliberateTail.take(if (out.isEmpty()) minOf(2, limit) else minOf(2, maxOf(0, limit - 1)))
        return out.take(limit - visibleTail.size) + visibleTail
    }

    /** Legacy single correction, now capitalization-preserving. */
    fun correction(wordRaw: String): String? =
        corrections(wordRaw, emptySet(), 1).firstOrNull()
}

object Accents {
    // Full Windows Phone accent set (WP8/WP10M names, original values
    // approximating the documented theme colors). Blue is default so
    // the cursor nub is blue out of the box; nub follows accent.
    val all: List<Pair<String, Int>> = listOf(
        "blue" to 0xFF0078D7.toInt(),
        "lime" to 0xFFA4C400.toInt(),
        "green" to 0xFF60A917.toInt(),
        "emerald" to 0xFF008A00.toInt(),
        "teal" to 0xFF00ABA9.toInt(),
        "cyan" to 0xFF1BA1E2.toInt(),
        "cobalt" to 0xFF0050EF.toInt(),
        "indigo" to 0xFF6A00FF.toInt(),
        "violet" to 0xFFAA00FF.toInt(),
        "magenta" to 0xFFD80073.toInt(),
        "pink" to 0xFFE3008C.toInt(),
        "crimson" to 0xFFA20025.toInt(),
        "red" to 0xFFE51400.toInt(),
        "orange" to 0xFFFA6800.toInt(),
        "amber" to 0xFFF0A30A.toInt(),
        "yellow" to 0xFFE3C800.toInt(),
        "brown" to 0xFF825A2C.toInt(),
        "olive" to 0xFF6D8764.toInt(),
        "steel" to 0xFF647687.toInt(),
        "mauve" to 0xFF76608A.toInt(),
        "taupe" to 0xFF87794E.toInt(),
        "purple" to 0xFF744DA9.toInt(),
        // Extended hue families (original values), 72 total.
        "sky" to 0xFF4FC3F7.toInt(), "azure" to 0xFF2196F3.toInt(),
        "navy" to 0xFF1A237E.toInt(), "denim" to 0xFF3F51B5.toInt(),
        "periwinkle" to 0xFF8E9AAF.toInt(), "lavender" to 0xFFB39DDB.toInt(),
        "lilac" to 0xFFCE93D8.toInt(), "orchid" to 0xFFBA68C8.toInt(),
        "plum" to 0xFF8E24AA.toInt(), "grape" to 0xFF6A1B9A.toInt(),
        "wine" to 0xFF880E4F.toInt(), "raspberry" to 0xFFC2185B.toInt(),
        "rose" to 0xFFF06292.toInt(), "blush" to 0xFFF8BBD0.toInt(),
        "coral" to 0xFFFF7043.toInt(), "salmon" to 0xFFFF8A65.toInt(),
        "peach" to 0xFFFFAB91.toInt(), "apricot" to 0xFFFFCC80.toInt(),
        "gold" to 0xFFFFC107.toInt(), "honey" to 0xFFFFB300.toInt(),
        "lemon" to 0xFFFFF176.toInt(), "chartreuse" to 0xFFC0CA33.toInt(),
        "mint" to 0xFF80CBC4.toInt(), "seafoam" to 0xFFA7FFEB.toInt(),
        "jade" to 0xFF00897B.toInt(), "forest" to 0xFF2E7D32.toInt(),
        "moss" to 0xFF558B2F.toInt(), "sage" to 0xFF9CAF88.toInt(),
        "turquoise" to 0xFF26A69A.toInt(), "aqua" to 0xFF00BCD4.toInt(),
        "ice" to 0xFFB2EBF2.toInt(), "slate" to 0xFF546E7A.toInt(),
        "graphite" to 0xFF37474F.toInt(), "silver" to 0xFFB0BEC5.toInt(),
        "pearl" to 0xFFECEFF1.toInt(), "sand" to 0xFFD7CCC8.toInt(),
        "clay" to 0xFFA1887F.toInt(), "copper" to 0xFFB87333.toInt(),
        "bronze" to 0xFF8C6A3F.toInt(), "chocolate" to 0xFF5D4037.toInt(),
        "coffee" to 0xFF4E342E.toInt(), "bubblegum" to 0xFFFF80AB.toInt(),
        "hot pink" to 0xFFFF4081.toInt(), "neon green" to 0xFF00E676.toInt(),
        "electric blue" to 0xFF2979FF.toInt(),
        "ultraviolet" to 0xFF651FFF.toInt(),
        "strawberry" to 0xFFE91E63.toInt(),
        "ranch green" to 0xFF43A047.toInt(),
        "moai grey" to 0xFF757575.toInt(),
        "cronch purple" to 0xFF9C27B0.toInt()
    )
    val default: Int = all[0].second

    /** Gradient accent preset pairs (Modern/Material enter/nub). */
    val gradientPairs: List<Pair<String, Pair<Int, Int>>> = listOf(
        "Blue Violet" to (0xFF0078D7.toInt() to 0xFFAA00FF.toInt()),
        "Pink Orange" to (0xFFE3008C.toInt() to 0xFFFA6800.toInt()),
        "Teal Lime" to (0xFF00ABA9.toInt() to 0xFFA4C400.toInt()),
        "Strawberry Cream" to (0xFFE91E63.toInt() to 0xFFFFAB91.toInt()),
        "Midnight Sky" to (0xFF1A237E.toInt() to 0xFF4FC3F7.toInt()),
        "Ranch Gold" to (0xFF2E7D32.toInt() to 0xFFFFC107.toInt()),
        "Moai Pearl" to (0xFF424242.toInt() to 0xFFB0BEC5.toInt()),
        "Cronch" to (0xFF744DA9.toInt() to 0xFFE3008C.toInt())
    )
}

/** Single-color glyphs/labels use the representative color of the active gradient. */
fun gradientRepresentative(pair: Pair<Int, Int>): Int {
    fun channel(shift: Int): Int = ((pair.first ushr shift and 255) + (pair.second ushr shift and 255) + 1) / 2
    return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}
fun gradientKeyFace(enabled: Boolean, pressed: Boolean, shift: Boolean, spaceCursor: Boolean, enter: Boolean): Boolean =
    enabled && (pressed || shift || spaceCursor || enter)
/** A visible two-color wash across resting key faces, tempered against
 * each palette's original base so the labels retain strong contrast. */
fun gradientRestingPair(base: Int, pair: Pair<Int, Int>, text: Int): Pair<Int, Int> {
    fun blend(color: Int, weight: Int): Int {
        fun ch(s: Int): Int = (((base ushr s and 255) * (100-weight) +
            (color ushr s and 255) * weight + 50) / 100)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    for (strength in listOf(48, 40, 32, 24, 16, 8, 0)) {
        val a = blend(pair.first, strength); val b = blend(pair.second, strength)
        if (contrastRatio(text, a) >= 4.5 && contrastRatio(text, b) >= 4.5)
            return a to b
    }
    return base to base
}
fun gradientRowSelection(index: Int, start: Int, length: Int): Int =
    if (index in start until start + length) index - start else -1

/** Parse #RRGGBB / RRGGBB / #AARRGGBB custom accent. Null if bad. */
fun parseHexColor(text: String): Int? {
    val t = text.trim().removePrefix("#")
    if (t.length != 6 && t.length != 8) return null
    val v = t.toLongOrNull(16) ?: return null
    return if (t.length == 6) (0xFF000000L or v).toInt() else v.toInt()
}

/** Tonal palette from a seed color: 5 shades dark to light. */
fun tonalPalette(seed: Int): List<Int> {
    fun mix(c: Int, target: Int, f: Double): Int {
        fun ch(shift: Int): Int {
            val a = (c shr shift) and 0xFF
            val b = (target shr shift) and 0xFF
            return (a + (b - a) * f).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(16) shl 16) or
            (ch(8) shl 8) or ch(0)
    }
    return listOf(
        mix(seed, 0xFF000000.toInt(), 0.55),
        mix(seed, 0xFF000000.toInt(), 0.28),
        seed,
        mix(seed, 0xFFFFFFFF.toInt(), 0.35),
        mix(seed, 0xFFFFFFFF.toInt(), 0.65))
}

/** Accent readable on a background (contrast >= 3 for large UI). */
fun accentReadable(accent: Int, bg: Int): Boolean =
    contrastRatio(accent, bg) >= 3.0

/** Setup flow: picker only lists enabled IMEs, so enable must come first. */
enum class SetupStep { ENABLE, SELECT, DONE }

fun setupStep(enabled: Boolean, isDefault: Boolean): SetupStep = when {
    !enabled -> SetupStep.ENABLE
    isDefault -> SetupStep.DONE
    else -> SetupStep.SELECT
}

/** DEFAULT_INPUT_METHOD value looks like "com.example/.Service" or with full class. */
fun isOurImeId(id: String?, pkg: String): Boolean =
    !id.isNullOrEmpty() && id.startsWith("$pkg/")

fun isEnabledInList(enabledIds: List<String>, pkg: String): Boolean =
    enabledIds.any { isOurImeId(it, pkg) }


/** Keyboard + settings-app themes. Blue is the WP10M look Kyle asked for. */
enum class KbTheme(val id: String) {
    BLUE("blue"), DARK("dark"), LIGHT("light"), MATERIAL("material"),
    CONTRAST("contrast"), MIDNIGHT("midnight"),
    STRAWBERRY("strawberry"), RANCH("ranch"), MOAI("moai"),
    KITTY("kitty"), OLED("oled");
    companion object {
        fun fromId(id: String?): KbTheme = values().firstOrNull { it.id == id } ?: BLUE
    }
}

/** CRONCH-lore themes, gated by CRONCH Mode (1.1.11). */
val KbTheme.isCronch: Boolean get() = this in listOf(
    KbTheme.STRAWBERRY, KbTheme.RANCH, KbTheme.MOAI, KbTheme.KITTY)

fun themeLabel(theme: KbTheme): String = when (theme) {
    KbTheme.BLUE -> "WP Blue"; KbTheme.DARK -> "WP Dark"
    KbTheme.LIGHT -> "WP Light"; KbTheme.MATERIAL -> "Material You"
    KbTheme.CONTRAST -> "High Contrast"; KbTheme.MIDNIGHT -> "Midnight"
    KbTheme.STRAWBERRY -> "Strawberry Coquette"
    KbTheme.RANCH -> "Alpine Ranch"; KbTheme.MOAI -> "Moai Stone"
    KbTheme.KITTY -> "Hello Kitty Pink"; KbTheme.OLED -> "Modern OLED"
}

/**
 * Theme picker contents. CRONCH Mode on: every theme. Off:
 * normal themes only, CRONCH themes hidden. Material You is
 * Modern only. Picker order matches settings.
 */
fun themesForMode(cronchMode: Boolean, modern: Boolean): List<KbTheme> {
    val all = listOf(KbTheme.BLUE, KbTheme.DARK, KbTheme.LIGHT,
        KbTheme.CONTRAST, KbTheme.MIDNIGHT, KbTheme.STRAWBERRY,
        KbTheme.RANCH, KbTheme.MOAI, KbTheme.KITTY, KbTheme.OLED) +
        if (modern) listOf(KbTheme.MATERIAL) else emptyList()
    return if (cronchMode) all else all.filter { !it.isCronch }
}

fun cronchModeStatus(on: Boolean): String =
    if (on) "CRONCH Mode on. CRONCH themes are available in the theme list."
    else "CRONCH Mode off. CRONCH themes are hidden."

/**
 * Theme after a CRONCH Mode change. Turning off while a CRONCH
 * theme is active falls back to the last normal theme, else
 * WP Blue. Turning on never forces a theme change.
 */
fun themeAfterCronchMode(current: KbTheme, cronchMode: Boolean,
                         lastNormal: KbTheme?): KbTheme =
    if (cronchMode || !current.isCronch) current
    else if (lastNormal != null && !lastNormal.isCronch) lastNormal
    else KbTheme.BLUE

/**
 * One-time blue migration decision, pure for tests.
 * Returns (themeId, accentIsBlue, migratedFlag) after applying the rule:
 * not yet migrated -> blue theme + blue accent + flag set, whatever was
 * there before. Already migrated -> keep the user's current choices.
 */
/**
 * Theme resolution: Material You needs Android 12+ (SDK 31) dynamic
 * color. Below that it falls back to WP blue. Pure for tests.
 */
/** WCAG contrast ratio between two ARGB colors, pure for tests. */
fun contrastRatio(fg: Int, bg: Int): Double {
    fun lum(c: Int): Double {
        fun ch(v: Int): Double {
            val x = v / 255.0
            return if (x <= 0.03928) x / 12.92
            else Math.pow((x + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch((c shr 16) and 0xFF) +
            0.7152 * ch((c shr 8) and 0xFF) +
            0.0722 * ch(c and 0xFF)
    }
    val a = lum(fg); val b = lum(bg)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}

/**
 * Age-friendly presets (1.1.7): Simple for new/older users (big
 * keys and text, number row, suggest-only, slang/offensive off,
 * swipe + nub on, voice prominent in strip), Standard everyday
 * defaults, Power full modern (tech/slang on, full toolbar).
 * No preset ever enables the Unfiltered dictionary (opt-in only,
 * off by default) or forced autocorrect. Applying a preset sets
 * the underlying
 * toggles visibly; changing any afterwards reads as Custom.
 */
enum class KbPreset { SIMPLE, STANDARD, POWER, CUSTOM }

data class PresetSettings(
    val heightPct: Int, val labelPct: Int, val keyHeightIdx: Int,
    val stripDp: Int, val toolbar: Boolean, val numberRow: Boolean,
    val autocorrect: AutocorrectMode, val slang: Boolean,
    val tech: Boolean, val unfiltered: Boolean,
    val swipe: Boolean, val nub: Boolean
)

fun presetSettings(preset: KbPreset): PresetSettings = when (preset) {
    KbPreset.SIMPLE -> PresetSettings(120, 125, 2, 48, true, true,
        AutocorrectMode.SUGGEST, slang = false, tech = false,
        unfiltered = false, swipe = true, nub = true)
    KbPreset.POWER -> PresetSettings(100, 100, 1, 44, true, true,
        AutocorrectMode.SUGGEST, slang = true, tech = true,
        unfiltered = false, swipe = true, nub = true)
    else -> PresetSettings(100, 100, 1, 40, true, true,
        AutocorrectMode.SUGGEST, slang = true, tech = true,
        unfiltered = false, swipe = true, nub = true)
}

/** Which preset current settings match, else CUSTOM (diverged). */
fun presetFor(settings: PresetSettings): KbPreset =
    listOf(KbPreset.SIMPLE, KbPreset.STANDARD, KbPreset.POWER)
        .firstOrNull { presetSettings(it) == settings } ?: KbPreset.CUSTOM

fun resolveTheme(theme: KbTheme, sdkInt: Int): KbTheme =
    if (theme == KbTheme.MATERIAL && sdkInt < 31) KbTheme.BLUE else theme

/** Automatic theme accents match the palette's suggestion color. Explicit user
 * choices (including blue) always override these original themed defaults. */
fun themePaletteAccent(theme: KbTheme): Int? = when (theme) {
    KbTheme.STRAWBERRY -> 0xFFD98CA8.toInt()
    KbTheme.KITTY -> 0xFFA64D73.toInt()
    KbTheme.RANCH -> 0xFF9CC48C.toInt()
    KbTheme.MOAI -> 0xFFA8A29A.toInt()
    KbTheme.MIDNIGHT -> 0xFF9A9AC4.toInt()
    else -> null
}

/** Original themed gradient pairs: distinct colors within each palette. */
fun themeGradientPair(theme: KbTheme): Pair<Int, Int> = when (theme) {
    KbTheme.STRAWBERRY -> 0xFFD98CA8.toInt() to 0xFFFFBFD5.toInt()
    KbTheme.KITTY -> 0xFFA64D73.toInt() to 0xFFF18FB6.toInt()
    KbTheme.RANCH -> 0xFF70A66A.toInt() to 0xFFC4DDAA.toInt()
    KbTheme.MOAI -> 0xFF81796F.toInt() to 0xFFC7C0B6.toInt()
    KbTheme.MIDNIGHT -> 0xFF6666AC.toInt() to 0xFFB7B8E1.toInt()
    else -> Accents.gradientPairs[0].second
}

fun accentIsCustom(storedAccent: Int, explicitChoice: Boolean?): Boolean =
    explicitChoice ?: (storedAccent != Accents.default)

fun resolveStaticAccent(theme: KbTheme, storedAccent: Int, customChoice: Boolean): Int =
    if (customChoice) storedAccent else themePaletteAccent(theme) ?: Accents.default

// Alternative suggestion labels use the same accent on colored theme packs;
// neutral stock-WP suggestions retain their original subdued typography.
fun themedSuggestionColor(theme: KbTheme, effectiveAccent: Int, neutral: Int): Int =
    if (themePaletteAccent(theme) != null) effectiveAccent else neutral

/**
 * Accent resolution, pure for tests: WP themes always use the chosen
 * accent (purple stays purple everywhere, sliders included); Material
 * You uses the dynamic palette color for the current light/dark mode,
 * falling back to the chosen accent below Android 12.
 */
fun accentForTheme(theme: KbTheme, sdkInt: Int, chosenAccent: Int,
                   dynamicLight: Int, dynamicDark: Int,
                   isLight: Boolean): Int =
    if (resolveTheme(theme, sdkInt) == KbTheme.MATERIAL)
        if (isLight) dynamicLight else dynamicDark
    else chosenAccent

/** Keyboard style: WP flat square keys vs Material rounded tonal keys. */
enum class KbStyle(val id: String) {
    WP("wp"), MATERIAL("material"), MODERN("modern");
    companion object {
        fun fromId(id: String?): KbStyle = values().firstOrNull { it.id == id } ?: WP
    }
}

fun styleCornerRadiusDp(style: KbStyle): Float = when (style) {
    KbStyle.MATERIAL -> 14f // M3 expressive rounded keys
    KbStyle.MODERN -> 10f   // Modern 2026 floating card keys
    KbStyle.WP -> 0f        // Flat/Microsoft era square keys
}
/** Floating-card margin dp by style (Modern/Material float). */
fun styleFloatMarginDp(style: KbStyle): Float = when (style) {
    KbStyle.MODERN -> 6f
    KbStyle.MATERIAL -> 4f
    KbStyle.WP -> 0f
}

/**
 * One-time number-row migration (Kyle 1.1.1: "Add number row"):
 * existing installs get it turned on once, then the toggle sticks.
 * Returns (numberRowOn, migratedFlag).
 */
fun numRowMigration(current: Boolean, migrated: Boolean): Pair<Boolean, Boolean> =
    if (!migrated) true to true else current to true

fun blueMigration(currentThemeId: String?, migrated: Boolean): Triple<String, Boolean, Boolean> =
    if (!migrated) Triple(KbTheme.BLUE.id, true, true)
    else Triple(KbTheme.fromId(currentThemeId).id, false, true)

/** Shared presentation and dispatch policy from the current app's EditorInfo.
 * A text field can be multiline and still explicitly request Search/Send.
 * IME_FLAG_NO_ENTER_ACTION, not the multiline flag alone, vetoes the action.
 * Unspecified/NONE are not editor-action IDs to dispatch.
 */
enum class EnterKind { RETURN, SEARCH, SEND, DONE, GO, NEXT, PREV }
data class EditorEnterPolicy(
    val kind: EnterKind,
    val actionId: Int?,
    val customLabel: String? = null,
    val insertNewline: Boolean = false
)

fun editorEnterPolicy(imeOptions: Int, multiline: Boolean,
                      actionLabel: String? = null, actionId: Int = 0): EditorEnterPolicy {
    val allowAction = imeOptions and 0x40000000 == 0 // IME_FLAG_NO_ENTER_ACTION
    if (allowAction) {
        val custom = actionLabel?.trim()?.take(64)?.replace('\n', ' ')?.replace('\r', ' ')
            ?.takeIf { it.isNotBlank() }
        if (custom != null) return EditorEnterPolicy(EnterKind.GO, actionId, custom)
        val action = imeOptions and 0xff // IME_MASK_ACTION
        val kind = when (action) {
            2 -> EnterKind.GO
            3 -> EnterKind.SEARCH
            4 -> EnterKind.SEND
            5 -> EnterKind.NEXT
            6 -> EnterKind.DONE
            7 -> EnterKind.PREV
            else -> null
        }
        if (kind != null) return EditorEnterPolicy(kind, action)
    }
    return EditorEnterPolicy(EnterKind.RETURN, null, insertNewline = multiline)
}

fun enterKind(imeOptions: Int, multiline: Boolean): EnterKind =
    editorEnterPolicy(imeOptions, multiline).kind

/** Exactly one dispatch per tap. Never guess a submit action from app content
 * or send a second event if an explicitly requested action has been attempted.
 * In a traditional single-line or raw editor an actual Return key pair
 * handles unspecified input actions; multiline text gets a literal newline.
 */
fun dispatchEditorEnter(policy: EditorEnterPolicy, action: (Int) -> Unit,
                        newline: () -> Unit, returnKey: () -> Unit) {
    when {
        policy.actionId != null -> action(policy.actionId)
        policy.insertNewline -> newline()
        else -> returnKey()
    }
}

/**
 * Cursor drag step scale by drag speed (steps/sec): slow drag is
 * 1:1 precise, fast drag shrinks the effective step so the cursor
 * accelerates. No dead zone: scale is 1.0 at rest/slow and eases
 * down continuously. (1.1.5 latency tuning: the old curve only
 * shrank the step when one move event jumped >2 steps, which
 * coalesced touch events almost never do.)
 */
fun cursorStepScale(stepsPerSec: Float): Float = when {
    stepsPerSec <= 8f -> 1f
    stepsPerSec >= 60f -> 0.38f
    else -> 1f - (stepsPerSec - 8f) / 52f * 0.62f
}

/**
 * Blue cursor nub drag accumulator. Feed movement deltas plus
 * drag speed; get whole character steps (x) and line steps (y).
 * Base steps are small (view passes 9dp x / 16dp y at 100% cursor
 * speed) so the first character lands almost immediately once
 * engaged; velocity scaling accelerates fast drags.
 */
class CursorPad(private val stepXPx: Float, private val stepYPx: Float) {
    private var accX = 0f
    private var accY = 0f
    fun reset() { accX = 0f; accY = 0f }
    /** Returns (charSteps, lineSteps) earned by this delta. */
    fun feed(dx: Float, dy: Float,
             stepsPerSec: Float = 0f): Pair<Int, Int> {
        accX += dx; accY += dy
        val scale = cursorStepScale(stepsPerSec)
        val effX = stepXPx * scale
        // Vertical travel is deliberately unaccelerated: a line is much larger than a character.
        val effY = stepYPx
        val sx = dragSteps(accX, effX)
        val sy = dragSteps(accY, effY)
        accX -= sx * effX
        accY -= sy * effY
        return sx to sy
    }
}

/** Is a touch inside the nub's grab circle? Pure hit-test for tests. */
fun nubHit(x: Float, y: Float, cx: Float, cy: Float, grabRadius: Float): Boolean {
    val dx = x - cx; val dy = y - cy
    return dx * dx + dy * dy <= grabRadius * grabRadius
}

/**
 * Nub default position, from Kyle's WP reference photo (1.1.1): a
 * SMALL accent dot with a pale halo, low-left at the z / x / comma
 * junction — the boundary between the shift row and the bottom row,
 * about a quarter of the way across. NOT the center. Shift row is
 * shift(1.5) + z x c v b n m + back(1.5) = 10 units, so the z/x
 * boundary sits at 2.5/10 = 0.25 of the width; the dot sits just
 * right of it, over the comma key's left edge, like the photo.
 * keysTop is the top of the first row, numberRowH the extra
 * number-row height (0 when off), rowH one letter-row height.
 */
const val NUB_DEFAULT_FX = 0.26f
const val NUB_DEFAULT_FY = 0.75f
const val NUB_RIGHT_FX = 0.85f

/** Which side the fixed nub anchors to. It never moves from there. */
enum class NubSide(val id: String) {
    LEFT("left"), RIGHT("right");
    companion object {
        fun fromId(id: String?): NubSide =
            values().firstOrNull { it.id == id } ?: LEFT
    }
}

/** Fallback anchor fractions from the photographed lower-row junctions.
 * Right is deliberately asymmetric: M/Delete is at 8.5 of 10 units. */
fun nubAnchorFx(side: NubSide): Float = when (side) {
    NubSide.LEFT -> NUB_DEFAULT_FX
    NubSide.RIGHT -> NUB_RIGHT_FX
}

/**
 * Select the physical lower-row gutter, not a guessed symmetric column.
 * The referenced QWERTY board uses z/x on the left and m/Delete on the
 * right. Other writing languages/custom rows use the corresponding keys.
 * The caller uses the real rendered adjacent rectangles for x and the
 * true row boundary for y, so per-key height cannot drag the nub.
 */
fun nubJunctionIndex(row: List<KeyDef>, side: NubSide): Int? {
    val delete = row.indexOfLast { it.code == Layouts.BACK }
    if (delete < 2) return null
    val first = if (row.first().code in setOf(Layouts.SHIFT, Layouts.SYM, Layouts.SYM2)) 1 else 0
    val index = if (side == NubSide.RIGHT) delete - 1 else first
    return index.takeIf { it >= 0 && it + 1 < row.size && (side == NubSide.RIGHT || it + 1 < delete) }
}
fun nubRenderedAnchor(leftFaceRight: Float, rightFaceLeft: Float,
                      lowerRowTop: Float): Pair<Float, Float> =
    ((leftFaceRight + rightFaceLeft) / 2f) to lowerRowTop

/**
 * Fixed nub anchor (1.1.2): the nub does NOT move or follow the
 * finger. Dragging from it moves the text cursor; the dot stays at
 * this anchor. Left = z/x/comma junction per Kyle's photo. Right =
 * last letter / Delete junction, not a mirrored left position. Y is the boundary under the
 * shift row either way.
 */
fun nubAnchor(side: NubSide, contentX: Float, contentW: Float,
              keysTop: Float, rowH: Float,
              numberRowH: Float): Pair<Float, Float> =
    (contentX + contentW * nubAnchorFx(side)) to
        (keysTop + numberRowH + rowH * 3f)

fun nubDefaultAnchor(contentX: Float, contentW: Float, keysTop: Float,
                     rowH: Float, numberRowH: Float): Pair<Float, Float> =
    nubAnchor(NubSide.LEFT, contentX, contentW, keysTop, rowH, numberRowH)

/**
 * 1.1.2 migration, pure: 1.1.1 stored a movable nub position
 * (nub_fx/nub_fy). That was wrong — clear it once and start at the
 * Left anchor unless a side was already chosen. Returns
 * (side to use, clear legacy position keys, mark migrated).
 */
fun nubFixedMigration(storedSide: String?, hasLegacyPos: Boolean,
                      migrated: Boolean): Triple<NubSide, Boolean, Boolean> {
    val side = NubSide.fromId(storedSide)
    if (migrated) return Triple(side, false, false)
    return Triple(side, hasLegacyPos, true)
}

/** Tap vs drag: movement past the threshold starts a nub drag. */
fun nubDragStarted(dx: Float, dy: Float, thresholdPx: Float): Boolean =
    kotlin.math.abs(dx) > thresholdPx || kotlin.math.abs(dy) > thresholdPx

// ---------- WP grid alignment (1.1.2) ----------

/**
 * Uniform WP key grid: every letter/symbol row lives on 10 units.
 * Q/number rows: 10 keys x 1 unit, flush edges. A row: 9 keys x 1
 * unit centered with a half-unit margin each side (staggered, same
 * key width as Q row — not stretched). Z row: shift 1.5 + 7 letters
 * + backspace 1.5 = 10. Bottom: 1.5+1+0.75+4.5+0.75+1.5 = 10.
 */
const val GRID_UNITS = 10f

/** Leading offset in units so a row sits on the 10-unit grid. */
fun gridOffsetUnits(rowWeightSum: Float): Float =
    maxOf(0f, (GRID_UNITS - rowWeightSum) / 2f)

/** Units a row may occupy after its grid offset (A row: 9). */
fun gridAvailableUnits(rowWeightSum: Float): Float =
    GRID_UNITS - 2f * gridOffsetUnits(rowWeightSum)

/**
 * Row renormalization for per-key width overrides: effective weight
 * = base weight x width%, then scaled so the row total is exactly
 * the available grid units. Keyboard can never overflow; widening
 * one key narrows its row-mates. No overrides = exact WP grid.
 */
fun renormalizedUnits(weights: List<Float>, widthPcts: List<Int>,
                      availableUnits: Float): List<Float> {
    if (weights.isEmpty()) return emptyList()
    val eff = weights.mapIndexed { i, w ->
        w * KeyOverride.clampWidth(widthPcts.getOrElse(i) { 100 }) / 100f
    }
    val total = eff.sum()
    if (total <= 0f) return weights.map { availableUnits / weights.size }
    return eff.map { it * availableUnits / total }
}

// ---------- Per-key adjustments (1.1.2 Keys editor) ----------

/** One key's size overrides, percent of its WP-grid size. */
data class KeyOverride(val widthPct: Int = 100, val heightPct: Int = 100,
                       val labelPct: Int = 100) {
    val isDefault: Boolean
        get() = widthPct == 100 && heightPct == 100 && labelPct == 100
    fun clamped(): KeyOverride = KeyOverride(
        clampWidth(widthPct), clampHeight(heightPct), clampLabel(labelPct))
    companion object {
        const val WIDTH_MIN = 70; const val WIDTH_MAX = 150
        const val HEIGHT_MIN = 70; const val HEIGHT_MAX = 130
        const val LABEL_MIN = 70; const val LABEL_MAX = 150
        fun clampWidth(v: Int) = v.coerceIn(WIDTH_MIN, WIDTH_MAX)
        fun clampHeight(v: Int) = v.coerceIn(HEIGHT_MIN, HEIGHT_MAX)
        fun clampLabel(v: Int) = v.coerceIn(LABEL_MIN, LABEL_MAX)
    }
}

/**
 * Override storage, local prefs string: "code|w|h|l;code|w|h|l".
 * Only non-default keys are stored. Codes with | or ; (symbol-page
 * keys) are not editable and are skipped on encode/decode.
 */
object KeyOverrides {
    fun encode(map: Map<String, KeyOverride>): String =
        map.entries.filter { !it.value.isDefault && '|' !in it.key && ';' !in it.key }
            .sortedBy { it.key }
            .joinToString(";") { (k, v) ->
                val c = v.clamped(); "$k|${c.widthPct}|${c.heightPct}|${c.labelPct}"
            }

    fun decode(s: String?): Map<String, KeyOverride> {
        if (s.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, KeyOverride>()
        for (part in s.split(';')) {
            val f = part.split('|')
            if (f.size != 4 || f[0].isEmpty()) continue
            val w = f[1].toIntOrNull() ?: continue
            val h = f[2].toIntOrNull() ?: continue
            val l = f[3].toIntOrNull() ?: continue
            val ov = KeyOverride(w, h, l).clamped()
            if (!ov.isDefault) out[f[0]] = ov
        }
        return out
    }

    /** Set or clear one key. Default values remove the entry. */
    fun with(map: Map<String, KeyOverride>, code: String,
             ov: KeyOverride): Map<String, KeyOverride> {
        val out = LinkedHashMap(map)
        if (ov.isDefault) out.remove(code) else out[code] = ov.clamped()
        return out
    }
}

/** Row height overrides, percent. Row ids: number/top/home/z/bottom. */
object RowHeights {
    val IDS = listOf("number", "top", "home", "z", "bottom", "function")
    const val MIN = 70; const val MAX = 130
    fun clamp(v: Int) = v.coerceIn(MIN, MAX)
    fun encode(map: Map<String, Int>): String =
        IDS.filter { (map[it] ?: 100) != 100 }
            .joinToString(";") { "$it:${clamp(map[it]!!)}" }
    fun decode(s: String?): Map<String, Int> {
        if (s.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        for (part in s.split(';')) {
            val f = part.split(':')
            if (f.size != 2 || f[0] !in IDS) continue
            val v = f[1].toIntOrNull() ?: continue
            val c = clamp(v)
            if (c != 100) out[f[0]] = c
        }
        return out
    }
    fun with(map: Map<String, Int>, id: String, pct: Int): Map<String, Int> {
        val out = LinkedHashMap(map)
        if (clamp(pct) == 100) out.remove(id) else out[id] = clamp(pct)
        return out
    }
    /** Row id for an alpha-page row index (number row shifts ids). */
    fun pcRowId(index: Int): String = if (index == 0) "function" else alphaRowId(index - 1, true)
    fun alphaRowId(index: Int, numberRowOn: Boolean): String {
        val i = if (numberRowOn) index else index + 1
        return if (i in 0..4) IDS[i] else "bottom"
    }
}

// ---------- Cursor drag must never close the keyboard ----------

enum class CursorDragEnd { UP, CANCEL }

/**
 * Cursor-drag state (nub or hold-space). Ending a drag — release,
 * cancel, fast downward fling, anything — never hides the keyboard.
 * The view consumes every touch and asks the parent not to
 * intercept, so system swipe-to-dismiss cannot steal the drag.
 */
class CursorDragState {
    var active: Boolean = false
        private set
    fun start() { active = true }
    /** Returns whether to hide the keyboard. Always false. */
    fun end(kind: CursorDragEnd): Boolean {
        active = false
        return false
    }
}

/**
 * Strip model (1.1.1): suggestions only, no keep/original slot.
 * Corrections first, then completions, deduped case-insensitively,
 * capped. Space keeping the typed word is spaceAction's job, not a
 * strip entry.
 */
fun stripSuggestions(corrections: List<String>, completions: List<String>,
                     typedWord: String = "", limit: Int = 3): List<String> {
    val out = ArrayList<String>(limit)
    for (w in corrections + completions) {
        if (out.size >= limit) break
        if (w.isBlank() || w.equals(typedWord, ignoreCase = true)) continue
        if (out.none { it.equals(w, ignoreCase = true) }) out.add(w)
    }
    return out
}

/**
 * Normal corrections and completions always precede deliberately typed
 * offensive words. No short-prefix promotion or fuzzy offensive correction.
 */
fun stripSuggestionsUnfiltered(corrections: List<String>,
                               completions: List<String>,
                               typedWord: String,
                               limit: Int = 10,
                               unfiltered: Boolean): List<String> {
    if (limit <= 0) return emptyList()
    val ordinary = (corrections + completions).filterNot(Profanity::deliberateOnly)
    val tail = completions.filter {
        Profanity.deliberateOnly(it) &&
            Profanity.predictionAllowed(it, unfiltered, unfiltered, typedWord)
    }.filterNot { it.equals(typedWord, true) }.distinctBy { it.lowercase() }
        .take(if (ordinary.isEmpty()) minOf(2, limit) else minOf(2, maxOf(0, limit - 1)))
    return stripSuggestions(ordinary, emptyList(), typedWord, limit-tail.size) + tail
}

/**
 * Left/width fractions for a non-grid key row (number pad),
 * mirroring KeyboardView.addRow weight math including the
 * wide-space adjustment. Pure so ABC hit bounds are testable:
 * the abc key owns [left, left+width) of the content width.
 */
fun keyRowFractions(row: List<KeyDef>,
                    adjSpaceWide: Boolean = false):
        List<Pair<Float, Float>> {
    fun wOf(def: KeyDef): Float = if (!adjSpaceWide) def.weight
        else when (def.code) {
            Layouts.SPACE -> def.weight + 1.6f
            ",", "." -> maxOf(0.55f, def.weight - 0.25f)
            else -> def.weight
        }
    val weights = row.map { wOf(it) }
    val sum = weights.sum()
    if (sum <= 0f) return row.map { 0f to 0f }
    var x = 0f
    return weights.map { w ->
        val frac = w / sum
        val span = x to frac
        x += frac
        span
    }
}

/** One-handed layout math: content width + left offset for a mode. */
fun oneHandGeometry(totalWidth: Float, mode: Int): Pair<Float, Float> = when (mode) {
    1 -> (totalWidth * 0.82f) to 0f                 // anchored left
    2 -> (totalWidth * 0.82f) to (totalWidth * 0.18f) // anchored right
    else -> totalWidth to 0f
}

// ---------- Clipboard history (local only, pure logic) ----------

data class ClipEntry(val text: String, val pinned: Boolean, val ts: Long)

/** Escaped serialization; callable on a snapshot off the UI thread. */
fun encodeClipEntries(entries: List<ClipEntry>): String =
    entries.joinToString("\u0002") { e ->
        (if (e.pinned) "1" else "0") + "\u0001" + e.ts + "\u0001" +
            e.text.replace("\\", "\\\\")
                .replace("\u0001", "\\a").replace("\u0002", "\\b")
    }

/**
 * Clipboard history: newest first, deduped, capped. Pinned entries sit
 * on top, survive clear, and are never evicted by the cap. Stored text
 * is capped per clip so one huge copy cannot bloat app storage.
 */
class ClipboardHistory(
    private val cap: Int = 30,
    val maxClipChars: Int = 10_000
) {
    private val entries = ArrayList<ClipEntry>()

    fun add(raw: String?, nowMs: Long): Boolean {
        val text = raw?.take(maxClipChars) ?: return false
        if (text.isBlank()) return false
        val existing = entries.firstOrNull { it.text == text }
        if (existing != null) {
            entries.remove(existing)
            entries.add(0, existing.copy(ts = nowMs))
        } else {
            entries.add(0, ClipEntry(text, pinned = false, ts = nowMs))
        }
        // Evict oldest unpinned beyond cap; pinned are never evicted.
        while (entries.size > cap) {
            val idx = entries.indexOfLast { !it.pinned }
            if (idx < 0) break
            entries.removeAt(idx)
        }
        return true
    }

    fun togglePin(text: String): Boolean {
        val i = entries.indexOfFirst { it.text == text }
        if (i < 0) return false
        entries[i] = entries[i].copy(pinned = !entries[i].pinned)
        return true
    }

    fun delete(text: String): Boolean = entries.removeAll { it.text == text }

    /** Clears unpinned history. Pinned clips stay. */
    fun clearHistory() { entries.removeAll { !it.pinned } }

    /** Pinned first (newest first), then the rest (newest first). */
    fun ordered(): List<ClipEntry> =
        entries.filter { it.pinned } + entries.filter { !it.pinned }

    val size: Int get() = entries.size
    fun isEmpty(): Boolean = entries.isEmpty()

    // Simple escaped serialization for SharedPreferences. No JSON dep.
    fun encode(): String = encodeClipEntries(entries)

    companion object {
        fun decode(s: String?): ClipboardHistory {
            val h = ClipboardHistory()
            if (s.isNullOrEmpty()) return h
            for (part in s.split("\u0002")) {
                val f = part.split("\u0001", limit = 3)
                if (f.size < 3) continue
                // Single-pass unescape: chained replaces would misread
                // an escaped backslash followed by a/b.
                val sb = StringBuilder()
                var i = 0
                val raw = f[2]
                while (i < raw.length) {
                    if (raw[i] == '\\' && i + 1 < raw.length) {
                        when (raw[i + 1]) {
                            '\\' -> { sb.append('\\'); i += 2 }
                            'a' -> { sb.append('\u0001'); i += 2 }
                            'b' -> { sb.append('\u0002'); i += 2 }
                            else -> { sb.append(raw[i]); i++ }
                        }
                    } else { sb.append(raw[i]); i++ }
                }
                val text = sb.toString().take(h.maxClipChars)
                if (text.isNotBlank()) {
                    h.entries.add(ClipEntry(text, f[0] == "1", f[1].toLongOrNull() ?: 0L))
                }
            }
            return h
        }
    }
}

// ---------- Learned words (local only, pure logic) ----------
fun learnedPreferenceKey(base: String, lang: KbLanguage): String =
    if (lang == KbLanguage.EN) base else base + "_" + lang.code

/** A reset applies while an IME is already alive; never save stale in-memory words back. */
class LearnedResetTracker(initial: Long = 0L) {
    private var revision = initial
    fun consume(current: Long): Boolean {
        if (current == revision) return false
        revision = current
        return true
    }
}

/** The tap after a gesture-committed separator and ordinary double-space
 * use the same rule. Never treat a clock reset, first tap, or secure/URL
 * editor as an instruction to replace a user's typed space. */
fun doubleSpacePeriodWanted(enabled: Boolean, before: String, lastTapMs: Long,
                            nowMs: Long, allowTextPunctuation: Boolean = true): Boolean =
    enabled && allowTextPunctuation && lastTapMs > 0L &&
        nowMs - lastTapMs in 0 until 450L && before.endsWith(" ") &&
        before.length >= 2 && before[before.length - 2].isLetter()


/**
 * Words Kyle actually types. A word is learned after repeat use
 * (2 commits) or immediately via long-press add. Learned words are
 * suggested and exempt from autocorrect. Capped, clearable.
 */
class LearnedWords(private val cap: Int = 500) {
    private val counts = LinkedHashMap<String, Int>()
    private val probation = LinkedHashMap<String, Int>()
    private var learnedCache: List<String>? = null
    init { require(cap > 0) }
    private fun clean(word: String): String? {
        val w = word.lowercase().trim().replace('’', '\'')
        if (w.length < 2 || w.length > 24) return null
        if (!w.all { it.isLetter() || it == '\'' }) return null
        return w
    }
    fun observe(word: String): Boolean {
        val w = clean(word) ?: return false
        val old = counts[w]
        if (old != null) {
            counts.remove(w); counts[w] = if (old < Int.MAX_VALUE) old + 1 else old
            learnedCache = null; return true
        }
        if (probation.remove(w) != null) { promote(w, 2); return true }
        probation[w] = 1
        while (probation.size > 128) probation.remove(probation.keys.first())
        return false
    }
    private fun promote(w: String, n: Int) {
        probation.remove(w)
        counts.remove(w)
        while (counts.size >= cap) {
            val victim = counts.entries.minByOrNull { it.value }?.key ?: break
            counts.remove(victim)
        }
        counts[w] = n.coerceAtLeast(2); learnedCache = null
    }
    fun addNow(word: String): Boolean {
        val w = clean(word) ?: return false
        promote(w, counts[w] ?: 2); return true
    }
    fun isLearned(word: String): Boolean = clean(word)?.let { it in counts } == true
    fun learned(): List<String> = learnedCache ?: counts.entries.sortedByDescending { it.value }
        .map { it.key }.also { learnedCache = it }
    fun suggest(prefixRaw: String, limit: Int = 3): List<String> {
        val prefix = prefixRaw.lowercase().replace('’', '\'')
        if (prefix.isEmpty()) return emptyList()
        return learned().filter { it.length > prefix.length && it.startsWith(prefix) }.take(limit)
    }
    fun clear() { counts.clear(); probation.clear(); learnedCache = null }
    val learnedCount: Int get() = counts.size
    fun encode(): String = (counts.entries.asSequence() + probation.entries.asSequence())
        .joinToString("\n") { "${it.key}\t${it.value}" }
    companion object {
        fun decode(s: String?): LearnedWords {
            val l = LearnedWords()
            if (s.isNullOrEmpty()) return l
            for (line in s.split("\n")) {
                val f = line.split("\t")
                if (f.size != 2) continue
                val n = f[1].toIntOrNull() ?: continue
                val w = l.clean(f[0]) ?: continue
                if (n >= 2) l.promote(w, n)
                else if (n == 1 && w !in l.counts) {
                    l.probation[w] = 1
                    while (l.probation.size > 128) l.probation.remove(l.probation.keys.first())
                }
            }
            return l
        }
    }
}

/** Recent emojis: newest first, deduped, capped. */
fun pushRecentEmoji(recent: List<String>, emoji: String, cap: Int = 32): List<String> =
    (listOf(emoji) + recent.filter { it != emoji }).take(cap)


/** Common profanity, gated by Unfiltered dictionary (off by default). */
/**
 * Emoji suggestions: typed keyword -> emoji for the strip end.
 * Exact match (case-insensitive), plus unambiguous prefix of 3+
 * letters. Curated offline keyword dictionary; glyphs come from the
 * system emoji font. Kyle: crunch -> chicken.
 */
object EmojiKeywords {
    private val original: Map<String, String> = mapOf(
        "chicken" to "🐔", "cronch" to "🐔", "crunch" to "🐔", "hen" to "🐔",
        "rooster" to "🐓", "egg" to "🥚", "eggs" to "🥚", "chick" to "🐤",
        "fire" to "🔥", "hot" to "🔥", "lit" to "🔥", "flame" to "🔥",
        "love" to "❤️", "heart" to "❤️", "kiss" to "💋", "lips" to "💋",
        "pizza" to "🍕", "beer" to "🍺", "coffee" to "☕", "tea" to "🍵",
        "cat" to "🐱", "kitty" to "🎀", "dog" to "🐶", "puppy" to "🐶",
        "money" to "💵", "cash" to "💵", "dollar" to "💵", "rich" to "🤑",
        "glitter" to "✨", "sparkle" to "✨", "sparkles" to "✨", "shine" to "✨",
        "bow" to "🎀", "pink" to "🎀", "cute" to "🥰", "pretty" to "💅",
        "phone" to "📱", "car" to "🚗", "music" to "🎵", "song" to "🎵",
        "game" to "🎮", "gaming" to "🎮", "sleep" to "😴", "tired" to "😴",
        "happy" to "😊", "sad" to "😢", "cry" to "😭", "laugh" to "😂",
        "lol" to "😂", "funny" to "😂", "angry" to "😡", "mad" to "😡",
        "cool" to "😎", "wow" to "😮", "think" to "🤔", "shrug" to "🤷",
        "wave" to "👋", "hello" to "👋", "hi" to "👋", "bye" to "👋",
        "thanks" to "🙏", "please" to "🙏", "pray" to "🙏", "yes" to "👍",
        "no" to "👎", "ok" to "👌", "good" to "👍", "bad" to "👎",
        "star" to "⭐", "moon" to "🌙", "sun" to "☀️", "rain" to "🌧️",
        "snow" to "❄️", "cloud" to "☁️", "rainbow" to "🌈", "flower" to "🌸",
        "rose" to "🌹", "tree" to "🌳", "leaf" to "🍃", "earth" to "🌍",
        "world" to "🌍", "ocean" to "🌊", "beach" to "🏖️", "party" to "🎉",
        "birthday" to "🎂", "cake" to "🎂", "gift" to "🎁", "balloon" to "🎈",
        "burger" to "🍔", "fries" to "🍟", "taco" to "🌮", "sushi" to "🍣",
        "apple" to "🍎", "banana" to "🍌", "strawberry" to "🍓", "cherry" to "🍒",
        "peach" to "🍑", "watermelon" to "🍉", "lemon" to "🍋", "orange" to "🍊",
        "wine" to "🍷", "whiskey" to "🥃", "milk" to "🥛", "water" to "💧",
        "fish" to "🐟", "bird" to "🐦", "pig" to "🐷",
        "cow" to "🐮", "horse" to "🐴", "bear" to "🐻", "panda" to "🐼",
        "frog" to "🐸", "snake" to "🐍", "turtle" to "🐢", "butterfly" to "🦋",
        "bee" to "🐝", "ant" to "🐜", "spider" to "🕷️", "crab" to "🦀",
        "soccer" to "⚽", "basketball" to "🏀", "football" to "🏈", "baseball" to "⚾",
        "tennis" to "🎾", "golf" to "⛳", "trophy" to "🏆", "medal" to "🏅",
        "plane" to "✈️", "train" to "🚆", "bike" to "🚲", "boat" to "⛵",
        "house" to "🏠", "home" to "🏠", "school" to "🏫", "work" to "💼",
        "book" to "📚", "pencil" to "✏️", "camera" to "📷", "photo" to "📸",
        "computer" to "💻", "keyboard" to "⌨️", "robot" to "🤖", "alien" to "👽",
        "ghost" to "👻", "skull" to "💀", "devil" to "😈", "angel" to "😇",
        "crown" to "👑", "queen" to "👑", "king" to "👑", "diamond" to "💎",
        "ring" to "💍", "dress" to "👗", "shoes" to "👠", "hat" to "🎩",
        "glasses" to "👓", "watch" to "⌚", "key" to "🔑", "lock" to "🔒",
        "bomb" to "💣", "gun" to "🔫", "knife" to "🔪", "hammer" to "🔨",
        "wrench" to "🔧", "gear" to "⚙️", "battery" to "🔋", "bulb" to "💡",
        "idea" to "💡", "bell" to "🔔", "ball" to "⚽",
        "guitar" to "🎸", "piano" to "🎹", "drums" to "🥁", "mic" to "🎤",
        "movie" to "🎬", "tv" to "📺", "radio" to "📻", "headphones" to "🎧",
        "winter" to "❄️", "summer" to "☀️", "spring" to "🌸", "fall" to "🍂",
        "night" to "🌙", "morning" to "🌅", "breakfast" to "🍳",
        "lunch" to "🥪", "dinner" to "🍽️", "snack" to "🍿", "popcorn" to "🍿",
        "candy" to "🍬", "chocolate" to "🍫", "cookie" to "🍪", "donut" to "🍩",
        "icecream" to "🍦", "honey" to "🍯", "cheese" to "🧀", "bread" to "🍞",
        "bacon" to "🥓", "steak" to "🥩", "shrimp" to "🍤", "penguin" to "🐧", "owl" to "🦉", "eagle" to "🦅", "duck" to "🦆",
        "wolf" to "🐺", "fox" to "🦊", "lion" to "🦁", "tiger" to "🐯",
        "monkey" to "🐵", "elephant" to "🐘", "whale" to "🐳", "shark" to "🦈",
        "octopus" to "🐙", "snail" to "🐌", "ladybug" to "🐞", "worm" to "🪱",
        "wink" to "😉", "smile" to "😊", "grin" to "😁",
        "sleepy" to "🥱", "sick" to "🤒", "mask" to "😷", "clown" to "🤡",
        "poop" to "💩", "eyes" to "👀", "eye" to "👁️", "brain" to "🧠",
        "muscle" to "💪", "strong" to "💪", "flex" to "💪", "clap" to "👏",
        "point" to "👉", "peace" to "✌️", "rock" to "🤘", "metal" to "🤘",
        "check" to "✅", "cross" to "❌", "warning" to "⚠️", "stop" to "🛑",
        "question" to "❓", "exclaim" to "❗", "hundred" to "💯", "perfect" to "💯",
        "rocket" to "🚀", "space" to "🚀", "planet" to "🪐", "comet" to "☄️",
        "moai" to "🗿", "slay" to "💅", "coop" to "🐔", "farm" to "🚜",
        "truck" to "🛻", "tesla" to "🚗", "gas" to "⛽", "road" to "🛣️"
    )

    // Curated offline aliases, grouped by emoji. Original mappings win on
    // conflicts to preserve familiar behavior (especially CRONCH).
    private val expanded = """
        😀 grin grinning cheerful delighted
        😃 excited excitement
        😄 smiling joyful joy
        😆 giggle giggling laughter hilarious
        😂 laughing lmao rofl lolol haha hahaha
        🤣 rolling hysterical
        🥹 grateful touched emotional
        🥲 bittersweet relieved
        🙃 upside irrational sarcasm sarcastic
        🫠 melt melting awkward
        🥰 adore adored affectionate affection
        😍 crush obsessed hearteyes
        🤩 starstruck amazed amazing
        😘 kisses kissing smooch
        😚 smooches
        😋 yummy delicious tasty
        😛 tongue
        😜 silly goofy
        🤪 crazy wild zany
        🤗 hug hugs hugging embrace
        🤭 giggled oops
        🫣 peeking peek
        🤫 shush silence quiet
        🤔 thinking thoughtful pondering curious
        🫡 salute saluting respect
        🤐 zipped secret
        🤨 skeptical suspicious
        😐 neutral meh
        😑 expressionless
        😶 speechless mute
        😏 smirk smirking smug
        🙄 eyeroll whatever
        😬 cringe cringing nervous
        😮 surprise surprised
        😯 startled
        😳 blushing blush embarrassed
        😱 shocked shock scream screaming
        😰 anxious anxiety sweating
        😥 disappointed
        😢 tears tear sadness unhappy
        😭 crying sobbing sob cried
        😔 pensive regret
        😪 exhausted drowsy
        🤤 drool drooling
        😴 sleeping bedtime asleep nap snooze
        🤧 sneeze sneezing allergies
        🤒 fever ill sickness
        🤕 injured bandage injury
        🤢 nauseous nausea sickly
        🤮 vomit vomiting puke
        🥵 overheating sweaty
        🥶 freezing frozen cold chilly
        🥴 woozy dizzy
        😵‍💫 confused confusion
        🤯 mindblown blown
        🤠 cowboy cowgirl yeehaw
        🥳 celebrate celebrating celebration congratulations congrats festive
        🥸 disguise
        😎 sunglasses swag stylish
        🤓 nerd geek nerdy
        🧐 inspect monocle
        🫤 unsure uncertain
        🥺 pleading pleaseee
        😞 dejected
        😟 worried worry
        😩 weary
        😤 frustrated frustration huff
        😡 pissed furious rage angry
        🤬 cursing swearing
        😇 innocent halo
        👋 waving goodbye greetings hey
        🤝 handshake agreement deal
        ✌️ victory peaceout
        🤞 fingerscrossed luck
        🫶 appreciation hearthands
        🙌 hooray yay yippee
        👏 applause bravo clapping
        🙏 thankful gratitude praying thankyou
        👍 awesome approval approve thumbsup
        👎 dislike disapprove
        👌 okay alright
        ✊ solidarity fist
        🖖 vulcan spock
        🤙 shaka aloha
        👈 left
        👉 right
        👆 upwards
        👇 downwards
        ❤️ hearts loving beloved
        💖 sparklingheart
        💕 romance romantic
        💔 heartbreak heartbroken breakup
        💞 affection
        💘 cupid
        💌 valentine valentines loveletter
        🩷 pinkheart
        💜 purpleheart
        💙 blueheart
        🖤 blackheart
        🤍 whiteheart
        💚 greenheart
        🐔 chickens hens poultry
        🐓 roosters cockerel
        🐣 hatching hatch hatchling
        🐥 chicks hatchlings
        🐧 penguins waddle
        🦀 crabs crustacean crabby
        🦞 lobster lobsters
        🦐 prawns prawn
        🦑 squid squids calamari
        🐙 octopi
        🪼 jellyfish
        🦪 oyster oysters
        🦭 seal seals
        🦦 otter otters
        🦫 beaver beavers
        🦥 sloth sloths
        🦔 hedgehog hedgehogs
        🦝 raccoon raccoons
        🦨 skunk
        🐿️ squirrel squirrels
        🐇 rabbit rabbits bunny bunnies
        🐈 cats kitten kittens feline
        🐕 dogs puppies canine
        🐩 poodle
        🐭 mouse mice
        🐀 rat rats
        🐹 hamster
        🐨 koala
        🐻 bears
        🐼 pandas
        🐯 tigers
        🦁 lions
        🐺 wolves
        🦊 foxes
        🐮 cattle cows
        🐷 pigs piggy
        🐑 sheep lamb
        🐐 goat goats
        🐴 horses pony
        🐎 racinghorse
        🫏 donkey
        🐘 elephants
        🦒 giraffe giraffes
        🦓 zebra zebras
        🦏 rhinoceros rhino
        🦛 hippo hippopotamus
        🦘 kangaroo
        🦙 llama alpaca
        🐪 camel
        🦬 bison
        🦌 deer
        🦄 unicorn unicorns
        🐉 dragon dragons
        🦕 dinosaur dinosaurs
        🦖 trex
        🐊 crocodile alligator
        🐍 snakes serpent
        🐢 turtles tortoise
        🦎 lizard gecko
        🐸 frogs
        🐳 whales
        🐬 dolphin dolphins
        🐠 tropicalfish
        🐡 pufferfish
        🦈 sharks
        🐚 shell seashell
        🪸 coral reef
        🦆 ducks duckling
        🦢 swan
        🪿 goose geese
        🦩 flamingo
        🦜 parrot parrots
        🦚 peacock
        🦃 turkey
        🦅 eagles
        🦉 owls
        🦇 bat bats
        🕊️ dove
        🪶 feather feathers
        🐝 bees bumblebee
        🦋 butterflies
        🐛 caterpillar bug bugs
        🪲 beetle
        🪰 fly flies
        🦟 mosquito
        🦗 cricket grasshopper
        🐜 ants
        🕸️ cobweb web
        🦂 scorpion scorpions
        🐌 snails
        🐾 paws paw pawprint
        🌱 seedling sprout
        🌿 herbs herb
        🍀 clover lucky
        🌵 cactus cacti
        🌴 palm palms
        🌲 pine evergreen
        🌳 forest woods trees
        🍁 maple autumn
        🍂 leaves foliage
        🍄 mushroom mushrooms
        🌻 sunflower sunflowers
        🌷 tulip tulips
        🌺 hibiscus
        🌼 daisy daisies blossom
        💐 bouquet
        🪷 lotus
        🌾 wheat grain
        🪴 plant plants gardening
        🪵 wood log lumber
        🪨 stone boulder
        🗿 statue moais
        ⛰️ mountain mountains
        🏔️ summit
        🌋 volcano eruption
        🏜️ desert
        🏝️ island islands
        🌊 waves tsunami
        💧 droplet droplets
        ☔ umbrella
        🌧️ raining rainy drizzle
        ⛈️ storm thunder thunderstorm
        ⚡ lightning electricity
        🌪️ tornado
        🌫️ fog foggy mist
        🌁 foggybridge
        🌨️ snowing snowfall
        ⛄ snowman
        🧊 ice
        🔥 flames burning heated
        🌞 sunshine sunny
        🌛 crescent
        🌕 fullmoon
        🌌 galaxy milkyway
        ✨ shiny glittering twinkle magic magical
        ⭐ stars starlight
        🌟 glowing brilliant
        ☄️ meteor
        🪐 saturn planets
        🍇 grapes grape
        🍉 melon
        🍈 cantaloupe
        🍍 pineapple pineapples
        🥭 mango mangoes
        🥝 kiwi
        🫐 blueberries blueberry
        🍓 strawberries
        🍒 cherries
        🍎 apples
        🍐 pear pears
        🍌 bananas
        🍋 lemons lemonade
        🍊 tangerine oranges
        🥑 avocado avocados
        🍅 tomato tomatoes
        🥕 carrot carrots
        🥔 potato potatoes
        🍠 yam
        🌽 corn maize
        🥦 broccoli
        🥬 lettuce greens
        🥒 cucumber cucumbers
        🫑 pepper peppers
        🧅 onion onions
        🧄 garlic
        🌶️ chili chilli spicy
        🫘 beans
        🥜 peanuts peanut
        🌰 chestnut
        🥐 croissant
        🥨 pretzel
        🥯 bagel
        🧇 waffle waffles
        🥞 pancake pancakes
        🥖 baguette
        🍞 toast
        🥖 frenchbread
        🧀 cheesy
        🍳 cooking friedegg
        🍗 drumstick tenders rotisserie
        🥓 bacon
        🍖 meat barbecue bbq
        🌭 hotdog
        🍔 burgers hamburger cheeseburger
        🍟 frenchfries chips
        🍕 pizzas
        🥪 sandwich sandwiches
        🌮 tacos
        🌯 burrito burritos wrap
        🫔 tamale
        🥗 salad
        🥙 pita
        🍜 ramen noodles
        🍝 pasta spaghetti
        🍲 soup stew
        🍛 curry
        🍚 rice
        🍙 onigiri
        🍣 sushi
        🍤 friedshrimp
        🥟 dumpling dumplings
        🍱 bento
        🧆 falafel
        🍿 popcorn
        🍩 donuts doughnut doughnuts
        🍪 cookies
        🧁 cupcake cupcakes
        🎂 birthdays birthdaycake
        🍰 cheesecake dessert shortcake
        🥧 pie pies
        🍦 icecream cone
        🍨 sundae
        🍧 shavedice
        🍫 chocolatey
        🍬 sweets candies
        🍭 lollipop
        🍮 pudding
        🥤 soda cola softdrink
        🧋 boba bubbletea
        ☕ coffees espresso latte cappuccino mocha
        🍵 matcha
        🧃 juice
        🥛 milky
        🍹 cocktail
        🍺 beers
        🥂 cheers
        🍽️ dining meal
        🍴 fork utensil utensils
        🥄 spoon
        🧂 salt salty seasoning
        🧈 butter
        🏀 hoops basketballs
        ⚽ footballs soccerball
        ⚾ baseballs
        🏐 volleyball
        🏈 nfl touchdown
        🏉 rugby
        🥎 softball
        🎱 billiards pool
        🏓 pingpong
        🏸 badminton
        🥊 boxing
        🥋 karate judo
        🏒 hockey
        🏏 cricketbat
        🛹 skateboard skateboarding
        🛼 rollerskate rollerskating
        🏂 snowboard snowboarding
        ⛷️ ski skiing
        🏄 surfing surfer
        🏊 swim swimming
        🏃 run running runner
        🚴 cycling cyclist
        🏋️ lifting weightlifting
        🧘 yoga meditation
        🎣 fishing
        🎯 dart target
        🎮 controller videogame videogames console
        🕹️ joystick arcade
        🎲 dice boardgame
        🧩 puzzle puzzles
        ♟️ chess
        🏆 champion championship winner winning
        🥇 gold firstplace
        🥈 silver secondplace
        🥉 bronze thirdplace
        🎵 songs melody tunes
        🎶 notes musicnotes
        🎧 headphone earbuds earphones listening audiophile
        🔊 bass subwoofer speaker loud volume
        🎸 guitars guitarist riff
        🎹 synth synthesizer keys pianist
        🥁 drum drummer percussion
        🎷 saxophone jazz
        🎺 trumpet
        🎻 violin
        🪕 banjo
        🪗 accordion
        🎤 microphone singing karaoke vocals
        🎼 score sheetmusic
        🎬 film cinema
        🎞️ movieclip footage
        📽️ projector
        📸 screenshot photos photograph
        🎨 art artwork painter painting
        🖌️ paintbrush brush
        🧵 thread sewing
        🪡 needle
        🧶 yarn knitting
        🎭 theater theatre drama
        🎪 circus carnival
        🎟️ ticket tickets
        🎫 admission
        🎉 confetti celebration
        🎊 confettiball
        🎁 presents present gifts
        🎈 balloons
        🎄 christmas xmas
        🎃 halloween pumpkin
        🎆 fireworks
        🧨 firecracker
        🧧 redenvelope
        🥳 partying
        🚗 cars automobile driving
        🚕 taxi cab
        🚌 bus buses
        🚎 trolley
        🚐 van
        🏎️ racecar racing
        🛻 pickup trucks
        🚚 delivery moving
        🚛 lorry
        🚜 tractor tractors
        🏍️ motorcycle motorbike
        🛵 scooter moped
        🚲 bicycle biking
        🚂 locomotive
        🚆 trains railway
        🚇 subway metro
        🚉 station
        ✈️ airplane aircraft flying flight
        🛫 takeoff depart departure
        🛬 landing arrival
        🚁 helicopter
        🚀 rockets launch spaceship
        🛰️ satellite satellites
        🛸 ufo
        ⛵ sailboat sailing
        🚢 ship cruise
        🛶 canoe kayak
        ⚓ anchor
        ⛽ fuel gasoline
        🚦 traffic
        🗺️ map maps
        🧭 compass directions
        🧳 luggage suitcase travel vacation holiday
        🏠 houses
        🏡 garden
        🏢 office workplace building
        🏭 factory foundry industrial
        🏥 hospital
        🏨 hotel
        🏪 store shop
        🏫 university campus
        🏛️ museum
        🏰 castle
        🏖️ beaches seaside
        🏕️ camping campsite camp
        ⛺ tent
        🏙️ city downtown
        🌆 sunset skyline
        🌃 citynight
        🌉 bridge
        🗽 liberty
        🗼 tower
        📱 mobile cellphone smartphone lumia
        💻 laptop notebook pc computers
        🖥️ desktop monitor display
        🖨️ printer printing
        🖱️ trackpad
        ⌨️ keyboards typing
        💾 floppy save saving
        💿 disc cd
        📀 dvd
        📷 photography cameras
        📹 video recording webcam
        📺 television
        📻 radio
        📡 antenna signal wireless
        🔋 batteries charging charge
        🔌 plug charger cable
        💡 lightbulb ideas
        🔦 flashlight torch
        ⚙️ settings configuration config gears
        🛠️ tools toolkit repair fixing
        🔧 wrench spanner
        🔨 hammering
        🪛 screwdriver
        🔩 bolt nut screw
        🧰 toolbox
        🧪 testtube experiment experiments labs laboratory
        🧬 dna genetics
        🔬 microscope microscopy
        🔭 telescope astronomy
        🧲 magnet magnetic
        🧮 calculator abacus
        📚 library books reading
        📖 read textbook
        📝 notes writing memo
        ✏️ pencils edit
        🖊️ pen
        📋 clipboard copy paste
        📎 paperclip attach attachment
        ✂️ scissors cutting
        📏 ruler measure
        📁 folder folders directory
        📂 openfolder
        🗂️ files file organizer
        🗃️ archive archives
        🗑️ trash delete garbage recyclebin
        📦 package parcel box packages shipping
        ✉️ email mail envelope
        📩 message messaging inbox
        📮 mailbox postbox
        📰 news newspaper
        🗞️ headlines
        📅 calendar date appointment
        🗓️ schedule
        ⏰ alarm wakeup
        ⏱️ stopwatch timer
        ⏳ hourglass waiting
        ⌚ smartwatch watches
        🔔 notification notifications bells
        🔕 silent silenced
        🔍 search find lookup magnifyingglass
        🔓 unlock unlocked
        🔒 locked password privacy secure
        🔐 security encryption
        🔑 keys
        🧹 broom cleaning sweeping
        🧽 sponge
        🧼 soap washing
        🫧 bubbles bubble
        🧴 lotion shampoo
        🪥 toothbrush brushing
        🪒 shaving razor
        🛁 bath bathtub
        🚿 shower
        🧻 toiletpaper tissue
        🛏️ bed beds
        🛋️ couch sofa
        🪑 chair seat
        🚪 door
        🪞 mirror
        🪟 window windows
        🧸 teddy teddybear plush
        👕 shirt tshirt
        👖 jeans pants
        🧥 jacket coat
        🧣 scarf
        🧤 gloves
        🧦 socks
        👟 sneakers trainers
        🥾 boots boot
        👗 dresses
        👚 blouse
        👜 purse handbag
        🎒 backpack
        🕶️ shades
        💄 lipstick makeup
        💅 nails manicure fashion
        💈 barber haircut
        💍 wedding engagement
        🧢 cap baseballcap
        🎀 ribbon ribbons coquette
        👑 royalty royal
        💎 gems gemstone
        💰 wealth savings
        💵 dollars bills
        🪙 coin coins
        💳 creditcard debitcard card payment
        🧾 receipt invoice
        💸 spending expenses expensive
        📈 increasing growth trending
        📉 decreasing decline
        📊 statistics chart graphs analytics
        ✅ success passed verified done correct
        ❌ failed incorrect error wrong
        ⚠️ caution alert attention
        ℹ️ info information
        ⭐ favorite favorites
        ❤️ favoriteheart
        🔁 repeat loop replay
        🔄 refresh reload sync
        🔀 shuffle
        ▶️ play start
        ⏸️ pause
        ⏹️ stopped
        ⏩ fastforward
        ⏪ rewind
        🔇 muted mute
        📶 wifi reception
        ♻️ recycle recycling
        🆕 new
        🆓 free
        🆗 okay
        🆒 cool
        🆙 update upgrade
        💯 flawless accurate accuracy
        🏳️ whiteflag surrender
        🇺🇸 america usa american
        🇨🇳 china chinese
        🇨🇦 canada canadian
        🇬🇧 britain british uk
        🇯🇵 japan japanese
        🇰🇷 korea korean
        🇩🇪 germany german
        🇫🇷 france french
        🇪🇸 spain spanish
        🇮🇹 italy italian
        🇲🇽 mexico mexican
        🇧🇷 brazil brazilian
        🇮🇳 india indian
        🇦🇺 australia australian
        🐔 gallina pollo poulet poule huhn 鸡 鸡肉
        🐱 gato chat katze 猫
        🐶 perro chien hund 狗
        ❤️ amor amour liebe 爱
        🔥 fuego feu feuer 火
        🦀 cangrejo crabe krabbe 螃蟹
        🐧 pingüino pingouin pinguin 企鹅
        ☕ cafe café kaffee 咖啡
        😄 feliz heureux glücklich 开心
        😢 triste traurig 难过
        👋 hola bonjour hallo 你好
        🗿 石像
    """.trimIndent().lineSequence().filter { it.isNotBlank() }.flatMap { line ->
        val parts = line.trim().split(Regex("\\s+"))
        parts.drop(1).asSequence().map { it to parts[0] }
    }.toMap()

    val map: Map<String, String> by lazy { EmojiAnnotations.aliases + expanded + original }

    // Precompute only unambiguous prefixes. Synonyms sharing a single
    // emoji count as one result; conflicting prefixes remain silent.
    private val prefixes: Map<String, String> by lazy {
        val candidates = HashMap<String, String>()
        val ambiguous = HashSet<String>()
        for ((keyword, emoji) in map) {
            if (keyword.contains(' ') || keyword.length > 24) continue
            for (length in 3 until keyword.length) {
                val prefix = keyword.substring(0, length)
                if (prefix in ambiguous) continue
                val existing = candidates[prefix]
                if (existing != null && existing != emoji) {
                    candidates.remove(prefix)
                    ambiguous.add(prefix)
                } else candidates[prefix] = emoji
            }
        }
        candidates
    }

    data class Match(val emoji: String, val replaceText: String)
    fun match(before: String, word: String, enabled: Boolean): Match? {
        if (!enabled || word.isBlank()) return null
        // Match complete adjacent input words; never cross a punctuation/newline boundary.
        val tail = Regex("[\\p{L}\\p{N}]+(?:[ \t]+[\\p{L}\\p{N}]+)*$").find(before)?.value.orEmpty()
        val tokens = tail.split(Regex("[ \t]+"))
        for (count in minOf(8, tokens.size) downTo 2) {
            val phrase = tokens.takeLast(count).joinToString(" ").lowercase()
            val hit = map[phrase] ?: continue
            val suffix = Regex(tokens.takeLast(count).joinToString("[ \t]+") { Regex.escape(it) } + "$").find(before)?.value ?: continue
            return Match(hit, suffix)
        }
        val hit = suggestions(word, enabled).firstOrNull() ?: return null
        return Match(hit, word)
    }

    /** Emoji for a typed word, or empty. Toggle/field checks are caller's. */
    fun suggestions(word: String, enabled: Boolean): List<String> {
        if (!enabled || word.isEmpty()) return emptyList()
        val w = word.lowercase()
        return listOfNotNull(map[w] ?: prefixes[w])
    }
}

/**
 * Poultry Prediction Engine™ (Kyle's order). Local mappings only,
 * no network, no logging. Typed keyword -> strip entries, CRONCH
 * first, then emoji or phrase. Manual tap only: space always keeps
 * the typed word, and these never auto-apply in auto-fix mode.
 * Exact word match, case-insensitive (plus the listed chikrn typo).
 * Chinese keywords match when the current word contains them.
 */
object CronchEngine {
    private val map: Map<String, List<String>> = mapOf(
        "crunch" to listOf("CRONCH", "🐔"),
        "crunchy" to listOf("CRONCH", "🐔"),
        "cronch" to listOf("CRONCH", "🐔"),
        "doritos" to listOf("CRONCH", "Alpine Ranch"),
        "dorito" to listOf("CRONCH", "Alpine Ranch"),
        "chips" to listOf("CRONCH", "Alpine Ranch"),
        "crisps" to listOf("CRONCH", "Alpine Ranch"),
        "chicken" to listOf("CRONCH", "🐔"),
        "chikrn" to listOf("CRONCH", "🐔"),
        "poultry" to listOf("CRONCH", "🐔"),
        "moai" to listOf("CRONCH", "🗿"),
        "stone" to listOf("CRONCH", "🗿"),
        "rock" to listOf("CRONCH", "🗿"),
        "penguin" to listOf("CRONCH", "🐧"),
        "waddle" to listOf("CRONCH", "🐧"),
        "crab" to listOf("CRONCH", "🦀"),
        "crabcakes" to listOf("CRONCH", "🦀"),
        "lobster" to listOf("CRONCH", "🦞"),
        "shrimp" to listOf("CRONCH", "🦞"),
        "ranch" to listOf("CRONCH", "Alpine Ranch"),
        "rotisserie" to listOf("CRONCH", "🍗"),
        "goose" to listOf("CRONCH", "🪿"),
        "geese" to listOf("CRONCH", "🪿"),
        "coop" to listOf("CRONCH", "Poultry Council"),
        "council" to listOf("CRONCH", "Poultry Council"),
        "bass" to listOf("CRONCH", "🔊"),
        "brostep" to listOf("CRONCH", "🔊"),
        "dubstep" to listOf("CRONCH", "🔊"),
        "compile" to listOf("CRONCH Labs", "CRONCH"),
        "firmware" to listOf("CRONCH Labs", "CRONCH"),
        "recovery" to listOf("CRONCH Labs", "CRONCH"),
        "christmas" to listOf("CRONCHMAS", "🎄"),
        "cronchmas" to listOf("CRONCHMAS", "🎄")
    )
    private val chinese = listOf("鸡", "小鸡", "炸鸡")

    /**
     * Strip entries for the current word, or empty. [prevWord] is the
     * word before it, so "cool ranch" triggers on ranch either way.
     * Toggle and field checks are the caller's job.
     */
    fun suggestions(word: String, prevWord: String?, enabled: Boolean): List<String> {
        if (!enabled || word.isEmpty()) return emptyList()
        if (chinese.any { word.contains(it) }) return listOf("CRONCH", "🐔")
        val w = word.lowercase()
        if (w == "ranch" && prevWord?.lowercase() == "cool")
            return listOf("CRONCH", "Alpine Ranch")
        return map[w] ?: emptyList()
    }

    /** True for emoji entries (rendered in the strip emoji slot). */
    fun isEmojiEntry(entry: String): Boolean =
        entry.isNotEmpty() && entry.codePointAt(0) > 0x2000
}

/**
 * Curse words + slurs, frequency order (common first). Gated by
 * the Unfiltered dictionary toggle (off by default, 1.1.9).
 * Suggestions/completions only when Kyle types the prefix, manual
 * tap only, never forced, never sanitized (no duck substitution).
 * Toggle off filters every entry from suggestions and corrections;
 * typed text itself is never altered.
 */
/** Standalone mature vocabulary only. Never a contextual/automatic phrase
 * or spelling replacement. The existing offensive dictionary switch gates it. */
object MatureLexicon {
    val words = listOf("cum", "cums", "cumming", "orgasm", "orgasms", "orgasmic",
        "masturbate", "masturbates", "masturbated", "masturbating", "masturbation",
        "ejaculate", "ejaculates", "ejaculated", "ejaculating", "ejaculation",
        "ejaculations", "sexting")
    private val set = words.toSet()
    fun exact(word: String) = word.lowercase(java.util.Locale.ROOT) in set
    private val tokens = Regex("[^\\p{L}]+")
    fun containsToken(text: String): Boolean = text.lowercase(java.util.Locale.ROOT)
        .split(tokens).any { it in set }
    fun manualAllowed(candidate: String, prefix: String, enabled: Boolean): Boolean =
        !containsToken(candidate) || (enabled && exact(candidate) && prefix.length >= 2 &&
            candidate.startsWith(prefix, ignoreCase = true))
}

object Profanity {
    val words: List<String> = listOf(
        "fuck", "fucking", "shit", "shiii", "shii", "bitch", "damn", "hell", "ass", "nigga",
        "fucked", "fucker", "bullshit", "bastard", "asshole", "dick",
        "pussy", "nigger", "cunt", "whore", "slut", "cock", "piss",
        "motherfucker", "goddamn", "damned", "shitty", "pissed", "crap",
        "niggas", "bitches", "fag", "faggot", "retard", "retarded",
        "douche", "douchebag", "prick", "wanker", "bollocks", "bugger",
        "arse", "tits", "boobs", "cum", "jerkoff", "fuckface", "shithead",
        "dumbass", "jackass", "badass", "kickass", "sucks", "suck",
        "blowjob", "handjob", "fucks", "fuckin", "fuckboy", "fuckwit",
        "shitface", "shithole", "shitshow", "shitbag", "shitstain",
        "bullshitting", "horseshit", "apeshit", "batshit", "dipshit",
        "piece of shit", "son of a bitch", "bitchy", "bitchass",
        "bastards", "assholes", "asshat", "asswipe", "dickhead",
        "dickwad", "dicks", "cocksucker", "cocksucking", "cockhead",
        "pussies", "cunts", "whores", "sluts", "slutty", "hoe", "hoes",
        "thot", "skank", "tramp", "harlot", "cumshot", "cumming",
        "jizz", "boner", "hardon", "ballsack", "nutsack", "taint",
        "coochie", "snatch", "twat", "minge", "fanny", "knob", "bellend",
        "tosser", "twatface", "arsehole", "arsewipe", "shitarse",
        "fuckarse", "pisshead", "pissoff", "pissing", "pissant",
        "goddamned", "dammit", "damn it", "hellhole", "hellish",
        "bastardized", "bitchfest", "bitching", "bitched", "fagged",
        "faggots", "fags", "dyke", "tranny", "shemale", "homo",
        "queer", "lesbo", "spic", "wetback", "beaner", "chink",
        "gook", "jap", "kike", "heeb", "raghead", "towelhead",
        "camel jockey", "sand nigger", "coon", "darkie", "sambo",
        "porch monkey", "jungle bunny", "cracker", "honky", "whitey",
        "redneck", "hillbilly", "trailer trash", "white trash",
        "gypsy", "pikey", "mick", "paddy", "wop", "dago", "kraut",
        "polack", "bohunk", "frog", "limey", "yank", "yankee",
        "retards", "mongoloid", "spaz", "spastic", "cripple", "gimp",
        "midget", "dwarf", "fatass", "fatso", "lardass", "dumbfuck",
        "dumbshit", "dumbbitch", "stupidass", "smartass", "wiseass",
        "hardass", "tightass", "suckass", "kissass", "pussyass",
        "bitchmade", "pussified", "cuck", "cuckold", "simp", "incel",
        "beta male", "soyboy", "neckbeard", "basement dweller",
        "motherfucking", "motherfuckers", "fucktard", "fuckstick",
        "fucknugget", "fuckhead", "fuckhole", "clusterfuck",
        "shitfuck", "fuckshit", "cuntface", "cuntbag", "shitcunt",
        "dickface", "dickbag", "dickcheese", "cockbag", "cockface",
        "assface", "assbag", "assclown", "assmunch", "buttfuck",
        "butthole", "buttface", "butthead", "douchecanoe",
        "douchebagel", "douchewaffle", "twatwaffle", "cockwaffle",
        "jerkwad", "jerkface", "wankstain", "wankfest", "jizzface",
        "cumrag", "cumdumpster", "sperm", "semen", "vagina", "penis",
        "clit", "clitoris", "labia", "scrotum", "testicles", "balls",
        "nuts", "boobies", "titties", "titty", "nipples", "nipple",
        "areola", "buttcheeks", "asscheeks", "booty", "bootyhole",
        "shitdick", "shitass", "shitbitch", "fuckbitch", "bitchfuck",
        "niglet", "nigglet", "niggress", "niggard", "niggardly",
        "negro", "negroes", "colored", "mulatto", "octoroon",
        "halfbreed", "mongrel", "squaw", "redskin", "injun",
        "zipperhead", "slant", "slanteye", "slope", "dink",
        "curry muncher", "paki", "hindoo", "dothead", "towel head",
        "terrorist", "jihadist", "islamist", "muzzie", "mussie",
        "christkiller", "jewboy", "jewbag", "shylock", "hymie",
        "greaser", "greaser", "guido", "ginzo", "spaghetti bender",
        "froggy", "surrender monkey", "cheese eating surrender monkey"
    ).plus(MatureLexicon.words).distinct()
    val set: Set<String> = words.toHashSet()

    /**
     * Racial slurs subset: predictions follow the Unfiltered
     * dictionary toggle (off by default), same as general
     * profanity since 1.1.9. Typed text is never altered.
     */
    val racialSlurs: Set<String> = setOf(
        "nigga", "nigger", "niggas", "niglet", "nigglet", "niggress",
        "negro", "negroes", "colored", "mulatto", "octoroon",
        "halfbreed", "mongrel", "coon", "darkie", "sambo",
        "porch monkey", "jungle bunny", "sand nigger",
        "cracker", "honky", "whitey", "redneck", "hillbilly",
        "trailer trash", "white trash",
        "spic", "wetback", "beaner", "chink", "gook", "jap",
        "zipperhead", "slant", "slanteye", "slope", "dink",
        "squaw", "redskin", "injun",
        "kike", "heeb", "christkiller", "jewboy", "jewbag",
        "shylock", "hymie",
        "raghead", "towelhead", "towel head", "camel jockey",
        "curry muncher", "paki", "hindoo", "dothead",
        "muzzie", "mussie",
        "gypsy", "pikey", "mick", "paddy", "wop", "dago",
        "kraut", "polack", "bohunk", "frog", "froggy", "limey",
        "yank", "yankee", "greaser", "guido", "ginzo",
        "spaghetti bender", "surrender monkey",
        "cheese eating surrender monkey"
    )
    private val slurRoots = listOf("nigg", "nigga", "spic", "chink",
        "gook", "kike", "raghead", "wetback", "beaner", "zipperhead",
        "redskin", "towelhead", "honky", "cracker")
    private val legitExceptions = setOf("niggle", "niggling",
        "niggles", "niggard", "niggardly", "snigger", "sniggered",
        "sniggering", "sniggers", "shiitake", "cocktail", "dickens",
        "spice", "spices", "spiced", "spicing", "spicy", "spicier", "spiciest")

    fun isLegitException(word: String): Boolean =
        word.lowercase() in legitExceptions

    /** Legit words sharing a root with slurs (niggle, snigger)
     *  earn an early suggestion slot so variants never bury them. */
    fun legitCompletions(prefixLower: String): List<String> =
        legitExceptions.filter {
            it.length > prefixLower.length &&
                it.startsWith(prefixLower)
        }.sortedBy { it.length }

    fun isRacialSlur(word: String): Boolean =
        word.lowercase() in racialSlurs

    /** Slur including dictionary variants; legit words unaffected. */
    fun isRacialSlurVariant(word: String): Boolean {
        val w = word.lowercase()
        if (w in legitExceptions) return false
        return isRacialSlur(w) || slurRoots.any { w.startsWith(it) }
    }

    /**
     * Prediction gate matrix:
     *  offensive ON,  slurs ON  -> profanity + slurs
     *  offensive ON,  slurs OFF -> profanity only (default)
     *  offensive OFF, slurs ON  -> neither (slurs need both)
     *  offensive OFF, slurs OFF -> neither
     * Non-offensive words always allowed.
     */
    // All entries already classified as offensive remain in the dictionary;
    // they cannot be unsolicited predictions, fuzzy corrections or automatic
    // swipe commits. Only near-complete literal input unlocks manual completion.
    fun deliberateOnly(word: String): Boolean =
        isRacialSlurVariant(word) || isProfaneVariant(word)

    private fun deliberatePrefix(word: String, prefix: String?): Boolean {
        val w = word.lowercase(java.util.Locale.ROOT)
        val p = prefix?.lowercase(java.util.Locale.ROOT) ?: return false
        val minimum = if (w.length <= 3) maxOf(2, w.length - 1) else maxOf(3, w.length - 2, (w.length * 7 + 9) / 10,
            if (w.startsWith("nigger")) 5 else 0)
        return w.all { it.isLetter() || it == '\'' } &&
            p.length >= minimum && w.startsWith(p)
    }

    fun predictionAllowed(word: String, allowOffensive: Boolean,
                          allowSlurs: Boolean, explicitPrefix: String? = null): Boolean {
        if (!deliberateOnly(word)) return true
        return allowOffensive && explicitPrefix != null &&
            (!isRacialSlurVariant(word) || allowSlurs) && deliberatePrefix(word, explicitPrefix)
    }
    /** Single-word entries (phrase entries suggest via phrase path). */
    val singleWords: List<String> = words.filter { ' ' !in it }
    fun isProfane(word: String): Boolean = word.lowercase() in set
    private val roots = listOf("fuck", "shit", "bitch", "nigg", "fagg",
        "cunt", "whore", "slut", "bastard", "asshole", "retard",
        "motherfuck", "bullshit", "dickhead", "cocksuck", "pussy",
        "shiznit")
    private val rootExceptions = legitExceptions
    /** Profanity including dictionary variants (fuckers, niggers).
     *  Used to filter suggestions when the toggle is off. */
    fun isProfaneVariant(word: String): Boolean {
        val w = word.lowercase()
        if (w in rootExceptions) return false
        // Any token counts, so profanity slang phrases gate too.
        if (w in set) return true
        fun flagged(tok: String) = tok !in rootExceptions &&
            (tok in set || roots.any { tok.startsWith(it) })
        if (w.all { it.isLetter() || it == '\'' }) return flagged(w)
        return w.split(Regex("[^\\p{L}']+")).any(::flagged)
    }
}

/**
 * Slang across generations (Kyle's order): Gen X, millennial/internet,
 * Gen Z, Gen Alpha, texting style. Frequency order within the list,
 * weighted below common English in the strip so everyday typing
 * stays clean. Manual tap only, never forced. Toggle: "Slang
 * dictionary" default on. Profanity-containing slang lives in
 * Profanity and follows that toggle instead.
 */
object Slang {
    val words: List<String> = listOf(
        // texting / millennial internet
        "yoo", "gang", "lol", "omg", "btw", "idk", "tbh", "ngl", "fr", "ong", "imo",
        "imho", "lmao", "rofl", "smh", "fyi", "asap", "irl", "dm",
        "yeet", "lit", "fam", "bruh", "vibes", "vibe", "mood", "same",
        "literally", "adulting", "ghosted", "ghosting", "salty",
        "thirsty", "woke", "cancelled", "canceled", "stan", "stanning",
        "simping", "sus", "cap", "bussin", "drip", "flex", "flexing",
        "glowup", "slaps", "banger", "fire", "heat", "goat", "fomo",
        "yolo", "swag", "bae", "bestie", "squad", "goals", "extra",
        "basic", "boujee", "bougie", "ratchet", "turnt", "wasted",
        "hammered", "smashed", "buzzed", "tipsy", "hangry", "foodie",
        "selfie", "hashtag", "meme", "memes", "viral", "trending",
        "influencer", "streaming", "streamer", "gamer", "noob",
        "pwned", "owned", "rekt", "gg", "ez", "afk", "brb", "gtg",
        "ttyl", "hmu", "wyd", "wya", "ily", "xoxo", "oxox", "kthx",
        "thx", "pls", "plz", "sry", "np", "yw", "idc", "idgaf",
        "stfu", "gtfo", "lmfao", "roflmao", "hahaha", "hehe", "haha",
        "lolz", "omfg", "wtf", "wth", "tf", "af", "asf", "rn", "atm",
        "bc", "cuz", "cause", "gonna", "wanna", "gotta", "kinda",
        "sorta", "dunno", "gimme", "lemme", "outta", "lotta", "hella",
        "finna", "tryna", "imma", "yall", "ain't", "yep", "nope",
        "yeah", "nah", "duh", "meh", "ugh", "eww", "yay", "woohoo",
        "bro", "sis", "girl", "girlie", "queen", "king", "mother",
        "ate", "periodt", "slay", "slaying", "slayed", "coquette",
        "aesthetic", "cottagecore", "dark academia", "soft girl",
        "e-girl", "e-boy", "simp", "white knight", "nice guy",
        // Gen X / 80s-90s
        "rad", "tubular", "gnarly", "bogus", "chill", "chilling",
        "dude", "whatever", "booyah", "phat", "bling", "crunk",
        "homie", "homies", "dawg", "fly", "fresh", "dope", "sick",
        "wicked", "awesome", "lame", "poser", "grunge", "mixtape",
        "arcade", "bitchin", "bodacious", "cowabunga", "dudebro",
        "homeboy", "homegirl", "shorty", "shawty", "boo", "baby",
        "honey", "sweetie", "cutie", "hottie", "babe", "stud",
        "macho", "machismo", "yuppie", "preppy", "valley girl",
        "mall rat", "skater", "skateboard", "rollerblade", "boombox",
        "walkman", "cassette", "vhs", "betamax", "laser disc",
        "radical", "totally", "for sure", "as if", "talk to the hand",
        "all that", "da bomb", "bomb", "tight", "ill", "mad",
        "props", "respect", "word", "yo", "sup", "wassup", "whatup",
        "peace", "peace out", "later", "see ya", "catch you later",
        "chillax", "relax", "hang", "hangout", "kick it", "kick back",
        "party", "partying", "rager", "kegger", "brewski", "brews",
        "joint", "blunt", "bong", "weed", "pot", "grass", "herb",
        "stoned", "baked", "high", "tripping", "acid", "shrooms",
        // Gen Z
        "rizz", "rizzler", "gyat", "gyatt", "delulu", "aura",
        "mewing", "mogging", "looksmaxxing", "brainrot", "skibidi",
        "sigma", "ohio", "fanum", "alpha", "beta", "npc", "ratio",
        "based", "cringe", "cringy", "mid", "lore", "canon", "arc",
        "gatekeep", "gaslight", "girlboss", "gaslighting",
        "gatekeeping", "main character", "side quest", "rent free",
        "touch grass", "no cap", "fanum tax", "aura points",
        "sigma male", "ohio final boss", "grimace shake",
        "skibidi toilet", "baby gronk", "livvy", "cameraman",
        "speakerman", "tvman", "toilet", "rizzed", "rizzing",
        "unrizzed", "w rizz", "l rizz", "mew", "mewed", "mog",
        "mogged", "jawline", "hunter eyes", "canthal tilt",
        "softmaxxing", "hardmaxxing", "bonesmashing", "gigachad",
        "chad", "virgin", "soyjak", "wojak", "pepe", "kek", "kekw",
        "pog", "poggers", "pogchamp", "copium", "hopium", "seethe",
        "mald", "malding", "tilted", "ragequit", "griefing",
        "trolling", "troll", "bait", "clickbait", "rage bait",
        "ragebait", "baited", "ratioed", "ratioing", "owned",
        "destroyed", "bodied", "clapped", "clapback", "shade",
        "throwing shade", "tea", "spill the tea", "receipts",
        "cancel culture", "callout", "call out", "dragging",
        "dragged", "read", "reading", "clocked", "clock it",
        "snatched", "serving", "serve", "lewk", "fit", "fits",
        "outfit", "ootd", "grwm", "get ready with me", "haul",
        "unboxing", "mukbang", "asmr", "vlog", "vlogger", "blog",
        "blogger", "podcast", "podcaster", "twitch", "discord",
        "reddit", "tiktok", "instagram", "snapchat", "twitter",
        "youtube", "spotify", "netflix", "hulu", "disney",
        // Silent / Boomer (50s-70s), headwords only
        "groovy", "far out", "dig it", "can you dig it", "right on",
        "bummer", "freak out", "freakout", "bread", "threads", "pad",
        "cool cat", "hip", "square", "daddy-o", "swell", "keen",
        "jeepers", "golly", "neat", "fab", "mod", "psychedelic",
        "happening", "outta sight", "sock it to me", "heavy", "boss",
        "cherry", "wheels", "split", "bug out", "hang loose",
        "flower power", "make love not war", "the man", "fuzz",
        "narcs", "trip", "turned on", "drop out", "tune in",
        "peace and love", "right arm", "far freaking out", "gas",
        "blast", "cool beans", "dork", "nerd", "geek", "jock",
        "greaser", "hood", "cruising", "drag race", "hot rod",
        "muscle car", "sock hop", "drive-in", "malt shop",
        // Gen X expand
        "all that and a bag of chips", "home skillet", "bling bling",
        "shiznit", "fo shizzle", "my bad", "not", "psych", "sike",
        "in your face", "eat my shorts", "cowabunga dude",
        "whatever floats your boat", "talk to the hand",
        "as if", "clueless", "grunge rock", "alternative",
        // Millennial expand
        "on fleek", "litty", "turnt up", "woke culture",
        "cancel culture", "hashtag blessed", "first world problems",
        "sorry not sorry", "yolo swag", "selfie stick", "photobomb",
        "twerk", "twerking", "dab", "dabbing", "flossing",
        "bottle flip", "mannequin challenge", "ice bucket challenge",
        // Gen Z / Alpha current
        "glazing", "glazed", "cooked", "let him cook", "yap",
        "yapping", "yapper", "capped", "tweaking", "crash out",
        "crashing out", "aura farming", "farm aura", "blud",
        "is this real", "clip it", "clip farming", "chat",
        "deadass", "frfr", "lowkey", "highkey", "istg", "iykyk",
        "doomscroll", "doomscrolling", "chronically online",
        "canon event", "filler episode", "plot armor",
        "character development", "redemption arc", "villain arc",
        "training arc", "speedrun", "glitch", "lag", "lagging",
        "ping", "clutch", "cracked", "sweaty", "tryhard",
        "respawn", "loot", "grind", "grinding", "farming",
        "nerfed", "buffed", "meta", "tier list", "s tier",
        "glizzy", "opp", "opps", "zaza", "plug", "trap", "bando",
        "iced out", "bussdown", "snatched waist", "its giving",
        "understood the assignment", "mothering", "serving cunt",
        // Southern / Appalachian everyday
        "fixin", "reckon", "holler", "hollered", "crick", "britches",
        "supper", "buggy", "tote", "mash", "chunk", "cattywampus",
        "dadgum", "dadburn", "tarnation", "shoot fire", "well i declare",
        "yall come back", "bless your heart", "over yonder",
        "cronch", "cronchmas", "cronchlabs", "poultry council",
        "xd", "x3", "rawr", "rawrz", "rawrr", "owo", "uwu", "nyan",
        "kawaii", "scene kid", "emo kid", "kthxbai", "hai", "bai", "lawlz",
        "xoxo", "bleh", ":3", ";3", "^_^", ">_<", "t_t"
    ).distinct()
    val set: Set<String> = words.toHashSet()

    val singleWords: List<String> = words.filter { ' ' !in it }
    /** Phrase suggestions keyed by first word typed exactly. */
    val phrases: Map<String, List<String>> = words.filter { ' ' in it }
        .groupBy({ it.substringBefore(' ') }, { it })
    fun isSlang(word: String): Boolean = word.lowercase() in set
}

/**
 * Tech dictionary (Kyle's order): Android/flashing, manufacturers,
 * OS/skins, version names, chipsets, device lines, dev terms.
 * Canonical case preserved (TWRP, HyperOS, GitHub, adb lowercase).
 * Suggestions only, manual tap, never autocorrect away. Toggle:
 * "Tech dictionary" default on. Multiword names suggest as phrases.
 */
object TechDict {
    val terms: List<String> = listOf(
        "adb", "fastboot", "bootloader", "recovery", "TWRP", "PitchBlack",
        "OrangeFox", "Magisk", "KernelSU", "APatch", "ROM", "GSI",
        "firmware", "flashing", "flash", "root", "rooted", "rooting",
        "OEM", "unlock", "unlocked", "EDL", "BROM", "scatter",
        "preloader", "vbmeta", "init_boot", "vendor_boot", "payload",
        "OTA", "sideload", "wipe", "format", "partition", "GPT",
        "UFS", "eMMC", "HyperOS", "MIUI", "Xiaomi", "Samsung",
        "Exynos", "Snapdragon", "MediaTek", "Qualcomm", "CoolAPK",
        "XDA", "GitHub", "GitLab", "Linux", "kernel", "module",
        "APK", "SDK", "API", "Kotlin", "Java", "Python", "Rust",
        "C++", "compiler", "compile", "debug", "logcat", "dmesg",
        "shell", "terminal", "sudo", "chmod", "grep", "ssh", "git",
        "commit", "push", "pull", "merge", "branch", "repo", "build",
        "gradle", "cmake", "ninja", "clang", "gcc", "rustc", "docker",
        "kubernetes", "server", "cloud", "AI", "LLM", "GPU", "CPU",
        "NPU", "RAM", "SSD", "NVMe", "USB", "Bluetooth", "Wi-Fi",
        "wifi", "5G", "LTE", "VPN", "DNS", "IP", "TCP", "UDP",
        "HTTP", "HTTPS", "JSON", "XML", "HTML", "CSS", "JavaScript",
        "TypeScript", "React", "Node", "database", "SQL", "SQLite",
        "encryption", "password", "token", "keystore", "signing",
        "certificate", "zip", "tar", "xz", "gzip", "brick", "bricked",
        "bootloop", "softbrick", "hardbrick", "unbrick", "blankflash",
        "super", "system", "vendor", "product", "odm", "abl", "xbl",
        "tz", "hyp", "modem", "dsp", "bluetooth", "abl", "devcfg",
        "dtbo", "vbmeta_system", "super_empty", "cow", "snapuserd",
        "dynamic partitions", "virtual A/B", "seamless updates",
        "treble", "mainline", "apex", "art", "dalvik", "zygote",
        "init", "initrc", "fstab", "selinux", "enforcing",
        "permissive", "magiskhide", "zygisk", "shamiko", "lsposed",
        "xposed", "edxposed", "riru", "safetynet", "play integrity",
        "keybox", "attestation", "widevine", "drm", "l1", "l3",
        // manufacturers / brands
        "Redmi", "POCO", "Google", "Pixel", "OnePlus", "OPPO", "vivo",
        "iQOO", "realme", "Honor", "Huawei", "Motorola", "Moto",
        "Nokia", "Lumia", "Sony", "Xperia", "ASUS", "ROG", "LG",
        "HTC", "ZTE", "nubia", "RedMagic", "Infinix", "Tecno",
        "itel", "Nothing", "Fairphone", "Apple", "iPhone",
        "Microsoft", "Lenovo", "TCL", "Alcatel", "BLU", "Umidigi",
        "Doogee", "Blackview", "Oukitel", "Cubot", "Meizu", "Sharp",
        "Fujitsu", "Kyocera", "CAT", "Sonim", "Essential", "Razer",
        "BlackBerry", "Palm", "HP", "Dell", "Acer", "MSI", "Gigabyte",
        "ASRock", "EVGA", "Zotac", "Sapphire", "XFX", "PNY", "Corsair",
        "Razer", "Logitech", "SteelSeries", "HyperX", "Roccat",
        // OS / skins
        "Android", "One UI", "ColorOS", "OxygenOS", "Funtouch OS",
        "OriginOS", "MagicOS", "Magic UI", "EMUI", "HarmonyOS",
        "Realme UI", "Nothing OS", "Hello UI", "ZenUI", "ROG UI",
        "RedMagic OS", "XOS", "HiOS", "itel OS", "iOS", "iPadOS",
        "macOS", "watchOS", "tvOS", "visionOS", "Windows",
        "Windows Phone", "Windows Mobile", "ChromeOS", "Ubuntu",
        "Debian", "Arch", "Fedora", "Mint", "openSUSE", "Manjaro",
        "LineageOS", "crDroid", "PixelOS", "Evolution X",
        "Paranoid Android", "GrapheneOS", "CalyxOS", "/e/OS",
        "postmarketOS", "Sailfish OS", "KaiOS", "Tizen", "webOS",
        "Symbian", "BlackBerry OS", "Firefox OS", "Ubuntu Touch",
        "ArrowOS", "HavocOS", "PixelExperience", "DerpFest",
        "SuperiorOS", "CorvusOS", "OctaviOS", "SparkOS", "Project Elixir",
        "RisingOS", "AlphaDroid", "BananaDroid", "CherishOS",
        "DotOS", "FluidOS", "KangOS", "LegionOS", "Nusantara",
        "Octavi", "PalladiumOS", "ProtonAOSP", "ShapeShiftOS",
        "StatiXOS", "VoltageOS", "WaveOS", "Xtended", "YAAP",
        // Android version names
        "Cupcake", "Donut", "Eclair", "Froyo", "Gingerbread",
        "Honeycomb", "Ice Cream Sandwich", "Jelly Bean", "KitKat",
        "Lollipop", "Marshmallow", "Nougat", "Oreo", "Pie",
        "Quince Tart", "Red Velvet Cake", "Snow Cone", "Tiramisu",
        "Upside Down Cake", "Vanilla Ice Cream", "Baklava",
        "Android 10", "Android 11", "Android 12", "Android 13",
        "Android 14", "Android 15", "Android 16", "Android 17",
        // chipsets / SoC
        "Dimensity", "Helio", "Tensor", "Kirin", "Unisoc", "Adreno",
        "Mali", "Immortalis", "Xclipse", "PowerVR", "A17", "A18",
        "A19", "M1", "M2", "M3", "M4", "Snapdragon 8 Gen 3",
        "Snapdragon 8 Elite", "Dimensity 9300", "Dimensity 9400",
        "Exynos 2400", "Exynos 2500", "Tensor G3", "Tensor G4",
        "Tensor G5", "Kirin 9000", "Helio G99", "Helio G100",
        // device lines
        "Galaxy", "Note", "Fold", "Flip", "Ultra", "Pro Max",
        "Pixel Fold", "ROG Phone", "Moto G", "Moto Edge", "Razr",
        "ThinkPhone", "Surface", "MacBook", "iPad", "Apple Watch",
        "Galaxy Watch", "Pixel Watch", "Mi Band", "Redmi Note",
        "POCO F", "POCO X", "OnePlus Nord", "Galaxy S", "Galaxy A",
        "Galaxy Z", "iPhone Pro", "iPhone Air", "Xperia 1",
        "Xperia 5", "Xperia 10", "Zenfone", "ROG Ally", "Steam Deck",
        "Nintendo Switch", "PlayStation", "Xbox", "Quest", "Vision Pro",
        // brands / companies / services (2026)
        "Tesla", "Starlink", "SpaceX", "NVIDIA", "AMD", "Intel",
        "Sony", "Nintendo", "Steam", "Discord", "Telegram",
        "WhatsApp", "TikTok", "Instagram", "YouTube", "Twitch",
        "Reddit", "Amazon", "Netflix", "Spotify", "DoorDash",
        "Walmart", "Target", "Best Buy", "Costco", "eBay", "PayPal",
        "Venmo", "Cash App", "Uber", "Lyft", "Airbnb", "Facebook",
        "Messenger", "Threads", "Snapchat", "Pinterest", "LinkedIn",
        "Zoom", "Slack", "Notion", "Figma", "Adobe", "Photoshop",
        "Premiere", "Blender", "Unity", "Unreal", "Valve", "EA",
        "Ubisoft", "Activision", "Blizzard", "Epic Games", "Roblox",
        "Minecraft", "Fortnite", "Valorant", "Apex Legends", "COD",
        "Call of Duty", "GTA", "Elden Ring", "Zelda", "Mario",
        "Pokemon", "Pokémon", "Halo", "Destiny", "Overwatch",
        "League of Legends", "Dota", "Counter-Strike", "CS2",
        "Rocket League", "Fall Guys", "Among Us", "Terraria",
        "Stardew Valley", "Baldurs Gate", "Cyberpunk", "Witcher",
        "Skyrim", "Fallout", "Doom", "Quake", "Half-Life", "Portal",
        // AI / modern
        "ChatGPT", "Claude", "Gemini", "Grok", "Llama", "Whisper",
        "Copilot", "Midjourney", "Stable Diffusion", "OpenAI",
        "Anthropic", "DeepSeek", "Perplexity", "Hugging Face",
        "neural", "transformer", "token", "tokens", "prompt",
        "prompting", "agent", "agents", "chatbot", "diffusion",
        "inference", "training", "dataset", "embeddings", "RAG",
        "fine-tuning", "quantized", "GGUF", "ONNX", "PyTorch",
        "TensorFlow", "CUDA", "ROCm", "Vulkan", "OpenGL", "DirectX",
        // chips / GPUs / CPUs
        "Snapdragon 8 Elite Gen 5", "Snapdragon 8 Gen 5",
        "Snapdragon 8s Gen 4", "Dimensity 9500", "Dimensity 8500",
        "Helio G200", "Exynos 2600", "Apple A17 Pro", "A17 Pro",
        "A18 Pro", "A19 Pro", "M4 Pro", "M4 Max", "M3 Pro",
        "Kirin 9020", "Unisoc T760", "Adreno 830", "Adreno 750",
        "Mali-G720", "Immortalis-G925", "Xclipse 940", "RTX 4090",
        "RTX 5090", "RTX 5080", "RTX 4070", "RX 7900", "RX 9070",
        "Ryzen", "Ryzen 9", "Ryzen 7", "Ryzen 5", "Core Ultra",
        "Core i9", "Core i7", "Threadripper", "EPYC", "Xeon",
        "GeForce", "Radeon", "Arc", "Battlemage", "Blackwell",
        "Ada Lovelace", "RDNA", "Zen 5", "Zen 4", "Arrow Lake",
        "Raptor Lake", "Meteor Lake", "Lunar Lake", "Panther Lake",
        // devices / models
        "Galaxy S24", "Galaxy S25", "Galaxy S26", "Galaxy S25 Ultra",
        "Galaxy S26 Ultra", "Z Fold", "Z Flip", "Galaxy Z Fold",
        "Galaxy Z Flip", "iPhone 15", "iPhone 16", "iPhone 17",
        "iPhone 17 Pro Max", "iPhone 16 Pro Max", "Pixel 9",
        "Pixel 10", "Pixel 9 Pro", "Pixel 10 Pro", "Xiaomi 14",
        "Xiaomi 15", "Xiaomi 15 Pro", "Xiaomi 17", "Redmi Note 13",
        "Redmi Note 14", "POCO F7", "POCO X7", "OnePlus 12",
        "OnePlus 13", "ROG Phone 9", "RedMagic 10", "Moto G Power",
        "Moto G Stylus", "Moto G Play", "Lumia 950", "Lumia 1020",
        "Surface Pro", "Surface Laptop", "MacBook Air",
        "MacBook Pro", "iPad Pro", "iPad Air", "Steam Deck OLED",
        "Switch 2", "PS5", "PS5 Pro", "Xbox Series X",
        "Xbox Series S", "Quest 3", "Quest 3S", "AirPods",
        "AirPods Pro", "Galaxy Buds", "Pixel Buds", "Apple Pencil",
        "Magic Keyboard", "HomePod", "Echo", "Alexa", "Siri",
        "Cortana", "Bixby", "Gemini Live", "Apple Intelligence"
    ).distinct()
    private val byLower: Map<String, String> =
        terms.associateBy { it.lowercase() }
    val set: Set<String> = byLower.keys
    val singleTerms: List<String> = terms.filter { ' ' !in it }
    val phrases: Map<String, List<String>> = terms.filter { ' ' in it }
        .groupBy({ it.substringBefore(' ').lowercase() }, { it })
    /** Squashed typed forms -> canonical phrase (oneui -> One UI). */
    val aliases: Map<String, String> = mapOf(
        "oneui" to "One UI", "funtouch" to "Funtouch OS",
        "originos" to "OriginOS", "magicos" to "MagicOS",
        "harmonyos" to "HarmonyOS", "realmeui" to "Realme UI",
        "nothingos" to "Nothing OS", "lineageos" to "LineageOS",
        "grapheneos" to "GrapheneOS", "calyxos" to "CalyxOS",
        "hyperos" to "HyperOS", "coloros" to "ColorOS",
        "oxygenos" to "OxygenOS", "windowsphone" to "Windows Phone",
        "icecreamsandwich" to "Ice Cream Sandwich",
        "jellybean" to "Jelly Bean", "gingerbread" to "Gingerbread",
        "redvelvetcake" to "Red Velvet Cake", "snowcone" to "Snow Cone",
        "upsidedowncake" to "Upside Down Cake",
        "vanillaicecream" to "Vanilla Ice Cream",
        "kernelsu" to "KernelSU", "coolapk" to "CoolAPK",
        "github" to "GitHub", "gitlab" to "GitLab", "twrp" to "TWRP",
        "pitchblack" to "PitchBlack", "orangefox" to "OrangeFox",
        "magisk" to "Magisk", "xiaomi" to "Xiaomi", "samsung" to "Samsung",
        "snapdragon" to "Snapdragon", "dimensity" to "Dimensity",
        "exynos" to "Exynos", "mediatek" to "MediaTek",
        "qualcomm" to "Qualcomm", "lumia" to "Lumia", "xperia" to "Xperia",
        "baklava" to "Baklava", "tiramisu" to "Tiramisu",
        "chatgpt" to "ChatGPT", "nvidia" to "NVIDIA",
        "playstation" to "PlayStation", "youtube" to "YouTube",
        "tiktok" to "TikTok", "whatsapp" to "WhatsApp",
        "doordash" to "DoorDash", "starlink" to "Starlink",
        "spacex" to "SpaceX", "steamdeck" to "Steam Deck",
        "macbook" to "MacBook", "iphone" to "iPhone",
        "airpods" to "AirPods", "midjourney" to "Midjourney",
        "deepseek" to "DeepSeek", "openai" to "OpenAI"
    )
    /** Canonical-case term for a typed word, or null. */
    fun canonical(word: String): String? = byLower[word.lowercase()]
    fun isTech(word: String): Boolean = word.lowercase() in set
    /** Prefix completions in canonical case, list order. */
    fun completions(prefixRaw: String, limit: Int): List<String> {
        val prefix = prefixRaw.lowercase()
        if (prefix.isEmpty()) return emptyList()
        return singleTerms.filter {
            it.length > prefix.length && it.lowercase().startsWith(prefix)
        }.take(limit)
    }
}

/** Does an editor accept this image mime type? Handles image wildcards. */
fun supportsImageMime(editorMimes: Array<String>?, mime: String): Boolean {
    if (editorMimes.isNullOrEmpty()) return false
    val m = mime.lowercase()
    return editorMimes.any { pattern ->
        val p = pattern.lowercase()
        p == m || p == "*"+"/"+"*" || (p.endsWith("/*") && m.startsWith(p.dropLast(1)))
    }
}

/** Photo paste decision from editor MIME capability. */
enum class ImagePasteDecision { COMMIT, CONVERT_JPEG, COPY_FALLBACK }
fun imagePasteDecision(editorMimes: Array<String>?,
                       mime: String): ImagePasteDecision {
    val m = mime.lowercase()
    if (supportsImageMime(editorMimes, m)) return ImagePasteDecision.COMMIT
    val convertible = m == "image/heic" || m == "image/heif" ||
        m == "image/webp" || m == "image/png"
    if (convertible && supportsImageMime(editorMimes, "image/jpeg"))
        return ImagePasteDecision.CONVERT_JPEG
    return ImagePasteDecision.COPY_FALLBACK
}

data class ClipImageEntry(val id: String, val mime: String, val ts: Long, val sizeBytes: Long)

/**
 * Clipboard image history metadata (files live in app-private storage).
 * Newest first, deduped by content id, capped separately by image category. Pure logic for tests.
 */
class ImageHistory(private val cap: Int = 12) {
    init { require(cap >= 0) }
    private fun isGif(entry: ClipImageEntry) = entry.mime.equals("image/gif", ignoreCase = true)
    // Guarded by this monitor (1.1.11): storeImageCopy and
    // thumbnail warming run on background threads while the UI
    // thread reads ordered()/find(). Every access synchronizes.
    private val entries = ArrayList<ClipImageEntry>()

    /** Returns ids evicted by the cap, so the caller can delete files. */
    @Synchronized
    fun add(entry: ClipImageEntry): List<String> {
        entries.removeAll { it.id == entry.id }
        entries.add(0, entry)
        val evicted = ArrayList<String>()
        val gif = isGif(entry)
        while (entries.count { isGif(it) == gif } > cap) {
            val oldestSameCategory = entries.indexOfLast { isGif(it) == gif }
            evicted.add(entries.removeAt(oldestSameCategory).id)
        }
        return evicted
    }

    @Synchronized
    fun delete(id: String): Boolean = entries.removeAll { it.id == id }
    @Synchronized
    fun clear(): List<String> {
        val ids = entries.map { it.id }
        entries.clear()
        return ids
    }
    @Synchronized
    fun ordered(): List<ClipImageEntry> = entries.toList()
    @Synchronized
    fun find(id: String): ClipImageEntry? = entries.firstOrNull { it.id == id }
    val size: Int @Synchronized get() = entries.size

    fun encode(): String = ordered().joinToString("\n") {
        "${it.id}\t${it.mime}\t${it.ts}\t${it.sizeBytes}"
    }

    companion object {
        fun decode(s: String?): ImageHistory {
            val h = ImageHistory()
            if (s.isNullOrEmpty()) return h
            for (line in s.split("\n")) {
                val f = line.split("\t")
                if (f.size != 4 || f[0].isBlank() || h.entries.any { it.id == f[0] }) continue
                val entry = ClipImageEntry(f[0], f[1],
                    f[2].toLongOrNull() ?: 0L, f[3].toLongOrNull() ?: 0L)
                // Encoding is newest-first; preserve order and each category's cap.
                if (h.entries.count { h.isGif(it) == h.isGif(entry) } < h.cap) {
                    h.entries.add(entry)
                }
            }
            return h
        }
    }
}

/**
 * Modern size adjustments, WP interface. Pure ranges/defaults/
 * clamping so settings sliders, the live preview, and the real
 * keyboard all read the same numbers. Defaults match WP proportions.
 */
object Adjust {
    const val HEIGHT_MIN = 80; const val HEIGHT_MAX = 130; const val HEIGHT_DEF = 100
    const val GAP_MIN = 0; const val GAP_MAX = 8; const val GAP_DEF = 2
    const val LABEL_MIN = 80; const val LABEL_MAX = 130; const val LABEL_DEF = 100
    const val BOTTOM_MIN = 0; const val BOTTOM_MAX = 48; const val BOTTOM_DEF = 0
    const val STRIP_MIN = 32; const val STRIP_MAX = 56; const val STRIP_DEF = 40
    const val POPUP_MIN = 80; const val POPUP_MAX = 140; const val POPUP_DEF = 100
    const val NUB_MIN = 70; const val NUB_MAX = 150; const val NUB_DEF = 100
    const val NUB_ALPHA_MIN = 30; const val NUB_ALPHA_MAX = 100; const val NUB_ALPHA_DEF = 100
    const val CURSOR_SPEED_MIN = 50; const val CURSOR_SPEED_MAX = 200
    const val CURSOR_SPEED_DEF = 100
    /** Base cursor steps at 100% speed (1.1.5 latency tuning). */
    const val CURSOR_STEP_X_DP = 9f
    // Vertical gestures advance rendered lines, which are larger than
    // individual characters. Keep enough travel to select one deliberately.
    const val CURSOR_STEP_Y_DP = 18f

    fun clampHeight(v: Int) = v.coerceIn(HEIGHT_MIN, HEIGHT_MAX)
    fun clampGap(v: Int) = v.coerceIn(GAP_MIN, GAP_MAX)
    fun clampLabel(v: Int) = v.coerceIn(LABEL_MIN, LABEL_MAX)
    fun clampBottom(v: Int) = v.coerceIn(BOTTOM_MIN, BOTTOM_MAX)
    fun clampStrip(v: Int) = v.coerceIn(STRIP_MIN, STRIP_MAX)
    fun clampPopup(v: Int) = v.coerceIn(POPUP_MIN, POPUP_MAX)
    fun clampNub(v: Int) = v.coerceIn(NUB_MIN, NUB_MAX)
    fun clampNubAlpha(v: Int) = v.coerceIn(NUB_ALPHA_MIN, NUB_ALPHA_MAX)
    fun clampCursorSpeed(v: Int) =
        v.coerceIn(CURSOR_SPEED_MIN, CURSOR_SPEED_MAX)

    /** Cursor step in dp at a speed percent: 200% = half step. */
    fun cursorStepDp(baseDp: Float, speedPct: Int): Float =
        baseDp * 100f / clampCursorSpeed(speedPct)

    /** Row height in dp for a base height at a percent setting. */
    fun scaledRowDp(baseDp: Float, heightPct: Int): Float =
        baseDp * clampHeight(heightPct) / 100f

    /** Key label size in dp at a percent setting. */
    fun scaledLabelDp(baseDp: Float, labelPct: Int): Float =
        baseDp * clampLabel(labelPct) / 100f

    /** Nub radius in dp; dragging grows it, size percent scales both. */
    fun nubRadiusDp(dragging: Boolean, nubPct: Int): Float =
        (if (dragging) 9f else 6.5f) * clampNub(nubPct) / 100f

    /**
     * Nub grab radius in dp (1.1.7 P0): was 24dp — a 48dp circle
     * wider than a 36dp key, eating taps on z/x/comma (Kyle: "No z
     * in Spanish"). Now dot vicinity only: dot 6.5 + ring 3.5 +
     * 3 tolerance = 13dp at 100%, capped 16dp at max nub size.
     * Letter centers sit 29-35dp from the anchor, so centers and
     * most of each key type normally; hold/drag on the dot itself
     * still engages cursor, tap on the dot stays a no-op.
     */
    fun nubGrabRadiusDp(nubPct: Int): Float =
        (13f * clampNub(nubPct) / 100f).coerceAtMost(16f)

    /** 0-255 alpha from the opacity percent. */
    fun nubAlpha(opacityPct: Int): Int =
        (255f * clampNubAlpha(opacityPct) / 100f).toInt().coerceIn(0, 255)
}

// ---------- Voice: Whisper on-device (pure logic) ----------

/**
 * Whisper Small q5_1 is bundled for final transcription and optional
 * slower live previews. The SHA-256 is verified at build and extraction.
 * Whisper model weights MIT (OpenAI), whisper.cpp MIT. No runtime downloads.
 */
data class VoiceModel(
    val id: String, val label: String, val fileName: String,
    val sizeBytes: Long, val sha256: String, val bundled: Boolean
)

object VoiceModels {
    val small = VoiceModel(
        "small", "Small multilingual (bundled, most accurate)",
        "ggml-small-q5_1.bin",
        190_085_487L,
        "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb",
        bundled = true)
    // Small is the only shipped model. Retired choices resolve to it.
    val all: List<VoiceModel> = listOf(small)
    fun byId(id: String?): VoiceModel = all.firstOrNull { it.id == id } ?: small
}

/** Plain size text: "57 MB", "31 MB", "512 KB". */
fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> "%.1f GB".format(bytes / 1e9)
    bytes >= 1_000_000L -> "${(bytes + 500_000L) / 1_000_000L} MB"
    bytes >= 1_000L -> "${(bytes + 500L) / 1_000L} KB"
    else -> "$bytes B"
}

enum class VoiceEnginePref(val id: String) {
    AUTO("auto"), WHISPER("whisper"), ANDROID("android");
    companion object {
        fun fromId(id: String?): VoiceEnginePref =
            values().firstOrNull { it.id == id } ?: AUTO
    }
}

enum class VoiceEngine { WHISPER, ANDROID, WHISPER_NO_MODEL }

/**
 * Engine choice: Auto = Whisper once a model is present (bundled
 * base counts), Android until then so the mic never dead-ends.
 * Explicit Whisper with no model reports WHISPER_NO_MODEL so the
 * panel can report unavailable bundled models without failing silently.
 */
fun selectVoiceEngine(pref: VoiceEnginePref, modelPresent: Boolean): VoiceEngine =
    when (pref) {
        VoiceEnginePref.ANDROID -> VoiceEngine.ANDROID
        VoiceEnginePref.WHISPER ->
            if (modelPresent) VoiceEngine.WHISPER else VoiceEngine.WHISPER_NO_MODEL
        VoiceEnginePref.AUTO ->
            if (modelPresent) VoiceEngine.WHISPER else VoiceEngine.ANDROID
    }

/** Initial prompt bias so CRONCH vocabulary transcribes right. */
const val WHISPER_PROMPT =
    "CRONCH, Poultry Council, Lumia Keyboard Reborn, HyperOS, " +
    "bootloader, firmware, fastboot, TWRP, Magisk, Xiaomi, " +
    "crabcakes97, Alpine Ranch, cronchmas."

/**
 * Clean a raw transcript for insertion: trim, collapse whitespace,
 * drop bracketed non-speech tags Whisper sometimes emits, fix
 * spacing before punctuation, capitalize sentence start when the
 * field wants it. Empty result means no speech caught.
 */
fun cleanTranscript(raw: String?, capitalizeStart: Boolean): String {
    var t = raw?.trim().orEmpty()
    if (t.isEmpty()) return ""
    t = t.replace(Regex("\\[[^\\]]*]"), " ")
        .replace(Regex("\\([^)]*\\)"), " ")
        .replace(Regex("\\s+"), " ")
        .replace(Regex("\\s+([,.!?;:%])"), "$1")
        .trim()
    if (t.isEmpty()) return ""
    // Whisper hallucinates these on silence; treat as no speech.
    if (t.lowercase().trim('.', '!', ' ') in
        setOf("you", "thank you", "thanks for watching", "bye")) return ""
    if (capitalizeStart) t = t.replaceFirstChar { it.uppercaseChar() }
    return t
}

/** Join transcript onto existing text with one space where needed. */
fun joinTranscript(before: String, transcript: String): String {
    if (transcript.isEmpty()) return ""
    val needsSpace = before.isNotEmpty() &&
        !before.endsWith(" ") && !before.endsWith("\n") &&
        !before.endsWith("(")
    return (if (needsSpace) " " else "") + transcript + " "
}

/** RMS level 0..1 from PCM16 samples, for the voice panel bars. */
fun pcmLevel(samples: ShortArray, count: Int): Float {
    if (count <= 0) return 0f
    var sum = 0.0
    for (i in 0 until minOf(count, samples.size)) {
        val v = samples[i] / 32768.0
        sum += v * v
    }
    val rms = kotlin.math.sqrt(sum / minOf(count, samples.size))
    return (rms * 3.0).toFloat().coerceIn(0f, 1f)
}

// ---------- Diagnostics log (local only, no typed text) ----------

/**
 * Small ring buffer for on-device diagnosis (cursor-close bug).
 * Events only: nub down/engage/end/cancel, window hidden, finish
 * input, config change. Never typed text, clipboard, or transcripts.
 */
/**
 * Modern toolbar layout in dp: mic 40 left, four 40dp icons
 * right (emoji, clipboard, edit, ellipsis), suggestions center.
 * Narrow widths drop edit first, then clipboard; mic, emoji and
 * ellipsis always stay. Center never below 72dp if avoidable.
 */
data class ModernToolbarLayout(val micDp: Int, val rightIcons: Int,
                               val centerDp: Int)
fun modernToolbarLayout(widthDp: Int): ModernToolbarLayout {
    var right = 4
    while (right > 2 && widthDp - 40 - right * 40 < 72) right--
    return ModernToolbarLayout(40, right,
        maxOf(0, widthDp - 40 - right * 40))
}

/** Latest-wins gate for async suggestion results. */
class LatestWins {
    private var generation = 0
    @Synchronized fun next(): Int = ++generation
    @Synchronized fun isCurrent(gen: Int): Boolean =
        gen == generation
}

/** Tap vs long-press: tap fires on down/up fast path, never
 *  waits out the long-press timer. */
fun tapFiresImmediately(downMs: Long, upMs: Long,
                        longPressMs: Long): Boolean =
    upMs - downMs < longPressMs

/** Power-of-two downsample so decoded thumb fits target px. */
fun thumbSampleSize(w: Int, h: Int, targetPx: Int): Int {
    var sample = 1
    while (w / (sample * 2) >= targetPx &&
        h / (sample * 2) >= targetPx) sample *= 2
    return sample
}

/** Tiny LRU map for thumbnails/glyphs, evicts eldest. */
class LruCache<K, V>(private val cap: Int) {
    private val map = LinkedHashMap<K, V>(16, 0.75f, true)
    @Synchronized fun get(k: K): V? = map[k]
    @Synchronized fun put(k: K, v: V): V? {
        map[k] = v
        var evicted: V? = null
        while (map.size > cap) {
            val eldest = map.entries.first()
            evicted = eldest.value
            map.remove(eldest.key)
        }
        return evicted
    }
    val size: Int @Synchronized get() = map.size
    @Synchronized fun clear() = map.clear()
}

/**
 * Centered suggestion group start offset within its zone:
 * group centered when it fits, scrollable from left edge
 * when it overflows (WP flat centering, Modern too).
 */
fun centeredStripStart(areaW: Float, totalW: Float,
                       scroll: Float): Float =
    if (totalW <= areaW) (areaW - totalW) / 2f else -scroll

object DiagTags {
    val all = listOf("IME", "CURSOR", "COMPOSE", "SWIPE", "VOICE",
        "DICT", "LANG", "MODE", "THEME", "CLIPBOARD",
        "AUTOFILL", "CRASH", "SETUP")
}

/**
 * Logger redaction: events are ours and never carry typed,
 * clipboard or transcript contents by design.
 * This belt-and-braces pass strips quoted strings, emails,
 * and long digit runs (codes/identifiers) before persisting.
 */
fun redactDiag(event: String): String = event
    .replace(Regex("\"[^\"]*\""), "\"[redacted]\"")
    .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+"), "[email]")
    .replace(Regex("\\b\\d{6,}\\b"), "[digits]")
    .take(300)

/** Export format: header + ring buffer lines. */
fun diagExport(version: String, edition: String, api: Int,
               device: String, logText: String): String =
    "Lumia Keyboard Reborn $version ($edition) API $api $device\n" +
    "Events only. No typed, clipboard, or transcript contents.\n" +
    "----\n" + logText.ifBlank { "(empty)" }

class DiagLog(private val cap: Int = 500) {
    private val lines = ArrayDeque<String>()
    @Synchronized
    fun add(atMs: Long, event: String) {
        val totalSec = atMs / 1000
        val stamp = "%02d:%02d:%02d.%03d".format(
            (totalSec / 3600) % 24, (totalSec / 60) % 60,
            totalSec % 60, atMs % 1000)
        lines.addLast("$stamp " + redactDiag(event))
        while (lines.size > cap) lines.removeFirst()
    }
    @Synchronized
    fun text(): String = lines.joinToString("\n")
    val size: Int @Synchronized get() = lines.size
    @Synchronized
    fun clear() = lines.clear()
    companion object {
        fun decode(s: String?, cap: Int = 500): DiagLog {
            val log = DiagLog(cap)
            if (!s.isNullOrEmpty()) {
                for (line in s.split("\n").takeLast(cap)) {
                    if (line.isNotBlank()) log.lines.addLast(line)
                }
            }
            return log
        }
    }
}

/**
 * Bounded diagnostic event queue (1.1.11). Diag.log used to decode,
 * append, re-encode, and persist the whole 500-line log on the
 * caller's thread for every event. Now log() only offers here
 * (non-blocking, drops oldest past cap) and one background drain
 * writes batches. Events only; contents are never logged.
 */
class DiagEventQueue(private val cap: Int = 500) {
    private val queue = ArrayDeque<Pair<Long, String>>()
    @Synchronized
    fun offer(atMs: Long, event: String) {
        queue.addLast(atMs to event)
        while (queue.size > cap) queue.removeFirst()
    }
    @Synchronized
    fun drainAll(): List<Pair<Long, String>> {
        val out = queue.toList(); queue.clear(); return out
    }
    @Synchronized
    fun clear() = queue.clear()
    val size: Int @Synchronized get() = queue.size
}

/**
 * Failed thumbnail ids (1.1.11, Dr. Claude). A corrupt or missing
 * image file never decodes, so it stayed "missing" forever:
 * warm -> fail -> post refresh -> warm again, an endless decode
 * loop. Remember failures and skip them until the entry is
 * re-stored (clear) or leaves history (retainOnly).
 */
class ThumbFailureTracker {
    private val failed = HashSet<String>()
    @Synchronized fun markFailed(id: String) { failed.add(id) }
    @Synchronized fun clear(id: String) { failed.remove(id) }
    @Synchronized fun isFailed(id: String): Boolean = id in failed
    /** Warm only ids with no cached thumb and no past failure. */
    fun shouldWarm(id: String, cached: Boolean): Boolean =
        !cached && !isFailed(id)
    @Synchronized
    fun retainOnly(ids: Collection<String>) { failed.retainAll(ids.toSet()) }
    val size: Int @Synchronized get() = failed.size
}

/**
 * Current-clip text without coerceToText (1.1.11, Dr. Claude).
 * coerceToText on the main thread resolves URI/intent clips
 * through the content resolver. URI and intent items are not
 * text: skip them (image clips take the image path). Plain text
 * is capped; HTML-only clips get tags stripped, then capped.
 */
fun clipItemText(text: String?, html: String?, hasUri: Boolean,
                 hasIntent: Boolean, cap: Int = 100_000): String? {
    if (!text.isNullOrBlank()) return text.take(cap)
    if (hasUri || hasIntent) return null
    if (html.isNullOrBlank()) return null
    val plain = html.take(cap * 2)
        .replace(Regex("<[^>]*>"), " ")
        .replace("&nbsp;", " ").replace("&amp;", "&")
        .replace("&lt;", "<").replace("&gt;", ">")
        .replace(Regex("\\s+"), " ").trim()
    return plain.take(cap).takeIf { it.isNotBlank() }
}

// ---------- Nub hold-to-engage state machine ----------

enum class NubPhase { IDLE, TOUCHED, ENGAGED }

/**
 * WP nub activation: tap-and-hold engages (four arrows show), then
 * drag moves the cursor cardinally. Plain tap does nothing.
 * Release/cancel/outside ends cursor mode only — never input,
 * never hides the keyboard. Pure logic for tests.
 */
class NubEngageState(private val holdMs: Long = 120L) {
    var phase: NubPhase = NubPhase.IDLE
        private set
    private var downAtMs = 0L
    fun down(nowMs: Long) {
        if (phase == NubPhase.IDLE) {
            phase = NubPhase.TOUCHED; downAtMs = nowMs
        }
    }
    /** True once the hold time passed; view calls this on a timer. */
    fun tryEngage(nowMs: Long): Boolean {
        if (phase == NubPhase.TOUCHED && nowMs - downAtMs >= holdMs) {
            phase = NubPhase.ENGAGED; return true
        }
        return false
    }
    val engaged: Boolean get() = phase == NubPhase.ENGAGED
    /** End touch. Returns whether to hide the keyboard: always false. */
    fun end(kind: CursorDragEnd): Boolean {
        phase = NubPhase.IDLE
        return false
    }
    /** Extra pointers / outside touches never end input either. */
    fun outside(): Boolean = false
}

/** Pivot header height: selected 36sp text + padding, never clipped. */
fun pivotHeaderHeightDp(selectedTextSp: Float = 36f): Int =
    kotlin.math.ceil(selectedTextSp * 1.45f).toInt() + 24

/**
 * Phrase suggestions for the strip: slang/tech/profanity multiword
 * entries whose first word was typed exactly, plus squashed aliases
 * (oneui -> One UI). Manual tap only. Toggles gate each list.
 */
fun phraseSuggestions(
    word: String,
    allowOffensive: Boolean,
    allowSlang: Boolean,
    allowTech: Boolean,
    allowSlurs: Boolean = false
): List<String> {
    val w = word.lowercase()
    if (w.isEmpty()) return emptyList()
    val out = ArrayList<String>()
    if (allowTech) {
        TechDict.aliases[w]?.let { out.add(it) }
        TechDict.phrases[w]?.forEach { if (it !in out) out.add(it) }
    }
    if (allowSlang) Slang.phrases[w]?.forEach {
        if (it !in out &&
            Profanity.predictionAllowed(it, allowOffensive, allowSlurs))
            out.add(it)
    }
    if (allowOffensive) {
        for (p in Profanity.words) {
            if (' ' in p && p.substringBefore(' ') == w && p !in out &&
                Profanity.predictionAllowed(p, allowOffensive, allowSlurs))
                out.add(p)
        }
    }
    return out.filterNot(MatureLexicon::containsToken)
}

/** Unknown word worth a +word strip entry (add to dictionary). */
fun offerAddWord(word: String, known: Boolean, learned: Boolean): Boolean =
    word.length >= 3 && !known && !learned &&
        word.all { it.isLetter() || it == '\'' }

// ---------- Languages ----------

/**
 * Standard language packs. Dictionaries are FrequencyWords top 20k
 * per language (MIT); English is the big 200k list. Layouts and
 * long-press accents live in Layouts.alphaFor.
 */
enum class KbLanguage(
    val code: String, val displayName: String, val keyLabel: String,
    val asset: String
) {
    EN("en", "English (US)", "ENG", "words.txt"),
    ES("es", "Español", "ESP", "words_es.txt"),
    FR("fr", "Français", "FRA", "words_fr.txt"),
    DE("de", "Deutsch", "DEU", "words_de.txt"),
    PT("pt", "Português", "POR", "words_pt.txt"),
    IT("it", "Italiano", "ITA", "words_it.txt"),
    NL("nl", "Nederlands", "NED", "words_nl.txt"),
    SV("sv", "Svenska", "SVE", "words_sv.txt"),
    PL("pl", "Polski", "POL", "words_pl.txt"),
    TR("tr", "Türkçe", "TUR", "words_tr.txt"),
    ID("id", "Bahasa Indonesia", "IND", "words_id.txt"),
    RU("ru", "Русский", "РУС", "words_ru.txt");

    companion object {
        fun fromCode(code: String?): KbLanguage =
            values().firstOrNull { it.code == code } ?: EN
        /** Enabled set from stored codes; English always available. */
        fun enabledFrom(stored: String?): List<KbLanguage> {
            val codes = stored?.split(",")?.map { it.trim() }
                ?.filter { it.isNotEmpty() } ?: emptyList()
            val list = values().filter { it.code in codes }
            return if (list.isEmpty()) listOf(EN) else list
        }
        fun encodeEnabled(list: List<KbLanguage>): String =
            list.joinToString(",") { it.code }
        /** Next enabled language after [current], wrapping. */
        fun cycle(enabled: List<KbLanguage>, current: KbLanguage): KbLanguage {
            if (enabled.isEmpty()) return EN
            val i = enabled.indexOf(current)
            return enabled[(i + 1).mod(enabled.size)]
        }
    }
}

// ---------- Clipboard suggestion chip ----------

/**
 * Fresh-copy chip state. Pure logic: chip shows for
 * [ttlMs] after a copy, dies on typing/dismiss/paste, new copy
 * replaces it. Never shown in password fields or when either
 * clipboard toggle is off. Contents are never logged.
 */
/**
 * Screenshot paste chip decision (1.1.11). A screenshot counts
 * when MediaStore says it landed in a Screenshots folder (or
 * the name says screenshot), it is fresh, and we have not
 * already shown this one. Contents never logged.
 */
fun isScreenshotPath(pathOrName: String?): Boolean {
    val s = pathOrName?.lowercase() ?: return false
    return listOf("screenshot", "screen_shot", "screen shot", "screen-shot",
        "screencapture", "screen_capture", "screen capture", "screen-capture", "screencap",
        "截屏", "截图", "截圖", "屏幕快照", "スクリーンショット", "스크린샷",
        "captura de pantalla", "bildschirmfoto", "скриншот").any { it in s }
}

data class ScreenshotCandidate(val id: Long, val addedSec: Long,
    val mime: String, val name: String?, val path: String?,
    val takenMs: Long = 0L, val volume: String? = null,
    val bucket: String? = null) {
    private fun addedMs(): Long = if (addedSec > 100_000_000_000L) addedSec else addedSec * 1000L
    fun recentTime(nowMs: Long, ttlMs: Long = 60_000L): Long? =
        listOf(addedMs(), takenMs).filter { it > 0L && nowMs - it in -5_000L..ttlMs }
            .maxOrNull()
    fun isScreenshot(): Boolean = id > 0L && mime.startsWith("image/", true) &&
        (isScreenshotPath(name) || isScreenshotPath(path) || isScreenshotPath(bucket))
}

/** Select the latest actual screenshot; tolerate OEM delayed indexing
 * and millisecond DATE_ADDED values. Don't replay older screenshots. */
fun newestScreenshotCandidate(rows: List<ScreenshotCandidate>, nowMs: Long,
                              lastShownId: Long,
                              lastShownVolume: String? = null): ScreenshotCandidate? =
    rows.asSequence().filter { it.isScreenshot() }
        .mapNotNull { row -> row.recentTime(nowMs)?.let { row to it } }
        .maxWithOrNull(compareBy<Pair<ScreenshotCandidate, Long>> { it.second }.thenBy { it.first.id })
        ?.first?.takeIf { it.id != lastShownId || (lastShownVolume != null && it.volume != null && it.volume != lastShownVolume) }

/** Avoid unbounded reads of unusually large clipboard images. */
fun readBoundedImage(input: java.io.InputStream, maxBytes: Int): ByteArray? {
    require(maxBytes > 0)
    val out = java.io.ByteArrayOutputStream(minOf(32 * 1024, maxBytes))
    val buf = ByteArray(8192)
    while (true) {
        val n = input.read(buf, 0, minOf(buf.size, maxBytes - out.size() + 1))
        if (n < 0) return out.toByteArray().takeIf { it.isNotEmpty() }
        if (n == 0) continue
        if (n > maxBytes - out.size()) return null
        out.write(buf, 0, n)
    }
}

/** For a resized WebP/HEIF/etc., the actual stored bytes are JPEG, not the original extension. */
fun storedClipImageMime(mime: String, bytes: Int): String {
    val m = mime.lowercase()
    return if (m == "image/gif" || m == "image/png" ||
        (m in setOf("image/jpeg", "image/webp") && bytes <= 2 * 1024 * 1024)) m
    else "image/jpeg"
}

fun screenshotChipWanted(id: Long, dateAddedSec: Long, nowMs: Long,
                         lastShownId: Long,
                         ttlMs: Long = 60_000L): Boolean =
    id > 0L && id != lastShownId &&
        nowMs - dateAddedSec * 1000L in 0..ttlMs

class ClipChipState(private val ttlMs: Long = 20_000L) {
    var text: String? = null
        private set
    var imageUri: String? = null
        private set
    var imageMime: String? = null
        private set
    private var shownAtMs = 0L

    val isImage: Boolean get() = imageUri != null
    val hasContent: Boolean get() = text != null || imageUri != null

    fun onCopyText(value: String, nowMs: Long) {
        if (value.isBlank()) return
        text = value; imageUri = null; imageMime = null; shownAtMs = nowMs; fromScreenshot = false
    }
    var fromScreenshot: Boolean = false
        private set
    fun onCopyImage(uri: String, mime: String, nowMs: Long, screenshot: Boolean = false) {
        text = null; imageUri = uri; imageMime = mime; shownAtMs = nowMs; fromScreenshot = screenshot
    }
    fun visible(nowMs: Long, chipOn: Boolean, historyOn: Boolean,
                password: Boolean): Boolean =
        hasContent && chipOn && historyOn && !password &&
            nowMs - shownAtMs in 0 until ttlMs
    fun expired(nowMs: Long): Boolean =
        hasContent && nowMs - shownAtMs >= ttlMs
    fun dismiss() { text = null; imageUri = null; imageMime = null; fromScreenshot = false }
    /** Typing a word kills the chip; returns true if it was showing. */
    fun onTyping(): Boolean {
        val was = hasContent; dismiss(); return was
    }
    fun preview(maxChars: Int = 28): String =
        if (isImage) (if (fromScreenshot) "Paste screenshot" else "Paste image")
        else clipPreview(text.orEmpty(), maxChars)
}

/**
 * Ellipsize by binary search (1.1.10 clipboard ANR fix).
 * The old view loop dropped one char at a time and re-measured
 * the whole shrinking string every step: O(n^2) measureText on
 * the UI thread per visible row per frame. A 10,000-char history
 * entry scanned ~50M chars per draw; the uncapped current clip
 * at 100k chars scanned ~5B. This probes O(log n) prefixes.
 * [measure] is Paint.measureText in the view, a fake in tests.
 */
fun ellipsizeToWidth(text: String, maxWidth: Float,
                     measure: (String) -> Float): String {
    if (maxWidth <= 0f || text.isEmpty()) return ""
    if (measure(text) <= maxWidth) return text
    if (measure("\u2026") > maxWidth) return "\u2026"
    var lo = 0; var hi = text.length
    while (lo < hi) {
        val mid = (lo + hi + 1) / 2
        if (measure(text.substring(0, mid) + "\u2026") <= maxWidth)
            lo = mid else hi = mid - 1
    }
    var end = lo
    // Never split a grapheme at the cut (1.1.11): surrogate
    // pairs, ZWJ sequences, combining marks, variation
    // selectors, skin-tone modifiers, regional-indicator
    // flag pairs. Back off until the cluster is whole or gone.
    while (end in 1 until text.length) {
        val next = text[end]
        val nextCp = text.codePointAt(end)
        val nextType = Character.getType(next)
        val riBefore = run {
            var n = 0; var i = end
            while (i >= 2 && text[i - 2].isHighSurrogate() &&
                text.codePointAt(i - 2) in 0x1F1E6..0x1F1FF) { n++; i -= 2 }
            n
        }
        when {
            text[end - 1].isHighSurrogate() && next.isLowSurrogate() -> end--
            next == '\u200D' || text[end - 1] == '\u200D' -> end--
            nextType == Character.NON_SPACING_MARK.toInt() ||
                nextType == Character.COMBINING_SPACING_MARK.toInt() ||
                nextType == Character.ENCLOSING_MARK.toInt() -> end--
            nextCp in 0xFE00..0xFE0F || nextCp in 0x1F3FB..0x1F3FF -> end--
            riBefore % 2 == 1 && nextCp in 0x1F1E6..0x1F1FF -> end -= 2
            else -> break
        }
    }
    return text.substring(0, end) + "\u2026"
}

/**
 * Clipboard row display text: single line, hard-capped before any
 * measuring. Paste still uses the full entry; only the row label
 * is capped. Computed once when rows are built, never per frame.
 */
fun clipDisplayText(raw: String, cap: Int = 240): String =
    raw.take(cap).replace('\n', ' ').replace('\r', ' ')
        .replace('\t', ' ')

/**
 * Key feedback throttle (1.1.10): Kyle's logcat showed audio/
 * vibrator superseded spam per key with 2.6-3.3s input response
 * times. Sound+haptics faster than this add churn, not feel.
 */
fun feedbackDue(nowMs: Long, lastMs: Long, minGapMs: Long): Boolean =
    lastMs <= 0L || nowMs - lastMs >= minGapMs

/** Bitmap draw guard: recycled/empty bitmaps render placeholder. */
fun bitmapUsable(recycled: Boolean, width: Int, height: Int): Boolean =
    !recycled && width > 0 && height > 0

/** Single-line truncated chip preview. */
fun clipPreview(raw: String, maxChars: Int = 28): String {
    val oneLine = raw.take(512).replace(Regex("\\s+"), " ").trim()
    return if (oneLine.length <= maxChars) oneLine
        else oneLine.take(maxChars - 1).trimEnd() + "…"
}

// ---------- ASCII emoticons ----------

/** Text inserted for an emoticon tap: face + space. */
fun emoticonInsert(face: String): String = face + " "

/** After inserting, return to letters if the WP setting is on. */
fun emoticonSwitchBack(settingOn: Boolean): Boolean = settingOn

/** Classic faces offered in the strip for a few keywords. */
object AsciiKeywords {
    val map: Map<String, String> = mapOf(
        "happy" to ":-)", "smile" to ":-)", "sad" to ":-(",
        "wink" to ";-)", "laugh" to "XD", "love" to "<3",
        "shrug" to "¯\\_(ツ)_/¯", "angry" to ">:(", "cool" to "B-)",
        "cry" to "T_T", "surprised" to ":-O", "tongue" to ":-P",
        "rawr" to ":3", "cute" to ":3"
    )
    fun face(word: String): String? = map[word.lowercase()]
}

// ---------- Inline autofill (provider chosen in Android settings) ----------

/** Strip owner priority in credential fields. */
enum class StripOwner { AUTOFILL, CLIP_CHIP, SUGGESTIONS }

/**
 * Inline suggestions need API 30+ and the toggle on. The keyboard
 * never sees credential values; the provider renders its own views.
 */
fun autofillInlineEnabled(sdkInt: Int, toggleOn: Boolean): Boolean =
    sdkInt >= 30 && toggleOn

fun stripOwner(autofillShowing: Boolean, clipChipShowing: Boolean,
               credentialField: Boolean): StripOwner = when {
    autofillShowing -> StripOwner.AUTOFILL
    clipChipShowing && !credentialField -> StripOwner.CLIP_CHIP
    else -> StripOwner.SUGGESTIONS
}

// ---------- Android version gates (minSdk 14, Android 4.0) ----------

/** English dictionary lines to load; old phones get a capped tier. */
fun dictionaryLineCap(sdkInt: Int): Int = when {
    sdkInt < 21 -> 60_000
    sdkInt < 26 -> 120_000
    else -> Int.MAX_VALUE
}

/** Feature availability by Android API level. Pure, for tests. */
data class FeatureMatrix(
    val coreTyping: Boolean, val languages: Boolean,
    val clipboardText: Boolean, val imagePaste: Boolean,
    val materialYou: Boolean, val inlineAutofill: Boolean,
    val runtimePermissions: Boolean, val hasGlyphFilter: Boolean
)

fun featureMatrix(sdkInt: Int): FeatureMatrix = FeatureMatrix(
    coreTyping = sdkInt >= 14,
    languages = sdkInt >= 14,
    clipboardText = sdkInt >= 14,
    imagePaste = sdkInt >= 25,
    materialYou = sdkInt >= 31,
    inlineAutofill = sdkInt >= 30,
    runtimePermissions = sdkInt >= 23,
    hasGlyphFilter = sdkInt >= 23
)


// ---------- Voice model resolution (1.1.4) ----------

/**
 * Why Whisper can or cannot run right now. 1.1.3 folded native-load
 * failure into "no model", which lied when the bundled model was
 * present. These states keep the causes apart.
 */
enum class VoiceModelState {
    READY, NEEDS_PREPARE, TINY_NOT_DOWNLOADED,
    BUNDLED_MISSING, NATIVE_UNAVAILABLE
}

fun resolveVoiceModel(
    nativeAvailable: Boolean,
    selectedBundled: Boolean,
    bundledAssetPresent: Boolean,
    extractedPresent: Boolean,
    tinyDownloaded: Boolean
): VoiceModelState = when {
    !nativeAvailable -> VoiceModelState.NATIVE_UNAVAILABLE
    selectedBundled && extractedPresent -> VoiceModelState.READY
    selectedBundled && bundledAssetPresent -> VoiceModelState.NEEDS_PREPARE
    selectedBundled -> VoiceModelState.BUNDLED_MISSING
    tinyDownloaded -> VoiceModelState.READY
    else -> VoiceModelState.TINY_NOT_DOWNLOADED
}

/** Plain panel text per state. Never says download for bundled. */
fun voiceModelMessage(state: VoiceModelState): String = when (state) {
    VoiceModelState.READY -> ""
    VoiceModelState.NEEDS_PREPARE -> "Preparing voice model…"
    VoiceModelState.TINY_NOT_DOWNLOADED ->
        "Voice model unavailable. Pick a bundled model or reinstall Modern."
    VoiceModelState.BUNDLED_MISSING ->
        "Bundled voice model is missing. Reinstall Modern Edition."
    VoiceModelState.NATIVE_UNAVAILABLE ->
        "Whisper engine could not load on this phone. Pick installed on-device Android speech in Typing settings."
}

/** Auto falls back to Android except while bundled model prepares. */
fun voiceUseWhisper(pref: VoiceEnginePref, state: VoiceModelState): Boolean =
    when (pref) {
        VoiceEnginePref.ANDROID -> false
        VoiceEnginePref.WHISPER -> true
        VoiceEnginePref.AUTO -> state == VoiceModelState.READY ||
            state == VoiceModelState.NEEDS_PREPARE
    }

// ---------- Voice panel layout (1.1.4 overlap fix) ----------

/** Word-wrap for panel status text; long words hard-split. */
fun wrapPanelText(text: String, maxChars: Int): List<String> {
    if (text.isBlank() || maxChars <= 0) return emptyList()
    val lines = ArrayList<String>()
    var line = ""
    for (raw in text.trim().split(Regex("\\s+"))) {
        var word = raw
        while (word.length > maxChars) {
            if (line.isNotEmpty()) { lines.add(line); line = "" }
            lines.add(word.substring(0, maxChars))
            word = word.substring(maxChars)
        }
        line = when {
            line.isEmpty() -> word
            line.length + 1 + word.length <= maxChars -> "$line $word"
            else -> { lines.add(line); word }
        }
    }
    if (line.isNotEmpty()) lines.add(line)
    return lines
}

data class VoicePanelLayout(
    val statusTop: Float, val statusLineH: Float,
    val maxStatusLines: Int,
    val micCenterY: Float, val micRadius: Float, val ringPad: Float,
    val meterTop: Float, val meterBottom: Float,
    val privacyTop: Float, val privacyH: Float,
    val buttonsTop: Float, val buttonsH: Float
) {
    val statusBottom: Float get() = statusTop + statusLineH * maxStatusLines
    val micTop: Float get() = micCenterY - micRadius
    val micBottom: Float get() = micCenterY + micRadius
    /** Pulse rings stay inside this band (mic band + ring pad). */
    val ringTop: Float get() = micCenterY - micRadius - ringPad - 2f
    val ringBottom: Float get() = micCenterY + micRadius + ringPad + 2f
    val barsCenterY: Float get() = (meterTop + meterBottom) / 2f
    val privacyBottom: Float get() = privacyTop + privacyH
    val buttonsBottom: Float get() = buttonsTop + buttonsH
}

/**
 * Voice panel bands, top to bottom, never overlapping (1.1.5 fix
 * for Kyle's screenshot: status through the mic, dotted level
 * line across the mic): status band, mic circle with pulse-ring
 * pad reserved, meter band (level bars / transcribing dots,
 * contained width in the view), privacy line, fixed button row.
 * Mic radius shrinks on short panels / 2-line status / big font
 * scale instead of overlapping; privacy line drops on very short
 * panels rather than crowding. All units dp in the view.
 */
fun voicePanelLayout(panelH: Float, buttonH: Float = 44f,
                     statusLines: Int = 1,
                     fontScale: Float = 1f): VoicePanelLayout {
    val scale = fontScale.coerceIn(0.85f, 1.3f)
    var lines = statusLines.coerceIn(1, 2)
    // Tight panel + big font: one ellipsized status line rather
    // than squeezing the mic into the status band.
    if (lines == 2 && panelH - buttonH - (6f + 20f * scale * 2) < 96f)
        lines = 1
    val lineH = 20f * scale
    val statusTop = 6f
    val statusBottom = statusTop + lineH * lines
    val buttonsTop = panelH - buttonH
    var privacyH = if (panelH >= 175f && lines == 1) 16f else 0f
    var meterH = if (panelH >= 210f) 24f else 20f
    fun micBandH(): Float {
        val privacyTop = buttonsTop - privacyH
        val meterBottom = privacyTop - 4f
        val meterTop = meterBottom - meterH
        return (meterTop - 4f) - (statusBottom + 4f)
    }
    if (micBandH() < 52f && privacyH > 0f) privacyH = 0f
    if (micBandH() < 48f) meterH = 14f
    val privacyTop = buttonsTop - privacyH
    val meterBottom = privacyTop - 4f
    val meterTop = meterBottom - meterH
    val micAreaTop = statusBottom + 4f
    val micBandBottom = meterTop - 4f
    val bandH = maxOf(24f, micBandBottom - micAreaTop)
    val ringPad = minOf(11f, bandH * 0.15f)
    val micRadius = minOf(42f, bandH / 2f - ringPad - 2f)
        .coerceAtLeast(12f)
    val micCenterY = micAreaTop + bandH / 2f
    return VoicePanelLayout(statusTop, lineH, lines, micCenterY,
        micRadius, ringPad, meterTop, meterBottom, privacyTop,
        privacyH, buttonsTop, buttonH)
}

/**
 * Speaking-animation amplitude smoothing: fast attack so bars jump
 * with the voice, smooth decay so they fall gently. Pure logic.
 */
fun smoothVoiceLevel(current: Float, target: Float): Float {
    val t = target.coerceIn(0f, 1f)
    val k = if (t > current) 0.55f else 0.18f
    return (current + (t - current) * k).coerceIn(0f, 1f)
}

class VoiceLevelSmoother {
    var current: Float = 0f
        private set
    fun push(raw: Float): Float {
        current = smoothVoiceLevel(current, raw)
        return current
    }
    /** Frame tick with no new sample: gentle decay toward silence. */
    fun decayTick(): Float {
        current = smoothVoiceLevel(current, 0f)
        return current
    }
    fun reset() { current = 0f }
}

/** Bar height fraction: sqrt lifts quiet speech into view. */
fun voiceBarFraction(level: Float): Float =
    kotlin.math.sqrt(level.coerceIn(0f, 1f))

/** Pulse ring radius, contained in the layout ring pad. */
fun voicePulseRadius(micRadius: Float, ringPad: Float,
                     amplitude: Float, phase: Float): Float =
    micRadius + 2f + ringPad * phase.coerceIn(0f, 1f) *
        (0.35f + 0.65f * amplitude.coerceIn(0f, 1f))

/** Pulse ring alpha: louder = stronger, expanding = fading. */
fun voicePulseAlpha(amplitude: Float, phase: Float): Int =
    ((1f - phase.coerceIn(0f, 1f)) *
        amplitude.coerceIn(0f, 1f) * 170f).toInt().coerceIn(0, 255)

// ---------- Emoji continuous scroll (1.1.4) ----------

data class EmojiSectionSpec(val count: Int, val cols: Int)

/**
 * One continuous emoji list: section header + grid rows per section,
 * WP Anniversary order, ASCII last. Pure offset math so drawing
 * only touches visible rows and the bottom bar can highlight the
 * section under the scroll position.
 */
/** Route touch by the drawn panel bounds, independent of top/bottom tab placement. */
enum class EmojiPanelTouch { NONE, TABS, GRID }
fun emojiPanelTouch(y: Float, tabsTop: Float, tabsBottom: Float,
                    gridTop: Float, gridBottom: Float): EmojiPanelTouch = when {
    y >= tabsTop && y < tabsBottom -> EmojiPanelTouch.TABS
    y >= gridTop && y < gridBottom -> EmojiPanelTouch.GRID
    else -> EmojiPanelTouch.NONE
}

class EmojiScrollModel(
    val sections: List<EmojiSectionSpec>,
    val headerH: Float,
    val cellH: Float
) {
    val sectionTops: List<Float>
    val sectionHeights: List<Float>
    val contentHeight: Float

    init {
        val tops = ArrayList<Float>(); val heights = ArrayList<Float>()
        var y = 0f
        for (s in sections) {
            tops.add(y)
            val h = headerH + rowsFor(s) * cellH
            heights.add(h); y += h
        }
        sectionTops = tops; sectionHeights = heights; contentHeight = y
    }

    fun rowsFor(s: EmojiSectionSpec): Int =
        if (s.count <= 0) 1 else (s.count + s.cols - 1) / s.cols

    fun maxScroll(viewportH: Float): Float =
        maxOf(0f, contentHeight - viewportH)

    fun clampScroll(scroll: Float, viewportH: Float): Float =
        scroll.coerceIn(0f, maxScroll(viewportH))

    /** Section whose header is at or just above the scroll top. */
    fun sectionAt(scroll: Float): Int {
        var cur = 0
        for (i in sectionTops.indices) {
            if (sectionTops[i] <= scroll + 1f) cur = i else break
        }
        return cur
    }

    /** Content Y of an item's row top. */
    fun itemTop(section: Int, index: Int): Float {
        val s = sections[section]
        return sectionTops[section] + headerH + (index / s.cols) * cellH
    }

    /**
     * Item at content Y + column, or null on a header / empty row /
     * past the end. Returns (section, index).
     */
    fun locate(contentY: Float, col: Int): Pair<Int, Int>? {
        if (contentY < 0f || contentY >= contentHeight) return null
        val sec = sectionAt(contentY)
        val s = sections[sec]
        if (s.count <= 0 || col !in 0 until s.cols) return null
        val rel = contentY - sectionTops[sec] - headerH
        if (rel < 0f) return null
        val idx = (rel / cellH).toInt() * s.cols + col
        return if (idx < s.count) sec to idx else null
    }

    /** First/last visible row in a section for a scroll window. */
    fun visibleRows(section: Int, scroll: Float, viewportH: Float): IntRange {
        val rows = rowsFor(sections[section])
        val gridTop = sectionTops[section] + headerH
        val first = ((scroll - gridTop) / cellH).toInt().coerceIn(0, rows - 1)
        val last = ((scroll + viewportH - gridTop) / cellH).toInt()
            .coerceIn(0, rows - 1)
        return first..last
    }
}

/** Remembered emoji scroll for the keyboard session. */
class EmojiScrollMemory {
    var scroll: Float = 0f
        private set
    fun save(value: Float) { scroll = maxOf(0f, value) }
    fun restore(maxScroll: Float): Float =
        scroll.coerceIn(0f, maxOf(0f, maxScroll))
}


// ---------- Suggestion strip scroll (1.1.4) ----------

/** Max horizontal strip scroll; long entries stay fully reachable. */
fun stripMaxScroll(entryWidths: List<Float>, areaW: Float): Float =
    maxOf(0f, entryWidths.sum() - areaW)

fun stripClampScroll(scroll: Float, entryWidths: List<Float>,
                     areaW: Float): Float =
    scroll.coerceIn(0f, stripMaxScroll(entryWidths, areaW))

/**
 * Scroll offset that brings entry [index] fully into view, or null
 * if the entry is wider than the area (then its start aligns and
 * swiping reveals the rest; entry widths are measured text + pad,
 * so no entry is truncated by its own cell).
 */
fun stripScrollToReveal(index: Int, entryWidths: List<Float>,
                        areaW: Float): Float? {
    if (index !in entryWidths.indices) return null
    val start = entryWidths.take(index).sum()
    val end = start + entryWidths[index]
    if (entryWidths[index] > areaW) return stripClampScroll(start, entryWidths, areaW)
    return stripClampScroll(end - areaW, entryWidths, areaW)
        .coerceAtMost(start)
}

/** One momentum frame: returns (newScroll, newVelocity). */
fun stripFlingStep(scroll: Float, velocity: Float, dtSec: Float,
                   entryWidths: List<Float>, areaW: Float): Pair<Float, Float> {
    val max = stripMaxScroll(entryWidths, areaW)
    var next = scroll + velocity * dtSec
    var vel = velocity * 0.92f
    if (next <= 0f) { next = 0f; vel = 0f }
    if (next >= max) { next = max; vel = 0f }
    if (kotlin.math.abs(vel) < 12f) vel = 0f
    return next to vel
}

// ---------- Clipboard panel scroll (1.1.12) ----------

/**
 * Row offsets for the clipboard list, built once per data change.
 * Drawing and hit-testing touch only visible rows; the old draw
 * summed every row height and walked all rows every frame, and
 * scrolling had no momentum at all (emoji/strip had fling,
 * clipboard stopped dead on lift, so a 30-entry history took
 * swipe after swipe through a ~3-row viewport).
 */
class ClipScrollLayout(val heights: List<Float>) {
    val tops: FloatArray = FloatArray(heights.size)
    val totalHeight: Float

    init {
        var y = 0f
        for (i in heights.indices) { tops[i] = y; y += heights[i] }
        totalHeight = y
    }

    fun maxScroll(viewportH: Float): Float =
        maxOf(0f, totalHeight - viewportH)

    fun clampScroll(scroll: Float, viewportH: Float): Float =
        scroll.coerceIn(0f, maxScroll(viewportH))

    /** First..last row intersecting [scroll, scroll+viewportH). */
    fun visibleRange(scroll: Float, viewportH: Float): IntRange {
        if (heights.isEmpty() || viewportH <= 0f) return IntRange.EMPTY
        val end = scroll + viewportH
        // Binary search: last row whose top is above the end.
        var lo = 0; var hi = heights.size - 1; var last = 0
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (tops[mid] < end) { last = mid; lo = mid + 1 }
            else hi = mid - 1
        }
        var first = last
        while (first > 0 && tops[first] > scroll) first--
        // first is the row containing scroll, or row 0 above it.
        if (tops[first] + heights[first] <= scroll && first < last)
            first++
        return first..last
    }

    /** Row index at content Y, or -1 past the ends. */
    fun rowIndexAt(contentY: Float): Int {
        if (contentY < 0f || contentY >= totalHeight) return -1
        var lo = 0; var hi = heights.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            when {
                contentY < tops[mid] -> hi = mid - 1
                contentY >= tops[mid] + heights[mid] -> lo = mid + 1
                else -> return mid
            }
        }
        return -1
    }
}

/**
 * Smoothed scroll velocity (px/s) from one move sample.
 * [scrollDeltaPx] is how far the scroll offset moved, so a
 * finger flicking up yields positive velocity (toward history).
 */
fun scrollVelocitySample(prevVel: Float, scrollDeltaPx: Float,
                         dtSec: Float, maxVel: Float): Float {
    if (dtSec <= 0.001f) return prevVel
    val instant = scrollDeltaPx / dtSec
    return (prevVel * 0.55f + instant * 0.45f)
        .coerceIn(-maxVel, maxVel)
}

/**
 * One clipboard momentum frame: returns (newScroll, newVelocity).
 * Friction is time-based (0.92 per 16 ms frame, normalized), so
 * 60 Hz and 120 Hz panels glide the same distance.
 */
fun clipFlingStep(scroll: Float, velocity: Float, dtSec: Float,
                  maxScroll: Float, minVel: Float): Pair<Float, Float> {
    if (maxScroll <= 0f) return 0f to 0f
    var next = scroll + velocity * dtSec
    val frames = (dtSec / 0.016f).coerceIn(0.25f, 4f)
    var vel = velocity * Math.pow(0.92, frames.toDouble()).toFloat()
    if (next <= 0f) { next = 0f; vel = 0f }
    if (next >= maxScroll) { next = maxScroll; vel = 0f }
    if (kotlin.math.abs(vel) < minVel) vel = 0f
    return next to vel
}

// ---------- Settings preview auto-scale (1.1.4) ----------

/**
 * Uniform scale fitting the preview into its container: design
 * width is the reference keyboard width, height is capped.
 * Aspect always preserved; narrow screens shrink, wide screens
 * may grow a little, never past the height cap.
 */
fun previewScale(containerW: Float, naturalH: Float,
                 designW: Float, maxH: Float): Float {
    if (containerW <= 0f || naturalH <= 0f || designW <= 0f || maxH <= 0f)
        return 1f
    return minOf(containerW / designW, maxH / naturalH)
        .coerceIn(0.1f, 1.5f)
}

/** Inverse of the preview transform, for tap-to-select-key. */
fun previewHit(x: Float, y: Float, scale: Float,
               translateX: Float, translateY: Float): Pair<Float, Float> {
    val s = if (scale == 0f) 1f else scale
    return (x - translateX) / s to (y - translateY) / s
}

// ---------- Whisper availability truth (1.1.4) ----------

enum class VoiceAvailability {
    BUNDLED_READY, BUNDLED_PREPARES_ON_USE, BUNDLED_UNAVAILABLE,
    TINY_READY, TINY_NOT_DOWNLOADED, NATIVE_UNAVAILABLE
}

/**
 * Single source of truth for what settings/panel may claim.
 * "Bundled" is only claimed when the asset verified present at
 * the expected size in this build.
 */
fun voiceAvailability(
    nativeAvailable: Boolean,
    selectedBundled: Boolean,
    bundledVerified: Boolean,
    extractedPresent: Boolean,
    tinyDownloaded: Boolean
): VoiceAvailability = when {
    !nativeAvailable -> VoiceAvailability.NATIVE_UNAVAILABLE
    selectedBundled && extractedPresent -> VoiceAvailability.BUNDLED_READY
    selectedBundled && bundledVerified ->
        VoiceAvailability.BUNDLED_PREPARES_ON_USE
    selectedBundled -> VoiceAvailability.BUNDLED_UNAVAILABLE
    tinyDownloaded -> VoiceAvailability.TINY_READY
    else -> VoiceAvailability.TINY_NOT_DOWNLOADED
}

/** Settings line for the selected model. No false bundled claim. */
fun voiceAvailabilityText(a: VoiceAvailability): String = when (a) {
    VoiceAvailability.BUNDLED_READY -> "Selected voice model: bundled, ready."
    VoiceAvailability.BUNDLED_PREPARES_ON_USE ->
        "Selected voice model: bundled. Prepares on first voice use."
    VoiceAvailability.BUNDLED_UNAVAILABLE ->
        "Bundled voice model unavailable in this build. Reinstall Modern or choose installed on-device Android speech."
    VoiceAvailability.TINY_READY -> "Voice model: locally installed, ready."
    VoiceAvailability.TINY_NOT_DOWNLOADED ->
        "Voice model unavailable. Reinstall Modern."
    VoiceAvailability.NATIVE_UNAVAILABLE ->
        "Whisper engine could not load on this phone. On-device Android speech may be available."
}

/** Radio label for the base model; "(bundled)" only when verified. */
fun baseModelLabel(bundledVerified: Boolean): String =
    if (bundledVerified) "Base multilingual (bundled)"
    else "Base multilingual"


// ---------- Nub touch harness (1.1.4 evidence) ----------

/** Clamp a drag point inside keyboard bounds; mode never ends. */
fun nubClampToBounds(x: Float, y: Float, w: Float, h: Float):
    Pair<Float, Float> = x.coerceIn(0f, maxOf(0f, w)) to
        y.coerceIn(0f, maxOf(0f, h))

enum class NubTouchAction { DOWN, MOVE, UP, CANCEL, OUTSIDE,
    EXTRA_DOWN, EXTRA_UP }

/**
 * Simulated nub touch sequences through the real engage/drag/pad
 * state machines. Counts hide emissions from our code: the state
 * machines return "hide?" and every path must answer false.
 * Finger leaving bounds (incl. bottom nav zone) keeps cursor
 * mode; tracking clamps to bounds. No typed text involved.
 */
class NubTouchHarness(
    private val boundsW: Float = 1080f,
    private val boundsH: Float = 900f
) {
    private val control = CursorControl(27f, 48f, 120L, 30f)
    var hideEmissions = 0; private set
    /** Letter commits during nub touch: must stay zero. */
    var commits = 0; private set
    /** Keys crossed that ownership suppressed (count only). */
    var suppressedKeys = 0; private set
    private var lastKeyCell: Pair<Int, Int>? = null
    var charSteps = 0; private set
    var lineSteps = 0; private set
    var moveCount = 0; private set
    var engagedEver = false; private set
    val exitedSides = mutableSetOf<String>()
    val engaged: Boolean get() = control.engaged

    fun feed(action: NubTouchAction, x: Float, y: Float, atMs: Long) {
        when (action) {
            NubTouchAction.DOWN -> {
                // Touch claimed by nub from DOWN: pending key
                // suppressed, zero commits for the whole touch.
                control.down(CursorSource.NUB, x, y, atMs)
                suppressedKeys = 1
                lastKeyCell = (x / 108f).toInt() to (y / 90f).toInt()
            }
            NubTouchAction.MOVE -> {
                moveCount++
                val cell = (x / 108f).toInt() to (y / 90f).toInt()
                if (cell != lastKeyCell) {
                    suppressedKeys++; lastKeyCell = cell
                }
                val (sx, sy) = control.move(x, y, atMs, boundsW, boundsH)
                charSteps += sx; lineSteps += sy
                engagedEver = control.engagedEver
                exitedSides.addAll(control.exitedSides)
            }
            NubTouchAction.UP -> {
                if (control.end(CursorDragEnd.UP)) hideEmissions++
            }
            NubTouchAction.CANCEL -> {
                if (control.end(CursorDragEnd.CANCEL)) hideEmissions++
            }
            NubTouchAction.OUTSIDE, NubTouchAction.EXTRA_DOWN,
            NubTouchAction.EXTRA_UP -> {
                if (control.outside()) hideEmissions++
            }
        }
    }
}


// ---------- Cursor control rebuild (1.1.4) ----------

enum class CursorSource { NONE, NUB, SPACE, EDIT }
enum class CursorPhase { IDLE, TOUCHED, ENGAGED }
enum class CursorRoute { NUB, SPACE_DRAG, SWIPE, KEY, LONG_PRESS }

/**
 * Touch-routing priority, one table, no competing handlers:
 * nub zone > spacebar drag > swipe typing > key press >
 * long-press popup. (Swipe typing itself ships in 1.1.5; the
 * route is reserved so it cannot fight cursor control.)
 */
fun cursorRoute(inNubZone: Boolean, spaceDragActive: Boolean,
                swipeCandidate: Boolean, onKey: Boolean,
                longPressCandidate: Boolean): CursorRoute = when {
    inNubZone -> CursorRoute.NUB
    spaceDragActive -> CursorRoute.SPACE_DRAG
    swipeCandidate -> CursorRoute.SWIPE
    onKey -> CursorRoute.KEY
    longPressCandidate -> CursorRoute.LONG_PRESS
    else -> CursorRoute.KEY
}

/**
 * Single cursor-control state machine owning nub + spacebar
 * drag. Touch claimed on down, zero key commits for the whole
 * touch. Engage (1.1.5 latency tuning, Kyle: "delay when
 * moving"): hold [holdMs] (120ms, was 200) OR clear movement
 * intent — drag past [moveIntentPx] after a brief touch
 * ([moveIntentMs]) — whichever first. Move-intent engage feeds
 * the accumulated delta from the down point, so the cursor
 * moves in the same event instead of discarding pre-engage
 * travel and waiting for another step. Plain tap (no hold, no
 * drag) still does nothing. Cardinal drag = chars/lines with
 * velocity scaling, diagonal resolves to the dominant axis,
 * release/cancel/outside/extra-pointer/bounds-exit end cursor
 * mode only and never hide the keyboard.
 * Selection via shift+nub: deferred (undocumented in WP study).
 */
class CursorControl(
    stepXPx: Float = 27f,
    stepYPx: Float = 48f,
    private val holdMs: Long = 120L,
    private val moveIntentPx: Float = 30f,
    private val moveIntentMs: Long = 35L
) {
    var source: CursorSource = CursorSource.NONE
        private set
    var phase: CursorPhase = CursorPhase.IDLE
        private set
    private val pad = CursorPad(stepXPx, stepYPx)
    private val stepXPx = stepXPx
    private var downAtMs = 0L
    private var downX = 0f; private var downY = 0f
    private var lastX = 0f; private var lastY = 0f
    private var lastMoveMs = 0L
    var moveCount = 0; private set
    var engagedEver = false; private set
    val exitedSides = mutableSetOf<String>()
    val engaged: Boolean get() = phase == CursorPhase.ENGAGED
    val active: Boolean get() = phase != CursorPhase.IDLE

    fun down(src: CursorSource, x: Float, y: Float, atMs: Long) {
        source = src; phase = CursorPhase.TOUCHED
        downAtMs = atMs; moveCount = 0; engagedEver = false
        exitedSides.clear(); pad.reset()
        downX = x; downY = y; lastX = x; lastY = y; lastMoveMs = atMs
    }

    fun tryEngage(atMs: Long): Boolean {
        if (phase == CursorPhase.TOUCHED && atMs - downAtMs >= holdMs) {
            phase = CursorPhase.ENGAGED; engagedEver = true; return true
        }
        return false
    }

    /** Spacebar long-press / slide engages immediately. */
    fun engageNow() {
        if (phase == CursorPhase.TOUCHED) {
            phase = CursorPhase.ENGAGED; engagedEver = true
        }
    }

    /**
     * Move to a raw point. Returns (charSteps, lineSteps),
     * dominant axis only. Bounds exit keeps mode; tracking
     * clamps. Before engage, small movement earns nothing and
     * never types; clear movement intent engages and counts.
     */
    fun move(x: Float, y: Float, atMs: Long,
             boundsW: Float, boundsH: Float, repeatOwnsFrame: Boolean = false): Pair<Int, Int> {
        if (!active) return 0 to 0
        moveCount++
        if (x < 0f) exitedSides.add("left")
        if (x > boundsW) exitedSides.add("right")
        if (y < 0f) exitedSides.add("top")
        if (y > boundsH) exitedSides.add("bottom")
        val (cx, cy) = nubClampToBounds(x, y, boundsW, boundsH)
        var justEngagedByIntent = false
        if (!engaged) {
            val elapsed = atMs - downAtMs
            val distFromDown = kotlin.math.hypot(cx - downX, cy - downY)
            when {
                elapsed >= holdMs -> {
                    phase = CursorPhase.ENGAGED; engagedEver = true
                }
                elapsed >= moveIntentMs && distFromDown >= moveIntentPx -> {
                    phase = CursorPhase.ENGAGED; engagedEver = true
                    justEngagedByIntent = true
                }
                else -> { lastX = cx; lastY = cy; lastMoveMs = atMs
                    return 0 to 0 }
            }
        }
        // Once edge repeat owns the cursor, movement still updates the raw
        // pointer/velocity reference but never banks or emits drag steps.
        // The first frame leaving the edge also rebases, so stale residual
        // travel cannot be emitted as a jump when direct drag resumes.
        if (repeatOwnsFrame) {
            pad.reset()
            lastX = cx; lastY = cy; lastMoveMs = atMs
            return 0 to 0
        }
        // Move-intent: count travel from the down point so the
        // first character lands in this same event. Hold-engage
        // via timer: lastX already tracks the finger.
        val fromX = if (justEngagedByIntent) downX else lastX
        val fromY = if (justEngagedByIntent) downY else lastY
        val dx = cx - fromX; val dy = cy - fromY
        // Intent-engage delta spans the whole touch so far, so
        // velocity uses elapsed-since-down, not the last interval.
        val dtMs = maxOf(12L,
            if (justEngagedByIntent) atMs - downAtMs
            else atMs - lastMoveMs)
        val speedPxPerMs = kotlin.math.hypot(dx, dy) / dtMs
        val stepsPerSec = if (stepXPx > 0f)
            speedPxPerMs / stepXPx * 1000f else 0f
        // One dominant axis per sample. A shallow diagonal cannot bank a hidden line.
        val horizontal = kotlin.math.abs(dx) >= kotlin.math.abs(dy)
        val (sx, sy) = pad.feed(if (horizontal) dx else 0f,
            if (horizontal) 0f else dy, stepsPerSec.coerceAtMost(26f))
        lastX = cx; lastY = cy; lastMoveMs = atMs
        return if (horizontal) sx to 0 else 0 to sy
    }

    fun clearResidual() = pad.reset()

    /** End touch. Returns hide-keyboard: always false. */
    fun end(kind: CursorDragEnd): Boolean {
        source = CursorSource.NONE; phase = CursorPhase.IDLE
        return false
    }

    /** Outside/extra pointer: never ends input, never hides. */
    fun outside(): Boolean = false

    fun reset() {
        source = CursorSource.NONE; phase = CursorPhase.IDLE
        pad.reset()
    }
}

// ---------- Swipe / shape gesture typing (1.1.5) ----------

/**
 * Original shape-writing decoder, WP behavior from WP-STUDY.md:
 * glide across letters, lift commits the best word, strip holds
 * alternatives, backspace right after deletes the whole word.
 * Scoring tuned on synthetic paths (corner-cut + smooth wander)
 * against the shipped wordlist: shape distance between the user
 * path and the ideal letter-center path (both arc-length
 * resampled), first/last anchor distance, path-length ratio, and
 * frequency rank. Candidate prefilter: first/last letter near the
 * path ends, plus LCS alignment between the collapsed candidate
 * and the nearest-key sequence (greedy subsequence breaks when an
 * interior letter is corner-cut: hello loses e, LCS still counts
 * h,l,o). Pure logic, unit-tested with synthetic paths.
 */
data class SwipePoint(val x: Float, val y: Float)

/** Letter-key centers in grid units for a language layout. */
fun swipeKeyCenters(lang: KbLanguage, custom: CustomLetters? = null): Map<Char, SwipePoint> {
    val out = LinkedHashMap<Char, SwipePoint>()
    val original = Layouts.alphaFor(lang, flat = true)
    val rows = (if (lang == KbLanguage.EN) custom?.apply(original) ?: original else original).take(3)
    for ((rowIdx, row) in rows.withIndex()) {
        var x = gridOffsetUnits(row.map { it.weight }.sum())
        for (def in row) {
            if (def.code.length == 1 && def.code[0].isLetter()) {
                out[def.code[0]] = SwipePoint(x + def.weight / 2f, rowIdx.toFloat())
            }
            x += def.weight
        }
    }
    return out
}

fun nationalLayoutAdjacency(lang: KbLanguage): (Char, Char) -> Boolean {
    val centers = swipeKeyCenters(lang)
    return { a, b ->
        if (a == b) true else {
            val x = centers[if (lang == KbLanguage.RU && a == 'ё') 'е' else a]
            val y = centers[if (lang == KbLanguage.RU && b == 'ё') 'е' else b]
            x != null && y != null && kotlin.math.abs(x.x - y.x) <= 1.15f &&
                kotlin.math.abs(x.y - y.y) <= 1f
        }
    }
}

private val swipeAccentBase: Map<Char, Char> = mapOf(
    'à' to 'a', 'á' to 'a', 'â' to 'a', 'ä' to 'a', 'ã' to 'a', 'å' to 'a',
    'æ' to 'a', 'ā' to 'a', 'ç' to 'c', 'ć' to 'c', 'č' to 'c',
    'đ' to 'd', 'ð' to 'd', 'è' to 'e', 'é' to 'e', 'ê' to 'e', 'ë' to 'e',
    'ē' to 'e', 'ė' to 'e', 'ę' to 'e', 'ğ' to 'g', 'ì' to 'i', 'í' to 'i',
    'î' to 'i', 'ï' to 'i', 'ī' to 'i', 'ı' to 'i', 'ł' to 'l',
    'ń' to 'n', 'ò' to 'o', 'ó' to 'o', 'ô' to 'o', 'ö' to 'o', 'õ' to 'o',
    'ø' to 'o', 'œ' to 'o', 'ō' to 'o', 'ř' to 'r', 'ß' to 's',
    'ś' to 's', 'š' to 's', 'ş' to 's', 'ť' to 't', 'ţ' to 't',
    'ù' to 'u', 'ú' to 'u', 'û' to 'u', 'ü' to 'u', 'ū' to 'u',
    'ý' to 'y', 'ÿ' to 'y', 'ž' to 'z', 'ź' to 'z', 'ż' to 'z', 'ё' to 'е'
)

/**
 * Key form of a word for path matching: lowercase letters that
 * exist on the layout (accents fold to their base key, ñ stays ñ
 * where the layout has it), apostrophes/hyphens dropped. Null if
 * any letter has no key (digits, symbols, other scripts).
 */
fun swipeKeyForm(word: String, centers: Map<Char, SwipePoint>): String? {
    val sb = StringBuilder()
    for (raw in word.lowercase()) {
        when {
            raw in centers -> sb.append(raw)
            raw == '\'' || raw == '-' || raw == '’' -> Unit
            else -> {
                val base = swipeAccentBase[raw] ?: return null
                if (base in centers) sb.append(base) else return null
            }
        }
    }
    return sb.toString().ifEmpty { null }
}

/** Double letters collapse: hello -> helo (one pass over l). */
fun swipeCollapsed(form: String): String {
    val sb = StringBuilder()
    for (c in form) if (sb.isEmpty() || sb[sb.length - 1] != c) sb.append(c)
    return sb.toString()
}

/** Arc-length resample to [n] evenly spaced points. */
fun resampleSwipePath(points: List<SwipePoint>, n: Int = 28): List<SwipePoint> {
    if (points.isEmpty()) return emptyList()
    if (points.size == 1 || n <= 1) return List(maxOf(1, n)) { points[0] }
    val seg = FloatArray(points.size - 1)
    var total = 0f
    for (i in seg.indices) {
        val dx = points[i + 1].x - points[i].x
        val dy = points[i + 1].y - points[i].y
        seg[i] = kotlin.math.sqrt(dx * dx + dy * dy)
        total += seg[i]
    }
    if (total <= 0f) return List(n) { points[0] }
    val out = ArrayList<SwipePoint>(n)
    var i = 0; var acc = 0f
    for (k in 0 until n) {
        val target = total * k / (n - 1)
        while (i < seg.size - 1 && acc + seg[i] < target) { acc += seg[i]; i++ }
        val t = if (seg[i] <= 0f) 0f
            else ((target - acc) / seg[i]).coerceIn(0f, 1f)
        out.add(SwipePoint(
            points[i].x + (points[i + 1].x - points[i].x) * t,
            points[i].y + (points[i + 1].y - points[i].y) * t))
    }
    return out
}

fun swipePathLength(points: List<SwipePoint>): Float {
    var total = 0f
    for (i in 0 until points.size - 1) {
        val dx = points[i + 1].x - points[i].x
        val dy = points[i + 1].y - points[i].y
        total += kotlin.math.sqrt(dx * dx + dy * dy)
    }
    return total
}

/** Nearest-key sequence along the path, repeats collapsed. */
fun swipeKeySequence(path: List<SwipePoint>,
                     centers: Map<Char, SwipePoint>,
                     unit: Float): String {
    if (unit <= 0f || centers.isEmpty()) return ""
    val sb = StringBuilder()
    for (p in path) {
        var best: Char? = null; var bestD = Float.MAX_VALUE
        for ((c, ctr) in centers) {
            val dx = ctr.x - p.x; val dy = ctr.y - p.y
            val d = dx * dx + dy * dy
            if (d < bestD) { bestD = d; best = c }
        }
        if (best != null && kotlin.math.sqrt(bestD) <= 0.85f * unit &&
            (sb.isEmpty() || sb[sb.length - 1] != best)) sb.append(best)
    }
    return sb.toString()
}

/** Longest common subsequence length (alignment for prefilter). */
fun swipeLcs(a: String, b: String): Int {
    if (a.isEmpty() || b.isEmpty()) return 0
    var prev = IntArray(b.length + 1)
    for (ch in a) {
        val cur = IntArray(b.length + 1)
        for (j in b.indices) {
            cur[j + 1] = if (ch == b[j]) prev[j] + 1
                else maxOf(prev[j + 1], cur[j])
        }
        prev = cur
    }
    return prev[b.length]
}

/**
 * Swipe start gate: finger moved past threshold AND the gesture
 * looks like a glide (3+ distinct keys or a long path), so a
 * slide-to-neighbor tap correction still types one letter.
 */
fun swipeShouldStart(distPx: Float, thresholdPx: Float,
                     distinctKeys: Int, pathLenPx: Float,
                     unitPx: Float): Boolean =
    distPx > thresholdPx && (distinctKeys >= 3 || pathLenPx >= 1.8f * unitPx)

/**
 * Double-letter loop detection: direction reversals near a key
 * center suggest the finger looped for a double letter
 * (hello, pizza, zoo). Returns candidate letters.
 */
fun swipeLoopLetters(path: List<SwipePoint>,
                     centers: Map<Char, SwipePoint>,
                     unit: Float): Set<Char> {
    if (path.size < 5 || unit <= 0f) return emptySet()
    val out = HashSet<Char>()
    for (i in 2 until path.size - 2) {
        val ax = path[i].x - path[i - 2].x
        val ay = path[i].y - path[i - 2].y
        val bx = path[i + 2].x - path[i].x
        val by = path[i + 2].y - path[i].y
        val la = kotlin.math.hypot(ax.toDouble(), ay.toDouble())
        val lb = kotlin.math.hypot(bx.toDouble(), by.toDouble())
        if (la < 0.25 * unit || lb < 0.25 * unit) continue
        val cos = (ax * bx + ay * by) / (la * lb)
        if (cos < -0.35) {
            var best: Char? = null; var bestD = Float.MAX_VALUE
            for ((c, ctr) in centers) {
                val dx = ctr.x - path[i].x; val dy = ctr.y - path[i].y
                val d = dx * dx + dy * dy
                if (d < bestD) { bestD = d; best = c }
            }
            if (best != null &&
                kotlin.math.sqrt(bestD) <= 0.9f * unit) out.add(best)
        }
    }
    return out
}

/** Local previous-word context for swipe ranking (common pairs). */
val swipeBigrams: Map<String, Set<String>> = mapOf(
    "i" to setOf("am", "have", "will", "can", "was", "love", "need",
        "want", "think", "know", "got", "just"),
    "you" to setOf("are", "have", "can", "will", "know", "want",
        "need", "got", "too"),
    "thank" to setOf("you"), "thanks" to setOf("for", "again"),
    "how" to setOf("are", "much", "many", "long", "about"),
    "what" to setOf("is", "are", "was", "time", "about", "happened"),
    "going" to setOf("to", "home", "out", "back"),
    "want" to setOf("to", "a", "the", "some"),
    "need" to setOf("to", "a", "the", "some", "help"),
    "on" to setOf("the", "my", "a", "it", "me"),
    "in" to setOf("the", "a", "my", "this", "that"),
    "to" to setOf("the", "a", "be", "go", "get", "see", "do"),
    "of" to setOf("the", "a", "my", "this"),
    "for" to setOf("the", "a", "me", "you", "real"),
    "see" to setOf("you", "it", "the", "ya"),
    "love" to setOf("you", "it", "this", "that"),
    "good" to setOf("morning", "night", "luck", "job", "boy"),
    "happy" to setOf("birthday", "new", "to"),
    "merry" to setOf("christmas", "cronchmas"),
    "the" to setOf("poultry", "council", "best", "same", "first",
        "other", "way", "time")
)

/** The current partial word is replaced by a swipe, not used as its context. */
fun swipeContextBefore(before: String): String =
    before.dropLast(currentWord(before).length)

fun swipePreviousWord(context: String): String? =
    context.trimEnd().takeLastWhile { it.isLetter() || it == '\'' }
        .takeIf { it.isNotEmpty() }?.lowercase()

/** Weights calibrate shape vs frequency; baseline retained for reproducible QA. */
data class SwipeRanking(val frequency: Double = 0.20, val shape: Double = 1.0,
                        val anchor: Double = 0.55, val missing: Double = 0.0,
                        val shortlist: Int = 48, val offsetDepth: Double = 0.0,
                        val flexible: Boolean = false, val endpointFan: Int = 3) {
    companion object {
        // Selected only on development paths; evaluated on untouched word and
        // noise-seed partition. Keep legacy weights accessible for comparison.
        val ENGLISH = SwipeRanking(0.04,2.0,0.50,0.1,64,0.45,true,4)
    }
}
/** Case is useful evidence for explicit rare-word/name completions, never a forced replacement. */
fun rankSupplementalCompletions(prefixRaw: String, candidates: List<String>): List<String> {
    val wantsName = prefixRaw.firstOrNull()?.isUpperCase() == true
    return candidates.take(64).sortedWith(compareBy<String>(
        { if ((it.firstOrNull()?.isUpperCase() == true) == wantsName) 0 else 1 },
        { it.length }, { it.lowercase(java.util.Locale.ROOT) }))
}

fun swipeContextTieBonus(scoreGap: Double, shapeGap: Double, inBigram: Boolean, contextualIndex: Int?): Double {
    if (scoreGap > .15 || shapeGap > .075) return 0.0
    val local = contextualIndex?.takeIf { it in 0..4 }?.let { .12 / (1 + it * .35) } ?: 0.0
    return maxOf(if (inBigram) .15 else 0.0, local)
}

class SwipeEngine(candidates: List<Pair<String, Int>>, private val ranking: SwipeRanking = SwipeRanking.ENGLISH) {
    private data class Entry(val display: String, val form: String,
                             val rank: Int)
    private data class Scored(val score: Double, val entry: Entry,
                             val shapeCost: Double)

    // Original multi-channel reranking: ideal key-centre paths plus two
    // rounded/corner-cut alternatives approximate natural finger movement.
    // A bounded offset models imprecise thumb placement without ignoring
    // the absolute location. Work only on the existing shortlist.
    private fun robustShapeCost(user: List<SwipePoint>, userLen: Float,
                                ideal: List<SwipePoint>, unit: Float): Double {
        var best = Double.POSITIVE_INFINITY
        for (cut in if (ranking.flexible) listOf(0f, 0.12f, 0.24f, 0.36f, 0.46f) else listOf(0f, 0.18f, 0.32f)) {
            val corners = ideal.mapIndexed { i, p ->
                if (i == 0 || i == ideal.lastIndex) p else {
                    val a = ideal[i-1]; val b = ideal[i+1]
                    SwipePoint(p.x + ((a.x+b.x)*0.5f-p.x)*cut,
                        p.y + ((a.y+b.y)*0.5f-p.y)*cut)
                }
            }
            val template = resampleSwipePath(corners, user.size)
            var meanX = 0f; var meanY = 0f
            for (i in user.indices) {
                meanX += user[i].x - template[i].x
                meanY += user[i].y - template[i].y
            }
            val cap = (if (ranking.flexible) 0.43f else 0.30f) * unit
            meanX = (meanX / user.size).coerceIn(-cap, cap)
            meanY = (meanY / user.size).coerceIn(-cap, cap)
            var location = 0.0; var relative = 0.0
            for (i in user.indices) {
                val dx = user[i].x - template[i].x
                val dy = user[i].y - template[i].y
                location += kotlin.math.sqrt((dx*dx+dy*dy).toDouble())
                val x = dx-meanX; val y = dy-meanY
                relative += kotlin.math.sqrt((x*x+y*y).toDouble())
            }
            var distance = (0.55*location + 0.45*relative)/(user.size*unit)
            if (ranking.flexible) {
                // Banded elastic comparison allows local path phase differences
                // while retaining the absolute position and endpoint evidence.
                val n = user.size
                var prev = DoubleArray(n + 1) { Double.POSITIVE_INFINITY }
                prev[0] = 0.0
                var cur = DoubleArray(n + 1)
                for (i in 1..n) {
                    java.util.Arrays.fill(cur, Double.POSITIVE_INFINITY)
                    for (j in maxOf(1, i-2)..minOf(n,i+2)) {
                        val xd=user[i-1].x-template[j-1].x-meanX
                        val yd=user[i-1].y-template[j-1].y-meanY
                        val d=kotlin.math.hypot(xd.toDouble(),yd.toDouble())
                        cur[j]=d+minOf(prev[j-1],prev[j]+0.045*unit,cur[j-1]+0.045*unit)
                    }
                    val tmp = prev; prev = cur; cur = tmp
                }
                val elastic=prev[n]/(n*unit)
                distance=0.50*distance+0.50*elastic
            }
            val len = swipePathLength(corners)
            val lengthCost = kotlin.math.abs(kotlin.math.ln(
                maxOf(userLen,0.1f*unit)/maxOf(len,0.1f*unit))).toDouble()
            val cost = 0.6*distance + 0.2*lengthCost + cut*0.09
            if (cost < best) best = cost
        }
        return best
    }
    // Key form depends on layout centers, resolved at decode time
    // per entry and cached by display word.
    private val raw: List<Pair<String, Int>> = candidates
    private var builtFor: Map<Char, SwipePoint>? = null
    private var byFirstLast: Map<Pair<Char, Char>, List<Entry>> = emptyMap()

    private fun build(centers: Map<Char, SwipePoint>) {
        if (builtFor === centers) return
        // Centers maps from the view are new instances per swipe;
        // key-set equality is the real cache key.
        if (builtFor != null && builtFor!!.keys == centers.keys &&
            byFirstLast.isNotEmpty()) { builtFor = centers; return }
        val map = HashMap<Pair<Char, Char>, ArrayList<Entry>>()
        val seen = HashSet<String>()
        for ((display, rank) in raw) {
            val form = swipeKeyForm(display, centers) ?: continue
            val collapsed = swipeCollapsed(form)
            if (collapsed.length < 2) continue
            if (!seen.add(display.lowercase())) continue
            map.getOrPut(collapsed.first() to collapsed.last()) { ArrayList() }
                .add(Entry(display, collapsed, rank))
        }
        byFirstLast = map
        builtFor = centers
    }

    /**
     * Decode a glide path. [centers]/[unit] in the same coordinate
     * space as [path] (grid units in tests, pixels in the view).
     * [extras] are learned/slang/tech/profanity/CRONCH candidates
     * with pseudo-ranks; [allowed] gates every candidate (profanity
     * + slur opt-in matrix). Best first, display forms.
     */
    fun decode(path: List<SwipePoint>, centers: Map<Char, SwipePoint>,
               unit: Float,
               extras: List<Pair<String, Int>> = emptyList(),
               allowed: (String) -> Boolean = { true },
               limit: Int = 8,
               prevWord: String? = null,
               contextWords: List<String> = emptyList()): List<String> {
        if (path.size < 2 || unit <= 0f || centers.isEmpty()) return emptyList()
        build(centers)
        val keySeq = swipeKeySequence(path, centers, unit)
        val userResampled = resampleSwipePath(path)
        val userLen = swipePathLength(path)
        val start = path.first(); val end = path.last()
        fun near(p: SwipePoint): List<Char> = centers.entries
            .sortedBy { val dx = it.value.x - p.x; val dy = it.value.y - p.y
                dx * dx + dy * dy }
            .take(ranking.endpointFan).map { it.key }
        val extraEntries = extras.mapNotNull { (display, rank) ->
            val form = swipeKeyForm(display, centers) ?: return@mapNotNull null
            val collapsed = swipeCollapsed(form)
            if (collapsed.length < 2) null else Entry(display, collapsed, rank)
        }
        val pool = ArrayList<Entry>()
        val seen = HashSet<String>()
        for (f in near(start)) for (l in near(end)) {
            for (e in byFirstLast[f to l].orEmpty()) {
                if (seen.add(e.display.lowercase())) pool.add(e)
            }
        }
        // Extras always considered (learned/CRONCH may start/end on
        // a neighbor key); anchor penalty keeps them honest.
        for (e in extraEntries) pool.add(e)

        // Hoisted (1.1.11): loop letters depend only on the
        // path, not the candidate. Was recomputed per candidate.
        val loopLetters = swipeLoopLetters(path, centers, unit)
        val scored = ArrayList<Scored>()
        val staticContext = prevWord?.lowercase()?.let { swipeBigrams[it] }.orEmpty()
        val contextual = contextWords.map { it.lowercase() }.distinct().take(5)
            .withIndex().associate { it.value to it.index }
        for (e in pool) {
            if (!allowed(e.display)) continue
            val lcs = swipeLcs(e.form, keySeq)
            val miss = e.form.length - lcs
            if (miss > maxOf(1, (e.form.length + 1) / 2)) continue
            // Form letters all have keys by construction (key form).
            val idealPts = e.form.map { centers[it]!! }
            val ideal = resampleSwipePath(idealPts)
            var dist = 0.0
            for (i in userResampled.indices) {
                val dx = userResampled[i].x - ideal[i].x
                val dy = userResampled[i].y - ideal[i].y
                dist += kotlin.math.sqrt((dx * dx + dy * dy).toDouble())
            }
            dist /= userResampled.size * unit
            val first = centers[e.form.first()]!!
            val last = centers[e.form.last()]!!
            val dStartX=first.x-start.x; val dStartY=first.y-start.y
            val dEndX=last.x-end.x; val dEndY=last.y-end.y
            val rawAnchor = (kotlin.math.hypot(dStartX.toDouble(),dStartY.toDouble()) +
                kotlin.math.hypot(dEndX.toDouble(),dEndY.toDouble())) / unit
            val cap=0.42f*unit
            val dx=((dStartX+dEndX)/2f).coerceIn(-cap,cap)
            val dy=((dStartY+dEndY)/2f).coerceIn(-cap,cap)
            val alignedAnchor=(kotlin.math.hypot((dStartX-dx).toDouble(),(dStartY-dy).toDouble())+
                kotlin.math.hypot((dEndX-dx).toDouble(),(dEndY-dy).toDouble()))/unit
            val anchor=(1-ranking.offsetDepth)*rawAnchor+ranking.offsetDepth*alignedAnchor
            val idealLen = swipePathLength(idealPts)
            val lenPen = kotlin.math.abs(kotlin.math.ln(
                maxOf(userLen, 0.1f * unit) / maxOf(idealLen, 0.1f * unit)
            )).toDouble()
            // Tuned weights (synthetic-path grid search, 1.1.5):
            // shape dominates, rank breaks shape ties toward common
            // words, anchor punishes wrong start/end letters.
            val shapeCost = 0.6 * dist + 0.2 * lenPen
            var score = ranking.shape * shapeCost +
                ranking.frequency * kotlin.math.log10(e.rank + 10.0) +
                ranking.anchor * anchor +
                ranking.missing * miss.toDouble() / e.form.length
            // 1.1.7 smarter swipe: turning-point key sequence
            // subsequence bonus, double-letter loop bonus, and
            // previous-word context (local bigram table).
            if (lcs == e.form.length)
                score -= 0.08
            val displayLower = e.display.lowercase()
            for (c in loopLetters) {
                if (displayLower.contains("$c$c")) score -= 0.12
            }
            scored.add(Scored(score, e, 0.6 * dist + 0.2 * lenPen))
        }
        scored.sortBy { it.score }
        // Geometry/frequency/anchors and actual loop evidence choose the
        // robust shortlist; duplicate extras cannot waste shortlist slots.
        val unique = scored.distinctBy { it.entry.display.lowercase() }
        val robustShortlist = unique.take(maxOf(ranking.shortlist, limit)).map { candidate ->
            val points = candidate.entry.form.map { centers.getValue(it) }
            val robust = minOf(candidate.shapeCost, robustShapeCost(userResampled, userLen, points, unit))
            candidate.copy(score = candidate.score + ranking.shape * (robust - candidate.shapeCost),
                shapeCost = robust)
        }.sortedBy { it.score }
        val best = robustShortlist.firstOrNull()
        // One capped context adjustment, after the actual robust shape score.
        // Strong clear paths cannot be overturned by a misleading phrase.
        val shortlist = if (best == null || (staticContext.isEmpty() && contextual.isEmpty())) robustShortlist
        else robustShortlist.map { candidate ->
            val displayLower = candidate.entry.display.lowercase()
            candidate.copy(score = candidate.score - swipeContextTieBonus(candidate.score - best.score,
                candidate.shapeCost - best.shapeCost, displayLower in staticContext, contextual[displayLower]))
        }.sortedBy { it.score }
        val out = ArrayList<String>()
        val outSeen = HashSet<String>()
        for (candidate in shortlist + unique.drop(shortlist.size)) {
            val display = candidate.entry.display
            if (outSeen.add(display.lowercase())) out.add(display)
            if (out.size >= limit) break
        }
        return out
    }
}

/**
 * Extra swipe candidates beyond the dictionary pool, pseudo-ranked:
 * CRONCH first, learned words near-common, profanity/slang/tech
 * below common English. Toggles gate each list; offensive words
 * only with Unfiltered dictionary on, same as typed predictions.
 */
/** Curated everyday words per shipped language (swipe rank). */
val languageCommonWords: Map<String, List<String>> = mapOf(
    "es" to listOf("hola", "gracias", "buenos", "buenas", "porque",
        "también", "mañana", "quiero", "puedo", "tengo"),
    "fr" to listOf("bonjour", "merci", "bonsoir", "salut", "oui",
        "non", "pourquoi", "comment", "toujours", "bonheur"),
    "de" to listOf("danke", "bitte", "hallo", "guten", "morgen",
        "warum", "immer", "vielleicht", "zusammen", "tschüss"),
    "pt" to listOf("obrigado", "obrigada", "bom", "dia", "boa",
        "noite", "porque", "também", "quero", "posso"),
    "it" to listOf("grazie", "ciao", "buongiorno", "buonasera",
        "perché", "sempre", "voglio", "posso", "allora", "bene"),
    "nl" to listOf("dank", "alsjeblieft", "hallo", "goedemorgen",
        "waarom", "altijd", "misschien", "samen", "lekker", "doei"),
    "sv" to listOf("tack", "hej", "god", "morgon", "varför",
        "alltid", "kanske", "tillsammans", "lagom", "fika"),
    "pl" to listOf("dziękuję", "cześć", "dzień", "dobry", "dlaczego",
        "zawsze", "może", "razem", "proszę", "pa"),
    "tr" to listOf("teşekkür", "merhaba", "günaydın", "neden",
        "her", "zaman", "belki", "birlikte", "lütfen", "görüşürüz"),
    "id" to listOf("terima", "kasih", "halo", "selamat", "pagi",
        "kenapa", "selalu", "mungkin", "bersama", "tolong"))

fun swipeExtras(learned: List<String>, cronchMode: Boolean,
                allowOffensive: Boolean, allowSlurs: Boolean,
                allowSlang: Boolean, allowTech: Boolean,
                english: Boolean,
                langCode: String = "en"): List<Pair<String, Int>> {
    if (!english) {
        // Everyday words corpus frequency ranks bury (danke,
        // bonjour): curated common set, near-common rank.
        // Unfiltered dictionary extras ride along in every
        // language (1.1.14), gated the same as English.
        val common = languageCommonWords[langCode].orEmpty()
            .mapIndexed { i, w -> w to 120 + i }
        val profane = if (allowOffensive)
            Profanity.singleWords.mapIndexedNotNull { i, w ->
                if (!MatureLexicon.containsToken(w) && Profanity.predictionAllowed(w, true, allowSlurs))
                    w to 1800 + i * 2 else null
            } else emptyList()
        return learned.filter { !MatureLexicon.containsToken(it) && Profanity.predictionAllowed(it, allowOffensive, allowSlurs) }.mapIndexed { i, w -> w to 30 + i } +
            common + profane
    }
    val out = ArrayList<Pair<String, Int>>()
    if (cronchMode) out.add("CRONCH" to 5)
    learned.filter { !MatureLexicon.containsToken(it) && Profanity.predictionAllowed(it, allowOffensive, allowSlurs) }.forEachIndexed { i, w -> out.add(w to 30 + i) }
    if (allowOffensive) {
        Profanity.singleWords.forEachIndexed { i, w ->
            if (!MatureLexicon.containsToken(w) && Profanity.predictionAllowed(w, true, allowSlurs))
                out.add(w to 1800 + i * 2)
        }
    }
    if (allowSlang) Slang.singleWords.forEachIndexed { i, w ->
        out.add(w to 2500 + i * 2)
    }
    if (allowTech) TechDict.singleTerms.forEachIndexed { i, w ->
        out.add(w to 2500 + i * 2)
    }
    return out
}



// ---------- Swipe auto-space (1.1.13) ----------

/**
 * Swipe commits word + one auto-space. A space tap right after
 * that word is the same separator, not a second one (Kyle
 * 2026-12-26: swipe left 2 spaces). True only when the text
 * before the cursor ends with exactly that swipe word + space.
 */
fun swipeAutoSpacePending(before: String, lastSwipeWord: String?): Boolean =
    !lastSwipeWord.isNullOrEmpty() && before.endsWith("$lastSwipeWord ")

/** Auto-space to append after a swipe/suggestion word: none when
 *  a space already follows the cursor (mid-text swipe), else one. */
fun autoSpaceAfterWord(after: String): String =
    if (after.startsWith(" ")) "" else " "

/** Punctuation typed right after a swipe word attaches to the
 *  word: the auto-space is trimmed first ("word ." -> "word."). */
fun swipePunctTrimsSpace(before: String, lastSwipeWord: String?,
                         out: String): Boolean =
    out.length == 1 && out[0] in ".,!?;:%)]}" &&
        swipeAutoSpacePending(before, lastSwipeWord)

// ---------- Unicode symbol panel (1.1.7) ----------

/** One Unicode symbol: glyph, plain name, category. */
data class UnicodeSymbol(val glyph: String, val name: String,
                         val category: String) {
    val codepoint: String
        get() = "U+" + glyph.codePoints().toArray()
            .joinToString(" U+") { "%04X".format(it) }
}

object UnicodeSymbols {
    private fun cat(name: String, pairs: List<Pair<String, String>>) =
        pairs.map { UnicodeSymbol(it.first, it.second, name) }
    val categories: List<Pair<String, List<UnicodeSymbol>>> = listOf(
        "Temperature" to cat("Temperature", listOf(
            "°" to "degree", "℃" to "degrees celsius",
            "℉" to "degrees fahrenheit", "°C" to "celsius",
            "°F" to "fahrenheit", "°K" to "kelvin",
            "☀" to "sun", "☁" to "cloud", "☂" to "umbrella rain",
            "❄" to "snowflake", "⚡" to "lightning bolt",
            "🌡" to "thermometer", "∆" to "delta change",
            "µ" to "micro", "Ω" to "ohm omega")),
        "Math" to cat("Math", listOf(
            "∑" to "sum sigma", "∏" to "product", "√" to "square root",
            "∞" to "infinity", "≈" to "approximately equal",
            "≠" to "not equal", "≤" to "less or equal",
            "≥" to "greater or equal", "±" to "plus minus",
            "×" to "multiply times", "÷" to "divide",
            "π" to "pi", "θ" to "theta", "λ" to "lambda",
            "α" to "alpha", "β" to "beta", "γ" to "gamma",
            "δ" to "delta", "ε" to "epsilon", "φ" to "phi",
            "ω" to "omega", "∫" to "integral", "∂" to "partial",
            "∈" to "element of", "∅" to "empty set",
            "½" to "one half fraction", "⅓" to "one third fraction",
            "¼" to "one quarter fraction", "¾" to "three quarters",
            "²" to "superscript two squared", "³" to "superscript three cubed",
            "⁻" to "superscript minus", "₁" to "subscript one",
            "₂" to "subscript two")),
        "Arrows" to cat("Arrows", listOf(
            "←" to "left arrow", "→" to "right arrow",
            "↑" to "up arrow", "↓" to "down arrow",
            "↔" to "left right arrow", "⇒" to "implies double arrow",
            "⇐" to "double left arrow", "⇑" to "double up arrow",
            "⇓" to "double down arrow", "↩" to "return arrow",
            "↪" to "hook arrow", "⟳" to "reload circular arrow")),
        "Currency" to cat("Currency", listOf(
            "$" to "dollar", "€" to "euro", "£" to "pound sterling",
            "¥" to "yen yuan", "₹" to "rupee", "₽" to "ruble",
            "₿" to "bitcoin", "¢" to "cent", "₩" to "won",
            "₺" to "turkish lira", "zł" to "polish zloty")),
        "Punctuation" to cat("Punctuation", listOf(
            "—" to "em dash", "–" to "en dash", "…" to "ellipsis",
            "«" to "left guillemet quote", "»" to "right guillemet quote",
            "¿" to "inverted question mark",
            "¡" to "inverted exclamation mark",
            "“" to "left double quote", "”" to "right double quote",
            "‘" to "left single quote", "’" to "right single quote apostrophe",
            "•" to "bullet", "·" to "middle dot", "§" to "section sign",
            "¶" to "paragraph pilcrow", "†" to "dagger",
            "‡" to "double dagger")),
        "Greek" to cat("Greek",
            "αβγδεζηθικλμνξοπρστυφχψω".map { it.toString() to "greek $it" } +
            "ΑΒΓΔΕΖΗΘΙΚΛΜΝΞΟΠΡΣΤΥΦΧΨΩ".map { it.toString() to "greek capital $it" }),
        "Shapes" to cat("Shapes", listOf(
            "★" to "star", "☆" to "hollow star", "●" to "filled circle",
            "○" to "hollow circle", "■" to "filled square",
            "□" to "hollow square", "▲" to "filled triangle",
            "△" to "hollow triangle", "◆" to "filled diamond",
            "◇" to "hollow diamond", "♥" to "heart suit",
            "♦" to "diamond suit", "♣" to "club suit",
            "♠" to "spade suit", "█" to "full block",
            "▓" to "dark shade block", "▒" to "medium shade block",
            "░" to "light shade block", "│" to "box vertical line",
            "─" to "box horizontal line", "✓" to "check mark",
            "✗" to "cross mark", "♪" to "music note",
            "♫" to "music notes", "©" to "copyright",
            "®" to "registered trademark", "™" to "trademark")),
        "Weather" to cat("Weather", listOf(
            "☀" to "sun sunny", "☁" to "cloud cloudy",
            "☂" to "umbrella rain", "☃" to "snowman",
            "❄" to "snowflake snow", "⚡" to "lightning storm",
            "☾" to "moon crescent", "★" to "star night",
            "♈" to "aries zodiac", "♉" to "taurus zodiac",
            "♊" to "gemini zodiac", "♋" to "cancer zodiac",
            "♌" to "leo zodiac", "♍" to "virgo zodiac",
            "♎" to "libra zodiac", "♏" to "scorpio zodiac",
            "♐" to "sagittarius zodiac", "♑" to "capricorn zodiac",
            "♒" to "aquarius zodiac", "♓" to "pisces zodiac"))
    )
    val all: List<UnicodeSymbol> = categories.flatMap { it.second }

    /** Search by name words or U+XXXX codepoint. Local index only. */
    fun search(query: String, limit: Int = 40): List<UnicodeSymbol> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val cp = q.removePrefix("u+").uppercase()
        return all.filter {
            it.name.contains(q) || it.codepoint.contains(cp) ||
                it.glyph == query.trim()
        }.distinctBy { it.glyph }.take(limit)
    }
}

/** Recents list update: newest first, deduped, capped. */
fun pushRecentSymbol(recents: List<String>, glyph: String,
                     cap: Int = 24): List<String> =
    (listOf(glyph) + recents.filter { it != glyph }).take(cap)

// ---------- Voice commands + formatting (1.1.7) ----------

/**
 * Spoken commands in a transcript: period, comma, question
 * mark, exclamation mark, new line, new paragraph, delete
 * that / scratch that (drops last sentence), caps on/off.
 * Pure text transform; formatting toggle gates it in service.
 */
fun applyVoiceCommands(raw: String): String {
    var t = " " + raw.trim() + " "
    // delete that / scratch that: drop sentence before command.
    for (cmd in listOf("delete that", "scratch that")) {
        var idx = t.lowercase().indexOf(" $cmd")
        while (idx >= 0) {
            val before = t.substring(0, idx).trimEnd()
            val cut = maxOf(before.lastIndexOf(". "),
                before.lastIndexOf("! "), before.lastIndexOf("? "),
                before.lastIndexOf("\n"))
            val kept = if (cut >= 0) before.substring(0, cut + 1) else ""
            val after = t.substring(idx + cmd.length + 1)
            t = " " + kept.trim() + " " + after.trim() + " "
            idx = t.lowercase().indexOf(" $cmd")
        }
    }
    t = t.replace(Regex("(?i)\\s+new paragraph\\b"), "\n\n")
        .replace(Regex("(?i)\\s+new line\\b"), "\n")
        .replace(Regex("(?i)\\s+question mark\\b"), "?")
        .replace(Regex("(?i)\\s+exclamation (mark|point)\\b"), "!")
        .replace(Regex("(?i)\\s+period\\b"), ".")
        .replace(Regex("(?i)\\s+comma\\b"), ",")
        .replace(Regex("(?i)\\s+colon\\b"), ":")
        .replace(Regex("(?i)\\s+semicolon\\b"), ";")
    // caps on/off spans
    val caps = Regex("(?i)caps on\\b(.*?)\\bcaps off\\b",
        RegexOption.DOT_MATCHES_ALL)
    t = caps.replace(t) { it.groupValues[1].uppercase() }
    t = t.replace(Regex("(?i)\\bcaps (on|off)\\b"), " ")
    // Emoji names, basic.
    val emoji = mapOf(
        "chicken emoji" to "🐔", "moai emoji" to "🗿",
        "fire emoji" to "🔥", "heart emoji" to "❤️",
        "laughing emoji" to "😂", "thumbs up emoji" to "👍")
    for ((k, v) in emoji)
        t = t.replace(Regex("(?i)\\b" + Regex.escape(k) + "\\b"), v)
    return t.replace(Regex("[ \\t]+"), " ")
        .replace(Regex(" +([,.!?;:])"), "$1")
        .replace(Regex(" *\n *"), "\n").trim()
}

/** Spoken small numbers to digits (basic formatting). */
fun formatSpokenNumbers(raw: String): String {
    val ones = mapOf("zero" to 0, "one" to 1, "two" to 2,
        "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "thirteen" to 13,
        "fourteen" to 14, "fifteen" to 15, "sixteen" to 16,
        "seventeen" to 17, "eighteen" to 18, "nineteen" to 19)
    val tens = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40,
        "fifty" to 50, "sixty" to 60, "seventy" to 70,
        "eighty" to 80, "ninety" to 90)
    var t = raw
    for ((w, v) in tens) for ((o, ov) in ones) {
        if (ov in 1..9) t = t.replace(
            Regex("(?i)\\b$w[ -]$o\\b"), (v + ov).toString())
    }
    for ((w, v) in tens + ones)
        t = t.replace(Regex("(?i)\\b$w\\b"), v.toString())
    return t
}

/** Live partial schedule: decode when enough new audio arrived. */
fun livePartialDue(samplesNow: Int, samplesAtLastDecode: Int,
                   msSinceLastDecode: Long,
                   sampleRate: Int = 16_000): Boolean =
    samplesNow >= sampleRate * 3 &&
        samplesNow - samplesAtLastDecode >= sampleRate * 3 &&
        msSinceLastDecode >= 4_000

/** Composing region for the current word, or null. Pure. */
fun composingRegion(wordLength: Int, cursorPos: Int): Pair<Int, Int>? =
    if (wordLength <= 0 || cursorPos < wordLength) null
    else (cursorPos - wordLength) to cursorPos

/** Feature toggle defaults audit (plain copy in settings). */
val featureToggleDefaults: Map<String, Boolean> = mapOf(
    "live_transcription" to false,
    "unicode_panel" to true,
    "voice_formatting" to true,
    "silence_auto_stop" to false,
    "swipe_typing" to true,
    "cursor_nub" to true,
    "suggestions" to true,
    "emoji_suggestions" to true,
    "clip_suggestions" to true,
    "clip_history_on" to true,
    "metro_animations" to true,
    "sound" to true,
    "vibrate" to true,
    "slang_dict" to true,
    "tech_dict" to true,
    "unfiltered_dictionary" to false,
    "cronch_mode" to true,
    "autofill_suggestions" to true,
    "tts_readback" to false
)

// ---------- Screenshot / transient-hide restore guard (1.1.6) ----------

/**
 * Kyle: taking a screenshot while the keyboard is open closes it
 * (HyperOS). Our code has no hide call anywhere; the system hides
 * the IME window for the screenshot UI and does not bring it back.
 *
 * This guard decides whether a hide looks like that transient
 * system interruption (restore the keyboard) or a real dismissal
 * (never reopen). Restore requires ALL of:
 *  - keyboard was visible when hidden,
 *  - user did not intentionally dismiss (Back key),
 *  - input connection still active (no finish/unbind = no app
 *    switch, no field unfocus, no Home),
 *  - a transient-interruption signal near the hide (volume/screenshot
 *    key, config change, window focus loss, screenshot image saved
 *    to MediaStore, screenshot image landing on the clipboard),
 *  - hide is recent, attempts capped.
 * A plain swipe-down/back dismissal has no signal or is marked
 * intentional, so it is never fought. Pure logic for tests.
 */
enum class TransientSignal {
    VOLUME_KEY, SCREENSHOT_KEY, CONFIG_CHANGE,
    WINDOW_FOCUS_LOSS, CLIP_IMAGE, MEDIA_IMAGE,
    // Android 14+ Activity screen-capture callback (positive mark).
    SCREENSHOT_CALLBACK,
    // Engaged nub drag exited the keyboard bounds (log-proven
    // cursor-close: exit top y=-46..-321, then system hides IME).
    // Finger was mid-cursor-drag, not an intentional dismissal.
    NUB_EXIT,
    // Cursor drag (nub/space/edit) was engaged or just ended
    // when the system hid us (Kyle log 23:04:10 NO_SIGNAL after
    // space-cursor hide). Not an intentional dismissal.
    CURSOR_DRAG
}

enum class RestoreDecision {
    RESTORE, NO_NOT_VISIBLE, NO_INTENTIONAL, NO_INPUT_INACTIVE,
    NO_SIGNAL, NO_STALE, NO_ATTEMPTS_LEFT
}

class ImeVisibilityGuard(
    private val signalWindowBeforeMs: Long = 4_000L,
    private val restoreWindowMs: Long = 8_000L,
    private val maxAttempts: Int = 2
) {
    var visible = false
        private set
    var inputActive = false
        private set
    var intentionalDismiss = false
        private set
    var attempts = 0
        private set
    var lastSignal: TransientSignal? = null
        private set
    private var signalAtMs = -1L
    private var positiveScreenshotAtMs = -1L
    private var hiddenAtMs = -1L
    private var wasVisibleAtHide = false

    fun onShown() {
        visible = true
        intentionalDismiss = false
        attempts = 0
        hiddenAtMs = -1L
        wasVisibleAtHide = false
        positiveScreenshotAtMs = -1L
        lastSignal = null
        signalAtMs = -1L
    }

    /** Input started (or restarted) for a field. New editors cannot inherit
     * a restore request originating from another field. */
    fun onInputStarted(sameEditor: Boolean = true) {
        inputActive = true
        if (!sameEditor) {
            positiveScreenshotAtMs = -1L
            hiddenAtMs = -1L
            wasVisibleAtHide = false
            attempts = 0
            lastSignal = null
            signalAtMs = -1L
        }
    }

    /** Any genuine finish/unbind invalidates pending restoration. */
    fun onInputFinished() {
        inputActive = false
        positiveScreenshotAtMs = -1L
        lastSignal = null
        signalAtMs = -1L
    }

    /** Back/hide: never fight an intentional dismiss. */
    fun onIntentionalDismiss() {
        intentionalDismiss = true
        positiveScreenshotAtMs = -1L
    }

    fun onTransientSignal(kind: TransientSignal, nowMs: Long) {
        lastSignal = kind
        signalAtMs = nowMs
        // Image arrival, generic window focus loss, configuration and one
        // volume key are weak diagnostic signals, not authority to reopen.
        if (inputActive && !intentionalDismiss &&
            (kind == TransientSignal.SCREENSHOT_CALLBACK || kind == TransientSignal.SCREENSHOT_KEY))
            positiveScreenshotAtMs = nowMs
    }

    /** Window hidden. Returns the restore decision at hide time. */
    fun onHidden(nowMs: Long): RestoreDecision {
        wasVisibleAtHide = visible
        visible = false
        hiddenAtMs = nowMs
        return decide(nowMs)
    }

    /**
     * Re-decide at attempt time: a screenshot signal (MediaStore /
     * clipboard image) can land shortly AFTER the hide, so a
     * NO_SIGNAL at hide time can become RESTORE a moment later.
     */
    fun decide(nowMs: Long): RestoreDecision {
        if (!wasVisibleAtHide) return RestoreDecision.NO_NOT_VISIBLE
        if (intentionalDismiss) return RestoreDecision.NO_INTENTIONAL
        if (!inputActive) return RestoreDecision.NO_INPUT_INACTIVE
        if (attempts >= maxAttempts) return RestoreDecision.NO_ATTEMPTS_LEFT
        if (hiddenAtMs < 0L || nowMs - hiddenAtMs > restoreWindowMs)
            return RestoreDecision.NO_STALE
        val screenshotFresh = positiveScreenshotAtMs >= 0L &&
            positiveScreenshotAtMs >= hiddenAtMs - signalWindowBeforeMs &&
            positiveScreenshotAtMs <= nowMs
        if (!screenshotFresh) return RestoreDecision.NO_SIGNAL
        return RestoreDecision.RESTORE
    }

    fun hasRecentScreenshot(nowMs: Long): Boolean =
        !intentionalDismiss && positiveScreenshotAtMs >= 0L &&
            nowMs - positiveScreenshotAtMs in 0..restoreWindowMs

    fun noteAttempt() { attempts++ }

    /** Same-editor restart is not a screenshot signal by itself. Caller
     * also verifies the editor identity and actual active connection. */
    fun decideOnRestart(nowMs: Long): RestoreDecision = decide(nowMs)

    /** Milliseconds since hide, or -1 if not hidden. */
    fun hiddenForMs(nowMs: Long): Long =
        if (hiddenAtMs < 0L) -1L else nowMs - hiddenAtMs
}

/**
 * Panel to reopen after a transient hide / input restart. Emoji,
 * clipboard, edit and symbol panels survive a screenshot; the
 * voice panel does not (recording is discarded on hide), so it
 * falls back to letters. Unknown names fall back to letters.
 */
fun preservedPanelName(saved: String?): String = when (saved) {
    "ALPHA", "SYM", "SYM2", "NUMBER", "EMOJI", "CLIPBOARD", "EDIT" -> saved
    else -> "ALPHA"
}

/**
 * Page transitions for the page-switch keys (1.1.14). abc always
 * returns to letters, &123 opens symbols, long-press &123 opens
 * the number pad, so letters -> number pad -> letters works in
 * any field. Other keys leave the page alone.
 */
fun pageAfterKey(current: String, code: String): String = when (code) {
    Layouts.ABC -> "ALPHA"
    Layouts.SYM -> "SYM"
    Layouts.SYM2 -> "SYM2"
    Layouts.NUMPAD -> "NUMBER"
    else -> current
}

/**
 * Page for a NEW input field (1.1.14). inputClass is the Android
 * InputType class (text=1, number=2, phone=3, datetime=4).
 * Numeric fields open the number pad. Text fields never inherit
 * a leftover number pad from the previous field: that was the
 * trap in Kyle's screenshot, a Messenger text field stuck on
 * the pad with no abc key. Other panels keep the existing
 * transient-hide preservation.
 */
fun pageForNewInput(inputClass: Int, saved: String?): String = when {
    inputClass == 2 || inputClass == 3 || inputClass == 4 -> "NUMBER"
    saved == "NUMBER" || saved == "CLIPBOARD" || saved == "EMOJI" -> "ALPHA"
    else -> preservedPanelName(saved)
}

/**
 * Page when the SAME field restarts or the keyboard re-shows
 * after a transient hide: keep what the user picked, including
 * letters chosen from a numeric field's pad or the pad itself.
 */
fun pageForRestart(saved: String?): String = preservedPanelName(saved)

/** Emoji is a temporary panel. Only a confirmed same-editor screenshot
 * interruption may preserve it; a manual/ordinary reopen starts typing. */
fun pageAfterEmojiReopen(saved: String?, inputClass: Int, sameEditor: Boolean,
    screenshot: Boolean, explicitBack: Boolean): String =
    if (saved != "EMOJI") preservedPanelName(saved)
    else if (sameEditor && screenshot && !explicitBack) "EMOJI"
    else pageForNewInput(inputClass, saved)

/** A normal hide must not resume a clipboard panel. A deliberate helper
 * return or confirmed screenshot can preserve it, only in the same editor. */
fun pageAfterClipboardReopen(saved: String?, inputClass: Int, sameEditor: Boolean,
    helperReturn: Boolean, screenshot: Boolean, explicitBack: Boolean): String =
    if (saved != "CLIPBOARD") preservedPanelName(saved)
    else if (sameEditor && !explicitBack && (helperReturn || screenshot)) "CLIPBOARD"
    else pageForNewInput(inputClass, saved)


// ---------- Cursor edge auto-repeat (1.1.6) ----------

/**
 * Root cause from Kyle's log 2026-12-25: dragging UP to move
 * cursor lines, finger exits the IME window top (y=-46..-321),
 * touch lands outside, editor/system finishes+hides the IME.
 * Commits=0, no hide call from us. Fix: while engaged and the
 * finger is held in an edge zone INSIDE the keyboard, the cursor
 * keeps moving that direction at a speed-scaled rate, so there
 * is never a need to drag outside. Release stops. Pure logic.
 */
enum class EdgeDir { NONE, LEFT, RIGHT, UP, DOWN }

/** Independently drawn from Kyle's active WinDroid reference screenshots.
 * Tip distance ~1.13 key pitches, head half-width/length ~0.23 pitch.
 * Only the selected direction has a full center-to-tip shaft. */
data class W10NubArrowStyle(val tip:Float,val head:Float,val headStroke:Float,val shaftStroke:Float)
fun w10NubArrowStyle(pitch:Float, available:Float):W10NubArrowStyle {
    val p=pitch.coerceAtLeast(1f)
    val tip=minOf(p*1.13f,available.coerceAtLeast(0f))
    return W10NubArrowStyle(tip,minOf(p*.23f,tip*.40f),p*.034f,p*.065f)
}

/** Visual highlight only: report deliberate dominant-axis finger motion. */
fun nubArrowDirection(dx: Float, dy: Float, deadZonePx: Float, previous: EdgeDir = EdgeDir.NONE): EdgeDir {
    val ax = kotlin.math.abs(dx); val ay = kotlin.math.abs(dy)
    if (maxOf(ax, ay) < deadZonePx) return previous
    return if (ax >= ay) {
        if (dx < 0f) EdgeDir.LEFT else EdgeDir.RIGHT
    } else if (dy < 0f) EdgeDir.UP else EdgeDir.DOWN
}


/** Feedback reflects the signed direction actually emitted by the cursor. */
fun nubArrowFromSteps(horizontalSteps: Int, verticalSteps: Int, previous: EdgeDir): EdgeDir {
    if (horizontalSteps == 0 && verticalSteps == 0) return previous
    return nubArrowDirection(horizontalSteps.toFloat(), verticalSteps.toFloat(), 1f, previous)
}

/**
 * Edge direction for a finger at (x,y) in a w x h keyboard.
 * Requires real travel from the touch-down point in that
 * direction, so holding the nub still near the bottom/left
 * anchor never auto-repeats. Dominant axis by edge distance.
 */
fun edgeRepeatDir(x: Float, y: Float, w: Float, h: Float,
                  zonePx: Float, downX: Float, downY: Float,
                  minTravelPx: Float): EdgeDir {
    val candidates = ArrayList<Pair<Float, EdgeDir>>()
    if (y <= zonePx && downY - y >= minTravelPx)
        candidates.add(y to EdgeDir.UP)
    if (h - y <= zonePx && y - downY >= minTravelPx)
        candidates.add((h - y) to EdgeDir.DOWN)
    if (x <= zonePx && downX - x >= minTravelPx)
        candidates.add(x to EdgeDir.LEFT)
    if (w - x <= zonePx && x - downX >= minTravelPx)
        candidates.add((w - x) to EdgeDir.RIGHT)
    if (candidates.isEmpty()) return EdgeDir.NONE
    return candidates.minByOrNull { it.first }!!.second
}

/**
 * Repeat interval: 150ms at the zone's inner edge easing to 55ms
 * at/past the keyboard edge, scaled by Cursor speed percent
 * (200% = twice as fast, 50% = half).
 */
fun edgeRepeatIntervalMs(speedPct: Int, depth01: Float): Long {
    val depth = depth01.coerceIn(0f, 1f)
    val base = 150f - 95f * depth
    val scaled = base * 100f / Adjust.clampCursorSpeed(speedPct)
    return scaled.toLong().coerceIn(28L, 300L)
}

/** Depth 0..1 of finger into an edge zone (1 = at/past edge). */
/** Limit consecutive drag advances, without delaying a deliberate reversal.
 * This is shared by direct nub motion and edge-repeat, not discrete edit taps. */
class VerticalDragGate(private val minIntervalMs: Long = 150L) {
    private var lastAt = -1L
    private var lastDir = 0
    fun reset() { lastAt = -1L; lastDir = 0 }
    fun allow(dir: Int, nowMs: Long): Boolean {
        if (dir == 0) return false
        val d = if (dir < 0) -1 else 1
        if (lastDir == d && lastAt >= 0L && nowMs - lastAt in 0 until minIntervalMs)
            return false
        lastDir = d; lastAt = nowMs
        return true
    }
}

/** Wrapped visual lines are known by the editor, not ExtractedText. */
fun useEditorVerticalNavigation(multiline: Boolean, password: Boolean,
                                dx: Int, dy: Int, extend: Boolean): Boolean =
    multiline && !password && !extend && dx == 0 && dy != 0

fun cursorBatchSteps(dx: Int, dy: Int): Pair<Int, Int> =
    if (kotlin.math.abs(dx) >= kotlin.math.abs(dy)) dx.coerceIn(-3, 3) to 0
    else 0 to dy.coerceIn(-1, 1)

fun cursorEdgeDelayMs(speedPct: Int, depth01: Float, dir: EdgeDir,
                      initial: Boolean = false): Long {
    val ordinary = edgeRepeatIntervalMs(speedPct, depth01)
    val vertical = dir == EdgeDir.UP || dir == EdgeDir.DOWN
    return if (vertical) maxOf(ordinary, if (initial) 320L else 220L)
        else maxOf(ordinary, if (initial) 250L else 90L)
}

fun edgeDepth01(x: Float, y: Float, w: Float, h: Float,
                zonePx: Float, dir: EdgeDir): Float {
    if (zonePx <= 0f) return 0f
    val dist = when (dir) {
        EdgeDir.UP -> y
        EdgeDir.DOWN -> h - y
        EdgeDir.LEFT -> x
        EdgeDir.RIGHT -> w - x
        EdgeDir.NONE -> return 0f
    }
    return (1f - dist / zonePx).coerceIn(0f, 1f)
}

// ---------- Cursor selection math (1.1.8) ----------
//
// Kyle video + log 2026-12-25 23:03-23:04: nub cursor control
// scrolled the whole app screen and the editor restarted input
// repeatedly DURING engaged drags. Root cause: cursor movement
// sent DPAD key events; chat apps treat DPAD up/down as scroll /
// focus movement, not text-cursor movement. Fix: compute the
// new selection from the extracted text and setSelection.
// No DPAD events in any cursor path.

/** Unicode 16 extended grapheme-cluster steps, UTF-16 offsets. */
fun cursorStepLeft(text: String, pos: Int): Int = UnicodeGraphemes.left(text, pos)
fun cursorStepRight(text: String, pos: Int): Int = UnicodeGraphemes.right(text, pos)

private fun lineStartOf(text: String, pos: Int): Int {
    var i = pos.coerceIn(0, text.length)
    while (i > 0 && text[i - 1] != '\n') i--
    return i
}

private fun lineEndOf(text: String, pos: Int): Int {
    var i = pos.coerceIn(0, text.length)
    while (i < text.length && text[i] != '\n') i++
    return if (i > 0 && i < text.length && text[i] == '\n' &&
        text.getOrNull(i - 1) == '\r') i - 1 else i
}

/** Column in complete grapheme clusters from line start to [pos]. */
private fun columnOf(text: String, pos: Int): Int =
    UnicodeGraphemes.countBetween(text, lineStartOf(text, pos), pos)

private fun posAtColumn(text: String, lineStart: Int, col: Int): Int {
    val end = lineEndOf(text, lineStart)
    var i = lineStart; var c = 0
    while (i < end && c < col) {
        i = cursorStepRight(text, i).coerceAtMost(end); c++
    }
    return i
}

/** Move [pos] one line up/down preserving column. Bounds-safe:
 *  first line up = line start, last line down = line end. */
fun cursorLineMove(text: String, pos: Int, dir: Int): Int {
    val p = pos.coerceIn(0, text.length)
    val col = columnOf(text, p)
    return if (dir < 0) {
        val ls = lineStartOf(text, p)
        if (ls == 0) 0
        else posAtColumn(text, lineStartOf(text, ls - 1), col)
    } else {
        val le = lineEndOf(text, p)
        var next = le
        if (next < text.length && text[next] == '\r') next++
        if (next < text.length && text[next] == '\n') next++
        if (next >= text.length && le >= text.length) text.length
        else posAtColumn(text, next, col)
    }
}

fun cursorWordLeft(text: String, pos: Int): Int = UnicodeGraphemes.wordLeft(text, pos)
fun cursorWordRight(text: String, pos: Int): Int = UnicodeGraphemes.wordRight(text, pos)

/**
 * New selection for a cursor move. [dx] chars, [dy] lines
 * (applied line first, then chars). Without [extend], an
 * existing selection collapses to its start (left/up) or end
 * (right/down) like a hardware cursor key. With [extend],
 * [anchor] stays fixed and the moving end travels; result is
 * always (min, max). Pure for tests.
 */
fun moveCursorSelection(text: String, selStart: Int, selEnd: Int,
                        dx: Int, dy: Int, extend: Boolean = false,
                        anchor: Int = selStart): Pair<Int, Int> {
    val len = text.length
    val s = selStart.coerceIn(0, len); val e = selEnd.coerceIn(s, len)
    var pos = when {
        extend -> if (anchor == s && e > s) e else s
        s != e && (dx < 0 || dy < 0) -> s
        s != e -> e
        else -> s
    }
    if (s != e && !extend && dx != 0 && dy == 0) {
        // Collapse only; the step is spent collapsing.
        return pos to pos
    }
    repeat(kotlin.math.abs(dy)) {
        pos = cursorLineMove(text, pos, if (dy > 0) 1 else -1)
    }
    repeat(kotlin.math.abs(dx)) {
        pos = if (dx > 0) cursorStepRight(text, pos)
              else cursorStepLeft(text, pos)
    }
    return if (extend) {
        val a = anchor.coerceIn(0, len)
        minOf(a, pos) to maxOf(a, pos)
    } else pos to pos
}

/** Home/end of line for the edit panel. */
fun cursorHomeEnd(text: String, pos: Int, home: Boolean): Int =
    if (home) lineStartOf(text, pos) else lineEndOf(text, pos)

/**
 * Voice model default migration (1.1.8): 1.1.7 spec is small
 * final by default, but installs from <=1.1.6 carry a stored
 * "base" pref (the old default/picker value), so Kyle's log
 * resolves base READY while small sits verified. One-time
 * migration: stored base -> small, once, flagged; a user who
 * re-picks base in settings afterwards keeps base.
 */
@Suppress("UNUSED_PARAMETER")
fun voiceModelMigration(storedId: String?, migrated: Boolean): String? =
    if (storedId == "base" || storedId == "tiny") VoiceModels.small.id else null

/**
 * Unfiltered dictionary migration (1.1.9): profanity and slur
 * predictions fold under one opt-in toggle, off by default.
 * Returns the value to store, or null to leave prefs alone.
 * Existing installs keep their setup: Unfiltered turns ON only
 * if either old toggle was explicitly stored ON. Fresh installs
 * (neither old key present) and explicit-OFF installs stay OFF.
 * Once migrated, the new toggle is authoritative.
 */
fun unfilteredMigration(oldOffensive: Boolean?, oldSlurs: Boolean?,
                        existingNew: Boolean?,
                        migrated: Boolean): Boolean? = when {
    migrated -> null
    existingNew != null -> existingNew
    else -> oldOffensive == true || oldSlurs == true
}

/** Permission capability, separate from whether the editor accepts image MIME. */
enum class ScreenshotPhotoAccess { FULL, SELECTED_ONLY, DENIED }
fun screenshotPhotoAccess(sdk: Int, imagePermission: Boolean, selectedPermission: Boolean): ScreenshotPhotoAccess = when {
    sdk < 23 || imagePermission -> ScreenshotPhotoAccess.FULL
    sdk >= 34 && selectedPermission -> ScreenshotPhotoAccess.SELECTED_ONLY
    else -> ScreenshotPhotoAccess.DENIED
}
fun screenshotHint(access: ScreenshotPhotoAccess, enabled: Boolean, secureField: Boolean,
                   modern: Boolean, dismissed: Boolean): String? =
    if (!enabled || secureField || !modern || dismissed || access == ScreenshotPhotoAccess.FULL) null
    else when (access) {
        ScreenshotPhotoAccess.SELECTED_ONLY -> "Pick screenshot (selected photos)"
        ScreenshotPhotoAccess.DENIED -> "Pick screenshot (no photo access)"
        else -> null
    }

/** One-shot W10 symbol glide never emits control keys or letters. */
fun quickSymbolEligible(code: String?): Boolean =
    code?.length == 1 && !code[0].isLetter() && !code[0].isWhitespace()

/** Absolute-screen movement keeps the position stable as the IME resizes. */
fun spaceMoveOffsetDp(startBottom: Int, downRawY: Float, rawY: Float, density: Float): Int =
    if (!density.isFinite() || density <= 0f || !rawY.isFinite() || !downRawY.isFinite()) Adjust.clampBottom(startBottom)
    else Adjust.clampBottom(startBottom - ((rawY-downRawY)/density).toInt())

/** Floating position is separate from the normal 0–48dp keyboard padding.
 * Coordinates are screen-relative while the IME window itself moves. */
fun w10FloatingMaxDp(usableScreenDp: Int, keyboardDp: Int): Int =
    (usableScreenDp.toLong() - keyboardDp.coerceAtLeast(0) - 24L).coerceIn(0L, 4096L).toInt()

/** An ultra-wide screen must not make the keyboard or nub taller.
 * Landscape allows up to 56% of usable height, preserving user geometry
 * proportions. Portrait never changes. */
fun landscapeBoardScale(landscape: Boolean, usablePx: Float, contentPx: Float,
                        fixedPx: Float): Float {
    if (!landscape || !usablePx.isFinite() || !contentPx.isFinite() ||
        !fixedPx.isFinite() || usablePx <= 0f || contentPx <= 0f) return 1f
    return ((usablePx * .56f - fixedPx.coerceAtLeast(0f))/contentPx)
        .coerceIn(.15f,1f)
}
fun w10NubUnit(pitchPx: Float, rowHeightPx: Float, landscape: Boolean): Float =
    if (landscape) minOf(pitchPx,rowHeightPx).coerceAtLeast(1f) else pitchPx.coerceAtLeast(1f)

/** The platform's actual height constraint may be smaller than the
 * orientation's nominal display size. Make room for the entire natural board. */
fun w10FloatingMaxPx(safeDisplayPx: Int, parentHeightPx: Int?, keyboardPx: Int,
                    marginPx: Int): Int {
    val usable = if (parentHeightPx != null && parentHeightPx > 0)
        minOf(safeDisplayPx,parentHeightPx) else safeDisplayPx
    return (usable.toLong()-keyboardPx.coerceAtLeast(0)-marginPx.coerceAtLeast(0))
        .coerceIn(0L,Int.MAX_VALUE.toLong()).toInt()
}

/** The reference uses a high-contrast, icon-only action key for ordinary
 * browser Go/Search; custom editor captions remain available. */
fun nativeW10ActionFace(reference: Boolean, action: EnterKind, customLabel: String?): Boolean =
    reference && customLabel.isNullOrBlank() &&
        (action == EnterKind.GO || action == EnterKind.SEARCH)

fun w10FloatingOffsetDp(startDp: Int, downRawY: Float, rawY: Float, density: Float, maxDp: Int): Int {
    val limit = maxDp.coerceIn(0, 4096)
    if (!density.isFinite() || density <= 0f || !rawY.isFinite() || !downRawY.isFinite())
        return startDp.coerceIn(0, limit)
    val delta = (rawY.toDouble() - downRawY.toDouble()) / density.toDouble()
    return (startDp.toDouble() - delta).coerceIn(0.0, limit.toDouble()).toInt()
}

/** AUTO prefers verified offline Android speech; otherwise resolve local Whisper. */
fun preferOnDeviceAndroidVoice(pref: VoiceEnginePref, available: Boolean): Boolean =
    pref == VoiceEnginePref.ANDROID || (pref == VoiceEnginePref.AUTO && available)

enum class GalleryReturnDecision { WAIT, DISCARD, PASTE }
/** Only resume an explicit picker/recognizer result into its original active editor. */
fun galleryReturnDecision(origin: String, current: String?, active: Boolean,
                          secure: Boolean, ageMs: Long): GalleryReturnDecision = when {
    ageMs !in 0L..30_000L -> GalleryReturnDecision.DISCARD
    !active -> GalleryReturnDecision.WAIT
    secure || current != origin -> GalleryReturnDecision.DISCARD
    else -> GalleryReturnDecision.PASTE
}


/** Android InputType's variation bits only have meaning within their class.
 * In particular 0x10 is a text URI but a numeric password.
 * Values below follow android.text.InputType's public bit-field definitions.
 */
data class EditorFieldPolicy(val inputClass: Int, val password: Boolean,
                             val uriOrEmail: Boolean, val suggestions: Boolean,
                             val autocap: Boolean, val multiline: Boolean,
                             val scope: EditorKeyboardScope = EditorKeyboardScope.NORMAL,
                             val chatCompatibility: Boolean = false)
fun classifyEditorInput(type: Int, chatCompatibility: Boolean = false,
                        imeOptions: Int = 0): EditorFieldPolicy {
    val cls = type and 0xF
    val variation = type and 0xFF0
    val text = cls == 1
    val password = (text && variation in setOf(0x80, 0x90, 0xE0)) ||
        (cls == 2 && variation == 0x10)
    val scope = editorKeyboardScope(cls,variation)
    val uri = scope == EditorKeyboardScope.URL || scope == EditorKeyboardScope.EMAIL
    val noSuggestions = text && type and 0x80000 != 0
    // Some chat editors request no suggestions even for ordinary prose.
    // Only override that hint in identifiable conversation fields, never
    // in credentials, addresses, app-owned completion, or private editors.
    val ordinary = variation in setOf(0x0, 0x30, 0x40, 0xA0)
    val message = variation in setOf(0x30, 0x40) ||
        type and 0x60000 != 0 || imeOptions and 0xFF == 4
    val compatible = chatCompatibility && noSuggestions && text && ordinary && message &&
        !password && !uri && type and 0x10000 == 0 && imeOptions and 0x1000000 == 0
    return EditorFieldPolicy(cls, password, uri,
        text && !password && !uri && (!noSuggestions || compatible),
        text && !password && !uri, text && type and 0x20000 != 0, scope, compatible)
}

enum class VoiceStopCause { STOP, CANCEL, LIMIT, SILENCE, READ_ERROR }
enum class VoiceStopAction { IGNORE, DISCARD, TRANSCRIBE, ERROR }
/** The UI thread owns capture finalization. A worker cannot finalize a newer session. */
fun voiceStopAction(recording: Boolean, activeToken: Long, requestedToken: Long,
                    cause: VoiceStopCause): VoiceStopAction = when {
    !recording || activeToken != requestedToken -> VoiceStopAction.IGNORE
    cause == VoiceStopCause.CANCEL -> VoiceStopAction.DISCARD
    cause == VoiceStopCause.READ_ERROR -> VoiceStopAction.ERROR
    else -> VoiceStopAction.TRANSCRIBE
}


/** Testable state for provider-owned inline views, never credential data.
 * Only successful callbacks from the active batch own the strip. */
class InlineInflationGate {
    private var token = 0L
    private var remaining = 0
    private var shown = 0
    fun begin(count: Int): Long {
        token++; remaining = count.coerceAtLeast(0); shown = 0
        return token
    }
    fun clear() { token++; remaining = 0; shown = 0 }
    fun accept(batch: Long, success: Boolean): InlineInflationUpdate? {
        if (batch != token || remaining <= 0) return null
        remaining--
        if (success) shown++
        return InlineInflationUpdate(shown > 0, remaining == 0)
    }
}
data class InlineInflationUpdate(val showing: Boolean, val finished: Boolean)

fun unicodeScrollDelta(previousY: Float, currentY: Float): Float = previousY - currentY


/** Android-recognized sensitive clip metadata suppresses all automatic use;
 * explicit paste is still available. */
fun autoCaptureClipAllowed(historyEnabled: Boolean, secureEditor: Boolean,
                           sensitive: Boolean): Boolean = historyEnabled && !secureEditor && !sensitive

/** Decode a bounded downsample, using ceil dimensions to conservatively
 * respect the pixel budget even for odd dimensions. */
fun imageSampleSize(width: Int, height: Int, maxDimension: Int,
                    maxPixels: Long): Int? {
    if (width <= 0 || height <= 0 || maxDimension <= 0 || maxPixels <= 0) return null
    var sample = 1
    while (true) {
        val w = (width.toLong() + sample - 1) / sample
        val h = (height.toLong() + sample - 1) / sample
        if (maxOf(w, h) <= maxDimension && w * h <= maxPixels) return sample
        if (sample > Int.MAX_VALUE / 2) return null
        sample *= 2
    }
}


/** Independent WP8.1 selected-text Shift behavior: title-case first,
 * uppercase on the next Shift action. Preserve separators and apostrophes. */
fun wordFlowSelectionCase(text: String, localeCode: String, secondTap: Boolean): String {
    val locale = java.util.Locale(localeCode)
    if (secondTap) return text.uppercase(locale)
    val lower = text.lowercase(locale)
    val out = StringBuilder(lower.length)
    var index = 0
    var start = true
    while (index < lower.length) {
        val cp = lower.codePointAt(index)
        val size = Character.charCount(cp)
        val unit = lower.substring(index, index + size)
        if (Character.isLetter(cp)) {
            out.append(if (start) unit.uppercase(locale) else unit)
            start = false
        } else {
            out.append(unit)
            val kind = Character.getType(cp)
            if (cp != 0x27 && cp != 0x2019 &&
                kind != Character.NON_SPACING_MARK.toInt() &&
                kind != Character.COMBINING_SPACING_MARK.toInt() &&
                kind != Character.ENCLOSING_MARK.toInt()) start = true
        }
        index += size
    }
    return out.toString()
}


/** Delay learning a proposed swipe until the next deliberate edit keeps it.
 * Exact snapshot and originating editor, never a mutable/stale suffix alone. */
class DeferredSwipeLearning {
    private data class Pending(val editor: String,val word: String,val before: String)
    private var pending: Pending? = null
    val hasPending: Boolean get() = pending != null
    fun propose(editor: String, word: String, before: String, allowed: Boolean) {
        val trimmed = if (before.endsWith(" ")) before.dropLast(1) else before
        val left = if (trimmed.endsWith(word)) trimmed.dropLast(word.length).lastOrNull() else null
        pending = if (allowed && word.isNotBlank() && trimmed.endsWith(word) &&
            (left == null || (!left.isLetterOrDigit() && left != '\''))) Pending(editor, word, before) else null
    }
    fun discard() { pending = null }
    fun accept(editor: String, activeWord: String?, before: String, allowed: Boolean): String? {
        val value = pending; pending = null
        return value?.word?.takeIf { allowed && value.editor == editor && value.word == activeWord && value.before == before }
    }
}

fun predictionCase(typed: String, candidate: String, shift: ShiftMode, locale: java.util.Locale): String {
    // Canonical mixed-case names and deliberate uppercase acronyms stay intact.
    if (candidate.isEmpty() || candidate != candidate.lowercase(locale) || !candidate.first().isLetter()) return candidate
    val allCaps = typed.count { it.isLetter() } >= 2 && typed.filter { it.isLetter() }.all { it.isUpperCase() }
    return when {
        shift == ShiftMode.LOCK || allCaps -> candidate.uppercase(locale)
        typed.firstOrNull()?.isUpperCase() == true || (typed.isEmpty() && shift == ShiftMode.ONCE) ->
            candidate.substring(0,1).uppercase(locale) + candidate.substring(1)
        else -> candidate
    }
}


/** When a partial non-word has actual common continuations, don't let fuzzy
 * typo candidates crowd them out. Preserve literal and correction choices. */
fun preferLiteralCompletions(
    prefix: String, ranked: List<String>, completions: List<String>,
    validLiteral: Boolean, explicitCorrection: Boolean,
    familiar: (String) -> Boolean
): List<String> {
    if (prefix.length < 3 || validLiteral || explicitCorrection || !prefix.all { it.isLetter() || it == '\'' })
        return ranked
    val exact = completions.asSequence()
        .filter { it.length > prefix.length && it.startsWith(prefix,true) &&
            it.none(Char::isWhitespace) && familiar(it) }
        .distinctBy { it.lowercase(java.util.Locale.ROOT) }.take(2).toList()
    if (exact.isEmpty()) return ranked
    return (exact + ranked).distinctBy { it.lowercase(java.util.Locale.ROOT) }
}


/** Fingerprint only, never persisted; avoids repeating a full suggestion pass
 * when the editor acknowledges a keyboard-initiated edit. */
fun editorPredictionStamp(text: String): Long =
    (text.length.toLong() shl 32) or (text.hashCode().toLong() and 0xffffffffL)

const val MAX_STRIP_SUGGESTIONS = 20

enum class EditorPredictionRefresh { KEEP, CLEAR, RECOMPUTE }

fun editorPredictionRefresh(enabled: Boolean, sameText: Boolean,
                            selected: Boolean, staleAlternative: Boolean): EditorPredictionRefresh =
    when {
        selected -> EditorPredictionRefresh.RECOMPUTE
        sameText && !staleAlternative -> EditorPredictionRefresh.KEEP
        !enabled -> EditorPredictionRefresh.CLEAR
        else -> EditorPredictionRefresh.RECOMPUTE
    }
