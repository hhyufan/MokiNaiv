package com.mokidown.novelaiv5.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont

@Composable
fun RatingPill(
    level: RatingLevel,
    stars: Int = 0,
    compact: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = Color(level.colorHex)
    val label = buildString {
        append(if (compact) level.mark else level.code)
        if (stars > 0) append("*".repeat(stars.coerceAtMost(2)))
    }
    val shape = RoundedCornerShape(8.dp)
    val bgColor = if (compact) Color(0xCC0D1524) else accent.copy(alpha = 0.12f)
    val borderColor = if (compact) accent.copy(alpha = 0.55f) else accent.copy(alpha = 0.38f)
    val textColor = if (compact) Color(0xFFF8FAFC) else accent

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(shape)
            .background(bgColor)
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
            color = textColor,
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
    val accent = Color(0xFF5A9FFF)
    val shape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(Color(0xCC0D1524))
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 2.5.dp else 4.dp),
    ) {
        Text(
            text = clean,
            color = Color(0xFFD8E9FF),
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
