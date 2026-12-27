package com.cronch.wpkeyboard
fun main() {
    val accent=0xff3474ad.toInt();val fg=0xffeeeeee.toInt();val muted=0xff878787.toInt()
    val normal=metroSliderColors(accent,fg,muted,true,false)
    check(normal.thumb==accent&&normal.active==accent&&normal.inactive==muted)
    val pressed=metroSliderColors(accent,fg,muted,true,true)
    check(pressed.thumb!=normal.thumb&&pressed.active==normal.active)
    val disabled=metroSliderColors(accent,fg,muted,false,true)
    check(disabled.thumb ushr 24==0x88 && disabled.inactive ushr 24==0x44)
    check(MetroSliderMetrics.THUMB_WIDTH_DP<MetroSliderMetrics.THUMB_HEIGHT_DP)
    check(MetroSliderMetrics.TRACK_HEIGHT_DP<MetroSliderMetrics.THUMB_WIDTH_DP)
    check(MetroSliderMetrics.TOUCH_HEIGHT_DP>=48)
    check(MetroSliderMetrics.EDGE_PADDING_DP>=MetroSliderMetrics.THUMB_WIDTH_DP/2)
    check(!metroFooterStack(360,32,145,150))
    check(metroFooterStack(280,32,145,150))
    check(metroFooterStack(360,32,220,220))
    check(!metroFooterStack(400,32,150,150))
    println("PASS: Metro independent square-edge slider metrics/palette normal, pressed, disabled, 48dp touch, adaptive footer narrow/large-font bounds")
}
