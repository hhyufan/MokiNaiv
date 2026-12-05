package com.mokidown.novelaiv5

import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.parser.Naiv5Parser
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentSourceTest {
    @Test
    fun createdSourceKeepsBotPromptsAndUsesFormMetadata() {
        val source = Naiv5Parser.buildDocumentSource(
            draft = NewDocumentDraft(
                title = "图书馆",
                botSource = """
                    @title: old
                    @rating: G
                    @note: old note

                    novelaiv5 draw --steps 24 afternoon light -n "blurry"
                """.trimIndent(),
                rating = RatingLevel.R_18G,
                note = "图书馆\n窗边",
            ),
            images = listOf("窗边[参考] | 一" to "images/1.png"),
        )

        val parsed = Naiv5Parser.parseDocument(source, "study.naiv5")
        assertEquals("图书馆", parsed.title)
        assertEquals("图书馆 窗边", parsed.note)
        assertEquals(RatingLevel.R_18G, parsed.rating.level)
        assertEquals("afternoon light", parsed.prompts.single().positive)
        assertEquals("blurry", parsed.prompts.single().negative)
        val image = parsed.images.single()
        assertEquals(RatingLevel.R_18G, image.rating)
        assertEquals("images/1.png", image.sourceRef)
    }
}
