package com.doclite.app.ui.viewer.pptx

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.doclite.app.model.PptAlignment
import com.doclite.app.model.PptVerticalAlignment
import com.doclite.app.model.PresentationModel
import com.doclite.app.model.SlideBounds
import com.doclite.app.model.SlideItem
import com.doclite.app.model.SlideModel
import com.doclite.app.model.TextRun
import com.doclite.app.ui.components.NativeChartComponent
import com.doclite.app.ui.components.ZoomableBox
import com.doclite.app.ui.components.liquidGlass
import com.doclite.app.ui.components.LiquidGlassBackButton
import com.doclite.app.ui.components.liquidglass.specularLiquidHighlight
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File

/**
 * Universal Mobile Presentation Viewer.
 * Features:
 * - Continuous Vertical Scroll Feed (default): Smooth scrolling through all slides
 * - Presentation Pager Mode: Swipe left/right between full slides
 * - High-efficiency on-demand image rendering with memory caching
 * - Search keyword highlighting
 * - Slide thumbnails strip and quick navigation
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PptxViewerComponent(
    presentation: PresentationModel,
    targetSlideNumber: Int? = null,
    onJumpHandled: () -> Unit = {},
    searchQuery: String = "",
    activeMatchIndex: Int = 0,
    onMatchCountChanged: (Int) -> Unit = {},
    isSlideshowActive: Boolean = false,
    onToggleSlideshow: (Boolean) -> Unit = {},
    onSlideChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val totalSlides = presentation.slides.size
    val scope = rememberCoroutineScope()

    // Mode: Continuous Scroll (true) vs Slide Pager (false)
    var isContinuousMode by remember { mutableStateOf(true) }

    // Continuous Scroll State
    val listState = rememberLazyListState()

    // Pager State
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalSlides })

    val matchingSlideIndices = remember(presentation, searchQuery) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            presentation.slides.mapIndexedNotNull { idx, slide ->
                val titleMatch = slide.title?.contains(searchQuery, ignoreCase = true) == true
                val itemMatch = slide.items.any { item ->
                    when (item) {
                        is SlideItem.TextBlock -> item.text.contains(searchQuery, ignoreCase = true)
                        is SlideItem.ShapeBlock -> item.paragraphs.any { it.text.contains(searchQuery, ignoreCase = true) }
                        is SlideItem.TableBlock -> item.rows.any { row ->
                            row.cells.any { cell -> cell.text.contains(searchQuery, ignoreCase = true) }
                        }
                        is SlideItem.FormulaBlock -> item.formulaText.contains(searchQuery, ignoreCase = true)
                        else -> false
                    }
                }
                if (titleMatch || itemMatch) idx else null
            }
        }
    }

    LaunchedEffect(matchingSlideIndices) {
        onMatchCountChanged(matchingSlideIndices.size)
    }

    LaunchedEffect(matchingSlideIndices, activeMatchIndex) {
        val targetIndex = matchingSlideIndices.getOrNull(activeMatchIndex)
        if (targetIndex != null && targetIndex in 0 until totalSlides) {
            if (isContinuousMode) {
                listState.animateScrollToItem(targetIndex)
            } else {
                pagerState.animateScrollToPage(targetIndex)
            }
        }
    }

    // Sync jump target
    LaunchedEffect(targetSlideNumber) {
        if (targetSlideNumber != null && targetSlideNumber in 1..totalSlides) {
            val targetIndex = targetSlideNumber - 1
            if (isContinuousMode) {
                listState.animateScrollToItem(targetIndex)
            } else {
                pagerState.animateScrollToPage(targetIndex)
            }
            onJumpHandled()
        }
    }

    // Sync current visible slide to parent
    if (isContinuousMode) {
        val firstVisibleItem by remember {
            derivedStateOf { listState.firstVisibleItemIndex }
        }
        LaunchedEffect(firstVisibleItem) {
            onSlideChanged(firstVisibleItem + 1)
        }
    } else {
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collectLatest { page ->
                    onSlideChanged(page + 1)
                }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
    ) {
        if (isContinuousMode) {
            // Continuous Vertical Slide Feed
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                itemsIndexed(presentation.slides, key = { _, slide -> slide.slideNumber }) { index, slide ->
                    ZoomableBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                    ) {
                        SlideCard(
                            slide = slide,
                            totalSlides = totalSlides,
                            slideWidthPt = presentation.slideWidthPt,
                            slideAspectRatio = presentation.aspectRatio,
                            searchQuery = searchQuery,
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(12.dp, RoundedCornerShape(12.dp))
                        )
                    }
                }
            }
        } else {
            // Single Slide Pager Mode with Swipe Gestures & Zoom
            var isPagerZoomed by remember { mutableStateOf(false) }

            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = !isPagerZoomed
                    ) { page ->
                        val slide = presentation.slides.getOrNull(page)
                        if (slide != null) {
                            BoxWithConstraints(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                val isLandscape = maxWidth > maxHeight
                                val slideModifier = if (isLandscape) {
                                    val availH = (maxHeight - 12.dp).coerceAtLeast(180.dp)
                                    val targetW = (availH * (16f / 9f)).coerceAtMost(maxWidth - 24.dp)
                                    Modifier
                                        .width(targetW)
                                        .height(availH)
                                        .shadow(12.dp, RoundedCornerShape(12.dp))
                                } else {
                                    val availW = (maxWidth - 16.dp).coerceAtLeast(180.dp)
                                    val targetH = (availW * (9f / 16f)).coerceAtLeast(320.dp).coerceAtMost(maxHeight - 16.dp)
                                    Modifier
                                        .width(availW)
                                        .height(targetH)
                                        .shadow(12.dp, RoundedCornerShape(12.dp))
                                }
                                ZoomableBox(
                                    modifier = Modifier.fillMaxSize(),
                                    onScaleChanged = { scale ->
                                        if (page == pagerState.currentPage) {
                                            isPagerZoomed = scale > 1.02f
                                        }
                                    },
                                    onResetRequest = page != pagerState.currentPage
                                ) {
                                    SlideCard(
                                        slide = slide,
                                        totalSlides = totalSlides,
                                        slideWidthPt = presentation.slideWidthPt,
                                        slideAspectRatio = presentation.aspectRatio,
                                        searchQuery = searchQuery,
                                        isSlideshow = false,
                                        isPagerMode = true,
                                        modifier = slideModifier
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Pager Controls & Thumbnail Strip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF1E293B)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (pagerState.currentPage > 0) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    }
                                },
                                enabled = pagerState.currentPage > 0
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronLeft,
                                    contentDescription = "Previous",
                                    tint = if (pagerState.currentPage > 0) Color.White else Color(0xFF64748B)
                                )
                            }

                            Text(
                                text = "Slide ${pagerState.currentPage + 1} of $totalSlides",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )

                            IconButton(
                                onClick = {
                                    if (pagerState.currentPage < totalSlides - 1) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    }
                                },
                                enabled = pagerState.currentPage < totalSlides - 1
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Next",
                                    tint = if (pagerState.currentPage < totalSlides - 1) Color.White else Color(0xFF64748B)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(presentation.slides) { idx, s ->
                                val isSelected = pagerState.currentPage == idx
                                Box(
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isSelected) Color(0xFF38BDF8) else Color(0xFF334155))
                                        .border(
                                            width = if (isSelected) 2.dp else 0.5.dp,
                                            color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF64748B),
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                        .clickable {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${s.slideNumber}",
                                        color = if (isSelected) Color(0xFF0F172A) else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Controls: Slideshow & View Mode Switcher (hidden when in slideshow)
        if (!isSlideshowActive) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (isContinuousMode) 16.dp else 116.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Full Immersive Slideshow Button
                Surface(
                    onClick = { onToggleSlideshow(true) },
                    modifier = Modifier.liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 8.dp),
                    color = Color.Transparent,
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Slideshow",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Slideshow",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // View Mode Toggle (Slide Pager vs Vertical Feed)
                Surface(
                    onClick = { isContinuousMode = !isContinuousMode },
                    modifier = Modifier.liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 8.dp),
                    color = Color.Transparent,
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isContinuousMode) Icons.Default.ViewCarousel else Icons.Default.ViewStream,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isContinuousMode) "Slide Pager" else "Vertical Feed",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Full Immersive Slideshow Mode
        if (isSlideshowActive) {
            val initialIndex = if (isContinuousMode) listState.firstVisibleItemIndex else pagerState.currentPage
            PptxImmersiveSlideshow(
                presentation = presentation,
                initialSlideIndex = initialIndex,
                searchQuery = searchQuery,
                onSlideChanged = onSlideChanged,
                onExit = { onToggleSlideshow(false) }
            )
        }
    }
}

/**
 * Fullscreen Horizontal Slideshow for PowerPoint Presentations:
 * - Pure immersive cinema view: status bar, navigation bar, and app bars completely hidden.
 * - Horizontal swipe slideshow using HorizontalPager for natural touch gesture navigation.
 * - Quick-tap edge zones (left 10% for previous slide, right 10% for next slide).
 * - Floating circle back arrow button in Liquid Glass theme at top-start.
 * - Minimal slide counter pill in Liquid Glass theme at top-end.
 * - Smart slide canvas sizing ensuring slides fit gracefully in both landscape and portrait.
 * - Clean system Back press interception.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PptxImmersiveSlideshow(
    presentation: PresentationModel,
    initialSlideIndex: Int = 0,
    searchQuery: String = "",
    onSlideChanged: (Int) -> Unit = {},
    onExit: () -> Unit
) {
    val totalSlides = presentation.slides.size
    val slideshowPagerState = rememberPagerState(
        initialPage = initialSlideIndex.coerceIn(0, (totalSlides - 1).coerceAtLeast(0)),
        pageCount = { totalSlides }
    )
    val scope = rememberCoroutineScope()
    var showEndToast by remember { mutableStateOf(false) }

    // Intercept Back Press to cleanly exit slideshow
    BackHandler {
        onExit()
    }

    // Sync slide changed to parent
    LaunchedEffect(slideshowPagerState) {
        snapshotFlow { slideshowPagerState.currentPage }
            .distinctUntilChanged()
            .collectLatest { page ->
                onSlideChanged(page + 1)
            }
    }

    // Auto-dismiss end of slideshow toast
    LaunchedEffect(showEndToast) {
        if (showEndToast) {
            delay(2500L)
            showEndToast = false
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020617)) // Cinema obsidian black
    ) {
        val isLandscape = maxWidth > maxHeight
        val slideModifier = if (isLandscape) {
            val availH = (maxHeight - 20.dp).coerceAtLeast(200.dp)
            val targetW = (availH * (16f / 9f)).coerceAtMost(maxWidth - 32.dp)
            Modifier
                .width(targetW)
                .height(availH)
                .shadow(16.dp, RoundedCornerShape(14.dp))
        } else {
            val availW = (maxWidth - 24.dp).coerceAtLeast(200.dp)
            val targetH = (availW * (9f / 16f)).coerceAtLeast(320.dp).coerceAtMost(maxHeight - 48.dp)
            Modifier
                .width(availW)
                .height(targetH)
                .shadow(16.dp, RoundedCornerShape(14.dp))
        }

        var isSlideshowZoomed by remember { mutableStateOf(false) }

        // Horizontal Pager for Fullscreen Slideshow with Zoom capability
        HorizontalPager(
            state = slideshowPagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !isSlideshowZoomed
        ) { page ->
            val slide = presentation.slides.getOrNull(page)
            if (slide != null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ZoomableBox(
                        modifier = Modifier.fillMaxSize(),
                        onScaleChanged = { scale ->
                            if (page == slideshowPagerState.currentPage) {
                                isSlideshowZoomed = scale > 1.02f
                            }
                        },
                        onResetRequest = page != slideshowPagerState.currentPage
                    ) {
                        SlideCard(
                            slide = slide,
                            totalSlides = totalSlides,
                            slideWidthPt = presentation.slideWidthPt,
                            slideAspectRatio = presentation.aspectRatio,
                            searchQuery = searchQuery,
                            isSlideshow = true,
                            isPagerMode = true,
                            modifier = slideModifier
                        )
                    }
                }
            }
        }

        // Quick Tap Edge Zones: Left 10% for prev, Right 10% for next (only when not zoomed in)
        if (!isSlideshowZoomed) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(52.dp)
                    .align(Alignment.CenterStart)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (slideshowPagerState.currentPage > 0) {
                            scope.launch {
                                slideshowPagerState.animateScrollToPage(slideshowPagerState.currentPage - 1)
                            }
                        }
                    }
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(52.dp)
                    .align(Alignment.CenterEnd)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (slideshowPagerState.currentPage < totalSlides - 1) {
                            scope.launch {
                                slideshowPagerState.animateScrollToPage(slideshowPagerState.currentPage + 1)
                            }
                        } else {
                            showEndToast = true
                        }
                    }
            )
        }

        // Circle Back Arrow Button in Liquid Glass Theme (Top-Start)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 16.dp, start = 20.dp)
        ) {
            LiquidGlassBackButton(
                onClick = onExit,
                modifier = Modifier.size(44.dp)
            )
        }

        // Minimal Slide Counter in Liquid Glass Theme (Top-End)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 16.dp, end = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color(0xFF0F172A).copy(alpha = 0.65f))
                    .specularLiquidHighlight(
                        shape = RoundedCornerShape(percent = 50),
                        strokeWidth = 0.8.dp,
                        angle = 45f,
                        alpha = 0.5f
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${slideshowPagerState.currentPage + 1} / $totalSlides",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Gentle transient toast at end of presentation
        AnimatedVisibility(
            visible = showEndToast,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF1E293B).copy(alpha = 0.92f),
                shadowElevation = 8.dp
            ) {
                Text(
                    text = "End of presentation. Tap 🠔 to exit.",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

/**
 * Slide Layout Density Specification:
 * Dynamically adjusts typography, image sizing, and padding so that dense slides never overflow their bounds
 * and image-only diagram slides expand to full view.
 */
private data class SlideLayoutDensity(
    val titleFontSize: Float,
    val titleLineHeight: Float,
    val bodyFontSize: Float,
    val bodyLineHeight: Float,
    val itemSpacing: Dp,
    val cardPadding: Dp,
    val maxImageHeight: Dp,
    val runScale: Float,
    val indentUnit: Dp,
    val isImageDominant: Boolean = false
)

private fun calculateSlideDensity(slide: SlideModel, isCompact: Boolean): SlideLayoutDensity {
    var charCount = slide.title?.length ?: 0
    var textBlocks = 0
    var hasImages = false
    var hasTables = false

    slide.items.forEach { item ->
        when (item) {
            is SlideItem.TextBlock -> {
                charCount += item.fullText.length
                textBlocks++
            }
            is SlideItem.ShapeBlock -> {
                item.paragraphs.forEach { p ->
                    charCount += p.fullText.length
                    textBlocks++
                }
            }
            is SlideItem.ImageBlock -> hasImages = true
            is SlideItem.TableBlock -> {
                hasTables = true
                charCount += item.rows.sumOf { r -> r.cells.sumOf { c -> c.text.length } }
            }
            is SlideItem.FormulaBlock -> charCount += item.formulaText.length
            else -> {}
        }
    }

    return when {
        // Image-dominant slide (diagram, infographic, flowchart with little or no body text)
        hasImages && (textBlocks <= 2 && charCount < 140) -> {
            SlideLayoutDensity(
                titleFontSize = if (isCompact) 17f else 20f,
                titleLineHeight = if (isCompact) 22f else 25f,
                bodyFontSize = if (isCompact) 13f else 15f,
                bodyLineHeight = if (isCompact) 18f else 21f,
                itemSpacing = 8.dp,
                cardPadding = if (isCompact) 10.dp else 14.dp,
                maxImageHeight = if (isCompact) 290.dp else 380.dp,
                runScale = 0.95f,
                indentUnit = 12.dp,
                isImageDominant = true
            )
        }
        // High density slide (lots of text or multiple media items)
        charCount > 450 || textBlocks >= 8 || (hasImages && charCount > 220) || (hasTables && textBlocks > 3) -> {
            SlideLayoutDensity(
                titleFontSize = if (isCompact) 14f else 16f,
                titleLineHeight = if (isCompact) 18f else 20f,
                bodyFontSize = if (isCompact) 11.5f else 13f,
                bodyLineHeight = if (isCompact) 16f else 18f,
                itemSpacing = 5.dp,
                cardPadding = if (isCompact) 10.dp else 14.dp,
                maxImageHeight = if (isCompact) 110.dp else 150.dp,
                runScale = 0.80f,
                indentUnit = 10.dp
            )
        }
        // Medium density slide
        charCount in 180..450 || textBlocks in 4..7 || hasImages || hasTables -> {
            SlideLayoutDensity(
                titleFontSize = if (isCompact) 15.5f else 18f,
                titleLineHeight = if (isCompact) 20f else 22f,
                bodyFontSize = if (isCompact) 12f else 13.5f,
                bodyLineHeight = if (isCompact) 17f else 19f,
                itemSpacing = 6.dp,
                cardPadding = if (isCompact) 12.dp else 16.dp,
                maxImageHeight = if (isCompact) 150.dp else 200.dp,
                runScale = 0.85f,
                indentUnit = 12.dp
            )
        }
        // Low density / title slide (few words, spacious)
        else -> {
            SlideLayoutDensity(
                titleFontSize = if (isCompact) 19f else 22f,
                titleLineHeight = if (isCompact) 24f else 28f,
                bodyFontSize = if (isCompact) 14.5f else 16f,
                bodyLineHeight = if (isCompact) 20f else 23f,
                itemSpacing = 10.dp,
                cardPadding = if (isCompact) 18.dp else 22.dp,
                maxImageHeight = if (isCompact) 190.dp else 250.dp,
                runScale = 1.0f,
                indentUnit = 14.dp
            )
        }
    }
}

/**
 * Resolves text run color with smart contrast protection against the slide background.
 */
private fun resolveRunColor(runColorHex: String?, isDarkSlide: Boolean, defaultColor: Color): Color {
    if (runColorHex == null) return defaultColor
    return try {
        val parsed = android.graphics.Color.parseColor("#$runColorHex")
        val r = android.graphics.Color.red(parsed) / 255f
        val g = android.graphics.Color.green(parsed) / 255f
        val b = android.graphics.Color.blue(parsed) / 255f
        val lum = 0.299f * r + 0.587f * g + 0.114f * b

        if (isDarkSlide && lum < 0.25f) {
            Color(0xFFE2E8F0)
        } else if (!isDarkSlide && lum > 0.85f) {
            Color(0xFF1E293B)
        } else {
            Color(parsed)
        }
    } catch (_: Throwable) {
        defaultColor
    }
}

/**
 * Slide Card Component:
 * - Smart background & dark/light theme detection from PPT attributes
 * - Dynamic density auto-scaling to prevent overflowing
 * - Card boundary clipping (.clip(shape)) guaranteeing content never bleeds outside the slide
 * - Internal bounded vertical scrolling for dense slides
 * - Preserves exact bold, italic, underline, strike, colors, bullets, alignments, and tables
 */
@Composable
private fun SlideCard(
    slide: SlideModel,
    totalSlides: Int,
    slideWidthPt: Float = 960f,
    slideAspectRatio: Float = 16f / 9f,
    searchQuery: String,
    modifier: Modifier = Modifier,
    isSlideshow: Boolean = false,
    isPagerMode: Boolean = false
) {
    val isBounded = isSlideshow || isPagerMode
    val hasCanvasLayout = remember(slide) {
        slide.items.any { item ->
            when (item) {
                is SlideItem.ShapeBlock -> item.bounds != null
                is SlideItem.ImageBlock -> item.bounds != null
                is SlideItem.TableBlock -> item.bounds != null
                is SlideItem.ChartBlock -> item.bounds != null
                is SlideItem.FormulaBlock -> item.bounds != null
                is SlideItem.TextBlock -> false
            }
        }
    }

    val density = remember(slide, isBounded) {
        calculateSlideDensity(slide, isCompact = isBounded)
    }

    val contentScrollState = rememberScrollState()

    val detectedBgColor = remember(slide.backgroundColorHex) {
        slide.backgroundColorHex?.let { hex ->
            try {
                Color(android.graphics.Color.parseColor("#$hex"))
            } catch (_: Throwable) { null }
        }
    }

    val gradientColors = remember(slide.backgroundGradientColors) {
        slide.backgroundGradientColors.mapNotNull { hex ->
            try {
                Color(android.graphics.Color.parseColor("#$hex"))
            } catch (_: Throwable) { null }
        }
    }

    val bgBitmap = remember(slide.backgroundImageFile?.absolutePath) {
        slide.backgroundImageFile?.let { file ->
            decodeBitmapSafe(file, maxTargetPx = 1280)
        }
    }

    val isDarkSlide = remember(slide, detectedBgColor, bgBitmap) {
        if (detectedBgColor != null) {
            val lum = 0.299f * detectedBgColor.red + 0.587f * detectedBgColor.green + 0.114f * detectedBgColor.blue
            lum < 0.45f
        } else if (bgBitmap != null) {
            true
        } else {
            var lightRuns = 0
            var darkRuns = 0
            fun inspectRuns(runs: List<TextRun>) {
                runs.forEach { run ->
                    run.colorHex?.let { hex ->
                        try {
                            val c = android.graphics.Color.parseColor("#$hex")
                            val r = android.graphics.Color.red(c) / 255f
                            val g = android.graphics.Color.green(c) / 255f
                            val b = android.graphics.Color.blue(c) / 255f
                            val lum = 0.299f * r + 0.587f * g + 0.114f * b
                            if (lum > 0.65f) lightRuns++ else if (lum < 0.35f) darkRuns++
                        } catch (_: Throwable) {}
                    }
                }
            }
            slide.items.forEach { item ->
                when (item) {
                    is SlideItem.TextBlock -> inspectRuns(item.runs)
                    is SlideItem.ShapeBlock -> item.paragraphs.forEach { inspectRuns(it.runs) }
                    else -> {}
                }
            }
            lightRuns > darkRuns && lightRuns > 0
        }
    }

    val cardBgColor = detectedBgColor ?: if (isDarkSlide) Color(0xFF0F172A) else Color.White
    val defaultTextColor = if (isDarkSlide) Color(0xFFE2E8F0) else Color(0xFF334155)
    val defaultTitleColor = if (isDarkSlide) Color.White else Color(0xFF0F172A)
    val cardBorderColor = if (isDarkSlide) Color(0xFF334155) else Color(0xFFE2E8F0)

    val bgModifier = if (gradientColors.size >= 2) {
        Modifier.background(Brush.verticalGradient(gradientColors))
    } else {
        Modifier.background(cardBgColor)
    }

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, cardBorderColor, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBgColor)
    ) {
        if (hasCanvasLayout) {
            // Exact proportional PPTX canvas rendering (images, background images, spacing, alignment)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(slideAspectRatio)
                    .then(bgModifier)
            ) {
                val canvasW = maxWidth
                val canvasH = maxHeight
                val ptScale = (canvasW.value / slideWidthPt).coerceIn(0.25f, 2.5f)

                if (bgBitmap != null) {
                    Image(
                        bitmap = bgBitmap.asImageBitmap(),
                        contentDescription = "Slide Background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                val unpositionedItems = remember(slide) {
                    slide.items.filter { itemBounds(it) == null }
                }
                val hasPositionedTitle = remember(slide) {
                    slide.items.any { it is SlideItem.ShapeBlock && it.isTitle && itemBounds(it) != null }
                }

                slide.items.forEach { item ->
                    val b = itemBounds(item)
                    if (b != null) {
                        val xDp = canvasW * b.xFraction
                        val yDp = canvasH * b.yFraction
                        val wDp = canvasW * b.wFraction
                        val hDp = canvasH * b.hFraction

                        Box(
                            modifier = Modifier
                                .offset(x = xDp, y = yDp)
                                .then(
                                    if (item is SlideItem.ShapeBlock) {
                                        Modifier.width(wDp).heightIn(min = hDp)
                                    } else {
                                        Modifier.size(width = wDp, height = hDp)
                                    }
                                )
                        ) {
                            when (item) {
                                is SlideItem.ImageBlock -> {
                                    val bmp = remember(item.imageFile.absolutePath) {
                                        decodeBitmapSafe(item.imageFile, maxTargetPx = 1024)
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = item.descr,
                                            contentScale = ContentScale.FillBounds,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                is SlideItem.ShapeBlock -> {
                                    PositionedShapeContent(
                                        shape = item,
                                        ptScale = ptScale,
                                        searchQuery = searchQuery,
                                        isDarkSlide = isDarkSlide,
                                        defaultTextColor = defaultTextColor,
                                        minHeightDp = hDp
                                    )
                                }
                                is SlideItem.TableBlock -> {
                                    SlideTableCard(
                                        table = item,
                                        isDark = isDarkSlide,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                is SlideItem.ChartBlock -> {
                                    NativeChartComponent(
                                        chart = item.chart,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                is SlideItem.FormulaBlock -> {
                                    SlideFormulaCard(
                                        formula = item,
                                        isDark = isDarkSlide,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                is SlideItem.TextBlock -> {}
                            }
                        }
                    }
                }

                if (unpositionedItems.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = if (hasPositionedTitle) (canvasH * 0.22f).coerceAtLeast(36.dp) else 16.dp,
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 14.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        unpositionedItems.forEach { item ->
                            when (item) {
                                is SlideItem.ShapeBlock -> {
                                    PositionedShapeContent(
                                        shape = item,
                                        ptScale = ptScale,
                                        searchQuery = searchQuery,
                                        isDarkSlide = isDarkSlide,
                                        defaultTextColor = defaultTextColor,
                                        fillContainer = false
                                    )
                                }
                                is SlideItem.TextBlock -> {
                                    PositionedShapeContent(
                                        shape = SlideItem.ShapeBlock(paragraphs = listOf(item)),
                                        ptScale = ptScale,
                                        searchQuery = searchQuery,
                                        isDarkSlide = isDarkSlide,
                                        defaultTextColor = defaultTextColor,
                                        fillContainer = false
                                    )
                                }
                                is SlideItem.ImageBlock -> {
                                    val bmp = remember(item.imageFile.absolutePath) {
                                        decodeBitmapSafe(item.imageFile, maxTargetPx = 1024)
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = item.descr,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = canvasH * 0.5f)
                                        )
                                    }
                                }
                                is SlideItem.TableBlock -> {
                                    SlideTableCard(table = item, isDark = isDarkSlide)
                                }
                                is SlideItem.ChartBlock -> {
                                    NativeChartComponent(
                                        chart = item.chart,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 120.dp, max = canvasH * 0.55f)
                                    )
                                }
                                is SlideItem.FormulaBlock -> {
                                    SlideFormulaCard(formula = item, isDark = isDarkSlide)
                                }
                            }
                        }
                    }
                }

                if (!isSlideshow) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x990F172A))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${slide.slideNumber}/$totalSlides",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        } else {
            // Fallback stacked layout for minimal PPTX files without xfrm coordinates
            Box(
                modifier = (if (isBounded) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                    .then(bgModifier)
            ) {
                if (bgBitmap != null) {
                    Image(
                        bitmap = bgBitmap.asImageBitmap(),
                        contentDescription = "Slide Background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }

                Column(
                    modifier = if (isBounded) {
                        Modifier
                            .fillMaxSize()
                            .padding(density.cardPadding)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .padding(density.cardPadding)
                    }
                ) {
            // Header badge (in continuous feed or pager mode, but hidden in fullscreen slideshow)
            if (!isSlideshow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isDarkSlide) Color(0xFF1E293B) else Color(0xFFE2E8F0))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Slide ${slide.slideNumber} of $totalSlides",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkSlide) Color(0xFF94A3B8) else Color(0xFF475569)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Slide Title
            val titleText = slide.title ?: "Slide ${slide.slideNumber}"
            val annotatedTitle = remember(titleText, searchQuery, defaultTitleColor) {
                buildAnnotatedString {
                    append(titleText)
                    if (searchQuery.isNotBlank()) {
                        var start = 0
                        while (start < titleText.length) {
                            val match = titleText.indexOf(searchQuery, start, ignoreCase = true)
                            if (match == -1) break
                            addStyle(
                                SpanStyle(background = Color(0xFFFEF08A), color = Color.Black),
                                match,
                                match + searchQuery.length
                            )
                            start = match + searchQuery.length
                        }
                    }
                }
            }

            Text(
                text = annotatedTitle,
                fontSize = density.titleFontSize.sp,
                fontWeight = FontWeight.Bold,
                color = defaultTitleColor,
                lineHeight = density.titleLineHeight.sp
            )

            Spacer(modifier = Modifier.height(density.itemSpacing + 2.dp))

            // Body Content Box: In bounded modes, fills remaining height and scrolls internally
            Box(
                modifier = if (isBounded) {
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth()
                }
            ) {
                Column(
                    modifier = if (isBounded) {
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(contentScrollState)
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    verticalArrangement = Arrangement.spacedBy(density.itemSpacing)
                ) {
                    slide.items.forEach { item ->
                        when (item) {
                            is SlideItem.ImageBlock -> {
                                SlideImageView(
                                    imageFile = item.imageFile,
                                    descr = item.descr,
                                    maxHeight = density.maxImageHeight,
                                    isDark = isDarkSlide,
                                    isImageDominant = density.isImageDominant
                                )
                            }
                            is SlideItem.TextBlock -> {
                                SlideTextBlockView(
                                    item = item,
                                    density = density,
                                    searchQuery = searchQuery,
                                    isDarkSlide = isDarkSlide,
                                    defaultTextColor = defaultTextColor,
                                    addTopSubheadingGap = slide.items.indexOf(item) > 0
                                )
                            }
                            is SlideItem.ShapeBlock -> {
                                val titleText = slide.title?.trim()
                                item.paragraphs.forEachIndexed { pIdx, p ->
                                    val skipDupTitle = item.isTitle && pIdx == 0 && titleText != null && p.fullText.trim() == titleText
                                    if (!skipDupTitle) {
                                        SlideTextBlockView(
                                            item = p,
                                            density = density,
                                            searchQuery = searchQuery,
                                            isDarkSlide = isDarkSlide,
                                            defaultTextColor = defaultTextColor,
                                            addTopSubheadingGap = pIdx > 0
                                        )
                                    }
                                }
                            }
                            is SlideItem.FormulaBlock -> {
                                SlideFormulaCard(
                                    formula = item,
                                    isDark = isDarkSlide,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            is SlideItem.TableBlock -> {
                                SlideTableCard(
                                    table = item,
                                    isDark = isDarkSlide,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            is SlideItem.ChartBlock -> {
                                NativeChartComponent(
                                    chart = item.chart,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Subtle scroll indicator if content overflows and is scrollable
                if (isBounded && contentScrollState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(20.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, cardBgColor.copy(alpha = 0.9f))
                                )
                            )
                    )
                }
            }
        }
            }
        }
    }
}

private fun itemBounds(item: SlideItem): SlideBounds? = when (item) {
    is SlideItem.ShapeBlock -> item.bounds
    is SlideItem.ImageBlock -> item.bounds
    is SlideItem.TableBlock -> item.bounds
    is SlideItem.ChartBlock -> item.bounds
    is SlideItem.FormulaBlock -> item.bounds
    is SlideItem.TextBlock -> null
}

private fun decodeBitmapSafe(file: File, maxTargetPx: Int = 1024): Bitmap? {
    return try {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)

        val maxDim = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
        var sampleSize = 1
        while (maxDim / (sampleSize * 2) >= maxTargetPx) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
    } catch (_: Throwable) {
        null
    }
}

@Composable
private fun PositionedShapeContent(
    shape: SlideItem.ShapeBlock,
    ptScale: Float,
    searchQuery: String,
    isDarkSlide: Boolean,
    defaultTextColor: Color,
    fillContainer: Boolean = false,
    minHeightDp: Dp = 0.dp
) {
    val fillColor = remember(shape.fillColorHex) {
        shape.fillColorHex?.let { hex ->
            try { Color(android.graphics.Color.parseColor("#$hex")) } catch (_: Throwable) { null }
        }
    }
    val borderColor = remember(shape.borderColorHex) {
        shape.borderColorHex?.let { hex ->
            try { Color(android.graphics.Color.parseColor("#$hex")) } catch (_: Throwable) { null }
        }
    }
    val shapeIsDark = remember(fillColor, isDarkSlide) {
        if (fillColor != null) {
            val lum = 0.299f * fillColor.red + 0.587f * fillColor.green + 0.114f * fillColor.blue
            lum < 0.45f
        } else isDarkSlide
    }
    val fallbackTextColor = if (shapeIsDark) Color(0xFFE2E8F0) else Color(0xFF0F172A)

    val verticalArrangement = when (shape.verticalAlignment) {
        PptVerticalAlignment.TOP -> Arrangement.Top
        PptVerticalAlignment.MIDDLE -> Arrangement.Center
        PptVerticalAlignment.BOTTOM -> Arrangement.Bottom
    }

    Column(
        modifier = (if (fillContainer) Modifier.fillMaxSize() else Modifier.fillMaxWidth().heightIn(min = minHeightDp))
            .then(if (fillColor != null) Modifier.background(fillColor) else Modifier)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor) else Modifier)
            .padding(
                start = (shape.insetLeftPt * ptScale).dp,
                top = (shape.insetTopPt * ptScale).dp,
                end = (shape.insetRightPt * ptScale).dp,
                bottom = (shape.insetBottomPt * ptScale).dp
            ),
        verticalArrangement = verticalArrangement
    ) {
        shape.paragraphs.forEachIndexed { idx, p ->
            val spcBefore = (p.spacing.spaceBeforePt * ptScale).dp
            val spcAfter = (p.spacing.spaceAfterPt * ptScale).dp
            if (idx > 0 && spcBefore > 0.dp) {
                Spacer(modifier = Modifier.height(spcBefore))
            }

            val textAlign = when (p.alignment) {
                PptAlignment.CENTER -> TextAlign.Center
                PptAlignment.RIGHT -> TextAlign.End
                PptAlignment.JUSTIFY -> TextAlign.Justify
                PptAlignment.LEFT -> TextAlign.Start
            }

            val defaultPt = if (p.isTitle) 24f else 14f
            val baseFontSize = (defaultPt * ptScale).coerceAtLeast(7f)

            val annotated = remember(p.runs, p.isBullet, searchQuery, shapeIsDark, ptScale) {
                buildAnnotatedString {
                    val prefix = if (p.isBullet) (p.bulletChar ?: "•") + "  " else ""
                    if (prefix.isNotEmpty()) append(prefix)

                    for (run in p.runs) {
                        val runStart = length
                        append(run.text)
                        val runEnd = length

                        val runColor = resolveRunColor(run.colorHex, shapeIsDark, fallbackTextColor)
                        val decorations = mutableListOf<TextDecoration>()
                        if (run.isUnderline) decorations.add(TextDecoration.Underline)
                        if (run.isStrike) decorations.add(TextDecoration.LineThrough)
                        val combinedDecoration = if (decorations.isNotEmpty()) TextDecoration.combine(decorations) else null

                        val scaledSize = ((run.fontSizeSp ?: defaultPt) * ptScale).coerceAtLeast(6.5f)
                        addStyle(
                            SpanStyle(
                                fontWeight = if (run.isBold || p.isTitle) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                                textDecoration = combinedDecoration,
                                color = runColor,
                                fontSize = scaledSize.sp
                            ),
                            runStart,
                            runEnd
                        )
                    }

                    if (searchQuery.isNotBlank()) {
                        val fullStr = toAnnotatedString().text
                        var start = 0
                        while (start < fullStr.length) {
                            val match = fullStr.indexOf(searchQuery, start, ignoreCase = true)
                            if (match == -1) break
                            addStyle(
                                SpanStyle(background = Color(0xFFFEF08A), color = Color.Black),
                                match,
                                match + searchQuery.length
                            )
                            start = match + searchQuery.length
                        }
                    }
                }
            }

            val leftMarginDp = if (p.spacing.marginLeftPt > 0f) {
                ((p.spacing.marginLeftPt + p.spacing.indentPt).coerceAtLeast(0f) * ptScale).dp
            } else {
                (p.level * 12f * ptScale).dp
            }

            val maxRunSp = p.runs.maxOfOrNull { ((it.fontSizeSp ?: defaultPt) * ptScale).coerceAtLeast(6.5f) } ?: baseFontSize
            Text(
                text = annotated,
                fontSize = baseFontSize.sp,
                textAlign = textAlign,
                color = fallbackTextColor,
                lineHeight = (maxRunSp * p.spacing.lineSpacingMultiplier).sp,
                style = TextStyle(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = leftMarginDp)
            )

            if (spcAfter > 0.dp) {
                Spacer(modifier = Modifier.height(spcAfter))
            }
        }
    }
}

@Composable
private fun SlideTextBlockView(
    item: SlideItem.TextBlock,
    density: SlideLayoutDensity,
    searchQuery: String,
    isDarkSlide: Boolean,
    defaultTextColor: Color,
    addTopSubheadingGap: Boolean
) {
    val textAlign = when (item.alignment) {
        PptAlignment.CENTER -> TextAlign.Center
        PptAlignment.RIGHT -> TextAlign.End
        PptAlignment.JUSTIFY -> TextAlign.Justify
        PptAlignment.LEFT -> TextAlign.Start
    }

    val defaultFontSize = if (item.isTitle) (density.titleFontSize * 0.9f) else density.bodyFontSize

    val annotatedBody = remember(item.runs, item.isBullet, searchQuery, isDarkSlide, defaultFontSize) {
        buildAnnotatedString {
            val prefix = if (item.isBullet) (item.bulletChar ?: "•") + "  " else ""
            if (prefix.isNotEmpty()) append(prefix)

            for (run in item.runs) {
                val runStart = length
                append(run.text)
                val runEnd = length

                val runColor = resolveRunColor(run.colorHex, isDarkSlide, defaultTextColor)
                val decorations = mutableListOf<TextDecoration>()
                if (run.isUnderline) decorations.add(TextDecoration.Underline)
                if (run.isStrike) decorations.add(TextDecoration.LineThrough)
                val combinedDecoration = if (decorations.isNotEmpty()) TextDecoration.combine(decorations) else null

                val normalizedFontSize = if (run.fontSizeSp != null) {
                    val raw = run.fontSizeSp
                    when {
                        raw >= 28f -> defaultFontSize * 1.15f
                        raw in 18f..27f -> defaultFontSize
                        raw < 18f -> (defaultFontSize * 0.88f).coerceAtLeast(10f)
                        else -> defaultFontSize
                    }
                } else defaultFontSize

                addStyle(
                    SpanStyle(
                        fontWeight = if (run.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = combinedDecoration,
                        color = runColor,
                        fontSize = normalizedFontSize.sp
                    ),
                    runStart,
                    runEnd
                )
            }

            if (searchQuery.isNotBlank()) {
                val fullStr = toAnnotatedString().text
                var start = 0
                while (start < fullStr.length) {
                    val match = fullStr.indexOf(searchQuery, start, ignoreCase = true)
                    if (match == -1) break
                    addStyle(
                        SpanStyle(background = Color(0xFFFEF08A), color = Color.Black),
                        match,
                        match + searchQuery.length
                    )
                    start = match + searchQuery.length
                }
            }
        }
    }

    val indentPadding = if (item.spacing.marginLeftPt > 0f) {
        (item.spacing.marginLeftPt * 0.4f).coerceAtMost(48f).dp
    } else {
        density.indentUnit * item.level
    }

    val isSubheading = item.runs.any { it.isBold } && (item.fullText.matches(Regex("^[0-9]+[.)].*")) || item.level == 0)
    if (addTopSubheadingGap && (isSubheading || item.spacing.spaceBeforePt > 0f)) {
        val gap = if (item.spacing.spaceBeforePt > 0f) (item.spacing.spaceBeforePt * 0.35f).coerceIn(2f, 14f).dp else 3.dp
        Spacer(modifier = Modifier.height(gap))
    }

    Text(
        text = annotatedBody,
        fontSize = defaultFontSize.sp,
        fontWeight = if (item.isTitle) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = textAlign,
        color = defaultTextColor,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentPadding),
        lineHeight = (defaultFontSize * item.spacing.lineSpacingMultiplier.coerceIn(1.1f, 1.8f)).sp
    )
}

@Composable
private fun SlideFormulaCard(
    formula: SlideItem.FormulaBlock,
    isDark: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1), RoundedCornerShape(8.dp)),
        color = if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0284C7).copy(alpha = 0.2f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "FORMULA",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF38BDF8)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                Text(
                    text = formula.formulaText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF0F172A),
                    lineHeight = 20.sp
                )
            }
        }
    }
}

/**
 * Presentation Table Component:
 * Renders PPT slide tables with clear headers, borders, and column alignment with dark mode support.
 */
@Composable
private fun SlideTableCard(
    table: SlideItem.TableBlock,
    isDark: Boolean = false,
    modifier: Modifier = Modifier
) {
    val horizontalScrollState = rememberScrollState()

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1), RoundedCornerShape(8.dp)),
        color = if (isDark) Color(0xFF1E293B) else Color.White
    ) {
        Box(modifier = Modifier.horizontalScroll(horizontalScrollState)) {
            Column {
                table.rows.forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.background(
                            when {
                                row.isHeader -> if (isDark) Color(0xFF334155) else Color(0xFFF1F5F9)
                                rowIndex % 2 == 1 -> if (isDark) Color(0xFF1E293B).copy(alpha = 0.8f) else Color(0xFFF8FAFC)
                                else -> if (isDark) Color(0xFF0F172A) else Color.White
                            }
                        )
                    ) {
                        row.cells.forEach { cell ->
                            val textAlign = when (cell.alignment) {
                                PptAlignment.CENTER -> TextAlign.Center
                                PptAlignment.RIGHT -> TextAlign.End
                                PptAlignment.JUSTIFY -> TextAlign.Justify
                                else -> TextAlign.Start
                            }
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 70.dp, max = 200.dp)
                                    .border(0.5.dp, if (isDark) Color(0xFF475569) else Color(0xFFE2E8F0))
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = cell.text,
                                    fontSize = 11.sp,
                                    fontWeight = if (row.isHeader || cell.isBold) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = textAlign,
                                    color = if (row.isHeader) {
                                        if (isDark) Color.White else Color(0xFF0F172A)
                                    } else {
                                        if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
                                    },
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * On-demand downsampled image viewer for presentation slides.
 * Decodes images with optimal inSampleSize and RGB_565 config to prevent high memory usage.
 * Height is bounded to prevent media from pushing text off the slide canvas.
 */
@Composable
private fun SlideImageView(
    imageFile: File,
    descr: String?,
    maxHeight: Dp = 140.dp,
    isDark: Boolean = false,
    isImageDominant: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(imageFile.absolutePath) {
        decodeBitmapSafe(imageFile, maxTargetPx = 1024)
    }

    if (bitmap != null) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val imgModifier = if (isImageDominant) {
                Modifier
                    .fillMaxWidth(0.96f)
                    .heightIn(min = 180.dp, max = maxHeight)
                    .clip(RoundedCornerShape(8.dp))
            } else {
                Modifier
                    .heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(8.dp))
            }

            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = descr,
                modifier = imgModifier,
                contentScale = ContentScale.Fit
            )
            if (!descr.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = descr,
                    fontSize = 11.sp,
                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
