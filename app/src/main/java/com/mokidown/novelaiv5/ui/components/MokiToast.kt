package com.mokidown.novelaiv5.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay

enum class MessageTone { SUCCESS, ERROR }

class MokiMessage(val text: String, val tone: MessageTone = MessageTone.SUCCESS)

@Composable
fun MokiToast(message: MokiMessage?, onDismiss: (MokiMessage) -> Unit) {
    if (message == null) return
    val visibility = remember(message) { MutableTransitionState(false).apply { targetState = true } }
    val accessibility = LocalAccessibilityManager.current
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.getTop(density) + with(density) { 68.dp.roundToPx() }
    val colors = MaterialTheme.colorScheme
    val accent = if (message.tone == MessageTone.ERROR) colors.error else colors.primary
    val icon = if (message.tone == MessageTone.ERROR) Icons.Rounded.ErrorOutline else Icons.Rounded.Check

    LaunchedEffect(message) {
        delay(accessibility?.calculateRecommendedTimeoutMillis(3700, containsIcons = true, containsText = true, containsControls = true) ?: 3700)
        visibility.targetState = false
        delay(240)
        onDismiss(message)
    }

    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, top),
        properties = PopupProperties(focusable = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn() + slideInVertically { -it / 3 },
            exit = fadeOut() + slideOutVertically { -it / 3 },
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 380.dp),
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                contentColor = colors.onSurface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = message.text,
                        modifier = Modifier.weight(1f, fill = false).padding(vertical = 10.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    IconButton(onClick = { onDismiss(message) }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "关闭提示",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
