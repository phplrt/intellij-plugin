package org.phplrt.intellij.php

import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.util.Condition
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReference
import com.intellij.psi.util.PsiTreeUtil
import com.jetbrains.php.lang.psi.elements.PhpClass
import org.phplrt.intellij.psi.Pp3NamedDeclaration
import org.phplrt.intellij.psi.Pp3PhpCode

/**
 * What a reducer is given - `$children`, `$ctx` and the others - and the
 * class it is a method of are declared by the code its block is wrapped into,
 * which is written nowhere in the grammar. There is nothing of such a
 * declaration to show or to change.
 */
internal object Pp3ReducerWrapper {
    /**
     * @return the block the element is written in, when the element itself is
     *         a part of the code wrapping it
     */
    fun findHost(element: PsiElement): Pp3PhpCode? {
        val file = element.containingFile ?: return null
        val manager = InjectedLanguageManager.getInstance(element.project)
        val host = manager.getInjectionHost(file) as? Pp3PhpCode ?: return null
        val range = element.textRange ?: return null

        // Note: The class covers the whole of the code, though it is the
        //       wrapper that declares it.
        val isClass = element is PhpClass && element.name == Pp3PhpInjector.REDUCER_CLASS

        if (!isClass && manager.intersectWithAllEditableFragments(file, range).isNotEmpty()) {
            return null
        }

        return host
    }

    fun resolve(reference: PsiReference): List<PsiElement> {
        if (reference is PsiPolyVariantReference) {
            return reference.multiResolve(false).mapNotNull { it.element }
        }

        return listOfNotNull(reference.resolve())
    }
}

/**
 * Leads from what the wrapper of a reducer declares to where it comes from:
 * from `$this`, `self` and `static` to the parsers of the project, and from a
 * variable the reducer is given to the rule the reducer belongs to.
 */
class Pp3ReducerGotoDeclarationHandler : GotoDeclarationHandler {
    override fun getGotoDeclarationTargets(element: PsiElement?, offset: Int, editor: Editor?): Array<PsiElement>? {
        var current = element ?: return null

        // The block is the only place the wrapper is referred to from
        if (InjectedLanguageManager.getInstance(current.project).getInjectionHost(current) !is Pp3PhpCode) {
            return null
        }

        // Note: A reference belongs to the element the name is a part of, so
        //       it is looked for a few steps up.
        repeat(REFERENCE_DEPTH) {
            for (reference in current.references) {
                for (target in Pp3ReducerWrapper.resolve(reference)) {
                    val host = Pp3ReducerWrapper.findHost(target) ?: continue

                    return findTargets(target, host)
                }
            }

            current = current.parent ?: return null
        }

        return null
    }

    private fun findTargets(declared: PsiElement, host: Pp3PhpCode): Array<PsiElement> {
        if (declared is PhpClass) {
            val parsers = Pp3ParserClasses.find(host.containingFile)

            if (parsers.isNotEmpty()) {
                return parsers.toTypedArray()
            }
        }

        val owner = PsiTreeUtil.getParentOfType(host, Pp3NamedDeclaration::class.java)

        return arrayOf(owner?.nameIdentifier ?: host)
    }

    private companion object {
        const val REFERENCE_DEPTH = 3
    }
}

/**
 * What the wrapper of a reducer declares is named by the compiler, so it is
 * not to be renamed.
 */
class Pp3ReducerRenameVeto : Condition<PsiElement> {
    override fun value(element: PsiElement): Boolean = Pp3ReducerWrapper.findHost(element) != null
}
