package org.phplrt.intellij

import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class Pp3EnterTest : BasePlatformTestCase() {
    /**
     * Note: The code of a reducer is edited by an editor of its own, so the
     *       result is read off the grammar it is a window into.
     */
    private fun enter(before: String, after: String) {
        myFixture.configureByText("grammar.pp3", before)
        myFixture.type('\n')

        val grammar = InjectedLanguageManager.getInstance(project).getTopLevelFile(myFixture.file)
        val text = grammar.viewProvider.document!!.text
        val caret = InjectedLanguageEditorUtil.getTopLevelEditor(myFixture.editor).caretModel.offset

        assertEquals(after, text.substring(0, caret) + "<caret>" + text.substring(caret))
    }

    fun testLineAfterBraceOfReducerIsIndented() {
        enter("Rule -> {<caret>\n}\n  : A() ;", "Rule -> {\n    <caret>\n}\n  : A() ;")
        enter("  Rule -> {<caret>\n  }\n  : A() ;", "  Rule -> {\n      <caret>\n  }\n  : A() ;")
    }

    fun testClosingBracketGoesToLineOfItsOwn() {
        enter("Rule -> {<caret>}\n  : A() ;", "Rule -> {\n    <caret>\n}\n  : A() ;")
        enter("Rule -> {\n    foo(<caret>);\n}", "Rule -> {\n    foo(\n        <caret>\n    );\n}")
        enter("Rule -> {\n    return [<caret>];\n}", "Rule -> {\n    return [\n        <caret>\n    ];\n}")
    }

    fun testLineAfterBracketInsideReducerIsIndented() {
        enter(
            "Rule -> {\n    if (\$a) {<caret>\n    }\n}",
            "Rule -> {\n    if (\$a) {\n        <caret>\n    }\n}",
        )
        enter(
            "Rule -> {\n    if (\$a) {  <caret>  }\n}",
            "Rule -> {\n    if (\$a) {\n        <caret>\n    }\n}",
        )
    }

    fun testLineAnywhereElseKeepsIndent() {
        enter("Rule -> {\n    \$a = 1;<caret>\n}", "Rule -> {\n    \$a = 1;\n    <caret>\n}")
        // A brace of a quantifier is no code
        enter("Rule : A(){<caret>2} ;", "Rule : A(){\n<caret>2} ;")
        enter("Rule\n  : A()<caret>\n  ;", "Rule\n  : A()\n  <caret>\n  ;")
    }
}
