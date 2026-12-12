package com.chayakorn.workoutlog.ui.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.domain.ExerciseLibraryStat
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.NumberField
import com.chayakorn.workoutlog.ui.common.SubScreenHeader
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlinx.coroutines.launch

/** คลังท่า: รายการท่าทั้งหมด เพิ่ม/แก้ไข/ลบ */
@Composable
fun ExerciseLibraryScreen(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onCreateExercise: () -> Unit,
    viewModel: ExerciseLibraryViewModel = viewModel(),
) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val archived by viewModel.archivedExercises.collectAsStateWithLifecycle()
    val statsByExercise by viewModel.statsByExercise.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedGroupName by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var toRemove by remember { mutableStateOf<Exercise?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    val activeList = exercises.orEmpty()
    val availableGroups = remember(activeList) {
        val present = activeList.mapTo(HashSet()) { it.primaryGroup }
        MuscleGroup.entries.filter { it in present }
    }
    val selectedGroup = selectedGroupName?.let { name ->
        availableGroups.firstOrNull { it.name == name }
    }
    LaunchedEffect(availableGroups, selectedGroupName) {
        if (selectedGroupName != null && selectedGroup == null) {
            selectedGroupName = null
        }
    }

    val filtered = remember(activeList, searchQuery, selectedGroup) {
        val q = searchQuery.trim()
        activeList.filter { ex ->
            (q.isEmpty() || ex.name.contains(q, ignoreCase = true)) &&
                (selectedGroup == null || ex.primaryGroup == selectedGroup)
        }
    }
    val grouped = remember(filtered) {
        MuscleGroup.entries.mapNotNull { group ->
            val items = filtered.filter { it.primaryGroup == group }
            if (items.isEmpty()) null else group to items
        }
    }

    val overline = when {
        exercises == null -> " "
        archived.isNotEmpty() -> "${activeList.size} ท่า · ซ่อน ${archived.size}"
        else -> "${activeList.size} ท่า"
    }

    Scaffold(
        topBar = {
            SubScreenHeader(
                overline = overline,
                title = "คลังท่า",
                onBack = onBack,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateExercise,
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("ท่าใหม่") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize(),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ค้นหาชื่อท่า") },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "ล้างคำค้น",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 4.dp),
            )

            if (availableGroups.isNotEmpty()) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.surfaceContainerHigh,
                    labelColor = colors.onSurfaceVariant,
                    selectedContainerColor = colors.primaryContainer,
                    selectedLabelColor = colors.onPrimaryContainer,
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    item(key = "all") {
                        val isSelected = selectedGroup == null
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedGroupName = null },
                            label = { Text("ทั้งหมด", maxLines = 1, softWrap = false) },
                            colors = chipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = colors.outlineVariant,
                                selectedBorderColor = colors.primary.copy(alpha = 0.5f),
                            ),
                        )
                    }
                    items(availableGroups, key = { it.name }) { group ->
                        val isSelected = selectedGroup == group
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedGroupName = if (isSelected) null else group.name
                            },
                            label = { Text(group.thaiLabel(), maxLines = 1, softWrap = false) },
                            colors = chipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = colors.outlineVariant,
                                selectedBorderColor = colors.primary.copy(alpha = 0.5f),
                            ),
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = 4.dp,
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (exercises != null && grouped.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            if (activeList.isEmpty()) "ยังไม่มีท่าในคลัง กด \"ท่าใหม่\" เพื่อเพิ่ม"
                            else "ไม่พบท่าที่ตรงกับเงื่อนไข",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }
                grouped.forEach { (group, groupExercises) ->
                    item(key = "header-${group.name}") {
                        Text(
                            group.thaiLabel(),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                        )
                    }
                    items(groupExercises, key = { it.id }) { ex ->
                        ExerciseLibraryCard(
                            exercise = ex,
                            stat = statsByExercise[ex.id],
                            onClick = { onOpenExercise(ex.id) },
                            onDelete = { toRemove = ex },
                        )
                    }
                }
                if (archived.isNotEmpty()) {
                    item(key = "archived-section") {
                        WorkoutCard(
                            containerColor = colors.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        ) {
                            Column {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { showArchived = !showArchived }
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "ท่าที่ซ่อนไว้ (${archived.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        if (showArchived) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = if (showArchived) "ซ่อนรายการ" else "แสดงรายการ",
                                        tint = colors.onSurfaceVariant,
                                    )
                                }
                                if (showArchived) {
                                    archived.forEach { ex ->
                                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    ex.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = colors.onSurfaceVariant,
                                                )
                                                if (ex.targetMuscle.isNotBlank()) {
                                                    Text(
                                                        ex.targetMuscle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                                    )
                                                }
                                            }
                                            TextButton(onClick = {
                                                viewModel.unarchive(ex) {
                                                    scope.launch { snackbar.showSnackbar("กู้คืนท่า \"${ex.name}\" แล้ว") }
                                                }
                                            }) { Text("กู้คืน") }
                                        }
                                    }
                                }
                            }
                        }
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
                viewModel.remove(ex) { isArchived ->
                    scope.launch { snackbar.showSnackbar(if (isArchived) "ซ่อนท่าแล้ว (ประวัติยังอยู่)" else "ลบท่าแล้ว") }
                }
            },
            onDismiss = { toRemove = null },
        )
    }
}

@Composable
private fun ExerciseLibraryCard(
    exercise: Exercise,
    stat: ExerciseLibraryStat?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val lastText = if (stat?.lastWeightKg != null && stat.lastReps != null) {
        "ล่าสุด ${Format.kg(stat.lastWeightKg)} kg × ${stat.lastReps}"
    } else {
        "ยังไม่เคยเล่น"
    }
    val e1rmText = stat?.bestE1rm?.let { "e1RM ${Math.round(it)}" } ?: "—"

    WorkoutCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(muscleDotColor(exercise.primaryGroup)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (exercise.equipment.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            exercise.equipment,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        lastText,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        e1rmText,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = if (stat?.bestE1rm != null) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (stat?.bestE1rm != null) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "ลบท่า",
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}

private fun MuscleGroup.thaiLabel(): String = when (this) {
    MuscleGroup.CHEST -> "อก"
    MuscleGroup.BACK -> "หลัง"
    MuscleGroup.SHOULDERS -> "ไหล่"
    MuscleGroup.BICEPS -> "ไบเซ็ป"
    MuscleGroup.TRICEPS -> "ไตรเซ็ป"
    MuscleGroup.QUADS -> "ต้นขาหน้า"
    MuscleGroup.HAMSTRINGS -> "ต้นขาหลัง"
    MuscleGroup.GLUTES -> "ก้น"
    MuscleGroup.ADDUCTORS -> "ขาด้านใน"
    MuscleGroup.CALVES -> "น่อง"
    MuscleGroup.ABS -> "หน้าท้อง"
}

@Composable
private fun muscleDotColor(group: MuscleGroup): Color {
    val colors = MaterialTheme.colorScheme
    return when (group) {
        MuscleGroup.CHEST -> colors.primary
        MuscleGroup.BACK -> colors.secondary
        MuscleGroup.SHOULDERS -> Color(0xFFFFB74D)
        MuscleGroup.BICEPS -> Color(0xFF7986CB)
        MuscleGroup.TRICEPS -> Color(0xFFBA68C8)
        MuscleGroup.QUADS -> Color(0xFF4FC3F7)
        MuscleGroup.HAMSTRINGS -> Color(0xFF4DB6AC)
        MuscleGroup.GLUTES -> Color(0xFFF06292)
        MuscleGroup.ADDUCTORS -> Color(0xFFA1887F)
        MuscleGroup.CALVES -> Color(0xFF81C784)
        MuscleGroup.ABS -> colors.error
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
            SubScreenHeader(
                overline = "คลังท่า",
                title = if (viewModel.isNew) "ท่าใหม่" else "แก้ไขท่า",
                onBack = onDone,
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
