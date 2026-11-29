package com.chayakorn.workoutlog.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.RestTimerState
import com.chayakorn.workoutlog.timer.RestTimerController
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlinx.coroutines.delay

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
    val restTimer by RestTimerController.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }

    RequestNotificationPermission()

    // กันหน้าจอดับระหว่างซ้อม
    DisposableEffect(view, state.keepScreenOn) {
        view.keepScreenOn = state.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "กลับหน้าหลัก (ยังไม่จบการซ้อม)")
                        }
                    },
                    title = {
                        Column {
                            SessionTimer(state.startedAt)
                            Text(
                                state.routineName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::onToggleKeepScreenOn) {
                            Icon(
                                if (state.keepScreenOn) Icons.Filled.LightMode else Icons.Outlined.LightMode,
                                contentDescription = if (state.keepScreenOn) "กันจอดับ: เปิด" else "กันจอดับ: ปิด",
                                tint = if (state.keepScreenOn) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(onClick = { showFinishDialog = true }, modifier = Modifier.padding(end = 8.dp)) {
                            Text("Finish")
                        }
                    },
                )
                // แถบความคืบหน้ารวมทั้งรอบ เทียบเซ็ตที่ทำแล้วกับเซ็ตเป้าหมายทั้งหมด
                if (!state.isLoading && !state.sessionMissing && state.blocks.isNotEmpty()) {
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
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        // ปิดช่องว่างและจุดท้ายแถบของ Material 3 ให้เป็นแถบเรียบต่อเนื่อง
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
        },
        bottomBar = {
            restTimer?.let { timer ->
                RestTimerBar(
                    state = timer,
                    onMinus = { RestTimerController.adjust(-RestTimerState.ADJUST_STEP_SECONDS) },
                    onPlus = { RestTimerController.adjust(RestTimerState.ADJUST_STEP_SECONDS) },
                    onSkip = RestTimerController::skip,
                    onFinished = RestTimerController::complete,
                )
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
            else -> LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize().imePadding(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                // สั่นเบาๆ ตอบสนองเมื่อบันทึกสำเร็จ
                                view.performHapticFeedback(
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                                    else HapticFeedbackConstants.VIRTUAL_KEY
                                )
                            }
                        },
                        onRemoveRow = { key -> viewModel.onRemoveRow(id, key) },
                        onAddSet = { viewModel.onAddSet(id) },
                    )
                }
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
