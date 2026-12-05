package com.mokidown.novelaiv5.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.mokidown.novelaiv5.model.LibrarySelection
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SlideItem
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.ui.components.DeleteFilesDialog
import com.mokidown.novelaiv5.ui.components.DyedPromptPreviewText
import com.mokidown.novelaiv5.ui.components.RatingPickerButton
import com.mokidown.novelaiv5.ui.components.RatingPill
import com.mokidown.novelaiv5.ui.components.SizeTagPill
import com.mokidown.novelaiv5.ui.components.resolveCoilModel
import com.mokidown.novelaiv5.ui.theme.NaiCream
import com.mokidown.novelaiv5.ui.theme.NaiIndigo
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
    onImportZipOrFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onCreateDocument: () -> Unit,
    onOpenSlideshow: (startIndex: Int, shuffle: Boolean, autoPlay: Boolean, onlyDocumentId: String?) -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onExportSelection: (LibrarySelection) -> Unit,
    onDeleteSelection: (LibrarySelection, () -> Unit) -> Unit,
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

    Scaffold(
        topBar = {
            if (isSelecting) {
                SelectionTopBar(
                    count = selected.size,
                    selectAll = selectAll,
                    enabled = canAct,
                    onCancel = { selectedIds = arrayListOf() },
                    onSelectAll = {
                        selectedIds = if (selectAll) ArrayList((selection.ids + visibleIds).distinct()) else arrayListOf()
                    },
                    onExport = { onExportSelection(selection) },
                    onDelete = { pendingDelete = selection },
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.novelai_mark),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "MokiNaiv",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${docs.size} 份提示词 · ${allSlides.size} 张幻灯片",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            Icon(Icons.Rounded.Settings, contentDescription = "设置")
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!isSelecting && !uiState.isManagingSelection) {
                FloatingActionButton(
                    onClick = { showImportSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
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
                CircularProgressIndicator()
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
                                    text = "搜索提示词、图包或分级…",
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "清空")
                                    }
                                }
                            },
                            singleLine = true,
                            maxLines = 1,
                            shape = RoundedCornerShape(16.dp),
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

                            SingleChoiceSegmentedButtonRow {
                                SegmentedButton(
                                    selected = uiState.viewMode == LibraryViewMode.PACK_CARDS,
                                    onClick = { onChangeViewMode(LibraryViewMode.PACK_CARDS) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                    icon = {
                                        Icon(
                                            Icons.Rounded.AutoAwesomeMotion,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                ) { Text("卡片", fontSize = 12.sp) }
                                SegmentedButton(
                                    selected = uiState.viewMode == LibraryViewMode.ALL_IMAGES,
                                    onClick = { onChangeViewMode(LibraryViewMode.ALL_IMAGES) },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                    icon = {
                                        Icon(
                                            Icons.Rounded.GridView,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                ) { Text("纯图", fontSize = 12.sp) }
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
                        )
                    }
                }
            }
        }

        if (uiState.isImporting || uiState.isManagingSelection) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 8.dp,
                    modifier = Modifier.padding(32.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = if (uiState.isImporting) uiState.importStatusText.ifBlank { "正在导入…" } else "正在处理文件…",
                            style = MaterialTheme.typography.bodyMedium,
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
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "添加到图库",
                    style = MaterialTheme.typography.titleLarge,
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
    onCancel: () -> Unit,
    onSelectAll: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    TopAppBar(
        title = { Text("已选 $count 项", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        navigationIcon = {
            IconButton(onClick = onCancel, enabled = enabled) {
                Icon(Icons.Rounded.Close, contentDescription = "退出选择")
            }
        },
        actions = {
            TextButton(onClick = onSelectAll, enabled = enabled) { Text(if (selectAll) "全选" else "取消全选") }
            TextButton(onClick = onExport, enabled = enabled) { Text("导出") }
            TextButton(
                onClick = onDelete,
                enabled = enabled,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("删除") }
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
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "切换合集",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            val allSelected = !onlyFavorites && selectedPackId == null
            DropdownMenuItem(
                text = {
                    Text(
                        text = "全部",
                        fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Normal,
                    )
                },
                trailingIcon = {
                    if (allSelected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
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
                            fontWeight = if (onlyFavorites) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                },
                trailingIcon = {
                    if (onlyFavorites) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                },
                onClick = {
                    expanded = false
                    onSelectFavorites()
                },
            )

            if (packs.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                packs.forEach { pack ->
                    val isPackSelected = !onlyFavorites && selectedPackId == pack.id
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = pack.name,
                                fontWeight = if (isPackSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            if (isPackSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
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

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = NaiIndigo,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (coverModel != null && coverSlide.isAllowed) {
                AsyncImage(
                    model = coverModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.42f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xEE11132A), Color(0xBB161A36), Color(0x5511132A)),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Slideshow,
                            contentDescription = null,
                            tint = NaiCream,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "幻灯片预览器",
                            color = NaiCream,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = if (slides.isNotEmpty()) "${slides.size} 张作品就绪" else "导入图包开始浏览",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "全屏滑动 · 双指缩放 · 一键复制提示词",
                        color = Color.White.copy(alpha = 0.78f),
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
                                containerColor = NaiCream,
                                contentColor = NaiIndigo,
                            ),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("播放幻灯片", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onStartShuffle,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("随机浏览")
                        }
                    } else {
                        Button(
                            onClick = onOpenImport,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NaiCream,
                                contentColor = NaiIndigo,
                            ),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("导入 ZIP / .naiv5", fontWeight = FontWeight.SemiBold)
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
) {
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

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(selectionDecoration(selectionActive, isSelected, 18))
            .combinedClickable(onClick = onOpenDocument, onLongClickLabel = "选择文件", onLongClick = onLongClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.88f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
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
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(36.dp),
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
                        RatingPill(
                            level = doc.rating.level,
                            stars = doc.rating.stars,
                            compact = true,
                        )
                        if (sizeParam.isNotBlank()) {
                            SizeTagPill(sizeText = sizeParam)
                        }
                    }

                    if (selectionActive) {
                        FileSelectionMark(isSelected)
                    } else if (doc.images.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xAA0A0C18),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = "${doc.images.size}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                if (!selectionActive && doc.images.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC13142C),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(34.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                            .clickable(onClick = onPlaySlideshow),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "播放此文档幻灯片",
                                tint = NaiCream,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = doc.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (mergedPositive.isNotBlank()) {
                    DyedPromptPreviewText(
                        text = mergedPositive,
                        maxLines = 2,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (doc.note.isNotBlank()) {
                    Text(
                        text = doc.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
) {
    val model = resolveCoilModel(slide.image.localPath, slide.image.sourceRef)
    val sizeParam = slide.primaryPrompt?.params?.get("size")?.substringBefore('(')?.trim().orEmpty()
    val imageName = slide.image.caption
        .ifBlank { slide.image.sourceRef.substringAfterLast('/').substringAfterLast('\\') }
        .ifBlank { slide.documentTitle }

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(selectionDecoration(selectionActive, isSelected, 16))
            .combinedClickable(onClick = onClick, onLongClickLabel = "选择图片", onLongClick = onLongClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.88f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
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
                    RatingPill(level = slide.image.rating, compact = true)
                    if (sizeParam.isNotBlank()) {
                        SizeTagPill(sizeText = sizeParam)
                    }
                }
            }

            // Pure image mode: show the complete image name without truncation
            Text(
                text = imageName,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            )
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
        modifier = Modifier.size(25.dp),
        shape = CircleShape,
        color = if (checked) colors.primary else Color(0xAA13142C),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (checked) colors.primary else Color.White.copy(alpha = 0.8f)),
    ) {
        if (checked) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(17.dp))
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
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryNotice(onOpenImport: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Text("暂无符合条件的提示词或图片", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "尝试调高右上角分级上限、清空搜索关键词，或批量导入 .zip / .naiv5 合集。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onOpenImport) { Text("批量导入") }
        }
    }
}
