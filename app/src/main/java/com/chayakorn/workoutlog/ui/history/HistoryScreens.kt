package com.chayakorn.workoutlog.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.domain.Calendar
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.SetEditForm
import com.chayakorn.workoutlog.domain.SetRows
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.NumberField
import com.chayakorn.workoutlog.ui.common.ScreenHeader
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.workoutTopBarColors
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToLong

private val THAI_WEEKDAYS = listOf("จ", "อ", "พ", "พฤ", "ศ", "ส", "อา")

/** แท็บ History (requirement ข้อ 3.5) รองรับมุมมองรายการและปฏิทิน */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onOpenSession: (Long) -> Unit, viewModel: HistoryViewModel = viewModel()) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val weeklyStreak by viewModel.weeklyStreak.collectAsStateWithLifecycle()
    var calendarMode by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshNow()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                overline = sessions?.let { "ทั้งหมด ${it.size} ครั้ง" } ?: " ",
                title = "History",
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 6.dp),
            ) {
                SegmentedButton(
                    selected = !calendarMode,
                    onClick = { calendarMode = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) { Text("รายการ") }
                SegmentedButton(
                    selected = calendarMode,
                    onClick = { calendarMode = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) { Text("ปฏิทิน") }
            }

            if (calendarMode) {
                HistoryCalendarContent(
                    sessions = sessions.orEmpty(),
                    weeklyStreak = weeklyStreak,
                    onOpenSession = onOpenSession,
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val list = groups
                    if (list != null && list.isEmpty()) {
                        item {
                            Text(
                                "ยังไม่มีประวัติการซ้อม กดเริ่มซ้อมที่หน้า Home เพื่อเริ่ม",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 32.dp),
                            )
                        }
                    }
                    list.orEmpty().forEach { group ->
                        item(key = "month-${group.month}") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                            ) {
                                Text(
                                    ThaiDates.month(group.month),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    " · ${group.items.size} ครั้ง",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(group.items, key = { it.session.id }) { item -> SessionCard(item) { onOpenSession(item.session.id) } }
                    }
                }
            }
        }
    }
}

/** มุมมองปฏิทินรายเดือน พร้อมป้ายซ้อมต่อเนื่องและรายการรอบของวันที่เลือก */
@Composable
private fun HistoryCalendarContent(
    sessions: List<SessionListItem>,
    weeklyStreak: Int,
    onOpenSession: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val currentRealMonth = remember(today) { YearMonth.from(today) }
    var monthIso by rememberSaveable { mutableStateOf(currentRealMonth.toString()) }
    var selectedDateIso by rememberSaveable { mutableStateOf<String?>(null) }

    val displayedMonth = remember(monthIso) { YearMonth.parse(monthIso) }
    val selectedDate = remember(selectedDateIso) { selectedDateIso?.let(LocalDate::parse) }
    val countsByDay = remember(sessions, zone) {
        Calendar.sessionsByDay(sessions.map { it.session.startedAt }, zone)
    }
    val sessionsByDate = remember(sessions, zone) {
        sessions.groupBy { Instant.ofEpochMilli(it.session.startedAt).atZone(zone).toLocalDate() }
    }
    val grid = remember(displayedMonth) { Calendar.monthGrid(displayedMonth) }
    val colors = MaterialTheme.colorScheme

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        item {
            WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    if (weeklyStreak > 0) {
                        Surface(
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            Text(
                                "🔥 ซ้อมต่อเนื่อง $weeklyStreak สัปดาห์",
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // หัวเดือนภาษาไทย + ปุ่มเลื่อนเดือน
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = {
                            monthIso = displayedMonth.minusMonths(1).toString()
                            selectedDateIso = null
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "เดือนก่อน")
                        }
                        Text(
                            ThaiDates.month(displayedMonth),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                monthIso = displayedMonth.plusMonths(1).toString()
                                selectedDateIso = null
                            },
                            enabled = displayedMonth < currentRealMonth,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "เดือนถัดไป")
                        }
                    }

                    // หัวคอลัมน์วันในสัปดาห์ (เริ่มวันจันทร์)
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        THAI_WEEKDAYS.forEach { dayName ->
                            Text(
                                dayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // ตารางวันในเดือน
                    grid.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            week.forEach { date ->
                                if (date == null) {
                                    Spacer(Modifier.weight(1f).height(48.dp))
                                } else {
                                    val count = countsByDay[date] ?: 0
                                    CalendarDayCell(
                                        day = date.dayOfMonth,
                                        sessionCount = count,
                                        isToday = date == today,
                                        isSelected = date == selectedDate,
                                        onClick = {
                                            selectedDateIso = if (date == selectedDate) null else date.toString()
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val dayItems = selectedDate?.let { sessionsByDate[it].orEmpty() }.orEmpty()
        if (selectedDate != null && dayItems.isNotEmpty()) {
            item {
                Text(
                    ThaiDates.fullDate(dayItems.first().session.startedAt),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            items(dayItems, key = { it.session.id }) { item ->
                SessionCard(item) { onOpenSession(item.session.id) }
            }
        } else {
            item {
                val hasInMonth = countsByDay.keys.any { YearMonth.from(it) == displayedMonth }
                Text(
                    if (hasInMonth) "แตะวันที่มีวงกลมเพื่อดูรายการซ้อมของวันนั้น"
                    else "ยังไม่มีประวัติการซ้อมในเดือนนี้",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    sessionCount: Int,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val hasSession = sessionCount > 0
    val borderColor = when {
        isSelected && hasSession -> colors.onSurface
        isToday && hasSession -> colors.onSurface
        isToday -> colors.primary
        else -> Color.Transparent
    }
    val borderWidth = if (isSelected && hasSession) 2.dp else 1.5.dp

    Box(
        modifier = modifier.height(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (hasSession) colors.primary else Color.Transparent)
                .then(
                    if (borderColor != Color.Transparent) Modifier.border(borderWidth, borderColor, CircleShape)
                    else Modifier
                )
                .clickable(enabled = hasSession, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.toString(),
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = if (hasSession) colors.onPrimary else colors.onSurface,
            )
        }
        // จุดเล็กเพิ่มเมื่อมีมากกว่า 1 รอบในวันเดียวกัน
        if (sessionCount > 1) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 1.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(colors.secondary)
            )
        }
    }
}

@Composable
private fun SessionCard(item: SessionListItem, onClick: () -> Unit) {
    val s = item.session
    val colors = MaterialTheme.colorScheme
    val date = remember(s.startedAt) {
        Instant.ofEpochMilli(s.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val weekday = THAI_WEEKDAYS[date.dayOfWeek.value - 1]
    val durationText = Format.duration((s.endedAt ?: s.startedAt) - s.startedAt)

    WorkoutCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.size(56.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        weekday,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        color = colors.onSurface,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        item.routineName ?: "ตารางที่ถูกลบไปแล้ว",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (s.isDeload) {
                        DeloadChip("deload")
                    }
                }
                Text(
                    "${ThaiDates.time(s.startedAt)} · $durationText",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    "${item.exerciseCount} ท่า · ${item.workingSets} เซ็ต · ${Format.volume(item.volumeKg)} kg",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (s.notes.isNotBlank()) {
                    Text(
                        "📝 ${s.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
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
                colors = workoutTopBarColors(),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            state.routineName ?: "ตารางที่ถูกลบไปแล้ว",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (session.isDeload) {
                            DeloadChip("deload")
                        }
                    }
                    Text(
                        "${ThaiDates.time(session.startedAt)}–${session.endedAt?.let(ThaiDates::time) ?: ""} · " +
                            "${Format.duration((session.endedAt ?: session.startedAt) - session.startedAt)} · " +
                            "${state.workingSets} Working Sets · ${state.effectiveSets} Effective · ${Format.volume(state.totalVolume)} kg",
                        style = MaterialTheme.typography.bodySmall.tabular(),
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
                            "Volume ${Format.volume(block.volumeKg)} kg" + (block.bestE1rm?.let { " · e1RM ${Format.kg(it.roundToLong().toDouble())} kg" } ?: ""),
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
private fun DeloadChip(label: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.secondary.copy(alpha = 0.16f),
        contentColor = colors.secondary,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, colors.secondary.copy(alpha = 0.45f)),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
