package com.chayakorn.workoutlog.ui.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.RestTimerState
import com.chayakorn.workoutlog.domain.SetInput
import kotlinx.coroutines.delay

/** ความกว้างคอลัมน์ของตารางเซ็ต (หัวตารางกับแถวต้องตรงกัน) */
// รวมความกว้างคงที่ ~234dp เหลือให้คอลัมน์ Previous ~85dp บนจอแคบ 360dp
private val ColSet = 40.dp
private val ColWeight = 70.dp
private val ColReps = 56.dp
private val ColTick = 52.dp
private val ColGap = 4.dp

private val RIR_OPTIONS = listOf(0.0 to "0", 1.0 to "1", 2.0 to "2", 3.0 to "3+")

/** การ์ดของท่า 1 ท่า: หัวการ์ด + ป้ายแนะนำ + โน้ตฟอร์ม + ตารางเซ็ต */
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
) {
    var showNotes by rememberSaveable(block.exerciseId) { mutableStateOf(false) }

    // พื้นการ์ดเข้มกว่าปุ่มในการ์ด (ค่าเริ่มต้นของ M3 Card สีเดียวกับปุ่ม ทำให้มองไม่เห็นขอบปุ่ม)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${block.position}. ${block.name}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${block.doneWorkingSets}/${block.targetSets}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (block.doneWorkingSets >= block.targetSets) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                block.targetMuscle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "เป้า ${block.targetSets} เซ็ต × ${block.minReps}–${block.maxReps} ครั้ง · RIR ${Format.rir(block.targetRir)} · พัก ${block.restSeconds} วิ",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 2.dp),
            )

            block.adviceMessage?.let { message ->
                AdviceBadge(message, highlight = block.canIncrease)
            }

            if (block.formNotes.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showNotes = !showNotes }
                        .padding(vertical = 6.dp),
                ) {
                    Text("คำแนะนำฟอร์ม", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Icon(
                        if (showNotes) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showNotes) "ซ่อน" else "แสดง",
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                AnimatedVisibility(showNotes) {
                    Text(block.formNotes, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                }
            }

            SetTableHeader()
            block.rows.forEach { row ->
                SetRow(
                    row = row,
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
            TextButton(onClick = onAddSet) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("เพิ่มเซ็ต")
            }
        }
    }
}

@Composable
private fun AdviceBadge(message: String, highlight: Boolean) {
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
private fun SetTableHeader() {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(ColGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Set", style = style, color = color, textAlign = TextAlign.Center, modifier = Modifier.width(ColSet))
        Text("Previous", style = style, color = color, modifier = Modifier.weight(1f))
        Text("kg", style = style, color = color, textAlign = TextAlign.Center, modifier = Modifier.width(ColWeight))
        Text("Reps", style = style, color = color, textAlign = TextAlign.Center, modifier = Modifier.width(ColReps))
        Spacer(Modifier.width(ColTick))
    }
}

/** แถวเซ็ต 2 บรรทัด: [Set | Previous | kg | Reps | ✓] และ [RIR 0 1 2 3+] */
@Composable
private fun SetRow(
    row: SetRowUi,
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
    val rowBackground = if (row.isDone) colors.primaryContainer.copy(alpha = 0.35f) else colors.surface.copy(alpha = 0f)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(rowBackground, RoundedCornerShape(12.dp))
            .padding(vertical = 4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ColGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Set: กดสลับ W ⇄ ตัวเลข
            Box(
                Modifier
                    .size(ColSet, 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (row.isWarmup) colors.secondary.copy(alpha = 0.18f) else colors.surfaceContainerHighest)
                    .clickable(onClick = onToggleWarmup),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    row.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (row.isWarmup) colors.secondary else colors.onSurface,
                )
            }
            Text(
                row.previousText ?: "–",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            NumberField(
                value = row.weight, onValueChange = onWeightChange, placeholder = "kg",
                decimal = true, enabled = !row.isDone, isError = row.hasError && SetInput.parseWeight(row.weight) == null,
                modifier = Modifier.width(ColWeight),
            )
            NumberField(
                value = row.reps, onValueChange = onRepsChange, placeholder = repsPlaceholder,
                decimal = false, enabled = !row.isDone, isError = row.hasError && SetInput.parseReps(row.reps) == null,
                modifier = Modifier.width(ColReps),
            )
            TickButton(done = row.isDone, onClick = onTick)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(ColGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "RIR",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(ColSet),
            )
            RIR_OPTIONS.forEach { (value, label) ->
                RirButton(label, selected = row.rir == value, enabled = !row.isDone, onClick = { onRirSelect(value) }, modifier = Modifier.weight(1f))
            }
            if (canRemove) {
                IconButton(onClick = onRemove, modifier = Modifier.size(ColTick, 40.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "ลบแถว", tint = colors.onSurfaceVariant)
                }
            } else {
                Spacer(Modifier.width(ColTick))
            }
        }
    }
}

@Composable
private fun RirButton(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.secondary else colors.surfaceContainerHighest)
            .border(1.dp, if (selected) colors.secondary else colors.outline, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                selected -> colors.onSecondary
                enabled -> colors.onSurface
                else -> colors.onSurfaceVariant.copy(alpha = 0.5f)
            },
        )
    }
}

/** ปุ่มติ๊กจบเซ็ตขนาดใหญ่ */
@Composable
private fun TickButton(done: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(ColTick, 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (done) colors.primary else colors.surfaceContainerHighest)
            .border(2.dp, if (done) colors.primary else colors.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = if (done) "ยกเลิกเซ็ตนี้" else "จบเซ็ต",
            tint = if (done) colors.onPrimary else colors.onSurfaceVariant,
            modifier = Modifier.size(30.dp),
        )
    }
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
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium.copy(
            color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Next,
        ),
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier.height(48.dp),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (enabled) colors.background else colors.surface.copy(alpha = 0f), shape)
                    .border(
                        width = if (isError) 2.dp else 1.dp,
                        color = when {
                            isError -> colors.error
                            enabled -> colors.outline
                            else -> colors.surface.copy(alpha = 0f)
                        },
                        shape = shape,
                    )
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                    )
                }
                inner()
            }
        },
    )
}

/** แถบจับเวลาพักลอยด้านล่างหน้าจอ */
@Composable
fun RestTimerBar(
    state: RestTimerState,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onSkip: () -> Unit,
    onFinished: () -> Unit,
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

    Surface(
        color = colors.surfaceContainerHighest,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 8.dp,
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth(),
    ) {
        Column {
            LinearProgressIndicator(
                progress = { state.fractionRemaining(now) },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = colors.primary,
                trackColor = colors.surfaceContainerHigh,
            )
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "พัก · ${state.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        Format.countdown(state.remainingMillis(now)),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.primary,
                    )
                }
                TimerButton("−15", onMinus)
                TimerButton("+15", onPlus)
                TimerButton("ข้าม", onSkip)
            }
        }
    }
}

@Composable
private fun TimerButton(label: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
        modifier = Modifier.height(48.dp),
        shape = CircleShape,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
