package org.phplrt.intellij.highlighting

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import org.phplrt.intellij.Pp3Icons
import javax.swing.Icon

class Pp3ColorSettingsPage : ColorSettingsPage {
    override fun getDisplayName(): String = "Phplrt Grammar"

    override fun getIcon(): Icon = Pp3Icons.FILE

    override fun getHighlighter(): SyntaxHighlighter = Pp3SyntaxHighlighter()

    override fun getAttributeDescriptors(): Array<AttributesDescriptor> = DESCRIPTORS

    override fun getColorDescriptors(): Array<ColorDescriptor> = ColorDescriptor.EMPTY_ARRAY

    override fun getAdditionalHighlightingTagToDescriptorMap(): Map<String, TextAttributesKey> = TAGS

    override fun getDemoText(): String = """
        /**
         * A grammar of sums
         */
        %include grammar/lexemes

        %pragma root Sum

        %fragment <fragment>DIGIT</fragment>  [0-9]

        // Any space char should be ignored
        %skip  *:T_WHITESPACE  <escape>\s</escape>++
        %token T_NUMBER        (?&<fragment>DIGIT</fragment>)++
        %token T_PLUS          <escape>\+</escape>
        %token T_QUOTE         "  -> state(string), channel(strings)
        %token string:T_TEXT   [^"]++

        /* The sentences */
        #<rule>Sum</rule> @error("unexpected <placeholder>{value}</placeholder>, a number is expected")
          : <ruleRef>Number</ruleRef>() (::<tokenRef>T_PLUS</tokenRef>:: <ruleRef>Number</ruleRef>()){1,5}
          | "-" ~ /and|or/ !<<tokenRef>T_NUMBER</tokenRef>>
          ;

        <rule>Number</rule> -> { return (int) <variable>${'$'}children</variable>->value; }
          : <<tokenRef>T_NUMBER</tokenRef>>
          ;
    """.trimIndent()

    private companion object {
        val DESCRIPTORS = arrayOf(
            AttributesDescriptor("Comments//Line comment", Pp3Colors.LINE_COMMENT),
            AttributesDescriptor("Comments//Block comment", Pp3Colors.BLOCK_COMMENT),
            AttributesDescriptor("Comments//Documentation comment", Pp3Colors.DOC_COMMENT),
            AttributesDescriptor("Directives//Directive", Pp3Colors.DIRECTIVE),
            AttributesDescriptor("Directives//Setting name", Pp3Colors.SETTING),
            AttributesDescriptor("Directives//Setting value", Pp3Colors.SETTING_VALUE),
            AttributesDescriptor("Directives//Included path", Pp3Colors.INCLUDE_PATH),
            AttributesDescriptor("Tokens//Token declaration", Pp3Colors.TOKEN_DECLARATION),
            AttributesDescriptor("Tokens//Token reference", Pp3Colors.TOKEN_REFERENCE),
            AttributesDescriptor("Tokens//Fragment", Pp3Colors.FRAGMENT),
            AttributesDescriptor("Tokens//State and channel", Pp3Colors.STATE),
            AttributesDescriptor("Tokens//Action", Pp3Colors.ACTION),
            AttributesDescriptor("Tokens//Expression", Pp3Colors.PATTERN),
            AttributesDescriptor("Tokens//Escaped character", Pp3Colors.PATTERN_ESCAPE),
            AttributesDescriptor("Rules//Rule declaration", Pp3Colors.RULE_DECLARATION),
            AttributesDescriptor("Rules//Rule reference", Pp3Colors.RULE_REFERENCE),
            AttributesDescriptor("Rules//Annotation", Pp3Colors.ANNOTATION),
            AttributesDescriptor("Rules//String", Pp3Colors.STRING),
            AttributesDescriptor("Rules//Message placeholder", Pp3Colors.PLACEHOLDER),
            AttributesDescriptor("Rules//Number", Pp3Colors.NUMBER),
            AttributesDescriptor("Reducers//Variable given by the compiler", Pp3Colors.REDUCER_VARIABLE),
            AttributesDescriptor("Braces and Operators//Operator", Pp3Colors.OPERATOR),
            AttributesDescriptor("Braces and Operators//Parentheses", Pp3Colors.PARENTHESES),
            AttributesDescriptor("Braces and Operators//Braces", Pp3Colors.BRACES),
            AttributesDescriptor("Braces and Operators//Comma", Pp3Colors.COMMA),
            AttributesDescriptor("Braces and Operators//Semicolon", Pp3Colors.SEMICOLON),
            AttributesDescriptor("Bad character", Pp3Colors.BAD_CHARACTER),
        )

        val TAGS = mapOf(
            "fragment" to Pp3Colors.FRAGMENT,
            "escape" to Pp3Colors.PATTERN_ESCAPE,
            "rule" to Pp3Colors.RULE_DECLARATION,
            "ruleRef" to Pp3Colors.RULE_REFERENCE,
            "tokenRef" to Pp3Colors.TOKEN_REFERENCE,
            "placeholder" to Pp3Colors.PLACEHOLDER,
            "variable" to Pp3Colors.REDUCER_VARIABLE,
        )
    }
}
