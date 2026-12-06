package com.mokidown.novelaiv5.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.mokidown.novelaiv5.parser.Naiv5SyntaxHighlighter
import com.mokidown.novelaiv5.ui.theme.LocalAppDarkTheme
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun Naiv5SourceEditorDialog(
    fileName: String,
    initialContent: String,
    onSave: (String) -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isDark = LocalAppDarkTheme.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var fieldValue by remember(initialContent) { mutableStateOf(TextFieldValue(initialContent)) }
    var wordWrap by remember { mutableStateOf(true) }
    var copied by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val isDirty = fieldValue.text != initialContent

    val lineStartOffsets = remember(fieldValue.text) {
        buildList {
            add(0)
            fieldValue.text.forEachIndexed { index, ch ->
                if (ch == '\n') add(index + 1)
            }
        }
    }
    val lineCount = lineStartOffsets.size

    val cursorOffset = fieldValue.selection.start.coerceIn(0, fieldValue.text.length)
    val activeLineIndex = remember(lineStartOffsets, cursorOffset) {
        var lo = 0
        var hi = lineStartOffsets.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lineStartOffsets[mid] <= cursorOffset) lo = mid + 1 else hi = mid - 1
        }
        hi.coerceAtLeast(0)
    }
    val activeColumn = (cursorOffset - lineStartOffsets[activeLineIndex] + 1).coerceAtLeast(1)

    val visualTransformation = remember(isDark) {
        var cachedRaw: String? = null
        var cachedAnnotated: AnnotatedString? = null
        VisualTransformation { raw ->
            val annotated = if (cachedRaw == raw.text && cachedAnnotated != null) {
                cachedAnnotated!!
            } else {
                Naiv5SyntaxHighlighter.highlight(raw.text, isDark).also {
                    cachedRaw = raw.text
                    cachedAnnotated = it
                }
            }
            TransformedText(annotated, OffsetMapping.Identity)
        }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1400)
            copied = false
        }
    }

    fun requestClose() {
        if (isDirty) {
            confirmDiscard = true
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
            if (dialogWindow != null) {
                WindowCompat.getInsetsController(dialogWindow, dialogView).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
        BackHandler(onBack = ::requestClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // 1. Header Toolbar
            Surface(
                color = colors.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = ::requestClose) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭源码编辑器",
                            tint = colors.onSurface,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                    ) {
                        Text(
                            text = fileName,
                            fontFamily = PromptMonoFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "源码编辑 · $lineCount 行",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant,
                            )
                            if (isDirty) {
                                Text(
                                    text = "● 未保存",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.primary,
                                )
                            }
                        }
                    }

                    IconButton(onClick = { wordWrap = !wordWrap }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.WrapText,
                            contentDescription = if (wordWrap) "关闭自动换行" else "开启自动换行",
                            tint = if (wordWrap) colors.primary else colors.onSurfaceVariant,
                        )
                    }

                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(fieldValue.text))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            copied = true
                            onCopied()
                        },
                    ) {
                        PromptCopyIcon(
                            copied = copied,
                            contentDescription = "复制源码",
                            tint = if (copied) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    Spacer(Modifier.width(2.dp))

                    Button(
                        onClick = { onSave(fieldValue.text) },
                        enabled = isDirty,
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.surfaceContainerHigh,
                            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.6f),
                        ),
                    ) {
                        Text("保存", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            HorizontalDivider(color = colors.outlineVariant)

            // 2. Editor Area (Synchronized Line-Number Gutter + Highlighted BasicTextField)
            val verticalScroll = rememberScrollState()
            val horizontalScroll = rememberScrollState()
            val digitCount = maxOf(2, lineCount.toString().length)
            val gutterWidth = (18 + digitCount * 8).dp
            val activeLineBandColor = colors.primary.copy(alpha = if (isDark) 0.11f else 0.06f)

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(colors.surfaceContainerLowest)
                    .verticalScroll(verticalScroll),
            ) {
                // Line Number Gutter
                Box(
                    modifier = Modifier
                        .width(gutterWidth)
                        .background(colors.surfaceContainerLow)
                        .padding(top = 12.dp, bottom = 28.dp, start = 4.dp, end = 8.dp),
                ) {
                    val measured = layoutResult
                    if (measured != null) {
                        val maxTextLen = measured.layoutInput.text.length
                        val activeRangeStart = lineStartOffsets[activeLineIndex].coerceIn(0, maxTextLen)
                        val activeRangeEnd = if (activeLineIndex + 1 < lineStartOffsets.size) {
                            (lineStartOffsets[activeLineIndex + 1] - 1).coerceIn(activeRangeStart, maxTextLen)
                        } else {
                            maxTextLen
                        }
                        val activeVisStart = measured.getLineForOffset(activeRangeStart)
                        val activeVisEnd = measured.getLineForOffset(activeRangeEnd)
                        val bandTop = measured.getLineTop(activeVisStart)
                        val bandBottom = measured.getLineBottom(activeVisEnd)
                        val bandHeightDp = with(density) { (bandBottom - bandTop).toDp() }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(0, bandTop.roundToInt()) }
                                .height(bandHeightDp)
                                .background(activeLineBandColor, RoundedCornerShape(4.dp)),
                        )

                        for (i in 0 until lineCount) {
                            val offset = lineStartOffsets[i].coerceIn(0, maxTextLen)
                            val visualLine = measured.getLineForOffset(offset)
                            val topPx = measured.getLineTop(visualLine)
                            val lineHeightDp = with(density) {
                                (measured.getLineBottom(visualLine) - topPx).toDp()
                            }
                            val isActiveLine = i == activeLineIndex
                            Box(
                                contentAlignment = Alignment.CenterEnd,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset { IntOffset(0, topPx.roundToInt()) }
                                    .height(lineHeightDp),
                            ) {
                                Text(
                                    text = "${i + 1}",
                                    fontFamily = PromptMonoFont,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isActiveLine) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isActiveLine) {
                                        colors.primary
                                    } else {
                                        colors.onSurfaceVariant.copy(alpha = 0.65f)
                                    },
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                    } else {
                        // Fallback before first layout pass
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                        ) {
                            for (i in 0 until lineCount) {
                                Text(
                                    text = "${i + 1}",
                                    fontFamily = PromptMonoFont,
                                    fontSize = 11.5.sp,
                                    lineHeight = 20.sp,
                                    color = if (i == activeLineIndex) {
                                        colors.primary
                                    } else {
                                        colors.onSurfaceVariant.copy(alpha = 0.65f)
                                    },
                                )
                            }
                        }
                    }

                    // Ensure gutter matches editor height even before measurement settles
                    Spacer(
                        modifier = Modifier.height(
                            with(density) { (layoutResult?.size?.height ?: 0).toDp() },
                        ),
                    )
                }

                VerticalDivider(color = colors.outlineVariant)

                // Highlighted Code Editor
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    val minEditorWidth = maxWidth
                    val editorModifier = if (wordWrap) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .horizontalScroll(horizontalScroll)
                            .widthIn(min = minEditorWidth)
                    }

                    Box(
                        modifier = editorModifier
                            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 28.dp),
                    ) {
                        BasicTextField(
                            value = fieldValue,
                            onValueChange = { fieldValue = it },
                            textStyle = TextStyle(
                                fontFamily = PromptMonoFont,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = colors.onSurface,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            visualTransformation = visualTransformation,
                            onTextLayout = { layoutResult = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val measured = layoutResult ?: return@drawBehind
                                    val maxTextLen = measured.layoutInput.text.length
                                    val startOff = lineStartOffsets[activeLineIndex].coerceIn(0, maxTextLen)
                                    val endOff = if (activeLineIndex + 1 < lineStartOffsets.size) {
                                        (lineStartOffsets[activeLineIndex + 1] - 1).coerceIn(startOff, maxTextLen)
                                    } else {
                                        maxTextLen
                                    }
                                    val visStart = measured.getLineForOffset(startOff)
                                    val visEnd = measured.getLineForOffset(endOff)
                                    val top = measured.getLineTop(visStart)
                                    val bottom = measured.getLineBottom(visEnd)
                                    drawRect(
                                        color = activeLineBandColor,
                                        topLeft = Offset(0f, top),
                                        size = Size(size.width, (bottom - top).coerceAtLeast(0f)),
                                    )
                                },
                        )
                    }
                }
            }

            // 3. Bottom IDE Status Strip
            HorizontalDivider(color = colors.outlineVariant)
            Surface(
                color = colors.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = colors.primaryContainer,
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
                        ) {
                            Text(
                                text = "NAIV5",
                                fontFamily = PromptMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                            )
                        }
                        Text(
                            text = "Ln ${activeLineIndex + 1}, Col $activeColumn",
                            fontFamily = PromptMonoFont,
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (wordWrap) "换行" else "不换行",
                            fontSize = 11.sp,
                            color = colors.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { wordWrap = !wordWrap }
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                        Text(
                            text = "${fieldValue.text.length} 字符",
                            fontFamily = PromptMonoFont,
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(16.dp),
            title = { Text("放弃未保存的修改？", color = colors.onSurface) },
            text = { Text("当前源码存在未保存的更改，关闭后将不会保留。", color = colors.onSurfaceVariant) },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("继续编辑") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDiscard = false
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error),
                ) { Text("放弃修改") }
            },
        )
    }
}
