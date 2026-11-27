package com.chayakorn.workoutlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.domain.Format
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest

/**
 * หน้าชั่วคราวของเฟส 1: แสดงตารางฝึกหลักจากฐานข้อมูล เพื่อตรวจว่าข้อมูลตั้งต้นถูกต้อง
 * จะถูกแทนด้วย Bottom Navigation 4 แท็บในเฟส 2
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                SeedPreviewScreen()
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun SeedPreviewScreen() {
    val dao = AppDatabase.get(LocalContext.current).routineDao()
    val routine by dao.observeActiveRoutine().collectAsState(initial = null)
    val items by remember {
        dao.observeActiveRoutine().flatMapLatest { r -> r?.let { dao.observeRoutineExercises(it.id) } ?: emptyFlow() }
    }.collectAsState(initial = emptyList())

    Scaffold { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item {
                Text(
                    routine?.name ?: "",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(16.dp)
                )
            }
            items(items, key = { it.routineExercise.id }) { item ->
                val re = item.routineExercise
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("${re.position}. ${item.exercise.name}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${item.exercise.targetMuscle} · ${re.targetSets} × ${re.minReps}–${re.maxReps} · " +
                            "RIR ${Format.rir(re.targetRir)} · พัก ${re.restSeconds} วิ · +${Format.kg(item.incrementKg)} kg",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider()
            }
        }
    }
}
