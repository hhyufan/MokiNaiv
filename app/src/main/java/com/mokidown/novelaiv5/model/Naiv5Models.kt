package com.mokidown.novelaiv5.model

import kotlinx.serialization.Serializable

@Serializable
enum class RatingLevel(
    val code: String,
    val mark: String,
    val label: String,
    val rank: Int,
    val colorHex: Long,
) {
    G("G", "G", "G · 全年龄", 0, 0xFF22C55E),
    R_12("R-12", "12", "R-12 · 轻度", 1, 0xFF3B82F6),
    R_15("R-15", "15", "R-15 · 青年向", 2, 0xFFF59E0B),
    R_18("R-18", "18", "R-18 · 成人向", 3, 0xFFEF4444),
    R_18G("R-18G", "18G", "R-18G · 猎奇向", 4, 0xFFBE123C);

    companion object {
        fun normalize(raw: String?, fallback: RatingLevel? = G): RatingLevel? {
            val cleaned = (raw ?: "").trim().uppercase().replace(Regex("\\s+"), "")
            if (cleaned.isEmpty()) return fallback
            return when (cleaned) {
                "G", "ALL", "GENERAL", "SFW" -> G
                "R-12", "R12", "PG-13", "PG13" -> R_12
                "R-15", "R15", "SENSITIVE" -> R_15
                "R-18", "R18", "NSFW", "EXPLICIT", "QUESTIONABLE" -> R_18
                "R-18G", "R18G" -> R_18G
                else -> fallback
            }
        }
    }
}

@Serializable
data class FileRating(
    val level: RatingLevel = RatingLevel.G,
    val stars: Int = 0,
) {
    val displayText: String
        get() = level.code + "*".repeat(stars.coerceIn(0, 2))
}

@Serializable
data class FileRatingVisibility(
    val hidden: Boolean,
    val imageRatingLimit: RatingLevel,
)

data class NewDocumentDraft(
    val title: String,
    val botSource: String,
    val rating: RatingLevel,
    val note: String,
)

@Serializable
data class Naiv5Character(
    val index: Int,
    val position: String = "",
    val prompt: String = "",
    val negative: String = "",
)

@Serializable
data class Naiv5Prompt(
    val params: Map<String, String> = emptyMap(),
    val positive: String = "",
    val negative: String = "",
    val characters: List<Naiv5Character> = emptyList(),
    val description: String = "",
)

@Serializable
data class Naiv5Image(
    val id: String,
    val caption: String = "",
    val rating: RatingLevel = RatingLevel.G,
    val sourceRef: String,
    val localPath: String? = null,
    val lineIndex: Int = -1,
)

@Serializable
data class Naiv5Document(
    val id: String,
    val packId: String,
    val packName: String,
    val fileName: String,
    val relativePath: String = "",
    val title: String = "",
    val rating: FileRating = FileRating(),
    val note: String = "",
    val prompts: List<Naiv5Prompt> = emptyList(),
    val images: List<Naiv5Image> = emptyList(),
    val rawContent: String = "",
    val importedAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
) {
    val displayTitle: String
        get() = title.ifBlank { fileName.removeSuffix(".naiv5").removeSuffix(".NAIV5").ifBlank { "MokiNaiv" } }
}

@Serializable
data class PromptPack(
    val id: String,
    val name: String,
    val sourceType: String, // "zip", "files", "folder", "demo", "created"
    val importedAt: Long = System.currentTimeMillis(),
    val documentCount: Int = 0,
    val imageCount: Int = 0,
    val archiveSha256: String? = null,
)

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

@Serializable
data class AppSettings(
    val maxRatingLevel: RatingLevel = RatingLevel.R_15,
    val showRedactedPlaceholders: Boolean = false,
    val slideshowIntervalSec: Int = 5,
    val slideshowLoop: Boolean = true,
    val keepScreenOn: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

data class SlideItem(
    val id: String,
    val documentId: String,
    val documentTitle: String,
    val packName: String,
    val fileRating: FileRating,
    val image: Naiv5Image,
    val effectiveImageLimit: RatingLevel,
    val isAllowed: Boolean,
    val primaryPrompt: Naiv5Prompt?,
    val mergedPositive: String,
    val mergedNegative: String,
    val drawCommand: String,
    val note: String,
)
