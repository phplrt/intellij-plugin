package org.phplrt.intellij.completion

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.completion.InsertHandler
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.icons.AllIcons
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phplrt.intellij.Pp3FileType
import org.phplrt.intellij.Pp3Icons
import org.phplrt.intellij.psi.Pp3AnnotationCall
import org.phplrt.intellij.psi.Pp3File
import org.phplrt.intellij.psi.Pp3Grammar
import org.phplrt.intellij.psi.Pp3Patterns
import org.phplrt.intellij.psi.Pp3PragmaDeclaration
import org.phplrt.intellij.psi.Pp3RuleDeclaration
import org.phplrt.intellij.psi.Pp3RuleReference
import org.phplrt.intellij.psi.Pp3TokenAction
import org.phplrt.intellij.psi.Pp3TokenReference
import org.phplrt.intellij.psi.Pp3Types

class Pp3CompletionContributor : CompletionContributor() {
    override fun fillCompletionVariants(parameters: CompletionParameters, result: CompletionResultSet) {
        if (parameters.completionType != CompletionType.BASIC) {
            return
        }

        val file = parameters.originalFile as? Pp3File ?: return
        val position = parameters.position
        val parent = position.parent

        // What has been typed of the token the caret stands in: a name here is
        // written of more than the characters of an identifier
        val typed = position.text.take((parameters.offset - position.textRange.startOffset).coerceAtLeast(0))
        val grammar = Pp3Grammar.of(file)

        when (position.node.elementType) {
            Pp3Types.DIRECTIVE -> addDirectives(result.withPrefixMatcher(typed))
            Pp3Types.PRAGMA_NAME -> addSettings(result.withPrefixMatcher(typed))
            Pp3Types.PRAGMA_VALUE -> addSettingValues(parent, grammar, result.withPrefixMatcher(typed))
            Pp3Types.INCLUDE_PATH -> addIncludes(file, result.withPrefixMatcher(typed))
            Pp3Types.ACTION_NAME, Pp3Types.ACTION_ARGUMENT -> addActions(position, grammar, result.withPrefixMatcher(typed))
            Pp3Types.ANNOTATION -> addAnnotations(result.withPrefixMatcher(typed))
            Pp3Types.PATTERN -> FRAGMENT_PREFIX.find(typed)?.let {
                addFragments(grammar, result.withPrefixMatcher(it.groupValues[1]))
            }
            Pp3Types.STRING -> PLACEHOLDER_PREFIX.find(typed)?.takeIf { parent is Pp3AnnotationCall }?.let {
                addPlaceholders(result.withPrefixMatcher(it.groupValues[1]))
            }
            Pp3Types.IDENTIFIER -> when (parent) {
                is Pp3TokenReference -> addTokens(parent, grammar, result.withPrefixMatcher(typed))
                is Pp3RuleReference -> addRules(grammar, result.withPrefixMatcher(typed))
                // A name written where a declaration begins may be the
                // directive that is about to be typed, though it is the name
                // of a rule most of the time: nothing is offered unless asked
                is Pp3RuleDeclaration -> if (!parameters.isAutoPopup) {
                    addDirectives(result.withPrefixMatcher(typed))
                }
            }
        }
    }

    private fun addDirectives(result: CompletionResultSet) {
        for ((directive, description) in DIRECTIVES) {
            result.addElement(
                LookupElementBuilder.create(directive)
                    .withLookupString(directive.removePrefix("%"))
                    .withBoldness(true)
                    .withTypeText(description, true)
                    .withInsertHandler(SPACE),
            )
        }
    }

    private fun addSettings(result: CompletionResultSet) {
        for ((setting, description) in SETTINGS) {
            result.addElement(
                LookupElementBuilder.create(setting)
                    .withIcon(AllIcons.Nodes.Property)
                    .withTypeText(description, true)
                    .withInsertHandler(SPACE),
            )
        }
    }

    private fun addSettingValues(declaration: PsiElement?, grammar: Pp3Grammar, result: CompletionResultSet) {
        when ((declaration as? Pp3PragmaDeclaration)?.settingName) {
            Pp3PragmaDeclaration.ROOT -> addRules(grammar, result, hasParentheses = false)
            "lexer.pcre.flag", "lexer.pcre.disable" -> for ((modifier, letter) in PCRE_MODIFIERS) {
                result.addElement(
                    LookupElementBuilder.create(modifier)
                        .withLookupString(letter)
                        .withIcon(AllIcons.Nodes.Enum)
                        .withTypeText("/$letter", true),
                )
            }
        }
    }

    private fun addIncludes(file: Pp3File, result: CompletionResultSet) {
        val current = file.virtualFile ?: return
        val directory = current.parent ?: return
        val suffix = "." + Pp3FileType.EXTENSION

        // The grammars of the project are found by an index, which is not there
        // to ask while it is being built
        if (DumbService.isDumb(file.project)) {
            return
        }

        val scope = GlobalSearchScope.projectScope(file.project)

        for (candidate in FileTypeIndex.getFiles(Pp3FileType.INSTANCE, scope)) {
            if (candidate == current || !VfsUtilCore.isAncestor(directory, candidate, true)) {
                continue
            }

            val path = VfsUtilCore.getRelativePath(candidate, directory, '/') ?: continue

            result.addElement(
                LookupElementBuilder.create(path.removeSuffix(suffix))
                    .withIcon(Pp3Icons.FILE)
                    .withTypeText(candidate.name, true),
            )
        }
    }

    private fun addActions(position: PsiElement, grammar: Pp3Grammar, result: CompletionResultSet) {
        val previous = PsiTreeUtil.prevVisibleLeaf(position)

        // Past the parenthesis is the argument, anywhere else is the action
        if (previous?.node?.elementType !== Pp3Types.ACTION_LPAREN) {
            for ((action, description) in ACTIONS) {
                result.addElement(
                    LookupElementBuilder.create(action)
                        .withIcon(AllIcons.Nodes.Function)
                        .withTailText(if (action == Pp3TokenAction.EXIT) "()" else "(...)", true)
                        .withTypeText(description, true)
                        .withInsertHandler(if (action == Pp3TokenAction.EXIT) CALL else CALL_WITH_ARGUMENT),
                )
            }

            return
        }

        val names = when (PsiTreeUtil.prevVisibleLeaf(previous)?.text) {
            Pp3TokenAction.STATE -> grammar.states
            Pp3TokenAction.CHANNEL -> grammar.channels + HIDDEN_CHANNEL
            else -> emptySet()
        }

        for (name in names) {
            result.addElement(LookupElementBuilder.create(name).withIcon(AllIcons.Nodes.Tag))
        }
    }

    private fun addAnnotations(result: CompletionResultSet) {
        result.addElement(
            LookupElementBuilder.create("@error")
                .withIcon(AllIcons.Nodes.Annotationtype)
                .withTailText("(\"...\")", true)
                .withTypeText("the message of a failure", true)
                .withInsertHandler(MESSAGE),
        )
    }

    private fun addFragments(grammar: Pp3Grammar, result: CompletionResultSet) {
        for (fragment in grammar.fragments.distinctBy { it.name }) {
            val name = fragment.name ?: continue

            result.addElement(
                LookupElementBuilder.create(fragment, name)
                    .withIcon(AllIcons.Nodes.Variable)
                    .withTypeText(fragment.pattern, true)
                    .withInsertHandler(closing(")")),
            )
        }
    }

    private fun addPlaceholders(result: CompletionResultSet) {
        for ((placeholder, description) in Pp3Patterns.PLACEHOLDERS) {
            result.addElement(
                LookupElementBuilder.create(placeholder)
                    .withIcon(AllIcons.Nodes.Parameter)
                    .withTypeText(description, true)
                    .withInsertHandler(closing("}")),
            )
        }
    }

    private fun addTokens(reference: Pp3TokenReference, grammar: Pp3Grammar, result: CompletionResultSet) {
        val handler = closing(if (reference.isKept) ">" else "::")

        // A skipped token never leaves the lexer, so no rule refers to one
        for (token in grammar.tokens.filterNot { it.isSkipped }.distinctBy { it.name }) {
            val name = token.name ?: continue

            result.addElement(
                LookupElementBuilder.create(token, name)
                    .withIcon(AllIcons.Nodes.Constant)
                    .withTailText(token.state?.let { " ($it)" }, true)
                    .withTypeText(token.pattern, true)
                    .withInsertHandler(handler),
            )
        }
    }

    private fun addRules(grammar: Pp3Grammar, result: CompletionResultSet, hasParentheses: Boolean = true) {
        for (rule in grammar.rules.distinctBy { it.name }) {
            val name = rule.name ?: continue

            result.addElement(
                LookupElementBuilder.create(rule, name)
                    .withIcon(AllIcons.Nodes.Method)
                    .withTailText(if (hasParentheses) "()" else null, true)
                    .withTypeText(rule.containingFile?.name, true)
                    .withInsertHandler(if (hasParentheses) closing("()") else null),
            )
        }
    }

    private companion object {
        const val HIDDEN_CHANNEL = "Hidden"

        val FRAGMENT_PREFIX = Regex("""\(\?&([a-zA-Z0-9_]*)$""")

        val PLACEHOLDER_PREFIX = Regex("""(?<!\{)\{([a-zA-Z_]*)$""")

        val DIRECTIVES = linkedMapOf(
            "%token" to "a token to read",
            "%skip" to "a token to step over",
            "%fragment" to "a named piece of an expression",
            "%include" to "another grammar to read",
            "%pragma" to "a setting of the compilation",
            "%lexer" to "a lexer written by hand",
        )

        val ACTIONS = linkedMapOf(
            Pp3TokenAction.STATE to "hands the reading over to a state",
            Pp3TokenAction.CHANNEL to "emits the token to a channel",
            Pp3TokenAction.EXIT to "gives the control back",
        )

        val SETTINGS = linkedMapOf(
            "root" to "where parsing starts",
            "lexer.pcre.flag" to "compiles the lexer with a PCRE modifier",
            "lexer.pcre.disable" to "compiles the lexer without one",
            "lexer.pass" to "a lexer pass, normalizing",
            "lexer.check" to "a lexer pass, checking",
            "lexer.optimize" to "a lexer pass, optimizing",
            "lexer.complete" to "a lexer pass, checking after optimizing",
            "lexer.disable" to "drops a lexer pass",
            "parser.pass" to "a parser pass, normalizing",
            "parser.check" to "a parser pass, checking",
            "parser.optimize" to "a parser pass, optimizing",
            "parser.complete" to "a parser pass, checking after optimizing",
            "parser.disable" to "drops a parser pass",
        )

        val PCRE_MODIFIERS = linkedMapOf(
            "Caseless" to "i",
            "Multiline" to "m",
            "DotAll" to "s",
            "Extended" to "x",
            "Anchored" to "A",
            "DollarEndOnly" to "D",
            "Compiled" to "S",
            "Ungreedy" to "U",
            "Extra" to "X",
            "InfoJChanged" to "J",
            "Utf8" to "u",
            "NoAutoCapture" to "n",
            "ExtraCaselessRestrict" to "r",
        )

        /** Separates what has been completed from what is typed next. */
        val SPACE = InsertHandler<LookupElement> { context, _ ->
            val offset = context.tailOffset
            val text = context.document.charsSequence

            if (offset >= text.length || text[offset] != ' ') {
                context.document.insertString(offset, " ")
            }

            context.editor.caretModel.moveToOffset(offset + 1)
        }

        /** Writes the parentheses of a call and leaves the caret past them. */
        val CALL = closing("()")

        /** Writes the parentheses of a call and leaves the caret between them. */
        val CALL_WITH_ARGUMENT = InsertHandler<LookupElement> { context, _ ->
            val offset = context.tailOffset
            val text = context.document.charsSequence

            if (offset >= text.length || text[offset] != '(') {
                context.document.insertString(offset, "()")
            }

            context.editor.caretModel.moveToOffset(offset + 1)
        }

        /** Writes the message of an annotation and leaves the caret inside it. */
        val MESSAGE = InsertHandler<LookupElement> { context, _ ->
            val offset = context.tailOffset
            val text = context.document.charsSequence

            if (offset >= text.length || text[offset] != '(') {
                context.document.insertString(offset, "(\"\")")
                context.editor.caretModel.moveToOffset(offset + 2)
            } else {
                context.editor.caretModel.moveToOffset(offset + 1)
            }
        }

        /**
         * Writes what closes the completed name, unless it is there already,
         * and leaves the caret past it.
         */
        fun closing(tail: String) = InsertHandler<LookupElement> { context, _ ->
            val offset = context.tailOffset
            val text = context.document.charsSequence

            if (!text.startsWith(tail, offset)) {
                context.document.insertString(offset, tail)
            }

            context.editor.caretModel.moveToOffset(offset + tail.length)
        }
    }
}
