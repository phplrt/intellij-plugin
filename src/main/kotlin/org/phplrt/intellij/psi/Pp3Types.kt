package org.phplrt.intellij.psi

import com.intellij.lang.ASTNode
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.ILeafElementType
import com.intellij.psi.tree.TokenSet
import org.phplrt.intellij.Pp3Language

class Pp3TokenType(debugName: String) : IElementType(debugName, Pp3Language)

class Pp3ElementType(debugName: String) : IElementType(debugName, Pp3Language)

/**
 * The block of PHP code is a leaf PHP is injected into, so it is created as
 * an element of its own rather than as a plain leaf.
 */
class Pp3PhpCodeTokenType : IElementType("PHP_CODE", Pp3Language), ILeafElementType {
    override fun createLeafNode(leafText: CharSequence): ASTNode = Pp3PhpCode(this, leafText)
}

object Pp3Types {
    @JvmField val FILE = IFileElementType(Pp3Language)

    // Trivia

    @JvmField val LINE_COMMENT = Pp3TokenType("LINE_COMMENT")
    @JvmField val BLOCK_COMMENT = Pp3TokenType("BLOCK_COMMENT")
    @JvmField val DOC_COMMENT = Pp3TokenType("DOC_COMMENT")

    // Directives

    @JvmField val KW_TOKEN = Pp3TokenType("%token")
    @JvmField val KW_SKIP = Pp3TokenType("%skip")
    @JvmField val KW_FRAGMENT = Pp3TokenType("%fragment")
    @JvmField val KW_PRAGMA = Pp3TokenType("%pragma")
    @JvmField val KW_INCLUDE = Pp3TokenType("%include")
    @JvmField val KW_LEXER = Pp3TokenType("%lexer")

    /** A "%" followed by anything but the name of a known directive. */
    @JvmField val DIRECTIVE = Pp3TokenType("DIRECTIVE")

    @JvmField val PRAGMA_NAME = Pp3TokenType("PRAGMA_NAME")
    @JvmField val PRAGMA_VALUE = Pp3TokenType("PRAGMA_VALUE")
    @JvmField val INCLUDE_PATH = Pp3TokenType("INCLUDE_PATH")

    // The declaration of a token or of a fragment

    @JvmField val STATE_NAME = Pp3TokenType("STATE_NAME")
    @JvmField val STATE_COLON = Pp3TokenType("STATE_COLON")
    @JvmField val DECL_NAME = Pp3TokenType("DECL_NAME")
    @JvmField val PATTERN = Pp3TokenType("PATTERN")
    @JvmField val ACTION_ARROW = Pp3TokenType("ACTION_ARROW")
    @JvmField val ACTION_NAME = Pp3TokenType("ACTION_NAME")
    @JvmField val ACTION_ARGUMENT = Pp3TokenType("ACTION_ARGUMENT")
    @JvmField val ACTION_LPAREN = Pp3TokenType("ACTION_LPAREN")
    @JvmField val ACTION_RPAREN = Pp3TokenType("ACTION_RPAREN")
    @JvmField val ACTION_COMMA = Pp3TokenType("ACTION_COMMA")

    // Reducers

    @JvmField val ARROW = Pp3TokenType("->")
    @JvmField val PHP_CODE = Pp3PhpCodeTokenType()

    // Rules

    @JvmField val ANNOTATION = Pp3TokenType("ANNOTATION")
    @JvmField val IDENTIFIER = Pp3TokenType("IDENTIFIER")
    @JvmField val STRING = Pp3TokenType("STRING")
    @JvmField val REGEX = Pp3TokenType("REGEX")
    @JvmField val INT = Pp3TokenType("INT")
    @JvmField val SEMICOLON = Pp3TokenType(";")
    @JvmField val COLON = Pp3TokenType(":")
    @JvmField val DOUBLE_COLON = Pp3TokenType("::")
    @JvmField val OR = Pp3TokenType("|")
    @JvmField val LPAREN = Pp3TokenType("(")
    @JvmField val RPAREN = Pp3TokenType(")")
    @JvmField val LT = Pp3TokenType("<")
    @JvmField val GT = Pp3TokenType(">")
    @JvmField val LBRACE = Pp3TokenType("{")
    @JvmField val RBRACE = Pp3TokenType("}")
    @JvmField val COMMA = Pp3TokenType(",")
    @JvmField val QUESTION = Pp3TokenType("?")
    @JvmField val PLUS = Pp3TokenType("+")
    @JvmField val ASTERISK = Pp3TokenType("*")
    @JvmField val HASH = Pp3TokenType("#")
    @JvmField val AMPERSAND = Pp3TokenType("&")
    @JvmField val EXCLAMATION = Pp3TokenType("!")
    @JvmField val TILDE = Pp3TokenType("~")

    // Composite elements

    @JvmField val TOKEN_DECLARATION = Pp3ElementType("TOKEN_DECLARATION")
    @JvmField val FRAGMENT_DECLARATION = Pp3ElementType("FRAGMENT_DECLARATION")
    @JvmField val PRAGMA_DECLARATION = Pp3ElementType("PRAGMA_DECLARATION")
    @JvmField val INCLUDE_DECLARATION = Pp3ElementType("INCLUDE_DECLARATION")
    @JvmField val LEXER_DECLARATION = Pp3ElementType("LEXER_DECLARATION")
    @JvmField val RULE_DECLARATION = Pp3ElementType("RULE_DECLARATION")
    @JvmField val TOKEN_ACTION = Pp3ElementType("TOKEN_ACTION")
    @JvmField val REDUCER = Pp3ElementType("REDUCER")
    @JvmField val GROUP = Pp3ElementType("GROUP")
    @JvmField val TOKEN_REFERENCE = Pp3ElementType("TOKEN_REFERENCE")
    @JvmField val RULE_REFERENCE = Pp3ElementType("RULE_REFERENCE")
    @JvmField val ANNOTATION_CALL = Pp3ElementType("ANNOTATION_CALL")

    // Sets

    @JvmField val COMMENTS = TokenSet.create(LINE_COMMENT, BLOCK_COMMENT, DOC_COMMENT)
    @JvmField val STRINGS = TokenSet.create(STRING)

    @JvmField val KEYWORDS = TokenSet.create(
        KW_TOKEN, KW_SKIP, KW_FRAGMENT, KW_PRAGMA, KW_INCLUDE, KW_LEXER, DIRECTIVE,
    )

    /** Everything the line of a token or of a fragment is written of. */
    @JvmField val DECLARATION_PARTS = TokenSet.create(
        STATE_NAME, STATE_COLON, DECL_NAME, PATTERN,
        ACTION_ARROW, ACTION_NAME, ACTION_ARGUMENT, ACTION_LPAREN, ACTION_RPAREN, ACTION_COMMA,
    )
}
