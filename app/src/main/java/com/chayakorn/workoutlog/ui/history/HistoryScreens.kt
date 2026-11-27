package com.chayakorn.workoutlog.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.SetRows
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.theme.Dimens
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

@Composable
private fun SessionCard(item: SessionListItem, onClick: () -> Unit) {
    val s = item.session
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(ThaiDates.dayAndTime(s.startedAt), style = MaterialTheme.typography.titleMedium)
            Text(
                item.routineName ?: "ตารางที่ถูกลบไปแล้ว",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${Format.duration((s.endedAt ?: s.startedAt) - s.startedAt)} · ${item.exerciseCount} ท่า · " +
                    "${item.workingSets} เซ็ต · ${item.volumeKg.roundToLong()} kg",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (s.notes.isNotBlank()) {
                Text("📝 ${s.notes}", style = MaterialTheme.typography.bodySmall, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** รายละเอียดรอบซ้อม: ทุกท่า ทุกเซ็ต + โน้ต */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(onBack: () -> Unit, viewModel: SessionDetailViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(block.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Volume ${block.volumeKg.roundToLong()} kg" + (block.bestE1rm?.let { " · e1RM ${Format.kg(it.roundToLong().toDouble())} kg" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        val labels = SetRows.labels(block.sets.map { it.isWarmup })
                        block.sets.forEachIndexed { i, set -> SetLine(labels[i], set) }
                    }
                }
            }
        }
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
private fun SetLine(label: String, set: SetLog) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = if (set.isWarmup) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(36.dp),
        )
        Text("${Format.kg(set.weightKg)} kg × ${set.reps}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            set.rir?.let { "RIR ${Format.rir(it)}" } ?: "RIR –",
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
        )
    }
    if (set.note.isNotBlank()) {
        Text(set.note, style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(start = 36.dp))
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
