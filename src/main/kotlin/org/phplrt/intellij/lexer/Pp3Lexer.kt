package org.phplrt.intellij.lexer

import com.intellij.lexer.LexerBase
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.phplrt.intellij.psi.Pp3Types

/**
 * Reads a grammar the way the compiler does, apart from two things an editor
 * asks for: a directive is split into the parts it is written of, and a line
 * that is still being typed is read as what it is going to be.
 *
 * The state is a plain number with nothing else behind it, so the reading may
 * be restarted at any token.
 */
class Pp3Lexer : LexerBase() {
    private var buffer: CharSequence = ""
    private var bufferEnd = 0
    private var tokenStart = 0
    private var tokenEnd = 0
    private var tokenType: IElementType? = null
    private var state = INITIAL
    private var nextState = INITIAL

    override fun start(buffer: CharSequence, startOffset: Int, endOffset: Int, initialState: Int) {
        this.buffer = buffer
        this.bufferEnd = endOffset
        this.tokenEnd = startOffset
        this.nextState = initialState

        advance()
    }

    override fun getState(): Int = state

    override fun getTokenType(): IElementType? = tokenType

    override fun getTokenStart(): Int = tokenStart

    override fun getTokenEnd(): Int = tokenEnd

    override fun getBufferSequence(): CharSequence = buffer

    override fun getBufferEnd(): Int = bufferEnd

    override fun advance() {
        tokenStart = tokenEnd
        state = nextState

        if (tokenStart >= bufferEnd) {
            tokenType = null

            return
        }

        // Note: A state that has nothing to read at the offset hands it over
        //       to another one, which is what the loop is for.
        while (!read()) {
            continue
        }
    }

    private fun read(): Boolean = when (state) {
        AFTER_ARROW -> readAfterArrow()
        PRAGMA_NAME -> readPragmaName()
        PRAGMA_VALUE -> readWord(Pp3Types.PRAGMA_VALUE)
        INCLUDE_PATH -> readWord(Pp3Types.INCLUDE_PATH)
        LEXER_NAME -> readLexerName()
        DECLARATION_HEAD -> readDeclarationHead()
        DECLARATION_STATE_COLON -> readDeclarationStateColon()
        DECLARATION_AFTER_NAME -> readDeclarationAfterName()
        DECLARATION_BODY -> readDeclarationBody()
        DECLARATION_AFTER_PATTERN -> readDeclarationAfterPattern()
        DECLARATION_ACTIONS -> readDeclarationActions()
        DECLARATION_COMMENT -> readDeclarationComment()
        else -> readInitial()
    }

    private fun emit(type: IElementType, end: Int, next: Int = state): Boolean {
        tokenType = type
        tokenEnd = end
        nextState = next

        return true
    }

    private fun switchTo(next: Int): Boolean {
        state = next

        return false
    }

    // -------------------------------------------------------------------------
    //  Rules
    // -------------------------------------------------------------------------

    private fun readInitial(): Boolean {
        val start = tokenStart
        val char = buffer[start]

        return when {
            isSpace(char) -> emit(TokenType.WHITE_SPACE, skipSpaces(start), INITIAL)
            char == '/' -> readSlash()
            char == '%' -> readDirective()
            char == '-' && at(start + 1) == '>' -> emit(Pp3Types.ARROW, start + 2, AFTER_ARROW)
            char == '@' -> emit(Pp3Types.ANNOTATION, skipIdentifier(start + 1), INITIAL)
            char == '"' -> readString()
            char == ':' -> when (at(start + 1)) {
                ':' -> emit(Pp3Types.DOUBLE_COLON, start + 2, INITIAL)
                else -> emit(Pp3Types.COLON, start + 1, INITIAL)
            }
            isDigit(char) -> emit(Pp3Types.INT, skipDigits(start), INITIAL)
            char == '\\' || isIdentifierStart(char) -> readName()
            else -> emit(PUNCTUATION[char] ?: TokenType.BAD_CHARACTER, start + 1, INITIAL)
        }
    }

    private fun readSlash(): Boolean {
        val start = tokenStart

        when (at(start + 1)) {
            '/' -> return emit(Pp3Types.LINE_COMMENT, skipLine(start), INITIAL)
            '*' -> {
                val close = indexOf("*/", start + 2)
                val end = if (close < 0) bufferEnd else close + 2
                // Note: An empty comment is no documentation, while the one
                //       not closed yet is: it is the one being written.
                val isDoc = at(start + 2) == '*' && close != start + 2

                return emit(if (isDoc) Pp3Types.DOC_COMMENT else Pp3Types.BLOCK_COMMENT, end, INITIAL)
            }
        }

        var offset = start + 1

        while (offset < bufferEnd) {
            val char = buffer[offset]

            when {
                isNewline(char) -> break
                char == '\\' -> offset += 2
                char == '/' -> return emit(Pp3Types.REGEX, offset + 1, INITIAL)
                else -> ++offset
            }
        }

        return emit(TokenType.BAD_CHARACTER, start + 1, INITIAL)
    }

    private fun readDirective(): Boolean {
        val start = tokenStart
        val end = skipIdentifier(start + 1)

        return when (buffer.subSequence(start + 1, end).toString()) {
            "token" -> emit(Pp3Types.KW_TOKEN, end, DECLARATION_HEAD)
            "skip" -> emit(Pp3Types.KW_SKIP, end, DECLARATION_HEAD)
            "fragment" -> emit(Pp3Types.KW_FRAGMENT, end, DECLARATION_HEAD)
            "pragma" -> emit(Pp3Types.KW_PRAGMA, end, PRAGMA_NAME)
            "include" -> emit(Pp3Types.KW_INCLUDE, end, INCLUDE_PATH)
            "lexer" -> emit(Pp3Types.KW_LEXER, end, LEXER_NAME)
            else -> emit(Pp3Types.DIRECTIVE, end, INITIAL)
        }
    }

    private fun readString(): Boolean {
        val start = tokenStart
        var offset = start + 1

        while (offset < bufferEnd) {
            val char = buffer[offset]

            when {
                isNewline(char) -> break
                char == '\\' -> offset += 2
                char == '"' -> return emit(Pp3Types.STRING, offset + 1, INITIAL)
                else -> ++offset
            }
        }

        // The string is still being typed, so it ends where the line does
        return emit(Pp3Types.STRING, minOf(offset, bufferEnd), INITIAL)
    }

    private fun readName(): Boolean {
        val start = tokenStart
        var offset = if (buffer[start] == '\\') start + 1 else start

        if (!isIdentifierStart(at(offset))) {
            return emit(TokenType.BAD_CHARACTER, start + 1, INITIAL)
        }

        offset = skipIdentifier(offset)

        while (at(offset) == '\\' && isIdentifierStart(at(offset + 1))) {
            offset = skipIdentifier(offset + 1)
        }

        return emit(Pp3Types.IDENTIFIER, offset, INITIAL)
    }

    // -------------------------------------------------------------------------
    //  Reducers
    // -------------------------------------------------------------------------

    private fun readAfterArrow(): Boolean {
        val start = tokenStart
        val char = buffer[start]

        return when {
            isSpace(char) -> emit(TokenType.WHITE_SPACE, skipSpaces(start))
            char == '{' -> emit(Pp3Types.PHP_CODE, PhpBlock.findEnd(buffer, start, bufferEnd), INITIAL)
            else -> switchTo(INITIAL)
        }
    }

    // -------------------------------------------------------------------------
    //  Directives
    // -------------------------------------------------------------------------

    private fun readPragmaName(): Boolean {
        val start = tokenStart
        val char = buffer[start]

        if (isHorizontalSpace(char)) {
            return emit(TokenType.WHITE_SPACE, skipHorizontalSpaces(start))
        }

        if (!isIdentifierStart(char)) {
            return switchTo(INITIAL)
        }

        var end = start + 1

        while (end < bufferEnd && (isIdentifierPart(buffer[end]) || buffer[end] == '.')) {
            ++end
        }

        return emit(Pp3Types.PRAGMA_NAME, end, PRAGMA_VALUE)
    }

    private fun readWord(type: IElementType): Boolean {
        val start = tokenStart
        val char = buffer[start]

        return when {
            isHorizontalSpace(char) -> emit(TokenType.WHITE_SPACE, skipHorizontalSpaces(start))
            isSpace(char) -> switchTo(INITIAL)
            else -> emit(type, skipWord(start), INITIAL)
        }
    }

    private fun readLexerName(): Boolean {
        val start = tokenStart
        val char = buffer[start]

        return when {
            isHorizontalSpace(char) -> emit(TokenType.WHITE_SPACE, skipHorizontalSpaces(start))
            isIdentifierStart(char) -> emit(Pp3Types.STATE_NAME, skipIdentifier(start), INITIAL)
            else -> switchTo(INITIAL)
        }
    }

    // -------------------------------------------------------------------------
    //  The Declaration Of A Token
    // -------------------------------------------------------------------------

    private fun readDeclarationHead(): Boolean {
        val start = tokenStart
        val char = buffer[start]

        if (isHorizontalSpace(char)) {
            return readDeclarationSpace(DECLARATION_HEAD)
        }

        if (isSpace(char)) {
            return switchTo(INITIAL)
        }

        if (char == '*' && at(start + 1) == ':') {
            return emit(Pp3Types.STATE_NAME, start + 1, DECLARATION_STATE_COLON)
        }

        if (isIdentifierStart(char)) {
            val end = skipIdentifier(start)

            if (at(end) == ':') {
                return emit(Pp3Types.STATE_NAME, end, DECLARATION_STATE_COLON)
            }

            if (end >= bufferEnd || isSpace(buffer[end])) {
                return emit(Pp3Types.DECL_NAME, end, DECLARATION_AFTER_NAME)
            }
        }

        return switchTo(DECLARATION_BODY)
    }

    private fun readDeclarationStateColon(): Boolean {
        if (buffer[tokenStart] == ':') {
            return emit(Pp3Types.STATE_COLON, tokenStart + 1, DECLARATION_HEAD)
        }

        return switchTo(DECLARATION_HEAD)
    }

    /**
     * The name takes the space after it, so a pair of slashes written there is
     * an expression rather than a comment.
     */
    private fun readDeclarationAfterName(): Boolean {
        if (isHorizontalSpace(buffer[tokenStart])) {
            return emit(TokenType.WHITE_SPACE, skipHorizontalSpaces(tokenStart), DECLARATION_BODY)
        }

        return switchTo(DECLARATION_BODY)
    }

    private fun readDeclarationBody(): Boolean {
        val start = tokenStart
        val char = buffer[start]

        return when {
            isHorizontalSpace(char) -> readDeclarationSpace(DECLARATION_BODY)
            isSpace(char) -> switchTo(INITIAL)
            // An expression may start with an arrow, so the arrow of the
            // actions is the one followed by a call
            isActionAt(start) -> emit(Pp3Types.ACTION_ARROW, start + 2, DECLARATION_ACTIONS)
            else -> emit(Pp3Types.PATTERN, skipWord(start), DECLARATION_AFTER_PATTERN)
        }
    }

    private fun readDeclarationAfterPattern(): Boolean {
        val start = tokenStart
        val char = buffer[start]

        return when {
            isHorizontalSpace(char) -> readDeclarationSpace(DECLARATION_AFTER_PATTERN)
            isSpace(char) -> switchTo(INITIAL)
            char == '-' && at(start + 1) == '>' -> emit(Pp3Types.ACTION_ARROW, start + 2, DECLARATION_ACTIONS)
            else -> emit(Pp3Types.PATTERN, skipWord(start))
        }
    }

    private fun readDeclarationActions(): Boolean {
        val start = tokenStart
        val char = buffer[start]

        return when {
            isHorizontalSpace(char) -> readDeclarationSpace(DECLARATION_ACTIONS)
            isSpace(char) -> switchTo(INITIAL)
            char == '(' -> emit(Pp3Types.ACTION_LPAREN, start + 1)
            char == ')' -> emit(Pp3Types.ACTION_RPAREN, start + 1)
            char == ',' -> emit(Pp3Types.ACTION_COMMA, start + 1)
            isIdentifierStart(char) -> {
                val end = skipIdentifier(start)
                val isCall = at(skipHorizontalSpaces(end)) == '('

                emit(if (isCall) Pp3Types.ACTION_NAME else Pp3Types.ACTION_ARGUMENT, end)
            }
            else -> switchTo(DECLARATION_AFTER_PATTERN)
        }
    }

    private fun readDeclarationComment(): Boolean {
        if (buffer[tokenStart] == '/' && at(tokenStart + 1) == '/') {
            return emit(Pp3Types.LINE_COMMENT, skipLine(tokenStart), DECLARATION_AFTER_PATTERN)
        }

        return switchTo(DECLARATION_AFTER_PATTERN)
    }

    /**
     * A comment of a declaration is the one written apart from what it
     * follows, so it is looked for behind the space only.
     */
    private fun readDeclarationSpace(next: Int): Boolean {
        val end = skipHorizontalSpaces(tokenStart)
        val isComment = at(end) == '/' && at(end + 1) == '/'

        return emit(TokenType.WHITE_SPACE, end, if (isComment) DECLARATION_COMMENT else next)
    }

    private fun isActionAt(offset: Int): Boolean {
        if (at(offset) != '-' || at(offset + 1) != '>') {
            return false
        }

        val name = skipHorizontalSpaces(offset + 2)

        if (!isIdentifierStart(at(name))) {
            return false
        }

        return at(skipHorizontalSpaces(skipIdentifier(name))) == '('
    }

    // -------------------------------------------------------------------------
    //  Characters
    // -------------------------------------------------------------------------

    private fun at(offset: Int): Char = if (offset < bufferEnd) buffer[offset] else END

    private fun indexOf(needle: String, from: Int): Int {
        var offset = from

        while (offset + needle.length <= bufferEnd) {
            if (buffer.startsWith(needle, offset)) {
                return offset
            }

            ++offset
        }

        return -1
    }

    private inline fun skipWhile(from: Int, predicate: (Char) -> Boolean): Int {
        var offset = from

        while (offset < bufferEnd && predicate(buffer[offset])) {
            ++offset
        }

        return offset
    }

    private fun skipSpaces(from: Int): Int = skipWhile(from, ::isSpace)

    private fun skipHorizontalSpaces(from: Int): Int = skipWhile(from, ::isHorizontalSpace)

    private fun skipIdentifier(from: Int): Int = skipWhile(from, ::isIdentifierPart)

    private fun skipDigits(from: Int): Int = skipWhile(from, ::isDigit)

    private fun skipWord(from: Int): Int = skipWhile(from) { !isSpace(it) }

    private fun skipLine(from: Int): Int = skipWhile(from) { !isNewline(it) }

    companion object {
        const val INITIAL = 0
        private const val AFTER_ARROW = 1
        private const val PRAGMA_NAME = 2
        private const val PRAGMA_VALUE = 3
        private const val INCLUDE_PATH = 4
        private const val LEXER_NAME = 5
        private const val DECLARATION_HEAD = 6
        private const val DECLARATION_STATE_COLON = 7
        private const val DECLARATION_AFTER_NAME = 8
        private const val DECLARATION_BODY = 9
        private const val DECLARATION_AFTER_PATTERN = 10
        private const val DECLARATION_ACTIONS = 11
        private const val DECLARATION_COMMENT = 12

        private const val END = '\u0000'

        private val PUNCTUATION: Map<Char, IElementType> = mapOf(
            ';' to Pp3Types.SEMICOLON,
            '|' to Pp3Types.OR,
            '(' to Pp3Types.LPAREN,
            ')' to Pp3Types.RPAREN,
            '<' to Pp3Types.LT,
            '>' to Pp3Types.GT,
            '{' to Pp3Types.LBRACE,
            '}' to Pp3Types.RBRACE,
            ',' to Pp3Types.COMMA,
            '?' to Pp3Types.QUESTION,
            '+' to Pp3Types.PLUS,
            '*' to Pp3Types.ASTERISK,
            '#' to Pp3Types.HASH,
            '&' to Pp3Types.AMPERSAND,
            '!' to Pp3Types.EXCLAMATION,
            '~' to Pp3Types.TILDE,
        )

        fun isNewline(char: Char): Boolean = char == '\n' || char == '\r'

        fun isHorizontalSpace(char: Char): Boolean = char == ' ' || char == '\t'

        fun isSpace(char: Char): Boolean = isHorizontalSpace(char) || isNewline(char)
            || char == '\u000B' || char == '\u000C'

        fun isDigit(char: Char): Boolean = char in '0'..'9'

        fun isIdentifierStart(char: Char): Boolean = char in 'a'..'z' || char in 'A'..'Z' || char == '_'

        fun isIdentifierPart(char: Char): Boolean = isIdentifierStart(char) || isDigit(char)
    }
}
