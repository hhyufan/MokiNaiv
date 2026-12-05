package com.mokidown.novelaiv5.parser

enum class DyeKind(
    val label: String,
    val colorHex: Long,
) {
    POS("权重强化", 0xFFF59E0B),
    NEG("负权重", 0xFFEF4444),
    WEAK("弱化", 0xFF3B82F6),
    ARTIST("画师", 0xFF8B5CF6),
    INTER("互动", 0xFF10B981),
    TEXT("文字", 0xFFEC4899),
}

data class PromptToken(
    val text: String,
    val dyeKind: DyeKind? = null,
)

data class TokenizedPrompt(
    val tokens: List<PromptToken>,
    val usedKinds: Set<DyeKind>,
)

object PromptTokenizer {

    private val tokenPattern = Regex(
        """(-\d+(?:\.\d+)?::(?:[^:\n]|:(?!:))+::|\d+(?:\.\d+)?::(?:[^:\n]|:(?!:))+::|\([^():\n]+:\s*[0-9.]+\)|\bartist:[a-zA-Z0-9_.\-()]+|\b(?:source|target|mutual)#[a-zA-Z0-9_.-]+|\{[^}\n]+\}|\[[^\]\n]+\]|^Text:.*$)""",
        RegexOption.MULTILINE,
    )

    fun tokenize(text: String): TokenizedPrompt {
        if (text.isEmpty()) return TokenizedPrompt(emptyList(), emptySet())
        val tokens = mutableListOf<PromptToken>()
        val usedKinds = linkedSetOf<DyeKind>()
        var last = 0

        for (match in tokenPattern.findAll(text)) {
            if (match.range.first > last) {
                tokens.add(PromptToken(text.substring(last, match.range.first)))
            }
            val tok = match.value
            val kind = when {
                tok.startsWith("-") -> DyeKind.NEG
                tok.firstOrNull()?.isDigit() == true || tok.startsWith("(") || tok.startsWith("{") -> DyeKind.POS
                tok.startsWith("artist:") -> DyeKind.ARTIST
                tok.startsWith("source#") || tok.startsWith("target#") || tok.startsWith("mutual#") -> DyeKind.INTER
                tok.startsWith("[") -> DyeKind.WEAK
                tok.startsWith("Text:") -> DyeKind.TEXT
                else -> null
            }
            if (kind != null) usedKinds.add(kind)
            tokens.add(PromptToken(tok, kind))
            last = match.range.last + 1
        }
        if (last < text.length) {
            tokens.add(PromptToken(text.substring(last)))
        }
        return TokenizedPrompt(tokens, usedKinds)
    }
}
