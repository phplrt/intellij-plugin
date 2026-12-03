package org.phplrt.intellij.lexer

/**
 * Finds where a block of PHP code ends.
 *
 * The braces are counted the way PHP reads them, so a brace written inside a
 * string or a comment is not mistaken for the end of the block.
 */
internal object PhpBlock {
    /**
     * @param start the offset of the brace opening the block
     *
     * @return the offset past the brace closing the block, or [end] when the
     *         block is never closed
     */
    fun findEnd(text: CharSequence, start: Int, end: Int): Int {
        var depth = 0
        var offset = start

        while (offset < end) {
            val char = text[offset]
            val next = if (offset + 1 < end) text[offset + 1] else '\u0000'

            when {
                char == '{' -> {
                    ++depth
                    ++offset
                }
                char == '}' -> {
                    ++offset

                    if (--depth == 0) {
                        return offset
                    }
                }
                char == '\'' || char == '"' || char == '`' -> offset = skipQuoted(text, offset, end)
                char == '/' && next == '/' -> offset = skipLine(text, offset, end)
                // Note: A "#[" opens an attribute rather than a comment.
                char == '#' && next != '[' -> offset = skipLine(text, offset, end)
                char == '/' && next == '*' -> offset = skipBlockComment(text, offset, end)
                char == '<' && text.startsWith("<<<", offset) -> offset = skipHeredoc(text, offset, end)
                else -> ++offset
            }
        }

        return end
    }

    private fun skipQuoted(text: CharSequence, start: Int, end: Int): Int {
        val quote = text[start]
        var offset = start + 1

        while (offset < end) {
            when (text[offset]) {
                '\\' -> offset += 2
                quote -> return offset + 1
                else -> ++offset
            }
        }

        return end
    }

    private fun skipLine(text: CharSequence, start: Int, end: Int): Int {
        var offset = start

        while (offset < end && text[offset] != '\n' && text[offset] != '\r') {
            ++offset
        }

        return offset
    }

    private fun skipBlockComment(text: CharSequence, start: Int, end: Int): Int {
        var offset = start + 2

        while (offset + 1 < end) {
            if (text[offset] == '*' && text[offset + 1] == '/') {
                return offset + 2
            }

            ++offset
        }

        return end
    }

    private fun skipHeredoc(text: CharSequence, start: Int, end: Int): Int {
        var offset = start + 3

        while (offset < end && Pp3Lexer.isHorizontalSpace(text[offset])) {
            ++offset
        }

        if (offset < end && (text[offset] == '\'' || text[offset] == '"')) {
            ++offset
        }

        val labelStart = offset

        while (offset < end && Pp3Lexer.isIdentifierPart(text[offset])) {
            ++offset
        }

        // Anything but a label makes it a pair of shifts
        if (offset == labelStart) {
            return start + 3
        }

        val label = text.subSequence(labelStart, offset)

        // The closing label is the first thing of a line of its own
        while (offset < end) {
            offset = skipLine(text, offset, end)

            while (offset < end && Pp3Lexer.isSpace(text[offset])) {
                ++offset
            }

            val labelEnd = offset + label.length

            if (labelEnd <= end
                && text.startsWith(label, offset)
                && (labelEnd == end || !Pp3Lexer.isIdentifierPart(text[labelEnd]))
            ) {
                return labelEnd
            }
        }

        return end
    }
}
