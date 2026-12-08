package com.mokidown.novelaiv5

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.mokidown.novelaiv5.parser.PromptBilingual
import com.mokidown.novelaiv5.parser.PromptLanguage
import com.mokidown.novelaiv5.parser.TranslationQuery
import com.mokidown.novelaiv5.ui.components.inlinePromptText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PromptBilingualTest {
    @Test
    fun inlineTranslationUsesPhysicalPromptLinesAndLeavesMetadataOut() {
        val source = """
            @title: 长发
            > 说明: 微笑
            novelaiv5 draw --steps 28 1.2::长发::
            牵手 -n "模糊
            水印"
            Character 1: 微笑
            Description: 图像说明
            ![长发](example.png)
            [settings]
            size = Portrait
            [base]
            长发
            [character 2]
            source#牵手 -n "水印"
            [uc]
            模糊
        """.trimIndent()

        val draft = PromptBilingual.parseDraft(source)
        assertEquals(
            mapOf(
                2 to listOf("1.2::长发::"), 3 to listOf("牵手", "模糊"), 4 to listOf("水印"),
                5 to listOf("微笑"), 6 to listOf("图像说明"), 11 to listOf("长发"),
                13 to listOf("source#牵手", "水印"),
                15 to listOf("模糊"),
            ),
            draft.sourceLines,
        )
        assertEquals(2, draft.prompts.size)
    }

    @Test
    fun inlineRowsMapCaretBackToSourceAcrossNewlinesAndEndOfFile() {
        val source = "长发\r\nsmile\n\n水印"
        val output = inlinePromptText(
            AnnotatedString(source), mapOf(0 to "long hair", 1 to "微笑", 3 to "watermark"), SpanStyle(),
        )
        assertEquals("长发\n  ↳ long hair\r\nsmile\n  ↳ 微笑\n\n水印\n  ↳ watermark", output.text.text)
        val offsets = output.offsetMapping
        for (offset in 0..source.length) {
            assertEquals(offset, offsets.transformedToOriginal(offsets.originalToTransformed(offset)))
        }
        assertEquals(2, offsets.originalToTransformed(2))
        assertEquals(2, offsets.transformedToOriginal(output.text.indexOf("long hair") + 3))
        assertEquals(source.length, offsets.transformedToOriginal(output.text.length))
    }

    @Test
    fun englishCommandKeepsMultilineTextLiteralAndAcceptsPluralCharacterHeaders() {
        val source = """
            novelaiv5 draw --steps 28
            长发
            Characters #2: 微笑
            Description: 蓝天
            Text:
            春天来信

            请回信
            -n "模糊"
        """.trimIndent()
        val draft = PromptBilingual.parseDraft(source)
        val prompt = draft.prompts.single()
        assertEquals(2, prompt.characters.single().index)
        assertEquals(listOf("蓝天"), draft.sourceLines[3])
        assertNull(draft.sourceLines[5])
        assertNull(draft.sourceLines[7])
        assertEquals(listOf("模糊"), draft.sourceLines[8])
        assertEquals(
            "novelaiv5 draw --steps 28 long hair, smile blue sky\nText:\n春天来信\n\n请回信 -n \"blurry\"",
            PromptBilingual.englishCommand(prompt, emptyMap()),
        )
    }

    @Test
    fun offlineTagComparisonRetainsPromptSyntaxAndLiterals() {
        assertEquals(
            "1.2::长发::, [微笑], source#拥抱, artist:例子",
            PromptBilingual.counterpart("1.2::long hair::, [smile], source#hug, artist:例子", emptyMap()),
        )
        assertEquals(
            "1.2::long hair::, [smile], mutual#holding_hands, artist:demo",
            PromptBilingual.counterpart("1.2::长发::， [微笑], mutual#牵手, artist:demo", emptyMap()),
        )
        val text = "Text: 春天来信"
        assertEquals(emptyList<TranslationQuery>(), PromptBilingual.queries(text))
        assertEquals(text, PromptBilingual.counterpart(text, emptyMap()))
    }

    @Test
    fun copyableCommandUsesTranslatedRolesNegativeAndOriginalParameters() {
        val source = """
            @title: 温室
            @note: 保留本地备注
            [settings]
            steps = 28
            size = Portrait
            scale = 5.8
            [base]
            晨光穿过温室
            [character 1 | position: left]
            1.2::长发::，微笑，source#牵手
            [uc]
            模糊，多余的手指
        """.trimIndent()
        val prompt = PromptBilingual.parseDraft(source).prompts.single()
        assertNull(PromptBilingual.englishCommand(prompt, emptyMap()))
        val translations = mapOf(TranslationQuery("晨光穿过温室", PromptLanguage.ENGLISH) to "Morning light crosses the greenhouse.")
        assertEquals(
            """novelaiv5 draw --steps 28 --size Portrait --scale 5.8 Morning light crosses the greenhouse. 1.2::long hair::,smile,source#holding_hands -n "blurry,extra fingers"""".trim(),
            PromptBilingual.englishCommand(prompt, translations),
        )
    }
}
