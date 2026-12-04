package com.chayakorn.workoutlog.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.domain.ProgressionAlert
import com.chayakorn.workoutlog.domain.RoutineRotation
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular

/** หน้า Home (requirement ข้อ 3.1) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenWorkout: (sessionId: Long) -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshWeek()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Workout Log") },
                actions = {
                    IconButton(onClick = onOpenAbout) {
                        Icon(Icons.Outlined.Info, contentDescription = "เกี่ยวกับแอป")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            item {
                RoutineCard(
                    state = state,
                    onStartWorkout = { viewModel.startOrResume(onOpenWorkout) },
                    onSelectRoutine = viewModel::selectRoutineForNextSession,
                )
            }
            item { WeeklySummaryRow(state) }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineCard(
    state: HomeUiState,
    onStartWorkout: () -> Unit,
    onSelectRoutine: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val resuming = state.unfinishedSession != null
    var pickerOpen by remember { mutableStateOf(false) }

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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            if (state.isRotationActive) Icons.Filled.Repeat else Icons.Outlined.FitnessCenter,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            if (state.isRotationActive) "รอบสลับ" else "ตารางหลัก",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                if (!resuming && state.isOverridden) {
                    Surface(
                        color = colors.surfaceContainerHighest,
                        contentColor = colors.secondary,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.secondary.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            "เปลี่ยนเฉพาะรอบนี้",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                if (state.weeklyStreak > 0) {
                    Surface(
                        color = colors.surfaceContainerHighest,
                        contentColor = colors.onSurface,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            "🔥 ซ้อมต่อเนื่อง ${state.weeklyStreak} สัปดาห์",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            if (state.isRotationActive) {
                Spacer(Modifier.height(10.dp))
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (state.routine != null) {
                    Text(
                        "${state.exerciseCount} ท่า",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                // ปุ่มเล็กเปลี่ยนตารางชั่วคราวเฉพาะการเริ่มรอบนี้ (ไม่บันทึก DB)
                if (!resuming && state.allRoutines.size >= 2) {
                    Box {
                        TextButton(
                            onClick = { pickerOpen = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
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
                Text(if (resuming) "ซ้อมต่อ" else "Start Workout", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

/** ย่อชื่อตารางถ้ายาวเกินไปเพื่อแสดงในแถบลำดับรอบสลับ */
private fun shortenRoutineName(name: String, maxChars: Int = 14): String {
    val trimmed = name.trim()
    return if (trimmed.length <= maxChars) trimmed else trimmed.take(maxChars - 1).trimEnd() + "…"
}

@Composable
private fun WeeklySummaryRow(state: HomeUiState) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        StatCard(
            label = "ซ้อมสัปดาห์นี้",
            value = state.sessionsThisWeek.toString(),
            unit = "ครั้ง",
            icon = Icons.Outlined.CalendarToday,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatCard(
            label = "Effective Sets",
            value = state.effectiveSetsThisWeek.toString(),
            unit = "เซ็ต",
            icon = Icons.Outlined.Bolt,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    unit: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    value,
                    style = MaterialTheme.typography.headlineMedium.tabular(),
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    unit,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
    }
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
