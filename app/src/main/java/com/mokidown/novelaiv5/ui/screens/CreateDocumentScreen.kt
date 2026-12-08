package com.mokidown.novelaiv5.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.ui.components.InlinePromptActions
import com.mokidown.novelaiv5.ui.components.rememberInlinePromptEditor
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateDocumentScreen(
    isSaving: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: (NewDocumentDraft, List<Uri>) -> Unit,
    onCopied: (String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var botSource by rememberSaveable { mutableStateOf("") }
    val editor = rememberInlinePromptEditor(botSource)
    var tagsText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var rating by rememberSaveable { mutableStateOf(RatingLevel.G) }
    var imageUris by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var showRatings by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        imageUris = ArrayList((imageUris + uris.map(Uri::toString)).distinct())
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.surface,
        unfocusedContainerColor = colors.surface,
        disabledContainerColor = colors.surfaceContainerLow,
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.outlineVariant,
    )

    BackHandler(enabled = isSaving) {}
    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                ),
                title = {
                    Text(
                        text = "新建 .naiv5",
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !isSaving) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = colors.onBackground,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("文档名称") },
                singleLine = true,
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = botSource,
                onValueChange = { botSource = it },
                label = { Text("Bot 源码") },
                placeholder = { Text("逐行输入中文或英文，也可粘贴 Bot 指令") },
                textStyle = TextStyle(
                    fontFamily = PromptMonoFont,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                ),
                minLines = 4,
                maxLines = 12,
                enabled = !isSaving,
                visualTransformation = editor.visualTransformation,
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            InlinePromptActions(editor, onCopied, enabled = !isSaving)
            Box {
                OutlinedButton(
                    enabled = !isSaving,
                    onClick = { showRatings = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.surface,
                        contentColor = colors.onSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(rating.colorHex)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "年龄分级 · ${rating.label}",
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = colors.primary,
                    )
                }
                DropdownMenu(
                    expanded = showRatings,
                    onDismissRequest = { showRatings = false },
                    containerColor = colors.surface,
                ) {
                    RatingLevel.entries.forEach { option ->
                        val isSelected = option == rating
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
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
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            },
                            onClick = {
                                rating = option
                                showRatings = false
                            },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text("标签（可选，逗号分隔）") },
                placeholder = { Text("猫咪, 足控, 伏床") },
                singleLine = true,
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（可选）") },
                minLines = 2,
                maxLines = 4,
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 3.dp, height = 13.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(colors.primary),
                            )
                            Text(
                                text = "示例图片",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                        }
                        OutlinedButton(
                            onClick = { picker.launch(arrayOf("image/*")) },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.primaryContainer.copy(alpha = 0.5f),
                                contentColor = colors.primary,
                            ),
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(17.dp))
                            Text("选择图片", fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    if (imageUris.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(imageUris, key = { it }) { uri ->
                                Box {
                                    AsyncImage(
                                        model = Uri.parse(uri),
                                        contentDescription = "已选择的示例图",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                    IconButton(
                                        onClick = { imageUris = ArrayList(imageUris.filterNot { it == uri }) },
                                        enabled = !isSaving,
                                        modifier = Modifier.align(Alignment.TopEnd),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = colors.surface.copy(alpha = 0.92f),
                                            border = BorderStroke(1.dp, colors.outlineVariant),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "移除此图片",
                                                tint = colors.onSurface,
                                                modifier = Modifier
                                                    .padding(3.dp)
                                                    .size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (error != null) {
                Text(text = error, color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSave(
                        NewDocumentDraft(
                            title = title,
                            botSource = botSource,
                            rating = rating,
                            note = note,
                            tags = Naiv5Parser.parseTags(tagsText),
                        ),
                        imageUris.map(Uri::parse),
                    )
                },
                enabled = !isSaving && title.isNotBlank() && (botSource.isNotBlank() || imageUris.isNotEmpty()),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = colors.onPrimary,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Text("正在保存", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                } else {
                    Text("保存到图库", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
