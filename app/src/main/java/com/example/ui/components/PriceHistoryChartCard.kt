package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DealVerdict
import com.example.data.PriceHistoryHelper
import com.example.data.PriceTimeframe
import com.example.model.Laptop
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import kotlin.math.roundToInt

@Composable
fun PriceHistoryChartCard(
    laptop: Laptop,
    referenceUtcMillis: Long,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalLaptopScoutColors.current
    var selectedTimeframe by remember { mutableStateOf(PriceTimeframe.THREE_MONTHS) }
    val summary = remember(laptop.id, laptop.lowestPriceOverall, selectedTimeframe, referenceUtcMillis) {
        PriceHistoryHelper.buildPriceHistory(
            laptop = laptop,
            timeframe = selectedTimeframe,
            referenceUtcMillis = referenceUtcMillis
        )
    }

    var selectedPointIndex by remember(summary) {
        mutableIntStateOf((summary.points.size - 1).coerceAtLeast(0))
    }

    val activePoint = summary.points.getOrNull(selectedPointIndex) ?: summary.points.lastOrNull()

    val (verdictContainer, verdictContent, verdictIcon) = when (summary.verdict) {
        DealVerdict.GREAT_DEAL -> Triple(
            semanticColors.trustedContainer,
            semanticColors.onTrustedContainer,
            Icons.Filled.Verified
        )
        DealVerdict.FAIR_PRICE -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.AutoMirrored.Filled.TrendingDown
        )
        DealVerdict.WAIT_FOR_SALE -> Triple(
            semanticColors.cautionContainer,
            semanticColors.onCautionContainer,
            Icons.Filled.Schedule
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("price_history_chart_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "INR Price History",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap or drag chart points to inspect price",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                StatusPill(
                    text = summary.verdict.label,
                    icon = verdictIcon,
                    containerColor = verdictContainer,
                    contentColor = verdictContent,
                    modifier = Modifier.testTag("price_verdict_badge")
                )
            }

            // 30D / 3M / 6M Toggle Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PriceTimeframe.entries.forEach { timeframe ->
                    val isSelected = selectedTimeframe == timeframe
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedTimeframe = timeframe },
                        label = {
                            Text(
                                text = timeframe.label,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("price_timeframe_${timeframe.label.lowercase()}")
                    )
                }
            }

            // Lowest / Average / Current Price Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PriceStatPill(
                    label = "Lowest",
                    priceInr = summary.lowestPriceInr,
                    highlightColor = semanticColors.trustedGreen,
                    modifier = Modifier.weight(1f)
                )
                PriceStatPill(
                    label = "Average",
                    priceInr = summary.averagePriceInr,
                    highlightColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                PriceStatPill(
                    label = "Current",
                    priceInr = summary.currentPriceInr,
                    highlightColor = when (summary.verdict) {
                        DealVerdict.GREAT_DEAL -> semanticColors.trustedGreen
                        DealVerdict.FAIR_PRICE -> MaterialTheme.colorScheme.primary
                        DealVerdict.WAIT_FOR_SALE -> semanticColors.cautionAmber
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Interactive Inspected Point Callout
            if (activePoint != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Point: ${activePoint.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatInr(activePoint.priceInr),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Interactive Canvas Line Chart
            val lineColor = MaterialTheme.colorScheme.primary
            val fillTopColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
            val fillBottomColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.02f)
            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            val avgLineColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
            val dotCenterColor = MaterialTheme.colorScheme.surface

            val points = summary.points
            if (points.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .testTag("price_history_canvas")
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                selectedPointIndex = idx
                            }
                        }
                        .pointerInput(points) {
                            detectHorizontalDragGestures { change, _ ->
                                val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                selectedPointIndex = idx
                            }
                        }
                ) {
                    val horizontalPad = 14.dp.toPx()
                    val verticalPad = 16.dp.toPx()
                    val chartW = (size.width - horizontalPad * 2).coerceAtLeast(1f)
                    val chartH = (size.height - verticalPad * 2).coerceAtLeast(1f)

                    val minP = (summary.lowestPriceInr * 0.985).toFloat()
                    val maxP = (summary.highestPriceInr * 1.015).toFloat().coerceAtLeast(minP + 500f)
                    val rangeP = (maxP - minP).coerceAtLeast(1f)

                    fun pointOffset(index: Int, price: Int): Offset {
                        val x = horizontalPad + (index.toFloat() / (points.size - 1).toFloat()) * chartW
                        val yRatio = (price - minP) / rangeP
                        val y = verticalPad + chartH - (yRatio * chartH)
                        return Offset(x, y)
                    }

                    // Horizontal dashed reference grid
                    for (step in 0..3) {
                        val gy = verticalPad + (chartH / 3f) * step
                        drawLine(
                            color = gridColor,
                            start = Offset(horizontalPad, gy),
                            end = Offset(size.width - horizontalPad, gy),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Average dashed baseline
                    val avgYRatio = ((summary.averagePriceInr - minP) / rangeP).coerceIn(0f, 1f)
                    val avgY = verticalPad + chartH - (avgYRatio * chartH)
                    drawLine(
                        color = avgLineColor,
                        start = Offset(horizontalPad, avgY),
                        end = Offset(size.width - horizontalPad, avgY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    val offsets = points.mapIndexed { idx, pt -> pointOffset(idx, pt.priceInr) }
                    val linePath = Path().apply {
                        offsets.forEachIndexed { idx, pos ->
                            if (idx == 0) moveTo(pos.x, pos.y) else lineTo(pos.x, pos.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(offsets.last().x, verticalPad + chartH)
                        lineTo(offsets.first().x, verticalPad + chartH)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(fillTopColor, fillBottomColor),
                            startY = verticalPad,
                            endY = verticalPad + chartH
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Point dots
                    offsets.forEachIndexed { idx, pos ->
                        val isSelected = idx == selectedPointIndex
                        if (isSelected) {
                            drawLine(
                                color = lineColor.copy(alpha = 0.45f),
                                start = Offset(pos.x, verticalPad),
                                end = Offset(pos.x, verticalPad + chartH),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                            drawCircle(
                                color = lineColor.copy(alpha = 0.22f),
                                radius = 10.dp.toPx(),
                                center = pos
                            )
                        }
                        drawCircle(
                            color = lineColor,
                            radius = if (isSelected) 5.5.dp.toPx() else 3.dp.toPx(),
                            center = pos
                        )
                        if (isSelected) {
                            drawCircle(
                                color = dotCenterColor,
                                radius = 2.5.dp.toPx(),
                                center = pos
                            )
                        }
                    }
                }

                // Start / Mid / End X-axis labels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = points.first().label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Avg ${formatInr(summary.averagePriceInr)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = points.last().label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = summary.verdict.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PriceStatPill(
    label: String,
    priceInr: Int,
    highlightColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatInr(priceInr),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
                color = highlightColor
            )
        }
    }
}
