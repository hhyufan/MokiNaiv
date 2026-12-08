package com.mokidown.novelaiv5

import androidx.compose.ui.graphics.Color
import com.mokidown.novelaiv5.model.AppSettings
import com.mokidown.novelaiv5.model.DocumentVisibility
import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SearchField
import com.mokidown.novelaiv5.model.SearchMode
import com.mokidown.novelaiv5.model.SearchPolicy
import com.mokidown.novelaiv5.model.ThemeMode
import com.mokidown.novelaiv5.parser.DyeKind
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.Naiv5SyntaxHighlighter
import com.mokidown.novelaiv5.parser.NaturalSort
import com.mokidown.novelaiv5.parser.PromptTokenizer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Naiv5ParserTest {

    @Test
    fun parsesRatingStarsAndVisibility() {
        val r18 = Naiv5Parser.readFileRating("@rating: R-18\nnovelaiv5 draw girl")
        assertEquals(RatingLevel.R_18, r18.level)
        assertEquals(0, r18.stars)

        val visHidden = Naiv5Parser.resolveFileRatingVisibility(r18, RatingLevel.R_15)
        assertTrue(visHidden.hidden)

        val r18Double = Naiv5Parser.readFileRating("@rating: R-18**\nnovelaiv5 draw girl")
        assertEquals(RatingLevel.R_18, r18Double.level)
        assertEquals(2, r18Double.stars)

        val visForced = Naiv5Parser.resolveFileRatingVisibility(r18Double, RatingLevel.R_15)
        assertFalse(visForced.hidden)
        assertEquals(RatingLevel.R_18, visForced.imageRatingLimit)
    }

    @Test
    fun parsesBotDrawCommandAndImages() {
        val doc = Naiv5Parser.parseDocument(
            fileName = "test.naiv5",
            text = """
                @title: 雨夜少女
                @rating: R-12
                @note: 测试备注

                novelaiv5 draw --steps 28 --size Portrait --scale 6.0 --cfg-rescale 0.15 A girl in rain, 1.3::neon::, artist:ask -n "lowres, blurry"

                ![霓虹封面 | rating:R-12](assets/cover.png)
                >> image: assets/alt.webp | rating: R-18 | caption: 备用图
            """.trimIndent(),
        )

        assertEquals("雨夜少女", doc.displayTitle)
        assertEquals(RatingLevel.R_12, doc.rating.level)
        assertEquals("测试备注", doc.note)
        assertEquals(1, doc.prompts.size)
        val prompt = doc.prompts.first()
        assertEquals("28", prompt.params["steps"])
        assertEquals("Portrait", prompt.params["size"])
        assertEquals("6.0", prompt.params["scale"])
        assertEquals("0.15", prompt.params["cfg_rescale"])
        assertTrue(prompt.positive.contains("1.3::neon::"))
        assertEquals("lowres, blurry", prompt.negative)

        assertEquals(2, doc.images.size)
        assertEquals("霓虹封面", doc.images[0].caption)
        assertEquals(RatingLevel.R_12, doc.images[0].rating)
        assertEquals("assets/cover.png", doc.images[0].sourceRef)
        assertEquals("备用图", doc.images[1].caption)
        assertEquals(RatingLevel.R_18, doc.images[1].rating)
    }

    @Test
    fun parsesStructuredBracketsAndTokenizesDyeKinds() {
        val doc = Naiv5Parser.parseDocument(
            fileName = "multi.naiv5",
            text = """
                [settings]
                steps = 28
                sampler = Euler Ancestral

                [base]
                Two girls under starry sky, 1.2::glow::, [soft clouds], artist:wlop
                Text: STARRY NIGHT

                [character 1 | position: left]
                Silver hair, source#hug

                [character 2 | position: right]
                Blue ribbon, target#hug

                [uc]
                -0.8::oversaturated::, bad hands
            """.trimIndent(),
        )

        val prompt = doc.prompts.single()
        assertEquals(2, prompt.characters.size)
        assertEquals("left", prompt.characters[0].position)
        val (pos, neg) = Naiv5Parser.mergePromptSections(prompt)
        val tokenized = PromptTokenizer.tokenize("$pos\n$neg")

        assertTrue(DyeKind.POS in tokenized.usedKinds)
        assertTrue(DyeKind.WEAK in tokenized.usedKinds)
        assertTrue(DyeKind.ARTIST in tokenized.usedKinds)
        assertTrue(DyeKind.TEXT in tokenized.usedKinds)
        assertTrue(DyeKind.INTER in tokenized.usedKinds)
        assertTrue(DyeKind.NEG in tokenized.usedKinds)

        val cmd = Naiv5Parser.buildDrawCommand(prompt)
        assertTrue(cmd.startsWith("novelaiv5 draw --steps 28"))
        assertTrue(cmd.contains("-n "))
    }

    @Test
    fun sortsNumberedNaiv5FilesNaturally() {
        val raw = listOf("10-b.naiv5", "93-c.naiv5", "3-a.naiv5", "40-d.naiv5")
        val sorted = raw.sortedWith { a, b -> NaturalSort.compare(a, b) }
        assertEquals(listOf("3-a.naiv5", "10-b.naiv5", "40-d.naiv5", "93-c.naiv5"), sorted)
    }

    @Test
    fun parsesMultiImageR18FileAndInheritsFileRatingWhenImageAltOmitsRating() {
        val doc = Naiv5Parser.parseDocument(
            fileName = "23-group.naiv5",
            text = """
                @rating: R-18

                novelaiv5 draw
                Character: 1girl
                Description: test

                ![23-07-test.png | rating:R-18](./assets/23-07-test.png)
                ![unrated-in-r18.png](./assets/unrated.png)
            """.trimIndent(),
        )
        assertEquals(RatingLevel.R_18, doc.rating.level)
        assertEquals(2, doc.images.size)
        assertEquals(RatingLevel.R_18, doc.images[0].rating)
        assertEquals(RatingLevel.R_18, doc.images[1].rating)
    }

    @Test
    fun appSettingsDefaultsToFollowSystemAndPersistsThemeMode() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val legacy = json.decodeFromString<AppSettings>("""{"maxRatingLevel":"R_15"}""")
        assertEquals(ThemeMode.SYSTEM, legacy.themeMode)

        val dark = legacy.copy(themeMode = ThemeMode.DARK)
        val roundTrip = json.decodeFromString<AppSettings>(json.encodeToString(dark))
        assertEquals(ThemeMode.DARK, roundTrip.themeMode)
    }

    @Test
    fun updatesDocumentAndImageRatingsInSource() {
        val rawWithoutRating = """
            @title: 夜景
            novelaiv5 draw night sky
            ![封面](assets/cover.png)
            >> image: assets/alt.png | caption: 备用
        """.trimIndent()

        val parsed = Naiv5Parser.parseDocument(rawWithoutRating, "night.naiv5")
        assertEquals(2, parsed.images.size)
        val initialLine0 = parsed.images[0].lineIndex

        val (afterDoc, shiftedImages) = Naiv5Parser.withUpdatedDocumentRating(
            rawContent = parsed.rawContent,
            rating = FileRating(RatingLevel.R_15, stars = 2),
            images = parsed.images,
        )
        assertTrue(afterDoc.contains("@rating: R-15**"))
        assertEquals(initialLine0 + 1, shiftedImages[0].lineIndex)

        val afterImg0 = Naiv5Parser.withUpdatedImageRating(afterDoc, shiftedImages[0].lineIndex, RatingLevel.R_18)
        val afterImg1 = Naiv5Parser.withUpdatedImageRating(afterImg0, shiftedImages[1].lineIndex, RatingLevel.R_12)
        val reparsed = Naiv5Parser.parseDocument(afterImg1, "night.naiv5")
        assertEquals(RatingLevel.R_15, reparsed.rating.level)
        assertEquals(2, reparsed.rating.stars)
        assertEquals(RatingLevel.R_18, reparsed.images[0].rating)
        assertEquals(RatingLevel.R_12, reparsed.images[1].rating)

        val (updatedExisting, _) = Naiv5Parser.withUpdatedDocumentRating(
            rawContent = reparsed.rawContent,
            rating = FileRating(RatingLevel.G, stars = 0),
            images = reparsed.images,
        )
        val reparsedAgain = Naiv5Parser.parseDocument(updatedExisting, "night.naiv5")
        assertEquals(RatingLevel.G, reparsedAgain.rating.level)
        assertEquals(0, reparsedAgain.rating.stars)
        assertEquals(RatingLevel.R_18, reparsedAgain.images[0].rating)
        assertEquals(RatingLevel.R_12, reparsedAgain.images[1].rating)
    }

    @Test
    fun highlightsNaiv5SourceWithMokidownPalette() {
        val sample = """
            @title: 星夜
            @rating: R-15**
            @note: 测试笔记
            novelaiv5 draw --steps 28 1.3::neon::, {bloom}, [soft], artist:wlop, source#hug -n "lowres"
            ![封面 | rating:R-12](./assets/cover.png)
        """.trimIndent()

        val light = Naiv5SyntaxHighlighter.highlight(sample, isDark = false)
        val dark = Naiv5SyntaxHighlighter.highlight(sample, isDark = true)

        assertEquals(sample, light.text)
        assertEquals(sample, dark.text)

        fun spanColorAt(target: String, annotated: androidx.compose.ui.text.AnnotatedString): Color? {
            val idx = annotated.text.indexOf(target)
            assertTrue("Missing $target", idx >= 0)
            return annotated.spanStyles.firstOrNull { idx in it.start until it.end }?.item?.color
        }

        assertEquals(Color(0xFF7C3AED), spanColorAt("@title:", light))
        assertEquals(Color(0xFFC084FC), spanColorAt("@title:", dark))
        assertEquals(Color(0xFF0369A1), spanColorAt("@note:", light))
        assertEquals(Color(0xFF4F46E5), spanColorAt("novelaiv5 draw", light))
        assertEquals(Color(0xFF0F766E), spanColorAt("--steps", light))
        assertEquals(Color(0xFF92400E), spanColorAt("neon", light))
        assertEquals(Color(0xFF9333EA), spanColorAt("artist:wlop", light))
        assertEquals(Color(0xFF059669), spanColorAt("source#hug", light))
        assertEquals(Color(0xFFDC2626), spanColorAt("-n", light))
        assertEquals(Color(0xFFC2410C), spanColorAt("R-12", light))
        assertEquals(Color(0xFF94A3B8), spanColorAt("./assets/cover.png", dark))
    }

    @Test
    fun parsesVisibilitySearchAndTagsDirectives() {
        val defaultDoc = Naiv5Parser.parseDocument(
            fileName = "default.naiv5",
            text = "novelaiv5 draw 1girl",
        )
        assertEquals(DocumentVisibility.ALWAYS, defaultDoc.visibility)
        assertEquals(SearchMode.ALL, defaultDoc.search.mode)
        assertTrue(defaultDoc.tags.isEmpty())

        val doc = Naiv5Parser.parseDocument(
            fileName = "cat.naiv5",
            text = """
                @title: 伏床猫咪
                @rating: R-12
                @visibility: search-only
                @search: tags, title, prompt
                @tags: 猫咪, 足控，伏床
                @tags: 猫咪, 白丝
                @note: 趴在床上

                novelaiv5 draw 1girl, cat
            """.trimIndent(),
        )
        assertEquals(DocumentVisibility.SEARCH_ONLY, doc.visibility)
        assertEquals(SearchMode.CUSTOM, doc.search.mode)
        assertEquals(setOf(SearchField.TAGS, SearchField.TITLE, SearchField.PROMPT), doc.search.fields)
        assertEquals(listOf("猫咪", "足控", "伏床", "白丝"), doc.tags)
        assertEquals(1, doc.prompts.size)
        assertFalse(doc.prompts.first().positive.contains("@visibility"))
        assertFalse(doc.prompts.first().positive.contains("@search"))
        assertFalse(doc.prompts.first().positive.contains("@tags"))

        val hiddenNone = Naiv5Parser.parseDocument(
            fileName = "secret.naiv5",
            text = """
                @visibility: hidden
                @search: none
                novelaiv5 draw secret
            """.trimIndent(),
        )
        assertEquals(DocumentVisibility.HIDDEN, hiddenNone.visibility)
        assertEquals(SearchMode.NONE, hiddenNone.search.mode)
        assertTrue(hiddenNone.search.fields.isEmpty())

        val exported = Naiv5Parser.buildExportSource(doc, emptyList())
        val roundTrip = Naiv5Parser.parseDocument(exported, "cat.naiv5")
        assertEquals(DocumentVisibility.SEARCH_ONLY, roundTrip.visibility)
        assertEquals(doc.search, roundTrip.search)
        assertEquals(doc.tags, roundTrip.tags)

        val built = Naiv5Parser.buildDocumentSource(
            NewDocumentDraft(
                title = "草稿",
                botSource = "novelaiv5 draw 1girl",
                rating = RatingLevel.R_15,
                note = "测试",
                tags = listOf("猫咪", "伏床"),
                visibility = DocumentVisibility.HIDDEN,
                search = SearchPolicy(SearchMode.CUSTOM, setOf(SearchField.TAGS, SearchField.NOTE)),
            ),
            emptyList(),
        )
        val builtParsed = Naiv5Parser.parseDocument(built, "draft.naiv5")
        assertEquals(DocumentVisibility.HIDDEN, builtParsed.visibility)
        assertEquals(setOf(SearchField.TAGS, SearchField.NOTE), builtParsed.search.fields)
        assertEquals(listOf("猫咪", "伏床"), builtParsed.tags)
    }

    @Test
    fun highlightsVisibilitySearchAndTagsDirectives() {
        val sample = """
            @visibility: search-only
            @search: tags, filename, title, prompt, note
            @tags: 猫咪, 足控, 伏床
        """.trimIndent()
        val annotated = Naiv5SyntaxHighlighter.highlight(sample, isDark = false)
        assertEquals(sample, annotated.text)

        fun spanColorAt(target: String): Color? {
            val idx = annotated.text.indexOf(target)
            assertTrue("Missing $target", idx >= 0)
            return annotated.spanStyles.firstOrNull { idx in it.start until it.end }?.item?.color
        }

        assertEquals(Color(0xFF7C3AED), spanColorAt("@visibility:"))
        assertEquals(Color(0xFF0F766E), spanColorAt("search-only"))
        assertEquals(Color(0xFF0F766E), spanColorAt("filename"))
        assertEquals(Color(0xFF0284C7), spanColorAt("猫咪"))
        assertEquals(Color(0xFF0284C7), spanColorAt("伏床"))
    }
}
