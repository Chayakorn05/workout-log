package com.chayakorn.workoutlog.ui.routines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.RoutineTargets
import com.chayakorn.workoutlog.domain.TargetForm
import com.chayakorn.workoutlog.ui.common.AnimatedNumberText
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.NumberField
import com.chayakorn.workoutlog.ui.common.ResponsiveValueUnit
import com.chayakorn.workoutlog.ui.common.SubScreenHeader
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.util.Locale

/** แก้ไขตารางฝึก: ชื่อ, ลำดับท่า, เป้าหมายรายท่า, เพิ่ม/ลบท่า */
@Composable
fun RoutineEditorScreen(
    onBack: () -> Unit,
    onCreateExercise: () -> Unit,
    viewModel: RoutineEditorViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showRename by rememberSaveable { mutableStateOf(false) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<RoutineExerciseWithExercise?>(null) }
    var removing by remember { mutableStateOf<RoutineExerciseWithExercise?>(null) }
    val colors = MaterialTheme.colorScheme
    val totalSets = remember(state.items) { state.items.sumOf { it.routineExercise.targetSets } }

    Scaffold(
        topBar = {
            SubScreenHeader(
                overline = "แก้ตาราง",
                title = state.routine?.name ?: "",
                onBack = onBack,
            ) {
                if (state.routine != null) {
                    IconButton(onClick = { showRename = true }) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "แก้ชื่อตาราง",
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showPicker = true },
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("เพิ่มท่า") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize(),
            contentPadding = PaddingValues(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = 4.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            state.routine?.description?.takeIf { it.isNotBlank() }?.let { desc ->
                item(key = "description") {
                    Text(
                        desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            item(key = "stats") {
                RoutineStatsRow(
                    exerciseCount = state.items.size,
                    totalTargetSets = totalSets,
                    estimatedMinutes = state.estimatedMinutes,
                )
            }
            if (!state.isLoading && state.items.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "ยังไม่มีท่าในตารางนี้ กด \"เพิ่มท่า\"",
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
            itemsIndexed(state.items, key = { _, it -> it.routineExercise.id }) { index, item ->
                RoutineExerciseRow(
                    item = item,
                    canMoveUp = index > 0,
                    canMoveDown = index < state.items.lastIndex,
                    onMoveUp = { viewModel.move(index, -1) },
                    onMoveDown = { viewModel.move(index, +1) },
                    onEdit = { editing = item },
                    onRemove = { removing = item },
                )
            }
            if (state.items.isNotEmpty()) {
                item(key = "hint") {
                    Text(
                        "แตะการ์ดเพื่อแก้ค่าเป้า",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        }
    }

    if (showRename) {
        state.routine?.let { routine ->
            RenameDialog(
                initialName = routine.name,
                initialDescription = routine.description,
                onSave = viewModel::rename,
                onDismiss = { showRename = false },
            )
        }
    }
    if (showPicker) {
        ExercisePickerSheet(
            exercises = state.availableExercises,
            onAdd = { viewModel.addExercises(it) },
            onCreateExercise = onCreateExercise,
            onDismiss = { showPicker = false },
        )
    }
    editing?.let { item ->
        TargetDialog(
            item = item,
            onSave = { targets -> viewModel.updateTargets(item.routineExercise, targets) },
            onDismiss = { editing = null },
        )
    }
    removing?.let { item ->
        ConfirmDialog(
            title = "เอา \"${item.exercise.name}\" ออกจากตาราง?",
            message = "ท่ายังอยู่ในคลังท่า และประวัติการซ้อมของท่านี้ยังอยู่ครบ",
            confirmLabel = "เอาออก",
            onConfirm = { viewModel.remove(item.routineExercise) },
            onDismiss = { removing = null },
        )
    }
}

@Composable
private fun RoutineStatsRow(
    exerciseCount: Int,
    totalTargetSets: Int,
    estimatedMinutes: Int,
) {
    val colors = MaterialTheme.colorScheme
    val valueStyle = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WorkoutCard(
            containerColor = colors.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "$exerciseCount ท่า · $totalTargetSets เซ็ต",
                    style = valueStyle,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "จำนวนท่าและเซ็ตเป้า",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (estimatedMinutes > 0) {
            WorkoutCard(
                containerColor = colors.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    ResponsiveValueUnit(
                        unit = " นาที",
                        unitStyle = valueStyle,
                        unitColor = colors.onSurface,
                        unitBottomPadding = 0.dp,
                    ) {
                        AnimatedNumberText(
                            targetValue = estimatedMinutes,
                            formatter = { "~$it" },
                            style = valueStyle,
                            color = colors.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "เวลาโดยประมาณ",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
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
private fun RoutineExerciseRow(
    item: RoutineExerciseWithExercise,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val re = item.routineExercise
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    // 3 ปุ่มขนาด 48dp รวม 144dp: บนจอ 360dp หรือ fontScale ใหญ่ ย้ายปุ่มลงแถวล่างเพื่อไม่ให้เบียดชื่อท่า
    val singleRowHeader = fontScale <= 1.15f && screenWidthDp >= 372
    WorkoutCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 14.dp,
                    end = 4.dp,
                    top = if (singleRowHeader) 8.dp else 12.dp,
                    bottom = if (singleRowHeader) 14.dp else 6.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (singleRowHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${re.position} · ${item.exercise.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    RoutineExerciseActions(
                        canMoveUp = canMoveUp,
                        canMoveDown = canMoveDown,
                        onMoveUp = onMoveUp,
                        onMoveDown = onMoveDown,
                        onRemove = onRemove,
                    )
                }
            } else {
                Text(
                    "${re.position} · ${item.exercise.name}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TargetChip(
                    label = "${re.targetSets} × ${re.minReps}–${re.maxReps}",
                    highlighted = true,
                    onClick = onEdit,
                )
                TargetChip(
                    label = "RIR ${Format.rir(re.targetRir)}",
                    highlighted = false,
                    onClick = onEdit,
                )
                TargetChip(
                    label = "พัก ${formatRestMmSs(re.restSeconds)}",
                    highlighted = false,
                    onClick = onEdit,
                )
                TargetChip(
                    label = "+${Format.kg(item.incrementKg)} kg",
                    highlighted = false,
                    onClick = onEdit,
                )
            }
            if (!singleRowHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoutineExerciseActions(
                        canMoveUp = canMoveUp,
                        canMoveDown = canMoveDown,
                        onMoveUp = onMoveUp,
                        onMoveDown = onMoveDown,
                        onRemove = onRemove,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutineExerciseActions(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
        Icon(
            Icons.Filled.KeyboardArrowUp,
            contentDescription = "เลื่อนขึ้น",
            tint = if (canMoveUp) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
        )
    }
    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = "เลื่อนลง",
            tint = if (canMoveDown) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
        )
    }
    IconButton(onClick = onRemove) {
        Icon(
            Icons.Filled.Close,
            contentDescription = "เอาออกจากตาราง",
            tint = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun TargetChip(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = if (highlighted) colors.primaryContainer else colors.surfaceContainerHighest,
        contentColor = if (highlighted) colors.onPrimaryContainer else colors.onSurfaceVariant,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) colors.primary.copy(alpha = 0.45f) else colors.outlineVariant,
        ),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

private fun formatRestMmSs(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", safe / 60, safe % 60)
}

/** แก้เป้าหมายของท่าในตารางนี้ */
@Composable
private fun TargetDialog(item: RoutineExerciseWithExercise, onSave: (RoutineTargets) -> Unit, onDismiss: () -> Unit) {
    val initial = remember(item.routineExercise.id) { TargetForm.from(item.routineExercise) }
    var form by remember(item.routineExercise.id) { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.exercise.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(form.sets, { form = form.copy(sets = it) }, "จำนวนเซ็ตเป้าหมาย", Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(form.minReps, { form = form.copy(minReps = it) }, "ครั้งต่ำสุด", Modifier.weight(1f))
                    NumberField(form.maxReps, { form = form.copy(maxReps = it) }, "ครั้งสูงสุด", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(form.rir, { form = form.copy(rir = it) }, "RIR เป้าหมาย", Modifier.weight(1f), decimal = true)
                    NumberField(form.rest, { form = form.copy(rest = it) }, "พัก (วินาที)", Modifier.weight(1f))
                }
                NumberField(
                    form.increment, { form = form.copy(increment = it) }, "เพิ่มน้ำหนักต่อรอบ (kg)", Modifier.fillMaxWidth(),
                    decimal = true,
                    supportingText = "เว้นว่าง = ค่ามาตรฐานของท่า (${Format.kg(item.exercise.defaultIncrementKg)} kg)",
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val (targets, err) = form.validate()
                if (targets != null) { onSave(targets); onDismiss() } else error = err
            }) { Text("บันทึก") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } },
    )
}

@Composable
private fun RenameDialog(
    initialName: String,
    initialDescription: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ข้อมูลตาราง") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("ชื่อตาราง") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("คำอธิบาย") }, minLines = 2)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, description); onDismiss() }, enabled = name.isNotBlank()) { Text("บันทึก") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } },
    )
}
