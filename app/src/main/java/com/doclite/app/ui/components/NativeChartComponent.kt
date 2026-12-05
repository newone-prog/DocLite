package com.doclite.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.model.ChartModel
import com.doclite.app.model.ChartType

private val ChartPalette = listOf(
    Color(0xFF38BDF8), // Sky Blue
    Color(0xFF10B981), // Emerald Green
    Color(0xFFF59E0B), // Amber
    Color(0xFF6366F1), // Indigo
    Color(0xFFEC4899), // Pink
    Color(0xFF8B5CF6), // Purple
    Color(0xFF14B8A6), // Teal
    Color(0xFFF97316)  // Orange
)

/**
 * Universal Native Jetpack Compose Chart Component.
 * Supports Column, Bar, Line, Area, and Pie charts with pure Compose Canvas.
 * Zero external library dependencies, ultra-lightweight memory profile.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NativeChartComponent(
    chart: ChartModel,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Chart Title & Type Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = chart.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFF1F5F9))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = chart.type.name,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF475569)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Chart Canvas Rendering
            when (chart.type) {
                ChartType.PIE -> {
                    PieChartCanvas(chart = chart)
                }
                ChartType.LINE, ChartType.AREA -> {
                    LineChartCanvas(chart = chart, isArea = chart.type == ChartType.AREA)
                }
                else -> {
                    ColumnChartCanvas(chart = chart)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legend
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val primarySeries = chart.series.firstOrNull()
                if (chart.type == ChartType.PIE && primarySeries != null) {
                    primarySeries.categories.forEachIndexed { idx, cat ->
                        LegendItem(
                            label = cat,
                            color = ChartPalette[idx % ChartPalette.size]
                        )
                    }
                } else {
                    chart.series.forEachIndexed { idx, s ->
                        LegendItem(
                            label = s.name,
                            color = ChartPalette[idx % ChartPalette.size]
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnChartCanvas(chart: ChartModel) {
    val series = chart.series
    val primarySeries = series.firstOrNull() ?: return
    val categories = primarySeries.categories
    val count = categories.size.coerceAtLeast(primarySeries.values.size)
    if (count == 0) return

    val maxVal = chart.maxVal
    val minVal = chart.minVal.coerceAtLeast(0f)
    val range = (maxVal - minVal).coerceAtLeast(1f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val width = size.width
                val height = size.height
                val bottomAxisY = height - 10f
                val topPadding = 20f
                val plotHeight = bottomAxisY - topPadding

                // Grid lines (3 horizontal levels)
                for (i in 0..3) {
                    val y = topPadding + (plotHeight * (i / 3f))
                    drawLine(
                        color = Color(0xFFE2E8F0),
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1f
                    )
                }

                // Render group bars
                val groupWidth = width / count
                val barCount = series.size
                val barWidth = (groupWidth * 0.7f / barCount).coerceIn(12f, 36f)

                for (cIdx in 0 until count) {
                    val groupCenterX = (cIdx * groupWidth) + (groupWidth / 2f)
                    val startX = groupCenterX - ((barCount * barWidth) / 2f)

                    for (sIdx in series.indices) {
                        val s = series[sIdx]
                        val v = s.values.getOrNull(cIdx) ?: 0f
                        val normalized = ((v - minVal) / range).coerceIn(0f, 1f)
                        val barHeight = plotHeight * normalized
                        val barX = startX + (sIdx * barWidth)
                        val barY = bottomAxisY - barHeight

                        val color = ChartPalette[sIdx % ChartPalette.size]
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(color, color.copy(alpha = 0.75f)),
                                startY = barY,
                                endY = bottomAxisY
                            ),
                            topLeft = Offset(barX, barY),
                            size = Size(barWidth - 2f, barHeight),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // X-Axis Category Labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (cIdx in 0 until count) {
                val cat = categories.getOrNull(cIdx) ?: "${cIdx + 1}"
                Text(
                    text = cat,
                    fontSize = 11.sp,
                    color = Color(0xFF64748B),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LineChartCanvas(chart: ChartModel, isArea: Boolean) {
    val series = chart.series
    val primary = series.firstOrNull() ?: return
    val count = primary.values.size
    if (count <= 1) return

    val maxVal = chart.maxVal
    val minVal = chart.minVal
    val range = (maxVal - minVal).coerceAtLeast(1f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val width = size.width
                val height = size.height
                val bottomAxisY = height - 10f
                val topPadding = 20f
                val plotHeight = bottomAxisY - topPadding

                // Grid lines
                for (i in 0..3) {
                    val y = topPadding + (plotHeight * (i / 3f))
                    drawLine(
                        color = Color(0xFFE2E8F0),
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1f
                    )
                }

                series.forEachIndexed { sIdx, s ->
                    val color = ChartPalette[sIdx % ChartPalette.size]
                    val stepX = width / (count - 1).coerceAtLeast(1)

                    val linePath = Path()
                    val areaPath = Path()

                    val points = mutableListOf<Offset>()

                    for (i in 0 until count) {
                        val v = s.values.getOrNull(i) ?: 0f
                        val normalized = ((v - minVal) / range).coerceIn(0f, 1f)
                        val x = i * stepX
                        val y = bottomAxisY - (plotHeight * normalized)
                        val pt = Offset(x, y)
                        points.add(pt)

                        if (i == 0) {
                            linePath.moveTo(pt.x, pt.y)
                            areaPath.moveTo(pt.x, bottomAxisY)
                            areaPath.lineTo(pt.x, pt.y)
                        } else {
                            linePath.lineTo(pt.x, pt.y)
                            areaPath.lineTo(pt.x, pt.y)
                        }
                    }

                    if (isArea) {
                        areaPath.lineTo(points.last().x, bottomAxisY)
                        areaPath.close()
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.05f)),
                                startY = topPadding,
                                endY = bottomAxisY
                            )
                        )
                    }

                    // Draw line
                    drawPath(
                        path = linePath,
                        color = color,
                        style = Stroke(width = 3.5f)
                    )

                    // Draw points
                    points.forEach { pt ->
                        drawCircle(
                            color = Color.White,
                            radius = 4.5f,
                            center = pt
                        )
                        drawCircle(
                            color = color,
                            radius = 3f,
                            center = pt
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // X-Axis Labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val categories = primary.categories
            for (i in 0 until count) {
                val cat = categories.getOrNull(i) ?: "${i + 1}"
                Text(
                    text = cat,
                    fontSize = 11.sp,
                    color = Color(0xFF64748B),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PieChartCanvas(chart: ChartModel) {
    val series = chart.series.firstOrNull() ?: return
    val values = series.values
    val total = values.sum().coerceAtLeast(1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(160.dp)) {
            var currentAngle = -90f
            values.forEachIndexed { idx, v ->
                val sweep = (v / total) * 360f
                val color = ChartPalette[idx % ChartPalette.size]

                drawArc(
                    color = color,
                    startAngle = currentAngle,
                    sweepAngle = sweep,
                    useCenter = true,
                    size = size
                )
                currentAngle += sweep
            }

            // Donut center hole
            drawCircle(
                color = Color.White,
                radius = size.minDimension * 0.28f,
                center = center
            )
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = Color(0xFF334155),
            fontWeight = FontWeight.Medium
        )
    }
}

