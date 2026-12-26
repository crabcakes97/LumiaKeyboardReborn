package com.cronch.wpkeyboard

/**
 * Edition flag. build.sh regenerates this file per flavor into the
 * build source copy; this checked-in copy is Modern so the tree
 * compiles as-is. Legacy: Android 4.0+, lightweight, no Whisper /
 * inline autofill / image paste / Material You. Modern: Android 8+,
 * everything. Same shared source either way.
 */
object Edition {
    const val MODERN = true
    const val LEGACY = false
    const val NAME = "Modern"
    const val PACKAGE = "com.cronch.wpkeyboard"
    const val MIN_SDK = 26
}
