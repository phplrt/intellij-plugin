package org.phplrt.intellij.php

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiModificationTracker
import com.jetbrains.php.PhpIndex
import com.jetbrains.php.lang.psi.elements.PhpClass

/**
 * Finds the classes a reducer may be a method of.
 *
 * A grammar is compiled into a class implementing the interface of a parser,
 * and a reducer becomes a method of it, so `$this`, `self` and `static` of a
 * reducer are that class or the one written by hand on top of it. Which of
 * the parsers of a project a grammar is compiled into is written nowhere, so
 * all of them are taken.
 */
internal object Pp3ParserClasses {
    const val PARSER_INTERFACE = "\\Phplrt\\Contracts\\Parser\\ParserInterface"

    /**
     * The parser a grammar is run by rather than compiled into.
     */
    private const val RUNTIME_PARSER = "\\Phplrt\\Parser\\Parser"

    private const val VENDOR_DIRECTORY = "/vendor/"

    private val NAMES = Key.create<Pair<Long, List<String>>>("phplrt.parser.classes")

    /**
     * @return the names of the parsers written in the project, the one
     *         closest to the grammar first
     */
    fun findNames(grammar: PsiFile): List<String> {
        val original = grammar.originalFile
        val project = original.project
        val stamp = PsiModificationTracker.getInstance(project).modificationCount
        val known = original.getUserData(NAMES)

        if (known != null && known.first == stamp) {
            return known.second
        }

        // Note: The classes are found by an index, which is neither there to
        //       ask while it is being built nor to be asked by the thread the
        //       interface is drawn by: what has been found before is good
        //       enough until it is found again.
        if (DumbService.isDumb(project) || isInterfaceThread()) {
            return known?.second ?: emptyList()
        }

        val names = find(original).map { it.fqn }

        original.putUserData(NAMES, stamp to names)

        return names
    }

    private fun isInterfaceThread(): Boolean {
        val application = ApplicationManager.getApplication()

        // Note: A test is run by that thread as a whole.
        return application.isDispatchThread && !application.isUnitTestMode
    }

    fun find(grammar: PsiFile): List<PhpClass> {
        val project = grammar.project

        // The classes are found by an index, which is not there to ask while
        // it is being built
        if (DumbService.isDumb(project)) {
            return emptyList()
        }

        val files = ProjectFileIndex.getInstance(project)

        val implementations = mutableListOf<PhpClass>()

        PhpIndex.getInstance(project).processAllSubclasses(PARSER_INTERFACE) { implementations.add(it) }

        val classes = implementations
            .filter { !it.isInterface && !it.isTrait && it.fqn != RUNTIME_PARSER }
            .filter { isWrittenInProject(it.containingFile?.virtualFile, files) }
            .distinctBy { it.fqn }

        // A class written on top of another one knows everything the other
        // one does, so the other one adds nothing
        val extended = classes.flatMapTo(hashSetOf()) { findAncestors(it) }
        val directory = grammar.virtualFile?.parent?.path.orEmpty()

        return classes
            .filter { it.fqn !in extended }
            .sortedWith(
                compareByDescending<PhpClass> { countSharedSegments(directory, it) }.thenBy { it.fqn },
            )
    }

    private fun isWrittenInProject(file: VirtualFile?, files: ProjectFileIndex): Boolean {
        if (file == null || !files.isInContent(file) || files.isInLibrary(file)) {
            return false
        }

        // Note: The dependencies of a project are a part of its content until
        //       they are told apart from it, which is up to the settings.
        val root = files.getContentRootForFile(file)
        val path = root?.let { VfsUtilCore.getRelativePath(file, it, '/') } ?: file.path

        return !"/$path".contains(VENDOR_DIRECTORY)
    }

    private fun findAncestors(type: PhpClass): List<String> {
        val result = mutableListOf<String>()
        var parent = type.superClass

        // Note: The code of a project may be broken enough to extend itself.
        while (parent != null && parent.fqn !in result) {
            result += parent.fqn
            parent = parent.superClass
        }

        return result
    }

    /**
     * @return how many directories the path of the class starts with the same
     *         way the directory of the grammar does
     */
    private fun countSharedSegments(directory: String, type: PhpClass): Int {
        val expected = directory.split('/')
        val actual = type.containingFile?.virtualFile?.parent?.path.orEmpty().split('/')

        return expected.zip(actual).takeWhile { (left, right) -> left == right }.size
    }
}
