package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.domain.ExerciseGoalProgress
import com.chayakorn.workoutlog.domain.ExerciseGoals
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.OutlinedButton
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.tabular

/** การ์ดแสดงและจัดการเป้าน้ำหนักและจำนวนครั้งของท่าฝึก 1 ท่า */
@Composable
fun ExerciseGoalCard(
    progress: ExerciseGoalProgress?,
    onSave: (weightKg: Double, reps: Int) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var dialogOpen by remember { mutableStateOf(false) }
    var confirmDeleteOpen by remember { mutableStateOf(false) }

    if (dialogOpen) {
        ExerciseGoalDialog(
            initialProgress = progress,
            onSave = { weightKg, reps ->
                onSave(weightKg, reps)
                dialogOpen = false
            },
            onRequestDelete = { confirmDeleteOpen = true },
            onDismiss = { dialogOpen = false },
        )
    }

    if (confirmDeleteOpen) {
        ConfirmDialog(
            title = "ลบเป้าของท่านี้?",
            message = "ต้องการลบเป้าน้ำหนักและจำนวนครั้งที่ตั้งไว้ใช่หรือไม่?",
            confirmLabel = "ลบเป้า",
            onConfirm = {
                onDelete()
                dialogOpen = false
            },
            onDismiss = { confirmDeleteOpen = false },
        )
    }

    WorkoutCard(modifier = modifier.fillMaxWidth()) {
        if (progress == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ตั้งเป้าน้ำหนักของท่านี้",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { dialogOpen = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("ตั้งเป้า")
                }
            }
        } else {
            val goal = progress.goal
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "เป้า ${Format.kg(goal.weightKg)} kg × ${goal.reps}",
                        style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { dialogOpen = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("แก้เป้า")
                    }
                }

                LinearProgressIndicator(
                    progress = { progress.fraction },
                    color = colors.primary,
                    trackColor = colors.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )

                val statusText = when {
                    progress.isReached -> "ถึงเป้าแล้ว เมื่อ ${ThaiDates.shortDateWithYear(progress.reachedAt!!)}"
                    progress.bestWeightKg == null -> "ยังไม่มีเซ็ตที่ได้ ${goal.reps} ครั้งขึ้นไป"
                    else -> "ดีสุด ${Format.kg(progress.bestWeightKg)} kg × ${progress.bestReps ?: goal.reps} · อีก ${Format.kg(progress.remainingKg)} kg"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = if (progress.isReached) colors.primary else colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ExerciseGoalDialog(
    initialProgress: ExerciseGoalProgress?,
    onSave: (weightKg: Double, reps: Int) -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val existing = initialProgress?.goal
    var weightText by remember(existing) { mutableStateOf(existing?.weightKg?.let(Format::kg) ?: "") }
    var repsText by remember(existing) { mutableStateOf(existing?.reps?.toString() ?: "8") }
    var weightError by remember { mutableStateOf<String?>(null) }
    var repsError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "ตั้งเป้าน้ำหนัก" else "แก้เป้าน้ำหนัก") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { next ->
                        if (next.length <= 7 && next.all { it.isDigit() || it == '.' || it == ',' }) {
                            weightText = next
                            weightError = null
                        }
                    },
                    label = { Text("น้ำหนักเป้าหมาย (kg)") },
                    placeholder = { Text("เช่น 70") },
                    suffix = { Text("kg") },
                    singleLine = true,
                    isError = weightError != null,
                    supportingText = weightError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { next ->
                        if (next.length <= 3 && next.all { it.isDigit() }) {
                            repsText = next
                            repsError = null
                        }
                    },
                    label = { Text("จำนวนครั้ง") },
                    placeholder = { Text("เช่น 8") },
                    suffix = { Text("ครั้ง") },
                    singleLine = true,
                    isError = repsError != null,
                    supportingText = repsError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing != null) {
                    TextButton(
                        onClick = onRequestDelete,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("ลบเป้า", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val weightResult = validateGoalWeight(weightText)
                    val repsResult = validateGoalReps(repsText)
                    weightError = weightResult.second
                    repsError = repsResult.second
                    val w = weightResult.first
                    val r = repsResult.first
                    if (w != null && r != null) {
                        onSave(w, r)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("บันทึก")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("ยกเลิก")
            }
        },
    )
}

private fun validateGoalWeight(text: String): Pair<Double?, String?> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null to "กรุณากรอกน้ำหนัก"
    val normalized = trimmed.replace(',', '.')
    // ปัด 2 ตำแหน่งให้ตรงกับที่แสดง
    val parsed = normalized.toDoubleOrNull()?.let { Math.round(it * 100.0) / 100.0 }
    if (parsed == null || !parsed.isFinite() || parsed <= 0.0 || parsed > ExerciseGoals.MAX_WEIGHT_KG) {
        return null to "น้ำหนักต้องมากกว่า 0 และไม่เกิน ${Format.kg(ExerciseGoals.MAX_WEIGHT_KG)} kg"
    }
    return parsed to null
}

private fun validateGoalReps(text: String): Pair<Int?, String?> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null to "กรุณากรอกจำนวนครั้ง"
    val parsed = trimmed.toIntOrNull()
    if (parsed == null || parsed !in 1..ExerciseGoals.MAX_REPS) {
        return null to "จำนวนครั้งต้องอยู่ระหว่าง 1–${ExerciseGoals.MAX_REPS}"
    }
    return parsed to null
}
