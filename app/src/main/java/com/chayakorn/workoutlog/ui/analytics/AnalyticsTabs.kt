package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.runtime.key
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.MeasurementType
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.AnalyticsRange
import com.chayakorn.workoutlog.domain.BodyWeightChartPoint
import com.chayakorn.workoutlog.domain.BodyWeightInput
import com.chayakorn.workoutlog.domain.BodyWeightRange
import com.chayakorn.workoutlog.domain.BodyWeightStats
import com.chayakorn.workoutlog.domain.ChartDescriptions
import com.chayakorn.workoutlog.domain.ExerciseMetric
import com.chayakorn.workoutlog.domain.ExerciseRecords
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.MonthVolume
import com.chayakorn.workoutlog.domain.TrendPoint
import com.chayakorn.workoutlog.domain.WeekVolume
import com.chayakorn.workoutlog.domain.Weeks
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.OutlinedButton
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.WorkoutFilterChip
import com.chayakorn.workoutlog.ui.common.rememberReducedMotion
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs

/** แท็บย่อยภายในหน้า Analytics */
enum class AnalyticsTab(val label: String) {
    STRENGTH("ความแข็งแรง"),
    VOLUME("Volume"),
    MUSCLES("กล้ามเนื้อ"),
    BODY_WEIGHT("ร่างกาย"),
    ENERGY("แคลอรี"),
}

/** แถบเลือกช่วงเวลาหลักของหน้า Analytics (3 เดือน / 6 เดือน / ทั้งหมด) */
@Composable
fun AnalyticsRangeChips(
    selectedRange: AnalyticsRange,
    onSelectRange: (AnalyticsRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(AnalyticsRange.entries, key = { it.name }) { range ->
            val isSelected = range == selectedRange
            Surface(
                onClick = { onSelectRange(range) },
                modifier = Modifier.semantics { this.selected = isSelected },
                color = if (isSelected) colors.primary else colors.surfaceContainerHigh,
                contentColor = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                shape = RoundedCornerShape(999.dp),
                border = if (isSelected) null else BorderStroke(1.dp, colors.outline),
            ) {
                Text(
                    text = range.label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** แถบเลือกแท็บแบบเลื่อนแนวนอนได้ (ไม่ตัดคำบนหน้าจอแคบ) */
@Composable
fun AnalyticsTabChips(
    selectedTab: AnalyticsTab,
    onSelectTab: (AnalyticsTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val selectedIndex = AnalyticsTab.entries.indexOf(selectedTab)
    val reducedMotion = rememberReducedMotion()

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            val info = listState.layoutInfo
            val visibleItem = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
            val needsScroll = visibleItem == null ||
                visibleItem.offset < info.viewportStartOffset ||
                visibleItem.offset + visibleItem.size > info.viewportEndOffset
            if (needsScroll) {
                if (reducedMotion) listState.scrollToItem(selectedIndex)
                else listState.animateScrollToItem(selectedIndex)
            }
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(AnalyticsTab.entries, key = { _, tab -> tab.name }) { _, tab ->
            val isSelected = tab == selectedTab
            Surface(
                onClick = { onSelectTab(tab) },
                modifier = Modifier.semantics { this.selected = isSelected },
                color = if (isSelected) colors.primary else colors.surfaceContainerHigh,
                contentColor = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                shape = RoundedCornerShape(999.dp),
                border = if (isSelected) null else BorderStroke(1.dp, colors.outline),
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun AnalyticsContentCard(content: @Composable () -> Unit) {
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 16.dp),
    )
}

// ---------------------------------------------------------------------------
// แท็บ 1: ความแข็งแรง (e1RM / น้ำหนัก / Volume + สถิติส่วนตัว)

@Composable
fun StrengthTabContent(
    state: AnalyticsUiState,
    requestedMetric: ExerciseMetric?,
    onSelectMetric: (ExerciseMetric) -> Unit,
    selectedPoint: Int?,
    onSelectPoint: (Int?) -> Unit,
    showTable: Boolean,
    onToggleTable: () -> Unit,
    onSelectExercise: (Long) -> Unit,
    onSaveExerciseGoal: (exerciseId: Long, weightKg: Double, reps: Int) -> Unit = { _, _, _ -> },
    onDeleteExerciseGoal: (exerciseId: Long) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val activeMetric = Analytics.effectiveExerciseMetric(requestedMetric, state.trends)
    val activePoints = state.trends[activeMetric].orEmpty()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        if (!state.isLoading && state.exercises.isEmpty()) {
            AnalyticsContentCard {
                EmptyText("ยังไม่มีข้อมูล จบการซ้อมอย่างน้อย 1 รอบแล้วกราฟจะขึ้นที่นี่")
            }
            return
        }

        if (state.exercises.isNotEmpty()) {
            val listState = rememberLazyListState()
            val selectedIndex = state.exercises.indexOfFirst { it.id == state.selectedExerciseId }
            val reducedMotion = rememberReducedMotion()

            LaunchedEffect(selectedIndex, state.exercises.size) {
                if (selectedIndex >= 0) {
                    val info = listState.layoutInfo
                    val visibleItem = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
                    val needsScroll = visibleItem == null ||
                        visibleItem.offset < info.viewportStartOffset ||
                        visibleItem.offset + visibleItem.size > info.viewportEndOffset
                    if (needsScroll) {
                        if (reducedMotion) listState.scrollToItem(selectedIndex)
                        else listState.animateScrollToItem(selectedIndex)
                    }
                }
            }

            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(state.exercises, key = { it.id }) { ex ->
                    val isSelected = ex.id == state.selectedExerciseId
                    Surface(
                        onClick = { onSelectExercise(ex.id) },
                        modifier = Modifier.semantics { this.selected = isSelected },
                        color = if (isSelected) colors.primary else colors.surfaceContainerHigh,
                        contentColor = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        border = if (isSelected) null else BorderStroke(1.dp, colors.outline),
                    ) {
                        Text(
                            text = ex.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        if (!state.isLoading && state.selectedExerciseId != null) {
            // key: dialog ที่เปิดค้างของท่าเดิมต้องไม่ติดมากับท่าใหม่
            key(state.selectedExerciseId) {
                ExerciseGoalCard(
                    progress = state.selectedExerciseGoalProgress,
                    onSave = { weightKg, reps -> onSaveExerciseGoal(state.selectedExerciseId, weightKg, reps) },
                    onDelete = { onDeleteExerciseGoal(state.selectedExerciseId) },
                )
            }
        }

        AnalyticsContentCard {
            if (!state.isLoading) {
                ExerciseTrendSection(
                    trends = state.trends,
                    requestedMetric = requestedMetric,
                    onSelectMetric = onSelectMetric,
                    selectedPoint = selectedPoint,
                    onSelectPoint = onSelectPoint,
                    emptyMessage = "ไม่มีข้อมูลใน ${state.range.overline} ลองเลือกช่วงที่ยาวขึ้น",
                    goalValue = state.selectedExerciseGoalProgress?.goal?.weightKg,
                )
            }

            if (!state.isLoading && state.selectedExerciseId != null) {
                ExerciseRecordsSection(state.records, modifier = Modifier.padding(top = 12.dp))
            }

            if (activePoints.isNotEmpty()) {
                TextButton(onClick = onToggleTable) {
                    Text(if (showTable) "ซ่อนตาราง" else "ดูเป็นตาราง")
                }
                if (showTable) TrendTable(activePoints, activeMetric)
            }
        }
    }
}

/** ตาราง 2x2 แสดงสถิติส่วนตัวตลอดเวลาของท่าที่เลือก */
@Composable
private fun ExerciseRecordsSection(records: ExerciseRecords, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("สถิติส่วนตัว · ทุกช่วงเวลา", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RecordTile(
                title = "น้ำหนักสูงสุด",
                value = records.maxWeight?.let { "${Format.kg(it.value)} kg × ${it.set.reps}" },
                dateMillis = records.maxWeight?.sessionStartedAt,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            RecordTile(
                title = "e1RM สูงสุด",
                value = records.bestE1rm?.let { "${Format.kg(Math.round(it.value * 10) / 10.0)} kg" },
                dateMillis = records.bestE1rm?.sessionStartedAt,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RecordTile(
                title = "ครั้งมากสุดในเซ็ต",
                value = records.mostReps?.let { "${it.set.reps} @ ${Format.kg(it.set.weightKg)} kg" },
                dateMillis = records.mostReps?.sessionStartedAt,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            RecordTile(
                title = "Volume สูงสุดต่อรอบ",
                value = records.bestSessionVolume?.let { "${Format.volume(it.value)} kg" },
                dateMillis = records.bestSessionVolume?.sessionStartedAt,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun RecordTile(
    title: String,
    value: String?,
    dateMillis: Long?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                value ?: "–",
                style = MaterialTheme.typography.bodyMedium.tabular().copy(fontWeight = FontWeight.SemiBold),
                color = if (value != null) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (dateMillis != null) {
                Text(
                    formatShortDate(dateMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TrendTable(points: List<TrendPoint>, metric: ExerciseMetric) {
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    val middleHeader = when (metric) {
        ExerciseMetric.E1RM -> "เซ็ตที่ดีที่สุด"
        ExerciseMetric.WEIGHT -> "เซ็ตที่หนักที่สุด"
        ExerciseMetric.VOLUME -> "จำนวนเซ็ต"
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text("วันที่", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.weight(1f))
            Text(middleHeader, style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.weight(1f))
            Text(metric.label, style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.End, modifier = Modifier.width(84.dp))
        }
        HorizontalDivider()
        points.asReversed().forEach { p ->
            val middleValue = when (metric) {
                ExerciseMetric.E1RM, ExerciseMetric.WEIGHT ->
                    p.set?.let { "${Format.kg(it.weightKg)} × ${it.reps}" } ?: "–"
                ExerciseMetric.VOLUME -> "${p.setCount} เซ็ต"
            }
            val rightValue = when (metric) {
                ExerciseMetric.E1RM -> Format.kg(Math.round(p.value * 10) / 10.0)
                ExerciseMetric.WEIGHT -> Format.kg(p.value)
                ExerciseMetric.VOLUME -> Format.volume(p.value)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(formatShortDate(p.sessionStartedAt), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
                Text(middleValue, style = MaterialTheme.typography.bodyMedium.tabular(), color = colors.onSurface, modifier = Modifier.weight(1f))
                Text(
                    rightValue,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    modifier = Modifier.width(84.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// แท็บ 2: Volume ตามช่วงเวลา (รายสัปดาห์ หรือ รายเดือนเมื่อช่วง "ทั้งหมด" เกิน 26 สัปดาห์)

@Composable
fun WeeklyVolumeTabContent(
    state: AnalyticsUiState,
    selectedWeek: Int?,
    onSelectWeek: (Int?) -> Unit,
    showTable: Boolean,
    onToggleTable: () -> Unit,
) {
    val isMonthly = state.isMonthlyVolume
    val weeks = state.weeklyVolumes
    val months = state.monthlyVolumes
    val subtitleSuffix = if (isMonthly) "รายเดือน (${state.range.overline})" else state.range.overline

    AnalyticsContentCard {
        Text(
            "ยอดรวม (น้ำหนัก × ครั้ง) ของ Working Sets · $subtitleSuffix",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (isMonthly) {
            if (!state.isLoading && (months.isEmpty() || months.all { it.volumeKg <= 0.0 && it.sessions == 0 })) {
                EmptyText("ยังไม่มีข้อมูล จบการซ้อมอย่างน้อย 1 รอบแล้วกราฟจะขึ้นที่นี่")
                return@AnalyticsContentCard
            }
            if (months.isEmpty()) return@AnalyticsContentCard

            val shownIndex = selectedWeek?.takeIf { it in months.indices } ?: months.lastIndex
            val shown = months[shownIndex]
            val isCurrentMonth = shownIndex == months.lastIndex
            val changePct = Analytics.monthlyVolumeChangePercent(months)
                .takeIf { isCurrentMonth && months.last().volumeKg > 0.0 }
            val prevAvg = Analytics.previousMonthsAverage(months)
                .takeIf { isCurrentMonth }
            VolumePeriodHeadline(
                volumeKg = shown.volumeKg,
                periodLabel = ThaiDates.month(shown.month),
                sessions = shown.sessions,
                unitLabel = "เดือน",
                changePercent = changePct,
                previousAverageKg = prevAvg,
                inProgress = isCurrentMonth,
                modifier = Modifier.padding(top = 8.dp),
            )

            val monthlyDescription = remember(months) { ChartDescriptions.monthlyVolume(months) }
            VolumeBarChart(
                items = months.mapIndexed { index, month ->
                    VolumeBarItem(
                        volumeKg = month.volumeKg,
                        axisLabel = ThaiDates.shortMonth(month.month),
                        inProgress = index == months.lastIndex,
                    )
                },
                selectedIndex = selectedWeek,
                onSelect = { onSelectWeek(it) },
                contentDescription = monthlyDescription,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "แตะหรือลากบนกราฟเพื่อดูแต่ละเดือน" +
                    if (months.last().volumeKg > 0.0) " · แท่งเส้นประ = เดือนนี้ยังไม่จบ" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            TextButton(onClick = onToggleTable) {
                Text(if (showTable) "ซ่อนตาราง" else "ดูเป็นตาราง")
            }
            if (showTable) MonthlyVolumeTable(months)
        } else {
            if (!state.isLoading && (weeks.isEmpty() || weeks.all { it.volumeKg <= 0.0 && it.sessions == 0 })) {
                EmptyText(
                    if (state.range == AnalyticsRange.ALL) {
                        "ยังไม่มีข้อมูล จบการซ้อมอย่างน้อย 1 รอบแล้วกราฟจะขึ้นที่นี่"
                    } else {
                        "ไม่มีข้อมูลใน ${state.range.overline} ลองเลือกช่วงที่ยาวขึ้น"
                    }
                )
                return@AnalyticsContentCard
            }
            if (weeks.isEmpty()) return@AnalyticsContentCard

            val shownIndex = selectedWeek?.takeIf { it in weeks.indices } ?: weeks.lastIndex
            val shown = weeks[shownIndex]
            val isCurrentWeek = shownIndex == weeks.lastIndex
            val changePct = Analytics.weeklyVolumeChangePercent(weeks)
                .takeIf { isCurrentWeek && weeks.last().volumeKg > 0.0 }
            val prevAvg = Analytics.previousWeeksAverage(weeks)
                .takeIf { isCurrentWeek }
            val weekEnd = Weeks.weekOf(shown.weekStartMillis).endMillis - 1
            VolumePeriodHeadline(
                volumeKg = shown.volumeKg,
                periodLabel = "${formatShortDate(shown.weekStartMillis)} – ${formatShortDate(weekEnd)}",
                sessions = shown.sessions,
                unitLabel = "สัปดาห์",
                changePercent = changePct,
                previousAverageKg = prevAvg,
                inProgress = isCurrentWeek,
                modifier = Modifier.padding(top = 8.dp),
            )

            val weeklyDescription = remember(weeks) { ChartDescriptions.weeklyVolume(weeks) }
            WeeklyVolumeBarChart(
                weeks = weeks,
                selectedIndex = selectedWeek,
                onSelect = { onSelectWeek(it) },
                contentDescription = weeklyDescription,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "แตะหรือลากบนกราฟเพื่อดูแต่ละสัปดาห์" +
                    if (weeks.last().volumeKg > 0.0) " · แท่งเส้นประ = สัปดาห์นี้ยังไม่จบ" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            TextButton(onClick = onToggleTable) {
                Text(if (showTable) "ซ่อนตาราง" else "ดูเป็นตาราง")
            }
            if (showTable) WeeklyVolumeTable(weeks)
        }
    }
}

@Composable
private fun VolumePeriodHeadline(
    volumeKg: Double,
    periodLabel: String,
    sessions: Int,
    unitLabel: String,
    changePercent: Double?,
    previousAverageKg: Double?,
    inProgress: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Bottom, modifier = modifier) {
        Text(
            Format.volume(volumeKg),
            style = MaterialTheme.typography.headlineMedium.tabular(),
            color = colors.onSurface,
        )
        Text(
            " kg",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.padding(bottom = 2.dp)) {
            val shownPeriod = if (inProgress) "$periodLabel · ยังไม่จบ" else periodLabel
            Text(
                "$shownPeriod · $sessions รอบ",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.onSurfaceVariant,
            )
            val positivePct = changePercent?.let { Math.round(it) }?.takeIf { it > 0 }
            when {
                positivePct != null -> Text(
                    "+$positivePct% จากค่าเฉลี่ย 4 $unitLabel",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                )
                previousAverageKg != null -> Text(
                    "เฉลี่ย 4 ${unitLabel}ก่อน ${Format.compact(previousAverageKg)} kg",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MonthlyVolumeTable(months: List<MonthVolume>) {
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text("เดือน", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.weight(1f))
            Text("รอบ", style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
            Text("Volume", style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.End, modifier = Modifier.width(104.dp))
        }
        HorizontalDivider()
        months.asReversed().forEach { m ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    ThaiDates.month(m.month),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${m.sessions}",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(44.dp),
                )
                Text(
                    "${Format.volume(m.volumeKg)} kg",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    modifier = Modifier.width(104.dp),
                )
            }
        }
    }
}

@Composable
private fun WeeklyVolumeTable(weeks: List<WeekVolume>) {
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text("สัปดาห์", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.weight(1f))
            Text("รอบ", style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
            Text("Volume", style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.End, modifier = Modifier.width(104.dp))
        }
        HorizontalDivider()
        weeks.asReversed().forEach { w ->
            val end = Weeks.weekOf(w.weekStartMillis).endMillis - 1
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    "${formatShortDate(w.weekStartMillis)} – ${formatShortDate(end)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${w.sessions}",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(44.dp),
                )
                Text(
                    "${Format.volume(w.volumeKg)} kg",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    modifier = Modifier.width(104.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// แท็บ 3: กล้ามเนื้อ (Effective Sets รายสัปดาห์)

@Composable
fun MuscleSetsTabContent(
    state: AnalyticsUiState,
    onShiftWeek: (Int) -> Unit,
) {
    AnalyticsContentCard {
        Text(
            "นับ Working Set ที่ RIR ≤ 3 (ไม่ใส่ RIR ไม่ถูกนับ) · กลุ่มหลัก = 1 เซ็ต, กลุ่มรอง = 0.5 เซ็ต · แถบจาง = เป้า 10–20 เซ็ต/สัปดาห์",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
            IconButton(onClick = { onShiftWeek(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "สัปดาห์ก่อน")
            }
            Text(
                state.week?.let { "${formatShortDate(it.startMillis)} – ${formatShortDate(it.endMillis - 1)}" + if (state.weekOffset == 0) " (สัปดาห์นี้)" else "" } ?: "",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onShiftWeek(+1) }, enabled = state.weekOffset < 0) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "สัปดาห์ถัดไป")
            }
        }

        if (state.volumes.isEmpty()) {
            EmptyText("ไม่มีข้อมูลในสัปดาห์นี้")
        } else {
            MuscleVolumeBars(state.volumes)
            val within = state.volumes.count { it.effectiveSets in Analytics.WEEKLY_TARGET_MIN..Analytics.WEEKLY_TARGET_MAX }
            Text(
                "ตามเป้า $within จาก ${state.volumes.size} กลุ่ม",
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// แท็บ 4: น้ำหนักตัว (กราฟแนวโน้ม + เป้าหมาย + ประวัติ)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BodyWeightTabContent(
    state: AnalyticsUiState,
    selectedMeasurementType: MeasurementType?,
    onSelectMeasurementType: (MeasurementType?) -> Unit,
    selectedPoint: Int?,
    onSelectPoint: (Int?) -> Unit,
    onSelectRange: (BodyWeightRange) -> Unit,
    onSaveWeight: (epochDay: Long, weightKg: Double) -> Unit,
    onDeleteWeight: (epochDay: Long) -> Unit,
    onSetGoal: (Double?) -> Unit,
    onSaveMeasurement: (type: MeasurementType, epochDay: Long, valueCm: Double) -> Unit = { _, _, _ -> },
    onDeleteMeasurement: (type: MeasurementType, epochDay: Long) -> Unit = { _, _ -> },
) {
    val colors = MaterialTheme.colorScheme
    val logs = state.bodyWeights
    val latest = logs.lastOrNull()

    var addDialogOpen by remember { mutableStateOf(false) }
    var goalDialogOpen by remember { mutableStateOf(false) }
    var editEntry by remember { mutableStateOf<BodyWeightLog?>(null) }
    var pendingDeleteEntry by remember { mutableStateOf<BodyWeightLog?>(null) }

    if (addDialogOpen) {
        AddBodyWeightDialog(
            todayEpochDay = state.bodyWeightTodayEpochDay,
            logs = logs,
            onConfirm = { day, kg ->
                onSaveWeight(day, kg)
                onSelectPoint(null)
            },
            onDismiss = { addDialogOpen = false },
        )
    }

    if (goalDialogOpen) {
        GoalWeightDialog(
            currentGoal = state.goalWeightKg,
            onConfirm = onSetGoal,
            onDismiss = { goalDialogOpen = false },
        )
    }

    editEntry?.let { entry ->
        EditBodyWeightDialog(
            entry = entry,
            onConfirm = { newKg ->
                onSaveWeight(entry.epochDay, newKg)
                onSelectPoint(null)
                editEntry = null
            },
            onRequestDelete = { pendingDeleteEntry = entry },
            onDismiss = { editEntry = null },
        )
    }

    pendingDeleteEntry?.let { entry ->
        ConfirmDialog(
            title = "ลบรายการน้ำหนัก?",
            message = "ต้องการลบน้ำหนักวันที่ ${ThaiDates.dayAndShortDate(epochDayToMillis(entry.epochDay))} (${Format.kg(entry.weightKg)} kg) ใช่หรือไม่?",
            confirmLabel = "ลบ",
            onConfirm = {
                onDeleteWeight(entry.epochDay)
                onSelectPoint(null)
                editEntry = null
            },
            onDismiss = { pendingDeleteEntry = null },
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        // แถวเลือกข้อมูลในแท็บร่างกาย: น้ำหนัก + สัดส่วนร่างกาย 5 ประเภท
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WorkoutFilterChip(
                selected = selectedMeasurementType == null,
                onClick = { onSelectMeasurementType(null) },
                label = "น้ำหนัก",
            )
            MeasurementType.entries.forEach { type ->
                WorkoutFilterChip(
                    selected = selectedMeasurementType == type,
                    onClick = { onSelectMeasurementType(type) },
                    label = type.label,
                )
            }
        }

        if (selectedMeasurementType != null) {
            MeasurementTabContent(
                type = selectedMeasurementType,
                allMeasurements = state.measurements,
                todayEpochDay = state.bodyWeightTodayEpochDay,
                onSave = onSaveMeasurement,
                onDelete = onDeleteMeasurement,
            )
            return@Column
        }

        // การ์ดเป้าหมายน้ำหนักตัว
        BodyWeightGoalCard(
            latestKg = latest?.weightKg,
            goalKg = state.goalWeightKg,
            onOpenDialog = { goalDialogOpen = true },
        )

        if (logs.isEmpty()) {
            AnalyticsContentCard {
                Text(
                    "เริ่มบันทึกน้ำหนักตัวเพื่อติดตามแนวโน้มและค่าเฉลี่ย 7 วัน",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { addDialogOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("+ บันทึกน้ำหนัก")
                }
            }
            return@Column
        }

        // การ์ดกราฟและสรุป
        AnalyticsContentCard {
            val chartPoints = state.bodyWeightChartPoints
            val shown = selectedPoint?.let { chartPoints.getOrNull(it) }

            BodyWeightHeadline(
                latest = latest!!,
                selectedPoint = shown,
                weeklyChangeKg = state.bodyWeightWeeklyChangeKg,
                latestAvgKg = state.bodyWeightLatestAvgKg,
                goalWeightKg = state.goalWeightKg,
            )

            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BodyWeightRange.entries.forEach { range ->
                    WorkoutFilterChip(
                        selected = state.bodyWeightRange == range,
                        onClick = {
                            onSelectRange(range)
                            onSelectPoint(null)
                        },
                        label = range.label,
                    )
                }
            }

            if (chartPoints.isEmpty()) {
                EmptyText("ไม่มีข้อมูลในช่วง ${state.bodyWeightRange.label}")
            } else {
                BodyWeightLineChart(
                    points = chartPoints,
                    goalWeightKg = state.goalWeightKg,
                    selectedIndex = selectedPoint,
                    onSelect = { onSelectPoint(it) },
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "แตะหรือลากบนกราฟเพื่อดูแต่ละวัน · จุดจาง = รายวัน · เส้นทึบ = เฉลี่ย 7 วัน",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { addDialogOpen = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("+ บันทึกน้ำหนัก")
            }
        }

        // ประวัติรายวัน (ใหม่สุดก่อน แสดงทีละ 30 วัน)
        AnalyticsContentCard {
            var shownDays by rememberSaveable { mutableIntStateOf(30) }
            val historyDesc = logs.asReversed()
            val totalDays = historyDesc.size
            val visibleCount = shownDays.coerceAtMost(totalDays)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ประวัติการบันทึก",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                if (totalDays > 30) {
                    Text(
                        "แสดง $visibleCount จาก $totalDays วัน",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            for (index in 0 until visibleCount) {
                val entry = historyDesc[index]
                if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                // เทียบกับวันก่อนหน้าจริงในรายการเต็ม เพื่อให้แถวสุดท้ายที่แสดงยังมีส่วนต่างถูกต้อง
                val prev = historyDesc.getOrNull(index + 1)
                val delta = prev?.let { entry.weightKg - it.weightKg }
                BodyWeightHistoryRow(
                    entry = entry,
                    deltaKg = delta,
                    onClick = { editEntry = entry },
                )
            }
            if (visibleCount < totalDays) {
                OutlinedButton(
                    onClick = { shownDays += 30 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Text("ดูเพิ่ม")
                }
            }
        }
    }
}

@Composable
private fun BodyWeightHeadline(
    latest: BodyWeightLog,
    selectedPoint: BodyWeightChartPoint?,
    weeklyChangeKg: Double?,
    latestAvgKg: Double?,
    goalWeightKg: Double?,
) {
    val colors = MaterialTheme.colorScheme
    val displayWeight = selectedPoint?.weightKg ?: latest.weightKg
    val displayDay = selectedPoint?.epochDay ?: latest.epochDay
    val displayAvg = selectedPoint?.movingAvgKg ?: latestAvgKg

    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            Format.kg(displayWeight),
            style = MaterialTheme.typography.headlineMedium.tabular(),
            color = colors.onSurface,
        )
        Text(
            " kg",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.padding(bottom = 2.dp)) {
            val avgPart = displayAvg?.let { " · เฉลี่ย 7 วัน ${Format.kg(BodyWeightStats.round1(it))} kg" } ?: ""
            Text(
                "${ThaiDates.dayAndShortDate(epochDayToMillis(displayDay))}$avgPart",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.onSurfaceVariant,
            )
            if (selectedPoint == null && weeklyChangeKg != null) {
                val towardGoal = BodyWeightStats.isMovingTowardGoal(
                    weeklyChangeKg = weeklyChangeKg,
                    latestKg = latest.weightKg,
                    goalKg = goalWeightKg,
                )
                Text(
                    "${BodyWeightStats.formatSignedDeltaKg(weeklyChangeKg)}/สัปดาห์",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = if (towardGoal) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BodyWeightGoalCard(
    latestKg: Double?,
    goalKg: Double?,
    onOpenDialog: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AnalyticsContentCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    "เป้าหมายน้ำหนักตัว",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                val summaryText = when {
                    goalKg == null -> "ยังไม่ได้ตั้งเป้าหมาย"
                    latestKg == null -> "เป้าหมาย ${Format.kg(goalKg)} kg"
                    else -> {
                        val remaining = BodyWeightStats.remainingToGoal(latestKg, goalKg) ?: 0.0
                        val absRemaining = abs(BodyWeightStats.round1(remaining))
                        if (absRemaining == 0.0) {
                            "เป้าหมาย ${Format.kg(goalKg)} kg · ถึงเป้าแล้ว"
                        } else {
                            "เป้าหมาย ${Format.kg(goalKg)} kg · อีก ${Format.kg(absRemaining)} kg"
                        }
                    }
                }
                Text(
                    summaryText,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onOpenDialog,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text("ตั้งเป้า")
            }
        }
    }
}

@Composable
private fun BodyWeightHistoryRow(
    entry: BodyWeightLog,
    deltaKg: Double?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            ThaiDates.dayAndShortDate(epochDayToMillis(entry.epochDay)),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${Format.kg(entry.weightKg)} kg",
            style = MaterialTheme.typography.bodyMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            deltaKg?.let { BodyWeightStats.formatSignedDeltaKg(it) } ?: "–",
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(68.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBodyWeightDialog(
    todayEpochDay: Long,
    logs: List<BodyWeightLog>,
    onConfirm: (epochDay: Long, weightKg: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val latestWeight = logs.lastOrNull()?.weightKg
    var selectedEpochDay by remember(todayEpochDay) { mutableLongStateOf(todayEpochDay) }
    val existingForSelectedDay = logs.firstOrNull { it.epochDay == selectedEpochDay }
    var text by remember(selectedEpochDay) {
        mutableStateOf((existingForSelectedDay?.weightKg ?: latestWeight)?.let(Format::kg) ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }
    var datePickerOpen by remember { mutableStateOf(false) }

    if (datePickerOpen) {
        val todayDate = LocalDate.ofEpochDay(todayEpochDay)
        val todayUtcMillis = todayDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val selectedUtcMillis = LocalDate.ofEpochDay(selectedEpochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtcMillis
                override fun isSelectableYear(year: Int): Boolean = year <= todayDate.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                            if (picked <= todayEpochDay) {
                                selectedEpochDay = picked
                            }
                        }
                        datePickerOpen = false
                    }
                ) { Text("ตกลง") }
            },
            dismissButton = {
                TextButton(onClick = { datePickerOpen = false }) { Text("ยกเลิก") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("บันทึกน้ำหนักตัว") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { datePickerOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    val dateLabel = ThaiDates.fullDate(epochDayToMillis(selectedEpochDay))
                    Text(if (selectedEpochDay == todayEpochDay) "วันนี้ ($dateLabel)" else dateLabel)
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { next ->
                        if (BodyWeightInput.isAcceptableText(next)) {
                            text = next
                            error = null
                        }
                    },
                    label = { Text("น้ำหนัก (kg)") },
                    placeholder = { Text("เช่น 72.4") },
                    suffix = { Text("kg") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } }
                        ?: if (existingForSelectedDay != null) {
                            { Text("มีข้อมูลวันนี้แล้ว (${Format.kg(existingForSelectedDay.weightKg)} kg) · บันทึกเพื่ออัปเดต") }
                        } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val (parsed, msg) = BodyWeightInput.validate(text)
                    if (parsed != null) {
                        onConfirm(selectedEpochDay, parsed)
                        onDismiss()
                    } else {
                        error = msg
                    }
                }
            ) { Text("บันทึก") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ยกเลิก") }
        },
    )
}

@Composable
private fun EditBodyWeightDialog(
    entry: BodyWeightLog,
    onConfirm: (Double) -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(entry) { mutableStateOf(Format.kg(entry.weightKg)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("แก้ไขน้ำหนัก") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    ThaiDates.fullDate(epochDayToMillis(entry.epochDay)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { next ->
                        if (BodyWeightInput.isAcceptableText(next)) {
                            text = next
                            error = null
                        }
                    },
                    label = { Text("น้ำหนัก (kg)") },
                    suffix = { Text("kg") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = onRequestDelete,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    Text("ลบรายการนี้", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val (parsed, msg) = BodyWeightInput.validate(text)
                    if (parsed != null) {
                        onConfirm(parsed)
                    } else {
                        error = msg
                    }
                }
            ) { Text("บันทึก") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ยกเลิก") }
        },
    )
}

@Composable
private fun GoalWeightDialog(
    currentGoal: Double?,
    onConfirm: (Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(currentGoal) { mutableStateOf(currentGoal?.let(Format::kg) ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("เป้าหมายน้ำหนักตัว") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { next ->
                        if (BodyWeightInput.isAcceptableText(next)) {
                            text = next
                            error = null
                        }
                    },
                    label = { Text("น้ำหนักเป้าหมาย (kg)") },
                    placeholder = { Text("เช่น 70") },
                    suffix = { Text("kg") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (currentGoal != null) {
                    TextButton(
                        onClick = {
                            onConfirm(null)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp),
                    ) {
                        Text("ล้างเป้าหมาย", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val (parsed, msg) = BodyWeightInput.validate(text)
                    if (parsed != null) {
                        onConfirm(parsed)
                        onDismiss()
                    } else {
                        error = msg
                    }
                }
            ) { Text("บันทึก") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ยกเลิก") }
        },
    )
}
