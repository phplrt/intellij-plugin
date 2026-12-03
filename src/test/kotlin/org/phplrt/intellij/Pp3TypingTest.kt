package org.phplrt.intellij

import com.intellij.testFramework.fixtures.BasePlatformTestCase

class Pp3TypingTest : BasePlatformTestCase() {
    private fun type(before: String, after: String) {
        myFixture.configureByText("grammar.pp3", before)
        myFixture.type("->")
        myFixture.checkResult(after)
    }

    fun testArrowAfterRuleNameOpensReducer() {
        type("Number <caret>", "Number -> {\n    <caret>\n}")
        type("Number <caret>\n  : <T_A>\n  ;", "Number -> {\n    <caret>\n}\n  : <T_A>\n  ;")
        type("%token T_A a\n\n#Number<caret>", "%token T_A a\n\n#Number-> {\n    <caret>\n}")
    }

    fun testArrowAfterAnnotationsOpensReducer() {
        type(
            "Number @error(\"a\", \"b\") @error() <caret>",
            "Number @error(\"a\", \"b\") @error() -> {\n    <caret>\n}",
        )
    }

    fun testIndentOfRuleIsKept() {
        type("  Number <caret>", "  Number -> {\n      <caret>\n  }")
    }

    fun testArrowElsewhereIsJustArrow() {
        // The arrow of an action, and an expression written of an arrow
        type("%token T_A a <caret>", "%token T_A a -><caret>")
        type("%token T_ARROW <caret>", "%token T_ARROW -><caret>")
        // A block that is already there
        type("Number <caret> { return 1; }", "Number -><caret> { return 1; }")
        // Anything but the name of a rule
        type("Number : Other() <caret>", "Number : Other() -><caret>")
        type("Number : Other()\n  | Third() <caret>", "Number : Other()\n  | Third() -><caret>")
        type("// Number <caret>", "// Number -><caret>")
        type("%lexer php <caret>", "%lexer php -><caret>")
    }
}
