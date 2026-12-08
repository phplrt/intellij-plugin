package org.phplrt.intellij.psi

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.extapi.psi.PsiFileBase
import com.intellij.lang.ASTNode
import com.intellij.navigation.ItemPresentation
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.util.TextRange
import com.intellij.psi.FileViewProvider
import com.intellij.psi.LiteralTextEscaper
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiLanguageInjectionHost
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.tree.LeafElement
import com.intellij.psi.impl.source.tree.LeafPsiElement
import com.intellij.psi.impl.source.tree.injected.InjectionBackgroundSuppressor
import com.intellij.psi.tree.IElementType
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiTreeUtil
import org.phplrt.intellij.Pp3FileType
import org.phplrt.intellij.Pp3Icons
import org.phplrt.intellij.Pp3Language
import javax.swing.Icon

class Pp3File(viewProvider: FileViewProvider) : PsiFileBase(viewProvider, Pp3Language) {
    override fun getFileType(): FileType = Pp3FileType.INSTANCE

    override fun toString(): String = "Phplrt Grammar"

    inline fun <reified T : PsiElement> declarations(): List<T> =
        PsiTreeUtil.getChildrenOfTypeAsList(this, T::class.java)

    /**
     * The tokens, the fragments, the rules and the lexers the file declares.
     */
    val namedDeclarations: List<Pp3NamedDeclaration>
        get() = CachedValuesManager.getCachedValue(this) {
            CachedValueProvider.Result.create(declarations<Pp3NamedDeclaration>(), this)
        }

    /**
     * The files the grammar includes, the ones that are there to read.
     */
    val includedFiles: List<Pp3File>
        get() = CachedValuesManager.getCachedValue(this) {
            CachedValueProvider.Result.create(
                declarations<Pp3IncludeDeclaration>().mapNotNull { it.resolveFile() },
                this,
                VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
            )
        }
}

/**
 * The block of PHP code of a reducer, braces included.
 *
 * The code is a part of the grammar rather than a piece of another language
 * put into it, so it is not painted apart from the rest.
 */
class Pp3PhpCode(type: IElementType, text: CharSequence) :
    LeafPsiElement(type, text),
    PsiLanguageInjectionHost,
    InjectionBackgroundSuppressor {
    /**
     * The range of the code itself, within the element.
     */
    val codeRange: TextRange
        get() {
            val length = textLength
            val isClosed = length > 1 && chars[length - 1] == '}'

            return TextRange(minOf(1, length), if (isClosed) length - 1 else length)
        }

    /**
     * Whether the code is the expression building a lexer rather than the
     * statements of a reducer.
     */
    val isExpression: Boolean
        get() = parent?.parent is Pp3LexerDeclaration

    override fun isValidHost(): Boolean = true

    override fun updateText(text: String): PsiLanguageInjectionHost =
        replaceWithText(text) as PsiLanguageInjectionHost

    override fun createLiteralTextEscaper(): LiteralTextEscaper<out PsiLanguageInjectionHost> =
        LiteralTextEscaper.createSimple(this)
}

// -----------------------------------------------------------------------------
//  Declarations
// -----------------------------------------------------------------------------

abstract class Pp3NamedDeclaration(node: ASTNode) : ASTWrapperPsiElement(node), PsiNameIdentifierOwner {
    protected abstract val nameType: IElementType

    /**
     * What the declaration is called in the messages of the editor.
     */
    abstract val kind: String

    /**
     * What the declaration is shown with in the lists of the editor.
     */
    abstract val icon: Icon

    override fun getIcon(flags: Int): Icon = icon

    override fun getNameIdentifier(): PsiElement? = node.findChildByType(nameType)?.psi

    override fun getName(): String? = nameIdentifier?.text

    override fun setName(name: String): PsiElement {
        (nameIdentifier?.node as? LeafElement)?.replaceWithText(name)

        return this
    }

    override fun getTextOffset(): Int = nameIdentifier?.textOffset ?: super.getTextOffset()

    override fun getPresentation(): ItemPresentation = object : ItemPresentation {
        override fun getPresentableText(): String? = name

        override fun getLocationString(): String? = containingFile?.name

        override fun getIcon(unused: Boolean): Icon = icon
    }
}

/**
 * Everything a pattern refers to by name is a fragment, so the references are
 * the ones of the declaration the pattern is written in.
 */
abstract class Pp3LexemeDeclaration(node: ASTNode) : Pp3NamedDeclaration(node) {
    override val nameType: IElementType get() = Pp3Types.DECL_NAME

    val pattern: String?
        get() = node.findChildByType(Pp3Types.PATTERN)?.text

    override fun getReferences(): Array<PsiReference> {
        val result = mutableListOf<PsiReference>()
        var child = node.firstChildNode

        while (child != null) {
            if (child.elementType === Pp3Types.PATTERN) {
                val shift = child.startOffset - node.startOffset

                for (range in Pp3Patterns.findFragmentReferences(child.chars)) {
                    result += Pp3FragmentReference(this, range.shiftRight(shift))
                }
            }

            child = child.treeNext
        }

        return result.toTypedArray()
    }
}

class Pp3TokenDeclaration(node: ASTNode) : Pp3LexemeDeclaration(node) {
    override val kind: String get() = "token"

    override val icon: Icon get() = Pp3Icons.TOKEN

    val isSkipped: Boolean
        get() = node.firstChildNode?.elementType === Pp3Types.KW_SKIP

    /**
     * The state the token is declared in: `null` for the initial one, and `*`
     * for all of them.
     */
    val stateIdentifier: PsiElement?
        get() = node.findChildByType(Pp3Types.STATE_NAME)?.psi

    val state: String?
        get() = node.findChildByType(Pp3Types.STATE_NAME)?.text

    val actions: List<Pp3TokenAction>
        get() = PsiTreeUtil.getChildrenOfTypeAsList(this, Pp3TokenAction::class.java)
}

class Pp3FragmentDeclaration(node: ASTNode) : Pp3LexemeDeclaration(node) {
    override val kind: String get() = "fragment"

    override val icon: Icon get() = Pp3Icons.FRAGMENT
}

class Pp3RuleDeclaration(node: ASTNode) : Pp3NamedDeclaration(node) {
    override val nameType: IElementType get() = Pp3Types.IDENTIFIER

    override val kind: String get() = "rule"

    override val icon: Icon get() = Pp3Icons.RULE

    /**
     * Whether the rule is written as `#Rule`: an entry point of the grammar,
     * which is kept whether anything refers to it or not.
     */
    val isKept: Boolean
        get() = node.findChildByType(Pp3Types.HASH) != null

    val isTerminated: Boolean
        get() = node.lastChildNode?.elementType === Pp3Types.SEMICOLON
}

class Pp3LexerDeclaration(node: ASTNode) : Pp3NamedDeclaration(node) {
    override val nameType: IElementType get() = Pp3Types.STATE_NAME

    override val kind: String get() = "lexer state"

    override val icon: Icon get() = Pp3Icons.LEXER
}

class Pp3PragmaDeclaration(node: ASTNode) : ASTWrapperPsiElement(node) {
    val settingName: String?
        get() = node.findChildByType(Pp3Types.PRAGMA_NAME)?.text

    val value: PsiElement?
        get() = node.findChildByType(Pp3Types.PRAGMA_VALUE)?.psi

    override fun getReference(): PsiReference? {
        val value = value ?: return null

        if (settingName != ROOT) {
            return null
        }

        return Pp3RuleNameReference(this, value.textRangeInParent)
    }

    companion object {
        const val ROOT = "root"
    }
}

class Pp3IncludeDeclaration(node: ASTNode) : ASTWrapperPsiElement(node) {
    val path: PsiElement?
        get() = node.findChildByType(Pp3Types.INCLUDE_PATH)?.psi

    /**
     * The path is relative to the file it is written in, and its extension
     * may be omitted.
     */
    fun resolveFile(): Pp3File? {
        val path = path?.text ?: return null
        val directory = containingFile?.originalFile?.virtualFile?.parent ?: return null

        val file = directory.findFileByRelativePath(path)?.takeUnless { it.isDirectory }
            ?: directory.findFileByRelativePath(path + "." + Pp3FileType.EXTENSION)
            ?: return null

        return PsiManager.getInstance(project).findFile(file) as? Pp3File
    }

    override fun getReference(): PsiReference? {
        val path = path ?: return null

        return Pp3IncludeReference(this, path.textRangeInParent)
    }
}

// -----------------------------------------------------------------------------
//  Statements
// -----------------------------------------------------------------------------

class Pp3TokenAction(node: ASTNode) : ASTWrapperPsiElement(node) {
    val actionName: String?
        get() = node.findChildByType(Pp3Types.ACTION_NAME)?.text

    val argument: PsiElement?
        get() = node.findChildByType(Pp3Types.ACTION_ARGUMENT)?.psi
            ?.takeIf { actionName != null }

    override fun getReference(): PsiReference? {
        val argument = argument ?: return null

        if (actionName != STATE) {
            return null
        }

        return Pp3StateReference(this, argument.textRangeInParent)
    }

    companion object {
        const val STATE = "state"
        const val CHANNEL = "channel"
        const val EXIT = "exit"
    }
}

class Pp3TokenReference(node: ASTNode) : ASTWrapperPsiElement(node) {
    val identifier: PsiElement?
        get() = node.findChildByType(Pp3Types.IDENTIFIER)?.psi

    val isKept: Boolean
        get() = node.firstChildNode?.elementType === Pp3Types.LT

    override fun getReference(): PsiReference? {
        val identifier = identifier ?: return null

        return Pp3TokenNameReference(this, identifier.textRangeInParent)
    }
}

class Pp3RuleReference(node: ASTNode) : ASTWrapperPsiElement(node) {
    val identifier: PsiElement?
        get() = node.findChildByType(Pp3Types.IDENTIFIER)?.psi

    override fun getReference(): PsiReference? {
        val identifier = identifier ?: return null

        return Pp3RuleNameReference(this, identifier.textRangeInParent)
    }
}

class Pp3AnnotationCall(node: ASTNode) : ASTWrapperPsiElement(node) {
    val annotationName: String?
        get() = node.findChildByType(Pp3Types.ANNOTATION)?.text?.removePrefix("@")
}

class Pp3Reducer(node: ASTNode) : ASTWrapperPsiElement(node)

class Pp3Group(node: ASTNode) : ASTWrapperPsiElement(node)
