package org.phplrt.intellij.parser

import com.intellij.lang.ASTNode
import com.intellij.lang.PsiBuilder
import com.intellij.lang.PsiParser
import com.intellij.psi.tree.IElementType
import org.phplrt.intellij.psi.Pp3Types

/**
 * Builds the tree of a grammar.
 *
 * A grammar being typed is broken most of the time, so nothing here gives up:
 * what cannot be read is reported and stepped over.
 */
class Pp3Parser : PsiParser {
    override fun parse(root: IElementType, builder: PsiBuilder): ASTNode {
        val file = builder.mark()

        while (!builder.eof()) {
            parseDeclaration(builder)
        }

        file.done(root)

        return builder.treeBuilt
    }

    private fun parseDeclaration(builder: PsiBuilder) {
        when (builder.tokenType) {
            Pp3Types.KW_TOKEN -> parseLexeme(builder, Pp3Types.TOKEN_DECLARATION, isSkipped = false)
            Pp3Types.KW_SKIP -> parseLexeme(builder, Pp3Types.TOKEN_DECLARATION, isSkipped = true)
            Pp3Types.KW_FRAGMENT -> parseLexeme(builder, Pp3Types.FRAGMENT_DECLARATION, isSkipped = false)
            Pp3Types.KW_PRAGMA -> parsePragma(builder)
            Pp3Types.KW_INCLUDE -> parseInclude(builder)
            Pp3Types.KW_LEXER -> parseLexer(builder)
            Pp3Types.HASH, Pp3Types.IDENTIFIER -> parseRule(builder)
            Pp3Types.DIRECTIVE -> skip(builder, "Unknown directive")
            else -> skip(builder, "A declaration is expected")
        }
    }

    // -------------------------------------------------------------------------
    //  Directives
    // -------------------------------------------------------------------------

    private fun parseLexeme(builder: PsiBuilder, type: IElementType, isSkipped: Boolean) {
        val isFragment = type === Pp3Types.FRAGMENT_DECLARATION
        val declaration = builder.mark()

        builder.advanceLexer()

        if (builder.tokenType === Pp3Types.STATE_NAME) {
            val state = builder.mark()

            builder.advanceLexer()
            expect(builder, Pp3Types.STATE_COLON, "':' expected")

            if (isFragment) {
                state.error("A fragment takes no state")
            } else {
                state.drop()
            }
        }

        expect(builder, Pp3Types.DECL_NAME, if (isFragment) "A fragment name is expected" else "A token name is expected")
        expect(builder, Pp3Types.PATTERN, "An expression is expected")

        while (builder.tokenType === Pp3Types.PATTERN) {
            skip(builder, "An expression cannot contain a space, write it as \\x20 or \\s")
        }

        if (builder.tokenType === Pp3Types.ACTION_ARROW) {
            val actions = builder.mark()

            builder.advanceLexer()
            parseActions(builder)

            when {
                isFragment -> actions.error("A fragment takes no action")
                isSkipped -> actions.error("A skipped token takes no action")
                else -> actions.drop()
            }
        }

        while (Pp3Types.DECLARATION_PARTS.contains(builder.tokenType)) {
            skip(builder, "The end of the line is expected")
        }

        declaration.done(type)
    }

    private fun parseActions(builder: PsiBuilder) {
        do {
            parseAction(builder)
        } while (consume(builder, Pp3Types.ACTION_COMMA))
    }

    private fun parseAction(builder: PsiBuilder) {
        when (builder.tokenType) {
            Pp3Types.ACTION_NAME -> {
                val action = builder.mark()

                builder.advanceLexer()
                expect(builder, Pp3Types.ACTION_LPAREN, "'(' expected")
                consume(builder, Pp3Types.ACTION_ARGUMENT)
                expect(builder, Pp3Types.ACTION_RPAREN, "')' expected")

                action.done(Pp3Types.TOKEN_ACTION)
            }
            // The name of an action that is still being typed
            Pp3Types.ACTION_ARGUMENT -> {
                val action = builder.mark()

                builder.advanceLexer()
                builder.error("'(' expected")

                action.done(Pp3Types.TOKEN_ACTION)
            }
            else -> builder.error("An action is expected")
        }
    }

    private fun parsePragma(builder: PsiBuilder) {
        val declaration = builder.mark()

        builder.advanceLexer()

        if (expect(builder, Pp3Types.PRAGMA_NAME, "A setting name is expected")) {
            expect(builder, Pp3Types.PRAGMA_VALUE, "A setting value is expected")
        }

        declaration.done(Pp3Types.PRAGMA_DECLARATION)
    }

    private fun parseInclude(builder: PsiBuilder) {
        val declaration = builder.mark()

        builder.advanceLexer()
        expect(builder, Pp3Types.INCLUDE_PATH, "A path is expected")

        declaration.done(Pp3Types.INCLUDE_DECLARATION)
    }

    private fun parseLexer(builder: PsiBuilder) {
        val declaration = builder.mark()

        builder.advanceLexer()
        expect(builder, Pp3Types.STATE_NAME, "A state name is expected")

        if (builder.tokenType === Pp3Types.ARROW) {
            parseReducer(builder)
        } else {
            builder.error("'->' expected")
        }

        declaration.done(Pp3Types.LEXER_DECLARATION)
    }

    // -------------------------------------------------------------------------
    //  Rules
    // -------------------------------------------------------------------------

    private fun parseRule(builder: PsiBuilder) {
        val rule = builder.mark()

        consume(builder, Pp3Types.HASH)

        if (!expect(builder, Pp3Types.IDENTIFIER, "A rule name is expected")) {
            rule.done(Pp3Types.RULE_DECLARATION)

            return
        }

        while (builder.tokenType === Pp3Types.ANNOTATION) {
            parseAnnotation(builder)
        }

        if (builder.tokenType === Pp3Types.ARROW) {
            parseReducer(builder)
        }

        val hasBody = expect(builder, Pp3Types.COLON, "':' expected")

        if (hasBody || startsStatement(builder)) {
            parseAlternation(builder)
        }

        consume(builder, Pp3Types.SEMICOLON)

        rule.done(Pp3Types.RULE_DECLARATION)
    }

    private fun parseReducer(builder: PsiBuilder) {
        val reducer = builder.mark()

        builder.advanceLexer()
        expect(builder, Pp3Types.PHP_CODE, "'{' expected")

        reducer.done(Pp3Types.REDUCER)
    }

    private fun parseAlternation(builder: PsiBuilder) {
        parseConcatenation(builder)

        while (consume(builder, Pp3Types.OR)) {
            parseConcatenation(builder)
        }
    }

    private fun parseConcatenation(builder: PsiBuilder) {
        var isEmpty = true

        while (true) {
            when {
                builder.tokenType === Pp3Types.TILDE -> builder.advanceLexer()
                builder.tokenType === Pp3Types.EXCLAMATION && builder.lookAhead(1) === Pp3Types.TILDE -> {
                    builder.advanceLexer()
                    builder.advanceLexer()
                }
                startsStatement(builder) -> parseElement(builder)
                else -> break
            }

            isEmpty = false
        }

        if (isEmpty) {
            builder.error("A statement is expected")
        }
    }

    private fun startsStatement(builder: PsiBuilder): Boolean = when (builder.tokenType) {
        Pp3Types.AMPERSAND,
        Pp3Types.EXCLAMATION,
        Pp3Types.TILDE,
        Pp3Types.LPAREN,
        Pp3Types.LT,
        Pp3Types.DOUBLE_COLON,
        Pp3Types.STRING,
        Pp3Types.REGEX -> true
        Pp3Types.IDENTIFIER -> builder.lookAhead(1) === Pp3Types.LPAREN || !startsRule(builder)
        else -> false
    }

    /**
     * A rule may end with no semicolon, so a name is the one of the next rule
     * when it is followed by what a rule is declared with.
     */
    private fun startsRule(builder: PsiBuilder): Boolean {
        val probe = builder.mark()

        builder.advanceLexer()

        while (builder.tokenType === Pp3Types.ANNOTATION) {
            builder.advanceLexer()

            if (consume(builder, Pp3Types.LPAREN)) {
                while (builder.tokenType === Pp3Types.STRING || builder.tokenType === Pp3Types.COMMA) {
                    builder.advanceLexer()
                }

                consume(builder, Pp3Types.RPAREN)
            }
        }

        if (consume(builder, Pp3Types.ARROW)) {
            consume(builder, Pp3Types.PHP_CODE)
        }

        val isRule = builder.tokenType === Pp3Types.COLON

        probe.rollbackTo()

        return isRule
    }

    private fun parseElement(builder: PsiBuilder) {
        if (builder.tokenType === Pp3Types.AMPERSAND || builder.tokenType === Pp3Types.EXCLAMATION) {
            builder.advanceLexer()
        }

        parsePrimary(builder)
        parseQuantifier(builder)

        while (builder.tokenType === Pp3Types.ANNOTATION) {
            parseAnnotation(builder)
        }
    }

    private fun parsePrimary(builder: PsiBuilder) {
        when (builder.tokenType) {
            Pp3Types.LPAREN -> {
                val group = builder.mark()

                builder.advanceLexer()
                parseAlternation(builder)
                expect(builder, Pp3Types.RPAREN, "')' expected")

                group.done(Pp3Types.GROUP)
            }
            Pp3Types.LT -> parseTokenReference(builder, Pp3Types.GT, "'>' expected")
            Pp3Types.DOUBLE_COLON -> parseTokenReference(builder, Pp3Types.DOUBLE_COLON, "'::' expected")
            Pp3Types.IDENTIFIER -> {
                val reference = builder.mark()

                builder.advanceLexer()

                if (consume(builder, Pp3Types.LPAREN)) {
                    expect(builder, Pp3Types.RPAREN, "')' expected")
                } else {
                    builder.error("'()' expected")
                }

                reference.done(Pp3Types.RULE_REFERENCE)
            }
            Pp3Types.STRING, Pp3Types.REGEX -> builder.advanceLexer()
            else -> builder.error("A statement is expected")
        }
    }

    private fun parseTokenReference(builder: PsiBuilder, close: IElementType, message: String) {
        val reference = builder.mark()

        builder.advanceLexer()

        if (expect(builder, Pp3Types.IDENTIFIER, "A token name is expected")) {
            expect(builder, close, message)
        }

        reference.done(Pp3Types.TOKEN_REFERENCE)
    }

    private fun parseQuantifier(builder: PsiBuilder) {
        when (builder.tokenType) {
            Pp3Types.QUESTION, Pp3Types.PLUS, Pp3Types.ASTERISK -> builder.advanceLexer()
            Pp3Types.LBRACE -> {
                builder.advanceLexer()

                val hasFrom = consume(builder, Pp3Types.INT)
                val hasComma = consume(builder, Pp3Types.COMMA)
                val hasTo = hasComma && consume(builder, Pp3Types.INT)

                if (!hasFrom && !hasTo) {
                    builder.error("A number is expected")
                }

                expect(builder, Pp3Types.RBRACE, "'}' expected")
            }
        }
    }

    private fun parseAnnotation(builder: PsiBuilder) {
        val annotation = builder.mark()

        builder.advanceLexer()

        if (consume(builder, Pp3Types.LPAREN)) {
            if (consume(builder, Pp3Types.STRING)) {
                while (consume(builder, Pp3Types.COMMA)) {
                    expect(builder, Pp3Types.STRING, "A string is expected")
                }
            }

            expect(builder, Pp3Types.RPAREN, "')' expected")
        } else {
            builder.error("'(' expected")
        }

        annotation.done(Pp3Types.ANNOTATION_CALL)
    }

    // -------------------------------------------------------------------------
    //  Tokens
    // -------------------------------------------------------------------------

    private fun consume(builder: PsiBuilder, type: IElementType): Boolean {
        if (builder.tokenType !== type) {
            return false
        }

        builder.advanceLexer()

        return true
    }

    private fun expect(builder: PsiBuilder, type: IElementType, message: String): Boolean {
        if (consume(builder, type)) {
            return true
        }

        builder.error(message)

        return false
    }

    private fun skip(builder: PsiBuilder, message: String) {
        val error = builder.mark()

        builder.advanceLexer()
        error.error(message)
    }
}
