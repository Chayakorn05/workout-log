package com.chayakorn.workoutlog.ui.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.NumberField
import com.chayakorn.workoutlog.ui.common.workoutTopBarColors
import com.chayakorn.workoutlog.ui.theme.Dimens
import kotlinx.coroutines.launch

/** คลังท่า: รายการท่าทั้งหมด เพิ่ม/แก้ไข/ลบ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseLibraryScreen(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onCreateExercise: () -> Unit,
    viewModel: ExerciseLibraryViewModel = viewModel(),
) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val archived by viewModel.archivedExercises.collectAsStateWithLifecycle()
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var toRemove by remember { mutableStateOf<Exercise?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "กลับ") } },
                title = { Text("คลังท่า") },
                colors = workoutTopBarColors(),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateExercise,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("ท่าใหม่") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            items(exercises.orEmpty(), key = { it.id }) { ex ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenExercise(ex.id) }
                        .padding(start = Dimens.ScreenPadding, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(ex.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOf(ex.targetMuscle, ex.equipment).filter { it.isNotBlank() }.joinToString(" · ") +
                                " · พัก ${ex.defaultRestSeconds} วิ · +${Format.kg(ex.defaultIncrementKg)} kg",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { toRemove = ex }) {
                        Icon(Icons.Filled.Delete, contentDescription = "ลบท่า", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider()
            }
            if (archived.isNotEmpty()) {
                item(key = "archived-header") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { showArchived = !showArchived }
                            .padding(horizontal = Dimens.ScreenPadding, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "ท่าที่ซ่อนไว้ (${archived.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (showArchived) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showArchived) "ซ่อนรายการ" else "แสดงรายการ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider()
                }
                if (showArchived) {
                    items(archived, key = { "archived-${it.id}" }) { ex ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = Dimens.ScreenPadding, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    ex.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    ex.targetMuscle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                            }
                            TextButton(onClick = {
                                viewModel.unarchive(ex) {
                                    scope.launch { snackbar.showSnackbar("กู้คืนท่า \"${ex.name}\" แล้ว") }
                                }
                            }) { Text("กู้คืน") }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    toRemove?.let { ex ->
        ConfirmDialog(
            title = "ลบท่า \"${ex.name}\"?",
            message = "ท่าจะถูกเอาออกจากทุกตารางฝึก ถ้าเคยบันทึกเซ็ตของท่านี้แล้ว แอปจะซ่อนท่าไว้แทนการลบ เพื่อให้ประวัติยังอยู่ครบ",
            confirmLabel = "ลบ",
            onConfirm = {
                viewModel.remove(ex) { archived ->
                    scope.launch { snackbar.showSnackbar(if (archived) "ซ่อนท่าแล้ว (ประวัติยังอยู่)" else "ลบท่าแล้ว") }
                }
            },
            onDismiss = { toRemove = null },
        )
    }
}

/** สร้าง / แก้ไขท่า */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditorScreen(onDone: () -> Unit, viewModel: ExerciseEditorViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form = state.form

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "กลับ") } },
                title = { Text(if (viewModel.isNew) "ท่าใหม่" else "แก้ไขท่า") },
                colors = workoutTopBarColors(),
            )
        },
        bottomBar = {
            Button(
                onClick = { viewModel.save(onDone) },
                enabled = !state.saving && !state.isLoading,
                modifier = Modifier.navigationBarsPadding().imePadding().padding(Dimens.ScreenPadding).fillMaxWidth().height(56.dp),
            ) { Text("บันทึก", style = MaterialTheme.typography.titleMedium) }
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                form.name, { v -> viewModel.onChange { it.copy(name = v) } },
                label = { Text("ชื่อท่า") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Text("กลุ่มกล้ามเนื้อหลัก (ใช้นับ Effective Sets)", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MuscleGroup.entries.forEach { group ->
                    FilterChip(
                        selected = form.primaryGroup == group,
                        onClick = {
                            viewModel.onChange {
                                it.copy(
                                    primaryGroup = group,
                                    secondaryGroup = if (it.secondaryGroup == group) null else it.secondaryGroup,
                                )
                            }
                        },
                        label = { Text(group.displayName) },
                    )
                }
            }
            Text("กลุ่มกล้ามเนื้อรอง (ไม่บังคับ · นับ 0.5 เซ็ต)", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = form.secondaryGroup == null,
                    onClick = { viewModel.onChange { it.copy(secondaryGroup = null) } },
                    label = { Text("ไม่มี") },
                )
                MuscleGroup.entries.filter { it != form.primaryGroup }.forEach { group ->
                    FilterChip(
                        selected = form.secondaryGroup == group,
                        onClick = {
                            viewModel.onChange {
                                it.copy(secondaryGroup = if (it.secondaryGroup == group) null else group)
                            }
                        },
                        label = { Text(group.displayName) },
                    )
                }
            }
            OutlinedTextField(
                form.targetMuscle, { v -> viewModel.onChange { it.copy(targetMuscle = v) } },
                label = { Text("กล้ามเนื้อเป้าหมาย (ข้อความ)") }, placeholder = { Text("เช่น Upper Chest") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                form.equipment, { v -> viewModel.onChange { it.copy(equipment = v) } },
                label = { Text("อุปกรณ์") }, placeholder = { Text("เช่น Barbell, Machine") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(
                    form.increment, { v -> viewModel.onChange { it.copy(increment = v) } },
                    "เพิ่มต่อรอบ (kg)", Modifier.weight(1f), decimal = true,
                )
                NumberField(form.rest, { v -> viewModel.onChange { it.copy(rest = v) } }, "พัก (วินาที)", Modifier.weight(1f))
            }
            Text(
                "แนะนำ: ท่าช่วงล่าง +5 kg, ท่าช่วงบน +2.5 kg",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                form.formNotes, { v -> viewModel.onChange { it.copy(formNotes = v) } },
                label = { Text("คำแนะนำฟอร์ม") }, minLines = 3, modifier = Modifier.fillMaxWidth(),
            )
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
