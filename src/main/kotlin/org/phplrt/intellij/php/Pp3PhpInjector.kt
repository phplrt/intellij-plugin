package org.phplrt.intellij.php

import com.intellij.lang.injection.MultiHostInjector
import com.intellij.lang.injection.MultiHostRegistrar
import com.intellij.psi.PsiElement
import com.jetbrains.php.lang.PhpLanguage
import org.phplrt.intellij.psi.Pp3PhpCode

/**
 * Makes the code of a reducer the PHP it is.
 *
 * The code is wrapped into what the compiler wraps it into: a method of the
 * parser, given what the rule has read.
 */
class Pp3PhpInjector : MultiHostInjector {
    override fun elementsToInjectIn(): List<Class<out PsiElement>> = listOf(Pp3PhpCode::class.java)

    override fun getLanguagesToInject(registrar: MultiHostRegistrar, context: PsiElement) {
        val host = context as? Pp3PhpCode ?: return
        val range = host.codeRange

        if (range.isEmpty) {
            return
        }

        val (prefix, suffix) = when {
            host.isExpression -> EXPRESSION
            else -> createReducer(Pp3ParserClasses.findNames(host.containingFile)) to REDUCER_END
        }

        registrar.startInjecting(PhpLanguage.INSTANCE)
            .addPlace(prefix, suffix, host, range)
            .doneInjecting()
    }

    companion object {
        /**
         * The name of the class a reducer is wrapped into.
         */
        const val REDUCER_CLASS = "__Pp3Reducer"

        /** The code of a `%lexer` is an expression evaluated to a lexer. */
        private val EXPRESSION = "<?php return " to ";"

        private const val REDUCER_END = "}}"

        private val REDUCER_METHOD = " { function __reduce(${Pp3ReducerVariables.PARAMETERS}) {"

        /**
         * A class has one parent, so the reducer is a method of the parser
         * closest to the grammar, and the others are mixed into it.
         */
        private fun createReducer(parsers: List<String>): String {
            val parent = parsers.firstOrNull()
                ?: return "<?php abstract class $REDUCER_CLASS implements ${Pp3ParserClasses.PARSER_INTERFACE}$REDUCER_METHOD"

            val mixins = parsers.drop(1).joinToString("") { " * @mixin $it\n" }

            return "<?php\n/**\n$mixins */\nabstract class $REDUCER_CLASS extends $parent$REDUCER_METHOD"
        }
    }
}
