package com.chayakorn.workoutlog.ui.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.PlateCalculator
import com.chayakorn.workoutlog.domain.ProgressionAdvice
import com.chayakorn.workoutlog.domain.RestTimerState
import com.chayakorn.workoutlog.domain.SetInput
import com.chayakorn.workoutlog.domain.SpokenText
import com.chayakorn.workoutlog.domain.WarmupCalculator
import com.chayakorn.workoutlog.domain.WarmupSet
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.rememberFullSheetState
import com.chayakorn.workoutlog.ui.common.rememberReducedMotion
import com.chayakorn.workoutlog.ui.theme.WarningColor
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlinx.coroutines.delay

/** ความกว้างคอลัมน์ของตารางเซ็ต (หัวตารางกับแถวต้องตรงกัน) */
// รวมความกว้างคงที่ 246dp + ช่องว่าง 15dp = 261dp เหลือให้ Previous ~67dp บนจอแคบ 360dp
private val ColSet = 44.dp
private val ColWeight = 60.dp
private val ColReps = 50.dp
private val ColRir = 44.dp
private val ColTick = 48.dp
private val ColGap = 3.dp
private val SetRowHeight = 48.dp

private val RIR_OPTIONS = listOf(0.0 to "0", 1.0 to "1", 2.0 to "2", 3.0 to "3+")

/** ท่านี้ทำครบเป้าแล้ว และไม่มีแถวที่ยังไม่ได้ติ๊กค้างอยู่ */
internal fun ExerciseBlockUi.isAllComplete(): Boolean =
    doneWorkingSets >= targetSets && rows.none { !it.isDone }

/** ย่อข้อความ Previous จาก "60kg x 8 @2RIR" เป็น "60×8\n@2" เพื่อให้พอดีคอลัมน์แคบ */
private fun formatCompactPrevious(previousText: String?): String {
    if (previousText.isNullOrBlank()) return "–"
    val parts = previousText.split(" @", limit = 2)
    val main = parts[0].replace("kg x ", "×").trim()
    val rir = parts.getOrNull(1)?.removeSuffix("RIR")?.trim()
    return if (!rir.isNullOrEmpty()) "$main\n@$rir" else main
}

/** สรุปเซ็ตแบบสั้นเมื่อพับการ์ด เช่น "65×6 · 65×6" */
private fun formatCollapsedSummary(block: ExerciseBlockUi): String {
    val doneWorking = block.rows.filter { it.isDone && !it.isWarmup }
    val doneSets = if (doneWorking.isNotEmpty()) doneWorking else block.rows.filter { it.isDone }
    if (doneSets.isEmpty()) return "เป้า ${block.targetSets} เซ็ต × ${block.minReps}–${block.maxReps} ครั้ง"
    return doneSets.joinToString(" · ") { "${it.weight}×${it.reps}" }
}

/** การ์ดของท่า 1 ท่า: หัวการ์ด (แตะพับ/กางได้) + ป้ายแนะนำ + โน้ตฟอร์ม + ตารางเซ็ตบรรทัดเดียว */
@Composable
fun ExerciseCard(
    block: ExerciseBlockUi,
    onWeightChange: (Long, String) -> Unit,
    onRepsChange: (Long, String) -> Unit,
    onRirSelect: (Long, Double) -> Unit,
    onToggleWarmup: (Long) -> Unit,
    onTick: (SetRowUi) -> Unit,
    onRemoveRow: (Long) -> Unit,
    onAddSet: () -> Unit,
    onOpenWarmup: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSwap: () -> Unit,
    onRevertSwap: () -> Unit,
    onRemoveAdded: () -> Unit,
    onStartRest: () -> Unit,
) {
    val isComplete = block.isAllComplete()
    var expanded by rememberSaveable(block.exerciseId) { mutableStateOf(!isComplete) }
    var wasComplete by rememberSaveable(block.exerciseId) { mutableStateOf(isComplete) }
    var showNotes by rememberSaveable(block.exerciseId) { mutableStateOf(false) }

    // พับอัตโนมัติเมื่อเพิ่งทำครบ และกางกลับถ้ามีการเพิ่ม/ยกเลิกเซ็ตจนยังไม่ครบ
    LaunchedEffect(isComplete) {
        if (isComplete && !wasComplete) {
            expanded = false
        } else if (!isComplete && wasComplete) {
            expanded = true
        }
        wasComplete = isComplete
    }

    val colors = MaterialTheme.colorScheme
    val isTargetReached = block.doneWorkingSets >= block.targetSets

    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            // หัวการ์ด: แตะเพื่อกางหรือพับได้ทุกเมื่อ
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
            ) {
                // ป้ายเลขลำดับท่า
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isTargetReached) colors.primaryContainer else colors.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${block.position}",
                        style = MaterialTheme.typography.labelLarge.tabular().let {
                            val fitted = fitNumberFontSize("${block.position}", it.fontSize, 22.dp)
                            // ย่อความสูงบรรทัดด้วย ไม่ให้เกินกรอบ 26dp ที่ตัวอักษรใหญ่
                            it.copy(fontSize = fitted, lineHeight = fitted)
                        },
                        maxLines = 1,
                        softWrap = false,
                        color = if (isTargetReached) colors.onPrimaryContainer else colors.onSurface,
                    )
                }
                Text(
                    block.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = if (expanded) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (expanded) {
                    ExerciseHistoryIconButton(
                        exerciseName = block.name,
                        onClick = onOpenHistory,
                    )
                }
                // ป้าย เสร็จ/เป้า (มีไอคอนเช็ก + พื้นเขียวมะนาวเมื่อทำครบเป้า)
                Surface(
                    color = if (isTargetReached) colors.primary else colors.surfaceContainerHighest,
                    contentColor = if (isTargetReached) colors.onPrimary else colors.onSurfaceVariant,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        if (isComplete) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "ทำครบเป้า",
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            "${block.doneWorkingSets}/${block.targetSets}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                        )
                    }
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "พับการ์ดท่า" else "กางการ์ดท่า",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            // สรุปสั้นๆ เมื่อพับการ์ด
            AnimatedVisibility(visible = !expanded) {
                Text(
                    formatCollapsedSummary(block),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp, start = 34.dp),
                )
            }

            // เนื้อหาเต็มของท่าเมื่อกางออก
            AnimatedVisibility(visible = expanded) {
                Column {
                    ExerciseChangeBadges(
                        block = block,
                        onRevertSwap = onRevertSwap,
                        onRemoveAdded = onRemoveAdded,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    val restText = Format.countdown(block.restSeconds * 1000L)
                    val summaryLine = buildList {
                        add("${block.targetSets} × ${block.minReps}–${block.maxReps}")
                        add("RIR ${Format.rir(block.targetRir)}")
                        if (block.isSuperseded) add("พัก $restText")
                        if (block.targetMuscle.isNotBlank()) add(block.targetMuscle)
                    }.joinToString(" · ")
                    if (block.isSuperseded) {
                        Text(
                            summaryLine,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                summaryLine,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            StartRestPillButton(
                                restText = restText,
                                exerciseName = block.name,
                                onClick = onStartRest,
                            )
                        }
                    }

                    block.adviceMessage?.let { message ->
                        AdviceBadge(message, highlight = block.canIncrease)
                    }

                    // แถวปุ่มเสริมของท่า: ฟอร์ม + Warm-up + สลับท่า (อยู่บรรทัดเดียวบนจอ 360dp)
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val compactSwap = block.formNotes.isNotBlank() && (fontScale > 1.15f || maxWidth < 310.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (block.formNotes.isNotBlank()) {
                                TextButton(
                                    onClick = { showNotes = !showNotes },
                                    colors = ButtonDefaults.textButtonColors(contentColor = colors.secondary),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .semantics {
                                            contentDescription = if (showNotes) "ซ่อนคำแนะนำฟอร์ม" else "แสดงคำแนะนำฟอร์ม"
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
                                        if (showNotes) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            TextButton(
                                onClick = onOpenWarmup,
                                colors = ButtonDefaults.textButtonColors(contentColor = colors.primary),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .semantics { contentDescription = "เปิดตัวช่วย Warm-up" },
                            ) {
                                Icon(
                                    Icons.Filled.Whatshot,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Warm-up",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.clearAndSetSemantics {},
                                )
                            }
                            if (block.canSwap) {
                                Spacer(Modifier.weight(1f))
                                SwapExerciseActionButton(onClick = onOpenSwap, iconOnly = compactSwap)
                            }
                        }
                    }
                    if (block.formNotes.isNotBlank()) {
                        AnimatedVisibility(showNotes) {
                            Text(
                                block.formNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                    }

                    if (block.isDumbbell) {
                        Text(
                            text = "กรอกน้ำหนักต่อลูก (ข้างเดียว)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                        )
                    }

                    SetTableHeader(isDumbbell = block.isDumbbell)
                    val targetWeightKg = (block.advice as? ProgressionAdvice.IncreaseWeight)?.newWeightKg
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        var warmupCount = 0
                        block.rows.forEach { row ->
                            val warmupNumber = if (row.isWarmup) ++warmupCount else 0
                            SetRow(
                                row = row,
                                warmupNumber = warmupNumber,
                                minReps = block.minReps,
                                maxReps = block.maxReps,
                                targetWeightKg = if (!row.isWarmup) targetWeightKg else null,
                                repsPlaceholder = "${block.minReps}–${block.maxReps}",
                                canRemove = !row.isDone && block.rows.size > 1,
                                onWeightChange = { onWeightChange(row.key, it) },
                                onRepsChange = { onRepsChange(row.key, it) },
                                onRirSelect = { onRirSelect(row.key, it) },
                                onToggleWarmup = { onToggleWarmup(row.key) },
                                onTick = { onTick(row) },
                                onRemove = { onRemoveRow(row.key) },
                            )
                        }
                    }
                    if (!block.isSuperseded) {
                        TextButton(
                            onClick = onAddSet,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("เพิ่มเซ็ต", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

/** ปุ่มเริ่มจับเวลาพักเองทรงเม็ดยาบนการ์ดท่า */
@Composable
private fun StartRestPillButton(
    restText: String,
    exerciseName: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // ครอบด้วย Box ขนาด 48dp ให้กดง่าย แต่ยังคงทรงเม็ดยาขนาดกะทัดรัดด้านใน
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "เริ่มพัก $restText ของ $exerciseName" },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color.Transparent,
            contentColor = colors.primary,
            border = BorderStroke(1.dp, colors.primary),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.heightIn(min = 32.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clearAndSetSemantics {},
            ) {
                Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(14.dp))
                Text(
                    "พัก $restText",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** ป้ายสถานะการสลับ/เพิ่มท่าเฉพาะรอบนี้ และปุ่มเปลี่ยนกลับหรือเอาออก */
@Composable
internal fun ExerciseChangeBadges(
    block: ExerciseBlockUi,
    onRevertSwap: () -> Unit,
    onRemoveAdded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (block.replacesName == null && !block.isAdded && !block.isSuperseded) return
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (block.replacesName != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    Surface(
                        color = colors.primaryContainer,
                        contentColor = colors.primary,
                        shape = RoundedCornerShape(8.dp),
                                        ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "แทน ${block.replacesName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (block.canRevert) {
                    TextButton(
                        onClick = onRevertSwap,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("เปลี่ยนกลับ", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        if (block.isAdded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    Surface(
                        color = colors.primaryContainer,
                        contentColor = colors.primary,
                        shape = RoundedCornerShape(8.dp),
                                        ) {
                        Text(
                            text = "+ เพิ่มเฉพาะรอบนี้",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                if (block.canRemove) {
                    TextButton(
                        onClick = onRemoveAdded,
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("เอาออก", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        if (block.isSuperseded) {
            Surface(
                color = colors.surfaceContainerHighest,
                contentColor = colors.onSurfaceVariant,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = "สลับไปท่าอื่นแล้ว",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** ปุ่มไอคอนเปิดดูประวัติ 5 รอบล่าสุดและ PR ของท่านี้ */
@Composable
internal fun ExerciseHistoryIconButton(
    exerciseName: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "ดูประวัติของ $exerciseName",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.History,
            contentDescription = "ดูประวัติของ $exerciseName",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** ปุ่ม "สลับท่า" พื้นโปร่ง ขอบ primary บางๆ มุม 8dp สูง 34dp (พื้นที่แตะ 48dp; ย่อเหลือไอคอนได้เมื่อพื้นที่แคบ) */
@Composable
internal fun SwapExerciseActionButton(
    onClick: () -> Unit,
    iconOnly: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .then(
                if (iconOnly) Modifier.semantics { contentDescription = "สลับท่า" } else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color.Transparent,
            contentColor = colors.primary,
            border = BorderStroke(1.dp, colors.primary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .heightIn(min = 34.dp)
                .then(if (iconOnly) Modifier.widthIn(min = 34.dp) else Modifier),
        ) {
            if (iconOnly) {
                Box(
                    modifier = Modifier.padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "สลับท่า",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AdviceBadge(message: String, highlight: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .background(if (highlight) colors.primaryContainer else colors.surfaceContainerHighest, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        if (highlight) {
            Icon(Icons.AutoMirrored.Outlined.TrendingUp, contentDescription = null, tint = colors.onPrimaryContainer)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlight) colors.onPrimaryContainer else colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun SetTableHeader(isDumbbell: Boolean = false) {
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val fontScale = LocalDensity.current.fontScale
    val weightLabel = if (isDumbbell && fontScale <= 1.15f) "kg/ลูก" else "kg"
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(ColGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Set", style = style, color = color, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.width(ColSet))
        Text(if (fontScale > 1.3f) "Prev" else "Previous", style = style, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(weightLabel, style = style, color = color, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.width(ColWeight))
        Text("Reps", style = style, color = color, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.width(ColReps))
        Text("RIR", style = style, color = color, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.width(ColRir))
        Spacer(Modifier.width(ColTick))
    }
}

/** แถวเซ็ตบรรทัดเดียวแบบกระชับ: [Set | Previous | kg | Reps | RIR | ✓] */
@Composable
private fun SetRow(
    row: SetRowUi,
    warmupNumber: Int,
    minReps: Int,
    maxReps: Int,
    targetWeightKg: Double?,
    repsPlaceholder: String,
    canRemove: Boolean,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onRirSelect: (Double) -> Unit,
    onToggleWarmup: () -> Unit,
    onTick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // แอนิเมชันเปลี่ยนสีพื้นหลังแถวอย่างนุ่มนวลเมื่อติ๊กจบเซ็ต
    val rowBackground by animateColorAsState(
        targetValue = if (row.isDone) colors.primary.copy(alpha = 0.18f) else Color.Transparent,
        label = "setRowBackground",
    )
    val errorText = if (row.hasError) SetInput.errorMessage(row.weight, row.reps) else null
    val setName = SpokenText.setName(row.isWarmup, row.label, warmupNumber)

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(rowBackground, RoundedCornerShape(10.dp)),
            horizontalArrangement = Arrangement.spacedBy(ColGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SetBadgeButton(
                label = row.label,
                menuDescription = SpokenText.setMenuButton(row.isWarmup, row.label, warmupNumber),
                isWarmup = row.isWarmup,
                isDone = row.isDone,
                canRemove = canRemove,
                onToggleWarmup = onToggleWarmup,
                onRemove = onRemove,
            )
            Text(
                formatCompactPrevious(row.previousText),
                style = MaterialTheme.typography.bodySmall.tabular().copy(lineHeight = 16.sp),
                color = if (row.isDone) colors.onSurface.copy(alpha = 0.8f) else colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics {
                        contentDescription = SpokenText.previousSet(row.previousText)
                    },
            )
            NumberField(
                value = row.weight, onValueChange = onWeightChange, placeholder = "kg",
                decimal = true, enabled = !row.isDone, isError = row.hasError && SetInput.parseWeight(row.weight) == null,
                fieldDescription = SpokenText.weightField(setName, row.weight, targetWeightKg),
                width = ColWeight,
            )
            NumberField(
                value = row.reps, onValueChange = onRepsChange, placeholder = repsPlaceholder,
                decimal = false, enabled = !row.isDone, isError = row.hasError && SetInput.parseReps(row.reps) == null,
                fieldDescription = SpokenText.repsField(setName, row.reps, minReps, maxReps),
                width = ColReps,
            )
            RirPickerButton(
                setName = setName,
                rir = row.rir,
                isWarmup = row.isWarmup,
                enabled = !row.isDone,
                onSelect = onRirSelect,
            )
            TickButton(setName = setName, done = row.isDone, onClick = onTick)
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                modifier = Modifier
                    .padding(start = 4.dp, top = 2.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** ช่อง Set: แตะเปิดเมนูสลับ Warm-up / Working set และลบแถว */
@Composable
private fun SetBadgeButton(
    label: String,
    menuDescription: String,
    isWarmup: Boolean,
    isDone: Boolean,
    canRemove: Boolean,
    onToggleWarmup: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        Box(
            Modifier
                .width(ColSet)
                .heightIn(min = SetRowHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        isDone -> Color.Transparent
                        isWarmup -> colors.primary.copy(alpha = 0.16f)
                        else -> colors.surfaceContainerHighest
                    }
                )
                .clickable(role = Role.Button) { menuOpen = true }
                .semantics { contentDescription = menuDescription },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = if (isWarmup) colors.primary else colors.onSurface,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Working set") },
                trailingIcon = if (!isWarmup) {
                    { Icon(Icons.Filled.Check, contentDescription = "เลือกอยู่", tint = colors.primary) }
                } else null,
                onClick = {
                    menuOpen = false
                    if (isWarmup) onToggleWarmup()
                },
            )
            DropdownMenuItem(
                text = { Text("Warm-up") },
                trailingIcon = if (isWarmup) {
                    { Icon(Icons.Filled.Check, contentDescription = "เลือกอยู่", tint = colors.primary) }
                } else null,
                onClick = {
                    menuOpen = false
                    if (!isWarmup) onToggleWarmup()
                },
            )
            if (canRemove) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("ลบแถว", color = colors.error) },
                    onClick = {
                        menuOpen = false
                        onRemove()
                    },
                )
            }
        }
    }
}

/** ปุ่มเลือก RIR แบบกะทัดรัดในแถวเดียว: แตะเปิด DropdownMenu (0, 1, 2, 3+, ไม่ระบุ) */
@Composable
private fun RirPickerButton(
    setName: String,
    rir: Double?,
    isWarmup: Boolean,
    enabled: Boolean,
    onSelect: (Double) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    val selected = rir != null
    val shape = RoundedCornerShape(10.dp)

    Box {
        Box(
            Modifier
                .width(ColRir)
                .heightIn(min = SetRowHeight)
                .clip(shape)
                .background(
                    when {
                        !enabled -> Color.Transparent
                        selected -> colors.secondary
                        else -> colors.surfaceContainerHighest
                    }
                )
                .border(
                    width = 1.dp,
                    color = when {
                        !enabled -> Color.Transparent
                        selected -> colors.secondary
                        else -> colors.outline
                    },
                    shape = shape,
                )
                .clickable(enabled = enabled, role = Role.Button) { menuOpen = true }
                .semantics {
                    contentDescription = SpokenText.rirButton(setName)
                    stateDescription = SpokenText.rirState(rir)
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = rir?.let(Format::rir) ?: if (enabled) "RIR" else "–",
                style = if (selected) MaterialTheme.typography.labelLarge.tabular() else MaterialTheme.typography.bodySmall,
                color = when {
                    !enabled && selected -> colors.onSurface
                    !enabled -> colors.onSurface.copy(alpha = 0.8f)
                    selected -> colors.onSecondary
                    else -> colors.onSurfaceVariant
                },
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            Column(
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "RIR = เหลือแรงอีกกี่ครั้ง",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface,
                )
                if (!isWarmup) {
                    Text(
                        text = "ไม่ใส่ก็จดได้ แต่จะไม่นับเป็นเซ็ตต่อกล้ามเนื้อ",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider()
            RIR_OPTIONS.forEach { (value, optionLabel) ->
                val isCurrent = rir == value
                DropdownMenuItem(
                    text = { Text("RIR $optionLabel") },
                    trailingIcon = if (isCurrent) {
                        { Icon(Icons.Filled.Check, contentDescription = "เลือกอยู่", tint = colors.secondary) }
                    } else null,
                    onClick = {
                        menuOpen = false
                        if (!isCurrent) onSelect(value)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("ไม่ระบุ", color = colors.onSurfaceVariant) },
                trailingIcon = if (rir == null) {
                    { Icon(Icons.Filled.Check, contentDescription = "เลือกอยู่", tint = colors.onSurfaceVariant) }
                } else null,
                onClick = {
                    menuOpen = false
                    // ส่งค่าที่เลือกอยู่ซ้ำเพื่อล้างค่าตามพฤติกรรม onRirSelect ของ ViewModel
                    rir?.let(onSelect)
                },
            )
        }
    }
}

/** ปุ่มติ๊กจบเซ็ต พร้อมแอนิเมชันเด้งและเปลี่ยนสี/ไอคอนตอนติ๊ก */
@Composable
private fun TickButton(setName: String, done: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val reducedMotion = rememberReducedMotion()
    val scale = remember { Animatable(1f) }
    var wasDone by remember { mutableStateOf(done) }

    // เด้งเบาๆ (1 -> 1.08 -> 1) เฉพาะตอนเปลี่ยนจากยังไม่จบเป็นจบเซ็ต
    LaunchedEffect(done, reducedMotion) {
        if (done && !wasDone && !reducedMotion) {
            scale.snapTo(1f)
            scale.animateTo(
                targetValue = 1.08f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh,
                ),
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        } else if (reducedMotion) {
            scale.snapTo(1f)
        }
        wasDone = done
    }

    val bgColor by animateColorAsState(
        targetValue = if (done) colors.primary else colors.surfaceContainerHighest,
        label = "tickBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (done) colors.primary else colors.outline,
        label = "tickBorder",
    )
    val iconTint by animateColorAsState(
        targetValue = if (done) colors.onPrimary else colors.onSurfaceVariant,
        label = "tickIconTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (done) 1.08f else 0.92f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tickIconScale",
    )

    Box(
        Modifier
            .width(ColTick)
            .heightIn(min = SetRowHeight)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(2.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = SpokenText.tickAction(setName, done) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
    }
}

/**
 * ลดขนาดตัวเลขเท่าที่จำเป็นให้พอดีความกว้างของช่อง เช่น "13.75" หรือ "12–15" ที่ตัวอักษร 1.5 เท่า
 * (ช่องแคบคงที่และเป็นบรรทัดเดียว ถ้าล้นตัวเลขจะหายไปทั้งช่อง)
 */
@Composable
private fun fitNumberFontSize(text: String, base: TextUnit, available: Dp): TextUnit {
    if (text.isEmpty() || !base.isSpecified) return base
    val widthEm = text.sumOf { if (it == '.' || it == ',') 0.3 else 0.6 }.toFloat()
    val maxSize = with(LocalDensity.current) { (available / widthEm).toSp() }
    return if (base > maxSize) maxSize else base
}

/** ช่องกรอกตัวเลข ตัวใหญ่ จัดกึ่งกลาง เปิดแป้นตัวเลข */
@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    decimal: Boolean,
    enabled: Boolean,
    isError: Boolean,
    fieldDescription: String,
    width: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    var state by remember { mutableStateOf(TextFieldValue(value)) }
    val fieldValue = state.copy(text = value)
    val currentValue by rememberUpdatedState(value)
    // รอ 1 เฟรมหลังได้โฟกัส เพื่อไม่ให้ตำแหน่งเคอร์เซอร์จากการแตะเขียนทับการเลือกทั้งหมด
    LaunchedEffect(isFocused) {
        if (isFocused && currentValue.isNotEmpty()) {
            withFrameNanos { }
            val latest = currentValue
            if (latest.isNotEmpty()) {
                state = state.copy(text = latest, selection = TextRange(0, latest.length))
            }
        }
    }
    val placeholderStyle = MaterialTheme.typography.bodySmall
    val valueStyle = MaterialTheme.typography.titleMedium.tabular()
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> colors.error
            isFocused && enabled -> colors.primary
            enabled -> colors.outline
            else -> Color.Transparent
        },
        label = "numberFieldBorder",
    )
    BasicTextField(
        value = fieldValue,
        onValueChange = { new ->
            state = new
            if (new.text != value) onValueChange(new.text)
        },
        enabled = enabled,
        singleLine = true,
        interactionSource = interactionSource,
        textStyle = valueStyle.copy(
            fontSize = fitNumberFontSize(value, valueStyle.fontSize, width - 11.dp),
            // คงความคมชัดของตัวเลขเมื่อติ๊กจบเซ็ตแล้ว
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Next,
        ),
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier
            .width(width)
            .heightIn(min = SetRowHeight)
            .semantics { contentDescription = fieldDescription },
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = SetRowHeight)
                    .background(if (enabled) colors.background else Color.Transparent, shape)
                    .border(
                        width = if (isError || (isFocused && enabled)) 2.dp else 1.dp,
                        color = borderColor,
                        shape = shape,
                    )
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        style = placeholderStyle.copy(
                            fontSize = fitNumberFontSize(placeholder, placeholderStyle.fontSize, width - 10.dp),
                            letterSpacing = 0.sp,
                        ),
                        color = colors.onSurfaceVariant.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                inner()
            }
        },
    )
}

/** แถบจับเวลาพักลอยด้านล่างหน้าจอแบบเม็ดยาสีเขียวมะนาว */
@Composable
fun RestTimerBar(
    state: RestTimerState,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onSkip: () -> Unit,
    onFinished: () -> Unit,
    onClick: () -> Unit = {},
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.endAtMillis) {
        while (true) {
            now = System.currentTimeMillis()
            if (state.isFinished(now)) {
                onFinished()
                break
            }
            delay(200)
        }
    }
    val colors = MaterialTheme.colorScheme
    val pillShape = RoundedCornerShape(16.dp)

    Surface(
        color = colors.primary,
        contentColor = colors.onPrimary,
        shape = pillShape,
        shadowElevation = 8.dp,
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .fillMaxWidth(),
    ) {
        Column(
            Modifier
                .clip(pillShape)
                .clickable(onClickLabel = "ขยายตัวจับเวลา", onClick = onClick),
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
                val remainingMillis = state.remainingMillis(now)
                Text(
                    Format.countdown(remainingMillis),
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics {
                            contentDescription = SpokenText.restRemaining(remainingMillis)
                        },
                )
                TimerAdjustChip(
                    label = "−15",
                    description = SpokenText.adjustRest(-RestTimerState.ADJUST_STEP_SECONDS),
                    onClick = onMinus,
                )
                TimerAdjustChip(
                    label = "+15",
                    description = SpokenText.adjustRest(RestTimerState.ADJUST_STEP_SECONDS),
                    onClick = onPlus,
                )
                TextButton(
                    onClick = onSkip,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onPrimary),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(
                        "ข้าม",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { state.fractionRemaining(now) },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = colors.onPrimary.copy(alpha = 0.8f),
                trackColor = colors.onPrimary.copy(alpha = 0.2f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun TimerAdjustChip(
    label: String,
    description: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = colors.onPrimary.copy(alpha = 0.14f),
            contentColor = colors.onPrimary,
            shape = RoundedCornerShape(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

/** น้ำหนักทำงานตั้งต้น: แถว working แรกที่ยังไม่ติ๊ก (ถ้าว่างใช้แถว working แรก) */
private fun initialWorkingWeightText(block: ExerciseBlockUi): String {
    val firstUndoneWorking = block.rows.firstOrNull { !it.isWarmup && !it.isDone }
    if (firstUndoneWorking != null && firstUndoneWorking.weight.isNotBlank()) {
        return firstUndoneWorking.weight
    }
    return block.rows.firstOrNull { !it.isWarmup }?.weight.orEmpty()
}

/** กล่องตัวช่วยคำนวณเซ็ต Warm-up และแผ่นน้ำหนักต่อข้าง (บาร์เบล) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarmupHelperSheet(
    block: ExerciseBlockUi,
    onApply: (List<WarmupSet>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberFullSheetState()
    var weightText by rememberSaveable(block.exerciseId) { mutableStateOf(initialWorkingWeightText(block)) }
    val workingKg = SetInput.parseWeight(weightText)
    val isBarbell = block.isBarbell
    val warmupSets = remember(workingKg, isBarbell) {
        if (workingKg != null) WarmupCalculator.plan(workingKg, isBarbell = isBarbell) else emptyList()
    }
    val workingPlates = remember(workingKg, isBarbell) {
        if (isBarbell && workingKg != null && workingKg > 0.0) PlateCalculator.perSide(workingKg) else null
    }
    val hasPendingWarmups = remember(block.rows) { block.rows.any { it.isWarmup && !it.isDone } }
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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("ตัวช่วย Warm-up", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                val subtitle = buildString {
                    append(block.name)
                    if (isBarbell) append(" · บาร์เบล (${Format.kg(PlateCalculator.DEFAULT_BAR_KG)} kg)")
                    else if (block.equipment.isNotBlank()) append(" · ${block.equipment}")
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            // ช่องกรอกน้ำหนักทำงาน (แก้ได้ทันทีเพื่อดูแผนและแผ่นน้ำหนัก)
            OutlinedTextField(
                value = weightText,
                onValueChange = { if (SetInput.isAcceptableWeightText(it)) weightText = it },
                label = { Text("น้ำหนักทำงาน") },
                suffix = { Text("kg") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // รายการเซ็ต Warm-up ที่แนะนำ
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "เซ็ต Warm-up แนะนำ",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                )
                when {
                    workingKg == null || workingKg <= 0.0 -> {
                        Text(
                            "กรอกน้ำหนักทำงานเพื่อคำนวณเซ็ต Warm-up",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    warmupSets.isEmpty() -> {
                        Text(
                            if (isBarbell && workingKg <= PlateCalculator.DEFAULT_BAR_KG)
                                "น้ำหนักทำงานไม่เกินบาร์เปล่า (${Format.kg(PlateCalculator.DEFAULT_BAR_KG)} kg) ไม่มีเซ็ต Warm-up"
                            else
                                "น้ำหนักน้อยเกินกว่าจะสร้างเซ็ต Warm-up",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    else -> {
                        Surface(
                            color = colors.surfaceContainerHighest,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                warmupSets.forEachIndexed { index, set ->
                                    if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                                    val plateNote = if (isBarbell) {
                                        PlateCalculator.formatSidePlates(PlateCalculator.perSide(set.weightKg))
                                    } else {
                                        null
                                    }
                                    val line = if (plateNote != null) {
                                        "${Format.kg(set.weightKg)} kg × ${set.reps} · $plateNote"
                                    } else {
                                        "${Format.kg(set.weightKg)} kg × ${set.reps}"
                                    }
                                    Text(
                                        line,
                                        style = MaterialTheme.typography.bodyMedium.tabular(),
                                        color = colors.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // แถวน้ำหนักทำงานพร้อมแผ่นต่อข้าง (เฉพาะบาร์เบล)
            if (workingPlates != null && workingKg != null) {
                val hasWarning = workingPlates.isBelowBar || workingPlates.remainderKg > 0.0
                Surface(
                    color = if (hasWarning) WarningColor.copy(alpha = 0.16f) else colors.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            "น้ำหนักทำงาน · ${Format.kg(workingKg)} kg",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = if (hasWarning) WarningColor else colors.onPrimaryContainer,
                        )
                        Text(
                            PlateCalculator.formatSidePlates(workingPlates),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = if (hasWarning) colors.onSurface else colors.onPrimaryContainer,
                        )
                    }
                }
            }

            if (hasPendingWarmups && warmupSets.isNotEmpty()) {
                Text(
                    "จะแทนที่แถว Warm-up ที่ยังไม่ติ๊กของท่านี้",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("ปิด")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onApply(warmupSets) },
                    enabled = warmupSets.isNotEmpty(),
                ) {
                    Text("เพิ่มเป็นเซ็ต Warm-up")
                }
            }
        }
    }
}
