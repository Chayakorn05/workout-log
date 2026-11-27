package com.chayakorn.workoutlog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** หน้าของท่าหนึ่ง: บันทึกเซ็ตใหม่ (น้ำหนัก + จำนวนครั้ง) และดูประวัติ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(
    exerciseId: Long,
    viewModel: WorkoutViewModel,
    onBack: () -> Unit
) {
    val exercise by remember(exerciseId) { viewModel.exercise(exerciseId) }.collectAsState(initial = null)
    val sets by remember(exerciseId) { viewModel.sets(exerciseId) }.collectAsState(initial = emptyList())

    var weightText by remember { mutableStateOf("") }
    var repsText by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val dateFormat = remember { SimpleDateFormat("d MMM yyyy HH:mm", Locale("th", "TH")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(exercise?.name ?: "") },
                navigationIcon = { TextButton(onClick = onBack) { Text("กลับ") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // ---------- ฟอร์มบันทึกเซ็ต ----------
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it; showError = false },
                    label = { Text("น้ำหนัก (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { repsText = it; showError = false },
                    label = { Text("จำนวนครั้ง") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    val parsed = parseSetInput(weightText, repsText)
                    if (parsed == null) {
                        showError = true
                    } else {
                        viewModel.addSet(exerciseId, parsed.first, parsed.second)
                        repsText = "" // เก็บน้ำหนักไว้ เพราะเซ็ตถัดไปมักใช้น้ำหนักเดิม
                    }
                }) { Text("บันทึก") }
            }
            if (showError) {
                Text(
                    "กรอกน้ำหนักเป็นตัวเลข ≥ 0 และจำนวนครั้ง ≥ 1",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // ---------- ประวัติ ----------
            Text(
                "ประวัติ (${sets.size} เซ็ต)",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp)
            )
            LazyColumn {
                items(sets, key = { it.id }) { set ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${formatWeight(set.weightKg)} kg × ${set.reps} ครั้ง",
                                style = MaterialTheme.typography.bodyLarge)
                            Text(dateFormat.format(Date(set.performedAt)),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { viewModel.deleteSet(set) }) { Text("ลบ") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

/** 60.0 -> "60", 62.5 -> "62.5" */
private fun formatWeight(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toLong().toString() else kg.toString()
