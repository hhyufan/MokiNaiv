package com.mokidown.novelaiv5

import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.LibrarySearch
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.RatingLevel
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
}
