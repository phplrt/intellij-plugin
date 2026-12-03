package org.phplrt.intellij.php

import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.jetbrains.php.PhpIndex
import com.jetbrains.php.lang.psi.elements.ClassReference
import com.jetbrains.php.lang.psi.elements.PhpNamedElement
import com.jetbrains.php.lang.psi.resolve.types.PhpType
import com.jetbrains.php.lang.psi.resolve.types.PhpTypeProvider4
import org.phplrt.intellij.psi.Pp3PhpCode

/**
 * Tells what `self` and `static` of a reducer are.
 *
 * The class a reducer is wrapped into is written in no file of the project,
 * so nothing is found by its name: the parsers it stands for are named
 * instead.
 */
class Pp3ReducerTypeProvider : PhpTypeProvider4 {
    override fun getKey(): Char = KEY

    override fun getType(element: PsiElement): PhpType? {
        if (element !is ClassReference) {
            return null
        }

        // Note: Every class reference of every file is asked about, so the
        //       ones that are not the keywords are told apart at once.
        val name = element.name ?: return null

        if (KEYWORDS.none { it.equals(name, ignoreCase = true) }) {
            return null
        }

        val host = InjectedLanguageManager.getInstance(element.project).getInjectionHost(element)

        if (host !is Pp3PhpCode) {
            return null
        }

        val grammar = host.containingFile?.originalFile?.virtualFile ?: return null

        // Note: The classes are found by an index, which is not to be asked
        //       while a type is being inferred, so the grammar is named
        //       instead and the classes are found once they are asked for.
        return PhpType().add("#$KEY" + encode(grammar.url))
    }

    override fun complete(expression: String, project: Project): PhpType? {
        val names = findNames(expression, project)

        if (names.isEmpty()) {
            return null
        }

        return names.fold(PhpType()) { type, name -> type.add(name) }
    }

    override fun getBySignature(
        expression: String,
        visited: Set<String>,
        depth: Int,
        project: Project,
    ): Collection<PhpNamedElement> {
        val index = PhpIndex.getInstance(project)

        return findNames(expression, project).flatMap { index.getClassesByFQN(it) }
    }

    private fun findNames(expression: String, project: Project): List<String> {
        val url = decode(expression.removePrefix("#$KEY")) ?: return emptyList()
        val file = VirtualFileManager.getInstance().findFileByUrl(url) ?: return emptyList()
        val grammar = PsiManager.getInstance(project).findFile(file) ?: return emptyList()

        return Pp3ParserClasses.findNames(grammar)
    }

    private companion object {
        /**
         * The character the types of this provider are told apart by.
         */
        const val KEY = '℘'

        val KEYWORDS = arrayOf("self", "static")

        // Note: A signature is split by the characters a path is written
        //       with, so the path is written with none of them.
        fun encode(text: String): String =
            text.toByteArray().joinToString("") { "%02x".format(it) }

        fun decode(text: String): String? {
            if (text.length % 2 != 0 || text.any { !it.isLetterOrDigit() }) {
                return null
            }

            return runCatching {
                String(text.chunked(2).map { it.toInt(16).toByte() }.toByteArray())
            }.getOrNull()
        }
    }
}
