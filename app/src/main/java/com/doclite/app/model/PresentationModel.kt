package com.doclite.app.model

import java.io.File

data class PresentationModel(
    val title: String,
    val slides: List<SlideModel>,
    val slideWidthPt: Float = 960f,
    val slideHeightPt: Float = 540f
) {
    val totalSlides: Int get() = slides.size
    val aspectRatio: Float get() = if (slideHeightPt > 0f) (slideWidthPt / slideHeightPt).coerceIn(0.5f, 3.0f) else 16f / 9f
}

data class SlideBounds(
    val xFraction: Float,
    val yFraction: Float,
    val wFraction: Float,
    val hFraction: Float
)

data class TextSpacing(
    val spaceBeforePt: Float = 0f,
    val spaceAfterPt: Float = 0f,
    val lineSpacingMultiplier: Float = 1.15f,
    val marginLeftPt: Float = 0f,
    val indentPt: Float = 0f
)

enum class PptAlignment {
    LEFT, CENTER, RIGHT, JUSTIFY
}

enum class PptVerticalAlignment {
    TOP, MIDDLE, BOTTOM
}

data class SlideModel(
    val slideNumber: Int,
    val title: String?,
    val items: List<SlideItem>,
    val notes: String? = null,
    val backgroundColorHex: String? = null,
    val backgroundImageFile: File? = null,
    val backgroundGradientColors: List<String> = emptyList()
)

data class TextRun(
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrike: Boolean = false,
    val colorHex: String? = null,
    val fontSizeSp: Float? = null
)

sealed interface SlideItem {
    data class TextBlock(
        val runs: List<TextRun>,
        val fullText: String,
        val isTitle: Boolean = false,
        val isBullet: Boolean = false,
        val bulletChar: String? = null,
        val level: Int = 0,
        val alignment: PptAlignment = PptAlignment.LEFT,
        val spacing: TextSpacing = TextSpacing()
    ) : SlideItem {
        constructor(
            text: String,
            isTitle: Boolean = false,
            isBullet: Boolean = false,
            level: Int = 0,
            alignment: PptAlignment = PptAlignment.LEFT
        ) : this(
            runs = listOf(TextRun(text)),
            fullText = text,
            isTitle = isTitle,
            isBullet = isBullet,
            bulletChar = null,
            level = level,
            alignment = alignment
        )

        val text: String get() = fullText
    }

    data class ShapeBlock(
        val paragraphs: List<TextBlock>,
        val bounds: SlideBounds? = null,
        val fillColorHex: String? = null,
        val borderColorHex: String? = null,
        val verticalAlignment: PptVerticalAlignment = PptVerticalAlignment.TOP,
        val insetLeftPt: Float = 7.2f,
        val insetTopPt: Float = 3.6f,
        val insetRightPt: Float = 7.2f,
        val insetBottomPt: Float = 3.6f,
        val isTitle: Boolean = false
    ) : SlideItem

    data class ImageBlock(
        val imageFile: File,
        val descr: String? = null,
        val bounds: SlideBounds? = null
    ) : SlideItem

    data class TableBlock(
        val rows: List<SlideTableRow>,
        val bounds: SlideBounds? = null
    ) : SlideItem

    data class ChartBlock(
        val chart: ChartModel,
        val bounds: SlideBounds? = null
    ) : SlideItem

    data class FormulaBlock(
        val rawLatex: String,
        val formulaText: String,
        val bounds: SlideBounds? = null
    ) : SlideItem
}

data class SlideTableRow(
    val cells: List<SlideTableCell>,
    val isHeader: Boolean = false
)

data class SlideTableCell(
    val text: String,
    val runs: List<TextRun> = emptyList(),
    val isBold: Boolean = false,
    val alignment: PptAlignment = PptAlignment.LEFT
)
