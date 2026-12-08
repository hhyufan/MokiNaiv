package com.mokidown.novelaiv5.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mokidown.novelaiv5.parser.Naiv5SyntaxHighlighter
import com.mokidown.novelaiv5.parser.PromptBilingual
import com.mokidown.novelaiv5.ui.theme.LocalAppDarkTheme

internal data class InlinePromptEditor(
    val display: TransformedText,
    val visualTransformation: VisualTransformation,
    val commands: List<String?>,
    val translations: PromptTranslations,
)

@Composable
internal fun rememberInlinePromptEditor(source: String): InlinePromptEditor {
    val draft = remember(source) { PromptBilingual.parseDraft(source) }
    val lineQueries = remember(draft) {
        draft.sourceLines.mapValues { (_, fragments) ->
            fragments.map { fragment -> PromptBilingual.queries(fragment) }
        }
    }
    val queries = remember(draft, lineQueries) {
        buildSet {
            lineQueries.values.forEach { line -> line.forEach(::addAll) }
            draft.prompts.flatMap(PromptBilingual::groups).forEach { group ->
                group.lines.forEach { addAll(PromptBilingual.queries(it)) }
            }
        }
    }
    val translation = rememberPromptTranslations(queries)
    val values = translation.values
    val pendingLabel = if (translation.failure == null) "正在翻译…" else "译文暂不可用"
    val lines = remember(draft, lineQueries, values, pendingLabel) {
        buildMap {
            for ((index, fragments) in draft.sourceLines) {
                val visible = fragments.mapIndexedNotNull { part, fragment ->
                    if (lineQueries.getValue(index)[part].isEmpty()) return@mapIndexedNotNull null
                    PromptBilingual.inlineCounterpart(fragment, values) ?: pendingLabel
                }
                if (visible.isNotEmpty()) put(index, visible.joinToString("  ·  "))
            }
        }
    }
    val dark = LocalAppDarkTheme.current
    val highlighted = remember(source, dark) { Naiv5SyntaxHighlighter.highlight(source, dark) }
    val color = MaterialTheme.colorScheme.primary
    val display = remember(highlighted, lines, color) {
        inlinePromptText(highlighted, lines, SpanStyle(color = color, fontSize = 12.sp))
    }
    val commands = remember(draft.prompts, values) {
        draft.prompts.map { PromptBilingual.englishCommand(it, values) }
    }
    val transformation = remember(source, display) {
        VisualTransformation { raw ->
            if (raw.text == source) display else VisualTransformation.None.filter(raw)
        }
    }
    return InlinePromptEditor(display, transformation, commands, translation)
}

@Composable
internal fun InlinePromptActions(
    editor: InlinePromptEditor,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (editor.commands.isEmpty()) return
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    val commands = editor.commands
    fun copy(command: String) {
        clipboard.setText(AnnotatedString(command))
        onCopied("Bot 指令")
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val status = editor.translations.failure ?: editor.translations.message.orEmpty()
        if (status.isEmpty()) {
            Spacer(Modifier.weight(1f))
        } else {
            Text(
                status,
                style = MaterialTheme.typography.labelSmall,
                color = if (editor.translations.failure != null) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        if (editor.translations.failure != null) {
            if (editor.translations.needsModel) {
                TranslationSettingsButton(compact = true)
            } else {
                TextButton(onClick = editor.translations.retry, enabled = enabled) { Text("重试") }
            }
        }
        Box {
            TextButton(
                enabled = enabled && commands.any { it != null },
                onClick = {
                    if (commands.size == 1) commands.single()?.let(::copy) else menuOpen = true
                },
            ) {
                PromptCopyIcon(
                    copied = false,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = LocalContentColor.current,
                )
                Text("复制 Bot 指令", modifier = Modifier.padding(start = 6.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                commands.forEachIndexed { index, command ->
                    DropdownMenuItem(
                        text = { Text("复制指令 ${index + 1}") },
                        enabled = command != null,
                        onClick = {
                            menuOpen = false
                            command?.let(::copy)
                        },
                    )
                }
            }
        }
    }
}

internal fun inlinePromptText(
    source: AnnotatedString,
    lines: Map<Int, String>,
    style: SpanStyle,
): TransformedText {
    if (lines.isEmpty()) return TransformedText(source, OffsetMapping.Identity)

    val text = AnnotatedString.Builder()
    val insertions = mutableListOf<TranslationInsertion>()
    var offset = 0
    var lastInsertion = 0
    source.text.splitToSequence('\n').forEachIndexed { index, line ->
        val value = lines[index]
        if (value != null) {
            val end = offset + line.removeSuffix("\r").length
            text.append(source, lastInsertion, end)
            val start = text.length
            text.withStyle(style) {
                append("\n  ↳ ")
                append(value)
            }
            insertions.add(TranslationInsertion(end, start, text.length))
            lastInsertion = end
        }
        offset += line.length + 1
    }
    text.append(source, lastInsertion, source.length)

    return TransformedText(text.toAnnotatedString(), object : OffsetMapping {
        // The caret at the end of a source line stays above its generated translation.
        override fun originalToTransformed(offset: Int): Int {
            val found = insertions.binarySearchBy(offset, selector = TranslationInsertion::sourceEnd)
            val preceding = if (found >= 0) found - 1 else -found - 2
            val insertion = insertions.getOrNull(preceding) ?: return offset
            return offset + insertion.displayEnd - insertion.sourceEnd
        }

        override fun transformedToOriginal(offset: Int): Int {
            val found = insertions.binarySearchBy(offset, selector = TranslationInsertion::displayStart)
            val insertion = insertions.getOrNull(if (found >= 0) found else -found - 2) ?: return offset
            return insertion.sourceEnd + (offset - insertion.displayEnd).coerceAtLeast(0)
        }
    })
}

private data class TranslationInsertion(val sourceEnd: Int, val displayStart: Int, val displayEnd: Int)
