package org.phplrt.intellij.psi

import com.intellij.openapi.project.DumbService
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import com.intellij.psi.SyntaxTraverser
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import org.phplrt.intellij.Pp3FileType

/**
 * Everything declared by the files a grammar is written of.
 *
 * A file sees what it includes, and what is declared by the grammars it is
 * included into: a part of a grammar refers to the tokens and to the rules of
 * its siblings all the time.
 */
class Pp3Grammar private constructor(val files: List<Pp3File>) {
    val tokens: List<Pp3TokenDeclaration> by lazy { files.flatMap { it.declarations<Pp3TokenDeclaration>() } }

    val fragments: List<Pp3FragmentDeclaration> by lazy { files.flatMap { it.declarations<Pp3FragmentDeclaration>() } }

    val rules: List<Pp3RuleDeclaration> by lazy { files.flatMap { it.declarations<Pp3RuleDeclaration>() } }

    val lexers: List<Pp3LexerDeclaration> by lazy { files.flatMap { it.declarations<Pp3LexerDeclaration>() } }

    /**
     * The names of the states, apart from the initial one.
     */
    val states: Set<String> by lazy {
        val result = linkedSetOf<String>()

        lexers.mapNotNullTo(result) { it.name }
        tokens.mapNotNullTo(result) { token -> token.state?.takeUnless { it == SHARED_STATE } }

        result
    }

    /**
     * The names of the channels the tokens are emitted to.
     */
    val channels: Set<String> by lazy {
        val result = linkedSetOf<String>()

        for (token in tokens) {
            for (action in token.actions) {
                if (action.actionName == Pp3TokenAction.CHANNEL) {
                    action.argument?.text?.let(result::add)
                }
            }
        }

        result
    }

    /**
     * The names of the rules something refers to: another rule, or the
     * setting of the root. The compiler starts at the rule declared first
     * unless the grammar names another one, so that one is referred to as
     * well.
     *
     * Note: A rule referring to itself alone is not used by that.
     */
    val usedRules: Set<String> by lazy {
        val result = hashSetOf<String>()
        var hasRoot = false

        for (file in files) {
            for (reference in SyntaxTraverser.psiTraverser(file).filter(Pp3RuleReference::class.java)) {
                val name = reference.identifier?.text ?: continue
                val owner = PsiTreeUtil.getParentOfType(reference, Pp3RuleDeclaration::class.java)

                if (owner?.name != name) {
                    result += name
                }
            }

            for (pragma in file.declarations<Pp3PragmaDeclaration>()) {
                if (pragma.settingName == Pp3PragmaDeclaration.ROOT) {
                    hasRoot = true
                    pragma.value?.text?.let(result::add)
                }
            }
        }

        if (!hasRoot) {
            for (root in findReadFirst()) {
                findFirstRule(root, hashSetOf())?.name?.let(result::add)
            }
        }

        result
    }

    /**
     * @return the files of the grammar no other file of it includes: the ones
     *         the code loading the grammar reads first
     */
    private fun findReadFirst(): List<Pp3File> {
        val result = files.filter { file -> files.none { file in it.includedFiles } }

        // Note: The files including each other are read starting at any one.
        return result.ifEmpty { files.take(1) }
    }

    /**
     * A file is read in the order it is written in, and the files it includes
     * are read where they are included.
     */
    private fun findFirstRule(file: Pp3File, visited: MutableSet<Pp3File>): Pp3RuleDeclaration? {
        if (!visited.add(file)) {
            return null
        }

        for (child in file.children) {
            when (child) {
                is Pp3RuleDeclaration -> return child
                is Pp3IncludeDeclaration -> {
                    child.resolveFile()?.let { findFirstRule(it, visited) }?.let { return it }
                }
            }
        }

        return null
    }

    companion object {
        const val SHARED_STATE = "*"

        fun of(file: Pp3File): Pp3Grammar {
            val original = file.originalFile as? Pp3File ?: file

            return CachedValuesManager.getCachedValue(original) {
                CachedValueProvider.Result.create(
                    Pp3Grammar(findFiles(original)),
                    PsiModificationTracker.MODIFICATION_COUNT,
                    VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
                )
            }
        }

        private fun findFiles(file: Pp3File): List<Pp3File> {
            val result = linkedSetOf<Pp3File>()

            for (root in findRoots(file)) {
                collect(root, result)
            }

            return result.toList()
        }

        /**
         * @return the file itself, followed by every file of the project it is
         *         included into, whether directly or not
         */
        private fun findRoots(file: Pp3File): Set<Pp3File> {
            val roots = linkedSetOf(file)
            val project = file.project

            // The files of the project are found by an index, which is not
            // there to ask while it is being built
            if (DumbService.isDumb(project)) {
                return roots
            }

            val manager = PsiManager.getInstance(project)

            val includes = FileTypeIndex.getFiles(Pp3FileType.INSTANCE, GlobalSearchScope.projectScope(project))
                .mapNotNull { manager.findFile(it) as? Pp3File }
                .associateWith { it.includedFiles }

            do {
                val isChanged = includes.any { (candidate, included) ->
                    candidate !in roots && included.any { it in roots } && roots.add(candidate)
                }
            } while (isChanged)

            return roots
        }

        private fun collect(file: Pp3File, result: MutableSet<Pp3File>) {
            if (!result.add(file)) {
                return
            }

            for (included in file.includedFiles) {
                collect(included, result)
            }
        }
    }
}
