package com.mokidown.novelaiv5.model

import java.util.Locale

data class LibrarySelection(val ids: List<String>, val imagesOnly: Boolean = false) {
    internal val keys = ids.toSet()
}

internal fun imageSelectionId(documentId: String, imageId: String) = "$documentId::$imageId"

internal fun exportArchiveName(
    selection: LibrarySelection,
    categoryIds: Set<String>,
    categoryName: String,
    firstTitle: String,
): String {
    val stem = if (categoryIds.isNotEmpty() && selection.keys == categoryIds) {
        safeFileName(categoryName)
    } else {
        "${safeFileName(firstTitle)} 等 ${selection.keys.size} 个文件"
    }
    return "$stem.zip"
}

internal fun safeFileName(name: String): String =
    name.replace(Regex("""[\x00-\x1f<>:"/\\|?*]"""), "_")
        .take(55).trim(' ', '.').trimEnd { it.isHighSurrogate() }.ifBlank { "MokiNaiv" }

internal class ArchiveFileNames {
    private val usedNames = mutableSetOf<String>()

    fun allocate(stem: String, extension: String): String {
        val safeStem = safeFileName(stem).replace('+', '_').replace('%', '_')
        var name = "$safeStem.$extension"
        var number = 2
        while (!usedNames.add(name.lowercase(Locale.ROOT))) {
            name = "$safeStem ($number).$extension"
            number++
        }
        return name
    }
}
