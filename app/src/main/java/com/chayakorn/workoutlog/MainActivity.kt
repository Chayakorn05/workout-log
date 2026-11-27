package com.chayakorn.workoutlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.ui.ExerciseDetailScreen
import com.chayakorn.workoutlog.ui.ExerciseListScreen
import com.chayakorn.workoutlog.ui.WorkoutViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val vm: WorkoutViewModel = viewModel()

                // การสลับหน้าแบบง่าย: null = หน้ารายการท่า, มีค่า = หน้ารายละเอียดของท่านั้น
                // (ถ้าแอปมีหลายหน้าขึ้น ค่อยเปลี่ยนไปใช้ navigation-compose)
                var openedExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }

                val currentId = openedExerciseId
                if (currentId == null) {
                    ExerciseListScreen(viewModel = vm, onOpenExercise = { openedExerciseId = it })
                } else {
                    BackHandler { openedExerciseId = null } // ปุ่ม back ของเครื่อง
                    ExerciseDetailScreen(
                        exerciseId = currentId,
                        viewModel = vm,
                        onBack = { openedExerciseId = null }
                    )
                }
            }
        }
    }
}
