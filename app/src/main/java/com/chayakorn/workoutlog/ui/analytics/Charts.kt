package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.ChartScale
import com.chayakorn.workoutlog.domain.E1rmPoint
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.MuscleVolume
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * สีข้อมูลของกราฟ (series เดียว) ผ่านเกณฑ์ dataviz validator บนพื้นการ์ดมืด:
 * OKLCH L อยู่ในช่วง 0.48–0.67, chroma ≥ 0.1, contrast ≥ 3:1 กับ #20242B
 * เข้มกว่าสี primary ของปุ่ม เพื่อไม่ให้แสบตาบนพื้นมืด
 */
val ChartSeriesColor = Color(0xFF6CA436)

private val shortDate = SimpleDateFormat("d MMM", Locale("th", "TH"))
fun formatShortDate(millis: Long): String = shortDate.format(Date(millis))

/**
 * กราฟเส้น e1RM: เส้น 2dp, จุด 8dp มีขอบสีพื้น 2dp, กริดจาง
 * แตะหรือลากเพื่อเลือกจุด (เส้นแนวตั้ง + จุดใหญ่ขึ้น) รายละเอียดแสดงด้านบนกราฟ
 */
@Composable
fun E1rmLineChart(
    points: List<E1rmPoint>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val scale = ChartScale.nice(points.minOf { it.e1rm }, points.maxOf { it.e1rm })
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
        val plotW = size.width - left - right
        val plotH = size.height - top - bottom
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
        val first = measurer.measure(formatShortDate(tMin), labelStyle)
        drawText(first, topLeft = Offset(if (points.size == 1) x(0) - first.size.width / 2f else left, size.height - first.size.height))
        if (points.size > 1) {
            val last = measurer.measure(formatShortDate(tMax), labelStyle)
            drawText(last, topLeft = Offset(left + plotW - last.size.width, size.height - last.size.height))
        }

        // เส้นแนวตั้งของจุดที่เลือก
        selectedIndex?.takeIf { it in points.indices }?.let { i ->
            drawLine(
                colors.onSurfaceVariant.copy(alpha = 0.6f), Offset(x(i), top), Offset(x(i), top + plotH),
                strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
        }

        // เส้นข้อมูล
        if (points.size > 1) {
            val path = Path().apply {
                points.indices.forEach { i -> if (i == 0) moveTo(x(i), y(points[i].e1rm)) else lineTo(x(i), y(points[i].e1rm)) }
            }
            drawPath(path, ChartSeriesColor, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        // จุด: วงสีพื้น 2dp รอบจุดสีข้อมูล (ช่วยแยกจุดที่ใกล้กัน)
        points.indices.forEach { i ->
            val c = Offset(x(i), y(points[i].e1rm))
            val r = if (i == selectedIndex) 6.dp.toPx() else 4.dp.toPx()
            drawCircle(surface, radius = r + 2.dp.toPx(), center = c)
            drawCircle(ChartSeriesColor, radius = r, center = c)
        }
    }
}

/** ระยะเว้นซ้าย (ป้ายแกน y) และขวาของพื้นที่กราฟ */
private val ChartLeft = 44.dp
private val ChartRight = 12.dp

/** จุดที่อยู่ใกล้ตำแหน่ง x ที่แตะมากที่สุด */
private fun nearestIndex(px: Float, width: Float, left: Float, right: Float, count: Int, xFraction: (Int) -> Float): Int {
    val plotW = width - left - right
    return (0 until count).minByOrNull { i -> abs(left + xFraction(i) * plotW - px) } ?: 0
}

/**
 * แถบ Effective Sets ต่อกลุ่มกล้ามเนื้อ (แนวนอน) พร้อมแถบจางแสดงช่วงเป้า 10–20
 * ค่าตัวเลขและสถานะเป็นข้อความ จึงไม่พึ่งสีอย่างเดียว
 */
@Composable
fun MuscleVolumeBars(volumes: List<MuscleVolume>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val scaleMax = max(24.0, ceil(volumes.maxOfOrNull { it.effectiveSets } ?: 0.0) + 2)
    androidx.compose.foundation.layout.Column(modifier) {
        volumes.forEach { v ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(v.group.displayName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(92.dp))
                Box(Modifier.weight(1f).height(22.dp)) {
                    Canvas(Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height
                        // ช่วงเป้า 10–20
                        val zx0 = (Analytics.WEEKLY_TARGET_MIN / scaleMax * w).toFloat()
                        val zx1 = (Analytics.WEEKLY_TARGET_MAX / scaleMax * w).toFloat()
                        drawRect(colors.onSurface.copy(alpha = 0.08f), topLeft = Offset(zx0, 0f), size = Size(zx1 - zx0, h))
                        // เส้นฐาน
                        drawLine(colors.outline, Offset(0f, 0f), Offset(0f, h), strokeWidth = 1.dp.toPx())
                        // แท่งข้อมูล: ปลายมน 4dp ฝั่งค่า ฐานตรง
                        val bw = (v.effectiveSets / scaleMax * w).toFloat()
                        if (bw > 0f) {
                            val barH = 14.dp.toPx()
                            val r = 4.dp.toPx()
                            val path = Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        left = 0f, top = (h - barH) / 2, right = bw, bottom = (h + barH) / 2,
                                        topLeftCornerRadius = CornerRadius.Zero, bottomLeftCornerRadius = CornerRadius.Zero,
                                        topRightCornerRadius = CornerRadius(r, r), bottomRightCornerRadius = CornerRadius(r, r),
                                    )
                                )
                            }
                            drawPath(path, ChartSeriesColor)
                        }
                    }
                }
                Text(
                    Format.kg(v.effectiveSets),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(44.dp),
                )
                Text(
                    v.status.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(72.dp),
                )
            }
        }
    }
}
