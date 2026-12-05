package com.chayakorn.workoutlog.ui.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.RoutineExercise
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.RoutineTargets
import com.chayakorn.workoutlog.domain.TargetForm
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.NumberField
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.workoutTopBarColors
import com.chayakorn.workoutlog.ui.theme.Dimens

/** แก้ไขตารางฝึก: ชื่อ, ลำดับท่า, เป้าหมายรายท่า, เพิ่ม/ลบท่า */
@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "กลับ") }
                },
                title = {
                    Text(state.routine?.name ?: "", maxLines = 1, modifier = Modifier.clickable { showRename = true })
                },
                actions = {
                    IconButton(onClick = { showRename = true }) { Icon(Icons.Filled.Edit, contentDescription = "แก้ชื่อตาราง") }
                },
                colors = workoutTopBarColors(),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showPicker = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("เพิ่มท่า") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.routine?.description?.takeIf { it.isNotBlank() }?.let { desc ->
                item { Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (!state.isLoading && state.items.isEmpty()) {
                item {
                    Text(
                        "ยังไม่มีท่าในตารางนี้ กด \"เพิ่มท่า\"",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 24.dp),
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
        ExercisePickerDialog(
            exercises = state.availableExercises,
            onPick = { viewModel.addExercise(it) },
            onCreateNew = onCreateExercise,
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
    WorkoutCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${re.position}. ${item.exercise.name}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${re.targetSets} × ${re.minReps}–${re.maxReps} · RIR ${Format.rir(re.targetRir)} · พัก ${re.restSeconds} วิ · +${Format.kg(item.incrementKg)} kg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "เลื่อนขึ้น") }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "เลื่อนลง") }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Delete, contentDescription = "เอาออกจากตาราง", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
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
private fun ExercisePickerDialog(
    exercises: List<Exercise>,
    onPick: (Exercise) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = exercises.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("เพิ่มท่าจากคลัง") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text("ค้นหา") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 8.dp)) {
                    if (filtered.isEmpty()) {
                        item { Text("ไม่มีท่าที่ยังไม่อยู่ในตาราง", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(filtered, key = { it.id }) { ex ->
                        Column(
                            Modifier.fillMaxWidth().clickable { onPick(ex); onDismiss() }.padding(vertical = 10.dp)
                        ) {
                            Text(ex.name, style = MaterialTheme.typography.bodyLarge)
                            Text(ex.targetMuscle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); onCreateNew() }) { Text("สร้างท่าใหม่") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ปิด") } },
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
