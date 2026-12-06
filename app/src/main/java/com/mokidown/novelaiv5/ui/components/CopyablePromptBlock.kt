package com.mokidown.novelaiv5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mokidown.novelaiv5.R
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont
import kotlinx.coroutines.delay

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
    val colors = MaterialTheme.colorScheme
    var copied by remember(text) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 3.5.dp, height = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accentColor),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                }

                val btnAccent = if (copied) Color(0xFF10B981) else colors.primary
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (copied) btnAccent.copy(alpha = 0.12f) else colors.primaryContainer,
                    border = BorderStroke(
                        1.dp,
                        if (copied) btnAccent.copy(alpha = 0.4f) else colors.primary.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(text))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            copied = true
                            onCopied?.invoke(title)
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PromptCopyIcon(
                            copied = copied,
                            contentDescription = "复制$title",
                            tint = if (copied) btnAccent else colors.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (copied) "已复制" else "复制",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (copied) btnAccent else colors.primary,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
                    SelectionContainer {
                        DyedPromptText(
                            text = text,
                            color = colors.onSurface,
                            style = TextStyle(fontFamily = PromptMonoFont, fontSize = 12.5.sp, lineHeight = 19.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PromptCopyIcon(
    copied: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    if (copied) {
        Icon(Icons.Rounded.Check, contentDescription, modifier, tint = tint)
    } else {
        Icon(painterResource(R.drawable.mokidown_copy), contentDescription, modifier, tint = tint)
    }
}
