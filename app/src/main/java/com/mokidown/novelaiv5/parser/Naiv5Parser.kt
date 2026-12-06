package com.mokidown.novelaiv5.parser

import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.FileRatingVisibility
import com.mokidown.novelaiv5.model.Naiv5Character
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.Naiv5Image
import com.mokidown.novelaiv5.model.Naiv5Prompt
import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.RatingLevel
import java.util.UUID

object Naiv5Parser {

    private val ratingDirective = Regex("""^@rating\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val ratingStarSplit = Regex("""^(.*?)(\**)$""")
    private val drawStart = Regex("""^(?:novelaiv5(?:[ \t]+draw\b)?|draw\b)(?=\s|$)[ \t]*""", RegexOption.IGNORE_CASE)
    private val promptField = Regex(
        """^(?:[-*]\s+)?(?:\*\*)?(Character(?:\s+(\d+))?|Description|角色(?:\s*(\d+))?|描述)(?:\*\*)?\s*[:：]\s*(?:\*\*)?(.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val polarityLine = Regex(
        """^(?:\*\*)?(Positive(?:\s+Prompt)?|Negative(?:\s+Prompt)?|Undesired\s+Content|正向(?:提示词)?|负向(?:提示词)?|反向(?:提示词)?)(?:\*\*)?\s*[:：]\s*(?:\*\*)?(.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val noteDirective = Regex("""^@note\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val mdNoteQuote = Regex("""^>\s*(?:说明|note)\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val titleDirective = Regex("""^@title\s*[:：]\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val metaDirective = Regex("""^@(?:rating|mode|tags)\s*[:：]""", RegexOption.IGNORE_CASE)
    private val bracketSectionRegex = Regex("""^\[(settings|base|uc|notes|examples|character\b([^\]]*))]${'$'}""", RegexOption.IGNORE_CASE)
    private val mdHeadingRegex = Regex(
        """^#{1,4}\s+(Base Prompt|Character Prompts|Undesired Content|Recommended Settings|Tuning Notes)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val fenceRegex = Regex("""^(?:`{3,}|~{3,})""")
    private val fenceCloseRegex = Regex("""^(?:`{3,}|~{3,})\s*$""")
    private val kvBoldRegex = Regex("""^-\s+\*\*([^*]+)\*\*\s*[:：]\s*(.+)$""")
    private val charBulletRegex = Regex(
        """^-\s+\*\*Character\s+(\d+)(?:[（(](?:建议位置[:：])?([^）)]+)[）)])?\*\*""",
        RegexOption.IGNORE_CASE,
    )

    private val negPatterns = listOf(
        Regex("""(?:^|\s)(?:-n|--uc|--negative)\s+"([^"]*)"\s*$""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|\s)(?:-n|--uc|--negative)\s+'([^']*)'\s*$""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|\s)(?:-n|--uc|--negative)\s+"([^"]*)"""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|\s)(?:-n|--uc|--negative)\s+'([^']*)'""", RegexOption.IGNORE_CASE),
    )
    private val negUnquotedRegex = Regex("""(?:^|\s)(?:-n|--uc|--negative)\s+([\s\S]+)$""", RegexOption.IGNORE_CASE)
    private val flagValRegex = Regex("""^--(steps|size|scale|cfg-rescale|ref|quality|uc-preset|sampler)\s+(\S+)\s*""", RegexOption.IGNORE_CASE)
    private val boolFlagRegex = Regex("""^--(no-ref)\b\s*""", RegexOption.IGNORE_CASE)
    private val optionCheckRegex = Regex("""^(?:--[\w-]+|-n)(?:\s|$)""")
    private val undesiredCheckRegex = Regex("""^(?:-n|--uc|--negative)(?:\s|$)""", RegexOption.IGNORE_CASE)
    private val inlineRatingTokenRegex = Regex("""^(?:G|R-?12|R-?15|R-?18G?|PG-?13)$""", RegexOption.IGNORE_CASE)

    val paramLabels = mapOf(
        "steps" to "步数",
        "size" to "画幅",
        "scale" to "Guidance",
        "cfg_rescale" to "Rescale",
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

    fun buildDocumentSource(draft: NewDocumentDraft, images: List<Pair<String, String>>): String = buildString {
        appendLine("@title: ${draft.title.lineSequence().joinToString(" ").trim()}")
        appendLine("@rating: ${draft.rating.code}")
        val note = draft.note.lineSequence().joinToString(" ").trim()
        if (note.isNotBlank()) appendLine("@note: $note")

        val botSource = draft.botSource.removePrefix("\uFEFF").lineSequence()
            .filterNot { line ->
                val trimmed = line.trim()
                titleDirective.matches(trimmed) || ratingDirective.matches(trimmed) ||
                    noteDirective.matches(trimmed) || mdNoteQuote.matches(trimmed)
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
                    !noteDirective.matches(trimmed) && !mdNoteQuote.matches(trimmed)
            }
            .joinToString("\n").trim()
        appendLine("@title: ${document.displayTitle.lineSequence().joinToString(" ").trim()}")
        appendLine("@rating: ${document.rating.displayText}")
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
    ): Naiv5Document {
        val lines = text.split(Regex("""\r?\n"""))
        val rating = readFileRating(text)

        var title = ""
        var note = ""
        var hasExplicitNote = false
        val images = mutableListOf<Naiv5Image>()
        val prompts = mutableListOf<Naiv5Prompt>()

        var inStructured = false
        var section = ""
        val structuredParams = linkedMapOf<String, String>()
        val structuredBase = mutableListOf<String>()
        val structuredUc = mutableListOf<String>()
        val structuredChars = mutableListOf<MutableCharSection>()
        var currentChar: MutableCharSection? = null
        val plainLines = mutableListOf<String>()
        var drawLines: MutableList<String>? = null

        fun flushDraw() {
            val active = drawLines ?: return
            val prompt = parseDrawBlock(active)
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
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                drawLines?.add("")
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
            if (quoteNote != null && !hasExplicitNote) {
                note = quoteNote.groupValues[1].trim()
                hasExplicitNote = true
                continue
            }

            val titleMatch = titleDirective.matchEntire(trimmed)
            if (titleMatch != null) {
                flushDraw()
                title = titleMatch.groupValues[1].trim()
                continue
            }
            if (metaDirective.containsMatchIn(trimmed)) {
                continue
            }

            if (drawStart.containsMatchIn(trimmed)) {
                flushDraw()
                drawLines = mutableListOf(trimmed)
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
                    val rest = bracketSec.groupValues[1].drop("character".length).trim()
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
                drawLines?.add(rawLine)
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

                    "base" -> structuredBase.add(rawLine)

                    "character" -> {
                        val charBullet = charBulletRegex.find(trimmed)
                        if (charBullet != null) {
                            val created = MutableCharSection(
                                index = charBullet.groupValues[1].toIntOrNull() ?: (structuredChars.size + 1),
                                position = charBullet.groupValues[2].trim(),
                            )
                            currentChar = created
                            structuredChars.add(created)
                        } else {
                            currentChar?.lines?.add(rawLine)
                        }
                    }

                    "uc" -> structuredUc.add(rawLine)

                    "notes" -> if (note.isBlank()) {
                        note = trimmed.removePrefix("- ").trim()
                    }
                }
                continue
            }

            if (trimmed.startsWith("#")) continue
            plainLines.add(rawLine)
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
            val ucText = structuredUc.joinToString("\n").trim()
            prompts.add(
                Naiv5Prompt(
                    params = structuredParams.toMap(),
                    positive = structuredBase.joinToString("\n").trim(),
                    negative = if (ucText == "无需额外补充") "" else ucText,
                    characters = structuredChars.map { c ->
                        val parsedChar = parseBotCommandLine(c.lines.joinToString("\n"), stripCommand = false)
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
            val block = parseDrawBlock(plainLines)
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
            note = note,
            prompts = prompts,
            images = images,
            rawContent = text,
        )
    }

    fun parseBotCommandLine(line: String, stripCommand: Boolean = true): Naiv5Prompt {
        var rest = line.trim()
        if (stripCommand) {
            rest = rest.replaceFirst(drawStart, "").trim()
        }
        val params = linkedMapOf<String, String>()
        var negative = ""

        for (pat in negPatterns) {
            val m = pat.find(rest)
            if (m != null) {
                negative = m.groupValues[1].trim()
                rest = (rest.substring(0, m.range.first) + " " + rest.substring(m.range.last + 1)).trim()
                break
            }
        }
        if (negative.isEmpty()) {
            val unquoted = negUnquotedRegex.find(rest)
            if (unquoted != null) {
                negative = unquoted.groupValues[1].trim()
                rest = rest.substring(0, unquoted.range.first).trim()
            }
        }

        var matched = true
        while (matched) {
            matched = false
            val flagVal = flagValRegex.find(rest)
            if (flagVal != null) {
                val key = flagVal.groupValues[1].lowercase().replace("-", "_")
                params[key] = flagVal.groupValues[2]
                rest = rest.substring(flagVal.range.last + 1)
                matched = true
                continue
            }
            val boolFlag = boolFlagRegex.find(rest)
            if (boolFlag != null) {
                params["no_ref"] = "true"
                rest = rest.substring(boolFlag.range.last + 1)
                matched = true
            }
        }

        return Naiv5Prompt(
            params = params,
            positive = rest.trim(),
            negative = negative,
        )
    }

    private fun parseDrawBlock(lines: List<String>): Naiv5Prompt {
        val base = mutableListOf<String>()
        val characters = mutableListOf<Pair<Int, MutableList<String>>>()
        val description = mutableListOf<String>()
        val negative = mutableListOf<String>()
        var target: MutableList<String> = base

        for (line in lines) {
            val trimmed = line.trim()
            val polarity = polarityLine.matchEntire(trimmed)
            if (polarity != null) {
                val label = polarity.groupValues[1].lowercase()
                target = if (label.startsWith("positive") || label.startsWith("正向")) base else negative
                target.add(polarity.groupValues[2])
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
            if (key.equals("Description", ignoreCase = true) || key == "描述") {
                if (description.isNotEmpty()) description.add("")
                target = description
            } else {
                val list = mutableListOf<String>()
                val idx = field.groupValues[2].toIntOrNull()
                    ?: field.groupValues[3].toIntOrNull()
                    ?: (characters.size + 1)
                characters.add(idx to list)
                target = list
            }
            target.add(field.groupValues[4])
        }

        val prompt = parseBotCommandLine(base.joinToString("\n"))
        val mergedNegative = joinPromptParts(prompt.negative, negative.joinToString("\n"))
        val parsedChars = characters.map { (idx, charLines) ->
            val c = parseBotCommandLine(charLines.joinToString("\n"), stripCommand = false)
            Naiv5Character(index = idx, prompt = c.positive, negative = c.negative)
        }
        return prompt.copy(
            negative = mergedNegative,
            characters = parsedChars,
            description = description.joinToString("\n").trim(),
        )
    }

    fun mergePromptSections(prompt: Naiv5Prompt?): Pair<String, String> {
        if (prompt == null) return "" to ""
        val positive = joinPromptParts(prompt.positive, *prompt.characters.map { it.prompt }.toTypedArray())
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
        if (p["no_ref"] == "true") flags.add("--no-ref")
        val (positive, negative) = mergePromptSections(prompt)
        val pos = positive.replace(Regex("""\s+"""), " ").trim()
        val neg = if (negative.isNotBlank()) {
            val cleanNeg = negative.replace(Regex("""\s+"""), " ").replace("\"", "\\\"").trim()
            """ -n "$cleanNeg""""
        } else {
            ""
        }
        val flagStr = if (flags.isNotEmpty()) " ${flags.joinToString(" ")}" else ""
        val posStr = if (pos.isNotEmpty()) " $pos" else ""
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
            """(?:^@rating\s*[:：]|^novelaiv5\b|^draw\b|^\[(settings|base|uc|character)\]|^#{1,4}\s+(Base Prompt|Undesired Content)|\bartist:[a-zA-Z0-9_.-]+|\d+(?:\.\d+)?::[^:\n]+::)""",
            setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE),
        ).containsMatchIn(sample)
    }

    private class MutableCharSection(
        val index: Int,
        val position: String,
        val lines: MutableList<String> = mutableListOf(),
    )
}
