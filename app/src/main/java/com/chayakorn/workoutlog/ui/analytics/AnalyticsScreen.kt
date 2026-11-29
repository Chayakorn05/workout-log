package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.E1rmPoint
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlin.math.abs

/** แท็บ Analytics: กราฟ e1RM รายท่า + Effective Sets รายสัปดาห์ต่อกลุ่มกล้ามเนื้อ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshWeek()
        onPauseOrDispose { }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Analytics") }) }) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            item { StrengthCard(state, viewModel::selectExercise) }
            item { VolumeCard(state, viewModel::shiftWeek) }
        }
    }
}

@Composable
private fun ChartCard(content: @Composable () -> Unit) {
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

// ---------------------------------------------------------------------------
// e1RM

@Composable
private fun StrengthCard(state: AnalyticsUiState, onSelect: (Long) -> Unit) {
    var selectedPoint by rememberSaveable(state.selectedExerciseId) { mutableStateOf<Int?>(null) }
    var showTable by rememberSaveable { mutableStateOf(false) }
    val points = state.trend

    ChartCard {
        Text("พัฒนาการความแข็งแรง (e1RM)", style = MaterialTheme.typography.titleMedium)
        Text(
            "Estimated 1RM = น้ำหนัก × (1 + ครั้ง ÷ 30) · ค่าดีที่สุดของแต่ละรอบ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!state.isLoading && state.exercises.isEmpty()) {
            EmptyText("ยังไม่มีข้อมูล จบการซ้อมอย่างน้อย 1 รอบแล้วกราฟจะขึ้นที่นี่")
            return@ChartCard
        }

        // ตัวเลือกท่า (เลื่อนแนวนอน)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            items(state.exercises, key = { it.id }) { ex ->
                FilterChip(
                    selected = ex.id == state.selectedExerciseId,
                    onClick = { onSelect(ex.id) },
                    label = { Text(ex.name) },
                )
            }
        }

        if (points.isEmpty()) {
            EmptyText("ท่านี้ยังไม่มีเซ็ตที่คำนวณ e1RM ได้ (ต้องไม่เกิน 12 ครั้ง)")
            return@ChartCard
        }

        // ตัวเลขเด่น: ค่าล่าสุด หรือจุดที่เลือก
        val shown = selectedPoint?.let { points.getOrNull(it) } ?: points.last()
        HeadlineValue(shown, Analytics.e1rmChange(points).takeIf { selectedPoint == null }, points.first().sessionStartedAt)

        E1rmLineChart(points, selectedPoint, onSelect = { selectedPoint = it }, modifier = Modifier.padding(top = 8.dp))
        Text(
            "แตะหรือลากบนกราฟเพื่อดูแต่ละรอบ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // มุมมองตาราง (เข้าถึงได้โดยไม่ต้องอ่านกราฟ)
        TextButton(onClick = { showTable = !showTable }) { Text(if (showTable) "ซ่อนตาราง" else "ดูเป็นตาราง") }
        if (showTable) TrendTable(points)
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
                    color = colors.onSurfaceVariant,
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
// Effective Sets รายสัปดาห์

@Composable
private fun VolumeCard(state: AnalyticsUiState, onShiftWeek: (Int) -> Unit) {
    ChartCard {
        Text("Effective Sets รายสัปดาห์", style = MaterialTheme.typography.titleMedium)
        Text(
            "นับ Working Set ที่ RIR ≤ 3 · กลุ่มหลัก = 1 เซ็ต, กลุ่มรอง = 0.5 เซ็ต · แถบจาง = เป้า 10–20 เซ็ต/สัปดาห์",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // เลือกสัปดาห์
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

@Composable
private fun EmptyText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 16.dp),
    )
}
