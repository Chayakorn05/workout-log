package com.chayakorn.workoutlog.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.RestTimerState
import com.chayakorn.workoutlog.domain.WorkoutFocus
import com.chayakorn.workoutlog.timer.RestTimerController
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.SessionNotesField
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** หน้า Active Workout (requirement ข้อ 3.2) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    onBack: () -> Unit,
    onFinished: (sessionId: Long) -> Unit,
    onDiscarded: () -> Unit,
    viewModel: ActiveWorkoutViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pickerItems by viewModel.pickerItems.collectAsStateWithLifecycle()
    val libraryNames by viewModel.libraryNames.collectAsStateWithLifecycle()
    val restTimer by RestTimerController.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }
    var warmupExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var historyExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var notesSheetOpen by rememberSaveable { mutableStateOf(false) }
    var swapSheetOpen by rememberSaveable { mutableStateOf(false) }
    var swapTargetExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingRevertExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var focusTargetExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    // ชื่อท่าเดิมที่กำลังจะกลับมา (ท่าที่ติ๊กแล้วจะย้ายไปท้ายรายการ ถ้าไม่เลื่อนกลับ หน้าจอจะตามไปท้ายด้วย)
    var revertedToName by rememberSaveable { mutableStateOf<String?>(null) }
    var restOverlayExpanded by rememberSaveable { mutableStateOf(false) }
    var focusPageIndex by rememberSaveable { mutableIntStateOf(0) }
    var lastCompletedExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }

    val handleRevertRequest: (ExerciseBlockUi) -> Unit = { block ->
        if (block.rows.any { it.isDone }) {
            pendingRevertExerciseId = block.exerciseId
        } else {
            viewModel.revertSwap(block.exerciseId)
        }
    }

    LaunchedEffect(revertedToName, state.blocks) {
        val name = revertedToName ?: return@LaunchedEffect
        val index = state.blocks.indexOfFirst { it.name == name && !it.isSuperseded }
        if (index >= 0) {
            if (state.focusMode) focusTargetExerciseId = state.blocks[index].exerciseId
            else listState.scrollToItem(index)
            revertedToName = null
        }
    }

    LaunchedEffect(restTimer) {
        if (restTimer == null) restOverlayExpanded = false
    }

    // จำสถานะ "ครบ" ของแต่ละท่า เพื่อเลื่อนไปท่าถัดไปเฉพาะตอนเปลี่ยนจากไม่ครบ → ครบ
    var prevCompleteById by remember { mutableStateOf<Map<Long, Boolean>?>(null) }
    val currentCompleteById = remember(state.blocks) {
        state.blocks.associate { it.exerciseId to it.isAllComplete() }
    }
    LaunchedEffect(currentCompleteById, state.focusMode) {
        if (state.isLoading || state.blocks.isEmpty()) return@LaunchedEffect
        val previous = prevCompleteById
        prevCompleteById = currentCompleteById
        if (previous == null || state.focusMode) return@LaunchedEffect // เปิดหน้าครั้งแรก หรืออยู่ในโหมดโฟกัส

        val newlyCompletedIndex = state.blocks.indexOfFirst { block ->
            !block.isSuperseded &&
                currentCompleteById[block.exerciseId] == true &&
                previous[block.exerciseId] == false
        }
        if (newlyCompletedIndex >= 0) {
            val nextIncomplete = ((newlyCompletedIndex + 1)..state.blocks.lastIndex)
                .firstOrNull { !state.blocks[it].isAllComplete() }
                ?: (0 until newlyCompletedIndex).firstOrNull { !state.blocks[it].isAllComplete() }
            if (nextIncomplete != null) {
                delay(180)
                listState.animateScrollToItem(nextIncomplete)
            }
        }
    }

    RequestNotificationPermission()

    // กันหน้าจอดับระหว่างซ้อม
    DisposableEffect(view, state.keepScreenOn) {
        view.keepScreenOn = state.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            val fontScale = LocalDensity.current.fontScale
            val compactNotesLabel = fontScale > 1.15f
            Column {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "กลับหน้าหลัก (ยังไม่จบการซ้อม)")
                        }
                        Spacer(Modifier.width(4.dp))
                        val hasNotes = state.notes.isNotBlank()
                        val noteTint = if (hasNotes) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    enabled = !state.isLoading && !state.sessionMissing,
                                    role = Role.Button,
                                    onClickLabel = "จดโน้ตของรอบนี้",
                                    onClick = { notesSheetOpen = true },
                                )
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            SessionTimer(state.startedAt)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (state.routineName.isNotBlank()) {
                                    Text(
                                        state.routineName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (compactNotesLabel && !state.focusMode) 2 else 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                Icon(
                                    Icons.Outlined.EditNote,
                                    contentDescription = null,
                                    tint = noteTint,
                                    modifier = Modifier.size(if (compactNotesLabel) 18.dp else 16.dp),
                                )
                                if (!compactNotesLabel) {
                                    Text(
                                        "โน้ต",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = noteTint,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.clearAndSetSemantics {},
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = viewModel::onToggleFocusMode) {
                                Icon(
                                    if (state.focusMode) Icons.Filled.CenterFocusStrong else Icons.Outlined.CenterFocusStrong,
                                    contentDescription = if (state.focusMode) "สลับเป็นมุมมองรายการ" else "สลับเป็นมุมมองโฟกัส",
                                    tint = if (state.focusMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = viewModel::onToggleKeepScreenOn) {
                                Icon(
                                    if (state.keepScreenOn) Icons.Filled.LightMode else Icons.Outlined.LightMode,
                                    contentDescription = if (state.keepScreenOn) "กันจอดับ: เปิด" else "กันจอดับ: ปิด",
                                    tint = if (state.keepScreenOn) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { showFinishDialog = true },
                                contentPadding = if (compactNotesLabel) {
                                    PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                } else {
                                    ButtonDefaults.ContentPadding
                                },
                                modifier = Modifier.padding(end = 8.dp),
                            ) {
                                Text("Finish", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
                // แถบความคืบหน้ารวมทั้งรอบ + ปุ่มลัดไปท่าที่ยังไม่เสร็จ (แสดงเฉพาะโหมดรายการ)
                if (!state.focusMode && !state.isLoading && !state.sessionMissing && state.blocks.isNotEmpty()) {
                    val totalTargetSets = state.blocks.sumOf { it.targetSets }
                    val totalDoneSets = state.blocks.sumOf { it.doneWorkingSets.coerceAtMost(it.targetSets) }
                    val progress = if (totalTargetSets > 0) {
                        (totalDoneSets.toFloat() / totalTargetSets).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val animatedProgress by animateFloatAsState(
                        targetValue = progress,
                        label = "workoutProgress",
                    )
                    val firstIncompleteIndex = state.blocks.indexOfFirst { !it.isAllComplete() }.takeIf { it >= 0 }
                    val colors = MaterialTheme.colorScheme

                    Surface(color = colors.surface) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 8.dp, top = 0.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "ทำแล้ว $totalDoneSets/$totalTargetSets เซ็ต",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = colors.onSurfaceVariant,
                                )
                                if (firstIncompleteIndex != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable(role = Role.Button) {
                                                scope.launch { listState.animateScrollToItem(firstIncompleteIndex) }
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.ArrowDownward,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "ไปท่าที่ยังไม่เสร็จ",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.primary,
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "ครบทุกท่าแล้ว",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.primary,
                                        )
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = colors.primary,
                                trackColor = colors.surfaceContainerHighest,
                                // ปิดช่องว่างและจุดท้ายแถบของ Material 3 ให้เป็นแถบเรียบต่อเนื่อง
                                gapSize = 0.dp,
                                drawStopIndicator = {},
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.sessionMissing -> Box(Modifier.padding(padding).fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("ไม่พบรอบการซ้อมนี้")
            }
            else -> Box(
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .fillMaxSize(),
            ) {
                Column(Modifier.fillMaxSize()) {
                    if (state.isDeload) {
                        DeloadWorkoutBanner()
                    }
                    if (state.focusMode) {
                        FocusWorkoutView(
                            blocks = state.blocks,
                            restTimer = restTimer,
                            onExpandRest = { restOverlayExpanded = true },
                            onRestFinished = RestTimerController::complete,
                            onWeightChange = viewModel::onWeightChange,
                            onRepsChange = viewModel::onRepsChange,
                            onRirSelect = viewModel::onRirSelect,
                            onToggleWarmup = viewModel::onToggleWarmup,
                            onCompleteSet = viewModel::onCompleteSet,
                            onUndoSet = viewModel::onUndoSet,
                            onAddSet = viewModel::onAddSet,
                            onRemoveRow = viewModel::onRemoveRow,
                            onOpenWarmup = { warmupExerciseId = it },
                            onOpenHistory = { historyExerciseId = it },
                            onOpenSwap = { id ->
                                swapTargetExerciseId = id
                                swapSheetOpen = true
                            },
                            onRevertSwap = handleRevertRequest,
                            onRemoveAdded = viewModel::removeAdded,
                            onStartRest = { exId, isWarmup ->
                                if (viewModel.startRest(exId, isWarmup)) {
                                    lastCompletedExerciseId = exId
                                    restOverlayExpanded = true
                                }
                            },
                            focusTargetExerciseId = focusTargetExerciseId,
                            onConsumeFocusTarget = { focusTargetExerciseId = null },
                            onPageChanged = { focusPageIndex = it },
                            onSetCompleted = { exId ->
                                lastCompletedExerciseId = exId
                                if (viewModel.lastCompletionStartedRest) restOverlayExpanded = true
                            },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    } else {
                        val fontScale = LocalDensity.current.fontScale
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxWidth().imePadding(),
                            contentPadding = PaddingValues(
                                start = 6.dp,
                                top = 8.dp,
                                end = 6.dp,
                                bottom = if (restTimer != null) (if (fontScale > 1.15f) 124.dp else 104.dp) else 16.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(state.blocks, key = { it.exerciseId }) { block ->
                                val id = block.exerciseId
                                ExerciseCard(
                                    block = block,
                                    onWeightChange = { key, text -> viewModel.onWeightChange(id, key, text) },
                                    onRepsChange = { key, text -> viewModel.onRepsChange(id, key, text) },
                                    onRirSelect = { key, rir -> viewModel.onRirSelect(id, key, rir) },
                                    onToggleWarmup = { key -> viewModel.onToggleWarmup(id, key) },
                                    onTick = { row ->
                                        if (row.isDone) {
                                            viewModel.onUndoSet(id, row.key)
                                        } else if (viewModel.onCompleteSet(id, row.key)) {
                                            lastCompletedExerciseId = id
                                            // สั่นเบาๆ ตอบสนองเมื่อบันทึกสำเร็จ
                                            view.performHapticFeedback(
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                                                else HapticFeedbackConstants.VIRTUAL_KEY
                                            )
                                        }
                                    },
                                    onRemoveRow = { key -> viewModel.onRemoveRow(id, key) },
                                    onAddSet = { viewModel.onAddSet(id) },
                                    onOpenWarmup = { warmupExerciseId = id },
                                    onOpenHistory = { historyExerciseId = id },
                                    onOpenSwap = {
                                        swapTargetExerciseId = id
                                        swapSheetOpen = true
                                    },
                                    onRevertSwap = { handleRevertRequest(block) },
                                    onRemoveAdded = { viewModel.removeAdded(id) },
                                    onStartRest = {
                                        if (viewModel.startRest(id)) {
                                            lastCompletedExerciseId = id
                                            view.performHapticFeedback(
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                                                else HapticFeedbackConstants.VIRTUAL_KEY
                                            )
                                        }
                                    },
                                )
                            }
                            item(key = "add_session_exercise") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TextButton(onClick = {
                                        swapTargetExerciseId = null
                                        swapSheetOpen = true
                                    }) {
                                        Text("+ เพิ่มท่าเฉพาะรอบนี้", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
                // โหมดโฟกัสแสดงเวลาพักเป็นปุ่มย่อข้างปุ่มจบเซ็ตแทนแถบลอย
                if (!state.focusMode) restTimer?.let { timer ->
                    Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                        RestTimerBar(
                            state = timer,
                            onMinus = { RestTimerController.adjust(-RestTimerState.ADJUST_STEP_SECONDS) },
                            onPlus = { RestTimerController.adjust(RestTimerState.ADJUST_STEP_SECONDS) },
                            onSkip = RestTimerController::skip,
                            onFinished = RestTimerController::complete,
                            onClick = { restOverlayExpanded = true },
                        )
                    }
                }
            }
        }
    }

        // หน้าจับเวลาพักเต็มจอพร้อมวงแหวน (slide + fade)
        var lastRestTimer by remember { mutableStateOf(restTimer) }
        if (restTimer != null) lastRestTimer = restTimer
        AnimatedVisibility(
            visible = restTimer != null && restOverlayExpanded,
            enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            lastRestTimer?.let { timer ->
                val activeExerciseIndex = remember(
                    state.blocks,
                    state.focusMode,
                    focusPageIndex,
                    lastCompletedExerciseId,
                    timer.label,
                ) {
                    if (state.focusMode && state.blocks.isNotEmpty()) {
                        focusPageIndex.coerceIn(0, state.blocks.lastIndex)
                    } else {
                        val byId = lastCompletedExerciseId?.let { id ->
                            state.blocks.indexOfFirst { it.exerciseId == id }
                        } ?: -1
                        if (byId >= 0) byId
                        else state.blocks.indexOfFirst { it.name == timer.label }.coerceAtLeast(0)
                    }
                }
                val nextSet = remember(state.blocks, activeExerciseIndex) {
                    WorkoutFocus.findNextSet(state.blocks.map { it.toFocusRows() }, activeExerciseIndex)
                }
                RestOverlay(
                    state = timer,
                    nextSet = nextSet,
                    onMinus = { RestTimerController.adjust(-RestTimerState.ADJUST_STEP_SECONDS) },
                    onPlus = { RestTimerController.adjust(RestTimerState.ADJUST_STEP_SECONDS) },
                    onSkip = RestTimerController::skip,
                    onCollapse = { restOverlayExpanded = false },
                    onFinished = RestTimerController::complete,
                )
            }
        }
    }

    if (showFinishDialog) {
        val hasSets = state.loggedSetCount > 0
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text(if (hasSets) "จบการซ้อม?" else "ยังไม่มีเซ็ตที่บันทึก") },
            text = {
                Text(
                    if (hasSets) "บันทึกแล้ว ${state.loggedSetCount} เซ็ต แถวที่ยังไม่ได้ติ๊กจะไม่ถูกบันทึก"
                    else "จบตอนนี้จะยกเลิกรอบการซ้อมนี้ (ไม่บันทึกในประวัติ)"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showFinishDialog = false
                    viewModel.finishWorkout { id -> if (id != null) onFinished(id) else onDiscarded() }
                }) { Text(if (hasSets) "จบและดูสรุป" else "ยกเลิกรอบนี้") }
            },
            dismissButton = { TextButton(onClick = { showFinishDialog = false }) { Text("ซ้อมต่อ") } },
        )
    }

    warmupExerciseId?.let { exerciseId ->
        state.blocks.firstOrNull { it.exerciseId == exerciseId }?.let { block ->
            WarmupHelperSheet(
                block = block,
                onApply = { sets ->
                    viewModel.onApplyWarmupSets(exerciseId, sets)
                    warmupExerciseId = null
                },
                onDismiss = { warmupExerciseId = null },
            )
        }
    }

    pendingRevertExerciseId?.let { exId ->
        val block = state.blocks.firstOrNull { it.exerciseId == exId }
        val replacesName = block?.replacesName
        if (block != null && block.canRevert && replacesName != null) {
            ConfirmDialog(
                title = "เปลี่ยนกลับเป็น $replacesName?",
                message = "เซ็ตที่ติ๊กแล้วของ ${block.name} ยังอยู่ และ $replacesName จะกลับมา",
                confirmLabel = "เปลี่ยนกลับ",
                destructive = false,
                onConfirm = {
                    revertedToName = replacesName
                    viewModel.revertSwap(block.exerciseId)
                },
                onDismiss = { pendingRevertExerciseId = null },
            )
        } else if (!state.isLoading) {
            LaunchedEffect(exId, block) { pendingRevertExerciseId = null }
        }
    }

    if (swapSheetOpen) {
        val replacingBlock = swapTargetExerciseId?.let { targetId ->
            state.blocks.firstOrNull { it.exerciseId == targetId }
        }
        if (swapTargetExerciseId != null && replacingBlock == null) {
            if (!state.isLoading) {
                LaunchedEffect(swapTargetExerciseId, state.blocks) {
                    swapSheetOpen = false
                    swapTargetExerciseId = null
                }
            }
        } else {
            SwapExerciseSheet(
                replacingBlock = replacingBlock,
                candidates = pickerItems,
                libraryNames = libraryNames,
                onSelectCandidate = { candidateId ->
                    if (replacingBlock != null) {
                        if (state.focusMode) focusTargetExerciseId = candidateId
                        viewModel.swapExercise(replacingBlock.exerciseId, candidateId)
                    } else {
                        viewModel.addExercise(candidateId)
                    }
                },
                onCreateAndUse = { name, group, equipment, onResult ->
                    val knownIds = viewModel.uiState.value.blocks.mapTo(mutableSetOf()) { it.exerciseId }
                    viewModel.createAndUse(name, group, replacingBlock?.exerciseId, equipment) { error ->
                        if (error == null && replacingBlock != null && viewModel.uiState.value.focusMode) {
                            val newId = viewModel.uiState.value.blocks
                                .firstOrNull { it.exerciseId !in knownIds }
                                ?.exerciseId
                            if (newId != null) focusTargetExerciseId = newId
                        }
                        onResult(error)
                    }
                },
                onDismiss = {
                    swapSheetOpen = false
                    swapTargetExerciseId = null
                },
            )
        }
    }

    if (notesSheetOpen) {
        SessionNotesSheet(
            initialNotes = state.notes,
            onNotesChange = viewModel::onNotesChange,
            onDismiss = { notesSheetOpen = false },
        )
    }

    historyExerciseId?.let { exId ->
        val block = state.blocks.firstOrNull { it.exerciseId == exId }
        if (block != null) {
            val historyFlow = remember(exId) { viewModel.exerciseHistory(exId) }
            val history by historyFlow.collectAsStateWithLifecycle(initialValue = null)
            ExerciseHistorySheet(
                exerciseName = block.name,
                history = history,
                onDismiss = { historyExerciseId = null },
            )
        } else if (!state.isLoading) {
            LaunchedEffect(exId, state.blocks) { historyExerciseId = null }
        }
    }
}

/** Bottom Sheet จดโน้ตของรอบซ้อม (บันทึกอัตโนมัติทุกครั้งที่พิมพ์) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionNotesSheet(
    initialNotes: String,
    onNotesChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = Dimens.ScreenPadding)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "โน้ตของรอบนี้",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                )
                Text(
                    text = "บันทึกอัตโนมัติ ดูย้อนหลังได้ใน History",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            SessionNotesField(
                initial = initialNotes,
                onChange = onNotesChange,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(onClick = onDismiss) {
                    Text("เสร็จ")
                }
            }
        }
    }
}

/** แบนเนอร์แจ้งสถานะสัปดาห์ Deload ด้านบนหน้าซ้อม (ทั้งโหมดรายการและโหมดโฟกัส) */
@Composable
private fun DeloadWorkoutBanner() {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.secondary.copy(alpha = 0.14f),
        contentColor = colors.secondary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "สัปดาห์ deload · น้ำหนัก ~60% · เซ็ตครึ่งหนึ่ง",
            style = MaterialTheme.typography.labelMedium,
            color = colors.secondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}

/** เวลาซ้อมรวม อัปเดตทุกวินาที */
@Composable
private fun SessionTimer(startedAt: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    Text(
        if (startedAt == 0L) "" else Format.duration(now - startedAt),
        style = MaterialTheme.typography.titleLarge.tabular(),
    )
}

/** Android 13+: ขอสิทธิ์แจ้งเตือนครั้งแรกที่เข้าหน้าซ้อม (ใช้แจ้งเมื่อครบเวลาพัก) */
@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
