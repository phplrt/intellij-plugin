package org.phplrt.intellij

import com.intellij.psi.TokenType
import org.junit.Assert.assertEquals
import org.junit.Test
import org.phplrt.intellij.lexer.Pp3Lexer

class Pp3LexerTest {
    private fun lex(text: String): List<String> {
        val lexer = Pp3Lexer()
        val result = mutableListOf<String>()

        lexer.start(text, 0, text.length, Pp3Lexer.INITIAL)

        while (lexer.tokenType != null) {
            if (lexer.tokenType !== TokenType.WHITE_SPACE) {
                result += "${lexer.tokenType}:${text.substring(lexer.tokenStart, lexer.tokenEnd)}"
            }

            lexer.advance()
        }

        return result
    }

    @Test
    fun tokenWithStateAndActions() {
        assertEquals(
            listOf(
                "%token:%token",
                "STATE_NAME:string",
                "STATE_COLON::",
                "DECL_NAME:T_QUOTE",
                "PATTERN:\"",
                "ACTION_ARROW:->",
                "ACTION_NAME:state",
                "ACTION_LPAREN:(",
                "ACTION_ARGUMENT:string",
                "ACTION_RPAREN:)",
                "ACTION_COMMA:,",
                "ACTION_NAME:exit",
                "ACTION_LPAREN:(",
                "ACTION_RPAREN:)",
            ),
            lex("%token string:T_QUOTE \"  -> state(string), exit()"),
        )
    }

    @Test
    fun patternStartingWithSlashesIsNotComment() {
        assertEquals(
            listOf("%skip:%skip", "DECL_NAME:T_COMMENT", "PATTERN://[^\\r\\n]*+", "LINE_COMMENT:// note"),
            lex("%skip  T_COMMENT  //[^\\r\\n]*+  // note"),
        )
    }

    @Test
    fun patternStartingWithArrowIsNotAction() {
        assertEquals(
            listOf(
                "%token:%token", "DECL_NAME:T_PHP", "PATTERN:->\\s*+(?=\\{)",
                "ACTION_ARROW:->", "ACTION_NAME:state", "ACTION_LPAREN:(", "ACTION_ARGUMENT:php", "ACTION_RPAREN:)",
            ),
            lex("%token T_PHP  ->\\s*+(?=\\{) -> state(php)"),
        )
    }

    @Test
    fun patternWithColonIsNotState() {
        assertEquals(
            listOf("%token:%token", "DECL_NAME:T_DEFAULT", "PATTERN:default:"),
            lex("%token T_DEFAULT default:"),
        )
    }

    @Test
    fun sharedState() {
        assertEquals(
            listOf("%skip:%skip", "STATE_NAME:*", "STATE_COLON::", "DECL_NAME:T_WS", "PATTERN:\\s++"),
            lex("%skip *:T_WS \\s++"),
        )
    }

    @Test
    fun declarationEndsWithLine() {
        assertEquals(
            listOf("%token:%token", "DECL_NAME:T_A", "PATTERN:a", "IDENTIFIER:Rule", ":::", "<:<", "IDENTIFIER:T_A", ">:>", ";:;"),
            lex("%token T_A a\nRule : <T_A> ;"),
        )
    }

    @Test
    fun directives() {
        assertEquals(
            listOf(
                "%pragma:%pragma", "PRAGMA_NAME:lexer.pcre.flag", "PRAGMA_VALUE:i", "LINE_COMMENT:// x",
                "%include:%include", "INCLUDE_PATH:grammar/lexemes",
                "%lexer:%lexer", "STATE_NAME:php", "->:->", "PHP_CODE:{ new \\App\\Lexer() }",
            ),
            lex("%pragma lexer.pcre.flag i // x\n%include grammar/lexemes\n%lexer php -> { new \\App\\Lexer() }"),
        )
    }

    @Test
    fun reducerBracesAreCountedTheWayPhpReadsThem() {
        val code = "{ \$a = '}'; /* } */ // }\n \$b = \"{\$a}\"; if (\$a) { return <<<EOT\n }\n EOT; } }"

        assertEquals(
            listOf("IDENTIFIER:Rule", "->:->", "PHP_CODE:$code", ":::", "IDENTIFIER:A", "(:(", "):)"),
            lex("Rule -> $code : A()"),
        )
    }

    @Test
    fun statements() {
        assertEquals(
            listOf(
                "#:#", "IDENTIFIER:Rule", "ANNOTATION:@error", "(:(", "STRING:\"a \\\" b\"", "):)", ":::",
                ":::::", "IDENTIFIER:T_A", ":::::", "~:~", "STRING:\"+\"", "REGEX:/a\\/b|c/",
                "!:!", "IDENTIFIER:\\App\\Name", "(:(", "):)", "{:{", "INT:2", ",:,", "INT:5", "}:}", ";:;",
            ),
            lex("#Rule @error(\"a \\\" b\") : ::T_A:: ~ \"+\" /a\\/b|c/ !\\App\\Name(){2,5} ;"),
        )
    }

    @Test
    fun comments() {
        assertEquals(
            listOf("DOC_COMMENT:/** doc */", "BLOCK_COMMENT:/* block */", "BLOCK_COMMENT:/**/", "LINE_COMMENT:// line"),
            lex("/** doc */ /* block */ /**/ // line"),
        )
        // The comment not closed yet is the one being written
        assertEquals(listOf("DOC_COMMENT:/**"), lex("/**"))
        assertEquals(listOf("DOC_COMMENT:/**\nRule"), lex("/**\nRule"))
    }

    @Test
    fun readingRestartsAtAnyToken() {
        val text = "%token a:T_A \\d++ -> state(b), channel(c) // x\n%pragma root R\nR -> { return 1; } : <T_A>{2} ;"
        val expected = mutableListOf<Triple<Int, Int, String>>()
        val lexer = Pp3Lexer()

        lexer.start(text, 0, text.length, Pp3Lexer.INITIAL)

        while (lexer.tokenType != null) {
            expected += Triple(lexer.tokenStart, lexer.state, lexer.tokenType.toString())
            lexer.advance()
        }

        for ((index, token) in expected.withIndex()) {
            val (offset, state) = token
            val actual = mutableListOf<Triple<Int, Int, String>>()

            lexer.start(text, offset, text.length, state)

            while (lexer.tokenType != null) {
                actual += Triple(lexer.tokenStart, lexer.state, lexer.tokenType.toString())
                lexer.advance()
            }

            assertEquals(expected.subList(index, expected.size), actual)
        }
    }
}
