package com.cronch.wpkeyboard

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.io.File

/** Adjust-page preview: own the measured, scaled footprint while the child retains
 * its natural Canvas and hitboxes. ViewGroup dispatch inverse-maps the transform. */
private class KeyboardPreviewHost(ctx: android.content.Context,
                                  private val keyboard: KeyboardView) : ViewGroup(ctx) {
    private var fit = KeyboardPreviewFit(1f, 0, 0)
    init {
        clipChildren = false
        clipToPadding = false
        addView(keyboard, ViewGroup.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val screenWidth = resources.displayMetrics.widthPixels.coerceAtLeast(1)
        val availableWidth = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED)
            screenWidth else MeasureSpec.getSize(widthMeasureSpec)
        val maxHeightPx = (320f * resources.displayMetrics.density).toInt()
        val availableHeight = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED)
            maxHeightPx else minOf(maxHeightPx, MeasureSpec.getSize(heightMeasureSpec))
        val naturalWidth = maxOf(availableWidth, screenWidth)
        keyboard.measure(MeasureSpec.makeMeasureSpec(naturalWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        fit = keyboardPreviewFit(keyboard.measuredWidth, keyboard.measuredHeight,
            availableWidth, availableHeight)
        // The parent holds the transformed rectangle, not a clipped child.
        setMeasuredDimension(resolveSize(availableWidth, widthMeasureSpec),
            resolveSize(fit.height, heightMeasureSpec))
    }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val left = ((width - fit.width) / 2).coerceAtLeast(0)
        keyboard.layout(left, 0, left + keyboard.measuredWidth, keyboard.measuredHeight)
        keyboard.pivotX = 0f; keyboard.pivotY = 0f
        keyboard.scaleX = fit.scale; keyboard.scaleY = fit.scale
    }
}

/**
 * Windows 10 Mobile style settings: pivot headers (setup / keyboard /
 * typing / about), black or blue chrome, thin light type, flat accent
 * tiles, WP toggle switches, bottom app bar. Copy is short and minimal.
 * Original implementation, no Microsoft assets.
 */
class SettingsActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private var accentColor: Int = Accents.default
    private var theme: KbTheme = KbTheme.BLUE
    private var pageIndex: Int = 0
    private val pivotGesture by lazy {
        SettingsPivotGesture(ViewConfiguration.get(this).scaledTouchSlop.toFloat(), dp(52).toFloat())
    }
    private var pivotConsumesTouch = false

    private lateinit var headerRow: LinearLayout
    private lateinit var headerScroll: HorizontalScrollView
    private lateinit var contentFrame: FrameLayout
    private lateinit var resetSettingsButton: TextView
    private val pages = ArrayList<ScrollView>()
    private val headerViews = ArrayList<TextView>()

    private lateinit var step1Status: TextView
    private lateinit var step2Status: TextView
    private lateinit var enableBtn: TextView
    private lateinit var selectBtn: TextView
    private lateinit var hyperHelp: TextView
    private lateinit var doneText: TextView
    private lateinit var testField: EditText
    private lateinit var accentName: TextView
    private var preview: KeyboardView? = null
    private var activeProfileStatus: TextView? = null
    // Keys editor state (Adjust page).
    private var selectedKeyCode: String = "q"
    private var editorLabel: TextView? = null
    private val editorUpdaters = ArrayList<() -> Unit>()

    private val toggles = ArrayList<Triple<WpToggle, String, Boolean>>()
    private val accentSquares = ArrayList<Pair<Int, FrameLayout>>()
    private val segmentedUpdaters = ArrayList<() -> Unit>()
    private val radioUpdaters = ArrayList<() -> Unit>()
    private val themeRadioUpdaters = ArrayList<() -> Unit>()
    private var themePicker: LinearLayout? = null
    private val sliders = ArrayList<MetroSeekBar>()
    private val sliderValues = ArrayList<TextView>()
    private var tile: View? = null

    private val density get() = resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()
    private val light: Typeface get() = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val regular: Typeface get() = Typeface.create("sans-serif", Typeface.NORMAL)

    // Chrome colors by theme. Material You reads the system dynamic palette.
    private val isLightChrome: Boolean
        get() = theme == KbTheme.LIGHT || theme == KbTheme.KITTY ||
            (theme == KbTheme.MATERIAL && Build.VERSION.SDK_INT >= 31 &&
                (resources.configuration.uiMode and
                    android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                    android.content.res.Configuration.UI_MODE_NIGHT_YES)

    private fun sysColor(id: Int, fallback: Int): Int =
        try { @Suppress("DEPRECATION") resources.getColor(id) } catch (e: Throwable) { fallback }

    private val bgColor: Int
        get() = when (resolveTheme(theme, Build.VERSION.SDK_INT)) {
            KbTheme.BLUE -> 0xFF001226.toInt()
            KbTheme.DARK -> Color.BLACK
            KbTheme.LIGHT -> Color.WHITE
            KbTheme.MATERIAL -> if (isLightChrome)
                sysColor(android.R.color.system_neutral1_50, 0xFFFEF7FF.toInt())
            else sysColor(android.R.color.system_neutral1_900, 0xFF1C1B1F.toInt())
            KbTheme.CONTRAST -> Color.BLACK
            KbTheme.MIDNIGHT -> 0xFF050510.toInt()
            KbTheme.STRAWBERRY -> 0xFF1A0A12.toInt()
            KbTheme.RANCH -> 0xFF0A1408.toInt()
            KbTheme.MOAI -> 0xFF141414.toInt()
            KbTheme.KITTY -> 0xFFFFE3F0.toInt()
            KbTheme.OLED -> Color.BLACK
        }
    private val fgColor: Int get() = if (isLightChrome) Color.BLACK else Color.WHITE
    private val subColor: Int
        get() = if (isLightChrome) 0xFF555555.toInt() else 0xFFAAAAAA.toInt()
    private val effectiveAccent: Int
        get() = if (Prefs.gradientAccent(prefs)) gradientRepresentative(Prefs.gradientPair(prefs))
        else accentForTheme(theme, Build.VERSION.SDK_INT, accentColor,
            sysColor(android.R.color.system_accent1_600, accentColor),
            sysColor(android.R.color.system_accent1_200, accentColor),
            isLightChrome)

    private var screenshotMark: Any? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 14+ positive screenshot mark (see ScreenshotMark).
        screenshotMark = ScreenshotMark.register(this)
        Diag.installCrashHandler(this)
        prefs = Prefs.get(this)
        Prefs.ensureBlueMigration(prefs)
        Prefs.ensureNumRowMigration(prefs)
        Prefs.autocorrectMode(prefs)
        accentColor = Prefs.accent(prefs)
        theme = Prefs.theme(prefs)
        pageIndex = savedInstanceState?.getInt("page", 0)
            ?: intent.getIntExtra("page", 0)
        if (Build.VERSION.SDK_INT >= 21) {
            window.statusBarColor = bgColor
            window.navigationBarColor = bgColor
        }

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
        }
        // Title clipping fix: real status-bar inset + breathing room.
        outer.setPadding(0, dp(36), 0, 0)
        if (Build.VERSION.SDK_INT >= 20) {
            outer.setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(0, insets.systemWindowInsetTop + dp(14), 0, 0)
                insets
            }
        }

        // Pivot headers: huge lowercase, next header peeking at the edge.
        headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(20), 0, dp(60), 0)
            setBackgroundColor(bgColor)
        }
        // Pivot clip fix (1.1.3): header height fits the 36sp
        // selected title + padding + underline with room to spare
        // (pivotHeaderHeightDp), opaque background, content frame
        // below clips its own children. Nothing peeks or clips
        // under the header on any pivot, scrolled or not.
        headerScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(bgColor)
            clipChildren = true
            clipToPadding = true
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(pivotHeaderHeightDp()))
        }
        headerScroll.addView(headerRow)
        outer.addView(headerScroll)
        // Solid divider: page content clips cleanly below the headers,
        // nothing peeks under them while scrolling.
        outer.addView(View(this).apply {
            setBackgroundColor(if (isLightChrome) 0xFFCCCCCC.toInt() else 0xFF333333.toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })
        val names = listOf("setup", "keyboard", "adjust", "typing", "about")
        names.forEachIndexed { i, name ->
            val tv = TextView(this).apply {
                text = name
                typeface = light
                includeFontPadding = false
                setPadding(0, dp(12), dp(22), dp(12))
                setOnClickListener { showPage(i) }
            }
            headerViews.add(tv)
            headerRow.addView(tv)
        }

        // Permanently visible on settings pivots, outside the scrolling content.
        resetSettingsButton = flatButton("Reset to defaults") { showResetSettingsDialog() }.apply {
            contentDescription = "Reset keyboard settings to defaults"
            setPadding(dp(12), dp(8), dp(12), dp(8))
            minHeight = dp(48)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(dp(20), dp(4), dp(20), dp(4)) }
        }
        outer.addView(resetSettingsButton)
        contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            setBackgroundColor(bgColor)
            clipChildren = true
            clipToPadding = true
        }
        outer.addView(contentFrame)
        pages.add(scrollPage(buildSetupPage()))
        pages.add(scrollPage(buildKeyboardPage()))
        pages.add(scrollPage(buildAdjustPage()))
        pages.add(scrollPage(buildTypingPage()))
        pages.add(scrollPage(buildAboutPage()))
        pages.forEach { contentFrame.addView(it) }
        // Top fade (1.1.7): scrolled content (e.g. setup Step 1
        // button border) fades under the pivot header instead of
        // showing a hard-clipped white line at the divider.
        contentFrame.addView(View(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(bgColor, bgColor and 0x00FFFFFF))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(setupTopFadeDp())).apply {
                gravity = Gravity.TOP
            }
            isClickable = false; isFocusable = false
        })

        outer.addView(buildFooter())
        outer.addView(buildAppBar())
        setContentView(outer)
        showPage(pageIndex.coerceIn(0, 4), animate = false)
        applyAccent()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("page", pageIndex)
    }

    private var screenshotAccessStatus: TextView? = null
    private var screenshotAccessButton: TextView? = null
    private var screenshotAppSettingsButton: TextView? = null
    private fun refreshScreenshotPermission() {
        val full = Build.VERSION.SDK_INT < 23 || checkSelfPermission(
            if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_IMAGES
            else android.Manifest.permission.READ_EXTERNAL_STORAGE
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val selected = Build.VERSION.SDK_INT >= 34 && checkSelfPermission(
            android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        screenshotAccessStatus?.text = when {
            full -> "Photo access: all photos. Screenshot detection stays on-device."
            selected -> "Photo access: selected photos only. New screenshots cannot be detected automatically."
            else -> "Photo access is off. Enable it for automatic screenshot paste."
        }
        if (full) Prefs.get(this).getString("screenshot_detector_status", null)
            ?.takeIf { it.isNotBlank() }?.let { screenshotAccessStatus?.append("\nLast detector check: $it") }
        screenshotAccessButton?.visibility = if (full) View.GONE else View.VISIBLE
        screenshotAppSettingsButton?.visibility = if (full) View.GONE else View.VISIBLE
    }

    override fun onResume() {
        super.onResume()
        if (::enableBtn.isInitialized) refreshSetup()
        refreshScreenshotPermission()
        refreshActiveProfileStatus()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshActiveProfileStatus()
    }

    private fun refreshActiveProfileStatus() {
        activeProfileStatus?.apply {
            text = if (isDefault()) "This keyboard is active. Profile: ${Prefs.uiMode(prefs).displayName}."
                else "Another keyboard is active. Tap to select this keyboard; profile changes only affect this app."
            setTextColor(if (isDefault()) subColor else effectiveAccent)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>,
                                            grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) refreshScreenshotPermission()
    }

    private fun scrollPage(content: LinearLayout): ScrollView {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            clipChildren = true
            clipToPadding = true
            isVerticalScrollBarEnabled = false
        }
        scroll.addView(content, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return scroll
    }

    private fun pointInside(view: View, rawX: Float, rawY: Float): Boolean {
        if (!view.isShown || view.width <= 0 || view.height <= 0) return false
        val origin = IntArray(2)
        view.getLocationOnScreen(origin)
        return rawX >= origin[0] && rawX < origin[0] + view.width &&
            rawY >= origin[1] && rawY < origin[1] + view.height
    }

    // Sliders, editable text, horizontal lists and the key-size preview own
    // their gestures. A radio/checkbox/button can receive a regular tap; a
    // page drag that starts on one must cancel that pending click.
    private fun reservesHorizontalTouch(view: View, rawX: Float, rawY: Float): Boolean {
        if (!pointInside(view,rawX,rawY)) return false
        if (view is SeekBar || view is EditText || view is HorizontalScrollView ||
            view is KeyboardPreviewHost || view is KeyboardView ||
            (view is TextView && view.isTextSelectable)) return true
        if (view is ViewGroup) {
            for (i in view.childCount-1 downTo 0)
                if (reservesHorizontalTouch(view.getChildAt(i),rawX,rawY)) return true
        }
        return false
    }

    private fun cancelPivotChild(event: MotionEvent) {
        val cancel = MotionEvent.obtain(event)
        try {
            cancel.action = MotionEvent.ACTION_CANCEL
            super.dispatchTouchEvent(cancel)
        } finally { cancel.recycle() }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // The Activity sees every event, even when a clickable descendant
        // swallows DOWN or a ScrollView intercepts a later MOVE.
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pivotConsumesTouch = false
                val eligible = ::contentFrame.isInitialized && pointInside(contentFrame,event.rawX,event.rawY) &&
                    !reservesHorizontalTouch(contentFrame,event.rawX,event.rawY)
                pivotGesture.begin(pageIndex,event.rawX,event.rawY,eligible)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                pivotGesture.cancel()
                if (pivotConsumesTouch) return true
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                val up = event.actionMasked == MotionEvent.ACTION_UP
                if (!pivotConsumesTouch && event.pointerCount == 1 &&
                    pivotGesture.move(event.rawX,event.rawY)) {
                    pivotConsumesTouch = true
                    cancelPivotChild(event)
                }
                if (pivotConsumesTouch) {
                    if (up) {
                        val next = if (event.pointerCount == 1)
                            pivotGesture.release(event.rawX,event.rawY,pageIndex,pages.lastIndex) else null
                        pivotConsumesTouch = false
                        pivotGesture.cancel()
                        if (next != null) showPage(next)
                    }
                    return true
                }
                if (up) pivotGesture.cancel()
            }
            MotionEvent.ACTION_CANCEL -> {
                pivotGesture.cancel()
                if (pivotConsumesTouch) { pivotConsumesTouch = false; return true }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun showPage(index: Int, animate: Boolean = true) {
        val old = pageIndex
        pageIndex = index
        if (::resetSettingsButton.isInitialized)
            resetSettingsButton.visibility = if (index in 1..3) View.VISIBLE else View.GONE
        pages.forEachIndexed { i, page ->
            // Rapid pivot changes must not leave a partially translated or faded page.
            page.animate().cancel(); page.translationX = 0f; page.alpha = 1f
            page.visibility = if (i == index) View.VISIBLE else View.GONE
        }
        // One pass: clear every background, underline only the selected
        // header, exactly under its text. No stray fragments.
        headerViews.forEachIndexed { i, tv ->
            tv.textSize = if (i == index) 36f else 26f
            tv.setTextColor(if (i == index) fgColor else subColor)
            tv.setPadding(0, dp(12), dp(22), dp(12))
            tv.background = if (i == index) object :
                android.graphics.drawable.Drawable() {
                override fun draw(canvas: Canvas) {
                    val p = Paint().apply { color = effectiveAccent }
                    val textW = tv.paint.measureText(tv.text.toString())
                    canvas.drawRect(0f, bounds.height() - dp(3).toFloat(),
                        textW, bounds.height().toFloat(), p)
                }
                override fun setAlpha(alpha: Int) {}
                override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
                @Deprecated("deprecated") override fun getOpacity() =
                    android.graphics.PixelFormat.TRANSLUCENT
            } else null
            tv.invalidate()
        }
        if (animate && old != index && Prefs.metroAnim(prefs)) {
            val page = pages[index]
            page.translationX = if (index > old) dp(36).toFloat() else -dp(36).toFloat()
            page.alpha = 0.4f
            page.animate().translationX(0f).alpha(1f).setDuration(180).start()
        }
        headerScroll.post {
            if (pageIndex != index) return@post
            val tv = headerViews[index]
            headerScroll.smoothScrollTo(maxOf(0, tv.left - dp(20)), 0)
        }
        if (index == 0 && ::enableBtn.isInitialized) refreshSetup()
        if (index == 2) refreshPreview()
    }

    private fun pageRoot(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(bgColor)
        setPadding(dp(20), dp(14), dp(20), dp(36))
    }

    // ---------- setup page ----------
    private fun buildSetupPage(): LinearLayout {
        val root = pageRoot()
        root.addView(TextView(this).apply {
            text = "Lumia Keyboard Reborn"
            textSize = 32f
            typeface = light
            setTextColor(fgColor)
            includeFontPadding = true
        })
        root.addView(bodyText("A Windows Phone style keyboard."))
        root.addView(tileView())
        root.addView(section("Setup"))
        step1Status = statusText(); root.addView(step1Status)
        enableBtn = flatButton("Step 1 · Turn it on") { openEnableSettings() }
        root.addView(enableBtn)
        hyperHelp = bodyText(
            "On Xiaomi: Settings › Additional settings › Languages and input › " +
                "Manage keyboards. Turn on Lumia Keyboard Reborn.")
        root.addView(hyperHelp)
        step2Status = statusText(); root.addView(step2Status)
        selectBtn = flatButton("Step 2 · Choose it") { openPicker() }
        root.addView(selectBtn)
        doneText = TextView(this).apply {
            text = "You are set. Tap the test box."
            textSize = 16f; typeface = regular
            setPadding(0, dp(10), 0, 0)
            visibility = View.GONE
        }
        root.addView(doneText)
        root.addView(section("Test"))
        testField = EditText(this).apply {
            hint = "Tap here and type"
            styleTestField(this)
            textSize = 17f
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            typeface = regular
            minLines = 4
            maxLines = 4
            gravity = Gravity.TOP
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        root.addView(testField)
        root.addView(section("Tips"))
        root.addView(bodyText(
            "Drag from the small nub to move the cursor. The nub stays in place. Set it left or right in Adjust.\n" +
            "Hold a letter for accents. Hold the top row for numbers.\n" +
            "Suggestions never change your word. Tap one to use it."))
        return root
    }

    /**
     * Live-tile preview: accent tile, mini WP keyboard with letter
     * labels, nub at its fixed anchor. Tap = test.
     */
    private fun tileView(): View {
        val tileView = object : View(this) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onMeasure(w: Int, h: Int) {
                setMeasuredDimension(MeasureSpec.getSize(w), dp(164))
            }
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                p.color = effectiveAccent
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
                p.color = Color.WHITE
                p.typeface = regular
                p.textAlign = Paint.Align.LEFT
                p.textSize = dp(17).toFloat()
                canvas.drawText("Lumia Keyboard Reborn", dp(18).toFloat(),
                    dp(28).toFloat(), p)
                // Mini keyboard on the WP 10-unit grid: number/Q rows
                // flush, A row half-unit offset, Z row shift 1.5 +
                // letters + delete 1.5. Same math as real keys.
                fun gridRow(labels: List<Pair<String, Float>>): List<Pair<String, Float>> = labels
                val rows = listOf(
                    gridRow("1234567890".map { it.toString() to 1f }),
                    gridRow("qwertyuiop".map { it.toString() to 1f }),
                    gridRow("asdfghjkl".map { it.toString() to 1f }),
                    gridRow(listOf("" to 1.5f) +
                        "zxcvbnm".map { it.toString() to 1f } +
                        listOf("" to 1.5f))
                )
                val x0 = dp(18).toFloat()
                val kbW = width - dp(36).toFloat()
                val kh = dp(16).toFloat()
                val y0 = dp(40).toFloat()
                p.textAlign = Paint.Align.CENTER
                rows.forEachIndexed { r, row ->
                    val unit = kbW / GRID_UNITS
                    val sum = row.sumOf { it.second.toDouble() }.toFloat()
                    var left = x0 + gridOffsetUnits(sum) * unit
                    for ((label, wgt) in row) {
                        val kw = unit * wgt
                        p.color = 0xFF1A1A1A.toInt()
                        canvas.drawRect(left + dp(1), y0 + r * kh,
                            left + kw - dp(1), y0 + (r + 1) * kh - dp(2), p)
                        if (label.isNotEmpty()) {
                            p.color = Color.WHITE
                            p.textSize = dp(11).toFloat()
                            canvas.drawText(label, left + kw / 2f,
                                y0 + r * kh + kh / 2f + dp(4), p)
                        }
                        left += kw
                    }
                }
                // Bottom row per photo: &123, ENG, comma, space, period, enter.
                val by = y0 + 4 * kh
                val weights = listOf(1.5f, 1.0f, 0.75f, 4.5f, 0.75f, 1.5f)
                val labels = listOf("&123", "ENG", ",", "", ".", "")
                val total = weights.sum()
                var bx = x0
                weights.forEachIndexed { i, wgt ->
                    val bw = kbW * wgt / total
                    p.color = if (i == 3) 0xFF1A1A1A.toInt() else 0x33000000
                    canvas.drawRect(bx + dp(1), by, bx + bw - dp(1),
                        by + kh - dp(2), p)
                    if (labels[i].isNotEmpty()) {
                        p.color = Color.WHITE
                        p.textSize = dp(10).toFloat()
                        canvas.drawText(labels[i], bx + bw / 2f,
                            by + kh / 2f + dp(4), p)
                    }
                    bx += bw
                }
                // Nub: small dot at its fixed anchor (left z/x/comma
                // or right by delete), same math as real keys.
                // Tile rows: number row is kh, letter rows kh each.
                val (ncx, ncy) = nubAnchor(Prefs.nubSide(prefs),
                    x0, kbW, y0 + kh, kh, 0f)
                p.color = Color.WHITE
                p.alpha = 140
                canvas.drawCircle(ncx, ncy, dp(8).toFloat(), p)
                p.alpha = 255
                p.color = effectiveAccent
                canvas.drawCircle(ncx, ncy, dp(5).toFloat(), p)
                p.color = Color.WHITE
                p.textAlign = Paint.Align.LEFT
                p.textSize = dp(13).toFloat()
                canvas.drawText("Tap to test.", dp(18).toFloat(),
                    height - dp(12).toFloat(), p)
            }
        }
        tile = tileView
        tileView.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(164)).apply {
            setMargins(0, dp(14), 0, dp(4))
        }
        tileView.setOnClickListener {
            showPage(0)
            testField.requestFocus()
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(testField, InputMethodManager.SHOW_IMPLICIT)
        }
        return tileView
    }

    // ---------- keyboard page ----------
    private fun buildKeyboardPage(): LinearLayout {
        val root = pageRoot()
        // Any age can use it: one tap sets the underlying toggles.
        root.addView(section("Typing preset"))
        val curPreset = Prefs.currentPreset(prefs)
        root.addView(segmented(listOf("Simple", "Standard", "Power"),
            when (curPreset) {
                KbPreset.SIMPLE -> 0
                KbPreset.POWER -> 2
                else -> 1
            }) { i ->
            Prefs.applyPreset(prefs, when (i) {
                0 -> KbPreset.SIMPLE
                2 -> KbPreset.POWER
                else -> KbPreset.STANDARD
            })
            queueProfileRefresh()
        })
        root.addView(bodyText(when (curPreset) {
            KbPreset.SIMPLE -> "Large keys, minimal toolbar."
            KbPreset.POWER -> "Full toolbar, slang and tech dictionary."
            KbPreset.CUSTOM -> "Custom preset."
            KbPreset.STANDARD -> "Standard typing."
        }))
        root.addView(section("Keyboard mode"))
        activeProfileStatus = bodyText("").apply {
            setOnClickListener { openPicker() }
        }
        root.addView(activeProfileStatus)
        refreshActiveProfileStatus()
        val modes = KbUiMode.values().toList()
        val curMode = Prefs.uiMode(prefs)
        root.addView(radioList(modes.map { it.displayName },
            modes.indexOf(curMode).coerceAtLeast(0)) { i ->
            val selected = modes[i]
            if (selected != Prefs.uiMode(prefs)) {
                prefs.edit().putString(Prefs.UI_MODE, selected.id).apply()
                refreshActiveProfileStatus()
                queueProfileRefresh()
            }
        })
        root.addView(bodyText(curMode.subtitle +
            if (nubVisibleInMode(curMode)) ""
            else " No nub in this mode. Hold space and slide, " +
                "or use the edit panel, to move the cursor."))
        Archaeology.firmwareReference(curMode)?.let { ref ->
            root.addView(bodyText("Reference: " + ref.device + " · " + ref.os))
        }
        root.addView(labelText("Dedicated comma key"))
        root.addView(segmented(listOf("Auto", "Show", "Hide"), Prefs.commaChoice(prefs).ordinal, sync = { Prefs.commaChoice(prefs).ordinal }) { i ->
            Prefs.setCommaChoice(prefs, CommaKeyChoice.values()[i])
            refreshPreview()
        })
        root.addView(bodyText("Saved independently for this mode and style. Auto preserves the original layout. Comma remains available in symbols and on period hold."))
        root.addView(settingRow("Classic comma default",
            "In Auto, show comma in WP8 modes when multiple languages are installed.",
            Prefs.ARCHAEOLOGY_COMMA, false) { refreshPreview() })
        root.addView(section("Toolbar"))
        root.addView(labelText("Toolbar style"))
        root.addView(segmented(listOf("Auto", "Modern", "8.1 Circles"),
            Prefs.toolbarStyle(prefs).ordinal) { i ->
            prefs.edit().putString(Prefs.TOOLBAR_STYLE,
                ToolbarStyle.values()[i].id).apply()
        })
        root.addView(bodyText(
            "Auto follows the selected keyboard mode."))
        root.addView(settingRow("Toolbar enabled", "Show or hide the toolbar in every mode.", Prefs.TOOLBAR_MASTER, true) { refreshPreview() })
        root.addView(settingRow("Collapse toolbar", "Show only the three-dot menu. Tap it to open the same tools menu.", Prefs.TOOLBAR_COLLAPSED, false) { refreshPreview() })
        root.addView(settingRow("Menu button on left", "Move the collapsed three-dot button to the other side.", Prefs.TOOLBAR_MENU_LEFT, false) { refreshPreview() })
        root.addView(bodyText("Reorder or hide shortcuts. Hold the bottom-row Emoji key for all tools."))
        root.addView(toolbarShortcutEditor())
        root.addView(settingRow("Metro animations",
            "Page slide and key press movement",
            Prefs.METRO_ANIM, true))
        root.addView(labelText("Spacebar drag"))
        root.addView(segmented(listOf("Cursor", "Move", "Language"),
            Prefs.spacebarMode(prefs).ordinal) { i ->
            prefs.edit().putString(Prefs.layoutWriteKey(prefs, Prefs.SPACEBAR_MODE),
                SpacebarMode.values()[i].id).apply()
        })
        root.addView(bodyText(
            "Hold space to move the cursor or keyboard. Swipe sideways to change language."))
        root.addView(section("Theme"))
        themePicker = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(themePicker)
        refreshThemePicker()
        if (Edition.MODERN && Build.VERSION.SDK_INT < 31) {
            root.addView(bodyText("Material You needs Android 12 or newer. Using WP Blue."))
        }
        root.addView(section("Style"))
        root.addView(segmented(
            listOf("Flat", "Material", "Modern 2026"),
            Prefs.style(prefs).ordinal) { i ->
            prefs.edit().putString(Prefs.STYLE,
                KbStyle.values()[i].id).apply()
            refreshPreview()
        })
        root.addView(bodyText(
            "Material You requires Android 12+."))
        root.addView(settingRow("Gradient accent",
            "Use a two-color accent.", Prefs.GRADIENT_ACCENT, false) {
            applyAccent(); refreshPreview()
        })
        root.addView(labelText("Gradient pair"))
        fun selectedGradient(start: Int) = if (Prefs.gradientAccent(prefs))
            gradientRowSelection(Prefs.gradientIndex(prefs), start, 4) else -1
        root.addView(segmented(
            Accents.gradientPairs.take(4).map { it.first }, selectedGradient(0),
            sync = { selectedGradient(0) }) { i ->
            Prefs.setGradientPair(prefs, i)
            applyAccent(); refreshPreview()
        })
        root.addView(segmented(
            Accents.gradientPairs.drop(4).map { it.first }, selectedGradient(4),
            sync = { selectedGradient(4) }) { i ->
            Prefs.setGradientPair(prefs, i + 4)
            applyAccent(); refreshPreview()
        })
        root.addView(section("Accent"))
        root.addView(accentGrid())
        accentName = TextView(this).apply {
            text = if (!Prefs.accentIsCustom(prefs)) "Theme accent" else
                (Accents.all.firstOrNull { it.second == accentColor }?.first ?: "Custom")
                    .replaceFirstChar { it.uppercaseChar() }
            textSize = 15f; typeface = regular; setTextColor(fgColor)
            setPadding(0, dp(8), 0, 0)
        }
        root.addView(accentName)
        root.addView(bodyText("Accent color for the keys and highlights."))
        root.addView(flatButton("Use theme accent") {
            Prefs.useThemeAccent(prefs)
            accentColor = Prefs.accent(prefs)
            recreateWithPage(1)
        })
        root.addView(labelText("Custom color"))
        val hexField = android.widget.EditText(this).apply {
            hint = "#E3008C"
            setText("#%06X".format(accentColor and 0xFFFFFF))
            setTextColor(fgColor); setHintTextColor(subColor)
            textSize = 16f; typeface = regular
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        }
        root.addView(hexField)
        val hexStatus = bodyText("")
        root.addView(flatButton("Use custom color") {
            val parsed = parseHexColor(hexField.text.toString())
            if (parsed == null) {
                hexStatus.text = "Use hex like #E3008C."
            } else {
                accentColor = parsed
                Prefs.setAccent(prefs, parsed)
                accentName.text = "Custom"
                val saved = (prefs.getString(Prefs.CUSTOM_COLORS, "")
                    ?.split(",")?.filter { it.isNotEmpty() }
                    ?: emptyList())
                val next = (listOf(parsed.toString()) + saved)
                    .distinct().take(12)
                prefs.edit().putString(Prefs.CUSTOM_COLORS,
                    next.joinToString(",")).apply()
                hexStatus.text = if (accentReadable(parsed, bgColor))
                    "Saved. Readable on this theme."
                else "Saved. Warning: low contrast on this theme."
                applyAccent(); refreshPreview()
            }
        })
        root.addView(hexStatus)
        // HSV sliders for the custom color.
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(accentColor, hsv)
        fun applyHsv() {
            accentColor = android.graphics.Color.HSVToColor(hsv)
            Prefs.setAccent(prefs, accentColor)
            accentName.text = "Custom"
            hexField.setText("#%06X".format(accentColor and 0xFFFFFF))
            applyAccent(); refreshPreview()
        }
        root.addView(boundSlider("Hue", 0, 360,
            { hsv[0].toInt() }, { v -> hsv[0] = v.toFloat(); applyHsv() }, unit = "°"))
        root.addView(boundSlider("Saturation", 0, 100,
            { (hsv[1] * 100).toInt() },
            { v -> hsv[1] = v / 100f; applyHsv() }))
        root.addView(boundSlider("Brightness", 0, 100,
            { (hsv[2] * 100).toInt() },
            { v -> hsv[2] = v / 100f; applyHsv() }))

        root.addView(section("Layout"))
        if (isW10Mobile(Prefs.uiMode(prefs))) {
            root.addView(labelText("Windows 10 Mobile reference size"))
            root.addView(segmented(listOf("Small", "Medium", "Large"), Prefs.w10ReferenceSize(prefs)) { i ->
                Prefs.setW10ReferenceSize(prefs,i)
                refreshPreview()
            })
            root.addView(bodyText("Flat Windows 10 Mobile modes only."))
        }
        root.addView(settingRow("Number row", "Extra row on top in modern styles (flat phone profiles use four rows)",
            Prefs.NUMBER_ROW, true))
        root.addView(buildCustomLayoutPanel())
        root.addView(labelText("Bottom-row Emoji key"))
        val emojiKeys = BottomEmojiKey.values().toList()
        root.addView(radioList(emojiKeys.map { it.displayName },
            emojiKeys.indexOf(Prefs.bottomEmojiKey(prefs))) { i ->
            Prefs.setBottomEmojiKey(prefs, emojiKeys[i])
            refreshPreview()
        })
        root.addView(bodyText("Hold the replacement key for Emoji."))
        root.addView(labelText("Key height"))
        root.addView(segmented(listOf("Compact", "Normal", "Tall"),
            prefs.getInt(Prefs.layoutReadKey(prefs, Prefs.KEY_HEIGHT), 1).coerceIn(0, 2)) { i ->
            prefs.edit().putInt(Prefs.layoutWriteKey(prefs, Prefs.KEY_HEIGHT), i).apply()
        })
        root.addView(labelText("One hand"))
        root.addView(segmented(listOf("Off", "Left", "Right"),
            Prefs.oneHand(prefs)) { i ->
            prefs.edit().putInt(Prefs.layoutWriteKey(prefs, Prefs.ONE_HAND), i).apply()
        })
        root.addView(settingRow("Cursor nub",
            "Hold it or drag from it to move the cursor. Lumia mode only.",
            Prefs.CURSOR_NUB, true))
        root.addView(labelText("Nub position"))
        root.addView(segmented(listOf("Left", "Right"),
            if (Prefs.nubSide(prefs) == NubSide.RIGHT) 1 else 0,
            sync = { if (Prefs.nubSide(prefs) == NubSide.RIGHT) 1 else 0 }) { i ->
            Prefs.setNubSide(prefs,
                if (i == 1) NubSide.RIGHT else NubSide.LEFT)
            refreshPreview(); tile?.invalidate()
        })
        root.addView(bodyText(
            "Left sits by the Z and X keys. " +
            "Right sits by the delete key. " +
            "Reset adjustments puts it back on the left."))
        root.addView(settingRow("Spacebar drag", "Hold space, then slide",
            Prefs.SPACE_DRAG, true))
        root.addView(labelText("Long-press delay"))
        root.addView(segmented(listOf("Short", "Normal", "Long"),
            prefs.getInt(Prefs.LONG_PRESS, 1).coerceIn(0, 2)) { i ->
            prefs.edit().putInt(Prefs.LONG_PRESS, i).apply()
        })
        root.addView(section("Features"))
        root.addView(settingRow("Live transcription",
            "Words appear while you speak. Tiny model, on this phone.",
            Prefs.LIVE_TRANSCRIPTION, true))
        root.addView(settingRow("Voice formatting",
            "Spoken period, comma, new line, delete that, numbers.",
            Prefs.VOICE_FORMATTING, true))
        root.addView(settingRow("Stop when quiet",
            "Finish voice after 2.5 seconds of silence.",
            Prefs.SILENCE_AUTO_STOP, false))
        root.addView(settingRow("Unicode symbols",
            "Temperature, math, arrows and more. In the three-dots menu.",
            Prefs.UNICODE_PANEL, true))
        root.addView(section("Accessibility"))
        root.addView(settingRow("Read words aloud",
            "Speaks each word you pick using an installed offline voice on Android 5+. Off by default.",
            Prefs.TTS_READBACK, false))
        root.addView(bodyText(
            "High Contrast is in Theme above. Key text size " +
            "is in Adjust. One hand is in Layout above."))
        root.addView(section("Sound and vibration"))
        root.addView(settingRow("Key sound", null, Prefs.SOUND, true))
        root.addView(sliderRow("Key sound volume",
            Prefs.SOUND_VOLUME, 0, 100, SOUND_VOLUME_DEFAULT, "%") {
            previewKeySound()
        })
        root.addView(flatButton("Preview sound") { previewKeySound() })
        root.addView(labelText("Sound pack"))
        root.addView(radioList(
            soundPackPreferenceLabels(),
            Prefs.soundPackChoiceIndex(prefs)) { i ->
            prefs.edit().putString(Prefs.SOUND_PACK,
                soundPackPreferenceId(i)).apply()
        })
        root.addView(bodyText(
            "Era automatic follows independently recreated, evidence-informed sounds " +
                "when available. Choose another pack or None to override it. " +
                "The preview uses the selected layout and sound policy."))
        root.addView(settingRow("Vibration", null, Prefs.VIBRATE, true))
        root.addView(labelText("Vibration strength"))
        root.addView(segmented(listOf("Light", "Normal", "Strong"),
            Prefs.vibrateStrength(prefs)) { i ->
            prefs.edit().putInt(Prefs.VIBRATE_STRENGTH, i).apply()
        })
        return root
    }

    private fun accentGrid(): GridLayout {
        val grid = GridLayout(this).apply { columnCount = 6 }
        for ((name, color) in Accents.all) {
            val frame = FrameLayout(this).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(46); height = dp(46)
                    setMargins(0, 0, dp(6), dp(6))
                }
                setPadding(dp(3), dp(3), dp(3), dp(3))
                contentDescription = name
                setOnClickListener {
                    accentColor = color
                    Prefs.setAccent(prefs, color)
                    accentName.text = name.replaceFirstChar { it.uppercaseChar() }
                    applyAccent(); refreshPreview()
                }
            }
            frame.addView(View(this).apply {
                setBackgroundColor(color)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT)
            })
            accentSquares.add(color to frame)
            grid.addView(frame)
        }
        return grid
    }

    // ---------- adjust page ----------
    private fun refreshPreview() {
        val pv = preview ?: return
        pv.theme = theme
        pv.style = Prefs.style(prefs)
        pv.accent = accentColor
        pv.gradientAccent = Prefs.gradientAccent(prefs)
        pv.gradientPair = Prefs.gradientPair(prefs)
        pv.keyHeightDp = Prefs.keyHeightDp(prefs)
        pv.numberRowEnabled = Prefs.numberRow(prefs)
        pv.nubEnabled = Prefs.cursorNub(prefs)
        pv.nubSide = Prefs.nubSide(prefs)
        pv.uiMode = Prefs.uiMode(prefs)
        pv.archaeologyComma = Prefs.archaeologyComma(prefs)
        pv.commaChoice = Prefs.commaChoice(prefs)
        pv.enabledLanguageChoices = Prefs.enabledLanguages(prefs)
        pv.multipleLanguages = pv.enabledLanguageChoices.size > 1
        pv.spaceLangLabel = if (pv.multipleLanguages) Prefs.activeLanguage(prefs).displayName else null
        pv.toolbarStyle = Prefs.toolbarStyle(prefs)
        pv.toolbarEmojiVisible = Prefs.toolbarEmoji(prefs)
        pv.toolbarMaster = Prefs.toolbarMaster(prefs)
        pv.toolbarCollapsed = Prefs.toolbarCollapsed(prefs)
        pv.toolbarMenuLeft = Prefs.toolbarMenuLeft(prefs)
        pv.toolbarConfig = Prefs.toolbarConfig(prefs)
        pv.bottomEmojiKey = Prefs.bottomEmojiKey(prefs)
        pv.spacebarMode = if (Archaeology.active(pv.uiMode, pv.style))
            Archaeology.spaceMode(pv.uiMode, pv.multipleLanguages, Prefs.spacebarMode(prefs))
            else Prefs.spacebarMode(prefs)
        pv.metroAnim = Prefs.metroAnim(prefs)
        pv.language = Prefs.activeLanguage(prefs)
        pv.editorMode = true
        pv.selectedKeyCode = selectedKeyCode
        pv.oneHand = Prefs.oneHand(prefs)
        pv.suggestionsEnabled = true
        pv.suggestions = listOf("the", "them", "then")
        pv.applyAdjustments(prefs)
    }

    private fun sliderRow(
        label: String, key: String, min: Int, max: Int, def: Int,
        unit: String, onStop: (() -> Unit)? = null
    ): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(2))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(this).apply {
            text = label; textSize = 18f; typeface = regular
            setTextColor(fgColor)
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val value = TextView(this).apply {
            textSize = 15f; typeface = regular; setTextColor(effectiveAccent)
        }
        head.addView(value)
        root.addView(head)
        val bar = MetroSeekBar(this).apply {
            this.max = max - min
            progress = (prefs.getInt(Prefs.layoutReadKey(prefs, key), def).coerceIn(min, max) - min)
            updatePalette(effectiveAccent, fgColor, subColor)
            contentDescription = label
        }
        fun show(v: Int) { value.text = "$v$unit" }
        show(bar.progress + min)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, prog: Int, fromUser: Boolean) {
                val v = prog + min
                show(v)
                if (fromUser) {
                    prefs.edit().putInt(Prefs.layoutWriteKey(prefs, key), v).apply()
                    refreshPreview()
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {
                onStop?.invoke()
            }
        })
        sliders.add(bar); sliderValues.add(value)
        root.addView(bar)
        return root
    }

    // Key sound preview (1.1.14): same synth + SoundPool path as
    // the keyboard, at the slider volume. Loads once, off thread.
    private var previewPool: android.media.SoundPool? = null
    private val previewIds = HashMap<SoundPack, Int>()
    @Volatile private var previewReady = false
    private fun previewKeySound() {
        val pack = Prefs.soundPack(prefs)
        val volume = Prefs.soundVolume(prefs)
        if (!keySoundAudible(Prefs.sound(prefs), pack, volume)) return
        if (previewReady) {
            val vol = soundVolumeFraction(volume)
            previewIds[pack]?.let {
                try { previewPool?.play(it, vol, vol, 1, 0, 1f) }
                catch (_: Exception) { }
            }
            return
        }
        Thread {
            try {
                @Suppress("DEPRECATION")
                val pool = android.media.SoundPool(4,
                    android.media.AudioManager.STREAM_SYSTEM, 0)
                for (pk in SoundPack.values()) {
                    if (pk == SoundPack.NONE) continue
                    val file = File(cacheDir,
                        "keysound-" + pk.id + ".wav")
                    if (!file.exists() || file.length() == 0L)
                        file.writeBytes(KeySoundSynth.wav(pk))
                    previewIds[pk] = pool.load(file.absolutePath, 1)
                }
                previewPool = pool
                pool.setOnLoadCompleteListener { _, _, status ->
                    if (status == 0) {
                        previewReady = true
                        runOnUiThread { previewKeySound() }
                    }
                }
            } catch (_: Exception) { }
        }.start()
    }

    private fun keyDisplayName(code: String): String = when (code) {
        Layouts.SHIFT -> "Shift"
        Layouts.BACK -> "Delete"
        Layouts.SPACE -> "Space"
        Layouts.ENTER -> "Enter"
        Layouts.SYM -> "&123"
        Layouts.SYM2 -> "Symbols"
        Layouts.ABC -> "abc"
        Layouts.EMOJI -> "Emoji"
        Layouts.BOTTOM_EMOJI_SLOT -> "Bottom-row " + Prefs.bottomEmojiKey(prefs).displayName
        Layouts.ENG -> "ENG"
        "," -> "Comma"
        "." -> "Period"
        else -> code.uppercase()
    }

    private fun refreshKeyEditor() {
        editorLabel?.text = "Selected key: " + keyDisplayName(selectedKeyCode)
        editorUpdaters.forEach { it() }
    }

    /** Slider bound to a live getter/setter (Keys editor). */
    private fun boundSlider(
        label: String, min: Int, max: Int,
        get: () -> Int, set: (Int) -> Unit, unit: String = "%"
    ): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(2))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(this).apply {
            text = label; textSize = 18f; typeface = regular
            setTextColor(fgColor)
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val value = TextView(this).apply {
            textSize = 15f; typeface = regular; setTextColor(effectiveAccent)
        }
        head.addView(value)
        root.addView(head)
        val bar = MetroSeekBar(this).apply {
            this.max = max - min
            progress = get().coerceIn(min, max) - min
            updatePalette(effectiveAccent, fgColor, subColor)
            contentDescription = label
        }
        value.text = "${get().coerceIn(min, max)}$unit"
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, prog: Int, fromUser: Boolean) {
                val v = prog + min
                value.text = "$v$unit"
                if (fromUser) {
                    set(v)
                    refreshPreview()
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        sliders.add(bar); sliderValues.add(value)
        editorUpdaters.add {
            val v = get().coerceIn(min, max)
            bar.progress = v - min
            value.text = "$v$unit"
        }
        root.addView(bar)
        return root
    }

    /** Keyboard → Layout: named, independently saved English letter presets.
     * Adjust continues to control only size, spacing and physical appearance. */
    private fun buildCustomLayoutPanel(): LinearLayout {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(labelText("English letter layouts"))
        if (Prefs.uiMode(prefs) == KbUiMode.PC) {
            panel.addView(bodyText("Full PC uses its fixed physical layout."))
            return panel
        }
        val activeStatus = bodyText("")
        panel.addView(activeStatus)
        panel.addView(bodyText("Layouts are saved for ${Prefs.uiMode(prefs).displayName}."))
        if (Prefs.activeLanguage(prefs) != KbLanguage.EN)
            panel.addView(bodyText("Switch to English to use these layouts."))

        val savedList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(savedList)
        val status = bodyText("")
        panel.addView(status)
        val editor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
        }
        val draft = CustomLayoutDraft(Prefs.activeCustomRows(prefs))
        var editing: String? = null
        val editorTitle = labelText("New layout")
        editor.addView(editorTitle)
        val name = EditText(this).apply {
            setSingleLine(true); hint = "Layout name"; contentDescription = "Layout name"
            setTextColor(fgColor); setHintTextColor(subColor); textSize = 17f
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }
        editor.addView(name)
        editor.addView(bodyText("Tap two letter tiles to swap them. Changes stay in the preview until you save."))
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        editor.addView(grid)

        fun drawDraft() {
            grid.removeAllViews()
            draft.encoded.split('/').forEachIndexed { r, letters ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                letters.forEachIndexed { c, letter ->
                    val chosen = draft.selected == (r to c)
                    val tile = TextView(this).apply {
                        text = letter.uppercase()
                        contentDescription = "${letter.uppercase()}, row ${r+1}, position ${c+1}" +
                            if (chosen) ", selected" else ""
                        typeface = regular; textSize = 16f; gravity = Gravity.CENTER
                        minHeight = dp(48)
                        setTextColor(if (chosen) Color.WHITE else fgColor)
                        background = GradientDrawable().apply {
                            setColor(if (chosen) effectiveAccent else bgColor)
                            setStroke(dp(1), if (chosen) fgColor else subColor)
                        }
                        layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
                            .apply { setMargins(dp(1), dp(2), dp(1), dp(2)) }
                        setOnClickListener {
                            if (!draft.tap(r, c)) status.text = "The semicolon must stay in the top or home row."
                            else status.text = ""
                            drawDraft()
                        }
                    }
                    row.addView(tile)
                }
                grid.addView(row)
            }
        }

        fun startEditor(rows: String, original: String?) {
            draft.load(rows); editing = original
            editorTitle.text = if (original == null) "New layout" else "Edit ${original}"
            name.setText(original.orEmpty()); name.error = null
            status.text = ""; editor.visibility = View.VISIBLE; drawDraft()
            editor.post {
                if (editor.visibility == View.VISIBLE)
                    editor.requestRectangleOnScreen(android.graphics.Rect(0,0,editor.width,minOf(editor.height,dp(180))),false)
            }
        }

        fun openEditor(rows: String, original: String?) {
            if (editor.visibility == View.VISIBLE) {
                android.app.AlertDialog.Builder(this).setTitle("Replace current draft?")
                    .setMessage("Unsaved changes will be discarded.")
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("Continue") { _, _ -> startEditor(rows,original) }.show()
            } else startEditor(rows,original)
        }

        fun refreshList() {
            val active = Prefs.activeCustomRows(prefs)
            activeStatus.text = "Active: " + Prefs.activeCustomLayoutName(prefs)
            savedList.removeAllViews()
            val builtins = listOf(NamedCustomLayout("QWERTY", CustomLayoutCatalog.qwerty),
                NamedCustomLayout("Colemak", CustomLayoutCatalog.colemak))
            fun action(text: String, description: String, click: () -> Unit): TextView =
                flatButton(text, click).apply {
                    contentDescription = description
                    setPadding(dp(4),dp(8),dp(4),dp(8)); minHeight = dp(48)
                    layoutParams = LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f)
                        .apply { setMargins(dp(2),dp(3),dp(2),dp(3)) }
                }
            fun applyEntry(entry: NamedCustomLayout) {
                val error = Prefs.applySavedCustomLayout(prefs,entry.name)
                status.text = error ?: "Applied: ${entry.name}"
                refreshPreview(); tile?.invalidate(); refreshList()
            }
            savedList.addView(labelText("Built-in"))
            val builtinRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (entry in builtins) {
                builtinRow.addView(action(entry.name + if (active == entry.rows) " ✓" else "",
                    if (active == entry.rows) "${entry.name}, active" else "Use ${entry.name}") { applyEntry(entry) })
            }
            savedList.addView(builtinRow)
            savedList.addView(labelText("My layouts"))
            val saved = Prefs.customLayoutPresets(prefs)
            if (saved.isEmpty()) savedList.addView(bodyText("No custom layouts yet."))
            for (entry in saved) {
                savedList.addView(labelText(entry.name + if (entry.rows == active) " · Active" else ""))
                savedList.addView(bodyText(entry.rows.replace('/', ' ')))
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(action(if (entry.rows == active) "Active" else "Use", "Apply ${entry.name}") { applyEntry(entry) })
                row.addView(action("Edit","Edit ${entry.name}") { openEditor(entry.rows,entry.name) })
                row.addView(action("Delete","Delete ${entry.name}") {
                    android.app.AlertDialog.Builder(this).setTitle("Delete ${entry.name}?")
                        .setMessage(if (entry.rows == Prefs.activeCustomRows(prefs)) "QWERTY will be applied." else "Only this saved layout is removed.")
                        .setNegativeButton("Cancel",null)
                        .setPositiveButton("Delete") { _, _ ->
                            val error = Prefs.deleteSavedCustomLayout(prefs,entry.name)
                            status.text = error ?: "Deleted ${entry.name}"
                            refreshPreview(); tile?.invalidate(); refreshList()
                        }.show()
                })
                savedList.addView(row)
            }
        }

        panel.addView(flatButton("+ New layout") { openEditor(Prefs.activeCustomRows(prefs),null) }, panel.indexOfChild(savedList))
        panel.addView(editor)
        editor.addView(flatButton("Use QWERTY as starting point") {
            draft.load(CustomLayoutCatalog.qwerty); drawDraft(); status.text = ""
        })
        editor.addView(flatButton("Use Colemak as starting point") {
            draft.load(CustomLayoutCatalog.colemak); drawDraft(); status.text = ""
        })
        editor.addView(flatButton("Enter rows manually") {
            val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20),0,dp(20),0) }
            val rowFields = draft.encoded.split('/').mapIndexed { i, value ->
                EditText(this).apply {
                    setSingleLine(true); setText(value)
                    contentDescription = listOf("Top row","Home row","Bottom row")[i]
                    inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                }.also { fields.addView(it) }
            }
            val dialog = android.app.AlertDialog.Builder(this).setTitle("Edit letter rows")
                .setMessage("All 26 letters exactly once; 9–10, 9–10 and 7 keys. Optional semicolon on top or home row.")
                .setView(fields).setNegativeButton("Cancel",null).setPositiveButton("Apply",null).create()
            dialog.setOnShowListener {
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val raw = rowFields.joinToString("/") { it.text.toString() }
                    val error = CustomLetters.validationError(raw)
                    if (error == null && draft.load(raw)) { drawDraft(); dialog.dismiss() }
                    else rowFields.first().error = error ?: "Invalid rows"
                }
            }
            dialog.show()
        })
        editor.addView(flatButton("Save and apply") {
            val n = name.text.toString()
            val error = if (editing != null) Prefs.editAndApplyCustomLayout(prefs,editing!!,n,draft.encoded)
                else Prefs.saveAndApplyCustomLayout(prefs,n,draft.encoded)
            if (error != null) { status.text = error; name.error = error }
            else {
                status.text = (if (CustomLayoutCatalog.builtinName(draft.encoded) != null) "Applied: " else "Saved and applied: ") + Prefs.activeCustomLayoutName(prefs)
                name.error = null; editor.visibility = View.GONE; editing = null
                refreshPreview(); tile?.invalidate(); refreshList()
            }
        })
        editor.addView(flatButton("Cancel editing") { editor.visibility = View.GONE; editing = null; status.text = "" })
        refreshList()
        return panel
    }

    private fun buildAdjustPage(): LinearLayout {
        val root = pageRoot()
        root.addView(bodyText("Preview. Adjustments are saved independently for " + Prefs.uiMode(prefs).displayName + "."))
        // The fixed Reset to defaults button remains reachable while scrolling.
        root.addView(bodyText("Tap Reset to defaults above to restore this profile or all settings."))
        val pv = KeyboardView(this)
        val host = KeyboardPreviewHost(this, pv).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, dp(6), 0, dp(6))
            }
        }
        preview = pv
        pv.keySelectListener = { code ->
            selectedKeyCode = code
            refreshKeyEditor()
            refreshPreview()
        }
        root.addView(host)
        refreshPreview()

        // Keys editor: tap a key in the preview, size it on its own.
        root.addView(section("Keys"))
        root.addView(bodyText("Tap a key in the preview to select it."))
        val selLabel = labelText("")
        editorLabel = selLabel
        root.addView(selLabel)
        fun curOv(): KeyOverride =
            Prefs.keyOverrides(prefs)[selectedKeyCode] ?: KeyOverride()
        root.addView(boundSlider("Key width",
            KeyOverride.WIDTH_MIN, KeyOverride.WIDTH_MAX,
            { curOv().widthPct },
            { v -> Prefs.setKeyOverride(prefs, selectedKeyCode,
                curOv().copy(widthPct = v)) }))
        root.addView(boundSlider("Key height",
            KeyOverride.HEIGHT_MIN, KeyOverride.HEIGHT_MAX,
            { curOv().heightPct },
            { v -> Prefs.setKeyOverride(prefs, selectedKeyCode,
                curOv().copy(heightPct = v)) }))
        root.addView(boundSlider("Key label size",
            KeyOverride.LABEL_MIN, KeyOverride.LABEL_MAX,
            { curOv().labelPct },
            { v -> Prefs.setKeyOverride(prefs, selectedKeyCode,
                curOv().copy(labelPct = v)) }))
        root.addView(flatButton("Reset this key") {
            Prefs.setKeyOverride(prefs, selectedKeyCode, KeyOverride())
            refreshKeyEditor(); refreshPreview()
        })
        root.addView(labelText("Row height"))
        val rowNames = (if (Prefs.uiMode(prefs) == KbUiMode.PC) listOf("function" to "Function row") else emptyList()) + listOf(
            "number" to "Number row", "top" to "Top row",
            "home" to "Home row", "z" to "Z row", "bottom" to "Bottom row")
        for ((id, name) in rowNames) {
            root.addView(boundSlider(name, RowHeights.MIN, RowHeights.MAX,
                { Prefs.rowHeights(prefs)[id] ?: 100 },
                { v -> Prefs.setRowHeight(prefs, id, v) }))
        }
        root.addView(flatButton("Reset all keys") {
            Prefs.resetKeyAdjustments(prefs)
            refreshKeyEditor(); refreshPreview()
        })
        refreshKeyEditor()

        root.addView(section("Size"))
        val curSize = sizePresetFor(Prefs.adjHeight(prefs),
            Prefs.adjLabel(prefs))
        root.addView(labelText("Keyboard size"))
        root.addView(segmented(listOf("Small", "Medium", "Large"),
            when (curSize) {
                KbSizePreset.SMALL -> 0
                KbSizePreset.LARGE -> 2
                else -> 1
            }) { i ->
            val (h, l) = sizePresetValues(when (i) {
                0 -> KbSizePreset.SMALL
                2 -> KbSizePreset.LARGE
                else -> KbSizePreset.MEDIUM
            })
            prefs.edit().putInt(Prefs.layoutWriteKey(prefs, Prefs.ADJ_HEIGHT), h)
                .putInt(Prefs.layoutWriteKey(prefs, Prefs.ADJ_LABEL), l).apply()
            recreateWithPage(2)
        })
        if (curSize == KbSizePreset.CUSTOM)
            root.addView(bodyText("Custom size. Sliders below."))
        root.addView(sliderRow("Keyboard height", Prefs.ADJ_HEIGHT,
            Adjust.HEIGHT_MIN, Adjust.HEIGHT_MAX, Adjust.HEIGHT_DEF, "%"))
        root.addView(settingRow("Override reference key spacing", "Use exact spacing slider rather than the era reference minimum.", Prefs.ADJ_GAP_EXACT, false) { refreshPreview() })
        root.addView(sliderRow("Key spacing", Prefs.ADJ_GAP,
            Adjust.GAP_MIN, Adjust.GAP_MAX, Adjust.GAP_DEF, " dp"))
        root.addView(sliderRow("Key text size", Prefs.ADJ_LABEL,
            Adjust.LABEL_MIN, Adjust.LABEL_MAX, Adjust.LABEL_DEF, "%"))
        root.addView(sliderRow("Bottom padding", Prefs.ADJ_BOTTOM,
            Adjust.BOTTOM_MIN, Adjust.BOTTOM_MAX, Adjust.BOTTOM_DEF, " dp"))
        root.addView(sliderRow("Toolbar height", Prefs.ADJ_STRIP,
            Adjust.STRIP_MIN, Adjust.STRIP_MAX, Adjust.STRIP_DEF, " dp"))
        root.addView(settingRow("Show toolbar for this keyboard", "Profile switch; master toolbar switch is in Keyboard settings.",
            Prefs.ADJ_TOOLBAR, true) { refreshPreview() })
        root.addView(settingRow("Wide spacebar", null,
            Prefs.ADJ_SPACE_WIDE, false) { refreshPreview() })
        root.addView(settingRow("Key borders", null,
            Prefs.ADJ_BORDERS, false) { refreshPreview() })

        root.addView(section("Key popup"))
        root.addView(settingRow("Show popup", "Big letter while pressing",
            Prefs.ADJ_POPUP_ON, true) { refreshPreview() })
        root.addView(sliderRow("Popup size", Prefs.ADJ_POPUP,
            Adjust.POPUP_MIN, Adjust.POPUP_MAX, Adjust.POPUP_DEF, "%"))

        root.addView(section("Cursor nub"))
        root.addView(settingRow("Show nub", "Hold it or drag from it to move the cursor. It stays in place.",
            Prefs.CURSOR_NUB, true) { refreshPreview() })
        root.addView(labelText("Nub position"))
        root.addView(segmented(listOf("Left", "Right"),
            if (Prefs.nubSide(prefs) == NubSide.RIGHT) 1 else 0,
            sync = { if (Prefs.nubSide(prefs) == NubSide.RIGHT) 1 else 0 }) { i ->
            Prefs.setNubSide(prefs,
                if (i == 1) NubSide.RIGHT else NubSide.LEFT)
            refreshPreview(); tile?.invalidate()
        })
        root.addView(bodyText("Left sits by the Z and X keys. Right sits by the delete key."))
        root.addView(sliderRow("Nub size", Prefs.ADJ_NUB_SIZE,
            Adjust.NUB_MIN, Adjust.NUB_MAX, Adjust.NUB_DEF, "%"))
        root.addView(sliderRow("Nub opacity", Prefs.ADJ_NUB_ALPHA,
            Adjust.NUB_ALPHA_MIN, Adjust.NUB_ALPHA_MAX, Adjust.NUB_ALPHA_DEF, "%"))
        root.addView(sliderRow("Cursor speed", Prefs.ADJ_CURSOR_SPEED,
            Adjust.CURSOR_SPEED_MIN, Adjust.CURSOR_SPEED_MAX,
            Adjust.CURSOR_SPEED_DEF, "%"))
        root.addView(bodyText(
            "Cursor speed also applies to spacebar drag. " +
            "Hold the nub or drag from it to move the cursor."))

        root.addView(section("Press"))
        root.addView(labelText("Long-press delay"))
        root.addView(segmented(listOf("Short", "Normal", "Long"),
            prefs.getInt(Prefs.LONG_PRESS, 1).coerceIn(0, 2)) { i ->
            prefs.edit().putInt(Prefs.LONG_PRESS, i).apply()
        })
        return root
    }

    // ---------- typing page ----------
    private fun buildTypingPage(): LinearLayout {
        val root = pageRoot()
        root.addView(section("Suggestions"))
        root.addView(settingRow("Suggestions", "Master word strip switch; per-language choices below are remembered.",
            Prefs.SUGGESTIONS, true))
        root.addView(settingRow("Emoji suggestions",
            "Type crunch, tap the chicken",
            Prefs.EMOJI_SUGGESTIONS, true))
        val cronchStatus = bodyText(cronchModeStatus(Prefs.cronchMode(prefs)))
        root.addView(settingRow("CRONCH Mode",
            "Poultry Prediction Engine, CRONCH suggestions " +
            "and CRONCH themes.",
            Prefs.CRONCH_MODE, true) {
            val on = prefs.getBoolean(Prefs.CRONCH_MODE, true)
            val fallback = Prefs.setCronchMode(prefs, on)
            cronchStatus.text = when {
                fallback != null -> "CRONCH Mode off. Theme switched to " +
                    themeLabel(fallback) + "."
                else -> cronchModeStatus(on)
            }
            if (fallback != null) {
                theme = fallback; recreateWithPage(3)
            } else { refreshThemePicker(); refreshPreview() }
        })
        root.addView(cronchStatus)
        root.addView(labelText("Auto-correct"))
        val modes = listOf(
            AutocorrectMode.OFF to "Off",
            AutocorrectMode.SUGGEST to "Suggest only",
            AutocorrectMode.AUTOFIX to "Auto-fix"
        )
        root.addView(radioList(modes.map { it.second },
            modes.indexOfFirst { it.first == Prefs.autocorrectMode(prefs) }
                .coerceAtLeast(1)) { i ->
            Prefs.setAutocorrectMode(prefs, modes[i].first)
        })
        root.addView(bodyText(
            "Suggest only: space keeps your word. Tap a suggestion to use it."))
        root.addView(settingRow("Suggestions for app-entered text",
            "Refresh suggestions as the active app enters text, including dictation. Off keeps regular keyboard typing predictions.",
            Prefs.APP_TEXT_SUGGESTIONS, true))
        root.addView(settingRow("Chat field compatibility",
            "Allow offline suggestions and swipe in ordinary message fields that request no suggestions. Never override passwords, addresses, private learning or app-owned completion.",
            Prefs.CHAT_COMPATIBILITY, true))
        root.addView(settingRow("Auto-capitalize", "Sentence starts and standalone English I, including contractions.", Prefs.AUTOCAP, true))
        root.addView(settingRow("Double-space period", null, Prefs.DOUBLE_SPACE, true))
        root.addView(settingRow("Return to letters after punctuation", null, Prefs.RETURN_AFTER_PUNCT, false))
        root.addView(settingRow("Return to ABC after a number", "Only in number/symbol layouts. Each digit restarts the delay; numeric-only fields stay numeric.", Prefs.RETURN_AFTER_NUMBER, false))
        root.addView(sliderRow("Number return delay", Prefs.NUMBER_RETURN_DELAY, 0, NUMBER_RETURN_MAX_MS, 0, " ms"))
        root.addView(settingRow("Swipe typing",
            "Glide across letters to type a word",
            Prefs.SWIPE_TYPING, true))
        root.addView(settingRow("Adaptive touch targets",
            "Use current word suggestions to gently expand nearby letter targets at ambiguous seams. Centers and sensitive fields are unchanged.",
            Prefs.ADAPTIVE_TAP, true))
        Prefs.ensureUnfilteredMigration(prefs)
        root.addView(settingRow("Unfiltered dictionary",
            "Includes offensive words as manual completions only when almost spelled out.",
            Prefs.UNFILTERED_DICTIONARY, false) {
            val on = prefs.getBoolean(Prefs.UNFILTERED_DICTIONARY, false)
            prefs.edit().putBoolean(Prefs.UNFILTERED_MIGRATED, true)
                .putBoolean(Prefs.ALLOW_OFFENSIVE, on)
                .putBoolean(Prefs.RACIAL_SLUR_PREDICTIONS, on).apply()
        })
        root.addView(settingRow("Slang dictionary",
            "Gen X to Gen Alpha, plus CRONCH", Prefs.SLANG_DICT, true))
        root.addView(settingRow("Tech dictionary",
            "adb, fastboot, HyperOS, every maker and OS",
            Prefs.TECH_DICT, true))
        root.addView(settingRow("Clipboard suggestions",
            "Fresh copy shows in the strip for a few seconds",
            Prefs.CLIP_SUGGESTIONS, true))
        root.addView(settingRow("Screenshot paste",
            "A fresh screenshot shows in the strip with full photo access and clipboard history enabled. Tap to paste it. If access is limited, use Gallery in the clipboard panel.",
            Prefs.SCREENSHOT_CHIP, true))
        val shotPerm = if (Build.VERSION.SDK_INT >= 33)
            android.Manifest.permission.READ_MEDIA_IMAGES
        else android.Manifest.permission.READ_EXTERNAL_STORAGE
        screenshotAccessStatus = bodyText("")
        screenshotAccessButton = flatButton("Allow photo access") {
            val permissions = if (Build.VERSION.SDK_INT >= 34)
                arrayOf(shotPerm, android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            else arrayOf(shotPerm)
            if (Build.VERSION.SDK_INT >= 23) requestPermissions(permissions, 41)
        }
        root.addView(screenshotAccessStatus)
        root.addView(screenshotAccessButton)
        screenshotAppSettingsButton = flatButton("Open Android app permissions") {
            try {
                startActivity(android.content.Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + packageName)))
            } catch (_: Exception) { /* permission request remains available */ }
        }
        root.addView(screenshotAppSettingsButton)
        refreshScreenshotPermission()
        if (Edition.MODERN) {
            root.addView(settingRow("Autofill suggestions",
                "From your autofill provider. Android 11 or newer.",
                Prefs.AUTOFILL_SUGGESTIONS, true))
            if (Build.VERSION.SDK_INT >= 26) {
                val am = getSystemService(
                    android.view.autofill.AutofillManager::class.java)
                if (am != null && !am.hasEnabledAutofillServices()) {
                    root.addView(bodyText(
                        "No autofill provider is turned on in Android settings."))
                }
            }
        }
        root.addView(settingRow("Switch back after emoticon",
            "Return to letters after an ASCII face",
            Prefs.EMOTICON_SWITCH_BACK, Prefs.emoticonSwitchBackDefault(prefs)))

        root.addView(section("Learned words"))
        root.addView(settingRow("Learn words", "Saved on this phone only",
            Prefs.LEARN, true))
        val learnedCount = Prefs.allLearnedCount(prefs)
        root.addView(bodyText("$learnedCount learned across all languages. Hold a suggestion to add it."))
        root.addView(flatButton("Clear all learned words") {
            android.app.AlertDialog.Builder(this)
                .setTitle("Clear personal dictionary?")
                .setMessage("Remove learned words and local context from every language. Built-in dictionaries are kept.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ ->
                    Prefs.clearLearnedWords(prefs)
                    recreateWithPage(3)
                }.show()
        })

        root.addView(section("Clipboard"))
        root.addView(settingRow("Clipboard history", "Text and images, on this phone",
            Prefs.CLIP_HISTORY_ON, true))
        root.addView(labelText("Clipboard photos"))
        root.addView(segmented(listOf("Grid", "List"), if (Prefs.clipPhotoGrid(prefs)) 0 else 1,
            sync = { if (Prefs.clipPhotoGrid(prefs)) 0 else 1 }) { i ->
            prefs.edit().putBoolean(Prefs.CLIP_PHOTO_GRID, i == 0).apply()
        })
        root.addView(flatButton("Clear clipboard history") {
            // Reset the live IME as well as persisted history. Keep temporary
            // transfer URIs separate from history entries.
            val ids = ImageHistory.decode(prefs.getString(Prefs.CLIP_IMAGES,null))
                .ordered().map { it.id }.toSet()
            Prefs.resetClipHistory(prefs)
            File(filesDir, "clip_images").listFiles()?.filter { it.name.substringBefore('.') in ids }
                ?.forEach { it.delete() }
            recreateWithPage(3)
        })
        root.addView(flatButton("Clear temporary photo transfers") {
            android.app.AlertDialog.Builder(this)
                .setTitle("Clear temporary photo transfers?")
                .setMessage("Other apps may still be using selected or converted photos. Clear only if those transfers are finished; you may need to select the photo again. Clipboard history is kept.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ ->
                    File(filesDir, "clip_images").listFiles()?.filter {
                        it.name.startsWith("picked-") || it.name.startsWith("converted-")
                    }?.forEach { it.delete() }
                    android.widget.Toast.makeText(this,"Temporary transfers cleared.",android.widget.Toast.LENGTH_SHORT).show()
                }.show()
        })
        root.addView(bodyText("Image paste works in apps that accept images."))

        root.addView(section("Language"))
        root.addView(bodyText(
            "Tap to turn languages on. Tap the language key to switch. " +
            "Hold it to come back here."))
        var selection = LanguageSelectionState(Prefs.enabledLanguages(prefs),Prefs.activeLanguage(prefs))
        val languageRows = LinkedHashMap<KbLanguage, Triple<LinearLayout,TextView,TextView>>()
        val languageSuggestionRows = LinkedHashMap<KbLanguage, View>()
        fun updateLanguages() {
            for ((lang, views) in languageRows) {
                val (row,name,state) = views
                val enabled = lang in selection.enabled
                val current = lang == selection.active
                name.text = lang.displayName + if (current) "  ·  current" else ""
                state.text = if (enabled) "On" else "Off"
                state.setTextColor(if (enabled) effectiveAccent else subColor)
                row.contentDescription = "${lang.displayName}. ${if(enabled) "On" else "Off"}${if(current) ", current" else ""}. Tap to toggle, hold to select."
                languageSuggestionRows[lang]?.visibility = if(enabled) View.VISIBLE else View.GONE
            }
        }
        fun applyLanguage(next: LanguageSelectionState) {
            selection = next
            Prefs.setLanguages(prefs, selection.enabled, selection.active)
            // Preserve this screen, ScrollView and actual anchor. No recreate;
            // row labels refresh in place, and the keyboard preview is updated.
            updateLanguages()
            refreshPreview()
        }
        for (lang in KbLanguage.values()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(9), 0, dp(9))
                isFocusable = true
            }
            val name = TextView(this).apply {
                textSize = 17f; typeface = regular; setTextColor(fgColor)
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val state = TextView(this).apply { textSize = 15f; typeface = regular }
            row.addView(name); row.addView(state)
            row.setOnClickListener { applyLanguage(selection.toggle(lang)) }
            row.setOnLongClickListener { applyLanguage(selection.activate(lang)); true }
            languageRows[lang] = Triple(row,name,state)
            root.addView(row)
            val suggestRow=settingRow("Suggest text · ${lang.displayName}",
                "Applies when master Suggestions is on.",Prefs.languageSuggestionKey(lang),true)
            languageSuggestionRows[lang]=suggestRow
            root.addView(suggestRow)
        }
        updateLanguages()
        root.addView(bodyText("Hold a language to make it current."))

        if (Edition.MODERN) {
            root.addView(section("Voice"))
            val baseVerified =
                VoiceModelsStore.bundledVerified(this, VoiceModels.small)
            root.addView(bodyText(
                "Offline voice. Audio is not saved or sent. Transcription may take a moment. " +
                if (baseVerified) "Tiny provides live text; choose a model below for final transcription."
                else "Bundled models unavailable."))
            val engines = listOf(
                VoiceEnginePref.AUTO to "Auto",
                VoiceEnginePref.WHISPER to "Whisper",
                VoiceEnginePref.ANDROID to "Android on-device")
            root.addView(radioList(engines.map { it.second },
                engines.indexOfFirst { it.first == Prefs.voiceEngine(prefs) }
                    .coerceAtLeast(0)) { i ->
                prefs.edit().putString(Prefs.VOICE_ENGINE, engines[i].first.id)
                    .apply()
            })
            // GPU-SETTINGS-BEGIN
            if (WhisperGpu.eligible(this)) {
                root.addView(bodyText("Vulkan GPU: experimental final transcription, with CPU fallback. Live text stays on CPU."))
                root.addView(bodyText("Last final decode: ${WhisperGpu.lastRoute} · ${WhisperGpu.lastElapsedMs} ms" +
                    if (WhisperGpu.failedThisProcess()) " · GPU disabled for this process after a failed attempt." else ""))
                root.addView(radioList(listOf("CPU (recommended)", "Try Vulkan GPU"),
                    if (prefs.getBoolean(Prefs.VOICE_GPU, false)) 1 else 0) { i ->
                    prefs.edit().putBoolean(Prefs.VOICE_GPU, i == 1).apply()
                })
            }
            // GPU-SETTINGS-END
            val model = Prefs.voiceModel(prefs)
            root.addView(bodyText(
                voiceAvailabilityText(
                    VoiceModelsStore.availability(this, model))))
            val models = VoiceModels.all
            root.addView(radioList(models.map {
                it.label + " · " + formatBytes(it.sizeBytes)
            }, models.indexOf(model).coerceAtLeast(0)) { i ->
                prefs.edit().putString(Prefs.VOICE_MODEL, models[i].id).apply()
                recreateWithPage(3)
            })
        } else {
            root.addView(section("Voice"))
            root.addView(bodyText(
                "Legacy uses installed on-device Android speech on Android 12 or newer, when available. No cloud fallback. Whisper is in Modern."))
        }
        return root
    }

    // ---------- about page ----------
    private fun buildAboutPage(): LinearLayout {
        val root = pageRoot()
        root.addView(TextView(this).apply {
            text = "About"
            textSize = 42f; typeface = light; setTextColor(fgColor)
            includeFontPadding = true
        })
        root.addView(bodyText(
            "Lumia Keyboard Reborn " + installedVersionName(this) + " · " + Edition.NAME + " Edition"))
        root.addView(bodyText(if (Edition.MODERN)
            "Android 8 or newer. Whisper voice, inline autofill, " +
            "image paste, Material You, big dictionary."
        else
            "Android 4.0 or newer. Lightweight: typing, languages, " +
            "ASCII faces, clipboard text, cursor nub."))
        root.addView(bodyText("Poultry Prediction Engine™"))
        root.addView(TextView(this).apply {
            text = "CRONCH Labs"
            textSize = 16f; typeface = regular; setTextColor(effectiveAccent)
            setPadding(0, dp(6), 0, dp(6))
        })
        root.addView(section("What it is"))
        root.addView(bodyText(
            "A Windows Phone style keyboard, rebuilt from how it worked. " +
            "Original code. No Microsoft code or assets."))
        root.addView(section("Privacy"))
        root.addView(bodyText(
            "Clipboard and learned words stay on this phone. Personal learning is disabled in protected fields and when an app requests no personalized learning. " +
            "Voice audio is processed on this phone and not saved. " +
            "Autofill suggestions come from your provider; credentials " +
            "never pass through this keyboard. Neither edition requests internet access. " +
            "System speech is on-device only; app cloud backup is disabled."))
        root.addView(bodyText(
            "Suggestions can follow text inserted by other apps, including their dictation. " +
            "Lumia does not record audio for this feature; its own microphone starts only when you start voice typing. " +
            "Turn off Suggestions for app-entered text in Typing. Other apps govern their own dictation privacy."))
        root.addView(section("Keyboard log"))
        root.addView(bodyText(
            "Events only, tagged by part: cursor, swipe, voice, " +
            "dictionary, mode, crash. Never typed, clipboard, or " +
            "transcript contents. Last 500 events, on this phone."))
        root.addView(settingRow("Diagnostics log",
            "Record events for bug reports", Prefs.DIAGNOSTICS, true))
        root.addView(flatButton("Copy log") {
            val cm = getSystemService(CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText(
                "keyboard log", Diag.exportText(this)))
            android.widget.Toast.makeText(this, "Log copied.",
                android.widget.Toast.LENGTH_SHORT).show()
        })
        root.addView(flatButton("Share log") {
            try {
                startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT,
                            "Lumia Keyboard Reborn log")
                        putExtra(Intent.EXTRA_TEXT,
                            Diag.exportText(this@SettingsActivity))
                    }, "Share log"))
            } catch (_: Exception) { }
        })
        root.addView(flatButton("Save log to Downloads") {
            val name = "lumia-keyboard-log-" +
                System.currentTimeMillis() + ".txt"
            val ok = try {
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = android.content.ContentValues()
                        .apply {
                            put(android.provider.MediaStore.Downloads
                                .DISPLAY_NAME, name)
                            put(android.provider.MediaStore.Downloads
                                .MIME_TYPE, "text/plain")
                        }
                    val uri = contentResolver.insert(
                        android.provider.MediaStore.Downloads
                            .EXTERNAL_CONTENT_URI, values)
                    uri != null && contentResolver
                        .openOutputStream(uri)?.use {
                            it.write(Diag.exportText(this)
                                .toByteArray())
                        } != null
                } else {
                    val dir = getExternalFilesDir(
                        android.os.Environment.DIRECTORY_DOWNLOADS)
                    dir != null && java.io.File(dir, name).apply {
                        writeText(Diag.exportText(this@SettingsActivity))
                    }.exists()
                }
            } catch (_: Exception) { false }
            android.widget.Toast.makeText(this,
                if (ok) "Saved $name" else "Could not save log.",
                android.widget.Toast.LENGTH_SHORT).show()
        })
        root.addView(flatButton("Clear log") {
            Diag.clear(this)
            android.widget.Toast.makeText(this, "Log cleared.",
                android.widget.Toast.LENGTH_SHORT).show()
        })
        root.addView(section("Credits"))
        root.addView(bodyText(
            "Whisper: whisper.cpp and OpenAI Whisper models, MIT. " +
            "Inline autofill: AndroidX Autofill, Apache 2.0. " +
            "Dictionaries: FrequencyWords (MIT), AOSP LatinIME " +
            "(Apache 2.0), SCOWL (permissive, Kevin Atkinson), " +
            "GeoNames place names (CC BY 4.0)."))
        root.addView(section("Roadmap"))
        root.addView(bodyText(
            "Continue evidence-based Windows Phone interaction and layout refinements. " +
            "Improve offline suggestions and swipe accuracy, and validate on original devices. " +
            "Measure experimental GPU voice transcription and retain CPU fallback. " +
            "Further accessibility and clipboard polish; no in-app network downloads."))
        root.addView(TextView(this).apply {
            text = "Maintainer: crabcakes97"
            textSize = 16f; typeface = regular
            setTextColor(effectiveAccent)
            setPadding(0, dp(6), 0, dp(6))
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/crabcakes97")))
                } catch (_: Exception) { }
            }
        })
        return root
    }

    /** Persistent footer above the app bar, visible on every pivot. */
    private fun buildFooter(): LinearLayout {
        val bar = MetroFooterLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(bgColor)
            setPadding(dp(16), dp(7), dp(16), dp(7))
        }
        bar.addView(TextView(this).apply {
            text = "Made by CRONCH Labs  ·  "
            textSize = 13f; typeface = regular; setTextColor(subColor)
        })
        bar.addView(TextView(this).apply {
            text = "github.com/crabcakes97"
            tag = "footerLink"
            textSize = 13f; typeface = regular; setTextColor(effectiveAccent)
            setPadding(dp(2), dp(4), dp(2), dp(4))
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/crabcakes97")))
                } catch (_: Exception) { }
            }
        })
        return bar
    }

    // ---------- bottom app bar ----------
    private fun buildAppBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(if (isLightChrome) 0xFFF2F2F2.toInt() else 0xFF0A0A0A.toInt())
            setPadding(dp(8), dp(6), dp(8), dp(8))
        }
        val items = listOf(
            Triple("Enable", "check") { openEnableSettings() },
            Triple("Select", "keyboard") { openPicker() },
            Triple("Test", "pencil") {
                showPage(0)
                testField.requestFocus()
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(testField, InputMethodManager.SHOW_IMPLICIT)
            },
            Triple("About", "info") { showPage(4) }
        )
        for ((label, icon, action) in items) {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { action() }
            }
            cell.addView(AppBarIcon(this, icon, fgColor).apply {
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
            })
            cell.addView(TextView(this).apply {
                text = label
                textSize = 11f; typeface = regular
                setTextColor(subColor)
                gravity = Gravity.CENTER
            })
            bar.addView(cell)
        }
        return bar
    }

    private val refreshProfilePages = Runnable {
        if (!::contentFrame.isInitialized || pages.size != 5 || isFinishing) return@Runnable
        // Lists own callbacks/views from the replaced settings pages. Clear
        // their old entries so repeated profile switches don't retain stale UI.
        toggles.clear(); segmentedUpdaters.clear(); radioUpdaters.clear()
        themeRadioUpdaters.clear(); accentSquares.clear(); sliders.clear()
        sliderValues.clear(); editorUpdaters.clear()
        themePicker = null; preview = null; editorLabel = null
        for (index in 1..4) {
            val scroll = pages[index]
            val oldY = scroll.scrollY
            val content = when(index) {
                1 -> buildKeyboardPage()
                2 -> buildAdjustPage()
                3 -> buildTypingPage()
                else -> buildAboutPage()
            }
            scroll.removeAllViews()
            scroll.addView(content, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT))
            scroll.post { scroll.scrollTo(0,oldY) }
        }
        applyAccent(); refreshActiveProfileStatus(); refreshScreenshotPermission()
    }
    private fun queueProfileRefresh() {
        contentFrame.removeCallbacks(refreshProfilePages)
        contentFrame.post(refreshProfilePages)
    }

    private fun showResetSettingsDialog() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Reset to defaults")
            .setMessage("Restore this keyboard profile or all keyboard settings? Saved layouts, learned words, clipboard history and saved custom colors are kept.")
            .setNegativeButton("Cancel", null)
            .setNeutralButton("This profile") { _, _ -> confirmResetSettings(false) }
            .setPositiveButton("All settings") { _, _ -> confirmResetSettings(true) }
            .show()
    }

    private fun confirmResetSettings(all: Boolean) {
        android.app.AlertDialog.Builder(this)
            .setTitle(if (all) "Reset all settings?" else "Reset this profile?")
            .setMessage(if (all)
                "Restores every profile, toolbar, theme, typing, language, privacy and voice option to app defaults. Your saved layouts, dictionary, clipboard and saved colors stay."
                else "Restores ${Prefs.uiMode(prefs).displayName} height, spacing, padding, toolbar height and visibility, key/row sizing, nub, number row and original letter layout. Other profiles and shared settings stay unchanged.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset") { _, _ ->
                val error = if (all) Prefs.resetAllKeyboardSettings(prefs)
                    else Prefs.resetCurrentKeyboard(prefs)
                if (error != null) {
                    android.widget.Toast.makeText(this,error,android.widget.Toast.LENGTH_LONG).show()
                } else {
                    selectedKeyCode = "q"
                    android.widget.Toast.makeText(this,"Defaults restored",android.widget.Toast.LENGTH_SHORT).show()
                    // Theme and chrome also depend on global defaults.
                    if (all) recreateWithPage(pageIndex)
                    else queueProfileRefresh()
                }
            }.show()
    }

    private fun recreateWithPage(page: Int) {
        intent.putExtra("page", page)
        recreate()
    }

    // ---------- setup state ----------
    private fun isEnabled(): Boolean {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.any { it.packageName == packageName }
    }

    private fun isDefault(): Boolean {
        val id = Settings.Secure.getString(
            contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        return isOurImeId(id, packageName)
    }

    private fun refreshSetup() {
        when (setupStep(isEnabled(), isDefault())) {
            SetupStep.ENABLE -> {
                step1Status.text = "Turn on Lumia Keyboard Reborn first."
                styleButton(enableBtn, primary = true, active = true)
                enableBtn.text = "Step 1 · Turn it on"
                hyperHelp.visibility = View.VISIBLE
                step2Status.text = "Then choose it as your keyboard."
                styleButton(selectBtn, primary = false, active = false)
                selectBtn.text = "Step 2 · Choose it"
                doneText.visibility = View.GONE
            }
            SetupStep.SELECT -> {
                step1Status.text = "Step 1 done."
                styleButton(enableBtn, primary = false, active = true)
                enableBtn.text = "Step 1 · Manage keyboards"
                hyperHelp.visibility = View.GONE
                step2Status.text = "Choose Lumia Keyboard Reborn in the list."
                styleButton(selectBtn, primary = true, active = true)
                selectBtn.text = "Step 2 · Choose it"
                doneText.visibility = View.GONE
            }
            SetupStep.DONE -> {
                step1Status.text = "Step 1 done."
                styleButton(enableBtn, primary = false, active = true)
                enableBtn.text = "Step 1 · Manage keyboards"
                hyperHelp.visibility = View.GONE
                step2Status.text = "Lumia Keyboard Reborn is your keyboard."
                styleButton(selectBtn, primary = false, active = true)
                selectBtn.text = "Step 2 · Switch keyboard"
                doneText.setTextColor(effectiveAccent)
                doneText.visibility = View.VISIBLE
            }
        }
    }

    private fun openEnableSettings() {
        val attempts = listOf(
            Intent(Settings.ACTION_INPUT_METHOD_SETTINGS),
            Intent().setComponent(ComponentName("com.android.settings",
                "com.android.settings.Settings\$InputMethodAndLanguageSettingsActivity")),
            Intent().setComponent(ComponentName("com.android.settings",
                "com.android.settings.inputmethod.InputMethodSettings")),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in attempts) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            } catch (e: Exception) { /* next known screen */ }
        }
    }

    private fun openPicker() {
        if (!isEnabled()) { showPage(0); refreshSetup(); return }
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showInputMethodPicker()
    }

    // ---------- Metro building blocks, minimal text ----------
    private fun section(text: String): TextView = TextView(this).apply {
        this.text = text.uppercase()
        textSize = 13f; typeface = regular
        if (Build.VERSION.SDK_INT >= 21) letterSpacing = 0.18f
        setTextColor(subColor)
        setPadding(0, dp(26), 0, dp(10))
    }

    private fun labelText(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 18f; typeface = regular; setTextColor(fgColor)
        setPadding(0, dp(14), 0, dp(8))
    }

    private fun statusText(): TextView = TextView(this).apply {
        textSize = 15f; typeface = regular; setTextColor(fgColor)
        setPadding(0, 0, 0, dp(10))
    }

    private fun bodyText(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 14f; typeface = regular; setTextColor(subColor)
        setLineSpacing(0f, 1.25f)
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun toolbarShortcutEditor(): LinearLayout {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun rebuild() {
            panel.removeAllViews()
            val config = Prefs.toolbarConfig(prefs)
            val labels = ToolbarConfig.actions.toMap()
            fun save(next: ToolbarConfig.Config) {
                Prefs.saveToolbarConfig(prefs, next); rebuild(); refreshPreview()
            }
            config.order.forEachIndexed { i, id ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val label = TextView(this).apply {
                    text = labels[id].orEmpty() + if (id in config.hidden) " · hidden" else " · shown"
                    setTextColor(fgColor); textSize = 16f
                    layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
                    gravity = Gravity.CENTER_VERTICAL
                    setOnClickListener { save(config.toggle(id)) }
                    contentDescription = "${labels[id]}, ${if (id in config.hidden) "hidden" else "shown"}. Tap to toggle."
                }
                row.addView(label)
                fun control(glyph: String, description: String, enabled: Boolean, action: () -> Unit) {
                    row.addView(TextView(this).apply {
                        text = glyph; textSize = 20f; gravity = Gravity.CENTER
                        setTextColor(if (enabled) fgColor else subColor)
                        layoutParams = LinearLayout.LayoutParams(dp(46), dp(48))
                        isEnabled = enabled; contentDescription = description
                        setOnClickListener { if (enabled) action() }
                    })
                }
                control(if (id in config.hidden) "○" else "✓", "Toggle ${labels[id]}", true) { save(config.toggle(id)) }
                control("↑", "Move ${labels[id]} up", i > 0) { save(config.move(id, -1)) }
                control("↓", "Move ${labels[id]} down", i < config.order.lastIndex) { save(config.move(id, 1)) }
                panel.addView(row)
            }
            panel.addView(flatButton("Reset shortcuts to defaults") {
                Prefs.resetToolbarConfig(prefs); rebuild(); refreshPreview()
            })
        }
        rebuild()
        return panel
    }

    private fun flatButton(text: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 17f; typeface = regular; gravity = Gravity.CENTER
            setPadding(dp(12), dp(14), dp(12), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, dp(6), 0, dp(6))
            }
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(dp(2), if (isLightChrome) Color.BLACK else Color.WHITE)
            }
            setTextColor(fgColor)
            setOnClickListener { onClick() }
        }

    private fun styleButton(btn: TextView, primary: Boolean, active: Boolean) {
        btn.isEnabled = active
        when {
            primary && active -> {
                btn.background = GradientDrawable().apply { setColor(effectiveAccent) }
                btn.setTextColor(Color.WHITE)
            }
            active -> {
                btn.background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(2), fgColor)
                }
                btn.setTextColor(fgColor)
            }
            else -> {
                btn.background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(2), 0xFF444444.toInt())
                }
                btn.setTextColor(0xFF666666.toInt())
            }
        }
    }

    private fun segmented(
        options: List<String>, selected: Int,
        sync: (() -> Int)? = null, onPick: (Int) -> Unit
    ): LinearLayout {
        var current = selected
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cells = ArrayList<TextView>()
        options.forEachIndexed { i, name ->
            val cell = TextView(this).apply {
                text = name
                textSize = 15f; typeface = regular; gravity = Gravity.CENTER
                setPadding(dp(6), dp(10), dp(6), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { if (i > 0) setMargins(dp(6), 0, 0, 0) }
                setOnClickListener {
                    current = i; onPick(i)
                    segmentedUpdaters.forEach { it() }
                }
            }
            cells.add(cell); row.addView(cell)
        }
        val update = {
            if (sync != null) current = sync()
            cells.forEachIndexed { i, cell ->
                if (i == current) {
                    cell.background = GradientDrawable().apply { setColor(effectiveAccent) }
                    cell.setTextColor(Color.WHITE)
                } else {
                    cell.background = GradientDrawable().apply {
                        setColor(Color.TRANSPARENT)
                        setStroke(dp(2), subColor)
                    }
                    cell.setTextColor(subColor)
                }
            }
        }
        segmentedUpdaters.add(update); update()
        return row
    }

    /** WP radio list: accent ring + filled dot on the selected row. */
    private fun refreshThemePicker() {
        val holder = themePicker ?: return
        holder.removeAllViews()
        themeRadioUpdaters.clear()
        val options = themesForMode(Prefs.cronchMode(prefs), Edition.MODERN)
        holder.addView(radioList(options.map { themeLabel(it) },
            options.indexOf(theme).coerceAtLeast(0), themeRadioUpdaters) { i ->
            theme = options[i]
            Prefs.setTheme(prefs, theme)
            recreateWithPage(1)
        })
        if (!Prefs.cronchMode(prefs))
            holder.addView(bodyText("CRONCH themes are hidden while CRONCH Mode is off."))
    }

    private fun radioList(
        options: List<String>, selected: Int,
        updaterList: MutableList<() -> Unit> = radioUpdaters, onPick: (Int) -> Unit
    ): LinearLayout {
        var current = selected
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rows = ArrayList<LinearLayout>()
        options.forEachIndexed { i, name ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(7), 0, dp(7))
                setOnClickListener {
                    current = i; onPick(i)
                    updaterList.toList().forEach { it() }
                }
            }
            val ring = object : View(this) {
                private val p = Paint(Paint.ANTI_ALIAS_FLAG)
                override fun onMeasure(w: Int, h: Int) =
                    setMeasuredDimension(dp(24), dp(24))
                override fun onDraw(canvas: Canvas) {
                    super.onDraw(canvas)
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = dp(2).toFloat()
                    p.color = if (isSelected) effectiveAccent else subColor
                    canvas.drawCircle(width / 2f, height / 2f, dp(10).toFloat(), p)
                    if (isSelected) {
                        p.style = Paint.Style.FILL
                        p.color = effectiveAccent
                        canvas.drawCircle(width / 2f, height / 2f, dp(5).toFloat(), p)
                    }
                }
            }
            ring.tag = "ring"
            row.addView(ring)
            row.addView(TextView(this).apply {
                text = name
                textSize = 17f; typeface = regular; setTextColor(fgColor)
                setPadding(dp(14), 0, 0, 0)
            })
            rows.add(row); col.addView(row)
        }
        val update = {
            rows.forEachIndexed { i, row ->
                val ring = row.findViewWithTag<View>("ring")
                // reflect selection through a redraw with state in tag2
                ring.contentDescription = if (i == current) "selected" else ""
                // store on-state via alpha-independent trick: use isSelected
                ring.isSelected = i == current
                // custom view reads isSelected in onDraw via parent check:
                ring.invalidate()
            }
        }
        updaterList.add(update); update()
        return col
    }

    private fun settingRow(
        label: String, desc: String?, key: String, default: Boolean,
        extra: (() -> Unit)? = null
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(7), 0, dp(7))
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(this).apply {
            text = label
            textSize = 18f; typeface = regular; setTextColor(fgColor)
        })
        if (desc != null) texts.addView(TextView(this).apply {
            text = desc
            textSize = 13f; typeface = regular; setTextColor(subColor)
        })
        row.addView(texts)
        val toggle = WpToggle(this).apply {
            checked = prefs.getBoolean(Prefs.layoutReadKey(prefs, key), default)
            accent = effectiveAccent
            contentDescription = label
            onChange = { checked ->
                prefs.edit().putBoolean(Prefs.layoutWriteKey(prefs, key), checked).apply(); extra?.invoke()
            }
        }
        toggles.add(Triple(toggle, key, default))
        row.addView(toggle)
        // Tapping the label or anywhere in the row is the same action as
        // the small toggle. Keep a single checkable accessibility target.
        if (Build.VERSION.SDK_INT >= 16) {
            texts.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            toggle.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        row.isFocusable = true
        row.setOnClickListener { toggle.performClick() }
        row.setAccessibilityDelegate(object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View,
                info: android.view.accessibility.AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.widget.Switch"
                info.isCheckable = true
                info.isChecked = toggle.checked
                info.text = if (desc == null) label else "$label. $desc"
            }
        })
        return row
    }

    // Use the same foreground/background pair at creation and on every
    // accent update. A white-only background refresh made dark-theme text invisible.
    private fun styleTestField(field: EditText) {
        val (boxBg, boxFg) = testBoxColors(isLightChrome)
        field.setTextColor(boxFg)
        field.setHintTextColor(subColor)
        field.background = GradientDrawable().apply {
            setColor(boxBg)
            setStroke(dp(2), effectiveAccent)
        }
        field.highlightColor = (effectiveAccent and 0x00FFFFFF) or 0x55000000
        if (Build.VERSION.SDK_INT >= 29) {
            field.textCursorDrawable?.mutate()?.let {
                it.setTint(boxFg)
                field.textCursorDrawable = it
            }
        }
    }

    private fun applyAccent() {
        window.decorView.findViewWithTag<TextView>("footerLink")
            ?.setTextColor(effectiveAccent)
        // Every slider follows the accent, not just ones made after
        // the change (purple-accent screenshot showed blue sliders).
        for (bar in sliders) {
            bar.updatePalette(effectiveAccent, fgColor, subColor)
        }
        for (v in sliderValues) v.setTextColor(effectiveAccent)
        headerViews.forEach { it.invalidate() }
        tile?.invalidate()
        for ((t, key, default) in toggles) {
            // Some palette actions change another setting (solid overrides
            // disable gradients). Keep every visible switch synchronized.
            t.checked = prefs.getBoolean(Prefs.layoutReadKey(prefs, key), default)
            t.accent = effectiveAccent
            t.invalidate()
        }
        for ((color, frame) in accentSquares) {
            frame.setBackgroundColor(
                if (color == accentColor) fgColor else Color.TRANSPARENT)
        }
        segmentedUpdaters.forEach { it() }
        radioUpdaters.forEach { it() }
        themeRadioUpdaters.forEach { it() }
        if (::testField.isInitialized) styleTestField(testField)
        if (::enableBtn.isInitialized) refreshSetup()
        refreshPreview()
        showPage(pageIndex, animate = false)
    }
    override fun onDestroy() {
        if (::contentFrame.isInitialized) contentFrame.removeCallbacks(refreshProfilePages)
        ScreenshotMark.unregister(this, screenshotMark)
        screenshotMark = null
        super.onDestroy()
    }

}

/** Bottom app-bar monochrome line icon, drawn in code. */
class AppBarIcon(ctx: android.content.Context, private val kind: String,
                 private val color: Int) : View(ctx) {
    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        p.color = color; p.strokeWidth = dp(2f)
        when (kind) {
            "check" -> canvas.drawPath(Path().apply {
                moveTo(cx - dp(8f), cy); lineTo(cx - dp(2f), cy + dp(7f))
                lineTo(cx + dp(9f), cy - dp(8f))
            }, p)
            "keyboard" -> {
                canvas.drawRect(cx - dp(11f), cy - dp(7f), cx + dp(11f), cy + dp(7f), p)
                p.style = Paint.Style.FILL
                for (r in 0 until 2) for (c in 0 until 5) {
                    canvas.drawCircle(cx - dp(8f) + c * dp(4f),
                        cy - dp(3f) + r * dp(6f), dp(1.1f), p)
                }
                p.style = Paint.Style.STROKE
            }
            "pencil" -> {
                canvas.drawPath(Path().apply {
                    moveTo(cx - dp(8f), cy + dp(8f)); lineTo(cx + dp(6f), cy - dp(9f))
                    lineTo(cx + dp(9f), cy - dp(6f)); lineTo(cx - dp(5f), cy + dp(9f))
                    close()
                }, p)
            }
            else -> { // info
                canvas.drawCircle(cx, cy, dp(10f), p)
                p.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy - dp(4.5f), dp(1.6f), p)
                p.style = Paint.Style.STROKE
                canvas.drawLine(cx, cy - dp(1f), cx, cy + dp(6f), p)
            }
        }
    }
}

/** Windows Phone toggle: rectangular track, accent fill, square knob. */
class WpToggle(ctx: android.content.Context) : View(ctx) {
    var checked: Boolean = false
    var accent: Int = Accents.default
    var onChange: ((Boolean) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        setOnClickListener {
            checked = !checked
            invalidate()
            onChange?.invoke(checked)
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        setMeasuredDimension(dp(56f).toInt(), dp(32f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat(); val border = dp(2f)
        paint.style = Paint.Style.FILL
        paint.color = if (checked) accent else Color.TRANSPARENT
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = border
        paint.color = if (checked) accent else 0xFF888888.toInt()
        canvas.drawRect(border / 2, border / 2, w - border / 2, h - border / 2, paint)
        val knob = h - dp(10f)
        val left = if (checked) w - knob - dp(5f) else dp(5f)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawRect(left, dp(5f), left + knob, dp(5f) + knob, paint)
    }
}
