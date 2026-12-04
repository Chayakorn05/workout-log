package com.chayakorn.workoutlog.ui.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.RoutineSummary
import com.chayakorn.workoutlog.domain.RoutineRotation
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens

/** แท็บ Routines: รายการตารางฝึก (requirement ข้อ 3.4) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesScreen(
    onOpenRoutine: (Long) -> Unit,
    onOpenLibrary: () -> Unit,
    viewModel: RoutinesViewModel = viewModel(),
) {
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val rotation by viewModel.rotation.collectAsStateWithLifecycle()
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Routine?>(null) }

    val availableForRotation = remember(routines, rotation) {
        val inRotationIds = rotation.map { it.id }.toSet()
        routines.orEmpty().map { it.routine }.filterNot { it.id in inRotationIds }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Routines") },
                actions = {
                    TextButton(onClick = onOpenLibrary) {
                        Icon(Icons.AutoMirrored.Outlined.LibraryBooks, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("คลังท่า")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("ตารางใหม่") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            val list = routines
            if (list != null && list.isNotEmpty()) {
                item(key = "rotation_section") {
                    RotationSectionCard(
                        rotation = rotation,
                        availableToAdd = availableForRotation,
                        onAdd = viewModel::addToRotation,
                        onMoveUp = { index -> viewModel.moveInRotation(index, -1) },
                        onMoveDown = { index -> viewModel.moveInRotation(index, +1) },
                        onRemove = viewModel::removeFromRotation,
                    )
                }
            }
            if (list != null && list.isEmpty()) {
                item {
                    Text(
                        "ยังไม่มีตารางฝึก กด \"ตารางใหม่\" เพื่อสร้าง",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 32.dp),
                    )
                }
            }
            items(list.orEmpty(), key = { it.routine.id }) { summary ->
                RoutineCard(
                    summary = summary,
                    onOpen = { onOpenRoutine(summary.routine.id) },
                    onSetActive = { viewModel.setActive(summary.routine.id) },
                    onDelete = { toDelete = summary.routine },
                )
            }
        }
    }

    if (showCreate) {
        CreateRoutineDialog(
            onCreate = { name -> viewModel.createRoutine(name) { id -> onOpenRoutine(id) } },
            onDismiss = { showCreate = false },
        )
    }
    toDelete?.let { routine ->
        ConfirmDialog(
            title = "ลบตาราง \"${routine.name}\"?",
            message = "ลบเฉพาะแม่แบบตารางฝึก ประวัติการซ้อมที่บันทึกไว้แล้วยังอยู่ครบ",
            confirmLabel = "ลบ",
            onConfirm = { viewModel.deleteRoutine(routine) },
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
private fun RotationSectionCard(
    rotation: List<Routine>,
    availableToAdd: List<Routine>,
    onAdd: (Long) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemove: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var addMenuOpen by remember { mutableStateOf(false) }

    WorkoutCard(
        containerColor = colors.surfaceContainerHigh,
        borderColor = if (rotation.size >= 2) colors.primary.copy(alpha = 0.35f) else colors.outlineVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Filled.Repeat,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text("รอบการสลับตาราง", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "แอปจะเลือกตารางถัดไปให้อัตโนมัติตามลำดับเมื่อจบแต่ละรอบ",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (rotation.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                rotation.forEachIndexed { index, routine ->
                    if (index > 0) {
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                RoutineRotation.labelFor(index + 1),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            routine.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onMoveUp(index) }, enabled = index > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "เลื่อนขึ้น")
                        }
                        IconButton(onClick = { onMoveDown(index) }, enabled = index < rotation.lastIndex) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "เลื่อนลง")
                        }
                        IconButton(onClick = { onRemove(routine.id) }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "เอาออกจากรอบสลับ",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (rotation.size < 2) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "ต้องมีอย่างน้อย 2 ตารางจึงจะเริ่มสลับ (ตอนนี้ยังใช้ตารางหลักตามปกติ)",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box {
                OutlinedButton(
                    onClick = { addMenuOpen = true },
                    enabled = availableToAdd.isNotEmpty(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("เพิ่มเข้ารอบ")
                }
                DropdownMenu(
                    expanded = addMenuOpen,
                    onDismissRequest = { addMenuOpen = false },
                ) {
                    availableToAdd.forEach { routine ->
                        DropdownMenuItem(
                            text = { Text(routine.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                addMenuOpen = false
                                onAdd(routine.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineCard(summary: RoutineSummary, onOpen: () -> Unit, onSetActive: () -> Unit, onDelete: () -> Unit) {
    val routine = summary.routine
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    WorkoutCard(
        containerColor = if (routine.isActive) colors.surfaceContainerHigh else colors.surfaceContainer,
        borderColor = if (routine.isActive) colors.primary.copy(alpha = 0.35f) else colors.outlineVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val rotationOrder = routine.rotationOrder
                if (routine.isActive || rotationOrder != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 2.dp),
                    ) {
                        if (routine.isActive) {
                            Text("ตารางหลัก", style = MaterialTheme.typography.bodySmall, color = colors.primary)
                        }
                        if (rotationOrder != null) {
                            Surface(
                                color = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    "รอบ ${RoutineRotation.labelFor(rotationOrder)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                Text(routine.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${summary.exerciseCount} ท่า" + if (routine.description.isNotBlank()) " · ${routine.description}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
                if (!routine.isActive) {
                    AssistChip(onClick = onSetActive, label = { Text("ตั้งเป็นตารางหลัก") }, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "ตัวเลือก") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("แก้ไข") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                        onClick = { menuOpen = false; onOpen() },
                    )
                    DropdownMenuItem(
                        text = { Text("ลบ", color = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateRoutineDialog(onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ตารางฝึกใหม่") },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("ชื่อตาราง") }, singleLine = true)
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name); onDismiss() }, enabled = name.isNotBlank()) { Text("สร้าง") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } },
    )
}
