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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.domain.Calendar
import com.chayakorn.workoutlog.domain.CardioStats
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.HistoryFilter
import com.chayakorn.workoutlog.domain.RoutineFilter
import com.chayakorn.workoutlog.domain.RoutineOption
import com.chayakorn.workoutlog.domain.SessionTimeEdit
import com.chayakorn.workoutlog.domain.SetEditForm
import com.chayakorn.workoutlog.domain.SetRows
import com.chayakorn.workoutlog.ui.cardio.CardioLogSheet
import com.chayakorn.workoutlog.ui.cardio.cardioTypeIcon
import com.chayakorn.workoutlog.ui.common.AnimatedNumberText
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.NumberField
import com.chayakorn.workoutlog.ui.common.ResponsiveValueUnit
import com.chayakorn.workoutlog.ui.common.ScreenHeader
import com.chayakorn.workoutlog.ui.common.SubScreenHeader
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.WorkoutFilterChip
import com.chayakorn.workoutlog.ui.theme.CardioColors
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

private val THAI_WEEKDAYS = listOf("จ", "อ", "พ", "พฤ", "ศ", "ส", "อา")

/** แท็บ History (requirement ข้อ 3.5) รองรับมุมมองรายการและปฏิทิน */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    onOpenSession: (Long) -> Unit,
    onOpenMonthlySummary: (YearMonth) -> Unit = {},
    viewModel: HistoryViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val state = uiState
    val entries = state.allEntries
    val groups = state.groups
    var calendarMode by rememberSaveable { mutableStateOf(false) }
    var editingCardio by remember { mutableStateOf<HistoryEntry.Cardio?>(null) }
    var showExerciseSheet by rememberSaveable { mutableStateOf(false) }
    var showRoutineSheet by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // เลื่อนขึ้นบนสุดเฉพาะตอนเปลี่ยนตัวกรอง ไม่ใช่ตอนกลับมาจากหน้ารายละเอียด (ต้องค้างตำแหน่งเดิม)
    val filterKey = "${state.selectedExerciseId}|${state.selectedRoutineFilter?.toKey()}"
    val filterReady = state.filteredEntries != null
    var shownFilterKey by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(filterKey, filterReady) {
        if (!filterReady) return@LaunchedEffect
        if (shownFilterKey != null && shownFilterKey != filterKey) listState.scrollToItem(0)
        shownFilterKey = filterKey
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshNow()
        onPauseOrDispose { }
    }

    editingCardio?.let { entry ->
        CardioLogSheet(
            initial = entry.log,
            bodyWeightKg = entry.bodyWeightKg,
            onSave = viewModel::updateCardio,
            onDismiss = { editingCardio = null },
            onDelete = { viewModel.deleteCardio(entry.log.id) },
        )
    }

    if (showExerciseSheet) {
        ExerciseFilterSheet(
            exercises = state.exerciseOptions,
            selectedExerciseId = state.selectedExerciseId,
            onSelect = { id ->
                viewModel.selectExerciseFilter(id)
                showExerciseSheet = false
            },
            onDismiss = { showExerciseSheet = false },
        )
    }

    if (showRoutineSheet) {
        RoutineFilterSheet(
            options = state.routineOptions,
            selected = state.selectedRoutineFilter,
            onSelect = { filter ->
                viewModel.selectRoutineFilter(filter)
                showRoutineSheet = false
            },
            onDismiss = { showRoutineSheet = false },
        )
    }

    val overline = entries?.let { list ->
        val strengthCount = list.count { it is HistoryEntry.Strength }
        val cardioCount = list.count { it is HistoryEntry.Cardio }
        buildString {
            append("ทั้งหมด ${Format.grouped(strengthCount.toLong())} ครั้ง")
            if (cardioCount > 0) append(" · คาร์ดิโอ ${Format.grouped(cardioCount.toLong())}")
        }
    } ?: " "

    Scaffold(
        topBar = {
            ScreenHeader(
                overline = overline,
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
                    entries = entries.orEmpty(),
                    weeklyStreak = state.weeklyStreak,
                    onOpenSession = onOpenSession,
                    onOpenCardio = { editingCardio = it },
                    onOpenMonthlySummary = onOpenMonthlySummary,
                    modifier = Modifier.weight(1f),
                )
            } else {
                if (state.hasStrengthSessions) {
                    HistoryFilterRow(
                        selectedExerciseName = state.selectedExerciseName,
                        selectedRoutineLabel = state.selectedRoutineLabel,
                        onOpenExerciseSheet = { showExerciseSheet = true },
                        onOpenRoutineSheet = { showRoutineSheet = true },
                    )
                }
                if (state.isFiltered) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.filteredEntries?.let { "พบ ${Format.grouped(it.size.toLong())} รอบ" }.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        TextButton(
                            onClick = viewModel::clearFilters,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("ล้างตัวกรอง", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                // รอโหลดเสร็จก่อนค่อยสร้างรายการ ไม่งั้นตำแหน่งเลื่อนที่กู้คืนไว้จะถูกรีเซ็ตเป็นบนสุด
                if (groups != null) LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val list = groups
                    if (list != null && list.isEmpty()) {
                        item {
                            Text(
                                if (state.isFiltered) "ไม่พบรอบที่ตรงกับตัวกรอง"
                                else "ยังไม่มีประวัติการซ้อม กดเริ่มซ้อมที่หน้า Home เพื่อเริ่ม",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 32.dp),
                            )
                        }
                    }
                    list.orEmpty().forEach { group ->
                        item(key = "month-${group.month}") {
                            val monthStrength = group.items.count { it is HistoryEntry.Strength }
                            val monthCardio = group.items.count { it is HistoryEntry.Cardio }
                            val monthSuffix = buildString {
                                append("${Format.grouped(monthStrength.toLong())} ครั้ง")
                                if (monthCardio > 0) append(" · คาร์ดิโอ ${Format.grouped(monthCardio.toLong())}")
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        ThaiDates.month(group.month),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        monthSuffix,
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!state.isFiltered) {
                                    TextButton(
                                        onClick = { onOpenMonthlySummary(group.month) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("ดูสรุป", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                        items(group.items, key = { it.listKey() }) { entry ->
                            val bestSetText = if (entry is HistoryEntry.Strength && state.selectedExerciseName != null) {
                                state.bestSetBySessionId[entry.item.session.id]?.let { best ->
                                    HistoryFilter.formatBestSet(state.selectedExerciseName, best)
                                }
                            } else {
                                null
                            }
                            HistoryEntryCard(
                                entry = entry,
                                bestSetText = bestSetText,
                                onOpenSession = onOpenSession,
                                onOpenCardio = { editingCardio = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun HistoryEntry.listKey(): String = when (this) {
    is HistoryEntry.Strength -> "s-${item.session.id}"
    is HistoryEntry.Cardio -> "c-${log.id}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryFilterRow(
    selectedExerciseName: String?,
    selectedRoutineLabel: String?,
    onOpenExerciseSheet: () -> Unit,
    onOpenRoutineSheet: () -> Unit,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // กดแล้วเปิดชีตเลือก จึงอ่านเป็นปุ่ม (selectable = false) ค่าที่เลือกอยู่ในข้อความแล้ว
        WorkoutFilterChip(
            selected = selectedExerciseName != null,
            onClick = onOpenExerciseSheet,
            label = if (selectedExerciseName != null) "ท่า: $selectedExerciseName" else "ท่า: ทั้งหมด",
            selectable = false,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        // กดแล้วเปิดชีตเลือก จึงอ่านเป็นปุ่ม (selectable = false) ค่าที่เลือกอยู่ในข้อความแล้ว
        WorkoutFilterChip(
            selected = selectedRoutineLabel != null,
            onClick = onOpenRoutineSheet,
            label = if (selectedRoutineLabel != null) "ตาราง: $selectedRoutineLabel" else "ตาราง: ทั้งหมด",
            selectable = false,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            modifier = Modifier.heightIn(min = 48.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseFilterSheet(
    exercises: List<Exercise>,
    selectedExerciseId: Long?,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val filtered = remember(exercises, query) {
        val q = query.trim()
        if (q.isEmpty()) exercises
        else exercises.filter { it.name.contains(q, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Text(
                text = "กรองตามท่า",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 4.dp),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("ค้นหาชื่อท่า") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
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
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                if (query.trim().isEmpty()) {
                    item(key = "all") {
                        FilterOptionRow(
                            label = "ทั้งหมด",
                            selected = selectedExerciseId == null,
                            onClick = { onSelect(null) },
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = if (exercises.isEmpty()) "ยังไม่มีท่าที่จบเซ็ตจริง" else "ไม่พบท่าที่ชื่อตรงกัน",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 24.dp),
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { exercise ->
                        FilterOptionRow(
                            label = exercise.name,
                            selected = selectedExerciseId == exercise.id,
                            onClick = { onSelect(exercise.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutineFilterSheet(
    options: List<RoutineOption>,
    selected: RoutineFilter?,
    onSelect: (RoutineFilter?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Text(
                text = "กรองตามตาราง",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 4.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                item(key = "all") {
                    FilterOptionRow(
                        label = "ทั้งหมด",
                        selected = selected == null,
                        onClick = { onSelect(null) },
                    )
                }
                items(options, key = { it.filter.toKey() }) { option ->
                    FilterOptionRow(
                        label = option.label,
                        selected = selected == option.filter,
                        onClick = { onSelect(option.filter) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = Dimens.ScreenPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HistoryEntryCard(
    entry: HistoryEntry,
    bestSetText: String? = null,
    onOpenSession: (Long) -> Unit,
    onOpenCardio: (HistoryEntry.Cardio) -> Unit,
) {
    when (entry) {
        is HistoryEntry.Strength -> SessionCard(
            item = entry.item,
            kcal = entry.kcal,
            bestSetText = bestSetText,
            onClick = { onOpenSession(entry.item.session.id) },
        )
        is HistoryEntry.Cardio -> CardioCard(entry) { onOpenCardio(entry) }
    }
}

/** มุมมองปฏิทินรายเดือน พร้อมป้ายซ้อมต่อเนื่อง คำอธิบายสี และรายการของวันที่เลือก */
@Composable
private fun HistoryCalendarContent(
    entries: List<HistoryEntry>,
    weeklyStreak: Int,
    onOpenSession: (Long) -> Unit,
    onOpenCardio: (HistoryEntry.Cardio) -> Unit,
    onOpenMonthlySummary: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val currentRealMonth = remember(today) { YearMonth.from(today) }
    var monthIso by rememberSaveable { mutableStateOf(currentRealMonth.toString()) }
    var selectedDateIso by rememberSaveable { mutableStateOf<String?>(null) }

    val displayedMonth = remember(monthIso) { YearMonth.parse(monthIso) }
    val selectedDate = remember(selectedDateIso) { selectedDateIso?.let(LocalDate::parse) }
    val strengthCountsByDay = remember(entries, zone) {
        entries.filterIsInstance<HistoryEntry.Strength>()
            .groupingBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .eachCount()
    }
    val cardioCountsByDay = remember(entries, zone) {
        entries.filterIsInstance<HistoryEntry.Cardio>()
            .groupingBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .eachCount()
    }
    val entriesByDate = remember(entries, zone) {
        entries.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
    }
    val hasCardioInMonth = remember(cardioCountsByDay, displayedMonth) {
        cardioCountsByDay.keys.any { YearMonth.from(it) == displayedMonth }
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
                                    CalendarDayCell(
                                        date = date,
                                        strengthCount = strengthCountsByDay[date] ?: 0,
                                        cardioCount = cardioCountsByDay[date] ?: 0,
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

                    if (hasCardioInMonth) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CalendarLegendItem(color = colors.primary, label = "เวท")
                            CalendarLegendItem(color = CardioColors.Main, label = "คาร์ดิโอ")
                        }
                    }
                }
            }
        }

        val hasInMonth = strengthCountsByDay.keys.any { YearMonth.from(it) == displayedMonth } ||
            hasCardioInMonth
        if (hasInMonth) {
            item(key = "calendar_monthly_summary") {
                OutlinedButton(
                    onClick = { onOpenMonthlySummary(displayedMonth) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("ดูสรุปเดือนนี้", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        val dayItems = selectedDate?.let { entriesByDate[it].orEmpty() }.orEmpty()
        if (selectedDate != null && dayItems.isNotEmpty()) {
            item {
                Text(
                    ThaiDates.fullDate(dayItems.first().startedAt),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            items(dayItems, key = { it.listKey() }) { entry ->
                HistoryEntryCard(
                    entry = entry,
                    onOpenSession = onOpenSession,
                    onOpenCardio = onOpenCardio,
                )
            }
        } else {
            item {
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
private fun CalendarLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    strengthCount: Int,
    cardioCount: Int,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val hasStrength = strengthCount > 0
    val hasCardio = cardioCount > 0
    val hasAny = hasStrength || hasCardio

    val borderColor = when {
        isSelected && hasAny -> colors.onSurface
        isToday && hasAny -> colors.onSurface
        isToday -> colors.primary
        else -> Color.Transparent
    }
    val borderWidth = if (isSelected && hasAny) 2.dp else 1.5.dp
    val dayDesc = buildString {
        append(ThaiDates.dayNameAndMonthDay(date))
        when {
            hasStrength && hasCardio -> append(" ซ้อม $strengthCount รอบ คาร์ดิโอ $cardioCount ครั้ง")
            hasStrength -> append(" ซ้อม $strengthCount รอบ")
            hasCardio -> append(" คาร์ดิโอ $cardioCount ครั้ง")
            else -> append(" ไม่มีการซ้อม")
        }
        if (isToday) append(" วันนี้")
    }
    val textColor = when {
        hasStrength && hasCardio -> colors.onPrimary
        hasStrength -> colors.onPrimary
        hasCardio -> CardioColors.OnMain
        else -> colors.onSurface
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (hasAny) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier
            )
            .semantics {
                contentDescription = dayDesc
                if (hasAny && isSelected) selected = true
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .drawBehind {
                    when {
                        hasStrength && hasCardio -> drawCircle(
                            brush = Brush.linearGradient(
                                0.0f to colors.primary,
                                0.499f to colors.primary,
                                0.5f to CardioColors.Main,
                                1.0f to CardioColors.Main,
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                        )
                        hasStrength -> drawCircle(colors.primary)
                        hasCardio -> drawCircle(CardioColors.Main)
                    }
                }
                .then(
                    if (borderColor != Color.Transparent) Modifier.border(borderWidth, borderColor, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = if (hasStrength && hasCardio) FontWeight.SemiBold else FontWeight.Normal,
                color = textColor,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        // จุดเล็กเพิ่มเมื่อมีซ้อมเวทมากกว่า 1 รอบในวันเดียวกัน
        if (strengthCount > 1) {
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
private fun HistoryDateBox(startedAt: Long) {
    val colors = MaterialTheme.colorScheme
    val date = remember(startedAt) {
        Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val weekday = THAI_WEEKDAYS[date.dayOfWeek.value - 1]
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
}

@Composable
private fun SessionCard(
    item: SessionListItem,
    kcal: Int?,
    bestSetText: String? = null,
    onClick: () -> Unit,
) {
    val s = item.session
    val colors = MaterialTheme.colorScheme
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
            HistoryDateBox(s.startedAt)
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (s.isDeload) {
                        DeloadChip("deload")
                    }
                }
                Text(
                    "${ThaiDates.time(s.startedAt)} · $durationText" +
                        kcal?.takeIf { it > 0 }?.let { " · ~${Format.grouped(it.toLong())} kcal" }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${item.exerciseCount} ท่า · ${item.workingSets} เซ็ต · ${Format.volume(item.volumeKg)} kg",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (bestSetText != null) {
                    Text(
                        text = bestSetText,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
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

@Composable
private fun CardioCard(entry: HistoryEntry.Cardio, onClick: () -> Unit) {
    val log = entry.log
    val colors = MaterialTheme.colorScheme
    val durationMinutes = (log.durationSeconds.coerceAtLeast(0) / 60.0).roundToInt()
        .let { if (log.durationSeconds > 0 && it == 0) 1 else it }
    val detailParts = buildList {
        log.distanceKm?.let { add("${Format.kg(it)} km") }
        CardioStats.paceSecondsPerKm(log)?.let { paceSec ->
            add(String.format(Locale.ROOT, "%d:%02d /km", paceSec / 60, paceSec % 60))
        }
        when {
            log.machineKcal != null -> add("${Format.grouped(log.machineKcal.toLong())} kcal")
            entry.kcal != null -> add("~${Format.grouped(entry.kcal.toLong())} kcal")
        }
    }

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
            HistoryDateBox(log.startedAt)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = cardioTypeIcon(log.type),
                        contentDescription = null,
                        tint = CardioColors.Main,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = log.type.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = CardioColors.Main,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${ThaiDates.time(log.startedAt)} · ${Format.grouped(durationMinutes.toLong())} นาที · ${log.intensity.displayName}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detailParts.isNotEmpty()) {
                    Text(
                        text = detailParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (log.note.isNotBlank()) {
                    Text(
                        text = "📝 ${log.note}",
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
@Composable
fun SessionDetailScreen(onBack: () -> Unit, viewModel: SessionDetailViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var timeDialogOpen by rememberSaveable { mutableStateOf(false) }
    var editingSet by remember { mutableStateOf<Pair<String, SetLog>?>(null) }
    var addingToBlock by remember { mutableStateOf<ExerciseHistoryBlock?>(null) }
    val session = state.session
    val colors = MaterialTheme.colorScheme

    Scaffold(
        topBar = {
            SubScreenHeader(
                overline = session?.let { "${ThaiDates.dayAndShortDate(it.startedAt)} · ${ThaiDates.time(it.startedAt)}" },
                title = state.routineName ?: if (state.isLoading) "" else "ตารางที่ถูกลบไปแล้ว",
                onBack = onBack,
            ) {
                if (session != null) {
                    if (session.endedAt != null) {
                        IconButton(onClick = { timeDialogOpen = true }) {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = "แก้เวลาซ้อม",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "ลบรอบนี้",
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (session == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                if (state.isLoading) CircularProgressIndicator() else Text("ไม่พบรอบการซ้อมนี้")
            }
            return@Scaffold
        }
        val durationMinutes = (((session.endedAt ?: session.startedAt) - session.startedAt)
            .coerceAtLeast(0L) / 60_000.0)
            .roundToInt()

        LazyColumn(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = 4.dp,
                bottom = padding.calculateBottomPadding() + Dimens.ScreenPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            if (session.isDeload) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DeloadChip("deload")
                    }
                }
            }
            item {
                SessionStatsRow(
                    durationMinutes = durationMinutes,
                    totalVolumeKg = state.totalVolume,
                    workingSets = state.workingSets,
                    prCount = state.prCount,
                )
            }
            items(state.blocks, key = { it.exerciseId }) { block ->
                WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                block.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            block.bestE1rm?.let { e1rm ->
                                Text(
                                    "e1RM ${Format.kg(Math.round(e1rm * 10) / 10.0)} kg",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        HorizontalDivider(
                            color = colors.outlineVariant,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                        val labels = SetRows.labels(block.sets.map { it.isWarmup })
                        block.sets.forEachIndexed { i, set ->
                            if (i > 0) {
                                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                            }
                            SetLine(
                                label = labels[i],
                                set = set,
                                isPr = set.id in state.prSetIds,
                                onClick = { editingSet = block.name to set },
                            )
                        }
                        TextButton(
                            onClick = { addingToBlock = block },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("เพิ่มเซ็ต")
                        }
                    }
                }
            }
            item { NotesEditor(session.notes, viewModel::saveNotes) }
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

    if (timeDialogOpen && session?.endedAt != null) {
        SessionTimeEditDialog(
            session = session,
            lastSetAt = state.lastSetWithinSession,
            onSave = viewModel::updateTimes,
            onDismiss = { timeDialogOpen = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionTimeEditDialog(
    session: WorkoutSession,
    lastSetAt: Long?,
    onSave: (startedAt: Long, endedAt: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val endedAt = session.endedAt ?: return
    val colors = MaterialTheme.colorScheme
    val zone = remember { ZoneId.systemDefault() }
    val stateKey = "${session.id}-${session.startedAt}-$endedAt"

    val origStartZdt = remember(session.startedAt, zone) {
        Instant.ofEpochMilli(session.startedAt).atZone(zone)
    }
    val origEndZdt = remember(endedAt, zone) {
        Instant.ofEpochMilli(endedAt).atZone(zone)
    }

    var startHour by rememberSaveable(stateKey) { mutableIntStateOf(origStartZdt.hour) }
    var startMinute by rememberSaveable(stateKey) { mutableIntStateOf(origStartZdt.minute) }
    var endHour by rememberSaveable(stateKey) { mutableIntStateOf(origEndZdt.hour) }
    var endMinute by rememberSaveable(stateKey) { mutableIntStateOf(origEndZdt.minute) }
    var exactEndMillis by rememberSaveable(stateKey) { mutableStateOf<Long?>(null) }
    var pickingStart by rememberSaveable(stateKey) { mutableStateOf<Boolean?>(null) }

    val nowMillis = remember(startHour, startMinute, endHour, endMinute, exactEndMillis) {
        System.currentTimeMillis()
    }
    val result = SessionTimeEdit.evaluate(
        originalStartedAt = session.startedAt,
        originalEndedAt = endedAt,
        startHour = startHour,
        startMinute = startMinute,
        endHour = endHour,
        endMinute = endMinute,
        exactEndMillis = exactEndMillis,
        nowMillis = nowMillis,
        zone = zone,
    )

    val lastSetZdt = remember(lastSetAt, zone) {
        lastSetAt?.let { Instant.ofEpochMilli(it).atZone(zone) }
    }
    val showUseLastSetButton = lastSetAt != null && lastSetZdt != null && (
        endHour != lastSetZdt.hour ||
            endMinute != lastSetZdt.minute ||
            (result.endedAt != null && Instant.ofEpochMilli(result.endedAt).atZone(zone).toLocalDate() != lastSetZdt.toLocalDate())
        )

    pickingStart?.let { isStart ->
        val timePickerState = rememberTimePickerState(
            initialHour = if (isStart) startHour else endHour,
            initialMinute = if (isStart) startMinute else endMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { pickingStart = null },
            title = { Text(if (isStart) "เลือกเวลาเริ่ม" else "เลือกเวลาจบ") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isStart) {
                            startHour = timePickerState.hour
                            startMinute = timePickerState.minute
                        } else {
                            endHour = timePickerState.hour
                            endMinute = timePickerState.minute
                            exactEndMillis = null
                        }
                        pickingStart = null
                    },
                ) { Text("ตกลง") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = null }) { Text("ยกเลิก") }
            },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("แก้เวลาซ้อม") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TimeEditRow(
                    label = "เริ่ม",
                    timeText = String.format(Locale.ROOT, "%02d:%02d", startHour, startMinute),
                    subtitle = ThaiDates.dayAndShortDate(session.startedAt, zone),
                    onClick = { pickingStart = true },
                )
                TimeEditRow(
                    label = "จบ",
                    timeText = String.format(Locale.ROOT, "%02d:%02d", endHour, endMinute),
                    subtitle = if (result.isNextDay) "จบวันถัดไป" else null,
                    isError = result.error != null,
                    onClick = { pickingStart = false },
                )

                if (result.error != null) {
                    Text(
                        text = result.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                } else {
                    val totalMinutes = (result.durationMillis / 60_000.0).roundToInt()
                    val hours = totalMinutes / 60
                    val mins = totalMinutes % 60
                    val durationText = when {
                        hours > 0 && mins > 0 -> "$hours ชม. $mins นาที"
                        hours > 0 -> "$hours ชม."
                        else -> "$totalMinutes นาที"
                    }
                    Text(
                        text = "เวลาซ้อมรวม $durationText",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = colors.onSurfaceVariant,
                    )
                }

                if (showUseLastSetButton && lastSetZdt != null && lastSetAt != null) {
                    val lastSetLabel = String.format(Locale.ROOT, "%02d:%02d", lastSetZdt.hour, lastSetZdt.minute)
                    OutlinedButton(
                        onClick = {
                            exactEndMillis = lastSetAt
                            endHour = lastSetZdt.hour
                            endMinute = lastSetZdt.minute
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("ใช้เวลาเซ็ตสุดท้าย $lastSetLabel", style = MaterialTheme.typography.labelLarge.tabular())
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = result.error == null && result.startedAt != null && result.endedAt != null,
                onClick = {
                    val s = result.startedAt
                    val e = result.endedAt
                    if (result.error == null && s != null && e != null) {
                        onSave(s, e)
                        onDismiss()
                    }
                },
            ) { Text("บันทึก") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ยกเลิก") }
        },
    )
}

@Composable
private fun TimeEditRow(
    label: String,
    timeText: String,
    subtitle: String? = null,
    isError: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = colors.surfaceContainerHigh,
        border = BorderStroke(1.dp, if (isError) colors.error else colors.outline),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (subtitle == "จบวันถัดไป") colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = if (isError) colors.error else colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    timeText,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = if (isError) colors.error else colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun SessionStatsRow(
    durationMinutes: Int,
    totalVolumeKg: Double,
    workingSets: Int,
    prCount: Int,
) {
    val colors = MaterialTheme.colorScheme
    val valueStyle = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SessionStatTile(
            label = "เวลา",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
            ResponsiveValueUnit(
                unit = " นาที",
                unitStyle = MaterialTheme.typography.labelSmall,
                unitBottomPadding = 2.dp,
            ) {
                AnimatedNumberText(
                    targetValue = durationMinutes,
                    style = valueStyle,
                    color = colors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        SessionStatTile(
            label = "Volume",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
            ResponsiveValueUnit(
                unit = " kg",
                unitStyle = MaterialTheme.typography.labelSmall,
                unitBottomPadding = 2.dp,
            ) {
                AnimatedNumberText(
                    targetValue = totalVolumeKg,
                    formatter = Format::compact,
                    style = valueStyle,
                    color = colors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        SessionStatTile(
            label = "เซ็ต",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
            AnimatedNumberText(
                targetValue = workingSets,
                style = valueStyle,
                color = colors.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        SessionStatTile(
            label = "PR",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
            AnimatedNumberText(
                targetValue = prCount,
                style = valueStyle,
                color = if (prCount > 0) colors.primary else colors.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun SessionStatTile(
    label: String,
    modifier: Modifier = Modifier,
    valueContent: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(
        modifier = modifier,
        containerColor = colors.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            valueContent()
        }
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
private fun SetLine(
    label: String,
    set: SetLog,
    isPr: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = if (set.isWarmup) colors.secondary else muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(28.dp),
            )
            Text(
                "${Format.kg(set.weightKg)} kg × ${set.reps}",
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                set.rir?.let { "RIR ${Format.rir(it)}" } ?: "RIR –",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = muted,
            )
            if (isPr) {
                Surface(
                    color = colors.primaryContainer,
                    contentColor = colors.primary,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                ) {
                    Text(
                        "PR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }
        if (set.note.isNotBlank()) {
            Text(
                set.note,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                modifier = Modifier.padding(start = 36.dp, top = 2.dp),
            )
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
                    WorkoutFilterChip(
                        selected = !form.isWarmup,
                        onClick = { form = form.copy(isWarmup = false) },
                        label = "Working",
                    )
                    WorkoutFilterChip(
                        selected = form.isWarmup,
                        onClick = { form = form.copy(isWarmup = true) },
                        label = "Warm-up",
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RIR_EDIT_OPTIONS.forEach { (value, label) ->
                        WorkoutFilterChip(
                            selected = form.rir == value,
                            onClick = { form = form.copy(rir = value) },
                            label = label,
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
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "โน้ต",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("เช่น นอนน้อย, เจ็บไหล่ซ้าย") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            if (text.trim() != saved) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onSave(text) }) { Text("บันทึกโน้ต") }
                }
            }
        }
    }
}
