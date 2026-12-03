package org.phplrt.intellij.editor

import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.editor.Caret
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorModificationUtil
import com.intellij.openapi.editor.actionSystem.EditorActionHandler
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil
import org.phplrt.intellij.lexer.Pp3Lexer
import org.phplrt.intellij.psi.Pp3File
import org.phplrt.intellij.psi.Pp3Types

/**
 * The blocks of PHP code a grammar is written with.
 */
internal object Pp3CodeBlocks {
    /**
     * @return the range of the code the offset stands in, the braces around
     *         it aside
     */
    fun findAt(editor: Editor, offset: Int): TextRange? {
        if (offset == 0) {
            return null
        }

        val iterator = (editor as? EditorEx)?.highlighter?.createIterator(offset - 1) ?: return null

        if (iterator.atEnd() || iterator.tokenType !== Pp3Types.PHP_CODE) {
            return null
        }

        val text = editor.document.charsSequence
        val isClosed = iterator.end - iterator.start > 1 && text[iterator.end - 1] == '}'
        val end = if (isClosed) iterator.end - 1 else iterator.end

        if (offset > end) {
            return null
        }

        return TextRange(iterator.start + 1, end)
    }

    fun findGrammar(editor: Editor): PsiFile? {
        val project = editor.project ?: return null

        return PsiDocumentManager.getInstance(project).getPsiFile(editor.document) as? Pp3File
    }
}

/**
 * Indents the code of a reducer the way PHP is indented.
 *
 * An editor indents by what its file is indented by, wherever the caret is,
 * and a grammar is indented by less than the code written in it. The keys
 * are therefore taken over while the caret stands in the code, and left to
 * the editor anywhere else.
 */
abstract class Pp3CodeIndentHandler(private val original: EditorActionHandler) : EditorActionHandler() {
    protected abstract fun indent(editor: Editor, indent: String)

    override fun isEnabledForCaret(editor: Editor, caret: Caret, dataContext: DataContext?): Boolean =
        original.isEnabled(editor, caret, dataContext)

    override fun doExecute(editor: Editor, caret: Caret?, dataContext: DataContext?) {
        // Note: The code is edited by an editor of its own, which is a
        //       window into the one of the grammar.
        val host = InjectedLanguageEditorUtil.getTopLevelEditor(editor)
        val grammar = Pp3CodeBlocks.findGrammar(host)

        if (grammar == null || !isInCode(host) || !EditorModificationUtil.requestWriting(host)) {
            original.execute(editor, caret, dataContext)

            return
        }

        WriteAction.run<RuntimeException> {
            indent(host, Pp3Indents.findCodeIndent(grammar))
        }
    }

    /**
     * @return whether everything that is about to be indented is the code of
     *         one reducer
     */
    private fun isInCode(editor: Editor): Boolean {
        if (editor.caretModel.caretCount != 1) {
            return false
        }

        val selection = editor.selectionModel
        val start = if (selection.hasSelection()) selection.selectionStart else editor.caretModel.offset
        val end = if (selection.hasSelection()) selection.selectionEnd else start

        return Pp3CodeBlocks.findAt(editor, start)?.containsOffset(end) == true
    }

    /**
     * @return the lines of the selection, or the line of the caret when
     *         nothing is selected
     */
    protected fun findLines(editor: Editor): IntRange {
        val document = editor.document
        val selection = editor.selectionModel

        if (!selection.hasSelection()) {
            val line = document.getLineNumber(editor.caretModel.offset)

            return line..line
        }

        val first = document.getLineNumber(selection.selectionStart)
        val last = document.getLineNumber(selection.selectionEnd)

        // A selection ending where a line begins takes nothing of that line
        if (last > first && document.getLineStartOffset(last) == selection.selectionEnd) {
            return first until last
        }

        return first..last
    }

    protected fun indentLines(document: Document, lines: IntRange, indent: String) {
        for (line in lines) {
            val start = document.getLineStartOffset(line)

            if (start < document.getLineEndOffset(line)) {
                document.insertString(start, indent)
            }
        }
    }

    protected fun unindentLines(document: Document, lines: IntRange, indent: String) {
        val text = document.charsSequence

        for (line in lines) {
            val start = document.getLineStartOffset(line)
            val limit = minOf(document.getLineEndOffset(line), start + indent.length)
            var end = start

            // A tab is an indent as a whole, however wide it is drawn
            while (end < limit && Pp3Lexer.isHorizontalSpace(text[end])) {
                if (text[end++] == '\t') {
                    break
                }
            }

            document.deleteString(start, end)
        }
    }
}

class Pp3CodeTabHandler(original: EditorActionHandler) : Pp3CodeIndentHandler(original) {
    override fun indent(editor: Editor, indent: String) {
        // Note: The key indents the lines of a selection by an action of its
        //       own, so what is selected here is typed over.
        EditorModificationUtil.deleteSelectedText(editor)

        // A caret is moved to the next of the columns the code is indented by
        val column = editor.caretModel.logicalPosition.column
        val spaces = if (indent == "\t") indent else " ".repeat(indent.length - column % indent.length)

        EditorModificationUtil.insertStringAtCaret(editor, spaces)
    }
}

class Pp3CodeIndentSelectionHandler(original: EditorActionHandler) : Pp3CodeIndentHandler(original) {
    override fun indent(editor: Editor, indent: String) {
        indentLines(editor.document, findLines(editor), indent)
    }
}

class Pp3CodeUnindentHandler(original: EditorActionHandler) : Pp3CodeIndentHandler(original) {
    override fun indent(editor: Editor, indent: String) {
        unindentLines(editor.document, findLines(editor), indent)
    }
}
