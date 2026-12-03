package org.phplrt.intellij.php

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementDecorator
import com.intellij.codeInsight.lookup.LookupElementPresentation
import com.intellij.codeInsight.lookup.LookupElementRenderer
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.psi.PsiElement
import com.jetbrains.php.lang.psi.elements.Variable
import org.phplrt.intellij.Pp3Icons
import org.phplrt.intellij.highlighting.Pp3Colors
import org.phplrt.intellij.psi.Pp3PhpCode

/**
 * What a reducer is given by the compiler: the variables that are there with
 * nothing in the grammar declaring them.
 */
internal object Pp3ReducerVariables {
    class Variable(val type: String, val description: String)

    val ALL: Map<String, Variable> = linkedMapOf(
        "ctx" to Variable("\\Phplrt\\Parser\\Context", "the context of the rule"),
        "children" to Variable("mixed", "what the rule matched"),
        "offset" to Variable("int", "where the rule starts, in bytes"),
        "begin" to Variable("int", "where the rule starts, in bytes"),
        "length" to Variable("int", "how many bytes the rule covers"),
        "end" to Variable("int", "where the rule ends, in bytes"),
        "source" to Variable("\\Phplrt\\Contracts\\Source\\ReadableInterface", "the source being parsed"),
        "content" to Variable("string", "the whole content of the source"),
        "rule" to Variable("int|string", "the id of the rule being reduced"),
    )

    /**
     * The parameters of the method a reducer is wrapped into.
     */
    val PARAMETERS: String = ALL.entries.joinToString(", ") { (name, variable) -> "${variable.type} \$$name" }

    /**
     * @return whether the element is a part of the code of a reducer, which
     *         is where the variables are
     */
    fun isInReducer(element: PsiElement): Boolean {
        val host = InjectedLanguageManager.getInstance(element.project).getInjectionHost(element)

        return host is Pp3PhpCode && !host.isExpression
    }
}

/**
 * Paints the variables a reducer is given apart from the ones it declares.
 */
class Pp3ReducerVariableAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element !is Variable || element.name !in Pp3ReducerVariables.ALL) {
            return
        }

        if (!Pp3ReducerVariables.isInReducer(element)) {
            return
        }

        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
            .range(element.textRange)
            .textAttributes(Pp3Colors.REDUCER_VARIABLE)
            .create()
    }
}

/**
 * Tells the variables a reducer is given apart in the list of a completion,
 * and says what each of them is.
 */
class Pp3ReducerVariableCompletionContributor : CompletionContributor() {
    override fun fillCompletionVariants(parameters: CompletionParameters, result: CompletionResultSet) {
        if (!Pp3ReducerVariables.isInReducer(parameters.position)) {
            return
        }

        result.runRemainingContributors(parameters) { completion ->
            val element = completion.lookupElement
            val variable = Pp3ReducerVariables.ALL[element.lookupString.removePrefix("$")]

            // Note: A method or a class may be called the same, so it is the
            //       one declared by the wrapper of the reducer that is looked for.
            val declaration = element.psiElement

            if (variable == null || declaration == null || Pp3ReducerWrapper.findHost(declaration) == null) {
                result.passResult(completion)
            } else {
                result.passResult(completion.withLookupElement(ReducerVariableLookupElement(element, variable)))
            }
        }
    }

    private class ReducerVariableLookupElement(
        delegate: LookupElement,
        private val variable: Pp3ReducerVariables.Variable,
    ) : LookupElementDecorator<LookupElement>(delegate) {
        override fun renderElement(presentation: LookupElementPresentation) {
            delegate.renderElement(presentation)

            decorate(presentation)
        }

        /**
         * Note: An item of the list is drawn twice, at once and then again
         *       with what takes time to find out, and the second time is
         *       what stays on the screen.
         */
        override fun getExpensiveRenderer(): LookupElementRenderer<out LookupElement>? {
            @Suppress("UNCHECKED_CAST")
            val renderer = delegate.expensiveRenderer as LookupElementRenderer<LookupElement>? ?: return null

            return object : LookupElementRenderer<ReducerVariableLookupElement>() {
                override fun renderElement(
                    element: ReducerVariableLookupElement,
                    presentation: LookupElementPresentation,
                ) {
                    renderer.renderElement(element.delegate, presentation)

                    element.decorate(presentation)
                }
            }
        }

        private fun decorate(presentation: LookupElementPresentation) {
            presentation.icon = Pp3Icons.REDUCER_VARIABLE
            presentation.setTailText("  " + variable.description, true)
        }
    }
}
