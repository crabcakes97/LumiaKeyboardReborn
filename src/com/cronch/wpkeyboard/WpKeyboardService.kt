package com.cronch.wpkeyboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.provider.MediaStore
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.os.Bundle
import android.view.Gravity
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Original InputMethodService recreating Windows Phone (WordFlow era)
 * behavior from observation, plus modern function: clipboard text and
 * images, voice dictation, text-edit panel, learned words, and
 * manual-choose autocorrect (suggest only by default, never forced).
 * No Microsoft code or assets. Clipboard and learned words stay local.
 */
class WpKeyboardService : InputMethodService(), KeyboardView.Listener {

    private var view: KeyboardView? = null
    private var floatingRoot: FrameLayout? = null
    private var floatingRequestedDp = 0
    private var floatingWindowSized = false
    private var floatingParentHeightPx: Int? = null
    private var floatingDisplayConfig: List<Int>? = null
    private var floatingCachedSafePx = 0

    private fun supportsW10Float(v: KeyboardView): Boolean =
        isW10Mobile(v.uiMode) && v.style == KbStyle.WP

    /** Use the actual usable display and the parent's measured constraint,
     * not just Configuration.screenHeightDp (which can include system bars). */
    private fun floatingSafeDisplayPx(): Int {
        val density = resources.displayMetrics.density.coerceAtLeast(0.1f)
        val config = resources.configuration
        val key = listOf(config.screenWidthDp,config.screenHeightDp,config.orientation,
            resources.displayMetrics.densityDpi,resources.displayMetrics.heightPixels)
        if (floatingDisplayConfig == key && floatingCachedSafePx > 0) return floatingCachedSafePx
        val configured = config.screenHeightDp.takeIf { it > 0 }
            ?.let { (it * density).toInt() } ?: resources.displayMetrics.heightPixels
        if (Build.VERSION.SDK_INT >= 30) try {
            val manager = getSystemService(android.view.WindowManager::class.java)
            val metrics = manager?.maximumWindowMetrics
            if (metrics != null) {
                val safe = metrics.windowInsets.getInsetsIgnoringVisibility(
                    android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                val height = metrics.bounds.height() - safe.top - safe.bottom
                if (height > 0) {
                    floatingDisplayConfig = key
                    // IME-local Configuration height can describe the docked
                    // window rather than the full usable display on OEM builds.
                    floatingCachedSafePx = height
                    return floatingCachedSafePx
                }
            }
        } catch (_: Exception) { /* use conservative configuration fallback */ }
        floatingDisplayConfig = key
        floatingCachedSafePx = configured.coerceAtLeast(0)
        return floatingCachedSafePx
    }

    private fun floatingLimitPx(boardPx: Int): Int {
        val density = resources.displayMetrics.density.coerceAtLeast(0.1f)
        val safe = w10FloatingMaxPx(floatingSafeDisplayPx(), null, boardPx,
            kotlin.math.ceil(24f*density).toInt())
        val host = floatingParentHeightPx?.let { (it-boardPx).coerceAtLeast(0) } ?: safe
        return minOf(safe,host)
    }

    /** Keep the whole native-height keyboard visible. Only shrink its
     * transparent lifting spacer; the actual key geometry stays unchanged. */
    private fun applyFloatingPlacement(requested: Int, persist: Boolean = false): Int {
        val v = view ?: return 0
        val root = floatingRoot ?: return 0
        val density = resources.displayMetrics.density.coerceAtLeast(0.1f)
        val supported = supportsW10Float(v)
        floatingRequestedDp = if (supported) requested.coerceIn(0, 4096) else 0
        val board = v.measuredHeight
        val margin = kotlin.math.ceil(24f*density).toInt()
        val available = floatingSafeDisplayPx()
        val limit = if (supported && board > 0) w10FloatingMaxPx(available,null,board,margin) else 0
        val wanted = minOf((floatingRequestedDp*density).toInt(),limit).coerceAtLeast(0)
        // A wrap-content IME can be constrained by its previous docked height on
        // some OEMs. Request the exact safe total height while floating; the
        // system may still apply a smaller real bound, handled onMeasure below.
        if (board > 0 && (wanted > 0 || floatingWindowSized)) {
            val w = window?.window
            val target = if (wanted > 0) board + wanted else ViewGroup.LayoutParams.WRAP_CONTENT
            try {
                if (w != null && w.attributes.height != target)
                    w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, target)
                floatingWindowSized = wanted > 0
            } catch (_: Exception) { /* host measurement remains the final bound */ }
        }
        val px = wanted
        if (root.paddingBottom != px) root.setPadding(0, 0, 0, px)
        val lift = (px/density).toInt()
        v.floatingPlacementAvailable = supported
        v.floatingLiftDp = lift
        if (persist && supported) {
            Diag.log(this, "space placement: safe=$available board=$board host=$floatingParentHeightPx wanted=$wanted applied=$lift")
            floatingRequestedDp = lift
            Prefs.get(this).edit().putInt(Prefs.layoutWriteKey(Prefs.get(this), Prefs.W10_FLOAT_LIFT), lift).apply()
        }
        return lift
    }

    override fun onComputeInsets(outInsets: InputMethodService.Insets) {
        super.onComputeInsets(outInsets)
        val v = view ?: return
        val root = floatingRoot ?: return
        if (!supportsW10Float(v) || root.paddingBottom <= 0 || v.height <= 0) return
        // Do not reserve the transparent spacer (or the floating board)
        // in the target application's layout. Only the board takes touches.
        val location = IntArray(2)
        v.getLocationInWindow(location)
        val rootLocation = IntArray(2)
        root.getLocationInWindow(rootLocation)
        val contentBottom = rootLocation[1] + root.height
        outInsets.contentTopInsets = contentBottom
        outInsets.visibleTopInsets = contentBottom
        outInsets.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(location[0], location[1],
            location[0] + v.width, location[1] + v.height)
        outInsets.touchableRegion.op(rootLocation[0],rootLocation[1],
            rootLocation[0]+root.width,contentBottom,android.graphics.Region.Op.INTERSECT)
    }

    override fun onW10FloatingMove(liftDp: Int, persist: Boolean): Int =
        applyFloatingPlacement(liftDp, persist)
    private val shift = ShiftState()
    private var autoShift = false
    // Composing word (1.1.8): tracked here and sent with
    // setComposingText. 1.1.7 committed each letter then called
    // setComposingRegion, so the next commitText replaced the
    // composing region in strict editors: garbled words and a
    // selection-looking box around the last char (Kyle video).
    private var composingText = ""
    // Cursor diagnostics: input restarts during an engaged drag
    // (DPAD scroll/focus cycles in Kyle's 23:03 log) must go to
    // zero with selection-math movement.
    private var cursorDragActive = false
    private var restartsDuringDrag = 0
    private var selectionAnchor = -1
    private var lastCursorHideCheckMs = -10_000L
    private val wordLists = DictionaryLoadRegistry<KbLanguage, WordList>()
    private var activeLang: KbLanguage = KbLanguage.EN
    private val clipChip = ClipChipState()
    private var credentialField = false
    private var inlineBar: LinearLayout? = null
    private var inlineScroll: HorizontalScrollView? = null
    private val inlineGate = InlineInflationGate()
    private var inlineGeneration = 0L
    private val chipExpiry = Runnable { updateClipChipUi() }
    private var learned = LearnedWords()
    private var learnedReset = LearnedResetTracker()
    private var clipHistory = ClipboardHistory()
    @Volatile private var clipResetSeen = 0L
    private var imageHistory = ImageHistory()
    private val imageHistoryEpoch = java.util.concurrent.atomic.AtomicLong()
    private val imageHistoryLock = Any()
    private val thumbCache = LruCache<String, Bitmap>(12)
    private val recycledThumbIds = HashSet<String>()
    private val thumbFailures = ThumbFailureTracker()
    @Volatile private var thumbWarming = false
    private var recentEmojis: List<String> = emptyList()

    private var fieldAllowsSuggestions = true
    private var fieldAllowsAutocap = true
    @Volatile private var passwordField = false
    private var enterPolicy = editorEnterPolicy(0, false)
    private var multiline = false
    private var editorMimeTypes: Array<String>? = null
    private var lastSpaceMs = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var recording = false
    @Volatile private var recordingToken = 0L
    @Volatile private var transcribing = false
    private var recordThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private val pcmSamples = ArrayList<Short>(16_000 * 30)
    private var recordStartMs = 0L
    private var pendingPage: Page = Page.ALPHA
    private var lastAutoFix: Pair<String, String>? = null // original to fixed
    private val rejectedCorrectionRetry = RejectedCorrectionRetry()
    private var editorScope = EditorKeyboardScope.NORMAL
    // Swipe typing (1.1.5): last committed glide word + strip
    // alternatives. Backspace right after deletes the whole word;
    // tapping an alternative replaces it.
    private var lastSwipeWord: String? = null
    private val deferredSwipeLearning = DeferredSwipeLearning()
    private var lastSwipeAlternatives: List<String> = emptyList()
    // Decoder and its mutable index belong exclusively to the dedicated worker.
    private var swipeEngine: SwipeEngine? = null
    @Volatile private var swipeEngineList: WordList? = null
    private val swipeWorker=LatestPredictionWorker()
    private val spaceWorker=LatestPredictionWorker()
    private val glideActions=OrderedGlideGate()
    private fun deferGlideAction(action: () -> Unit): Boolean = glideActions.defer(action)
    private fun clearGlideActions() { glideActions.clear(); swipeWorker.clear(); spaceWorker.clear() }

    // Called on the main thread only when no real gesture owns the queue.
    // A subsequent real gesture may replace a pending warmup; it must never
    // be replaced by a warmup itself.
    private fun prewarmSwipe(lang: KbLanguage, list: WordList) {
        if (lang != activeLang || glideActions.pending ||
            !Prefs.swipeTyping(Prefs.get(this)) || swipeEngineList === list) return
        swipeWorker.submit { prepareSwipeEngine(list, lang == KbLanguage.EN) }
    }

    // Worker-owned decoder; publish readiness only after construction succeeds.
    private fun prepareSwipeEngine(list: WordList, english: Boolean): SwipeEngine {
        if (swipeEngine == null || swipeEngineList !== list) {
            val built = SwipeEngine(list.swipePool, if (english) SwipeRanking.ENGLISH else SwipeRanking())
            swipeEngine = built
            swipeEngineList = list
        }
        return checkNotNull(swipeEngine)
    }


    private var clipboard: ClipboardManager? = null
    private var clipListenerRegistered = false
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        onSystemClipChanged()
    }

    // Screenshot / transient-hide restore (1.1.6). HyperOS hides the
    // IME for the screenshot UI and does not bring it back; the guard
    // decides restore vs real dismissal. See ImeVisibilityGuard.
    private val visibilityGuard = ImeVisibilityGuard()
    private var mediaObserverRegistered = false
    private var focusListenerAttached = false
    private val mediaObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            // A new image landed in MediaStore: possible screenshot.
            // Signal only; no query, no contents read.
            val now = System.currentTimeMillis()
            if (visibilityGuard.visible ||
                visibilityGuard.hiddenForMs(now) in 0..8_000L) {
                visibilityGuard.onTransientSignal(
                    TransientSignal.MEDIA_IMAGE, now)
                Diag.log(this@WpKeyboardService,
                    "media image change (possible screenshot)")
            }
            if (visibilityGuard.inputActive &&
                (visibilityGuard.visible || visibilityGuard.hiddenForMs(now) in 0..8_000L)) {
                scheduleScreenshotChecks()
            }
        }
    }
    private val restoreCheck = Runnable { runRestoreCheck() }
    @Volatile private var currentEditorKey: String? = null
    private var editorKeyAtHide: String? = null
    private var editorStartedAtMs = 0L
    private var lastSeenScreenshotMark = -1L

    /**
     * Facts at hide time, to distinguish screenshot/system hide vs
     * cursor-drag close vs intentional hide-chevron/back: cursor
     * state + finger vs nav zone, screenshot mark age, signals.
     * If lastEnd is stale and cursorActive=true, the system hid us
     * mid-drag with no nub end event.
     */
    private fun hideContextTag(): String {
        val shotAt = ScreenshotMark.lastScreenshotAt(this)
        val shotAge = if (shotAt > 0L)
            System.currentTimeMillis() - shotAt else -1L
        return "[${view?.cursorDiagSnapshot() ?: "no-view"} " +
            "screenshotMarkAgeMs=$shotAge " +
            "signal=${visibilityGuard.lastSignal} " +
            "intentional=${visibilityGuard.intentionalDismiss}]"
    }

    /** Positive screenshot mark from our activities (API 34+). */
    private fun applyScreenshotMark() {
        val at = ScreenshotMark.lastScreenshotAt(this)
        val now = System.currentTimeMillis()
        if (at > lastSeenScreenshotMark) {
            lastSeenScreenshotMark = at
            if (at > 0L && at >= editorStartedAtMs && now - at in 0..8_000L)
                visibilityGuard.onTransientSignal(TransientSignal.SCREENSHOT_CALLBACK, at)
        }
    }

    private fun scheduleRestoreChecks() {
        mainHandler.removeCallbacks(restoreCheck)
        mainHandler.postDelayed(restoreCheck, 700L)
        mainHandler.postDelayed(restoreCheck, 2_400L)
    }

    private fun cancelRestoreChecks() {
        mainHandler.removeCallbacks(restoreCheck)
    }

    /** Our own activity (settings/helper/gallery) is opening. */
    private fun markIntentionalHide() {
        visibilityGuard.onIntentionalDismiss()
        cancelRestoreChecks()
    }

    private fun runRestoreCheck() {
        if (visibilityGuard.visible || !visibilityGuard.inputActive ||
            currentEditorKey == null || currentEditorKey != editorKeyAtHide ||
            passwordField || credentialField) return
        applyScreenshotMark()
        val now = System.currentTimeMillis()
        val decision = visibilityGuard.decide(now)
        val conn = currentInputConnection != null
        Diag.log(this, "restore check decision=$decision" +
            " hiddenFor=${visibilityGuard.hiddenForMs(now)}ms" +
            " signal=${visibilityGuard.lastSignal}" +
            " attempts=${visibilityGuard.attempts} conn=$conn")
        if (decision != RestoreDecision.RESTORE || !conn) return
        visibilityGuard.noteAttempt()
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                requestShowSelf(0)
            } else {
                // showWindow(boolean) on older Android, reflective so
                // Legacy (minSdk 14) can never crash on a missing API.
                javaClass.getMethod("showWindow",
                    Boolean::class.javaPrimitiveType)
                    .invoke(this, true)
            }
            Diag.log(this, "restore attempt ${visibilityGuard.attempts} sent")
        } catch (t: Throwable) {
            Diag.log(this, "restore attempt failed ${t.javaClass.simpleName}")
        }
    }

    /** Genuine input finish/unbind only; never use an idle timer or
     * ordinary window-focus loss whilst an editable field remains active. */
    private fun minimizeIfStillInactive() {
        val epoch = screenshotEpoch.get()
        mainHandler.postDelayed({
            if (epoch == screenshotEpoch.get() && !visibilityGuard.inputActive &&
                isInputViewShown) {
                markIntentionalHide()
                try { requestHideSelf(0) } catch (_: Exception) { }
            }
        }, 180L)
    }

    private fun attachWindowFocusListener() {
        if (focusListenerAttached || Build.VERSION.SDK_INT < 18) return
        try {
            val decor = window?.window?.decorView ?: return
            decor.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
                if (!hasFocus && visibilityGuard.visible) {
                    visibilityGuard.onTransientSignal(
                        TransientSignal.WINDOW_FOCUS_LOSS,
                        System.currentTimeMillis())
                    Diag.log(this, "ime window focus lost")
                }
            }
            focusListenerAttached = true
        } catch (_: Exception) { /* diagnostics only */ }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    private val livePrefsRefresh = Runnable {
        applyPrefs(); view?.invalidate(); updateSuggestions(); updateClipChipUi()
    }
    private val livePrefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in setOf(Prefs.SCREENSHOT_CHIP, Prefs.CLIP_HISTORY_ON, Prefs.SETTINGS_RESET_EPOCH)) {
            mainHandler.post { if (visibilityGuard.visible) startScreenshotPolling() }
        }
        if (key in setOf(Prefs.RETURN_AFTER_NUMBER, Prefs.NUMBER_RETURN_DELAY, Prefs.SETTINGS_RESET_EPOCH,
                Prefs.THEME, Prefs.STYLE, Prefs.UI_MODE, Prefs.LANGUAGE_ACTIVE))
            mainHandler.post { cancelNumberReturn() }
        if (key == Prefs.APP_TEXT_SUGGESTIONS) {
            mainHandler.post {
                lastPredictionStamp = null
                if (Prefs.get(this).getBoolean(Prefs.APP_TEXT_SUGGESTIONS, true)) updateSuggestions()
                else clearAppTextSuggestions()
            }
        }
        if (key == Prefs.CLIP_HISTORY_RESET_EPOCH)
            mainHandler.post { refreshClipReset() }
        if (key == Prefs.LEARN && !Prefs.learn(Prefs.get(this))) {
            mainHandler.post { sessionContext.clear(); contextMemoryScope = null }
        }
        if (key == Prefs.LEARNED_RESET_EPOCH) {
            mainHandler.post {
                refreshLearnedReset(Prefs.get(this))
                if (visibilityGuard.inputActive) updateSuggestions()
            }
        }
        if (key == Prefs.SETTINGS_RESET_EPOCH || Prefs.isLanguageSuggestionKey(key) || LayoutProfiles.scoped(key) || key in setOf(Prefs.THEME, Prefs.STYLE, Prefs.UI_MODE, Prefs.ACCENT,
            Prefs.ACCENT_CUSTOM, Prefs.GRADIENT_ACCENT, Prefs.GRADIENT_PAIR, Prefs.GRADIENT_CUSTOM,
            Prefs.CRONCH_MODE, Prefs.ONE_HAND, Prefs.SWIPE_TYPING, Prefs.CHAT_COMPATIBILITY, Prefs.ADAPTIVE_TAP, Prefs.AUTOCORRECT_MODE,
            Prefs.TOOLBAR_EMOJI, Prefs.TOOLBAR_STYLE, Prefs.TOOLBAR_MASTER,
            Prefs.TOOLBAR_ORDER, Prefs.TOOLBAR_HIDDEN, Prefs.TOOLBAR_COLLAPSED, Prefs.TOOLBAR_MENU_LEFT,
            Prefs.LANGUAGE_ACTIVE, Prefs.LANGUAGES_ENABLED, Prefs.SUGGESTIONS,
            Prefs.CLIP_SUGGESTIONS, Prefs.SCREENSHOT_CHIP, Prefs.CLIP_HISTORY_ON, Prefs.CLIP_PHOTO_GRID)) {
            mainHandler.removeCallbacks(livePrefsRefresh)
            mainHandler.post(livePrefsRefresh)
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate() {
        // Android 21+ automatically accelerates capable IME windows. For older
        // Legacy devices request the platform capability before window creation.
        // This has no dependency on the optional Whisper inference backend.
        if (Build.VERSION.SDK_INT < 21) enableHardwareAcceleration()
        super.onCreate()
        Diag.installCrashHandler(this)
        Diag.log(this, "IME", "service create pid=" +
            android.os.Process.myPid() + " mode=" +
            Prefs.uiMode(Prefs.get(this)).id + " lang=" +
            Prefs.activeLanguage(Prefs.get(this)).code)
        logLastExitReason()
        preloadSounds()
        val p = Prefs.get(this)
        Prefs.ensureBlueMigration(p)
        Prefs.ensureNumRowMigration(p)
        if (Edition.MODERN) {
            Prefs.ensureVoiceModelMigration(p)
            // Only two retired, reproducible model cache files are removed.
            Thread { try { VoiceModelsStore.pruneRetiredModelCache(this) } catch (_: Exception) {} }.start()
        }
        Prefs.autocorrectMode(p) // one-time migration to suggest only
        activeLang = Prefs.activeLanguage(p)
        learnedReset = LearnedResetTracker(Prefs.learnedResetEpoch(p))
        learned = Prefs.learnedWords(p, activeLang)
        clipResetSeen = Prefs.clipHistoryResetEpoch(p)
        clipHistory = ClipboardHistory.decode(p.getString(Prefs.CLIP_HISTORY, null))
        imageHistory = ImageHistory.decode(p.getString(Prefs.CLIP_IMAGES, null))
        recentEmojis = p.getString(Prefs.RECENT_EMOJI, "")
            ?.split("\u0001", " ")?.filter { it.isNotBlank() } ?: emptyList()
        clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
        try {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true, mediaObserver)
            mediaObserverRegistered = true
            if (Build.VERSION.SDK_INT >= 29) {
                for (volume in MediaStore.getExternalVolumeNames(this)) {
                    try {
                        contentResolver.registerContentObserver(MediaStore.Images.Media.getContentUri(volume),
                            true, mediaObserver)
                    } catch (_: Exception) { }
                }
            }
        } catch (_: Exception) { /* signal only, never fatal */ }
        // Load enabled language dictionaries in background. Old/low
        // memory phones get a capped English tier (see Logic).
        p.registerOnSharedPreferenceChangeListener(livePrefsListener)
        for (lang in Prefs.enabledLanguages(p)) loadDictionary(lang)
        if (activeLang !in Prefs.enabledLanguages(p)) loadDictionary(activeLang)
    }

    override fun onCreateInputView(): View {
        cancelNumberReturn()
        floatingRoot = null
        floatingParentHeightPx = null
        floatingDisplayConfig = null
        floatingCachedSafePx = 0
        val v = KeyboardView(this)
        v.listener = this
        view = v
        v.page = pendingPage
        applyPrefs()
        refreshClipboardUi()
        // Inline autofill chips overlay the suggestion strip.
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        inlineBar = bar
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
            addView(bar)
        }
        inlineScroll = scroll
        val root = object : FrameLayout(this) {
            override fun onMeasure(widthSpec: Int, heightSpec: Int) {
                // Re-evaluate on every resize, orientation or editor-page change.
                // Measuring the natural keyboard first prevents spacer-induced
                // clipping even before the next layout callback.
                val mode = View.MeasureSpec.getMode(heightSpec)
                floatingParentHeightPx = if (mode == View.MeasureSpec.UNSPECIFIED) null
                    else View.MeasureSpec.getSize(heightSpec).takeIf { it > 0 }
                if (supportsW10Float(v) && View.MeasureSpec.getSize(widthSpec) > 0) {
                    v.measure(View.MeasureSpec.makeMeasureSpec(View.MeasureSpec.getSize(widthSpec),
                        View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED))
                    val density = resources.displayMetrics.density.coerceAtLeast(0.1f)
                    val lift = minOf((floatingRequestedDp*density).toInt(),
                        floatingLimitPx(v.measuredHeight)).coerceAtLeast(0)
                    if (paddingBottom != lift) setPadding(0,0,0,lift)
                    v.floatingLiftDp = (lift/density).toInt()
                    v.floatingPlacementAvailable = true
                } else if (paddingBottom != 0) setPadding(0,0,0,0)
                super.onMeasure(widthSpec,heightSpec)
            }
        }
        floatingRoot = root
        root.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        window?.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        root.addView(v, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT))
        val density = resources.displayMetrics.density
        root.addView(scroll, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, (52 * density).toInt()))
        floatingRequestedDp = if (supportsW10Float(v)) Prefs.w10FloatLift(Prefs.get(this)) else 0
        applyFloatingPlacement(floatingRequestedDp)
        if (floatingRequestedDp > 0) root.post {
            if (floatingRoot === root && !v.floatingMoveInProgress)
                applyFloatingPlacement(floatingRequestedDp)
        }
        return root
    }

    private fun loadDictionary(lang: KbLanguage) {
        if (!wordLists.claim(lang)) return
        Thread {
            try {
                val t0 = System.currentTimeMillis()
                val cap = if (Edition.LEGACY && lang == KbLanguage.EN) 25_025
                    else dictionaryLineCap(Build.VERSION.SDK_INT)
                val words = assets.open(lang.asset).bufferedReader()
                    .useLines { seq -> seq.take(cap).toList() }
                // Modern English: prebuilt extended blob (1.1.11),
                // words.txt in the APK is the frequency head only.
                // Fall back to building from the full list if the
                // blob is absent (older asset layout).
                val prebuilt = if (Edition.MODERN &&
                    lang == KbLanguage.EN) try {
                    ExtendedLexicon.fromBytes(
                        assets.open("extended_blob.bin").use { it.readBytes() },
                        assets.open("extended_offsets.bin").use { it.readBytes() })
                } catch (_: Exception) { null } else null
                // Every language: 25,025 frequency tier + sorted
                // blob extended tier (2M English, 50k packs).
                // Language packs rank everyday words lower
                // (fr bonjour ~49k): wider swipe head there.
                // Map the separate supplemental assets on the dictionary
                // loader thread. A malformed or missing optional asset leaves
                // the original dictionary usable, with a diagnostic.
                val supplemental = if (Edition.MODERN &&
                    lang == KbLanguage.EN) try {
                    fun mapAsset(name: String): java.nio.ByteBuffer {
                        val fd = assets.openFd(name)
                        val start = fd.startOffset
                        val length = fd.length
                        return fd.createInputStream().use { stream ->
                            stream.channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY,
                                start, length)
                        }
                    }
                    SupplementalLexicon.fromBuffers(
                        mapAsset("supplemental_blob.lxs"),
                        mapAsset("supplemental_offsets.lxs"))
                } catch (_: Exception) { null } else null
                val list = WordList(words, WordList.FREQ_TIER,
                    if (lang == KbLanguage.EN) WordList.FREQ_TIER
                    else 60_000, prebuilt, supplemental,
                    if (lang == KbLanguage.EN) RegularEnglishNames.canonical else emptyMap())
                Diag.log(this, "DICT", "loaded lang=" + lang.name +
                    " words=" + list.size + " prebuilt=" +
                    (prebuilt != null) + " supplemental=" + list.supplementalSize + " ms=" +
                    (System.currentTimeMillis() - t0))
                wordLists.complete(lang, list)
                if (lang == KbLanguage.EN) {
                    if (Edition.MODERN) {
                        corpusContext = try {
                            val mapped = assets.openFd("context_en.ctx").use { fd ->
                                java.io.FileInputStream(fd.fileDescriptor).use { stream ->
                                    stream.channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY,
                                        fd.startOffset, fd.length)
                                }
                            }
                            CorpusContextModel.fromBuffer(mapped)
                        } catch (_: Exception) { null }
                        Diag.log(this, "DICT", "English corpus contexts=" + (corpusContext?.contextCount ?: 0))
                    }
                }
                mainHandler.post {
                    if (lang == activeLang) {
                        prewarmSwipe(lang, list)
                        updateSuggestions()
                    }
                }
            } catch (_: Exception) {
                Diag.log(this, "DICT", "load failed lang=" + lang.name)
            } finally {
                // Release an unfinished claim so a later explicit selection can retry.
                wordLists.fail(lang)
            }
        }.start()
    }

    private fun activeWordList(): WordList? = wordLists.get(activeLang)

    private fun refreshLearnedReset(p: android.content.SharedPreferences): Boolean {
        if (!learnedReset.consume(Prefs.learnedResetEpoch(p))) return false
        learned = Prefs.learnedWords(p, activeLang)
        sessionContext.clear(); contextMemoryScope = null
        deferredSwipeLearning.discard()
        lastAutoFix = null
        lastSwipeWord = null; lastSwipeAlternatives = emptyList()
        view?.revertWord = null
        view?.nextTapHints = emptySet()
        return true
    }

    private fun saveLearned() {
        val p = Prefs.get(this)
        // A clear performed in Settings must not be undone by switching
        // language or saving an old in-memory dictionary afterward.
        if (refreshLearnedReset(p)) return
        p.edit().putString(Prefs.learnedKey(activeLang), learned.encode()).apply()
    }

    /** Common transition for in-keyboard actions and external Settings changes.
     * Save old-language learning under its old key, load new-language store,
     * and never persist a selection again while observing preferences. */
    private fun transitionLanguage(lang: KbLanguage, writePrefs: Boolean,
                                   finishExistingComposition: Boolean) {
        if (lang == activeLang) return
        rejectedCorrectionRetry.clear()
        if (finishExistingComposition && composingText.isNotEmpty())
            currentInputConnection?.finishComposingText()
        composingText = ""
        lastSpaceMs = 0L
        sessionContext.clear(); contextMemoryScope = null
        deferredSwipeLearning.discard()
        lastAutoFix = null; view?.revertWord = null
        lastSwipeWord = null; lastSwipeAlternatives = emptyList()
        view?.nextTapHints = emptySet()
        voiceResultGeneration++
        stopRecording(discard = true)
        saveLearned()
        activeLang = lang
        val p = Prefs.get(this)
        learned = Prefs.learnedWords(p, lang)
        if (writePrefs) Prefs.setLanguages(p, Prefs.enabledLanguages(p), lang)
        loadDictionary(lang)
        wordLists.get(lang)?.let { prewarmSwipe(lang, it) }
        shift.onLanguageChange(); autoShift = false
    }

    override fun onCurrentInputMethodSubtypeChanged(subtype: android.view.inputmethod.InputMethodSubtype?) {
        super.onCurrentInputMethodSubtypeChanged(subtype)
        val code=subtype?.locale?.substringBefore('_')?.substringBefore('-') ?: return
        val lang=KbLanguage.values().firstOrNull{it.code==code} ?: return
        // Android can explicitly select a registered language independently of
        // the app's own language picker. Enable that selected subtype locally.
        val p=Prefs.get(this)
        val enabled=Prefs.enabledLanguages(p)
        if(lang !in enabled) Prefs.setLanguages(p,enabled+lang,lang)
        else if(lang!=Prefs.activeLanguage(p)) Prefs.setLanguages(p,enabled,lang)
        if(lang!=activeLang) {
            transitionLanguage(lang,writePrefs=false,finishExistingComposition=true)
            applyPrefs();updateSuggestions()
        }
    }

    private fun setLanguage(lang: KbLanguage) {
        if (lang == activeLang) return
        if (lang !in Prefs.enabledLanguages(Prefs.get(this))) return
        transitionLanguage(lang, writePrefs = true, finishExistingComposition = true)
        applyPrefs()
        updateSuggestions()
    }

    private fun applyPrefs() {
        val p = Prefs.get(this)
        transitionLanguage(Prefs.activeLanguage(p), writePrefs = false, finishExistingComposition = true)
        refreshClipReset()
        // When a retained input view is shown or a compatibility preference
        // changes, re-read the current editor's flags rather than using a
        // cached eligibility decision. Do not read a different editor here.
        currentInputEditorInfo?.let { info ->
            val key = (info.packageName ?: "?") + "/" + info.fieldId + "/" + info.inputType
            if (key == currentEditorKey && currentInputConnection != null) {
                val field = classifyEditorInput(info.inputType, Prefs.chatCompatibility(p), info.imeOptions)
                if (fieldAllowsSuggestions != field.suggestions) {
                    invalidatePrediction()
                    lastPredictionStamp = null
                    deferredSwipeLearning.discard()
                    sessionContext.clear()
                }
                fieldAllowsSuggestions = field.suggestions
                contextLearningAllowed = field.suggestions && !field.chatCompatibility &&
                    info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0
            }
        }
        view?.let { v ->
            v.theme = Prefs.theme(p)
            v.style = Prefs.style(p)
            v.accent = Prefs.accent(p)
            v.keyHeightDp = Prefs.keyHeightDp(p)
            v.suggestionsEnabled = Prefs.suggestionsForLanguage(p, activeLang) && fieldAllowsSuggestions
            v.editorScope = editorScope
            v.vibrationEnabled = Prefs.vibrate(p)
            v.nubEnabled = Prefs.cursorNub(p)
            v.nubSide = Prefs.nubSide(p)
            v.spaceDragEnabled = Prefs.spaceDrag(p)
            // No glide in password/email/no-suggestion fields.
            val historical = Archaeology.active(Prefs.uiMode(p), Prefs.style(p))
            v.adaptiveTapEnabled = p.getBoolean(Prefs.ADAPTIVE_TAP,true) && Prefs.autocorrectMode(p) != AutocorrectMode.OFF
            v.swipeEnabled = Prefs.swipeTyping(p) && fieldAllowsSuggestions &&
                (!historical || Archaeology.shapeWriting(Prefs.uiMode(p)))
            v.longPressDelayMs = Prefs.longPressDelayMs(p)
            v.numberRowEnabled = Prefs.numberRow(p)
            v.oneHand = Prefs.oneHand(p)
            v.passwordField = passwordField
            v.clipHistoryEnabled = Prefs.clipHistoryOn(p)
            v.clipPhotoGrid = Prefs.clipPhotoGrid(p)
            v.recentEmojis = recentEmojis
            v.shiftMode = shift.mode
            v.enterKind = enterPolicy.kind
            v.enterActionLabel = enterPolicy.customLabel
            v.language = activeLang
            v.uiMode = Prefs.uiMode(p)
            v.archaeologyComma = Prefs.archaeologyComma(p)
            v.commaChoice = Prefs.commaChoice(p)
            v.enabledLanguageChoices = Prefs.enabledLanguages(p)
            v.multipleLanguages = v.enabledLanguageChoices.size > 1
            v.spacebarMode = if (historical) Archaeology.spaceMode(v.uiMode, v.multipleLanguages, Prefs.spacebarMode(p))
                else Prefs.spacebarMode(p)
            v.toolbarStyle = Prefs.toolbarStyle(p)
            v.toolbarEmojiVisible = Prefs.toolbarEmoji(p)
            v.toolbarMaster = Prefs.toolbarMaster(p)
            v.toolbarCollapsed = Prefs.toolbarCollapsed(p)
            v.toolbarMenuLeft = Prefs.toolbarMenuLeft(p)
            v.toolbarConfig = Prefs.toolbarConfig(p)
            v.bottomEmojiKey = Prefs.bottomEmojiKey(p)
            v.metroAnim = Prefs.metroAnim(p)
            v.unicodeEnabled = Prefs.unicodePanel(p)
            v.unicodeRecents = p.getString(Prefs.UNICODE_RECENTS, "")
                ?.split("\u0001")?.filter { it.isNotEmpty() }
                ?: emptyList()
            v.gradientAccent = Prefs.gradientAccent(p)
            v.gradientPair = Prefs.gradientPair(p)
            v.spaceLangLabel = if (Prefs.enabledLanguages(p).size > 1 ||
                activeLang != KbLanguage.EN) activeLang.displayName else null
            v.applyAdjustments(p)
            if (!v.floatingMoveInProgress && floatingRoot != null)
                applyFloatingPlacement(if (supportsW10Float(v)) Prefs.w10FloatLift(p) else 0)
        }
    }

    private data class ClipboardHide(val editor: String?, val helper: Boolean, val explicitBack: Boolean)
    private var clipboardHide: ClipboardHide? = null
    private data class EmojiHide(val editor: String?, val explicitBack: Boolean)
    private var emojiHide: EmojiHide? = null
    private var currentInputClass = 1
    private val sessionContext = LocalContextRanker()
    // RAM-only contextual counts can survive ordinary fields in the same
    // application/language. Never carry counts into a different app or a
    // sensitive, non-learning editor. The current text is always reread.
    private var contextMemoryScope: String? = null
    @Volatile private var corpusContext: CorpusContextModel? = null
    private var contextLearningAllowed = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        cancelNumberReturn()
        val nextKey = info?.let { (it.packageName ?: "?") + "/" + it.fieldId + "/" + it.inputType }
        if (nextKey == null || nextKey != currentEditorKey || !restarting) clearGlideActions()
        invalidatePrediction()
        super.onStartInputView(info, restarting)
        lastPredictionStamp = null
        selectedWordCandidates = null
        screenshotEpoch.incrementAndGet()
        if (info == null || currentInputConnection == null) {
            enterPolicy = editorEnterPolicy(0, false)
            visibilityGuard.onInputFinished()
            minimizeIfStillInactive()
            return
        }
        if (!restarting || !cursorDragActive) verticalDragGate.reset()
        val inputType = info?.inputType ?: InputType.TYPE_CLASS_TEXT
        val field = classifyEditorInput(inputType, Prefs.chatCompatibility(Prefs.get(this)), info.imeOptions)
        val cls = field.inputClass
        currentInputClass = cls
        passwordField = field.password
        val uriOrEmail = field.uriOrEmail
        fieldAllowsSuggestions = field.suggestions
        fieldAllowsAutocap = field.autocap
        multiline = field.multiline
        editorMimeTypes = if (Build.VERSION.SDK_INT >= 25) info?.contentMimeTypes else null

        enterPolicy = editorEnterPolicy(info.imeOptions, multiline,
            info.actionLabel?.toString(), info.actionId)
        editorScope = field.scope
        view?.editorScope = editorScope
        if (cursorDragActive) restartsDuringDrag++
        Diag.log(this, "onStartInputView restarting=$restarting" +
            " cursorDrag=$cursorDragActive" +
            " restartsDuringDrag=$restartsDuringDrag" +
            if (uriOrEmail) " (email/url)" else "")
        Diag.log(this, "EDITOR", "type=0x" + inputType.toString(16) + " ime=0x" + info.imeOptions.toString(16) +
            " suggestions=" + field.suggestions + " chatCompatibility=" + field.chatCompatibility)
        val editorKey = (info?.packageName ?: "?") + "/" +
            (info?.fieldId ?: -1) + "/" + inputType
        val sameVisibilityEditor = editorKey == currentEditorKey
        if (!sameVisibilityEditor || passwordField || credentialField) {
            rejectedCorrectionRetry.clear()
            view?.suggestions = emptyList(); view?.emojiSuggestions = emptyList()
        }
        if (!sameVisibilityEditor || !visibilityGuard.inputActive) editorStartedAtMs = System.currentTimeMillis()
        visibilityGuard.onInputStarted(sameVisibilityEditor)
        contextLearningAllowed = fieldAllowsSuggestions && !field.chatCompatibility &&
            ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
        val contextScope = wordOrderMemoryScope(info.packageName, activeLang.code,
            contextLearningAllowed, Prefs.learn(Prefs.get(this)), field.password)
        if (contextScope == null || contextMemoryScope != contextScope) sessionContext.clear()
        contextMemoryScope = contextScope
        val sameEditorAsHide = editorKey == editorKeyAtHide
        val sameEditor = restarting || sameEditorAsHide ||
            editorKey == currentEditorKey
        if (!sameEditor) lastSpaceMs = 0L
        if (editorKey != currentEditorKey || !restarting) {
            lastKnownSelStart = info?.initialSelStart ?: -1
            lastKnownSelEnd = info?.initialSelEnd ?: -1
            selectionCaseAnchor = null
        }
        currentEditorKey = editorKey
        if (pendingHelper != null && helperOrigin != editorKey) clearHelperResult()
        // Same field restart / transient hide: keep the page the
        // user picked (letters from a numeric pad included). New
        // field: numeric classes open the pad, text never
        // inherits a leftover pad (1.1.14 trap fix).
        pendingPage = Page.valueOf(
            if (sameEditor) pageForRestart(
                (view?.page ?: pendingPage).name)
            else pageForNewInput(cls,
                (view?.page ?: pendingPage).name))
        if (passwordField && pendingPage in setOf(Page.CLIPBOARD, Page.EMOJI, Page.VOICE))
            pendingPage = Page.ALPHA
        view?.page = pendingPage
        // System returned to the field after a transient hide but
        // did not re-show us: ask, if the guard still says restore.
        if (restarting && sameEditorAsHide && !visibilityGuard.visible) {
            applyScreenshotMark()
            val nowMs = System.currentTimeMillis()
            // Log-proven HyperOS pattern: transient finish/hidden,
            // then same editor restarts. That restores even with no
            // captured signal; a different editor never does.
            val decision = visibilityGuard.decideOnRestart(nowMs)
            Diag.log(this, "restart while hidden sameEditor=" +
                "$sameEditorAsHide decision=$decision")
            if (decision == RestoreDecision.RESTORE) {
                mainHandler.postDelayed(restoreCheck, 250L)
            }
        }
        credentialField = passwordField
        clearInlineSuggestions()
        transitionLanguage(Prefs.activeLanguage(Prefs.get(this)), writePrefs = false,
            finishExistingComposition = false)
        // Restart of the same editor (system cycle) preserves
        // shift + composing; only a fresh field resets. 1.1.7
        // reset every restart, then auto-cap re-armed ONCE
        // mid-sentence when textBefore read empty.
        if (!restarting && !sameEditorAsHide) {
            shift.force(ShiftMode.OFF)
            autoShift = false
            composingText = ""
            selectionAnchor = -1
        }
        lastAutoFix = null
        deferredSwipeLearning.discard()
        lastSwipeWord = null; lastSwipeAlternatives = emptyList()
        view?.revertWord = null
        applyPrefs()
        registerClipListener()
        captureCurrentClip(showChipIfNew = true)
        if (visibilityGuard.visible) startScreenshotPolling()
        refreshClipboardUi()
        updateClipChipUi()
        updateAutoCap()
        updateSuggestions()
        mainHandler.postDelayed({ deliverHelperResult() }, 180L)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        view?.cancelSpacePlacement()
        if (floatingWindowSized) {
            try { window?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) }
            catch (_: Exception) { }
            floatingWindowSized = false
        }
        cancelNumberReturn()
        clearGlideActions()
        invalidatePrediction()
        Diag.log(this, "onFinishInputView finishing=$finishingInput" +
            " page=${view?.page} " + hideContextTag())
        stopRecording(discard = true)
        // Preserve panel for a transient hide (screenshot). Only a
        // real finish clears state and unregisters the clip listener;
        // finishingInput=false means input continues (the screenshot
        // pattern), so keep listening: a screenshot landing on the
        // clipboard is a restore signal, chip only, no window op.
        pendingPage = Page.valueOf(preservedPanelName(view?.page?.name))
        if (finishingInput) {
            visibilityGuard.onInputFinished()
            screenshotEpoch.incrementAndGet()
            cancelRestoreChecks()
            cancelScreenshotChecks()
            unregisterClipListener()
            clearInlineSuggestions()
            clipChip.dismiss(); view?.clipChipPreview = null
            view?.suggestions = emptyList()
            view?.emojiSuggestions = emptyList()
            minimizeIfStillInactive()
        }
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        view?.cancelSpacePlacement()
        cancelNumberReturn()
        clearGlideActions()
        invalidatePrediction()
        applyScreenshotMark()
        // Hide during/just after cursor drag = transient signal,
        // not NO_SIGNAL (Kyle log 23:04:10 space-cursor hide).
        if (cursorDragActive ||
            (view?.cursorDiagSnapshot()?.contains("msSinceEnd=") == true &&
             !visibilityGuard.intentionalDismiss &&
             System.currentTimeMillis() - lastCursorHideCheckMs < 3_000L)) {
            visibilityGuard.onTransientSignal(
                TransientSignal.CURSOR_DRAG, System.currentTimeMillis())
        }
        editorKeyAtHide = currentEditorKey
        val now = System.currentTimeMillis()
        emojiHide = if ((view?.page ?: pendingPage) == Page.EMOJI)
            EmojiHide(currentEditorKey, visibilityGuard.intentionalDismiss) else null
        clipboardHide = if ((view?.page ?: pendingPage) == Page.CLIPBOARD)
            ClipboardHide(currentEditorKey,pendingHelper != null && helperOrigin == currentEditorKey,visibilityGuard.intentionalDismiss)
            else null
        val decision = visibilityGuard.onHidden(now)
        mainHandler.removeCallbacks(screenshotPoll)
        Diag.log(this, "onWindowHidden decision=$decision" +
            " signal=${visibilityGuard.lastSignal}" +
            " inputActive=${visibilityGuard.inputActive}" +
            " intentional=${visibilityGuard.intentionalDismiss} " +
            hideContextTag())
        stopRecording(discard = true)
        if (view?.page == Page.VOICE) {
            view?.page = Page.ALPHA
            pendingPage = Page.ALPHA
        }
        // Even on NO_SIGNAL, check again shortly: the screenshot
        // image (MediaStore/clipboard) can land after the hide.
        if (decision == RestoreDecision.RESTORE ||
            decision == RestoreDecision.NO_SIGNAL) {
            scheduleRestoreChecks()
        }
        super.onWindowHidden()
    }

    override fun onFinishInput() {
        cancelNumberReturn()
        clearGlideActions()
        enterPolicy = editorEnterPolicy(0, false)
        invalidatePrediction()
        lastPredictionStamp = null
        deferredSwipeLearning.discard()
        rejectedCorrectionRetry.clear()
        contextLearningAllowed = false
        voiceResultGeneration++
        stopRecording(discard = true)
        selectedWordCandidates = null
        Diag.log(this, "onFinishInput")
        clearInlineSuggestions()
        visibilityGuard.onInputFinished()
        screenshotEpoch.incrementAndGet()
        cancelRestoreChecks()
        cancelScreenshotChecks()
        unregisterClipListener()
        minimizeIfStillInactive()
        super.onFinishInput()
    }

    override fun onWindowShown() {
        Diag.log(this, "onWindowShown page=${view?.page}")
        val clipboardReturn = clipboardHide
        clipboardHide = null
        val screenshot = visibilityGuard.hasRecentScreenshot(System.currentTimeMillis())
        val emojiReturn = emojiHide
        emojiHide = null
        if (emojiReturn != null && (view?.page ?: pendingPage) == Page.EMOJI) {
            pendingPage = Page.valueOf(pageAfterEmojiReopen("EMOJI", currentInputClass,
                emojiReturn.editor == currentEditorKey, screenshot, emojiReturn.explicitBack))
            view?.page = pendingPage
        }
        if (clipboardReturn != null && (view?.page ?: pendingPage) == Page.CLIPBOARD) {
            pendingPage = Page.valueOf(pageAfterClipboardReopen("CLIPBOARD", currentInputClass,
                clipboardReturn.editor == currentEditorKey,clipboardReturn.helper,
                screenshot,clipboardReturn.explicitBack))
            view?.page = pendingPage
        }
        visibilityGuard.onShown()
        if (!visibilityGuard.inputActive) minimizeIfStillInactive()
        startScreenshotPolling()
        cancelRestoreChecks()
        attachWindowFocusListener()
        super.onWindowShown()
        // A retained view may have missed changes while the window was hidden.
        // Reconcile the saved profile before drawing the restored keyboard.
        applyPrefs()
        // Restored after a transient hide: refresh strip state.
        view?.page = Page.valueOf(preservedPanelName(
            (view?.page ?: pendingPage).name))
        updateClipChipUi()
        updateSuggestions()
        // Some OEMs grant the focused IME clipboard access only after window show.
        // Retry once after focus, with the same normal permission checks.
        val editor = currentEditorKey
        mainHandler.postDelayed({
            if (visibilityGuard.visible && visibilityGuard.inputActive &&
                editor == currentEditorKey && !passwordField && view != null) {
                captureCurrentClip(showChipIfNew = true)
                refreshClipboardUi()
                scheduleScreenshotChecks()
                deliverHelperResult()
            }
        }, 180L)
    }

    override fun onUnbindInput() {
        if ((view?.page ?: pendingPage) == Page.EMOJI) {
            pendingPage = Page.ALPHA; view?.page = pendingPage
        }
        emojiHide = null
        clearGlideActions()
        invalidatePrediction()
        deferredSwipeLearning.discard()
        sessionContext.clear(); contextMemoryScope = null; contextLearningAllowed = false
        voiceResultGeneration++
        stopRecording(discard = true)
        Diag.log(this, "onUnbindInput")
        clearInlineSuggestions()
        visibilityGuard.onInputFinished()
        screenshotEpoch.incrementAndGet()
        cancelRestoreChecks()
        cancelScreenshotChecks()
        unregisterClipListener()
        minimizeIfStillInactive()
        super.onUnbindInput()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        view?.cancelSpacePlacement()
        Diag.log(this, "config change orientation=${newConfig.orientation}" +
            " densityDpi=${newConfig.densityDpi}" +
            " uiMode=${newConfig.uiMode}" +
            " screen=${newConfig.screenWidthDp}x${newConfig.screenHeightDp}dp" +
            " keyboardHidden=${newConfig.keyboardHidden}" +
            " fontScale=${newConfig.fontScale}")
        visibilityGuard.onTransientSignal(
            TransientSignal.CONFIG_CHANGE, System.currentTimeMillis())
        super.onConfigurationChanged(newConfig)
        // Survive the change in place: reapply prefs, relayout,
        // never finish input for a config change.
        applyPrefs()
        view?.requestLayout()
        view?.invalidate()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BACK -> {
                // User dismissal. Never restore after this.
                visibilityGuard.onIntentionalDismiss()
                cancelRestoreChecks()
                Diag.log(this, "back key: intentional dismiss")
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                // Half of the screenshot combo on most phones.
                visibilityGuard.onTransientSignal(
                    TransientSignal.VOLUME_KEY, System.currentTimeMillis())
                Diag.log(this, "volume-down key (possible screenshot)")
            }
            KeyEvent.KEYCODE_SYSRQ -> {
                visibilityGuard.onTransientSignal(
                    TransientSignal.SCREENSHOT_KEY, System.currentTimeMillis())
                Diag.log(this, "screenshot key")
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * Why the previous process died (1.1.10): ANR vs crash vs
     * low-memory kill vs user stop, from ApplicationExitInfo
     * (API 30+). Reason/status/timestamp only, never contents.
     * This is the evidence that separates a clipboard-panel ANR
     * (reason=6 ANR) from a recycled-bitmap crash (reason=1/2).
     */
    private fun logLastExitReason() {
        if (Build.VERSION.SDK_INT < 30) return
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE)
                as? android.app.ActivityManager ?: return
            val exits = am.getHistoricalProcessExitReasons(
                packageName, 0, 1)
            val e = exits.firstOrNull() ?: return
            val agoSec = (System.currentTimeMillis() - e.timestamp) / 1000
            Diag.log(this, "IME", "last exit reason=" + e.reason +
                " status=" + e.status + " agoSec=" + agoSec +
                " importance=" + e.importance)
        } catch (_: Exception) { /* diagnostics only */ }
    }

    override fun onTrimMemory(level: Int) {
        Diag.log(this, "IME", "trim memory level=" + level)
        super.onTrimMemory(level)
    }

    override fun onDestroy() {
        cancelNumberReturn()
        clearGlideActions(); swipeWorker.close(); spaceWorker.close()
        invalidatePrediction(); predictionWorker.close()
        imageHistoryEpoch.incrementAndGet()
        voiceResultGeneration++
        stopRecording(discard = true)
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(livePrefsListener)
        mainHandler.removeCallbacks(livePrefsRefresh)
        try { tts?.shutdown() } catch (_: Exception) { }
        tts = null; ttsReady = false
        try { soundPool?.release() } catch (_: Exception) { }
        soundPool = null; soundsReady = false
        Diag.log(this, "IME", "service destroy pid=" +
            android.os.Process.myPid() + " page=" + view?.page)
        clearHelperResult()
        clearInlineSuggestions()
        mainHandler.removeCallbacks(selectionRefresh)
        cancelRestoreChecks()
        cancelScreenshotChecks()
        unregisterClipListener()
        if (mediaObserverRegistered) {
            try { contentResolver.unregisterContentObserver(mediaObserver) }
            catch (_: Exception) { }
            mediaObserverRegistered = false
        }
        super.onDestroy()
    }

    // ---------- clipboard: text + images, local only ----------

    private fun registerClipListener() {
        if (!clipListenerRegistered) {
            clipboard?.addPrimaryClipChangedListener(clipListener)
            clipListenerRegistered = true
        }
    }

    private fun unregisterClipListener() {
        if (clipListenerRegistered) {
            clipboard?.removePrimaryClipChangedListener(clipListener)
            clipListenerRegistered = false
        }
    }

    private fun onSystemClipChanged() {
        // Android limits clipboard reads to the focused IME; this fires
        // while our keyboard is open. Password fields never capture.
        if (passwordField || credentialField) return
        if (primaryClipSensitive()) {
            clipChip.dismiss()
            refreshClipboardUi()
            updateClipChipUi()
            return
        }
        if (currentClipImageUri() != null) {
            // Screenshot copied to clipboard: restore signal + chip.
            // Chip update only; never touches the window or focus.
            visibilityGuard.onTransientSignal(
                TransientSignal.CLIP_IMAGE, System.currentTimeMillis())
            Diag.log(this, "clip changed: image (possible screenshot)")
        }
        captureCurrentClip(showChipIfNew = true, forceChip = true)
        refreshClipboardUi()
        updateClipChipUi()
    }

    private var lastScreenshotAccess: ScreenshotPhotoAccess? = null
    private var screenshotHintDismissed = false
    private fun currentScreenshotAccess(): ScreenshotPhotoAccess {
        if (Build.VERSION.SDK_INT < 23) return ScreenshotPhotoAccess.FULL
        val perm = if (Build.VERSION.SDK_INT >= 33)
            android.Manifest.permission.READ_MEDIA_IMAGES
        else android.Manifest.permission.READ_EXTERNAL_STORAGE
        val full = checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val selected = Build.VERSION.SDK_INT >= 34 &&
            checkSelfPermission(android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        return screenshotPhotoAccess(Build.VERSION.SDK_INT, full, selected)
    }
    private fun screenshotPermissionGranted(): Boolean =
        currentScreenshotAccess() == ScreenshotPhotoAccess.FULL

    private fun refreshScreenshotAccessHint() {
        val p = Prefs.get(this)
        val access = currentScreenshotAccess()
        if (lastScreenshotAccess != access) screenshotHintDismissed = false
        lastScreenshotAccess = access
        view?.screenshotAccessHint = screenshotHint(access,
            Prefs.screenshotChip(p) && Prefs.clipHistoryOn(p), passwordField || credentialField,
            Edition.MODERN, screenshotHintDismissed)
    }

    /**
     * Screenshot paste (1.1.11): newest MediaStore image, only
     * with photo permission the user granted in settings, only
     * Screenshots-folder images under a minute old, once each.
     * Stored as a private copy so the chip and clipboard panel
     * paste through the same provider/MIME path. Password
     * fields never show it. No permission, no query.
     */
    private val screenshotCheckInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val screenshotCheckPending = java.util.concurrent.atomic.AtomicBoolean(false)
    private val screenshotEpoch = java.util.concurrent.atomic.AtomicLong(0L)
    // MediaStore notifications aren't guaranteed for OEM screenshot providers.
    // Poll only while the user is actively looking at this keyboard, on a
    // background thread; cancel immediately on hide/finish and never poll
    // password fields or without the user-granted photo/history settings.
    private val screenshotPoll = object : Runnable {
        override fun run() {
            if (!visibilityGuard.visible || !visibilityGuard.inputActive || !screenshotEnabled()) return
            checkRecentScreenshot()
            mainHandler.postDelayed(this, 3000L)
        }
    }
    private fun startScreenshotPolling() {
        mainHandler.removeCallbacks(screenshotPoll)
        refreshScreenshotAccessHint()
        if (!visibilityGuard.visible || !visibilityGuard.inputActive || passwordField || !Edition.MODERN) return
        val p = Prefs.get(this)
        if (!Prefs.screenshotChip(p)) return
        when {
            !Prefs.clipHistoryOn(p) -> logScreenshotStatus("clipboard history disabled")
            currentScreenshotAccess() == ScreenshotPhotoAccess.SELECTED_ONLY ->
                logScreenshotStatus("selected photos only; manual picker available")
            !screenshotPermissionGranted() -> logScreenshotStatus("photo access denied; manual picker available")
            else -> mainHandler.post(screenshotPoll)
        }
    }
    private val screenshotRetries = ArrayList<Runnable>()
    private fun cancelScreenshotChecks() {
        mainHandler.removeCallbacks(screenshotPoll)
        screenshotRetries.forEach { mainHandler.removeCallbacks(it) }
        screenshotRetries.clear()
    }
    private fun scheduleScreenshotChecks() {
        // Reset short retry burst without stopping visible-editor polling.
        screenshotRetries.forEach { mainHandler.removeCallbacks(it) }
        screenshotRetries.clear()
        if (!screenshotEnabled()) return
        val editor = currentEditorKey
        for (delay in listOf(0L, 350L, 1200L, 2500L, 5000L)) {
            val task = Runnable {
                if (editor == currentEditorKey && visibilityGuard.inputActive &&
                    (visibilityGuard.visible || visibilityGuard.hiddenForMs(System.currentTimeMillis()) in 0..8_000L))
                    checkRecentScreenshot()
            }
            screenshotRetries.add(task)
            mainHandler.postDelayed(task, delay)
        }
    }

    private fun screenshotEnabled(): Boolean {
        val p = Prefs.get(this)
        return Edition.MODERN && Prefs.screenshotChip(p) && Prefs.clipHistoryOn(p) &&
            !passwordField && screenshotPermissionGranted()
    }

    private fun checkRecentScreenshot() {
        if (!screenshotEnabled() || view == null || view?.autofillActive == true ||
            !visibilityGuard.inputActive || !visibilityGuard.visible) return
        if (!screenshotCheckInFlight.compareAndSet(false, true)) {
            screenshotCheckPending.set(true); return
        }
        val epoch = screenshotEpoch.get()
        val historyEpoch = imageHistoryEpoch.get()
        Thread {
            try {
                val external = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val locations = mutableListOf<Pair<Uri, String?>>()
                if (Build.VERSION.SDK_INT >= 29) {
                    try {
                        for (volume in MediaStore.getExternalVolumeNames(this)) {
                            locations.add(MediaStore.Images.Media.getContentUri(volume) to volume)
                        }
                    } catch (_: Exception) { /* use ordinary external URI below */ }
                }
                // A concrete volume avoids ambiguous IDs on APIs with
                // multiple stores. Keep the aggregate URI as an OEM fallback.
                if (locations.isEmpty()) locations.add(external to null)
                val recent = ArrayList<ScreenshotCandidate>()
                val rowUris = HashMap<ScreenshotCandidate, Uri>()
                val now = System.currentTimeMillis()
                var successfulQueries = 0
                fun collect(uri: Uri, volume: String?, rich: Boolean,
                            sortByCapture: Boolean = false): Boolean {
                    val pathCol = if (Build.VERSION.SDK_INT >= 29)
                        MediaStore.Images.Media.RELATIVE_PATH else MediaStore.Images.Media.DATA
                    val basic = arrayOf(MediaStore.Images.Media._ID,
                        MediaStore.Images.Media.DATE_ADDED, MediaStore.Images.Media.MIME_TYPE,
                        MediaStore.Images.Media.DISPLAY_NAME, pathCol)
                    val columns = if (rich) basic + arrayOf(
                        MediaStore.Images.Media.DATE_TAKEN,
                        MediaStore.Images.Media.BUCKET_DISPLAY_NAME) else basic
                    return try {
                        val cursor = contentResolver.query(uri, columns, null, null,
                            (if (sortByCapture) MediaStore.Images.Media.DATE_TAKEN
                                else MediaStore.Images.Media.DATE_ADDED) + " DESC") ?: return false
                        cursor.use { c ->
                            var count = 0
                            while (count++ < 64 && c.moveToNext()) {
                                val row = ScreenshotCandidate(c.getLong(0), c.getLong(1),
                                    c.getString(2) ?: "image/png", c.getString(3), c.getString(4),
                                    if (rich) c.getLong(5) else 0L, volume,
                                    if (rich) c.getString(6) else null)
                                if (row.isScreenshot() && row.recentTime(now) != null) {
                                    recent.add(row)
                                    rowUris[row] = android.content.ContentUris.withAppendedId(uri, row.id)
                                }
                            }
                        }
                        successfulQueries++
                        true
                    } catch (_: Exception) { false }
                }
                for ((uri, volume) in locations) {
                    if (!collect(uri, volume, true)) collect(uri, volume, false)
                    else if (recent.isEmpty()) collect(uri, volume, true, sortByCapture = true)
                }
                if (recent.isEmpty() && locations.none { it.first == external }) {
                    if (!collect(external, null, true)) collect(external, null, false)
                }
                val candidate = newestScreenshotCandidate(recent, now,
                    lastScreenshotChipId, lastScreenshotVolume)
                if (candidate == null) {
                    if (successfulQueries == 0)
                        logScreenshotStatus("provider query unavailable")
                    else logScreenshotStatus("no unseen recent screenshot")
                    return@Thread
                }
                if (screenshotEpoch.get() != epoch || !screenshotEnabled()) return@Thread
                val imgUri = rowUris[candidate] ?: return@Thread
                val storedId = storeImageCopy(imgUri, candidate.mime, historyEpoch)
                if (storedId == null) {
                    logScreenshotStatus("candidate found but image copy failed")
                    return@Thread
                }
                val entry = imageHistory.find(storedId) ?: return@Thread
                val file = imageFileFor(entry)
                if (!file.isFile || file.length() == 0L) return@Thread
                val privateUri = ClipImageProvider.uriFor(file.name)
                mainHandler.post {
                    // Do not consume a screenshot while the keyboard is
                    // hidden, the editor changed, or permissions were revoked.
                    if (screenshotEpoch.get() == epoch && imageHistoryEpoch.get() == historyEpoch &&
                        visibilityGuard.inputActive &&
                        visibilityGuard.visible && screenshotEnabled() && view != null &&
                        view?.autofillActive != true) {
                        lastScreenshotVolume = candidate.volume
                        lastScreenshotChipId = candidate.id
                        showClipChipImage(privateUri, entry.mime, screenshot = true)
                        refreshClipboardUi()
                        logScreenshotStatus("screenshot chip shown")
                    }
                }
            } catch (e: Exception) {
                logScreenshotStatus("detector failed " + e.javaClass.simpleName)
            }
            finally {
                screenshotCheckInFlight.set(false)
                if (screenshotCheckPending.getAndSet(false))
                    mainHandler.postDelayed({ checkRecentScreenshot() }, 150L)
            }
        }.start()
    }

    // Status only: no filenames, paths, image bytes, or provider URIs.
    @Synchronized private fun logScreenshotStatus(status: String) {
        val now = android.os.SystemClock.uptimeMillis()
        if (status != lastScreenshotStatus || now - lastScreenshotStatusAt >= 30_000L) {
            lastScreenshotStatus = status; lastScreenshotStatusAt = now
            Prefs.get(this).edit().putString("screenshot_detector_status", status).apply()
            Diag.log(this, "CLIPBOARD", "screenshot: $status")
        }
    }
    private var lastScreenshotStatus = ""
    private var lastScreenshotStatusAt = 0L

    /** Fresh-copy chip in the strip. Contents never logged. */
    private fun showClipChipText(text: String, freshCopy: Boolean = false) {
        if (!freshCopy && clipChip.fromScreenshot && !clipChip.expired(System.currentTimeMillis())) return
        clipChip.onCopyText(text, System.currentTimeMillis())
        mainHandler.removeCallbacks(chipExpiry)
        mainHandler.postDelayed(chipExpiry, 20_500L)
        updateClipChipUi()
    }

    private fun showClipChipImage(uri: Uri, mime: String, screenshot: Boolean = false,
                                  freshCopy: Boolean = false) {
        if (!screenshot && !freshCopy && clipChip.fromScreenshot &&
            !clipChip.expired(System.currentTimeMillis())) return
        view?.clipChipThumb = null // a different screenshot must not show the old thumbnail
        clipChip.onCopyImage(uri.toString(), mime, System.currentTimeMillis(), screenshot)
        mainHandler.removeCallbacks(chipExpiry)
        mainHandler.postDelayed(chipExpiry, 20_500L)
        updateClipChipUi()
    }

    private fun updateClipChipUi() {
        val v = view ?: return
        refreshScreenshotAccessHint()
        val p = Prefs.get(this)
        val show = clipChip.visible(System.currentTimeMillis(),
            if (clipChip.fromScreenshot) Prefs.screenshotChip(p) else Prefs.clipSuggestions(p),
            Prefs.clipHistoryOn(p), passwordField) &&
            stripOwner(v.autofillActive, true, credentialField) ==
                StripOwner.CLIP_CHIP
        if (show) {
            if (clipChip.isImage && v.clipChipThumb == null) {
                val uri = Uri.parse(clipChip.imageUri)
                Thread {
                    val bmp = try {
                        contentResolver.openInputStream(uri)?.use {
                            val opts = BitmapFactory.Options()
                                .apply { inSampleSize = 8 }
                            BitmapFactory.decodeStream(it, null, opts)
                        }
                    } catch (_: Exception) { null }
                    view?.post {
                        if (clipChip.isImage && clipChip.imageUri == uri.toString()) {
                            view?.clipChipThumb = bmp
                            view?.invalidate()
                        }
                    }
                }.start()
            }
            if (!clipChip.isImage) v.clipChipThumb = null
            v.clipChipScreenshot = clipChip.fromScreenshot
            v.clipChipPreview = clipChip.preview()
        } else {
            if (clipChip.expired(System.currentTimeMillis())) clipChip.dismiss()
            v.clipChipScreenshot = false
            v.clipChipPreview = null
            v.clipChipThumb = null
        }
    }

    override fun onClipChip(action: String) {
        if (deferGlideAction { onClipChip(action) }) return
        when (action) {
            "PICK_SCREENSHOT" -> {
                if (!passwordField && !credentialField && view?.autofillActive != true &&
                    currentScreenshotAccess() != ScreenshotPhotoAccess.FULL && Edition.MODERN) {
                    screenshotHintDismissed = true
                    refreshScreenshotAccessHint()
                    onGallery()
                }
            }
            "DISMISS_SCREENSHOT_ACCESS" -> {
                screenshotHintDismissed = true; refreshScreenshotAccessHint()
            }
            "DISMISS" -> { clipChip.dismiss(); updateClipChipUi() }
            "PASTE" -> {
                val text = clipChip.text
                val uri = clipChip.imageUri
                val mime = clipChip.imageMime ?: "image/png"
                clipChip.dismiss(); updateClipChipUi()
                if (text != null) { commit(text); afterEdit() }
                else if (uri != null) pasteImage(Uri.parse(uri), mime)
            }
        }
    }

    override fun onDiag(event: String) {
        if (event.startsWith("cursor engage") ||
            event.startsWith("nub touch claimed")) {
            if (!cursorDragActive) {
                restartsDuringDrag = 0
                verticalDragGate.reset()
            }
            cursorDragActive = true
        }
        if (event.startsWith("nub drag end") ||
            event.startsWith("space cursor end") ||
            event.startsWith("nub tap") ||
            event.contains("ACTION_CANCEL")) {
            if (cursorDragActive) Diag.log(this, "CURSOR",
                "drag end restartsDuringDrag=$restartsDuringDrag")
            cursorDragActive = false
            verticalDragGate.reset()
            lastCursorHideCheckMs = System.currentTimeMillis()
        }
        // Engaged drag exited bounds: if the system then hides us
        // (log pattern: exit top, finish/hidden ~300ms later),
        // that is a transient cursor-drag close, not intentional.
        if (event.startsWith("nub exit bounds")) {
            visibilityGuard.onTransientSignal(
                TransientSignal.NUB_EXIT, System.currentTimeMillis())
        }
        Diag.log(this, event)
    }

    private fun safePrimaryClip(): android.content.ClipData? =
        try { clipboard?.primaryClip } catch (_: SecurityException) { null }
        catch (_: RuntimeException) { null }

    private fun clipSensitive(description: ClipDescription?): Boolean =
        if (Build.VERSION.SDK_INT < 24) false else try {
            description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
        } catch (_: Exception) { true }

    private fun primaryClipSensitive(): Boolean =
        if (Build.VERSION.SDK_INT < 24) false else try {
            clipSensitive(clipboard?.primaryClipDescription)
        } catch (_: Exception) { true }

    private fun clipForRead(allowSensitive: Boolean): android.content.ClipData? {
        if (!allowSensitive && primaryClipSensitive()) return null
        val clip = safePrimaryClip() ?: return null
        return clip.takeIf { allowSensitive || !clipSensitive(it.description) }
    }

    private fun currentClipText(allowSensitive: Boolean = false,
                                suppliedClip: android.content.ClipData? = null): String? {
        // No coerceToText (1.1.11): it resolves URI/intent clips
        // through the content resolver on the main thread. URI
        // items take the image path; text is capped in Logic.
        val clip = suppliedClip ?: clipForRead(allowSensitive) ?: return null
        if (!allowSensitive && clipSensitive(clip.description)) return null
        if (clip.itemCount == 0) return null
        val item = clip.getItemAt(0)
        return clipItemText(item.text?.toString(), item.htmlText,
            item.uri != null, item.intent != null)
    }

    private fun currentClipImageUri(allowSensitive: Boolean = false,
                                    suppliedClip: android.content.ClipData? = null): Pair<Uri, String>? {
        val clip = suppliedClip ?: clipForRead(allowSensitive) ?: return null
        if (!allowSensitive && clipSensitive(clip.description)) return null
        val desc = clip.description ?: return null
        for (i in 0 until desc.mimeTypeCount) {
            val mime = desc.getMimeType(i)
            if (mime.startsWith("image/") && clip.itemCount > 0) {
                val uri = clip.getItemAt(0).uri ?: return null
                return uri to mime
            }
        }
        return null
    }

    private fun captureCurrentClip(showChipIfNew: Boolean = false,
                                   forceChip: Boolean = false) {
        val p = Prefs.get(this)
        if (!autoCaptureClipAllowed(Prefs.clipHistoryOn(p),
                passwordField || credentialField, primaryClipSensitive())) return
        val clip = clipForRead(false) ?: return
        currentClipImageUri(suppliedClip = clip)?.let { (uri, mime) ->
            if (showChipIfNew) showClipChipImage(uri, mime, freshCopy = forceChip)
            val historyEpoch = imageHistoryEpoch.get()
            Thread {
                val id = storeImageCopy(uri, mime, historyEpoch) ?: return@Thread
                val entry = imageHistory.find(id) ?: return@Thread
                val file = imageFileFor(entry)
                if (!file.isFile || file.length() == 0L) return@Thread
                mainHandler.post {
                    // Replace a still-live URI chip with the durable private provider copy.
                    // Do not revive a dismissed chip or overwrite a newer clipboard copy.
                    if (imageHistoryEpoch.get() == historyEpoch && !passwordField &&
                        !credentialField && clipChip.imageUri == uri.toString() &&
                        Prefs.clipHistoryOn(Prefs.get(this)))
                        showClipChipImage(ClipImageProvider.uriFor(file.name), entry.mime)
                }
            }.start()
            return
        }
        currentClipText(suppliedClip = clip)?.let { text ->
            val isNew = clipHistory.add(text, System.currentTimeMillis())
            if (isNew) saveClipHistory()
            // Chip on a fresh copy, or on open shortly after copying
            // (new to history). Never in password fields (guarded).
            if (showChipIfNew && (isNew || forceChip)) showClipChipText(text, freshCopy = forceChip)
        }
    }

    private fun refreshClipReset() {
        val epoch = Prefs.clipHistoryResetEpoch(Prefs.get(this))
        if (epoch == clipResetSeen) return
        clipResetSeen = epoch
        clipHistory.clearHistory()
        synchronized(imageHistoryLock) {
            imageHistoryEpoch.incrementAndGet()
            for (id in imageHistory.clear()) deleteImageFile(id)
            saveImageHistory()
        }
        saveClipHistory(immediate = true)
        clipChip.dismiss(); updateClipChipUi()
        refreshClipboardUi()
    }

    private fun saveClipHistory(immediate: Boolean = false) {
        val snapshot = clipHistory.ordered()
        val generation = ClipHistoryWriteQueue.generation.incrementAndGet()
        val preferences = Prefs.get(applicationContext)
        val resetEpoch = clipResetSeen
        val work = {
            val encoded = encodeClipEntries(snapshot)
            Prefs.writeClipHistoryIfCurrent(preferences, generation, resetEpoch, encoded)
        }
        // Explicit privacy changes are applied immediately; queued old
        // encodings can never overwrite the newer generation.
        if (immediate) work() else ClipHistoryWriteQueue.executor.execute { work() }
    }

    private fun saveImageHistory(): Boolean =
        Prefs.writeClipImagesIfCurrent(Prefs.get(this), clipResetSeen, imageHistory.encode())

    private fun clipImageDir(): File = File(filesDir, "clip_images").apply { mkdirs() }

    private fun extForMime(mime: String): String = when (mime.lowercase()) {
        "image/png" -> "png"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        else -> "jpg"
    }

    /**
     * Copy a clipboard/gallery image into app-private storage.
     * Downscales big stills to max 1280px, caps stored size, dedupes by
     * content hash, caps history at 12. Returns entry id or null.
     */
    private fun imageBounds(bytes: ByteArray): Pair<Int, Int>? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null
        else bounds.outWidth to bounds.outHeight
    } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }

    private fun boundedBitmap(bytes: ByteArray, maxDimension: Int): Bitmap? {
        return try {
        val bounds = imageBounds(bytes) ?: return null
        val sample = imageSampleSize(bounds.first, bounds.second, maxDimension, 4_194_304L)
            ?: return null
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        if (bitmap.width.toLong() * bitmap.height > 4_194_304L) {
            bitmap.recycle()
            null
        } else bitmap
        } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }
    }

    @Synchronized
    private fun storeImageCopy(uri: Uri, mimeHint: String?, historyEpoch: Long): String? {
        var temp: File? = null
        return try {
            if (imageHistoryEpoch.get() != historyEpoch ||
                Prefs.clipHistoryResetEpoch(Prefs.get(this)) != clipResetSeen ||
                !Prefs.clipHistoryOn(Prefs.get(this))) return null
            val mime = (mimeHint ?: contentResolver.getType(uri) ?: "image/jpeg").lowercase()
            if (!mime.startsWith("image/")) return null
            val limit = (if (Edition.MODERN) 24 else 12) * 1024 * 1024
            val bytes = contentResolver.openInputStream(uri)?.use { readBoundedImage(it, limit) }
                ?: return null
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it) }.take(24)
            synchronized(imageHistoryLock) {
                if (imageHistoryEpoch.get() != historyEpoch ||
                    Prefs.clipHistoryResetEpoch(Prefs.get(this)) != clipResetSeen) return null
                val existing = imageHistory.find(hash)
                if (existing != null && imageFileFor(existing).isFile && imageFileFor(existing).length() > 0L) {
                    imageHistory.add(existing.copy(ts = System.currentTimeMillis()))
                    if (!saveImageHistory()) {
                        imageHistory.delete(hash); deleteImageFile(hash)
                        return null
                    }
                    view?.post { refreshClipboardUi() }
                    return hash
                }
                if (existing != null) imageHistory.delete(hash)
            }
            val storedMime = storedClipImageMime(mime, bytes.size)
            val ext = extForMime(storedMime)
            val file = File(clipImageDir(), "$hash.$ext")
            val staged = File(clipImageDir(), ".capture-" + java.util.UUID.randomUUID())
            temp = staged
            val bounds = imageBounds(bytes) ?: return null
            val safeOriginal = maxOf(bounds.first,bounds.second) <= 4096 &&
                bounds.first.toLong() * bounds.second <= 4_194_304L
            if (mime == "image/gif" && (!safeOriginal || !validLocalGifHeader(bytes))) return null
            val keepOriginal = safeOriginal && (mime == "image/gif" ||
                (storedMime == mime && bytes.size <= 2 * 1024 * 1024))
            if (keepOriginal) {
                staged.writeBytes(bytes)
            } else {
                val maxDim = 1280
                val bmp = boundedBitmap(bytes, maxDim) ?: return null
                val scale = minOf(1f, maxDim.toFloat() / maxOf(bmp.width, bmp.height))
                val out = if (scale < 1f) Bitmap.createScaledBitmap(
                    bmp, (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1), true)
                else bmp
                val ok = FileOutputStream(staged).use { fos ->
                    out.compress(
                        if (ext == "png") Bitmap.CompressFormat.PNG
                        else Bitmap.CompressFormat.JPEG, 88, fos)
                }
                if (out !== bmp) out.recycle()
                bmp.recycle()
                if (!ok) return null
            }
            if (staged.length() == 0L) return null
            synchronized(imageHistoryLock) {
                if (imageHistoryEpoch.get() != historyEpoch ||
                Prefs.clipHistoryResetEpoch(Prefs.get(this)) != clipResetSeen ||
                !Prefs.clipHistoryOn(Prefs.get(this))) return null
                if (!staged.renameTo(file)) return null
                temp = null
                thumbFailures.clear(hash)
                val evicted = imageHistory.add(ClipImageEntry(
                    hash, storedMime, System.currentTimeMillis(), file.length()))
                for (id in evicted) deleteImageFile(id)
                if (!saveImageHistory()) {
                    imageHistory.delete(hash); deleteImageFile(hash)
                    return null
                }
            }
            view?.post { refreshClipboardUi() }
            hash
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } finally { temp?.delete() }
    }

    private fun imageFileFor(entry: ClipImageEntry): File =
        File(clipImageDir(), "${entry.id}.${extForMime(entry.mime)}")

    private fun deleteImageFile(id: String) {
        clipImageDir().listFiles()?.filter { it.name.startsWith("$id.") }
            ?.forEach { it.delete() }
    }

    /** Decode one thumbnail downsampled to ~96px. Background only. */
    private fun decodeThumbnail(entry: ClipImageEntry): Bitmap? {
        val file = imageFileFor(entry)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options()
                .apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = thumbSampleSize(
                    bounds.outWidth, bounds.outHeight, 96)
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) { null }
    }

    /**
     * Prewarm/fill thumbnail cache off the UI thread. Panel
     * opens instantly with tonal placeholders; thumbs swap in
     * when decoded. Never decode on the UI thread (1.1.7 P0:
     * clipboard took seconds in Modern mode).
     */
    private fun warmThumbnails() {
        if (thumbWarming || !Edition.MODERN) return
        val entries = imageHistory.ordered()
        thumbFailures.retainOnly(entries.map { it.id })
        // Failed ids are skipped (1.1.11): a corrupt/missing file
        // used to stay "missing" forever and loop warm/refresh.
        val missing = entries.filter {
            thumbFailures.shouldWarm(it.id, cachedThumb(it.id) != null)
        }
        if (missing.isEmpty()) return
        thumbWarming = true
        Thread {
            val t0 = System.currentTimeMillis()
            var decoded = 0; var failed = 0
            for (entry in missing) {
                val bmp = decodeThumbnail(entry)
                if (bmp != null) {
                    thumbCache.put(entry.id, bmp)
                    recycledThumbIds.remove(entry.id)
                    thumbFailures.clear(entry.id); decoded++
                } else {
                    thumbFailures.markFailed(entry.id); failed++
                }
            }
            thumbWarming = false
            Diag.log(this, "CLIPBOARD", "thumbs decoded=" + decoded +
                " failed=" + failed +
                " ms=" + (System.currentTimeMillis() - t0))
            // Refresh only when something changed; a refresh with
            // nothing new would just re-enter warmThumbnails.
            if (decoded > 0) view?.post { refreshClipboardUi() }
        }.start()
    }

    /** Cached thumb or null; recycled entries evicted on sight. */
    private fun cachedThumb(id: String): Bitmap? {
        if (id in recycledThumbIds) return null
        val bmp = thumbCache.get(id) ?: return null
        if (!bitmapUsable(bmp.isRecycled, bmp.width, bmp.height)) {
            recycledThumbIds.add(id)
            Diag.log(this, "CLIPBOARD", "thumb recycled evicted")
            return null
        }
        return bmp
    }

    private fun refreshClipboardUi() {
        val v = view ?: return
        val p = Prefs.get(this)
        v.clipHistoryEnabled = Prefs.clipHistoryOn(p)
        v.clipPhotoGrid = Prefs.clipPhotoGrid(p)
        val curText = if (passwordField || credentialField) null else currentClipText()
        v.currentClip = curText
        v.clipboardEntries = if (!passwordField && !credentialField && Prefs.clipHistoryOn(p))
            clipHistory.ordered() else emptyList()
        // Cache only here: first frame never waits on decode.
        v.clipImages = if (!passwordField && !credentialField && Edition.MODERN && Prefs.clipHistoryOn(p)) {
            imageHistory.ordered().map { entry ->
                ClipImageItem(entry.id, cachedThumb(entry.id),
                    if (entry.mime.equals("image/gif", true)) "GIF · tap to paste" else "image · tap to paste",
                    entry.mime)
            }
        } else emptyList()
        if (!passwordField && !credentialField) warmThumbnails()
        val sensitiveAvailable = !passwordField && !credentialField && primaryClipSensitive() &&
            (try { clipboard?.hasPrimaryClip() == true } catch (_: Exception) { false })
        v.pasteAvailable = !passwordField && !credentialField &&
            (curText != null || currentClipImageUri() != null || sensitiveAvailable || clipHistory.size > 0)
    }

    /**
     * Paste a photo in every mode/theme (same function, era
     * styling only). MIME negotiated with the editor: direct
     * commitContent, HEIC/HEIF/WebP/PNG converted to JPEG when
     * that is what the editor takes, else copy URI + plain
     * toast. Never silent. Contents never logged.
     */
    private fun pasteImage(uri: Uri, mime: String, sensitive: Boolean = false) {
        if (passwordField || credentialField) {
            toast("Photos cannot paste into password fields.")
            return
        }
        if (Edition.LEGACY || Build.VERSION.SDK_INT < 25) {
            copyImageUriFallback(uri, mime, sensitive); return
        }
        when (imagePasteDecision(editorMimeTypes, mime)) {
            ImagePasteDecision.COMMIT ->
                commitImage(uri, mime, sensitive)
            ImagePasteDecision.CONVERT_JPEG -> {
                toast("Converting photo…")
                val targetEditor = currentEditorKey
                val targetEpoch = screenshotEpoch.get()
                Thread {
                    val converted = convertToJpegCopy(uri)
                    view?.post {
                        if (targetEditor != currentEditorKey || targetEpoch != screenshotEpoch.get() ||
                            !visibilityGuard.inputActive || !visibilityGuard.visible ||
                            passwordField || credentialField) return@post
                        if (converted != null)
                            commitImage(converted, "image/jpeg", sensitive)
                        else copyImageUriFallback(uri, mime, sensitive)
                    }
                }.start()
            }
            ImagePasteDecision.COPY_FALLBACK ->
                copyImageUriFallback(uri, mime, sensitive)
        }
    }

    private fun commitImage(uri: Uri, mime: String, sensitive: Boolean = false) {
        val ic = currentInputConnection ?: return
        val ok = try {
            val info = InputContentInfo(uri, ClipDescription("image", arrayOf(mime)), null)
            ic.commitContent(info, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
        } catch (_: Exception) { false }
        Diag.log(this, "CLIPBOARD", "photo paste mime=" + mime +
            " result=" + if (ok) "committed" else "rejected")
        if (!ok) copyImageUriFallback(uri, mime, sensitive)
        else view?.page = Page.ALPHA
    }

    private fun copyImageUriFallback(uri: Uri, mime: String, sensitive: Boolean = false) {
        if (sensitive) {
            // Original sensitive clipboard stays intact. Never republish it
            // as an ordinary clip which would enter automatic history.
            toast("This app could not receive the sensitive photo.")
            return
        }
        val copied = try {
            val cb = clipboard ?: return toast("Clipboard is unavailable.")
            cb.setPrimaryClip(android.content.ClipData.newUri(contentResolver, "image", uri))
            true
        } catch (_: Exception) { false }
        Diag.log(this, "CLIPBOARD", "photo paste mime=" + mime +
            " result=" + if (copied) "copy-fallback" else "copy-rejected")
        toast(if (copied) "Copied. Long-press to paste." else "This app could not receive the image.")
    }

    /** HEIC/HEIF/WebP/PNG to app-private JPEG (max 2048px). */
    private fun convertToJpegCopy(uri: Uri): Uri? {
        return try {
        val bytes = contentResolver.openInputStream(uri)?.use {
            readBoundedImage(it, 24 * 1024 * 1024)
        }
        val bmp = bytes?.let { boundedBitmap(it, 2048) }
        if (bmp == null) null else {
            val maxDim = 2048
            val scale = minOf(1f, maxDim.toFloat() /
                maxOf(bmp.width, bmp.height))
            val out = if (scale < 1f) Bitmap.createScaledBitmap(
                bmp, (bmp.width * scale).toInt().coerceAtLeast(1),
                (bmp.height * scale).toInt().coerceAtLeast(1), true) else bmp
            val transferDir = clipImageDir()
            val staged = transferDir.listFiles()?.filter { it.name.startsWith("converted-") }
                .orEmpty()
            if (staged.size >= 24) {
                mainHandler.post { toast("Temporary photo conversions are full. Clear temporary transfers in Typing → Clipboard.") }
                if (out !== bmp) out.recycle()
                bmp.recycle()
                return null
            }
            val name = "converted-" +
                System.currentTimeMillis() + ".jpg"
            val file = File(clipImageDir(), name)
            val success = FileOutputStream(file).use {
                out.compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
            if (out !== bmp) out.recycle()
            bmp.recycle()
            if (success) ClipImageProvider.uriFor(name) else { file.delete(); null }
        }
        } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }
    }

    private fun pasteStoredImage(id: String) {
        val entry = imageHistory.find(id)
        if (entry == null || !imageFileFor(entry).exists()) {
            // Stale entry: drop it, plain message.
            imageHistory.delete(id)
            saveImageHistory()
            refreshClipboardUi()
            toast("That image is gone.")
            return
        }
        val uri = ClipImageProvider.uriFor(imageFileFor(entry).name)
        pasteImage(uri, entry.mime)
    }

    // ---------- helpers ----------

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun textBefore(n: Int = 64): String =
        currentInputConnection?.getTextBeforeCursor(n, 0)?.toString() ?: ""

    private fun textAfter(n: Int = 8): String =
        currentInputConnection?.getTextAfterCursor(n, 0)?.toString() ?: ""

    private var lastSoundMs = 0L

    /**
     * Key sound only (1.1.10). Exactly one haptic dispatch per
     * key event: KeyboardView.buzz() (short KEYBOARD_TAP). The
     * old path also vibrated here, so toolbar/suggestion/clip
     * taps double-fired haptics and superseded each other
     * (CANCELLED_SUPERSEDED in Kyle's logcat, ~134ms sequences).
     */
    private fun feedback(role: KeySoundRole = KeySoundRole.TAP) {
        val p = Prefs.get(this)
        val now = System.currentTimeMillis()
        val pack = Prefs.soundPack(p)
        val volume = Prefs.soundVolume(p)
        if (keySoundAudible(Prefs.sound(p), pack, volume) &&
            feedbackDue(now, lastSoundMs, 35L)) {
            lastSoundMs = now
            playSoundPack(pack, volume, role)
        }
    }

    private var lastActionLogMs = 0L

    /** Main-thread time per keyboard action, slow ones logged. */
    private inline fun timedAction(name: String, block: () -> Unit) {
        val t0 = System.nanoTime()
        block()
        val ms = (System.nanoTime() - t0) / 1_000_000L
        val now = System.currentTimeMillis()
        if (ms >= 16L && now - lastActionLogMs >= 2_000L) {
            lastActionLogMs = now
            Diag.log(this, "IME", "action " + name +
                " mainThreadMs=" + ms)
        }
    }

    private fun updateAutoCap() {
        // Mid-word composing: auto-cap never re-arms. Sentence
        // start only, judged on committed text before the word.
        if (composingText.isNotEmpty()) { view?.shiftMode = shift.mode; return }
        val p = Prefs.get(this)
        val beforeMode = shift.mode
        if (!fieldAllowsAutocap || !Prefs.autocap(p)) {
            if (autoShift) { shift.force(ShiftMode.OFF); autoShift = false }
        } else if (shift.mode == ShiftMode.OFF || autoShift) {
            val want = shouldAutoCap(textBefore())
            if (want && shift.mode == ShiftMode.OFF) {
                shift.force(ShiftMode.ONCE); autoShift = true
            } else if (!want && autoShift) {
                shift.force(ShiftMode.OFF); autoShift = false
            }
        }
        if (shift.mode != beforeMode) Diag.log(this, "COMPOSE",
            "shift $beforeMode->${shift.mode} autoCap=$autoShift " +
            "composingLen=${composingText.length}")
        view?.shiftMode = shift.mode
    }

    /** Word being typed: composing tracker first, else editor. */
    private fun typedWord(before: String = textBefore(160)): String =
        if (composingWholeWord(composingText, before)) composingText
        else currentWord(before)

    /** Finish composing into committed text (no-op if none). */
    private fun finishComposing(reason: String) {
        guardStaleComposing(reason)
        if (composingText.isEmpty()) return
        val w = composingText; composingText = ""
        val beforeForContext = if (reason == "enter") textBefore(160) else ""
        if (currentInputConnection?.finishComposingText() == true && reason == "enter")
            observeTypedWord(w, beforeForContext = beforeForContext)
        Diag.log(this, "COMPOSE",
            "finish reason=$reason len=${w.length} shift=${shift.mode}")
    }

    /**
     * Drop stale composing after an external cursor move (tap
     * an earlier word). finishComposingText commits the old
     * word in place; the tracker clears so typing, backspace,
     * and suggestions act at the tapped cursor, not the old
     * composing region.
     */
    private fun guardStaleComposing(reason: String) {
        if (composingText.isEmpty()) return
        if (passwordField || credentialField) {
            composingText = ""
            currentInputConnection?.finishComposingText()
            return
        }
        if (composingWholeWord(composingText,
                textBefore(maxOf(160, composingText.length + 1)))) return
        val len = composingText.length; composingText = ""
        currentInputConnection?.finishComposingText()
        Diag.log(this, "COMPOSE",
            "stale composing finished reason=$reason len=$len")
    }

    /**
     * Append one typed char. Letters/apostrophe grow the
     * composing word via setComposingText (underline, cursor
     * after word, no selection box). Anything else commits
     * composing + char together. Password/URL/email and
     * no-suggestion fields commit directly, no composing.
     */
    /** Boundary capitalization is deliberately independent of the prediction engine.
     * Only replace the exact current token, after rechecking surrounding text. */
    private fun commitEnglishPronounBoundary(ic: InputConnection, boundary: String,
                                             knownBefore: String? = null): Boolean {
        if (activeLang != KbLanguage.EN || !fieldAllowsAutocap || !Prefs.autocap(Prefs.get(this)) ||
            editorScope != EditorKeyboardScope.NORMAL || passwordField || credentialField ||
            view?.hasSelection == true) return false
        if (boundary.length > 1 || (boundary.isNotEmpty() && boundary[0].isLetterOrDigit()) ||
            (composingText.isNotEmpty() && !composingText.startsWith("i") && composingText.length > 2)) return false
        val before = knownBefore ?: textBefore(160)
        // Fast path avoids additional editor IPC for ordinary words.
        if (englishPronounAtBoundary(before, "", boundary) == null) return false
        val after = ic.getTextAfterCursor(2, 0)?.toString() ?: return false
        val capitalized = englishPronounAtBoundary(before, after, boundary) ?: return false
        val old = before.takeLast(capitalized.length)
        if (currentInputConnection !== ic || textBefore(160) != before ||
            !ic.getSelectedText(0).isNullOrEmpty()) return false
        if (!replaceEditorSuffix(ic, old, capitalized + boundary)) return false
        observeTypedWord(capitalized, beforeForContext = before)
        return true
    }

    private fun typeChar(out: String): Boolean {
        val ic = currentInputConnection ?: return false
        if (passwordField || credentialField) {
            guardStaleComposing("secure type")
            return ic.commitText(out, 1)
        }
        guardStaleComposing("type")
        val wordChar = out.length == 1 &&
            (out[0].isLetter() || out[0] == '\'')
        if (wordChar && fieldAllowsSuggestions && !passwordField && !credentialField) {
            // Joining an existing committed prefix (e.g. D, Space, Back,
            // O) must not underline only the O and predict "ong". Keep the
            // committed prefix untouched, append at the actual cursor, and
            // let typedWord()/replacement read the complete lexical prefix.
            if (!composeFreshWordChar(composingText,
                    if (composingText.isEmpty()) textBefore(160) else "")) {
                val ok = ic.commitText(out, 1)
                Diag.log(this, "COMPOSE", "committed word continuation")
                return ok
            }
            val prior = composingText
            composingText += out
            if (!ic.setComposingText(composingText, 1)) {
                val w = composingText
                composingText = ""
                // Some editors reject the composing request with the prefix
                // already committed. Never append the whole typed word again.
                if (!ic.finishComposingText()) return false
                val before = textBefore(maxOf(160,w.length+1))
                val visible = currentWord(before)
                val ok = when {
                    visible == w -> true
                    visible == prior -> ic.commitText(out,1)
                    else -> false
                }
                Diag.log(this, "COMPOSE",
                    "editor rejected composing, literal fallback len=${w.length}")
                return ok
            }
            return true
        } else {
            if (commitEnglishPronounBoundary(ic, out)) return true
            // Punctuation right after a swipe word: drop the
            // auto-space so it reads "word." not "word ." (1.1.13).
            if (composingText.isEmpty() &&
                swipePunctTrimsSpace(textBefore(), lastSwipeWord, out)) {
                ic.deleteSurroundingText(1, 0)
                lastSwipeWord = null; lastSwipeAlternatives = emptyList()
            }
            val w = composingText
            val beforeForContext = if (w.isNotEmpty()) textBefore(160) else ""
            if (w.isNotEmpty() && !ic.finishComposingText()) return false
            composingText = ""
            val committed = ic.commitText(out, 1)
            if (committed && w.isNotEmpty() &&
                out.any { !it.isLetterOrDigit() && it != '\'' && it != '’' })
                observeTypedWord(w, beforeForContext = beforeForContext)
            if (w.isNotEmpty()) Diag.log(this, "COMPOSE",
                "commit punct len=${w.length} shift=${shift.mode}")
            return committed
        }
    }

    /**
     * Strip contents: suggestions only, no keep/original slot (1.1.1).
     * Corrections first, then completions. Manual choose preserved:
     * space keeps the typed word exactly, tap a suggestion to take it.
     */
    private var emojiMatch: EmojiKeywords.Match? = null
    private var selectedWordCandidates: SelectedWordCandidates? = null

    /** Original behavior contract: a single explicitly selected misspelling
     * offers manual corrections, not generic next-word suggestions. */
    private fun refreshSelectedWordSuggestions(p: android.content.SharedPreferences, v: KeyboardView) {
        selectedWordCandidates = null
        v.suggestions = emptyList(); v.emojiSuggestions = emptyList()
        if (passwordField || credentialField || !fieldAllowsSuggestions ||
            !Prefs.suggestionsForLanguage(p,activeLang) ||
            !Archaeology.active(Prefs.uiMode(p),Prefs.style(p))) return
        val ic = currentInputConnection ?: return
        val start = minOf(lastKnownSelStart,lastKnownSelEnd)
        val end = maxOf(lastKnownSelStart,lastKnownSelEnd)
        val literal = ic.getSelectedText(0)?.toString() ?: return
        if (start < 0 || end - start != literal.length || !selectedWordToken(literal)) return
        val list = activeWordList() ?: return
        val learnedSet = if (Prefs.learn(p)) learned.learned().toSet() else emptySet()
        val english = activeLang == KbLanguage.EN
        val allowOffensive = Prefs.allowOffensive(p)
        val corrections = if (Prefs.autocorrectMode(p)==AutocorrectMode.OFF) emptyList() else
            list.corrections(literal,learnedSet,8,allowOffensive,
                english && Prefs.slangDict(p),english && Prefs.techDict(p),
                Prefs.racialSlurPredictions(p),Prefs.correctionAdjacency(p,activeLang))
                .filter { selectedWordToken(it) && it != literal && !MatureLexicon.containsToken(it) }
        val choices = corrections.toMutableList()
        if (corrections.isNotEmpty()) choices.add(0,literal)
        if (Prefs.learn(p) && contextLearningAllowed &&
            offerAddWord(literal,list.contains(literal),literal.lowercase() in learnedSet))
            choices.add("+"+literal)
        if (choices.isEmpty()) return
        val distinct = choices.distinct().take(10)
        selectedWordCandidates = SelectedWordCandidates(currentEditorKey,start,end,literal,distinct)
        v.suggestions = distinct
    }

    private val predictionWorker = LatestPredictionWorker()
    private var predictionGeneration = 0L
    private fun invalidatePrediction() {
        predictionGeneration++; predictionWorker.clear()
        view?.predictionPending = false
    }
    private var lastPredictionStamp: Long? = null

    private fun clearAppTextSuggestions() {
        invalidatePrediction()
        lastPredictionStamp = null
        emojiMatch = null
        selectedWordCandidates = null
        view?.suggestions = emptyList()
        view?.emojiSuggestions = emptyList()
        view?.nextTapHints = emptySet()
    }

    private fun updateSuggestions(editorBefore: String? = null) {
        if (glideActions.pending) return
        invalidatePrediction()
        lastPredictionStamp = null
        emojiMatch = null
        guardStaleComposing("suggestions")
        val p = Prefs.get(this)
        refreshLearnedReset(p)
        val v = view ?: return
        v.nextTapHints = emptySet()
        val sourceBefore = editorBefore ?: if (v.screenshotAccessHint != null) textBefore(160) else null
        v.screenshotHintWordActive = v.screenshotAccessHint != null && typedWord(sourceBefore ?: "").isNotEmpty()
        if (v.hasSelection) { refreshSelectedWordSuggestions(p,v); return }
        selectedWordCandidates = null
        if (!fieldAllowsSuggestions || !Prefs.suggestionsForLanguage(p, activeLang)) {
            v.suggestions = emptyList()
            v.emojiSuggestions = emptyList()
            v.suggestionsEnabled = false
            return
        }
        v.suggestionsEnabled = true
        if (lastAutoFix != null) return // revert chip owns the strip
        // Swipe alternatives own the strip while the glide word is
        // still right before the cursor (shift tap keeps them).
        val swipeWord = lastSwipeWord
        if (swipeWord != null &&
            (textBefore(swipeWord.length + 1).endsWith("$swipeWord ") ||
                (textBefore(swipeWord.length).endsWith(swipeWord) &&
                    textAfter(1).startsWith(" ")))) {
            v.suggestions = lastSwipeAlternatives
            v.emojiSuggestions = emptyList()
            return
        }
        val before = sourceBefore ?: textBefore(160)
        lastPredictionStamp = editorPredictionStamp(before)
        val word = typedWord(before)
        v.screenshotHintWordActive = word.isNotEmpty()
        val profile = v.uiMode
        val style = Prefs.style(p)
        val contextEnabled = Archaeology.contextualPrediction(profile, style)
        val learn = Prefs.learn(p)
        val canLearnContext = contextEnabled && contextLearningAllowed && learn
        if (!canLearnContext) sessionContext.clear()
        val preceding = if (before.endsWith(word)) before.dropLast(word.length) else ""
        val input = PredictionInput(before,word,profile,style,
            if (style == KbStyle.WP) profile else KbUiMode.LUMIA,activeLang,shift.mode,
            contextEnabled,canLearnContext,
            if (canLearnContext) sessionContext.suggest(before,word) else emptyList(),
            if (canLearnContext) sessionContext.suggest(preceding,"") else emptyList(),
            activeWordList(),corpusContext,
            if (learn) learned.learned().toList() else emptyList(),
            Prefs.autocorrectMode(p),learn,contextLearningAllowed,Prefs.allowOffensive(p),Prefs.racialSlurPredictions(p),
            Prefs.slangDict(p),Prefs.techDict(p),Prefs.cronchMode(p),Prefs.emojiSuggestions(p),
            Prefs.correctionAdjacency(p,activeLang))
        val generation = predictionGeneration
        val editor = currentEditorKey
        val expectedPage = v.page
        v.predictionPending = true
        v.suggestions = pendingLiteralSuggestions(v.suggestions,word,input.allowOffensive,input.allowSlurs)
        v.emojiSuggestions = emptyList()
        predictionWorker.submit {
            val result = computePrediction(input)
            mainHandler.post {
                if (generation != predictionGeneration || editor != currentEditorKey ||
                    view !== v || v.hasSelection || passwordField || credentialField ||
                    !visibilityGuard.visible || !visibilityGuard.inputActive ||
                    !fieldAllowsSuggestions || v.page != expectedPage ||
                    shift.mode != input.shift || activeLang != input.lang ||
                    v.uiMode != input.profile || Prefs.style(Prefs.get(this)) != input.style ||
                    lastAutoFix != null || lastSwipeWord != null ||
                    textBefore(160) != input.before) return@post
                val current = Prefs.get(this)
                if (!Prefs.suggestionsForLanguage(current,activeLang) ||
                    Prefs.autocorrectMode(current) != input.mode ||
                    Prefs.learn(current) != input.learn ||
                    Prefs.allowOffensive(current) != input.allowOffensive ||
                    Prefs.racialSlurPredictions(current) != input.allowSlurs ||
                    Prefs.slangDict(current) != input.slang || Prefs.techDict(current) != input.tech ||
                    Prefs.cronchMode(current) != input.cronch ||
                    Prefs.emojiSuggestions(current) != input.emoji) return@post
                emojiMatch = result.emojiMatch
                v.predictionPending = false
                v.suggestions = result.suggestions
                v.emojiSuggestions = result.emojis
                v.nextTapHints = result.hints
            }
        }
    }

    private fun commit(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun afterEdit() {
        updateAutoCap()
        updateSuggestions()
    }

    private fun proposeSwipeLearning(word: String) {
        val editor = currentEditorKey ?: return
        val allowed = fieldAllowsSuggestions && contextLearningAllowed &&
            !passwordField && !credentialField && Prefs.learn(Prefs.get(this))
        deferredSwipeLearning.propose(editor,word,if (allowed) textBefore(160) else "",allowed)
    }

    private fun acceptPendingSwipe() {
        if (!deferredSwipeLearning.hasPending) return
        val editor = currentEditorKey ?: return
        val allowed = fieldAllowsSuggestions && contextLearningAllowed &&
            !passwordField && !credentialField && view?.hasSelection != true && Prefs.learn(Prefs.get(this))
        deferredSwipeLearning.accept(editor,lastSwipeWord,if (allowed) textBefore(160) else "",allowed)
            ?.let { observeTypedWord(it.lowercase()) }
    }

    private fun observeTypedWord(word: String, deliberate: Boolean = false, beforeForContext: String? = null) {
        val p = Prefs.get(this)
        refreshLearnedReset(p)
        if (' ' in word || MatureLexicon.containsToken(word)) return // no automatic learning of mature lexicon
        if (!Prefs.learn(p) || !fieldAllowsSuggestions || !contextLearningAllowed ||
            passwordField || credentialField) return
        if (!Profanity.predictionAllowed(word, Prefs.allowOffensive(p),
                Prefs.racialSlurPredictions(p))) return
        val list = activeWordList()
        if (deliberate && list?.isSupplementalOnly(word) == true) {
            // Explicitly choosing a rare completion makes that choice useful next time.
            if (learned.addNow(word)) saveLearned()
        }
        if (list?.contains(word) == true) {
            if (contextLearningAllowed && Archaeology.contextualPrediction(Prefs.uiMode(p), Prefs.style(p))) {
                sessionContext.observe(beforeForContext ?: textBefore(160), word) { candidate ->
                    list.contains(candidate) && Profanity.predictionAllowed(candidate, Prefs.allowOffensive(p), Prefs.racialSlurPredictions(p))
                }
            }
            return
        }
        learned.observe(word)
        saveLearned()
    }

    // ---------- KeyboardView.Listener ----------

    override fun onText(text: String): Unit = timedAction("onText") {
        if (deferGlideAction { onText(text) }) return@timedAction
        onTextInner(text)
    }

    private var numberReturnTask: Runnable? = null
    private fun cancelNumberReturn() {
        numberReturnTask?.let { mainHandler.removeCallbacks(it) }
        numberReturnTask = null
    }

    private fun maybeReturnAfterDigit(text: String, committed: Boolean) {
        cancelNumberReturn()
        if (!committed || text.length != 1 || text[0] !in '0'..'9') return
        val v = view ?: return
        val ic = currentInputConnection ?: return
        val editor = currentEditorKey ?: return
        val p = Prefs.get(this)
        val originPage = v.page
        if (!committed || !digitReturnEligible(Prefs.returnAfterNumber(p), originPage.name,
                editorScope, passwordField || credentialField, text)) return
        fun returnToLetters() { v.page = Page.ALPHA; pendingPage = Page.ALPHA }
        val delay = Prefs.numberReturnDelay(p)
        if (delay == 0) { returnToLetters(); return }
        val task = object : Runnable {
            override fun run() {
                if (numberReturnTask !== this) return
                if (currentEditorKey != editor || currentInputConnection !== ic || view !== v ||
                    !visibilityGuard.inputActive || !visibilityGuard.visible ||
                    v.page != originPage || !digitReturnEligible(Prefs.returnAfterNumber(Prefs.get(this@WpKeyboardService)),
                        v.page.name, editorScope, passwordField || credentialField, text)) {
                    numberReturnTask = null; return
                }
                if (v.numberReturnGestureInProgress()) {
                    mainHandler.postDelayed(this, 30L); return
                }
                numberReturnTask = null
                returnToLetters()
                updateSuggestions()
            }
        }
        numberReturnTask = task
        mainHandler.postDelayed(task, delay.toLong())
    }

    private fun maybeReturnAfterPunctuation(text: String) {
        val v = view ?: return
        if (currentInputConnection != null && returnAfterPunctuation(
                Prefs.returnAfterPunct(Prefs.get(this)),v.page.name,editorScope,
                passwordField || credentialField,text)) v.page = Page.ALPHA
    }

    private fun onTextInner(text: String) {
        if (text.length != 1 || text[0] !in '0'..'9') cancelNumberReturn()
        if (text.isNotEmpty()) acceptPendingSwipe()
        feedback()
        if (clipChip.onTyping()) updateClipChipUi()
        lastSwipeWord = null; lastSwipeAlternatives = emptyList()
        lastAutoFix = null; view?.revertWord = null
        val out = if (text.length == 1 && text[0].isLetter() && shift.isShifted &&
            text == text.lowercase()) text.uppercase() else text
        val committed = typeChar(out)
        maybeReturnAfterDigit(out, committed)
        maybeReturnAfterPunctuation(out)
        if (out.length == 1 && out[0].isLetter()) {
            shift.consumeLetter(); autoShift = false
            view?.shiftMode = shift.mode
        }
        afterEdit()
    }

    override fun onEmoji(text: String): Unit = timedAction("onEmoji") {
        if (deferGlideAction { onEmoji(text) }) return@timedAction
        onEmojiInner(text)
    }

    private fun onEmojiInner(text: String) {
        acceptPendingSwipe()
        feedback()
        lastAutoFix = null; view?.revertWord = null
        val isFace = EmojiData.isAsciiFace(text)
        finishComposing("emoji")
        val ic = currentInputConnection ?: return
        if (!ic.commitText(if (isFace) emoticonInsert(text) else text, 1)) return
        recentEmojis = pushRecentEmoji(recentEmojis, text)
        Prefs.get(this).edit()
            .putString(Prefs.RECENT_EMOJI, recentEmojis.joinToString("\u0001"))
            .apply()
        view?.recentEmojis = recentEmojis
        if (isFace && emoticonSwitchBack(
                Prefs.emoticonSwitchBack(Prefs.get(this)))) {
            pendingPage = Page.ALPHA
            view?.page = Page.ALPHA
            emojiHide = null
        }
        afterEdit()
    }

    override fun onSuggestion(word: String): Unit = timedAction("onSuggestion") {
        if (deferGlideAction { onSuggestion(word) }) return@timedAction
        onSuggestionInner(word)
    }

    /** Use real editor offsets and verified selection, without ever deleting
     * the old word first. Remote editors can acknowledge deletion but lag on
     * readback (as in the .41 ChatGPT recording), leaving a vanished token. */
    private fun replaceEditorSuffix(ic: InputConnection, original: String, out: String): Boolean {
        val editor = currentEditorKey
        val window = maxOf(160, original.length + 1)
        fun ready() = currentInputConnection === ic && editor == currentEditorKey &&
            !passwordField && !credentialField
        fun read():EditorSuffixReadback? {
            if(Build.VERSION.SDK_INT>=31) try {
                val v=ic.getSurroundingText(window,64,0)
                if(v!=null && v.offset>=0) {
                    val text=v.text.toString()
                    val a=minOf(v.selectionStart,v.selectionEnd)
                    val b=maxOf(v.selectionStart,v.selectionEnd)
                    if(a>=0 && b<=text.length && v.offset.toLong()+b<=Int.MAX_VALUE)
                        return EditorSuffixReadback(text.substring(0,a),text.substring(a,b),
                            text.substring(b),v.offset+a,v.offset+b)
                }
            } catch (_:Exception) { }
            return try {
                val e=ic.getExtractedText(android.view.inputmethod.ExtractedTextRequest()
                    .apply{hintMaxChars=window+64},0)
                val text=e?.text?.toString() ?: return null
                val a=minOf(e.selectionStart,e.selectionEnd)
                val b=maxOf(e.selectionStart,e.selectionEnd)
                if(e.startOffset<0 || a<0 || b>text.length ||
                    e.startOffset.toLong()+b>Int.MAX_VALUE) return null
                EditorSuffixReadback(text.substring(maxOf(0,a-window),a),
                    text.substring(a,b),text.substring(b,minOf(text.length,b+64)),
                    e.startOffset+a,e.startOffset+b)
            }catch(_:Exception){null}
        }
        if(!ready() || view?.hasSelection==true) return false
        // Explicit readbacks, including selection readback, are needed before
        // committing. Batch edit is deliberately avoided because remote editors
        // may defer their visible selection updates until the batch closes.
        return replaceEditorSuffixBySelection(original,out,::read,::ready,
            { val ok=ic.finishComposingText(); if(ok) composingText=""; ok },
            { a,b -> ic.setSelection(a,b) },
            { text -> ic.commitText(text,1) })
    }

    private fun onSuggestionInner(word: String) {
        if (passwordField || credentialField) return
        val chosen = selectedWordCandidates
        if (chosen != null || view?.hasSelection == true) {
            val ic = currentInputConnection ?: return
            if (chosen == null || !chosen.permits(currentEditorKey,lastKnownSelStart,
                    lastKnownSelEnd,ic.getSelectedText(0)?.toString(),word)) return
            if (word.startsWith("+")) {
                onLearnWord(chosen.literal); return
            }
            // No surrounding deletion or trailing space on selection replacement.
            guardStaleComposing("selected suggestion")
            if (currentInputConnection !== ic || !chosen.permits(currentEditorKey,
                    lastKnownSelStart,lastKnownSelEnd,ic.getSelectedText(0)?.toString(),word)) return
            if (word == chosen.literal) return
            if (ic.commitText(word,1)) {
                selectedWordCandidates=null; view?.hasSelection=false
                lastSwipeWord=null; lastSwipeAlternatives=emptyList()
                lastAutoFix=null; view?.revertWord=null
                feedback(KeySoundRole.CANDIDATE); speakReadback(word); afterEdit()
            }
            return
        }
        if (word.startsWith("+") && word.length > 1) {
            onLearnWord(word.removePrefix("+"))
            return
        }
        feedback(KeySoundRole.CANDIDATE)
        if (!word.startsWith("+")) speakReadback(word)
        val ic = currentInputConnection ?: return
        guardStaleComposing("choose suggestion")
        // Swipe alternative: replace the whole glide word.
        val swipeWord = lastSwipeWord
        val swipeTrail = if (swipeWord != null &&
            textBefore(swipeWord.length + 1).endsWith("$swipeWord ")) 1 else 0
        if (swipeWord != null && (swipeTrail == 1 ||
                (textBefore(swipeWord.length).endsWith(swipeWord) &&
                    textAfter(1).startsWith(" ")))) {
            if (!replaceEditorSuffix(ic, swipeWord + if (swipeTrail == 1) " " else "",
                    word + autoSpaceAfterWord(textAfter()))) { afterEdit(); return }
            lastSwipeAlternatives = (listOf(swipeWord) +
                lastSwipeAlternatives).filter { it != word }
            lastSwipeWord = word
            proposeSwipeLearning(word)
            view?.suggestions = lastSwipeAlternatives
            view?.emojiSuggestions = emptyList()
            updateAutoCap()
            return
        }
        deferredSwipeLearning.discard()
        lastSwipeWord = null; lastSwipeAlternatives = emptyList()
        // Replace the visible token, even if the app silently dropped composing.
        val cur = currentWord(textBefore(160))
        val inserted = if (cur.isNotEmpty()) replaceEditorSuffix(ic, cur, "$word ")
            else ic.commitText("$word ", 1)
        if (!inserted) { afterEdit(); return }
        observeTypedWord(word, deliberate = true)
        shift.consumeLetter(); autoShift = false
        lastAutoFix = null; view?.revertWord = null
        afterEdit()
    }

    override fun onLearnWord(word: String) {
        if (deferGlideAction { onLearnWord(word) }) return
        val p = Prefs.get(this)
        refreshLearnedReset(p)
        if (!fieldAllowsSuggestions || !contextLearningAllowed || !Prefs.learn(p)) return
        if (learned.addNow(word)) {
            feedback(KeySoundRole.ADD_WORD)
            saveLearned()
            toast("Learned \"$word\".")
            updateSuggestions()
        }
    }

    override fun onRevert() {
        if (deferGlideAction { onRevert() }) return
        val fix = lastAutoFix ?: return
        if (passwordField || credentialField) {
            rejectedCorrectionRetry.clear(); lastAutoFix=null; view?.revertWord=null; return
        }
        val ic = currentInputConnection ?: return
        val before = textBefore(fix.second.length + 1)
        if (before.endsWith(fix.second + " ")) {
            val p=Prefs.get(this)
            // 1709-era behavior: a deliberately rejected correction can be
            // retried once without automatic replacement, at this word start.
            // Selection must be known and collapsed; never persist or log.
            if(Prefs.style(p)==KbStyle.WP && Prefs.uiMode(p)==KbUiMode.LUMIA &&
                lastKnownSelStart==lastKnownSelEnd) {
                rejectedCorrectionRetry.record(currentEditorKey,fix.first,
                    lastKnownSelStart-fix.second.length-1)
            } else rejectedCorrectionRetry.clear()
            if (!replaceEditorSuffix(ic, fix.second + " ", fix.first + " "))
                rejectedCorrectionRetry.clear()
        } else rejectedCorrectionRetry.clear()
        lastAutoFix = null
        view?.revertWord = null
        afterEdit()
    }

    override fun onEmojiSuggestion(emoji: String) {
        if (deferGlideAction { onEmojiSuggestion(emoji) }) return
        if (passwordField || credentialField) return
        feedback(KeySoundRole.CANDIDATE)
        val ic = currentInputConnection ?: return
        guardStaleComposing("choose emoji suggestion")
        val phrase = emojiMatch?.takeIf { it.emoji == emoji && it.replaceText.any(Char::isWhitespace) }?.replaceText
        val original = phrase ?: currentWord(textBefore(160))
        val inserted = if (original.isNotEmpty()) replaceEditorSuffix(ic, original, "$emoji ")
            else ic.commitText("$emoji ", 1)
        if (!inserted) { afterEdit(); return }
        if (EmojiData.isAsciiFace(emoji) && Prefs.emoticonSwitchBack(Prefs.get(this))) {
            pendingPage = Page.ALPHA; view?.page = pendingPage; emojiHide = null
        }
        recentEmojis = pushRecentEmoji(recentEmojis, emoji)
        Prefs.get(this).edit()
            .putString(Prefs.RECENT_EMOJI, recentEmojis.joinToString("\u0001")).apply()
        view?.recentEmojis = recentEmojis
        shift.consumeLetter(); autoShift = false
        lastAutoFix = null; view?.revertWord = null
        afterEdit()
    }

    /**
     * Glide finished (1.1.5): decode against the active language
     * dictionary + learned/slang/tech/profanity extras (toggles
     * gate each list, slurs separate opt-in), commit best word +
     * space, alternatives in the strip. A tap-typed partial word
     * right before the cursor is replaced, so tap and swipe mix.
     * No candidate = no commit, never gibberish letters.
     */
    private fun glideSnapshot(ic: InputConnection): GlideEditorSnapshot {
        // API 31+ can describe text and absolute selection together, avoiding
        // stale onUpdateSelection callbacks and three separate editor queries.
        if(Build.VERSION.SDK_INT>=31) {
            try {
                val surrounding=ic.getSurroundingText(160,64,0)
                if(surrounding!=null) {
                    val text=surrounding.text.toString()
                    val start=minOf(surrounding.selectionStart,surrounding.selectionEnd)
                    val end=maxOf(surrounding.selectionStart,surrounding.selectionEnd)
                    if(start>=0 && end<=text.length) {
                        val offset=surrounding.offset.takeIf { it>=0 }
                        return GlideEditorSnapshot(text.substring(0,start),text.substring(end),
                            text.substring(start,end).takeIf { it.isNotEmpty() },
                            offset?.plus(start),offset?.plus(end))
                    }
                }
            } catch (_: Exception) { /* editor may implement the older interface */ }
        }
        return try {
            GlideEditorSnapshot(ic.getTextBeforeCursor(160,0)?.toString(),
                ic.getTextAfterCursor(64,0)?.toString(),ic.getSelectedText(0)?.toString()?.takeIf { it.isNotEmpty() })
        } catch (_: Exception) { GlideEditorSnapshot(null,null,null) }
    }

    override fun onSwipe(points: List<SwipePoint>, centers: Map<Char, SwipePoint>, unitPx: Float) {
        // Every completed gesture is ordered against all following keyboard actions.
        // These copies are immutable, independent of the now-released view path.
        val trace=points.toList(); val geometry=centers.toMap()
        if (deferGlideAction { onSwipe(trace,geometry,unitPx) }) return
        if (!fieldAllowsSuggestions || passwordField || credentialField) return
        guardStaleComposing("swipe")
        val ic=currentInputConnection ?: return
        val editor=currentEditorKey ?: return
        val activeView=view ?: return
        val snapshot=glideSnapshot(ic)
        val list=activeWordList()
        if (list == null) {
            // A gesture may finish before a cold dictionary load. Keep it in
            // the ordered gate, checking the original editor before retrying.
            val requestedLang = activeLang
            val originalComposition = composingText
            val deadline = android.os.SystemClock.elapsedRealtime() + 8000L
            val waiting = glideActions.begin()
            loadDictionary(requestedLang)
            val poll = object : Runnable {
                override fun run() {
                    if (!glideActions.current(waiting)) return
                    if (editor != currentEditorKey || currentInputConnection !== ic ||
                        view !== activeView || !visibilityGuard.inputActive || !visibilityGuard.visible ||
                        passwordField || credentialField) {
                        clearGlideActions()
                        return
                    }
                    val stillValid = activeLang == requestedLang && fieldAllowsSuggestions &&
                        composingText == originalComposition &&
                        Prefs.swipeTyping(Prefs.get(this@WpKeyboardService)) &&
                        glideEditorUnchanged(snapshot, glideSnapshot(ic))
                    if (!stillValid || android.os.SystemClock.elapsedRealtime() >= deadline) {
                        glideActions.complete(waiting) {
                            toast("Swipe not entered. Please try again.")
                            updateSuggestions()
                        }
                        return
                    }
                    if (activeWordList() != null) {
                        glideActions.complete(waiting) { onSwipe(trace, geometry, unitPx) }
                    } else mainHandler.postDelayed(this, 100L)
                }
            }
            mainHandler.post(poll)
            return
        }
        val composing=composingText
        val lang=activeLang; val english=lang==KbLanguage.EN
        val shiftAtSwipe=shift.mode
        val p=Prefs.get(this)
        refreshLearnedReset(p)
        val learn=Prefs.learn(p); val allowOffensive=Prefs.allowOffensive(p)
        val allowSlurs=Prefs.racialSlurPredictions(p)
        val slang=Prefs.slangDict(p); val tech=Prefs.techDict(p); val cronch=Prefs.cronchMode(p)
        val learnedSnapshot=if (learn && contextLearningAllowed) learned.learned().toList() else emptyList()
        val beforeSwipe=swipeContextBefore(snapshot.before.orEmpty())
        val mode=Prefs.uiMode(p); val style=Prefs.style(p)
        val contextEnabled=Archaeology.contextualPrediction(mode,style)
        val contextProfile=if(style==KbStyle.WP) mode else KbUiMode.LUMIA
        val local=if(contextEnabled && contextLearningAllowed && learn)
            sessionContext.suggest(beforeSwipe,"").toList() else emptyList()
        val corpus=if(english) corpusContext else null
        val personal=contextLearningAllowed
        invalidatePrediction()
        activeView.suggestions=emptyList(); activeView.emojiSuggestions=emptyList()
        activeView.nextTapHints=emptySet(); emojiMatch=null; selectedWordCandidates=null
        val token=glideActions.begin()
        // Bounded recovery for an unresponsive worker. A late result loses its
        // token; accepted tap actions replay in their original editor.
        val timeout=Runnable {
            if(glideActions.current(token)) {
                if(editor!=currentEditorKey || currentInputConnection!==ic ||
                    !visibilityGuard.inputActive || !visibilityGuard.visible) clearGlideActions()
                else {
                    Diag.log(this,"SWIPE","worker deadline; pending glide cancelled")
                    glideActions.complete(token) {
                        toast("Swipe timed out. Please try again.")
                        updateSuggestions()
                    }
                }
            }
        }
        // Cold engine preparation receives its own budget; ordinary swipes
        // retain the responsive short deadline and never silently disappear.
        mainHandler.postDelayed(timeout, swipeDecodeBudgetMs(swipeEngineList === list))
        swipeWorker.submit {
            val started=System.nanoTime()
            val candidates=try {
                // Everything computational below is on the worker; its inputs
                // are immutable snapshots, never an Android InputConnection.
                val engine = prepareSwipeEngine(list, english)
                val extras=swipeExtras(learned=learnedSnapshot,cronchMode=cronch,
                    allowOffensive=allowOffensive,allowSlurs=allowSlurs,
                    allowSlang=english&&slang,allowTech=english&&tech,english=english,langCode=lang.code)
                val contextCandidates=if(contextEnabled) mergeContextSuggestions(
                    local,corpus?.suggestions(beforeSwipe,"",8).orEmpty(),
                    Archaeology.contextWords(contextProfile,lang,beforeSwipe,""),"",5,
                    Archaeology.specificContextWords(contextProfile,lang,beforeSwipe,"")) {
                        Profanity.predictionAllowed(it,allowOffensive,allowSlurs) && !MatureLexicon.containsToken(it)
                    } else emptyList()
                engine.decode(trace,geometry,unitPx,extras=extras,
                    allowed={w->!MatureLexicon.containsToken(w) && Profanity.predictionAllowed(w,allowOffensive,allowSlurs)},
                    limit=9,prevWord=swipePreviousWord(beforeSwipe),contextWords=contextCandidates)
            } catch (_: Exception) { emptyList() }
            val decodeMs=(System.nanoTime()-started)/1_000_000L
            mainHandler.post {
                mainHandler.removeCallbacks(timeout)
                if (!glideActions.current(token)) return@post
                // If the editor went away, never replay those old actions into another field.
                if (editor!=currentEditorKey || currentInputConnection!==ic || view!==activeView ||
                    !visibilityGuard.inputActive || !visibilityGuard.visible || passwordField || credentialField) {
                    clearGlideActions(); return@post
                }
                val prefs=Prefs.get(this)
                val current=glideSnapshot(ic)
                // The actual surrounding text (and absolute selection on API 31+)
                // must agree; asynchronous selection callbacks are not authoritative.
                val valid=fieldAllowsSuggestions && activeLang==lang && Prefs.uiMode(prefs)==mode &&
                    Prefs.style(prefs)==style && Prefs.swipeTyping(prefs) &&
                    contextLearningAllowed==personal && Prefs.learn(prefs)==learn &&
                    Prefs.allowOffensive(prefs)==allowOffensive && Prefs.racialSlurPredictions(prefs)==allowSlurs &&
                    Prefs.slangDict(prefs)==slang && Prefs.techDict(prefs)==tech &&
                    Prefs.cronchMode(prefs)==cronch && composingText==composing &&
                    glideEditorUnchanged(snapshot,current)
                Diag.log(this,"SWIPE","worker ms=$decodeMs candidates=${candidates.size} points=${trace.size} valid=$valid")
                glideActions.complete(token) {
                    if(valid && candidates.isNotEmpty()) {
                        try { commitDecodedGlide(ic,snapshot,candidates,shiftAtSwipe) }
                        catch (_: RuntimeException) {
                            toast("Swipe not entered. Please try again.")
                            updateSuggestions()
                        }
                    } else {
                        toast("Swipe not entered. Please try again.")
                        updateSuggestions()
                    }
                }
            }
        }
    }

    private fun commitDecodedGlide(ic: InputConnection,snapshot: GlideEditorSnapshot,
                                   candidates: List<String>,shiftAtSwipe: ShiftMode) {
        acceptPendingSwipe()
        fun cased(w: String): String = when(shiftAtSwipe) {
            ShiftMode.LOCK -> w.uppercase()
            ShiftMode.ONCE -> if(w==w.lowercase()) w.replaceFirstChar { it.uppercaseChar() } else w
            ShiftMode.OFF -> w
        }
        val best=cased(candidates[0])
        val trail=autoSpaceAfterWord(snapshot.after.orEmpty())
        // Replace an explicit selection directly; otherwise follow the same partial
        // word replacement policy. No speculative second commit after a failure.
        val committed=if(!snapshot.selected.isNullOrEmpty()) {
            ic.commitText(best+trail,1)
        } else {
            val cur=currentWord(snapshot.before.orEmpty())
            if(cur.isNotEmpty()) replaceEditorSuffix(ic,cur,best+trail)
            else ic.commitText(best+trail,1)
        }
        if(!committed) { updateSuggestions(); return }
        feedback()
        if(clipChip.onTyping()) updateClipChipUi()
        lastAutoFix=null; view?.revertWord=null; lastSpaceMs=0L
        lastSwipeWord=best
        proposeSwipeLearning(best)
        lastSwipeAlternatives=candidates.drop(1).map { cased(it) }
        view?.suggestions=lastSwipeAlternatives
        view?.emojiSuggestions=emptyList()
        shift.consumeLetter(); autoShift=false
        view?.shiftMode=shift.mode
        updateAutoCap()
    }

    override fun onDisableEmojiSuggestions() {
        Prefs.get(this).edit().putBoolean(Prefs.EMOJI_SUGGESTIONS, false).apply()
        view?.emojiSuggestions = emptyList()
        toast("Emoji suggestions off. Turn them back on in Typing.")
        updateSuggestions()
    }

    // Cursor drag steps fire many times a second; suggestions
    // recompute once, 250ms after the last step (drag end),
    // not per step (1.1.11).
    private val cursorSuggestRefresh = Runnable {
        updateAutoCap(); updateSuggestions()
    }
    private fun scheduleCursorSuggestions() {
        mainHandler.removeCallbacks(cursorSuggestRefresh)
        mainHandler.postDelayed(cursorSuggestRefresh, 250L)
    }

    override fun onCursorMove(steps: Int) {
        if (deferGlideAction { onCursorMove(steps) }) return
        moveCursorBy(steps, 0, "nub/space")
        scheduleCursorSuggestions()
    }

    private val verticalDragGate = VerticalDragGate()

    override fun onCursorLine(steps: Int) {
        if (deferGlideAction { onCursorLine(steps) }) return
        if (verticalDragGate.allow(steps, android.os.SystemClock.uptimeMillis())) {
            moveCursorBy(0, if (steps < 0) -1 else 1, "nub/space")
            scheduleCursorSuggestions()
        }
    }

    /** One editor-owned native action only; never send additional fallback
     * actions after an uncertain editor mutation. */
    private fun nativeEditingKey(ic: InputConnection, code: Int, meta: Int = 0) {
        val now = android.os.SystemClock.uptimeMillis()
        val flags = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        try {
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0,
                meta, android.view.KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags))
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0,
                meta, android.view.KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags))
        } catch (_: Exception) { }
    }

    private fun secureBackspace(ic: InputConnection) {
        // No selected text, prefix or extracted text queries in secure fields.
        guardStaleComposing("secure backspace")
        if (lastKnownSelStart >= 0 && lastKnownSelEnd >= 0 &&
            lastKnownSelStart != lastKnownSelEnd) {
            try { ic.commitText("", 1) } catch (_: Exception) { }
        } else if (lastKnownSelStart >= 0 && lastKnownSelStart == lastKnownSelEnd &&
            Build.VERSION.SDK_INT >= 24) {
            val accepted = try { ic.deleteSurroundingTextInCodePoints(1, 0) }
                catch (_: Exception) { return }
            if (!accepted) nativeEditingKey(ic, KeyEvent.KEYCODE_DEL)
        } else nativeEditingKey(ic, KeyEvent.KEYCODE_DEL)
    }

    private fun deleteGrapheme(ic: InputConnection) {
        val n = UnicodeGraphemes.WINDOW_UNITS
        val before = try { ic.getTextBeforeCursor(n, 0)?.toString() } catch (_: Exception) { null }
        val after = try { ic.getTextAfterCursor(n, 0)?.toString() } catch (_: Exception) { null }
        val plan = if (before != null && after != null)
            UnicodeGraphemes.deletion(before, after, before.length >= n, after.length >= n)
            else null
        when {
            plan == null -> nativeEditingKey(ic, KeyEvent.KEYCODE_DEL)
            plan.before == 0 && plan.after == 0 -> Unit
            else -> {
                try { ic.deleteSurroundingText(plan.before, plan.after) }
                catch (_: Exception) { /* no second mutation after uncertain deletion */ }
            }
        }
    }

    /**
     * Horizontal cursor movement uses selection math. A focused
     * multiline editor owns soft-wrapped visual positions, so
     * vertical movement asks the editor for one adjacent rendered
     * line at a time, with bounded drag rate and boundary checks.
     * For non-multiline editors use the existing selection math;
     * never send an unbounded stream of navigation keys.
     */
    private fun moveCursorBy(dx: Int, dy: Int, source: String,
                             extend: Boolean = false) {
        rejectedCorrectionRetry.clear()
        val ic = currentInputConnection ?: return
        lastSpaceMs = 0L
        if (passwordField || credentialField) {
            guardStaleComposing("secure cursor")
            if (visibilityGuard.visible && visibilityGuard.inputActive) {
                if (dx < 0 && lastKnownSelStart == 0 && view?.hasSelection != true) return
                val key = when {
                    dx < 0 -> KeyEvent.KEYCODE_DPAD_LEFT
                    dx > 0 -> KeyEvent.KEYCODE_DPAD_RIGHT
                    dy < 0 -> KeyEvent.KEYCODE_DPAD_UP
                    dy > 0 -> KeyEvent.KEYCODE_DPAD_DOWN
                    else -> return
                }
                nativeEditingKey(ic, key, if (extend) KeyEvent.META_SHIFT_ON else 0)
            }
            return
        }
        finishComposing("cursor")
        // ExtractedText supplies character offsets but not the editor's
        // rendered line boundaries (font, wrapping width, spans, bidi).
        // Ask a focused multiline editor to perform one native UP/DOWN
        // operation; never issue a second move as fallback after dispatch.
        if (useEditorVerticalNavigation(multiline, passwordField, dx, dy, extend) &&
            visibilityGuard.visible && visibilityGuard.inputActive) {
            // At known document boundaries, suppress the hardware event
            // so it cannot escape the editor as focus navigation.
            if (dy < 0 && lastKnownSelStart == 0 && view?.hasSelection != true) return
            if (dy > 0 && view?.hasSelection != true) {
                val after = try { ic.getTextAfterCursor(1, 0) } catch (_: Exception) { null }
                if (after != null && after.isEmpty()) return
            }
            val code = if (dy < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
            val now = android.os.SystemClock.uptimeMillis()
            val flags = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
            val sent = try {
                val down = ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN,
                    code, 0, 0, android.view.KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags))
                ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code,
                    0, 0, android.view.KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags))
                down
            } catch (_: Exception) { false }
            selectionAnchor = -1
            Diag.log(this, "CURSOR", "move method=editor-visual-line direction=" +
                if (dy < 0) "up accepted=$sent" else "down accepted=$sent")
            // A custom editor may ignore synthetic navigation. Do not
            // jump to its paragraph boundary, which is the reported bug.
            return
        }
        val et = try {
            ic.getExtractedText(
                android.view.inputmethod.ExtractedTextRequest()
                    .apply { hintMaxChars = 1024 }, 0)
        } catch (_: Exception) { null }
        if (et?.text != null && et.selectionStart >= 0 && et.selectionEnd >= 0) {
            val sourceText = et.text
            val ss = minOf(et.selectionStart, et.selectionEnd).coerceIn(0, sourceText.length)
            val se = maxOf(et.selectionStart, et.selectionEnd).coerceIn(ss, sourceText.length)
            if (se - ss > 512) {
                // Preserve collapse semantics without copying a huge selection.
                if (!extend && dx != 0 && dy == 0) {
                    val target = if (dx < 0) ss else se
                    ic.setSelection(et.startOffset + target, et.startOffset + target)
                }
                return
            }
            val ws = (ss - 256).coerceAtLeast(0)
            val we = (se + 256).coerceAtMost(sourceText.length)
            val text = sourceText.subSequence(ws, we).toString()
            val anchor = if (selectionAnchor >= 0)
                selectionAnchor - et.startOffset - ws else ss - ws
            val (ns, ne) = moveCursorSelection(text, ss-ws, se-ws, dx, dy, extend, anchor)
            if (((ws > 0 || et.startOffset > 0) && ns <= 0) ||
                ((we < sourceText.length || sourceText.length >= 1024) && ne >= text.length)) return
            ic.setSelection(et.startOffset + ws + ns, et.startOffset + ws + ne)
            if (!extend) selectionAnchor = -1
            Diag.log(this, "CURSOR",
                "move method=bounded-extracted source=$source dx=$dx dy=$dy")
            return
        }
        val n = UnicodeGraphemes.WINDOW_UNITS
        val before = try { ic.getTextBeforeCursor(n, 0)?.toString() } catch (_: Exception) { null }
        val after = try { ic.getTextAfterCursor(n, 0)?.toString() } catch (_: Exception) { null }
        if (before != null && after != null &&
            (before.isNotEmpty() || after.isNotEmpty())) {
            val text = before + after
            val (ns, ne) = moveCursorSelection(text,
                before.length, before.length, dx, dy, extend,
                before.length)
            // Relative setSelection needs absolute offsets; with
            // only a window we move by delta from the cursor via
            // extracted-less editors: use selection offsets from
            // onUpdateSelection tracking if present.
            val base = lastKnownSelStart
            if (base >= 0 && !(ns <= 0 && before.length >= n) &&
                !(ne >= text.length && after.length >= n)) {
                val delta = ns - before.length
                ic.setSelection(base + delta, base + delta + (ne - ns))
                Diag.log(this, "CURSOR",
                    "move method=window source=$source dx=$dx dy=$dy " +
                    "delta=$delta restartsDuringDrag=$restartsDuringDrag")
                return
            }
        }
        Diag.log(this, "CURSOR",
            "move method=none-fallback source=$source dx=$dx dy=$dy " +
            "no extracted text, no DPAD sent")
    }

    private var lastKnownSelStart = -1
    private var lastKnownSelEnd = -1
    private data class SelectionCaseAnchor(val start: Int, val end: Int, val hash: Int)
    private var selectionCaseAnchor: SelectionCaseAnchor? = null
    @Volatile private var lastScreenshotChipId = -1L
    @Volatile private var lastScreenshotVolume: String? = null

    /** Word/home/end jumps, same selection-math path. */
    private fun jumpCursor(kind: String) {
        val ic = currentInputConnection ?: return
        if (passwordField || credentialField) {
            guardStaleComposing("secure cursor jump")
            if (visibilityGuard.visible && visibilityGuard.inputActive) {
                val key = when (kind) {
                    "WORD_LEFT" -> KeyEvent.KEYCODE_DPAD_LEFT
                    "WORD_RIGHT" -> KeyEvent.KEYCODE_DPAD_RIGHT
                    "HOME" -> KeyEvent.KEYCODE_MOVE_HOME
                    else -> KeyEvent.KEYCODE_MOVE_END
                }
                nativeEditingKey(ic, key, if (kind.startsWith("WORD")) KeyEvent.META_CTRL_ON else 0)
            }
            return
        }
        finishComposing("cursor")
        val et = try {
            ic.getExtractedText(
                android.view.inputmethod.ExtractedTextRequest()
                    .apply { hintMaxChars = 1024 }, 0)
        } catch (_: Exception) { null }
        if (et?.text == null || et.selectionStart < 0) {
            Diag.log(this, "CURSOR",
                "jump method=none-fallback kind=$kind no DPAD sent")
            return
        }
        val sourceText = et.text
        val fullPos = et.selectionStart.coerceIn(0, sourceText.length)
        val ws = (fullPos - 512).coerceAtLeast(0)
        val we = (fullPos + 512).coerceAtMost(sourceText.length)
        val text = sourceText.subSequence(ws,we).toString()
        val pos = fullPos - ws
        val target = when (kind) {
            "WORD_LEFT" -> cursorWordLeft(text, pos)
            "WORD_RIGHT" -> cursorWordRight(text, pos)
            "HOME" -> cursorHomeEnd(text, pos, home = true)
            else -> cursorHomeEnd(text, pos, home = false)
        }
        if (((ws > 0 || et.startOffset > 0) && target == 0) ||
            ((we < sourceText.length || sourceText.length >= 1024) && target == text.length)) return
        ic.setSelection(et.startOffset + ws + target, et.startOffset + ws + target)
        selectionAnchor = -1
        Diag.log(this, "CURSOR",
            "jump method=extracted kind=$kind $pos->$target")
    }

    private fun sendKey(ic: InputConnection, code: Int, meta: Int = 0) {
        ic.sendKeyEvent(KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(0L, 0L, KeyEvent.ACTION_UP, code, 0, meta))
    }

    override fun onToolbar(action: String): Unit = timedAction("onToolbar") {
        if (deferGlideAction { onToolbar(action) }) return@timedAction
        onToolbarInner(action)
    }

    private fun onToolbarInner(action: String) {
        cancelNumberReturn()
        if ((passwordField || credentialField) && action in setOf(
                KeyboardView.TB_CLIPBOARD, KeyboardView.TB_GALLERY, KeyboardView.TB_COPY,
                KeyboardView.TB_CUT, KeyboardView.TB_VOICE)) return
        if (action != KeyboardView.TB_LANGUAGE) feedback(KeySoundRole.FUNCTION)
        when (action) {
            KeyboardView.TB_CLIPBOARD -> {
                val t0 = System.currentTimeMillis()
                captureCurrentClip()
                refreshClipboardUi()
                view?.page = Page.CLIPBOARD
                scheduleScreenshotChecks()
                Diag.log(this, "CLIPBOARD", "panel open ms=" +
                    (System.currentTimeMillis() - t0) +
                    " entries=" + clipHistory.size +
                    " maxEntryChars=" + (clipHistory.ordered()
                        .maxOfOrNull { it.text.length } ?: 0) +
                    " currentChars=" +
                    (view?.currentClip?.length ?: 0) +
                    " images=" + imageHistory.ordered().size +
                    " thumbsCached=" + thumbCache.size)
            }
            KeyboardView.TB_PASTE -> pasteCurrent()
            KeyboardView.TB_VOICE -> startVoice()
            KeyboardView.TB_EDIT -> view?.page = Page.EDIT
            KeyboardView.TB_EMOJI -> {
                pendingPage = if ((view?.page ?: pendingPage) == Page.EMOJI) Page.ALPHA else Page.EMOJI
                view?.page = pendingPage
            }
            KeyboardView.TB_COPY -> currentInputConnection
                ?.performContextMenuAction(android.R.id.copy)
            KeyboardView.TB_CUT -> {
                currentInputConnection
                    ?.performContextMenuAction(android.R.id.cut)
                afterEdit()
            }
            KeyboardView.TB_SELECT_ALL -> currentInputConnection
                ?.performContextMenuAction(android.R.id.selectAll)
            KeyboardView.TB_LANGUAGE -> onKey(Layouts.ENG)
            KeyboardView.TB_GALLERY -> onGallery()
            KeyboardView.TB_UNICODE -> view?.page = Page.UNICODE
            KeyboardView.TB_SETTINGS -> {
                try {
                    markIntentionalHide()
                    startActivity(Intent(this,
                        SettingsActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (_: Exception) { }
            }
            KeyboardView.TB_ENG_PICKER -> {
                // Long-press language key: language picker in settings.
                try {
                    markIntentionalHide(); startActivity(Intent(this, SettingsActivity::class.java)
                        .apply {
                            putExtra("page", 3)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                } catch (_: Exception) { }
            }
        }
    }

    private fun pasteCurrent() {
        if (passwordField || credentialField) return
        finishComposing("insert")
        val current = clipForRead(true)
        val sensitive = clipSensitive(current?.description)
        val img = current?.let { currentClipImageUri(true, it) }
        if (img != null) {
            pasteImage(img.first, img.second, sensitive)
            return
        }
        val text = current?.let { currentClipText(true, it) }
        if (text != null) {
            commit(text)
            afterEdit()
        } else if (sensitive) {
            toast("This sensitive clipboard item cannot be pasted here.")
        } else {
            val first = clipHistory.ordered().firstOrNull()
            if (first != null) { commit(first.text); afterEdit() }
            else toast("Clipboard is empty.")
        }
    }

    // ---------- voice: Whisper on-device (Modern), Android fallback ----------

    private var voicePreparing = false
    private var voiceResultGeneration = 0L
    private var pcCtrl = false
    private var pcAlt = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var soundPool: SoundPool? = null
    private val soundIds = HashMap<SoundPack, Int>()
    private val warmCueIds = HashMap<WarmCue, Int>()
    @Volatile private var soundsReady = false

    private var selectionRefreshEpoch = -1L
    private val selectionRefresh = Runnable {
        if (selectionRefreshEpoch != screenshotEpoch.get() ||
            !visibilityGuard.inputActive || view == null) return@Runnable
        if (passwordField || credentialField) {
            lastSwipeWord = null; lastSwipeAlternatives = emptyList()
            lastAutoFix = null; view?.revertWord = null
            return@Runnable
        }
        val selected = view?.hasSelection == true
        selectionCaseAnchor?.let {
            if (minOf(lastKnownSelStart,lastKnownSelEnd) != it.start ||
                maxOf(lastKnownSelStart,lastKnownSelEnd) != it.end) selectionCaseAnchor = null
        }
        val swipe = lastSwipeWord
        val hadFix = lastAutoFix != null
        if (swipe != null && (selected ||
            !(textBefore(swipe.length + 1).endsWith("$swipe ") ||
                (textBefore(swipe.length).endsWith(swipe) && textAfter(1).startsWith(" "))))) {
            deferredSwipeLearning.discard()
            lastSwipeWord = null; lastSwipeAlternatives = emptyList()
        }
        val fix = lastAutoFix
        if (fix != null && (selected || !textBefore(fix.second.length + 1).endsWith(fix.second + " "))) {
            lastAutoFix = null; view?.revertWord = null
        }
        if (selected) { updateSuggestions(); return@Runnable }
        // An acknowledged keyboard-owned swipe or correction retains its strip.
        if (lastSwipeWord != null || lastAutoFix != null) return@Runnable
        if (!fieldAllowsSuggestions) { clearAppTextSuggestions(); return@Runnable }
        val before = textBefore(160)
        val stamp = editorPredictionStamp(before)
        val action = editorPredictionRefresh(
            Prefs.get(this).getBoolean(Prefs.APP_TEXT_SUGGESTIONS, true),
            stamp == lastPredictionStamp, false,
            (swipe != null && lastSwipeWord == null) || (hadFix && lastAutoFix == null))
        when (action) {
            EditorPredictionRefresh.KEEP -> Unit
            EditorPredictionRefresh.CLEAR -> { updateAutoCap(); clearAppTextSuggestions() }
            EditorPredictionRefresh.RECOMPUTE -> { updateAutoCap(); updateSuggestions(before) }
        }
    }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int,
                                   newSelStart: Int, newSelEnd: Int,
                                   candidatesStart: Int,
                                   candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart,
            newSelEnd, candidatesStart, candidatesEnd)
        view?.hasSelection = newSelStart >= 0 && newSelEnd >= 0 && newSelEnd != newSelStart
        lastKnownSelStart = newSelStart
        lastKnownSelEnd = newSelEnd
        rejectedCorrectionRetry.selection(currentEditorKey,newSelStart,newSelEnd)
        if (newSelEnd > newSelStart && selectionAnchor < 0)
            selectionAnchor = newSelStart
        // Tap into an earlier word: editor selection leaves the
        // composing region. Finish the old word in place and
        // refresh suggestions for the tapped word.
        val leftComposing = composingText.isNotEmpty() && selectionOutsideComposing(
                newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (leftComposing) {
            val len = composingText.length; composingText = ""
            currentInputConnection?.finishComposingText()
            Diag.log(this, "COMPOSE",
                "selection left composing len=$len sel=$newSelStart")
        }
        if (leftComposing || oldSelStart != newSelStart || oldSelEnd != newSelEnd) {
            selectionRefreshEpoch = screenshotEpoch.get()
            mainHandler.removeCallbacks(selectionRefresh)
            mainHandler.postDelayed(selectionRefresh, 24L)
        }
    }

    override fun onUnicodeRecent(glyph: String) {
        val p = Prefs.get(this)
        val cur = p.getString(Prefs.UNICODE_RECENTS, "")
            ?.split("\u0001")?.filter { it.isNotEmpty() }
            ?: emptyList()
        val next = pushRecentSymbol(cur, glyph)
        p.edit().putString(Prefs.UNICODE_RECENTS,
            next.joinToString("\u0001")).apply()
        view?.unicodeRecents = next
    }

    override fun onKeyboardMove(bottomDp: Int) {
        val p = Prefs.get(this)
        p.edit()
            .putInt(Prefs.layoutWriteKey(p, Prefs.ADJ_BOTTOM), Adjust.clampBottom(bottomDp))
            .apply()
    }

    /** Accessibility readback (off by default): speak the word. */
    private fun speakReadback(word: String) {
        if (word.isBlank() || passwordField) return
        if (!Prefs.ttsReadback(Prefs.get(this))) return
        // API 21 provides a reliable local-vs-network voice distinction.
        if (Build.VERSION.SDK_INT < 21) return
        if (tts == null) {
            tts = TextToSpeech(this) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
            }
            return
        }
        if (!ttsReady) return
        val engine = tts ?: return
        val language = java.util.Locale.forLanguageTag(activeLang.code)
        val voice = engine.voices?.filter {
            !it.isNetworkConnectionRequired && it.features?.contains("notInstalled") != true &&
                it.locale.language == language.language
        }?.sortedByDescending { it.locale == language }?.firstOrNull() ?: return
        if (engine.setVoice(voice) == TextToSpeech.SUCCESS)
            engine.speak(word, TextToSpeech.QUEUE_FLUSH, null, "readback")
    }

    /**
     * Preloaded SoundPool key sounds (1.1.10). Kyle's logcat:
     * AudioTrack stop/start 3x in 43ms on the main thread.
     * Synthesized PCM is written as WAV once on a background
     * thread at service create and loaded into SoundPool;
     * play() is a non-blocking pool dispatch, no restart.
     */
    private fun preloadSounds() {
        Thread {
            try {
                @Suppress("DEPRECATION")
                val pool = SoundPool(4, AudioManager.STREAM_SYSTEM, 0)
                for (pack in SoundPack.values()) {
                    if (pack == SoundPack.NONE) continue
                    val file = java.io.File(cacheDir,
                        "keysound-" + pack.id + ".wav")
                    if (!file.exists() || file.length() == 0L)
                        file.writeBytes(KeySoundSynth.wav(pack))
                    soundIds[pack] = pool.load(file.absolutePath, 1)
                }
                for (cue in WarmCue.values()) {
                    val file = java.io.File(cacheDir, "keysound-warm-role-v1-" + cue.id + ".wav")
                    if (!file.exists() || file.length() == 0L)
                        file.writeBytes(KeySoundSynth.wav(cue))
                    warmCueIds[cue] = pool.load(file.absolutePath, 1)
                }
                soundPool = pool
                soundsReady = true
            } catch (_: Exception) { /* sounds never break typing */ }
        }.start()
    }

    private fun playSoundPack(pack: SoundPack, volumePct: Int, role: KeySoundRole) {
        if (pack == SoundPack.NONE || !soundsReady) return
        val vol = soundVolumeFraction(volumePct)
        if (vol <= 0f) return
        val cue = warmCue(pack, role)
        val id = (if (cue != null) warmCueIds[cue] else null) ?: soundIds[pack] ?: return
        try { soundPool?.play(id, vol, vol, 1, 0, 1f) }
        catch (_: Exception) { }
    }

    private fun startVoice() {
        if (passwordField || credentialField) { toast("Voice is off in password fields."); return }
        voiceResultGeneration++
        if (Edition.LEGACY) { startAndroidVoice(); return }
        val p = Prefs.get(this)
        val pref = Prefs.voiceEngine(p)
        val androidOffline = Build.VERSION.SDK_INT >= 31 && try {
            android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        } catch (_: Exception) { false }
        if (preferOnDeviceAndroidVoice(pref, androidOffline)) {
            Diag.log(this, "voice selected local Android ($pref)")
            startAndroidVoice(); return
        }
        val model = Prefs.voiceModel(p)
        val state = resolveVoiceModel(
            nativeAvailable = WhisperNative.available,
            selectedBundled = model.bundled,
            bundledAssetPresent =
                VoiceModelsStore.bundledVerified(this, model),
            extractedPresent =
                VoiceModelsStore.presentFile(this, model) != null,
            tinyDownloaded = !model.bundled &&
                VoiceModelsStore.presentFile(this, model) != null)
        Diag.log(this, "voice resolve ${model.id} $state" +
            (WhisperNative.loadError?.let { " native: $it" } ?: ""))
        if (!voiceUseWhisper(pref, state)) {
            startAndroidVoice(); return
        }
        view?.page = Page.VOICE
        view?.clearVoiceLevels()
        when (state) {
            VoiceModelState.READY -> {
                view?.voiceState = VoicePanelState.IDLE
                view?.voiceMessage = ""
            }
            VoiceModelState.NEEDS_PREPARE -> prepareVoiceModel(model)
            else -> {
                view?.voiceState = VoicePanelState.ERROR
                view?.voiceMessage = voiceModelMessage(state)
            }
        }
    }

    /** Extract the bundled model once, with a plain progress state. */
    private fun prepareVoiceModel(model: VoiceModel) {
        if (voicePreparing) return
        voicePreparing = true
        view?.voiceState = VoicePanelState.PREPARING
        view?.voiceMessage = voiceModelMessage(VoiceModelState.NEEDS_PREPARE)
        Thread {
            val result = VoiceModelsStore.ensureModelFileResult(this, model)
            mainHandler.post {
                voicePreparing = false
                if (view?.page != Page.VOICE) return@post
                if (result.file != null) {
                    view?.voiceState = VoicePanelState.IDLE
                    view?.voiceMessage = ""
                } else {
                    view?.voiceState = VoicePanelState.ERROR
                    view?.voiceMessage =
                        VoiceModelsStore.ensureErrorMessage(result.error)
                }
            }
        }.start()
    }

    private fun startAndroidVoice() {
        val origin = beginHelperRequest() ?: return
        HelperBridge.onVoiceText = { text ->
            queueHelperResult(origin) { insertDictation(text) }
        }
        HelperBridge.onVoiceError = { clearHelperResult() }
        if (!launchHelper(HelperActivity.MODE_VOICE))
            toast("Voice is not available.")
    }

    override fun onVoicePanel(action: String) {
        if (deferGlideAction { onVoicePanel(action) }) return
        when (action) {
            "RECORD" -> startRecording()
            "RETRY" -> {
                // Model/engine errors retry through resolution so a
                // bundled model prepares instead of dead-ending.
                val model = Prefs.voiceModel(Prefs.get(this))
                val ready = WhisperNative.available &&
                    VoiceModelsStore.presentFile(this, model) != null
                if (view?.voiceState == VoicePanelState.ERROR && !ready &&
                    !Edition.LEGACY) startVoice() else startRecording()
            }
            "STOP" -> stopRecording(discard = false)
            "CANCEL" -> {
                voiceResultGeneration++
                clearHelperResult()
                stopRecording(discard = true)
                view?.voiceState = VoicePanelState.IDLE
                view?.clearVoiceLevels()
            }
            "CLOSE" -> {
                voiceResultGeneration++
                clearHelperResult()
                stopRecording(discard = true)
                view?.page = Page.ALPHA
            }
            "SETTINGS" -> {
                try {
                    markIntentionalHide(); startActivity(Intent(this, SettingsActivity::class.java)
                        .apply {
                            putExtra("page", 3)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                } catch (_: Exception) { }
            }
        }
    }

    private fun startRecording() {
        if (recording || transcribing || passwordField || credentialField) return
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED) {
            val origin = beginHelperRequest() ?: return
            HelperBridge.onMicPermission = { granted ->
                queueHelperResult(origin) {
                    view?.page = Page.VOICE
                    if (granted) startRecording()
                    else {
                        view?.voiceState = VoicePanelState.ERROR
                        view?.voiceMessage = "Microphone permission denied."
                    }
                }
            }
            if (!launchHelper(HelperActivity.MODE_MIC)) {
                view?.voiceState = VoicePanelState.ERROR
                view?.voiceMessage = "Microphone permission request unavailable."
            }
            return
        }
        val sampleRate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(sampleRate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) {
            view?.voiceState = VoicePanelState.ERROR
            view?.voiceMessage = "Microphone is not available."
            return
        }
        val recorder = try {
            AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, sampleRate))
        } catch (_: Exception) { null }
        if (recorder == null ||
            recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            view?.voiceState = VoicePanelState.ERROR
            view?.voiceMessage = "Microphone is not available."
            return
        }
        try {
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING)
                throw IllegalStateException("microphone did not start")
        } catch (_: Exception) {
            try { recorder.release() } catch (_: Exception) { }
            view?.voiceState = VoicePanelState.ERROR
            view?.voiceMessage = "Microphone could not start."
            return
        }
        audioRecord = recorder
        synchronized(pcmSamples) { pcmSamples.clear() }
        val token = ++recordingToken
        recording = true
        recordStartMs = System.currentTimeMillis()
        view?.voiceState = VoicePanelState.RECORDING
        view?.voiceElapsedSec = 0
        view?.voicePartial = ""
        view?.clearVoiceLevels()
        startLivePartials(token)
        recordThread = Thread {
            val buf = ShortArray(800)
            var lastLoudMs = System.currentTimeMillis()
            var heardSpeech = false
            val silenceStop = Prefs.silenceAutoStop(Prefs.get(this))
            var cause = VoiceStopCause.READ_ERROR
            try {
                while (recording && recordingToken == token) {
                    val n = try { recorder.read(buf, 0, buf.size) }
                        catch (_: Exception) { -1 }
                    if (n <= 0) break
                    val capped = synchronized(pcmSamples) {
                        if (!recording || recordingToken != token) false
                        else {
                            val remaining = (sampleRate * 60 - pcmSamples.size).coerceAtLeast(0)
                            for (i in 0 until minOf(n, remaining)) pcmSamples.add(buf[i])
                            pcmSamples.size >= sampleRate * 60
                        }
                    }
                    if (!recording || recordingToken != token) break
                    if (capped) { cause = VoiceStopCause.LIMIT; break }
                    val level = pcmLevel(buf, n)
                    if (level > 0.08f) {
                        lastLoudMs = System.currentTimeMillis()
                        heardSpeech = true
                    } else if (silenceStop && heardSpeech &&
                        System.currentTimeMillis() - lastLoudMs > 2500) {
                        cause = VoiceStopCause.SILENCE
                        break
                    }
                    val elapsed = ((System.currentTimeMillis() - recordStartMs) / 1000).toInt()
                    mainHandler.post {
                        if (recording && recordingToken == token) {
                            view?.pushVoiceLevel(level)
                            view?.voiceElapsedSec = elapsed
                        }
                    }
                }
            } finally {
                // Worker exclusively owns release; main only calls stop to
                // unblock read. The UI stop token prevents double finalization.
                try { recorder.stop() } catch (_: Exception) { }
                try { recorder.release() } catch (_: Exception) { }
                val ended = cause
                mainHandler.post { finishCapture(token, ended) }
            }
        }.apply { start() }
    }

    /**
     * Optional slower live preview uses the only bundled Small model.
     * Avoid a fast rolling decode loop with the larger model. Audio remains
     * in memory; final pass on Stop uses the complete recording.
     */
    private fun startLivePartials(token: Long) {
        val p = Prefs.get(this)
        if (Edition.LEGACY || !Prefs.liveTranscription(p) ||
            !WhisperNative.available) return
        Thread {
            var decodedAt = 0
            var lastDecodeMs = 0L
            var previewFile: java.io.File? = null
            while (recording && recordingToken == token) {
                try { Thread.sleep(350) } catch (_: Exception) { break }
                if (!recording || recordingToken != token) break
                val size = synchronized(pcmSamples) { pcmSamples.size }
                val now = System.currentTimeMillis()
                if (!livePartialDue(size, decodedAt, now - lastDecodeMs))
                    continue
                if (previewFile == null) {
                    previewFile = VoiceModelsStore
                        .ensureModelFileResult(this, VoiceModels.small).file
                    if (previewFile == null) break
                }
                val samples = synchronized(pcmSamples) {
                    FloatArray(pcmSamples.size) { pcmSamples[it] / 32768f }
                }
                decodedAt = samples.size
                val raw = try {
                    WhisperNative.transcribe(previewFile!!.absolutePath,
                        samples,
                        if (activeLang == KbLanguage.EN) whisperPrompt()
                        else "", activeLang.code)
                } catch (_: Throwable) { null }
                lastDecodeMs = System.currentTimeMillis()
                val partial = cleanTranscript(raw, false)
                if (partial.isNotEmpty() && recording && recordingToken == token) {
                    mainHandler.post {
                        if (recording && recordingToken == token) view?.voicePartial = partial
                    }
                }
            }
        }.apply { isDaemon = true; start() }
    }

    /** Stop recording. Discard = cancel; otherwise transcribe. */
    private fun stopRecording(discard: Boolean) {
        finishCapture(recordingToken, if (discard) VoiceStopCause.CANCEL else VoiceStopCause.STOP)
    }

    /** Exactly one main-thread finalizer, whether Stop, limit, silence,
     * read error or cancellation. Worker callbacks cannot affect a new token. */
    private fun finishCapture(token: Long, cause: VoiceStopCause) {
        val action = voiceStopAction(recording, recordingToken, token, cause)
        if (action == VoiceStopAction.IGNORE) return
        recording = false
        recordingToken++
        view?.voicePartial = ""
        val recorder = audioRecord
        audioRecord = null
        recordThread = null
        try { recorder?.stop() } catch (_: Exception) { }
        val samples = synchronized(pcmSamples) {
            val captured = if (action == VoiceStopAction.TRANSCRIBE)
                FloatArray(pcmSamples.size) { pcmSamples[it] / 32768f }
            else floatArrayOf()
            pcmSamples.clear()
            captured
        }
        if (action != VoiceStopAction.TRANSCRIBE) {
            view?.voiceState = if (action == VoiceStopAction.ERROR)
                VoicePanelState.ERROR else VoicePanelState.IDLE
            if (action == VoiceStopAction.ERROR)
                view?.voiceMessage = "Microphone stopped unexpectedly. Retry."
            return
        }
        view?.voiceState = VoicePanelState.TRANSCRIBING
        transcribing = true
        val targetEditor = currentEditorKey
        val targetEpoch = screenshotEpoch.get()
        val targetVoiceGeneration = voiceResultGeneration
        val targetLang = activeLang
        Thread {
            // Audio lives in memory only, cleared above and here.
            var modelError: String? = null
            val result: String? = when {
                samples.size < 16_000 / 2 -> null // under half a second
                !WhisperNative.available -> {
                    modelError = voiceModelMessage(
                        VoiceModelState.NATIVE_UNAVAILABLE); null
                }
                else -> {
                    val model = Prefs.voiceModel(Prefs.get(this))
                    val ensured =
                        VoiceModelsStore.ensureModelFileResult(this, model)
                    val file = ensured.file
                    if (file == null) {
                        modelError = VoiceModelsStore
                            .ensureErrorMessage(ensured.error); null
                    } else try {
                        WhisperGpu.transcribe(this, file.absolutePath, samples,
                            if (targetLang == KbLanguage.EN)
                                whisperPrompt()
                            else "",
                            targetLang.code)
                    } catch (e: Throwable) {
                        Diag.log(this, "voice transcribe failed " +
                            e.javaClass.simpleName)
                        null
                    }
                }
            }
            mainHandler.post {
                transcribing = false
                if (targetEditor != currentEditorKey || targetEpoch != screenshotEpoch.get() ||
                    targetVoiceGeneration != voiceResultGeneration ||
                    !visibilityGuard.visible || !visibilityGuard.inputActive ||
                    view?.page != Page.VOICE || passwordField || credentialField) return@post
                val text = cleanTranscript(result,
                    fieldAllowsAutocap && Prefs.autocap(Prefs.get(this)) &&
                        shouldAutoCap(textBefore()))
                if (text.isEmpty()) {
                    view?.voiceState = VoicePanelState.ERROR
                    view?.voiceMessage = modelError ?:
                        "No speech caught. Speak closer and retry."
                } else {
                    insertDictation(text, alreadyClean = true)
                    view?.voiceState = VoicePanelState.IDLE
                    view?.page = Page.ALPHA
                }
            }
        }.start()
    }

    /** Prompt bias: CRONCH + brands/tech + learned words. */
    private fun whisperPrompt(): String {
        val learnedWords = try {
            learned.learned().take(24).joinToString(", ")
        } catch (_: Exception) { "" }
        return WHISPER_PROMPT + " Samsung, Xiaomi, Snapdragon, " +
            "Dimensity, Galaxy, iPhone, Pixel, Tesla, Starlink, " +
            "ChatGPT, Claude, Gemini, Grok, Minecraft, CRONCHMAS." +
            if (learnedWords.isNotEmpty()) " $learnedWords." else ""
    }

    private fun insertDictation(raw: String, alreadyClean: Boolean = false) {
        finishComposing("insert")
        val ic = currentInputConnection ?: return
        val before = textBefore()
        val cap = fieldAllowsAutocap && Prefs.autocap(Prefs.get(this)) &&
            shouldAutoCap(before)
        var text = if (alreadyClean) raw else cleanTranscript(raw, cap)
        if (Prefs.voiceFormatting(Prefs.get(this)) && text.isNotEmpty()) {
            text = formatSpokenNumbers(applyVoiceCommands(text))
            if (cap && text.isNotEmpty())
                text = text.replaceFirstChar { it.uppercaseChar() }
        }
        if (text.isEmpty()) return
        ic.commitText(joinTranscript(before, text), 1)
        lastAutoFix = null; view?.revertWord = null
        afterEdit()
    }

    // INLINE-BEGIN (stripped from Legacy source copy at build time)
    override fun onCreateInlineSuggestionsRequest(
        uiExtras: Bundle
    ): InlineSuggestionsRequest? {
        if (Edition.LEGACY) return null
        val p = Prefs.get(this)
        if (!autofillInlineEnabled(Build.VERSION.SDK_INT,
                Prefs.autofillSuggestions(p))) return null
        val dark = Prefs.theme(p) != KbTheme.LIGHT
        return InlineAutofill.createRequest(this, uiExtras, dark,
            Prefs.accent(p), 6)
    }

    override fun onInlineSuggestionsResponse(
        response: InlineSuggestionsResponse
    ): Boolean {
        if (Edition.LEGACY || Build.VERSION.SDK_INT < 30) return false
        val bar = inlineBar ?: return false
        clearInlineSuggestions()
        val editor = currentEditorKey ?: return false
        val epoch = screenshotEpoch.get()
        val generation = inlineGeneration
        val batch = inlineGate.begin(response.inlineSuggestions.size)
        fun current() = generation == inlineGeneration && epoch == screenshotEpoch.get() &&
            currentEditorKey == editor && inlineBar === bar && visibilityGuard.inputActive
        return InlineAutofill.render(this, response, bar,
            accept = { success -> if (current()) inlineGate.accept(batch, success) else null },
            valid = { current() },
            onVisibility = { showing ->
                if (current()) {
                    inlineScroll?.visibility = if (showing) View.VISIBLE else View.GONE
                    view?.autofillActive = showing
                    updateClipChipUi()
                }
            })
    }
    // INLINE-END

    private fun clearInlineSuggestions() {
        inlineGeneration++
        inlineGate.clear()
        inlineBar?.removeAllViews()
        inlineScroll?.visibility = View.GONE
        view?.autofillActive = false
    }

    private data class HelperReturn(val origin: String, val at: Long,
                                    val onDiscard: (() -> Unit)?,
                                    val perform: () -> Unit)
    private var helperOrigin: String? = null
    private var pendingHelper: HelperReturn? = null

    private fun clearHelperResult(discardPending: Boolean = true) {
        if (discardPending) pendingHelper?.onDiscard?.invoke()
        pendingHelper = null
        helperOrigin = null
        HelperBridge.clear()
    }

    private fun beginHelperRequest(): String? {
        if (passwordField || credentialField || currentInputConnection == null) return null
        val origin = currentEditorKey ?: return null
        clearHelperResult()
        helperOrigin = origin
        HelperBridge.requestId = System.nanoTime()
        return origin
    }

    private fun launchHelper(mode: String): Boolean {
        return try {
            markIntentionalHide()
            startActivity(Intent(this, HelperActivity::class.java).apply {
                putExtra(HelperActivity.EXTRA_MODE, mode)
                putExtra(HelperActivity.EXTRA_REQUEST, HelperBridge.requestId)
                putExtra(HelperActivity.EXTRA_LANGUAGE, activeLang.code)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            })
            true
        } catch (_: Exception) {
            clearHelperResult()
            false
        }
    }

    private fun queueHelperResult(origin: String, onDiscard: (() -> Unit)? = null,
                                  perform: () -> Unit) {
        if (helperOrigin != origin) { onDiscard?.invoke(); return }
        // The helper has not finished yet. Wait until the original keyboard
        // is visible and its editor connection is active again.
        pendingHelper = HelperReturn(origin, android.os.SystemClock.elapsedRealtime(), onDiscard, perform)
        HelperBridge.clear()
        mainHandler.postDelayed({ deliverHelperResult() }, 500L)
        val request = pendingHelper
        mainHandler.postDelayed({
            if (pendingHelper === request) clearHelperResult()
        }, 30_500L)
    }

    private fun deliverHelperResult() {
        val result = pendingHelper ?: return
        when (galleryReturnDecision(result.origin, currentEditorKey,
            visibilityGuard.visible && visibilityGuard.inputActive && currentInputConnection != null,
            passwordField || credentialField,
            android.os.SystemClock.elapsedRealtime() - result.at)) {
            GalleryReturnDecision.WAIT -> return
            GalleryReturnDecision.DISCARD -> clearHelperResult()
            GalleryReturnDecision.PASTE -> {
                clearHelperResult(discardPending = false)
                result.perform()
            }
        }
    }

    override fun onGallery() = openImagePicker(false)

    override fun onGifGallery() = openImagePicker(true)

    private fun openImagePicker(gifOnly: Boolean) {
        if (deferGlideAction { openImagePicker(gifOnly) }) return
        if (Edition.LEGACY) {
            toast("Image paste is in Modern Edition."); return
        }
        val origin = beginHelperRequest() ?: return
        HelperBridge.onImagePicked = { uri ->
            val mime = try { contentResolver.getType(uri) } catch (_: Exception) { null }
            if (mime?.startsWith("image/") == true &&
                (!gifOnly || mime.equals("image/gif", true))) {
                queueHelperResult(origin, onDiscard = {
                    val name = uri.lastPathSegment
                    if (uri.authority == ClipImageProvider.AUTHORITY && name != null &&
                        name.startsWith("picked-") && !name.contains('/') && !name.contains(".."))
                        File(clipImageDir(), name).delete()
                }) {
                    pasteImage(uri, mime)
                    if (Prefs.clipHistoryOn(Prefs.get(this))) {
                        val epoch = imageHistoryEpoch.get()
                        Thread { storeImageCopy(uri, mime, epoch) }.start()
                    }
                }
            } else clearHelperResult()
        }
        HelperBridge.onImageError = { clearHelperResult() }
        if (!launchHelper(if (gifOnly) HelperActivity.MODE_GIF_GALLERY else HelperActivity.MODE_GALLERY))
            toast(if (gifOnly) "No local GIF picker on this phone." else "No photo picker on this phone.")
    }

    override fun onClipPaste(text: String): Unit = timedAction("onClipPaste") {
        if (deferGlideAction { onClipPaste(text) }) return@timedAction
        onClipPasteInner(text)
    }

    private fun onClipPasteInner(text: String) {
        if (passwordField || credentialField) return
        finishComposing("clip-paste")
        commit(text)
        view?.page = Page.ALPHA
        afterEdit()
    }

    override fun onClipPin(text: String) {
        clipHistory.togglePin(text)
        saveClipHistory(immediate = true)
        refreshClipboardUi()
    }

    override fun onClipDelete(text: String) {
        clipHistory.delete(text)
        saveClipHistory(immediate = true)
        refreshClipboardUi()
    }

    override fun onClipClear(tab: ClipboardTab) {
        if (passwordField || credentialField) return
        when (tab) {
            ClipboardTab.TEXT -> {
                // Preserve pinned entries and the system clipboard; the other tab
                // and its in-flight persistence are not affected.
                clearClipboardTab(ClipboardTab.TEXT,clipHistory,imageHistory)
                saveClipHistory(immediate = true)
                if (!clipChip.isImage) clipChip.dismiss()
                toast("Unpinned text history cleared.")
            }
            ClipboardTab.PHOTOS, ClipboardTab.GIFS -> {
                synchronized(imageHistoryLock) {
                    // Invalidate concurrent image copies before clearing files.
                    imageHistoryEpoch.incrementAndGet()
                    for (id in clearClipboardTab(tab,clipHistory,imageHistory)) deleteImageFile(id)
                    saveImageHistory()
                }
                if (clipChip.isImage && clipboardImageBelongs(tab, clipChip.imageMime.orEmpty())) clipChip.dismiss()
                toast(if (tab == ClipboardTab.GIFS) "Saved GIFs cleared." else "Saved photos cleared.")
            }
        }
        updateClipChipUi()
        refreshClipboardUi()
    }

    override fun onClipImagePaste(id: String) {
        if (deferGlideAction { onClipImagePaste(id) }) return
        pasteStoredImage(id)
    }

    override fun onClipImageDelete(id: String) {
        synchronized(imageHistoryLock) {
            imageHistoryEpoch.incrementAndGet()
            imageHistory.delete(id)
            deleteImageFile(id)
            saveImageHistory()
        }
        refreshClipboardUi()
    }

    override fun onEditAction(action: String) {
        if (deferGlideAction { onEditAction(action) }) return
        rejectedCorrectionRetry.clear()
        val ic = currentInputConnection ?: return
        feedback(KeySoundRole.FUNCTION)
        val ctrl = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        when (action) {
            "LEFT" -> moveCursorBy(-1, 0, "edit")
            "RIGHT" -> moveCursorBy(1, 0, "edit")
            "UP" -> moveCursorBy(0, -1, "edit")
            "DOWN" -> moveCursorBy(0, 1, "edit")
            "HOME", "END", "WORD_LEFT", "WORD_RIGHT" -> jumpCursor(action)
            "SELECT_ALL" -> ic.performContextMenuAction(android.R.id.selectAll)
            "COPY" -> copyOrCut(ic, cut = false)
            "CUT" -> copyOrCut(ic, cut = true)
            "PASTE" -> pasteCurrent()
            "UNDO" -> sendKey(ic, KeyEvent.KEYCODE_Z, ctrl)
            "REDO" -> sendKey(ic, KeyEvent.KEYCODE_Z,
                ctrl or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON)
            "GLOBE" -> switchKeyboard()
            "ONE_HAND" -> cycleOneHand()
            "ONE_HAND_FLIP" -> flipOneHand()
        }
        if (action !in setOf("ONE_HAND", "ONE_HAND_FLIP")) updateSuggestions()
    }

    private fun copyOrCut(ic: InputConnection, cut: Boolean) {
        if (passwordField || credentialField) { toast("Copy is off in password fields."); return }
        val selected = ic.getSelectedText(0)?.toString()
        val ok = ic.performContextMenuAction(
            if (cut) android.R.id.cut else android.R.id.copy)
        // Auto-capture only the actual system clip through the normal
        // listener, which honors its producer's sensitive metadata. Do not
        // independently add selected text before that metadata exists.
        if (ok) refreshClipboardUi()
        if (!ok && selected.isNullOrEmpty()) toast("Select text first.")
        if (cut) afterEdit()
    }

    private fun switchKeyboard() {
        if (Build.VERSION.SDK_INT >= 28) {
            if (!switchToNextInputMethod(false)) toast("No other keyboard is turned on.")
        } else {
            val imm = getSystemService(INPUT_METHOD_SERVICE)
                as? android.view.inputmethod.InputMethodManager
            imm?.showInputMethodPicker()
        }
    }

    private fun cycleOneHand() {
        val p = Prefs.get(this)
        val next = (Prefs.oneHand(p) + 1) % 3
        p.edit().putInt(Prefs.layoutWriteKey(p, Prefs.ONE_HAND), next).apply()
        view?.oneHand = next
        toast(when (next) {
            1 -> "One hand: left."; 2 -> "One hand: right."; else -> "One hand off."
        })
    }

    private fun flipOneHand() {
        val p = Prefs.get(this)
        val next = if (Prefs.oneHand(p) == 1) 2 else 1
        p.edit().putInt(Prefs.layoutWriteKey(p, Prefs.ONE_HAND), next).apply()
        view?.oneHand = next
    }

    override fun onKey(code: String): Unit = timedAction("onKey") {
        if (deferGlideAction { onKey(code) }) return@timedAction
        onKeyInner(code)
    }

    /** Documented WP8.1/U2 shift-on-selected-text, independent of normal shift.
     * Require a current non-secure collapsed composition and selected range.
     * The actual active InputConnection performs replacement + reselection. */
    private fun caseSelectedText(ic: InputConnection): Boolean {
        if (passwordField || credentialField || view?.hasSelection != true) return false
        val p = Prefs.get(this)
        if (!Archaeology.active(Prefs.uiMode(p), Prefs.style(p)) ||
            !Archaeology.isWp81Family(Prefs.uiMode(p))) return false
        val start = minOf(lastKnownSelStart, lastKnownSelEnd)
        val end = maxOf(lastKnownSelStart, lastKnownSelEnd)
        if (start < 0 || end <= start) return false
        val before = ic.getSelectedText(0)?.toString()?.takeIf { it.isNotEmpty() } ?: return false
        if (before.length != end - start) return false
        val previous = selectionCaseAnchor
        val secondTap = previous?.start == start && previous.end == end && previous.hash == before.hashCode()
        val replacement = wordFlowSelectionCase(before, activeLang.code, secondTap)
        ic.beginBatchEdit()
        try {
            if (composingText.isNotEmpty()) {
                ic.finishComposingText()
                composingText = ""
            }
            if (currentInputConnection !== ic || ic.getSelectedText(0)?.toString() != before)
                return false
            if (!ic.commitText(replacement, 1)) return false
            val wantedEnd = start + replacement.length
            if (ic.setSelection(start, wantedEnd)) {
                lastKnownSelStart = start; lastKnownSelEnd = wantedEnd
                selectionCaseAnchor = SelectionCaseAnchor(start, wantedEnd, replacement.hashCode())
            } else selectionCaseAnchor = null
            lastSwipeWord = null; lastSwipeAlternatives = emptyList()
            lastAutoFix = null; view?.revertWord = null
            return true
        } finally { ic.endBatchEdit() }
    }

    private fun onKeyInner(code: String) {
        if (code.length != 1 || code[0] !in '0'..'9') cancelNumberReturn()
        val ic = currentInputConnection ?: return
        if (code == Layouts.BOTTOM_EMOJI_SLOT) {
            selectionCaseAnchor = null
            when (Prefs.bottomEmojiKey(Prefs.get(this))) {
                BottomEmojiKey.EMOJI -> onToolbarInner(KeyboardView.TB_EMOJI)
                BottomEmojiKey.CLIPBOARD -> onToolbarInner(KeyboardView.TB_CLIPBOARD)
                BottomEmojiKey.EDIT -> onToolbarInner(KeyboardView.TB_EDIT)
                BottomEmojiKey.COMMA -> onKeyInner(",")
                BottomEmojiKey.LANGUAGE -> {
                    feedback(keySoundRole(code))
                    val enabled = Prefs.enabledLanguages(Prefs.get(this))
                    if (enabled.size > 1) setLanguage(KbLanguage.cycle(enabled, activeLang))
                    else toast("Add another language in Typing settings. Hold for Emoji.")
                }
            }
            return
        }
        feedback(keySoundRole(code))
        if (code != Layouts.SHIFT) selectionCaseAnchor = null
        if (code.startsWith("LANG_PICK:")) {
            val lang = KbLanguage.values().firstOrNull { it.code == code.removePrefix("LANG_PICK:") }
            if (lang != null) setLanguage(lang)
            return
        }
        if (code.startsWith("PC_")) { onPcKey(code); return }
        if ((pcCtrl || pcAlt) && code.length == 1) {
            // Sticky Ctrl/Alt + key as a real key event.
            val kc = when {
                code[0].uppercaseChar() in 'A'..'Z' -> KeyEvent.KEYCODE_A +
                    (code[0].uppercaseChar() - 'A')
                code[0].isDigit() -> KeyEvent.KEYCODE_0 +
                    (code[0] - '0')
                else -> KeyEvent.KEYCODE_UNKNOWN
            }
            if (kc != KeyEvent.KEYCODE_UNKNOWN) {
                var meta = 0
                if (pcCtrl) meta = meta or KeyEvent.META_CTRL_ON or
                    KeyEvent.META_CTRL_LEFT_ON
                if (pcAlt) meta = meta or KeyEvent.META_ALT_ON or
                    KeyEvent.META_ALT_LEFT_ON
                val now = android.os.SystemClock.uptimeMillis()
                ic.sendKeyEvent(KeyEvent(now, now,
                    KeyEvent.ACTION_DOWN, kc, 0, meta))
                ic.sendKeyEvent(KeyEvent(now, now,
                    KeyEvent.ACTION_UP, kc, 0, meta))
                pcCtrl = false; pcAlt = false
                afterEdit(); return
            }
            pcCtrl = false; pcAlt = false
        }
        when (code) {
            "W10_PLACE_LEFT", "W10_PLACE_CENTER", "W10_PLACE_RIGHT" -> {
                val p = Prefs.get(this)
                val position = when(code) { "W10_PLACE_LEFT" -> 1; "W10_PLACE_RIGHT" -> 2; else -> 0 }
                p.edit().putInt(Prefs.layoutWriteKey(p, Prefs.ONE_HAND), position).apply()
                view?.oneHand = position
            }
            Layouts.SHIFT -> {
                if (caseSelectedText(ic)) return
                val wasAuto = autoShift; autoShift = false
                shift.tap(System.currentTimeMillis(), wasAuto)
                view?.shiftMode = shift.mode
                Diag.log(this, "COMPOSE",
                    "shift tap -> ${shift.mode} wasAutoCap=$wasAuto " +
                    "composingLen=${composingText.length}")
                updateSuggestions()
            }
            "SHIFT_LONG" -> {
                autoShift = false
                shift.longPressLock()
                view?.shiftMode = shift.mode
                updateSuggestions()
            }
            Layouts.DOTCOM -> {
                acceptPendingSwipe()
                if (clipChip.onTyping()) updateClipChipUi()
                finishComposing("dotcom")
                commit(".com")
                afterEdit()
            }
            Layouts.BACK -> {
                deferredSwipeLearning.discard()
                lastSpaceMs = 0L
                if (passwordField || credentialField) {
                    secureBackspace(ic)
                    afterEdit()
                    return
                }
                // Backspace right after a swipe deletes the whole
                // glide word + its space (WP shape writing).
                val swipeWord = lastSwipeWord
                if (swipeWord != null &&
                    textBefore(swipeWord.length + 1)
                        .endsWith("$swipeWord ")) {
                    ic.deleteSurroundingText(swipeWord.length + 1, 0)
                    lastSwipeWord = null
                    lastSwipeAlternatives = emptyList()
                    afterEdit()
                    return
                }
                lastSwipeWord = null; lastSwipeAlternatives = emptyList()
                // Backspace right after an auto-fix reverts it first.
                val fix = lastAutoFix
                if (fix != null && textBefore(fix.second.length + 1)
                        .endsWith(fix.second + " ")) {
                    onRevert()
                    return
                }
                lastAutoFix = null; view?.revertWord = null
                guardStaleComposing("backspace")
                if (composingText.isNotEmpty()) {
                    composingText = composingText.substring(0,
                        UnicodeGraphemes.left(composingText, composingText.length))
                    if (composingText.isEmpty())
                        ic.commitText("", 1)
                    else ic.setComposingText(composingText, 1)
                    Diag.log(this, "COMPOSE",
                        "backspace composingLen=${composingText.length}")
                    afterEdit(); return
                }
                val selected = ic.getSelectedText(0)
                if (!selected.isNullOrEmpty()) ic.commitText("", 1)
                else deleteGrapheme(ic)
                afterEdit()
            }
            Layouts.SYM, Layouts.SYM2, Layouts.ABC, Layouts.NUMPAD -> {
                val next = Page.valueOf(pageAfterKey(
                    (view?.page ?: pendingPage).name, code))
                view?.page = next; pendingPage = next
            }
            Layouts.EMOJI -> {
                pendingPage = if ((view?.page ?: pendingPage) == Page.EMOJI) Page.ALPHA else Page.EMOJI
                view?.page = pendingPage
            }
            Layouts.ENG -> {
                // A tap only cycles languages inside Reborn, never switches IME.
                // Long press still opens the language settings. The explicit
                // system picker remains available from the normal system UI.
                val enabled = Prefs.enabledLanguages(Prefs.get(this))
                if (enabled.size > 1)
                    setLanguage(KbLanguage.cycle(enabled, activeLang))
                else toast("Hold to manage keyboard languages.")
            }
            Layouts.SPACE -> onSpace()
            Layouts.ENTER -> {
                acceptPendingSwipe()
                if (!commitEnglishPronounBoundary(ic, "")) finishComposing("enter")
                lastSwipeWord = null; lastSwipeAlternatives = emptyList()
                lastAutoFix = null; view?.revertWord = null
                // Resolve against the active editor at tap time as an app
                // can update its keyboard action without changing the layout.
                if (currentInputConnection !== ic) return
                val info = currentInputEditorInfo ?: return
                val policy = editorEnterPolicy(info.imeOptions,
                    classifyEditorInput(info.inputType).multiline,
                    info.actionLabel?.toString(), info.actionId)
                enterPolicy = policy
                view?.enterKind = policy.kind
                view?.enterActionLabel = policy.customLabel
                dispatchEditorEnter(policy, action = { ic.performEditorAction(it) },
                    newline = { ic.commitText("\n", 1) },
                    returnKey = {
                        val now = android.os.SystemClock.uptimeMillis()
                        val flags = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
                        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN,
                            KeyEvent.KEYCODE_ENTER, 0, 0,
                            android.view.KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags))
                        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP,
                            KeyEvent.KEYCODE_ENTER, 0, 0,
                            android.view.KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags))
                    })
                afterEdit()
            }
            else -> {
                acceptPendingSwipe()
                if (clipChip.onTyping()) updateClipChipUi()
                lastSwipeWord = null; lastSwipeAlternatives = emptyList()
                lastAutoFix = null; view?.revertWord = null
                val out = if (code.length == 1 && code[0].isLetter() &&
                    shift.isShifted)
                    if (activeLang == KbLanguage.TR) turkishUpper(code)
                    else if (activeLang == KbLanguage.DE && code == "ß") "ẞ"
                    else code.uppercase()
                else code
                val committed = typeChar(out)
                maybeReturnAfterDigit(out, committed)
                maybeReturnAfterPunctuation(out)
                if (out.length == 1 && out[0].isLetter()) {
                    shift.consumeLetter(); autoShift = false
                    view?.shiftMode = shift.mode
                }
                afterEdit()
            }
        }
    }

    /** Full PC mode keys: real KeyEvents, CRONCH key = settings. */
    private fun onPcKey(code: String) {
        val ic = currentInputConnection ?: return
        when (code) {
            Layouts.PC_CTRL -> { pcCtrl = !pcCtrl; return }
            Layouts.PC_ALT -> { pcAlt = !pcAlt; return }
            Layouts.PC_WIN -> {
                onToolbar(KeyboardView.TB_SETTINGS); return
            }
        }
        val kc = when (code) {
            Layouts.PC_ESC -> KeyEvent.KEYCODE_ESCAPE
            Layouts.PC_LEFT, Layouts.PC_RIGHT -> {
                moveCursorBy(
                    if (code == Layouts.PC_LEFT) -1 else 1, 0, "pc")
                pcCtrl = false; pcAlt = false; afterEdit(); return
            }
            "PC_DEL" -> KeyEvent.KEYCODE_FORWARD_DEL
            else -> code.removePrefix("PC_F").toIntOrNull()?.let {
                if (it in 1..12) KeyEvent.KEYCODE_F1 + (it - 1) else null
            } ?: return
        }
        var meta = 0
        if (pcCtrl) meta = meta or KeyEvent.META_CTRL_ON
        if (pcAlt) meta = meta or KeyEvent.META_ALT_ON
        val now = android.os.SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN,
            kc, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP,
            kc, 0, meta))
        pcCtrl = false; pcAlt = false
        afterEdit()
    }

    private fun onSpace() {
        val ic = currentInputConnection ?: return
        if (passwordField || credentialField) {
            guardStaleComposing("secure space")
            lastSpaceMs = 0L
            ic.commitText(" ", 1)
            afterEdit()
            return
        }
        guardStaleComposing("space")
        val now = android.os.SystemClock.uptimeMillis()
        val before = textBefore(160)
        val p = Prefs.get(this)
        refreshLearnedReset(p)
        val word = typedWord(before)
        val periodWanted = doubleSpacePeriodWanted(Prefs.doubleSpace(p), before,
            lastSpaceMs, now, fieldAllowsSuggestions && !passwordField)

        // Space tap right after a swipe word (1.1.13): swipe
        // already added the separator, so this tap adds nothing
        // (was: 2 spaces). A second quick tap still makes the
        // double-space period when that toggle is on.
        if (swipeAutoSpacePending(before, lastSwipeWord)) {
            if (periodWanted) {
                acceptPendingSwipe()
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceMs = 0L
                lastSwipeWord = null; lastSwipeAlternatives = emptyList()
                lastAutoFix = null; view?.revertWord = null
                afterEdit()
            } else {
                lastSpaceMs = now
            }
            return
        }
        lastSwipeWord = null; lastSwipeAlternatives = emptyList()

        // Double-space period (toggleable).
        if (periodWanted) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            lastSpaceMs = 0L
            lastAutoFix = null; view?.revertWord = null
            afterEdit()
            return
        }
        lastSpaceMs = now

        if (commitEnglishPronounBoundary(ic, " ", before)) {
            lastAutoFix = null; view?.revertWord = null
            afterEdit(); return
        }
        // Manual choose is the default: space keeps the word as typed.
        // Auto-fix is opt-in and only for confident corrections, with
        // an undo chip + backspace revert.
        val mode = Prefs.autocorrectMode(p)
        val learnedSet = if (Prefs.learn(p)) learned.learned().toSet() else emptySet()
        val english = activeLang == KbLanguage.EN
        val suppressRetry=if(Prefs.style(p)==KbStyle.WP && Prefs.uiMode(p)==KbUiMode.LUMIA) {
            if(word.isNotEmpty()) rejectedCorrectionRetry.consume(
                currentEditorKey,word,lastKnownSelStart-word.length) else false
        } else { rejectedCorrectionRetry.clear(); false }
        val list = activeWordList()
        val editor = currentEditorKey
        val activeView = view
        if (suppressRetry || mode != AutocorrectMode.AUTOFIX || !fieldAllowsSuggestions ||
            word.isEmpty() || list == null || editor == null || activeView == null) {
            finishSpace(ic, word, suppressRetry, null)
            return
        }
        val snapshot = glideSnapshot(ic)
        if (snapshot.before != before) {
            finishSpace(ic, word, suppressRetry, null)
            return
        }
        val lang = activeLang
        val composing = composingText
        val style = Prefs.style(p)
        val profile = Prefs.uiMode(p)
        val allowOffensive = Prefs.allowOffensive(p)
        val allowSlurs = Prefs.racialSlurPredictions(p)
        val slang = english && Prefs.slangDict(p)
        val tech = english && Prefs.techDict(p)
        val learn = Prefs.learn(p)
        val resetEpoch = Prefs.learnedResetEpoch(p)
        val adjacent = Prefs.correctionAdjacency(p, lang)
        val corpus = if (english && Archaeology.contextualPrediction(profile, style) &&
            before.endsWith(word)) corpusContext else null
        invalidatePrediction()
        val token = glideActions.begin()
        val sameEditor = {
            editor == currentEditorKey && currentInputConnection === ic && view === activeView &&
                visibilityGuard.inputActive && visibilityGuard.visible && !passwordField && !credentialField
        }
        // Only the unchanged editor may receive the original space.
        val settle: (String?) -> Unit = { fix ->
            if (glideActions.current(token)) {
                if (!sameEditor()) clearGlideActions()
                else {
                    val stillHere = activeLang == lang && composingText == composing &&
                        glideEditorUnchanged(snapshot, glideSnapshot(ic))
                    val currentPrefs = Prefs.get(this)
                    val stillEligible = fieldAllowsSuggestions &&
                        Prefs.autocorrectMode(currentPrefs) == AutocorrectMode.AUTOFIX &&
                        Prefs.style(currentPrefs) == style && Prefs.uiMode(currentPrefs) == profile &&
                        Prefs.allowOffensive(currentPrefs) == allowOffensive &&
                        Prefs.racialSlurPredictions(currentPrefs) == allowSlurs &&
                        (english && Prefs.slangDict(currentPrefs)) == slang &&
                        (english && Prefs.techDict(currentPrefs)) == tech &&
                        Prefs.learn(currentPrefs) == learn &&
                        Prefs.learnedResetEpoch(currentPrefs) == resetEpoch
                    glideActions.complete(token) {
                        if (stillHere) finishSpace(ic, word, suppressRetry, if (stillEligible) fix else null)
                        else {
                            toast("Space not entered because the text changed.")
                            updateSuggestions()
                        }
                    }
                }
            }
        }
        // If correction is slow, commit the literal Space in the original
        // field rather than freeze typing or lose the user's character.
        val timeout = Runnable { settle(null) }
        mainHandler.postDelayed(timeout, SPACE_CORRECTION_BUDGET_MS)
        spaceWorker.submit {
            val fix = try {
                val context = corpus?.correctionContinuations(before.dropLast(word.length),word).orEmpty()
                list.confidentCorrection(word, learnedSet, allowOffensive, slang, tech,
                    allowSlurs, adjacent, context)
            } catch (_: Exception) { null }
            mainHandler.post {
                mainHandler.removeCallbacks(timeout)
                settle(fix)
            }
        }
    }

    private fun finishSpace(ic: InputConnection, word: String, suppressRetry: Boolean, fix: String?) {
        if (fix != null) {
            if (currentWord(textBefore(160)) == word && replaceEditorSuffix(ic, word, "$fix ")) {
                lastAutoFix = word to fix
                view?.revertWord = word
                view?.suggestions = emptyList()
                updateAutoCap()
                return
            }
            // If the editor changed/rejected replacement, only the original
            // verified token may receive the pending space. Never append fix.
            if (currentInputConnection !== ic || currentWord(textBefore(160)) != word) {
                afterEdit(); return
            }
        }
        if (word.isNotEmpty() && !suppressRetry) observeTypedWord(word)
        if (composingText.isNotEmpty()) {
            if (!ic.finishComposingText()) { afterEdit(); return }
            composingText = ""
        }
        ic.commitText(" ", 1)
        lastAutoFix = null; view?.revertWord = null
        afterEdit()
    }
}
