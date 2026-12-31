package com.cronch.wpkeyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class Page { ALPHA, SYM, SYM2, NUMBER, EMOJI, CLIPBOARD, EDIT, VOICE, UNICODE }

enum class VoicePanelState { IDLE, PREPARING, RECORDING, TRANSCRIBING, ERROR }

/** One clipboard image shown in the panel. Bitmap is a thumbnail. */
data class ClipImageItem(val id: String, val thumb: Bitmap?, val label: String, val mime: String)

/**
 * Original canvas keyboard, studied WP10M behavior: flat keys, accent
 * pressed state, preview popup, long-press alternates, suggestion strip
 * (suggestions only, no keep slot) with small edge toolbar icons,
 * fixed cursor nub anchored low-left (or low-right by the delete
 * key): dragging from it moves the text cursor, the nub stays put.
 * WP flat style is an almost-exact WP10M replica pass (1.1.1).
 * Clipboard/emoji/edit panels are WP flat. All icons drawn in code,
 * monochrome. No Microsoft assets.
 */
class KeyboardView(ctx: Context) : View(ctx) {

    interface Listener {
        fun onKey(code: String)
        fun onText(text: String)
        fun onEmoji(text: String)
        fun onSuggestion(word: String)
        fun onLearnWord(word: String)
        fun onRevert()
        fun onCursorMove(steps: Int)
        fun onCursorLine(steps: Int)
        fun onToolbar(action: String)
        fun onClipPaste(text: String)
        fun onClipPin(text: String)
        fun onClipDelete(text: String)
        fun onClipClear(tab: ClipboardTab)
        fun onClipImagePaste(id: String)
        fun onClipImageDelete(id: String)
        fun onGallery()
        fun onGifGallery()
        fun onEditAction(action: String)
        fun onEmojiSuggestion(emoji: String)
        fun onDisableEmojiSuggestions()
        fun onVoicePanel(action: String)
        fun onDiag(event: String)
        /** Spacebar Move mode: persist new bottom padding dp. */
        fun onKeyboardMove(bottomDp: Int)
        /** Move the entire IME; service clamps to current available height. */
        fun onW10FloatingMove(liftDp: Int, persist: Boolean): Int
        fun onUnicodeRecent(glyph: String)
        fun onClipChip(action: String) // PASTE | DISMISS
        /** Glide finished: path + letter centers + key unit, px. */
        fun onSwipe(points: List<SwipePoint>,
                    centers: Map<Char, SwipePoint>, unitPx: Float)
    }

    companion object {
        const val TB_CLIPBOARD = "TB_CLIPBOARD"
        const val TB_PASTE = "TB_PASTE"
        const val TB_VOICE = "TB_VOICE"
        const val TB_EDIT = "TB_EDIT"
        const val TB_EMOJI = "TB_EMOJI"
        const val TB_ENG_PICKER = "TB_ENG_PICKER"
        const val TB_COPY = "TB_COPY"
        const val TB_CUT = "TB_CUT"
        const val TB_SELECT_ALL = "TB_SELECT_ALL"
        const val TB_SETTINGS = "TB_SETTINGS"
        const val TB_LANGUAGE = "TB_LANGUAGE"
        const val TB_ELLIPSIS = "TB_ELLIPSIS"
        const val TB_UNICODE = "TB_UNICODE"
        const val TB_GALLERY = "TB_GALLERY"
        /** Emoji scroll position, kept while the session lasts. */
        val emojiMemory = EmojiScrollMemory()
    }

    var listener: Listener? = null
    var page: Page = Page.ALPHA
        set(v) {
            if (v == field) return
            if (v != field) {
                pageChangedAtMs = System.currentTimeMillis()
                if (v == Page.CLIPBOARD) clipFirstDrawPending = true
                else if (field == Page.CLIPBOARD) {
                    stopClipFling()
                    clipConfirmationScroll?.let { clipScroll = it }
                    clipboardConfirmation = null; clipConfirmationScroll = null
                    clipDownTarget = null; handler.removeCallbacks(clipLongRunnable)
                    clipLongAction = null
                }
            }
            if (field == Page.EMOJI && v != Page.EMOJI) closeEmojiSearch()
            field = v; requestLayout(); updateVoiceAnim(); invalidate()
        }
    var shiftMode: ShiftMode = ShiftMode.OFF
        set(v) { if (field != v) { field = v; invalidate() } }
    var enterKind: EnterKind = EnterKind.RETURN
        set(v) { field = v; invalidate() }
    var enterActionLabel: String? = null
        set(v) { field = v; invalidate() }
    var theme: KbTheme = KbTheme.BLUE
        set(v) { field = v; invalidate() }
    var style: KbStyle = KbStyle.WP
        set(v) { if (field != v) { cancelLayoutGesture(); field = v; requestLayout(); invalidate() } }
    var accent: Int = Accents.default
        set(v) { field = v; invalidate() }
    var keyHeightDp: Int = 56
        set(v) { field = v; requestLayout(); invalidate() }
    var suggestionsEnabled: Boolean = true
        set(v) { field = v; invalidate() }
    var vibrationEnabled: Boolean = true
    var nubEnabled: Boolean = true
        set(v) { field = v; invalidate() }
    /** Fixed nub anchor side. The nub never moves from its anchor. */
    var nubSide: NubSide = NubSide.LEFT
        set(v) { field = v; invalidate() }
    var spaceDragEnabled: Boolean = true
    /** Swipe/shape gesture typing (1.1.5). Service gates by field. */
    var swipeEnabled: Boolean = true
    var adaptiveTapEnabled: Boolean = true
    var longPressDelayMs: Long = 350L
    var numberRowEnabled: Boolean = true
        set(v) { field = v; requestLayout(); invalidate() }
    var oneHand: Int = 0
        set(v) { if (field != v) { cancelLayoutGesture(); field = v; requestLayout(); invalidate() } }
    var pasteAvailable: Boolean = false
        set(v) { field = v; invalidate() }
    /** Active language pack; layout + ENG label + spacebar name. */
    var language: KbLanguage = KbLanguage.EN
        set(v) { field = v; invalidate() }
    /** Keyboard UI mode (Lumia default; WP7/WP8/Win8/PC no nub). */
    var uiMode: KbUiMode = KbUiMode.LUMIA
        set(v) {
            if (field == v) return
            cancelLayoutGesture()
            field = v
            // Key font is resolved from this era by its dedicated
            // label renderer, not by mutating the shared panel paint.
            toolbarMenuOpen = false
            requestLayout(); invalidate()
        }
    var archaeologyComma: Boolean = false
    var commaChoice = CommaKeyChoice.AUTO
        set(v) { field = v; requestLayout(); invalidate() }
    var enabledLanguageChoices: List<KbLanguage> = listOf(KbLanguage.EN)
    var multipleLanguages: Boolean = false
        set(v) { field = v; requestLayout(); invalidate() }
    var nextTapHints: Set<Char> = emptySet()
    private val archaeologyActive get() = Archaeology.active(uiMode, style)
    private val effectiveNumberRow get() = numberRowEnabled && !archaeologyActive
    var spacebarMode: SpacebarMode = SpacebarMode.CURSOR
    var toolbarMaster: Boolean = true
        set(v) { if (field != v) { field = v; toolbarMenuOpen = false; invalidate() } }
    var toolbarCollapsed: Boolean = false
        set(v) { if (field != v) { field = v; toolbarMenuOpen = false; invalidate() } }
    var toolbarMenuLeft: Boolean = false
        set(v) { if (field != v) { field = v; toolbarMenuOpen = false; invalidate() } }
    var toolbarConfig: ToolbarConfig.Config = ToolbarConfig.defaults()
        set(v) { if (field != v) { field = v; toolbarMenuOpen = false; invalidate() } }
    private var fullToolsMenu = false
    var toolbarEmojiVisible: Boolean = true
        set(v) { if (field != v) { pressedToolbar = null; toolbarMenuOpen = false; field = v; invalidate() } }
    var bottomEmojiKey: BottomEmojiKey = BottomEmojiKey.EMOJI
        set(v) { if (field != v) { cancelLayoutGesture(); field = v; requestLayout(); invalidate() } }
    var toolbarStyle: ToolbarStyle = ToolbarStyle.AUTO
        set(v) { field = v; toolbarMenuOpen = false; invalidate() }
    var metroAnim: Boolean = true
    var hasSelection: Boolean = false
        set(v) { field = v; invalidate() }
    /** 8.1 ellipsis app-bar menu expanded state. */
    var toolbarMenuOpen: Boolean = false
        private set
    private var pageChangedAtMs: Long = 0L
    private var spaceMoveStartBottom: Int = 0
    private var spaceDownRawY = 0f
    private var spaceMoveActive = false
    private var floatingSpaceMove = false
    var floatingPlacementAvailable = false
    var floatingLiftDp = 0
    val floatingMoveInProgress get() = spaceMoveActive && floatingSpaceMove
    private val canFloatWithSpace get() = floatingPlacementAvailable && w10ReferenceActive &&
        (spacebarMode == SpacebarMode.MOVE || spacebarMode == SpacebarMode.LANGUAGE)
    private fun setFloatingLift(dp: Int, persist: Boolean = false) {
        floatingLiftDp = listener?.onW10FloatingMove(dp, persist) ?: floatingLiftDp
    }
    private fun updateSpacePosition(rawY: Float) {
        if (floatingSpaceMove)
            setFloatingLift(w10FloatingOffsetDp(spaceMoveStartBottom, spaceDownRawY, rawY, density, 4096))
        else adjBottomDp = spaceMoveOffsetDp(spaceMoveStartBottom, spaceDownRawY, rawY, density)
    }
    fun cancelSpacePlacement() {
        if (spaceMoveActive) {
            if (floatingSpaceMove) setFloatingLift(spaceMoveStartBottom)
            else adjBottomDp = spaceMoveStartBottom
        }
        if (spaceMoveActive || spaceCandidate && floatingSpaceMove) {
            pressed = null
            handler.removeCallbacks(longPressRunnable)
            releaseTouch()
            invalidate()
        }
        spaceMoveActive = false; floatingSpaceMove = false; spaceCandidate = false; spaceHeld = false
    }
    private var spaceHeld = false
    private var spaceLangFired: Boolean = false
    var unicodeEnabled: Boolean = true
    var unicodeRecents: List<String> = emptyList()
    var gradientAccent: Boolean = false
        set(v) { field = v; invalidate() }
    var gradientPair: Pair<Int, Int> = Accents.gradientPairs[0].second
        set(v) { field = v; invalidate() }
    /** Live partial transcript while recording (tiny model). */
    var voicePartial: String = ""
        set(v) { field = v; if (page == Page.VOICE) invalidate() }
    private var unicodeCat: Int = 0
    private var unicodeScroll: Float = 0f
    private var unicodeDownY: Float = 0f
    private var unicodeLastY: Float = 0f
    private var unicodeMoved: Boolean = false
    val circlesMode: Boolean
        get() = circlesToolbar(toolbarStyle, uiMode)
    val nubShown: Boolean
        get() = nubEnabled && nubVisibleInMode(uiMode)
    /** Show language name on spacebar (multi-language enabled). */
    var spaceLangLabel: String? = null
        set(v) { field = v; invalidate() }
    /** Fresh-copy chip preview; null = no chip. Takes the strip. */
    var clipChipPreview: String? = null
        set(v) { field = v; invalidate() }
    var screenshotAccessHint: String? = null
        set(v) { field = v; invalidate() }
    var screenshotHintWordActive: Boolean = false
        set(v) { if (field != v) { field = v; invalidate() } }
    var predictionPending: Boolean = false
        set(v) { if (field != v) { field = v; invalidate() } }
    // Never displace typed suggestions, undo, real clipboard items, or autofill.
    private fun visibleScreenshotHint(): String? = screenshotAccessHint?.takeIf {
        !passwordField && !autofillActive && clipChipPreview == null && revertWord == null &&
            screenshotIdleHintAllowed(true, screenshotHintWordActive, predictionPending, hasSelection,
                suggestionsEnabled && (suggestions.isNotEmpty() || emojiSuggestions.isNotEmpty()))
    }
    var clipChipThumb: android.graphics.Bitmap? = null
    // A fresh screenshot is an explicit paste target; do not hide it
    // behind an older undo chip. Ordinary clipboard and undo priority stays.
    var clipChipScreenshot = false
        set(v) { field = v; invalidate() }
    /** Inline autofill chips overlay the strip; yield strip drawing. */
    var autofillActive: Boolean = false
        set(v) { field = v; invalidate() }
    var voiceEnabled: Boolean = true
        set(v) { field = v; invalidate() }
    var passwordField: Boolean = false
        set(v) { field = v; invalidate() }
    /** Separate address scopes preserve .com for URL while exposing @ for email. */
    var editorScope: EditorKeyboardScope = EditorKeyboardScope.NORMAL
        set(v) { if (field != v) { field=v; cancelLayoutGesture(); requestLayout(); invalidate() } }
    private val emailField get() = editorScope==EditorKeyboardScope.EMAIL || editorScope==EditorKeyboardScope.URL
    private val emailAddressField get() = editorScope==EditorKeyboardScope.EMAIL
    // Voice panel state (service drives recording/transcription).
    var voiceState: VoicePanelState = VoicePanelState.IDLE
        set(v) { field = v; updateVoiceAnim(); invalidate() }
    var voiceMessage: String = ""
        set(v) { field = v; invalidate() }
    var voiceElapsedSec: Int = 0
        set(v) { field = v; invalidate() }
    // Speaking animation (1.1.5): real mic amplitude (RMS from
    // the recording buffer, values only, nothing stored/logged)
    // smoothed fast-attack/smooth-decay, scrolling bars in the
    // meter band + pulse rings around the mic. Ticker runs only
    // while the voice panel is recording/transcribing/preparing,
    // ~30fps, invalidating only the panel rect. Idle/error static.
    private val voiceTargetLevels = ArrayDeque<Float>()
    private val voiceDisplayed = FloatArray(32)
    private val voiceSmoother = VoiceLevelSmoother()
    private var voiceAnimPhase = 0f
    private var lastVoiceLevelMs = 0L
    private var voiceAnimRunning = false
    private val voiceAnimRunnable = object : Runnable {
        override fun run() {
            if (page != Page.VOICE ||
                (voiceState != VoicePanelState.RECORDING &&
                    voiceState != VoicePanelState.TRANSCRIBING &&
                    voiceState != VoicePanelState.PREPARING)) {
                voiceAnimRunning = false; return
            }
            voiceAnimPhase = (voiceAnimPhase + 0.045f) % 1f
            val now = System.currentTimeMillis()
            if (voiceState == VoicePanelState.RECORDING &&
                now - lastVoiceLevelMs > 350L) {
                // No amplitude callbacks (recognizer panel route):
                // gentle synthetic pulse while listening.
                val gentle = 0.28f + 0.16f *
                    kotlin.math.sin(now / 300.0).toFloat()
                voiceTargetLevels.addLast(voiceSmoother.push(gentle))
                while (voiceTargetLevels.size > 32)
                    voiceTargetLevels.removeFirst()
                lastVoiceLevelMs = now
            } else if (voiceState == VoicePanelState.RECORDING) {
                voiceSmoother.decayTick()
            }
            val targets = voiceTargetLevels.toList()
            for (i in voiceDisplayed.indices) {
                val t = targets.getOrNull(
                    i - (voiceDisplayed.size - targets.size)) ?: 0f
                voiceDisplayed[i] = smoothVoiceLevel(voiceDisplayed[i], t)
            }
            val r = voicePanelRect()
            invalidate(r.left.toInt(), r.top.toInt(),
                r.right.toInt(), r.bottom.toInt())
            handler.postDelayed(this, 33L)
        }
    }
    private fun updateVoiceAnim() {
        val want = page == Page.VOICE &&
            (voiceState == VoicePanelState.RECORDING ||
                voiceState == VoicePanelState.TRANSCRIBING ||
                voiceState == VoicePanelState.PREPARING)
        if (want && !voiceAnimRunning) {
            voiceAnimRunning = true
            handler.post(voiceAnimRunnable)
        } else if (!want && voiceAnimRunning) {
            voiceAnimRunning = false
            handler.removeCallbacks(voiceAnimRunnable)
        }
    }
    fun pushVoiceLevel(level: Float) {
        voiceTargetLevels.addLast(voiceSmoother.push(level))
        while (voiceTargetLevels.size > 32) voiceTargetLevels.removeFirst()
        lastVoiceLevelMs = System.currentTimeMillis()
        updateVoiceAnim()
    }
    fun clearVoiceLevels() {
        voiceTargetLevels.clear(); voiceSmoother.reset()
        voiceDisplayed.fill(0f); invalidate()
    }
    var clipHistoryEnabled: Boolean = true
        set(v) { field = v; clearClipCache(); invalidate() }
    var suggestions: List<String> = emptyList()
        set(v) {
            field = v; stripScroll = 0f
            stripVelocity = 0f; handler.removeCallbacks(stripFlingRunnable)
            invalidate()
        }
    /** Horizontal scroll offset for swipe-left-for-more strip. */
    private var stripScroll = 0f
    private var stripDownX = 0f
    private var stripScrollStart = 0f
    private var stripMoved = false
    private var stripDownEntry: String? = null
    /** Emoji slot(s) at the strip end, e.g. crunch -> chicken. */
    var emojiSuggestions: List<String> = emptyList()
        set(v) {
            field = v.filter(::supportsEmoji)
            stripWidthsKey = emptyList()
            invalidate()
        }
    var revertWord: String? = null
        set(v) { field = v; invalidate() }
    var clipboardEntries: List<ClipEntry> = emptyList()
        set(v) { field = v; clearClipCache(); invalidate() }
    var currentClip: String? = null
        set(v) { field = v; clearClipCache(); invalidate() }
    var clipImages: List<ClipImageItem> = emptyList()
        set(v) { field = v; clearClipCache(); invalidate() }
    // Clipboard rows cached until data changes (1.1.10): rebuilding
    // rows + display strings every frame fed the panel ANR.
    private var clipboardTab = ClipboardTab.TEXT
    private val clipboardTabScroll = ClipboardTabScroll()
    private var clipboardConfirmation: ClipboardConfirmation? = null
    private var clipConfirmationScroll: Float? = null
    private var clipDownTarget: ClipboardTapTarget? = null
    var clipPhotoGrid: Boolean = true
        set(v) {
            if (field == v) return
            field = v
            clipboardTabScroll.reset(ClipboardTab.PHOTOS)
            clipboardTabScroll.reset(ClipboardTab.GIFS)
            if (clipboardTab != ClipboardTab.TEXT) clipScroll = 0f
            clearClipCache(); invalidate()
        }
    private fun switchClipboardTab(tab: ClipboardTab) {
        if (clipboardTab == tab || (tab == ClipboardTab.GIFS && !Edition.MODERN)) return
        clipboardTabScroll.save(clipboardTab, clipConfirmationScroll ?: clipScroll)
        clipboardTab = tab
        clipboardConfirmation = null; clipConfirmationScroll = null
        stopClipFling(); handler.removeCallbacks(clipLongRunnable)
        clipLongAction = null; clipScroll = clipboardTabScroll.restore(tab); clipDragActive = false
        clipDownTarget = null; panelDownItem = null; clearClipCache(); invalidate()
    }
    private var clipRowsCache: List<ClipRow>? = null
    private var clipLayoutCache: ClipScrollLayout? = null
    private var clipGeometryKey = ""
    private fun clearClipCache() {
        clipRowsCache = null; clipLayoutCache = null
        stopClipFling()
        if (clipDragActive) {
            clipDownTarget = null; panelDownItem = null
            handler.removeCallbacks(clipLongRunnable); clipLongAction = null
        }
    }
    private fun updateClipGeometryCache() {
        val k = "$contentW|$density|$clipboardTab|$clipPhotoGrid|$clipboardConfirmation"
        if (k != clipGeometryKey) {
            clipGeometryKey = k
            clipRowsCache = null; clipLayoutCache = null
        }
    }
    private var clipFirstDrawPending = false
    private var clipLastDrawLogMs = 0L
    var recentEmojis: List<String> = emptyList()
        set(v) {
            if (field == v) return
            field = v
            // Only Favorites changed. Keep the large per-font RGI filters.
            emojiCache.remove(0); emojiSectionsCache = null; emojiModelCache = null
            invalidate()
        }

    // Size adjustments (Adjust ranges/defaults), WP interface.
    var adjHeightPct: Int = Adjust.HEIGHT_DEF
        set(v) { field = Adjust.clampHeight(v); requestLayout(); invalidate() }
    var adjGapDp: Int = Adjust.GAP_DEF
        set(v) { field = Adjust.clampGap(v); invalidate() }
    var w10ReferenceSize: Int = 2
        set(v) { field = v.coerceIn(0,2); requestLayout(); invalidate() }
    private val w10ReferenceActive get() = archaeologyActive && isW10Mobile(uiMode) && !isPanel && page != Page.NUMBER
    var adjGapExact: Boolean = false
        set(v) { field = v; invalidate() }
    var adjLabelPct: Int = Adjust.LABEL_DEF
        set(v) { field = Adjust.clampLabel(v); invalidate() }
    var adjBottomDp: Int = Adjust.BOTTOM_DEF
        set(v) { field = Adjust.clampBottom(v); requestLayout(); invalidate() }
    var adjStripDp: Int = Adjust.STRIP_DEF
        set(v) { field = Adjust.clampStrip(v); requestLayout(); invalidate() }
    var adjShowToolbar: Boolean = true
        set(v) { field = v; invalidate() }
    var adjPopupOn: Boolean = true
    var adjPopupPct: Int = Adjust.POPUP_DEF
        set(v) { field = Adjust.clampPopup(v); invalidate() }
    var adjBorders: Boolean = false
        set(v) { field = v; invalidate() }
    var adjNubSizePct: Int = Adjust.NUB_DEF
        set(v) { field = Adjust.clampNub(v); invalidate() }
    var adjNubOpacityPct: Int = Adjust.NUB_ALPHA_DEF
        set(v) { field = Adjust.clampNubAlpha(v); invalidate() }
    var adjSpaceWide: Boolean = false
        set(v) { field = v; invalidate() }
    /** Cursor speed 50-200% (Adjust slider). Rebuilds step sizes. */
    var adjCursorSpeedPct: Int = Adjust.CURSOR_SPEED_DEF
        set(v) {
            val nv = Adjust.clampCursorSpeed(v)
            if (nv != field) {
                field = nv
                if (!cursor.active) cursor = makeCursor()
            }
        }

    var customLetters: CustomLetters? = null
        set(v) { field = v; requestLayout(); invalidate() }

    // Per-key + row adjustments (Keys editor in Adjust).
    var keyOverrides: Map<String, KeyOverride> = emptyMap()
        set(v) { field = v; invalidate() }
    var rowHeightPcts: Map<String, Int> = emptyMap()
        set(v) { field = v; requestLayout(); invalidate() }
    /** Adjust preview: tap a key to select it instead of typing. */
    var editorMode: Boolean = false
        set(v) { field = v; invalidate() }
    var selectedKeyCode: String? = null
        set(v) { field = v; invalidate() }
    var keySelectListener: ((String) -> Unit)? = null

    /** Apply every adjustment from prefs at once (service + preview). */
    fun applyAdjustments(p: android.content.SharedPreferences) {
        w10ReferenceSize = Prefs.w10ReferenceSize(p)
        adjHeightPct = Prefs.adjHeight(p); adjGapDp = Prefs.adjGap(p); adjGapExact = Prefs.adjGapExact(p)
        adjLabelPct = Prefs.adjLabel(p); adjBottomDp = Prefs.adjBottom(p)
        adjStripDp = Prefs.adjStrip(p); adjShowToolbar = Prefs.adjToolbar(p)
        adjPopupOn = Prefs.adjPopupOn(p); adjPopupPct = Prefs.adjPopup(p)
        adjBorders = Prefs.adjBorders(p); adjNubSizePct = Prefs.adjNubSize(p)
        adjNubOpacityPct = Prefs.adjNubAlpha(p)
        adjSpaceWide = Prefs.adjSpaceWide(p)
        adjCursorSpeedPct = Prefs.adjCursorSpeed(p)
        customLetters = Prefs.customLetters(p)
        keyOverrides = Prefs.keyOverrides(p)
        rowHeightPcts = Prefs.rowHeights(p)
        requestLayout(); invalidate()
    }

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private data class Palette(val bg: Int, val key: Int, val func: Int,
        val text: Int, val sub: Int, val divider: Int, val strip: Int)

    private fun sysColor(id: Int, fallback: Int): Int =
        try { @Suppress("DEPRECATION") resources.getColor(id) } catch (e: Throwable) { fallback }

    private fun materialPalette(): Palette {
        // Material You / Monet dynamic color, Android 12-17 (SDK 31+).
        // System palette resources, no AndroidX needed. Dark/light
        // follows the system uiMode.
        val night = (resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return if (night) Palette(
            bg = sysColor(android.R.color.system_neutral1_900, 0xFF1C1B1F.toInt()),
            key = sysColor(android.R.color.system_neutral2_800, 0xFF2B2930.toInt()),
            func = sysColor(android.R.color.system_neutral2_900, 0xFF211F26.toInt()),
            text = sysColor(android.R.color.system_neutral1_50, Color.WHITE),
            sub = sysColor(android.R.color.system_neutral2_200, 0xFFCAC4D0.toInt()),
            divider = sysColor(android.R.color.system_neutral2_700, 0xFF49454F.toInt()),
            strip = sysColor(android.R.color.system_neutral1_900, 0xFF1C1B1F.toInt())
        ) else Palette(
            bg = sysColor(android.R.color.system_neutral1_50, 0xFFFEF7FF.toInt()),
            key = sysColor(android.R.color.system_neutral2_100, 0xFFE8DEF8.toInt()),
            func = sysColor(android.R.color.system_neutral2_200, 0xFFCAC4D0.toInt()),
            text = sysColor(android.R.color.system_neutral1_900, 0xFF1C1B1F.toInt()),
            sub = sysColor(android.R.color.system_neutral2_700, 0xFF49454F.toInt()),
            divider = sysColor(android.R.color.system_neutral2_200, 0xFFCAC4D0.toInt()),
            strip = sysColor(android.R.color.system_neutral1_50, 0xFFFEF7FF.toInt())
        )
    }

    /** Gradient glyphs share a representative color; otherwise Material You uses the system accent. */
    fun effectiveAccent(): Int =
        if (gradientAccent) gradientRepresentative(gradientPair)
        else if (Edition.MODERN && resolveTheme(theme, Build.VERSION.SDK_INT) == KbTheme.MATERIAL) {
            val night = (resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            if (night) sysColor(android.R.color.system_accent1_200, accent)
            else sysColor(android.R.color.system_accent1_600, accent)
        } else accent

    private var paletteCache: Palette? = null
    private var paletteCacheKey: String = ""
    private fun palette(): Palette {
        val night = (resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val key = "$theme|$night|$accent|$archaeologyActive|$uiMode"
        paletteCache?.let { if (paletteCacheKey == key) return it }
        val pal = computePalette()
        paletteCache = pal; paletteCacheKey = key
        return pal
    }

    private fun computePalette(): Palette = when (if (Edition.MODERN) resolveTheme(theme, Build.VERSION.SDK_INT) else if (theme == KbTheme.MATERIAL) KbTheme.BLUE else theme) {
        KbTheme.MATERIAL -> materialPalette()
        // WP flat replica: letter keys one flat tone, function keys sit
        // directly on the background (shift/back/&123/enter/emoji),
        // strip shares the background, thin dividers.
        KbTheme.BLUE -> Palette(0xFF000D1A.toInt(), 0xFF1E344D.toInt(),
            0xFF33475E.toInt(), Color.WHITE, 0xFF9DB8D6.toInt(),
            0xFF2A4E7A.toInt(), 0xFF000D1A.toInt())
        // Stock pics: black bg/gaps, dark slate letter keys,
        // lighter slate function keys, white lowercase labels.
        KbTheme.DARK -> if (archaeologyActive && !isW10Mobile(uiMode)) {
            val face = if (isWp7Era(uiMode)) 0xFF303030.toInt() else 0xFF444444.toInt()
            Palette(Color.BLACK, face, face, Color.WHITE, 0xFFCCCCCC.toInt(),
                0xFF202020.toInt(), 0xFF202020.toInt())
        } else Palette(Color.BLACK, 0xFF2E343B.toInt(),
            0xFF4A525C.toInt(), Color.WHITE, 0xFF9AA3AD.toInt(),
            0xFF3A4149.toInt(), Color.BLACK)
        // Kyle's photo: white key faces, light gray gaps/background,
        // dark labels, function keys on the gray, strip matches.
        KbTheme.LIGHT -> if (archaeologyActive && !isW10Mobile(uiMode))
            Palette(0xFFDDDDDD.toInt(), Color.WHITE, Color.WHITE,
                0xFF181818.toInt(), 0xFF555555.toInt(), 0xFFBFBFBF.toInt(), 0xFFDDDDDD.toInt())
        else Palette(0xFFD9D9D9.toInt(), Color.WHITE,
            0xFFD9D9D9.toInt(), 0xFF1A1A1A.toInt(), 0xFF666666.toInt(),
            0xFFBFBFBF.toInt(), 0xFFD9D9D9.toInt())
        // High contrast: black bg, white keys/strip, yellow
        // function keys, black text (21:1 key text).
        KbTheme.CONTRAST -> Palette(Color.BLACK, Color.WHITE,
            0xFFFFE600.toInt(), Color.BLACK, 0xFF444444.toInt(),
            Color.BLACK, Color.WHITE)
        // Original theme packs (1.1.7), accent-compatible.
        KbTheme.MIDNIGHT -> Palette(0xFF050510.toInt(), 0xFF16162E.toInt(),
            0xFF23234A.toInt(), Color.WHITE, 0xFF9A9AC4.toInt(),
            0xFF2E2E5E.toInt(), 0xFF050510.toInt())
        KbTheme.STRAWBERRY -> Palette(0xFF1A0A12.toInt(),
            0xFF3A1424.toInt(), 0xFF571F38.toInt(), 0xFFFFE3EE.toInt(),
            0xFFD98CA8.toInt(), 0xFF6E2A48.toInt(), 0xFF1A0A12.toInt())
        KbTheme.RANCH -> Palette(0xFF0A1408.toInt(), 0xFF1C3318.toInt(),
            0xFF2C4D26.toInt(), 0xFFE8F5E0.toInt(), 0xFF9CC48C.toInt(),
            0xFF3A6334.toInt(), 0xFF0A1408.toInt())
        KbTheme.MOAI -> Palette(0xFF141414.toInt(), 0xFF333333.toInt(),
            0xFF4A4A4A.toInt(), 0xFFF0EDE8.toInt(), 0xFFA8A29A.toInt(),
            0xFF555049.toInt(), 0xFF141414.toInt())
        KbTheme.KITTY -> Palette(0xFFFFE3F0.toInt(), Color.WHITE,
            0xFFFFC7DE.toInt(), 0xFF57102E.toInt(), 0xFFA64D73.toInt(),
            0xFFF2A8C6.toInt(), 0xFFFFE3F0.toInt())
        // Modern OLED: true black, tonal dark keys.
        KbTheme.OLED -> Palette(Color.BLACK, 0xFF1C1C1E.toInt(),
            0xFF2C2C2E.toInt(), Color.WHITE, 0xFFAEAEB2.toInt(),
            0xFF3A3A3C.toInt(), Color.BLACK)
    }

    private data class KeyRect(val def: KeyDef, val rect: RectF)
    private var keyRects: List<KeyRect> = emptyList()
    private var contentX = 0f
    private var contentW = 0f
    // Candidate / toolbar surface is distinct from compact W10M key grid.
    private var stripX = 0f
    private var stripW = 0f
    private var stripHeight = 0f
    private var nubCx = 0f
    private var nubCy = 0f

    private var pressed: KeyRect? = null
    private var pressedToolbar: String? = null
    private var toolbarFiredOnDown = false
    private var toolbarDownMs = 0L
    private var pressedPanelBtn: String? = null
    private var downX = 0f
    private var downY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private val quickShift = QuickShiftGlide()
    private var quickSymbolCandidate = false
    private var quickSymbolActive = false
    private var quickSymbolPointer = -1
    private var quickSymbolCancelled = false
    private var w10SymbolMenu = false
    private var longPressFired = false
    private var alternates: List<String> = emptyList()
    private var alternateSel = 0
    private var baseAlternateGesture: BaseAlternateGesture? = null
    private var explicitAlternateGeometry: AlternatePopupGeometry? = null
    private var languageMenuOptions: List<KbLanguage> = emptyList()
    private var altPopupLeft = 0f
    private var altSegW = 1f

    // Single cursor-control state machine (1.1.4 rebuild): owns
    // nub + spacebar drag. Routing priority: nub zone >
    // spacebar drag > swipe (1.1.5) > key > long-press popup.
    private fun makeCursor(): CursorControl = CursorControl(
        dp(Adjust.cursorStepDp(Adjust.CURSOR_STEP_X_DP, adjCursorSpeedPct)),
        dp(Adjust.cursorStepDp(Adjust.CURSOR_STEP_Y_DP, adjCursorSpeedPct)),
        holdMs = 120L, moveIntentPx = dp(10f), moveIntentMs = 35L)
    private var cursor: CursorControl = makeCursor()
    private val nubPotential: Boolean
        get() = cursor.active && cursor.source == CursorSource.NUB
    private val nubDragging: Boolean
        get() = nubPotential && cursor.engaged
    private val spaceCursorMode: Boolean
        get() = cursor.active && cursor.source == CursorSource.SPACE &&
            cursor.engaged
    private var nubPointerId = -1
    private val nubEngageRunnable = Runnable {
        if (cursor.tryEngage(System.currentTimeMillis())) {
            listener?.onDiag("cursor engage source=${cursor.source} after " +
                "${System.currentTimeMillis() - nubDownMs}ms")
            buzz(); invalidate()
        }
    }
    // Edge auto-repeat (1.1.6): engaged + finger held in an edge
    // zone inside the keyboard keeps the cursor moving, so the
    // finger never needs to leave the window (log-proven close:
    // exit top y=-255..-321, then system hides the IME).
    private var edgeDir: EdgeDir = EdgeDir.NONE
    private var nubArrowDir: EdgeDir = EdgeDir.NONE
    private var nubStepFeedbackRevision = 0
    private var cursorDownX = 0f
    private var cursorDownY = 0f
    private val edgeRepeatRunnable = object : Runnable {
        override fun run() {
            if (edgeDir == EdgeDir.NONE || !cursor.engaged) {
                edgeDir = EdgeDir.NONE
                return
            }
            when (edgeDir) {
                EdgeDir.LEFT -> listener?.onCursorMove(-1)
                EdgeDir.RIGHT -> listener?.onCursorMove(1)
                EdgeDir.UP -> listener?.onCursorLine(-1)
                EdgeDir.DOWN -> listener?.onCursorLine(1)
                EdgeDir.NONE -> Unit
            }
            if (nubPotential) {
                nubArrowDir = edgeDir
                nubStepFeedbackRevision++
                invalidate()
            }
            buzz()
            val depth = edgeDepth01(lastTouchX, lastTouchY,
                width.toFloat(), height.toFloat(), dp(40f), edgeDir)
            handler.postDelayed(this,
                cursorEdgeDelayMs(adjCursorSpeedPct, depth, edgeDir))
        }
    }
    private fun updateEdgeRepeat(x: Float, y: Float) {
        val dir = if (cursor.engaged) edgeRepeatDir(x, y,
            width.toFloat(), height.toFloat(), dp(40f),
            cursorDownX, cursorDownY, dp(24f)) else EdgeDir.NONE
        if (dir == edgeDir) return
        val was = edgeDir
        edgeDir = dir
        handler.removeCallbacks(edgeRepeatRunnable)
        if (dir != EdgeDir.NONE) {
            cursor.clearResidual()
            listener?.onDiag("cursor edge-repeat start dir=$dir " +
                nubPosTag(x, y))
            buzz() // haptic tick at edge-repeat start
            val depth = edgeDepth01(x, y, width.toFloat(),
                height.toFloat(), dp(40f), dir)
            handler.postDelayed(edgeRepeatRunnable,
                cursorEdgeDelayMs(adjCursorSpeedPct, depth, dir, initial = true))
        } else if (was != EdgeDir.NONE) {
            listener?.onDiag("cursor edge-repeat stop dir=$was")
        }
        invalidate()
    }
    private fun stopEdgeRepeat(reason: String) {
        if (edgeDir != EdgeDir.NONE) {
            listener?.onDiag("cursor edge-repeat stop dir=$edgeDir " +
                "reason=$reason")
        }
        edgeDir = EdgeDir.NONE
        handler.removeCallbacks(edgeRepeatRunnable)
    }
    private fun claimTouch() {
        // Stop HyperOS/system swipe-to-dismiss stealing the drag:
        // claim on every ancestor, not just the direct parent.
        var p = parent
        while (p != null) {
            p.requestDisallowInterceptTouchEvent(true)
            p = p.parent
        }
    }
    private fun releaseTouch() {
        var p = parent
        while (p != null) {
            p.requestDisallowInterceptTouchEvent(false)
            p = p.parent
        }
    }
    private var nubDragDx = 0f
    private var nubDragDy = 0f

    // Swipe typing state. Routing priority (cursorRoute table):
    // nub zone > spacebar drag > swipe > key > long-press popup.
    // A glide starts only on a letter key, past the movement
    // threshold, with 3+ distinct keys or a long path; finger
    // staying put still gets the long-press popup. Nub zone is
    // claimed earlier in DOWN, so glide can never steal it.
    private var swipeCandidate = false
    private var swiping = false
    private var swipePointerId = -1
    private val swipeTrace = GlideTrace()
    private val swipePoints: List<SwipePoint> get() = swipeTrace.view
    private var swipeIgnoreRest = false
    private val swipeDistinctKeys = mutableSetOf<String>()
    // Spacebar slide-to-cursor candidate: horizontal slide past
    // 18dp after a brief touch engages cursor control without
    // waiting for long-press. Tap still types space; vertical
    // slide still reaches letters above.
    private var spaceCandidate = false
    private var nubDownMsForSpace = 0L
    private fun cancelLayoutGesture() {
        if (nubPointerId >= 0) swipeIgnoreRest = true
        quickShift.reset()
        if (quickSymbolActive) page = Page.ALPHA
        quickSymbolCandidate = false; quickSymbolActive = false
        quickSymbolCancelled = false; quickSymbolPointer = -1; w10SymbolMenu = false
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(stripLongRunnable)
        pressed = null; pressedToolbar = null; pressedPanelBtn = null
        alternates = emptyList(); baseAlternateGesture=null; explicitAlternateGeometry=null; languageMenuOptions = emptyList(); stripDownEntry = null; stripLongAction = null
        resetSwipe()
        cancelSpacePlacement()
        stopEdgeRepeat("layout-change")
        handler.removeCallbacks(nubEngageRunnable)
        cursor.reset()
        nubPointerId = -1
        nubArrowDir = EdgeDir.NONE
        releaseTouch()
    }
    private fun resetSwipe() {
        swipeCandidate = false; swiping = false
        swipePointerId = -1; swipeTrace.clear(); swipeDistinctKeys.clear()
    }
    private fun recordGlideSample(x: Float, y: Float, release: Boolean = false) {
        swipeTrace.add(SwipePoint(x,y), dp(2f), release)
        keyAt(x,y)?.def?.code?.takeIf { it.length==1 && it[0].isLetter() }
            ?.let { swipeDistinctKeys.add(it) }
    }
    private fun recordGlideEvent(event: MotionEvent, index: Int, release: Boolean = false,
                                 allowEngage: Boolean = false) {
        for (h in 0 until event.historySize) {
            val x=event.getHistoricalX(index,h); val y=event.getHistoricalY(index,h)
            recordGlideSample(x,y)
            if (allowEngage && maybeEngageGlide(x,y)) engageGlide()
        }
        val x=event.getX(index); val y=event.getY(index)
        recordGlideSample(x,y,release)
        if(allowEngage && maybeEngageGlide(x,y)) engageGlide()
    }
    private fun maybeEngageGlide(x: Float, y: Float): Boolean =
        !swiping && swipeShouldStart(kotlin.math.hypot(x-downX,y-downY),dp(22f),
            swipeDistinctKeys.size,swipePathLength(swipePoints),contentW/GRID_UNITS)
    private fun engageGlide() {
        swiping = true; pressed = null
        handler.removeCallbacks(longPressRunnable)
        claimTouch()
        listener?.onDiag("swipe start keys=${swipeDistinctKeys.size} points=${swipeTrace.size}")
    }
    private fun finishGlide(event: MotionEvent, pointerIndex: Int, alreadyRecorded: Boolean = false) {
        if (!alreadyRecorded) recordGlideEvent(event,pointerIndex,release=true)
        val pts=swipeTrace.snapshot()
        listener?.onDiag("swipe end points=${pts.size} keys=${swipeDistinctKeys.size}")
        listener?.onSwipe(pts,swipeCentersPx(),contentW/GRID_UNITS)
    }
    private fun swipeCentersPx(): Map<Char, SwipePoint> {
        val out = LinkedHashMap<Char, SwipePoint>()
        for (kr in keyRects) {
            val code = kr.def.code
            if (code.length == 1 && code[0].isLetter()) {
                out[code[0]] = SwipePoint(kr.rect.centerX(), kr.rect.centerY())
            }
        }
        return out
    }
    private fun drawSwipeTrail(canvas: Canvas) {
        if (!swiping || swipePoints.size < 2) return
        strokePaint.color = effectiveAccent()
        strokePaint.alpha = 170
        strokePaint.strokeWidth = if (archaeologyActive)
            (contentW / GRID_UNITS * 0.13f).coerceIn(dp(3f), dp(7f)) else dp(5f)
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.strokeJoin = Paint.Join.ROUND
        val path = Path()
        path.moveTo(swipePoints[0].x, swipePoints[0].y)
        for (i in 1 until swipePoints.size) {
            path.lineTo(swipePoints[i].x, swipePoints[i].y)
        }
        canvas.drawPath(path, strokePaint)
        paint.color = effectiveAccent(); paint.alpha = 220
        val head = swipePoints.last()
        if (!archaeologyActive) canvas.drawCircle(head.x, head.y, dp(5f), paint)
        paint.alpha = 255; strokePaint.alpha = 255
    }

    private var backspaceRepeating = false
    private var repeatDelay = 90L
    private var editRepeatAction: String? = null

    private val pickerSearch = EmojiSearchState()
    private var emojiSearchWorker: LatestPredictionWorker? = null
    private var emojiSearchResults = emptyList<String>()
    private var emojiSearchGeneration = 0
    private var emojiSearchLoading = false
    private var emojiSearchDown: String? = null
    private var emojiSearchGesture = false
    private var emojiSearchResultSwipe = false
    private var emojiSearchStartX = 0f
    private var emojiSearchStartY = 0f
    private var emojiSearchMoved = false
    private var emojiCategory = 0
    // Continuous scroll across all sections; remembered for the
    // keyboard session (companion survives view recreation).
    private var emojiScroll: Float = emojiMemory.restore(Float.MAX_VALUE)
    private var emojiVelocity = 0f
    private var emojiLastMoveY = 0f
    private var emojiLastMoveMs = 0L
    private var emojiThumbDragging = false
    private var emojiGridTouchActive = false
    private var emojiScrollActiveUntil = 0L
    private var panelDownSection = -1
    private var panelDownIndex = -1
    private var emojiSectionsCache: List<Pair<String, List<String>>>? = null
    private var emojiModelCache: EmojiScrollModel? = null
    private var stripVelocity = 0f
    private var stripLastMoveX = 0f
    private var stripLastMoveMs = 0L
    private var stripFlinging = false
    private var clipScroll = 0f
    private var clipVelocity = 0f
    private var clipLastMoveY = 0f
    private var clipLastMoveMs = 0L
    private var clipDragActive = false
    private val clipFlingRunnable = object : Runnable {
        override fun run() {
            if (page != Page.CLIPBOARD || clipVelocity == 0f) return
            val listRect = clipListRect()
            val maxS = clipLayout().maxScroll(listRect.height())
            val (next, vel) = clipFlingStep(clipScroll, clipVelocity,
                0.016f, maxS, dp(24f))
            clipScroll = next; clipVelocity = vel
            invalidateClipList()
            if (clipVelocity != 0f) handler.postDelayed(this, 16L)
        }
    }
    private fun stopClipFling() {
        clipVelocity = 0f
        handler.removeCallbacks(clipFlingRunnable)
    }
    /** Redraw only the clipboard list, not strip/keys/panel head. */
    private fun invalidateClipList() {
        val r = clipListRect()
        invalidate(r.left.toInt(), r.top.toInt(),
            r.right.toInt() + 1, r.bottom.toInt() + 1)
    }
    private var panelDownY = 0f
    private var panelScrollStart = 0f
    private var panelMoved = false
    private var panelDownItem: String? = null
    private val emojiCache = HashMap<Int, List<String>>()

    private val handler = Handler(Looper.getMainLooper())
    private val emojiFlingRunnable = object : Runnable {
        override fun run() {
            if (page != Page.EMOJI || emojiVelocity == 0f) return
            val grid = emojiGridRect()
            val model = emojiScrollModel()
            val maxS = model.maxScroll(grid.height())
            emojiScroll = (emojiScroll + emojiVelocity * 0.016f)
                .coerceIn(0f, maxS)
            emojiVelocity *= 0.92f
            if (emojiScroll <= 0f || emojiScroll >= maxS ||
                abs(emojiVelocity) < dp(24f)) emojiVelocity = 0f
            emojiMemory.save(emojiScroll)
            emojiScrollActiveUntil = System.currentTimeMillis() + 900
            invalidate()
            if (emojiVelocity != 0f) handler.postDelayed(this, 16L)
        }
    }
    private val stripFlingRunnable = object : Runnable {
        override fun run() {
            if (stripVelocity == 0f) { stripFlinging = false; return }
            val area = suggestionArea()
            val widths = stripEntryWidths(stripEntries())
            val (next, vel) = stripFlingStep(stripScroll, stripVelocity,
                0.016f, widths, area.width())
            stripScroll = next; stripVelocity = vel
            stripFlinging = vel != 0f
            invalidate()
            if (stripFlinging) handler.postDelayed(this, 16L)
        }
    }
    private var emojiAnimTarget: Float? = null
    private val emojiAnimRunnable = object : Runnable {
        override fun run() {
            val target = emojiAnimTarget ?: return
            val diff = target - emojiScroll
            if (abs(diff) < dp(2f)) {
                emojiScroll = target; emojiAnimTarget = null
            } else {
                emojiScroll += diff * 0.28f
                handler.postDelayed(this, 16L)
            }
            emojiMemory.save(emojiScroll)
            emojiScrollActiveUntil = System.currentTimeMillis() + 900
            invalidate()
        }
    }
    private fun stopEmojiMotion() {
        emojiVelocity = 0f; emojiAnimTarget = null
        handler.removeCallbacks(emojiFlingRunnable)
        handler.removeCallbacks(emojiAnimRunnable)
    }
    private fun animateEmojiTo(target: Float) {
        stopEmojiMotion()
        emojiAnimTarget = target
        handler.post(emojiAnimRunnable)
    }
    private val longPressRunnable = Runnable { onLongPress() }
    private var stripLongAction: (() -> Unit)? = null
    private val stripLongRunnable = Runnable {
        stripLongAction?.invoke(); stripLongAction = null; longPressFired = true; buzz()
    }
    private var clipLongAction: (() -> Unit)? = null
    private val clipLongRunnable = Runnable {
        clipLongAction?.invoke(); clipLongAction = null; longPressFired = true; buzz()
    }
    private val repeatRunnable = object : Runnable {
        override fun run() {
            if (backspaceRepeating) {
                listener?.onKey(Layouts.BACK)
                repeatDelay = max(35L, (repeatDelay * 0.85f).toLong())
                handler.postDelayed(this, repeatDelay)
            } else if (editRepeatAction != null) {
                listener?.onEditAction(editRepeatAction!!)
                handler.postDelayed(this, 110L)
            }
        }
    }

    // Cached typefaces (1.1.11 perf): Typeface.create ran per
    // draw at 13 sites. Resolve once, reuse every frame.
    private val lightTypeface: Typeface by lazy {
        Typeface.create("sans-serif-light", Typeface.NORMAL) }
    private val boldTypeface: Typeface by lazy {
        Typeface.create("sans-serif", Typeface.BOLD) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = lightTypeface
    }
    // Separate paint ownership: strip measurement can also run during
    // touch hit-tests, so it must not mutate the live key or popup face.
    private val keyLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val stripTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val stripMeasurePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stripEmojiMeasurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT }
    private fun typographyFace(role: KeyboardFontRole): Typeface = when(role) {
        KeyboardFontRole.LIGHT -> lightTypeface
        KeyboardFontRole.REGULAR -> Typeface.SANS_SERIF
        KeyboardFontRole.BOLD -> boldTypeface
        KeyboardFontRole.SYSTEM_EMOJI -> Typeface.DEFAULT
    }
    private fun setKeyTypography() {
        keyLabelPaint.typeface = typographyFace(keyLabelFontRole(uiMode, style))
        keyLabelPaint.textAlign = Paint.Align.CENTER
    }

    // A single dedicated Android system-font paint is shared by glyph
    // probing and drawing. The main textPaint changes with styles/headers.
    private val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT
        textAlign = Paint.Align.CENTER
    }
    private val supportedEmojiCache = HashMap<String, Boolean>()
    private fun supportsEmoji(glyph: String): Boolean = supportedEmojiCache.getOrPut(glyph) {
        EmojiData.canShow(glyph, Build.VERSION.SDK_INT) {
            Build.VERSION.SDK_INT >= 23 && emojiPaint.hasGlyph(it)
        }
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val isPanel get() = page == Page.EMOJI || page == Page.CLIPBOARD || page == Page.EDIT || page == Page.VOICE || page == Page.UNICODE

    private fun alphaRows(): List<List<KeyDef>> {
        if (uiMode == KbUiMode.PC) return applyCommaChoice(Layouts.pcRows(language), commaChoice, language, uiMode, emailField)
        if (archaeologyActive) {
            val base = Archaeology.alpha(language, uiMode, multipleLanguages, emailField, archaeologyComma)
            val custom = if (language == KbLanguage.EN) customLetters?.apply(base) ?: base else base
            val scoped = if(emailAddressField) custom.dropLast(1)+listOf(emailAddressRow(custom.last())) else custom
            return replaceBottomEmojiKey(applyCommaChoice(scoped, commaChoice, language, uiMode, emailField), bottomEmojiKey, language.keyLabel)
        }
        // WP7 era: emoticon key on bottom row (non-flat layout),
        // no ENG slot, no mic. Other modes keep WP flat replica.
        val flat = isWpReplica() && !isWp7Era(uiMode)
        val nativeBase = Layouts.alphaFor(language, flat, emailField)
        val custom = if (language == KbLanguage.EN) customLetters?.apply(nativeBase) ?: nativeBase else nativeBase
        val scoped = if(emailAddressField)custom.dropLast(1)+listOf(emailAddressRow(custom.last())) else custom
        val base = replaceBottomEmojiKey(applyCommaChoice(scoped, commaChoice, language, uiMode, emailField), bottomEmojiKey, language.keyLabel)
        return if (effectiveNumberRow)
            listOf(Layouts.numberRowFor(language)) + base else base
    }

    private val rows: List<List<KeyDef>>
        get() = when (page) {
            Page.ALPHA -> alphaRows()
            Page.SYM -> if (archaeologyActive) Archaeology.symbols(language, uiMode, multipleLanguages, emailField, archaeologyComma, false)
                else if (isWpReplica()) Layouts.symbolsFlat else Layouts.symbols
            Page.SYM2 -> if (archaeologyActive) Archaeology.symbols(language, uiMode, multipleLanguages, emailField, archaeologyComma, true)
                else if (isWpReplica()) Layouts.symbols2Flat else Layouts.symbols2
            Page.NUMBER -> if(editorScope==EditorKeyboardScope.PHONE) Layouts.telephonePad else Layouts.numberPad
            else -> emptyList()
        }

    private fun panelBottomRow() = listOf(
        KeyDef("abc", Layouts.ABC, 1.5f),
        when {
            emailField -> Layouts.dotComKey
            isWpReplica() -> KeyDef(language.keyLabel, Layouts.ENG, 1.0f)
            else -> KeyDef("", Layouts.EMOJI, 1.0f)
        },
        KeyDef(",", ",", 0.75f, longPress = Layouts.commaLongPress(language)),
        KeyDef(language.displayName, Layouts.SPACE, 4.5f),
        KeyDef(".", ".", 0.75f, longPress = Layouts.periodLongPress(language)),
        KeyDef("", Layouts.ENTER, 1.5f)
    )

    // 8.1 uses measured normalized visual proportions; other classic eras
    // adapt their independently authored base heights within bounded width
    // ratios. The measured available view/one-hand width drives both drawing
    // and touch geometry. Respect user height/strip controls and landscape.
    private var measuredProfileWidthDp = 0f
    private var landscapeScaleFactor = 1f
    private fun landscapeProfile(): Boolean =
        resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    private fun baseRowDp(): Float {
        val base = if (archaeologyActive && !isPanel)
            Archaeology.referenceRowDp(uiMode, measuredProfileWidthDp, landscapeProfile(), keyHeightDp.toFloat())
        else keyHeightDp.toFloat()
        return Adjust.scaledRowDp(base, adjHeightPct) * landscapeScaleFactor
    }

    // Number row on: rows compress slightly instead of ballooning.
    // Letter rows 0.90x, slim number row 0.60x (total 4.20 vs 4.00).
    private fun letterRowH(): Float =
        dp(baseRowDp()) * modeRowScale(uiMode) *
            if (uiMode == KbUiMode.PC) 0.82f
            else if (effectiveNumberRow) (if (style == KbStyle.MODERN) .96f else .90f) else 1f
    private fun numRowH(): Float = dp(baseRowDp()) * 0.60f
    private fun nubRowH(): Float =
        if (page == Page.ALPHA) letterRowH() else dp(baseRowDp())
    private fun nubNumExtra(): Float =
        if (page == Page.ALPHA && effectiveNumberRow) numRowH() else 0f

    private fun rowHeight(index: Int): Float {
        val base = when {
            page == Page.ALPHA && uiMode == KbUiMode.PC && index < 2 ->
                numRowH()
            page == Page.ALPHA && effectiveNumberRow && index == 0 -> numRowH()
            page == Page.ALPHA -> letterRowH()
            else -> dp(baseRowDp())
        }
        if (page != Page.ALPHA) return base
        val rowId = if (uiMode == KbUiMode.PC) RowHeights.pcRowId(index) else RowHeights.alphaRowId(index, effectiveNumberRow)
        val pct = rowHeightPcts[rowId]
            ?: 100
        return base * RowHeights.clamp(pct) / 100f
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        landscapeScaleFactor = 1f
        val activeW = oneHandGeometry(w.toFloat(), oneHand).first
        measuredProfileWidthDp = (if (w10ReferenceActive) activeW * Archaeology.w10SizeFraction(w10ReferenceSize) else activeW) / density
        stripHeight = dp(if (archaeologyActive && !isPanel)
            Archaeology.referenceStripDp(uiMode, if (w10ReferenceActive) activeW / density else measuredProfileWidthDp, landscapeProfile(), adjStripDp.toFloat())
            else adjStripDp.toFloat())
        fun naturalKeyHeight(): Float = if (isPanel) {
            letterRowH() * 4f + if (effectiveNumberRow) numRowH() else 0f
        } else rows.indices.sumOf { rowHeight(it).toDouble() }.toFloat()
        val fixed = dp(6f) + dp(adjBottomDp.toFloat())
        val landscape = landscapeProfile()
        val available = resources.configuration.screenHeightDp.takeIf { it > 0 }
            ?.let { dp(it.toFloat()) } ?: resources.displayMetrics.heightPixels.toFloat()
        // Compact only the Windows 10 Mobile family in landscape, including
        // its picker panels. Preserve the user's relative key/row adjustments.
        landscapeScaleFactor = landscapeBoardScale(landscape && isW10Mobile(uiMode),
            available, stripHeight + naturalKeyHeight(), fixed)
        stripHeight *= landscapeScaleFactor
        val naturalH = stripHeight + naturalKeyHeight() + fixed
        // Keep natural local coordinates for both drawing and touch routing.
        // Settings wraps this view in a uniformly scaled KeyboardPreviewHost.
        setMeasuredDimension(w, kotlin.math.ceil(naturalH).toInt())
    }

    private var layoutCacheKey: String = ""
    private fun layoutKeys() {
        // Cached (1.1.11): key rects rebuilt every onDraw frame.
        // Rebuild only when a geometry input changes; signature
        // covers size, page, mode, style, adjustments, overrides.
        val sig = "$width|$height|$page|$uiMode|$style|$oneHand|" +
            "$effectiveNumberRow|$language|$editorScope|$keyHeightDp|" +
            "$archaeologyActive|$archaeologyComma|$commaChoice|$multipleLanguages|" +
            "$adjHeightPct|$adjGapDp|$adjGapExact|$w10ReferenceSize|$adjBottomDp|$adjStripDp|${landscapeProfile()}|" +
            "$adjSpaceWide|$nubSide|$stripHeight|" +
            "${keyOverrides.hashCode()}|${rowHeightPcts.hashCode()}|${customLetters?.encoded}|$bottomEmojiKey|$landscapeScaleFactor"
        if (sig == layoutCacheKey && keyRects.isNotEmpty()) return
        layoutCacheKey = sig
        val (cw0, ox0) = oneHandGeometry(width.toFloat(), oneHand)
        // Modern/Material floating card margin (simulated, no blur).
        val margin = if (oneHand == 0) dp(styleFloatMarginDp(style))
            else 0f
        val (gridW,gridX) = if (w10ReferenceActive)
            Archaeology.w10GridGeometry(cw0, ox0, w10ReferenceSize) else cw0 to ox0
        contentW = gridW - margin * 2; contentX = gridX + margin
        val strip = Archaeology.stripGeometry(contentW, contentX, cw0, ox0,
            w10ReferenceActive && w10ReferenceSize < 2)
        stripW = strip.first; stripX = strip.second
        val rects = ArrayList<KeyRect>()
        val layoutRows = rows
        val rowTops = ArrayList<Float>(layoutRows.size)
        if (isPanel) {
            val rowH = dp(baseRowDp()) * 0.92f
            addRow(rects, panelBottomRow(),
                height - dp(adjBottomDp.toFloat()) - rowH - dp(3f), rowH, grid = true)
        } else {
            var y = stripHeight + dp(3f)
            layoutRows.forEachIndexed { i, row ->
                rowTops.add(y)
                addRow(rects, row, y, rowHeight(i),
                    grid = page == Page.ALPHA || page == Page.SYM ||
                        page == Page.SYM2)
                y += rowHeight(i)
            }
        }
        // Split mode lays out per row in addRow (1.1.12); the
        // old whole-rect transform stretched center keys.
        keyRects = rects
        // Fixed anchor: small dot low-left at the z/x/comma junction
        // (or the asymmetric M/Delete junction on the right). Always here,
        // even while dragging — the cursor moves, the nub does not.
        val (cx, cy) = nubAnchor(nubSide, contentX, contentW,
            stripHeight + dp(3f), nubRowH(), nubNumExtra())
        if (isW10Mobile(uiMode) && !isPanel && page != Page.NUMBER && layoutRows.size >= 3) {
            // The right nub separates the last letter/symbol from Delete.
            // Use the actual rectangles and row boundary, not mirrored fractions
            // or face-height offsets. This also tracks one-hand and key resizing.
            val rowIndex = layoutRows.size - 2
            val rowStart = layoutRows.take(rowIndex).sumOf { it.size }
            val localIndex = nubJunctionIndex(layoutRows[rowIndex], nubSide)
            val leftKey = localIndex?.let { rects.getOrNull(rowStart + it)?.rect }
            val rightKey = localIndex?.let { rects.getOrNull(rowStart + it + 1)?.rect }
            val bottomRowTop = rowTops.getOrNull(rowIndex + 1)
            val anchor = if (leftKey != null && rightKey != null && bottomRowTop != null)
                nubRenderedAnchor(leftKey.right, rightKey.left, bottomRowTop)
            else Archaeology.nubBoundary(contentX, contentW, nubSide) to (bottomRowTop ?: cy)
            nubCx = anchor.first; nubCy = anchor.second
        } else { nubCx = cx; nubCy = cy }
    }

    /**
     * WP grid: rows live on 10 units (A row offset half a unit,
     * same key width as Q row). Per-key width overrides renormalize
     * inside the row's available units, so nothing overflows.
     * Per-key height override insets the key face inside its row.
     */
    private fun addRow(rects: ArrayList<KeyRect>, row: List<KeyDef>,
                       y: Float, rowH: Float, grid: Boolean = false) {
        val gapDp = max(adjGapDp.toFloat(), modeKeyGapDp(uiMode) - 1f)
        val classicGap = if (archaeologyActive && grid && !isPanel)
            (if (w10ReferenceActive) contentW / Archaeology.w10SizeFraction(w10ReferenceSize) else contentW) /
                GRID_UNITS * Archaeology.gapFraction(uiMode, landscapeProfile()) else 0f
        val gapX = if (adjGapExact) dp(adjGapDp.toFloat()) else max(dp(gapDp), classicGap)
        val earlyReference = archaeologyActive && grid && !isPanel && (isWp7Era(uiMode) || uiMode == KbUiMode.WP80)
        val gapY = if (adjGapExact) dp(adjGapDp + 1f)
            else if (earlyReference) gapX // 480px WP7.8 reference: 6px both axes
            else max(dp(gapDp + 1f), classicGap)
        fun wOf(def: KeyDef): Float = if (!adjSpaceWide) def.weight else when (def.code) {
            Layouts.SPACE -> def.weight + 1.6f
            ",", "." -> max(0.55f, def.weight - 0.25f)
            else -> def.weight
        }
        val weights = row.map { wOf(it) }
        val sum = weights.sum()
        val units: List<Float>
        var x: Float
        if (grid && uiMode == KbUiMode.WIN8_SPLIT) {
            // Thumb split: two anchored halves, uniform unit,
            // constant center gap, spacebar in both halves.
            units = renormalizedUnits(weights,
                row.map { keyOverrides[it.code]?.widthPct ?: 100 },
                gridAvailableUnits(sum))
            for (span in splitRowSpans(units, gridOffsetUnits(sum))) {
                val def = row[span.keyIndex]
                val kw = span.widthFrac * contentW
                val kx = contentX + span.leftFrac * contentW
                val hPct = keyOverrides[def.code]?.heightPct ?: 100
                val kh = rowH * KeyOverride.clampHeight(hPct) / 100f
                val top = y + (rowH - kh) / 2f
                rects.add(KeyRect(def, RectF(kx + gapX / 2,
                    top + gapY / 2, kx + kw - gapX / 2,
                    top + kh - gapY / 2)))
            }
        } else if (grid) {
            val unit = contentW / GRID_UNITS
            units = renormalizedUnits(weights,
                row.map { keyOverrides[it.code]?.widthPct ?: 100 },
                gridAvailableUnits(sum))
            x = contentX + gridOffsetUnits(sum) * unit
            for ((i, def) in row.withIndex()) {
                val kw = units[i] * unit
                val hPct = keyOverrides[def.code]?.heightPct ?: 100
                val kh = rowH * KeyOverride.clampHeight(hPct) / 100f
                val top = y + (rowH - kh) / 2f
                rects.add(KeyRect(def, RectF(x + gapX / 2, top + gapY / 2,
                    x + kw - gapX / 2, top + kh - gapY / 2)))
                x += kw
            }
        } else {
            val eff = renormalizedUnits(weights,
                row.map { keyOverrides[it.code]?.widthPct ?: 100 }, sum)
            x = contentX
            for ((i, def) in row.withIndex()) {
                val kw = contentW * eff[i] / sum
                val hPct = keyOverrides[def.code]?.heightPct ?: 100
                val kh = rowH * KeyOverride.clampHeight(hPct) / 100f
                val top = y + (rowH - kh) / 2f
                rects.add(KeyRect(def, RectF(x + gapX / 2, top + gapY / 2,
                    x + kw - gapX / 2, top + kh - gapY / 2)))
                x += kw
            }
        }
    }

    private fun isFunc(code: String) = code in setOf(Layouts.SHIFT, Layouts.BACK,
        Layouts.SYM, Layouts.SYM2, Layouts.ABC, Layouts.EMOJI, Layouts.BOTTOM_EMOJI_SLOT, Layouts.ENTER,
        Layouts.ENG) || code.startsWith("PC_")

    private fun displayLabel(def: KeyDef): String = when (def.code) {
        Layouts.SPACE -> if (page == Page.NUMBER) "space"
            else if (spaceCursorMode) "Cursor"
            else if (archaeologyActive && !isW10Mobile(uiMode)) "space"
            else (spaceLangLabel ?: "")
        Layouts.SHIFT, Layouts.BACK, Layouts.EMOJI, Layouts.ENTER -> ""
        else -> keyLabelCase(def.label, def.code, if (quickShift.active) ShiftMode.ONCE else shiftMode,
            language, uiMode)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        layoutKeys()
        val pal = palette()
        // Scroll fast path (1.1.12): a list-only dirty rect
        // redraws just the list. Full invalidate used to record
        // strip + toolbar + header + bottom keys every move.
        if (page == Page.CLIPBOARD && !toolbarMenuOpen) {
            val listRect = clipListRect()
            val dirty = canvas.clipBounds
            if (dirty.top >= listRect.top.toInt() &&
                dirty.bottom <= listRect.bottom.toInt() + 1 &&
                dirty.height() < height) {
                canvas.drawColor(pal.bg)
                drawClipboardPanel(canvas, pal)
                return
            }
        }
        canvas.drawColor(pal.bg)
        if (page == Page.EMOJI && pickerSearch.active) {
            drawEmojiSearch(canvas, pal)
            return
        }
        drawStrip(canvas, pal)
        when (page) {
            Page.EMOJI -> drawEmojiPanel(canvas, pal)
            Page.CLIPBOARD -> drawClipboardPanel(canvas, pal)
            Page.EDIT -> drawEditPanel(canvas, pal)
            Page.VOICE -> drawVoicePanel(canvas, pal)
            Page.UNICODE -> drawUnicodePanel(canvas, pal)
            else -> Unit
        }
        // Same independent transition duration, but keep painted key faces and
        // hit coordinates fixed even when a tap lands during a page change.
        drawKeys(canvas,pal)
        val fade = if(metroAnim && !archaeologyActive && !isPanel)
            pageFadeAlpha(System.currentTimeMillis()-pageChangedAtMs) else 0
        if(fade>0) {
            val styleBefore=paint.style
            paint.style=Paint.Style.FILL; paint.color=pal.bg; paint.alpha=fade
            canvas.drawRect(contentX,stripHeight,contentX+contentW,height.toFloat(),paint)
            paint.alpha=255; paint.style=styleBefore
            postInvalidateDelayed(16L)
        }
        drawSwipeTrail(canvas)
        if (toolbarMenuOpen) drawToolbarMenu(canvas, pal)
        if (nubShown && (page == Page.ALPHA || page == Page.SYM || page == Page.SYM2)) {
            // Contemporary W10M observation describes dimmed keys and compact arrows.
            if (nubDragging && isW10Mobile(uiMode)) {
                paint.color = Color.BLACK; paint.alpha = 112
                canvas.drawRect(contentX, stripHeight, contentX + contentW, height.toFloat(), paint)
                paint.alpha = 255
            }
            drawNub(canvas)
        }
        drawPopups(canvas, pal)
        if (oneHand != 0) drawOneHandSide(canvas, pal)
        if (floatingMoveInProgress) {
            // Accent outline marks the moving board; it disappears on release.
            strokePaint.color = effectiveAccent()
            strokePaint.strokeWidth = dp(2f)
            strokePaint.style = Paint.Style.STROKE
            canvas.drawRect(contentX + dp(1f), dp(1f),
                contentX + contentW - dp(1f), height - dp(1f), strokePaint)
        }
    }

    /** WP flat + WP theme = replica mode (Material style/theme opt out). */
    private fun isWpReplica(): Boolean =
        style == KbStyle.WP &&
            resolveTheme(theme, Build.VERSION.SDK_INT) != KbTheme.MATERIAL

    private var toolbarCache: List<Pair<String, RectF>> = emptyList()
    private var toolbarCacheKey: String = ""
    private fun toolbarButtons(): List<Pair<String, RectF>> {
        val key = "$stripX|$stripW|$stripHeight|$adjShowToolbar|" +
            "$circlesMode|$uiMode|$style|$density|$toolbarEmojiVisible|$toolbarMaster|$toolbarConfig|$unicodeEnabled|$toolbarCollapsed|$toolbarMenuLeft"
        if (key == toolbarCacheKey) return toolbarCache
        val buttons = computeToolbarButtons()
        toolbarCache = buttons; toolbarCacheKey = key
        return buttons
    }

    private fun computeToolbarButtons(): List<Pair<String, RectF>> {
        if (!toolbarMaster || !adjShowToolbar || stripW <= 0f) return emptyList()
        val kind = when {
            circlesMode -> ToolbarStripKind.CIRCLES
            isWpReplica() -> ToolbarStripKind.FLAT
            else -> ToolbarStripKind.MODERN
        }
        if (toolbarCollapsed) {
            val buttonWidth = minOf(stripW, dp(when (kind) {
                ToolbarStripKind.CIRCLES -> 36f; ToolbarStripKind.FLAT -> 32f; else -> 40f
            }))
            val x = if (toolbarMenuLeft) stripX else stripX + stripW - buttonWidth
            return listOf(TB_ELLIPSIS to RectF(x, 0f, x + buttonWidth, stripHeight))
        }
        // Flat previously had no overflow. When hiding Emoji, preserve explicit
        // access from the menu even in a field without an ALPHA Emoji slot.
        val layout = if (toolbarConfig.customized)
            ToolbarConfig.layout(stripW / density, kind, micInStrip(uiMode), toolbarConfig,
                availableToolbarActions().map { it.first }.toSet())
        else toolbarStripLayout(stripW / density, kind, micInStrip(uiMode),
            toolbarEmojiVisible, flatNeedsOverflow = !toolbarEmojiVisible)
        val bw = dp(layout.buttonDp)
        val startX = stripX + stripW - bw * layout.right.size
        val mic = if (layout.mic) listOf(TB_VOICE to RectF(stripX, 0f,
            stripX + bw, stripHeight)) else emptyList()
        return mic + layout.right.mapIndexed { i, action ->
            action to RectF(startX + i * bw, 0f, startX + (i + 1) * bw, stripHeight)
        }
    }

    private fun suggestionArea(): RectF {
        val buttons = toolbarButtons()
        val leftAction = buttons.firstOrNull { it.second.left == stripX &&
            (it.first == TB_VOICE || (toolbarCollapsed && toolbarMenuLeft)) }
        val left = leftAction?.second?.right ?: stripX
        val right = buttons.firstOrNull { it != leftAction }?.second?.left ?: (stripX + stripW)
        val margin = minOf(dp(2f), ((right - left) / 2f).coerceAtLeast(0f))
        val end = if (buttons.isEmpty()) right else right - margin
        return RectF(left + margin, 0f, maxOf(left + margin, end), stripHeight)
    }

    // Firmware asset bucket names establish that the original used display-specific
    // resources. This is our own responsive approximation, not those resources.
    private fun classicStripMetrics(): Archaeology.ClassicStripMetrics? =
        if (archaeologyActive && Archaeology.firmwareReference(uiMode) != null)
            Archaeology.classicStripMetrics(uiMode, stripW / density) else null

    /** Keep matching emoji near the front of the visible strip. */
    private fun stripEntries(): List<String> {
        val emoji = emojiSuggestions.filterNot { it in suggestions }.distinct()
        return if (suggestionArea().width() < dp(2f * (classicStripMetrics()?.minCellDp ?: 58f))) emoji + suggestions
            else suggestions.take(1) + emoji + suggestions.drop(1)
    }

    private var stripWidthsCache: List<Float> = emptyList()
    private var stripWidthsKey: List<String> = emptyList()
    private var stripWidthsDensity: Float = 0f
    private var stripWidthsArea: Float = 0f
    private var stripWidthsMetrics: Archaeology.ClassicStripMetrics? = null
    private fun stripEntryWidths(entries: List<String>): List<Float> {
        // Cached (1.1.11): measureText per entry ran every draw
        // and every strip touch. Same entries + density, reuse.
        val areaWidth = suggestionArea().width()
        val metrics = classicStripMetrics()
        if (entries == stripWidthsKey && density == stripWidthsDensity && areaWidth == stripWidthsArea && metrics == stripWidthsMetrics)
            return stripWidthsCache
        stripMeasurePaint.textSize = dp(metrics?.textDp ?: 16f)
        stripEmojiMeasurePaint.textSize = dp(((metrics?.textDp ?: 16f) / 16f) * 20f)
        val widths = entries.mapIndexed { index, word ->
            val minCell = dp(metrics?.minCellDp ?: 58f)
            val role = suggestionFontRole(index, word in emojiSuggestions && word !in suggestions)
            val measured = if (role == KeyboardFontRole.SYSTEM_EMOJI) stripEmojiMeasurePaint.measureText(word)
                else {
                    stripMeasurePaint.typeface = typographyFace(role)
                    stripMeasurePaint.measureText(word)
                }
            val natural = max(minCell, measured + dp(metrics?.paddingDp ?: 30f))
            if (index == 0 && entries.getOrNull(1)?.let { it in emojiSuggestions } == true)
                natural.coerceAtMost(max(minCell, areaWidth - minCell)) else natural
        }
        stripWidthsArea = areaWidth; stripWidthsMetrics = metrics
        stripWidthsKey = entries; stripWidthsDensity = density
        stripWidthsCache = widths
        return widths
    }

    private fun stripEntryAt(x: Float): String? {
        val area = suggestionArea()
        if (x < area.left || x >= area.right) return null
        val entries = stripEntries()
        val widths = stripEntryWidths(entries)
        var ex = area.left + centeredStripStart(
            area.width(), widths.sum(), stripScroll)
        for (i in entries.indices) {
            if (x >= ex && x < ex + widths[i]) return entries[i]
            ex += widths[i]
        }
        return null
    }

    private fun drawStrip(canvas: Canvas, pal: Palette) {
        paint.color = pal.strip
        canvas.drawRect(stripX, 0f, stripX + stripW, stripHeight, paint)
        if (style != KbStyle.WP && !circlesMode) {
            // Floating pill container matching the Modern card.
            val pill = RectF(stripX + dp(6f), dp(4f),
                stripX + stripW - dp(6f), stripHeight - dp(4f))
            paint.color = pal.func
            drawRoundRectCompat(canvas, pill, pill.height() / 2,
                pill.height() / 2, paint)
            strokePaint.color = pal.divider
            strokePaint.strokeWidth = dp(1f)
            strokePaint.style = Paint.Style.STROKE
            drawRoundRectCompat(canvas, pill, pill.height() / 2,
                pill.height() / 2, strokePaint)
        } else {
            paint.color = pal.divider
            canvas.drawRect(stripX, stripHeight - dp(1f),
                stripX + stripW, stripHeight, paint)
        }
        for ((action, rect) in toolbarButtons()) {
            if (pressedToolbar == action && !isWpReplica()) {
                paint.color = effectiveAccent(); canvas.drawRect(rect, paint)
            }
            val enabled = toolbarActionEnabled(action, pasteAvailable,
                hasSelection, passwordField, voiceEnabled)
            val panelActive = (action == TB_CLIPBOARD && page == Page.CLIPBOARD) ||
                (action == TB_EDIT && page == Page.EDIT) ||
                (action == TB_EMOJI && page == Page.EMOJI)
            val color = when {
                style != KbStyle.WP && !circlesMode &&
                    action == TB_VOICE && enabled -> Color.WHITE
                pressedToolbar == action && isWpReplica() -> effectiveAccent()
                pressedToolbar == action -> Color.WHITE
                !enabled -> pal.sub
                panelActive -> effectiveAccent()
                else -> pal.text
            }
            val cx = rect.centerX(); val cy = rect.centerY()
            val half = minOf(rect.width(), rect.height()) / 2f
            val ir = minOf(if (circlesMode) dp(8f)
                else if (isWpReplica()) dp(8.5f) else dp(11f), half * 0.68f)
            val micRadius = minOf(dp(15f), half * 0.88f)
            if (style != KbStyle.WP && !circlesMode &&
                action == TB_VOICE) {
                // Mic in accent circle, gradient when enabled.
                if (gradientAccent) {
                    val grad = android.graphics.LinearGradient(
                        cx - micRadius, cy, cx + micRadius, cy,
                        gradientPair.first, gradientPair.second,
                        android.graphics.Shader.TileMode.CLAMP)
                    paint.shader = grad
                    canvas.drawCircle(cx, cy, micRadius, paint)
                    paint.shader = null
                } else {
                    paint.color = effectiveAccent()
                    canvas.drawCircle(cx, cy, micRadius, paint)
                }
            }
            if (circlesMode) {
                // 8.1 circle outline, thin line, accent when active.
                strokePaint.color = if (panelActive ||
                    (action == TB_ELLIPSIS && toolbarMenuOpen))
                    effectiveAccent() else color
                strokePaint.strokeWidth = dp(1.4f)
                strokePaint.style = Paint.Style.STROKE
                canvas.drawCircle(cx, cy, minOf(dp(13.5f), half * 0.88f), strokePaint)
            }
            drawToolbarIcon(canvas, action, cx, cy, ir, color)
        }
        val area = suggestionArea()
        if (!isWpReplica()) {
            paint.color = pal.divider
            canvas.drawRect(area.left, dp(8f), area.left + dp(1f),
                stripHeight - dp(8f), paint)
        }

        if (page == Page.EMOJI) {
            drawEmojiSearchIcon(canvas, pal)
            return
        }
        if (autofillActive) return // provider chips overlay the strip
        val chipPreview = clipChipPreview
        if (chipPreview != null && (clipChipScreenshot || revertWord == null)) {
            drawClipChip(canvas, pal, area, chipPreview)
            return
        }
        val revert = revertWord
        if (revert != null) {
            val chip = RectF(area.left + dp(6f), dp(6f), area.right - dp(6f), stripHeight - dp(6f))
            paint.color = effectiveAccent(); canvas.drawRect(chip, paint)
            textPaint.color = Color.WHITE; textPaint.textSize = dp(15f)
            textPaint.typeface = Typeface.SANS_SERIF
            val cy = chip.centerY() - (textPaint.descent() + textPaint.ascent()) / 2
            canvas.drawText("Undo  $revert", chip.centerX(), cy, textPaint)
            textPaint.typeface = lightTypeface
            return
        }
        val screenshotHint = visibleScreenshotHint()
        if (screenshotHint != null) {
            drawClipChip(canvas, pal, area, screenshotHint)
            return
        }
        // Suggestions only, no keep slot. WP strip scrolls: swipe
        // left for more candidates, variable widths, first entry
        // bold (CRONCH entries in accent). Emoji entry rides at end.
        if (!suggestionsEnabled ||
            (suggestions.isEmpty() && emojiSuggestions.isEmpty())) return
        val entries = stripEntries()
        val widths = stripEntryWidths(entries)
        val totalW = widths.sum()
        stripScroll = stripScroll.coerceIn(0f, max(0f, totalW - area.width()))
        canvas.save(); canvas.clipRect(area)
        // Centered like WP flat, Modern too: group centered in
        // the zone between mic and icon cluster; overflow
        // scrolls with edge fade.
        var ex = area.left + centeredStripStart(
            area.width(), totalW, stripScroll)
        val metrics = classicStripMetrics()
        entries.forEachIndexed { i, word ->
            val w = widths[i]
            if (ex + w >= area.left && ex <= area.right) {
                val isEmoji = word in emojiSuggestions && word !in suggestions
                stripTextPaint.textSize = if (isEmoji) dp(((metrics?.textDp ?: 16f) / 16f) * 20f)
                    else dp(metrics?.textDp ?: 16f)
                stripTextPaint.color = when {
                    i == 0 && word.startsWith("CRONCH") -> effectiveAccent()
                    i == 0 && !isWpReplica() -> effectiveAccent()
                    i == 0 -> pal.text
                    word.startsWith("+") -> effectiveAccent()
                    else -> themedSuggestionColor(theme, effectiveAccent(), pal.sub)
                }
                stripTextPaint.typeface = typographyFace(suggestionFontRole(i,isEmoji))
                val cy = stripHeight / 2 -
                    (stripTextPaint.descent() + stripTextPaint.ascent()) / 2
                if (style != KbStyle.WP) {
                    // Modern/Material suggestion pills; first
                    // pill accent outline, rest tonal.
                    val pill = RectF(ex + dp(4f), dp(7f),
                        ex + w - dp(4f), stripHeight - dp(7f))
                    paint.color = pal.strip
                    drawRoundRectCompat(canvas, pill,
                        pill.height() / 2, pill.height() / 2, paint)
                    if (i == 0) {
                        strokePaint.color = effectiveAccent()
                        strokePaint.strokeWidth = dp(1.5f)
                        strokePaint.style = Paint.Style.STROKE
                        if (gradientAccent) strokePaint.shader = android.graphics.LinearGradient(
                            pill.left, 0f, pill.right, 0f, gradientPair.first,
                            gradientPair.second, android.graphics.Shader.TileMode.CLAMP)
                        drawRoundRectCompat(canvas, pill,
                            pill.height() / 2, pill.height() / 2,
                            strokePaint)
                        strokePaint.shader = null
                    }
                }
                if (gradientAccent && isWpReplica() && i == 0 && w > dp(8f)) {
                    paint.alpha = 255
                    paint.shader = android.graphics.LinearGradient(ex + dp(4f), 0f,
                        ex + w - dp(4f), 0f, gradientPair.first, gradientPair.second,
                        android.graphics.Shader.TileMode.CLAMP)
                    canvas.drawRect(ex + dp(4f), stripHeight - dp(5f),
                        ex + w - dp(4f), stripHeight - dp(2f), paint)
                    paint.shader = null
                }
                if (isEmoji) {
                    emojiPaint.textSize = dp(((metrics?.textDp ?: 16f) / 16f) * 20f)
                    emojiPaint.color = stripTextPaint.color
                    val maxGlyphWidth = (w - dp(10f)).coerceAtLeast(1f)
                    val measured = emojiPaint.measureText(word)
                    if (measured > maxGlyphWidth)
                        emojiPaint.textSize *= maxGlyphWidth / measured
                    val emojiCy = stripHeight / 2 - (emojiPaint.descent() + emojiPaint.ascent()) / 2
                    canvas.drawText(word, ex + w / 2, emojiCy, emojiPaint)
                } else canvas.drawText(ellipsizeToWidth(word,w-dp(10f)) { stripTextPaint.measureText(it) },
                    ex+w/2,cy,stripTextPaint)
                if (i > 0 && !isWpReplica()) {
                    paint.color = pal.divider
                    canvas.drawRect(ex, dp(9f), ex + dp(1f),
                        stripHeight - dp(9f), paint)
                }
            }
            ex += w
        }
        canvas.restore()
        // Edge fade + thin indicator when more suggestions are
        // off-screen either way (long entries swipe fully in).
        val maxScroll = stripMaxScroll(widths, area.width())
        if (maxScroll > 0f) {
            val fadeW = dp(26f)
            for (i in 0 until 6) {
                paint.color = pal.strip
                paint.alpha = (200 * (6 - i) / 6)
                if (stripScroll > 1f) {
                    val fx = area.left + fadeW * i / 6
                    canvas.drawRect(fx, 0f, fx + fadeW / 6, stripHeight, paint)
                }
                if (stripScroll < maxScroll - 1f) {
                    val fx = area.right - fadeW * (i + 1) / 6
                    canvas.drawRect(fx, 0f, fx + fadeW / 6, stripHeight, paint)
                }
            }
            paint.alpha = 255
            paint.color = effectiveAccent()
            val trackW = area.width() - dp(16f)
            val thumbW = max(dp(28f), trackW * area.width() / totalW)
            val thumbX = area.left + dp(8f) +
                (trackW - thumbW) * (stripScroll / maxScroll)
            if (gradientAccent) paint.shader = android.graphics.LinearGradient(
                thumbX, 0f, thumbX + thumbW, 0f, gradientPair.first, gradientPair.second,
                android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRect(thumbX, stripHeight - dp(3f),
                thumbX + thumbW, stripHeight - dp(1f), paint)
            paint.shader = null
        }
        textPaint.typeface = lightTypeface
    }

    /** Original thin-line toolbar icons (no copied assets). */
    private fun drawToolbarIcon(canvas: Canvas, action: String,
                                cx: Float, cy: Float, r: Float,
                                color: Int) {
        strokePaint.color = color; strokePaint.strokeWidth = dp(1.5f)
        strokePaint.style = Paint.Style.STROKE
        when (action) {
            TB_EMOJI -> drawSmileyIcon(canvas, cx, cy, r, color)
            TB_CLIPBOARD -> drawClipboardIcon(canvas, cx, cy, r, color, false)
            TB_PASTE -> drawClipboardIcon(canvas, cx, cy, r, color, true)
            TB_VOICE -> drawMicIcon(canvas, cx, cy, r, color)
            TB_EDIT -> drawEditIcon(canvas, cx, cy, r, color)
            TB_COPY -> {
                canvas.drawRect(cx - r * 0.7f, cy - r * 0.4f,
                    cx + r * 0.4f, cy + r * 0.8f, strokePaint)
                canvas.drawRect(cx - r * 0.3f, cy - r * 0.8f,
                    cx + r * 0.8f, cy + r * 0.4f, strokePaint)
            }
            TB_CUT -> {
                canvas.drawCircle(cx - r * 0.55f, cy + r * 0.6f,
                    r * 0.34f, strokePaint)
                canvas.drawCircle(cx + r * 0.55f, cy + r * 0.6f,
                    r * 0.34f, strokePaint)
                canvas.drawLine(cx - r * 0.4f, cy + r * 0.35f,
                    cx + r * 0.7f, cy - r * 0.8f, strokePaint)
                canvas.drawLine(cx + r * 0.4f, cy + r * 0.35f,
                    cx - r * 0.7f, cy - r * 0.8f, strokePaint)
            }
            TB_SELECT_ALL -> {
                canvas.drawRect(cx - r * 0.85f, cy - r * 0.6f,
                    cx + r * 0.85f, cy + r * 0.6f, strokePaint)
                canvas.drawLine(cx - r * 0.4f, cy, cx - r * 0.05f,
                    cy + r * 0.4f, strokePaint)
                canvas.drawLine(cx - r * 0.05f, cy + r * 0.4f,
                    cx + r * 0.55f, cy - r * 0.35f, strokePaint)
            }
            TB_GALLERY -> {
                canvas.drawRect(cx - r * 0.85f, cy - r * 0.7f,
                    cx + r * 0.85f, cy + r * 0.7f, strokePaint)
                canvas.drawCircle(cx - r * 0.4f, cy - r * 0.32f,
                    r * 0.16f, strokePaint)
                val path = android.graphics.Path()
                path.moveTo(cx - r * 0.85f, cy + r * 0.7f)
                path.lineTo(cx - r * 0.25f, cy - r * 0.05f)
                path.lineTo(cx + r * 0.15f, cy + r * 0.35f)
                path.lineTo(cx + r * 0.45f, cy + r * 0.05f)
                path.lineTo(cx + r * 0.85f, cy + r * 0.7f)
                canvas.drawPath(path, strokePaint)
            }
            TB_SETTINGS -> {
                canvas.drawCircle(cx, cy, r * 0.42f, strokePaint)
                for (i in 0 until 6) {
                    val a = Math.toRadians(i * 60.0)
                    canvas.drawLine(
                        cx + (Math.cos(a) * r * 0.62f).toFloat(),
                        cy + (Math.sin(a) * r * 0.62f).toFloat(),
                        cx + (Math.cos(a) * r * 0.95f).toFloat(),
                        cy + (Math.sin(a) * r * 0.95f).toFloat(),
                        strokePaint)
                }
            }
            TB_LANGUAGE -> {
                canvas.drawCircle(cx, cy, r * 0.85f, strokePaint)
                canvas.drawLine(cx - r * 0.85f, cy, cx + r * 0.85f,
                    cy, strokePaint)
                canvas.drawLine(cx, cy - r * 0.85f, cx,
                    cy + r * 0.85f, strokePaint)
            }
            TB_UNICODE -> {
                textPaint.color = color; textPaint.textSize = r * 1.7f
                textPaint.typeface = Typeface.SANS_SERIF
                canvas.drawText("Ω", cx,
                    cy - (textPaint.descent() + textPaint.ascent()) / 2,
                    textPaint)
            }
            TB_ELLIPSIS -> {
                paint.color = color
                for (i in -1..1)
                    canvas.drawCircle(cx + i * r * 0.62f, cy,
                        dp(1.7f), paint)
            }
        }
    }

    private fun availableToolbarActions() = ToolbarConfig.actions.filter {
        it.first != TB_UNICODE || unicodeEnabled
    }
    private val toolbarMenuItems: List<Pair<String, String>>
        get() {
            val all = availableToolbarActions().toMap()
            // The deliberate long-hold Tools menu keeps every available action
            // reachable, including hidden shortcuts and when the strip is disabled.
            val ids = if (fullToolsMenu) ToolbarConfig.ids else toolbarConfig.visible()
            return ids.mapNotNull { id -> all[id]?.let { id to it } }
                .ifEmpty { listOf(TB_SETTINGS to "Settings") }
        }

    private fun toolbarMenuRect(): RectF {
        val rows = ((toolbarMenuItems.size + 4) / 5).coerceAtLeast(1)
        val naturalBottom = stripHeight + dp(rows * 54f)
        val bottom = minOf(naturalBottom, (height - dp(adjBottomDp.toFloat())).coerceAtLeast(stripHeight))
        return RectF(stripX, stripHeight, stripX + stripW, bottom)
    }

    private fun toolbarMenuCell(i: Int): RectF {
        val r = toolbarMenuRect()
        val cw = r.width() / 5f
        val ch = r.height() / ((toolbarMenuItems.size + 4) / 5)
        val col = i % 5; val row = i / 5
        return RectF(r.left + col * cw, r.top + row * ch,
            r.left + (col + 1) * cw, r.top + (row + 1) * ch)
    }

    /** 8.1 app-bar expanded menu: circles + labels, slide-up. */
    private fun drawToolbarMenu(canvas: Canvas, pal: Palette) {
        val r = toolbarMenuRect()
        paint.color = pal.bg; paint.alpha = 245
        canvas.drawRect(r, paint); paint.alpha = 255
        paint.color = pal.divider
        canvas.drawRect(r.left, r.bottom - dp(1f), r.right, r.bottom, paint)
        toolbarMenuItems.forEachIndexed { i, (action, label) ->
            val cell = toolbarMenuCell(i)
            val enabled = toolbarActionEnabled(action, pasteAvailable,
                hasSelection, passwordField, voiceEnabled)
            val color = if (enabled) pal.text else pal.sub
            val cx = cell.centerX()
            val cy = cell.top + minOf(dp(24f), cell.height() * 0.43f)
            val radius = minOf(dp(15f), cell.height() * 0.28f, cell.width() * 0.40f)
            strokePaint.color = color; strokePaint.strokeWidth = dp(1.4f)
            strokePaint.style = Paint.Style.STROKE
            canvas.drawCircle(cx, cy, radius, strokePaint)
            drawToolbarIcon(canvas, action, cx, cy, minOf(dp(8.5f), radius * 0.60f), color)
            textPaint.color = color
            textPaint.textSize = minOf(dp(11f), cell.height() * 0.23f)
            textPaint.typeface = Typeface.SANS_SERIF
            val shownLabel = ellipsize(label, (cell.width() - dp(3f)).coerceAtLeast(1f))
            canvas.drawText(shownLabel, cx, cell.bottom -
                minOf(dp(7f), cell.height() * 0.13f), textPaint)
        }
        textPaint.typeface = lightTypeface
    }

    private fun clipChipRect(area: RectF): RectF =
        RectF(area.left + dp(6f), dp(6f), area.right - dp(6f), stripHeight - dp(6f))

    /** WP-clean fresh-copy chip: thin outline, accent icon, x to dismiss. */
    private fun drawClipChip(canvas: Canvas, pal: Palette, area: RectF,
                             preview: String) {
        val chip = clipChipRect(area)
        if (isWpReplica()) {
            strokePaint.color = pal.divider; strokePaint.strokeWidth = dp(1f)
            strokePaint.style = Paint.Style.STROKE
            canvas.drawRect(chip, strokePaint)
        } else {
            paint.color = pal.func
            drawRoundRectCompat(canvas, chip, dp(16f), dp(16f), paint)
        }
        val thumb = clipChipThumb?.takeIf {
            bitmapUsable(it.isRecycled, it.width, it.height) }
        var textLeft = chip.left + dp(38f)
        if (thumb != null) {
            val size = chip.height() - dp(8f)
            val dst = RectF(chip.left + dp(6f), chip.top + dp(4f),
                chip.left + dp(6f) + size, chip.bottom - dp(4f))
            canvas.drawBitmap(thumb, null, dst, paint)
            textLeft = dst.right + dp(8f)
        } else {
            drawClipboardIcon(canvas, chip.left + dp(20f), chip.centerY(),
                dp(9f), effectiveAccent(), true)
        }
        textPaint.color = pal.text; textPaint.textSize = dp(15f)
        textPaint.typeface = Typeface.SANS_SERIF
        textPaint.textAlign = Paint.Align.LEFT
        val cy = chip.centerY() - (textPaint.descent() + textPaint.ascent()) / 2
        val maxW = chip.right - dp(36f) - textLeft
        canvas.drawText(ellipsize(preview, maxW), textLeft, cy, textPaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = pal.sub; textPaint.textSize = dp(17f)
        canvas.drawText("×", chip.right - dp(18f), cy, textPaint)
        textPaint.typeface = lightTypeface
    }

    /** Canvas.drawRoundRect is API 21+; square corners before that. */
    private fun drawRoundRectCompat(canvas: Canvas, rect: RectF,
                                    rx: Float, ry: Float, paint: Paint) {
        if (Build.VERSION.SDK_INT >= 21) canvas.drawRoundRect(rect, rx, ry, paint)
        else canvas.drawRect(rect, paint)
    }

    private fun ellipsize(text: String, maxWidth: Float): String =
        // Binary search, O(log n) measures (1.1.10). The old
        // drop-one-char loop was O(n^2) measureText on the UI
        // thread per row per frame: the clipboard ANR suspect.
        ellipsizeToWidth(text, maxWidth) { textPaint.measureText(it) }

    private val earlyGlyphBounds = android.graphics.Rect()
    private fun drawKeys(canvas: Canvas, pal: Palette) {
        setKeyTypography()
        val earlyReference = archaeologyActive && !isPanel && (isWp7Era(uiMode) || uiMode == KbUiMode.WP80)
        val earlyLetterDp = if (earlyReference) {
            keyLabelPaint.textSize = dp(20f)
            keyLabelPaint.getTextBounds("e",0,1,earlyGlyphBounds)
            Archaeology.earlyVisualLabelDp(uiMode,contentW / GRID_UNITS,earlyGlyphBounds.height().toFloat())
        } else 20f
        // Shared horizontal shaders cover the visible board rather than
        // reducing the selected pair to one average hue at rest.
        fun restingShader(base: Int): android.graphics.Shader? {
            if (!gradientAccent || contentW <= 0f) return null
            val tint = gradientRestingPair(base, gradientPair, pal.text)
            return android.graphics.LinearGradient(contentX, 0f, contentX+contentW, 0f,
                tint.first, tint.second, android.graphics.Shader.TileMode.CLAMP)
        }
        val letterShader = restingShader(pal.key)
        val functionShader = restingShader(pal.func)
        for (kr in keyRects) {
            val def = kr.def
            val isPressed = kr == pressed
            val shiftActive = def.code == Layouts.SHIFT && shiftMode == ShiftMode.LOCK
            val shiftOnce = def.code == Layouts.SHIFT && shiftMode == ShiftMode.ONCE
            val enterPrimary = def.code == Layouts.ENTER && enterKind != EnterKind.RETURN
            val nativeAction = enterPrimary && nativeW10ActionFace(w10ReferenceActive,enterKind,enterActionLabel)
            paint.color = when {
                isPressed -> effectiveAccent()
                nativeAction -> Color.WHITE
                (spaceCursorMode || floatingMoveInProgress) && def.code == Layouts.SPACE -> effectiveAccent()
                shiftActive -> effectiveAccent()
                enterPrimary -> effectiveAccent()
                isFunc(def.code) -> pal.func
                else -> pal.key
            }
            // Metro key-press tilt/scale: pressed face insets a
            // touch (scale feel) when animations are on.
            val face = if (isPressed && metroAnim && !archaeologyActive) RectF(
                kr.rect.left + kr.rect.width() * 0.03f,
                kr.rect.top + kr.rect.height() * 0.04f,
                kr.rect.right - kr.rect.width() * 0.03f,
                kr.rect.bottom - kr.rect.height() * 0.04f)
            else kr.rect
            if (!nativeAction && gradientKeyFace(gradientAccent, isPressed, shiftActive,
                    (spaceCursorMode || floatingMoveInProgress) && def.code == Layouts.SPACE, enterPrimary)) {
                paint.shader = android.graphics.LinearGradient(
                    face.left, face.top, face.right, face.bottom,
                    gradientPair.first, gradientPair.second,
                    android.graphics.Shader.TileMode.CLAMP)
                drawStyledRect(canvas, face)
                paint.shader = null
            } else {
                paint.shader = if (nativeAction) null else if (isFunc(def.code)) functionShader else letterShader
                drawStyledRect(canvas, face)
                paint.shader = null
            }
            if (editorMode && def.code == selectedKeyCode) {
                strokePaint.color = effectiveAccent()
                strokePaint.strokeWidth = dp(2.5f)
                strokePaint.style = Paint.Style.STROKE
                canvas.drawRect(kr.rect.left + dp(1f), kr.rect.top + dp(1f),
                    kr.rect.right - dp(1f), kr.rect.bottom - dp(1f), strokePaint)
            }
            if (adjBorders) {
                strokePaint.color = pal.divider; strokePaint.strokeWidth = dp(1f)
                strokePaint.style = Paint.Style.STROKE
                val rad = dp(styleCornerRadiusDp(style))
                if (rad > 0f) drawRoundRectCompat(canvas, kr.rect, rad, rad, strokePaint)
                else canvas.drawRect(kr.rect, strokePaint)
            }
            val fg = if (nativeAction && !isPressed) Color.BLACK
                else if (isPressed || shiftActive || enterPrimary ||
                ((spaceCursorMode || floatingMoveInProgress) && def.code == Layouts.SPACE)) Color.WHITE
                else if (shiftOnce) effectiveAccent() else pal.text
            if (w10ReferenceActive && def.code == Layouts.SYM2) {
                drawFittedW10Icon(canvas, kr.rect, 24f, 24f, compactModifier = false) { drawMoreSymbolsIcon(canvas, kr.rect, fg) }
                continue
            }
            when (def.code) {
                Layouts.SHIFT -> drawFittedW10Icon(canvas, kr.rect, 20f, 28f) { drawShiftIcon(canvas, kr.rect, fg) }
                Layouts.BACK -> drawFittedW10Icon(canvas, kr.rect, 32f, 24f) { drawBackspaceIcon(canvas, kr.rect, fg) }
                Layouts.EMOJI -> drawFittedW10Icon(canvas, kr.rect, 28f, 28f, scaleWithSize = false) { drawSmileyIcon(canvas, kr.rect.centerX(),
                    kr.rect.centerY(), dp(12f), fg) }
                Layouts.ENTER -> drawFittedW10Icon(canvas, kr.rect, 31f, 33f, compactModifier = enterKind == EnterKind.RETURN) { drawEnterIcon(canvas, kr.rect, fg) }
                Layouts.BOTTOM_EMOJI_SLOT -> {
                    val r = minOf(dp(12f) * adjLabelPct / 100f *
                        (keyOverrides[def.code]?.labelPct ?: 100) / 100f,
                        minOf(kr.rect.width(), kr.rect.height()) * 0.36f)
                    val cx = kr.rect.centerX(); val cy = kr.rect.centerY()
                    when (bottomEmojiKey) {
                        BottomEmojiKey.CLIPBOARD -> drawToolbarIcon(canvas, TB_CLIPBOARD, cx, cy, r, fg)
                        BottomEmojiKey.EDIT -> drawToolbarIcon(canvas, TB_EDIT, cx, cy, r, fg)
                        BottomEmojiKey.EMOJI -> {
                            val scale = Archaeology.w10ModifierIconScale(w10ReferenceActive, false, w10ReferenceSize)
                            canvas.save()
                            canvas.scale(scale, scale, cx, cy)
                            drawSmileyIcon(canvas, cx, cy, r, fg)
                            canvas.restore()
                        }
                        else -> {
                            keyLabelPaint.color = fg
                            keyLabelPaint.textSize = minOf(dp(Adjust.scaledLabelDp(
                                if (bottomEmojiKey == BottomEmojiKey.LANGUAGE) 13f else 20f, adjLabelPct))
                                * (keyOverrides[def.code]?.labelPct ?: 100) / 100f,
                                kr.rect.height() * 0.65f)
                            val label = ellipsizeToWidth(def.label, kr.rect.width() - dp(4f)) { keyLabelPaint.measureText(it) }
                            canvas.drawText(label, cx, cy - (keyLabelPaint.descent() + keyLabelPaint.ascent()) / 2, keyLabelPaint)
                        }
                    }
                }
                else -> {
                    keyLabelPaint.color = fg
                    keyLabelPaint.textSize = dp(Adjust.scaledLabelDp(when {
                        def.code == Layouts.SPACE ->
                            spaceLabelTextDp(displayLabel(def),
                                kr.rect.width() / density)
                        w10ReferenceActive && def.code == "," -> 15f
                        def.label.length > 2 -> 15f
                        def.code.length == 1 && def.code[0].isLetterOrDigit() -> earlyLetterDp
                        else -> 19f
                    }, adjLabelPct)) *
                        (keyOverrides[def.code]?.labelPct ?: 100) / 100f
                    if (w10ReferenceActive || earlyReference) {
                        if (w10ReferenceActive) keyLabelPaint.textSize *= Archaeology.w10KeyScale(true, w10ReferenceSize)
                        val labelWidth = keyLabelPaint.measureText(displayLabel(def))
                        val textH = keyLabelPaint.descent() - keyLabelPaint.ascent()
                        // Label slider and per-key override still apply. In a very
                        // narrow/one-hand face fit safely instead of painting outside it.
                        val fit = Archaeology.w10LabelFit(labelWidth, textH,
                            kr.rect.width(), kr.rect.height(), dp(1f))
                        keyLabelPaint.textSize *= fit
                    }
                    val cy = kr.rect.centerY() - (keyLabelPaint.descent() + keyLabelPaint.ascent()) / 2
                    // Language name ellipsizes to the key (one-hand
                    // narrow spacebar) instead of overflowing.
                    val label = if (def.code == Layouts.SPACE)
                        ellipsizeToWidth(displayLabel(def), kr.rect.width() - dp(16f)) { keyLabelPaint.measureText(it) }
                    else displayLabel(def)
                    canvas.drawText(label, kr.rect.centerX(), cy, keyLabelPaint)
                    // Small = mark only when no language name is
                    // drawn (1.1.7: they collided at center).
                    if (def.code == Layouts.SPACE &&
                        spaceMarkVisible(label, spaceCursorMode,
                            isWpReplica() && (!archaeologyActive || isW10Mobile(uiMode)))) {
                        paint.color = pal.sub
                        if (w10ReferenceActive) {
                            // In the 2015 Edge captures the tiny two-stroke
                            // cue is near the TOP of the otherwise blank face.
                            paint.alpha = (Color.alpha(pal.sub) * 0.78f).toInt()
                            val mark = Archaeology.w10SpaceMark(contentW / GRID_UNITS,
                                kr.rect.width(), kr.rect.height())
                            val cx = kr.rect.centerX(); val cyMark = kr.rect.top + mark.centerY
                            for (direction in listOf(-1f, 1f)) {
                                val yy = cyMark + direction * mark.halfSpacing
                                canvas.drawRect(cx - mark.width / 2, yy - mark.stroke / 2,
                                    cx + mark.width / 2, yy + mark.stroke / 2, paint)
                            }
                            paint.color = pal.sub
                        } else {
                            canvas.drawRect(kr.rect.centerX() - dp(6f),
                                kr.rect.centerY() - dp(3f), kr.rect.centerX() + dp(6f),
                                kr.rect.centerY() - dp(1.5f), paint)
                            canvas.drawRect(kr.rect.centerX() - dp(6f),
                                kr.rect.centerY() + dp(1.5f), kr.rect.centerX() + dp(6f),
                                kr.rect.centerY() + dp(3f), paint)
                        }
                    }
                }
            }
        }
    }

    /** Preserve original vector paths; scale only W10 reference-size icons around
     * the face center. A narrow custom key never overflows neighboring faces. */
    private inline fun drawFittedW10Icon(canvas: Canvas, rect: RectF,
                                         widthDp: Float, heightDp: Float, scaleWithSize: Boolean = true,
                                         compactModifier: Boolean = true,
                                         draw: () -> Unit) {
        if (!w10ReferenceActive) { draw(); return }
        // Only glyphs scale; face rectangles, hit tests and cursor nub remain unchanged.
        val requestedScale = if (compactModifier)
            Archaeology.w10ModifierIconScale(true, scaleWithSize, w10ReferenceSize)
        else Archaeology.w10KeyScale(scaleWithSize, w10ReferenceSize)
        val scale = Archaeology.keyIconFit(requestedScale,
            rect.width(), rect.height(), dp(widthDp), dp(heightDp), dp(1f))
        if (scale <= 0f) return
        canvas.save()
        canvas.scale(scale, scale, rect.centerX(), rect.centerY())
        draw()
        canvas.restore()
    }

    private fun drawStyledRect(canvas: Canvas, rect: RectF) {
        val radius = dp(styleCornerRadiusDp(style))
        if (radius > 0f) drawRoundRectCompat(canvas, rect, radius, radius, paint)
        else canvas.drawRect(rect, paint)
    }

    /**
     * Cursor nub per Kyle's photo: a SMALL accent dot (blue default)
     * with a dark ring, FIXED at its anchor (low-left z/x/comma, or
     * low-right by the delete key). Dragging from it moves the text
     * cursor; the dot stays put and shows a pressed halo.
     */
    private fun historicalNubUnit(): Float =
        w10NubUnit(contentW / GRID_UNITS, nubRowH(), landscapeProfile())
    private fun drawNub(canvas: Canvas) {
        val r = dp(Adjust.nubRadiusDp(nubDragging, adjNubSizePct))
        val nubAlpha = Adjust.nubAlpha(adjNubOpacityPct)
        val historicalNub = isW10Mobile(uiMode)
        if (historicalNub) {
            val g = Archaeology.nubGeometry(historicalNubUnit(), adjNubSizePct)
            val pal = palette()
            paint.color = pal.bg; paint.alpha = nubAlpha
            canvas.drawCircle(nubCx, nubCy, g.outer, paint)
            paint.color = pal.key; paint.alpha = nubAlpha
            canvas.drawCircle(nubCx, nubCy, g.inner, paint)
            drawAccentNubCore(canvas, g.core, nubAlpha)
        } else {
        // Dark ring around the small accent dot, like the stock pics.
        paint.color = Color.BLACK
        paint.alpha = (nubAlpha * 0.65f).toInt()
        canvas.drawCircle(nubCx, nubCy, r + dp(3.5f), paint)
        strokePaint.color = Color.WHITE
        strokePaint.alpha = (nubAlpha * 0.35f).toInt()
        strokePaint.strokeWidth = dp(1f)
        strokePaint.style = Paint.Style.STROKE
        canvas.drawCircle(nubCx, nubCy, r + dp(3.5f), strokePaint)
        // Pressed state while dragging: accent halo ring. The dot
        // itself stays at the anchor.
        if (nubDragging) {
            strokePaint.color = effectiveAccent()
            strokePaint.alpha = nubAlpha
            strokePaint.strokeWidth = dp(2f)
            strokePaint.style = Paint.Style.STROKE
            canvas.drawCircle(nubCx, nubCy, r + dp(6f), strokePaint)
        }
        // Accent dot.
        drawAccentNubCore(canvas, r, nubAlpha)
        }
        paint.alpha = 255; strokePaint.alpha = 255
        // Directional nub arrows provide feedback, without painting an unrelated full-screen edge stripe.
        // Four arrows while engaged. Normal drag direction and edge repeat
        // both highlight the active arrow, independently of cursor movement.
        if (nubDragging) {
            val pitch = if (historicalNub) historicalNubUnit() else contentW / GRID_UNITS
            val d = dp(26f)
            val a = dp(6f)
            fun arrow(cx: Float, cy: Float, dx: Float, dy: Float,
                      dir: EdgeDir) {
                val hot = nubArrowDir == dir
                paint.color = if (hot) palette().text else effectiveAccent()
                val aa = if (hot) a * 1.5f else a
                if (historicalNub) {
                    val available = when(dir) {
                        EdgeDir.LEFT -> nubCx-contentX
                        EdgeDir.RIGHT -> contentX+contentW-nubCx
                        EdgeDir.UP -> nubCy-stripHeight
                        EdgeDir.DOWN -> height-dp(adjBottomDp.toFloat())-nubCy
                        else -> 0f
                    } - dp(2f)
                    val g = w10NubArrowStyle(pitch,available)
                    val tipX = nubCx + dx*g.tip; val tipY = nubCy + dy*g.tip
                    val baseX = tipX - dx*g.head; val baseY = tipY - dy*g.head
                    strokePaint.color = if (hot) effectiveAccent() else Color.WHITE
                    strokePaint.alpha = 255
                    strokePaint.strokeCap = Paint.Cap.SQUARE
                    strokePaint.style = Paint.Style.STROKE
                    // Reference: inactive white V-heads only; active direction has
                    // the accent stem beginning at the nub's center, not a floating shaft.
                    if (hot) {
                        strokePaint.strokeWidth = maxOf(dp(1.2f),g.shaftStroke)
                        canvas.drawLine(nubCx,nubCy,tipX,tipY,strokePaint)
                    }
                    strokePaint.strokeWidth = maxOf(dp(1f),g.headStroke)
                    canvas.drawPath(Path().apply {
                        moveTo(baseX-dy*g.head,baseY+dx*g.head)
                        lineTo(tipX,tipY)
                        lineTo(baseX+dy*g.head,baseY-dx*g.head)
                    },strokePaint)
                    return
                }
                val path = Path().apply {
                    moveTo(cx + dx * aa, cy + dy * aa)
                    lineTo(cx - dy * aa * 0.7f - dx * aa * 0.4f,
                        cy + dx * aa * 0.7f - dy * aa * 0.4f)
                    lineTo(cx + dy * aa * 0.7f - dx * aa * 0.4f,
                        cy - dx * aa * 0.7f - dy * aa * 0.4f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            arrow(nubCx - d, nubCy, -1f, 0f, EdgeDir.LEFT)
            arrow(nubCx + d, nubCy, 1f, 0f, EdgeDir.RIGHT)
            arrow(nubCx, nubCy - d, 0f, -1f, EdgeDir.UP)
            arrow(nubCx, nubCy + d, 0f, 1f, EdgeDir.DOWN)
        }
    }

    private fun drawAccentNubCore(canvas: Canvas, radius: Float, alpha: Int) {
        paint.color = effectiveAccent(); paint.alpha = alpha
        if (gradientAccent) paint.shader = android.graphics.LinearGradient(
            nubCx - radius, nubCy, nubCx + radius, nubCy,
            gradientPair.first, gradientPair.second, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawCircle(nubCx, nubCy, radius, paint)
        paint.shader = null
    }

    private fun drawOneHandSide(canvas: Canvas, pal: Palette) {
        val side = if (oneHand == 1)
            RectF(stripX + stripW, stripHeight, width.toFloat(), height.toFloat())
        else RectF(0f, stripHeight, stripX, height.toFloat())
        paint.color = pal.strip
        canvas.drawRect(side, paint)
        val cx = side.centerX(); val cy = side.centerY()
        strokePaint.color = effectiveAccent(); strokePaint.strokeWidth = dp(3f)
        strokePaint.style = Paint.Style.STROKE
        val dir = if (oneHand == 1) 1f else -1f
        canvas.drawPath(Path().apply {
            moveTo(cx - dir * dp(7f), cy - dp(14f))
            lineTo(cx + dir * dp(7f), cy)
            lineTo(cx - dir * dp(7f), cy + dp(14f))
        }, strokePaint)
    }

    private fun drawPopups(canvas: Canvas, pal: Palette) {
        setKeyTypography()
        val p = pressed
        if (adjPopupOn && p != null && alternates.isEmpty() && !spaceCursorMode &&
            !nubDragging && p.def.code.length == 1) {
            val ps = adjPopupPct / 100f
            val pw = max(p.rect.width() * 1.25f, dp(52f)) * ps; val ph = dp(56f) * ps
            var left = p.rect.centerX() - pw / 2
            left = min(max(left, contentX + dp(2f)), contentX + contentW - pw - dp(2f))
            val top = max(stripHeight + dp(2f), p.rect.top - ph - dp(6f))
            paint.color = effectiveAccent()
            canvas.drawRect(left, top, left + pw, top + ph, paint)
            keyLabelPaint.color = Color.WHITE; keyLabelPaint.textSize = dp(28f) * ps
            val cy = top + ph / 2 - (keyLabelPaint.descent() + keyLabelPaint.ascent()) / 2
            canvas.drawText(displayLabel(p.def), left + pw / 2, cy, keyLabelPaint)
        }
        if (alternates.isNotEmpty() && p != null) {
            val baseGeometry = explicitAlternateGeometry
            val segW = baseGeometry?.cellWidth ?: if (languageMenuOptions.isNotEmpty())
                min(dp(44f), (contentW - dp(4f)).coerceAtLeast(1f) / alternates.size)
                else dp(44f)
            val pw = segW * alternates.size; val ph = dp(54f)
            val left = baseGeometry?.left ?: min(max(p.rect.centerX() - pw/2, contentX+dp(2f)),
                max(contentX+dp(2f),contentX+contentW-pw-dp(2f)))
            val top = max(stripHeight + dp(2f), p.rect.top - ph - dp(6f))
            // Long-press row: light cells, selected cell full accent.
            paint.color = if (isWpReplica() || theme == KbTheme.LIGHT)
                0xFFF2F2F2.toInt() else pal.key
            canvas.drawRect(left, top, left + pw, top + ph, paint)
            keyLabelPaint.textSize = if (languageMenuOptions.isNotEmpty())
                min(dp(13f), segW * 0.35f) else dp(22f)
            alternates.forEachIndexed { i, alt ->
                if (i == alternateSel) {
                    paint.color = effectiveAccent()
                    canvas.drawRect(left + i * segW, top, left + (i + 1) * segW, top + ph, paint)
                    keyLabelPaint.color = Color.WHITE
                } else keyLabelPaint.color =
                    if (isWpReplica()) 0xFF1A1A1A.toInt() else pal.text
                val cy = top + ph / 2 - (keyLabelPaint.descent() + keyLabelPaint.ascent()) / 2
                canvas.drawText(alt, left + i * segW + segW / 2, cy, keyLabelPaint)
            }
            altPopupLeft = left; altSegW = segW
        }
    }

    // ---------- emoji panel ----------
    // One continuous vertical scroll through every section (WP
    // Anniversary order, ASCII/kaomoji last): sticky section
    // header, bottom bar jumps + highlights current section,
    // fling momentum, thin accent scrollbar with edge drag,
    // position remembered for the session. Only visible rows
    // draw; glyph filtering is cached per category, never
    // per frame.
    private fun emojiListFor(cat: Int): List<String> {
        emojiCache[cat]?.let { return it }
        val raw = if (cat == 0) recentEmojis else EmojiData.categories[cat - 1].emojis
        // ASCII emoticons are plain text; glyph filter would drop them.
        val filtered = if (cat > 0 && EmojiData.isAsciiCategory(cat - 1)) raw
            else raw.filter(::supportsEmoji)
        emojiCache[cat] = filtered
        return filtered
    }

    private fun emojiSections(): List<Pair<String, List<String>>> {
        emojiSectionsCache?.let { return it }
        val sections = listOf("Favorites" to emojiListFor(0)) +
            EmojiData.categories.mapIndexed { i, cat ->
                cat.label to emojiListFor(i + 1)
            }
        emojiSectionsCache = sections
        return sections
    }

    private fun emojiCols(section: Int): Int =
        if (section == emojiSections().lastIndex) 4 else 8

    private fun emojiScrollModel(): EmojiScrollModel {
        emojiModelCache?.let { return it }
        val sections = emojiSections()
        return EmojiScrollModel(
            sections.mapIndexed { i, (_, items) ->
                EmojiSectionSpec(items.size, emojiCols(i))
            },
            headerH = dp(28f), cellH = dp(54f)).also { emojiModelCache = it }
    }

    private fun emojiCellsWidth(grid: RectF) =
        EmojiGridGeometry.cellAreaWidth(grid.width(), dp(16f))

    private fun emojiBottomRowH() = dp(baseRowDp()) * 0.92f
    private fun emojiTabsRect(): RectF =
        if (isWpReplica()) {
            // Stock pics: category bar at the bottom, above abc row.
            val bottom = height - dp(adjBottomDp.toFloat()) - emojiBottomRowH() - dp(3f)
            RectF(contentX, bottom - dp(44f), contentX + contentW, bottom)
        } else RectF(contentX, stripHeight, contentX + contentW,
            stripHeight + dp(42f))
    // Emoji browsing keeps its original full grid. Search is a small,
    // contextual icon inside the existing toolbar, never a permanent row.
    private fun emojiSearchIconRect(): RectF {
        val area = suggestionArea()
        val w = minOf(dp(36f), area.width())
        return RectF(area.left, 0f, area.left + w, stripHeight)
    }
    private fun drawEmojiSearchIcon(canvas: Canvas, pal: Palette) {
        val rect = emojiSearchIconRect()
        val r = minOf(dp(7f), rect.width() * .23f, rect.height() * .23f)
        if (r <= 0f) return
        val cx = rect.centerX() - r*.15f; val cy = rect.centerY() - r*.15f
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = dp(1.5f)
        strokePaint.color = if (emojiSearchDown == "open") effectiveAccent() else pal.text
        canvas.drawCircle(cx,cy,r*.68f,strokePaint)
        canvas.drawLine(cx+r*.48f,cy+r*.48f,cx+r*1.15f,cy+r*1.15f,strokePaint)
    }

    private fun emojiGridRect(): RectF {
        val top = if (isWpReplica()) stripHeight else emojiTabsRect().bottom
        val bottom = if (isWpReplica()) emojiTabsRect().top
            else height - emojiBottomRowH() - dp(6f) - dp(adjBottomDp.toFloat())
        return RectF(contentX, top, contentX + contentW, maxOf(top + 1f,bottom))
    }

    private fun drawEmojiPanel(canvas: Canvas, pal: Palette) {
        val grid = emojiGridRect()
        val sections = emojiSections()
        val model = emojiScrollModel()
        emojiScroll = model.clampScroll(emojiScroll, grid.height())
        emojiMemory.save(emojiScroll)
        val current = model.sectionAt(emojiScroll)
        emojiCategory = current

        // Bottom/top category bar: tap jumps, current highlighted.
        val tabs = emojiTabsRect()
        if (isWpReplica()) {
            val cells = EmojiData.tabCount(true)
            val cellW = tabs.width() / cells
            for (i in 0 until cells) {
                val r = RectF(tabs.left + i * cellW + dp(1f), tabs.top + dp(1f),
                    tabs.left + (i + 1) * cellW - dp(1f), tabs.bottom - dp(1f))
                val selected = EmojiData.tabSection(i) == current
                paint.color = if (selected) effectiveAccent() else pal.func
                canvas.drawRect(r, paint)
                val fg = if (selected) Color.WHITE else pal.text
                when (i) {
                    cells - 1 -> drawBackspaceIcon(canvas, r, fg)
                    else -> drawCategoryIcon(canvas, i, r.centerX(),
                        r.centerY(), dp(9f), fg)
                }
            }
        } else {
            val tabW = tabs.width() / EmojiData.tabCount(false)
            for (i in sections.indices) {
                val r = RectF(tabs.left + i * tabW, tabs.top,
                    tabs.left + (i + 1) * tabW, tabs.bottom)
                if (i == current) {
                    paint.color = effectiveAccent()
                    canvas.drawRect(r.left, r.bottom - dp(3f), r.right, r.bottom, paint)
                }
                drawCategoryIcon(canvas, i, r.centerX(), r.centerY() - dp(2f), dp(10f),
                    if (i == current) effectiveAccent() else pal.sub)
            }
            paint.color = pal.divider
            canvas.drawRect(tabs.left, tabs.bottom, tabs.right, tabs.bottom + dp(1f), paint)
        }

        // Continuous sections; only visible rows draw.
        canvas.save(); canvas.clipRect(grid)
        paint.color = pal.bg; canvas.drawRect(grid, paint)
        for (sec in sections.indices) {
            val (label, items) = sections[sec]
            val secTop = grid.top + model.sectionTops[sec] - emojiScroll
            val secBottom = secTop + model.sectionHeights[sec]
            if (secBottom < grid.top || secTop > grid.bottom) continue
            // In-flow header (sticky copy drawn after).
            drawEmojiHeader(canvas, pal, label, secTop, grid)
            val cols = emojiCols(sec)
            val cellW = emojiCellsWidth(grid) / cols
            val cellH = model.cellH
            val ascii = sec == sections.lastIndex
            if (items.isEmpty()) {
                textPaint.color = pal.sub; textPaint.textSize = dp(15f)
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(
                    if (sec == 0) "No recent emojis yet."
                    else "No emojis your font can show.",
                    grid.left + dp(16f),
                    secTop + model.headerH + cellH / 2 -
                        (textPaint.descent() + textPaint.ascent()) / 2,
                    textPaint)
                textPaint.textAlign = Paint.Align.CENTER
                continue
            }
            for (row in model.visibleRows(sec, emojiScroll, grid.height())) {
                val cyTop = grid.top + model.sectionTops[sec] +
                    model.headerH + row * cellH - emojiScroll
                if (cyTop + cellH < grid.top || cyTop > grid.bottom) continue
                for (col in 0 until cols) {
                    val idx = row * cols + col
                    if (idx >= items.size) break
                    val emoji = items[idx]
                    val cx = grid.left + col * cellW + cellW / 2
                    if (isWpReplica()) {
                        paint.color = pal.key
                        canvas.drawRect(grid.left + col * cellW + dp(1f), cyTop + dp(1f),
                            grid.left + (col + 1) * cellW - dp(1f), cyTop + cellH - dp(1f), paint)
                    }
                    if (panelDownSection == sec && panelDownIndex == idx &&
                        !panelMoved) {
                        paint.color = effectiveAccent()
                        canvas.drawRect(grid.left + col * cellW + dp(2f), cyTop + dp(2f),
                            grid.left + (col + 1) * cellW - dp(2f), cyTop + cellH - dp(2f), paint)
                    }
                    emojiPaint.color = pal.text
                    val textFace = ascii || EmojiData.isAsciiFace(emoji)
                    emojiPaint.textSize = if (textFace) dp(16f) else dp(25f)
                    // Also fit ASCII faces saved to Favorites. Restrict the
                    // adjustment to visible rows; no per-frame catalog walks.
                    if (textFace) {
                        var size = dp(16f)
                        while (size > dp(9f) &&
                            emojiPaint.measureText(emoji) > cellW - dp(8f)) {
                            size -= dp(1f); emojiPaint.textSize = size
                        }
                    }
                    val cy = cyTop + cellH / 2 -
                        (emojiPaint.descent() + emojiPaint.ascent()) / 2
                    canvas.drawText(emoji, cx, cy, emojiPaint)
                }
            }
        }
        // Sticky header for the current section.
        drawEmojiHeader(canvas, pal, sections[current].first, grid.top, grid)
        canvas.restore()

        // Thin accent scrollbar; drag the right edge to fast-scroll.
        val maxS = model.maxScroll(grid.height())
        if (maxS > 0f) {
            val active = emojiThumbDragging ||
                System.currentTimeMillis() < emojiScrollActiveUntil
            val trackH = grid.height() - dp(8f)
            val thumbH = max(dp(36f),
                trackH * grid.height() / model.contentHeight)
            val thumbTop = grid.top + dp(4f) +
                (trackH - thumbH) * (emojiScroll / maxS)
            paint.color = effectiveAccent()
            paint.alpha = if (active) 220 else 110
            val w = if (emojiThumbDragging) dp(6f) else dp(3f)
            canvas.drawRect(grid.right - w - dp(2f), thumbTop,
                grid.right - dp(2f), thumbTop + thumbH, paint)
            paint.alpha = 255
        }
    }

    private data class SearchKey(val action: String, val label: String, val bounds: RectF)

    private fun openEmojiSearch() {
        stopEmojiMotion()
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(stripLongRunnable)
        pressed = null; pressedToolbar = null; panelDownItem = null
        toolbarMenuOpen = false
        pickerSearch.open(); emojiSearchResults = emptyList()
        updateEmojiSearchResults(); invalidate()
    }
    private fun closeEmojiSearch() {
        pickerSearch.close(); emojiSearchGeneration++
        emojiSearchWorker?.clear()
        emojiSearchLoading = false; emojiSearchResults = emptyList()
        emojiSearchDown = null; emojiSearchGesture = false; emojiSearchResultSwipe = false
    }
    private fun updateEmojiSearchResults() {
        val query = pickerSearch.query
        val generation = ++emojiSearchGeneration
        val worker = emojiSearchWorker ?: LatestPredictionWorker().also { emojiSearchWorker = it }
        emojiSearchResults = if (query.isBlank())
            recentEmojis.distinct().filter { EmojiData.isAsciiFace(it) || supportsEmoji(it) }.take(64)
            else emptyList()
        emojiSearchLoading = query.isNotBlank()
        // Prewarm the CLDR reverse index off the UI thread on entry.
        worker.submit {
            val raw = EmojiPickerSearch.search(if (query.isBlank()) "emoji" else query,
                limit = if (query.isBlank()) 1 else 512)
            handler.post {
                if (pickerSearch.active && generation == emojiSearchGeneration) {
                    emojiSearchResults = if (query.isBlank()) recentEmojis.distinct()
                        .filter { EmojiData.isAsciiFace(it) || supportsEmoji(it) }.take(64)
                        else raw.filter { EmojiData.isAsciiFace(it) || supportsEmoji(it) }
                    emojiSearchLoading = false
                    invalidate()
                }
            }
        }
        invalidate()
    }

    /** All dimensions derive from current safe board bounds; rendering and hit-testing
     * use the same rects. This keyboard never enters characters into the editor. */
    private data class SearchRows(val header: Float, val resultsBottom: Float)
    private fun emojiSearchRows(): SearchRows {
        val bottom = maxOf(1f, height.toFloat() - dp(adjBottomDp.toFloat()))
        val header = minOf(dp(42f), bottom * .15f)
        val end = header + (bottom - header) * .35f
        return SearchRows(header, end)
    }
    private fun emojiSearchKeys(): List<SearchKey> {
        val left = contentX
        val width = contentW.coerceAtLeast(1f)
        val bottom = maxOf(1f, height.toFloat() - dp(adjBottomDp.toFloat()))
        val (headerH,resultsBottom) = emojiSearchRows()
        val resultTop = headerH
        val rowHeight = (bottom - resultsBottom) / 4f
        val list = ArrayList<SearchKey>()
        fun key(action: String, label: String, x: Float, y: Float, w: Float, h: Float) {
            val gap = minOf(dp(1.5f), minOf(w,h) * .07f)
            list.add(SearchKey(action,label,RectF(x+gap,y+gap,x+w-gap,y+h-gap)))
        }
        val side = minOf(dp(48f), width*.18f)
        key("close","Back",left,0f,side,headerH)
        key("clear","×",left+width-side,0f,side,headerH)
        val cols = 6
        val rows = 2
        val cellH = (resultsBottom-resultTop)/rows
        val cellW = width/cols
        for ((slot,index) in pickerSearch.visible(cols*rows,emojiSearchResults.size).withIndex()) {
            key("result:${emojiSearchResults[index]}",emojiSearchResults[index],
                left+(slot%cols)*cellW,resultTop+(slot/cols)*cellH,cellW,cellH)
        }
        val rowsText = if (pickerSearch.symbols)
            listOf("1234567890","!@#&*()_<>",";:.-/\\?=^'")
            else listOf("qwertyuiop","asdfghjkl","zxcvbnm")
        rowsText.forEachIndexed { index,row ->
            val cell = width/10f
            val start = left+(width-cell*row.length)/2
            row.forEachIndexed { i,c ->
                key("input:$c",c.toString(),start+i*cell,resultsBottom+index*rowHeight,cell,rowHeight)
            }
        }
        val y = resultsBottom + 3*rowHeight
        key("symbols",if (pickerSearch.symbols) "abc" else "&123",left,y,width*.21f,rowHeight)
        key("input: ","space",left+width*.21f,y,width*.58f,rowHeight)
        key("backspace","⌫",left+width*.79f,y,width*.21f,rowHeight)
        return list
    }
    private fun drawEmojiSearch(canvas: Canvas,pal: Palette) {
        val keys = emojiSearchKeys()
        setKeyTypography()
        val header = keys.firstOrNull { it.action == "close" } ?: return
        val clear = keys.first { it.action == "clear" }
        paint.color = pal.func
        canvas.drawRect(header.bounds.right,header.bounds.top,clear.bounds.left,header.bounds.bottom,paint)
        textPaint.color = if (pickerSearch.query.isBlank()) pal.sub else pal.text
        textPaint.textSize = minOf(dp(16f),header.bounds.height()*.56f)
        textPaint.textAlign = Paint.Align.CENTER
        val queryLabel = pickerSearch.query.ifBlank { "Search emoji" }
        canvas.drawText(ellipsize(queryLabel,clear.bounds.left-header.bounds.right-dp(8f)),
            (header.bounds.right + clear.bounds.left)/2,header.bounds.centerY() -
                (textPaint.ascent()+textPaint.descent())/2,textPaint)
        // No permanent instruction, count, or paging row. Only show an
        // empty-state message when a nonempty query has no visible results.
        if (pickerSearch.query.isNotBlank() && emojiSearchResults.isEmpty()) {
            val (headerH,resultsBottom) = emojiSearchRows()
            textPaint.color = pal.sub; textPaint.textSize = minOf(dp(12f),(resultsBottom-headerH)*.35f)
            val status = if (emojiSearchLoading) "Searching…" else "No matches"
            canvas.drawText(status,contentX+contentW/2,(headerH+resultsBottom)/2 -
                (textPaint.ascent()+textPaint.descent())/2,textPaint)
        }
        for (cell in keys) {
            val isResult = cell.action.startsWith("result:")
            paint.color = if (cell.action == emojiSearchDown) effectiveAccent()
                else if (isResult || cell.action.startsWith("input:")) pal.key else pal.func
            val tinyControl = cell.action in setOf("close","clear")
            if (!tinyControl || cell.action == emojiSearchDown) canvas.drawRect(cell.bounds,paint)
            val center = cell.bounds.centerY()
            val p = if (isResult && !EmojiData.isAsciiFace(cell.label)) emojiPaint else keyLabelPaint
            p.color = if (cell.action == emojiSearchDown) Color.WHITE else pal.text
            p.textAlign = Paint.Align.CENTER
            p.textSize = minOf(dp(if (isResult) 24f else if (tinyControl) 15f else 16f),cell.bounds.height()*.57f)
            while (p.textSize > dp(8f) && p.measureText(cell.label) > cell.bounds.width()-dp(3f))
                p.textSize -= dp(1f)
            canvas.drawText(cell.label,cell.bounds.centerX(),center-(p.ascent()+p.descent())/2,p)
        }
    }
    private fun handleEmojiSearchTouch(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val hit = if (pickerSearch.active) emojiSearchKeys().firstOrNull {
            it.bounds.contains(event.x,event.y)
        }?.action else if (emojiSearchIconRect().contains(event.x,event.y)) "open" else null
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                emojiSearchGesture = true; emojiSearchDown = hit
                emojiSearchStartX = event.x; emojiSearchStartY = event.y
                emojiSearchMoved = false
                val band = emojiSearchRows()
                emojiSearchResultSwipe = pickerSearch.active &&
                    event.x >= contentX && event.x < contentX+contentW &&
                    event.y >= band.header && event.y < band.resultsBottom
                claimTouch(); invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (emojiSearchResultSwipe &&
                    (abs(event.x-emojiSearchStartX) > dp(8f) || abs(event.y-emojiSearchStartY) > dp(8f)))
                    emojiSearchMoved = true
                if (emojiSearchMoved || emojiSearchDown != hit) {
                    emojiSearchDown = null; invalidate()
                }
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                emojiSearchResultSwipe = false; emojiSearchMoved = true
                emojiSearchDown = null; invalidate()
            }
            MotionEvent.ACTION_UP -> {
                val direction = if (emojiSearchResultSwipe) emojiSearchSwipeDirection(
                    event.x-emojiSearchStartX,event.y-emojiSearchStartY,dp(24f)) else 0
                val picked = emojiSearchDown?.takeIf { !emojiSearchMoved && direction == 0 && it == hit }
                emojiSearchGesture = false; emojiSearchDown = null; emojiSearchResultSwipe = false
                releaseTouch()
                when {
                    direction != 0 -> pickerSearch.page(direction,12,emojiSearchResults.size)
                    picked == "open" -> openEmojiSearch()
                    picked == "close" -> closeEmojiSearch()
                    picked == "clear" -> { pickerSearch.clear(); updateEmojiSearchResults() }
                    picked == "backspace" -> { pickerSearch.backspace(); updateEmojiSearchResults() }
                    picked == "symbols" -> pickerSearch.toggleSymbols()
                    picked?.startsWith("input:") == true -> {
                        pickerSearch.input(picked.removePrefix("input:")); updateEmojiSearchResults()
                    }
                    picked?.startsWith("result:") == true -> picked.removePrefix("result:")
                        .takeIf { it in emojiSearchResults }?.let {
                            listener?.onEmoji(it)
                            if (pickerSearch.active && pickerSearch.query.isBlank()) updateEmojiSearchResults()
                        }
                }
                if (picked != null) buzz()
                invalidate()
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_OUTSIDE -> {
                emojiSearchGesture = false; emojiSearchDown = null; emojiSearchResultSwipe = false
                releaseTouch(); invalidate()
            }
        }
        return true
    }

    private fun drawEmojiHeader(canvas: Canvas, pal: Palette,
                                label: String, top: Float, grid: RectF) {
        paint.color = pal.bg
        canvas.drawRect(grid.left, top, grid.right, top + dp(28f), paint)
        textPaint.color = effectiveAccent()
        textPaint.textSize = dp(13f)
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.typeface = boldTypeface
        val cy = top + dp(14f) -
            (textPaint.descent() + textPaint.ascent()) / 2
        canvas.drawText(label.uppercase(), grid.left + dp(16f), cy, textPaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface =
            lightTypeface
    }

    // ---------- voice panel (Whisper on-device) ----------
    private fun voicePanelRect(): RectF {
        val bottomH = dp(baseRowDp()) * 0.92f
        return RectF(contentX, stripHeight, contentX + contentW,
            height - dp(adjBottomDp.toFloat()) - bottomH - dp(3f))
    }
    private fun voiceButtons(): List<Pair<String, RectF>> {
        val r = voicePanelRect()
        val bw = r.width() / 3f
        val labels = when (voiceState) {
            VoicePanelState.RECORDING -> listOf("Cancel", "Stop", "Close")
            VoicePanelState.TRANSCRIBING -> listOf("Cancel", "", "Close")
            VoicePanelState.PREPARING -> listOf("Cancel", "", "Close")
            VoicePanelState.ERROR -> listOf("Settings", "Retry", "Close")
            VoicePanelState.IDLE -> listOf("Cancel", "Record", "Close")
        }
        return labels.mapIndexed { i, label ->
            label to RectF(r.left + i * bw, r.bottom - dp(44f),
                r.left + (i + 1) * bw, r.bottom)
        }.filter { it.first.isNotEmpty() }
    }

    // ---------- Unicode symbol panel ----------
    private fun unicodePanelRect(): RectF {
        val bottomH = dp(baseRowDp()) * 0.92f
        return RectF(contentX, stripHeight, contentX + contentW,
            height - dp(adjBottomDp.toFloat()) - bottomH - dp(3f))
    }
    private fun unicodeItems(): List<UnicodeSymbol> {
        val cats = listOf("Recent") +
            UnicodeSymbols.categories.map { it.first }
        val name = cats[unicodeCat.coerceIn(0, cats.lastIndex)]
        val items = if (name == "Recent")
            unicodeRecents.map { g ->
                UnicodeSymbols.all.firstOrNull { it.glyph == g }
                    ?: UnicodeSymbol(g, "recent symbol", "Recent")
            }
        else UnicodeSymbols.categories
            .first { it.first == name }.second
        // Glyph filter where the platform supports it (API 23+).
        return if (Build.VERSION.SDK_INT >= 23) {
            val p = Paint()
            items.filter { p.hasGlyph(it.glyph) }
        } else items
    }
    private fun drawUnicodePanel(canvas: Canvas, pal: Palette) {
        val r = unicodePanelRect()
        paint.color = pal.bg; canvas.drawRect(r, paint)
        val cats = listOf("Recent") +
            UnicodeSymbols.categories.map { it.first }
        val tabW = r.width() / cats.size
        cats.forEachIndexed { i, name ->
            val cx = r.left + tabW * (i + 0.5f)
            textPaint.textSize = dp(11f)
            textPaint.color = if (i == unicodeCat)
                effectiveAccent() else pal.sub
            textPaint.typeface = Typeface.create("sans-serif",
                if (i == unicodeCat) Typeface.BOLD else Typeface.NORMAL)
            canvas.drawText(ellipsize(name, tabW - dp(4f)), cx,
                r.top + dp(22f), textPaint)
            if (i == unicodeCat) {
                paint.color = effectiveAccent()
                canvas.drawRect(r.left + tabW * i + dp(6f),
                    r.top + dp(28f), r.left + tabW * (i + 1) - dp(6f),
                    r.top + dp(30f), paint)
            }
        }
        val gridTop = r.top + dp(34f)
        val cols = 8
        val cellW = r.width() / cols
        val cellH = dp(46f)
        val items = unicodeItems()
        val maxScroll = max(0f,
            ((items.size + cols - 1) / cols) * cellH -
                (r.bottom - gridTop))
        unicodeScroll = unicodeScroll.coerceIn(0f, maxScroll)
        canvas.save(); canvas.clipRect(r.left, gridTop, r.right, r.bottom)
        textPaint.typeface = Typeface.SANS_SERIF
        items.forEachIndexed { i, sym ->
            val cx = r.left + cellW * (i % cols + 0.5f)
            val cy = gridTop + cellH * (i / cols + 0.5f) - unicodeScroll
            if (cy < gridTop - cellH || cy > r.bottom + cellH)
                return@forEachIndexed
            textPaint.color = pal.text
            textPaint.textSize = if (sym.glyph.length > 1)
                dp(16f) else dp(21f)
            canvas.drawText(sym.glyph, cx,
                cy - (textPaint.descent() + textPaint.ascent()) / 2,
                textPaint)
        }
        if (items.isEmpty()) {
            textPaint.color = pal.sub; textPaint.textSize = dp(14f)
            canvas.drawText("No symbols here yet.", r.centerX(),
                gridTop + dp(40f), textPaint)
        }
        canvas.restore()
        textPaint.typeface = lightTypeface
    }
    private fun handleUnicodeDown(x: Float, y: Float) {
        val r = unicodePanelRect()
        val cats = listOf("Recent") +
            UnicodeSymbols.categories.map { it.first }
        if (y < r.top + dp(34f)) {
            val idx = ((x - r.left) / (r.width() / cats.size)).toInt()
                .coerceIn(0, cats.lastIndex)
            unicodeCat = idx; unicodeScroll = 0f; buzz()
            invalidate(); return
        }
        unicodeDownY = y; unicodeLastY = y; unicodeMoved = false
        val cols = 8
        val cellW = r.width() / cols; val cellH = dp(46f)
        val col = ((x - r.left) / cellW).toInt().coerceIn(0, cols - 1)
        val row = ((y - (r.top + dp(34f)) + unicodeScroll) / cellH)
            .toInt()
        val items = unicodeItems()
        val idx = row * cols + col
        panelDownItem = if (idx in items.indices && row >= 0)
            items[idx].glyph else null
    }

    private fun drawVoicePanel(canvas: Canvas, pal: Palette) {
        val r = voicePanelRect()
        paint.color = pal.bg; canvas.drawRect(r, paint)
        val cx = r.centerX()
        val status = when (voiceState) {
            VoicePanelState.IDLE -> "Tap Record and speak."
            VoicePanelState.PREPARING ->
                voiceMessage.ifBlank { "Preparing voice model…" }
            VoicePanelState.RECORDING ->
                if (voicePartial.isNotBlank()) voicePartial
                else "Listening… %d:%02d".format(
                    voiceElapsedSec / 60, voiceElapsedSec % 60)
            VoicePanelState.TRANSCRIBING -> "Transcribing on this phone…"
            VoicePanelState.ERROR -> voiceMessage.ifBlank { "Voice did not work." }
        }
        textPaint.textSize = dp(16f)
        val maxChars = maxOf(12,
            ((r.width() - dp(48f)) / (dp(16f) * 0.52f)).toInt())
        var lines = wrapPanelText(status, maxChars)
        // Band layout (1.1.5): status / mic+ring pad / meter /
        // privacy / buttons, allocated so no bounds intersect at
        // any panel height or font scale. Mic shrinks instead of
        // overlapping; meter is contained, never a full-width line.
        val layout = voicePanelLayout(r.height() / density, 44f,
            statusLines = minOf(2, maxOf(1, lines.size)),
            fontScale = resources.configuration.fontScale)
        if (lines.size > layout.maxStatusLines) {
            lines = lines.take(layout.maxStatusLines).toMutableList()
            lines[lines.lastIndex] =
                ellipsize(lines.last(), r.width() - dp(48f))
        }
        // Status band.
        textPaint.color = pal.text
        lines.forEachIndexed { i, line ->
            val baseline = r.top + dp(layout.statusTop +
                layout.statusLineH * (i + 0.78f))
            canvas.drawText(line, cx, baseline, textPaint)
        }
        // Mic circle + amplitude pulse rings (recording only).
        val micCy = r.top + dp(layout.micCenterY)
        val micR = dp(layout.micRadius)
        val recording = voiceState == VoicePanelState.RECORDING
        if (recording) {
            for (ring in 0..1) {
                val phase = (voiceAnimPhase + ring * 0.5f) % 1f
                val alpha = voicePulseAlpha(voiceSmoother.current, phase)
                if (alpha > 0) {
                    strokePaint.color = effectiveAccent()
                    strokePaint.alpha = alpha
                    strokePaint.strokeWidth = dp(2.5f)
                    strokePaint.style = Paint.Style.STROKE
                    canvas.drawCircle(cx, micCy,
                        dp(voicePulseRadius(layout.micRadius,
                            layout.ringPad, voiceSmoother.current, phase)),
                        strokePaint)
                }
            }
            strokePaint.alpha = 255
        }
        paint.color = if (recording) effectiveAccent() else pal.func
        paint.alpha = if (voiceState == VoicePanelState.TRANSCRIBING ||
            voiceState == VoicePanelState.PREPARING) 150 else 255
        canvas.drawCircle(cx, micCy, micR, paint)
        paint.alpha = 255
        drawMicIcon(canvas, cx, micCy, micR * 0.55f, Color.WHITE)
        // Meter band: scrolling waveform bars while recording,
        // moving dots while transcribing/preparing, static empty
        // when idle/error. Contained width, centered.
        val meterTop = r.top + dp(layout.meterTop)
        val meterH = dp(layout.meterBottom - layout.meterTop)
        val meterCy = meterTop + meterH / 2f
        when (voiceState) {
            VoicePanelState.RECORDING -> {
                val totalW = minOf(dp(176f), r.width() - dp(64f))
                val slot = totalW / voiceDisplayed.size
                val barW = maxOf(dp(2f), slot * 0.62f)
                var bx = cx - totalW / 2f
                paint.color = effectiveAccent()
                for (level in voiceDisplayed) {
                    val h = maxOf(dp(3f),
                        voiceBarFraction(level) * meterH)
                    canvas.drawRect(bx, meterCy - h / 2f,
                        bx + barW, meterCy + h / 2f, paint)
                    bx += slot
                }
            }
            VoicePanelState.TRANSCRIBING,
            VoicePanelState.PREPARING -> {
                paint.color = effectiveAccent()
                for (i in 0..2) {
                    val wave = kotlin.math.sin(
                        (voiceAnimPhase * 6.283f - i * 1.1f).toDouble()
                    ).toFloat()
                    val rad = dp(3.5f) + dp(1.8f) * (0.5f + 0.5f * wave)
                    paint.alpha = (140 + 90 * (0.5f + 0.5f * wave)).toInt()
                    canvas.drawCircle(cx + dp((i - 1) * 20f), meterCy,
                        rad, paint)
                }
                paint.alpha = 255
            }
            else -> Unit // idle/error: static, no stray meter marks
        }
        // Privacy line, only when the band exists.
        if (layout.privacyH > 0f) {
            textPaint.color = pal.sub; textPaint.textSize = dp(12f)
            val privacy = if (Edition.MODERN)
                "Whisper runs on this phone. Audio is not saved."
            else "Android voice recognition."
            canvas.drawText(ellipsize(privacy, r.width() - dp(32f)), cx,
                r.top + dp(layout.privacyBottom) - dp(3f), textPaint)
        }
        for ((label, rect) in voiceButtons()) {
            if (pressedPanelBtn == "VOICE:$label") {
                paint.color = effectiveAccent(); canvas.drawRect(rect, paint)
            }
            textPaint.color = if (pressedPanelBtn == "VOICE:$label")
                Color.WHITE else pal.text
            textPaint.textSize = dp(16f)
            val by = rect.centerY() -
                (textPaint.descent() + textPaint.ascent()) / 2
            canvas.drawText(label, rect.centerX(), by, textPaint)
        }
    }

    private fun handleVoiceDown(x: Float, y: Float) {
        val btn = voiceButtons().firstOrNull { it.second.contains(x, y) }
        if (btn != null) {
            pressedPanelBtn = "VOICE:" + btn.first
            listener?.onVoicePanel(btn.first.uppercase())
            buzz(); invalidate(); return
        }
        // Tap the mic circle toggles record/stop.
        val r = voicePanelRect()
        val cx = r.centerX()
        val layout = voicePanelLayout(r.height() / density, 44f, 1,
            resources.configuration.fontScale)
        val cy = r.top + dp(layout.micCenterY)
        val tapR = maxOf(dp(44f), dp(layout.micRadius + layout.ringPad))
        val dx = x - cx; val dy = y - cy
        if (dx * dx + dy * dy <= tapR * tapR) {
            if (voiceState == VoicePanelState.PREPARING ||
                voiceState == VoicePanelState.TRANSCRIBING) return
            listener?.onVoicePanel(
                if (voiceState == VoicePanelState.RECORDING) "STOP" else "RECORD")
            buzz()
        }
        invalidate()
    }

    // ---------- clipboard panel ----------
    private sealed class ClipRow {
        data class Header(val text: String) : ClipRow()
        data class Item(val entry: ClipEntry, val isCurrent: Boolean,
                        val display: String) : ClipRow() {
            // Ellipsized text cached per width (1.1.12): binary-
            // search measureText ran per visible row per frame.
            var shown: List<String>? = null
            var shownKey: String = ""
        }
        data class Image(val item: ClipImageItem) : ClipRow()
        data class Grid(val items: List<ClipImageItem>) : ClipRow()
    }

    private fun clipRows(): List<ClipRow> {
        updateClipGeometryCache()
        clipRowsCache?.let { return it }
        val rows = ArrayList<ClipRow>()
        val cur = currentClip?.takeIf { it.isNotBlank() && clipboardEntries.none { e -> e.text == it } }
        val pinned = clipboardEntries.filter { it.pinned }
        val history = clipboardEntries.filter { !it.pinned }
        val images = clipImages.filter { clipboardImageBelongs(clipboardTab, it.mime) }
        val sections = clipboardSections(clipboardTab, cur != null,
            pinned.isNotEmpty(), history.isNotEmpty(), images.isNotEmpty())
        val confirmation = clipboardConfirmation
        // Keep necessary destructive-action confirmation, not redundant
        // instructions on every visit to the clipboard.
        when (confirmation) {
            ClipboardConfirmation.ClearText -> rows.add(ClipRow.Header("Clear unpinned text? Pinned stays."))
            ClipboardConfirmation.ClearPhotos -> rows.add(ClipRow.Header("Clear all saved photos?"))
            ClipboardConfirmation.ClearGifs -> rows.add(ClipRow.Header("Clear all saved GIFs?"))
            is ClipboardConfirmation.DeletePhoto -> rows.add(ClipRow.Header(if (clipboardTab == ClipboardTab.GIFS) "Delete this saved GIF?" else "Delete this saved photo?"))
            null -> Unit
        }
        for (section in sections) {
            when (section) {
                ClipboardSection.CURRENT -> if (cur != null) {
                    rows.add(ClipRow.Header("Current clipboard"))
                    rows.add(ClipRow.Item(ClipEntry(cur, false, 0L), true, clipDisplayText(cur)))
                }
                ClipboardSection.PINNED -> {
                    rows.add(ClipRow.Header("Pinned"))
                    pinned.forEach { rows.add(ClipRow.Item(it, false, clipDisplayText(it.text))) }
                }
                ClipboardSection.HISTORY -> {
                    if (pinned.isNotEmpty() || cur != null) rows.add(ClipRow.Header("History"))
                    history.forEach { rows.add(ClipRow.Item(it, false, clipDisplayText(it.text))) }
                }
                ClipboardSection.PHOTOS -> if (clipPhotoGrid)
                    images.chunked(clipPhotoGeometry().columns).forEach { rows.add(ClipRow.Grid(it)) }
                else images.forEach { rows.add(ClipRow.Image(it)) }
            }
        }
        clipRowsCache = rows
        return rows
    }

    private fun clipLayout(): ClipScrollLayout {
        updateClipGeometryCache()
        clipLayoutCache?.let { return it }
        val layout = ClipScrollLayout(
            clipRows().map { clipRowHeight(it) })
        clipLayoutCache = layout
        return layout
    }

    private fun clipPhotoGeometry() = ClipboardPhotoGrid(contentW, density)
    private fun clipHeaderGeometry() =
        clipboardHeaderGeometry(contentW, density, clipboardTab, clipboardConfirmation,
            (height - stripHeight - dp(baseRowDp())*.92f - dp(adjBottomDp.toFloat()) - dp(6f)).coerceAtLeast(0f),
            showGifs = Edition.MODERN)
    private fun clipHeaderRect(): RectF =
        RectF(contentX, stripHeight, contentX + contentW, stripHeight + clipHeaderGeometry().height)
    private fun clipListRect(): RectF {
        val top = clipHeaderRect().bottom
        return RectF(contentX, top, contentX + contentW,
            clipboardListBottom(height.toFloat(), top, dp(baseRowDp()), dp(adjBottomDp.toFloat()), density))
    }
    private fun clipHeaderButtons(): List<Pair<ClipboardControl, RectF>> =
        clipHeaderGeometry().controls.map { (control, r) ->
            control to RectF(contentX+r.left, stripHeight+r.top, contentX+r.right, stripHeight+r.bottom)
        }
    private fun clipControlEnabled(control: ClipboardControl): Boolean = when(control) {
        ClipboardControl.CLEAR -> if (clipboardTab == ClipboardTab.TEXT) clipboardEntries.any { !it.pinned }
            else clipImages.any { clipboardImageBelongs(clipboardTab, it.mime) }
        ClipboardControl.CONFIRM -> clipboardConfirmation?.validFor(clipboardTab) == true
        ClipboardControl.GALLERY -> !passwordField
        else -> true
    }
    // Scratch rects reused every frame (no per-row allocation).
    private val clipRowRect = RectF()
    private val clipThumbRect = RectF()
    private val clipDstRect = RectF()
    private fun clipRowHeight(row: ClipRow): Float = when (row) {
        is ClipRow.Header -> dp(24f)
        is ClipRow.Image -> dp(68f)
        is ClipRow.Grid -> clipPhotoGeometry().rowHeight
        is ClipRow.Item -> dp(48f)
    }

    private fun drawClipboardPanel(canvas: Canvas, pal: Palette) {
        val drawT0 = System.nanoTime()
        drawClipboardPanelInner(canvas, pal)
        val ms = (System.nanoTime() - drawT0) / 1_000_000L
        val now = System.currentTimeMillis()
        // First draw after open always logs; slow frames throttled
        // so diagnostics never become the jank. Counts only.
        if (clipFirstDrawPending ||
            (ms >= 24L && now - clipLastDrawLogMs >= 2_000L)) {
            clipFirstDrawPending = false
            clipLastDrawLogMs = now
            listener?.onDiag("[CLIPBOARD] panel draw ms=" + ms +
                " rows=" + (clipRowsCache?.size ?: 0) +
                " entries=" + clipboardEntries.size +
                " images=" + clipImages.size +
                " thumbs=" + clipImages.count { it.thumb != null })
        }
    }

    private fun drawClipboardPanelInner(canvas: Canvas, pal: Palette) {
        for ((control, rect) in clipHeaderButtons()) {
            val selected = (control == ClipboardControl.TEXT && clipboardTab == ClipboardTab.TEXT) ||
                (control == ClipboardControl.PHOTOS && clipboardTab == ClipboardTab.PHOTOS) ||
                (control == ClipboardControl.GIFS && clipboardTab == ClipboardTab.GIFS)
            val enabled = clipControlEnabled(control)
            val down = pressedPanelBtn == "CLIP_" + control.name
            if (down && enabled) {
                paint.color = effectiveAccent(); canvas.drawRect(rect, paint)
            }
            val color = when {
                down && enabled -> Color.WHITE
                !enabled -> pal.sub
                selected -> effectiveAccent()
                else -> pal.text
            }
            textPaint.color = color; textPaint.textSize = dp(14f)
            val label = when(control) {
                ClipboardControl.TEXT -> "Text"
                ClipboardControl.PHOTOS -> "Photos"
                ClipboardControl.GIFS -> "GIFs"
                ClipboardControl.GALLERY -> if (clipboardTab == ClipboardTab.GIFS) "Browse" else "Gallery"
                ClipboardControl.CLEAR -> "Clear"
                ClipboardControl.CANCEL -> "Cancel"
                ClipboardControl.CONFIRM -> if (clipboardConfirmation is ClipboardConfirmation.DeletePhoto)
                    "Delete" else "Confirm"
            }
            if (control == ClipboardControl.GALLERY) {
                drawImageIcon(canvas, rect.centerX(), rect.top+dp(15f), dp(10f), color)
                textPaint.textSize = dp(11f); textPaint.color = color
                canvas.drawText(ellipsize(label,rect.width()-dp(4f)), rect.centerX(),
                    rect.bottom-dp(7f), textPaint)
            } else {
                val cy = rect.centerY() - (textPaint.descent()+textPaint.ascent())/2
                canvas.drawText(ellipsize(label,rect.width()-dp(4f)), rect.centerX(),cy,textPaint)
            }
            if (selected) {
                paint.color = effectiveAccent()
                canvas.drawRect(rect.left, rect.bottom-dp(2f), rect.right, rect.bottom,paint)
            }
        }
        val header = clipHeaderRect()
        paint.color = pal.divider
        canvas.drawRect(header.left, header.bottom, header.right, header.bottom + dp(1f), paint)
        val listRect = clipListRect()
        val rows = clipRows()
        if (rows.isEmpty()) {
            textPaint.color = pal.sub; textPaint.textSize = dp(15f)
            canvas.drawText(when (clipboardTab) {
                ClipboardTab.TEXT -> "No copied text yet."
                ClipboardTab.PHOTOS -> "No saved photos yet."
                ClipboardTab.GIFS -> "No saved GIFs yet."
            }, listRect.centerX(),
                listRect.centerY() - dp(10f), textPaint)
            textPaint.textSize = dp(13f)
            canvas.drawText(if (clipHistoryEnabled)
                when (clipboardTab) {
                    ClipboardTab.TEXT -> "Copy text in any app."
                    ClipboardTab.PHOTOS -> "Use Gallery or copy an image."
                    ClipboardTab.GIFS -> "Browse local GIFs or copy a GIF."
                }
                else "Clipboard history is off.",
                listRect.centerX(), listRect.centerY() + dp(14f), textPaint)
            return
        }
        // Visible rows only (1.1.12): cached offsets, no walk
        // over all rows, no per-frame height sum.
        val layout = clipLayout()
        clipScroll = layout.clampScroll(clipScroll, listRect.height())
        canvas.save(); canvas.clipRect(listRect)
        for (i in layout.visibleRange(clipScroll, listRect.height())) {
            val row = rows[i]
            val rh = layout.heights[i]
            val y = listRect.top - clipScroll + layout.tops[i]
            when (row) {
                is ClipRow.Header -> {
                    textPaint.color = effectiveAccent(); textPaint.textSize = dp(12f)
                    textPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(ellipsize(row.text, listRect.width()-dp(24f)), listRect.left + dp(12f),
                        y + rh - dp(7f), textPaint)
                    textPaint.textAlign = Paint.Align.CENTER
                }
                is ClipRow.Item -> {
                    val r = clipRowRect.apply { set(
                        listRect.left + dp(8f), y + dp(3f),
                        listRect.right - dp(8f), y + rh - dp(3f)) }
                    paint.color = if (panelDownItem == row.entry.text && !panelMoved)
                        effectiveAccent() else pal.key
                    drawStyledRect(canvas, r)
                    if (row.entry.pinned) {
                        paint.color = effectiveAccent()
                        canvas.drawRect(r.left, r.top, r.left + dp(4f), r.bottom, paint)
                    }
                    textPaint.color = pal.text; textPaint.textSize = dp(14f)
                    textPaint.textAlign = Paint.Align.LEFT
                    val textW = (r.width() - dp(if (row.isCurrent) 24f else 64f)).coerceAtLeast(1f)
                    val shownKey = "$textW|$uiMode|$density"
                    if (row.shown == null || row.shownKey != shownKey) {
                        row.shown = clipboardPreviewLines(row.display, textW) { textPaint.measureText(it) }
                        row.shownKey = shownKey
                    }
                    val lines = row.shown.orEmpty()
                    val lineH = dp(16f)
                    val cy = r.centerY() - (textPaint.descent() + textPaint.ascent()) / 2 -
                        (lines.size-1)*lineH/2f
                    lines.forEachIndexed { index, line ->
                        canvas.drawText(line, r.left+dp(12f), cy+index*lineH,textPaint)
                    }
                    textPaint.textAlign = Paint.Align.CENTER
                    if (!row.isCurrent) drawDeleteX(canvas, r, pal)
                }
                is ClipRow.Image -> {
                    val r = clipRowRect.apply { set(
                        listRect.left + dp(8f), y + dp(3f),
                        listRect.right - dp(8f), y + rh - dp(3f)) }
                    paint.color = if (panelDownItem == "img:" + row.item.id && !panelMoved)
                        effectiveAccent() else pal.key
                    drawStyledRect(canvas, r)
                    val thumbRect = clipThumbRect.apply { set(
                        r.left + dp(6f), r.top + dp(6f),
                        r.left + dp(64f), r.bottom - dp(6f)) }
                    drawClipThumbnail(canvas, row.item, thumbRect, pal)
                    textPaint.color = pal.text; textPaint.textSize = dp(15f)
                    textPaint.textAlign = Paint.Align.LEFT
                    val cy = r.centerY() - (textPaint.descent() + textPaint.ascent()) / 2
                    canvas.drawText(row.item.label, thumbRect.right + dp(14f), cy, textPaint)
                    textPaint.textAlign = Paint.Align.CENTER
                    drawDeleteX(canvas, r, pal)
                }
                is ClipRow.Grid -> {
                    val grid = clipPhotoGeometry()
                    row.items.forEachIndexed { col, item ->
                        val tile = grid.tile(col)
                        val r = clipRowRect.apply { set(listRect.left+tile.left,y+tile.top,
                            listRect.left+tile.right,y+tile.bottom) }
                        paint.color = if (panelDownItem == "img:"+item.id && !panelMoved)
                            effectiveAccent() else pal.key
                        drawStyledRect(canvas,r)
                        val thumb = clipThumbRect.apply { set(r.left+dp(2f),r.top+dp(2f),r.right-dp(2f),r.bottom-dp(2f)) }
                        drawClipThumbnail(canvas,item,thumb,pal)
                        if (item.mime.equals("image/gif", true)) {
                            paint.color = Color.BLACK
                            canvas.drawRect(r.left+dp(3f),r.bottom-dp(18f),r.left+dp(32f),r.bottom-dp(3f),paint)
                            textPaint.color = Color.WHITE; textPaint.textSize = dp(10f)
                            canvas.drawText("GIF", r.left+dp(17.5f),r.bottom-dp(7f),textPaint)
                        }
                    }
                }
            }
        }
        // Thin scrollbar thumb when the list overflows, like
        // the emoji panel. Position only; rows keep their taps.
        val maxS = layout.maxScroll(listRect.height())
        if (maxS > 0f) {
            val trackH = listRect.height() - dp(8f)
            val thumbH = max(dp(28f),
                trackH * listRect.height() / layout.totalHeight)
            val thumbTop = listRect.top + dp(4f) +
                (trackH - thumbH) * (clipScroll / maxS)
            paint.color = effectiveAccent(); paint.alpha = 170
            canvas.drawRect(listRect.right - dp(4f), thumbTop,
                listRect.right - dp(1f), thumbTop + thumbH, paint)
            paint.alpha = 255
        }
        canvas.restore()
    }

    private fun drawClipThumbnail(canvas: Canvas, item: ClipImageItem, rect: RectF, pal: Palette) {
        val bmp = item.thumb?.takeIf { bitmapUsable(it.isRecycled,it.width,it.height) }
        if (bmp != null && rect.width() > 0f && rect.height() > 0f) {
            val scale = max(rect.width()/bmp.width, rect.height()/bmp.height)
            val dw=bmp.width*scale; val dh=bmp.height*scale
            val dst=clipDstRect.apply { set(rect.centerX()-dw/2,rect.centerY()-dh/2,
                rect.centerX()+dw/2,rect.centerY()+dh/2) }
            canvas.save(); canvas.clipRect(rect)
            canvas.drawBitmap(bmp,null,dst,bitmapPaint); canvas.restore()
        } else {
            paint.color=pal.func; canvas.drawRect(rect,paint)
            drawImageIcon(canvas,rect.centerX(),rect.centerY(),minOf(dp(14f),rect.width()*.3f),pal.sub)
        }
    }

    private fun drawDeleteX(canvas: Canvas, r: RectF, pal: Palette) {
        strokePaint.color = pal.sub; strokePaint.strokeWidth = dp(2f)
        strokePaint.style = Paint.Style.STROKE
        val dx = r.right - dp(22f); val dy = r.centerY(); val s = dp(6f)
        canvas.drawLine(dx - s, dy - s, dx + s, dy + s, strokePaint)
        canvas.drawLine(dx - s, dy + s, dx + s, dy - s, strokePaint)
    }

    private fun drawImageIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        iconStroke(color)
        canvas.drawRect(cx - r, cy - r * 0.8f, cx + r, cy + r * 0.8f, strokePaint)
        paint.color = color
        canvas.drawCircle(cx - r * 0.45f, cy - r * 0.35f, dp(2.5f), paint)
        val path = Path().apply {
            moveTo(cx - r, cy + r * 0.8f)
            lineTo(cx - r * 0.2f, cy - r * 0.1f)
            lineTo(cx + r * 0.35f, cy + r * 0.45f)
            lineTo(cx + r * 0.65f, cy + r * 0.1f)
            lineTo(cx + r, cy + r * 0.8f)
        }
        canvas.drawPath(path, strokePaint)
    }

    // ---------- text edit panel ----------
    private fun editButtons(): List<Pair<String, String>> = listOf(
        "←" to "LEFT", "→" to "RIGHT", "↑" to "UP", "↓" to "DOWN",
        "Home" to "HOME", "End" to "END", "Word ←" to "WORD_LEFT", "Word →" to "WORD_RIGHT",
        "Select all" to "SELECT_ALL", "Copy" to "COPY", "Cut" to "CUT", "Paste" to "PASTE",
        "Undo" to "UNDO", "Redo" to "REDO", "Globe" to "GLOBE", "One hand" to "ONE_HAND"
    )
    private fun editGridRect(): RectF {
        val bottomH = dp(keyHeightDp.toFloat()) * 0.92f
        return RectF(contentX, stripHeight, contentX + contentW, height - bottomH - dp(6f))
    }

    private fun drawEditPanel(canvas: Canvas, pal: Palette) {
        val grid = editGridRect(); val cols = 4; val btns = editButtons()
        val rowsN = (btns.size + cols - 1) / cols
        val cellW = grid.width() / cols; val cellH = grid.height() / rowsN
        btns.forEachIndexed { i, (label, action) ->
            val col = i % cols; val row = i / cols
            val r = RectF(grid.left + col * cellW + dp(3f), grid.top + row * cellH + dp(3f),
                grid.left + (col + 1) * cellW - dp(3f), grid.top + (row + 1) * cellH - dp(3f))
            val enabled = when (action) {
                "COPY", "CUT" -> !passwordField
                "PASTE" -> pasteAvailable
                else -> true
            }
            paint.color = if (pressedPanelBtn == action && enabled) effectiveAccent() else pal.key
            drawStyledRect(canvas, r)
            if (action == "GLOBE") {
                drawGlobeIcon(canvas, r.centerX(), r.centerY() - dp(8f), dp(11f),
                    if (pressedPanelBtn == action) Color.WHITE else pal.text)
                textPaint.color = if (pressedPanelBtn == action) Color.WHITE else pal.sub
                textPaint.textSize = dp(11f)
                canvas.drawText("Switch", r.centerX(), r.bottom - dp(8f), textPaint)
            } else {
                textPaint.color = when {
                    pressedPanelBtn == action && enabled -> Color.WHITE
                    !enabled -> pal.sub
                    else -> pal.text
                }
                textPaint.textSize = if (label.length <= 2) dp(22f) else dp(15f)
                val cy = r.centerY() - (textPaint.descent() + textPaint.ascent()) / 2
                canvas.drawText(label, r.centerX(), cy, textPaint)
            }
        }
    }

    // ---------- monochrome line icons ----------
    private fun iconStroke(color: Int, widthDp: Float = 2f) {
        strokePaint.color = color
        // WP reference icons are thin line style in flat mode.
        strokePaint.strokeWidth = dp(if (isWpReplica()) widthDp * 0.75f else widthDp)
        strokePaint.style = Paint.Style.STROKE
    }

    /** W10 Mobile first symbol page: independent circled right chevron. */
    private fun drawMoreSymbolsIcon(canvas: Canvas, rect: RectF, color: Int) {
        val cx = rect.centerX(); val cy = rect.centerY()
        strokePaint.color = color
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = dp(1.5f)
        canvas.drawCircle(cx, cy, dp(9f), strokePaint)
        canvas.drawLine(cx-dp(2f),cy-dp(4f),cx+dp(2f),cy,strokePaint)
        canvas.drawLine(cx+dp(2f),cy,cx-dp(2f),cy+dp(4f),strokePaint)
    }

    private fun drawShiftIcon(canvas: Canvas, rect: RectF, color: Int) {
        // WP stock pics: thin, narrow shift arrow. Flat mode goes
        // slimmer and lighter-stroked than Material.
        val cx = rect.centerX(); val cy = rect.centerY()
        val flat = isWpReplica()
        val w = dp(if (flat) 8.5f else 11f); val h = dp(if (flat) 11f else 13f)
        val stem = dp(if (flat) 3.2f else 5f)
        val shoulder = dp(if (flat) 1f else 2f)
        val path = Path().apply {
            moveTo(cx, cy - h); lineTo(cx + w, cy - shoulder)
            lineTo(cx + stem, cy - shoulder); lineTo(cx + stem, cy + h)
            lineTo(cx - stem, cy + h); lineTo(cx - stem, cy - shoulder)
            lineTo(cx - w, cy - shoulder); close()
        }
        if (shiftMode != ShiftMode.OFF) { paint.color = color; canvas.drawPath(path, paint) }
        else { iconStroke(color, if (flat) 1.3f else 2f); canvas.drawPath(path, strokePaint) }
        if (shiftMode == ShiftMode.LOCK) {
            paint.color = color
            canvas.drawCircle(cx, rect.bottom - dp(7f), dp(2.5f), paint)
        }
    }

    private fun drawBackspaceIcon(canvas: Canvas, rect: RectF, color: Int) {
        val cx = rect.centerX(); val cy = rect.centerY()
        val w = dp(14f); val h = dp(10f)
        iconStroke(color)
        canvas.drawPath(Path().apply {
            moveTo(cx - w, cy); lineTo(cx - w + dp(7f), cy - h)
            lineTo(cx + w, cy - h); lineTo(cx + w, cy + h)
            lineTo(cx - w + dp(7f), cy + h); close()
        }, strokePaint)
        val s = dp(4.5f); val ox = cx + dp(3f)
        canvas.drawLine(ox - s, cy - s, ox + s, cy + s, strokePaint)
        canvas.drawLine(ox - s, cy + s, ox + s, cy - s, strokePaint)
    }

    private fun drawEnterIcon(canvas: Canvas, rect: RectF, color: Int) {
        val nativeAction = nativeW10ActionFace(w10ReferenceActive,enterKind,enterActionLabel)
        val cx = rect.centerX()
        val cy = rect.centerY() - if (nativeAction) 0f else dp(3f)
        iconStroke(color, if (nativeAction) 1.7f else if (isWpReplica()) 2.2f else 2.6f)
        when (enterKind) {
            EnterKind.RETURN -> {
                canvas.drawPath(Path().apply {
                    moveTo(cx + dp(11f), cy - dp(11f))
                    lineTo(cx + dp(11f), cy + dp(6f))
                    lineTo(cx - dp(10f), cy + dp(6f))
                }, strokePaint)
                canvas.drawPath(Path().apply {
                    moveTo(cx - dp(3f), cy - dp(1f))
                    lineTo(cx - dp(11f), cy + dp(6f))
                    lineTo(cx - dp(3f), cy + dp(13f))
                }, strokePaint)
            }
            EnterKind.SEARCH -> {
                canvas.drawCircle(cx - dp(3f), cy - dp(3f), dp(8f), strokePaint)
                canvas.drawLine(cx + dp(3f), cy + dp(3f), cx + dp(11f), cy + dp(11f), strokePaint)
            }
            EnterKind.SEND -> {
                canvas.drawPath(Path().apply {
                    moveTo(cx - dp(12f), cy + dp(2f)); lineTo(cx + dp(12f), cy - dp(11f))
                    lineTo(cx + dp(4f), cy + dp(12f)); lineTo(cx - dp(1f), cy + dp(4f)); close()
                }, strokePaint)
                canvas.drawLine(cx - dp(1f), cy + dp(4f), cx + dp(12f), cy - dp(11f), strokePaint)
            }
            EnterKind.DONE -> canvas.drawPath(Path().apply {
                moveTo(cx - dp(12f), cy + dp(1f)); lineTo(cx - dp(3f), cy + dp(10f))
                lineTo(cx + dp(13f), cy - dp(11f))
            }, strokePaint)
            EnterKind.GO, EnterKind.NEXT -> {
                canvas.drawLine(cx - dp(13f), cy, cx + dp(11f), cy, strokePaint)
                canvas.drawPath(Path().apply {
                    moveTo(cx + dp(3f), cy - dp(8f)); lineTo(cx + dp(12f), cy)
                    lineTo(cx + dp(3f), cy + dp(8f))
                }, strokePaint)
            }
            EnterKind.PREV -> {
                canvas.drawLine(cx + dp(13f), cy, cx - dp(11f), cy, strokePaint)
                canvas.drawPath(Path().apply {
                    moveTo(cx - dp(3f), cy - dp(8f)); lineTo(cx - dp(12f), cy)
                    lineTo(cx - dp(3f), cy + dp(8f))
                }, strokePaint)
            }
        }
        if (enterKind != EnterKind.RETURN && !nativeAction) {
            textPaint.color = color; textPaint.textSize = dp(10f)
            textPaint.typeface = Typeface.SANS_SERIF
            val actionCaption = enterActionLabel ?: when (enterKind) {
                EnterKind.SEARCH -> "search"; EnterKind.SEND -> "send"
                EnterKind.DONE -> "done"; EnterKind.GO -> "go"
                EnterKind.NEXT -> "next"; EnterKind.PREV -> "prev"
                else -> ""
            }
            canvas.drawText(ellipsize(actionCaption, (rect.width() - dp(4f)).coerceAtLeast(1f)),
                cx, rect.bottom - dp(6f), textPaint)
            textPaint.typeface = lightTypeface
        }
    }

    private fun drawSmileyIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        iconStroke(color)
        canvas.drawCircle(cx, cy, r, strokePaint)
        paint.color = color
        canvas.drawCircle(cx - r * 0.38f, cy - r * 0.25f, dp(1.6f), paint)
        canvas.drawCircle(cx + r * 0.38f, cy - r * 0.25f, dp(1.6f), paint)
        canvas.drawArc(RectF(cx - r * 0.55f, cy - r * 0.35f, cx + r * 0.55f, cy + r * 0.65f),
            20f, 140f, false, strokePaint)
    }

    private fun drawMicIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        iconStroke(color)
        drawRoundRectCompat(canvas, RectF(cx - dp(4.5f), cy - r, cx + dp(4.5f), cy + dp(3f)),
            dp(4.5f), dp(4.5f), strokePaint)
        canvas.drawArc(RectF(cx - dp(8f), cy - dp(6f), cx + dp(8f), cy + dp(8f)),
            0f, 180f, false, strokePaint)
        canvas.drawLine(cx, cy + dp(8f), cx, cy + r, strokePaint)
        canvas.drawLine(cx - dp(5f), cy + r, cx + dp(5f), cy + r, strokePaint)
    }

    private fun drawClipboardIcon(canvas: Canvas, cx: Float, cy: Float, r: Float,
                                  color: Int, paste: Boolean) {
        iconStroke(color)
        canvas.drawRect(cx - dp(8f), cy - r + dp(3f), cx + dp(8f), cy + r, strokePaint)
        canvas.drawRect(cx - dp(4f), cy - r, cx + dp(4f), cy - r + dp(6f), strokePaint)
        if (paste) {
            canvas.drawLine(cx, cy - dp(1f), cx, cy + dp(7f), strokePaint)
            canvas.drawPath(Path().apply {
                moveTo(cx - dp(4f), cy + dp(3f)); lineTo(cx, cy + dp(8f))
                lineTo(cx + dp(4f), cy + dp(3f))
            }, strokePaint)
        } else {
            canvas.drawLine(cx - dp(4.5f), cy + dp(1f), cx + dp(4.5f), cy + dp(1f), strokePaint)
            canvas.drawLine(cx - dp(4.5f), cy + dp(6f), cx + dp(4.5f), cy + dp(6f), strokePaint)
        }
    }

    private fun drawEditIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        iconStroke(color)
        canvas.drawLine(cx, cy - r, cx, cy + r, strokePaint)
        canvas.drawLine(cx - dp(4f), cy - r, cx + dp(4f), cy - r, strokePaint)
        canvas.drawLine(cx - dp(4f), cy + r, cx + dp(4f), cy + r, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(cx - dp(5f), cy - dp(4f)); lineTo(cx - dp(10f), cy); lineTo(cx - dp(5f), cy + dp(4f))
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(cx + dp(5f), cy - dp(4f)); lineTo(cx + dp(10f), cy); lineTo(cx + dp(5f), cy + dp(4f))
        }, strokePaint)
    }

    private fun drawGlobeIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        iconStroke(color)
        canvas.drawCircle(cx, cy, r, strokePaint)
        canvas.drawOval(RectF(cx - r * 0.45f, cy - r, cx + r * 0.45f, cy + r), strokePaint)
        canvas.drawLine(cx - r, cy, cx + r, cy, strokePaint)
    }

    private fun drawCategoryIcon(canvas: Canvas, cat: Int, cx: Float, cy: Float,
                                 r: Float, color: Int) {
        // The same category identifiers drive both layouts and touch handling.
        iconStroke(color)
        when (EmojiData.sectionIds.getOrNull(cat)) {
            "favorites" -> {
                canvas.drawCircle(cx, cy, r, strokePaint)
                canvas.drawLine(cx, cy, cx, cy - r * 0.6f, strokePaint)
                canvas.drawLine(cx, cy, cx + r * 0.45f, cy, strokePaint)
            }
            "smileys" -> drawSmileyIcon(canvas, cx, cy, r, color)
            "animals_nature" -> { // paw, drawn with the original icon style
                canvas.drawOval(RectF(cx - r * 0.52f, cy + r * 0.05f,
                    cx + r * 0.52f, cy + r * 0.82f), strokePaint)
                for (toe in 0..3) {
                    val tx = cx + (toe - 1.5f) * r * 0.49f
                    val ty = cy - if (toe == 0 || toe == 3) r * 0.36f else r * 0.65f
                    canvas.drawOval(RectF(tx - r * 0.19f, ty - r * 0.23f,
                        tx + r * 0.19f, ty + r * 0.23f), strokePaint)
                }
            }
            "people" -> {
                canvas.drawCircle(cx, cy - r * 0.45f, r * 0.42f, strokePaint)
                canvas.drawArc(RectF(cx - r * 0.85f, cy - r * 0.1f,
                    cx + r * 0.85f, cy + r * 1.15f), 180f, 180f, false, strokePaint)
            }
            "celebrations_objects" -> { // gift box
                canvas.drawRect(cx - r * 0.8f, cy - r * 0.2f,
                    cx + r * 0.8f, cy + r * 0.9f, strokePaint)
                canvas.drawRect(cx - r * 0.95f, cy - r * 0.55f,
                    cx + r * 0.95f, cy - r * 0.2f, strokePaint)
                canvas.drawLine(cx, cy - r * 0.55f, cx, cy + r * 0.9f, strokePaint)
                canvas.drawCircle(cx - r * 0.35f, cy - r * 0.8f, r * 0.28f, strokePaint)
                canvas.drawCircle(cx + r * 0.35f, cy - r * 0.8f, r * 0.28f, strokePaint)
            }
            "food_plants" -> { // apple/food
                canvas.drawCircle(cx - r * 0.38f, cy + r * 0.25f, r * 0.55f, strokePaint)
                canvas.drawCircle(cx + r * 0.38f, cy + r * 0.25f, r * 0.55f, strokePaint)
                canvas.drawPath(Path().apply {
                    moveTo(cx, cy - r * 0.15f)
                    quadTo(cx + r * 0.1f, cy - r * 0.7f, cx + r * 0.45f, cy - r * 0.95f)
                }, strokePaint)
            }
            "transport_places" -> canvas.drawPath(Path().apply { // plane
                moveTo(cx - r, cy + r * 0.6f); lineTo(cx + r, cy - r * 0.9f)
                lineTo(cx + r * 0.25f, cy + r * 0.95f); lineTo(cx - r * 0.1f, cy + r * 0.25f)
                close()
            }, strokePaint)
            "symbols" -> { // heart (Symbols)
                val path = Path().apply {
                    moveTo(cx, cy + r * 0.85f)
                    cubicTo(cx - r * 1.25f, cy, cx - r * 0.75f, cy - r * 1.05f,
                        cx, cy - r * 0.35f)
                    cubicTo(cx + r * 0.75f, cy - r * 1.05f, cx + r * 1.25f, cy,
                        cx, cy + r * 0.85f)
                }
                canvas.drawPath(path, strokePaint)
            }
            else -> { // ASCII ;-)
                textPaint.color = color; textPaint.textSize = dp(13f)
                textPaint.typeface = Typeface.SANS_SERIF
                val ty = cy - (textPaint.descent() + textPaint.ascent()) / 2
                canvas.drawText(";-)", cx, ty, textPaint)
                textPaint.typeface = lightTypeface
            }
        }
    }

    // ---------- touch ----------
    private fun keyAt(x: Float, y: Float, tapHint: Boolean = false): KeyRect? {
        if (w10ReferenceActive && (x < contentX || x > contentX + contentW)) return null
        val useHint = tapHint && adaptiveTapEnabled && !editorMode && !passwordField &&
            !autofillActive && !hasSelection && editorScope==EditorKeyboardScope.NORMAL &&
            page == Page.ALPHA && suggestionsEnabled && (style != KbStyle.WP || !isWp7Era(uiMode))
        keyRects.firstOrNull { it.rect.contains(x,y) }?.let { hit ->
            return adaptiveContextTap(x,y,hit,keyRects,contentW/GRID_UNITS,nextTapHints,useHint,
                {it.def.code},{it.rect.left},{it.rect.top},{it.rect.right},{it.rect.bottom}) ?: hit
        }
        if (y < stripHeight) return null
        fun distance(kr: KeyRect): Float {
            val dx=max(0f,max(kr.rect.left-x,x-kr.rect.right))
            val dy=max(0f,max(kr.rect.top-y,y-kr.rect.bottom))
            return dx*dx+dy*dy
        }
        val nearest=keyRects.minByOrNull(::distance) ?: return null
        // Preserve the original nearest function key even in its gutter.
        if (!useHint || nextTapHints.isEmpty() || nearest.def.code.singleOrNull()?.isLetter()!=true) return nearest
        return keyRects.minByOrNull { kr ->
            val dy=max(0f,max(kr.rect.top-y,y-kr.rect.bottom))
            val hinted=dy==0f && kr.def.code.singleOrNull()?.let{it.isLetter() && it.lowercaseChar() in nextTapHints}==true
            Archaeology.gapScore(distance(kr),hinted,contentW/GRID_UNITS)
        } ?: nearest
    }

    private var lastBuzzMs = 0L
    private fun buzz() {
        // Haptics must never throw into a touch path. Throttled
        // (1.1.10): view buzz + service vibrate double-fired per
        // key, superseding each other in the vibrator service.
        try {
            val now = System.currentTimeMillis()
            if (vibrationEnabled && feedbackDue(now, lastBuzzMs, 40L)) {
                lastBuzzMs = now
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        } catch (_: Throwable) { }
    }

    // Nub diagnostics: sequence + end position vs bounds/nav zone.
    private var nubDownMs = 0L
    // Rollover typing (1.1.8): second finger down commits the
    // first key in order instead of being ignored, so fast
    // two-thumb typing keeps every letter in sequence.
    private var primaryPointerId = -1
    private val consumedPointers = mutableSetOf<Int>()
    private var nubMoveCount = 0
    private var nubExitedSides = mutableSetOf<String>()
    private var nubSuppressedKeys = 0
    private var nubLastSuppressedCode: String? = null
    private fun countSuppressedKey(x: Float, y: Float) {
        val code = keyAt(x, y)?.def?.code ?: return
        if (code != nubLastSuppressedCode) {
            nubSuppressedKeys++
            nubLastSuppressedCode = code
        }
    }
    private fun nubPosTag(x: Float, y: Float): String =
        "x=${x.toInt()}/${width} y=${y.toInt()}/${height} " +
        "fromBottom=${(height - y).toInt()} " +
        "bottomPadDp=$adjBottomDp moves=$nubMoveCount " +
        "exited=${nubExitedSides.joinToString(",").ifEmpty { "none" }}"

    // Last cursor-touch facts, for hide diagnostics (1.1.6): if the
    // keyboard vanishes mid-drag (Kyle video 2026-12-25), the log
    // must show whether a nub end event ever fired, where the
    // finger was vs the bottom nav/hide zone, and pointer count.
    private var lastPointerCount = 0
    private var lastCursorEndReason = "none"
    private var lastCursorEndAtMs = -1L

    fun cursorDiagSnapshot(): String {
        val now = System.currentTimeMillis()
        val fromBottomPx = height - lastTouchY
        val navZonePx = dp(adjBottomDp.toFloat()) + dp(24f)
        return "cursorActive=${cursor.active} source=${cursor.source} " +
            "phase=${cursor.phase} engaged=${cursor.engaged} " +
            "pointers=$lastPointerCount moves=$nubMoveCount " +
            "lastX=${lastTouchX.toInt()}/${width} " +
            "lastY=${lastTouchY.toInt()}/${height} " +
            "fromBottomPx=${fromBottomPx.toInt()} " +
            "inNavHideZone=${fromBottomPx <= navZonePx} " +
            "bottomPadDp=$adjBottomDp " +
            "exited=${nubExitedSides.joinToString(",").ifEmpty { "none" }} " +
            "lastEnd=$lastCursorEndReason " +
            "msSinceEnd=${if (lastCursorEndAtMs < 0L) -1L
                else now - lastCursorEndAtMs} " +
            "heldMs=${if (cursor.active) now - nubDownMs else -1L}"
    }

    private fun onLongPress() {
        val p = pressed ?: return
        longPressFired = true
        when {
            p.def.code == Layouts.SHIFT -> {
                quickShift.reset(); buzz(); listener?.onKey("SHIFT_LONG")
            }
            p.def.code == Layouts.ENG -> {
                buzz()
                if (archaeologyActive && Archaeology.heldLanguageSelector(uiMode) &&
                    enabledLanguageChoices.size > 1) {
                    languageMenuOptions = enabledLanguageChoices.toList()
                    alternates = languageMenuOptions.map { it.keyLabel }
                    alternateSel = languageMenuOptions.indexOf(language).coerceAtLeast(0)
                    claimTouch()
                    invalidate()
                } else listener?.onToolbar(TB_ENG_PICKER)
            }
            (p.def.code == Layouts.BOTTOM_EMOJI_SLOT || p.def.code == Layouts.EMOJI) &&
                (!toolbarMaster || !adjShowToolbar || toolbarConfig.customized) -> {
                fullToolsMenu = true; toolbarMenuOpen = true
                buzz(); invalidate()
            }
            p.def.code == Layouts.BOTTOM_EMOJI_SLOT -> {
                buzz(); listener?.onKey(Layouts.EMOJI)
            }
            p.def.code == Layouts.SYM -> {
                quickSymbolCandidate = false
                if (w10ReferenceActive && page == Page.ALPHA) {
                    // Documented W10M &123 hold opens keyboard placement and settings.
                    // Retain number pad as an independent utility entry.
                    w10SymbolMenu = true
                    alternates = listOf("123", "←", "↔", "→", "⚙")
                    alternateSel = 0
                    buzz(); invalidate()
                } else if (archaeologyActive && Archaeology.heldSymbolGlide(uiMode) && page == Page.ALPHA) {
                    quickSymbolActive = true
                    quickSymbolPointer = primaryPointerId
                    quickSymbolCancelled = false
                    page = Page.SYM; pressed = null
                    layoutKeys(); claimTouch(); buzz()
                } else {
                    buzz(); listener?.onKey(Layouts.NUMPAD)
                }
            }
            p.def.code == Layouts.SPACE -> {
                if (spaceDragEnabled && floatingSpaceMove && spaceCandidate) {
                    // Holding on the space key owns the entire move, on either
                    // alpha or symbol pages. Movement uses raw screen Y.
                    spaceHeld = true; spaceMoveActive = true
                    pressed = null
                    claimTouch(); buzz(); invalidate()
                } else if (spaceDragEnabled && spacebarMode == SpacebarMode.CURSOR)
                    engageSpaceCursor(lastTouchX, lastTouchY)
                else if (spaceDragEnabled) spaceHeld = true
            }
            p.def.code == Layouts.BACK -> {
                backspaceRepeating = true
                repeatDelay = 90L
                handler.postDelayed(repeatRunnable, 60L)
            }
            p.def.longPress != null || p.def.longPressCode != null -> {
                val popup = keyAlternates(p.def,shiftMode)
                if(popup.choices.isNotEmpty()) {
                    alternates=popup.choices; alternateSel=popup.selected
                    if(popup.explicitBase) {
                        explicitAlternateGeometry=baseAlternateGeometry(contentX,contentW,
                            p.rect.centerX(),alternates.size,popup.selected,dp(44f),dp(2f))
                        baseAlternateGesture=BaseAlternateGesture(lastTouchX,popup.selected)
                        claimTouch()
                    }
                    buzz(); invalidate()
                }
            }
        }
    }

    /** Space drag owns the touch: no space/letter commits. */
    private fun engageSpaceCursor(x: Float, y: Float) {
        pressed = null; alternates = emptyList()
        spaceCandidate = false
        handler.removeCallbacks(longPressRunnable)
        nubSuppressedKeys = 1
        nubLastSuppressedCode = Layouts.SPACE
        nubDownMs = System.currentTimeMillis()
        cursorDownX = downX; cursorDownY = downY
        cursor.down(CursorSource.SPACE, downX, downY, nubDownMs)
        cursor.engageNow()
        claimTouch()
        listener?.onDiag("cursor engage source=SPACE " +
            "suppressedKeys=1 commits=0")
        buzz()
        // Count the slide that engaged it, same event.
        feedCursorTo(x, y)
        invalidate()
    }

    private fun emitCursorSteps(sx: Int, sy: Int) {
        if (nubPotential && (sx != 0 || sy != 0)) {
            nubArrowDir = nubArrowFromSteps(sx, sy, nubArrowDir)
            nubStepFeedbackRevision++
        }
        if (sx != 0) listener?.onCursorMove(sx)
        if (sy != 0) listener?.onCursorLine(sy)
        if (sx != 0 || sy != 0) buzz()
    }

    private fun feedCursorTo(x: Float, y: Float): Pair<Int, Int> {
        val (sx, sy) = cursor.move(x, y, System.currentTimeMillis(),
            width.toFloat(), height.toFloat(), repeatOwnsFrame = edgeDir != EdgeDir.NONE)
        val steps = cursorBatchSteps(sx, sy)
        emitCursorSteps(steps.first, steps.second)
        return steps
    }

    /** Integrate sample history using event timestamps; dispatch a single bounded
     * editor update per frame. This cannot fire several immediate line jumps. */
    private fun feedCursorEvent(event: MotionEvent,
                                pointerIndex: Int): Pair<Int, Int> {
        var tx = 0; var ty = 0
        val repeatOwnsFrame = edgeDir != EdgeDir.NONE
        val now = System.currentTimeMillis()
        for (h in 0 until event.historySize) {
            val (sx, sy) = cursor.move(
                event.getHistoricalX(pointerIndex, h),
                event.getHistoricalY(pointerIndex, h),
                now - (event.eventTime - event.getHistoricalEventTime(h)),
                width.toFloat(), height.toFloat(), repeatOwnsFrame)
            tx += sx; ty += sy
        }
        val (sx, sy) = cursor.move(event.getX(pointerIndex),
            event.getY(pointerIndex), now, width.toFloat(), height.toFloat(), repeatOwnsFrame)
        val steps = cursorBatchSteps(tx + sx, ty + sy)
        emitCursorSteps(steps.first, steps.second)
        return steps
    }

    /** Return timer never flips the page during a key touch. */
    fun numberReturnGestureInProgress(): Boolean = pressed != null || nubPotential || spaceCursorMode || spaceMoveActive
    private fun nubGrabHit(x: Float, y: Float): Boolean {
        val base = if (isW10Mobile(uiMode)) Archaeology.nubGeometry(historicalNubUnit(), adjNubSizePct).grab
            else dp(Adjust.nubGrabRadiusDp(adjNubSizePct))
        // Most key touches are nowhere near the nub; no key-center scan in
        // the common path.
        if (!nubHit(x, y, nubCx, nubCy, base + dp(3.5f))) return false
        val nearest = keyRects.minOfOrNull {
            kotlin.math.hypot(it.rect.centerX() - nubCx, it.rect.centerY() - nubCy)
        } ?: base + dp(8f)
        return nubHit(x, y, nubCx, nubCy, nubSafeGrabRadius(base, dp(3.5f), nearest, dp(6f)))
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (page == Page.EMOJI && (pickerSearch.active || emojiSearchGesture ||
                event.actionMasked == MotionEvent.ACTION_DOWN &&
                    emojiSearchIconRect().contains(event.x,event.y))) {
            return handleEmojiSearchTouch(event)
        }
        if (event.actionMasked == MotionEvent.ACTION_DOWN) swipeIgnoreRest=false
        else if (swipeIgnoreRest) {
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                swipeIgnoreRest=false; releaseTouch()
            }
            return true
        }
        val x = event.x; val y = event.y
        val previousTouchX = lastTouchX; val previousTouchY = lastTouchY
        lastPointerCount = event.pointerCount
        if (event.actionMasked == MotionEvent.ACTION_MOVE ||
            event.actionMasked == MotionEvent.ACTION_DOWN) {
            lastTouchX = x; lastTouchY = y
        }
        // Temporary symbol page is driven by the original &123 pointer.
        // A second pointer, outside, or cancellation can never commit it.
        if (spaceMoveActive && (event.actionMasked == MotionEvent.ACTION_OUTSIDE ||
            event.actionMasked == MotionEvent.ACTION_POINTER_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_UP)) {
            // A move transaction never leaks into rollover typing. Cancel
            // the position and ignore remaining touch events until a new down.
            cancelSpacePlacement()
            pressed = null; longPressFired = true
            handler.removeCallbacks(longPressRunnable)
            releaseTouch(); invalidate(); return true
        }
        // WP7 Shift-slide uses one gesture owner and commits one uppercase
        // letter on valid release, never a Shift tap plus a second key.
        if (quickShift.active) {
            when (event.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                    quickShift.extraPointer(); pressed = null; invalidate(); return true
                }
                MotionEvent.ACTION_MOVE -> {
                    quickShift.move(event.getPointerId(0),event.pointerCount,0f,dp(12f))
                    pressed = if (event.pointerCount == 1) keyAt(x,y)?.takeIf {
                        quickShiftLetter(it.def.code,language) != null
                    } else null
                    invalidate(); return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_OUTSIDE -> {
                    val valid = event.actionMasked == MotionEvent.ACTION_UP &&
                        x in contentX..(contentX+contentW) &&
                        y in stripHeight..(keyRects.maxOfOrNull { it.rect.bottom } ?: stripHeight)
                    val key = if (valid) keyAt(x,y)?.def?.code else null
                    val picked = quickShift.finish(if (event.pointerCount > 0) event.getPointerId(0) else -1,valid,key,language)
                    pressed = null; longPressFired = false
                    releaseTouch(); invalidate()
                    picked?.let { listener?.onKey(it); buzz() }
                    return true
                }
            }
        }
        if (quickShift.candidate && event.actionMasked == MotionEvent.ACTION_MOVE &&
            !longPressFired && quickShift.move(event.getPointerId(0),event.pointerCount,
                kotlin.math.hypot(x-downX,y-downY),dp(12f))) {
            handler.removeCallbacks(longPressRunnable); resetSwipe(); claimTouch()
            pressed = keyAt(x,y)?.takeIf { quickShiftLetter(it.def.code,language) != null }
            invalidate(); return true
        }
        if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) quickShift.extraPointer()
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL ||
            event.actionMasked == MotionEvent.ACTION_OUTSIDE) quickShift.reset()
        if (quickSymbolActive) {
            when (event.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                    quickSymbolCancelled = true; pressed = null; invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val i = event.findPointerIndex(quickSymbolPointer)
                    if (i < 0) quickSymbolCancelled = true
                    pressed = if (!quickSymbolCancelled && i >= 0)
                        keyAt(event.getX(i), event.getY(i))?.takeIf { quickSymbolEligible(it.def.code) }
                        else null
                    invalidate(); return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_OUTSIDE -> {
                    val picked = if (!quickSymbolCancelled && event.actionMasked == MotionEvent.ACTION_UP &&
                        x in contentX..(contentX+contentW) && y in stripHeight..(keyRects.maxOfOrNull { it.rect.bottom } ?: stripHeight))
                        keyAt(x,y)?.def?.code?.takeIf(::quickSymbolEligible) else null
                    quickSymbolActive = false; quickSymbolCandidate = false
                    quickSymbolCancelled = false; quickSymbolPointer = -1
                    pressed = null; longPressFired = false
                    page = Page.ALPHA; releaseTouch(); invalidate()
                    picked?.let { listener?.onText(it) }
                    return true
                }
            }
        }
        if (quickSymbolCandidate && event.actionMasked == MotionEvent.ACTION_MOVE &&
            event.pointerCount == 1 && !longPressFired &&
            kotlin.math.hypot(x-downX,y-downY) >= dp(12f)) {
            quickSymbolActive = true; quickSymbolCandidate = false
            quickSymbolPointer = event.getPointerId(0)
            handler.removeCallbacks(longPressRunnable)
            resetSwipe(); pressed = null; page = Page.SYM
            layoutKeys(); claimTouch()
            pressed = keyAt(x,y)?.takeIf { quickSymbolEligible(it.def.code) }
            invalidate(); return true
        }
        if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) quickSymbolCandidate = false
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL ||
            event.actionMasked == MotionEvent.ACTION_OUTSIDE) quickSymbolCandidate = false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                primaryPointerId = event.getPointerId(0)
                quickShift.reset()
                consumedPointers.clear()
                layoutKeys()
                downX = x; downY = y; lastTouchX = x; lastTouchY = y
                nubDownMsForSpace = System.currentTimeMillis()
                longPressFired = false
                w10SymbolMenu = false; languageMenuOptions = emptyList(); quickSymbolCandidate = false
                cancelSpacePlacement()
                alternates = emptyList(); baseAlternateGesture=null; explicitAlternateGeometry=null
                resetSwipe()
                spaceCandidate = false
                stopEdgeRepeat("new-down")
                cursor.reset()
                nubDragDx = 0f; nubDragDy = 0f
                nubArrowDir = EdgeDir.NONE
                panelMoved = false; panelDownY = y; panelDownItem = null; clipDownTarget = null
                emojiGridTouchActive = false; emojiThumbDragging = false

                if (toolbarMenuOpen) {
                    val menu = toolbarMenuRect()
                    if (menu.contains(x, y)) {
                        val idx = toolbarMenuItems.indices
                            .firstOrNull { toolbarMenuCell(it).contains(x, y) }
                        toolbarMenuOpen = ellipsisNext(true,
                            tappedEllipsis = false, tappedOutside = true)
                        if (idx != null) {
                            val a = toolbarMenuItems[idx].first
                            if (toolbarActionEnabled(a, pasteAvailable,
                                    hasSelection, passwordField,
                                    voiceEnabled)) {
                                listener?.onToolbar(a); buzz()
                            }
                        }
                        invalidate(); return true
                    }
                    if (y >= stripHeight) {
                        // Tap outside collapses, consumes the tap.
                        toolbarMenuOpen = false
                        invalidate(); return true
                    }
                    // Strip taps fall through (ellipsis toggles).
                }
                if (oneHand != 0 && y >= stripHeight &&
                    (x < stripX || x > stripX + stripW)) {
                    listener?.onEditAction("ONE_HAND_FLIP"); buzz(); return true
                }
                if (editorMode && y >= stripHeight) {
                    // Keys editor: tap selects, never types.
                    keyAt(x, y)?.let { kr ->
                        selectedKeyCode = kr.def.code
                        keySelectListener?.invoke(kr.def.code)
                        buzz()
                    }
                    invalidate(); return true
                }
                if (y < stripHeight) {
                    val tb = toolbarButtons().firstOrNull { it.second.contains(x, y) }
                    if (tb != null) {
                        // Fast path: toolbar acts on DOWN, never
                        // waits for up or animation (tap delay fix).
                        pressedToolbar = tb.first
                        toolbarDownMs = System.currentTimeMillis()
                        toolbarFiredOnDown = true
                        val a = tb.first
                        if (a == TB_ELLIPSIS) {
                            fullToolsMenu = false
                            toolbarMenuOpen = ellipsisNext(
                                toolbarMenuOpen, tappedEllipsis = true,
                                tappedOutside = false)
                            buzz()
                        } else if (toolbarActionEnabled(a,
                                pasteAvailable, hasSelection,
                                passwordField, voiceEnabled)) {
                            listener?.onToolbar(a); buzz()
                        }
                        listener?.onDiag("toolbar tap action=" + a +
                            " dispatch=down")
                        invalidate(); return true
                    }
                    val area = suggestionArea()
                    if (x >= area.left && x < area.right) {
                        stripDownX = x; stripScrollStart = stripScroll
                        stripMoved = stripFlinging
                        stripVelocity = 0f; stripFlinging = false
                        handler.removeCallbacks(stripFlingRunnable)
                        stripLastMoveX = x
                        stripLastMoveMs = System.currentTimeMillis()
                        if (clipChipPreview != null && (clipChipScreenshot || revertWord == null)) {
                            val chip = clipChipRect(area)
                            pressedPanelBtn =
                                if (x >= chip.right - dp(36f)) "CLIPCHIP_X"
                                else "CLIPCHIP"
                        }
                        else if (revertWord != null) pressedPanelBtn = "REVERT"
                        else if (visibleScreenshotHint() != null) {
                            val chip = clipChipRect(area)
                            pressedPanelBtn = if (x >= chip.right - dp(36f)) "SHOT_ACCESS_X" else "SHOT_ACCESS"
                        }
                        else if (suggestionsEnabled &&
                            (suggestions.isNotEmpty() || emojiSuggestions.isNotEmpty())) {
                            val entry = stripEntryAt(x)
                            stripDownEntry = entry
                            if (entry != null && entry in emojiSuggestions &&
                                entry !in suggestions) {
                                pressedPanelBtn = "EMOJISUG"
                                stripLongAction =
                                    { listener?.onDisableEmojiSuggestions() }
                                handler.postDelayed(stripLongRunnable, 550L)
                            } else if (entry != null) {
                                pressedPanelBtn = "SUG"
                                if (!entry.startsWith("+")) {
                                    stripLongAction = { listener?.onLearnWord(entry) }
                                    handler.postDelayed(stripLongRunnable, 550L)
                                }
                            }
                        }
                        invalidate()
                    }
                    return true
                }
                if (page == Page.UNICODE && y < unicodePanelRect().bottom) {
                    handleUnicodeDown(x, y); return true
                }
                if (page == Page.VOICE && y < voicePanelRect().bottom) {
                    handleVoiceDown(x, y); return true
                }
                if (page == Page.EMOJI && x >= contentX && x < contentX + contentW) {
                    val tabs = emojiTabsRect()
                    val grid = emojiGridRect()
                    val hit = emojiPanelTouch(y, tabs.top, tabs.bottom, grid.top, grid.bottom)
                    if (hit != EmojiPanelTouch.NONE) {
                        emojiGridTouchActive = hit == EmojiPanelTouch.GRID
                        handleEmojiDown(x, y); return true
                    }
                }
                if (page == Page.CLIPBOARD && y < clipListRect().bottom) {
                    handleClipDown(x, y, event.eventTime); return true
                }
                if (page == Page.EDIT && y < editGridRect().bottom) {
                    handleEditDown(x, y); return true
                }
                if (nubShown &&
                    (page == Page.ALPHA || page == Page.SYM || page == Page.SYM2) &&
                    nubGrabHit(x, y)) {
                    // Nub owns this touch from DOWN (1.1.4 P0):
                    // pending key/long-press/alternates cancelled,
                    // zero letter commits before engage, during
                    // drag across keys, on release, on cancel.
                    // Grab circle is dot-sized (13dp, 1.1.7) so
                    // z/x/comma centers type normally. Dragging
                    // before engage never types crossed keys.
                    cursor.reset()
                    pressed = null; pressedToolbar = null
                    pressedPanelBtn = null; alternates = emptyList()
                    backspaceRepeating = false
                    handler.removeCallbacks(longPressRunnable)
                    handler.removeCallbacks(stripLongRunnable)
                    handler.removeCallbacks(clipLongRunnable)
                    handler.removeCallbacks(repeatRunnable)
                    nubSuppressedKeys = 0
                    nubLastSuppressedCode = null
                    countSuppressedKey(x, y)
                    nubPointerId = event.getPointerId(0)
                    cursorDownX = x; cursorDownY = y
                    nubDownMs = System.currentTimeMillis()
                    nubMoveCount = 0; nubExitedSides.clear()
                    cursor.down(CursorSource.NUB, x, y, nubDownMs)
                    claimTouch()
                    listener?.onDiag("nub touch claimed side=$nubSide " +
                        "suppressedKeys=$nubSuppressedKeys " +
                        "oneHand=$oneHand pointers=${event.pointerCount} " +
                        nubPosTag(x, y))
                    handler.postDelayed(nubEngageRunnable, 120L)
                    invalidate(); return true
                }
                pressed = keyAt(x, y, tapHint = true)
                pressed?.let { p ->
                    if (p.def.code == Layouts.BACK) { listener?.onKey(Layouts.BACK); buzz() }
                    quickShift.down(quickShiftSupported(uiMode,style) && page == Page.ALPHA && p.def.code == Layouts.SHIFT, primaryPointerId)
                    quickSymbolCandidate = archaeologyActive && Archaeology.heldSymbolGlide(uiMode) && page == Page.ALPHA && p.def.code == Layouts.SYM
                    handler.postDelayed(longPressRunnable, longPressDelayMs)
                    // Swipe candidate: letter key on the alpha page.
                    // Nub zone already returned above; spacebar is
                    // not a letter, so cursor routes keep priority.
                    if (p.def.code == Layouts.SPACE && spaceDragEnabled &&
                        (page == Page.ALPHA || (canFloatWithSpace && (page == Page.SYM || page == Page.SYM2)))) {
                        spaceCandidate = true
                        floatingSpaceMove = canFloatWithSpace
                        spaceMoveStartBottom = if (floatingSpaceMove) floatingLiftDp else adjBottomDp
                        spaceDownRawY = event.rawY
                        spaceMoveActive = false; spaceHeld = false
                        spaceLangFired = false
                    }
                    if (swipeEnabled && page == Page.ALPHA &&
                        p.def.code.length == 1 && p.def.code[0].isLetter()) {
                        swipeCandidate = true
                        swipePointerId = event.getPointerId(0)
                        swipeTrace.add(SwipePoint(x, y),0f)
                        keyAt(x,y)?.def?.code?.takeIf { it.length==1 && it[0].isLetter() }?.let { swipeDistinctKeys.add(it) }
                    }
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (spaceMoveActive) { claimTouch(); return true }
                if (nubPotential || spaceCursorMode) {
                    claimTouch()
                    listener?.onDiag("cursor extra pointer " +
                        "action=${event.actionMasked} " +
                        "pointers=${event.pointerCount} " +
                        nubPosTag(x, y))
                    return true
                }
                if (swiping) { claimTouch(); return true }
                // Rollover: commit the held key now (order kept),
                // then the new finger becomes the pressed key.
                val idx = event.actionIndex
                val nx = event.getX(idx); val ny = event.getY(idx)
                val held = pressed
                if (held != null && alternates.isEmpty() &&
                    !longPressFired && ny >= stripHeight &&
                    page == Page.ALPHA) {
                    handler.removeCallbacks(longPressRunnable)
                    if (held.def.code != Layouts.BACK)
                        listener?.onKey(held.def.code)
                    consumedPointers.add(primaryPointerId)
                    resetSwipe()
                    pressed = keyAt(nx, ny)
                    primaryPointerId = event.getPointerId(idx)
                    downX = nx; downY = ny
                    lastTouchX = nx; lastTouchY = ny
                    spaceCandidate = pressed?.def?.code == Layouts.SPACE &&
                        spaceDragEnabled && !canFloatWithSpace
                    floatingSpaceMove = false
                    spaceMoveStartBottom = adjBottomDp
                    spaceDownRawY = event.rawY + (ny - event.y)
                    if (swipeEnabled &&
                        pressed?.def?.code?.length == 1 &&
                        pressed!!.def.code[0].isLetter()) {
                        swipeCandidate = true
                        swipePointerId = primaryPointerId
                        swipeTrace.add(SwipePoint(nx, ny),0f)
                        swipeDistinctKeys.add(pressed!!.def.code)
                    }
                    handler.postDelayed(longPressRunnable,
                        longPressDelayMs)
                    listener?.onDiag("rollover commit held key, " +
                        "pointers=${event.pointerCount}")
                    invalidate(); return true
                }
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val upId = event.getPointerId(event.actionIndex)
                if (consumedPointers.remove(upId)) return true
                if (nubPotential && upId == nubPointerId) {
                    handler.removeCallbacks(nubEngageRunnable)
                    stopEdgeRepeat("nub pointer lifted")
                    cursor.end(CursorDragEnd.UP)
                    nubPointerId = -1; nubArrowDir = EdgeDir.NONE
                    pressed = null; swipeIgnoreRest = true
                    releaseTouch(); invalidate(); return true
                }
                if (swiping && glideOwnerLifted(swipePointerId,upId,false)) {
                    finishGlide(event,event.actionIndex)
                    resetSwipe(); pressed=null; spaceCandidate=false
                    swipeIgnoreRest=true; handler.removeCallbacks(longPressRunnable)
                    releaseTouch(); invalidate(); return true
                }
                if (swiping || swipeCandidate || nubPotential ||
                    spaceCursorMode) { claimTouch(); return true }
                return true
            }
            MotionEvent.ACTION_OUTSIDE -> {
                if (swiping || swipeCandidate) {
                    // Glide left the window: cancel it, no commit,
                    // keyboard stays open.
                    resetSwipe(); pressed=null; swipeIgnoreRest=true
                    releaseTouch(); invalidate(); return true
                }
                // Touch outside the keyboard window during a drag:
                // end cursor mode cleanly, keyboard stays open.
                if (nubPotential || spaceCursorMode) {
                    listener?.onDiag("cursor ACTION_OUTSIDE, " +
                        "keyboard kept open suppressedKeys=" +
                        "$nubSuppressedKeys commits=0 " + nubPosTag(x, y))
                    handler.removeCallbacks(nubEngageRunnable)
                    cursor.outside()
                    stopEdgeRepeat("outside")
                    lastCursorEndReason = "outside"
                    lastCursorEndAtMs = System.currentTimeMillis()
                    cursor.end(CursorDragEnd.CANCEL)
                    nubPointerId = -1
                    swipeIgnoreRest = true
                    releaseTouch(); invalidate()
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                when {
                    nubPotential -> {
                        claimTouch()
                        // Only the tracked pointer drives the cursor.
                        val idx = event.findPointerIndex(nubPointerId)
                        if (idx >= 0) {
                            nubMoveCount++
                            countSuppressedKey(event.getX(idx),
                                event.getY(idx))
                            val rawX = event.getX(idx)
                            val rawY = event.getY(idx)
                            // Leaving bounds (incl. bottom nav zone)
                            // keeps cursor mode; tracking clamps.
                            val side = when {
                                rawX < 0f -> "left"
                                rawX > width -> "right"
                                rawY < 0f -> "top"
                                rawY > height -> "bottom"
                                else -> null
                            }
                            if (side != null &&
                                nubExitedSides.add(side)) {
                                listener?.onDiag("nub exit bounds " +
                                    "side=$side drag continues " +
                                    nubPosTag(rawX, rawY))
                            }
                            // State machine clamps, dominant-axis,
                            // move-intent engages and counts travel;
                            // never types crossed keys. Historical
                            // points fed so batching adds no lag.
                            val wasEngaged = cursor.engaged
                            val beforeArrow = nubArrowDir
                            val feedbackBefore = nubStepFeedbackRevision
                            val (stepX, stepY) = feedCursorEvent(event, idx)
                            if (cursor.engaged && feedbackBefore == nubStepFeedbackRevision) {
                                nubArrowDir = nubArrowDirection(rawX-previousTouchX, rawY-previousTouchY,
                                    dp(1.5f), nubArrowDir)
                            }
                            lastTouchX = rawX; lastTouchY = rawY
                            updateEdgeRepeat(rawX, rawY)
                            if (stepX != 0 || stepY != 0 || nubArrowDir != beforeArrow ||
                                cursor.engaged != wasEngaged) invalidate()
                            return true
                        }
                        // Not engaged yet: hold still, movement ignored
                        // so a stray swipe cannot dismiss or type.
                    }
                    downY < stripHeight && pressedPanelBtn != null &&
                        revertWord == null -> {
                        // Swipe left/right to scroll suggestions.
                        if (kotlin.math.abs(x - stripDownX) > dp(10f)) {
                            if (!stripMoved) {
                                stripMoved = true
                                handler.removeCallbacks(stripLongRunnable)
                            }
                            val entries = stripEntries()
                            val totalW = stripEntryWidths(entries).sum()
                            val maxScroll = max(0f,
                                totalW - suggestionArea().width())
                            stripScroll = (stripScrollStart -
                                (x - stripDownX)).coerceIn(0f, maxScroll)
                            val nowMs = System.currentTimeMillis()
                            val dt = (nowMs - stripLastMoveMs) / 1000f
                            if (dt > 0.001f) {
                                val v = -(x - stripLastMoveX) / dt
                                stripVelocity =
                                    stripVelocity * 0.6f + v * 0.4f
                            }
                            stripLastMoveX = x; stripLastMoveMs = nowMs
                            invalidate()
                        }
                    }
                    spaceCursorMode -> {
                        claimTouch()
                        countSuppressedKey(x, y)
                        val (stepX, stepY) = feedCursorEvent(event, 0)
                        updateEdgeRepeat(x, y)
                        if (stepX != 0 || stepY != 0) invalidate()
                    }
                    spaceMoveActive -> {
                        claimTouch()
                        updateSpacePosition(event.rawY)
                        invalidate()
                    }
                    spaceCandidate && (!longPressFired || spaceHeld) &&
                        alternates.isEmpty() -> {
                        val dx = x - downX; val dy = y - downY
                        val elapsed = System.currentTimeMillis() -
                            nubDownMsForSpace
                        if (multipleLanguages && spacebarMode == SpacebarMode.LANGUAGE &&
                            !spaceLangFired && abs(dx) >= dp(40f) &&
                            abs(dx) > abs(dy)) {
                            // W10M space swipe switches language.
                            spaceLangFired = true
                            longPressFired = true // no space commit
                            pressed = null; spaceCandidate = false
                            handler.removeCallbacks(longPressRunnable)
                            listener?.onKey(Layouts.ENG); buzz()
                            invalidate()
                        } else if ((spacebarMode == SpacebarMode.MOVE ||
                            (w10ReferenceActive && spacebarMode == SpacebarMode.LANGUAGE)) &&
                            abs(dy) >= dp(if (w10ReferenceActive && !spaceHeld) 18f else 10f) &&
                            abs(dy) > abs(dx)) {
                            // Move is absolute rather than accumulating local
                            // coordinates as the keyboard changes position.
                            longPressFired = true // no space commit
                            spaceMoveActive = true
                            pressed = null
                            handler.removeCallbacks(longPressRunnable)
                            claimTouch()
                            updateSpacePosition(event.rawY)
                            invalidate()
                        } else if (spacebarMode == SpacebarMode.CURSOR &&
                            elapsed >= 35L && abs(dx) >= dp(18f) &&
                            abs(dx) > abs(dy)) {
                            engageSpaceCursor(x, y)
                        } else if (spacebarMode != SpacebarMode.CURSOR &&
                            (abs(dx) >= dp(10f) || abs(dy) >= dp(10f))) {
                            // Dragging in move/language mode: stay
                            // on space, never slide-type a letter.
                            Unit
                        } else {
                            // Not a cursor slide yet: pressed follows
                            // finger (slide to a letter still types).
                            val k = keyAt(x, y)
                            if (k != null && k != pressed &&
                                k.def.code != Layouts.BACK) {
                                if (k.def.code != Layouts.SPACE)
                                    spaceCandidate = false
                                pressed = k
                                handler.removeCallbacks(longPressRunnable)
                                handler.postDelayed(longPressRunnable,
                                    longPressDelayMs)
                                invalidate()
                            }
                        }
                    }
                    page == Page.UNICODE && panelDownItem != null -> {
                        val dy = y - unicodeDownY
                        if (abs(dy) > dp(8f)) unicodeMoved = true
                        if (unicodeMoved) {
                            unicodeScroll += unicodeScrollDelta(unicodeLastY, y)
                            unicodeLastY = y; invalidate()
                        }
                    }
                    alternates.isNotEmpty() -> {
                        val geometry=explicitAlternateGeometry
                        val idx = if(geometry!=null) baseAlternateGesture?.pick(x,dp(8f),geometry) ?: alternateSel
                            else ((x-altPopupLeft)/altSegW).toInt().coerceIn(0,alternates.size-1)
                        if (idx != alternateSel) { alternateSel = idx; invalidate() }
                    }
                    page == Page.EMOJI && emojiGridTouchActive -> {
                        val grid = emojiGridRect()
                        val model = emojiScrollModel()
                        if (emojiThumbDragging) {
                            panelMoved = true
                            val frac = ((y - grid.top) / grid.height())
                                .coerceIn(0f, 1f)
                            emojiScroll = frac *
                                model.maxScroll(grid.height())
                        } else {
                            if (abs(y - panelDownY) > dp(8f))
                                panelMoved = true
                            if (panelMoved) {
                                emojiScroll = model.clampScroll(
                                    panelScrollStart - (y - panelDownY),
                                    grid.height())
                                val nowMs = System.currentTimeMillis()
                                val dt = (nowMs - emojiLastMoveMs) / 1000f
                                if (dt > 0.001f) {
                                    val v = -(y - emojiLastMoveY) / dt
                                    emojiVelocity =
                                        emojiVelocity * 0.6f + v * 0.4f
                                }
                                emojiLastMoveY = y
                                emojiLastMoveMs = nowMs
                            }
                        }
                        emojiMemory.save(emojiScroll)
                        emojiScrollActiveUntil =
                            System.currentTimeMillis() + 900
                        invalidate()
                    }
                    page == Page.CLIPBOARD && clipDragActive -> {
                        // Drag owns the touch wherever the finger
                        // goes; the old y-gate froze scrolling
                        // above the header. Velocity feeds fling.
                        if (abs(y - panelDownY) > dp(8f)) {
                            if (!panelMoved) {
                                claimTouch(); invalidateClipList()
                            }
                            panelMoved = true
                            handler.removeCallbacks(clipLongRunnable)
                        }
                        if (panelMoved) {
                            val listRect = clipListRect()
                            val next = clipLayout().clampScroll(
                                panelScrollStart - (y - panelDownY),
                                listRect.height())
                            val nowMs = event.eventTime
                            val dt = (nowMs - clipLastMoveMs) / 1000f
                            clipVelocity = scrollVelocitySample(
                                clipVelocity, next - clipScroll, dt,
                                dp(9000f))
                            clipLastMoveY = y; clipLastMoveMs = nowMs
                            if (next != clipScroll) {
                                clipScroll = next
                                invalidateClipList()
                            }
                        }
                    }
                    (swiping || swipeCandidate) && !longPressFired &&
                        alternates.isEmpty() -> {
                        // Glide tracking. Before the start gate this
                        // is still a tap: pressed follows the finger
                        // (slide correction) and long-press can fire
                        // if the finger stays. Past the gate, swipe
                        // owns the touch: no key commits, no popup.
                        val idx = event.findPointerIndex(swipePointerId)
                        if (idx >= 0) {
                            val px = event.getX(idx); val py = event.getY(idx)
                            recordGlideEvent(event,idx,allowEngage=true)
                            if (!swiping) {
                                val k = keyAt(px, py,tapHint=true)
                                if (k != null && k != pressed && k.def.code != Layouts.BACK) {
                                    pressed = k
                                    handler.removeCallbacks(longPressRunnable)
                                    handler.postDelayed(longPressRunnable,longPressDelayMs)
                                }
                            }
                            lastTouchX = px; lastTouchY = py
                            invalidate()
                            return true
                        }
                    }
                    pressed != null && !longPressFired -> {
                        val k = keyAt(x, y)
                        if (k != null && k != pressed && k.def.code != Layouts.BACK) {
                            pressed = k
                            handler.removeCallbacks(longPressRunnable)
                            handler.postDelayed(longPressRunnable, longPressDelayMs)
                            invalidate()
                        }
                    }
                }
                lastTouchX = x; lastTouchY = y
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(nubEngageRunnable)
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(stripLongRunnable)
                handler.removeCallbacks(clipLongRunnable)
                backspaceRepeating = false
                editRepeatAction = null
                handler.removeCallbacks(repeatRunnable)
                val cancelled = event.actionMasked == MotionEvent.ACTION_CANCEL
                if (!cancelled && page == Page.EMOJI && panelMoved &&
                    !emojiThumbDragging &&
                    abs(emojiVelocity) > dp(280f)) {
                    handler.post(emojiFlingRunnable)
                }
                if (!cancelled && stripMoved &&
                    abs(stripVelocity) > dp(280f)) {
                    stripFlinging = true
                    handler.post(stripFlingRunnable)
                }
                if (!cancelled && page == Page.CLIPBOARD &&
                    clipDragActive && panelMoved &&
                    abs(clipVelocity) > dp(280f) &&
                    event.eventTime - clipLastMoveMs <= 80L) {
                    handler.post(clipFlingRunnable)
                } else if (page == Page.CLIPBOARD) {
                    clipVelocity = 0f
                }
                clipDragActive = false
                emojiThumbDragging = false
                emojiGridTouchActive = false
                // Drag end/cancel never hides the keyboard. No hide
                // call exists in any cursor path (grep-audited).
                val wasNub = nubPotential
                val wasSpace = spaceCursorMode
                var releaseRecorded = false
                if (!cancelled && !wasNub && !wasSpace && swipeCandidate && !swiping && !longPressFired && alternates.isEmpty()) {
                    val ownerIndex=event.findPointerIndex(swipePointerId)
                    if (ownerIndex>=0 && glideOwnerLifted(swipePointerId,event.getPointerId(event.actionIndex),false)) {
                        recordGlideEvent(event,ownerIndex,release=true,allowEngage=true)
                        releaseRecorded = true
                    }
                }
                val wasSwipe = swiping
                val wasEngaged = cursor.engaged
                if (wasSwipe) {
                    // Lift commits the glide (service decodes);
                    // cancel commits nothing. Either way no letter
                    // key fires for this touch.
                    val ownerIndex=event.findPointerIndex(swipePointerId)
                    if (ownerIndex>=0 && glideOwnerLifted(swipePointerId,event.getPointerId(event.actionIndex),cancelled)) {
                        finishGlide(event,ownerIndex,releaseRecorded)
                    } else listener?.onDiag("swipe cancel or non-owner up, no commit")
                }
                if (wasNub || wasSpace) countSuppressedKey(x, y)
                if (wasNub) {
                    listener?.onDiag(
                        (if (cancelled)
                            "nub ACTION_CANCEL, cursor mode ends only"
                        else if (wasEngaged) "nub drag end up"
                        else "nub tap (no-op)") +
                        " heldMs=${System.currentTimeMillis() - nubDownMs}" +
                        " pointers=${event.pointerCount}" +
                        " suppressedKeys=$nubSuppressedKeys commits=0 " +
                        nubPosTag(x, y))
                }
                if (wasSpace) listener?.onDiag(
                    (if (cancelled) "space cursor cancel, keyboard kept open"
                    else "space cursor end") +
                    " suppressedKeys=$nubSuppressedKeys commits=0 " +
                    nubPosTag(x, y))
                if (wasNub || wasSpace) {
                    stopEdgeRepeat(if (cancelled) "cancel" else "up")
                    lastCursorEndReason =
                        (if (wasNub) "nub-" else "space-") +
                        (if (cancelled) "cancel"
                         else if (wasEngaged) "drag-end-up" else "tap-up")
                    lastCursorEndAtMs = System.currentTimeMillis()
                }
                cursor.end(if (cancelled) CursorDragEnd.CANCEL
                    else CursorDragEnd.UP)
                releaseTouch()
                if (!cancelled && !wasNub && !wasSpace && !wasSwipe) {
                    when {
                        alternates.isNotEmpty() -> {
                            explicitAlternateGeometry?.let { g ->
                                alternateSel=baseAlternateGesture?.pick(x,dp(8f),g) ?: alternateSel
                            }
                            val selected = alternates[alternateSel]
                            if (languageMenuOptions.isNotEmpty()) {
                                languageMenuOptions.getOrNull(alternateSel)?.let {
                                    listener?.onKey("LANG_PICK:" + it.code)
                                }
                            } else if (w10SymbolMenu) when (selected) {
                                "123" -> listener?.onKey(Layouts.NUMPAD)
                                "←" -> listener?.onKey("W10_PLACE_LEFT")
                                "↔" -> listener?.onKey("W10_PLACE_CENTER")
                                "→" -> listener?.onKey("W10_PLACE_RIGHT")
                                "⚙" -> listener?.onToolbar(TB_SETTINGS)
                            } else listener?.onText(selected)
                        }
                        longPressFired -> Unit
                        pressedToolbar != null && !toolbarFiredOnDown -> {
                            val a = pressedToolbar!!
                            if (a == TB_ELLIPSIS) {
                                toolbarMenuOpen = ellipsisNext(
                                    toolbarMenuOpen,
                                    tappedEllipsis = true,
                                    tappedOutside = false)
                                buzz()
                            } else if (toolbarActionEnabled(a,
                                    pasteAvailable, hasSelection,
                                    passwordField, voiceEnabled)) {
                                listener?.onToolbar(a); buzz()
                            }
                        }
                        pressedPanelBtn == "REVERT" -> listener?.onRevert()
                        pressedPanelBtn == "CLIPCHIP" ->
                            listener?.onClipChip("PASTE")
                        pressedPanelBtn == "CLIPCHIP_X" ->
                            listener?.onClipChip("DISMISS")
                        pressedPanelBtn == "SHOT_ACCESS" && !stripMoved ->
                            listener?.onClipChip("PICK_SCREENSHOT")
                        pressedPanelBtn == "SHOT_ACCESS_X" && !stripMoved ->
                            listener?.onClipChip("DISMISS_SCREENSHOT_ACCESS")
                        pressedPanelBtn == "EMOJISUG" && !stripMoved ->
                            stripDownEntry?.takeIf { it in emojiSuggestions && it !in suggestions }?.let {
                                listener?.onEmojiSuggestion(it); buzz()
                            }
                        pressedPanelBtn == "SUG" && !stripMoved -> {
                            stripDownEntry?.let {
                                listener?.onSuggestion(it); buzz()
                            }
                        }
                        page == Page.UNICODE && panelDownItem != null &&
                            !unicodeMoved -> {
                            listener?.onText(panelDownItem!!)
                            listener?.onUnicodeRecent(panelDownItem!!)
                            buzz()
                        }
                        page == Page.EMOJI && panelDownItem != null && !panelMoved -> {
                            listener?.onEmoji(panelDownItem!!); buzz()
                        }
                        page == Page.CLIPBOARD && panelDownItem != null && !panelMoved ->
                            handleClipTap(x, y)
                        pressedPanelBtn != null && page == Page.CLIPBOARD ->
                            handleClipHeader(pressedPanelBtn!!, x, y)
                        pressedPanelBtn != null && page == Page.EDIT ->
                            listener?.onEditAction(pressedPanelBtn!!)
                        pressed != null -> {
                            val code = pressed!!.def.code
                            if (code != Layouts.BACK) {
                                listener?.onKey(code); buzz()
                            }
                        }
                    }
                }
                if (spaceMoveActive) {
                    if (cancelled) cancelSpacePlacement()
                    else if (floatingSpaceMove) {
                        updateSpacePosition(event.rawY)
                        setFloatingLift(floatingLiftDp, persist = true)
                    } else if (adjBottomDp != spaceMoveStartBottom) listener?.onKeyboardMove(adjBottomDp)
                }
                spaceMoveActive = false; floatingSpaceMove = false; spaceHeld = false
                pressed = null; pressedToolbar = null; pressedPanelBtn = null
                toolbarFiredOnDown = false
                spaceCandidate = false
                panelDownItem = null; clipDownTarget = null; panelDownSection = -1
                panelDownIndex = -1; alternates = emptyList(); w10SymbolMenu = false
                baseAlternateGesture=null; explicitAlternateGeometry=null
                languageMenuOptions = emptyList()
                stripDownEntry = null; stripMoved = false
                nubPointerId = -1
                resetSwipe()
                nubDragDx = 0f; nubDragDy = 0f; nubArrowDir = EdgeDir.NONE; longPressFired = false
                stripLongAction = null; clipLongAction = null
                invalidate()
                return true
            }
            else -> return true // consume everything; never leak gestures
        }
        return true
    }

    private fun handleEmojiDown(x: Float, y: Float) {
        stopEmojiMotion()
        emojiScrollActiveUntil = System.currentTimeMillis() + 900
        val tabs = emojiTabsRect()
        val sections = emojiSections()
        if (y >= tabs.top && y < tabs.bottom) {
            val grid = emojiGridRect()
            val model = emojiScrollModel()
            fun jump(sec: Int) {
                animateEmojiTo(model.sectionTops[sec]
                    .coerceAtMost(model.maxScroll(grid.height())))
                buzz()
            }
            val cells = EmojiData.tabCount(isWpReplica())
            val idx = ((x - tabs.left) / (tabs.width() / cells)).toInt()
                .coerceIn(0, cells - 1)
            val section = EmojiData.tabSection(idx)
            if (section != null) jump(section)
            else if (isWpReplica()) { listener?.onKey(Layouts.BACK); buzz() }
            invalidate(); return
        }
        panelScrollStart = emojiScroll
        emojiVelocity = 0f
        emojiLastMoveY = y
        emojiLastMoveMs = System.currentTimeMillis()
        val grid = emojiGridRect()
        // Dedicated right-edge gutter = fast scroll thumb. No cell is
        // intercepted, including the last column in one-handed mode.
        if (x >= grid.left + emojiCellsWidth(grid)) {
            emojiThumbDragging = true
            panelMoved = true
            panelDownItem = null
            val model = emojiScrollModel()
            val frac = ((y - grid.top) / grid.height()).coerceIn(0f, 1f)
            emojiScroll = frac * model.maxScroll(grid.height())
            emojiMemory.save(emojiScroll)
            invalidate(); return
        }
        val model = emojiScrollModel()
        val contentY = y - grid.top + emojiScroll
        val sec = model.sectionAt(contentY)
        val cols = emojiCols(sec)
        val col = EmojiGridGeometry.columnAt(x - grid.left, grid.width(), dp(16f), cols)
        val hit = col?.let { model.locate(contentY, it) }
        if (hit != null) {
            panelDownSection = hit.first
            panelDownIndex = hit.second
            panelDownItem = sections[hit.first].second[hit.second]
        } else {
            panelDownSection = -1; panelDownIndex = -1
            panelDownItem = null
        }
        invalidate()
    }

    private fun clipTargetAt(x: Float, y: Float): ClipboardTapTarget? {
        val list = clipListRect()
        if (!list.contains(x,y)) return null
        val layout = clipLayout()
        val contentY = y - list.top + clipScroll
        val index = layout.rowIndexAt(contentY)
        val row = clipRows().getOrNull(index) ?: return null
        val rowY = contentY - layout.tops[index]
        // Shared grid/tile geometry and card bounds match drawing exactly.
        if (row is ClipRow.Grid) {
            val col = clipPhotoGeometry().columnAt(x-list.left,rowY,row.items.size) ?: return null
            return ClipboardTapTarget(ClipboardTapAction.PASTE_PHOTO,row.items[col].id)
        }
        if (x < list.left+dp(8f) || x >= list.right-dp(8f)) return null
        return when (row) {
            is ClipRow.Item -> ClipboardTapTarget(clipboardListTapAction(false,row.isCurrent,x,
                list.right-dp(8f),density),row.entry.text)
            is ClipRow.Image -> ClipboardTapTarget(clipboardListTapAction(true,false,x,
                list.right-dp(8f),density),row.item.id)
            else -> null
        }
    }

    private fun setClipConfirmation(action: ClipboardConfirmation?) {
        if (action != null && clipboardConfirmation == null) {
            clipConfirmationScroll = clipScroll; clipScroll = 0f
        } else if (action == null) {
            clipConfirmationScroll?.let { clipScroll = it }
            clipConfirmationScroll = null
        }
        clipboardConfirmation = action
        clearClipCache(); invalidate()
    }

    private fun handleClipDown(x: Float, y: Float, eventMs: Long) {
        stopClipFling()
        clipDownTarget = null
        if (y < clipHeaderRect().bottom) {
            clipDragActive = false
            pressedPanelBtn = clipHeaderButtons().firstOrNull { it.second.contains(x,y) }
                ?.first?.takeIf(::clipControlEnabled)?.let { "CLIP_"+it.name }
            invalidate(); return
        }
        if (clipboardConfirmation != null) {
            // Tap outside confirmation cancels, never falls through to paste.
            setClipConfirmation(null); clipDragActive = false; return
        }
        clipDragActive = true
        clipLastMoveY = y
        clipLastMoveMs = eventMs
        panelScrollStart = clipScroll
        val target = clipTargetAt(x,y)
        clipDownTarget = target
        panelDownItem = target?.let {
            if (it.action == ClipboardTapAction.PASTE_PHOTO || it.action == ClipboardTapAction.DELETE_PHOTO)
                "img:"+it.value else it.value
        }
        when(target?.action) {
            ClipboardTapAction.PASTE_TEXT -> if (clipboardEntries.any { it.text == target.value }) {
                clipLongAction = { if (clipboardEntries.any { it.text == target.value })
                    listener?.onClipPin(target.value) }
                handler.postDelayed(clipLongRunnable,480L)
            }
            ClipboardTapAction.PASTE_PHOTO -> {
                clipLongAction = { if (clipImages.any { it.id == target.value })
                    setClipConfirmation(ClipboardConfirmation.DeletePhoto(target.value)) }
                handler.postDelayed(clipLongRunnable,480L)
            }
            else -> Unit
        }
        invalidate()
    }

    private fun handleClipTap(x: Float, y: Float) {
        val target = clipboardConfirmedTap(clipDownTarget,clipTargetAt(x,y),panelMoved) ?: return
        when(target.action) {
            ClipboardTapAction.PASTE_TEXT -> listener?.onClipPaste(target.value)
            ClipboardTapAction.DELETE_TEXT -> listener?.onClipDelete(target.value)
            ClipboardTapAction.PASTE_PHOTO -> listener?.onClipImagePaste(target.value)
            ClipboardTapAction.DELETE_PHOTO -> setClipConfirmation(ClipboardConfirmation.DeletePhoto(target.value))
        }
        buzz()
    }

    private fun handleClipHeader(label: String, x: Float, y: Float) {
        val control = clipHeaderButtons().firstOrNull { it.second.contains(x,y) }
            ?.first?.takeIf { "CLIP_"+it.name == label && clipControlEnabled(it) } ?: return
        when(control) {
            ClipboardControl.TEXT -> switchClipboardTab(ClipboardTab.TEXT)
            ClipboardControl.PHOTOS -> switchClipboardTab(ClipboardTab.PHOTOS)
            ClipboardControl.GIFS -> switchClipboardTab(ClipboardTab.GIFS)
            ClipboardControl.GALLERY -> if (clipboardTab == ClipboardTab.GIFS) listener?.onGifGallery() else listener?.onGallery()
            ClipboardControl.CLEAR -> setClipConfirmation(when (clipboardTab) {
                ClipboardTab.TEXT -> ClipboardConfirmation.ClearText
                ClipboardTab.PHOTOS -> ClipboardConfirmation.ClearPhotos
                ClipboardTab.GIFS -> ClipboardConfirmation.ClearGifs
            })
            ClipboardControl.CANCEL -> setClipConfirmation(null)
            ClipboardControl.CONFIRM -> {
                val action = clipboardConfirmation ?: return
                if (!action.validFor(clipboardTab)) return
                setClipConfirmation(null)
                when(action) {
                    ClipboardConfirmation.ClearText -> listener?.onClipClear(ClipboardTab.TEXT)
                    ClipboardConfirmation.ClearPhotos -> listener?.onClipClear(ClipboardTab.PHOTOS)
                    ClipboardConfirmation.ClearGifs -> listener?.onClipClear(ClipboardTab.GIFS)
                    is ClipboardConfirmation.DeletePhoto -> if (clipImages.any { it.id == action.id && clipboardImageBelongs(clipboardTab,it.mime) })
                        listener?.onClipImageDelete(action.id)
                }
            }
        }
        buzz()
    }

    private fun handleEditDown(x: Float, y: Float) {
        val grid = editGridRect(); val cols = 4; val btns = editButtons()
        val rowsN = (btns.size + cols - 1) / cols
        val cellW = grid.width() / cols; val cellH = grid.height() / rowsN
        val col = ((x - grid.left) / cellW).toInt().coerceIn(0, cols - 1)
        val row = ((y - grid.top) / cellH).toInt().coerceIn(0, rowsN - 1)
        val action = btns.getOrNull(row * cols + col)?.second ?: return
        pressedPanelBtn = action
        listener?.onDiag("cursor edit action=$action")
        if (action in setOf("LEFT", "RIGHT", "UP", "DOWN", "WORD_LEFT", "WORD_RIGHT")) {
            editRepeatAction = action
            handler.postDelayed(repeatRunnable, 420L)
        }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        if (spaceMoveActive) cancelSpacePlacement()
        stopEdgeRepeat("detached")
        voiceAnimRunning = false
        handler.removeCallbacks(voiceAnimRunnable)
        handler.removeCallbacks(nubEngageRunnable)
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(repeatRunnable)
        handler.removeCallbacks(stripLongRunnable)
        handler.removeCallbacks(clipLongRunnable)
        stopClipFling()
        closeEmojiSearch()
        emojiSearchWorker?.close(); emojiSearchWorker = null
        backspaceRepeating = false
        editRepeatAction = null
        super.onDetachedFromWindow()
    }
}
