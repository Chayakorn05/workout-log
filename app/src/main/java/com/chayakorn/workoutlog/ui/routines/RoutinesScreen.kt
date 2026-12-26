package com.chayakorn.workoutlog.ui.routines

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.domain.RoutineCopy
import com.chayakorn.workoutlog.domain.RoutineRotation
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.OutlinedButton
import com.chayakorn.workoutlog.ui.common.ScreenHeader
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.WorkoutFilterChip
import com.chayakorn.workoutlog.ui.theme.Dimens

/** แท็บ Routines: รายการตารางฝึก (requirement ข้อ 3.4) */
@Composable
fun RoutinesScreen(
    onOpenRoutine: (Long) -> Unit,
    onOpenLibrary: () -> Unit,
    viewModel: RoutinesViewModel = viewModel(),
) {
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val rotation by viewModel.rotation.collectAsStateWithLifecycle()
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var copySourceId by rememberSaveable { mutableStateOf<Long?>(null) }
    var toDelete by remember { mutableStateOf<Routine?>(null) }

    val copySource = copySourceId?.let { id ->
        routines?.firstOrNull { it.summary.routine.id == id }?.summary?.routine
    }
    LaunchedEffect(routines, copySourceId) {
        if (routines != null && copySourceId != null && copySource == null) {
            copySourceId = null
        }
    }

    val availableForRotation = remember(routines, rotation) {
        val inRotationIds = rotation.map { it.id }.toSet()
        routines.orEmpty().map { it.summary.routine }.filterNot { it.id in inRotationIds }
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                overline = routines?.let { "${it.size} ตาราง" } ?: " ",
                title = "Routines",
            ) {
                TextButton(onClick = onOpenLibrary) {
                    Icon(Icons.AutoMirrored.Outlined.LibraryBooks, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("คลังท่า")
                }
            }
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
            contentPadding = PaddingValues(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, top = 4.dp, bottom = 96.dp),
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
            items(list.orEmpty(), key = { it.summary.routine.id }) { card ->
                RoutineCard(
                    card = card,
                    onOpen = { onOpenRoutine(card.summary.routine.id) },
                    onCopy = { copySourceId = card.summary.routine.id },
                    onSetActive = { viewModel.setActive(card.summary.routine.id) },
                    onDelete = { toDelete = card.summary.routine },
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
    copySource?.let { source ->
        CopyRoutineDialog(
            routine = source,
            existingNames = routines.orEmpty().map { it.summary.routine.name },
            rotationEmpty = rotation.isEmpty(),
            onCopy = { name, addToRotation, onDone ->
                viewModel.copyRoutine(source.id, name, addToRotation, onDone)
            },
            onCopied = onOpenRoutine,
            onDismiss = { copySourceId = null },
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

    if (rotation.size < 2) {
        // แบบกะทัดรัด 1 แถวเมื่อยังไม่เปิดรอบสลับ (< 2 ตาราง)
        WorkoutCard(
            containerColor = colors.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Filled.Repeat,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text("รอบการสลับตาราง", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "เพิ่มอย่างน้อย 2 ตารางเพื่อสลับอัตโนมัติ",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box {
                    TextButton(
                        onClick = { addMenuOpen = true },
                        enabled = availableToAdd.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 34.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("เพิ่มเข้ารอบ", style = MaterialTheme.typography.labelMedium)
                    }
                    DropdownMenu(
                        expanded = addMenuOpen,
                        onDismissRequest = { addMenuOpen = false },
                    ) {
                        availableToAdd.forEach { routine ->
                            DropdownMenuItem(
                                text = { Text(routine.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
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
        return
    }

    WorkoutCard(
        containerColor = colors.surfaceContainerHigh,
        borderColor = colors.primary.copy(alpha = 0.35f),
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
                        maxLines = 2,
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
private fun RoutineCard(
    card: RoutineCardUi,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onSetActive: () -> Unit,
    onDelete: () -> Unit,
) {
    val summary = card.summary
    val routine = summary.routine
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }

    val rowModifier = if (routine.isActive) {
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = 0.14f),
                        colors.surfaceContainerHigh,
                    )
                )
            )
            .padding(start = 16.dp, top = 14.dp, bottom = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp)
    }

    WorkoutCard(
        containerColor = if (routine.isActive) colors.surfaceContainerHigh else colors.surfaceContainer,
        borderColor = if (routine.isActive) colors.primary.copy(alpha = 0.28f) else colors.outlineVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen),
    ) {
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val rotationOrder = routine.rotationOrder
                if (routine.isActive || rotationOrder != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 4.dp),
                    ) {
                        if (routine.isActive) {
                            Text("ตารางหลัก", style = MaterialTheme.typography.labelLarge, color = colors.primary)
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
                Text(routine.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                val metaParts = buildList {
                    add("${summary.exerciseCount} ท่า")
                    if (card.estimatedMinutes > 0) add("~${card.estimatedMinutes} นาที")
                    if (card.muscleGroups.isNotEmpty()) {
                        add(card.muscleGroups.joinToString(", ") { it.displayName })
                    }
                }
                Text(
                    metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (routine.description.isNotBlank()) {
                    Text(
                        routine.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (!routine.isActive) {
                    WorkoutFilterChip(
                        selected = false,
                        onClick = onSetActive,
                        label = "ตั้งเป็นตารางหลัก",
                        selectable = false,
                        modifier = Modifier.padding(top = 6.dp),
                        containerColor = colors.surfaceContainerHigh,
                        labelColor = colors.onSurface,
                        borderColor = colors.outline,
                    )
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
                        text = { Text("คัดลอก") },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                        onClick = { menuOpen = false; onCopy() },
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
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("ชื่อตาราง") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name); onDismiss() }, enabled = name.isNotBlank()) { Text("สร้าง") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } },
    )
}

@Composable
private fun CopyRoutineDialog(
    routine: Routine,
    existingNames: List<String>,
    rotationEmpty: Boolean,
    onCopy: (name: String, addToRotation: Boolean, onDone: (Long) -> Unit) -> Unit,
    onCopied: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(routine.id) {
        mutableStateOf(RoutineCopy.suggestName(routine.name, existingNames))
    }
    var addToRotation by rememberSaveable(routine.id) { mutableStateOf(false) }
    var submitting by remember(routine.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = {
            Text(
                text = "คัดลอก \"${routine.name}\"",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ชื่อตาราง") },
                    singleLine = true,
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = addToRotation,
                            enabled = !submitting,
                            role = Role.Checkbox,
                            onValueChange = { addToRotation = it },
                        )
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = addToRotation,
                        onCheckedChange = null,
                        enabled = !submitting,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (rotationEmpty) "สลับ A/B กับตารางเดิม" else "ใส่ในรอบสลับต่อท้าย",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "คัดลอกท่า ลำดับ และค่าเป้าทั้งหมด ประวัติไม่ถูกคัดลอก",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (submitting || name.isBlank()) return@TextButton
                    submitting = true
                    onCopy(name, addToRotation) { newId ->
                        onDismiss()
                        onCopied(newId)
                    }
                },
                enabled = name.isNotBlank() && !submitting,
            ) {
                Text("คัดลอกและแก้ต่อ")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !submitting,
            ) {
                Text("ยกเลิก")
            }
        },
    )
}
