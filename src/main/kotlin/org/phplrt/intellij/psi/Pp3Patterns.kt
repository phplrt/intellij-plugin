package org.phplrt.intellij.psi

import com.intellij.openapi.util.TextRange

/**
 * What is looked for inside the text of a token.
 */
object Pp3Patterns {
    private val FRAGMENT_REFERENCE = Regex("""\(\?&([a-zA-Z_][a-zA-Z0-9_]*)\)""")

    private val ESCAPE = Regex("""\\.""")

    private val PLACEHOLDER = Regex("""\{\{|\{([a-zA-Z_]+)}""")

    /**
     * What a message of `@error` may ask about.
     */
    val PLACEHOLDERS: Map<String, String> = linkedMapOf(
        "token" to "the token the reading broke on, described in full",
        "name" to "the name of that token",
        "value" to "the text that token is read from",
        "offset" to "the offset in bytes the reading broke at",
        "line" to "the source line the reading broke on",
        "column" to "the column within that line",
        "expected" to "the expected tokens, shortened",
        "expected_list" to "the expected tokens, in full",
    )

    /**
     * @return the ranges of the names written as `(?&NAME)`
     */
    fun findFragmentReferences(pattern: CharSequence): List<TextRange> =
        FRAGMENT_REFERENCE.findAll(pattern)
            .mapNotNull { it.groups[1]?.range }
            .map { TextRange(it.first, it.last + 1) }
            .toList()

    /**
     * @return the ranges of the escaped characters, like `\d` and `\(`
     */
    fun findEscapes(pattern: CharSequence): List<TextRange> =
        ESCAPE.findAll(pattern)
            .map { TextRange(it.range.first, it.range.last + 1) }
            .toList()

    /**
     * @return the ranges of the known placeholders, braces included
     */
    fun findPlaceholders(message: CharSequence): List<TextRange> =
        PLACEHOLDER.findAll(message)
            .filter { it.groups[1]?.value in PLACEHOLDERS }
            .map { TextRange(it.range.first, it.range.last + 1) }
            .toList()
}
