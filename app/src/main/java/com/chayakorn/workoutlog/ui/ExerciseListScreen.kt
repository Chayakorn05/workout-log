package com.chayakorn.workoutlog.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.Exercise

/** หน้าแรก: รายการท่าทั้งหมด + ช่องเพิ่มท่าใหม่ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseListScreen(
    viewModel: WorkoutViewModel,
    onOpenExercise: (Long) -> Unit
) {
    val exercises by viewModel.exercises.collectAsState()
    var newName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<Exercise?>(null) }

    Scaffold(topBar = { TopAppBar(title = { Text("ท่าออกกำลังกาย") }) }) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it; error = null },
                        label = { Text("ชื่อท่าใหม่ เช่น Squat") },
                        singleLine = true,
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            viewModel.addExercise(newName) { ok ->
                                if (ok) newName = "" else error = "มีท่านี้แล้ว"
                            }
                        },
                        enabled = newName.isNotBlank()
                    ) { Text("เพิ่ม") }
                }
            }

            if (exercises.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("ยังไม่มีท่า ลองเพิ่มท่าแรกด้านบน")
                    }
                }
            }

            items(exercises, key = { it.id }) { exercise ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenExercise(exercise.id) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(exercise.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { toDelete = exercise }) { Text("ลบ") }
                }
                HorizontalDivider()
            }
        }
    }

    // ยืนยันก่อนลบ เพราะเซ็ตทั้งหมดของท่านี้จะหายไปด้วย
    toDelete?.let { exercise ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("ลบท่า \"${exercise.name}\"?") },
            text = { Text("ประวัติทุกเซ็ตของท่านี้จะถูกลบด้วย") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteExercise(exercise); toDelete = null }) { Text("ลบ") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("ยกเลิก") } }
        )
    }
}
