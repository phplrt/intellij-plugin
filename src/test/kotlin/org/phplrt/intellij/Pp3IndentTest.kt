package org.phplrt.intellij

import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class Pp3IndentTest : BasePlatformTestCase() {
    /**
     * Note: The code of a reducer is edited by an editor of its own, so the
     *       result is read off the grammar it is a window into.
     */
    private fun perform(action: String, before: String, after: String) {
        myFixture.configureByText("grammar.pp3", before)
        myFixture.performEditorAction(action)

        val grammar = InjectedLanguageManager.getInstance(project).getTopLevelFile(myFixture.file)
        val text = grammar.viewProvider.document!!.text
        val caret = InjectedLanguageEditorUtil.getTopLevelEditor(myFixture.editor).caretModel.offset

        assertEquals(after, text.substring(0, caret) + "<caret>" + text.substring(caret))
    }

    private fun tab(before: String, after: String) = perform(IdeActions.ACTION_EDITOR_TAB, before, after)

    /** What the key does to the lines of a selection. */
    private fun indent(before: String, after: String) =
        perform(IdeActions.ACTION_EDITOR_INDENT_SELECTION, before, after)

    private fun unindent(before: String, after: String) =
        perform(IdeActions.ACTION_EDITOR_UNINDENT_SELECTION, before, after)

    fun testGrammarIsIndentedByTwo() {
        tab("Rule\n<caret>: A() ;", "Rule\n  <caret>: A() ;")
        tab("Rule\n  : A()\n<caret>", "Rule\n  : A()\n  <caret>")
        unindent("Rule\n    : A()<caret> ;", "Rule\n  : A()<caret> ;")
        indent("<selection>Rule\n  : A() ;</selection><caret>", "  Rule\n    : A() ;<caret>")
    }

    fun testCodeOfReducerIsIndentedTheWayPhpIs() {
        tab("Rule -> {\n<caret>return 1;\n}\n  : A() ;", "Rule -> {\n    <caret>return 1;\n}\n  : A() ;")
        unindent("Rule -> {\n        return<caret> 1;\n}", "Rule -> {\n    return<caret> 1;\n}")
        unindent("Rule -> {\n  return<caret> 1;\n}", "Rule -> {\nreturn<caret> 1;\n}")
    }

    fun testTabMovesCaretToNextColumnOfCode() {
        tab("Rule -> {\n    return<caret> 1;\n}", "Rule -> {\n    return  <caret> 1;\n}")
        tab("Rule -> {\n    return<selection> 1</selection><caret>;\n}", "Rule -> {\n    return  <caret>;\n}")
    }

    fun testSelectedCodeIsIndentedTheWayPhpIs() {
        indent(
            "Rule -> {\n    <selection>if (1) {\n\n    }</selection><caret>\n}\n  : A() ;",
            "Rule -> {\n        if (1) {\n\n        }<caret>\n}\n  : A() ;",
        )
        unindent(
            "Rule -> {\n        <selection>if (1) {\n\n        }</selection><caret>\n}\n  : A() ;",
            "Rule -> {\n    if (1) {\n\n    }<caret>\n}\n  : A() ;",
        )
    }

    fun testSelectionReachingOutOfCodeIsIndentedAsGrammar() {
        indent(
            "<selection>Rule -> {\n    return 1;\n}\n  : A() ;</selection><caret>",
            "  Rule -> {\n      return 1;\n  }\n    : A() ;<caret>",
        )
    }
}
