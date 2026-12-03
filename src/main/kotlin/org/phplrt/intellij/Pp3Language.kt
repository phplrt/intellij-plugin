package org.phplrt.intellij

import com.intellij.lang.Language
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

object Pp3Language : Language("PP3") {
    @Suppress("unused")
    private fun readResolve(): Any = Pp3Language

    override fun getDisplayName(): String = "Phplrt Grammar"
}

object Pp3Icons {
    @JvmField
    val FILE: Icon = IconLoader.getIcon("/icons/pp3.svg", Pp3Icons::class.java)

    /** A variable a reducer is given by the compiler, like `$children`. */
    @JvmField
    val REDUCER_VARIABLE: Icon = IconLoader.getIcon("/icons/reducerVariable.svg", Pp3Icons::class.java)
}

class Pp3FileType private constructor() : LanguageFileType(Pp3Language) {
    override fun getName(): String = "PP3"

    override fun getDescription(): String = "Phplrt grammar"

    override fun getDefaultExtension(): String = EXTENSION

    override fun getIcon(): Icon = Pp3Icons.FILE

    companion object {
        const val EXTENSION = "pp3"

        @JvmField
        val INSTANCE = Pp3FileType()
    }
}
