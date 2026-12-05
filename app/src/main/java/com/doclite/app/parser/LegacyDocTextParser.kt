package com.doclite.app.parser

import com.doclite.app.model.WordDocumentModel
import com.doclite.app.model.WordElement
import com.doclite.app.model.WordRun
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

/**
 * Text extractor for plain text files (.txt) and fallback stream reader for legacy formats.
 */
object LegacyDocTextParser {

    fun parsePlainText(inputStream: InputStream, title: String = "Text Document"): WordDocumentModel {
        val elements = mutableListOf<WordElement>()
        var wordCount = 0

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).useLines { lines ->
            for (line in lines) {
                val words = line.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                wordCount += words.size

                elements.add(
                    WordElement.Paragraph(
                        runs = listOf(WordRun(text = FormulaFormatter.formatInlineMath(line))),
                        isHeading = false
                    )
                )
            }
        }

        val tableProcessed = DocxStreamingParser.detectAndConvertTextTables(elements)
        val processedElements = DocxStreamingParser.detectAndConvertFormulas(tableProcessed)

        return WordDocumentModel(
            title = title,
            elements = processedElements,
            wordCount = wordCount
        )
    }
}

