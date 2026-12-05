package com.doclite.app.ui.viewer.pdf

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.parser.PdfDocumentParser
import com.doclite.app.ui.theme.ThemeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PdfViewerComponent(
    parser: PdfDocumentParser,
    targetJumpPage: Int?,
    onJumpHandled: () -> Unit = {},
    onPageChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pageCount = parser.pageCount
    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthDp = configuration.screenWidthDp.dp
    val screenWidthPx = with(density) { screenWidthDp.roundToPx() }

    // Smooth pinch & double-tap zoom controller
    val scaleAnim = remember { Animatable(1f) }
    val currentScale = scaleAnim.value

    // Accurate page badge: tracks page occupying the largest visible viewport area
    val currentVisiblePage by remember {
        derivedStateOf {
            val visibleItems = listState.layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) {
                1
            } else {
                val viewportEnd = listState.layoutInfo.viewportEndOffset
                val mostVisible = visibleItems.maxByOrNull { item ->
                    val top = item.offset.coerceAtLeast(0)
                    val bottom = (item.offset + item.size).coerceAtMost(viewportEnd)
                    (bottom - top).coerceAtLeast(0)
                }
                (mostVisible?.index?.plus(1) ?: (listState.firstVisibleItemIndex + 1)).coerceIn(1, pageCount.coerceAtLeast(1))
            }
        }
    }

    LaunchedEffect(currentVisiblePage) {
        onPageChanged(currentVisiblePage)
    }

    LaunchedEffect(targetJumpPage) {
        if (targetJumpPage != null && targetJumpPage in 1..pageCount) {
            listState.animateScrollToItem(targetJumpPage - 1)
            onJumpHandled()
        }
    }

    // Two-finger pinch and drag gesture state
    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        val oldScale = scaleAnim.value
        val newScale = (oldScale * zoomChange).coerceIn(1f, 4f)
        if (newScale != oldScale) {
            coroutineScope.launch {
                scaleAnim.snapTo(newScale)
                if (newScale <= 1.02f) {
                    scaleAnim.snapTo(1f)
                    horizontalScrollState.scrollTo(0)
                }
            }
        }
        // Pan horizontally & vertically with 2 fingers while zoomed
        if (newScale > 1.05f) {
            coroutineScope.launch {
                horizontalScrollState.scrollBy(-panChange.x)
                listState.scrollBy(-panChange.y)
            }
        }
    }

    val contentWidthDp = screenWidthDp * currentScale
    val isDark = ThemeManager.isDarkMode.value

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) Color(0xFF0F172A) else Color(0xFFE2E8F0))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(
                    state = horizontalScrollState,
                    enabled = currentScale > 1.02f
                )
                .transformable(state = transformableState)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            coroutineScope.launch {
                                if (scaleAnim.value > 1.05f) {
                                    launch { horizontalScrollState.animateScrollTo(0) }
                                    scaleAnim.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
                                } else {
                                    val target = 2.5f
                                    launch {
                                        val maxScroll = ((target - 1f) * screenWidthPx).toInt()
                                        horizontalScrollState.animateScrollTo(maxScroll / 2)
                                    }
                                    scaleAnim.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        }
                    )
                }
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .width(contentWidthDp)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items(
                    count = pageCount,
                    key = { index -> index }
                ) { pageIndex ->
                    PdfPageItem(
                        parser = parser,
                        pageIndex = pageIndex,
                        scale = currentScale,
                        baseWidthDp = screenWidthDp,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }

        // Floating Page Indicator Badge
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xCC0F172A),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Page $currentVisiblePage of $pageCount",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun PdfPageItem(
    parser: PdfDocumentParser,
    pageIndex: Int,
    scale: Float,
    baseWidthDp: Dp,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val baseWidthPx = with(density) { baseWidthDp.roundToPx() }

    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(pageIndex) { mutableStateOf(true) }

    val dimensions = remember(pageIndex) {
        parser.getPageDimensions(pageIndex)
    }

    val pageAspectRatio = remember(dimensions) {
        if (dimensions.first > 0 && dimensions.second > 0) {
            dimensions.first.toFloat() / dimensions.second.toFloat()
        } else {
            0.707f // Default A4 aspect ratio
        }
    }

    // Dynamic dimensions respecting continuous zoom level
    val pageWidthDp = (baseWidthDp - 16.dp) * scale
    val pageHeightDp = pageWidthDp / pageAspectRatio

    // Lazy load bitmap on background thread when item is composed
    LaunchedEffect(pageIndex, baseWidthPx) {
        isLoading = true
        val bmp = withContext(Dispatchers.IO) {
            // Render at crisp base resolution (1.25x density) to guarantee sharp text and low RAM
            parser.renderPage(
                pageIndex = pageIndex,
                targetWidth = (baseWidthPx * 1.25f).toInt(),
                targetHeight = ((baseWidthPx * 1.25f) / pageAspectRatio).toInt(),
                scaleMultiplier = 1.0f
            )
        }
        bitmap = bmp
        isLoading = false
    }

    Box(
        modifier = modifier
            .width(pageWidthDp)
            .height(pageHeightDp)
            .shadow(4.dp, RoundedCornerShape(2.dp))
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null && !bitmap!!.isRecycled) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "PDF Page ${pageIndex + 1}",
                modifier = Modifier.fillMaxSize()
            )
        } else if (isLoading) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(28.dp)
            )
        }
    }
}
