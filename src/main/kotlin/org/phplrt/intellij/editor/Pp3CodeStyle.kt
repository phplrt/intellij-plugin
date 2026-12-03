package org.phplrt.intellij.editor

import com.intellij.application.options.CodeStyle
import com.intellij.application.options.CodeStyleAbstractConfigurable
import com.intellij.application.options.CodeStyleAbstractPanel
import com.intellij.application.options.IndentOptionsEditor
import com.intellij.application.options.SmartIndentOptionsEditor
import com.intellij.application.options.TabbedLanguageCodeStylePanel
import com.intellij.lang.Language
import com.intellij.psi.PsiFile
import com.intellij.psi.codeStyle.CodeStyleConfigurable
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.codeStyle.CodeStyleSettingsProvider
import com.intellij.psi.codeStyle.CommonCodeStyleSettings
import com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider
import org.phplrt.intellij.Pp3Language

/**
 * A grammar is indented by two spaces - a rule is written as a name followed
 * by the lines of its body, each of which starts with a colon or with a bar -
 * while the code of its reducers is PHP and is indented the way PHP is.
 */
object Pp3Indents {
    private const val GRAMMAR_INDENT = 2

    private const val CODE_INDENT = 4

    fun customize(options: CommonCodeStyleSettings.IndentOptions) {
        options.INDENT_SIZE = GRAMMAR_INDENT
        options.CONTINUATION_INDENT_SIZE = GRAMMAR_INDENT
        options.TAB_SIZE = GRAMMAR_INDENT
    }

    /**
     * @return what a line of the code of a reducer is indented by
     */
    fun findCodeIndent(grammar: PsiFile): String {
        val php = Language.findLanguageByID("PHP")
        val options = php?.let { CodeStyle.getSettings(grammar).getCommonSettings(it).indentOptions }

        if (options == null) {
            return " ".repeat(CODE_INDENT)
        }

        return if (options.USE_TAB_CHARACTER) "\t" else " ".repeat(options.INDENT_SIZE)
    }
}

class Pp3LanguageCodeStyleSettingsProvider : LanguageCodeStyleSettingsProvider() {
    override fun getLanguage(): Language = Pp3Language

    override fun getIndentOptionsEditor(): IndentOptionsEditor = SmartIndentOptionsEditor()

    override fun customizeDefaults(
        commonSettings: CommonCodeStyleSettings,
        indentOptions: CommonCodeStyleSettings.IndentOptions,
    ) {
        Pp3Indents.customize(indentOptions)
    }

    override fun getCodeSample(settingsType: SettingsType): String = """
        %skip  T_WHITESPACE  \s++
        %token T_NUMBER      \d++

        Sum -> {
            return \array_sum(${'$'}children);
        }
          : Number() ("+" Number())*
          ;

        Number
          : <T_NUMBER>
          ;
    """.trimIndent()
}

class Pp3CodeStyleSettingsProvider : CodeStyleSettingsProvider() {
    override fun getLanguage(): Language = Pp3Language

    override fun getConfigurableDisplayName(): String = Pp3Language.displayName

    override fun createConfigurable(
        settings: CodeStyleSettings,
        modelSettings: CodeStyleSettings,
    ): CodeStyleConfigurable = object : CodeStyleAbstractConfigurable(settings, modelSettings, configurableDisplayName) {
        override fun createPanel(settings: CodeStyleSettings): CodeStyleAbstractPanel =
            object : TabbedLanguageCodeStylePanel(Pp3Language, currentSettings, settings) {
                override fun initTabs(settings: CodeStyleSettings) {
                    addIndentOptionsTab(settings)
                }
            }
    }
}
