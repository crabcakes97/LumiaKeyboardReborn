package com.cronch.wpkeyboard

fun main() {
    val pkg = "com.cronch.wpkeyboard"
    val jvm = "com.cronch.wpkeyboard"
    check(Edition.MODERN && !Edition.LEGACY && Edition.PACKAGE == pkg && Edition.MIN_SDK == 26)
    check(ClipImageProvider.AUTHORITY == "$pkg.clipimages")
    check(ClipImageProvider.AUTHORITY != "$pkg.vulkan.clipimages")
    check(isOurImeId("$pkg/$jvm.WpKeyboardService", pkg))
    check(isOurImeId("$jvm/.WpKeyboardService", pkg))
    check(!isOurImeId("$pkg.vulkan/$jvm.WpKeyboardService", pkg))
    check(SettingsActivity::class.java.name == "$jvm.SettingsActivity")
    check(WpKeyboardService::class.java.name == "$jvm.WpKeyboardService")
    check(WhisperGpuService::class.java.name == "$jvm.WhisperGpuService")
    check(WhisperNative::class.java.name == "$jvm.WhisperNative")
    check(WhisperGpuNative::class.java.name == "$jvm.WhisperGpuNative")
    check(WhisperGpuProtocol.MAX_SAMPLES == 960000)
    println("PASS: 12 production package/provider/IME/JNI identity assertions")
}
