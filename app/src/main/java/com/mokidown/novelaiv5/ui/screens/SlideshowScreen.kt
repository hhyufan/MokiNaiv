package com.mokidown.novelaiv5.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mokidown.novelaiv5.model.AppSettings
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SlideItem
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.PromptTokenizer
import com.mokidown.novelaiv5.ui.components.CopyablePromptBlock
import com.mokidown.novelaiv5.ui.components.DyeLegendRow
import com.mokidown.novelaiv5.ui.components.DyedPromptPreviewText
import com.mokidown.novelaiv5.ui.components.RatingPickerButton
import com.mokidown.novelaiv5.ui.components.RatingPill
import com.mokidown.novelaiv5.ui.components.SizeTagPill
import com.mokidown.novelaiv5.ui.components.ZoomableSlideImage
import com.mokidown.novelaiv5.ui.components.resolveCoilModel
import com.mokidown.novelaiv5.ui.theme.NaiCream
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlideshowScreen(
    slides: List<SlideItem>,
    documentsById: Map<String, Naiv5Document>,
    initialIndex: Int,
    autoPlayOnStart: Boolean,
    pureImageMode: Boolean,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onUpdateImageRating: (String, String, RatingLevel) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Ensure crisp light status-bar icons on the dark cinematic slideshow canvas
    DisposableEffect(view) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    if (slides.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070810)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("当前筛选条件下没有可预览的图片", color = Color.White)
                Button(onClick = onBack) { Text("返回图库") }
            }
        }
        return
    }

    val safeInitial = initialIndex.coerceIn(0, slides.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { slides.size })
    val filmstripState = rememberLazyListState()

    var showOverlay by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(autoPlayOnStart) }
    val intervalSec = settings.slideshowIntervalSec.coerceAtLeast(1)
    var showPromptSheet by remember { mutableStateOf(false) }
    var copiedTag by remember { mutableStateOf<String?>(null) }
    val unlockedSlideIds = remember { mutableStateMapOf<String, Boolean>() }

    val currentSlide = slides[pagerState.currentPage]
    val currentDoc = documentsById[currentSlide.documentId]
    val isFavorite = currentDoc?.isFavorite == true
    val currentSizeTag = currentSlide.primaryPrompt?.params?.get("size")?.substringBefore('(')?.trim().orEmpty()

    // Keep screen awake while slideshow is actively playing
    DisposableEffect(isPlaying, settings.keepScreenOn) {
        val activity = context as? Activity
        if (isPlaying && settings.keepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Sync filmstrip scroll with settled slide page
    LaunchedEffect(pagerState.settledPage) {
        if (slides.isNotEmpty()) {
            filmstripState.animateScrollToItem(pagerState.settledPage)
        }
    }

    // Auto-reset quick copied badge
    LaunchedEffect(copiedTag) {
        if (copiedTag != null) {
            delay(1400)
            copiedTag = null
        }
    }

    // Slideshow auto-play loop: do NOT key on pagerState.currentPage (which flips at 50% scroll and would cancel animateScrollToPage mid-transition!)
    LaunchedEffect(isPlaying, intervalSec, slides.size, settings.slideshowLoop) {
        if (!isPlaying || slides.size <= 1) {
            return@LaunchedEffect
        }
        while (isPlaying) {
            delay(intervalSec * 1000L)
            while (pagerState.isScrollInProgress) {
                delay(120L)
            }
            val current = pagerState.settledPage
            val next = current + 1
            if (next < slides.size) {
                pagerState.animateScrollToPage(next)
            } else if (settings.slideshowLoop) {
                pagerState.animateScrollToPage(0)
            } else {
                isPlaying = false
                break
            }
        }
    }

    fun copyAndNotify(label: String, content: String) {
        if (content.isBlank()) return
        clipboard.setText(AnnotatedString(content))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        copiedTag = label
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("已复制$label")
        }
    }

    Scaffold(
        containerColor = Color(0xFF070810),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070810)),
        ) {
            // 1. Main HorizontalPager Slideshow Canvas
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val slide = slides[page]
                val model = resolveCoilModel(slide.image.localPath, slide.image.sourceRef)
                val unlocked = slide.isAllowed || unlockedSlideIds[slide.id] == true

                if (unlocked) {
                    ZoomableSlideImage(
                        model = model,
                        contentDescription = slide.image.caption.ifBlank { slide.documentTitle },
                        onTap = { showOverlay = !showOverlay },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { showOverlay = !showOverlay },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (model != null) {
                            AsyncImage(
                                model = model,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(32.dp)
                                    .alpha(0.55f),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = Color(slide.image.rating.colorHex),
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "图片已按分级过滤 (${slide.image.rating.code})",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                            )
                            Text(
                                text = "当前最高显示上限为 ${settings.maxRatingLevel.code}",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 13.sp,
                            )
                            OutlinedButton(
                                onClick = { unlockedSlideIds[slide.id] = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("临时查看此图")
                            }
                        }
                    }
                }
            }

            // 2. Top Overlay Bar (remaining time hidden; Rating tag & Size tag placed together)
            AnimatedVisibility(
                visible = showOverlay,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xD9070810), Color(0x80070810), Color.Transparent),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = Color.White,
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentSlide.documentTitle,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${pagerState.currentPage + 1} / ${slides.size} · ${currentSlide.packName}",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(onClick = { isPlaying = !isPlaying }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "暂停幻灯片" else "自动播放幻灯片",
                                tint = if (isPlaying) NaiCream else Color.White,
                            )
                        }

                        IconButton(onClick = { onToggleFavorite(currentSlide.documentId) }) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "收藏",
                                tint = if (isFavorite) Color(0xFFFB7185) else Color.White,
                            )
                        }
                    }
                }
            }

            // 4. Bottom Filmstrip + Simple Prompt Dock
            AnimatedVisibility(
                visible = showOverlay,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xB8070810), Color(0xF0070810)),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(top = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Thumbnail Filmstrip Scrubber
                    if (slides.size > 1) {
                        LazyRow(
                            state = filmstripState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(slides, key = { _, item -> item.id }) { idx, slide ->
                                val active = idx == pagerState.currentPage
                                val thumbModel = resolveCoilModel(slide.image.localPath, slide.image.sourceRef)
                                Box(
                                    modifier = Modifier
                                        .size(if (active) 56.dp else 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (active) 2.5.dp else 1.dp,
                                            color = if (active) NaiCream else Color.White.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        },
                                ) {
                                    val thumbVisible = slide.isAllowed || unlockedSlideIds[slide.id] == true
                                    if (thumbModel != null) {
                                        AsyncImage(
                                            model = thumbModel,
                                            contentDescription = slide.image.caption,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .then(
                                                    if (!thumbVisible) {
                                                        Modifier.blur(10.dp).alpha(0.75f)
                                                    } else {
                                                        Modifier.alpha(if (active) 1f else 0.72f)
                                                    },
                                                ),
                                        )
                                    }
                                    if (!thumbVisible) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.VisibilityOff,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(slide.image.rating.colorHex)),
                                    )
                                }
                            }
                        }
                    }

                    // Compact Glass Prompt Card + One-Tap Copy Bar
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xDE131628),
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(22.dp),
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Full image name + Rating & Size tags grouped together
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = currentSlide.image.caption.ifBlank { currentSlide.documentTitle },
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    RatingPickerButton(
                                        current = currentSlide.image.rating,
                                        onSelect = { newRating ->
                                            onUpdateImageRating(currentSlide.documentId, currentSlide.image.id, newRating)
                                        },
                                    )
                                    if (currentSizeTag.isNotBlank()) {
                                        SizeTagPill(sizeText = currentSizeTag)
                                    }
                                    if (!pureImageMode) {
                                        TextButton(
                                            onClick = { showPromptSheet = true },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        ) {
                                            Text("详情", color = NaiCream, fontSize = 12.sp)
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandLess,
                                                contentDescription = null,
                                                tint = NaiCream,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            if (!pureImageMode) {
                                val paramList = currentSlide.primaryPrompt?.params?.entries
                                    ?.filterNot { it.key == "size" }
                                    .orEmpty()
                                if (paramList.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        paramList.take(5).forEach { (k, v) ->
                                            val label = Naiv5Parser.paramLabels[k] ?: k
                                            val valText = if (v == "true") "开" else v
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color.White.copy(alpha = 0.10f),
                                            ) {
                                                Text(
                                                    text = "$label: $valText",
                                                    color = Color(0xFFC7D2FE),
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                if (currentSlide.mergedPositive.isNotBlank()) {
                                    DyedPromptPreviewText(
                                        text = currentSlide.mergedPositive,
                                        maxLines = 2,
                                        darkSurface = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showPromptSheet = true },
                                    )
                                } else if (currentSlide.note.isNotBlank()) {
                                    Text(
                                        text = currentSlide.note,
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                // Quick Copy Buttons
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (currentSlide.mergedPositive.isNotBlank()) {
                                        FilledTonalButton(
                                            onClick = { copyAndNotify("正向提示词", currentSlide.mergedPositive) },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = Color(0xFF312E81),
                                                contentColor = Color(0xFFE0E7FF),
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (copiedTag == "正向提示词") Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (copiedTag == "正向提示词") "已复制" else "复制正向", fontSize = 12.sp)
                                        }
                                    }

                                    if (currentSlide.mergedNegative.isNotBlank()) {
                                        FilledTonalButton(
                                            onClick = { copyAndNotify("负向提示词", currentSlide.mergedNegative) },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = Color(0xFF3F1D2B),
                                                contentColor = Color(0xFFFECDD3),
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (copiedTag == "负向提示词") Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (copiedTag == "负向提示词") "已复制" else "复制负向", fontSize = 12.sp)
                                        }
                                    }

                                    if (currentSlide.drawCommand.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { copyAndNotify("Bot 指令", currentSlide.drawCommand) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NaiCream),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (copiedTag == "Bot 指令") Icons.Rounded.Check else Icons.Rounded.Terminal,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (copiedTag == "Bot 指令") "已复制" else "指令", fontSize = 12.sp)
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { onOpenDocument(currentSlide.documentId) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.9f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("文档", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 5. Expanded Prompt Bottom Sheet
    if (showPromptSheet) {
        PromptDetailModalSheet(
            slide = currentSlide,
            document = currentDoc,
            onDismiss = { showPromptSheet = false },
            onCopied = { label ->
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("已复制$label")
                }
            },
            onOpenDocument = {
                showPromptSheet = false
                onOpenDocument(currentSlide.documentId)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PromptDetailModalSheet(
    slide: SlideItem,
    document: Naiv5Document?,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit,
    onOpenDocument: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val usedKinds = remember(slide.mergedPositive, slide.mergedNegative) {
        PromptTokenizer.tokenize(slide.mergedPositive + "\n" + slide.mergedNegative).usedKinds
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val sizeTag = slide.primaryPrompt?.params?.get("size")?.substringBefore('(')?.trim().orEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = slide.documentTitle,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "${slide.packName} · ${slide.image.caption.ifBlank { slide.image.sourceRef }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RatingPill(level = slide.image.rating, compact = false)
                    if (sizeTag.isNotBlank()) {
                        SizeTagPill(sizeText = sizeTag, compact = false)
                    }
                }
            }

            if (usedKinds.isNotEmpty()) {
                DyeLegendRow(usedKinds = usedKinds)
            }

            val prompt = slide.primaryPrompt
            if (prompt != null && prompt.params.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    prompt.params.forEach { (k, v) ->
                        val label = Naiv5Parser.paramLabels[k] ?: k
                        val displayVal = if (v == "true") "开" else v
                        AssistChip(
                            onClick = {},
                            label = { Text("$label: $displayVal", fontSize = 12.sp) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(),
                        )
                    }
                }
            }

            if (slide.mergedPositive.isNotBlank()) {
                CopyablePromptBlock(
                    title = "正向提示词",
                    text = slide.mergedPositive,
                    accentColor = Color(0xFF6366F1),
                    onCopied = onCopied,
                )
            }

            if (slide.mergedNegative.isNotBlank()) {
                CopyablePromptBlock(
                    title = "负向提示词",
                    text = slide.mergedNegative,
                    accentColor = Color(0xFFEF4444),
                    onCopied = onCopied,
                )
            }

            prompt?.characters?.forEach { ch ->
                if (ch.prompt.isNotBlank()) {
                    val posText = if (ch.position.isNotBlank()) " (${ch.position})" else ""
                    CopyablePromptBlock(
                        title = "角色 ${ch.index}$posText",
                        text = ch.prompt,
                        accentColor = Color(0xFF10B981),
                        onCopied = onCopied,
                    )
                }
            }

            if (prompt != null && prompt.description.isNotBlank()) {
                CopyablePromptBlock(
                    title = "描述",
                    text = prompt.description,
                    accentColor = Color(0xFF38BDF8),
                    onCopied = onCopied,
                )
            }

            if (slide.drawCommand.isNotBlank()) {
                CopyablePromptBlock(
                    title = "Bot 绘图指令 (novelaiv5 draw)",
                    text = slide.drawCommand,
                    accentColor = Color(0xFFF59E0B),
                    onCopied = onCopied,
                )
            }

            if (slide.note.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "备注：${slide.note}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (document != null) {
                Button(
                    onClick = onOpenDocument,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("查看完整 .naiv5 文档 (${document.images.size} 张图)")
                }
            }
        }
    }
}
