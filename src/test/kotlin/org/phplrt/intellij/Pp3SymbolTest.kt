package org.phplrt.intellij

import com.intellij.navigation.NavigationItem
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FindSymbolParameters
import org.phplrt.intellij.navigation.Pp3SymbolContributor
import org.phplrt.intellij.psi.Pp3NamedDeclaration

class Pp3SymbolTest : BasePlatformTestCase() {
    private val contributor = Pp3SymbolContributor()

    private val scope: GlobalSearchScope
        get() = GlobalSearchScope.projectScope(project)

    private fun names(): Set<String> {
        val result = sortedSetOf<String>()

        contributor.processNames({ result.add(it) }, scope, null)

        return result
    }

    private fun find(name: String): List<String> {
        val result = mutableListOf<NavigationItem>()

        contributor.processElementsWithName(name, { result.add(it) }, FindSymbolParameters.wrap(name, scope))

        return result.map {
            val declaration = it as Pp3NamedDeclaration

            "${declaration.kind} ${declaration.name} in ${it.presentation?.locationString}"
        }
    }

    private fun addGrammars() {
        myFixture.addFileToProject(
            "a.pp3",
            "%token T_A a\n%fragment F [0-9]\n%lexer STRING -> { new Lexer() }\n%pragma root Rule\nRule : <T_A> ;",
        )
        myFixture.addFileToProject("b.pp3", "%skip T_B b\n#Kept : Rule() ;\nRule : <T_B> ;")
    }

    fun testNamesOfEveryGrammarAreFound() {
        addGrammars()

        assertEquals(sortedSetOf("F", "Kept", "Rule", "STRING", "T_A", "T_B"), names())
    }

    fun testDeclarationsOfNameAreFound() {
        addGrammars()

        assertSameElements(find("Rule"), "rule Rule in a.pp3", "rule Rule in b.pp3")
        assertSameElements(find("T_B"), "token T_B in b.pp3")
        assertSameElements(find("STRING"), "lexer state STRING in a.pp3")
        assertEmpty(find("Missing"))
    }
}
