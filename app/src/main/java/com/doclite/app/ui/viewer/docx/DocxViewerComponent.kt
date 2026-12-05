package com.doclite.app.ui.viewer.docx

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.model.TableCell
import com.doclite.app.model.TableRow
import com.doclite.app.model.WordAlignment
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.model.WordElement
import com.doclite.app.model.WordRun
import com.doclite.app.ui.components.NativeChartComponent
import com.doclite.app.ui.components.ZoomableBox
import kotlinx.coroutines.launch

@Composable
fun DocxViewerComponent(
    document: WordDocumentModel,
    searchQuery: String = "",
    activeMatchIndex: Int = 0,
    onMatchCountChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var isDocxZoomed by remember { mutableStateOf(false) }

    val matchingElementIndices = remember(document, searchQuery) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            document.elements.mapIndexedNotNull { idx, el ->
                val matches = when (el) {
                    is WordElement.Paragraph -> el.fullText.contains(searchQuery, ignoreCase = true)
                    is WordElement.Table -> el.rows.any { row ->
                        row.cells.any { cell -> cell.text.contains(searchQuery, ignoreCase = true) }
                    }
                    is WordElement.FormulaBlock -> el.formulaText.contains(searchQuery, ignoreCase = true)
                    else -> false
                }
                if (matches) idx else null
            }
        }
    }

    LaunchedEffect(matchingElementIndices) {
        onMatchCountChanged(matchingElementIndices.size)
    }

    LaunchedEffect(matchingElementIndices, activeMatchIndex) {
        val targetItemIndex = matchingElementIndices.getOrNull(activeMatchIndex)
        if (targetItemIndex != null) {
            listState.animateScrollToItem(targetItemIndex)
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        ZoomableBox(
            modifier = Modifier.fillMaxSize(),
            minScale = 1.0f,
            maxScale = 3.5f,
            doubleTapScale = 2.0f,
            onScaleChanged = { scale ->
                isDocxZoomed = scale > 1.02f
            },
            onScrollY = { deltaY ->
                coroutineScope.launch {
                    listState.scrollBy(deltaY)
                }
            }
        ) {
            SelectionContainer {
                LazyColumn(
                    state = listState,
                    userScrollEnabled = !isDocxZoomed,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    itemsIndexed(document.elements) { _, element ->
                        when (element) {
                            is WordElement.Paragraph -> {
                                val topPad = element.spacing.spaceBeforePt.coerceIn(0f, 32f).dp
                                val bottomPad = element.spacing.spaceAfterPt.coerceIn(2f, 32f).dp
                                val leftPad = element.spacing.marginLeftPt.coerceIn(0f, 64f).dp
                                WordParagraphItem(
                                    paragraph = element,
                                    searchQuery = searchQuery,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = leftPad, top = topPad, bottom = bottomPad)
                                )
                            }
                            is WordElement.ImageBlock -> {
                                WordImageItem(
                                    image = element,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                            is WordElement.Table -> {
                                WordTableItem(
                                    table = element,
                                    searchQuery = searchQuery,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                            is WordElement.ChartBlock -> {
                                NativeChartComponent(
                                    chart = element.chart,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                            is WordElement.FormulaBlock -> {
                                WordFormulaCard(
                                    formula = element,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                            is WordElement.PageBreak -> {
                                HorizontalDivider(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WordParagraphItem(
    paragraph: WordElement.Paragraph,
    searchQuery: String,
    modifier: Modifier = Modifier
) {
    val annotated = remember(paragraph, searchQuery) {
        buildAnnotatedString {
            if (paragraph.isBullet) {
                val indent = "    ".repeat(paragraph.bulletLevel)
                append("$indent• ")
            }

            for (run in paragraph.runs) {
                val decorations = mutableListOf<TextDecoration>()
                if (run.isUnderline) decorations.add(TextDecoration.Underline)
                if (run.isStrike) decorations.add(TextDecoration.LineThrough)
                val combinedDecoration = if (decorations.isNotEmpty()) TextDecoration.combine(decorations) else TextDecoration.None

                val spanStyle = SpanStyle(
                    fontWeight = if (run.isBold || paragraph.isHeading) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = combinedDecoration,
                    fontSize = when {
                        paragraph.isHeading && paragraph.headingLevel == 1 -> 22.sp
                        paragraph.isHeading && paragraph.headingLevel == 2 -> 18.sp
                        paragraph.isHeading -> 16.sp
                        run.fontSizeSp != null -> run.fontSizeSp.sp
                        else -> 15.sp
                    },
                    color = parseColor(run.colorHex) ?: Color.Unspecified
                )

                withStyle(spanStyle) {
                    append(run.text)
                }
            }

            // Apply search highlighting
            if (searchQuery.isNotBlank()) {
                val rawText = this.toAnnotatedString().text
                var startIndex = 0
                while (startIndex < rawText.length) {
                    val matchIndex = rawText.indexOf(searchQuery, startIndex, ignoreCase = true)
                    if (matchIndex == -1) break
                    addStyle(
                        style = SpanStyle(
                            background = Color(0xFFFDE047),
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        ),
                        start = matchIndex,
                        end = matchIndex + searchQuery.length
                    )
                    startIndex = matchIndex + searchQuery.length
                }
            }
        }
    }

    val textAlign = when (paragraph.alignment) {
        WordAlignment.CENTER -> TextAlign.Center
        WordAlignment.RIGHT -> TextAlign.End
        WordAlignment.JUSTIFY -> TextAlign.Justify
        WordAlignment.LEFT -> TextAlign.Start
    }

    val baseSize = when {
        paragraph.isHeading && paragraph.headingLevel == 1 -> 22f
        paragraph.isHeading && paragraph.headingLevel == 2 -> 18f
        paragraph.isHeading -> 16f
        else -> paragraph.runs.firstOrNull()?.fontSizeSp ?: 15f
    }

    Text(
        text = annotated,
        textAlign = textAlign,
        modifier = modifier,
        lineHeight = (baseSize * paragraph.spacing.lineSpacingMultiplier.coerceIn(1.1f, 2.0f)).sp
    )
}

@Composable
private fun WordImageItem(
    image: WordElement.ImageBlock,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(image.imageFile.absolutePath) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(image.imageFile.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / (sample * 2) >= 1024) sample *= 2
            BitmapFactory.decodeFile(
                image.imageFile.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
            )
        } catch (_: Throwable) {
            null
        }
    }
    if (bitmap != null) {
        val align = when (image.alignment) {
            WordAlignment.LEFT -> Alignment.CenterStart
            WordAlignment.RIGHT -> Alignment.CenterEnd
            else -> Alignment.Center
        }
        Box(modifier = modifier, contentAlignment = align) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = image.descr,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .clip(RoundedCornerShape(6.dp))
            )
        }
    }
}

@Composable
private fun WordTableItem(
    table: WordElement.Table,
    searchQuery: String = "",
    modifier: Modifier = Modifier
) {
    val horizontalScrollState = rememberScrollState()
    val colCount = table.rows.maxOfOrNull { it.cells.size }?.coerceAtLeast(1) ?: 1
    val colWidth = when {
        colCount <= 2 -> 175.dp
        colCount <= 3 -> 145.dp
        colCount <= 4 -> 125.dp
        else -> 110.dp
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.horizontalScroll(horizontalScrollState)) {
            Column {
                table.rows.forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier
                            .background(
                                when {
                                    row.isHeader -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    rowIndex % 2 == 1 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                    else -> Color.Transparent
                                }
                            )
                    ) {
                        row.cells.forEach { cell ->
                            val customBg = parseColor(cell.backgroundHex)
                            Box(
                                modifier = Modifier
                                    .width(colWidth)
                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    .then(if (customBg != null) Modifier.background(customBg.copy(alpha = 0.25f)) else Modifier)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                val cellAnnotated = remember(cell.text, searchQuery) {
                                    buildAnnotatedString {
                                        append(cell.text)
                                        if (searchQuery.isNotBlank()) {
                                            var startIndex = 0
                                            while (startIndex < cell.text.length) {
                                                val matchIndex = cell.text.indexOf(searchQuery, startIndex, ignoreCase = true)
                                                if (matchIndex == -1) break
                                                addStyle(
                                                    style = SpanStyle(
                                                        background = Color(0xFFFDE047),
                                                        color = Color.Black,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    start = matchIndex,
                                                    end = matchIndex + searchQuery.length
                                                )
                                                startIndex = matchIndex + searchQuery.length
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = cellAnnotated,
                                    fontSize = 13.sp,
                                    fontWeight = if (row.isHeader || cell.isBold) FontWeight.Bold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return try {
        val clean = hex.removePrefix("#")
        val colorInt = clean.toLong(16)
        if (clean.length == 6) {
            Color((0xFF000000 or colorInt).toInt())
        } else {
            Color(colorInt.toInt())
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun WordFormulaCard(
    formula: WordElement.FormulaBlock,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "FORMULA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                Text(
                    text = formula.formulaText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 24.sp
                )
            }
        }
    }
}

