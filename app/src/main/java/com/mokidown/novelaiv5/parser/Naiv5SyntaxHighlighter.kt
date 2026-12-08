package com.mokidown.novelaiv5.parser

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Kotlin port of Mokidown's `.naiv5` Monarch language definition and token palette
 * (`tests/fixtures/novelaiv5-prompt/src/language.mjs`).
 */
object Naiv5SyntaxHighlighter {

    private enum class State {
        ROOT,
        DIRECTIVE_VALUE,
        VISIBILITY_VALUE,
        SEARCH_VALUE,
        TAGS_VALUE,
        SETTING_LINE,
        IMAGE_ALT,
        IMAGE_DEST,
        EXAMPLE_LINE,
        NEG_ARG,
        POS_WEIGHT_BODY,
        NEG_WEIGHT_BODY,
        CURLY_EMPH,
        BRACKET_WEAK,
    }

    private data class TokenStyleSpec(
        val lightHex: Long,
        val darkHex: Long,
        val bold: Boolean = false,
        val italic: Boolean = false,
    )

    private val tokenStyles = mapOf(
        "naiv5.command" to TokenStyleSpec(0xFF4F46E5, 0xFF818CF8, bold = true),
        "naiv5.flag" to TokenStyleSpec(0xFF0F766E, 0xFF2DD4BF, bold = true),
        "naiv5.negFlag" to TokenStyleSpec(0xFFDC2626, 0xFFF87171, bold = true),
        "naiv5.note" to TokenStyleSpec(0xFF0369A1, 0xFF38BDF8, italic = true),
        "naiv5.directive" to TokenStyleSpec(0xFF7C3AED, 0xFFC084FC, bold = true),
        "naiv5.directiveKeyword" to TokenStyleSpec(0xFF0F766E, 0xFF2DD4BF, bold = true),
        "naiv5.directiveVal" to TokenStyleSpec(0xFF4338CA, 0xFFA5B4FC),
        "naiv5.tag" to TokenStyleSpec(0xFF0284C7, 0xFF38BDF8),
        "naiv5.section" to TokenStyleSpec(0xFF1D4ED8, 0xFF60A5FA, bold = true),
        "naiv5.settingKey" to TokenStyleSpec(0xFF0F766E, 0xFF2DD4BF),
        "naiv5.settingVal" to TokenStyleSpec(0xFFB45309, 0xFFFBBF24, bold = true),
        "naiv5.textDirective" to TokenStyleSpec(0xFFBE185D, 0xFFF472B6, bold = true),
        "naiv5.posWeightDelim" to TokenStyleSpec(0xFFB45309, 0xFFF59E0B, bold = true),
        "naiv5.posWeightText" to TokenStyleSpec(0xFF92400E, 0xFFFDE68A, bold = true),
        "naiv5.negWeightDelim" to TokenStyleSpec(0xFFDC2626, 0xFFF87171, bold = true),
        "naiv5.negWeightText" to TokenStyleSpec(0xFFB91C1C, 0xFFFCA5A5),
        "naiv5.emphDelim" to TokenStyleSpec(0xFFD97706, 0xFFFBBF24, bold = true),
        "naiv5.emphText" to TokenStyleSpec(0xFFB45309, 0xFFFCD34D),
        "naiv5.weakDelim" to TokenStyleSpec(0xFF4F46E5, 0xFF818CF8, bold = true),
        "naiv5.weakText" to TokenStyleSpec(0xFF4338CA, 0xFFA5B4FC),
        "naiv5.artist" to TokenStyleSpec(0xFF9333EA, 0xFFE879F9, bold = true),
        "naiv5.interaction" to TokenStyleSpec(0xFF059669, 0xFF34D399, bold = true),
        "naiv5.imageDelim" to TokenStyleSpec(0xFF0284C7, 0xFF38BDF8, bold = true),
        "naiv5.imageUrl" to TokenStyleSpec(0xFF64748B, 0xFF94A3B8),
        "naiv5.examplePrefix" to TokenStyleSpec(0xFF0284C7, 0xFF38BDF8, bold = true),
        "naiv5.exampleMetaKey" to TokenStyleSpec(0xFF6366F1, 0xFF818CF8, bold = true),
        "naiv5.exampleVal" to TokenStyleSpec(0xFF334155, 0xFFCBD5E1),
        "naiv5.rating" to TokenStyleSpec(0xFF7C3AED, 0xFFC084FC, bold = true),
        "naiv5.ratingSafe" to TokenStyleSpec(0xFF15803D, 0xFF4ADE80, bold = true),
        "naiv5.ratingMid" to TokenStyleSpec(0xFFC2410C, 0xFFFB923C, bold = true),
        "naiv5.ratingHigh" to TokenStyleSpec(0xFFDC2626, 0xFFF87171, bold = true),
        "comment" to TokenStyleSpec(0xFF64748B, 0xFF6B7280, italic = true),
        "number" to TokenStyleSpec(0xFF0284C7, 0xFF38BDF8),
        "delimiter" to TokenStyleSpec(0xFF64748B, 0xFF94A3B8),
    )

    private fun styleFor(token: String, isDark: Boolean): SpanStyle? {
        val spec = tokenStyles[token] ?: return null
        return SpanStyle(
            color = Color(if (isDark) spec.darkHex else spec.lightHex),
            fontWeight = if (spec.bold) FontWeight.SemiBold else null,
            fontStyle = if (spec.italic) FontStyle.Italic else null,
        )
    }

    // Root line-start rules
    private val noteRule = Regex("""^@note\s*[:：].*$""")
    private val visibilityDirectiveRule = Regex("""^@visibility\s*[:：]""", RegexOption.IGNORE_CASE)
    private val searchDirectiveRule = Regex("""^@search\s*[:：]""", RegexOption.IGNORE_CASE)
    private val tagsDirectiveRule = Regex("""^@tags\s*[:：]""", RegexOption.IGNORE_CASE)
    private val directiveRule = Regex("""^@[a-zA-Z0-9_-]+\s*[:：]""")
    private val mdHeadingRule = Regex("""^#{1,6}\s+.*$""")
    private val commentRule = Regex("""^\s*#.*$""")
    private val bracketSectionRule = Regex("""^\[(?:settings|base|uc|notes|examples|character\b[^\]]*)\]\s*$""")
    private val examplePrefixRule = Regex("""^>>\s*image:""")
    private val imageStartRule = Regex("""^!\[""")
    private val textDirectiveRule = Regex("""^Text:""")
    private val roleDirectiveRule = Regex("""^\s*(?:Character(?:\s+\d+)?|Description|角色(?:\s*\d+)?|描述)\s*[:：]""", RegexOption.IGNORE_CASE)
    private val novelaiSubCmdRule = Regex("""^\s*novelaiv5\s+(?:draw|config|ref)\b""")
    private val novelaiCmdRule = Regex("""^\s*novelaiv5\b""")
    private val drawCmdRule = Regex("""^\s*draw\b""", RegexOption.IGNORE_CASE)
    private val settingKeyRule = Regex("""^[a-z_][a-z0-9_]*(?=\s*=)""")

    // directiveValue / visibilityValue / searchValue / tagsValue
    private val directiveRatingRule = Regex("""\b(?:R-18G|R-18|R-15|R-12|G)\b(?:\*{1,2}(?!\*))?""", RegexOption.IGNORE_CASE)
    private val visibilityKeywordRule = Regex("""\b(?:search-only|hidden|always)\b""", RegexOption.IGNORE_CASE)
    private val searchKeywordRule = Regex("""\b(?:tags|filename|title|prompt|prompts|content|body|note|notes|none|all)\b""", RegexOption.IGNORE_CASE)
    private val directiveValRule = Regex("""[^,\s，]+""")

    // settingLine
    private val numberRule = Regex("""\b\d+(?:\.\d+)?\b""")
    private val settingValRule = Regex("""\b(?:on|off|true|false|V5 Full|V5 Curated|Square|Portrait|Landscape|None|Light|Standard|Light V5|Heavy V5|both|character|style|outfit|Euler Ancestral)\b""")

    // imageAlt / imageDest / exampleLine
    private val imageAltCloseRule = Regex("""\]\(""")
    private val exampleMetaKeyImgRule = Regex("""\b(?:rating|tags):""")
    private val exampleMetaKeyLineRule = Regex("""\|\s*(?:rating|tags|caption):""")
    private val ratingHighRule = Regex("""\b(?:R-18G|R-18)\b""")
    private val ratingMidRule = Regex("""\b(?:R-15|R-12)\b""")
    private val ratingSafeRule = Regex("""\bG\b""")
    private val imageAltValRule = Regex("""[^\]|]+""")
    private val imageDestUrlRule = Regex("""[^)]+""")
    private val exampleValRule = Regex("""[^|,\s]+""")

    // promptInline
    private val flagRule = Regex("""--(?:steps|size|scale|cfg-rescale|no-ref|ref|quality|uc-preset|sampler)\b""")
    private val negFlagRule = Regex("""(?:^|\s)-n(?=\s)""")
    private val negWeightDelimRule = Regex("""-\d+(?:\.\d+)?::""")
    private val posWeightDelimRule = Regex("""\d+(?:\.\d+)?::""")
    private val parenWeightRule = Regex("""\([^():\n]+:\s*[0-9.]+\)""")
    private val artistRule = Regex("""\bartist:[a-zA-Z0-9_.-]+""")
    private val interactionRule = Regex("""\b(?:source|target|mutual)#[a-zA-Z0-9_.-]+""")

    // negArg / bodies
    private val doubleQuotedRule = Regex(""""[^"]*"""")
    private val singleQuotedRule = Regex("""'[^']*'""")
    private val posWeightTextRule = Regex("""[^:\n]+""")
    private val negWeightTextRule = Regex("""[^:\n]+""")
    private val curlyTextRule = Regex("""[^}\n{]+""")
    private val bracketTextRule = Regex("""[^\]\n\[]+""")

    fun highlight(text: String, isDark: Boolean): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")
        val builder = AnnotatedString.Builder(text)
        val styleCache = HashMap<String, SpanStyle?>()
        fun cachedStyle(token: String): SpanStyle? = styleCache.getOrPut(token) { styleFor(token, isDark) }

        fun applySpan(token: String, start: Int, end: Int) {
            if (start >= end || token.isEmpty()) return
            val style = cachedStyle(token) ?: return
            builder.addStyle(style, start, end)
        }

        val stack = ArrayDeque<State>()
        stack.addLast(State.ROOT)

        var lineStart = 0
        val length = text.length
        while (lineStart <= length) {
            val nlIndex = text.indexOf('\n', lineStart)
            val rawLineEnd = if (nlIndex < 0) length else nlIndex
            val lineEnd = if (rawLineEnd > lineStart && text[rawLineEnd - 1] == '\r') rawLineEnd - 1 else rawLineEnd

            tokenizeLine(text, lineStart, lineEnd, stack, ::applySpan)

            if (nlIndex < 0) break
            lineStart = nlIndex + 1
        }

        return builder.toAnnotatedString()
    }

    private fun tokenizeLine(
        text: String,
        lineStart: Int,
        lineEnd: Int,
        stack: ArrayDeque<State>,
        emit: (token: String, start: Int, end: Int) -> Unit,
    ) {
        if (lineStart >= lineEnd) {
            popToRoot(stack)
            return
        }

        val line = text.substring(lineStart, lineEnd)
        var pos = 0
        val len = line.length

        while (pos < len) {
            val state = stack.lastOrNull() ?: State.ROOT
            pos = when (state) {
                State.ROOT -> stepRoot(line, pos, lineStart, stack, emit)
                State.DIRECTIVE_VALUE -> stepDirectiveValue(line, pos, lineStart, emit)
                State.VISIBILITY_VALUE -> stepVisibilityValue(line, pos, lineStart, emit)
                State.SEARCH_VALUE -> stepSearchValue(line, pos, lineStart, emit)
                State.TAGS_VALUE -> stepTagsValue(line, pos, lineStart, emit)
                State.SETTING_LINE -> stepSettingLine(line, pos, lineStart, emit)
                State.IMAGE_ALT -> stepImageAlt(line, pos, lineStart, stack, emit)
                State.IMAGE_DEST -> stepImageDest(line, pos, lineStart, stack, emit)
                State.EXAMPLE_LINE -> stepExampleLine(line, pos, lineStart, emit)
                State.NEG_ARG -> stepNegArg(line, pos, len, lineStart, stack, emit)
                State.POS_WEIGHT_BODY -> stepPosWeightBody(line, pos, len, lineStart, stack, emit)
                State.NEG_WEIGHT_BODY -> stepNegWeightBody(line, pos, len, lineStart, stack, emit)
                State.CURLY_EMPH -> stepCurlyEmph(line, pos, lineStart, stack, emit)
                State.BRACKET_WEAK -> stepBracketWeak(line, pos, lineStart, stack, emit)
            }
        }

        popToRoot(stack)
    }

    private fun stepRoot(
        line: String,
        pos: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        if (pos == 0) {
            noteRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.note", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            visibilityDirectiveRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.directive", lineStart, lineStart + m.range.last + 1)
                stack.addLast(State.VISIBILITY_VALUE)
                return m.range.last + 1
            }
            searchDirectiveRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.directive", lineStart, lineStart + m.range.last + 1)
                stack.addLast(State.SEARCH_VALUE)
                return m.range.last + 1
            }
            tagsDirectiveRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.directive", lineStart, lineStart + m.range.last + 1)
                stack.addLast(State.TAGS_VALUE)
                return m.range.last + 1
            }
            directiveRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.directive", lineStart, lineStart + m.range.last + 1)
                stack.addLast(State.DIRECTIVE_VALUE)
                return m.range.last + 1
            }
            mdHeadingRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.section", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            commentRule.matchAt(line, 0)?.let { m ->
                emit("comment", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            bracketSectionRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.section", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            examplePrefixRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.examplePrefix", lineStart, lineStart + m.range.last + 1)
                stack.addLast(State.EXAMPLE_LINE)
                return m.range.last + 1
            }
            imageStartRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.imageDelim", lineStart, lineStart + m.range.last + 1)
                stack.addLast(State.IMAGE_ALT)
                return m.range.last + 1
            }
            textDirectiveRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.textDirective", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            roleDirectiveRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.textDirective", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            novelaiSubCmdRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.command", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            novelaiCmdRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.command", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            drawCmdRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.command", lineStart, lineStart + m.range.last + 1)
                return m.range.last + 1
            }
            settingKeyRule.matchAt(line, 0)?.let { m ->
                emit("naiv5.settingKey", lineStart, lineStart + m.range.last + 1)
                stack.addLast(State.SETTING_LINE)
                return m.range.last + 1
            }
        }
        return matchPromptInline(line, pos, lineStart, stack, emit)
    }

    private fun stepDirectiveValue(
        line: String,
        pos: Int,
        lineStart: Int,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        directiveRatingRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.rating", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        if (line[pos] == ',' || line[pos] == '，') {
            emit("delimiter", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        directiveValRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.directiveVal", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepVisibilityValue(
        line: String,
        pos: Int,
        lineStart: Int,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        visibilityKeywordRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.directiveKeyword", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        if (line[pos] == ',' || line[pos] == '，') {
            emit("delimiter", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        directiveValRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.directiveVal", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepSearchValue(
        line: String,
        pos: Int,
        lineStart: Int,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        searchKeywordRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.directiveKeyword", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        if (line[pos] == ',' || line[pos] == '，') {
            emit("delimiter", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        directiveValRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.directiveVal", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepTagsValue(
        line: String,
        pos: Int,
        lineStart: Int,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        if (line[pos] == ',' || line[pos] == '，') {
            emit("delimiter", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        directiveValRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.tag", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepSettingLine(
        line: String,
        pos: Int,
        lineStart: Int,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        if (line[pos] == '=') {
            emit("delimiter", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        settingValRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.settingVal", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        numberRule.matchAt(line, pos)?.let { m ->
            emit("number", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepImageAlt(
        line: String,
        pos: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        imageAltCloseRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.imageDelim", lineStart + pos, lineStart + m.range.last + 1)
            stack.addLast(State.IMAGE_DEST)
            return m.range.last + 1
        }
        exampleMetaKeyImgRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.exampleMetaKey", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        ratingHighRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.ratingHigh", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        ratingMidRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.ratingMid", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        ratingSafeRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.ratingSafe", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        if (line[pos] == '|') {
            emit("delimiter", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        imageAltValRule.matchAt(line, pos)?.let { m ->
            val stop = findImageAltMetaBoundary(line, pos, m.range.last + 1)
            emit("naiv5.exampleVal", lineStart + pos, lineStart + stop)
            return stop
        }
        return pos + 1
    }

    private fun stepImageDest(
        line: String,
        pos: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        if (line[pos] == ')') {
            emit("naiv5.imageDelim", lineStart + pos, lineStart + pos + 1)
            popToRoot(stack)
            return pos + 1
        }
        imageDestUrlRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.imageUrl", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepExampleLine(
        line: String,
        pos: Int,
        lineStart: Int,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        exampleMetaKeyLineRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.exampleMetaKey", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        ratingHighRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.ratingHigh", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        ratingMidRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.ratingMid", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        ratingSafeRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.ratingSafe", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        if (line[pos] == '|' || line[pos] == ',') {
            emit("delimiter", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        exampleValRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.exampleVal", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepNegArg(
        line: String,
        pos: Int,
        len: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        doubleQuotedRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.negWeightText", lineStart + pos, lineStart + m.range.last + 1)
            stack.removeLastOrNull()
            return m.range.last + 1
        }
        singleQuotedRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.negWeightText", lineStart + pos, lineStart + m.range.last + 1)
            stack.removeLastOrNull()
            return m.range.last + 1
        }
        if (line[pos].isWhitespace()) {
            return pos + 1
        }
        emit("naiv5.negWeightText", lineStart + pos, lineStart + len)
        stack.removeLastOrNull()
        return len
    }

    private fun stepPosWeightBody(
        line: String,
        pos: Int,
        len: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        if (pos + 1 < len && line[pos] == ':' && line[pos + 1] == ':') {
            emit("naiv5.posWeightDelim", lineStart + pos, lineStart + pos + 2)
            stack.removeLastOrNull()
            return pos + 2
        }
        artistRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.artist", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        interactionRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.interaction", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        if (line[pos] == ':') {
            emit("naiv5.posWeightText", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        posWeightTextRule.matchAt(line, pos)?.let { m ->
            val stop = findInlineSpecialStop(line, pos, m.range.last + 1)
            emit("naiv5.posWeightText", lineStart + pos, lineStart + stop)
            return stop
        }
        return pos + 1
    }

    private fun stepNegWeightBody(
        line: String,
        pos: Int,
        len: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        if (pos + 1 < len && line[pos] == ':' && line[pos + 1] == ':') {
            emit("naiv5.negWeightDelim", lineStart + pos, lineStart + pos + 2)
            stack.removeLastOrNull()
            return pos + 2
        }
        if (line[pos] == ':') {
            emit("naiv5.negWeightText", lineStart + pos, lineStart + pos + 1)
            return pos + 1
        }
        negWeightTextRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.negWeightText", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepCurlyEmph(
        line: String,
        pos: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        if (line[pos] == '}') {
            emit("naiv5.emphDelim", lineStart + pos, lineStart + pos + 1)
            stack.removeLastOrNull()
            return pos + 1
        }
        if (line[pos] == '{') {
            emit("naiv5.emphDelim", lineStart + pos, lineStart + pos + 1)
            stack.addLast(State.CURLY_EMPH)
            return pos + 1
        }
        curlyTextRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.emphText", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun stepBracketWeak(
        line: String,
        pos: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (String, Int, Int) -> Unit,
    ): Int {
        if (line[pos] == ']') {
            emit("naiv5.weakDelim", lineStart + pos, lineStart + pos + 1)
            stack.removeLastOrNull()
            return pos + 1
        }
        if (line[pos] == '[') {
            emit("naiv5.weakDelim", lineStart + pos, lineStart + pos + 1)
            stack.addLast(State.BRACKET_WEAK)
            return pos + 1
        }
        bracketTextRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.weakText", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        return pos + 1
    }

    private fun matchPromptInline(
        line: String,
        pos: Int,
        lineStart: Int,
        stack: ArrayDeque<State>,
        emit: (token: String, start: Int, end: Int) -> Unit,
    ): Int {
        flagRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.flag", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        negFlagRule.matchAt(line, pos)?.let { m ->
            val flagStart = if (line[pos].isWhitespace()) pos + 1 else pos
            emit("naiv5.negFlag", lineStart + flagStart, lineStart + m.range.last + 1)
            stack.addLast(State.NEG_ARG)
            return m.range.last + 1
        }
        negWeightDelimRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.negWeightDelim", lineStart + pos, lineStart + m.range.last + 1)
            stack.addLast(State.NEG_WEIGHT_BODY)
            return m.range.last + 1
        }
        posWeightDelimRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.posWeightDelim", lineStart + pos, lineStart + m.range.last + 1)
            stack.addLast(State.POS_WEIGHT_BODY)
            return m.range.last + 1
        }
        parenWeightRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.posWeightText", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        artistRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.artist", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        interactionRule.matchAt(line, pos)?.let { m ->
            emit("naiv5.interaction", lineStart + pos, lineStart + m.range.last + 1)
            return m.range.last + 1
        }
        if (line[pos] == '{') {
            emit("naiv5.emphDelim", lineStart + pos, lineStart + pos + 1)
            stack.addLast(State.CURLY_EMPH)
            return pos + 1
        }
        if (line[pos] == '[') {
            emit("naiv5.weakDelim", lineStart + pos, lineStart + pos + 1)
            stack.addLast(State.BRACKET_WEAK)
            return pos + 1
        }
        return pos + 1
    }

    private fun findImageAltMetaBoundary(line: String, start: Int, maxEnd: Int): Int {
        val slice = line.substring(start, maxEnd)
        val metaHit = exampleMetaKeyImgRule.find(slice)?.range?.first
        val highHit = ratingHighRule.find(slice)?.range?.first
        val midHit = ratingMidRule.find(slice)?.range?.first
        val safeHit = ratingSafeRule.find(slice)?.range?.first
        val earliest = listOfNotNull(metaHit, highHit, midHit, safeHit).filter { it > 0 }.minOrNull()
        return if (earliest != null) start + earliest else maxEnd
    }

    private fun findInlineSpecialStop(line: String, start: Int, maxEnd: Int): Int {
        val slice = line.substring(start, maxEnd)
        val artistHit = artistRule.find(slice)?.range?.first
        val interHit = interactionRule.find(slice)?.range?.first
        val earliest = listOfNotNull(artistHit, interHit).filter { it > 0 }.minOrNull()
        return if (earliest != null) start + earliest else maxEnd
    }

    private fun popToRoot(stack: ArrayDeque<State>) {
        stack.clear()
        stack.addLast(State.ROOT)
    }
}
