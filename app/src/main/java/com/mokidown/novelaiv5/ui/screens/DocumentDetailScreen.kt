package com.mokidown.novelaiv5.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mokidown.novelaiv5.model.AppSettings
import com.mokidown.novelaiv5.model.DocumentVisibility
import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SearchMode
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.PromptTokenizer
import com.mokidown.novelaiv5.parser.PromptBilingual
import com.mokidown.novelaiv5.ui.components.CopyablePromptBlock
import com.mokidown.novelaiv5.ui.components.DeleteFilesDialog
import com.mokidown.novelaiv5.ui.components.DyeLegendRow
import com.mokidown.novelaiv5.ui.components.FileRatingPickerButton
import com.mokidown.novelaiv5.ui.components.Naiv5SourceEditorDialog
import com.mokidown.novelaiv5.ui.components.PromptWorkbench
import com.mokidown.novelaiv5.ui.components.RatingPickerButton
import com.mokidown.novelaiv5.ui.components.resolveCoilModel
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DocumentDetailScreen(
    document: Naiv5Document?,
    settings: AppSettings,
    onBack: () -> Unit,
    onPlaySlideshow: (imageIndex: Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onSaveNote: (String) -> Unit,
    onSaveRawSource: (String) -> Unit,
    onCopied: (String) -> Unit,
    isDeleting: Boolean,
    onDeleteDocument: () -> Unit,
    onUpdateDocumentRating: (FileRating, Boolean) -> Unit,
    onUpdateImageRating: (String, RatingLevel) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (document == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("未找到该提示词文档", color = colors.onBackground)
                TextButton(onClick = onBack) { Text("返回") }
            }
        }
        return
    }

    var showRawSource by rememberSaveable(document.id) { mutableStateOf(false) }
    var showComparison by rememberSaveable(document.id) {
        mutableStateOf(document.prompts.any(PromptBilingual::containsChinese))
    }
    var editingNote by remember { mutableStateOf(false) }
    var showDocumentMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var noteDraft by remember(document.note) { mutableStateOf(document.note) }

    val allImagesMatchFileRating = remember(document.images, document.rating.level) {
        document.images.isNotEmpty() && document.images.all { it.rating == document.rating.level }
    }
    val visibility = Naiv5Parser.resolveFileRatingVisibility(document.rating, settings.maxRatingLevel)
    val usedKinds = remember(document.prompts) {
        val allText = document.prompts.joinToString("\n") { p ->
            val (pos, neg) = Naiv5Parser.mergePromptSections(p)
            "$pos\n$neg"
        }
        PromptTokenizer.tokenize(allText).usedKinds
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = colors.onBackground,
                        )
                    }
                },
                title = {
                    Text(
                        text = document.displayTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                    )
                },
                actions = {
                    FileRatingPickerButton(
                        current = document.rating,
                        imageCount = document.images.size,
                        defaultSyncImages = allImagesMatchFileRating,
                        compact = true,
                        onSelect = onUpdateDocumentRating,
                    )
                    if (!visibility.hidden && document.rawContent.isNotBlank()) {
                        IconButton(onClick = { showRawSource = true }) {
                            Icon(
                                Icons.Rounded.Code,
                                contentDescription = "查看源码",
                                tint = colors.primary,
                            )
                        }
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (document.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = if (document.isFavorite) Color(0xFFFB7185) else colors.onSurfaceVariant,
                        )
                    }
                    Box {
                        IconButton(onClick = { showDocumentMenu = true }, enabled = !isDeleting) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "更多文档操作",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = showDocumentMenu,
                            onDismissRequest = { showDocumentMenu = false },
                            containerColor = colors.surface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("删除文档", color = colors.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.error,
                                    )
                                },
                                onClick = {
                                    showDocumentMenu = false
                                    confirmDelete = true
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (visibility.hidden) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("文档内容已屏蔽", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Text(
                            "该文件分级为 ${document.rating.displayText}，高于当前设置的 ${settings.maxRatingLevel.code}。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "修改文件分级:",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            FileRatingPickerButton(
                                current = document.rating,
                                imageCount = document.images.size,
                                defaultSyncImages = allImagesMatchFileRating,
                                compact = false,
                                onSelect = onUpdateDocumentRating,
                            )
                        }
                    }
                }
                return@Column
            }

            val galleryImages = if (settings.showRedactedPlaceholders) {
                document.images
            } else {
                document.images.filter { Naiv5Parser.isRatingAllowed(it.rating, visibility.imageRatingLimit) }
            }
            if (galleryImages.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 3.5.dp, height = 14.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.primary),
                        )
                        Text(
                            text = "示例图片 (${galleryImages.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground,
                        )
                    }
                    Button(
                        onClick = { onPlaySlideshow(0) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("幻灯片预览", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    itemsIndexed(galleryImages, key = { _, img -> img.id }) { idx, img ->
                        val allowed = !visibility.hidden &&
                            Naiv5Parser.isRatingAllowed(img.rating, visibility.imageRatingLimit)
                        val model = resolveCoilModel(img.localPath, img.sourceRef)
                        val cardShape = RoundedCornerShape(14.dp)
                        Surface(
                            shape = cardShape,
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            modifier = Modifier
                                .width(172.dp)
                                .clip(cardShape)
                                .clickable { onPlaySlideshow(idx) },
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.85f)
                                        .background(colors.surfaceContainer),
                                ) {
                                    if (model != null) {
                                        AsyncImage(
                                            model = model,
                                            contentDescription = img.caption,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .then(if (!allowed) Modifier.blur(20.dp).alpha(0.75f) else Modifier),
                                        )
                                    }
                                    if (!allowed) {
                                        Icon(
                                            imageVector = Icons.Rounded.VisibilityOff,
                                            contentDescription = "已过滤",
                                            tint = Color.White,
                                            modifier = Modifier.align(Alignment.Center),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp),
                                    ) {
                                        RatingPickerButton(
                                            current = img.rating,
                                            onSelect = { next -> onUpdateImageRating(img.id, next) },
                                        )
                                    }
                                }
                                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))
                                Text(
                                    text = img.caption.ifBlank { "Image ${idx + 1}" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (document.tags.isNotEmpty() ||
                document.visibility != DocumentVisibility.ALWAYS ||
                document.search.mode != SearchMode.ALL
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (document.visibility != DocumentVisibility.ALWAYS) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                        ) {
                            Text(
                                text = "可见性: ${document.visibility.label}",
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (document.search.mode != SearchMode.ALL) {
                        val searchLabel = if (document.search.mode == SearchMode.NONE) {
                            "禁止搜索"
                        } else {
                            document.search.displayText
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                        ) {
                            Text(
                                text = "检索: $searchLabel",
                                fontSize = 11.5.sp,
                                fontFamily = PromptMonoFont,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                    document.tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.primaryContainer.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f)),
                        ) {
                            Text(
                                text = "#$tag",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (usedKinds.isNotEmpty()) {
                DyeLegendRow(usedKinds = usedKinds)
            }

            if (document.prompts.isNotEmpty()) {
                TextButton(onClick = { showComparison = !showComparison }) {
                    Text(if (showComparison) "返回提示词预览" else "英汉对照与 Bot 指令")
                }
            }
            if (showComparison) {
                PromptWorkbench(prompts = document.prompts, onCopied = onCopied)
            }

            // Prompt Sections
            document.prompts.forEachIndexed { idx, prompt ->
                if (showComparison) return@forEachIndexed
                if (document.prompts.size > 1) {
                    Text(
                        text = "提示词 #${idx + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground,
                    )
                }

                if (prompt.params.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        prompt.params.forEach { (k, v) ->
                            val label = Naiv5Parser.paramLabels[k] ?: k
                            val displayVal = if (v == "true") "开" else v
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "$label:",
                                        fontSize = 11.5.sp,
                                        color = colors.onSurfaceVariant,
                                    )
                                    Text(
                                        text = displayVal,
                                        fontSize = 11.5.sp,
                                        fontFamily = PromptMonoFont,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                val (mergedPositive, mergedNegative) = Naiv5Parser.mergePromptSections(prompt)

                if (mergedPositive.isNotBlank()) {
                    CopyablePromptBlock(
                        title = "正向提示词",
                        text = mergedPositive,
                        accentColor = colors.primary,
                        onCopied = onCopied,
                    )
                }
                if (mergedNegative.isNotBlank()) {
                    CopyablePromptBlock(
                        title = "负向提示词",
                        text = mergedNegative,
                        accentColor = Color(0xFFEF4444),
                        onCopied = onCopied,
                    )
                }
                if (prompt.description.isNotBlank()) {
                    CopyablePromptBlock(
                        title = "描述",
                        text = prompt.description,
                        accentColor = Color(0xFF0EA5E9),
                        onCopied = onCopied,
                    )
                }
                val cmd = Naiv5Parser.buildDrawCommand(prompt)
                if (cmd.isNotBlank() && !PromptBilingual.containsChinese(prompt)) {
                    CopyablePromptBlock(
                        title = "Bot 绘图指令",
                        text = cmd,
                        accentColor = Color(0xFF0284C7),
                        onCopied = onCopied,
                    )
                }
            }

            // Note Section
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 3.dp, height = 13.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(colors.primary),
                            )
                            Text(
                                text = "备注 (@note)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = document.note.ifBlank { "暂无备注，点击右侧编辑" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (document.note.isBlank()) {
                                colors.onSurfaceVariant
                            } else {
                                colors.onSurface
                            },
                        )
                    }
                    IconButton(onClick = { editingNote = true }) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "编辑备注",
                            tint = colors.primary,
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        DeleteFilesDialog(
            count = 1,
            onDismiss = { confirmDelete = false },
            onDelete = {
                confirmDelete = false
                onDeleteDocument()
            },
        )
    }

    if (editingNote) {
        AlertDialog(
            onDismissRequest = { editingNote = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(16.dp),
            title = { Text("编辑备注", color = colors.onSurface) },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("@note") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceContainerLow,
                        unfocusedContainerColor = colors.surfaceContainerLow,
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        editingNote = false
                        onSaveNote(noteDraft)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingNote = false }) { Text("取消") }
            },
        )
    }

    if (showRawSource) {
        Naiv5SourceEditorDialog(
            fileName = document.fileName,
            initialContent = document.rawContent,
            onSave = { nextContent ->
                showRawSource = false
                onSaveRawSource(nextContent)
            },
            onCopied = onCopied,
            onDismiss = { showRawSource = false },
        )
    }
}
