package org.phplrt.intellij.psi

import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiPolyVariantReferenceBase
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.intellij.psi.impl.source.tree.LeafElement
import org.phplrt.intellij.Pp3FileType

/**
 * Rewrites the part of the element a reference is written as.
 */
private fun rewrite(element: PsiElement, range: TextRange, text: String): PsiElement {
    val leaf = element.findElementAt(range.startOffset)?.node as? LeafElement ?: return element
    val start = element.textRange.startOffset + range.startOffset - leaf.startOffset

    leaf.replaceWithText(leaf.text.replaceRange(start, start + range.length, text))

    return element
}

/**
 * A name referring to something a grammar declares.
 *
 * A grammar may be put together by the code loading it rather than by its
 * own includes, so a name declared nowhere is not an error here.
 */
abstract class Pp3NameReference(element: PsiElement, range: TextRange) :
    PsiPolyVariantReferenceBase<PsiElement>(element, range, true) {

    protected abstract fun findTargets(grammar: Pp3Grammar, name: String): List<PsiElement>

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
        val file = element.containingFile as? Pp3File ?: return ResolveResult.EMPTY_ARRAY

        return PsiElementResolveResult.createResults(findTargets(Pp3Grammar.of(file), value))
    }

    override fun handleElementRename(newElementName: String): PsiElement =
        rewrite(element, rangeInElement, newElementName)
}

class Pp3TokenNameReference(element: PsiElement, range: TextRange) : Pp3NameReference(element, range) {
    override fun findTargets(grammar: Pp3Grammar, name: String): List<PsiElement> =
        grammar.tokens.filter { it.name == name }
}

class Pp3FragmentReference(element: PsiElement, range: TextRange) : Pp3NameReference(element, range) {
    override fun findTargets(grammar: Pp3Grammar, name: String): List<PsiElement> =
        grammar.fragments.filter { it.name == name }
}

class Pp3RuleNameReference(element: PsiElement, range: TextRange) : Pp3NameReference(element, range) {
    override fun findTargets(grammar: Pp3Grammar, name: String): List<PsiElement> =
        grammar.rules.filter { it.name == name }
}

/**
 * A state is declared either by a lexer of its own or by the tokens written
 * in it, the first of which is where it begins.
 *
 * It is the name of the state the reference leads to rather than the token
 * written in it: a token renamed is not a state renamed.
 */
class Pp3StateReference(element: PsiElement, range: TextRange) : Pp3NameReference(element, range) {
    override fun findTargets(grammar: Pp3Grammar, name: String): List<PsiElement> {
        val lexers = grammar.lexers.filter { it.name == name }

        if (lexers.isNotEmpty()) {
            return lexers
        }

        return listOfNotNull(grammar.tokens.firstOrNull { it.state == name }?.stateIdentifier)
    }
}

class Pp3IncludeReference(element: Pp3IncludeDeclaration, range: TextRange) :
    PsiReferenceBase<Pp3IncludeDeclaration>(element, range, true) {

    override fun resolve(): PsiElement? = element.resolveFile()

    override fun handleElementRename(newElementName: String): PsiElement {
        val suffix = "." + Pp3FileType.EXTENSION
        val path = value

        // The extension is written only where it has been written before
        val name = if (path.endsWith(suffix)) newElementName else newElementName.removeSuffix(suffix)
        val directory = path.substringBeforeLast('/', "")

        return rewrite(element, rangeInElement, if (directory.isEmpty()) name else "$directory/$name")
    }

    /**
     * Follows the file wherever it is moved to.
     */
    override fun bindToElement(target: PsiElement): PsiElement {
        val suffix = "." + Pp3FileType.EXTENSION
        val file = (target as? PsiFile)?.virtualFile ?: return element
        val directory = element.containingFile?.originalFile?.virtualFile?.parent ?: return element
        val path = VfsUtilCore.findRelativePath(directory, file, '/') ?: return element

        // The extension is written only where it has been written before
        return rewrite(element, rangeInElement, if (value.endsWith(suffix)) path else path.removeSuffix(suffix))
    }
}
