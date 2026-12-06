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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.foundation.BorderStroke
import com.mokidown.novelaiv5.ui.components.PromptCopyIcon
import com.mokidown.novelaiv5.ui.components.RatingPickerButton
import com.mokidown.novelaiv5.ui.components.SizeTagPill
import com.mokidown.novelaiv5.ui.components.ZoomableSlideImage
import com.mokidown.novelaiv5.ui.components.resolveCoilModel
import com.mokidown.novelaiv5.ui.theme.LocalAppDarkTheme
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont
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
    onToggleFavorite: (String) -> Unit,
    onUpdateImageRating: (String, String, RatingLevel) -> Unit,
    onCopied: (String) -> Unit,
    isDownloading: Boolean,
    onDownloadImage: (String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isDark = LocalAppDarkTheme.current
    val colors = MaterialTheme.colorScheme

    // Sync status-bar & navigation-bar icon appearance with the active Light/Dark theme
    DisposableEffect(view, isDark) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !isDark
        controller?.isAppearanceLightNavigationBars = !isDark
        onDispose {
            if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    if (slides.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("当前筛选条件下没有可预览的图片", color = colors.onBackground)
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) { Text("返回图库") }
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
    var copiedTag by remember { mutableStateOf<String?>(null) }
    val unlockedSlideIds = remember { mutableStateMapOf<String, Boolean>() }

    val currentSlide = slides[pagerState.currentPage]
    val canDownload = currentSlide.isAllowed || unlockedSlideIds[currentSlide.id] == true
    val currentDoc = documentsById[currentSlide.documentId]
    val fileHidden = Naiv5Parser.resolveFileRatingVisibility(currentSlide.fileRating, settings.maxRatingLevel).hidden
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
        onCopied(label)
    }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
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
                // R-18 and above stay behind the rating gate: no single-image peek.
                val canPeek = slide.image.rating.rank <= RatingLevel.R_15.rank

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
                                    .alpha(if (isDark) 0.48f else 0.35f),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            shadowElevation = 2.dp,
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = Color(slide.image.rating.colorHex),
                                    modifier = Modifier.size(34.dp),
                                )
                                Text(
                                    text = "图片已按分级过滤 (${slide.image.rating.code})",
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.5.sp,
                                )
                                Text(
                                    text = "当前最高显示上限为 ${settings.maxRatingLevel.code}",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.5.sp,
                                )
                                if (canPeek) {
                                    OutlinedButton(
                                        onClick = { unlockedSlideIds[slide.id] = true },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = colors.primaryContainer.copy(alpha = 0.65f),
                                            contentColor = colors.primary,
                                        ),
                                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.38f)),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("临时查看此图", fontWeight = FontWeight.Medium)
                                    }
                                } else {
                                    Text(
                                        text = "R-18 及以上内容不提供临时查看",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.5.sp,
                                    )
                                }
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
                                listOf(
                                    colors.surface.copy(alpha = 0.96f),
                                    colors.surface.copy(alpha = 0.84f),
                                    Color.Transparent,
                                ),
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
                                tint = colors.onSurface,
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentSlide.documentTitle,
                                color = colors.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${pagerState.currentPage + 1} / ${slides.size} · ${currentSlide.packName}",
                                color = colors.onSurfaceVariant,
                                fontFamily = PromptMonoFont,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(
                            onClick = { onDownloadImage(currentSlide.id) },
                            enabled = canDownload && !isDownloading,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = "下载当前图片",
                                tint = colors.onSurface.copy(alpha = if (canDownload && !isDownloading) 1f else 0.35f),
                            )
                        }

                        IconButton(onClick = { isPlaying = !isPlaying }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "暂停幻灯片" else "自动播放幻灯片",
                                tint = if (isPlaying) colors.primary else colors.onSurface,
                            )
                        }

                        IconButton(onClick = { onToggleFavorite(currentSlide.documentId) }) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "收藏",
                                tint = if (isFavorite) Color(0xFFFB7185) else colors.onSurface,
                            )
                        }
                    }
                }
            }

            // 4. Bottom filmstrip and copy actions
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
                                listOf(
                                    Color.Transparent,
                                    colors.background.copy(alpha = 0.80f),
                                    colors.background.copy(alpha = 0.96f),
                                ),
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
                                        .size(if (active) 54.dp else 46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceContainer)
                                        .border(
                                            width = if (active) 2.dp else 1.dp,
                                            color = if (active) colors.primary else colors.outlineVariant,
                                            shape = RoundedCornerShape(10.dp),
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
                                                tint = colors.onSurface.copy(alpha = 0.85f),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(6.5.dp)
                                            .clip(CircleShape)
                                            .background(Color(slide.image.rating.colorHex)),
                                    )
                                }
                            }
                        }
                    }

                    // Image information and copy actions
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        shadowElevation = if (isDark) 4.dp else 2.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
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
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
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
                                }
                            }

                            if (!pureImageMode && !fileHidden) {
                                // Quick Copy Buttons
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (currentSlide.mergedPositive.isNotBlank()) {
                                        val posContentColor = if (isDark) colors.onPrimaryContainer else colors.primary
                                        FilledTonalButton(
                                            onClick = { copyAndNotify("正向提示词", currentSlide.mergedPositive) },
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = colors.primaryContainer,
                                                contentColor = posContentColor,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                        ) {
                                            PromptCopyIcon(
                                                copied = copiedTag == "正向提示词",
                                                contentDescription = null,
                                                tint = posContentColor,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = if (copiedTag == "正向提示词") "已复制" else "复制正向",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }

                                    if (currentSlide.mergedNegative.isNotBlank()) {
                                        val negBg = if (isDark) Color(0xFF3A1A26) else Color(0xFFFFF1F2)
                                        val negFg = if (isDark) Color(0xFFFECDD3) else Color(0xFFE11D48)
                                        val negBorder = if (isDark) {
                                            Color(0xFFF43F5E).copy(alpha = 0.35f)
                                        } else {
                                            Color(0xFFFECDD3)
                                        }
                                        FilledTonalButton(
                                            onClick = { copyAndNotify("负向提示词", currentSlide.mergedNegative) },
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, negBorder),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = negBg,
                                                contentColor = negFg,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                        ) {
                                            PromptCopyIcon(
                                                copied = copiedTag == "负向提示词",
                                                contentDescription = null,
                                                tint = negFg,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = if (copiedTag == "负向提示词") "已复制" else "复制负向",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }

                                    if (currentSlide.drawCommand.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { copyAndNotify("Bot 指令", currentSlide.drawCommand) },
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.38f)),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = colors.surfaceContainerLow,
                                                contentColor = colors.primary,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                        ) {
                                            PromptCopyIcon(
                                                copied = copiedTag == "Bot 指令",
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = if (copiedTag == "Bot 指令") "已复制" else "指令",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
