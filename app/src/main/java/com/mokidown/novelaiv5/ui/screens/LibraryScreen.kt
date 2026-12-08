package com.mokidown.novelaiv5.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mokidown.novelaiv5.R
import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.LibrarySelection
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SlideItem
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.ui.components.DeleteFilesDialog
import com.mokidown.novelaiv5.ui.components.DyedPromptPreviewText
import com.mokidown.novelaiv5.ui.components.FileRatingDropdownMenu
import com.mokidown.novelaiv5.ui.components.FileRatingPickerButton
import com.mokidown.novelaiv5.ui.components.RatingPickerButton
import com.mokidown.novelaiv5.ui.components.RatingPill
import com.mokidown.novelaiv5.ui.components.SizeTagPill
import com.mokidown.novelaiv5.ui.components.resolveCoilModel
import com.mokidown.novelaiv5.ui.theme.LocalAppDarkTheme
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont
import com.mokidown.novelaiv5.ui.viewmodel.LibraryViewMode
import com.mokidown.novelaiv5.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: MainUiState,
    allSlides: List<SlideItem>,
    onSearchChange: (String) -> Unit,
    onSelectPack: (String?) -> Unit,
    onToggleFavorites: () -> Unit,
    onChangeViewMode: (LibraryViewMode) -> Unit,
    onUpdateMaxRating: (RatingLevel) -> Unit,
    onUpdateDocumentRating: (docId: String, rating: FileRating, syncImages: Boolean) -> Unit,
    onUpdateImageRating: (docId: String, imageId: String, rating: RatingLevel) -> Unit,
    onBatchUpdateRating: (LibrarySelection, FileRating, Boolean, () -> Unit) -> Unit,
    onImportZipOrFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onCreateDocument: () -> Unit,
    onOpenSlideshow: (startIndex: Int, shuffle: Boolean, autoPlay: Boolean, onlyDocumentId: String?) -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onExportSelection: (LibrarySelection) -> Unit,
    onDeleteSelection: (LibrarySelection, () -> Unit) -> Unit,
    onDownloadImages: (ids: List<String>, filteredCount: Int) -> Unit,
) {
    var showImportSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<LibrarySelection?>(null) }
    var selectedIds by rememberSaveable(uiState.viewMode, uiState.selectedPackId, uiState.onlyFavorites, uiState.searchQuery) {
        mutableStateOf(arrayListOf<String>())
    }
    val docs = uiState.visibleDocuments
    val imagesOnly = uiState.viewMode == LibraryViewMode.ALL_IMAGES
    val visibleIds = if (imagesOnly) allSlides.map { it.id } else docs.map { it.id }
    val visibleKeys = visibleIds.toSet()
    val selection = LibrarySelection(selectedIds.filter { it in visibleKeys }, imagesOnly)
    val selected = selection.ids.toSet()
    val selectedDownloadIds = if (imagesOnly) {
        val allowed = allSlides.filter { it.isAllowed }.mapTo(mutableSetOf()) { it.id }
        selection.ids.filter { it in allowed }
    } else {
        emptyList()
    }
    val isSelecting = selected.isNotEmpty()
    val selectAll = selected.size != visibleIds.size
    val canAct = !uiState.isManagingSelection && !uiState.isImporting

    fun toggle(id: String) {
        if (!canAct) return
        selectedIds = ArrayList(if (id in selected) selection.ids - id else selection.ids + id)
    }

    BackHandler(enabled = isSelecting) {
        if (canAct) selectedIds = arrayListOf()
    }

    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.background,
        topBar = {
            if (isSelecting) {
                SelectionTopBar(
                    count = selected.size,
                    selectAll = selectAll,
                    enabled = canAct,
                    imagesOnly = imagesOnly,
                    downloadEnabled = selectedDownloadIds.isNotEmpty(),
                    onCancel = { selectedIds = arrayListOf() },
                    onSelectAll = {
                        selectedIds = if (selectAll) ArrayList((selection.ids + visibleIds).distinct()) else arrayListOf()
                    },
                    onBatchUpdateRating = { rating, syncImages ->
                        onBatchUpdateRating(selection, rating, syncImages) {
                            selectedIds = arrayListOf()
                        }
                    },
                    onExport = { onExportSelection(selection) },
                    onDownload = if (imagesOnly) {
                        { onDownloadImages(selectedDownloadIds, selected.size - selectedDownloadIds.size) }
                    } else {
                        null
                    },
                    onDelete = { pendingDelete = selection },
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.background,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, colors.primary.copy(alpha = 0.22f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.novelai_mark),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "MokiNaiv",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onBackground,
                                )
                                Text(
                                    text = "${docs.size} 份提示词 · ${allSlides.size} 张幻灯片",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = PromptMonoFont,
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        RatingPickerButton(
                            current = uiState.settings.maxRatingLevel,
                            compact = false,
                            onSelect = onUpdateMaxRating,
                        )
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "设置",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!isSelecting && !uiState.isManagingSelection) {
                FloatingActionButton(
                    onClick = { showImportSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 3.dp,
                        pressedElevation = 6.dp,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "添加到图库",
                    )
                }
            }
        },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.primary)
            }
            return@Scaffold
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (!isSelecting) {
                // 1. Hero Slideshow Launcher Card
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SlideshowHeroCard(
                        slides = allSlides,
                        onStartSlideshow = { onOpenSlideshow(0, false, true, null) },
                        onStartShuffle = { onOpenSlideshow(0, true, true, null) },
                        onOpenImport = { showImportSheet = true },
                    )
                }

                // 2. Single-line compact Search Bar + Borderless Category Dropdown & View Switcher
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = {
                                Text(
                                    text = "搜索提示词、标签、图包或分级…",
                                    fontSize = 13.sp,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "清空",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            maxLines = 1,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.surface,
                                unfocusedContainerColor = colors.surface,
                                focusedBorderColor = colors.primary,
                                unfocusedBorderColor = colors.outlineVariant,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Borderless & backgroundless dropdown switcher for All / Favorites / Packs
                            CategoryDropdownSelector(
                                packs = uiState.packs,
                                selectedPackId = uiState.selectedPackId,
                                onlyFavorites = uiState.onlyFavorites,
                                onSelectAll = {
                                    onSelectPack(null)
                                    if (uiState.onlyFavorites) onToggleFavorites()
                                },
                                onSelectFavorites = {
                                    onSelectPack(null)
                                    if (!uiState.onlyFavorites) onToggleFavorites()
                                },
                                onSelectPack = { packId ->
                                    if (uiState.onlyFavorites) onToggleFavorites()
                                    onSelectPack(packId)
                                },
                                modifier = Modifier.weight(1f, fill = false),
                            )

                            val segColors = SegmentedButtonDefaults.colors(
                                activeContainerColor = colors.primaryContainer,
                                activeContentColor = colors.primary,
                                activeBorderColor = colors.primary.copy(alpha = 0.45f),
                                inactiveContainerColor = colors.surface,
                                inactiveContentColor = colors.onSurfaceVariant,
                                inactiveBorderColor = colors.outlineVariant,
                            )

                            SingleChoiceSegmentedButtonRow {
                                SegmentedButton(
                                    selected = uiState.viewMode == LibraryViewMode.PACK_CARDS,
                                    onClick = { onChangeViewMode(LibraryViewMode.PACK_CARDS) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2, RoundedCornerShape(10.dp)),
                                    colors = segColors,
                                    icon = {
                                        Icon(
                                            Icons.Rounded.AutoAwesomeMotion,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                ) { Text("卡片", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                                SegmentedButton(
                                    selected = uiState.viewMode == LibraryViewMode.ALL_IMAGES,
                                    onClick = { onChangeViewMode(LibraryViewMode.ALL_IMAGES) },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2, RoundedCornerShape(10.dp)),
                                    colors = segColors,
                                    icon = {
                                        Icon(
                                            Icons.Rounded.GridView,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                ) { Text("纯图", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                            }
                        }
                    }
                }
            }

            // 3. Main Content Grid
            if (uiState.viewMode == LibraryViewMode.ALL_IMAGES) {
                if (allSlides.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyLibraryNotice(onOpenImport = { showImportSheet = true })
                    }
                } else {
                    itemsIndexed(allSlides, key = { _, slide -> slide.id }) { idx, slide ->
                        SlideGridTile(
                            slide = slide,
                            selectionActive = isSelecting,
                            isSelected = slide.id in selected,
                            onClick = { if (isSelecting) toggle(slide.id) else onOpenSlideshow(idx, false, false, null) },
                            onLongClick = { toggle(slide.id) },
                            onUpdateRating = { next ->
                                onUpdateImageRating(slide.documentId, slide.image.id, next)
                            },
                        )
                    }
                }
            } else {
                if (docs.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyLibraryNotice(onOpenImport = { showImportSheet = true })
                    }
                } else {
                    items(docs, key = { it.id }) { doc ->
                        val vis = Naiv5Parser.resolveFileRatingVisibility(
                            doc.rating,
                            uiState.settings.maxRatingLevel,
                        )
                        DocumentGalleryCard(
                            doc = doc,
                            fileHidden = vis.hidden,
                            imageRatingLimit = vis.imageRatingLimit,
                            selectionActive = isSelecting,
                            isSelected = doc.id in selected,
                            onOpenDocument = { if (isSelecting) toggle(doc.id) else onOpenDocument(doc.id) },
                            onLongClick = { toggle(doc.id) },
                            onPlaySlideshow = { onOpenSlideshow(0, false, true, doc.id) },
                            onUpdateRating = { nextRating, syncImages ->
                                onUpdateDocumentRating(doc.id, nextRating, syncImages)
                            },
                        )
                    }
                }
            }
        }

        if (uiState.isImporting || uiState.isManagingSelection) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x8A070B12)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    shadowElevation = 6.dp,
                    modifier = Modifier.padding(32.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(color = colors.primary)
                        Text(
                            text = if (uiState.isImporting) uiState.importStatusText.ifBlank { "正在导入…" } else "正在处理文件…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurface,
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { pending ->
        DeleteFilesDialog(
            count = pending.ids.size,
            onDismiss = { pendingDelete = null },
            onDelete = {
                pendingDelete = null
                onDeleteSelection(pending) { selectedIds = arrayListOf() }
            },
        )
    }

    if (showImportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            containerColor = colors.surface,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "添加到图库",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                ImportOptionTile(
                    icon = Icons.Rounded.Add,
                    title = "新建 .naiv5",
                    subtitle = "录入 Bot 源码、示例图、分级和备注",
                    onClick = {
                        showImportSheet = false
                        onCreateDocument()
                    },
                )

                ImportOptionTile(
                    icon = Icons.Rounded.FolderZip,
                    title = "批量导入 ZIP 压缩包 / 多选文件",
                    subtitle = "从下载、设备存储或其他文件来源多选 ZIP、.naiv5 和图片",
                    onClick = {
                        showImportSheet = false
                        onImportZipOrFiles()
                    },
                )
                ImportOptionTile(
                    icon = Icons.Rounded.CreateNewFolder,
                    title = "导入文件夹",
                    subtitle = "递归扫描所选目录下的 .naiv5、压缩包与关联图片",
                    onClick = {
                        showImportSheet = false
                        onImportFolder()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    count: Int,
    selectAll: Boolean,
    enabled: Boolean,
    imagesOnly: Boolean,
    downloadEnabled: Boolean,
    onCancel: () -> Unit,
    onSelectAll: () -> Unit,
    onBatchUpdateRating: (FileRating, Boolean) -> Unit,
    onExport: () -> Unit,
    onDownload: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var showBatchRatingMenu by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Text(
                text = "已选 $count 项",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.primaryContainer,
            titleContentColor = colors.onPrimaryContainer,
            navigationIconContentColor = colors.onPrimaryContainer,
            actionIconContentColor = colors.onPrimaryContainer,
        ),
        navigationIcon = {
            IconButton(onClick = onCancel, enabled = enabled) {
                Icon(Icons.Rounded.Close, contentDescription = "退出选择")
            }
        },
        actions = {
            TextButton(onClick = onSelectAll, enabled = enabled) {
                Text(if (selectAll) "全选" else "取消全选", fontWeight = FontWeight.SemiBold)
            }
            Box {
                IconButton(onClick = { showBatchRatingMenu = true }, enabled = enabled) {
                    Icon(Icons.Rounded.Tune, contentDescription = "修改分级")
                }
                if (imagesOnly) {
                    DropdownMenu(
                        expanded = showBatchRatingMenu,
                        onDismissRequest = { showBatchRatingMenu = false },
                        containerColor = colors.surface,
                    ) {
                        Text(
                            text = "批量设置图片分级",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                        RatingLevel.entries.forEach { option ->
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
                                        Text(option.label, color = colors.onSurface)
                                    }
                                },
                                onClick = {
                                    showBatchRatingMenu = false
                                    onBatchUpdateRating(FileRating(option, 0), false)
                                },
                            )
                        }
                    }
                } else {
                    FileRatingDropdownMenu(
                        expanded = showBatchRatingMenu,
                        current = FileRating(),
                        imageCount = count,
                        defaultSyncImages = true,
                        onDismiss = { showBatchRatingMenu = false },
                        onSelect = { rating, syncImages ->
                            onBatchUpdateRating(rating, syncImages)
                        },
                    )
                }
            }
            if (onDownload != null) {
                TextButton(onClick = onDownload, enabled = enabled && downloadEnabled) {
                    Text("下载", fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = onExport, enabled = enabled) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = "导出 ZIP")
                }
            } else {
                TextButton(onClick = onExport, enabled = enabled) {
                    Text("导出", fontWeight = FontWeight.SemiBold)
                }
            }
            TextButton(
                onClick = onDelete,
                enabled = enabled,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
            ) { Text("删除", fontWeight = FontWeight.SemiBold) }
        },
    )
}

@Composable
private fun CategoryDropdownSelector(
    packs: List<PromptPack>,
    selectedPackId: String?,
    onlyFavorites: Boolean,
    onSelectAll: () -> Unit,
    onSelectFavorites: () -> Unit,
    onSelectPack: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val currentLabel = when {
        onlyFavorites -> "收藏"
        selectedPackId != null -> packs.firstOrNull { it.id == selectedPackId }?.name ?: "全部"
        else -> "全部"
    }

    Box(modifier = modifier) {
        // Borderless, backgroundless clickable label + arrow
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(vertical = 6.dp, horizontal = 2.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.primary),
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "切换合集",
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.surface,
        ) {
            val allSelected = !onlyFavorites && selectedPackId == null
            DropdownMenuItem(
                text = {
                    Text(
                        text = "全部",
                        fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (allSelected) colors.primary else colors.onSurface,
                    )
                },
                trailingIcon = {
                    if (allSelected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
                onClick = {
                    expanded = false
                    onSelectAll()
                },
            )

            DropdownMenuItem(
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = Color(0xFFFB7185),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "收藏",
                            fontWeight = if (onlyFavorites) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (onlyFavorites) colors.primary else colors.onSurface,
                        )
                    }
                },
                trailingIcon = {
                    if (onlyFavorites) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
                onClick = {
                    expanded = false
                    onSelectFavorites()
                },
            )

            if (packs.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = colors.outlineVariant,
                )
                packs.forEach { pack ->
                    val isPackSelected = !onlyFavorites && selectedPackId == pack.id
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = pack.name,
                                fontWeight = if (isPackSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isPackSelected) colors.primary else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            if (isPackSelected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            onSelectPack(pack.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideshowHeroCard(
    slides: List<SlideItem>,
    onStartSlideshow: () -> Unit,
    onStartShuffle: () -> Unit,
    onOpenImport: () -> Unit,
) {
    val coverSlide = slides.firstOrNull { it.isAllowed } ?: slides.firstOrNull()
    val coverModel = coverSlide?.let { resolveCoilModel(it.image.localPath, it.image.sourceRef) }
    val isDark = LocalAppDarkTheme.current
    val colors = MaterialTheme.colorScheme

    val cardBg = if (isDark) Color(0xFF111C2D) else Color(0xFFEEF6FF)
    val gradientStops = if (isDark) {
        listOf(Color(0xF5111C2D), Color(0xD8142238), Color(0x50111C2D))
    } else {
        listOf(Color(0xFAEEF6FF), Color(0xE6F2F8FF), Color(0x66EEF6FF))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = if (isDark) 0.28f else 0.22f)),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(166.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (coverModel != null && coverSlide.isAllowed) {
                AsyncImage(
                    model = coverModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (isDark) 0.34f else 0.26f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(gradientStops)),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 7.dp, vertical = 2.5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Slideshow,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "幻灯片预览器",
                            color = colors.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = if (slides.isNotEmpty()) "${slides.size} 张作品就绪" else "导入图包开始浏览",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "全屏滑动 · 双指缩放 · 一键复制提示词",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (slides.isNotEmpty()) {
                        Button(
                            onClick = onStartSlideshow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("播放幻灯片", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onStartShuffle,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.surface.copy(alpha = 0.85f),
                                contentColor = colors.primary,
                            ),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("随机浏览", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        Button(
                            onClick = onOpenImport,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("导入 ZIP / .naiv5", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocumentGalleryCard(
    doc: Naiv5Document,
    fileHidden: Boolean,
    imageRatingLimit: RatingLevel,
    selectionActive: Boolean,
    isSelected: Boolean,
    onOpenDocument: () -> Unit,
    onLongClick: () -> Unit,
    onPlaySlideshow: () -> Unit,
    onUpdateRating: (FileRating, Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val firstAllowed = if (fileHidden) {
        null
    } else {
        doc.images.firstOrNull { Naiv5Parser.isRatingAllowed(it.rating, imageRatingLimit) }
    }
    val firstAny = doc.images.firstOrNull()
    val coverImage = firstAllowed ?: firstAny
    val coverModel = coverImage?.let { resolveCoilModel(it.localPath, it.sourceRef) }
    val isCoverRedacted = coverImage != null && firstAllowed == null
    val mergedPositive = remember(doc.id, doc.prompts) {
        Naiv5Parser.mergePromptSections(doc.prompts.firstOrNull()).first
    }
    val sizeParam = remember(doc.id, doc.prompts) {
        doc.prompts.firstOrNull()?.params?.get("size")?.substringBefore('(')?.trim().orEmpty()
    }

    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = colors.surface,
        border = BorderStroke(
            width = if (selectionActive && isSelected) 2.dp else 1.dp,
            color = if (selectionActive && isSelected) colors.primary else colors.outlineVariant,
        ),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(selectionDecoration(selectionActive, isSelected, 14))
            .combinedClickable(onClick = onOpenDocument, onLongClickLabel = "选择文件", onLongClick = onLongClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.88f)
                    .background(colors.surfaceContainer),
            ) {
                if (coverModel != null) {
                    AsyncImage(
                        model = coverModel,
                        contentDescription = doc.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (isCoverRedacted) Modifier.blur(20.dp).alpha(0.75f) else Modifier),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
                            contentDescription = null,
                            tint = colors.primary.copy(alpha = 0.42f),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                if (isCoverRedacted) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = "已过滤",
                        tint = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                // Top badges: Rating pill and Size tag placed together on the left
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (selectionActive) {
                            RatingPill(
                                level = doc.rating.level,
                                stars = doc.rating.stars,
                                compact = true,
                            )
                        } else {
                            val allImagesMatch = remember(doc.images, doc.rating.level) {
                                doc.images.isNotEmpty() && doc.images.all { it.rating == doc.rating.level }
                            }
                            FileRatingPickerButton(
                                current = doc.rating,
                                imageCount = doc.images.size,
                                defaultSyncImages = allImagesMatch,
                                compact = true,
                                onSelect = onUpdateRating,
                            )
                        }
                        if (sizeParam.isNotBlank()) {
                            SizeTagPill(sizeText = sizeParam)
                        }
                    }

                    if (selectionActive) {
                        FileSelectionMark(isSelected)
                    } else if (doc.images.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = "${doc.images.size}",
                                    color = colors.onSurface,
                                    fontSize = 10.5.sp,
                                    fontFamily = PromptMonoFont,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                if (!selectionActive && doc.images.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = colors.primary.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(32.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .clip(CircleShape)
                            .clickable(onClick = onPlaySlideshow),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "播放此文档幻灯片",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))

            Column(
                modifier = Modifier.padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = doc.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                if (doc.tags.isNotEmpty()) {
                    DocumentTagRow(tags = doc.tags, maxVisible = 3)
                }
                if (mergedPositive.isNotBlank()) {
                    DyedPromptPreviewText(
                        text = mergedPositive,
                        maxLines = 2,
                        color = colors.onSurfaceVariant,
                    )
                } else if (doc.note.isNotBlank()) {
                    Text(
                        text = doc.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Pure Image Mode card: displays the image, paired rating + size tags, and ONLY the image name (no prompt text).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SlideGridTile(
    slide: SlideItem,
    selectionActive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onUpdateRating: (RatingLevel) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val model = resolveCoilModel(slide.image.localPath, slide.image.sourceRef)
    val sizeParam = slide.primaryPrompt?.params?.get("size")?.substringBefore('(')?.trim().orEmpty()
    val imageName = slide.image.caption
        .ifBlank { slide.image.sourceRef.substringAfterLast('/').substringAfterLast('\\') }
        .ifBlank { slide.documentTitle }

    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = colors.surface,
        border = BorderStroke(
            width = if (selectionActive && isSelected) 2.dp else 1.dp,
            color = if (selectionActive && isSelected) colors.primary else colors.outlineVariant,
        ),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(selectionDecoration(selectionActive, isSelected, 14))
            .combinedClickable(onClick = onClick, onLongClickLabel = "选择图片", onLongClick = onLongClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.88f)
                    .background(colors.surfaceContainer),
            ) {
                if (model != null) {
                    AsyncImage(
                        model = model,
                        contentDescription = imageName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (!slide.isAllowed) Modifier.blur(20.dp).alpha(0.75f) else Modifier),
                    )
                }
                if (!slide.isAllowed) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                if (selectionActive) {
                    Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                        FileSelectionMark(isSelected)
                    }
                }
                // Rating tag and Size tag grouped together
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (selectionActive) {
                        RatingPill(level = slide.image.rating, compact = true)
                    } else {
                        RatingPickerButton(
                            current = slide.image.rating,
                            compact = true,
                            onSelect = onUpdateRating,
                        )
                    }
                    if (sizeParam.isNotBlank()) {
                        SizeTagPill(sizeText = sizeParam)
                    }
                }
            }

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))

            // Pure image mode: show the complete image name without truncation
            Text(
                text = imageName,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentTagRow(
    tags: List<String>,
    maxVisible: Int,
) {
    val colors = MaterialTheme.colorScheme
    val shown = tags.take(maxVisible)
    val overflow = tags.size - shown.size
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        shown.forEach { tag ->
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = colors.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(0.8.dp, colors.primary.copy(alpha = 0.22f)),
            ) {
                Text(
                    text = "#$tag",
                    fontSize = 10.sp,
                    color = colors.primary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                )
            }
        }
        if (overflow > 0) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(0.8.dp, colors.outlineVariant),
            ) {
                Text(
                    text = "+$overflow",
                    fontSize = 10.sp,
                    color = colors.onSurfaceVariant,
                    fontFamily = PromptMonoFont,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                )
            }
        }
    }
}

@Composable
private fun selectionDecoration(active: Boolean, checked: Boolean, radius: Int): Modifier {
    if (!active) return Modifier
    val outline = if (checked) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(radius.dp))
    } else {
        Modifier
    }
    return outline.semantics { selected = checked }
}

@Composable
private fun FileSelectionMark(checked: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.size(24.dp),
        shape = CircleShape,
        color = if (checked) colors.primary else colors.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.5.dp, if (checked) colors.primary else colors.outline),
    ) {
        if (checked) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ImportOptionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.primaryContainer,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f)),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.primary,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryNotice(onOpenImport: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.primaryContainer,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Text(
                text = "暂无符合条件的提示词或图片",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            Text(
                text = "尝试调高右上角分级上限、清空搜索关键词，或批量导入 .zip / .naiv5 合集。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Button(
                onClick = onOpenImport,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text("批量导入", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
