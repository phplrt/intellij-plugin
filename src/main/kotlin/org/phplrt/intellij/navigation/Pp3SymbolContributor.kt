package org.phplrt.intellij.navigation

import com.intellij.navigation.ChooseByNameContributorEx
import com.intellij.navigation.NavigationItem
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.Processor
import com.intellij.util.indexing.FindSymbolParameters
import com.intellij.util.indexing.IdFilter
import org.phplrt.intellij.Pp3FileType
import org.phplrt.intellij.psi.Pp3File
import org.phplrt.intellij.psi.Pp3NamedDeclaration

/**
 * Finds the tokens, the fragments, the rules and the lexers of every grammar
 * by name: `Navigate | Symbol`.
 *
 * Note: The grammars of a project are few and small, so the declarations are
 *       read off the files themselves rather than off an index of their own.
 */
class Pp3SymbolContributor : ChooseByNameContributorEx {
    override fun processNames(processor: Processor<in String>, scope: GlobalSearchScope, filter: IdFilter?) {
        processDeclarations(scope) { declaration ->
            declaration.name?.let(processor::process) ?: true
        }
    }

    override fun processElementsWithName(
        name: String,
        processor: Processor<in NavigationItem>,
        parameters: FindSymbolParameters,
    ) {
        processDeclarations(parameters.searchScope) { declaration ->
            declaration.name != name || processor.process(declaration)
        }
    }

    /**
     * @param processor tells whether to go on
     */
    private fun processDeclarations(scope: GlobalSearchScope, processor: (Pp3NamedDeclaration) -> Boolean) {
        val project = scope.project ?: return
        val manager = PsiManager.getInstance(project)

        FileTypeIndex.processFiles(Pp3FileType.INSTANCE, { virtualFile ->
            val file = manager.findFile(virtualFile) as? Pp3File

            file == null || file.namedDeclarations.all(processor)
        }, scope)
    }
}
