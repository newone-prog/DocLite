package com.doclite.app.model

import java.io.File

data class WordDocumentModel(
    val title: String,
    val elements: List<WordElement>,
    val wordCount: Int = 0
)

enum class WordAlignment {
    LEFT, CENTER, RIGHT, JUSTIFY
}

data class WordSpacing(
    val spaceBeforePt: Float = 0f,
    val spaceAfterPt: Float = 6f,
    val lineSpacingMultiplier: Float = 1.15f,
    val marginLeftPt: Float = 0f,
    val firstLineIndentPt: Float = 0f
)

sealed interface WordElement {
    data class Paragraph(
        val runs: List<WordRun>,
        val isHeading: Boolean = false,
        val headingLevel: Int = 1,
        val isBullet: Boolean = false,
        val bulletLevel: Int = 0,
        val alignment: WordAlignment = WordAlignment.LEFT,
        val spacing: WordSpacing = WordSpacing()
    ) : WordElement {
        val fullText: String get() = runs.joinToString("") { it.text }
    }

    data class ImageBlock(
        val imageFile: File,
        val descr: String? = null,
        val widthPt: Float? = null,
        val heightPt: Float? = null,
        val alignment: WordAlignment = WordAlignment.CENTER
    ) : WordElement

    data class Table(
        val rows: List<TableRow>
    ) : WordElement

    data class ChartBlock(
        val chart: ChartModel
    ) : WordElement

    data class FormulaBlock(
        val rawLatex: String,
        val formulaText: String
    ) : WordElement

    data object PageBreak : WordElement
}

data class WordRun(
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrike: Boolean = false,
    val colorHex: String? = null,
    val fontSizeSp: Float? = null
)

data class TableRow(
    val cells: List<TableCell>,
    val isHeader: Boolean = false
)

data class TableCell(
    val text: String,
    val isBold: Boolean = false,
    val backgroundHex: String? = null,
    val alignment: WordAlignment = WordAlignment.LEFT
)
