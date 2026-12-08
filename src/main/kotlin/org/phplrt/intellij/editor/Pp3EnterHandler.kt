package org.phplrt.intellij.editor

import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegate.Result
import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegateAdapter
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ScrollType
import com.intellij.openapi.editor.actionSystem.EditorActionHandler
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil
import org.phplrt.intellij.lexer.Pp3Lexer
import org.phplrt.intellij.psi.Pp3File
import org.phplrt.intellij.psi.Pp3Types

/**
 * Indents the line started past an opening bracket of the code of a reducer:
 *
 * ```
 * Rule -> {
 *     |
 * }
 * ```
 *
 * A line started anywhere else keeps the indent of the line before it, which
 * is what the editor does on its own.
 */
class Pp3EnterHandler : EnterHandlerDelegateAdapter() {
    override fun preprocessEnter(
        file: PsiFile,
        editor: Editor,
        caretOffset: Ref<Int>,
        caretAdvance: Ref<Int>,
        dataContext: DataContext,
        originalHandler: EditorActionHandler?,
    ): Result {
        // Note: The code is edited by an editor of its own, which is a
        //       window into the one of the grammar.
        val host = InjectedLanguageEditorUtil.getTopLevelEditor(editor)
        val document = host.document

        if (PsiDocumentManager.getInstance(file.project).getPsiFile(document) !is Pp3File) {
            return Result.Continue
        }

        val offset = host.caretModel.offset
        val text = document.charsSequence

        if (Pp3CodeBlocks.findAt(host, offset) == null) {
            return Result.Continue
        }

        var before = offset

        while (before > 0 && Pp3Lexer.isHorizontalSpace(text[before - 1])) {
            --before
        }

        val closing = if (before > 0) BRACKETS[text[before - 1]] else null

        if (closing == null) {
            return Result.Continue
        }

        var after = offset

        while (after < text.length && Pp3Lexer.isHorizontalSpace(text[after])) {
            ++after
        }

        val lineStart = document.getLineStartOffset(document.getLineNumber(offset))
        var indentEnd = lineStart

        while (indentEnd < before && Pp3Lexer.isHorizontalSpace(text[indentEnd])) {
            ++indentEnd
        }

        val grammar = PsiDocumentManager.getInstance(file.project).getPsiFile(document) ?: return Result.Continue
        val outer = text.subSequence(lineStart, indentEnd).toString()
        val inner = "\n" + outer + Pp3Indents.findCodeIndent(grammar)

        // The bracket closing the one just opened goes to a line of its own
        val isClosed = after < text.length && text[after] == closing

        document.replaceString(before, after, if (isClosed) "$inner\n$outer" else inner)

        host.caretModel.moveToOffset(before + inner.length)
        host.scrollingModel.scrollToCaret(ScrollType.RELATIVE)

        return Result.Stop
    }

    private companion object {
        val BRACKETS = mapOf('{' to '}', '(' to ')', '[' to ']')
    }
}


/**
 * Puts the asterisk of a line started in a documentation comment under the
 * one the comment is opened with, along with the asterisk of the line closing
 * it, when that is the next one.
 *
 * The editor starts such a line with an asterisk on its own, but leaves the
 * indent of it to a formatter, which a grammar has none of.
 */
class Pp3DocCommentEnterHandler : EnterHandlerDelegateAdapter() {
    override fun postProcessEnter(file: PsiFile, editor: Editor, dataContext: DataContext): Result {
        if (file !is Pp3File) {
            return Result.Continue
        }

        val document = editor.document

        PsiDocumentManager.getInstance(file.project).commitDocument(document)

        val offset = editor.caretModel.offset
        val comment = file.findElementAt(offset) as? PsiComment

        if (comment == null || comment.tokenType !== Pp3Types.DOC_COMMENT || offset == comment.textRange.startOffset) {
            return Result.Continue
        }

        val start = comment.textRange.startOffset
        val column = start - document.getLineStartOffset(document.getLineNumber(start))
        val indent = " ".repeat(column + 1)
        val line = document.getLineNumber(offset)

        // Note: The line after is aligned first, so the offset of the caret
        //       is not moved by it.
        if (line + 1 < document.lineCount && document.getLineStartOffset(line + 1) < comment.textRange.endOffset) {
            align(document, line + 1, indent, "*/")
        }

        val shift = align(document, line, indent, "*")

        editor.caretModel.moveToOffset(offset + shift)

        return Result.Continue
    }

    /**
     * @return how many characters the line has grown by
     */
    private fun align(document: Document, line: Int, indent: String, prefix: String): Int {
        val text = document.charsSequence
        val lineStart = document.getLineStartOffset(line)
        var indentEnd = lineStart

        while (indentEnd < text.length && Pp3Lexer.isHorizontalSpace(text[indentEnd])) {
            ++indentEnd
        }

        if (!text.startsWith(prefix, indentEnd)) {
            return 0
        }

        document.replaceString(lineStart, indentEnd, indent)

        return indent.length - (indentEnd - lineStart)
    }
}
