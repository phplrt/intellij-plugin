package org.phplrt.intellij.highlighting

import com.intellij.lang.Language
import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors as Default
import com.intellij.openapi.editor.HighlighterColors
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase
import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.phplrt.intellij.lexer.Pp3Lexer
import org.phplrt.intellij.psi.Pp3Types

object Pp3Colors {
    @JvmField val LINE_COMMENT = createTextAttributesKey("PP3_LINE_COMMENT", Default.LINE_COMMENT)
    @JvmField val BLOCK_COMMENT = createTextAttributesKey("PP3_BLOCK_COMMENT", Default.BLOCK_COMMENT)
    @JvmField val DOC_COMMENT = createTextAttributesKey("PP3_DOC_COMMENT", Default.DOC_COMMENT)
    @JvmField val DIRECTIVE = createTextAttributesKey("PP3_DIRECTIVE", Default.KEYWORD)
    @JvmField val SETTING = createTextAttributesKey("PP3_SETTING", Default.INSTANCE_FIELD)
    @JvmField val SETTING_VALUE = createTextAttributesKey("PP3_SETTING_VALUE", Default.IDENTIFIER)
    @JvmField val INCLUDE_PATH = createTextAttributesKey("PP3_INCLUDE_PATH", Default.STRING)
    @JvmField val STATE = createTextAttributesKey("PP3_STATE", Default.LABEL)
    @JvmField val TOKEN_DECLARATION = createTextAttributesKey("PP3_TOKEN_DECLARATION", Default.CONSTANT)
    @JvmField val TOKEN_REFERENCE = createTextAttributesKey("PP3_TOKEN_REFERENCE", Default.CONSTANT)
    @JvmField val FRAGMENT = createTextAttributesKey("PP3_FRAGMENT", Default.GLOBAL_VARIABLE)
    @JvmField val RULE_DECLARATION = createTextAttributesKey("PP3_RULE_DECLARATION", Default.FUNCTION_DECLARATION)
    @JvmField val RULE_REFERENCE = createTextAttributesKey("PP3_RULE_REFERENCE", findPhpKey("PHP_FUNCTION_CALL", Default.FUNCTION_CALL))
    @JvmField val PATTERN = createTextAttributesKey("PP3_PATTERN", Default.STRING)
    @JvmField val PATTERN_ESCAPE = createTextAttributesKey("PP3_PATTERN_ESCAPE", Default.VALID_STRING_ESCAPE)
    @JvmField val STRING = createTextAttributesKey("PP3_STRING", Default.STRING)
    @JvmField val PLACEHOLDER = createTextAttributesKey("PP3_PLACEHOLDER", Default.VALID_STRING_ESCAPE)
    @JvmField val NUMBER = createTextAttributesKey("PP3_NUMBER", Default.NUMBER)
    @JvmField val ACTION = createTextAttributesKey("PP3_ACTION", Default.FUNCTION_CALL)
    @JvmField val ANNOTATION = createTextAttributesKey("PP3_ANNOTATION", Default.METADATA)
    @JvmField val OPERATOR = createTextAttributesKey("PP3_OPERATOR", Default.OPERATION_SIGN)
    @JvmField val PARENTHESES = createTextAttributesKey("PP3_PARENTHESES", Default.PARENTHESES)
    @JvmField val BRACES = createTextAttributesKey("PP3_BRACES", Default.BRACES)
    @JvmField val COMMA = createTextAttributesKey("PP3_COMMA", Default.COMMA)
    @JvmField val SEMICOLON = createTextAttributesKey("PP3_SEMICOLON", Default.SEMICOLON)
    @JvmField val BAD_CHARACTER = createTextAttributesKey("PP3_BAD_CHARACTER", HighlighterColors.BAD_CHARACTER)

    /** A variable a reducer is given by the compiler, like `$children`. */
    @JvmField val REDUCER_VARIABLE = createTextAttributesKey("PP3_REDUCER_VARIABLE", findPhpKey("PHP_PREDEFINED", Default.PREDEFINED_SYMBOL))

    /**
     * What a grammar shares with PHP - the call of a rule, a variable of a
     * reducer - is painted the way PHP paints it wherever PHP is there to ask:
     * the common color schemes paint most of it as plain text.
     */
    private fun findPhpKey(name: String, fallback: TextAttributesKey): TextAttributesKey {
        if (Language.findLanguageByID("PHP") == null) {
            return fallback
        }

        return TextAttributesKey.find(name)
    }
}

class Pp3SyntaxHighlighter : SyntaxHighlighterBase() {
    override fun getHighlightingLexer(): Lexer = Pp3Lexer()

    override fun getTokenHighlights(tokenType: IElementType): Array<TextAttributesKey> =
        pack(COLORS[tokenType])

    private companion object {
        val COLORS: Map<IElementType, TextAttributesKey> = buildMap {
            put(Pp3Types.LINE_COMMENT, Pp3Colors.LINE_COMMENT)
            put(Pp3Types.BLOCK_COMMENT, Pp3Colors.BLOCK_COMMENT)
            put(Pp3Types.DOC_COMMENT, Pp3Colors.DOC_COMMENT)

            for (keyword in Pp3Types.KEYWORDS.types) {
                put(keyword, Pp3Colors.DIRECTIVE)
            }

            put(Pp3Types.PRAGMA_NAME, Pp3Colors.SETTING)
            put(Pp3Types.PRAGMA_VALUE, Pp3Colors.SETTING_VALUE)
            put(Pp3Types.INCLUDE_PATH, Pp3Colors.INCLUDE_PATH)

            put(Pp3Types.STATE_NAME, Pp3Colors.STATE)
            put(Pp3Types.STATE_COLON, Pp3Colors.OPERATOR)
            put(Pp3Types.DECL_NAME, Pp3Colors.TOKEN_DECLARATION)
            put(Pp3Types.PATTERN, Pp3Colors.PATTERN)
            put(Pp3Types.REGEX, Pp3Colors.PATTERN)
            put(Pp3Types.ACTION_ARROW, Pp3Colors.OPERATOR)
            put(Pp3Types.ACTION_NAME, Pp3Colors.ACTION)
            put(Pp3Types.ACTION_ARGUMENT, Pp3Colors.STATE)
            put(Pp3Types.ACTION_LPAREN, Pp3Colors.PARENTHESES)
            put(Pp3Types.ACTION_RPAREN, Pp3Colors.PARENTHESES)
            put(Pp3Types.ACTION_COMMA, Pp3Colors.COMMA)

            put(Pp3Types.ANNOTATION, Pp3Colors.ANNOTATION)
            put(Pp3Types.STRING, Pp3Colors.STRING)
            put(Pp3Types.INT, Pp3Colors.NUMBER)
            put(Pp3Types.SEMICOLON, Pp3Colors.SEMICOLON)
            put(Pp3Types.COMMA, Pp3Colors.COMMA)
            put(Pp3Types.LPAREN, Pp3Colors.PARENTHESES)
            put(Pp3Types.RPAREN, Pp3Colors.PARENTHESES)
            put(Pp3Types.LBRACE, Pp3Colors.BRACES)
            put(Pp3Types.RBRACE, Pp3Colors.BRACES)

            for (operator in listOf(
                Pp3Types.ARROW, Pp3Types.COLON, Pp3Types.DOUBLE_COLON, Pp3Types.OR, Pp3Types.LT, Pp3Types.GT,
                Pp3Types.QUESTION, Pp3Types.PLUS, Pp3Types.ASTERISK, Pp3Types.HASH, Pp3Types.AMPERSAND,
                Pp3Types.EXCLAMATION, Pp3Types.TILDE,
            )) {
                put(operator, Pp3Colors.OPERATOR)
            }

            put(TokenType.BAD_CHARACTER, Pp3Colors.BAD_CHARACTER)
        }
    }
}

class Pp3SyntaxHighlighterFactory : SyntaxHighlighterFactory() {
    override fun getSyntaxHighlighter(project: Project?, virtualFile: VirtualFile?): SyntaxHighlighter =
        Pp3SyntaxHighlighter()
}
