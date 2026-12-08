package org.phplrt.intellij.inspections

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import org.phplrt.intellij.psi.Pp3File
import org.phplrt.intellij.psi.Pp3Grammar
import org.phplrt.intellij.psi.Pp3RuleDeclaration

/**
 * Grays out a rule nothing refers to, unless it is kept: `#Rule`.
 *
 * Note: The files of a project are found by an index, so the grammar is not
 *       known in full while the index is built. The inspection is not run
 *       then, rather than calling every rule of another file unused.
 */
class Pp3UnusedRuleInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        val file = holder.file as? Pp3File ?: return PsiElementVisitor.EMPTY_VISITOR

        return object : PsiElementVisitor() {
            override fun visitElement(element: PsiElement) {
                if (element !is Pp3RuleDeclaration || element.isKept) {
                    return
                }

                val identifier = element.nameIdentifier ?: return
                val name = element.name ?: return

                if (name in Pp3Grammar.of(file).usedRules) {
                    return
                }

                holder.registerProblem(
                    identifier,
                    "Rule '$name' is never used",
                    ProblemHighlightType.LIKE_UNUSED_SYMBOL,
                )
            }
        }
    }
}
