package org.phplrt.intellij

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.phplrt.intellij.inspections.Pp3UnusedRuleInspection

class Pp3UnusedRuleTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()

        myFixture.enableInspections(Pp3UnusedRuleInspection())
    }

    private fun check(text: String, name: String = "grammar.pp3") {
        myFixture.configureByText(name, text)
        myFixture.checkHighlighting(true, false, false)
    }

    private fun unused(name: String) = "<warning descr=\"Rule '$name' is never used\">$name</warning>"

    fun testRuleReferredToIsUsed() {
        check("%pragma root A\nA : B() ;\nB : <T> ;\n${unused("C")} : B() ;")
    }

    fun testRuleOfRootIsUsed() {
        // The rule declared first is no root when another one is named
        check("${unused("A")} : <T> ;\n%pragma root B\nB : <T> ;\n${unused("C")} : <T> ;")
    }

    fun testFirstRuleIsUsedWithoutRoot() {
        check("A : <T> ;\n${unused("B")} : <T> ;")
    }

    fun testKeptRuleIsUsed() {
        check("%pragma root A\nA : <T> ;\n#B : <T> ;\n#C -> { return 1; } : <T> ;")
    }

    fun testRuleReferringToItselfIsUnused() {
        check("%pragma root A\nA : <T> ;\n${unused("B")} : <T> B()? ;")
    }

    fun testRuleReferredToFromAnotherFileIsUsed() {
        myFixture.addFileToProject("main.pp3", "%include part\n%pragma root A\nA : B() ;")

        check("B : <T> ;\n${unused("C")} : <T> ;", "part.pp3")
    }

    fun testFirstRuleIsLookedForInIncludedFiles() {
        myFixture.addFileToProject("part.pp3", "First : <T> ;")

        check("%include part\n${unused("A")} : <T> ;", "main.pp3")
    }
}
