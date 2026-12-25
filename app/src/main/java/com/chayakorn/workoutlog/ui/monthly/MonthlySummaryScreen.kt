package com.chayakorn.workoutlog.ui.monthly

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.domain.DeltaText
import com.chayakorn.workoutlog.domain.ExerciseImprovement
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.MonthlyGoalReached
import com.chayakorn.workoutlog.domain.MonthlySummary
import com.chayakorn.workoutlog.domain.MonthlySummaryText
import com.chayakorn.workoutlog.ui.common.ResponsiveValueUnit
import com.chayakorn.workoutlog.ui.common.SubScreenHeader
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.time.YearMonth

/** หน้าสรุปผลการซ้อมรายเดือน พร้อมปุ่มสลับเดือนและเปรียบเทียบกับเดือนก่อนหน้า */
@Composable
fun MonthlySummaryScreen(
    onBack: () -> Unit,
    viewModel: MonthlySummaryViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshNow()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            SubScreenHeader(
                overline = null,
                title = "สรุปเดือน",
                onBack = onBack,
            )
        },
    ) { padding ->
        val summary = state.summary
        if (state.isLoading || summary == null) {
            Box(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = 4.dp,
                bottom = padding.calculateBottomPadding() + Dimens.ScreenPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            item(key = "month_header") {
                MonthSelectorHeader(
                    month = state.selectedMonth,
                    comparisonText = MonthlySummaryText.comparisonPeriod(summary),
                    canGoPrevious = state.canGoPrevious,
                    canGoNext = state.canGoNext,
                    onPrevious = viewModel::goToPreviousMonth,
                    onNext = viewModel::goToNextMonth,
                )
            }

            if (summary.isEmpty) {
                item(key = "empty") {
                    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "ไม่มีการซ้อมหรือคาร์ดิโอในเดือนนี้",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                item(key = "tiles") {
                    MonthlyStatsGrid(summary = summary)
                }
                item(key = "improvements") {
                    ImprovementsCard(improvements = summary.improvements)
                }
                if (summary.goalsReached.isNotEmpty()) {
                    item(key = "goals_reached") {
                        GoalsReachedCard(goals = summary.goalsReached)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthSelectorHeader(
    month: YearMonth,
    comparisonText: String,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPrevious,
                enabled = canGoPrevious,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "เดือนก่อนหน้า",
                )
            }
            Text(
                text = ThaiDates.month(month),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onNext,
                enabled = canGoNext,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "เดือนถัดไป",
                )
            }
        }
        Text(
            text = comparisonText,
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MonthlyStatsGrid(summary: MonthlySummary) {
    val cur = summary.current
    val prev = summary.previous
    val prevMonth = summary.previousMonth

    val sessionsValue = Format.grouped(cur.sessions.toLong())
    val volumeValue = Format.volume(cur.volumeKg)
    val prValue = Format.grouped(cur.prCount.toLong())
    val cardioValue = Format.grouped(cur.cardioMinutes.toLong())

    val sessionsDelta = MonthlySummaryText.countDelta(cur.sessions, prev?.sessions, prevMonth)
    val volumeDelta = MonthlySummaryText.volumeDelta(summary)
    val prDelta = MonthlySummaryText.countDelta(cur.prCount, prev?.prCount, prevMonth)
    val cardioDelta = MonthlySummaryText.countDelta(cur.cardioMinutes, prev?.cardioMinutes, prevMonth)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            MonthlyStatTile(
                label = "ซ้อม",
                value = sessionsValue,
                unit = "ครั้ง",
                delta = sessionsDelta,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            MonthlyStatTile(
                label = "Volume",
                value = volumeValue,
                unit = "kg",
                delta = volumeDelta,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            MonthlyStatTile(
                label = "PR",
                value = prValue,
                unit = "ครั้ง",
                delta = prDelta,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            MonthlyStatTile(
                label = "คาร์ดิโอ",
                value = cardioValue,
                unit = "นาที",
                delta = cardioDelta,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun MonthlyStatTile(
    label: String,
    value: String,
    unit: String,
    delta: DeltaText?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val spoken = buildString {
        append("$label $value $unit")
        if (delta != null) {
            append(", ")
            append(delta.text)
        }
    }
    WorkoutCard(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ResponsiveValueUnit(
                    unit = unit,
                    unitStyle = MaterialTheme.typography.bodySmall,
                    unitBottomPadding = 4.dp,
                    unitSpacing = 4.dp,
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.headlineSmall.tabular().copy(fontWeight = FontWeight.Bold),
                        color = colors.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (delta != null) {
                    Text(
                        text = delta.text,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = if (delta.isIncrease) colors.primary else colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImprovementsCard(improvements: List<ExerciseImprovement>) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "ดีขึ้นมากที่สุด",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            if (improvements.isEmpty()) {
                Text(
                    text = "เดือนนี้ยังไม่มีท่าที่ทำ e1RM สูงกว่าเดิม",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            } else {
                improvements.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = item.exerciseName,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                        Text(
                            text = MonthlySummaryText.improvementDetail(item),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = colors.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalsReachedCard(goals: List<MonthlyGoalReached>) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "ถึงเป้าแล้ว",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            goals.forEachIndexed { index, goal ->
                if (index > 0) {
                    HorizontalDivider(color = colors.outlineVariant)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = goal.exerciseName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                    Text(
                        text = MonthlySummaryText.goalReachedDetail(goal),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = colors.secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
