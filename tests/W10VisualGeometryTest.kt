package com.cronch.wpkeyboard

import kotlin.math.abs

/** Tests actual W10 reference helpers without treating screenshot constants as system font metrics. */
fun main() {
    var checks = 0
    fun verify(condition: Boolean) { check(condition); checks++ }
    val expected = listOf(560f/677f, 614f/677f, 1f)
    for (width in listOf(180f, 240f, 360f, 720f, 1080f)) for (hand in 0..2) for (size in 0..2) {
        val (activeW, activeX) = oneHandGeometry(width, hand)
        val (gridW, gridX) = Archaeology.w10GridGeometry(activeW, activeX, size)
        verify(abs(gridW - activeW * expected[size]) < 0.001f)
        val (stripW, stripX) = Archaeology.stripGeometry(gridW, gridX, activeW, activeX, size < 2)
        verify(abs(stripW - activeW) < 0.001f && abs(stripX - activeX) < 0.001f)
        verify(gridX >= stripX && gridX + gridW <= stripX + stripW + 0.001f)
        for (kind in ToolbarStripKind.values()) for (emoji in listOf(false, true)) {
            val layout = toolbarStripLayout(stripW, kind, true, emoji, !emoji)
            val rightStart = stripX + stripW - layout.right.size * layout.buttonDp
            val micRight = stripX + layout.buttonDp
            verify(rightStart >= micRight && rightStart <= stripX + stripW)
            if (size != 2) verify(Archaeology.stripGeometry(gridW, gridX, activeW, activeX, false) == gridW to gridX)
        }
        // The mark's face always bounds both strokes; number-pad/language labels keep no mark.
        for (height in listOf(12f, 28f, 38f, 64f)) {
            val mark = Archaeology.w10SpaceMark(gridW/10f, gridW*0.3f, height)
            verify(mark.width <= gridW*0.3f && mark.stroke >= 0f)
            verify(mark.centerY - mark.halfSpacing - mark.stroke/2 >= 0f)
            verify(mark.centerY + mark.halfSpacing + mark.stroke/2 <= height)
        }
        verify(Archaeology.w10KeyScale(true,size) == expected[size])
        verify(Archaeology.w10KeyScale(false,size) == 1f)
        verify(abs(Archaeology.w10ModifierIconScale(true,true,size) - 0.76f * expected[size]) < 0.0001f)
        verify(Archaeology.w10ModifierIconScale(true,false,size) == 0.76f)
        verify(Archaeology.w10ModifierIconScale(false,true,size) == 1f)
        val compactIcon = Archaeology.keyIconFit(Archaeology.w10ModifierIconScale(true,true,size),
            gridW/10f*1.5f, 38f,32f,24f,1f)
        verify(compactIcon <= 0.76f * expected[size])
        verify(compactIcon * 32f <= gridW/10f*1.5f - 2f + 0.001f)
        val icon = Archaeology.keyIconFit(expected[size], gridW/10f*1.5f, 38f,32f,24f,1f)
        verify(icon <= expected[size] && icon * 32f <= gridW/10f*1.5f - 2f + 0.001f)
    }
    // Kyle’s comparison: 1-unit comma and 4-unit space, preserving total row width.
    for (mode in listOf(KbUiMode.W10M1511, KbUiMode.LUMIA)) for (lang in KbLanguage.values()) for (multi in listOf(false,true)) for (symbols in listOf(false,true)) {
        val row = Archaeology.bottom(lang,mode,multi,false,true,symbols)
        verify(row.single { it.code == "," }.weight == 1f)
        verify(row.single { it.code == Layouts.SPACE }.weight == 4f)
        verify(abs(row.sumOf { it.weight.toDouble() } - 10.0) < 0.001)
    }
    // Known 2015 glyph dimensions: width approximately 0.39 top-row pitch;
    // midline near 12.5% of each face height, not centered.
    for ((pitch, faceHeight, faceWidth) in listOf(Triple(56f, 77f,160f),
        Triple(61.4f, 86f,176f), Triple(67.7f, 95f,196f))) {
        val m = Archaeology.w10SpaceMark(pitch, faceWidth, faceHeight)
        verify(abs(m.width / pitch - 0.39f) < 0.001f)
        verify(abs(m.stroke / pitch - 0.025f) < 0.001f)
        verify(abs(m.centerY / faceHeight - 0.125f) < 0.001f)
        verify(m.centerY < faceHeight/4)
    }
    verify(!spaceMarkVisible("space", false, true))
    verify(!spaceMarkVisible("English", false, true))
    verify(!spaceMarkVisible("", true, true))
    verify(spaceMarkVisible("", false, true))
    verify(Archaeology.keyIconFit(1f, 50f, 56f, 32f, 24f, 1f) == 1f)
    verify(Archaeology.keyIconFit(0.827f, 50f, 56f, 32f, 24f, 1f) == 0.827f)
    verify(Archaeology.w10LabelFit(24f, 28f, 40f, 56f, 1f) == 1f)
    // Label already includes user's adjustment; constrain only overflow.
    verify(Archaeology.w10LabelFit(40f, 32f, 22f, 48f, 1f) == 0.5f)
    verify(Archaeology.w10LabelFit(0f, 20f, 10f, 40f, 1f) == 1f)
    println("PASS: $checks W10 strip, mark, label and icon geometry assertions")
}
