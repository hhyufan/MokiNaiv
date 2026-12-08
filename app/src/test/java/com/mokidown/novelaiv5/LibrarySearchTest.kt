package com.mokidown.novelaiv5

import com.mokidown.novelaiv5.model.DocumentVisibility
import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.LibrarySearch
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.Naiv5Prompt
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SearchField
import com.mokidown.novelaiv5.model.SearchMode
import com.mokidown.novelaiv5.model.SearchPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchTest {
    @Test
    fun ratingAliasesMatchExactlyInDocumentAndImageViews() {
        val documents = RatingLevel.entries.map { rating ->
            Naiv5Document(
                id = rating.code,
                packId = "pack",
                packName = "Search test",
                fileName = "R18G mentioned in every title.naiv5",
                rating = FileRating(rating, stars = 1),
            )
        }
        val aliases = mapOf(
            RatingLevel.G to listOf("g", "G"),
            RatingLevel.R_12 to listOf("r12", "R‑12"),
            RatingLevel.R_15 to listOf("r15", "R-15"),
            RatingLevel.R_18 to listOf("r18", "R-18"),
            RatingLevel.R_18G to listOf("r18g", "R18G", "r18-G", "Ｒ１８Ｇ。"),
        )
        aliases.forEach { (expected, queries) ->
            queries.forEach { query ->
                val search = LibrarySearch(query)
                assertEquals(query, listOf(expected), documents.filter(search::matchesDocument).map { it.rating.level })
                assertEquals(query, listOf(expected), RatingLevel.entries.filter(search::matchesImage))
            }
        }
        assertTrue(LibrarySearch("mentioned").matchesDocument(documents.first()))
        assertFalse(LibrarySearch("missing").matchesDocument(documents.first()))
    }

    @Test
    fun visibilityControlsBrowseAndSearchPresence() {
        val alwaysDoc = Naiv5Document(
            id = "always",
            packId = "p",
            packName = "pack",
            fileName = "always.naiv5",
            visibility = DocumentVisibility.ALWAYS,
            tags = listOf("猫咪"),
        )
        val searchOnlyDoc = Naiv5Document(
            id = "search-only",
            packId = "p",
            packName = "pack",
            fileName = "secret.naiv5",
            visibility = DocumentVisibility.SEARCH_ONLY,
            tags = listOf("足控"),
        )
        val hiddenDoc = Naiv5Document(
            id = "hidden",
            packId = "p",
            packName = "pack",
            fileName = "hidden.naiv5",
            visibility = DocumentVisibility.HIDDEN,
            tags = listOf("伏床"),
        )

        val idle = LibrarySearch("")
        assertTrue(idle.matchesDocument(alwaysDoc))
        assertFalse(idle.matchesDocument(searchOnlyDoc))
        assertFalse(idle.matchesDocument(hiddenDoc))
        assertFalse(idle.matchesSlideDocument(searchOnlyDoc))
        assertFalse(idle.matchesSlideDocument(hiddenDoc))

        assertTrue(LibrarySearch("足控").matchesDocument(searchOnlyDoc))
        assertTrue(LibrarySearch("足控").matchesSlideDocument(searchOnlyDoc))
        assertFalse(LibrarySearch("伏床").matchesDocument(hiddenDoc))
        assertFalse(LibrarySearch("hidden").matchesDocument(hiddenDoc))
    }

    @Test
    fun searchPolicyRestrictsMatchFieldsAcrossTagsFilenameTitlePromptAndNote() {
        val doc = Naiv5Document(
            id = "scoped",
            packId = "p",
            packName = "包名关键字",
            fileName = "文件名关键字.naiv5",
            title = "标题关键字",
            note = "备注关键字",
            tags = listOf("猫咪", "足控", "伏床"),
            prompts = listOf(Naiv5Prompt(positive = "1girl, 正文关键字", negative = "负向关键字")),
            search = SearchPolicy(SearchMode.CUSTOM, setOf(SearchField.TAGS, SearchField.TITLE)),
        )

        assertTrue(LibrarySearch("猫咪").matchesDocument(doc))
        assertTrue(LibrarySearch("标题关键字").matchesDocument(doc))
        assertFalse(LibrarySearch("文件名关键字").matchesDocument(doc))
        assertFalse(LibrarySearch("正文关键字").matchesDocument(doc))
        assertFalse(LibrarySearch("备注关键字").matchesDocument(doc))
        assertFalse(LibrarySearch("包名关键字").matchesDocument(doc))

        val titleWithoutExplicitTitle = Naiv5Document(
            id = "no-title",
            packId = "p",
            packName = "pack",
            fileName = "只有文件名.naiv5",
            title = "",
            search = SearchPolicy(SearchMode.CUSTOM, setOf(SearchField.TITLE)),
        )
        assertFalse(LibrarySearch("只有文件名").matchesDocument(titleWithoutExplicitTitle))

        val noneDoc = doc.copy(search = SearchPolicy.NONE)
        assertFalse(LibrarySearch("猫咪").matchesDocument(noneDoc))
        assertFalse(LibrarySearch("G").matchesDocument(noneDoc))
        assertTrue(LibrarySearch("").matchesDocument(noneDoc))

        val promptNoteDoc = doc.copy(search = SearchPolicy(SearchMode.CUSTOM, setOf(SearchField.PROMPT, SearchField.NOTE)))
        assertTrue(LibrarySearch("正文关键字").matchesDocument(promptNoteDoc))
        assertTrue(LibrarySearch("负向关键字").matchesDocument(promptNoteDoc))
        assertTrue(LibrarySearch("备注关键字").matchesDocument(promptNoteDoc))
        assertFalse(LibrarySearch("猫咪").matchesDocument(promptNoteDoc))
    }
}
