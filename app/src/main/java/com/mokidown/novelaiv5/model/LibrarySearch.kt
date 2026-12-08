package com.mokidown.novelaiv5.model

import java.text.Normalizer
import java.util.Locale

internal class LibrarySearch(query: String) {
    private val text = query.trim().lowercase(Locale.ROOT)
    val isActive: Boolean
        get() = text.isNotEmpty()

    private val rating = Normalizer.normalize(text, Normalizer.Form.NFKC)
        .trimEnd('.', '。', '*')
        .replace(ratingSeparators, "")
        .uppercase(Locale.ROOT)
        .let { code -> RatingLevel.entries.firstOrNull { it.code.replace("-", "") == code } }

    fun isDocumentVisible(document: Naiv5Document): Boolean = when (document.visibility) {
        DocumentVisibility.ALWAYS -> true
        DocumentVisibility.SEARCH_ONLY -> isActive
        DocumentVisibility.HIDDEN -> false
    }

    fun matchesDocument(document: Naiv5Document): Boolean {
        if (!isDocumentVisible(document)) return false
        if (!isActive) return true
        if (document.search.mode == SearchMode.NONE) return false
        if (document.search.mode == SearchMode.ALL) {
            return rating?.let { document.rating.level == it }
                ?: matchesFields(document, SearchField.entries.toSet(), includeExtras = true)
        }
        return matchesFields(document, document.search.fields, includeExtras = false)
    }

    fun matchesSlideDocument(document: Naiv5Document): Boolean {
        if (!isDocumentVisible(document)) return false
        if (!isActive) return true
        if (document.search.mode == SearchMode.NONE) return false
        if (document.search.mode == SearchMode.ALL) {
            return rating != null || matchesFields(document, SearchField.entries.toSet(), includeExtras = true)
        }
        return matchesFields(document, document.search.fields, includeExtras = false)
    }

    fun matchesImage(rating: RatingLevel): Boolean = this.rating == null || this.rating == rating

    fun matchesText(document: Naiv5Document): Boolean =
        matchesSlideDocument(document)

    private fun matchesFields(
        document: Naiv5Document,
        fields: Set<SearchField>,
        includeExtras: Boolean,
    ): Boolean {
        if (text.isEmpty()) return true
        if (SearchField.TAGS in fields && document.tags.any { it.contains(text, ignoreCase = true) }) {
            return true
        }
        if (SearchField.FILENAME in fields) {
            val stem = document.fileName.removeSuffix(".naiv5").removeSuffix(".NAIV5")
            if (document.fileName.contains(text, ignoreCase = true) || stem.contains(text, ignoreCase = true)) {
                return true
            }
        }
        if (SearchField.TITLE in fields && document.title.contains(text, ignoreCase = true)) {
            return true
        }
        if (SearchField.NOTE in fields && document.note.contains(text, ignoreCase = true)) {
            return true
        }
        if (SearchField.PROMPT in fields && document.prompts.any { prompt ->
                prompt.positive.contains(text, ignoreCase = true) ||
                    prompt.negative.contains(text, ignoreCase = true) ||
                    prompt.description.contains(text, ignoreCase = true) ||
                    prompt.characters.any { ch ->
                        ch.prompt.contains(text, ignoreCase = true) ||
                            ch.negative.contains(text, ignoreCase = true)
                    }
            }
        ) {
            return true
        }
        if (includeExtras && (
                document.packName.contains(text, ignoreCase = true) ||
                    document.images.any { it.caption.contains(text, ignoreCase = true) }
                )
        ) {
            return true
        }
        return false
    }

    private companion object {
        val ratingSeparators = Regex("""[\s\p{Pd}_]+""")
    }
}
