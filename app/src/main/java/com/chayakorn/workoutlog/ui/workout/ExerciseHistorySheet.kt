package com.chayakorn.workoutlog.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.domain.E1rmPoint
import com.chayakorn.workoutlog.domain.ExerciseHistory
import com.chayakorn.workoutlog.domain.ExerciseRecords
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.RecentSession
import com.chayakorn.workoutlog.ui.analytics.E1rmLineChart
import com.chayakorn.workoutlog.ui.analytics.formatShortDate
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular

/** Bottom Sheet แสดงสถิติส่วนตัว แนวโน้ม e1RM และรอบล่าสุดของท่าหนึ่ง */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseHistorySheet(
    exerciseName: String,
    history: ExerciseHistory?,
    onDismiss: () -> Unit,
    subtitle: String = "ประวัติและสถิติ (ไม่รวมรอบนี้)",
    trend: List<E1rmPoint>? = null,
    onEdit: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.ScreenPadding)
                    .padding(bottom = if (onEdit != null) 12.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = exerciseName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                when {
                    history == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    history.recent.isEmpty() -> {
                        Text(
                            text = "ยังไม่มีประวัติของท่านี้",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp),
                        )
                    }
                    else -> {
                        HistoryRecordRow(records = history.records)

                        if (trend != null) {
                            Surface(
                                color = colors.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "แนวโน้ม e1RM",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                    )
                                    if (trend.isEmpty()) {
                                        Text(
                                            text = "ยังไม่มีเซ็ตที่คำนวณ e1RM ได้ (ต้องไม่เกิน 12 ครั้ง)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    } else {
                                        var selectedIndex by remember(trend) { mutableStateOf<Int?>(null) }
                                        val shown = selectedIndex?.let { trend.getOrNull(it) } ?: trend.last()
                                        Text(
                                            text = "${Format.kg(Math.round(shown.e1rm * 10) / 10.0)} kg · ${Format.kg(shown.bestSet.weightKg)} kg × ${shown.bestSet.reps} · ${formatShortDate(shown.sessionStartedAt)}",
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        E1rmLineChart(
                                            points = trend,
                                            selectedIndex = selectedIndex,
                                            onSelect = { selectedIndex = it },
                                            modifier = Modifier.height(160.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = if (history.recent.size < 5) "รอบล่าสุด" else "5 รอบล่าสุด",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                        )

                        Surface(
                            color = colors.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                history.recent.forEachIndexed { index, session ->
                                    if (index > 0) {
                                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                                    }
                                    RecentSessionRow(session = session)
                                }
                            }
                        }
                    }
                }
            }

            if (onEdit != null) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.ScreenPadding)
                        .padding(top = 10.dp, bottom = 20.dp),
                ) {
                    Text("แก้ไขท่า")
                }
            }
        }
    }
}

@Composable
private fun HistoryRecordRow(records: ExerciseRecords) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HistoryStatTile(
            title = "หนักสุด",
            value = records.maxWeight?.let { "${Format.kg(it.value)} kg ×${it.set.reps}" },
            dateMillis = records.maxWeight?.sessionStartedAt,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        HistoryStatTile(
            title = "e1RM สูงสุด",
            value = records.bestE1rm?.let { "${Format.kg(Math.round(it.value * 10) / 10.0)} kg" },
            dateMillis = records.bestE1rm?.sessionStartedAt,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        HistoryStatTile(
            title = "ครั้งมากสุด",
            value = records.mostReps?.let { "${Format.kg(it.set.weightKg)} kg ×${it.set.reps}" },
            dateMillis = records.mostReps?.sessionStartedAt,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

@Composable
private fun HistoryStatTile(
    title: String,
    value: String?,
    dateMillis: Long?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value ?: "–",
                style = MaterialTheme.typography.labelLarge.tabular().copy(fontWeight = FontWeight.SemiBold),
                color = if (value != null) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (dateMillis != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = ThaiDates.shortDate(dateMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RecentSessionRow(session: RecentSession) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = ThaiDates.shortDate(session.startedAt),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (session.isDeload) {
                    Surface(
                        color = colors.secondary.copy(alpha = 0.16f),
                        contentColor = colors.secondary,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "deload",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${Format.volume(session.volumeKg)} kg",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        Text(
            text = session.sets.joinToString(" · ", transform = ::formatCompactSet),
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = colors.onSurfaceVariant,
        )
    }
}

private fun formatCompactSet(set: SetLog): String = buildString {
    append(Format.kg(set.weightKg)).append("×").append(set.reps)
    set.rir?.let { append(" @").append(Format.rir(it)) }
}
