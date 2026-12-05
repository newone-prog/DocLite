package com.doclite.app.parser

import com.doclite.app.model.ChartDataSeries
import com.doclite.app.model.ChartModel
import com.doclite.app.model.ChartType
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

/**
 * Universal Office OpenXML Chart Parser.
 * Parses drawing charts across Word (docx), PowerPoint (pptx), and Excel (xlsx).
 * Extracts Chart Type, Titles, Series Names, Categories, and Data Points.
 */
object OpenXmlChartParser {

    fun parse(stream: InputStream): ChartModel? {
        return try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(stream, "UTF-8")

            var chartTitle = "Chart"
            var chartType = ChartType.COLUMN
            val seriesList = mutableListOf<ChartDataSeries>()

            var insideTitle = false
            var insideTx = false
            var insideCat = false
            var insideVal = false
            var insideSer = false

            var currentSeriesName = "Series"
            var currentCategories = mutableListOf<String>()
            var currentValues = mutableListOf<Float>()
            var currentValueText = StringBuilder()

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name
                        when (name) {
                            "title" -> insideTitle = true
                            "barChart" -> chartType = ChartType.COLUMN
                            "barDir" -> {
                                val dirVal = parser.getAttributeValue(null, "val")
                                if (dirVal == "bar") chartType = ChartType.BAR
                            }
                            "lineChart" -> chartType = ChartType.LINE
                            "pieChart", "doughnutChart" -> chartType = ChartType.PIE
                            "areaChart" -> chartType = ChartType.AREA
                            "ser" -> {
                                insideSer = true
                                currentSeriesName = "Series ${seriesList.size + 1}"
                                currentCategories = mutableListOf()
                                currentValues = mutableListOf()
                            }
                            "tx" -> if (insideSer) insideTx = true
                            "cat" -> if (insideSer) insideCat = true
                            "val" -> if (insideSer) insideVal = true
                            "v", "t" -> {
                                currentValueText.setLength(0)
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        currentValueText.append(parser.text)
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name
                        val text = currentValueText.toString().trim()
                        when (name) {
                            "title" -> insideTitle = false
                            "tx" -> if (insideSer) insideTx = false
                            "cat" -> if (insideSer) insideCat = false
                            "val" -> if (insideSer) insideVal = false
                            "v", "t" -> {
                                if (insideTitle && text.isNotEmpty()) {
                                    chartTitle = text
                                } else if (insideSer) {
                                    if (insideTx && text.isNotEmpty()) {
                                        currentSeriesName = text
                                    } else if (insideCat && text.isNotEmpty()) {
                                        currentCategories.add(text)
                                    } else if (insideVal && text.isNotEmpty()) {
                                        text.toFloatOrNull()?.let { currentValues.add(it) }
                                    }
                                }
                            }
                            "ser" -> {
                                insideSer = false
                                if (currentValues.isNotEmpty()) {
                                    seriesList.add(
                                        ChartDataSeries(
                                            name = currentSeriesName,
                                            categories = currentCategories.toList(),
                                            values = currentValues.toList()
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                eventType = parser.next()
            }

            if (seriesList.isNotEmpty()) {
                ChartModel(
                    title = chartTitle,
                    type = chartType,
                    series = seriesList
                )
            } else null
        } catch (_: Exception) {
            null
        }
    }
}

