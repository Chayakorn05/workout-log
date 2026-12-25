package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.ChartDescriptions
import com.chayakorn.workoutlog.domain.ExerciseMetric
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.TrendPoint
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlin.math.abs

/**
 * ส่วนกราฟแนวโน้มรายท่า (e1RM / น้ำหนัก / Volume) แบบปุ่มสลับเหนือกราฟ
 * ใช้ร่วมกันระหว่างแท็บความแข็งแรงใน Analytics และแผ่นประวัติท่าในคลังท่า
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseTrendSection(
    trends: Map<ExerciseMetric, List<TrendPoint>>,
    requestedMetric: ExerciseMetric?,
    onSelectMetric: (ExerciseMetric) -> Unit,
    selectedPoint: Int?,
    onSelectPoint: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 220.dp,
    emptyMessage: String = "ยังไม่มีข้อมูลของท่านี้",
    goalValue: Double? = null,
) {
    val colors = MaterialTheme.colorScheme
    val hasAnyData = trends.values.any { it.isNotEmpty() }
    val hasE1rm = !trends[ExerciseMetric.E1RM].isNullOrEmpty()
    val activeMetric = Analytics.effectiveExerciseMetric(requestedMetric, trends)
    val points = trends[activeMetric].orEmpty()

    Column(modifier = modifier.fillMaxWidth()) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ExerciseMetric.entries.forEachIndexed { index, metric ->
                val enabled = metric != ExerciseMetric.E1RM || hasE1rm
                SegmentedButton(
                    selected = activeMetric == metric,
                    onClick = {
                        if (activeMetric != metric) {
                            onSelectMetric(metric)
                            onSelectPoint(null)
                        }
                    },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = ExerciseMetric.entries.size,
                    ),
                    // ค่าเริ่มต้นของ Material3 ไม่จางตัวหนังสือปุ่มที่ปิดอยู่ ทำให้ดูเหมือนยังกดได้
                    colors = SegmentedButtonDefaults.colors(
                        disabledInactiveContentColor = colors.onSurface.copy(alpha = 0.38f),
                    ),
                    icon = {},
                    label = {
                        Text(
                            text = metric.label,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }

        if (hasAnyData && !hasE1rm) {
            Text(
                text = "e1RM คำนวณได้เฉพาะเซ็ตที่มีน้ำหนักและไม่เกิน 12 ครั้ง",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        Text(
            text = metricDescription(activeMetric),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )

        if (!hasAnyData || points.isEmpty()) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp),
            )
            return
        }

        val shown = selectedPoint?.let { points.getOrNull(it) } ?: points.last()
        Spacer(Modifier.height(8.dp))
        TrendHeadlineValue(
            point = shown,
            metric = activeMetric,
            change = Analytics.trendChange(points).takeIf { selectedPoint == null },
            firstTime = points.first().sessionStartedAt,
        )

        val effectiveGoal = goalValue?.takeIf { activeMetric == ExerciseMetric.WEIGHT && it > 0.0 }
        val chartDescription = remember(activeMetric, points, effectiveGoal) {
            ChartDescriptions.exerciseTrend(activeMetric, points, goalWeightKg = effectiveGoal)
        }
        TrendLineChart(
            points = points,
            selectedIndex = selectedPoint,
            onSelect = { onSelectPoint(it) },
            formatTick = if (activeMetric == ExerciseMetric.VOLUME) Format::compact else Format::kg,
            contentDescription = chartDescription,
            goalValue = effectiveGoal,
            modifier = Modifier
                .padding(top = 8.dp)
                .height(chartHeight),
        )
        Text(
            text = if (effectiveGoal != null) {
                "แตะหรือลากบนกราฟเพื่อดูแต่ละรอบ · เส้นประ = เป้า"
            } else {
                "แตะหรือลากบนกราฟเพื่อดูแต่ละรอบ"
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

private fun metricDescription(metric: ExerciseMetric): String = when (metric) {
    ExerciseMetric.E1RM -> "Estimated 1RM = น้ำหนัก × (1 + ครั้ง ÷ 30) · ค่าดีที่สุดของแต่ละรอบ"
    ExerciseMetric.WEIGHT -> "เซ็ตที่หนักที่สุดของแต่ละรอบ"
    ExerciseMetric.VOLUME -> "น้ำหนัก × ครั้ง รวมทุกเซ็ตของท่านี้ในแต่ละรอบ"
}

@Composable
private fun TrendHeadlineValue(
    point: TrendPoint,
    metric: ExerciseMetric,
    change: Double?,
    firstTime: Long,
) {
    val colors = MaterialTheme.colorScheme
    val formattedValue = when (metric) {
        ExerciseMetric.E1RM -> Format.kg(Math.round(point.value * 10) / 10.0)
        ExerciseMetric.WEIGHT -> Format.kg(point.value)
        ExerciseMetric.VOLUME -> Format.volume(point.value)
    }
    val detailText = when (metric) {
        ExerciseMetric.E1RM, ExerciseMetric.WEIGHT -> {
            val setPart = point.set?.let { " · ${Format.kg(it.weightKg)} kg × ${it.reps}" }.orEmpty()
            "${formatShortDate(point.sessionStartedAt)}$setPart"
        }
        ExerciseMetric.VOLUME -> "${formatShortDate(point.sessionStartedAt)} · ${point.setCount} เซ็ต"
    }

    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = formattedValue,
            style = MaterialTheme.typography.headlineMedium.tabular(),
            color = colors.onSurface,
        )
        Text(
            text = " kg",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.padding(bottom = 2.dp)) {
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.onSurfaceVariant,
            )
            change?.let { delta ->
                val sign = if (delta >= 0) "+" else "−"
                val absFormatted = when (metric) {
                    ExerciseMetric.E1RM -> Format.kg(Math.round(abs(delta) * 10) / 10.0)
                    ExerciseMetric.WEIGHT -> Format.kg(abs(delta))
                    ExerciseMetric.VOLUME -> Format.volume(abs(delta))
                }
                Text(
                    text = "$sign$absFormatted kg ตั้งแต่ ${formatShortDate(firstTime)}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = if (delta >= 0) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}
