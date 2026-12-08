package com.mokidown.novelaiv5.parser

import com.mokidown.novelaiv5.model.Naiv5Prompt
import java.util.Locale

internal enum class PromptLanguage(val code: String) { ENGLISH("en"), CHINESE("zh-CN") }

internal data class TranslationQuery(val text: String, val target: PromptLanguage)

internal data class PromptGroup(val label: String, val lines: List<String>)

internal data class PromptDraft(val prompts: List<Naiv5Prompt>, val sourceLines: Map<Int, List<String>>)

internal object PromptBilingual {
    private val han = Regex("""\p{sc=Han}""")
    private val latin = Regex("[a-zA-Z]")
    private val textCaption = Regex("""^\s*Text\s*[:：]""", RegexOption.IGNORE_CASE)
    private val separator = Regex(
        """https?://[^\s,\]}>]+|artist:[^:\s,，\[\]{}]+|(?:source|target|mutual)#|-?\d+(?:\.\d+)?::|::|[\[\]{},，、；;【】｛｝]""",
        RegexOption.IGNORE_CASE,
    )
    private val interaction = Regex("(?i)(source|target|mutual)#")
    private val whitespace = Regex("""\s+""")
    private val actionSeparator = Regex("[^a-z0-9_.-]+")
    private val fullWidthSymbols = mapOf('，' to ',', '、' to ',', '；' to ';', '【' to '[', '】' to ']', '｛' to '{', '｝' to '}')

    // Common prompt tags resolve immediately, including while the device is offline.
    private val tags = mapOf(
        "long hair" to "长发", "short hair" to "短发", "black hair" to "黑发",
        "blonde hair" to "金发", "brown hair" to "棕发", "white hair" to "白发",
        "blue eyes" to "蓝眼睛", "green eyes" to "绿眼睛", "red eyes" to "红眼睛",
        "smile" to "微笑", "blush" to "脸红", "open mouth" to "张嘴",
        "looking at viewer" to "看向镜头", "looking back" to "回眸", "closed eyes" to "闭眼",
        "holding hands" to "牵手", "hug" to "拥抱", "sitting" to "坐着", "standing" to "站立",
        "upper body" to "半身", "full body" to "全身", "close-up" to "特写", "from behind" to "背面",
        "blue sky" to "蓝天", "clouds" to "云朵", "sunset" to "日落", "rain" to "雨",
        "night" to "夜晚", "indoors" to "室内", "outdoors" to "室外", "simple background" to "简单背景",
        "sakura" to "樱花", "flower petals" to "花瓣", "soft lighting" to "柔光", "backlighting" to "逆光",
        "cinematic lighting" to "电影感光影", "depth of field" to "景深", "watercolor" to "水彩",
        "ribbon" to "缎带", "white dress" to "白色连衣裙", "cat" to "猫",
        "blurry" to "模糊", "bad anatomy" to "错误的人体结构", "extra fingers" to "多余的手指",
        "watermark" to "水印", "lowres" to "低分辨率", "jpeg artifacts" to "JPEG 压缩痕迹",
    )
    private val englishTags = tags.entries.associate { (english, chinese) -> chinese to english }

    fun parseDraft(source: String): PromptDraft {
        val lines = sortedMapOf<Int, MutableList<String>>()
        val prompts = Naiv5Parser.parsePromptDraft(source) { index, text ->
            lines.getOrPut(index, ::mutableListOf).add(text)
        }
        return PromptDraft(prompts, lines)
    }

    fun groups(prompt: Naiv5Prompt): List<PromptGroup> = buildList {
        fun append(label: String, text: String) {
            val lines = text.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
            if (lines.isNotEmpty()) add(PromptGroup(label, lines))
        }
        append("正向提示词", Naiv5Parser.splitMainAndTextBlock(prompt.positive).first)
        append("画面描述", Naiv5Parser.splitMainAndTextBlock(prompt.description).first)
        append("负向提示词", prompt.negative)
        for (character in prompt.characters) {
            val index = character.index
            append("角色 $index", Naiv5Parser.splitMainAndTextBlock(character.prompt).first)
            append("角色 $index · 负向", character.negative)
        }
    }

    fun queries(line: String): List<TranslationQuery> {
        return parts(line, comparisonTarget(line)).mapNotNull { it.query }
    }

    fun containsChinese(prompt: Naiv5Prompt): Boolean =
        groups(prompt).any { group -> group.lines.any { parts(it, PromptLanguage.ENGLISH).any { part -> part.query != null } } }

    fun lookup(query: TranslationQuery): String? = when (query.target) {
        PromptLanguage.ENGLISH -> englishTags[query.text]
        PromptLanguage.CHINESE -> tags[query.text.lowercase(Locale.ROOT).replace('_', ' ')]
    }

    fun counterpart(line: String, translations: Map<TranslationQuery, String>): String? {
        return render(line, comparisonTarget(line), translations, complete = false)
    }

    fun inlineCounterpart(line: String, translations: Map<TranslationQuery, String>): String? =
        render(line, comparisonTarget(line), translations)

    private fun comparisonTarget(line: String): PromptLanguage =
        if (parts(line, PromptLanguage.ENGLISH).any { it.query != null }) PromptLanguage.ENGLISH
        else PromptLanguage.CHINESE

    fun englishCommand(prompt: Naiv5Prompt, translations: Map<TranslationQuery, String>): String? {
        val (positive, negative) = Naiv5Parser.mergePromptSections(prompt)
        val enPositive = englishPositive(positive, translations) ?: return null
        val enDescription = englishPositive(prompt.description, translations) ?: return null
        if (enPositive.isBlank() && enDescription.isBlank()) return null
        val enNegative = englishField(negative, translations) ?: return null
        return Naiv5Parser.buildDrawCommand(
            prompt.copy(
                positive = enPositive,
                negative = enNegative,
                description = enDescription,
                characters = emptyList(),
            ),
        )
    }

    private fun englishPositive(text: String, translations: Map<TranslationQuery, String>): String? {
        val (main, literal) = Naiv5Parser.splitMainAndTextBlock(text)
        val translated = englishField(main, translations) ?: return null
        return listOf(translated, literal).filter(String::isNotBlank).joinToString("\n")
    }

    private fun englishField(text: String, translations: Map<TranslationQuery, String>): String? = buildString {
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val rendered = render(line.trim(), PromptLanguage.ENGLISH, translations) ?: return null
            if (isNotEmpty()) {
                append(if (last() in ",;.!?:") " " else ", ")
            }
            append(rendered)
        }
    }

    private fun render(
        line: String,
        target: PromptLanguage,
        translations: Map<TranslationQuery, String>,
        complete: Boolean = true,
    ): String? =
        buildString {
            var isInteraction = false
            for (part in parts(line, target)) {
                val query = part.query
                if (query == null) {
                    append(part.original)
                    isInteraction = interaction.matches(part.original)
                } else {
                    val resolved = lookup(query) ?: translations[query]
                    if (resolved == null) {
                        if (complete) return null
                        append(part.original)
                        isInteraction = false
                        continue
                    }
                    val clean = resolved.trim().replace(whitespace, " ")
                    if (clean.isEmpty() || target == PromptLanguage.ENGLISH && han.containsMatchIn(clean)) return null
                    if (isInteraction && target == PromptLanguage.ENGLISH) {
                        val action = clean.lowercase(Locale.ROOT).replace(actionSeparator, "_").trim('_')
                        if (action.isEmpty()) return null
                        append(action)
                    } else {
                        append(part.original.takeWhile(Char::isWhitespace))
                        append(clean)
                        append(part.original.takeLastWhile(Char::isWhitespace))
                    }
                    isInteraction = false
                }
            }
        }

    private fun parts(line: String, target: PromptLanguage): List<Part> {
        if (textCaption.containsMatchIn(line)) return listOf(Part(line))
        fun textPart(raw: String): Part {
            val text = raw.trim()
            val translate = when (target) {
                PromptLanguage.ENGLISH -> han.containsMatchIn(text)
                PromptLanguage.CHINESE -> latin.containsMatchIn(text) && !han.containsMatchIn(text)
            }
            return Part(raw, if (translate) TranslationQuery(text, target) else null)
        }
        return buildList {
            var offset = 0
            for (match in separator.findAll(line)) {
                if (offset < match.range.first) add(textPart(line.substring(offset, match.range.first)))
                val token = match.value
                val normalized = token.singleOrNull()?.let(fullWidthSymbols::get)?.toString() ?: token
                add(Part(normalized))
                offset = match.range.last + 1
            }
            if (offset < line.length) add(textPart(line.substring(offset)))
        }
    }

    private data class Part(val original: String, val query: TranslationQuery? = null)
}
