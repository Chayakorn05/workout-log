package com.chayakorn.workoutlog.ui.workout

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chayakorn.workoutlog.domain.ExerciseFocusInput
import com.chayakorn.workoutlog.domain.ExerciseFocusRows
import com.chayakorn.workoutlog.domain.ExerciseProgressState
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.RestTimerState
import com.chayakorn.workoutlog.domain.SetInput
import com.chayakorn.workoutlog.domain.SetRowSnapshot
import com.chayakorn.workoutlog.domain.SpokenText
import com.chayakorn.workoutlog.domain.WorkoutFocus
import com.chayakorn.workoutlog.ui.common.OutlinedButton
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.rememberReducedMotion
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlinx.coroutines.delay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.launch

private val FOCUS_RIR_OPTIONS = listOf(0.0 to "0", 1.0 to "1", 2.0 to "2", 3.0 to "3+")

internal fun ExerciseBlockUi.toFocusInput(): ExerciseFocusInput = ExerciseFocusInput(
    exerciseId = exerciseId,
    targetSets = targetSets,
    doneWorkingSets = doneWorkingSets,
    doneTotalSets = rows.count { it.isDone },
    hasUndoneRows = rows.any { !it.isDone },
    hasUndoneWorkingRows = rows.any { !it.isDone && !it.isWarmup },
)

internal fun ExerciseBlockUi.toFocusRows(): ExerciseFocusRows = ExerciseFocusRows(
    exerciseName = name,
    minReps = minReps,
    maxReps = maxReps,
    rows = rows.map { it.toSnapshot() },
)

internal fun SetRowUi.toSnapshot(): SetRowSnapshot = SetRowSnapshot(
    key = key,
    label = label,
    isWarmup = isWarmup,
    isDone = isDone,
    weightText = weight,
    repsText = reps,
)

private enum class StepperEditTarget { WEIGHT, REPS }

/** โหมดโฟกัสทีละท่าแบบเต็มจอ พร้อม HorizontalPager และ Stepper ขนาดใหญ่ */
@Composable
fun FocusWorkoutView(
    blocks: List<ExerciseBlockUi>,
    restTimer: RestTimerState?,
    onExpandRest: () -> Unit,
    onRestFinished: () -> Unit,
    onWeightChange: (exerciseId: Long, key: Long, text: String) -> Unit,
    onRepsChange: (exerciseId: Long, key: Long, text: String) -> Unit,
    onRirSelect: (exerciseId: Long, key: Long, rir: Double) -> Unit,
    onToggleWarmup: (exerciseId: Long, key: Long) -> Unit,
    onCompleteSet: (exerciseId: Long, key: Long) -> Boolean,
    onUndoSet: (exerciseId: Long, key: Long) -> Unit,
    onAddSet: (exerciseId: Long) -> Unit,
    onRemoveRow: (exerciseId: Long, key: Long) -> Unit,
    onOpenWarmup: (exerciseId: Long) -> Unit,
    onOpenHistory: (exerciseId: Long) -> Unit,
    onOpenSwap: (exerciseId: Long) -> Unit,
    onRevertSwap: (block: ExerciseBlockUi) -> Unit,
    onRemoveAdded: (exerciseId: Long) -> Unit,
    onStartRest: (exerciseId: Long, isWarmup: Boolean) -> Unit,
    focusTargetExerciseId: Long? = null,
    onConsumeFocusTarget: () -> Unit = {},
    onPageChanged: (Int) -> Unit,
    onSetCompleted: (exerciseId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (blocks.isEmpty()) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("ไม่มีท่าในตารางนี้", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val focusInputs = remember(blocks) { blocks.map { it.toFocusInput() } }
    val initialPage = remember {
        WorkoutFocus.firstIncompleteExerciseIndex(focusInputs).coerceIn(0, blocks.lastIndex)
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { blocks.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
    }

    // กันหน้าปัจจุบันเกินขอบเมื่อจำนวนท่าลดลง (เช่น เอาท่าที่เพิ่มออก หรือสลับโดยไม่มีเซ็ต)
    LaunchedEffect(blocks.size) {
        if (blocks.isNotEmpty() && pagerState.currentPage > blocks.lastIndex) {
            pagerState.scrollToPage(blocks.lastIndex)
        }
    }

    // พาไปยังหน้าของท่าใหม่ทันทีหลังสลับท่า (หรือกลับไปท่าเดิมหลังเปลี่ยนกลับ)
    LaunchedEffect(focusTargetExerciseId, blocks) {
        val targetId = focusTargetExerciseId ?: return@LaunchedEffect
        val targetIdx = blocks.indexOfFirst { it.exerciseId == targetId }
        if (targetIdx >= 0) {
            if (pagerState.currentPage != targetIdx) {
                pagerState.animateScrollToPage(targetIdx)
            }
            onConsumeFocusTarget()
        }
    }

    // โหมดโฟกัสไม่มีแถบพักลอย จึงเฝ้าเวลาพักที่นี่ (ครั้งเดียว ไม่ใช่ทุกหน้าของ pager)
    if (restTimer != null) {
        LaunchedEffect(restTimer.endAtMillis) {
            while (true) {
                if (restTimer.isFinished(System.currentTimeMillis())) {
                    onRestFinished()
                    break
                }
                delay(200)
            }
        }
    }

    // เลื่อนไปท่าถัดไปที่ยังไม่เสร็จอัตโนมัติ เมื่อท่าปัจจุบันเพิ่งทำครบเซ็ตสุดท้าย
    var prevCompleteById by remember { mutableStateOf<Map<Long, Boolean>?>(null) }
    val currentCompleteById = remember(blocks) {
        blocks.associate { it.exerciseId to it.isAllComplete() }
    }
    LaunchedEffect(currentCompleteById) {
        val previous = prevCompleteById
        prevCompleteById = currentCompleteById
        if (previous == null) return@LaunchedEffect

        val currentIdx = pagerState.currentPage.coerceIn(0, blocks.lastIndex)
        val currentBlock = blocks.getOrNull(currentIdx) ?: return@LaunchedEffect
        val justCompletedCurrent = !currentBlock.isSuperseded &&
            focusTargetExerciseId == null &&
            currentCompleteById[currentBlock.exerciseId] == true &&
            previous[currentBlock.exerciseId] == false
        if (justCompletedCurrent) {
            val nextIncomplete = WorkoutFocus.nextIncompleteExerciseIndex(focusInputs, afterIndex = currentIdx)
            if (nextIncomplete != null && nextIncomplete != currentIdx) {
                delay(200)
                pagerState.animateScrollToPage(nextIncomplete)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        FocusTopProgressHeader(
            currentIndex = pagerState.currentPage.coerceIn(0, blocks.lastIndex),
            blocks = blocks,
            focusInputs = focusInputs,
            onSelectPage = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
        )

        HorizontalPager(
            state = pagerState,
            key = { index -> blocks.getOrNull(index)?.exerciseId ?: "missing-$index" },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { pageIndex ->
            val block = blocks.getOrNull(pageIndex) ?: return@HorizontalPager
            FocusExercisePage(
                block = block,
                restTimer = restTimer,
                onExpandRest = onExpandRest,
                onWeightChange = { key, text -> onWeightChange(block.exerciseId, key, text) },
                onRepsChange = { key, text -> onRepsChange(block.exerciseId, key, text) },
                onRirSelect = { key, rir -> onRirSelect(block.exerciseId, key, rir) },
                onToggleWarmup = { key -> onToggleWarmup(block.exerciseId, key) },
                onCompleteSet = { key ->
                    val ok = onCompleteSet(block.exerciseId, key)
                    if (ok) onSetCompleted(block.exerciseId)
                    ok
                },
                onUndoSet = { key -> onUndoSet(block.exerciseId, key) },
                onAddSet = { onAddSet(block.exerciseId) },
                onRemoveRow = { key -> onRemoveRow(block.exerciseId, key) },
                onOpenWarmup = { onOpenWarmup(block.exerciseId) },
                onOpenHistory = { onOpenHistory(block.exerciseId) },
                onOpenSwap = { onOpenSwap(block.exerciseId) },
                onRevertSwap = { onRevertSwap(block) },
                onRemoveAdded = { onRemoveAdded(block.exerciseId) },
                onStartRest = { isWarmup -> onStartRest(block.exerciseId, isWarmup) },
            )
        }
    }
}

/** ส่วนบนของโหมดโฟกัส: "ท่า N / M" + แถบความคืบหน้าแบบแบ่งช่องตามท่า */
@Composable
private fun FocusTopProgressHeader(
    currentIndex: Int,
    blocks: List<ExerciseBlockUi>,
    focusInputs: List<ExerciseFocusInput>,
    onSelectPage: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val totalTargetSets = blocks.sumOf { it.targetSets }
    val totalDoneSets = blocks.sumOf { it.doneWorkingSets.coerceAtMost(it.targetSets) }

    Surface(color = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.ScreenPadding)
                .padding(top = 4.dp), // แถบด้านล่างมีพื้นที่แตะ 48dp จึงไม่ต้องเว้นช่องเพิ่ม
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ท่า ${currentIndex + 1} / ${blocks.size}",
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = colors.onSurface,
                )
                Text(
                    "ทำแล้ว $totalDoneSets/$totalTargetSets เซ็ต",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = colors.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                focusInputs.forEachIndexed { index, input ->
                    val progressState = WorkoutFocus.progressState(input)
                    val targetColor = when (progressState) {
                        ExerciseProgressState.DONE -> colors.primary
                        ExerciseProgressState.IN_PROGRESS -> colors.primary.copy(alpha = 0.5f)
                        ExerciseProgressState.NOT_STARTED -> colors.outline.copy(alpha = 0.7f)
                    }
                    val segmentColor by animateColorAsState(
                        targetValue = targetColor,
                        label = "focusSegmentColor",
                    )
                    val isCurrent = index == currentIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(role = Role.Button) { onSelectPage(index) }
                            .semantics { contentDescription = "ท่า ${index + 1} ${blocks[index].name}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isCurrent) 6.dp else 4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(segmentColor),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun FocusExercisePage(
    block: ExerciseBlockUi,
    restTimer: RestTimerState?,
    onExpandRest: () -> Unit,
    onWeightChange: (key: Long, text: String) -> Unit,
    onRepsChange: (key: Long, text: String) -> Unit,
    onRirSelect: (key: Long, rir: Double) -> Unit,
    onToggleWarmup: (key: Long) -> Unit,
    onCompleteSet: (key: Long) -> Boolean,
    onUndoSet: (key: Long) -> Unit,
    onAddSet: () -> Unit,
    onRemoveRow: (key: Long) -> Unit,
    onOpenWarmup: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSwap: () -> Unit,
    onRevertSwap: () -> Unit,
    onRemoveAdded: () -> Unit,
    onStartRest: (isWarmup: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val fontScale = LocalDensity.current.fontScale
    val moveAdviceBelowRir = fontScale > 1.15f
    val reducedMotion = rememberReducedMotion()
    val snapshots = remember(block.rows) { block.rows.map { it.toSnapshot() } }
    val warmupOrdinals = remember(block.rows) {
        var n = 0
        block.rows.associate { it.key to if (it.isWarmup) ++n else 0 }
    }

    val weightTitle = if (block.isDumbbell) "น้ำหนักต่อลูก (kg)" else "น้ำหนัก (kg)"
    var selectedKey by rememberSaveable(block.exerciseId) { mutableStateOf<Long?>(null) }
    var showFormNotes by rememberSaveable(block.exerciseId) { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<StepperEditTarget?>(null) }

    val currentIndex = WorkoutFocus.resolveCurrentSetIndex(snapshots, selectedKey)
    val currentRow = block.rows.getOrNull(currentIndex)
    val setProgressLabel = WorkoutFocus.setProgressLabel(snapshots, currentIndex, block.targetSets)

    // แอนิเมชันเด้ง 1 -> 1.08 -> 1 บนปุ่มจบเซ็ตเมื่อบันทึกสำเร็จ
    val completeButtonScale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    fun performConfirmHaptic() {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.VIRTUAL_KEY
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = Dimens.ScreenPadding),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = 20.dp),
            // ชิดพอให้ปุ่มฟอร์ม/สลับท่าใต้ RIR ยังอยู่บนจอโดยไม่ต้องเลื่อน
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // กลุ่มกล้ามเนื้อ + เซ็ต X จาก Y
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    block.targetMuscle.ifBlank { "ท่าฝึก" },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (setProgressLabel.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        setProgressLabel,
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            // ชื่อท่าขนาดใหญ่ + ปุ่มดูประวัติ + ข้อมูลครั้งก่อน
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        block.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    ExerciseHistoryIconButton(
                        exerciseName = block.name,
                        onClick = onOpenHistory,
                    )
                }
                val previousShort = WorkoutFocus.formatPreviousShort(currentRow?.previousText)
                if (previousShort != null) {
                    Text(
                        previousShort,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = SpokenText.previousSet(currentRow?.previousText)
                        },
                    )
                }
            }

            ExerciseChangeBadges(
                block = block,
                onRevertSwap = onRevertSwap,
                onRemoveAdded = onRemoveAdded,
            )

            // ป้ายแนะนำเพิ่มน้ำหนัก (เมื่อขยายตัวอักษรใหญ่ จะย้ายไปอยู่ใต้แถว RIR เพื่อไม่ให้บังปุ่ม RIR)
            if (!moveAdviceBelowRir) {
                block.adviceMessage?.let { message ->
                    AdviceBadge(message, highlight = block.canIncrease)
                }
            }

            // แถวชิปเซ็ตทั้งหมดของท่านี้ (W, 1, 2, 3...)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(block.rows, key = { it.key }) { row ->
                    val isSelected = currentRow?.key == row.key
                    SetChip(
                        row = row,
                        warmupNumber = warmupOrdinals[row.key] ?: 1,
                        selected = isSelected,
                        onClick = { selectedKey = row.key },
                        onLongClick = if (row.isDone) {
                            {
                                performConfirmHaptic()
                                onUndoSet(row.key)
                            }
                        } else {
                            null
                        },
                    )
                }
                if (!block.isSuperseded) {
                    item(key = "add_set_chip") {
                        Surface(
                            onClick = onAddSet,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.primary,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.outline),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("เพิ่มเซ็ต", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // ที่ตัวอักษรใหญ่ สวิตช์นี้ย้ายไปใต้แถว RIR ด้วย เพื่อให้ปุ่ม RIR อยู่พ้นปุ่มจบเซ็ต
            val warmupToggle: @Composable () -> Unit = {
                if (currentRow != null && !block.isSuperseded) {
                    val segShape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .heightIn(min = 48.dp)
                            .clip(segShape)
                            .border(1.dp, colors.outline, segShape)
                            .selectableGroup(),
                    ) {
                        val options = listOf(false to "เซ็ตจริง", true to "Warm-up")
                        options.forEachIndexed { idx, (warmupOption, label) ->
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(colors.outline),
                                )
                            }
                            val isSelected = currentRow.isWarmup == warmupOption
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(if (isSelected) colors.primaryContainer else Color.Transparent)
                                    .selectable(
                                        selected = isSelected,
                                        role = Role.RadioButton,
                                        onClick = {
                                            if (!isSelected) {
                                                selectedKey = currentRow.key
                                                onToggleWarmup(currentRow.key)
                                            }
                                        },
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
            if (!moveAdviceBelowRir) warmupToggle()

            if (currentRow != null) {
                val weightStep = block.incrementKg.takeIf { it > 0.0 } ?: 2.5
                val weightError = currentRow.hasError && SetInput.parseWeight(currentRow.weight) == null
                val repsError = currentRow.hasError && SetInput.parseReps(currentRow.reps) == null
                val repsHint = if (block.minReps == block.maxReps) "${block.minReps}" else "${block.minReps}–${block.maxReps}"
                val weightErrorSubtitle = if (weightError) {
                    if (currentRow.weight.isBlank()) "กรอกน้ำหนักก่อน"
                    else "ช่วง 0–${SetInput.MAX_WEIGHT_KG.toInt()} kg"
                } else null
                val repsErrorSubtitle = if (repsError) {
                    if (currentRow.reps.isBlank()) "กรอกจำนวนครั้งก่อน"
                    else "ช่วง 1–${SetInput.MAX_REPS} ครั้ง"
                } else null

                // Stepper น้ำหนัก (kg)
                FocusStepperCard(
                    title = weightTitle,
                    subtitle = "ทีละ ${Format.kg(weightStep)} kg",
                    errorSubtitle = weightErrorSubtitle,
                    valueText = currentRow.weight.ifBlank { "0" },
                    isPlaceholder = currentRow.weight.isBlank(),
                    isDone = currentRow.isDone,
                    isError = weightError,
                    onMinus = {
                        onWeightChange(
                            currentRow.key,
                            WorkoutFocus.stepWeightText(currentRow.weight, -weightStep),
                        )
                    },
                    onPlus = {
                        onWeightChange(
                            currentRow.key,
                            WorkoutFocus.stepWeightText(currentRow.weight, weightStep),
                        )
                    },
                    onValueClick = { if (!currentRow.isDone) editTarget = StepperEditTarget.WEIGHT },
                )

                // Stepper จำนวนครั้ง (Reps)
                FocusStepperCard(
                    title = "จำนวนครั้ง",
                    subtitle = "เป้า $repsHint ครั้ง",
                    errorSubtitle = repsErrorSubtitle,
                    valueText = currentRow.reps.ifBlank { repsHint },
                    isPlaceholder = currentRow.reps.isBlank(),
                    isDone = currentRow.isDone,
                    isError = repsError,
                    onMinus = {
                        onRepsChange(
                            currentRow.key,
                            WorkoutFocus.stepRepsText(currentRow.reps, -1, block.minReps),
                        )
                    },
                    onPlus = {
                        onRepsChange(
                            currentRow.key,
                            WorkoutFocus.stepRepsText(currentRow.reps, 1, block.minReps),
                        )
                    },
                    onValueClick = { if (!currentRow.isDone) editTarget = StepperEditTarget.REPS },
                )

                // ปุ่มเลือก RIR แบบเร็ว 0 / 1 / 2 / 3+
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "RIR (เหลือแรงอีกกี่ครั้ง)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FOCUS_RIR_OPTIONS.forEach { (value, label) ->
                            val selected = currentRow.rir == value
                            val enabled = !currentRow.isDone
                            Surface(
                                onClick = { if (enabled) onRirSelect(currentRow.key, value) },
                                enabled = enabled,
                                color = when {
                                    selected -> colors.secondary
                                    enabled -> colors.surfaceContainerHigh
                                    else -> colors.surfaceContainer
                                },
                                contentColor = when {
                                    selected -> colors.onSecondary
                                    enabled -> colors.onSurface
                                    else -> colors.onSurfaceVariant.copy(alpha = 0.5f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) colors.secondary else colors.outline,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        this.selected = selected
                                        contentDescription = SpokenText.rirOption(label)
                                    },
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 6.dp),
                                ) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.clearAndSetSemantics {},
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (moveAdviceBelowRir) warmupToggle()
            if (moveAdviceBelowRir) {
                block.adviceMessage?.let { message ->
                    AdviceBadge(message, highlight = block.canIncrease)
                }
            }

            // ปุ่มเสริม: ฟอร์ม, Warm-up, สลับท่า และลบเซ็ตที่ยังไม่ติ๊ก
            val hasForm = block.formNotes.isNotBlank()
            val hasDelete = currentRow != null && !currentRow.isDone && block.rows.size > 1
            val formButton: @Composable () -> Unit = {
                if (hasForm) {
                    TextButton(
                        onClick = { showFormNotes = !showFormNotes },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.secondary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics {
                                contentDescription = if (showFormNotes) "ซ่อนคำแนะนำฟอร์ม" else "แสดงคำแนะนำฟอร์ม"
                            },
                    ) {
                        Text(
                            "ฟอร์ม",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                        Icon(
                            if (showFormNotes) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            val warmupButton: @Composable () -> Unit = {
                TextButton(
                    onClick = onOpenWarmup,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.primary),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "เปิดตัวช่วย Warm-up" },
                ) {
                    Icon(Icons.Filled.Whatshot, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Warm-up",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
            val deleteButton: @Composable () -> Unit = {
                if (hasDelete && currentRow != null) {
                    TextButton(
                        onClick = {
                            selectedKey = null
                            onRemoveRow(currentRow.key)
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ลบเซ็ต", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }
            }
            if (fontScale > 1.15f) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    formButton()
                    warmupButton()
                    if (block.canSwap) {
                        SwapExerciseActionButton(onClick = onOpenSwap, iconOnly = false)
                    }
                    deleteButton()
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val compactSwap = (hasForm && hasDelete && maxWidth < 380.dp) || maxWidth < 300.dp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        formButton()
                        warmupButton()
                        if (block.canSwap) {
                            SwapExerciseActionButton(onClick = onOpenSwap, iconOnly = compactSwap)
                        }
                        Spacer(Modifier.weight(1f))
                        deleteButton()
                    }
                }
            }

            if (block.formNotes.isNotBlank()) {
                AnimatedVisibility(visible = showFormNotes) {
                    WorkoutCard(containerColor = colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            block.formNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }

        // ปุ่มใหญ่ด้านล่าง: จบเซ็ต (หรือยกเลิกติ๊กเมื่อกำลังดูเซ็ตที่เสร็จแล้ว)
        if (currentRow != null) {
            // เวลาพักแสดงเป็นปุ่มเล็กข้างปุ่มจบเซ็ต (ไม่กินพื้นที่แนวตั้ง จึงไม่บังปุ่ม RIR)
            val restChipHeight = if (currentRow.isDone) 56.dp else 64.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (restTimer != null) {
                    FocusRestChip(
                        state = restTimer,
                        onClick = onExpandRest,
                        modifier = Modifier.fillMaxHeight().heightIn(min = restChipHeight),
                    )
                } else if (!block.isSuperseded) {
                    val restSeconds = if (currentRow.isWarmup) RestTimerState.WARMUP_REST_SECONDS else block.restSeconds
                    FocusStartRestButton(
                        restSeconds = restSeconds,
                        onClick = {
                            performConfirmHaptic()
                            onStartRest(currentRow.isWarmup)
                        },
                        modifier = Modifier.fillMaxHeight().heightIn(min = restChipHeight),
                    )
                }
                if (!currentRow.isDone) {
                    Button(
                        onClick = {
                            val ok = onCompleteSet(currentRow.key)
                            if (ok) {
                                performConfirmHaptic()
                                selectedKey = null
                                if (!reducedMotion) {
                                    scope.launch {
                                        completeButtonScale.snapTo(1f)
                                        completeButtonScale.animateTo(
                                            targetValue = 1.08f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessHigh,
                                            ),
                                        )
                                        completeButtonScale.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium,
                                            ),
                                        )
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 64.dp)
                            .graphicsLayer {
                                scaleX = completeButtonScale.value
                                scaleY = completeButtonScale.value
                            },
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("จบเซ็ต", style = MaterialTheme.typography.titleLarge)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            performConfirmHaptic()
                            onUndoSet(currentRow.key)
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp),
                    ) {
                        Text(
                            "ยกเลิกเซ็ต ${currentRow.label} เพื่อแก้ไข",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                        )
                    }
                }
            }
        }
    }

    // Dialog พิมพ์ตัวเลขโดยตรงเมื่อแตะที่ตัวเลขบน Stepper
    if (editTarget != null && currentRow != null) {
        val isWeight = editTarget == StepperEditTarget.WEIGHT
        StepperInputDialog(
            title = if (isWeight) weightTitle else "จำนวนครั้ง",
            initialText = if (isWeight) currentRow.weight else currentRow.reps,
            decimal = isWeight,
            onConfirm = { newText ->
                if (isWeight) onWeightChange(currentRow.key, newText)
                else onRepsChange(currentRow.key, newText)
                editTarget = null
            },
            onDismiss = { editTarget = null },
        )
    }
}

/** ปุ่มเริ่มจับเวลาพักเองในโหมดโฟกัส (แสดงเมื่อยังไม่ได้จับเวลา) */
@Composable
private fun FocusStartRestButton(
    restSeconds: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val restText = Format.countdown(restSeconds * 1000L)
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outline),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .widthIn(min = 76.dp)
            .semantics { contentDescription = "เริ่มพัก $restText" },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clearAndSetSemantics {},
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("พัก", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            }
            Text(
                restText,
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** ปุ่มเวลาพักแบบย่อในโหมดโฟกัส: แตะเพื่อเปิดหน้าพักวงแหวน */
@Composable
private fun FocusRestChip(state: RestTimerState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.endAtMillis) {
        while (true) {
            now = System.currentTimeMillis()
            if (state.isFinished(now)) break
            delay(200)
        }
    }
    val colors = MaterialTheme.colorScheme
    val remainingMillis = state.remainingMillis(now)
    Surface(
        onClick = onClick,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        border = BorderStroke(1.dp, colors.primary),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .widthIn(min = 104.dp)
            .semantics { contentDescription = "${SpokenText.restRemaining(remainingMillis)} แตะเพื่อขยาย" },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clearAndSetSemantics {},
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("พัก", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            }
            Text(
                Format.countdown(remainingMillis),
                style = MaterialTheme.typography.titleLarge.tabular(),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetChip(
    row: SetRowUi,
    warmupNumber: Int,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    val setName = SpokenText.setName(row.isWarmup, row.label, warmupNumber)
    val bgColor by animateColorAsState(
        targetValue = when {
            row.isDone -> colors.primaryContainer
            row.isWarmup -> colors.primary.copy(alpha = 0.14f)
            else -> colors.surfaceContainerHigh
        },
        label = "focusSetChipBg",
    )
    val borderColor = when {
        selected -> colors.primary
        row.isDone -> colors.primary.copy(alpha = 0.45f)
        else -> colors.outlineVariant
    }

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = if (onLongClick != null) "ยกเลิก$setName" else null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                this.selected = selected
                contentDescription = setName
                stateDescription = SpokenText.focusSetState(row.isDone)
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .background(bgColor, shape)
                .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = shape)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clearAndSetSemantics {},
        ) {
            if (row.isDone) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                row.label,
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = when {
                    row.isDone -> colors.onPrimaryContainer
                    row.isWarmup -> colors.primary
                    else -> colors.onSurface
                },
            )
        }
    }
}

@Composable
private fun FocusStepperCard(
    title: String,
    subtitle: String,
    errorSubtitle: String? = null,
    valueText: String,
    isPlaceholder: Boolean,
    isDone: Boolean,
    isError: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onValueClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (isDone) colors.primary.copy(alpha = 0.12f) else colors.surfaceContainerHigh,
        label = "stepperContainerColor",
    )
    val borderColor = when {
        isError -> colors.error
        isDone -> colors.primary.copy(alpha = 0.4f)
        else -> colors.outlineVariant
    }
    val showErrorSubtitle = isError && errorSubtitle != null

    WorkoutCard(
        containerColor = containerColor,
        borderColor = borderColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (showErrorSubtitle) errorSubtitle!! else subtitle,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = if (showErrorSubtitle) colors.error else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (showErrorSubtitle) {
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    } else {
                        Modifier
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepperButton(
                    icon = Icons.Filled.Remove,
                    contentDescription = "ลด$title",
                    enabled = !isDone,
                    onClick = onMinus,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isDone, onClick = onValueClick)
                        .semantics {
                            contentDescription = if (isPlaceholder) "แตะเพื่อกรอก$title" else "$title $valueText"
                        }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val fontSize = if (isPlaceholder && valueText.length > 3) 36.sp else 48.sp
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.displaySmall.tabular().copy(
                            fontSize = fontSize,
                            lineHeight = 54.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (isPlaceholder) colors.onSurfaceVariant.copy(alpha = 0.65f) else colors.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                StepperButton(
                    icon = Icons.Filled.Add,
                    contentDescription = "เพิ่ม$title",
                    enabled = !isDone,
                    onClick = onPlus,
                )
            }
        }
    }
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (enabled) colors.surfaceContainerHighest else colors.surfaceContainer,
        contentColor = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (enabled) colors.outline else Color.Transparent),
        modifier = Modifier.size(56.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun StepperInputDialog(
    title: String,
    initialText: String,
    decimal: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var fieldValue by remember(initialText) {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(0, initialText.length),
            )
        )
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        focusRequester.requestFocus()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = fieldValue,
                onValueChange = { candidate ->
                    val ok = if (decimal) SetInput.isAcceptableWeightText(candidate.text)
                    else SetInput.isAcceptableRepsText(candidate.text)
                    if (ok) fieldValue = candidate
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onConfirm(fieldValue.text) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(fieldValue.text) }) { Text("ตกลง") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ยกเลิก") }
        },
    )
}
