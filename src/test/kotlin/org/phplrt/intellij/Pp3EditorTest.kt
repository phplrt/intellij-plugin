package org.phplrt.intellij

import com.intellij.codeInsight.navigation.actions.GotoDeclarationAction
import com.intellij.lang.Language
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.phplrt.intellij.psi.Pp3File
import org.phplrt.intellij.psi.Pp3FragmentDeclaration
import org.phplrt.intellij.psi.Pp3RuleDeclaration
import org.phplrt.intellij.psi.Pp3TokenDeclaration
import java.io.File

class Pp3EditorTest : BasePlatformTestCase() {
    override fun getTestDataPath(): String = "src/test/testData"

    private fun complete(text: String): List<String> {
        myFixture.configureByText("grammar.pp3", text)

        return myFixture.completeBasic()?.map { it.lookupString } ?: emptyList()
    }

    private fun errors(): List<String> =
        PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java)
            .map { "${it.errorDescription} at ${it.textOffset}" }

    // -------------------------------------------------------------------------
    //  Parsing
    // -------------------------------------------------------------------------

    fun testRealGrammarsAreReadWithNoErrors() {
        // The grammars of the monorepo are read as well, wherever the plugin is
        // built as a part of it
        val files = listOf(testDataPath, "../../libs", "../../sample")
            .map(::File)
            .filter { it.isDirectory }
            .flatMap { root -> root.walkTopDown().filter { it.extension == "pp3" } }

        assertTrue(files.size >= 7)

        for (file in files) {
            myFixture.configureByText(file.name, file.readText().replace("\r\n", "\n"))

            assertEquals(file.path, emptyList<String>(), errors())
        }
    }

    fun testRuleEndsWithNoSemicolon() {
        myFixture.configureByText("grammar.pp3", "A : B() <T>\nB @error(\"x\") -> { return 1; } : \"b\"\n#C : A()")

        assertEquals(emptyList<String>(), errors())
        assertEquals(
            listOf("A", "B", "C"),
            PsiTreeUtil.findChildrenOfType(myFixture.file, Pp3RuleDeclaration::class.java).map { it.name },
        )
    }

    fun testBrokenDeclarationsAreReported() {
        myFixture.configureByText(
            "grammar.pp3",
            "%fragment a:WORD [a-z]++ -> exit()\n%skip T_WS \\s++ -> state(x)\n%token T_TEXT [a-z ]++\nRule : Other ;",
        )

        assertEquals(
            listOf(
                "A fragment takes no state",
                "A fragment takes no action",
                "A skipped token takes no action",
                "An expression cannot contain a space, write it as \\x20 or \\s",
                "'()' expected",
            ),
            errors().map { it.substringBefore(" at ") },
        )
    }

    // -------------------------------------------------------------------------
    //  Completion
    // -------------------------------------------------------------------------

    fun testDirectives() {
        assertContainsElements(complete("%<caret>"), "%token", "%skip", "%fragment", "%include", "%pragma", "%lexer")

        // The only directive there is to complete is written at once
        assertEmpty(complete("%token T_A a\n\nto<caret>"))
        myFixture.checkResult("%token T_A a\n\n%token <caret>")
    }

    fun testDirectiveIsCompletedInPlace() {
        myFixture.configureByText("grammar.pp3", "%fra<caret>")
        myFixture.completeBasic()
        myFixture.checkResult("%fragment <caret>")
    }

    fun testTokenReferences() {
        val grammar = "%skip T_WS \\s++\n%token T_NUMBER \\d++\n%token T_PLUS \\+\n"

        assertSameElements(complete(grammar + "Sum : <<caret>"), "T_NUMBER", "T_PLUS")
        assertSameElements(complete(grammar + "Sum : ::<caret>"), "T_NUMBER", "T_PLUS")
    }

    fun testTokenReferenceIsClosed() {
        myFixture.configureByText("grammar.pp3", "%token T_NUMBER \\d++\nSum : <T_N<caret> ;")
        myFixture.completeBasic()
        myFixture.checkResult("%token T_NUMBER \\d++\nSum : <T_NUMBER><caret> ;")

        myFixture.configureByText("grammar.pp3", "%token T_NUMBER \\d++\nSum : ::T_N<caret> ;")
        myFixture.completeBasic()
        myFixture.checkResult("%token T_NUMBER \\d++\nSum : ::T_NUMBER::<caret> ;")
    }

    fun testRuleReferences() {
        assertSameElements(complete("Sum : Number() <caret> ;\nNumber : \"1\" ;\nName : \"a\" ;"), "Sum", "Number", "Name")

        myFixture.configureByText("grammar.pp3", "Sum : Num<caret> ;\nNumber : \"1\" ;")
        myFixture.completeBasic()
        myFixture.checkResult("Sum : Number()<caret> ;\nNumber : \"1\" ;")
    }

    fun testRootSetting() {
        assertSameElements(complete("%pragma root <caret>\nSum : \"1\" ;\nName : \"a\" ;"), "Sum", "Name")
        assertContainsElements(complete("%pragma <caret>"), "root", "lexer.pcre.flag", "parser.disable")
        assertContainsElements(complete("%pragma lexer.pcre.flag <caret>"), "Caseless", "Utf8")
    }

    fun testActions() {
        val grammar = "%token a:T_A a\n%token T_C c -> channel(docs)\n%lexer php -> { new Php() }\n"

        assertSameElements(complete(grammar + "%token T_B b -> <caret>"), "state", "channel", "exit")
        assertSameElements(complete(grammar + "%token T_B b -> state(<caret>)"), "php", "a")
        assertSameElements(complete(grammar + "%token T_B b -> channel(<caret>)"), "docs", "Hidden")
        assertSameElements(complete(grammar + "%token T_B b -> exit(), <caret>"), "state", "channel", "exit")
    }

    fun testFragments() {
        val grammar = "%fragment DIGIT [0-9]\n%fragment EXP [eE](?&DIGIT)++\n"

        assertSameElements(complete(grammar + "%token T_NUMBER (?&<caret>"), "DIGIT", "EXP")

        myFixture.configureByText("grammar.pp3", grammar + "%token T_NUMBER (?&DI<caret>")
        myFixture.completeBasic()
        myFixture.checkResult(grammar + "%token T_NUMBER (?&DIGIT)<caret>")
    }

    fun testAnnotationsAndPlaceholders() {
        myFixture.configureByText("grammar.pp3", "Sum @<caret> : \"1\" ;")
        myFixture.completeBasic()
        myFixture.checkResult("Sum @error(\"<caret>\") : \"1\" ;")

        assertContainsElements(complete("Sum @error(\"unexpected {<caret>\") : \"1\" ;"), "value", "line", "expected_list")
        assertEmpty(complete("Sum : \"{<caret>\" ;"))
    }

    fun testIncludes() {
        myFixture.addFileToProject("grammar/lexemes.pp3", "%token T_A a")
        myFixture.addFileToProject("grammar/rules.pp3", "A : <T_A> ;")
        myFixture.configureFromExistingVirtualFile(
            myFixture.addFileToProject("main.pp3", "%include <caret>").virtualFile,
        )

        assertSameElements(
            myFixture.completeBasic().map { it.lookupString },
            "grammar/lexemes", "grammar/rules",
        )
    }

    // -------------------------------------------------------------------------
    //  Navigation
    // -------------------------------------------------------------------------

    fun testDeclarationsOfSiblingFilesAreSeen() {
        myFixture.addFileToProject("grammar/lexemes.pp3", "%fragment DIGIT [0-9]\n%token T_NUMBER (?&DIGIT)++")
        myFixture.addFileToProject("grammar/numbers.pp3", "Number : <T_NUMBER> ;")
        myFixture.addFileToProject("main.pp3", "%include grammar/lexemes\n%include grammar/numbers.pp3\n%include grammar/sums")
        myFixture.addFileToProject("unrelated.pp3", "%token T_OTHER x\nOther : <T_OTHER> ;")
        myFixture.configureFromExistingVirtualFile(
            myFixture.addFileToProject("grammar/sums.pp3", "Sum : Num<caret>ber() ::T_NUMBER:: ;").virtualFile,
        )

        val rule = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()

        assertInstanceOf(rule, Pp3RuleDeclaration::class.java)
        assertEquals("numbers.pp3", rule!!.containingFile.name)

        myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf("T_NUMBER"))

        assertSameElements(myFixture.completeBasic().map { it.lookupString }, "T_NUMBER")
    }

    fun testReferencesAreResolved() {
        myFixture.configureByText(
            "grammar.pp3",
            "%fragment DIGIT [0-9]\n%token T_NUMBER (?&DI<caret>GIT)++\n%pragma root Sum\nSum : <T_NUMBER> ;",
        )

        assertInstanceOf(
            myFixture.getReferenceAtCaretPositionWithAssertion().resolve(),
            Pp3FragmentDeclaration::class.java,
        )

        myFixture.configureByText("grammar.pp3", "%token a:T_A a\n%token b:T_A b\nSum : <T_<caret>A> ;")

        val reference = myFixture.getReferenceAtCaretPositionWithAssertion() as PsiPolyVariantReference

        assertEquals(2, reference.multiResolve(false).size)
        assertInstanceOf(reference.multiResolve(false)[0].element, Pp3TokenDeclaration::class.java)
    }

    fun testRename() {
        myFixture.configureByText(
            "grammar.pp3",
            "%fragment DIGIT [0-9]\n%token T_NUM<caret>BER (?&DIGIT)++\n%pragma root Sum\nSum : <T_NUMBER> (::T_NUMBER::)* Sum()? ;",
        )
        myFixture.renameElementAtCaret("T_INT")
        myFixture.checkResult(
            "%fragment DIGIT [0-9]\n%token T_INT (?&DIGIT)++\n%pragma root Sum\nSum : <T_INT> (::T_INT::)* Sum()? ;",
        )

        myFixture.configureByText(
            "grammar.pp3",
            "%fragment DI<caret>GIT [0-9]\n%token T_NUMBER (?&DIGIT)++(?&DIGIT)\n%pragma root Sum\nSum : Sum()? ;",
        )
        myFixture.renameElementAtCaret("D")
        myFixture.checkResult(
            "%fragment D [0-9]\n%token T_NUMBER (?&D)++(?&D)\n%pragma root Sum\nSum : Sum()? ;",
        )

        myFixture.configureByText("grammar.pp3", "%pragma root Sum\nS<caret>um : Sum()? ;")
        myFixture.renameElementAtCaret("Total")
        myFixture.checkResult("%pragma root Total\nTotal : Total()? ;")
    }

    // -------------------------------------------------------------------------
    //  Highlighting
    // -------------------------------------------------------------------------

    fun testHighlightingReportsNothingInValidGrammar() {
        myFixture.configureByText(
            "grammar.pp3",
            "%fragment DIGIT [0-9]\n%token T_NUMBER (?&DIGIT)++\\.\nSum @error(\"unexpected {value}\") : <T_NUMBER> Sum()? /a|b/ ;",
        )
        myFixture.checkHighlighting()
    }

    // -------------------------------------------------------------------------
    //  PHP
    // -------------------------------------------------------------------------

    fun testReducerVariableLeadsToItsRule() {
        myFixture.configureByText(
            "grammar.pp3",
            "Number -> { \$value = \$chil<caret>dren->value; return \$value; } : \"1\" ;",
        )

        // What the reducer is given is declared nowhere in the grammar
        val implicit = GotoDeclarationAction.findAllTargetElements(project, myFixture.editor, myFixture.caretOffset)

        assertEquals(listOf("Number"), implicit.map { it.text })
        assertInstanceOf(implicit.single().parent, Pp3RuleDeclaration::class.java)

        // What the reducer declares itself is found where it is written
        myFixture.editor.caretModel.moveToOffset(myFixture.file.text.lastIndexOf("\$value") + 2)

        val local = GotoDeclarationAction.findAllTargetElements(project, myFixture.editor, myFixture.caretOffset)

        assertEquals(myFixture.file, local.single().containingFile)
    }

    fun testReducerIsPhp() {
        val php = Language.findLanguageByID("PHP")

        myFixture.configureByText(
            "grammar.pp3",
            "%lexer php -> { new Php<caret>Lexer() }\nNumber -> { return (int) \$children->value; } : \"1\" ;",
        )

        val manager = InjectedLanguageManager.getInstance(project)

        // Note: The file of the fixture is the one the caret stands in, which
        //       is the injected one here.
        val lexer = myFixture.file
        val grammar = manager.getTopLevelFile(lexer)
        val reducer = manager.findInjectedElementAt(grammar, grammar.text.indexOf("children"))?.containingFile

        assertEquals(php, lexer.language)
        assertEquals("<?php return  new PhpLexer() ;", lexer.text)
        assertInstanceOf(grammar, Pp3File::class.java)
        assertEquals(php, reducer?.language)
        assertTrue(reducer!!.text.endsWith("{ return (int) \$children->value; }}"))

        // Note: Nothing of the code is reported, so the variables a reducer is
        //       given are known to PHP.
        myFixture.checkHighlighting()
    }

    private fun configureWithParsers(grammar: String) {
        val contract = "\\Phplrt\\Contracts\\Parser\\ParserInterface"
        val parse = "public function parse(\$source): mixed { return null; }"

        myFixture.addFileToProject(
            "vendor/phplrt/contracts.php",
            "<?php namespace Phplrt\\Contracts\\Parser; interface ParserInterface { public function parse(\$source): mixed; }",
        )
        myFixture.addFileToProject(
            "vendor/phplrt/compiler.php",
            "<?php namespace Phplrt\\Compiler; final class PP3Parser implements $contract { $parse public function vendorOnly(): void {} }",
        )
        myFixture.addFileToProject(
            "runtime.php",
            "<?php namespace Phplrt\\Parser; final class Parser implements $contract { $parse public function runtimeOnly(): void {} }",
        )
        myFixture.addFileToProject(
            "src/Json.php",
            "<?php namespace App; class CompiledJsonParser implements $contract { public const Value = 1; $parse }\n" +
                "final class JsonParser extends CompiledJsonParser {\n" +
                "    protected function number(string \$raw): int { return (int) \$raw; }\n" +
                "    public static function create(): static { return new static(); }\n" +
                "}",
        )
        myFixture.addFileToProject(
            "other/Other.php",
            "<?php namespace Other; final class OtherParser implements $contract { $parse public function other(): int { return 1; } }",
        )
        myFixture.configureFromExistingVirtualFile(myFixture.addFileToProject("src/grammar.pp3", grammar).virtualFile)
    }

    fun testReducerIsMethodOfProjectParsers() {
        configureWithParsers("Number -> { return \$this-><caret>; } : \"1\" ;")

        val members = myFixture.completeBasic().map { it.lookupString }

        // Every parser written in the project is one the grammar may be compiled into
        assertContainsElements(members, "number", "other", "parse")
        assertDoesntContain(members, "runtimeOnly", "vendorOnly")
    }

    fun testReducerRefersToParserItIsCompiledInto() {
        configureWithParsers(
            "Number -> {\n" +
                "    self::create();\n" +
                "    static::create();\n" +
                "    return \$this->number(\$children->value) + self::Value + \$this->other();\n" +
                "}\n  : \"1\" ;",
        )

        myFixture.enableInspections(
            com.jetbrains.php.lang.inspections.PhpUndefinedMethodInspection::class.java,
            com.jetbrains.php.lang.inspections.PhpUndefinedClassConstantInspection::class.java,
            com.jetbrains.php.lang.inspections.PhpUndefinedVariableInspection::class.java,
        )
        myFixture.checkHighlighting()
    }

    fun testThisLeadsToProjectParsers() {
        configureWithParsers("Number -> { return \$th<caret>is->parse(1); } : \"1\" ;")

        val targets = GotoDeclarationAction.findAllTargetElements(project, myFixture.editor, myFixture.caretOffset)

        assertEquals(
            listOf("\\App\\JsonParser", "\\Other\\OtherParser"),
            targets.map { (it as com.jetbrains.php.lang.psi.elements.PhpClass).fqn },
        )
    }
}
