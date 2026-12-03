package org.phplrt.intellij

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.phplrt.intellij.highlighting.Pp3Colors

class Pp3ColorsTest : BasePlatformTestCase() {
    fun testRuleReferenceIsPaintedAsCall() {
        myFixture.configureByText("grammar.pp3", "Sum : Number() <T_A> ;\nNumber : Sum()? ;")

        val calls = myFixture.doHighlighting(HighlightSeverity.INFORMATION)
            .filter { it.forcedTextAttributesKey == Pp3Colors.RULE_REFERENCE }

        assertEquals(listOf("Number", "Sum"), calls.map { it.text })

        // The call of a rule is painted the way PHP paints the call of a
        // function, whatever that is in the color scheme
        assertEquals("PHP_FUNCTION_CALL", Pp3Colors.RULE_REFERENCE.fallbackAttributeKey?.externalName)
    }
}
