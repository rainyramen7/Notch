package com.notch.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import com.notch.app.data.model.UnitSystem
import com.notch.app.domain.GrowthMetric
import com.notch.app.domain.GrowthPercentileCalculator
import com.notch.app.domain.UnitFormatter
import com.notch.app.ui.theme.NotchTheme
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

enum class ChartMetricTab(val label: String) {
    HEIGHT("Height"),
    WEIGHT("Weight"),
    INSEAM("Inseam")
}

private data class ChartPoint(
    val ageMonths: Double,
    val displayValue: Double,
    val dateIso: String,
    val percentileText: String?
)

@Composable
fun GrowthChartCard(
    child: ChildEntity,
    entries: List<EntryEntity>,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(ChartMetricTab.HEIGHT) }
    val colors = NotchTheme.colors
    val birthDate = remember(child.birthDateIso) {
        runCatching { LocalDate.parse(child.birthDateIso) }.getOrNull() ?: LocalDate.now()
    }

    val points = remember(entries, selectedTab, unitSystem, birthDate, child.sex) {
        entries
            .filter { it.deletedAtEpochMs == null }
            .sortedBy { it.dateIso }
            .mapNotNull { entry ->
                val date = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull() ?: return@mapNotNull null
                val ageMonths = GrowthPercentileCalculator.ageInMonths(birthDate, date).coerceAtLeast(0.0)
                when (selectedTab) {
                    ChartMetricTab.HEIGHT -> entry.heightIn?.let { h ->
                        val pct = GrowthPercentileCalculator.calculateHeightPercentile(h, birthDate, date, child.biologicalSex)
                        ChartPoint(
                            ageMonths = ageMonths,
                            displayValue = UnitFormatter.toDisplayLength(h, unitSystem),
                            dateIso = entry.dateIso,
                            percentileText = pct?.formatted()
                        )
                    }
                    ChartMetricTab.WEIGHT -> entry.weightLb?.let { w ->
                        val pct = GrowthPercentileCalculator.calculateWeightPercentile(w, birthDate, date, child.biologicalSex)
                        ChartPoint(
                            ageMonths = ageMonths,
                            displayValue = UnitFormatter.toDisplayWeight(w, unitSystem),
                            dateIso = entry.dateIso,
                            percentileText = pct?.formatted()
                        )
                    }
                    ChartMetricTab.INSEAM -> entry.inseamIn?.let { ins ->
                        ChartPoint(
                            ageMonths = ageMonths,
                            displayValue = UnitFormatter.toDisplayLength(ins, unitSystem),
                            dateIso = entry.dateIso,
                            percentileText = null
                        )
                    }
                }
            }
    }

    val unitLabel = when (selectedTab) {
        ChartMetricTab.HEIGHT, ChartMetricTab.INSEAM -> UnitFormatter.lengthUnitLabel(unitSystem)
        ChartMetricTab.WEIGHT -> UnitFormatter.weightUnitLabel(unitSystem)
    }

    EditorialCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionEyebrow("Growth curve")
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.parchment)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ChartMetricTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) colors.card else Color.Transparent)
                            .clickable { selectedTab = tab }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) colors.ink else colors.sepia
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val latest = points.lastOrNull()
        if (latest == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.parchment.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Log ${selectedTab.label.lowercase()} to plot ${child.name}'s curve",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.sepia
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${UnitFormatter.formatNumber(latest.displayValue)} $unitLabel",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink
                )
                latest.percentileText?.let { pct ->
                    InfoPill(
                        text = pct,
                        containerColor = colors.terracottaSoft,
                        contentColor = colors.terracotta
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = UnitFormatter.formatCompactDate(latest.dateIso),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.sepia
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val growthMetric = when (selectedTab) {
                ChartMetricTab.HEIGHT -> GrowthMetric.HEIGHT
                ChartMetricTab.WEIGHT -> GrowthMetric.WEIGHT
                ChartMetricTab.INSEAM -> null
            }

            // Compute X range (age in months)
            val minAgeRaw = points.first().ageMonths
            val maxAgeRaw = points.last().ageMonths
            val ageSpan = max(maxAgeRaw - minAgeRaw, 3.0)
            val xMin = (minAgeRaw - ageSpan * 0.1).coerceAtLeast(0.0)
            val xMax = (maxAgeRaw + ageSpan * 0.15).coerceAtMost(216.0).coerceAtLeast(xMin + 3.0)

            // Build WHO/CDC reference curves (P10, P50, P90) when Height or Weight is active
            val refCurves = remember(growthMetric, xMin, xMax, child.sex, unitSystem) {
                if (growthMetric == null) {
                    emptyList()
                } else {
                    val steps = 16
                    val zLevels = listOf(-1.2816 to "P10", 0.0 to "P50", 1.2816 to "P90")
                    zLevels.map { (z, label) ->
                        val curvePts = (0..steps).mapNotNull { i ->
                            val age = xMin + (xMax - xMin) * (i.toDouble() / steps)
                            val imperialVal = GrowthPercentileCalculator.referenceImperialValueAtZ(
                                ageMonths = age,
                                sex = child.biologicalSex,
                                metric = growthMetric,
                                zScore = z
                            ) ?: return@mapNotNull null
                            val displayVal = when (growthMetric) {
                                GrowthMetric.HEIGHT -> UnitFormatter.toDisplayLength(imperialVal, unitSystem)
                                GrowthMetric.WEIGHT -> UnitFormatter.toDisplayWeight(imperialVal, unitSystem)
                            }
                            age to displayVal
                        }
                        label to curvePts
                    }
                }
            }

            val allY = buildList {
                addAll(points.map { it.displayValue })
                refCurves.forEach { (_, pts) -> addAll(pts.map { it.second }) }
            }
            val rawMinY = allY.minOrNull() ?: 0.0
            val rawMaxY = allY.maxOrNull() ?: 10.0
            val yPadding = max((rawMaxY - rawMinY) * 0.14, 1.0)
            val yMin = (rawMinY - yPadding).coerceAtLeast(0.0)
            val yMax = rawMaxY + yPadding

            val terracotta = colors.terracotta
            val cardColor = colors.card
            val hairline = colors.hairline
            val bandColor = colors.chartBand
            val sepiaArgb = colors.sepia.toArgb()
            val bandLabelArgb = colors.sepia.copy(alpha = 0.72f).toArgb()

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(205.dp)
            ) {
                val leftPad = 42.dp.toPx()
                val rightPad = 30.dp.toPx()
                val topPad = 12.dp.toPx()
                val bottomPad = 26.dp.toPx()

                val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                fun xFor(age: Double): Float {
                    val frac = ((age - xMin) / (xMax - xMin)).toFloat().coerceIn(0f, 1f)
                    return leftPad + frac * plotWidth
                }

                fun yFor(v: Double): Float {
                    val frac = ((v - yMin) / (yMax - yMin)).toFloat().coerceIn(0f, 1f)
                    return topPad + plotHeight * (1f - frac)
                }

                val axisTextPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = sepiaArgb
                    textSize = 10.sp.toPx()
                }
                val bandTextPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = bandLabelArgb
                    textSize = 9.sp.toPx()
                }

                // Horizontal grid lines + doorframe ticks on left Y-axis
                val gridLines = 4
                for (i in 0..gridLines) {
                    val frac = i.toFloat() / gridLines
                    val yVal = yMin + (yMax - yMin) * frac
                    val yPos = yFor(yVal)

                    drawLine(
                        color = hairline,
                        start = Offset(leftPad, yPos),
                        end = Offset(leftPad + plotWidth, yPos),
                        strokeWidth = 1.dp.toPx()
                    )
                    // Doorframe major notch on left axis
                    drawLine(
                        color = bandColor,
                        start = Offset(leftPad - 5.dp.toPx(), yPos),
                        end = Offset(leftPad, yPos),
                        strokeWidth = 1.3.dp.toPx()
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        UnitFormatter.formatNumber(yVal),
                        2.dp.toPx(),
                        yPos + 3.5.dp.toPx(),
                        axisTextPaint
                    )
                }

                // Vertical doorframe axis line
                drawLine(
                    color = bandColor.copy(alpha = 0.65f),
                    start = Offset(leftPad, topPad),
                    end = Offset(leftPad, topPad + plotHeight),
                    strokeWidth = 1.2.dp.toPx()
                )

                // Dashed WHO/CDC reference percentile curves
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                refCurves.forEach { (label, curvePts) ->
                    if (curvePts.size >= 2) {
                        val refPath = Path()
                        curvePts.forEachIndexed { idx, (age, value) ->
                            val px = xFor(age)
                            val py = yFor(value)
                            if (idx == 0) refPath.moveTo(px, py) else refPath.lineTo(px, py)
                        }
                        drawPath(
                            path = refPath,
                            color = if (label == "P50") bandColor.copy(alpha = 0.72f) else bandColor.copy(alpha = 0.42f),
                            style = Stroke(
                                width = if (label == "P50") 1.4.dp.toPx() else 1.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        )
                        val endPt = curvePts.last()
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            leftPad + plotWidth + 5.dp.toPx(),
                            yFor(endPt.second) + 3.dp.toPx(),
                            bandTextPaint
                        )
                    }
                }

                // Child's actual measurements line + warm gradient fill
                val plotted = points.map { Offset(xFor(it.ageMonths), yFor(it.displayValue)) }
                if (plotted.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(plotted.first().x, plotted.first().y)
                        for (i in 1 until plotted.size) {
                            lineTo(plotted[i].x, plotted[i].y)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(plotted.last().x, topPad + plotHeight)
                        lineTo(plotted.first().x, topPad + plotHeight)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(terracotta.copy(alpha = 0.18f), terracotta.copy(alpha = 0.0f)),
                            startY = topPad,
                            endY = topPad + plotHeight
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = terracotta,
                        style = Stroke(
                            width = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // Data points
                plotted.forEach { pt ->
                    drawCircle(
                        color = cardColor,
                        radius = 5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = terracotta,
                        radius = 4.dp.toPx(),
                        center = pt,
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }

                // X-axis age labels (start, mid, end)
                val xTicks = listOf(xMin, (xMin + xMax) / 2.0, xMax)
                xTicks.forEachIndexed { idx, ageM ->
                    val xPos = xFor(ageM)
                    val label = formatAgeAxisLabel(ageM)
                    val textW = axisTextPaint.measureText(label)
                    val drawX = when (idx) {
                        0 -> xPos
                        xTicks.lastIndex -> (xPos - textW).coerceAtLeast(leftPad)
                        else -> (xPos - textW / 2f).coerceAtLeast(leftPad)
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        drawX,
                        size.height - 4.dp.toPx(),
                        axisTextPaint
                    )
                }
            }

            if (growthMetric != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Dashed lines show approximate WHO/CDC 10th, 50th & 90th percentiles — for tracking only, not medical advice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.sepia
                )
            }
        }
    }
}

private fun formatAgeAxisLabel(ageMonths: Double): String {
    return if (ageMonths < 24.0) {
        "${ageMonths.toInt()}m"
    } else {
        val yrs = ageMonths / 12.0
        val rounded = (yrs * 10.0).toInt() / 10.0
        if (rounded % 1.0 == 0.0) "${rounded.toInt()}y" else "${rounded}y"
    }
}
