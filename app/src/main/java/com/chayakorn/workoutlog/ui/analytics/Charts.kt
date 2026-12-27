package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.BodyWeightChartPoint
import com.chayakorn.workoutlog.domain.CardioWeek
import com.chayakorn.workoutlog.domain.ChartDescriptions
import com.chayakorn.workoutlog.domain.ChartScale
import com.chayakorn.workoutlog.domain.DayEnergy
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.MuscleVolume
import com.chayakorn.workoutlog.domain.TrendPoint
import com.chayakorn.workoutlog.domain.VolumeStatus
import com.chayakorn.workoutlog.domain.WeekVolume
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.theme.CardioColors
import com.chayakorn.workoutlog.ui.theme.tabular
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * สีข้อมูลของกราฟ (series เดียว) ผ่านเกณฑ์ dataviz validator บนพื้นการ์ดมืด:
 * OKLCH L อยู่ในช่วง 0.48–0.67, chroma ≥ 0.1, contrast ≥ 3:1 กับ #20242B
 * เข้มกว่าสี primary ของปุ่ม เพื่อไม่ให้แสบตาบนพื้นมืด
 */
val ChartSeriesColor = Color(0xFF6CA436)

fun formatShortDate(millis: Long): String = ThaiDates.shortDateWithYear(millis)

fun epochDayToMillis(epochDay: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()

/**
 * กราฟเส้นแนวโน้ม (e1RM / น้ำหนัก / Volume / เพซ): เส้น 2dp, จุด 8dp มีขอบสีพื้น 2dp, กริดจาง
 * แตะหรือลากเพื่อเลือกจุด (เส้นแนวตั้ง + จุดใหญ่ขึ้น) รายละเอียดแสดงด้านบนกราฟ
 * เมื่อจุดแน่น (ระยะเฉลี่ยต่อจุด < 10dp) จะวาดเฉพาะจุดสุดท้ายและจุดที่เลือก
 */
@Composable
fun TrendLineChart(
    points: List<TrendPoint>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    formatTick: (Double) -> String = Format::kg,
    contentDescription: String = "",
    color: Color = ChartSeriesColor,
    invertY: Boolean = false,
    goalValue: Double? = null,
) {
    if (points.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val minVal = if (goalValue != null) minOf(points.minOf { it.value }, goalValue) else points.minOf { it.value }
    val maxVal = if (goalValue != null) maxOf(points.maxOf { it.value }, goalValue) else points.maxOf { it.value }
    val scale = ChartScale.nice(minVal, maxVal)
    val goalColor = colors.secondary.copy(alpha = 0.85f)
    val goalStyle = MaterialTheme.typography.labelSmall.tabular().copy(color = goalColor)
    val tMin = points.first().sessionStartedAt
    val tMax = points.last().sessionStartedAt
    val surface = colors.surfaceContainerHigh

    // ตำแหน่ง x ตามเวลาจริง (ระยะห่างระหว่างรอบสะท้อนจำนวนวัน)
    fun xFraction(i: Int): Float =
        if (tMax == tMin) 0.5f else ((points[i].sessionStartedAt - tMin).toDouble() / (tMax - tMin)).toFloat()

    Canvas(
        modifier
            .fillMaxWidth()
            .height(220.dp)
            .semantics {
                if (contentDescription.isNotEmpty()) {
                    this.contentDescription = contentDescription
                }
            }
            .pointerInput(points) {
                detectTapGestures { offset ->
                    onSelect(nearestIndex(offset.x, size.width.toFloat(), VolumeChartLeft.toPx(), ChartRight.toPx(), points.size, ::xFraction))
                }
            }
            .pointerInput(points) {
                detectHorizontalDragGestures { change, _ ->
                    onSelect(nearestIndex(change.position.x, size.width.toFloat(), VolumeChartLeft.toPx(), ChartRight.toPx(), points.size, ::xFraction))
                }
            }
    ) {
        val left = VolumeChartLeft.toPx()
        val right = ChartRight.toPx()
        val top = 8.dp.toPx()
        val bottom = 24.dp.toPx()
        val plotW = (size.width - left - right).coerceAtLeast(0f)
        val plotH = (size.height - top - bottom).coerceAtLeast(0f)
        if (plotW <= 0f || plotH <= 0f) return@Canvas

        fun x(i: Int) = left + xFraction(i) * plotW
        fun y(v: Double): Float = if (invertY) {
            top + (scale.fraction(v) * plotH).toFloat()
        } else {
            top + plotH - (scale.fraction(v) * plotH).toFloat()
        }

        // กริดแนวนอน + ป้ายแกน y
        scale.ticks.forEach { tick ->
            val ty = y(tick)
            drawLine(colors.outlineVariant, Offset(left, ty), Offset(left + plotW, ty), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(formatTick(tick), labelStyle)
            drawText(layout, topLeft = Offset(left - layout.size.width - 6.dp.toPx(), ty - layout.size.height / 2f))
        }

        // ป้ายแกน x: วันแรกและวันล่าสุด
        val first = measurer.measure(formatShortDate(tMin), labelStyle)
        drawText(first, topLeft = Offset(if (points.size == 1) x(0) - first.size.width / 2f else left, size.height - first.size.height))
        if (points.size > 1) {
            val last = measurer.measure(formatShortDate(tMax), labelStyle)
            drawText(last, topLeft = Offset(left + plotW - last.size.width, size.height - last.size.height))
        }

        // เส้นประเป้าหมาย (ถ้ามี) + ป้ายกำกับ
        if (goalValue != null) {
            val gy = y(goalValue)
            drawLine(
                color = goalColor,
                start = Offset(left, gy),
                end = Offset(left + plotW, gy),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
            val goalLayout = measurer.measure("เป้า ${formatTick(goalValue)}", goalStyle)
            val labelY = if (gy - goalLayout.size.height - 4.dp.toPx() >= top) {
                gy - goalLayout.size.height - 3.dp.toPx()
            } else {
                gy + 3.dp.toPx()
            }
            // วางป้ายฝั่งที่เส้นข้อมูลอยู่ห่างจากเส้นเป้ามากกว่า ป้ายจะได้ไม่ทับกราฟ
            val labelOnLeft = points.size > 1 &&
                abs(y(points.first().value) - gy) > abs(y(points.last().value) - gy)
            val labelX = if (labelOnLeft) {
                left + 2.dp.toPx()
            } else {
                left + plotW - goalLayout.size.width - 2.dp.toPx()
            }
            drawText(goalLayout, topLeft = Offset(labelX, labelY))
        }

        // ไล่เฉดจางๆ ใต้เส้นกราฟ (alpha <= 0.25) และเส้นข้อมูล
        if (points.size > 1) {
            val linePath = Path().apply {
                points.indices.forEach { i -> if (i == 0) moveTo(x(i), y(points[i].value)) else lineTo(x(i), y(points[i].value)) }
            }
            val fillPath = Path().apply {
                moveTo(x(0), top + plotH)
                points.indices.forEach { i -> lineTo(x(i), y(points[i].value)) }
                lineTo(x(points.lastIndex), top + plotH)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.20f), color.copy(alpha = 0f)),
                    startY = top,
                    endY = top + plotH,
                ),
            )
            drawPath(linePath, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val clampedSelected = selectedIndex?.takeIf { it in points.indices }

        // เส้นแนวตั้งของจุดที่เลือก
        clampedSelected?.let { i ->
            drawLine(
                colors.onSurfaceVariant.copy(alpha = 0.6f), Offset(x(i), top), Offset(x(i), top + plotH),
                strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
        }

        // จุด: เมื่อจุดแน่น (เฉลี่ย < 10dp ต่อจุด) วาดเฉพาะจุดสุดท้ายและจุดที่เลือก
        val dense = points.size > 1 && (plotW / (points.size - 1)) < 10.dp.toPx()
        val dotIndices = if (dense) {
            buildList {
                if (clampedSelected != points.lastIndex) add(points.lastIndex)
                if (clampedSelected != null) add(clampedSelected)
            }
        } else {
            buildList {
                points.indices.forEach { if (it != clampedSelected) add(it) }
                if (clampedSelected != null) add(clampedSelected)
            }
        }
        dotIndices.forEach { i ->
            val c = Offset(x(i), y(points[i].value))
            val r = if (i == clampedSelected) 6.dp.toPx() else 4.dp.toPx()
            drawCircle(surface, radius = r + 2.dp.toPx(), center = c)
            drawCircle(color, radius = r, center = c)
        }
    }
}

/** ระยะเว้นซ้าย (ป้ายแกน y) และขวาของพื้นที่กราฟ */
private val ChartLeft = 44.dp
private val VolumeChartLeft = 48.dp
private val ChartRight = 12.dp

/** จุดที่อยู่ใกล้ตำแหน่ง x ที่แตะมากที่สุด */
private fun nearestIndex(px: Float, width: Float, left: Float, right: Float, count: Int, xFraction: (Int) -> Float): Int {
    val plotW = width - left - right
    return (0 until count).minByOrNull { i -> abs(left + xFraction(i) * plotW - px) } ?: 0
}

/** ดัชนีแท่งที่ตรงกับตำแหน่ง x ที่แตะหรือลาก */
private fun barIndexAt(px: Float, width: Float, left: Float, right: Float, count: Int): Int {
    val plotW = width - left - right
    if (plotW <= 0f || count <= 0) return 0
    return (((px - left) / plotW) * count).toInt().coerceIn(0, count - 1)
}

/** แท่งข้อมูล 1 ช่วงสำหรับ [VolumeBarChart] (รายสัปดาห์หรือรายเดือน) */
data class VolumeBarItem(
    val volumeKg: Double,
    val axisLabel: String,
    val inProgress: Boolean = false,
)

/**
 * กราฟแท่งแนวตั้ง Volume (รายสัปดาห์หรือรายเดือน): หัวแท่งมน 4dp ฐานตรง, กริดแนวนอนจาง + ป้ายแกน y แบบย่อ
 * แตะหรือลากเพื่อเลือกช่วง (ไฮไลต์แท่งที่เลือก แท่งอื่นจางลง)
 */
@Composable
fun VolumeBarChart(
    items: List<VolumeBarItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val maxVol = items.maxOf { it.volumeKg }
    val scale = ChartScale.nice(0.0, maxVol.coerceAtLeast(1.0))

    Canvas(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(items) {
                detectTapGestures { offset ->
                    onSelect(barIndexAt(offset.x, size.width.toFloat(), VolumeChartLeft.toPx(), ChartRight.toPx(), items.size))
                }
            }
            .pointerInput(items) {
                detectHorizontalDragGestures { change, _ ->
                    onSelect(barIndexAt(change.position.x, size.width.toFloat(), VolumeChartLeft.toPx(), ChartRight.toPx(), items.size))
                }
            }
    ) {
        val left = VolumeChartLeft.toPx()
        val right = ChartRight.toPx()
        val top = 8.dp.toPx()
        val bottom = 24.dp.toPx()
        val plotW = (size.width - left - right).coerceAtLeast(0f)
        val plotH = (size.height - top - bottom).coerceAtLeast(0f)
        if (plotW <= 0f || plotH <= 0f) return@Canvas

        fun y(v: Double) = top + plotH - (scale.fraction(v) * plotH).toFloat()

        // กริดแนวนอน + ป้ายแกน y แบบย่อ
        scale.ticks.forEach { tick ->
            val ty = y(tick)
            drawLine(colors.outlineVariant, Offset(left, ty), Offset(left + plotW, ty), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(Format.compact(tick), labelStyle)
            drawText(layout, topLeft = Offset(left - layout.size.width - 6.dp.toPx(), ty - layout.size.height / 2f))
        }

        // ป้ายแกน x: ช่วงแรกและช่วงล่าสุด
        val first = measurer.measure(items.first().axisLabel, labelStyle)
        drawText(first, topLeft = Offset(left, size.height - first.size.height))
        if (items.size > 1) {
            val last = measurer.measure(items.last().axisLabel, labelStyle)
            drawText(last, topLeft = Offset(left + plotW - last.size.width, size.height - last.size.height))
        }

        // แท่งข้อมูล (หัวมน 4dp ฐานตรง)
        val slotW = plotW / items.size
        val gap = min(6.dp.toPx(), slotW * 0.35f)
        val barW = (slotW - gap).coerceAtLeast(2.dp.toPx())
        val bottomY = top + plotH
        val cornerPx = 4.dp.toPx()

        items.indices.forEach { i ->
            val slotLeft = left + i * slotW
            if (i == selectedIndex) {
                drawRect(
                    color = colors.onSurface.copy(alpha = 0.06f),
                    topLeft = Offset(slotLeft, top),
                    size = Size(slotW, plotH),
                )
            }
            val topY = y(items[i].volumeKg)
            val barH = (bottomY - topY).coerceAtLeast(0f)
            if (barH > 0f) {
                val barLeft = slotLeft + (slotW - barW) / 2f
                val isSelectedOrNone = selectedIndex == null || i == selectedIndex
                drawTopRoundedBar(
                    left = barLeft,
                    top = topY,
                    right = barLeft + barW,
                    bottom = bottomY,
                    cornerPx = cornerPx,
                    color = ChartSeriesColor,
                    inProgress = items[i].inProgress,
                    dimmed = !isSelectedOrNone,
                )
            }
        }
    }
}

/** กราฟแท่งแนวตั้ง Volume รายสัปดาห์ (ตัวช่วยห่อ [VolumeBarChart]) */
@Composable
fun WeeklyVolumeBarChart(
    weeks: List<WeekVolume>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = remember(weeks) { ChartDescriptions.weeklyVolume(weeks) },
) {
    VolumeBarChart(
        items = weeks.mapIndexed { index, week ->
            VolumeBarItem(
                volumeKg = week.volumeKg,
                axisLabel = formatShortDate(week.weekStartMillis),
                inProgress = index == weeks.lastIndex,
            )
        },
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        contentDescription = contentDescription,
        modifier = modifier,
    )
}

/** ความกว้างคอลัมน์ของกราฟแท่ง (ให้แถบโซนเป้าต่อเนื่องกับแต่ละแถวตรงกันพอดี) */
private val BarLabelWidth = 88.dp
private val BarValueWidth = 38.dp
private val BarStatusWidth = 74.dp
private val BarColGap = 6.dp

/**
 * แถบ Effective Sets ต่อกลุ่มกล้ามเนื้อ (แนวนอน) พร้อมโซนเป้าหมาย 10–20 ต่อเนื่องตลอดความสูง
 * ป้ายสถานะคงข้อความไว้ครบ (ไม่พึ่งสีอย่างเดียว)
 * เมื่อ fontScale > 1.15 จัดแต่ละแถวเป็น 2 ชั้น (ชื่อ + จำนวน + ป้าย อยู่บน แถบเต็มความกว้างอยู่ล่าง)
 */
@Composable
fun MuscleVolumeBars(volumes: List<MuscleVolume>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val isTwoTier = density.fontScale > 1.15f
    val scaleMax = max(24.0, ceil(volumes.maxOfOrNull { it.effectiveSets } ?: 0.0) + 2)
    val measurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall.tabular().copy(color = colors.onSurfaceVariant)
    val headerHeight = remember(measurer, axisStyle, density) {
        with(density) {
            measurer.measure("0", axisStyle).size.height.toDp() + 2.dp
        }.coerceAtLeast(18.dp)
    }

    Column(modifier.fillMaxWidth()) {
        // หัวแกนกำกับตำแหน่ง 0, 10, 20 ของโซนเป้าหมาย
        Canvas(Modifier.fillMaxWidth().height(headerHeight)) {
            val plotLeft = if (isTwoTier) 0f else (BarLabelWidth + BarColGap).toPx()
            val plotRight = if (isTwoTier) {
                size.width
            } else {
                size.width - (BarColGap + BarValueWidth + BarColGap + BarStatusWidth).toPx()
            }
            val plotW = (plotRight - plotLeft).coerceAtLeast(0f)
            if (plotW > 0f) {
                val x0 = plotLeft
                val x10 = plotLeft + (Analytics.WEEKLY_TARGET_MIN / scaleMax * plotW).toFloat()
                val x20 = plotLeft + (Analytics.WEEKLY_TARGET_MAX / scaleMax * plotW).toFloat()
                val l0 = measurer.measure("0", axisStyle)
                val l10 = measurer.measure("10", axisStyle)
                val l20 = measurer.measure("20", axisStyle)
                val y = size.height - l10.size.height
                drawText(l0, topLeft = Offset(x0, y))
                drawText(l10, topLeft = Offset(x10 - l10.size.width / 2f, y))
                drawText(l20, topLeft = Offset((x20 - l20.size.width / 2f).coerceAtMost(plotRight - l20.size.width), y))
            }
        }

        // พื้นหลังโซนเป้าหมาย 10–20 ต่อเนื่องตลอดทุกแถว + เส้นประแนวตั้ง
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.matchParentSize()) {
                val plotLeft = if (isTwoTier) 0f else (BarLabelWidth + BarColGap).toPx()
                val plotRight = if (isTwoTier) {
                    size.width
                } else {
                    size.width - (BarColGap + BarValueWidth + BarColGap + BarStatusWidth).toPx()
                }
                val plotW = (plotRight - plotLeft).coerceAtLeast(0f)
                if (plotW > 0f) {
                    val zx0 = plotLeft + (Analytics.WEEKLY_TARGET_MIN / scaleMax * plotW).toFloat()
                    val zx1 = plotLeft + (Analytics.WEEKLY_TARGET_MAX / scaleMax * plotW).toFloat()
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    val guideColor = colors.onSurfaceVariant.copy(alpha = 0.45f)
                    drawRect(colors.onSurface.copy(alpha = 0.06f), topLeft = Offset(zx0, 0f), size = Size(zx1 - zx0, size.height))
                    drawLine(colors.outline, Offset(plotLeft, 0f), Offset(plotLeft, size.height), strokeWidth = 1.dp.toPx())
                    drawLine(guideColor, Offset(zx0, 0f), Offset(zx0, size.height), strokeWidth = 1.dp.toPx(), pathEffect = dash)
                    drawLine(guideColor, Offset(zx1, 0f), Offset(zx1, size.height), strokeWidth = 1.dp.toPx(), pathEffect = dash)
                }
            }

            Column(Modifier.fillMaxWidth()) {
                volumes.forEach { v ->
                    val rowSemantics = Modifier.clearAndSetSemantics {
                        contentDescription = "${v.group.displayName} ${Format.kg(v.effectiveSets)} เซ็ต ${v.status.label}"
                    }
                    if (isTwoTier) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .then(rowSemantics),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    v.group.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        Format.kg(v.effectiveSets),
                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    VolumeStatusPill(v.status)
                                }
                            }
                            MuscleBarFill(
                                effectiveSets = v.effectiveSets,
                                scaleMax = scaleMax,
                                modifier = Modifier.fillMaxWidth().height(20.dp),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .then(rowSemantics),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                v.group.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(BarLabelWidth),
                            )
                            Spacer(Modifier.width(BarColGap))
                            MuscleBarFill(
                                effectiveSets = v.effectiveSets,
                                scaleMax = scaleMax,
                                modifier = Modifier.weight(1f).height(20.dp),
                            )
                            Spacer(Modifier.width(BarColGap))
                            Text(
                                Format.kg(v.effectiveSets),
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                color = colors.onSurface,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(BarValueWidth),
                            )
                            Spacer(Modifier.width(BarColGap))
                            Box(Modifier.width(BarStatusWidth), contentAlignment = Alignment.CenterEnd) {
                                VolumeStatusPill(v.status)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MuscleBarFill(
    effectiveSets: Double,
    scaleMax: Double,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val bw = (effectiveSets / scaleMax * size.width).toFloat()
            if (bw > 0f) {
                val barH = 14.dp.toPx()
                val r = 4.dp.toPx()
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f, top = (size.height - barH) / 2, right = bw, bottom = (size.height + barH) / 2,
                            topLeftCornerRadius = CornerRadius.Zero, bottomLeftCornerRadius = CornerRadius.Zero,
                            topRightCornerRadius = CornerRadius(r, r), bottomRightCornerRadius = CornerRadius(r, r),
                        )
                    )
                }
                drawPath(path, ChartSeriesColor)
            }
        }
    }
}

/** ป้ายสถานะแบบ pill: คงข้อความไว้ครบ และใช้สีข้อความมาตรฐาน (onSurface / onSurfaceVariant) */
@Composable
private fun VolumeStatusPill(status: VolumeStatus) {
    val colors = MaterialTheme.colorScheme
    val (bg, border, textColor) = when (status) {
        VolumeStatus.WITHIN -> Triple(
            colors.primaryContainer,
            colors.primary.copy(alpha = 0.45f),
            colors.onSurface,
        )
        VolumeStatus.BELOW -> Triple(
            colors.surfaceContainerHighest,
            colors.outlineVariant,
            colors.onSurfaceVariant,
        )
        VolumeStatus.ABOVE -> Triple(
            colors.error.copy(alpha = 0.18f),
            colors.error.copy(alpha = 0.45f),
            colors.onSurface,
        )
    }
            Surface(
                color = bg,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, border),
            ) {
                Text(
                    status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }

/**
 * กราฟน้ำหนักตัว: จุดรายวันสี lime จาง + เส้นค่าเฉลี่ย 7 วันสี lime หนา + เส้นประเป้าหมาย (ถ้ามี)
 * แตะหรือลากเพื่อดูค่าของแต่ละวัน
 */
@Composable
fun BodyWeightLineChart(
    points: List<BodyWeightChartPoint>,
    goalWeightKg: Double?,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
    val goalColor = colors.secondary.copy(alpha = 0.85f)
    val goalStyle = MaterialTheme.typography.labelSmall.tabular().copy(color = goalColor)
    val measurer = rememberTextMeasurer()

    val minVal = buildList {
        points.forEach { add(it.weightKg); add(it.movingAvgKg) }
        goalWeightKg?.let { add(it) }
    }.min()
    val maxVal = buildList {
        points.forEach { add(it.weightKg); add(it.movingAvgKg) }
        goalWeightKg?.let { add(it) }
    }.max()
    val scale = ChartScale.nice(minVal, maxVal)
    val dMin = points.first().epochDay
    val dMax = points.last().epochDay
    val surface = colors.surfaceContainerHigh

    fun xFraction(i: Int): Float =
        if (dMax == dMin) 0.5f else ((points[i].epochDay - dMin).toDouble() / (dMax - dMin)).toFloat()
    val chartDescription = remember(points) { ChartDescriptions.bodyWeightTrend(points) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(220.dp)
            .semantics { contentDescription = chartDescription }
            .pointerInput(points) {
                detectTapGestures { offset ->
                    onSelect(nearestIndex(offset.x, size.width.toFloat(), ChartLeft.toPx(), ChartRight.toPx(), points.size, ::xFraction))
                }
            }
            .pointerInput(points) {
                detectHorizontalDragGestures { change, _ ->
                    onSelect(nearestIndex(change.position.x, size.width.toFloat(), ChartLeft.toPx(), ChartRight.toPx(), points.size, ::xFraction))
                }
            }
    ) {
        val left = ChartLeft.toPx()
        val right = ChartRight.toPx()
        val top = 8.dp.toPx()
        val bottom = 24.dp.toPx()
        val plotW = (size.width - left - right).coerceAtLeast(1f)
        val plotH = (size.height - top - bottom).coerceAtLeast(1f)
        fun x(i: Int) = left + xFraction(i) * plotW
        fun y(v: Double) = top + plotH - (scale.fraction(v) * plotH).toFloat()

        // กริดแนวนอน + ป้ายแกน y
        scale.ticks.forEach { tick ->
            val ty = y(tick)
            drawLine(colors.outlineVariant, Offset(left, ty), Offset(left + plotW, ty), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(Format.kg(tick), labelStyle)
            drawText(layout, topLeft = Offset(left - layout.size.width - 6.dp.toPx(), ty - layout.size.height / 2f))
        }

        // ป้ายแกน x: วันแรกและวันล่าสุด
        val firstLayout = measurer.measure(formatShortDate(epochDayToMillis(dMin)), labelStyle)
        drawText(
            firstLayout,
            topLeft = Offset(
                if (points.size == 1) x(0) - firstLayout.size.width / 2f else left,
                size.height - firstLayout.size.height,
            ),
        )
        if (points.size > 1) {
            val lastLayout = measurer.measure(formatShortDate(epochDayToMillis(dMax)), labelStyle)
            drawText(lastLayout, topLeft = Offset(left + plotW - lastLayout.size.width, size.height - lastLayout.size.height))
        }

        // เส้นประเป้าหมาย (ถ้ามี) + ป้ายกำกับ
        if (goalWeightKg != null) {
            val gy = y(goalWeightKg)
            drawLine(
                color = goalColor,
                start = Offset(left, gy),
                end = Offset(left + plotW, gy),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
            val goalLayout = measurer.measure("เป้า ${Format.kg(goalWeightKg)}", goalStyle)
            val labelY = if (gy - goalLayout.size.height - 4.dp.toPx() >= top) {
                gy - goalLayout.size.height - 3.dp.toPx()
            } else {
                gy + 3.dp.toPx()
            }
            drawText(
                goalLayout,
                topLeft = Offset(left + plotW - goalLayout.size.width - 2.dp.toPx(), labelY),
            )
        }

        // เส้นแนวตั้งของจุดที่เลือก
        selectedIndex?.takeIf { it in points.indices }?.let { i ->
            drawLine(
                colors.onSurfaceVariant.copy(alpha = 0.6f),
                Offset(x(i), top),
                Offset(x(i), top + plotH),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
        }

        // พื้นที่จางใต้เส้นค่าเฉลี่ย 7 วัน + เส้นค่าเฉลี่ย 7 วัน (lime หนา)
        if (points.size > 1) {
            val avgPath = Path().apply {
                points.indices.forEach { i ->
                    val px = x(i)
                    val py = y(points[i].movingAvgKg)
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
            }
            val fillPath = Path().apply {
                moveTo(x(0), top + plotH)
                points.indices.forEach { i -> lineTo(x(i), y(points[i].movingAvgKg)) }
                lineTo(x(points.lastIndex), top + plotH)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(colors.primary.copy(alpha = 0.14f), colors.primary.copy(alpha = 0f)),
                    startY = top,
                    endY = top + plotH,
                ),
            )
            drawPath(
                path = avgPath,
                color = colors.primary,
                style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        // จุดรายวัน (muted lime)
        val dotColor = colors.primary.copy(alpha = 0.45f)
        points.indices.forEach { i ->
            val c = Offset(x(i), y(points[i].weightKg))
            val isSelected = i == selectedIndex
            if (isSelected) {
                drawCircle(surface, radius = 6.dp.toPx(), center = c)
                drawCircle(colors.primary, radius = 4.5.dp.toPx(), center = c)
            } else {
                drawCircle(dotColor, radius = 3.dp.toPx(), center = c)
            }
        }
    }
}

private val ENERGY_WEEKDAY_LABELS = listOf("จ", "อ", "พ", "พฤ", "ศ", "ส", "อา")

/**
 * กราฟแท่งซ้อนพลังงานรายวัน 7 วัน (จ–อา): เวทสี primary อยู่ล่าง, คาร์ดิโอสีฟ้าอยู่บน
 * แตะหรือลากเพื่อดูตัวเลขของแต่ละวัน
 */
@Composable
fun WeeklyEnergyStackedBarChart(
    days: List<DayEnergy>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val maxKcal = days.maxOf { it.totalKcal }.coerceAtLeast(100.0)
    val scale = ChartScale.nice(0.0, maxKcal)
    val chartDescription = remember(days) { ChartDescriptions.weeklyEnergy(days) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .semantics { contentDescription = chartDescription }
            .pointerInput(days) {
                detectTapGestures { offset ->
                    onSelect(barIndexAt(offset.x, size.width.toFloat(), VolumeChartLeft.toPx(), ChartRight.toPx(), days.size))
                }
            }
            .pointerInput(days) {
                detectHorizontalDragGestures { change, _ ->
                    onSelect(barIndexAt(change.position.x, size.width.toFloat(), VolumeChartLeft.toPx(), ChartRight.toPx(), days.size))
                }
            }
    ) {
        val left = VolumeChartLeft.toPx()
        val right = ChartRight.toPx()
        val top = 8.dp.toPx()
        val bottom = 24.dp.toPx()
        val plotW = (size.width - left - right).coerceAtLeast(0f)
        val plotH = (size.height - top - bottom).coerceAtLeast(0f)
        if (plotW <= 0f || plotH <= 0f) return@Canvas

        fun y(v: Double) = top + plotH - (scale.fraction(v) * plotH).toFloat()

        scale.ticks.forEach { tick ->
            val ty = y(tick)
            drawLine(colors.outlineVariant, Offset(left, ty), Offset(left + plotW, ty), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(Format.compact(tick), labelStyle)
            drawText(layout, topLeft = Offset(left - layout.size.width - 6.dp.toPx(), ty - layout.size.height / 2f))
        }

        val slotW = plotW / days.size
        val gap = min(10.dp.toPx(), slotW * 0.35f)
        val barW = (slotW - gap).coerceAtLeast(2.dp.toPx())
        val bottomY = top + plotH
        val cornerPx = 4.dp.toPx()

        days.indices.forEach { i ->
            val slotLeft = left + i * slotW
            val dayLabel = ENERGY_WEEKDAY_LABELS.getOrElse(i) { "" }
            val labelLayout = measurer.measure(dayLabel, labelStyle)
            drawText(
                labelLayout,
                topLeft = Offset(slotLeft + (slotW - labelLayout.size.width) / 2f, size.height - labelLayout.size.height),
            )

            if (i == selectedIndex) {
                drawRect(
                    color = colors.onSurface.copy(alpha = 0.06f),
                    topLeft = Offset(slotLeft, top),
                    size = Size(slotW, plotH),
                )
            }

            val strength = days[i].strengthKcal.coerceAtLeast(0.0)
            val cardio = days[i].cardioKcal.coerceAtLeast(0.0)
            val alpha = if (selectedIndex == null || i == selectedIndex) 1f else 0.30f
            val barLeft = slotLeft + (slotW - barW) / 2f
            val strengthColor = colors.primary.copy(alpha = alpha)
            val cardioColor = CardioColors.Main.copy(alpha = alpha)

            val strengthTopY = y(strength)
            val totalTopY = y(strength + cardio)
            val strengthH = (bottomY - strengthTopY).coerceAtLeast(0f)
            val cardioH = (strengthTopY - totalTopY).coerceAtLeast(0f)

            if (strengthH > 0f && cardioH > 0f) {
                drawRect(
                    color = strengthColor,
                    topLeft = Offset(barLeft, strengthTopY),
                    size = Size(barW, strengthH),
                )
                drawTopRoundedBar(
                    left = barLeft,
                    top = totalTopY,
                    right = barLeft + barW,
                    bottom = strengthTopY,
                    cornerPx = cornerPx,
                    color = cardioColor,
                )
            } else if (strengthH > 0f) {
                drawTopRoundedBar(
                    left = barLeft,
                    top = strengthTopY,
                    right = barLeft + barW,
                    bottom = bottomY,
                    cornerPx = cornerPx,
                    color = strengthColor,
                )
            } else if (cardioH > 0f) {
                drawTopRoundedBar(
                    left = barLeft,
                    top = totalTopY,
                    right = barLeft + barW,
                    bottom = bottomY,
                    cornerPx = cornerPx,
                    color = cardioColor,
                )
            }
        }
    }
}

/**
 * กราฟแท่งแนวตั้งนาทีคาร์ดิโอรายสัปดาห์ (12 สัปดาห์) สีฟ้า + เส้นประเป้าหมายถ้า goalMinutes > 0
 */
@Composable
fun CardioWeeklyMinutesBarChart(
    weeks: List<CardioWeek>,
    goalMinutes: Int,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (weeks.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
    val goalColor = CardioColors.Main.copy(alpha = 0.85f)
    val goalStyle = MaterialTheme.typography.labelSmall.tabular().copy(color = goalColor)
    val measurer = rememberTextMeasurer()
    val maxVal = max(
        weeks.maxOf { it.minutes }.toDouble(),
        if (goalMinutes > 0) goalMinutes.toDouble() else 0.0,
    ).coerceAtLeast(10.0)
    val scale = ChartScale.nice(0.0, maxVal)
    val chartDescription = remember(weeks, goalMinutes) { ChartDescriptions.cardioWeeklyMinutes(weeks, goalMinutes) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .semantics { contentDescription = chartDescription }
            .pointerInput(weeks) {
                detectTapGestures { offset ->
                    onSelect(barIndexAt(offset.x, size.width.toFloat(), VolumeChartLeft.toPx(), ChartRight.toPx(), weeks.size))
                }
            }
            .pointerInput(weeks) {
                detectHorizontalDragGestures { change, _ ->
                    onSelect(barIndexAt(change.position.x, size.width.toFloat(), VolumeChartLeft.toPx(), ChartRight.toPx(), weeks.size))
                }
            }
    ) {
        val left = VolumeChartLeft.toPx()
        val right = ChartRight.toPx()
        val top = 8.dp.toPx()
        val bottom = 24.dp.toPx()
        val plotW = (size.width - left - right).coerceAtLeast(0f)
        val plotH = (size.height - top - bottom).coerceAtLeast(0f)
        if (plotW <= 0f || plotH <= 0f) return@Canvas

        fun y(v: Double) = top + plotH - (scale.fraction(v) * plotH).toFloat()

        scale.ticks.forEach { tick ->
            val ty = y(tick)
            drawLine(colors.outlineVariant, Offset(left, ty), Offset(left + plotW, ty), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(Format.compact(tick), labelStyle)
            drawText(layout, topLeft = Offset(left - layout.size.width - 6.dp.toPx(), ty - layout.size.height / 2f))
        }

        val first = measurer.measure(formatShortDate(weeks.first().weekStartMillis), labelStyle)
        drawText(first, topLeft = Offset(left, size.height - first.size.height))
        if (weeks.size > 1) {
            val last = measurer.measure(formatShortDate(weeks.last().weekStartMillis), labelStyle)
            drawText(last, topLeft = Offset(left + plotW - last.size.width, size.height - last.size.height))
        }

        val slotW = plotW / weeks.size
        val gap = min(6.dp.toPx(), slotW * 0.35f)
        val barW = (slotW - gap).coerceAtLeast(2.dp.toPx())
        val bottomY = top + plotH
        val cornerPx = 4.dp.toPx()

        weeks.indices.forEach { i ->
            val slotLeft = left + i * slotW
            if (i == selectedIndex) {
                drawRect(
                    color = colors.onSurface.copy(alpha = 0.06f),
                    topLeft = Offset(slotLeft, top),
                    size = Size(slotW, plotH),
                )
            }
            val topY = y(weeks[i].minutes.toDouble())
            if (bottomY - topY > 0f) {
                val barLeft = slotLeft + (slotW - barW) / 2f
                val isSelectedOrNone = selectedIndex == null || i == selectedIndex
                drawTopRoundedBar(
                    left = barLeft,
                    top = topY,
                    right = barLeft + barW,
                    bottom = bottomY,
                    cornerPx = cornerPx,
                    color = CardioColors.Main,
                    inProgress = i == weeks.lastIndex,
                    dimmed = !isSelectedOrNone,
                )
            }
        }

        if (goalMinutes > 0) {
            val gy = y(goalMinutes.toDouble())
            drawLine(
                color = goalColor,
                start = Offset(left, gy),
                end = Offset(left + plotW, gy),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
            val goalLayout = measurer.measure("เป้า ${Format.grouped(goalMinutes.toLong())} นาที", goalStyle)
            val labelY = if (gy - goalLayout.size.height - 4.dp.toPx() >= top) {
                gy - goalLayout.size.height - 3.dp.toPx()
            } else {
                gy + 3.dp.toPx()
            }
            drawText(
                goalLayout,
                topLeft = Offset(left + plotW - goalLayout.size.width - 2.dp.toPx(), labelY),
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTopRoundedBar(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    cornerPx: Float,
    color: Color,
    inProgress: Boolean = false,
    dimmed: Boolean = false,
) {
    val barH = (bottom - top).coerceAtLeast(0f)
    val barW = (right - left).coerceAtLeast(0f)
    if (barH <= 0f || barW <= 0f) return
    val r = min(cornerPx, min(barH, barW / 2f))
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                topLeftCornerRadius = CornerRadius(r, r),
                topRightCornerRadius = CornerRadius(r, r),
                bottomLeftCornerRadius = CornerRadius.Zero,
                bottomRightCornerRadius = CornerRadius.Zero,
            )
        )
    }
    if (inProgress) {
        val fillAlpha = if (dimmed) 0.12f else 0.30f
        val strokeAlpha = if (dimmed) 0.35f else 1f
        drawPath(path, color.copy(alpha = fillAlpha))
        drawPath(
            path = path,
            color = color.copy(alpha = strokeAlpha),
            style = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
            ),
        )
    } else {
        drawPath(path, if (dimmed) color.copy(alpha = 0.30f) else color)
    }
}
