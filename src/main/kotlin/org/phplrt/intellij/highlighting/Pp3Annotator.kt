package org.phplrt.intellij.highlighting

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import org.phplrt.intellij.psi.Pp3AnnotationCall
import org.phplrt.intellij.psi.Pp3FragmentDeclaration
import org.phplrt.intellij.psi.Pp3Patterns
import org.phplrt.intellij.psi.Pp3RuleDeclaration
import org.phplrt.intellij.psi.Pp3RuleReference
import org.phplrt.intellij.psi.Pp3TokenReference
import org.phplrt.intellij.psi.Pp3Types

/**
 * Colors what a token alone does not tell: whose name it is, and what an
 * expression or a message is written of.
 */
class Pp3Annotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        when (element.node.elementType) {
            Pp3Types.DECL_NAME -> {
                if (element.parent is Pp3FragmentDeclaration) {
                    highlight(holder, element.textRange, Pp3Colors.FRAGMENT)
                }
            }
            Pp3Types.IDENTIFIER -> when (element.parent) {
                is Pp3RuleDeclaration -> highlight(holder, element.textRange, Pp3Colors.RULE_DECLARATION)
                is Pp3RuleReference -> highlight(holder, element.textRange, Pp3Colors.RULE_REFERENCE)
                is Pp3TokenReference -> highlight(holder, element.textRange, Pp3Colors.TOKEN_REFERENCE)
            }
            Pp3Types.PATTERN, Pp3Types.REGEX -> annotatePattern(element, holder)
            Pp3Types.STRING -> {
                if (element.parent is Pp3AnnotationCall) {
                    highlightAll(holder, element, Pp3Patterns.findPlaceholders(element.text), Pp3Colors.PLACEHOLDER)
                }
            }
        }
    }

    private fun annotatePattern(element: PsiElement, holder: AnnotationHolder) {
        val text = element.text

        highlightAll(holder, element, Pp3Patterns.findEscapes(text), Pp3Colors.PATTERN_ESCAPE)
        highlightAll(holder, element, Pp3Patterns.findFragmentReferences(text), Pp3Colors.FRAGMENT)
    }

    private fun highlightAll(
        holder: AnnotationHolder,
        element: PsiElement,
        ranges: List<TextRange>,
        key: TextAttributesKey,
    ) {
        val offset = element.textRange.startOffset

        for (range in ranges) {
            highlight(holder, range.shiftRight(offset), key)
        }
    }

    private fun highlight(holder: AnnotationHolder, range: TextRange, key: TextAttributesKey) {
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
            .range(range)
            .textAttributes(key)
            .create()
    }
}
