package io.github.akonan.tachyon.ui

import android.text.Editable
import android.text.Selection
import android.text.SpannableStringBuilder
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.InputMethodManager
import io.github.akonan.tachyon.Perf

/**
 * Minimal full-editor connection over [LauncherView.editable]. Every edit notifies the view
 * once (search + one repaint) and reports the new selection to the IME so its composing state
 * stays in sync. No spell checker, no extract UI, no cursor blink.
 */
/**
 * The query text. [version] counts real content changes (a replace with identical text, as IMEs
 * do when re-committing composing text, does not count), so change detection allocates nothing.
 */
class QueryEditable : SpannableStringBuilder() {
    var version = 0
        private set

    override fun replace(start: Int, end: Int, tb: CharSequence, tbstart: Int, tbend: Int): SpannableStringBuilder {
        var same = end - start == tbend - tbstart
        if (same) {
            for (k in 0 until end - start) if (this[start + k] != tb[tbstart + k]) { same = false; break }
        }
        val r = super.replace(start, end, tb, tbstart, tbend)
        if (!same) version++
        return r
    }
}

internal class QueryInputConnection(private val view: LauncherView) : BaseInputConnection(view, true) {
    private val imm = view.context.getSystemService(InputMethodManager::class.java)
    private var batch = 0
    private var dirty = false

    override fun getEditable(): Editable = view.editable

    private inline fun edit(block: () -> Boolean): Boolean {
        // Timestamp first, but only count it as a keystroke when the text really changed (IMEs
        // call finishComposingText / setSelection on (re)start without any user input).
        val t = Perf.now()
        val before = view.editable.version
        val r = block()
        if (view.editable.version != before) {
            dirty = true
            Perf.markInputAt(t)
        }
        if (batch == 0) flush()
        return r
    }

    private fun flush() {
        if (!dirty) return
        dirty = false
        view.onEditableChanged()
        val e = view.editable
        imm?.updateSelection(
            view, Selection.getSelectionStart(e), Selection.getSelectionEnd(e),
            getComposingSpanStart(e), getComposingSpanEnd(e),
        )
    }

    override fun beginBatchEdit(): Boolean {
        batch++
        return true
    }

    override fun endBatchEdit(): Boolean {
        if (batch > 0) batch--
        if (batch == 0) flush()
        return batch > 0
    }

    override fun commitText(text: CharSequence?, newCursorPosition: Int) = edit { super.commitText(text, newCursorPosition) }
    override fun setComposingText(text: CharSequence?, newCursorPosition: Int) = edit { super.setComposingText(text, newCursorPosition) }
    override fun finishComposingText() = edit { super.finishComposingText() }
    override fun setComposingRegion(start: Int, end: Int) = edit { super.setComposingRegion(start, end) }
    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int) = edit { super.deleteSurroundingText(beforeLength, afterLength) }
    override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int) =
        edit { super.deleteSurroundingTextInCodePoints(beforeLength, afterLength) }
    override fun setSelection(start: Int, end: Int) = edit { super.setSelection(start, end) }
    override fun commitCompletion(text: CompletionInfo?) = false

    override fun performEditorAction(actionCode: Int): Boolean {
        view.onGo()
        return true
    }
}
