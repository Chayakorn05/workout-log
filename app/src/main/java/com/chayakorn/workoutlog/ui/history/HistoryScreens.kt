package com.chayakorn.workoutlog.ui.history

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.SetEditForm
import com.chayakorn.workoutlog.domain.SetRows
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.NumberField
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlin.math.roundToLong

/** แท็บ History (requirement ข้อ 3.5) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onOpenSession: (Long) -> Unit, viewModel: HistoryViewModel = viewModel()) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()

    Scaffold(topBar = { TopAppBar(title = { Text("History") }) }) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val list = groups
            if (list != null && list.isEmpty()) {
                item {
                    Text(
                        "ยังไม่มีประวัติการซ้อม กด Start Workout ที่หน้า Home เพื่อเริ่ม",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 32.dp),
                    )
                }
            }
            list.orEmpty().forEach { group ->
                item(key = "month-${group.month}") {
                    Text(
                        "${ThaiDates.month(group.month)} · ${group.items.size} ครั้ง",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                    )
                }
                items(group.items, key = { it.session.id }) { item -> SessionCard(item) { onOpenSession(item.session.id) } }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionCard(item: SessionListItem, onClick: () -> Unit) {
    val s = item.session
    WorkoutCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(ThaiDates.dayAndTime(s.startedAt), style = MaterialTheme.typography.titleMedium)
            Text(
                item.routineName ?: "ตารางที่ถูกลบไปแล้ว",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // ป้ายข้อมูลสรุปรอบซ้อมขนาดกะทัดรัด กวาดตาอ่านได้เร็ว
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                SessionMetricPill(Format.duration((s.endedAt ?: s.startedAt) - s.startedAt))
                SessionMetricPill("${item.exerciseCount} ท่า")
                SessionMetricPill("${item.workingSets} เซ็ต")
                SessionMetricPill("${item.volumeKg.roundToLong()} kg")
            }
            if (s.notes.isNotBlank()) {
                Text("📝 ${s.notes}", style = MaterialTheme.typography.bodySmall, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun SessionMetricPill(text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerHighest,
        contentColor = colors.onSurface,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.tabular(),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** รายละเอียดรอบซ้อม: ทุกท่า ทุกเซ็ต + โน้ต */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(onBack: () -> Unit, viewModel: SessionDetailViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var editingSet by remember { mutableStateOf<Pair<String, SetLog>?>(null) }
    var addingToBlock by remember { mutableStateOf<ExerciseHistoryBlock?>(null) }
    val session = state.session

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "กลับ") } },
                title = { Text(session?.let { ThaiDates.fullDate(it.startedAt) } ?: "", maxLines = 1) },
                actions = {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "ลบรอบนี้") }
                },
            )
        },
    ) { padding ->
        if (session == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                if (state.isLoading) CircularProgressIndicator() else Text("ไม่พบรอบการซ้อมนี้")
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            item {
                Column {
                    Text(state.routineName ?: "ตารางที่ถูกลบไปแล้ว", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${ThaiDates.time(session.startedAt)}–${session.endedAt?.let(ThaiDates::time) ?: ""} · " +
                            "${Format.duration((session.endedAt ?: session.startedAt) - session.startedAt)} · " +
                            "${state.workingSets} Working Sets · ${state.effectiveSets} Effective · ${state.totalVolume.roundToLong()} kg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { NotesEditor(session.notes, viewModel::saveNotes) }
            items(state.blocks, key = { it.exerciseId }) { block ->
                WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(block.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Volume ${block.volumeKg.roundToLong()} kg" + (block.bestE1rm?.let { " · e1RM ${Format.kg(it.roundToLong().toDouble())} kg" } ?: ""),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        val labels = SetRows.labels(block.sets.map { it.isWarmup })
                        block.sets.forEachIndexed { i, set ->
                            SetLine(labels[i], set, onClick = { editingSet = block.name to set })
                        }
                        TextButton(onClick = { addingToBlock = block }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("เพิ่มเซ็ต")
                        }
                    }
                }
            }
        }
    }

    editingSet?.let { (exerciseName, set) ->
        SetEditDialog(
            title = "แก้ไขเซ็ต · $exerciseName",
            initial = SetEditForm.from(set),
            canDelete = true,
            onSave = { validated -> viewModel.updateSet(set, validated) },
            onDelete = { viewModel.deleteSet(set) },
            onDismiss = { editingSet = null },
        )
    }
    addingToBlock?.let { block ->
        val last = block.sets.lastOrNull()
        SetEditDialog(
            title = "เพิ่มเซ็ต · ${block.name}",
            initial = SetEditForm(
                weight = last?.let { Format.kg(it.weightKg) } ?: "",
                reps = last?.reps?.toString() ?: "",
                rir = last?.rir,
                isWarmup = false,
            ),
            canDelete = false,
            onSave = { validated -> viewModel.addSet(block.exerciseId, validated) },
            onDelete = {},
            onDismiss = { addingToBlock = null },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "ลบรอบการซ้อมนี้?",
            message = "เซ็ตทั้งหมดของรอบนี้จะถูกลบถาวร และสถิติที่คำนวณจากรอบนี้จะเปลี่ยน ย้อนกลับไม่ได้",
            confirmLabel = "ลบถาวร",
            onConfirm = { viewModel.delete(onBack) },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun SetLine(label: String, set: SetLog, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = if (set.isWarmup) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(36.dp),
            )
            Text("${Format.kg(set.weightKg)} kg × ${set.reps}", style = MaterialTheme.typography.bodyLarge.tabular(), modifier = Modifier.weight(1f))
            Text(
                set.rir?.let { "RIR ${Format.rir(it)}" } ?: "RIR –",
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Filled.Edit, contentDescription = "แก้ไขเซ็ต", tint = muted, modifier = Modifier.size(16.dp))
        }
        if (set.note.isNotBlank()) {
            Text(set.note, style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(start = 36.dp))
        }
    }
}

private val RIR_EDIT_OPTIONS: List<Pair<Double?, String>> = listOf(
    null to "ไม่ระบุ",
    0.0 to "0",
    1.0 to "1",
    2.0 to "2",
    3.0 to "3+",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetEditDialog(
    title: String,
    initial: SetEditForm,
    canDelete: Boolean,
    onSave: (SetEditForm.Validated) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var form by remember(title, initial) { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !form.isWarmup,
                        onClick = { form = form.copy(isWarmup = false) },
                        label = { Text("Working") },
                    )
                    FilterChip(
                        selected = form.isWarmup,
                        onClick = { form = form.copy(isWarmup = true) },
                        label = { Text("Warm-up") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        value = form.weight,
                        onValueChange = { form = form.copy(weight = it); error = null },
                        label = "น้ำหนัก (kg)",
                        decimal = true,
                        modifier = Modifier.weight(1f),
                    )
                    NumberField(
                        value = form.reps,
                        onValueChange = { form = form.copy(reps = it); error = null },
                        label = "จำนวนครั้ง",
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("RIR", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RIR_EDIT_OPTIONS.forEach { (value, label) ->
                        FilterChip(
                            selected = form.rir == value,
                            onClick = { form = form.copy(rir = value) },
                            label = { Text(label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { form = form.copy(note = it) },
                    label = { Text("โน้ตเซ็ต (ไม่บังคับ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (canDelete) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("ลบเซ็ตนี้", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val (validated, err) = form.validate()
                if (validated != null) {
                    onSave(validated)
                    onDismiss()
                } else {
                    error = err
                }
            }) { Text("บันทึก") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } },
    )

    if (confirmDelete) {
        ConfirmDialog(
            title = "ลบเซ็ตนี้?",
            message = "เซ็ตนี้จะถูกลบออกจากรอบซ้อมและสถิติทั้งหมดที่เกี่ยวข้อง",
            confirmLabel = "ลบเซ็ต",
            onConfirm = { onDelete(); onDismiss() },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** บันทึกเพิ่มเติมของรอบนี้ (แก้ไขได้) */
@Composable
private fun NotesEditor(saved: String, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(saved) }
    LaunchedEffect(saved) { text = saved }
    Column {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("บันทึกเพิ่มเติม") },
            placeholder = { Text("เช่น นอนน้อย, เจ็บไหล่ซ้าย") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        if (text.trim() != saved) {
            Row {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onSave(text) }) { Text("บันทึกโน้ต") }
            }
        }
    }
}
