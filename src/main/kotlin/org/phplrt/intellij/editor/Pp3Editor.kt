package org.phplrt.intellij.editor

import com.intellij.codeInsight.editorActions.SimpleTokenSetQuoteHandler
import com.intellij.codeInsight.folding.CodeFoldingSettings
import com.intellij.lang.ASTNode
import com.intellij.lang.BracePair
import com.intellij.lang.CodeDocumentationAwareCommenter
import com.intellij.lang.PairedBraceMatcher
import com.intellij.lang.cacheBuilder.DefaultWordsScanner
import com.intellij.lang.cacheBuilder.WordsScanner
import com.intellij.lang.findUsages.FindUsagesProvider
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SyntaxTraverser
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import org.phplrt.intellij.lexer.Pp3Lexer
import org.phplrt.intellij.psi.Pp3NamedDeclaration
import org.phplrt.intellij.psi.Pp3Types

// Note: Knowing the documentation comments is what lets the editor close the
//       one just opened by an Enter, and start every line of it with a "*":
//
//       /**
//        * |
//        */
class Pp3Commenter : CodeDocumentationAwareCommenter {
    override fun getLineCommentPrefix(): String = "// "

    override fun getBlockCommentPrefix(): String = "/*"

    override fun getBlockCommentSuffix(): String = "*/"

    override fun getCommentedBlockCommentPrefix(): String? = null

    override fun getCommentedBlockCommentSuffix(): String? = null

    override fun getLineCommentTokenType(): IElementType = Pp3Types.LINE_COMMENT

    override fun getBlockCommentTokenType(): IElementType = Pp3Types.BLOCK_COMMENT

    override fun getDocumentationCommentTokenType(): IElementType = Pp3Types.DOC_COMMENT

    override fun getDocumentationCommentPrefix(): String = "/**"

    override fun getDocumentationCommentLinePrefix(): String = "*"

    override fun getDocumentationCommentSuffix(): String = "*/"

    override fun isDocumentationComment(element: PsiComment): Boolean =
        element.tokenType === Pp3Types.DOC_COMMENT
}

// Note: A documentation comment spanning several lines is folded into the
//       first line of its text:
//
//       /** A block of PHP code, like: ...*/
class Pp3FoldingBuilder : FoldingBuilderEx(), DumbAware {
    override fun buildFoldRegions(root: PsiElement, document: Document, quick: Boolean): Array<FoldingDescriptor> {
        val result = mutableListOf<FoldingDescriptor>()

        // Note: The comments are the children of the file, of a declaration,
        //       or anything else they are written in between.
        SyntaxTraverser.psiTraverser(root).filter(PsiComment::class.java).forEach { comment ->
            if (comment.tokenType === Pp3Types.DOC_COMMENT && comment.textContains('\n')) {
                result += FoldingDescriptor(comment.node, comment.textRange)
            }
        }

        return result.toTypedArray()
    }

    override fun getPlaceholderText(node: ASTNode): String {
        val summary = node.text
            .removePrefix("/**")
            .removeSuffix("*/")
            .lineSequence()
            .map { it.trim().removePrefix("*").trim() }
            .firstOrNull { it.isNotEmpty() }

        return if (summary == null) "/**...*/" else "/** $summary ...*/"
    }

    override fun isCollapsedByDefault(node: ASTNode): Boolean =
        CodeFoldingSettings.getInstance().COLLAPSE_DOC_COMMENTS
}

class Pp3BraceMatcher : PairedBraceMatcher {
    override fun getPairs(): Array<BracePair> = PAIRS

    override fun isPairedBracesAllowedBeforeType(lbraceType: IElementType, contextType: IElementType?): Boolean = true

    override fun getCodeConstructStart(file: PsiFile, openingBraceOffset: Int): Int = openingBraceOffset

    private companion object {
        val PAIRS = arrayOf(
            BracePair(Pp3Types.LPAREN, Pp3Types.RPAREN, false),
            BracePair(Pp3Types.LBRACE, Pp3Types.RBRACE, false),
            BracePair(Pp3Types.LT, Pp3Types.GT, false),
            BracePair(Pp3Types.ACTION_LPAREN, Pp3Types.ACTION_RPAREN, false),
        )
    }
}

class Pp3QuoteHandler : SimpleTokenSetQuoteHandler(Pp3Types.STRING)

class Pp3FindUsagesProvider : FindUsagesProvider {
    // Note: A fragment is referred to from inside an expression, so the
    //       expressions are scanned as code rather than as literals.
    override fun getWordsScanner(): WordsScanner = DefaultWordsScanner(
        Pp3Lexer(),
        TokenSet.create(
            Pp3Types.IDENTIFIER,
            Pp3Types.DECL_NAME,
            Pp3Types.STATE_NAME,
            Pp3Types.ACTION_ARGUMENT,
            Pp3Types.PRAGMA_VALUE,
            Pp3Types.PATTERN,
        ),
        Pp3Types.COMMENTS,
        TokenSet.create(Pp3Types.STRING, Pp3Types.REGEX),
    )

    override fun canFindUsagesFor(element: PsiElement): Boolean = element is Pp3NamedDeclaration

    override fun getHelpId(element: PsiElement): String? = null

    override fun getType(element: PsiElement): String = (element as? Pp3NamedDeclaration)?.kind ?: ""

    override fun getDescriptiveName(element: PsiElement): String = (element as? Pp3NamedDeclaration)?.name ?: ""

    override fun getNodeText(element: PsiElement, useFullName: Boolean): String = getDescriptiveName(element)
}
