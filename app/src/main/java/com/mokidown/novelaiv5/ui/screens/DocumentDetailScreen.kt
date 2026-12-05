package com.mokidown.novelaiv5.ui.screens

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mokidown.novelaiv5.model.AppSettings
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.PromptTokenizer
import com.mokidown.novelaiv5.ui.components.CopyablePromptBlock
import com.mokidown.novelaiv5.ui.components.DeleteFilesDialog
import com.mokidown.novelaiv5.ui.components.DyeLegendRow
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
    onCopied: (String) -> Unit,
    isDeleting: Boolean,
    onDeleteDocument: () -> Unit,
    onUpdateImageRating: (String, RatingLevel) -> Unit,
) {
    if (document == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("未找到该提示词文档")
                TextButton(onClick = onBack) { Text("返回") }
            }
        }
        return
    }

    var showRawSource by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf(false) }
    var showDocumentMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var noteDraft by remember(document.note) { mutableStateOf(document.note) }

    val visibility = Naiv5Parser.resolveFileRatingVisibility(document.rating, settings.maxRatingLevel)
    val usedKinds = remember(document.prompts) {
        val allText = document.prompts.joinToString("\n") { p ->
            val (pos, neg) = Naiv5Parser.mergePromptSections(p)
            "$pos\n$neg"
        }
        PromptTokenizer.tokenize(allText).usedKinds
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Text(
                        text = document.displayTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (!visibility.hidden && document.rawContent.isNotBlank()) {
                        IconButton(onClick = { showRawSource = true }) {
                            Icon(Icons.Rounded.Code, contentDescription = "查看源码")
                        }
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (document.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = if (document.isFavorite) Color(0xFFFB7185) else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box {
                        IconButton(onClick = { showDocumentMenu = true }, enabled = !isDeleting) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "更多文档操作")
                        }
                        DropdownMenu(expanded = showDocumentMenu, onDismissRequest = { showDocumentMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("删除文档", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (visibility.hidden) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("文档内容已屏蔽", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "该文件分级为 ${document.rating.displayText}，高于当前设置的 ${settings.maxRatingLevel.code}。",
                            style = MaterialTheme.typography.bodySmall,
                        )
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
                    Text(
                        text = "示例图片 (${galleryImages.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Button(
                        onClick = { onPlaySlideshow(0) },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("幻灯片预览")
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
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .width(176.dp)
                                .clickable { onPlaySlideshow(idx) },
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.85f)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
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
                                Text(
                                    text = img.caption.ifBlank { "Image ${idx + 1}" },
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (usedKinds.isNotEmpty()) {
                DyeLegendRow(usedKinds = usedKinds)
            }

            // Prompt Sections
            document.prompts.forEachIndexed { idx, prompt ->
                if (document.prompts.size > 1) {
                    Text(
                        text = "提示词 #${idx + 1}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                if (prompt.params.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        prompt.params.forEach { (k, v) ->
                            val label = Naiv5Parser.paramLabels[k] ?: k
                            AssistChip(
                                onClick = {},
                                label = { Text("$label: ${if (v == "true") "开" else v}", fontSize = 12.sp) },
                            )
                        }
                    }
                }

                val (mergedPositive, mergedNegative) = Naiv5Parser.mergePromptSections(prompt)

                if (mergedPositive.isNotBlank()) {
                    CopyablePromptBlock(
                        title = "正向提示词",
                        text = mergedPositive,
                        accentColor = Color(0xFF6366F1),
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
                        accentColor = Color(0xFF38BDF8),
                        onCopied = onCopied,
                    )
                }
                val cmd = Naiv5Parser.buildDrawCommand(prompt)
                if (cmd.isNotBlank()) {
                    CopyablePromptBlock(
                        title = "Bot 绘图指令",
                        text = cmd,
                        accentColor = Color(0xFFF59E0B),
                        onCopied = onCopied,
                    )
                }
            }

            // Note Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("备注 (@note)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = document.note.ifBlank { "暂无备注，点击右侧编辑" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (document.note.isBlank()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                    IconButton(onClick = { editingNote = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "编辑备注")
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
            title = { Text("编辑备注") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("@note") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    editingNote = false
                    onSaveNote(noteDraft)
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingNote = false }) { Text("取消") }
            },
        )
    }

    if (showRawSource) {
        ModalBottomSheet(onDismissRequest = { showRawSource = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(".naiv5 源码 (${document.fileName})", style = MaterialTheme.typography.titleMedium)
                SelectionContainer {
                    Text(
                        text = document.rawContent,
                        fontFamily = PromptMonoFont,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
    }
}
