package com.mokidown.novelaiv5.parser

import com.mokidown.novelaiv5.model.DocumentVisibility
import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.FileRatingVisibility
import com.mokidown.novelaiv5.model.Naiv5Character
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.Naiv5Image
import com.mokidown.novelaiv5.model.Naiv5Prompt
import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SearchMode
import com.mokidown.novelaiv5.model.SearchPolicy
import java.util.UUID

object Naiv5Parser {

    private val ratingDirective = Regex("""^@rating\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val ratingStarSplit = Regex("""^(.*?)(\**)$""")
    private val drawStart = Regex(
        """^(?:(?:novelaiv5(?:[ \t]+draw\b)?|draw\b)(?=\s|,|，|:|：|$)[ \t,，]*)+""",
        RegexOption.IGNORE_CASE,
    )
    private val drawCommandPrefixRegex = Regex(
        """^((?:(?:novelaiv5(?:[ \t]+draw\b)?|draw\b)(?=\s|,|，|:|：|$)[ \t,，]*)+(?:(?:--(?:steps|size|scale|cfg-rescale|ref|ref-mode|ref-strength|same-outfit|quality|uc-preset|sampler|model)|-s)\s+\S+\s*|--no-ref\b\s*)*)(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val promptField = Regex(
        """^(?:[-*]\s+)?(?:\*\*)?(Characters?(?:\s*#?\s*(\d+))?|Descriptions?|角色(?:\s*#?\s*(\d+))?|人物(?:\s*#?\s*(\d+))?|(?:画面|场景)?描述)(?:\*\*)?\s*[:：]\s*(?:\*\*)?(.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val polarityLine = Regex(
        """^(?:\*\*)?(Positive(?:\s+Prompt)?|Negative(?:\s+Prompt)?|Undesired\s+Content|正向(?:提示词)?|负向(?:提示词)?|反向(?:提示词)?)(?:\*\*)?\s*[:：]\s*(?:\*\*)?(.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val textBlockHeaderRegex = Regex("""^Text\s*[:：](.*)$""", RegexOption.IGNORE_CASE)
    private val textBlockStart = Regex("""^[\t ]*Text\s*[:：]""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
    private val noteDirective = Regex("""^@note\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val mdNoteQuote = Regex("""^>\s*(?:说明|note)\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val titleDirective = Regex("""^@title\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val visibilityDirective = Regex("""^@visibility\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val searchDirective = Regex("""^@search\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val tagsDirective = Regex("""^@tags\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val metaDirective = Regex("""^@(?:rating|mode|tags|visibility|search)\s*[:：]""", RegexOption.IGNORE_CASE)
    private val bracketSectionRegex = Regex("""^\[(settings|base|uc|notes|examples|characters?\b([^\]]*))]${'$'}""", RegexOption.IGNORE_CASE)
    private val mdHeadingRegex = Regex(
        """^#{1,4}\s+(Base Prompt|Characters?(?:\s+Prompts?)?|Undesired Content|Recommended Settings|Tuning Notes)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val fenceRegex = Regex("""^(?:`{3,}|~{3,})""")
    private val fenceCloseRegex = Regex("""^(?:`{3,}|~{3,})\s*$""")
    private val kvBoldRegex = Regex("""^-\s+\*\*([^*]+)\*\*\s*[:：]\s*(.+)$""")
    private val charBulletRegex = Regex(
        """^(?:[-*]\s+)?(?:\*\*)?(?:Characters?|角色|人物)\s*#?\s*(\d+)(?:[（(](?:建议位置[:：])?([^）)]+)[）)])?(?:\*\*)?(?:\s*[:：]\s*(.*))?$""",
        RegexOption.IGNORE_CASE,
    )

    private val negQuotedRegex = Regex(
        """(?:^|(?<=[\s,，.。;；)）"']))[ \t]*(?:-n|--uc|--negative)[ \t]+(?:"([^"]*)"|'([^']*)')""",
        RegexOption.IGNORE_CASE,
    )
    private val negUnquotedRegex = Regex(
        """(?:^|(?<=[\s,，.。;；)）"']))[ \t]*(?:-n|--uc|--negative)[ \t]+([\s\S]+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val flagValRegex = Regex(
        """^(?:--(steps|size|scale|cfg-rescale|ref|ref-mode|ref-strength|same-outfit|quality|uc-preset|sampler|model)|-(s))\s+(\S+)\s*""",
        RegexOption.IGNORE_CASE,
    )
    private val boolFlagRegex = Regex("""^--(no-ref)\b\s*""", RegexOption.IGNORE_CASE)
    private val optionCheckRegex = Regex("""^(?:--[\w-]+|-[ns])(?:\s|$)""")
    private val undesiredCheckRegex = Regex("""^(?:-n|--uc|--negative)(?:\s|$)""", RegexOption.IGNORE_CASE)
    private val inlineRatingTokenRegex = Regex("""^(?:G|R-?12|R-?15|R-?18G?|PG-?13)$""", RegexOption.IGNORE_CASE)

    val paramLabels = mapOf(
        "steps" to "步数",
        "size" to "画幅",
        "scale" to "Guidance",
        "cfg_rescale" to "Rescale",
        "s" to "Strength",
        "sampler" to "采样器",
        "quality" to "Quality",
        "uc_preset" to "UC 预设",
        "model" to "模型",
        "ref" to "参考",
        "ref_mode" to "参考模式",
        "same_outfit" to "同服装",
        "ref_strength" to "参考强度",
        "no_ref" to "无参考图",
        "quality tags" to "Quality",
        "uc preset" to "UC 预设",
    )

    fun readFileRating(text: String): FileRating {
        val head = text.take(4096).removePrefix("﻿")
        for (rawLine in head.lineSequence()) {
            val trimmed = rawLine.trim()
            val match = ratingDirective.matchEntire(trimmed)
            if (match != null) {
                val split = ratingStarSplit.matchEntire(match.groupValues[1].trim())
                val rawRating = split?.groupValues?.getOrNull(1) ?: ""
                val stars = split?.groupValues?.getOrNull(2)?.length ?: 0
                val level = RatingLevel.normalize(rawRating, null)
                return if (level != null) {
                    FileRating(level = level, stars = stars.coerceAtMost(2))
                } else {
                    FileRating()
                }
            }
            if (drawStart.containsMatchIn(trimmed) || trimmed.startsWith("![") || trimmed.startsWith(">>")) {
                break
            }
        }
        return FileRating()
    }

    fun isRatingAllowed(itemRating: RatingLevel, maxRatingLevel: RatingLevel): Boolean {
        return itemRating.rank <= maxRatingLevel.rank
    }

    fun resolveFileRatingVisibility(fileRating: FileRating, maxRatingLevel: RatingLevel): FileRatingVisibility {
        val withinLimit = isRatingAllowed(fileRating.level, maxRatingLevel)
        return FileRatingVisibility(
            hidden = !withinLimit && fileRating.stars == 0,
            imageRatingLimit = if (!withinLimit && fileRating.stars >= 2) fileRating.level else maxRatingLevel,
        )
    }

    fun parseTags(raw: String, existing: List<String> = emptyList()): List<String> {
        val result = existing.toMutableList()
        val seen = existing.mapTo(mutableSetOf()) { it.lowercase() }
        for (part in raw.split(Regex("""[,\uFF0C]+"""))) {
            val tag = part.trim()
            if (tag.isNotEmpty() && seen.add(tag.lowercase())) {
                result.add(tag)
            }
        }
        return result
    }

    fun buildDocumentSource(draft: NewDocumentDraft, images: List<Pair<String, String>>): String = buildString {
        appendLine("@title: ${draft.title.lineSequence().joinToString(" ").trim()}")
        appendLine("@rating: ${draft.rating.code}")
        if (draft.visibility != DocumentVisibility.ALWAYS) {
            appendLine("@visibility: ${draft.visibility.code}")
        }
        if (draft.search.mode != SearchMode.ALL) {
            appendLine("@search: ${draft.search.displayText}")
        }
        if (draft.tags.isNotEmpty()) {
            appendLine("@tags: ${draft.tags.joinToString(", ")}")
        }
        val note = draft.note.lineSequence().joinToString(" ").trim()
        if (note.isNotBlank()) appendLine("@note: $note")

        val botSource = draft.botSource.removePrefix("\uFEFF").lineSequence()
            .filterNot { line ->
                val trimmed = line.trim()
                titleDirective.matches(trimmed) || ratingDirective.matches(trimmed) ||
                    visibilityDirective.matches(trimmed) || searchDirective.matches(trimmed) ||
                    tagsDirective.matches(trimmed) || noteDirective.matches(trimmed) ||
                    mdNoteQuote.matches(trimmed)
            }
            .joinToString("\n")
            .trim()
        if (botSource.isNotEmpty()) {
            appendLine()
            appendLine(botSource)
        }

        if (images.isNotEmpty()) appendLine()
        for ((caption, relativePath) in images) {
            val cleanCaption = caption.replace(Regex("""[\r\n|\[\]]"""), "").trim()
            appendLine("![$cleanCaption | rating:${draft.rating.code}]($relativePath)")
        }
    }

    fun buildExportSource(document: Naiv5Document, imageSources: List<String>): String = buildString {
        val imageLines = document.images.mapTo(mutableSetOf()) { it.lineIndex }
        val body = document.rawContent.removePrefix("\uFEFF").lineSequence()
            .filterIndexed { index, line ->
                val trimmed = line.trim()
                index !in imageLines && !titleDirective.matches(trimmed) && !ratingDirective.matches(trimmed) &&
                    !visibilityDirective.matches(trimmed) && !searchDirective.matches(trimmed) &&
                    !tagsDirective.matches(trimmed) && !noteDirective.matches(trimmed) &&
                    !mdNoteQuote.matches(trimmed)
            }
            .joinToString("\n").trim()
        appendLine("@title: ${document.displayTitle.lineSequence().joinToString(" ").trim()}")
        appendLine("@rating: ${document.rating.displayText}")
        if (document.visibility != DocumentVisibility.ALWAYS) {
            appendLine("@visibility: ${document.visibility.code}")
        }
        if (document.search.mode != SearchMode.ALL) {
            appendLine("@search: ${document.search.displayText}")
        }
        if (document.tags.isNotEmpty()) {
            appendLine("@tags: ${document.tags.joinToString(", ")}")
        }
        if (document.note.isNotBlank()) {
            appendLine("@note: ${document.note.lineSequence().joinToString(" ").trim()}")
        }
        if (body.isNotEmpty()) {
            appendLine()
            appendLine(body)
        }
        if (imageSources.isNotEmpty()) appendLine()
        document.images.zip(imageSources).forEach { (image, source) ->
            val caption = image.caption.replace(Regex("""[\r\n|\[\]]"""), "").trim()
            appendLine("![$caption | rating:${image.rating.code}](<$source>)")
        }
    }

    fun withUpdatedDocumentRating(
        rawContent: String,
        rating: FileRating,
        images: List<Naiv5Image>,
    ): Pair<String, List<Naiv5Image>> {
        if (rawContent.isBlank()) return rawContent to images
        val lineSeparator = if (rawContent.contains("\r\n")) "\r\n" else "\n"
        val hasBom = rawContent.startsWith("\uFEFF")
        val content = rawContent.removePrefix("\uFEFF")
        val lines = content.split(Regex("""\r?\n""")).toMutableList()

        var ratingIndex = -1
        var titleIndex = -1
        for (i in lines.indices) {
            val trimmed = lines[i].trim()
            if (ratingDirective.matches(trimmed)) {
                ratingIndex = i
                break
            }
            if (titleDirective.matches(trimmed) && titleIndex < 0) {
                titleIndex = i
            }
            if (drawStart.containsMatchIn(trimmed) || trimmed.startsWith("![") || trimmed.startsWith(">>")) {
                break
            }
        }

        val directiveLine = "@rating: ${rating.displayText}"
        var updatedImages = images
        if (ratingIndex >= 0) {
            lines[ratingIndex] = directiveLine
        } else {
            val insertAt = if (titleIndex >= 0) titleIndex + 1 else 0
            lines.add(insertAt, directiveLine)
            updatedImages = images.map { img ->
                if (img.lineIndex >= insertAt) img.copy(lineIndex = img.lineIndex + 1) else img
            }
        }

        val joined = lines.joinToString(lineSeparator)
        return (if (hasBom) "\uFEFF$joined" else joined) to updatedImages
    }

    fun withUpdatedImageRating(
        rawContent: String,
        lineIndex: Int,
        rating: RatingLevel,
    ): String {
        if (rawContent.isBlank() || lineIndex < 0) return rawContent
        val lineSeparator = if (rawContent.contains("\r\n")) "\r\n" else "\n"
        val hasBom = rawContent.startsWith("\uFEFF")
        val content = rawContent.removePrefix("\uFEFF")
        val lines = content.split(Regex("""\r?\n""")).toMutableList()
        if (lineIndex !in lines.indices) return rawContent

        val updatedLine = rewriteImageLineRating(lines[lineIndex], rating)
        if (updatedLine == lines[lineIndex]) return rawContent
        lines[lineIndex] = updatedLine
        val joined = lines.joinToString(lineSeparator)
        return if (hasBom) "\uFEFF$joined" else joined
    }

    private fun rewriteImageLineRating(rawLine: String, rating: RatingLevel): String {
        val trimmed = rawLine.trim()
        if (trimmed.startsWith("![") && trimmed.endsWith(")")) {
            val lead = rawLine.indexOf("![")
            val sep = rawLine.indexOf("](", lead + 2)
            if (sep >= 0) {
                val altRaw = rawLine.substring(lead + 2, sep)
                val parts = altRaw.split('|').map(String::trim).filter(String::isNotEmpty).toMutableList()
                var replaced = false
                for (i in parts.indices) {
                    val part = parts[i]
                    if ((part.startsWith("rating", ignoreCase = true) && ':' in part) ||
                        inlineRatingTokenRegex.matches(part)
                    ) {
                        parts[i] = "rating:${rating.code}"
                        replaced = true
                        break
                    }
                }
                if (!replaced) {
                    parts.add("rating:${rating.code}")
                }
                val newAlt = parts.joinToString(" | ")
                return rawLine.substring(0, lead + 2) + newAlt + rawLine.substring(sep)
            }
        }
        if (trimmed.startsWith(">>")) {
            val indent = rawLine.takeWhile { it.isWhitespace() }
            val segments = trimmed.drop(2).split('|').map(String::trim).filter(String::isNotEmpty).toMutableList()
            var replaced = false
            for (i in segments.indices) {
                val colon = segments[i].indexOf(':')
                if (colon > 0 && segments[i].substring(0, colon).trim().equals("rating", ignoreCase = true)) {
                    segments[i] = "rating: ${rating.code}"
                    replaced = true
                    break
                }
            }
            if (!replaced) {
                segments.add("rating: ${rating.code}")
            }
            return "$indent>> ${segments.joinToString(" | ")}"
        }
        return rawLine
    }

    fun parseDocument(
        text: String,
        fileName: String,
        packId: String = "local",
        packName: String = "本地导入",
        relativePath: String = fileName,
        id: String = UUID.randomUUID().toString(),
    ): Naiv5Document = parseDocument(text, fileName, packId, packName, relativePath, id, null)

    internal fun parsePromptDraft(text: String, onPromptLine: (Int, String) -> Unit): List<Naiv5Prompt> =
        parseDocument(text, "draft.naiv5", "", "", "", "", onPromptLine).prompts

    private fun parseDocument(
        text: String,
        fileName: String,
        packId: String,
        packName: String,
        relativePath: String,
        id: String,
        onPromptLine: ((Int, String) -> Unit)?,
    ): Naiv5Document {
        val lines = text.split(Regex("""\r?\n"""))
        val rating = readFileRating(text)

        var title = ""
        var visibility = DocumentVisibility.ALWAYS
        var search = SearchPolicy.ALL
        var tags = emptyList<String>()
        var note = ""
        var hasExplicitNote = false
        val images = mutableListOf<Naiv5Image>()
        val prompts = mutableListOf<Naiv5Prompt>()

        var inStructured = false
        var section = ""
        val structuredParams = linkedMapOf<String, String>()
        val structuredBase = mutableListOf<SourceLine>()
        val structuredUc = mutableListOf<SourceLine>()
        val structuredChars = mutableListOf<MutableCharSection>()
        var currentChar: MutableCharSection? = null
        val plainLines = mutableListOf<SourceLine>()
        var drawLines: MutableList<SourceLine>? = null

        fun flushDraw() {
            val active = drawLines ?: return
            val prompt = parseDrawBlock(active, onPromptLine)
            if (
                prompt.positive.isNotBlank() ||
                prompt.negative.isNotBlank() ||
                prompt.characters.isNotEmpty() ||
                prompt.description.isNotBlank() ||
                prompt.params.isNotEmpty()
            ) {
                prompts.add(prompt)
            }
            drawLines = null
        }

        for ((index, rawLine) in lines.withIndex()) {
            val line = SourceLine(index, rawLine)
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                drawLines?.add(line.copy(text = ""))
                continue
            }

            val mdImg = parseMarkdownImageLine(rawLine, index, rating.level)
            if (mdImg != null) {
                flushDraw()
                images.add(mdImg)
                continue
            }

            val legImg = parseLegacyExampleLine(rawLine, index, rating.level)
            if (legImg != null) {
                flushDraw()
                images.add(legImg)
                continue
            }

            val noteMatch = noteDirective.matchEntire(trimmed)
            if (noteMatch != null) {
                flushDraw()
                note = noteMatch.groupValues[1].trim()
                hasExplicitNote = true
                continue
            }
            val quoteNote = mdNoteQuote.matchEntire(trimmed)
            if (quoteNote != null) {
                if (!hasExplicitNote) {
                    note = quoteNote.groupValues[1].trim()
                    hasExplicitNote = true
                }
                continue
            }

            val titleMatch = titleDirective.matchEntire(trimmed)
            if (titleMatch != null) {
                flushDraw()
                title = titleMatch.groupValues[1].trim()
                continue
            }
            val visMatch = visibilityDirective.matchEntire(trimmed)
            if (visMatch != null) {
                flushDraw()
                visibility = DocumentVisibility.normalize(visMatch.groupValues[1])
                continue
            }
            val searchMatch = searchDirective.matchEntire(trimmed)
            if (searchMatch != null) {
                flushDraw()
                search = SearchPolicy.parse(searchMatch.groupValues[1])
                continue
            }
            val tagsMatch = tagsDirective.matchEntire(trimmed)
            if (tagsMatch != null) {
                flushDraw()
                tags = parseTags(tagsMatch.groupValues[1], tags)
                continue
            }
            if (metaDirective.containsMatchIn(trimmed)) {
                continue
            }

            if (drawStart.containsMatchIn(trimmed)) {
                flushDraw()
                drawLines = mutableListOf(line.copy(text = trimmed))
                continue
            }

            val bracketSec = bracketSectionRegex.matchEntire(trimmed)
            if (bracketSec != null) {
                flushDraw()
                inStructured = true
                val kind = bracketSec.groupValues[1].lowercase()
                currentChar = null
                if (kind.startsWith("character")) {
                    section = "character"
                    val rest = bracketSec.groupValues[1]
                        .replaceFirst(Regex("""^characters?""", RegexOption.IGNORE_CASE), "")
                        .trim()
                    val pos = Regex("""\|\s*position\s*:\s*(.+)$""", RegexOption.IGNORE_CASE).find(rest)
                    val idx = Regex("""^(\d+)""").find(rest)
                    val created = MutableCharSection(
                        index = idx?.groupValues?.get(1)?.toIntOrNull() ?: (structuredChars.size + 1),
                        position = pos?.groupValues?.get(1)?.trim().orEmpty(),
                    )
                    currentChar = created
                    structuredChars.add(created)
                } else {
                    section = kind
                }
                continue
            }

            val mdHeading = mdHeadingRegex.find(trimmed)
            if (mdHeading != null) {
                flushDraw()
                inStructured = true
                currentChar = null
                val h = mdHeading.groupValues[1].lowercase()
                section = when {
                    h.startsWith("base") -> "base"
                    h.startsWith("character") -> "character"
                    h.startsWith("undesired") -> "uc"
                    h.startsWith("recommended") -> "settings"
                    else -> "notes"
                }
                continue
            }

            if (fenceRegex.containsMatchIn(trimmed)) {
                if (fenceCloseRegex.matches(trimmed)) {
                    flushDraw()
                }
                continue
            }

            if (drawLines != null) {
                drawLines?.add(line)
                continue
            }

            if (inStructured) {
                when (section) {
                    "settings" -> {
                        val eq = rawLine.indexOf('=')
                        if (eq > 0 && !trimmed.startsWith("#")) {
                            structuredParams[rawLine.substring(0, eq).trim().lowercase()] =
                                rawLine.substring(eq + 1).trim()
                        } else {
                            val kv = kvBoldRegex.matchEntire(trimmed)
                            if (kv != null) {
                                structuredParams[kv.groupValues[1].trim().lowercase()] =
                                    kv.groupValues[2].replace("`", "").trim()
                            }
                        }
                    }

                    "base" -> structuredBase.add(line)

                    "character" -> {
                        val charBullet = charBulletRegex.matchEntire(trimmed)
                        if (charBullet != null) {
                            val created = MutableCharSection(
                                index = charBullet.groupValues[1].toIntOrNull() ?: (structuredChars.size + 1),
                                position = charBullet.groupValues[2].trim(),
                            )
                            val inlinePrompt = charBullet.groupValues[3].trim()
                            if (inlinePrompt.isNotEmpty()) {
                                created.lines.add(line.copy(text = inlinePrompt))
                            }
                            currentChar = created
                            structuredChars.add(created)
                        } else {
                            if (currentChar == null) {
                                val created = MutableCharSection(index = structuredChars.size + 1, position = "")
                                currentChar = created
                                structuredChars.add(created)
                            }
                            currentChar?.lines?.add(line)
                        }
                    }

                    "uc" -> structuredUc.add(line)

                    "notes" -> if (note.isBlank()) {
                        note = trimmed.removePrefix("- ").trim()
                    }
                }
                continue
            }

            if (trimmed.startsWith("#")) continue
            plainLines.add(line)
        }

        flushDraw()

        if (
            inStructured && (
                structuredBase.isNotEmpty() ||
                    structuredUc.isNotEmpty() ||
                    structuredChars.isNotEmpty() ||
                    structuredParams.isNotEmpty()
                )
        ) {
            val ucText = structuredUc.joinToString("\n", transform = SourceLine::text).trim()
            structuredBase.takeWhile { !textBlockHeaderRegex.matches(it.text.trim()) }.reportPromptLines(onPromptLine)
            if (ucText != "无需额外补充") structuredUc.reportPromptLines(onPromptLine)
            prompts.add(
                Naiv5Prompt(
                    params = structuredParams.toMap(),
                    positive = structuredBase.joinToString("\n", transform = SourceLine::text).trim(),
                    negative = if (ucText == "无需额外补充") "" else ucText,
                    characters = structuredChars.map { c ->
                        val parsedChar = parseBotSource(c.lines, stripCommand = false, onPromptLine)
                        Naiv5Character(
                            index = c.index,
                            position = c.position,
                            prompt = parsedChar.positive,
                            negative = parsedChar.negative,
                        )
                    },
                ),
            )
        } else if (prompts.isEmpty() && plainLines.isNotEmpty()) {
            val block = parseDrawBlock(plainLines, onPromptLine)
            if (
                block.positive.isNotBlank() ||
                block.negative.isNotBlank() ||
                block.characters.isNotEmpty() ||
                block.description.isNotBlank() ||
                block.params.isNotEmpty()
            ) {
                prompts.add(block)
            }
        }

        return Naiv5Document(
            id = id,
            packId = packId,
            packName = packName,
            fileName = fileName,
            relativePath = relativePath,
            title = title,
            rating = rating,
            visibility = visibility,
            search = search,
            tags = tags,
            note = note,
            prompts = prompts,
            images = images,
            rawContent = text,
        )
    }

    fun parseBotCommandLine(line: String, stripCommand: Boolean = true): Naiv5Prompt =
        parseBotCommandLine(line, stripCommand, null)

    private fun parseBotCommandLine(
        line: String,
        stripCommand: Boolean,
        onPromptRange: ((Int, Int) -> Unit)?,
    ): Naiv5Prompt {
        var rest = line
        var origIndices = IntArray(line.length) { it }

        fun removeSpan(range: IntRange) {
            if (range.isEmpty() || range.first < 0 || range.last >= rest.length) return
            val removeLen = range.last - range.first + 1
            rest = rest.removeRange(range)
            val next = IntArray(origIndices.size - removeLen)
            System.arraycopy(origIndices, 0, next, 0, range.first)
            System.arraycopy(origIndices, range.last + 1, next, range.first, origIndices.size - range.last - 1)
            origIndices = next
        }

        fun reportCurrentRange(start: Int, end: Int) {
            if (onPromptRange == null || start >= end || origIndices.isEmpty()) return
            val clampedStart = start.coerceIn(0, origIndices.size)
            val clampedEnd = end.coerceIn(clampedStart, origIndices.size)
            if (clampedStart >= clampedEnd) return
            var runStart = origIndices[clampedStart]
            var prev = runStart
            for (i in (clampedStart + 1) until clampedEnd) {
                val curr = origIndices[i]
                if (curr != prev + 1) {
                    onPromptRange(runStart, prev + 1)
                    runStart = curr
                }
                prev = curr
            }
            onPromptRange(runStart, prev + 1)
        }

        fun trimRest() {
            val lead = rest.indexOfFirst { !it.isWhitespace() }
            if (lead < 0) {
                if (rest.isNotEmpty()) removeSpan(0 until rest.length)
                return
            }
            if (lead > 0) removeSpan(0 until lead)
            val trail = rest.indexOfLast { !it.isWhitespace() }
            if (trail >= 0 && trail + 1 < rest.length) {
                removeSpan((trail + 1) until rest.length)
            }
        }

        trimRest()
        if (stripCommand) {
            drawStart.find(rest)?.let { removeSpan(it.range) }
            trimRest()
        }
        val params = linkedMapOf<String, String>()
        val negatives = mutableListOf<String>()

        while (true) {
            val m = negQuotedRegex.find(rest) ?: break
            val group = m.groups[1] ?: m.groups[2]
            val negVal = group?.value?.trim().orEmpty()
            if (negVal.isNotEmpty()) {
                negatives.add(negVal)
            }
            group?.range?.let { range ->
                reportCurrentRange(range.first, range.last + 1)
            }
            removeSpan(m.range)
        }

        if (negatives.isEmpty()) {
            val unquoted = negUnquotedRegex.find(rest)
            if (unquoted != null) {
                val negVal = unquoted.groupValues[1].trim()
                if (negVal.isNotEmpty()) {
                    negatives.add(negVal)
                }
                unquoted.groups[1]?.range?.let { range ->
                    reportCurrentRange(range.first, range.last + 1)
                }
                removeSpan(unquoted.range)
            }
        }
        trimRest()

        var matched = true
        while (matched) {
            matched = false
            val flagVal = flagValRegex.find(rest)
            if (flagVal != null) {
                val rawKey = flagVal.groupValues[1].ifEmpty { flagVal.groupValues[2] }
                val key = rawKey.lowercase().replace("-", "_")
                params[key] = flagVal.groupValues[3]
                removeSpan(flagVal.range)
                matched = true
                continue
            }
            val boolFlag = boolFlagRegex.find(rest)
            if (boolFlag != null) {
                params["no_ref"] = "true"
                removeSpan(boolFlag.range)
                matched = true
            }
        }

        trimRest()
        reportCurrentRange(0, textBlockStart.find(rest)?.range?.first ?: rest.length)
        return Naiv5Prompt(
            params = params,
            positive = rest,
            negative = negatives.joinToString(", "),
        )
    }

    private fun parseBotSource(
        lines: List<SourceLine>,
        stripCommand: Boolean,
        onPromptLine: ((Int, String) -> Unit)?,
    ): Naiv5Prompt {
        val source = lines.joinToString("\n", transform = SourceLine::text)
        if (onPromptLine == null) return parseBotCommandLine(source, stripCommand)

        val ranges = mutableListOf<IntRange>()
        val prompt = parseBotCommandLine(source, stripCommand) { start, end ->
            if (start < end) ranges.add(start until end)
        }
        ranges.sortBy(IntRange::first)
        var offset = 0
        var rangeIndex = 0
        for (line in lines) {
            val end = offset + line.text.length
            while (rangeIndex < ranges.size) {
                val range = ranges[rangeIndex]
                if (range.first >= end) break
                val start = maxOf(offset, range.first)
                val stop = minOf(end, range.last + 1)
                if (start < stop) line.reportPrompt(line.text.substring(start - offset, stop - offset), onPromptLine)
                if (range.last >= end) break
                rangeIndex++
            }
            offset = end + 1
        }
        return prompt
    }

    private fun parseDrawBlock(
        lines: List<SourceLine>,
        onPromptLine: ((Int, String) -> Unit)?,
    ): Naiv5Prompt {
        val base = mutableListOf<SourceLine>()
        val characters = mutableListOf<Pair<Int, MutableList<SourceLine>>>()
        val description = mutableListOf<SourceLine>()
        val negative = mutableListOf<SourceLine>()
        var target = base

        for (rawLine in lines) {
            var line = rawLine
            var trimmed = line.text.trim()
            val prefixSplit = drawCommandPrefixRegex.matchEntire(trimmed)
            if (prefixSplit != null) {
                val remainder = prefixSplit.groupValues[2].trim()
                if (polarityLine.matches(remainder) || promptField.matches(remainder) || textBlockHeaderRegex.matches(remainder)) {
                    base.add(line.copy(text = prefixSplit.groupValues[1].trim()))
                    line = line.copy(text = remainder)
                    trimmed = remainder
                }
            }

            if (textBlockHeaderRegex.matches(trimmed)) {
                target = base
                target.add(line)
                continue
            }

            val polarity = polarityLine.matchEntire(trimmed)
            if (polarity != null) {
                val label = polarity.groupValues[1].lowercase()
                target = if (label.startsWith("positive") || label.startsWith("正向")) base else negative
                target.add(line.copy(text = polarity.groupValues[2]))
                continue
            }
            val field = promptField.matchEntire(trimmed)
            if (field == null) {
                val option = optionCheckRegex.containsMatchIn(trimmed)
                val undesired = undesiredCheckRegex.containsMatchIn(trimmed)
                val inCharacter = target !== base && target !== description && target !== negative
                if (option && !(undesired && inCharacter)) {
                    base.add(line)
                } else {
                    target.add(line)
                }
                continue
            }
            val key = field.groupValues[1]
            val content = field.groupValues[5]
            if (key.startsWith("Description", ignoreCase = true) || key.endsWith("描述")) {
                if (description.isNotEmpty()) description.add(line.copy(text = ""))
                target = description
                target.add(line.copy(text = content.trimStart(' ', '\t', ',', '，')))
            } else {
                val list = mutableListOf<SourceLine>()
                val idx = field.groupValues[2].toIntOrNull()
                    ?: field.groupValues[3].toIntOrNull()
                    ?: field.groupValues[4].toIntOrNull()
                    ?: (characters.size + 1)
                characters.add(idx to list)
                target = list
                target.add(line.copy(text = content))
            }
        }

        val prompt = parseBotSource(base, stripCommand = true, onPromptLine)
        negative.reportPromptLines(onPromptLine)
        val parsedDesc = parseBotSource(description, stripCommand = false, onPromptLine)
        val mergedNegative = joinPromptParts(
            prompt.negative,
            negative.joinToString("\n", transform = SourceLine::text),
            parsedDesc.negative,
        )
        val parsedChars = characters.map { (idx, charLines) ->
            val c = parseBotSource(charLines, stripCommand = false, onPromptLine)
            Naiv5Character(index = idx, prompt = c.positive, negative = c.negative)
        }.toMutableList()

        var finalPositive = prompt.positive
        if (finalPositive.matches(Regex("""^\d+$""")) && parsedChars.isNotEmpty()) {
            val firstChar = parsedChars[0]
            if (firstChar.prompt.startsWith("characters", ignoreCase = true) ||
                firstChar.prompt.startsWith("character", ignoreCase = true)
            ) {
                parsedChars[0] = firstChar.copy(prompt = "$finalPositive ${firstChar.prompt}")
            }
            finalPositive = ""
        }

        return prompt.copy(
            positive = finalPositive,
            negative = mergedNegative,
            characters = parsedChars,
            description = parsedDesc.positive.trim(),
        )
    }

    internal fun splitMainAndTextBlock(text: String): Pair<String, String> {
        if (text.isBlank()) return "" to ""
        val mainLines = mutableListOf<String>()
        val textLines = mutableListOf<String>()
        var inText = false
        var hasTextContent = false
        var pendingBlankInText = false

        for (rawLine in text.split(Regex("""\r?\n"""))) {
            val trimmed = rawLine.trim()
            if (!inText) {
                val match = textBlockHeaderRegex.matchEntire(trimmed)
                if (match != null) {
                    inText = true
                    val inlineText = match.groupValues[1].trim()
                    if (inlineText.isNotEmpty()) {
                        textLines.add("Text: $inlineText")
                        hasTextContent = true
                    } else {
                        textLines.add("Text:")
                    }
                } else if (trimmed.isNotEmpty()) {
                    mainLines.add(trimmed)
                }
            } else {
                if (trimmed.isEmpty()) {
                    if (hasTextContent) {
                        pendingBlankInText = true
                    }
                } else {
                    if (pendingBlankInText) {
                        textLines.add("")
                        pendingBlankInText = false
                    }
                    val match = textBlockHeaderRegex.matchEntire(trimmed)
                    if (match != null) {
                        val inlineText = match.groupValues[1].trim()
                        textLines.add(if (inlineText.isNotEmpty()) "Text: $inlineText" else "Text:")
                    } else {
                        textLines.add(trimmed)
                    }
                    hasTextContent = true
                }
            }
        }
        return mainLines.joinToString("\n").trim() to textLines.joinToString("\n").trim()
    }

    fun mergePromptSections(prompt: Naiv5Prompt?): Pair<String, String> {
        if (prompt == null) return "" to ""
        val (baseMain, baseText) = splitMainAndTextBlock(prompt.positive)
        val charParts = prompt.characters.map { splitMainAndTextBlock(it.prompt) }
        val mainPositive = joinPromptParts(baseMain, *charParts.map { it.first }.toTypedArray())
        val textPositive = joinPromptParts(baseText, *charParts.map { it.second }.toTypedArray())
        val positive = joinPromptParts(mainPositive, textPositive)
        val negative = joinPromptParts(prompt.negative, *prompt.characters.map { it.negative }.toTypedArray())
        return positive to negative
    }

    fun buildDrawCommand(prompt: Naiv5Prompt?, prefix: String = "novelaiv5"): String {
        if (prompt == null) return ""
        val p = prompt.params
        val flags = mutableListOf<String>()
        p["steps"]?.takeIf { it.isNotBlank() }?.let { flags.add("--steps $it") }
        p["size"]?.takeIf { it.isNotBlank() }?.let { flags.add("--size ${it.substringBefore('(').trim()}") }
        p["scale"]?.takeIf { it.isNotBlank() }?.let { flags.add("--scale $it") }
        p["cfg_rescale"]?.takeIf { it.isNotBlank() }?.let { flags.add("--cfg-rescale $it") }
        p["s"]?.takeIf { it.isNotBlank() }?.let { flags.add("-s $it") }
        if (p["no_ref"] == "true") flags.add("--no-ref")
        val (positive, negative) = mergePromptSections(prompt)
        val (posMain, posText) = splitMainAndTextBlock(positive)
        val (descMain, descText) = splitMainAndTextBlock(prompt.description)
        val mainFlat = joinPromptParts(posMain, descMain).replace(Regex("""\s+"""), " ").trim()
        val textBlock = joinPromptParts(posText, descText)
        val pos = listOf(mainFlat, textBlock).filter { it.isNotEmpty() }.joinToString("\n")
        val neg = if (negative.isNotBlank()) {
            val cleanNeg = negative.replace(Regex("""\s+"""), " ").replace("\"", "\\\"").trim()
            """ -n "$cleanNeg""""
        } else {
            ""
        }
        val flagStr = if (flags.isNotEmpty()) " ${flags.joinToString(" ")}" else ""
        val posStr = when {
            pos.isEmpty() -> ""
            mainFlat.isEmpty() && textBlock.isNotEmpty() -> "\n$pos"
            else -> " $pos"
        }
        return "${prefix.trim().ifBlank { "novelaiv5" }} draw$flagStr$posStr$neg"
    }

    private fun joinPromptParts(vararg parts: String?): String =
        parts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.joinToString("\n\n")

    private fun parseMarkdownImageLine(
        rawLine: String,
        lineIndex: Int,
        defaultRating: RatingLevel = RatingLevel.G,
    ): Naiv5Image? {
        val trimmed = rawLine.trim()
        if (!trimmed.startsWith("![") || !trimmed.endsWith(")")) return null
        val lead = rawLine.indexOf("![")
        val sep = rawLine.indexOf("](", lead + 2)
        if (sep < 0) return null
        val closeParen = rawLine.lastIndexOf(')')
        if (closeParen <= sep + 2) return null
        val altRaw = rawLine.substring(lead + 2, sep)
        val src = rawLine.substring(sep + 2, closeParen).trim()
            .removeSurrounding("<", ">")
        if (src.isBlank()) return null
        val (caption, rating) = parseImageAlt(altRaw, src, defaultRating)
        return Naiv5Image(
            id = "img-$lineIndex",
            caption = caption,
            rating = rating,
            sourceRef = src,
            lineIndex = lineIndex,
        )
    }

    private fun parseLegacyExampleLine(
        rawLine: String,
        lineIndex: Int,
        defaultRating: RatingLevel = RatingLevel.G,
    ): Naiv5Image? {
        val trimmed = rawLine.trim()
        if (!trimmed.startsWith(">>")) return null
        var src = ""
        var rating = defaultRating
        var caption = ""
        for (segment in trimmed.drop(2).split('|').map(String::trim)) {
            val colon = segment.indexOf(':')
            if (colon <= 0) continue
            val key = segment.substring(0, colon).trim().lowercase()
            val value = segment.substring(colon + 1).trim()
            when (key) {
                "image" -> src = value
                "rating" -> rating = RatingLevel.normalize(value, defaultRating) ?: defaultRating
                "caption" -> caption = value
            }
        }
        if (src.isBlank()) return null
        if (caption.isBlank() && !src.startsWith("data:", ignoreCase = true)) {
            caption = src.substringAfterLast('/').substringAfterLast('\\')
        }
        return Naiv5Image(
            id = "img-$lineIndex",
            caption = caption,
            rating = rating,
            sourceRef = src,
            lineIndex = lineIndex,
        )
    }

    private fun parseImageAlt(
        rawAlt: String,
        src: String,
        defaultRating: RatingLevel = RatingLevel.G,
    ): Pair<String, RatingLevel> {
        val parts = rawAlt.trim().split('|').map(String::trim).filter(String::isNotEmpty)
        var caption = ""
        var rating = defaultRating
        for (part in parts) {
            when {
                part.startsWith("rating", ignoreCase = true) && ':' in part -> {
                    rating = RatingLevel.normalize(part.substringAfter(':'), defaultRating) ?: defaultRating
                }
                part.startsWith("tags", ignoreCase = true) && ':' in part -> Unit
                inlineRatingTokenRegex.matches(part) -> {
                    rating = RatingLevel.normalize(part, defaultRating) ?: defaultRating
                }
                caption.isEmpty() -> {
                    caption = part.replace("\\_", "_")
                }
            }
        }
        if (caption.isEmpty() && src.isNotEmpty() && !src.startsWith("data:", ignoreCase = true)) {
            caption = src.substringAfterLast('/').substringAfterLast('\\')
        }
        return caption to rating
    }

    fun isLikelyPromptText(text: String): Boolean {
        val sample = text.take(4096)
        return Regex(
            """(?:^@(?:rating|visibility|search|tags|title)\s*[:：]|^novelaiv5\b|^draw\b|^\[(settings|base|uc|character)\]|^#{1,4}\s+(Base Prompt|Undesired Content)|\bartist:[a-zA-Z0-9_.-]+|\d+(?:\.\d+)?::[^:\n]+::)""",
            setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE),
        ).containsMatchIn(sample)
    }

    private data class SourceLine(val index: Int, val text: String) {
        fun reportPrompt(fragment: String, report: (Int, String) -> Unit) {
            fragment.trim().takeIf(String::isNotEmpty)?.let { report(index, it) }
        }
    }

    private fun List<SourceLine>.reportPromptLines(report: ((Int, String) -> Unit)?) {
        if (report != null) for (line in this) line.reportPrompt(line.text, report)
    }

    private class MutableCharSection(
        val index: Int,
        val position: String,
        val lines: MutableList<SourceLine> = mutableListOf(),
    )
}
