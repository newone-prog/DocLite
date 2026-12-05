package com.doclite.app.model

enum class ChartType {
    BAR, COLUMN, LINE, PIE, AREA
}

data class ChartDataSeries(
    val name: String,
    val categories: List<String>,
    val values: List<Float>
)

data class ChartModel(
    val title: String,
    val type: ChartType = ChartType.COLUMN,
    val series: List<ChartDataSeries>
) {
    val totalDataPoints: Int get() = series.sumOf { it.values.size }
    val maxVal: Float get() = series.flatMap { it.values }.maxOrNull()?.coerceAtLeast(1f) ?: 1f
    val minVal: Float get() = series.flatMap { it.values }.minOrNull()?.coerceAtMost(0f) ?: 0f
}

