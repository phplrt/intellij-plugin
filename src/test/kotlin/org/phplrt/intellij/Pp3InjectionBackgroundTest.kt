package org.phplrt.intellij

import com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerImpl
import com.intellij.codeInsight.daemon.impl.HighlightInfoType
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class Pp3InjectionBackgroundTest : BasePlatformTestCase() {
    /**
     * A reducer is a part of the grammar rather than a piece of another
     * language put into it, so it is not painted apart from the rest.
     */
    fun testReducerHasNoBackgroundOfItsOwn() {
        myFixture.configureByText(
            "grammar.pp3",
            "<caret>%lexer php -> { new PhpLexer() }\nNumber -> {\n    return 1;\n}\n  : \"1\" ;",
        )
        myFixture.doHighlighting()

        val highlights = DaemonCodeAnalyzerImpl.getHighlights(myFixture.editor.document, null, project)
        val fragments = highlights.filter { it.severity == HighlightInfoType.INJECTED_FRAGMENT_SEVERITY }

        // Both blocks are PHP, painted the way PHP paints its code
        assertEquals(2, fragments.size)
        assertTrue(highlights.any { it.severity == HighlightInfoType.INJECTED_FRAGMENT_SYNTAX_SEVERITY })

        // Note: The background of an injected fragment is what the key stands
        //       for, so there is none where there is no key.
        assertEquals(listOf(null, null), fragments.map { it.forcedTextAttributesKey })
    }
}
