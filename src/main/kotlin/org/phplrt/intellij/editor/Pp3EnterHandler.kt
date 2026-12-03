package org.phplrt.intellij.editor

import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegate.Result
import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegateAdapter
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ScrollType
import com.intellij.openapi.editor.actionSystem.EditorActionHandler
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil
import org.phplrt.intellij.lexer.Pp3Lexer
import org.phplrt.intellij.psi.Pp3File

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
