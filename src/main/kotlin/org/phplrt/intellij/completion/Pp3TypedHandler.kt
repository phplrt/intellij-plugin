package org.phplrt.intellij.completion

import com.intellij.codeInsight.AutoPopupController
import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.editor.highlighter.HighlighterIterator
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType
import com.intellij.psi.tree.TokenSet
import org.phplrt.intellij.editor.Pp3Indents
import org.phplrt.intellij.lexer.Pp3Lexer
import org.phplrt.intellij.psi.Pp3File
import org.phplrt.intellij.psi.Pp3Types

class Pp3TypedHandler : TypedHandlerDelegate() {
    /**
     * Opens the completion at the characters a name of a grammar begins with,
     * none of which is a part of an identifier.
     */
    override fun checkAutoPopup(charTyped: Char, project: Project, editor: Editor, file: PsiFile): Result {
        if (file !is Pp3File || charTyped !in TRIGGERS) {
            return Result.CONTINUE
        }

        // Note: A token is referred to by a pair of colons, and a colon alone
        //       is what separates a rule from its body.
        if (charTyped == ':') {
            val offset = editor.caretModel.offset
            val text = editor.document.charsSequence

            if (offset == 0 || text[offset - 1] != ':') {
                return Result.CONTINUE
            }
        }

        AutoPopupController.getInstance(project).scheduleAutoPopup(editor)

        return Result.STOP
    }

    /**
     * Writes the block of a reducer once its arrow has been typed:
     *
     * ```
     * Number -> {
     *     |
     * }
     * ```
     */
    override fun charTyped(c: Char, project: Project, editor: Editor, file: PsiFile): Result {
        if (c != '>' || file !is Pp3File) {
            return Result.CONTINUE
        }

        val offset = editor.caretModel.offset
        val document = editor.document
        val text = document.charsSequence

        if (offset < 2 || !isReducerArrow(editor, offset - 2)) {
            return Result.CONTINUE
        }

        // Note: A block that is already there is the one the arrow has been
        //       typed for.
        var next = offset

        while (next < text.length && Pp3Lexer.isSpace(text[next])) {
            ++next
        }

        if (next < text.length && text[next] == '{') {
            return Result.CONTINUE
        }

        val line = document.getLineNumber(offset)
        val lineStart = document.getLineStartOffset(line)
        var indentEnd = lineStart

        while (indentEnd < offset && Pp3Lexer.isHorizontalSpace(text[indentEnd])) {
            ++indentEnd
        }

        val outer = text.subSequence(lineStart, indentEnd).toString()
        val inner = outer + Pp3Indents.findCodeIndent(file)
        val head = " {\n$inner"

        document.insertString(offset, "$head\n$outer}")
        editor.caretModel.moveToOffset(offset + head.length)

        return Result.STOP
    }

    /**
     * An arrow opens a reducer where it follows the name of a rule, which is
     * the first thing its line is written of, and whatever is said about the
     * rule after the name.
     */
    private fun isReducerArrow(editor: Editor, arrow: Int): Boolean {
        val iterator = (editor as? EditorEx)?.highlighter?.createIterator(arrow) ?: return false

        if (iterator.atEnd() || iterator.tokenType !== Pp3Types.ARROW || iterator.start != arrow) {
            return false
        }

        retreat(iterator)

        // Every "@name(...)" written after the name of the rule
        while (!iterator.atEnd() && iterator.tokenType === Pp3Types.RPAREN) {
            do {
                retreat(iterator)
            } while (!iterator.atEnd() && iterator.tokenType in ANNOTATION_ARGUMENTS)

            if (iterator.atEnd() || iterator.tokenType !== Pp3Types.LPAREN) {
                return false
            }

            retreat(iterator)

            if (iterator.atEnd() || iterator.tokenType !== Pp3Types.ANNOTATION) {
                return false
            }

            retreat(iterator)
        }

        if (iterator.atEnd() || iterator.tokenType !== Pp3Types.IDENTIFIER) {
            return false
        }

        var start = iterator.start

        retreat(iterator)

        if (!iterator.atEnd() && iterator.tokenType === Pp3Types.HASH && iterator.end == start) {
            start = iterator.start
        }

        val text = editor.document.charsSequence
        val lineStart = editor.document.getLineStartOffset(editor.document.getLineNumber(start))

        return (lineStart until start).all { Pp3Lexer.isHorizontalSpace(text[it]) }
    }

    /**
     * Steps back to the token before the current one, comments and spaces
     * aside.
     */
    private fun retreat(iterator: HighlighterIterator) {
        do {
            iterator.retreat()
        } while (!iterator.atEnd() && (iterator.tokenType === TokenType.WHITE_SPACE || iterator.tokenType in Pp3Types.COMMENTS))
    }

    private companion object {
        /**
         * - `%` a directive
         * - `<` and `:` a token reference
         * - `@` an annotation
         * - `&` a fragment, as in `(?&NAME)`
         * - `{` a placeholder of a message
         * - `(` an argument of an action
         * - `/` a directory of an included path
         */
        const val TRIGGERS = "%<:@&{(/"

        val ANNOTATION_ARGUMENTS = TokenSet.create(Pp3Types.STRING, Pp3Types.COMMA)
    }
}
