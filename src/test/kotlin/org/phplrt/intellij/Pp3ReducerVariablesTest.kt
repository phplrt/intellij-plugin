package org.phplrt.intellij

import com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerImpl
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementPresentation
import com.intellij.codeInsight.lookup.LookupElementRenderer
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.phplrt.intellij.highlighting.Pp3Colors

class Pp3ReducerVariablesTest : BasePlatformTestCase() {
    fun testVariablesGivenByCompilerAreToldApartInCompletion() {
        myFixture.configureByText(
            "grammar.pp3",
            "Number -> { \$local = 1; return \$<caret>; } : A() ;",
        )

        val variables = myFixture.completeBasic().associateBy { it.lookupString.removePrefix("\$") }
        val given = LookupElementPresentation.renderElement(variables.getValue("children"))
        val local = LookupElementPresentation.renderElement(variables.getValue("local"))

        assertSame(Pp3Icons.REDUCER_VARIABLE, given.icon)
        assertEquals("  what the rule matched", given.tailText)

        // Note: An item is drawn again with what takes time to find out, and
        //       that is what stays on the screen.
        val element = variables.getValue("children")
        val drawnAgain = LookupElementPresentation()

        @Suppress("UNCHECKED_CAST")
        (element.expensiveRenderer as LookupElementRenderer<LookupElement>).renderElement(element, drawnAgain)

        assertSame(Pp3Icons.REDUCER_VARIABLE, drawnAgain.icon)
        assertEquals("  what the rule matched", drawnAgain.tailText)
        assertEquals("mixed", drawnAgain.typeText)

        // What the reducer declares itself is a variable like any other
        assertNotSame(Pp3Icons.REDUCER_VARIABLE, local.icon)

        assertContainsElements(
            variables.keys,
            "ctx", "children", "offset", "begin", "length", "end", "source", "content", "rule",
        )
    }

    fun testVariablesGivenByCompilerAreToldApartInCode() {
        myFixture.configureByText(
            "grammar.pp3",
            "<caret>%lexer php -> { new Lexer(\$children) }\n" +
                "Number -> { \$local = \$children; return [\$local, \$offset]; } : A() ;",
        )
        myFixture.doHighlighting()

        val grammar = InjectedLanguageManager.getInstance(project).getTopLevelFile(myFixture.file)
        val text = grammar.text

        // Note: The code of a "%lexer" is given nothing, so a variable named
        //       the same way is a variable like any other there.
        val painted = DaemonCodeAnalyzerImpl.getHighlights(myFixture.editor.document, null, project)
            .filter { it.forcedTextAttributesKey == Pp3Colors.REDUCER_VARIABLE }
            .map { text.substring(it.startOffset, it.endOffset) to (it.startOffset > text.indexOf('\n')) }

        assertEquals(listOf("\$children" to true, "\$offset" to true), painted)
        assertEquals("PHP_PREDEFINED", Pp3Colors.REDUCER_VARIABLE.fallbackAttributeKey?.externalName)
    }
}
