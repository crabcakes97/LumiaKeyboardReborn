package com.cronch.wpkeyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar

/**
 * Independently drawn WP-inspired rectangle track/thumb. Native SeekBar owns
 * progress, keyboard/D-pad adjustment, touch, accessibility and callbacks.
 * No proprietary fonts/artwork; the rectangular handle has a larger input row.
 */
class MetroSeekBar(context: Context) : SeekBar(context) {
    private fun px(v: Float) = (v * resources.displayMetrics.density + .5f).toInt().coerceAtLeast(1)
    private val inactive = MetroSliderPart(px(MetroSliderMetrics.TRACK_HEIGHT_DP), false, false)
    private val active = MetroSliderPart(px(MetroSliderMetrics.TRACK_HEIGHT_DP), false, true)
    private val grip = MetroSliderPart(px(MetroSliderMetrics.THUMB_HEIGHT_DP), true, true,
        px(MetroSliderMetrics.THUMB_WIDTH_DP))
    init {
        if (Build.VERSION.SDK_INT >= 21) {
            progressTintList = null
            progressBackgroundTintList = null
            thumbTintList = null
            splitTrack = false
        }
        val track = LayerDrawable(arrayOf(inactive, ClipDrawable(active, Gravity.LEFT, ClipDrawable.HORIZONTAL)))
        track.setId(0, android.R.id.background)
        track.setId(1, android.R.id.progress)
        progressDrawable = track
        thumb = grip
        thumbOffset = grip.intrinsicWidth / 2
        @Suppress("DEPRECATION")
        setBackgroundDrawable(null) // no circular platform ripple; grip handles state feedback
        minimumHeight = px(MetroSliderMetrics.TOUCH_HEIGHT_DP)
        setPadding(px(MetroSliderMetrics.EDGE_PADDING_DP), px(12f),
            px(MetroSliderMetrics.EDGE_PADDING_DP), px(12f))
        isFocusable = true
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec,heightMeasureSpec)
        // Older AbsSeekBar implementations measure drawables/padding directly;
        // enforce the native interaction row's minimum unless constrained.
        setMeasuredDimension(measuredWidthAndState, View.resolveSizeAndState(
            maxOf(measuredHeight,px(MetroSliderMetrics.TOUCH_HEIGHT_DP)),heightMeasureSpec,0))
    }
    fun updatePalette(accent: Int, foreground: Int, muted: Int) {
        for (part in listOf(inactive,active,grip)) part.updatePalette(accent,foreground,muted)
        invalidate()
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Keep native slider drags from becoming pivot horizontal gestures.
        if (event.actionMasked == MotionEvent.ACTION_DOWN ||
            event.actionMasked == MotionEvent.ACTION_MOVE)
            parent?.requestDisallowInterceptTouchEvent(true)
        val handled = super.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL || !handled)
            parent?.requestDisallowInterceptTouchEvent(false)
        return handled
    }
}
private class MetroSliderPart(
    private val visualHeight: Int,
    private val thumb: Boolean,
    private val active: Boolean,
    private val visualWidth: Int = -1
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var accent = 0xff0078d7.toInt()
    private var foreground = 0xffffffff.toInt()
    private var muted = 0xff888888.toInt()
    private var enabled = true
    private var pressed = false
    private var alphaValue = 255
    fun updatePalette(a: Int, fg: Int, sub: Int) {
        accent = a; foreground = fg; muted = sub; invalidateSelf()
    }
    override fun isStateful() = true
    override fun onStateChange(state: IntArray): Boolean {
        val e = android.R.attr.state_enabled in state
        val p = android.R.attr.state_pressed in state || android.R.attr.state_focused in state
        if (e == enabled && p == pressed) return false
        enabled=e; pressed=p; invalidateSelf(); return true
    }
    override fun getIntrinsicWidth() = visualWidth
    override fun getIntrinsicHeight() = visualHeight
    override fun draw(canvas: Canvas) {
        val colors=metroSliderColors(accent,foreground,muted,enabled,pressed)
        val color=if(thumb) colors.thumb else if(active) colors.active else colors.inactive
        paint.color=color; paint.alpha=(paint.alpha*alphaValue/255)
        val h=minOf(bounds.height().toFloat(),visualHeight.toFloat())
        val w=if(thumb) minOf(bounds.width().toFloat(),visualWidth.toFloat()) else bounds.width().toFloat()
        if(w<=0f||h<=0f)return
        val x=bounds.exactCenterX()-w/2; val y=bounds.exactCenterY()-h/2
        canvas.drawRect(x,y,x+w,y+h,paint)
    }
    override fun setAlpha(alpha: Int) { alphaValue=alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter=colorFilter; invalidateSelf() }
    @Deprecated("deprecated") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** The dock normally stays horizontal. On narrow or large-font layouts, measure
 * actual label widths and stack rather than truncating the outgoing link. */
class MetroFooterLayout(context: Context) : LinearLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int,heightMeasureSpec: Int) {
        if (childCount == 2 && View.MeasureSpec.getMode(widthMeasureSpec)!=View.MeasureSpec.UNSPECIFIED) {
            val natural=View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED)
            for(i in 0..1) getChildAt(i).measure(natural,natural)
            val next=if(metroFooterStack(View.MeasureSpec.getSize(widthMeasureSpec),
                    paddingLeft+paddingRight,getChildAt(0).measuredWidth,getChildAt(1).measuredWidth))
                VERTICAL else HORIZONTAL
            if(orientation!=next) orientation=next
        }
        super.onMeasure(widthMeasureSpec,heightMeasureSpec)
    }
}
