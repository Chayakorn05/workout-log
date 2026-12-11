package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.E1rmPoint
import com.chayakorn.workoutlog.domain.ExerciseRecords
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.WeekVolume
import com.chayakorn.workoutlog.domain.Weeks
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.rememberReducedMotion
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlin.math.abs

/** แท็บย่อยภายในหน้า Analytics */
enum class AnalyticsTab(val label: String) {
    STRENGTH("ความแข็งแรง"),
    VOLUME("Volume"),
    MUSCLES("กล้ามเนื้อ"),
}

/** แถบเลือกแท็บแบบ 3 ปุ่มแบ่งส่วน */
@Composable
fun AnalyticsTabChips(
    selectedTab: AnalyticsTab,
    onSelectTab: (AnalyticsTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalyticsTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            Surface(
                onClick = { onSelectTab(tab) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { this.selected = isSelected },
                color = if (isSelected) colors.primary else colors.surfaceContainerHigh,
                contentColor = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                shape = RoundedCornerShape(999.dp),
                border = if (isSelected) null else BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
// แท็บ 1: ความแข็งแรง (e1RM + สถิติส่วนตัว)

@Composable
fun StrengthTabContent(
    state: AnalyticsUiState,
    selectedPoint: Int?,
    onSelectPoint: (Int?) -> Unit,
    showTable: Boolean,
    onToggleTable: () -> Unit,
    onSelectExercise: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val points = state.trend

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        if (!state.isLoading && state.exercises.isEmpty()) {
            AnalyticsContentCard {
                Text(
                    "Estimated 1RM = น้ำหนัก × (1 + ครั้ง ÷ 30) · ค่าดีที่สุดของแต่ละรอบ",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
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
                        border = if (isSelected) null else BorderStroke(1.dp, colors.outlineVariant),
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

        AnalyticsContentCard {
            Text(
                "Estimated 1RM = น้ำหนัก × (1 + ครั้ง ÷ 30) · ค่าดีที่สุดของแต่ละรอบ",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )

            if (!state.isLoading && points.isEmpty()) {
                EmptyText("ท่านี้ยังไม่มีเซ็ตที่คำนวณ e1RM ได้ (ต้องไม่เกิน 12 ครั้ง)")
            } else if (points.isNotEmpty()) {
                val shown = selectedPoint?.let { points.getOrNull(it) } ?: points.last()
                Spacer(Modifier.height(8.dp))
                HeadlineValue(
                    point = shown,
                    change = Analytics.e1rmChange(points).takeIf { selectedPoint == null },
                    firstTime = points.first().sessionStartedAt,
                )

                E1rmLineChart(
                    points = points,
                    selectedIndex = selectedPoint,
                    onSelect = { onSelectPoint(it) },
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "แตะหรือลากบนกราฟเพื่อดูแต่ละรอบ",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            if (!state.isLoading && state.selectedExerciseId != null) {
                ExerciseRecordsSection(state.records, modifier = Modifier.padding(top = 12.dp))
            }

            if (points.isNotEmpty()) {
                TextButton(onClick = onToggleTable) {
                    Text(if (showTable) "ซ่อนตาราง" else "ดูเป็นตาราง")
                }
                if (showTable) TrendTable(points)
            }
        }
    }
}

@Composable
private fun HeadlineValue(point: E1rmPoint, change: Double?, firstTime: Long) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            Format.kg(Math.round(point.e1rm * 10) / 10.0),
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
            Text(
                "${formatShortDate(point.sessionStartedAt)} · ${Format.kg(point.bestSet.weightKg)} kg × ${point.bestSet.reps}",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.onSurfaceVariant,
            )
            change?.let {
                val sign = if (it >= 0) "+" else "−"
                Text(
                    "$sign${Format.kg(Math.round(abs(it) * 10) / 10.0)} kg ตั้งแต่ ${formatShortDate(firstTime)}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = if (it >= 0) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** ตาราง 2x2 แสดงสถิติส่วนตัวของท่าที่เลือก */
@Composable
private fun ExerciseRecordsSection(records: ExerciseRecords, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("สถิติส่วนตัว", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                value ?: "–",
                style = MaterialTheme.typography.bodyMedium.tabular().copy(fontWeight = FontWeight.SemiBold),
                color = if (value != null) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (dateMillis != null) {
                Text(
                    formatShortDate(dateMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TrendTable(points: List<E1rmPoint>) {
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text("วันที่", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.weight(1f))
            Text("เซ็ตที่ดีที่สุด", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.weight(1f))
            Text("e1RM", style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
        }
        HorizontalDivider()
        points.asReversed().forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(formatShortDate(p.sessionStartedAt), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
                Text("${Format.kg(p.bestSet.weightKg)} × ${p.bestSet.reps}", style = MaterialTheme.typography.bodyMedium.tabular(), color = colors.onSurface, modifier = Modifier.weight(1f))
                Text(
                    Format.kg(Math.round(p.e1rm * 10) / 10.0),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(64.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// แท็บ 2: Volume รายสัปดาห์ (12 สัปดาห์ล่าสุด)

@Composable
fun WeeklyVolumeTabContent(
    state: AnalyticsUiState,
    selectedWeek: Int?,
    onSelectWeek: (Int?) -> Unit,
    showTable: Boolean,
    onToggleTable: () -> Unit,
) {
    val weeks = state.weeklyVolumes

    AnalyticsContentCard {
        Text(
            "ยอดรวม (น้ำหนัก × ครั้ง) ของ Working Sets · 12 สัปดาห์ล่าสุด",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!state.isLoading && (weeks.isEmpty() || weeks.all { it.volumeKg <= 0.0 && it.sessions == 0 })) {
            EmptyText("ยังไม่มีข้อมูล จบการซ้อมอย่างน้อย 1 รอบแล้วกราฟจะขึ้นที่นี่")
            return@AnalyticsContentCard
        }
        if (weeks.isEmpty()) return@AnalyticsContentCard

        val shownIndex = selectedWeek?.takeIf { it in weeks.indices } ?: weeks.lastIndex
        val shown = weeks[shownIndex]
        val changePct = Analytics.weeklyVolumeChangePercent(weeks)
            .takeIf { shownIndex == weeks.lastIndex && weeks.last().volumeKg > 0.0 }
        WeeklyVolumeHeadline(shown, changePct, modifier = Modifier.padding(top = 8.dp))

        WeeklyVolumeBarChart(
            weeks = weeks,
            selectedIndex = selectedWeek,
            onSelect = { onSelectWeek(it) },
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            "แตะหรือลากบนกราฟเพื่อดูแต่ละสัปดาห์",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        TextButton(onClick = onToggleTable) {
            Text(if (showTable) "ซ่อนตาราง" else "ดูเป็นตาราง")
        }
        if (showTable) WeeklyVolumeTable(weeks)
    }
}

@Composable
private fun WeeklyVolumeHeadline(
    week: WeekVolume,
    changePercent: Double?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val weekEnd = Weeks.weekOf(week.weekStartMillis).endMillis - 1
    val dateRange = "${formatShortDate(week.weekStartMillis)} – ${formatShortDate(weekEnd)}"
    Row(verticalAlignment = Alignment.Bottom, modifier = modifier) {
        Text(
            Format.volume(week.volumeKg),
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
            Text(
                "$dateRange · ${week.sessions} รอบ",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.onSurfaceVariant,
            )
            changePercent?.let { pct ->
                val rounded = Math.round(pct)
                val pctText = when {
                    rounded > 0 -> "+$rounded%"
                    rounded < 0 -> "−${abs(rounded)}%"
                    else -> "0%"
                }
                Text(
                    "$pctText จากค่าเฉลี่ย 4 สัปดาห์",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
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
                    maxLines = 1,
                    softWrap = false,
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
            "นับ Working Set ที่ RIR ≤ 3 · กลุ่มหลัก = 1 เซ็ต, กลุ่มรอง = 0.5 เซ็ต · แถบจาง = เป้า 10–20 เซ็ต/สัปดาห์",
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
