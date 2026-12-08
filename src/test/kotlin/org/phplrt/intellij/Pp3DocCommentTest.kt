package org.phplrt.intellij

import com.intellij.testFramework.EditorTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class Pp3DocCommentTest : BasePlatformTestCase() {
    private fun enter(before: String, after: String) {
        myFixture.configureByText("grammar.pp3", before)
        myFixture.type('\n')

        val text = myFixture.editor.document.text
        val caret = myFixture.editor.caretModel.offset

        assertEquals(after, text.substring(0, caret) + "<caret>" + text.substring(caret))
    }

    private fun folds(text: String): List<Pair<String, String>> {
        myFixture.configureByText("grammar.pp3", text)
        EditorTestUtil.buildInitialFoldingsInBackground(myFixture.editor)

        return myFixture.editor.foldingModel.allFoldRegions.map {
            myFixture.editor.document.getText(it.textRange) to it.placeholderText
        }
    }

    fun testCommentOpenedIsClosed() {
        enter("/**<caret>", "/**\n * <caret>\n */")
        enter("/**<caret>\nRule : A() ;", "/**\n * <caret>\n */\nRule : A() ;")    }

    fun testLineOfCommentStartsWithAsterisk() {
        enter("/**\n * Text<caret>\n */\nRule : A() ;", "/**\n * Text\n * <caret>\n */\nRule : A() ;")
    }

    fun testCommentClosedIsNotClosedAgain() {
        enter("/**<caret>\n */\nRule : A() ;", "/**\n * <caret>\n */\nRule : A() ;")
    }

    fun testLineOfBlockCommentHasNoAsterisk() {
        enter("/*<caret>\nRule : A() ;", "/*\n<caret>\n */\nRule : A() ;")
    }

    fun testCommentOfSeveralLinesIsFolded() {
        val comment = "/**\n * A rule, like:\n *  - a\n */"

        assertEquals(listOf(comment to "/** A rule, like: ...*/"), folds("$comment\nRule : A() ;"))
        assertEquals(listOf("/**\n */" to "/**...*/"), folds("/**\n */\nRule : A() ;"))
    }

    fun testCommentOfOneLineIsNotFolded() {
        assertEmpty(folds("/** A rule */\nRule : A() ;\n/*\n * block\n */"))
    }
}
