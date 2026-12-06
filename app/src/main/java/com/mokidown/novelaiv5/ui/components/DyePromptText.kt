package com.mokidown.novelaiv5.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mokidown.novelaiv5.parser.DyeKind
import com.mokidown.novelaiv5.parser.PromptTokenizer
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont

@Composable
fun DyedPromptPreviewText(
    text: String,
    maxLines: Int = 2,
    color: Color = Color.White.copy(alpha = 0.92f),
    modifier: Modifier = Modifier,
) {
    DyedPromptText(
        text = text,
        color = color,
        style = TextStyle(fontFamily = PromptMonoFont, fontSize = 12.sp, lineHeight = 17.5.sp),
        modifier = modifier,
        maxLines = maxLines,
    )
}

@Composable
internal fun DyedPromptText(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    val washes = remember(text) {
        var start = 0
        PromptTokenizer.tokenize(text).tokens.mapNotNull { token ->
            val end = start + token.text.length
            val wash = token.dyeKind?.let { TextWash(start, end, Color(it.colorHex)) }
            start = end
            wash
        }
    }

    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        color = color,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it },
        modifier = modifier.drawBehind {
            val measured = layout ?: return@drawBehind
            val visibleEnd = measured.getLineEnd(measured.lineCount - 1, visibleEnd = true)
            for (wash in washes) {
                if (wash.start >= visibleEnd) break
                val firstLine = measured.getLineForOffset(wash.start)
                val lastLine = measured.getLineForOffset(minOf(wash.end, visibleEnd) - 1)
                for (line in firstLine..lastLine) {
                    val start = maxOf(wash.start, measured.getLineStart(line))
                    val end = minOf(wash.end, measured.getLineEnd(line, visibleEnd = true))
                    if (start >= end) continue

                    val lineTop = measured.getLineTop(line)
                    val lineHeight = measured.getLineBottom(line) - lineTop
                    val glyphHeight = minOf(style.fontSize.toPx() * 1.2f, lineHeight)
                    val glyphTop = lineTop + (lineHeight - glyphHeight) / 2f
                    val path = measured.getPathForRange(start, end)
                    // MokiDown's brush starts at 44% and ends at 96% of the text box.
                    clipRect(top = glyphTop + glyphHeight * 0.44f, bottom = glyphTop + glyphHeight * 0.96f) {
                        drawPath(path, wash.color.copy(alpha = 0.28f))
                    }
                }
            }
        },
    )
}

@Composable
fun DyeLegendRow(
    usedKinds: Set<DyeKind>,
    modifier: Modifier = Modifier,
) {
    if (usedKinds.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        usedKinds.forEach { kind ->
            val accent = Color(kind.colorHex)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = kind.label,
                    fontSize = 11.sp,
                    color = accent,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

private data class TextWash(val start: Int, val end: Int, val color: Color)
