package com.cronch.wpkeyboard

import android.view.inputmethod.InputConnection
import java.io.File
import java.lang.reflect.Proxy

/** Host-side InputConnection contract fixture. Region replacement differs from
 * normal commit at the cursor, which is exactly the .22 regression. This is
 * not a claim that Android framework or every editor was executed on host. */
private class Editor(initial: String) {
    var text = initial
    var cursor = initial.length
    private var composingStart = -1
    private var composingEnd = -1
    var directCommits = 0
    var composingCalls = 0
    val connection = Proxy.newProxyInstance(InputConnection::class.java.classLoader,
        arrayOf(InputConnection::class.java)) { _, method, args ->
        when (method.name) {
            "getTextBeforeCursor" -> text.substring(maxOf(0, cursor - (args!![0] as Int)), cursor)
            "setComposingText", "commitText" -> {
                val replacement = args!![0].toString()
                val start = if (composingStart >= 0) composingStart else cursor
                val end = if (composingEnd >= 0) composingEnd else cursor
                text = text.replaceRange(start, end, replacement)
                cursor = start + replacement.length
                if (method.name == "setComposingText") {
                    composingCalls++
                    composingStart = start
                    composingEnd = cursor
                } else {
                    directCommits++
                    composingStart = -1
                    composingEnd = -1
                }
                true
            }
            "finishComposingText" -> {
                composingStart = -1; composingEnd = -1; true
            }
            "deleteSurroundingText" -> {
                val before = args!![0] as Int
                val after = args[1] as Int
                val start = maxOf(0, cursor - before)
                val end = minOf(text.length, cursor + after)
                text = text.removeRange(start, end)
                cursor = start
                true
            }
            "setSelection" -> {
                cursor = args!![0] as Int; true
            }
            "getSelectedText" -> null
            else -> error("Unexpected fixture input connection method ${method.name}")
        }
    } as InputConnection
}

/** Mirrors service orchestration but calls the exact shared route/whole-word
 * methods compiled from production. Actual service was compiled separately. */
private class Typist(val editor: Editor, private val predictionAllowed: Boolean = true) {
    private val ic get() = editor.connection
    var composing = ""
    private fun before() = ic.getTextBeforeCursor(160, 0).toString()
    private fun guard() {
        if (composing.isNotEmpty() && !composingWholeWord(composing, before())) {
            ic.finishComposingText()
            composing = ""
        }
    }
    fun letter(c: Char) {
        guard()
        if (predictionAllowed && composeFreshWordChar(composing, before())) {
            composing += c
            ic.setComposingText(composing, 1)
        } else ic.commitText(c.toString(), 1)
    }
    fun space() {
        guard()
        ic.commitText(composing + " ", 1)
        composing = ""
    }
    fun backspace() {
        guard()
        if (composing.isNotEmpty()) {
            composing = composing.dropLast(1)
            if (composing.isEmpty()) ic.commitText("", 1)
            else ic.setComposingText(composing, 1)
        } else ic.deleteSurroundingText(1, 0)
    }
    fun prefix(): String {
        guard()
        return if (!predictionAllowed) "" else
            if (composingWholeWord(composing, before())) composing else currentWord(before())
    }
    fun chooseWord(word: String) {
        guard()
        if (composing.isEmpty()) ic.deleteSurroundingText(prefix().length, 0)
        ic.commitText(word + " ", 1)
        composing = ""
    }
}

fun main() {
    // Actual maintainer report: after a preceding word D, delete accidental
    // separator, then o/n/t. In .22 the suffix alone would be composed.
    val editor = Editor("She is going to don’t ")
    val t = Typist(editor)
    t.letter('d'); t.space(); t.backspace()
    check(t.prefix() == "d" && editor.text.endsWith(" d"))
    val initialComposeCount = editor.composingCalls
    t.letter('o'); check(t.prefix() == "do")
    t.letter('n'); check(t.prefix() == "don")
    t.letter('t'); check(t.prefix() == "dont")
    check(t.composing.isEmpty() && editor.composingCalls == initialComposeCount)
    check(editor.text == "She is going to don’t dont")
    val list = WordList(File("assets/words.txt").readLines())
    check("don't" in list.corrections(t.prefix()))
    val candidates = list.suggest(t.prefix(), limit = 10)
    check(candidates.none { it == "of" || it == "oh" || it == "on fleek" })
    t.chooseWord("don't")
    check(editor.text == "She is going to don’t don't ")
    t.letter('a'); check(t.composing == "a" && t.prefix() == "a")
    // Earlier committed word: actual insertion uses the cursor, never guesses
    // an absolute composing region or removes suffix text.
    val earlier = Typist(Editor("earlier word"))
    earlier.editor.connection.setSelection(10, 10)
    earlier.letter('X')
    check(earlier.editor.text == "earlier woXrd" && earlier.prefix() == "woX")
    // A stale tracked suffix is finished, not reinserted into a different field.
    val moved = Typist(Editor("old "))
    moved.letter('t'); moved.letter('a')
    moved.editor.connection.setSelection(2, 2)
    moved.letter('X')
    check(moved.editor.text == "olXd ta" && moved.prefix() == "olX")
    val secure = Typist(Editor("secret"), predictionAllowed = false)
    secure.letter('x')
    check(secure.editor.text == "secretx" && secure.editor.composingCalls == 0 &&
        secure.prefix().isEmpty())
    println("PASS: InputConnection fixture D + Space + Backspace + o/n/t, whole-prefix don't correction, next word compose, earlier-word insertion, stale region and secure direct commit")
}
