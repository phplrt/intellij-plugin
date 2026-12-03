package org.phplrt.intellij

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.phplrt.intellij.psi.Pp3Types

class Pp3RefactoringTest : BasePlatformTestCase() {
    /**
     * A state leads to the first of the tokens written in it, which is still
     * a token of its own.
     */
    fun testTokenRenamedIsNotStateRenamed() {
        myFixture.configureByText(
            "grammar.pp3",
            "%token T_QUOTE q -> state(string)\n%token string:T_TE<caret>XT [a-z]++\nRule : <T_TEXT> ;",
        )
        myFixture.renameElementAtCaret("T_CHARS")
        myFixture.checkResult(
            "%token T_QUOTE q -> state(string)\n%token string:T_CHARS [a-z]++\nRule : <T_CHARS> ;",
        )
    }

    fun testStateLeadsToItsName() {
        myFixture.configureByText(
            "grammar.pp3",
            "%token T_QUOTE q -> state(str<caret>ing)\n%token string:T_TEXT [a-z]++",
        )

        val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()!!

        assertEquals(Pp3Types.STATE_NAME, target.node.elementType)
        assertEquals("string", target.text)
    }

    fun testIncludeFollowsFileRenamed() {
        myFixture.addFileToProject("grammar/lexemes.pp3", "%token T_A a")
        myFixture.configureFromExistingVirtualFile(
            myFixture.addFileToProject("main.pp3", "%include grammar/lexemes\n%include grammar/lexemes.pp3").virtualFile,
        )
        myFixture.renameElement(myFixture.findFileInTempDir("grammar/lexemes.pp3").let(psiManager::findFile)!!, "tokens.pp3")
        myFixture.checkResult("%include grammar/tokens\n%include grammar/tokens.pp3")
    }

    fun testIncludeFollowsFileMoved() {
        myFixture.addFileToProject("grammar/lexemes.pp3", "%token T_A a")
        myFixture.addFileToProject("shared/keep.txt", "")
        myFixture.configureFromExistingVirtualFile(
            myFixture.addFileToProject("main.pp3", "%include grammar/lexemes\n%include grammar/lexemes.pp3").virtualFile,
        )
        myFixture.moveFile("grammar/lexemes.pp3", "shared")

        // Note: The file of the fixture is the moved one by now.
        myFixture.checkResult("main.pp3", "%include shared/lexemes\n%include shared/lexemes.pp3", false)
    }
}
