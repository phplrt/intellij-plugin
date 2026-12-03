package org.phplrt.intellij.parser

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.lang.ParserDefinition
import com.intellij.lang.PsiParser
import com.intellij.lexer.Lexer
import com.intellij.openapi.project.Project
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.TokenSet
import org.phplrt.intellij.lexer.Pp3Lexer
import org.phplrt.intellij.psi.Pp3AnnotationCall
import org.phplrt.intellij.psi.Pp3File
import org.phplrt.intellij.psi.Pp3FragmentDeclaration
import org.phplrt.intellij.psi.Pp3Group
import org.phplrt.intellij.psi.Pp3IncludeDeclaration
import org.phplrt.intellij.psi.Pp3LexerDeclaration
import org.phplrt.intellij.psi.Pp3PragmaDeclaration
import org.phplrt.intellij.psi.Pp3Reducer
import org.phplrt.intellij.psi.Pp3RuleDeclaration
import org.phplrt.intellij.psi.Pp3RuleReference
import org.phplrt.intellij.psi.Pp3TokenAction
import org.phplrt.intellij.psi.Pp3TokenDeclaration
import org.phplrt.intellij.psi.Pp3TokenReference
import org.phplrt.intellij.psi.Pp3Types

class Pp3ParserDefinition : ParserDefinition {
    override fun createLexer(project: Project?): Lexer = Pp3Lexer()

    override fun createParser(project: Project?): PsiParser = Pp3Parser()

    override fun getFileNodeType(): IFileElementType = Pp3Types.FILE

    override fun getCommentTokens(): TokenSet = Pp3Types.COMMENTS

    override fun getStringLiteralElements(): TokenSet = Pp3Types.STRINGS

    override fun createFile(viewProvider: FileViewProvider): PsiFile = Pp3File(viewProvider)

    override fun createElement(node: ASTNode): PsiElement = when (node.elementType) {
        Pp3Types.TOKEN_DECLARATION -> Pp3TokenDeclaration(node)
        Pp3Types.FRAGMENT_DECLARATION -> Pp3FragmentDeclaration(node)
        Pp3Types.PRAGMA_DECLARATION -> Pp3PragmaDeclaration(node)
        Pp3Types.INCLUDE_DECLARATION -> Pp3IncludeDeclaration(node)
        Pp3Types.LEXER_DECLARATION -> Pp3LexerDeclaration(node)
        Pp3Types.RULE_DECLARATION -> Pp3RuleDeclaration(node)
        Pp3Types.TOKEN_ACTION -> Pp3TokenAction(node)
        Pp3Types.REDUCER -> Pp3Reducer(node)
        Pp3Types.GROUP -> Pp3Group(node)
        Pp3Types.TOKEN_REFERENCE -> Pp3TokenReference(node)
        Pp3Types.RULE_REFERENCE -> Pp3RuleReference(node)
        Pp3Types.ANNOTATION_CALL -> Pp3AnnotationCall(node)
        else -> ASTWrapperPsiElement(node)
    }
}
