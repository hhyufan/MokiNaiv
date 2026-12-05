package com.mokidown.novelaiv5.model

import java.text.Normalizer
import java.util.Locale

internal class LibrarySearch(query: String) {
    private val text = query.trim().lowercase(Locale.ROOT)
    private val rating = Normalizer.normalize(text, Normalizer.Form.NFKC)
        .trimEnd('.', '。', '*')
        .replace(ratingSeparators, "")
        .uppercase(Locale.ROOT)
        .let { code -> RatingLevel.entries.firstOrNull { it.code.replace("-", "") == code } }

    fun matchesDocument(document: Naiv5Document): Boolean =
        rating?.let { document.rating.level == it } ?: matchesText(document)

    fun matchesImage(rating: RatingLevel): Boolean = this.rating == null || this.rating == rating

    fun matchesText(document: Naiv5Document): Boolean =
        rating != null || text.isEmpty() ||
            document.displayTitle.contains(text, ignoreCase = true) ||
            document.packName.contains(text, ignoreCase = true) ||
            document.note.contains(text, ignoreCase = true) ||
            document.prompts.any {
                it.positive.contains(text, ignoreCase = true) || it.negative.contains(text, ignoreCase = true)
            } ||
            document.images.any { it.caption.contains(text, ignoreCase = true) }

    private companion object {
        val ratingSeparators = Regex("""[\s\p{Pd}_]+""")
    }
}
