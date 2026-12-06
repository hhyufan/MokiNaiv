package com.mokidown.novelaiv5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.ui.theme.LocalAppDarkTheme
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont

@Composable
fun RatingPill(
    level: RatingLevel,
    stars: Int = 0,
    compact: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalAppDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val accent = Color(level.colorHex)
    val label = buildString {
        append(if (compact) level.mark else level.code)
        if (stars > 0) append("*".repeat(stars.coerceAtMost(2)))
    }
    val shape = RoundedCornerShape(8.dp)
    val baseSurface = if (compact) {
        colors.surface.copy(alpha = if (isDark) 0.88f else 0.92f)
    } else {
        colors.surface.copy(alpha = 0.85f)
    }
    val tintOverlay = accent.copy(alpha = if (isDark) 0.18f else 0.12f)
    val borderColor = accent.copy(alpha = if (isDark) 0.50f else 0.42f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(shape)
            .background(baseSurface)
            .background(tintOverlay)
            .border(1.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 2.5.dp else 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.5.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Text(
            text = label,
            color = accent,
            fontSize = if (compact) 10.5.sp else 11.5.sp,
            fontFamily = PromptMonoFont,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
fun SizeTagPill(
    sizeText: String,
    compact: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val clean = sizeText.trim()
    if (clean.isEmpty()) return
    val isDark = LocalAppDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val baseSurface = colors.surface.copy(alpha = if (isDark) 0.88f else 0.92f)
    val tintOverlay = colors.primary.copy(alpha = if (isDark) 0.18f else 0.10f)
    val borderColor = colors.primary.copy(alpha = if (isDark) 0.48f else 0.35f)
    val textColor = if (isDark) colors.onPrimaryContainer else colors.primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(baseSurface)
            .background(tintOverlay)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 2.5.dp else 4.dp),
    ) {
        Text(
            text = clean,
            color = textColor,
            fontSize = if (compact) 10.sp else 11.sp,
            fontFamily = PromptMonoFont,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
fun RatingPickerButton(
    current: RatingLevel,
    onSelect: (RatingLevel) -> Unit,
    compact: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box {
        RatingPill(
            level = current,
            compact = compact,
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.surface,
        ) {
            RatingLevel.entries.forEach { option ->
                val isSelected = option == current
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(option.colorHex)),
                            )
                            Text(
                                text = option.label,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) colors.primary else colors.onSurface,
                            )
                        }
                    },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
fun FileRatingPickerButton(
    current: FileRating,
    imageCount: Int = 0,
    defaultSyncImages: Boolean = true,
    compact: Boolean = true,
    onSelect: (FileRating, syncImages: Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        RatingPill(
            level = current.level,
            stars = current.stars,
            compact = compact,
            onClick = { expanded = true },
        )
        FileRatingDropdownMenu(
            expanded = expanded,
            current = current,
            imageCount = imageCount,
            defaultSyncImages = defaultSyncImages,
            onDismiss = { expanded = false },
            onSelect = onSelect,
        )
    }
}

@Composable
fun FileRatingDropdownMenu(
    expanded: Boolean,
    current: FileRating,
    imageCount: Int,
    defaultSyncImages: Boolean,
    onDismiss: () -> Unit,
    onSelect: (FileRating, syncImages: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var draftStars by remember(expanded, current.stars) { mutableIntStateOf(current.stars.coerceIn(0, 2)) }
    var syncImages by remember(expanded, defaultSyncImages) { mutableStateOf(defaultSyncImages) }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
    ) {
        Text(
            text = "文件年龄分级",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
        RatingLevel.entries.forEach { option ->
            val isSelected = option == current.level
            DropdownMenuItem(
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(option.colorHex)),
                        )
                        Text(
                            text = option.label,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) colors.primary else colors.onSurface,
                        )
                    }
                },
                trailingIcon = {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
                onClick = {
                    onDismiss()
                    onSelect(FileRating(option, draftStars), syncImages)
                },
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            color = colors.outlineVariant,
        )

        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "放行标记",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    0 to "默认",
                    1 to "* 文件",
                    2 to "** 全放行",
                ).forEach { (starCount, label) ->
                    val selected = draftStars == starCount
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) colors.primary.copy(alpha = 0.45f) else colors.outlineVariant,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable {
                                draftStars = starCount
                                onSelect(FileRating(current.level, starCount), false)
                            },
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontFamily = PromptMonoFont,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (imageCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { syncImages = !syncImages }
                        .padding(vertical = 4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = if (syncImages) colors.primary else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (syncImages) colors.primary else colors.outline,
                        ),
                        modifier = Modifier.size(16.dp),
                    ) {
                        if (syncImages) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "同步更新内含图片 ($imageCount)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurface,
                    )
                }
            }
        }
    }
}
