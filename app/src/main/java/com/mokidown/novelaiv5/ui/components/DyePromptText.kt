package com.mokidown.novelaiv5.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mokidown.novelaiv5.parser.DyeKind
import com.mokidown.novelaiv5.parser.PromptTokenizer
import com.mokidown.novelaiv5.parser.TokenizedPrompt
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont
import kotlinx.coroutines.delay

@Composable
fun rememberDyedPrompt(
    text: String,
    darkSurface: Boolean = true,
): Pair<AnnotatedString, Set<DyeKind>> {
    val tokenized: TokenizedPrompt = remember(text) { PromptTokenizer.tokenize(text) }
    val annotated = remember(tokenized, darkSurface) {
        buildAnnotatedString {
            for (token in tokenized.tokens) {
                val kind = token.dyeKind
                if (kind == null) {
                    append(token.text)
                } else {
                    val base = Color(kind.colorHex)
                    val bgAlpha = if (darkSurface) 0.22f else 0.14f
                    val fg = if (darkSurface) lerpToWhite(base, 0.35f) else lerpToBlack(base, 0.20f)
                    withStyle(
                        SpanStyle(
                            background = base.copy(alpha = bgAlpha),
                            color = fg,
                            fontWeight = FontWeight.Medium,
                        ),
                    ) {
                        append(token.text)
                    }
                }
            }
        }
    }
    return annotated to tokenized.usedKinds
}

@Composable
fun DyedPromptPreviewText(
    text: String,
    maxLines: Int = 2,
    darkSurface: Boolean = true,
    color: Color = Color.White.copy(alpha = 0.92f),
    modifier: Modifier = Modifier,
) {
    val (annotated, _) = rememberDyedPrompt(text = text, darkSurface = darkSurface)
    Text(
        text = annotated,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        color = color,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontFamily = PromptMonoFont,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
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

@Composable
fun CopyablePromptBlock(
    title: String,
    text: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onCopied: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var copied by remember(text) { mutableStateOf(false) }
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val (annotated, _) = rememberDyedPrompt(text = text, darkSurface = isDarkSurface)

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accentColor),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                FilledTonalButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(text))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        copied = true
                        onCopied?.invoke(title)
                    },
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "复制$title",
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (copied) "已复制" else "复制",
                        fontSize = 12.sp,
                    )
                }
            }

            SelectionContainer {
                Text(
                    text = annotated,
                    fontFamily = PromptMonoFont,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun lerpToWhite(color: Color, amount: Float): Color = Color(
    red = color.red + (1f - color.red) * amount,
    green = color.green + (1f - color.green) * amount,
    blue = color.blue + (1f - color.blue) * amount,
    alpha = 1f,
)

private fun lerpToBlack(color: Color, amount: Float): Color = Color(
    red = color.red * (1f - amount),
    green = color.green * (1f - amount),
    blue = color.blue * (1f - amount),
    alpha = 1f,
)
