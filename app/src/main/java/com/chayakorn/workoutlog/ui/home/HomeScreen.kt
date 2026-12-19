package com.chayakorn.workoutlog.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.BodyWeightInput
import com.chayakorn.workoutlog.domain.BodyWeightStats
import com.chayakorn.workoutlog.domain.DeloadAdvice
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.LatestPr
import com.chayakorn.workoutlog.domain.MovingAveragePoint
import com.chayakorn.workoutlog.domain.ProgressionAlert
import com.chayakorn.workoutlog.domain.RoutineRotation
import com.chayakorn.workoutlog.domain.WeekVolume
import com.chayakorn.workoutlog.domain.WeekDayStatus
import com.chayakorn.workoutlog.ui.common.AnimatedNumberText
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.ScreenHeader
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.rememberReducedMotion
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlin.math.abs

private val FALLBACK_DAY_LABELS = listOf("จ", "อ", "พ", "พฤ", "ศ", "ส", "อา")
private val BentoCardMinHeight = 148.dp

/** หน้า Home แบบ Bento Dashboard (requirement ข้อ 3.1) */
@Composable
fun HomeScreen(
    onOpenWorkout: (sessionId: Long) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenBodyWeightAnalytics: () -> Unit = onOpenAnalytics,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var goalDialogOpen by remember { mutableStateOf(false) }
    var weightDialogOpen by remember { mutableStateOf(false) }
    var endDeloadDialogOpen by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshWeek()
        onPauseOrDispose { }
    }

    if (goalDialogOpen) {
        WeeklyGoalDialog(
            currentGoal = state.weeklyGoal,
            onConfirm = viewModel::setWeeklyGoal,
            onDismiss = { goalDialogOpen = false },
        )
    }

    if (weightDialogOpen) {
        TodayBodyWeightDialog(
            initialWeightKg = state.latestBodyWeight?.weightKg,
            hasTodayEntry = state.hasTodayBodyWeight,
            onConfirm = viewModel::logTodayBodyWeight,
            onDismiss = { weightDialogOpen = false },
        )
    }

    if (endDeloadDialogOpen) {
        ConfirmDialog(
            title = "จบสัปดาห์ deload?",
            message = "หลังจากจบ deload แอปจะกลับไปแนะนำน้ำหนักและจำนวนเซ็ตตามปกติ",
            confirmLabel = "จบ deload",
            destructive = false,
            onConfirm = viewModel::endDeload,
            onDismiss = { endDeloadDialogOpen = false },
        )
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                overline = ThaiDates.dayAndShortDate(state.todayMillis),
                title = "สัปดาห์นี้",
            ) {
                IconButton(onClick = onOpenAbout) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = "เกี่ยวกับแอป",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = 4.dp,
                bottom = Dimens.ScreenPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            item { WeekStrip(state.weekDays) }
            item {
                RoutineHeroCard(
                    state = state,
                    onStartWorkout = { viewModel.startOrResume(onOpenWorkout) },
                    onSelectRoutine = viewModel::selectRoutineForNextSession,
                )
            }
            if (state.isDeloadActive) {
                item {
                    DeloadActiveCard(
                        daysRemaining = state.deloadDaysRemaining,
                        onEndDeload = { endDeloadDialogOpen = true },
                    )
                }
            } else if (state.deloadAdvice.shouldDeload) {
                item {
                    DeloadRecommendationCard(
                        advice = state.deloadAdvice,
                        onStartDeload = viewModel::startDeload,
                        onSnooze = viewModel::snoozeDeload,
                    )
                }
            }
            item {
                BentoGrid(
                    state = state,
                    onOpenGoalDialog = { goalDialogOpen = true },
                    onOpenAnalytics = onOpenAnalytics,
                )
            }
            item {
                BodyWeightHomeCard(
                    state = state,
                    onOpenLogDialog = { weightDialogOpen = true },
                    onOpenGraph = onOpenBodyWeightAnalytics,
                )
            }
            if (!state.isDeloadActive) {
                item {
                    Text(
                        "พร้อมเพิ่มน้ำหนักรอบหน้า",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (state.alerts.isEmpty()) {
                    item { EmptyProgressionCard() }
                } else {
                    items(state.alerts, key = { it.exerciseId }) { ProgressionAlertCard(it) }
                }
            }
        }
    }
}

/** แถบสัปดาห์ จ–อา: วงกลมเขียวมะนาวในวันที่ซ้อมจบแล้ว, ขอบเขียวมะนาวในวันนี้ */
@Composable
private fun WeekStrip(days: List<WeekDayStatus>) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(
        containerColor = colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (days.isEmpty()) {
                FALLBACK_DAY_LABELS.forEach { label ->
                    WeekDayColumn(label = label, isTrained = false, isToday = false, modifier = Modifier.weight(1f))
                }
            } else {
                days.forEach { day ->
                    WeekDayColumn(
                        label = day.shortLabel,
                        isTrained = day.isTrained,
                        isToday = day.isToday,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekDayColumn(
    label: String,
    isTrained: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) colors.primary else colors.onSurfaceVariant,
        )
        val circleModifier = when {
            isTrained -> Modifier.background(colors.primary, CircleShape)
            isToday -> Modifier
                .background(colors.surfaceContainerHighest, CircleShape)
                .border(1.5.dp, colors.primary, CircleShape)
            else -> Modifier.background(colors.surfaceContainerHighest, CircleShape)
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .then(circleModifier),
            contentAlignment = Alignment.Center,
        ) {
            if (isTrained) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** การ์ด Hero "รอบถัดไป" แสดงตารางที่กำลังจะซ้อม ข้อมูลสรุป และปุ่มเริ่มซ้อม */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineHeroCard(
    state: HomeUiState,
    onStartWorkout: () -> Unit,
    onSelectRoutine: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val resuming = state.unfinishedSession != null
    var pickerOpen by remember { mutableStateOf(false) }

    val nextLabel = state.currentRotationLabel?.let { "รอบถัดไป · $it" } ?: "รอบถัดไป"

    // การ์ดหลักแบบ Hero: ไล่เฉดเขียวมะนาวจางๆ บนพื้นผิวเข้ม
    WorkoutCard(
        borderColor = colors.primary.copy(alpha = 0.28f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.14f),
                            colors.surfaceContainerHigh,
                        )
                    )
                )
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        nextLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                    )
                    if (!resuming && state.isOverridden) {
                        Surface(
                            color = colors.surfaceContainerHighest,
                            contentColor = colors.secondary,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.secondary.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                "เปลี่ยนเฉพาะรอบนี้",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                // ปุ่มเล็กเปลี่ยนตารางชั่วคราวเฉพาะการเริ่มรอบนี้ (ไม่บันทึก DB)
                if (!resuming && state.allRoutines.size >= 2) {
                    Box {
                        TextButton(
                            onClick = { pickerOpen = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("เปลี่ยนตาราง", style = MaterialTheme.typography.labelMedium)
                        }
                        DropdownMenu(
                            expanded = pickerOpen,
                            onDismissRequest = { pickerOpen = false },
                        ) {
                            state.allRoutines.forEach { option ->
                                val isSelected = option.id == state.routine?.id
                                val orderTag = option.rotationOrder?.let { "รอบ ${RoutineRotation.labelFor(it)}" }
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                option.name,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) colors.primary else colors.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (orderTag != null) {
                                                Text(
                                                    orderTag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    },
                                    trailingIcon = if (isSelected) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, tint = colors.primary) }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        pickerOpen = false
                                        onSelectRoutine(option.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (state.isRotationActive) {
                Spacer(Modifier.height(8.dp))
                // แสดงลำดับรอบสลับ เช่น A · ชื่อตาราง → B · ชื่อตาราง โดยเน้นตารางถัดไป
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    state.rotation.forEachIndexed { index, r ->
                        if (index > 0) {
                            Text(
                                "→",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                        val isNext = r.id == state.routine?.id
                        val text = "${RoutineRotation.labelFor(index + 1)} · ${shortenRoutineName(r.name)}"
                        if (isNext) {
                            Surface(
                                color = colors.primary.copy(alpha = 0.2f),
                                contentColor = colors.primary,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        } else {
                            Text(
                                text,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                state.routine?.name ?: if (state.isLoading) "" else "ยังไม่ได้เลือกตารางฝึก",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
            )
            if (state.routine != null) {
                Spacer(Modifier.height(4.dp))
                val metaParts = buildList {
                    add("${state.exerciseCount} ท่า")
                    if (state.estimatedMinutes > 0) add("~${state.estimatedMinutes} นาที")
                    if (state.muscleGroups.isNotEmpty()) {
                        add(state.muscleGroups.joinToString(", ") { it.displayName })
                    }
                }
                Text(
                    metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(16.dp))
            if (resuming) {
                Text(
                    "มีการซ้อมที่ยังไม่จบ เริ่มเมื่อ " +
                        ThaiDates.shortDateTime(state.unfinishedSession!!.startedAt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Button(
                onClick = onStartWorkout,
                enabled = resuming || state.routine != null,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(Dimens.BigButtonHeight),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (resuming) "ซ้อมต่อ" else "เริ่มซ้อม", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

/** ย่อชื่อตารางถ้ายาวเกินไปเพื่อแสดงในแถบลำดับรอบสลับ */
private fun shortenRoutineName(name: String, maxChars: Int = 14): String {
    val trimmed = name.trim()
    return if (trimmed.length <= maxChars) trimmed else trimmed.take(maxChars - 1).trimEnd() + "…"
}

/** การ์ดแนะนำสัปดาห์ Deload เมื่อตรวจพบสัญญาณความล้าสะสมหรือความแข็งแรงตก */
@Composable
private fun DeloadRecommendationCard(
    advice: DeloadAdvice,
    onStartDeload: () -> Unit,
    onSnooze: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val reasons = remember(advice) { advice.reasons() }
    WorkoutCard(
        borderColor = colors.secondary.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.secondary.copy(alpha = 0.12f),
                            colors.surfaceContainerHigh,
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "ถึงเวลา deload?",
                style = MaterialTheme.typography.titleMedium,
                color = colors.secondary,
            )
            if (reasons.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    reasons.forEach { reason ->
                        Text(
                            "• $reason",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.onSurface,
                        )
                    }
                }
            }
            Text(
                "ลดน้ำหนัก ~60% และเซ็ตครึ่งหนึ่ง 1 สัปดาห์ ให้ร่างกายฟื้นตัว",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onStartDeload,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondary,
                        contentColor = colors.onSecondary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("เริ่ม deload 7 วัน", style = MaterialTheme.typography.labelLarge)
                }
                TextButton(
                    onClick = onSnooze,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
                ) {
                    Text("ยังไม่ตอนนี้", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** การ์ดแสดงสถานะระหว่างอยู่ในสัปดาห์ Deload */
@Composable
private fun DeloadActiveCard(
    daysRemaining: Int,
    onEndDeload: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(
        borderColor = colors.secondary.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            colors.secondary.copy(alpha = 0.14f),
                            colors.surfaceContainerHigh,
                        )
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "สัปดาห์ deload · เหลืออีก $daysRemaining วัน",
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = colors.secondary,
                )
                Text(
                    "น้ำหนักแนะนำ ~60% · เซ็ตครึ่งหนึ่ง · ไม่นับ PR",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = onEndDeload,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.secondary),
            ) {
                Text("จบ deload", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** ตาราง Bento 2×2: เป้าหมายรายสัปดาห์, Volume, PR ล่าสุด และความต่อเนื่อง */
@Composable
private fun BentoGrid(
    state: HomeUiState,
    onOpenGoalDialog: () -> Unit,
    onOpenAnalytics: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            WeeklyGoalRingCard(
                sessionsThisWeek = state.sessionsThisWeek,
                weeklyGoal = state.weeklyGoal,
                effectiveSetsThisWeek = state.effectiveSetsThisWeek,
                onClick = onOpenGoalDialog,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = BentoCardMinHeight),
            )
            WeeklyVolumeBentoCard(
                thisWeekVolumeKg = state.thisWeekVolumeKg,
                weeklyVolumes = state.weeklyVolumes,
                onClick = onOpenAnalytics,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = BentoCardMinHeight),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            LatestPrCard(
                latestPr = state.latestPr,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = BentoCardMinHeight),
            )
            StreakBentoCard(
                weeklyStreak = state.weeklyStreak,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = BentoCardMinHeight),
            )
        }
    }
}

/** การ์ดวงแหวนความคืบหน้าจำนวนครั้งซ้อมต่อสัปดาห์ (แตะเพื่อตั้งเป้า 1..7) */
@Composable
private fun WeeklyGoalRingCard(
    sessionsThisWeek: Int,
    weeklyGoal: Int,
    effectiveSetsThisWeek: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val goalReached = sessionsThisWeek >= weeklyGoal
    val targetProgress = (sessionsThisWeek.toFloat() / weeklyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val reducedMotion = rememberReducedMotion()
    var ringStarted by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { ringStarted = true }
    val animatedProgress by animateFloatAsState(
        targetValue = if (ringStarted) targetProgress else 0f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "weeklyGoalRingProgress",
    )

    WorkoutCard(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 6.dp.toPx()
                    val diameter = size.minDimension - strokePx
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)

                    drawArc(
                        color = colors.surfaceContainerHighest,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    if (animatedProgress > 0f) {
                        drawArc(
                            color = colors.primary,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }
                AnimatedNumberText(
                    targetValue = sessionsThisWeek,
                    formatter = { "$it/$weeklyGoal" },
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = if (goalReached) colors.primary else colors.onSurface,
                )
            }
            Spacer(Modifier.height(6.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "ครั้งต่อสัปดาห์",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (goalReached) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (goalReached) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                )
                AnimatedNumberText(
                    targetValue = effectiveSetsThisWeek,
                    formatter = { "Effective $it เซ็ต" },
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** การ์ด Volume สัปดาห์นี้พร้อมกราฟเส้นย่อ 8 สัปดาห์และเทียบค่าเฉลี่ย 4 สัปดาห์ */
@Composable
private fun WeeklyVolumeBentoCard(
    thisWeekVolumeKg: Double,
    weeklyVolumes: List<WeekVolume>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val changePct = Analytics.weeklyVolumeChangePercent(weeklyVolumes)
        .takeIf { thisWeekVolumeKg > 0.0 }

    WorkoutCard(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    "Volume",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedNumberText(
                        targetValue = thisWeekVolumeKg,
                        formatter = Format::compact,
                        style = MaterialTheme.typography.headlineMedium.tabular(),
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        " kg",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }

            VolumeSparkline(
                weeks = weeklyVolumes,
                modifier = Modifier.fillMaxWidth().height(28.dp),
            )

            if (changePct != null) {
                val rounded = Math.round(changePct)
                val pctText = when {
                    rounded > 0 -> "+$rounded%"
                    rounded < 0 -> "−${abs(rounded)}%"
                    else -> "0%"
                }
                Text(
                    "$pctText จากเฉลี่ย 4 สัปดาห์",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = if (rounded > 0) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    "8 สัปดาห์ล่าสุด",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** เส้น Sparkline แสดงแนวโน้ม Volume 8 สัปดาห์ล่าสุด */
@Composable
private fun VolumeSparkline(
    weeks: List<WeekVolume>,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier = modifier) {
        val pad = 3.dp.toPx()
        val plotW = (size.width - pad * 2).coerceAtLeast(1f)
        val plotH = (size.height - pad * 2).coerceAtLeast(1f)
        val hasData = weeks.size >= 2 && weeks.any { it.volumeKg > 0.0 }
        if (!hasData) {
            val y = size.height - pad
            drawLine(
                color = colors.outlineVariant,
                start = Offset(pad, y),
                end = Offset(size.width - pad, y),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            return@Canvas
        }

        val maxVol = weeks.maxOf { it.volumeKg }.coerceAtLeast(1.0)
        fun x(i: Int) = pad + (i.toFloat() / (weeks.size - 1)) * plotW
        fun y(v: Double) = pad + plotH - ((v / maxVol).toFloat().coerceIn(0f, 1f) * plotH)

        val linePath = Path().apply {
            weeks.forEachIndexed { index, week ->
                val px = x(index)
                val py = y(week.volumeKg)
                if (index == 0) moveTo(px, py) else lineTo(px, py)
            }
        }
        drawPath(
            path = linePath,
            color = colors.primary,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val lastVolume = weeks.last().volumeKg
        if (lastVolume > 0.0) {
            drawCircle(
                color = colors.primary,
                radius = 3.dp.toPx(),
                center = Offset(x(weeks.lastIndex), y(lastVolume)),
            )
        }
    }
}

/** การ์ด PR ล่าสุดข้ามทุกท่า */
@Composable
private fun LatestPrCard(
    latestPr: LatestPr?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "PR ล่าสุด",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            if (latestPr != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        latestPr.exerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${Format.kg(latestPr.weightKg)} kg × ${latestPr.reps}",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                }
                Column {
                    val deltaRounded = Math.round(latestPr.deltaE1rm * 10) / 10.0
                    Text(
                        "+${Format.kg(deltaRounded)} kg e1RM",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        ThaiDates.shortDate(latestPr.sessionStartedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "ยังไม่มี PR",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                    )
                    Text(
                        "ซ้อมท่าเดิมซ้ำแล้วทำได้ดีขึ้น",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** การ์ดแสดงจำนวนสัปดาห์ซ้อมต่อเนื่อง */
@Composable
private fun StreakBentoCard(
    weeklyStreak: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "ต่อเนื่อง",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedNumberText(
                    targetValue = weeklyStreak,
                    style = MaterialTheme.typography.headlineMedium.tabular(),
                    color = if (weeklyStreak > 0) colors.primary else colors.onSurface,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "สัปดาห์",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Text(
                if (weeklyStreak > 0) "ซ้อมทุกสัปดาห์" else "เริ่มสัปดาห์นี้เลย",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** กล่องโต้ตอบสำหรับตั้งเป้าหมายจำนวนครั้งที่ซ้อมต่อสัปดาห์ (1..7) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyGoalDialog(
    currentGoal: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember(currentGoal) { mutableIntStateOf(currentGoal) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("เป้าหมายต่อสัปดาห์") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "เลือกจำนวนครั้งที่ตั้งเป้าซ้อมในแต่ละสัปดาห์",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (AppPrefs.MIN_WEEKLY_GOAL..AppPrefs.MAX_WEEKLY_GOAL).forEach { goal ->
                        FilterChip(
                            selected = selected == goal,
                            onClick = { selected = goal },
                            label = {
                                Text(
                                    "$goal ครั้ง",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                )
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected); onDismiss() }) {
                Text("บันทึก")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ยกเลิก")
            }
        },
    )
}

/** การ์ดน้ำหนักตัวแบบเต็มความกว้างใต้ Bento 2×2 */
@Composable
private fun BodyWeightHomeCard(
    state: HomeUiState,
    onOpenLogDialog: () -> Unit,
    onOpenGraph: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val latest = state.latestBodyWeight

    WorkoutCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenLogDialog),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "น้ำหนักตัว",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                    if (!state.hasTodayBodyWeight) {
                        Surface(
                            onClick = onOpenLogDialog,
                            color = colors.primaryContainer,
                            contentColor = colors.primary,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                        ) {
                            Text(
                                "บันทึกวันนี้",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onOpenGraph,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp),
                ) {
                    Text("ดูกราฟ", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (latest == null) {
                Text(
                    "ยังไม่มีข้อมูล · แตะเพื่อบันทึกน้ำหนักวันนี้",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            AnimatedNumberText(
                                targetValue = latest.weightKg,
                                formatter = { Format.kg(BodyWeightStats.round1(it)) },
                                style = MaterialTheme.typography.headlineMedium.tabular(),
                                color = colors.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                " kg",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        state.bodyWeightWeeklyChangeKg?.let { weeklyDelta ->
                            val towardGoal = BodyWeightStats.isMovingTowardGoal(
                                weeklyChangeKg = weeklyDelta,
                                latestKg = latest.weightKg,
                                goalKg = state.goalWeightKg,
                            )
                            Text(
                                "${BodyWeightStats.formatSignedDeltaKg(weeklyDelta)}/สัปดาห์",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = if (towardGoal) colors.primary else colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        state.goalWeightKg?.let { goalKg ->
                            val remaining = BodyWeightStats.remainingToGoal(latest.weightKg, goalKg) ?: 0.0
                            val absRemaining = abs(BodyWeightStats.round1(remaining))
                            val goalText = if (absRemaining == 0.0) {
                                "เป้า ${Format.kg(goalKg)} kg · ถึงเป้าแล้ว"
                            } else {
                                "เป้า ${Format.kg(goalKg)} kg · อีก ${Format.kg(absRemaining)} kg"
                            }
                            Text(
                                goalText,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    BodyWeightSparkline(
                        points = state.bodyWeightSparkline,
                        modifier = Modifier.width(112.dp).height(42.dp),
                    )
                }
            }
        }
    }
}

/** เส้น Sparkline แนวโน้มน้ำหนักตัว (ค่าเฉลี่ย 7 วัน ในช่วง 30 วันล่าสุด) */
@Composable
private fun BodyWeightSparkline(
    points: List<MovingAveragePoint>,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier = modifier) {
        val pad = 4.dp.toPx()
        val plotW = (size.width - pad * 2).coerceAtLeast(1f)
        val plotH = (size.height - pad * 2).coerceAtLeast(1f)
        if (points.size < 2) {
            val y = size.height / 2f
            drawLine(
                color = colors.outlineVariant,
                start = Offset(pad, y),
                end = Offset(size.width - pad, y),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            if (points.size == 1) {
                drawCircle(
                    color = colors.primary,
                    radius = 3.dp.toPx(),
                    center = Offset(size.width - pad, y),
                )
            }
            return@Canvas
        }

        val dMin = points.first().epochDay
        val dMax = points.last().epochDay
        val vMin = points.minOf { it.averageKg }
        val vMax = points.maxOf { it.averageKg }
        val vSpan = (vMax - vMin).takeIf { it > 0.0 } ?: 1.0

        fun x(i: Int): Float =
            if (dMax == dMin) pad + plotW / 2f
            else pad + ((points[i].epochDay - dMin).toFloat() / (dMax - dMin).toFloat()) * plotW

        fun y(v: Double): Float =
            if (vMax == vMin) pad + plotH / 2f
            else pad + plotH - (((v - vMin) / vSpan).toFloat().coerceIn(0f, 1f) * plotH)

        val linePath = Path().apply {
            points.forEachIndexed { index, point ->
                val px = x(index)
                val py = y(point.averageKg)
                if (index == 0) moveTo(px, py) else lineTo(px, py)
            }
        }
        drawPath(
            path = linePath,
            color = colors.primary,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = colors.primary,
            radius = 3.dp.toPx(),
            center = Offset(x(points.lastIndex), y(points.last().averageKg)),
        )
    }
}

/** กล่องโต้ตอบสำหรับบันทึกน้ำหนักตัววันนี้ */
@Composable
private fun TodayBodyWeightDialog(
    initialWeightKg: Double?,
    hasTodayEntry: Boolean,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(initialWeightKg) {
        mutableStateOf(initialWeightKg?.let(Format::kg) ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasTodayEntry) "แก้ไขน้ำหนักวันนี้" else "บันทึกน้ำหนักวันนี้") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    supportingText = error?.let { msg -> { Text(msg) } },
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
                        onConfirm(parsed)
                        onDismiss()
                    } else {
                        error = msg
                    }
                }
            ) {
                Text("บันทึก")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ยกเลิก")
            }
        },
    )
}

/** การ์ดแสดงเมื่อยังไม่มีท่าที่เข้าเกณฑ์เพิ่มน้ำหนัก */
@Composable
private fun EmptyProgressionCard() {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(
        containerColor = colors.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.TrendingUp,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    "ยังไม่มีท่าที่ผ่านเกณฑ์",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "ทำครบจำนวนครั้งสูงสุดทุกเซ็ตที่ RIR ตามเป้า แล้วท่านั้นจะขึ้นที่นี่",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ProgressionAlertCard(alert: ProgressionAlert) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(
        containerColor = colors.primaryContainer,
        contentColor = colors.onSurface,
        borderColor = colors.primary.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Outlined.TrendingUp,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(alert.exerciseName, style = MaterialTheme.typography.titleMedium)
                Text(
                    alert.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPrimaryContainer,
                )
            }
        }
    }
}
