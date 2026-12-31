package com.cronch.wpkeyboard

import android.content.Context
import android.content.SharedPreferences

/** Process-wide generation/lock for history writes and explicit resets.
 * Settings and the IME must share the same transaction boundary. */
internal object ClipHistoryWriteQueue {
    val generation = java.util.concurrent.atomic.AtomicLong()
    val lock = Any()
    val executor by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }
}

object Prefs {
    const val FILE = "wpkeyboard"
    const val DARK = "dark" // legacy, kept in sync with THEME
    const val THEME = "theme" // blue | dark | light
    const val BLUE_MIGRATED = "blue_migrated_110"
    const val ACCENT = "accent"
    const val ACCENT_CUSTOM = "accent_custom"
    const val SOUND = "sound"
    const val SOUND_VOLUME = "sound_volume" // percent 0-100
    const val VIBRATE = "vibrate"
    const val SUGGESTIONS = "suggestions"
    const val APP_TEXT_SUGGESTIONS = "app_text_suggestions"
    const val CHAT_COMPATIBILITY = "chat_compatibility"
    const val AUTOCAP = "autocap"
    const val AUTOCORRECT = "autocorrect" // legacy boolean, superseded by mode
    const val AUTOCORRECT_MODE = "autocorrect_mode"
    const val AUTOCORRECT_MIGRATED = "autocorrect_migrated_110"
    const val KEY_HEIGHT = "key_height" // 0 compact, 1 normal, 2 tall
    const val CURSOR_NUB = "cursor_nub"
    const val NUMBER_ROW = "number_row"
    const val ONE_HAND = "one_hand" // 0 off, 1 left, 2 right
    const val LEARN = "learn_words"
    const val LEARNED = "learned_words"
    const val LEARNED_RESET_EPOCH = "learned_reset_epoch"
    const val CLIP_HISTORY = "clip_history"
    const val CLIP_HISTORY_RESET_EPOCH = "clip_history_reset_epoch"
    const val RECENT_EMOJI = "recent_emoji"
    const val LONG_PRESS = "long_press" // 0 short, 1 normal, 2 long
    const val SPACE_DRAG = "space_drag"
    const val DOUBLE_SPACE = "double_space"
    const val RETURN_AFTER_PUNCT = "return_after_punctuation"
    const val RETURN_AFTER_NUMBER = "return_after_number"
    const val NUMBER_RETURN_DELAY = "number_return_delay_ms"
    const val CLIP_HISTORY_ON = "clip_history_on"
    const val CLIP_PHOTO_GRID = "clip_photo_grid"
    const val ALLOW_OFFENSIVE = "allow_offensive" // legacy, pre-1.1.9
    const val RACIAL_SLUR_PREDICTIONS = "racial_slur_predictions" // legacy
    const val UNFILTERED_DICTIONARY = "unfiltered_dictionary"
    const val UNFILTERED_MIGRATED = "unfiltered_migrated_119"
    const val EMOJI_SUGGESTIONS = "emoji_suggestions"
    const val CRONCH_MODE = "cronch_mode"
    const val LAST_NORMAL_THEME = "last_normal_theme"
    const val VIBRATE_STRENGTH = "vibrate_strength" // 0 light, 1 normal, 2 strong
    const val CLIP_IMAGES = "clip_images"
    const val STYLE = "style"
    const val ADJ_HEIGHT = "adj_height_pct"
    const val ADJ_GAP = "adj_gap_dp"
    const val ADJ_GAP_EXACT = "adj_gap_exact"
    const val ADJ_LABEL = "adj_label_pct"
    const val ADJ_BOTTOM = "adj_bottom_dp"
    const val W10_FLOAT_LIFT = "w10_float_lift_dp"
    const val ADJ_STRIP = "adj_strip_dp"
    const val ADJ_TOOLBAR = "adj_show_toolbar"
    const val ADJ_POPUP_ON = "adj_popup_on"
    const val ADJ_POPUP = "adj_popup_pct"
    const val ADJ_BORDERS = "adj_key_borders"
    const val ADJ_NUB_SIZE = "adj_nub_size_pct"
    const val ADJ_NUB_ALPHA = "adj_nub_opacity_pct"
    const val ADJ_SPACE_WIDE = "adj_space_wide"
    const val NUMROW_MIGRATED = "numrow_migrated_111"
    const val NUB_FX = "nub_fx" // legacy 1.1.1 movable nub, cleared in 1.1.2
    const val NUB_FY = "nub_fy"
    const val NUB_SIDE = "nub_side" // left | right, fixed anchor
    const val NUB_FIXED_MIGRATED = "nub_fixed_migrated_112"
    const val KEY_OVERRIDES = "key_overrides"
    const val ROW_HEIGHTS = "row_heights"
    const val VOICE_GPU = "voice_gpu_experimental" // default false, Modern ARM64 only
    const val VOICE_ENGINE = "voice_engine" // auto | whisper | android
    const val VOICE_MODEL = "voice_model" // small; retired base/tiny migrate
    const val VOICE_MODEL_MIGRATED = "voice_model_migrated_118"
    const val SLANG_DICT = "slang_dict"
    const val TECH_DICT = "tech_dict"
    const val DIAG_LOG = "diag_log"
    const val SCREENSHOT_AT = "screenshot_at_ms"
    const val LANGUAGE_ACTIVE = "language_active"
    const val LANGUAGES_ENABLED = "languages_enabled"
    const val CLIP_SUGGESTIONS = "clip_suggestions"
    const val SCREENSHOT_CHIP = "screenshot_chip"
    const val EMOTICON_SWITCH_BACK = "emoticon_switch_back"
    const val AUTOFILL_SUGGESTIONS = "autofill_suggestions"
    const val SWIPE_TYPING = "swipe_typing"
    const val ADAPTIVE_TAP = "adaptive_tap"
    const val ADJ_CURSOR_SPEED = "adj_cursor_speed_pct"
    const val UI_MODE = "ui_mode" // lumia | wp8 | win8 | win8split | pc
    const val ARCHAEOLOGY_COMMA = "archaeology_comma"
    const val SPACEBAR_MODE = "spacebar_mode" // cursor | move | language
    const val TOOLBAR_STYLE = "toolbar_style" // auto | modern | circles81
    const val TOOLBAR_EMOJI = "toolbar_emoji"
    const val TOOLBAR_MASTER = "toolbar_master"
    const val TOOLBAR_COLLAPSED = "toolbar_collapsed"
    const val TOOLBAR_MENU_LEFT = "toolbar_menu_left"
    const val TOOLBAR_ORDER = "toolbar_order"
    const val TOOLBAR_HIDDEN = "toolbar_hidden"
    const val BOTTOM_EMOJI_KEY = "bottom_emoji_key"
    const val METRO_ANIM = "metro_animations"
    const val SOUND_PACK = "sound_pack" // era_auto or concrete SoundPack.id
    const val TTS_READBACK = "tts_readback"
    const val LIVE_TRANSCRIPTION = "live_transcription"
    const val UNICODE_PANEL = "unicode_panel"
    const val VOICE_FORMATTING = "voice_formatting"
    const val SILENCE_AUTO_STOP = "silence_auto_stop"
    const val UNICODE_RECENTS = "unicode_recents"
    const val GRADIENT_ACCENT = "gradient_accent"
    const val GRADIENT_PAIR = "gradient_pair"
    const val GRADIENT_CUSTOM = "gradient_custom"
    const val CUSTOM_COLORS = "custom_colors"
    const val DIAGNOSTICS = "diagnostics"
    const val SETTINGS_RESET_EPOCH = "settings_reset_epoch"

    fun get(ctx: Context): SharedPreferences = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /**
     * One-time 1.1.0 migration: Kyle asked for the blue theme, so existing
     * installs switch to blue theme + blue accent exactly once. After the
     * flag is set, whatever the user picks in settings sticks.
     */
    fun ensureBlueMigration(p: SharedPreferences) {
        if (!p.getBoolean(BLUE_MIGRATED, false)) {
            p.edit()
                .putString(THEME, KbTheme.BLUE.id)
                .putInt(ACCENT, Accents.default).putBoolean(ACCENT_CUSTOM, false)
                .putBoolean(DARK, true)
                .putBoolean(BLUE_MIGRATED, true)
                .apply()
        }
    }

    fun lastNormalTheme(p: SharedPreferences): KbTheme? =
        p.getString(LAST_NORMAL_THEME, null)
            ?.let { KbTheme.fromId(it) }?.takeIf { !it.isCronch }

    fun theme(p: SharedPreferences): KbTheme {
        ensureBlueMigration(p)
        val stored = KbTheme.fromId(p.getString(THEME, KbTheme.BLUE.id))
        // CRONCH Mode off never renders a CRONCH theme, even if
        // one is still stored (1.1.11).
        return themeAfterCronchMode(stored, cronchMode(p),
            lastNormalTheme(p))
    }

    fun setTheme(p: SharedPreferences, t: KbTheme) {
        val e = p.edit().putString(THEME, t.id)
            .putBoolean(DARK, t != KbTheme.LIGHT)
            .putBoolean(BLUE_MIGRATED, true)
        // Choosing a theme owns the accent palette until an explicit override.
        e.putInt(ACCENT, Accents.default).putBoolean(ACCENT_CUSTOM, false)
            .putBoolean(GRADIENT_CUSTOM, false)
        if (!t.isCronch) e.putString(LAST_NORMAL_THEME, t.id)
        e.apply()
    }

    /**
     * Set CRONCH Mode. Turning it off with a CRONCH theme active
     * switches to the last normal theme (else WP Blue) and
     * returns it so the UI can say so. Otherwise returns null.
     * Turning it back on restores access, never forces a theme.
     */
    fun setCronchMode(p: SharedPreferences, on: Boolean): KbTheme? {
        val e = p.edit().putBoolean(CRONCH_MODE, on)
        val stored = KbTheme.fromId(p.getString(THEME, KbTheme.BLUE.id))
        val next = themeAfterCronchMode(stored, on, lastNormalTheme(p))
        if (next != stored) e.putString(THEME, next.id).putString(LAST_NORMAL_THEME, next.id)
            .putInt(ACCENT, Accents.default).putBoolean(ACCENT_CUSTOM, false)
            .putBoolean(GRADIENT_CUSTOM, false)
        e.apply()
        return next.takeIf { it != stored }
    }

    fun dark(p: SharedPreferences) = theme(p) != KbTheme.LIGHT
    fun accentIsCustom(p: SharedPreferences): Boolean =
        accentIsCustom(p.getInt(ACCENT, Accents.default),
            if (p.contains(ACCENT_CUSTOM)) p.getBoolean(ACCENT_CUSTOM, false) else null)
    fun accent(p: SharedPreferences): Int = resolveStaticAccent(theme(p),
        p.getInt(ACCENT, Accents.default), accentIsCustom(p))
    fun setAccent(p: SharedPreferences, color: Int) {
        p.edit().putInt(ACCENT, color).putBoolean(ACCENT_CUSTOM, true)
            .putBoolean(GRADIENT_ACCENT, false).apply()
    }
    fun useThemeAccent(p: SharedPreferences) {
        p.edit().putInt(ACCENT, Accents.default).putBoolean(ACCENT_CUSTOM, false)
            .putBoolean(GRADIENT_CUSTOM, false).apply()
    }
    fun sound(p: SharedPreferences) = p.getBoolean(SOUND, true)
    fun soundVolume(p: SharedPreferences): Int =
        clampSoundVolume(p.getInt(SOUND_VOLUME, SOUND_VOLUME_DEFAULT))
    fun setSoundVolume(p: SharedPreferences, pct: Int) {
        p.edit().putInt(SOUND_VOLUME, clampSoundVolume(pct)).apply()
    }
    fun vibrate(p: SharedPreferences) = p.getBoolean(VIBRATE, true)
    fun suggestions(p: SharedPreferences) = p.getBoolean(SUGGESTIONS, true)
    fun languageSuggestionKey(lang: KbLanguage) = "suggestions_lang_" + lang.code
    fun suggestionsForLanguage(p: SharedPreferences, lang: KbLanguage) =
        suggestions(p) && p.getBoolean(languageSuggestionKey(lang), true)
    fun isLanguageSuggestionKey(key: String?) = KbLanguage.values().any { languageSuggestionKey(it)==key }
    fun autocap(p: SharedPreferences) = p.getBoolean(AUTOCAP, true)
    fun autocorrect(p: SharedPreferences) = p.getBoolean(AUTOCORRECT, true)
    fun cursorNub(p: SharedPreferences) = p.getBoolean(layoutReadKey(p, CURSOR_NUB), true)
    /**
     * Fixed nub side (1.1.2). One-time migration clears the 1.1.1
     * movable position so the nub is back at its anchor (Left by
     * default, by the Z/X keys), then the Left/Right choice sticks.
     */
    fun nubSide(p: SharedPreferences): NubSide {
        val (side, clearLegacy, mark) = nubFixedMigration(
            p.getString(layoutReadKey(p, NUB_SIDE), null),
            p.contains(NUB_FX) || p.contains(NUB_FY),
            p.getBoolean(NUB_FIXED_MIGRATED, false))
        if (clearLegacy || mark) {
            val e = p.edit()
            if (clearLegacy) e.remove(NUB_FX).remove(NUB_FY)
            if (mark) e.putBoolean(NUB_FIXED_MIGRATED, true)
            e.apply()
        }
        return side
    }
    fun setNubSide(p: SharedPreferences, side: NubSide) {
        p.edit().putString(layoutWriteKey(p, NUB_SIDE), side.id)
            .remove(NUB_FX).remove(NUB_FY)
            .putBoolean(NUB_FIXED_MIGRATED, true).apply()
    }
    fun numberRow(p: SharedPreferences) = p.getBoolean(layoutReadKey(p, NUMBER_ROW), true)

    /** One-time: number row on for existing installs, then toggle sticks. */
    fun ensureNumRowMigration(p: SharedPreferences) {
        val (on, migrated) = numRowMigration(
            p.getBoolean(NUMBER_ROW, true), p.getBoolean(NUMROW_MIGRATED, false))
        if (migrated && !p.getBoolean(NUMROW_MIGRATED, false)) {
            p.edit().putBoolean(NUMBER_ROW, on)
                .putBoolean(NUMROW_MIGRATED, true).apply()
        }
    }
    fun oneHand(p: SharedPreferences) = p.getInt(layoutReadKey(p, ONE_HAND), 0).coerceIn(0, 2)
    fun learn(p: SharedPreferences) = p.getBoolean(LEARN, true)
    fun keyHeightDp(p: SharedPreferences) = when (p.getInt(layoutReadKey(p, KEY_HEIGHT), 1)) {
        0 -> 48; 2 -> 64; else -> 56
    }

    /**
     * Autocorrect mode with one-time migration to Suggest only (manual
     * choose). Kyle explicitly does not want force correcting, so the
     * old boolean never maps to auto-fix.
     */
    fun autocorrectMode(p: SharedPreferences): AutocorrectMode {
        if (!p.getBoolean(AUTOCORRECT_MIGRATED, false)) {
            p.edit().putString(AUTOCORRECT_MODE, AutocorrectMode.SUGGEST.id)
                .putBoolean(AUTOCORRECT_MIGRATED, true).apply()
            return AutocorrectMode.SUGGEST
        }
        return AutocorrectMode.fromId(p.getString(AUTOCORRECT_MODE, AutocorrectMode.SUGGEST.id))
    }

    fun setAutocorrectMode(p: SharedPreferences, m: AutocorrectMode) {
        p.edit().putString(AUTOCORRECT_MODE, m.id)
            .putBoolean(AUTOCORRECT_MIGRATED, true)
            .putBoolean(AUTOCORRECT, m != AutocorrectMode.OFF).apply()
    }

    fun longPressDelayMs(p: SharedPreferences): Long = when (p.getInt(LONG_PRESS, 1)) {
        0 -> 250L; 2 -> 500L; else -> 350L
    }
    fun spaceDrag(p: SharedPreferences) = p.getBoolean(SPACE_DRAG, true)
    fun doubleSpace(p: SharedPreferences) = p.getBoolean(DOUBLE_SPACE, true)
    fun returnAfterPunct(p: SharedPreferences) = p.getBoolean(RETURN_AFTER_PUNCT, false)
    fun returnAfterNumber(p: SharedPreferences) = p.getBoolean(RETURN_AFTER_NUMBER, false)
    fun numberReturnDelay(p: SharedPreferences) = clampNumberReturnDelayMs(p.getInt(NUMBER_RETURN_DELAY, 0))
    fun clipHistoryOn(p: SharedPreferences) = p.getBoolean(CLIP_HISTORY_ON, true)
    fun clipPhotoGrid(p: SharedPreferences) = p.getBoolean(CLIP_PHOTO_GRID, true)
    fun clipHistoryResetEpoch(p: SharedPreferences): Long = p.getLong(CLIP_HISTORY_RESET_EPOCH,0L)
    fun resetClipHistory(p: SharedPreferences) {
        synchronized(ClipHistoryWriteQueue.lock) {
            ClipHistoryWriteQueue.generation.incrementAndGet()
            p.edit().remove(CLIP_HISTORY).remove(CLIP_IMAGES)
                .putLong(CLIP_HISTORY_RESET_EPOCH,clipHistoryResetEpoch(p)+1L).apply()
        }
    }
    internal fun writeClipHistoryIfCurrent(p: SharedPreferences, generation: Long,
                                          epoch: Long, encoded: String): Boolean =
        synchronized(ClipHistoryWriteQueue.lock) {
            if (ClipHistoryWriteQueue.generation.get() != generation ||
                clipHistoryResetEpoch(p) != epoch) false
            else {
                p.edit().putString(CLIP_HISTORY, encoded).apply()
                true
            }
        }
    internal fun writeClipImagesIfCurrent(p: SharedPreferences, epoch: Long,
                                         encoded: String): Boolean =
        synchronized(ClipHistoryWriteQueue.lock) {
            if (clipHistoryResetEpoch(p) != epoch) false
            else { p.edit().putString(CLIP_IMAGES, encoded).apply(); true }
        }
    /**
     * One-time (1.1.9): fold the two legacy toggles into the
     * Unfiltered dictionary. ON only if either legacy toggle was
     * explicitly stored ON; fresh installs default OFF.
     */
    fun ensureUnfilteredMigration(p: SharedPreferences) {
        if (p.getBoolean(UNFILTERED_MIGRATED, false)) return
        val target = unfilteredMigration(
            if (p.contains(ALLOW_OFFENSIVE))
                p.getBoolean(ALLOW_OFFENSIVE, false) else null,
            if (p.contains(RACIAL_SLUR_PREDICTIONS))
                p.getBoolean(RACIAL_SLUR_PREDICTIONS, false) else null,
            if (p.contains(UNFILTERED_DICTIONARY))
                p.getBoolean(UNFILTERED_DICTIONARY, false) else null,
            migrated = false)
        val e = p.edit().putBoolean(UNFILTERED_MIGRATED, true)
        if (target != null) e.putBoolean(UNFILTERED_DICTIONARY, target)
        e.apply()
    }
    /** Opt-in, OFF by default. Gates profanity + slur predictions. */
    fun unfilteredDictionary(p: SharedPreferences): Boolean {
        ensureUnfilteredMigration(p)
        return p.getBoolean(UNFILTERED_DICTIONARY, false)
    }
    // Legacy accessors, now both read the one Unfiltered toggle.
    fun allowOffensive(p: SharedPreferences) = unfilteredDictionary(p)
    fun racialSlurPredictions(p: SharedPreferences) =
        unfilteredDictionary(p)
    fun cronchMode(p: SharedPreferences) = p.getBoolean(CRONCH_MODE, true)
    fun emojiSuggestions(p: SharedPreferences) =
        p.getBoolean(EMOJI_SUGGESTIONS, true)
    fun vibrateStrength(p: SharedPreferences) = p.getInt(VIBRATE_STRENGTH, 1).coerceIn(0, 2)
    fun style(p: SharedPreferences): KbStyle =
        KbStyle.fromId(p.getString(STYLE, KbStyle.WP.id))

    private val profileKeys = setOf(ADJ_HEIGHT, ADJ_GAP, ADJ_GAP_EXACT, ADJ_LABEL, ADJ_BOTTOM, W10_FLOAT_LIFT, ADJ_STRIP, ADJ_TOOLBAR, ADJ_POPUP_ON, ADJ_POPUP, ADJ_BORDERS, ADJ_NUB_SIZE, ADJ_NUB_ALPHA, ADJ_SPACE_WIDE, ADJ_CURSOR_SPEED, KEY_OVERRIDES, ROW_HEIGHTS, KEY_HEIGHT, NUMBER_ROW, CURSOR_NUB, NUB_SIDE, ARCHAEOLOGY_COMMA, ONE_HAND, SPACEBAR_MODE)
    const val CUSTOM_LETTERS = "custom_letters"
    const val CUSTOM_LAYOUT_CATALOG = "custom_layout_catalog"
    const val W10_REFERENCE_SIZE = "w10_reference_size"
    fun layoutWriteKey(p: SharedPreferences, key: String): String =
        if (key in profileKeys || key == CUSTOM_LETTERS || key == CUSTOM_LAYOUT_CATALOG || key == W10_REFERENCE_SIZE || key == BOTTOM_EMOJI_KEY) LayoutProfiles.key(uiMode(p), key) else key
    fun layoutReadKey(p: SharedPreferences, key: String): String {
        val scoped = layoutWriteKey(p, key)
        return if (p.contains(scoped)) scoped else key
    }
    fun w10ReferenceSize(p: SharedPreferences) = p.getInt(layoutWriteKey(p, W10_REFERENCE_SIZE), 2).coerceIn(0,2)
    fun setW10ReferenceSize(p: SharedPreferences, size: Int) { p.edit().putInt(layoutWriteKey(p,W10_REFERENCE_SIZE),size.coerceIn(0,2)).apply() }
    fun activeCustomRows(p: SharedPreferences): String =
        CustomLetters.canonical(p.getString(layoutWriteKey(p, CUSTOM_LETTERS), null)) ?: CustomLayoutCatalog.qwerty
    fun customLetters(p: SharedPreferences): CustomLetters? =
        CustomLetters.parse(p.getString(layoutWriteKey(p, CUSTOM_LETTERS), null))
    fun setCustomLetters(p: SharedPreferences, rows: String) {
        val normalized = requireNotNull(CustomLetters.canonical(rows))
        p.edit().putString(layoutWriteKey(p, CUSTOM_LETTERS), storedLetterRows(normalized)).apply()
    }
    // Keep old empty-string representation for original QWERTY.
    private fun storedLetterRows(rows: String) = if (rows == CustomLayoutCatalog.qwerty) "" else rows
    fun customLayoutPresets(p: SharedPreferences): List<NamedCustomLayout> {
        val key = layoutWriteKey(p, CUSTOM_LAYOUT_CATALOG)
        val existing = CustomLayoutCatalog.decode(p.getString(key, null))
        val migrated = CustomLayoutCatalog.withImportedActive(existing, activeCustomRows(p))
        if (migrated != existing) p.edit().putString(key, CustomLayoutCatalog.encode(migrated)).apply()
        return migrated
    }
    fun activeCustomLayoutName(p: SharedPreferences): String {
        val rows = activeCustomRows(p)
        return CustomLayoutCatalog.builtinName(rows)
            ?: customLayoutPresets(p).firstOrNull { it.rows == rows }?.name ?: "Custom layout"
    }
    /** Return a descriptive error, or null on success. Store catalog + active
     * rows in a single editor transaction; listeners observe the selected rows
     * through the unchanged per-mode CUSTOM_LETTERS key. */
    fun saveAndApplyCustomLayout(p: SharedPreferences, nameInput: String, raw: String): String? {
        val rows = CustomLetters.canonical(raw) ?: return CustomLetters.validationError(raw) ?: "Invalid layout."
        if (CustomLayoutCatalog.builtinName(rows) != null) return applyCustomLayoutRows(p, rows)
        CustomLayoutCatalog.validateName(nameInput)?.let { return it }
        val name = nameInput.trim()
        val existing = customLayoutPresets(p)
        val sameName = existing.firstOrNull { CustomLayoutCatalog.nameKey(it.name) == CustomLayoutCatalog.nameKey(name) }
        if (sameName != null && sameName.rows != rows) return "A layout named ${sameName.name} already exists. Choose a new name."
        val sameRows = existing.firstOrNull { it.rows == rows }
        if (sameRows != null && sameName == null) return "These rows are already saved as ${sameRows.name}. Select it from the list."
        if (sameName == null && existing.size >= CustomLayoutCatalog.MAX_PRESETS)
            return "You have ${CustomLayoutCatalog.MAX_PRESETS} saved layouts. Delete one first."
        val saved = if (sameName == null) existing + NamedCustomLayout(name, rows) else existing
        return writeCustomLayouts(p, saved, rows)
    }
    fun editAndApplyCustomLayout(p: SharedPreferences, originalName: String, nameInput: String, raw: String): String? {
        val rows = CustomLetters.canonical(raw) ?: return CustomLetters.validationError(raw) ?: "Invalid layout."
        if (CustomLayoutCatalog.builtinName(rows) != null)
            return "This matches a built-in layout; select that layout instead."
        CustomLayoutCatalog.validateName(nameInput)?.let { return it }
        val existing = customLayoutPresets(p)
        val original = existing.firstOrNull { CustomLayoutCatalog.nameKey(it.name) == CustomLayoutCatalog.nameKey(originalName) }
            ?: return "That saved layout no longer exists."
        val name = nameInput.trim()
        if (existing.any { it != original && CustomLayoutCatalog.nameKey(it.name) == CustomLayoutCatalog.nameKey(name) })
            return "Another layout already uses that name."
        if (existing.any { it != original && it.rows == rows }) return "Another saved layout already uses those letters."
        return writeCustomLayouts(p, existing.map { if (it == original) NamedCustomLayout(name, rows) else it }, rows)
    }

    private fun applyCustomLayoutRows(p: SharedPreferences, rows: String): String? =
        writeCustomLayouts(p, customLayoutPresets(p), rows)
    /** Only select built-ins or a preset that still exists in this mode. */
    fun applySavedCustomLayout(p: SharedPreferences, name: String): String? {
        val rows = when (CustomLayoutCatalog.nameKey(name)) {
            "qwerty" -> CustomLayoutCatalog.qwerty
            "colemak" -> CustomLayoutCatalog.colemak
            else -> customLayoutPresets(p).firstOrNull {
                CustomLayoutCatalog.nameKey(it.name) == CustomLayoutCatalog.nameKey(name)
            }?.rows ?: return "That saved layout is no longer available."
        }
        return applyCustomLayoutRows(p, rows)
    }
    fun deleteSavedCustomLayout(p: SharedPreferences, name: String): String? {
        val existing = customLayoutPresets(p)
        val entry = existing.firstOrNull { CustomLayoutCatalog.nameKey(it.name) == CustomLayoutCatalog.nameKey(name) }
            ?: return "Only saved custom layouts can be deleted."
        val active = activeCustomRows(p)
        // Deleting the active layout returns to built-in QWERTY. Inactive
        // deletion never changes the active layout or any other mode.
        return writeCustomLayouts(p, existing.filterNot { it == entry },
            if (active == entry.rows) CustomLayoutCatalog.qwerty else active)
    }
    private fun writeCustomLayouts(p: SharedPreferences, presets: List<NamedCustomLayout>, rows: String): String? {
        val saved = p.edit().putString(layoutWriteKey(p, CUSTOM_LAYOUT_CATALOG), CustomLayoutCatalog.encode(presets))
            .putString(layoutWriteKey(p, CUSTOM_LETTERS), storedLetterRows(rows)).commit()
        return if (saved) null else "Layout could not be saved to storage. Please try again."
    }
    fun correctionAdjacency(p: SharedPreferences, lang: KbLanguage): (Char, Char) -> Boolean {
        val custom = if (lang == KbLanguage.EN && uiMode(p) != KbUiMode.PC) customLetters(p) else null
        return custom?.let { it::adjacent } ?: if (lang == KbLanguage.RU || lang == KbLanguage.DE) nationalLayoutAdjacency(lang) else KeyboardAdjacency::adjacent
    }

    // Size adjustments (see Adjust for ranges/defaults).
    fun adjHeight(p: SharedPreferences) =
        Adjust.clampHeight(p.getInt(layoutReadKey(p, ADJ_HEIGHT), Adjust.HEIGHT_DEF))
    fun adjGap(p: SharedPreferences) =
        Adjust.clampGap(p.getInt(layoutReadKey(p, ADJ_GAP), Adjust.GAP_DEF))
    fun adjGapExact(p: SharedPreferences) = p.getBoolean(layoutReadKey(p, ADJ_GAP_EXACT), false)
    fun adjLabel(p: SharedPreferences) =
        Adjust.clampLabel(p.getInt(layoutReadKey(p, ADJ_LABEL), Adjust.LABEL_DEF))
    fun adjBottom(p: SharedPreferences) =
        Adjust.clampBottom(p.getInt(layoutReadKey(p, ADJ_BOTTOM), Adjust.BOTTOM_DEF))
    fun w10FloatLift(p: SharedPreferences) = p.getInt(layoutWriteKey(p, W10_FLOAT_LIFT), 0).coerceIn(0, 4096)
    fun adjStrip(p: SharedPreferences) =
        Adjust.clampStrip(p.getInt(layoutReadKey(p, ADJ_STRIP), Adjust.STRIP_DEF))
    fun adjToolbar(p: SharedPreferences) = p.getBoolean(layoutReadKey(p, ADJ_TOOLBAR), true)
    fun adjPopupOn(p: SharedPreferences) = p.getBoolean(layoutReadKey(p, ADJ_POPUP_ON), true)
    fun adjPopup(p: SharedPreferences) =
        Adjust.clampPopup(p.getInt(layoutReadKey(p, ADJ_POPUP), Adjust.POPUP_DEF))
    fun adjBorders(p: SharedPreferences) = p.getBoolean(layoutReadKey(p, ADJ_BORDERS), false)
    fun adjNubSize(p: SharedPreferences) =
        Adjust.clampNub(p.getInt(layoutReadKey(p, ADJ_NUB_SIZE), Adjust.NUB_DEF))
    fun adjNubAlpha(p: SharedPreferences) =
        Adjust.clampNubAlpha(p.getInt(layoutReadKey(p, ADJ_NUB_ALPHA), Adjust.NUB_ALPHA_DEF))
    fun adjSpaceWide(p: SharedPreferences) = p.getBoolean(layoutReadKey(p, ADJ_SPACE_WIDE), false)
    fun adjCursorSpeed(p: SharedPreferences) =
        Adjust.clampCursorSpeed(p.getInt(layoutReadKey(p, ADJ_CURSOR_SPEED),
            Adjust.CURSOR_SPEED_DEF))

    fun keyOverrides(p: SharedPreferences): Map<String, KeyOverride> =
        KeyOverrides.decode(p.getString(layoutReadKey(p, KEY_OVERRIDES), null))
    fun setKeyOverride(p: SharedPreferences, code: String, ov: KeyOverride) {
        p.edit().putString(layoutWriteKey(p, KEY_OVERRIDES),
            KeyOverrides.encode(KeyOverrides.with(keyOverrides(p), code, ov))).apply()
    }
    fun rowHeights(p: SharedPreferences): Map<String, Int> =
        RowHeights.decode(p.getString(layoutReadKey(p, ROW_HEIGHTS), null))
    fun setRowHeight(p: SharedPreferences, id: String, pct: Int) {
        p.edit().putString(layoutWriteKey(p, ROW_HEIGHTS),
            RowHeights.encode(RowHeights.with(rowHeights(p), id, pct))).apply()
    }
    fun resetKeyAdjustments(p: SharedPreferences) {
        p.edit().putString(layoutWriteKey(p, KEY_OVERRIDES), "").putString(layoutWriteKey(p, ROW_HEIGHTS), "").apply()
    }

    fun voiceEngine(p: SharedPreferences): VoiceEnginePref =
        VoiceEnginePref.fromId(p.getString(VOICE_ENGINE, VoiceEnginePref.AUTO.id))
    fun slangDict(p: SharedPreferences) = p.getBoolean(SLANG_DICT, true)
    fun techDict(p: SharedPreferences) = p.getBoolean(TECH_DICT, true)
    fun clipSuggestions(p: SharedPreferences) =
        p.getBoolean(CLIP_SUGGESTIONS, true)
    fun screenshotChip(p: SharedPreferences) =
        p.getBoolean(SCREENSHOT_CHIP, true)
    fun autofillSuggestions(p: SharedPreferences) =
        p.getBoolean(AUTOFILL_SUGGESTIONS, true)
    fun emoticonSwitchBackDefault(p: SharedPreferences) = defaultEraEmoticonReturn(uiMode(p),style(p))
    fun emoticonSwitchBack(p: SharedPreferences) =
        p.getBoolean(EMOTICON_SWITCH_BACK, emoticonSwitchBackDefault(p))
    /** Swipe/shape gesture typing, default on (1.1.5). */
    fun swipeTyping(p: SharedPreferences) =
        p.getBoolean(SWIPE_TYPING, true)
    fun activeLanguage(p: SharedPreferences): KbLanguage =
        KbLanguage.fromCode(p.getString(LANGUAGE_ACTIVE, "en"))
    fun enabledLanguages(p: SharedPreferences): List<KbLanguage> =
        KbLanguage.enabledFrom(p.getString(LANGUAGES_ENABLED, "en"))
    fun setLanguages(p: SharedPreferences, enabled: List<KbLanguage>,
                     active: KbLanguage) {
        p.edit()
            .putString(LANGUAGES_ENABLED, KbLanguage.encodeEnabled(enabled))
            .putString(LANGUAGE_ACTIVE, active.code)
            .apply()
    }
    /** Learned words are kept per language; English keeps the old key. */
    fun learnedKey(lang: KbLanguage): String = learnedPreferenceKey(LEARNED, lang)
    fun learnedWords(p: SharedPreferences, lang: KbLanguage): LearnedWords =
        LearnedWords.decode(p.getString(learnedKey(lang), null))

    fun learnedResetEpoch(p: SharedPreferences): Long = p.getLong(LEARNED_RESET_EPOCH, 0L)

    fun allLearnedCount(p: SharedPreferences): Int = KbLanguage.values().sumOf {
        LearnedWords.decode(p.getString(learnedKey(it), null)).learnedCount
    }

    /** Clear all language dictionaries and notify the active IME in the same
     * preferences transaction. Bundled dictionaries are never changed. */
    fun clearLearnedWords(p: SharedPreferences) {
        val editor = p.edit()
        for (lang in KbLanguage.values()) editor.remove(learnedKey(lang))
        editor.putLong(LEARNED_RESET_EPOCH, learnedResetEpoch(p) + 1L).apply()
    }

    fun uiMode(p: SharedPreferences): KbUiMode =
        KbUiMode.fromId(p.getString(UI_MODE, KbUiMode.LUMIA.id))
    fun commaChoiceKey(mode: KbUiMode, style: KbStyle) = LayoutProfiles.key(mode, "dedicated_comma_" + style.id)
    fun commaChoice(p: SharedPreferences): CommaKeyChoice =
        CommaKeyChoice.fromId(p.getString(commaChoiceKey(uiMode(p), style(p)), null))
    fun setCommaChoice(p: SharedPreferences, value: CommaKeyChoice) {
        p.edit().putString(commaChoiceKey(uiMode(p), style(p)), value.name).apply()
    }
    fun chatCompatibility(p: SharedPreferences) = p.getBoolean(CHAT_COMPATIBILITY, true)
    fun archaeologyComma(p: SharedPreferences) = p.getBoolean(layoutReadKey(p, ARCHAEOLOGY_COMMA), false)
    fun spacebarMode(p: SharedPreferences): SpacebarMode =
        SpacebarMode.fromId(p.getString(layoutReadKey(p, SPACEBAR_MODE),
            if (isW10Mobile(uiMode(p)) && style(p) == KbStyle.WP) SpacebarMode.MOVE.id else SpacebarMode.CURSOR.id))
    fun toolbarEmoji(p: SharedPreferences): Boolean = p.getBoolean(TOOLBAR_EMOJI, true)
    fun toolbarMaster(p: SharedPreferences) = p.getBoolean(TOOLBAR_MASTER, true)
    fun toolbarCollapsed(p: SharedPreferences) = p.getBoolean(TOOLBAR_COLLAPSED, false)
    fun toolbarMenuLeft(p: SharedPreferences) = p.getBoolean(TOOLBAR_MENU_LEFT, false)
    fun toolbarConfig(p: SharedPreferences) = ToolbarConfig.decode(
        p.getString(TOOLBAR_ORDER, null), p.getString(TOOLBAR_HIDDEN, null), toolbarEmoji(p))
    fun saveToolbarConfig(p: SharedPreferences, config: ToolbarConfig.Config) {
        p.edit().putString(TOOLBAR_ORDER, config.order.joinToString(","))
            .putString(TOOLBAR_HIDDEN, config.hidden.sorted().joinToString(",")).apply()
    }
    fun resetToolbarConfig(p: SharedPreferences) {
        p.edit().remove(TOOLBAR_ORDER).remove(TOOLBAR_HIDDEN).remove(TOOLBAR_EMOJI).apply()
    }
    fun bottomEmojiKey(p: SharedPreferences): BottomEmojiKey =
        BottomEmojiKey.fromId(p.getString(layoutWriteKey(p, BOTTOM_EMOJI_KEY), null))
    fun setBottomEmojiKey(p: SharedPreferences, choice: BottomEmojiKey) {
        p.edit().putString(layoutWriteKey(p, BOTTOM_EMOJI_KEY), choice.id).apply()
    }
    fun toolbarStyle(p: SharedPreferences): ToolbarStyle =
        ToolbarStyle.fromId(p.getString(TOOLBAR_STYLE,
            ToolbarStyle.AUTO.id))
    fun metroAnim(p: SharedPreferences) = p.getBoolean(METRO_ANIM, true)
    fun soundPack(p: SharedPreferences): SoundPack =
        eraSoundPack(uiMode(p), p.getString(SOUND_PACK, null))
    fun soundPackChoiceIndex(p: SharedPreferences): Int =
        soundPackPreferenceIndex(p.getString(SOUND_PACK, null))
    fun ttsReadback(p: SharedPreferences) =
        p.getBoolean(TTS_READBACK, false)
    fun liveTranscription(p: SharedPreferences) =
        p.getBoolean(LIVE_TRANSCRIPTION, false)
    fun unicodePanel(p: SharedPreferences) =
        p.getBoolean(UNICODE_PANEL, true)
    fun voiceFormatting(p: SharedPreferences) =
        p.getBoolean(VOICE_FORMATTING, true)
    fun silenceAutoStop(p: SharedPreferences) =
        p.getBoolean(SILENCE_AUTO_STOP, false)
    fun gradientAccent(p: SharedPreferences) =
        p.getBoolean(GRADIENT_ACCENT, false)
    fun gradientCustom(p: SharedPreferences): Boolean =
        p.getBoolean(GRADIENT_CUSTOM, p.contains(GRADIENT_PAIR))
    fun gradientIndex(p: SharedPreferences): Int = if (gradientCustom(p))
        p.getInt(GRADIENT_PAIR, 0).coerceIn(0, Accents.gradientPairs.lastIndex) else -1
    fun setGradientPair(p: SharedPreferences, index: Int) {
        p.edit().putInt(GRADIENT_PAIR, index.coerceIn(0, Accents.gradientPairs.lastIndex))
            .putBoolean(GRADIENT_CUSTOM, true).putBoolean(GRADIENT_ACCENT, true).apply()
    }
    fun gradientPair(p: SharedPreferences): Pair<Int, Int> {
        val i = gradientIndex(p)
        return if (i >= 0) Accents.gradientPairs[i].second else themeGradientPair(theme(p))
    }
    fun diagnostics(p: SharedPreferences) =
        p.getBoolean(DIAGNOSTICS, true)
    /** One-time: stored base (old default) -> small (1.1.8). */
    fun ensureVoiceModelMigration(p: SharedPreferences) {
        val target = voiceModelMigration(
            p.getString(VOICE_MODEL, null),
            p.getBoolean(VOICE_MODEL_MIGRATED, false))
        if (target != null || !p.getBoolean(VOICE_MODEL_MIGRATED, false)) {
            val e = p.edit().putBoolean(VOICE_MODEL_MIGRATED, true)
            if (target != null) e.putString(VOICE_MODEL, target)
            e.apply()
        }
    }
    fun voiceModel(p: SharedPreferences): VoiceModel {
        ensureVoiceModelMigration(p)
        return VoiceModels.byId(p.getString(VOICE_MODEL, VoiceModels.small.id))
    }

    /** Current values in preset shape, for Custom divergence. */
    fun currentPresetSettings(p: SharedPreferences): PresetSettings =
        PresetSettings(
            heightPct = adjHeight(p), labelPct = adjLabel(p),
            keyHeightIdx = p.getInt(layoutReadKey(p, KEY_HEIGHT), 1),
            stripDp = adjStrip(p), toolbar = adjToolbar(p),
            numberRow = numberRow(p),
            autocorrect = autocorrectMode(p),
            slang = slangDict(p), tech = techDict(p),
            unfiltered = unfilteredDictionary(p),
            swipe = swipeTyping(p), nub = cursorNub(p))

    fun currentPreset(p: SharedPreferences): KbPreset =
        presetFor(currentPresetSettings(p))

    /** Apply an age-friendly preset to the underlying toggles. */
    fun applyPreset(p: SharedPreferences, preset: KbPreset) {
        val s = presetSettings(preset)
        p.edit()
            .putInt(layoutWriteKey(p, ADJ_HEIGHT), s.heightPct)
            .putInt(layoutWriteKey(p, ADJ_LABEL), s.labelPct)
            .putInt(layoutWriteKey(p, KEY_HEIGHT), s.keyHeightIdx)
            .putInt(layoutWriteKey(p, ADJ_STRIP), s.stripDp)
            .putBoolean(layoutWriteKey(p, ADJ_TOOLBAR), s.toolbar)
            .putBoolean(layoutWriteKey(p, NUMBER_ROW), s.numberRow)
            .putString(AUTOCORRECT_MODE, s.autocorrect.id)
            .putBoolean(AUTOCORRECT_MIGRATED, true)
            .putBoolean(SLANG_DICT, s.slang)
            .putBoolean(TECH_DICT, s.tech)
            .putBoolean(UNFILTERED_DICTIONARY, s.unfiltered)
            .putBoolean(UNFILTERED_MIGRATED, true)
            // Keep legacy keys in sync for downgrade safety.
            .putBoolean(ALLOW_OFFENSIVE, s.unfiltered)
            .putBoolean(RACIAL_SLUR_PREDICTIONS, s.unfiltered)
            .putBoolean(SWIPE_TYPING, s.swipe)
            .putBoolean(layoutWriteKey(p, CURSOR_NUB), s.nub)
            .apply()
    }

    private fun defaultAdjustments(p: SharedPreferences, editor: SharedPreferences.Editor): SharedPreferences.Editor =
        editor
            .putInt(layoutWriteKey(p, KEY_HEIGHT), 1)
            .putInt(layoutWriteKey(p, ONE_HAND), 0)
            .putBoolean(layoutWriteKey(p, CURSOR_NUB), true)
            .putInt(layoutWriteKey(p, ADJ_HEIGHT), Adjust.HEIGHT_DEF).putInt(layoutWriteKey(p, ADJ_GAP), Adjust.GAP_DEF).putBoolean(layoutWriteKey(p, ADJ_GAP_EXACT), false)
            .putInt(layoutWriteKey(p, ADJ_LABEL), Adjust.LABEL_DEF).putInt(layoutWriteKey(p, ADJ_BOTTOM), Adjust.BOTTOM_DEF)
            .putInt(layoutWriteKey(p, W10_FLOAT_LIFT), 0)
            .putInt(layoutWriteKey(p, ADJ_STRIP), Adjust.STRIP_DEF).putBoolean(layoutWriteKey(p, ADJ_TOOLBAR), true)
            .putBoolean(layoutWriteKey(p, ADJ_POPUP_ON), true).putInt(layoutWriteKey(p, ADJ_POPUP), Adjust.POPUP_DEF)
            .putBoolean(layoutWriteKey(p, ADJ_BORDERS), false).putInt(layoutWriteKey(p, ADJ_NUB_SIZE), Adjust.NUB_DEF)
            .putInt(layoutWriteKey(p, ADJ_NUB_ALPHA), Adjust.NUB_ALPHA_DEF)
            .putBoolean(layoutWriteKey(p, ADJ_SPACE_WIDE), false)
            .putInt(layoutWriteKey(p, ADJ_CURSOR_SPEED), Adjust.CURSOR_SPEED_DEF)
            .putString(layoutWriteKey(p, NUB_SIDE), NubSide.LEFT.id)
            .remove(NUB_FX).remove(NUB_FY)
            .putString(layoutWriteKey(p, KEY_OVERRIDES), "").putString(layoutWriteKey(p, ROW_HEIGHTS), "").putInt(layoutWriteKey(p, W10_REFERENCE_SIZE), 2)

    fun resetAdjustments(p: SharedPreferences) { defaultAdjustments(p, p.edit()).apply() }

    /** Restore every settings-controlled preference for the selected mode, including
     * the active English letter choice. Saved named layouts are data, not settings. */
    fun resetCurrentKeyboard(p: SharedPreferences): String? {
        val mode = uiMode(p)
        val e = p.edit()
        preserveActiveLayout(p, e, mode)?.let { return it }
        for (style in KbStyle.values()) e.remove(commaChoiceKey(mode, style))
        defaultAdjustments(p, e)
            .putBoolean(layoutWriteKey(p, NUMBER_ROW), true)
            .putBoolean(layoutWriteKey(p, ARCHAEOLOGY_COMMA), false)
            .putString(layoutWriteKey(p, SPACEBAR_MODE),
                if (isW10Mobile(mode) && style(p) == KbStyle.WP) SpacebarMode.MOVE.id else SpacebarMode.CURSOR.id)
            .remove(layoutWriteKey(p, BOTTOM_EMOJI_KEY))
            .remove(layoutWriteKey(p, CUSTOM_LETTERS))
            .putLong(SETTINGS_RESET_EPOCH, p.getLong(SETTINGS_RESET_EPOCH, 0L) + 1L)
        return if (e.commit()) null else "Could not save the reset. Try again."
    }

    /** Preserve an older imported custom layout before restoring QWERTY. */
    private fun preserveActiveLayout(p: SharedPreferences, e: SharedPreferences.Editor, mode: KbUiMode): String? {
        val key = LayoutProfiles.key(mode, CUSTOM_LAYOUT_CATALOG)
        val active = CustomLetters.canonical(p.getString(LayoutProfiles.key(mode, CUSTOM_LETTERS), null))
            ?: CustomLayoutCatalog.qwerty
        if (CustomLayoutCatalog.builtinName(active) != null) return null
        val existing = CustomLayoutCatalog.decode(p.getString(key, null))
        if (existing.any { it.rows == active }) return null
        val imported = CustomLayoutCatalog.withImportedActive(existing, active)
        if (imported == existing) return "Save or remove a layout in ${mode.displayName} before resetting; the current layout is not in its saved list."
        e.putString(key, CustomLayoutCatalog.encode(imported))
        return null
    }

    /**
     * Complete factory SETTINGS reset, not a data wipe. Both scoped keys and
     * legacy fallback keys are removed. Keep language dictionaries, clipboard,
     * recent/pinned content, custom swatches, named catalog and internal records.
     * Explicit allow-list prevents deleting new kinds of personal data by accident.
     */
    private val resetGlobalSettings = setOf(
        DARK, THEME, ACCENT, ACCENT_CUSTOM, LAST_NORMAL_THEME, STYLE, UI_MODE,
        SOUND, SOUND_VOLUME, SOUND_PACK, VIBRATE, VIBRATE_STRENGTH, SUGGESTIONS, APP_TEXT_SUGGESTIONS, CHAT_COMPATIBILITY,
        AUTOCAP, AUTOCORRECT, AUTOCORRECT_MODE, LEARN, LONG_PRESS, SPACE_DRAG,
        DOUBLE_SPACE, RETURN_AFTER_PUNCT, RETURN_AFTER_NUMBER, NUMBER_RETURN_DELAY, CLIP_HISTORY_ON, CLIP_PHOTO_GRID,
        ALLOW_OFFENSIVE, RACIAL_SLUR_PREDICTIONS, UNFILTERED_DICTIONARY,
        EMOJI_SUGGESTIONS, CRONCH_MODE, VOICE_ENGINE, VOICE_MODEL,
        "voice_gpu_experimental", SLANG_DICT, TECH_DICT, LANGUAGE_ACTIVE,
        LANGUAGES_ENABLED, CLIP_SUGGESTIONS, SCREENSHOT_CHIP, EMOTICON_SWITCH_BACK,
        AUTOFILL_SUGGESTIONS, SWIPE_TYPING, ADAPTIVE_TAP, TOOLBAR_STYLE, TOOLBAR_EMOJI,
        TOOLBAR_MASTER, TOOLBAR_ORDER, TOOLBAR_HIDDEN, TOOLBAR_COLLAPSED, TOOLBAR_MENU_LEFT, METRO_ANIM, TTS_READBACK,
        LIVE_TRANSCRIPTION, UNICODE_PANEL, VOICE_FORMATTING, SILENCE_AUTO_STOP,
        GRADIENT_ACCENT, GRADIENT_PAIR, GRADIENT_CUSTOM, DIAG_LOG, DIAGNOSTICS,
        NUB_FX, NUB_FY, "live_translate", "translate_target"
    )

    fun resetAllKeyboardSettings(p: SharedPreferences): String? {
        val e = p.edit()
        for (mode in KbUiMode.values()) {
            preserveActiveLayout(p, e, mode)?.let { return it }
        }
        val resetProfileKeys = profileKeys + setOf(CUSTOM_LETTERS, W10_REFERENCE_SIZE, BOTTOM_EMOJI_KEY)
        for (k in resetProfileKeys) {
            e.remove(k)
            for (mode in KbUiMode.values()) e.remove(LayoutProfiles.key(mode, k))
        }
        for (mode in KbUiMode.values()) for (style in KbStyle.values()) e.remove(commaChoiceKey(mode, style))
        for (k in resetGlobalSettings) e.remove(k)
        for (lang in KbLanguage.values()) e.remove(languageSuggestionKey(lang))
        // Mark migrations as completed so legacy values never reappear later.
        e.putBoolean(BLUE_MIGRATED, true)
            .putBoolean(AUTOCORRECT_MIGRATED, true).putBoolean(UNFILTERED_MIGRATED, true)
            .putBoolean(NUMROW_MIGRATED, true).putBoolean(NUB_FIXED_MIGRATED, true)
            .putBoolean(VOICE_MODEL_MIGRATED, true)
            .putLong(SETTINGS_RESET_EPOCH, p.getLong(SETTINGS_RESET_EPOCH, 0L) + 1L)
        return if (e.commit()) null else "Could not save the reset. Try again."
    }
}

