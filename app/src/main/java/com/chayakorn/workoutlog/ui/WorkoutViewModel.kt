package com.chayakorn.workoutlog.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.WorkoutSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel = ตัวกลางระหว่างหน้าจอกับฐานข้อมูล
 * ข้อมูลยังอยู่แม้หมุนจอ และงานฐานข้อมูลรันใน viewModelScope (ไม่ค้างหน้าจอ)
 */
class WorkoutViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.get(app).workoutDao()

    val exercises: StateFlow<List<Exercise>> = dao.observeExercises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun exercise(id: Long): Flow<Exercise?> = dao.observeExercise(id)

    fun sets(exerciseId: Long): Flow<List<WorkoutSet>> = dao.observeSets(exerciseId)

    /** onResult(true) = เพิ่มสำเร็จ, false = ชื่อซ้ำ */
    fun addExercise(name: String, onResult: (Boolean) -> Unit = {}) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = dao.insertExercise(Exercise(name = trimmed))
            onResult(id != -1L)
        }
    }

    fun deleteExercise(exercise: Exercise) {
        viewModelScope.launch { dao.deleteExercise(exercise) }
    }

    fun addSet(exerciseId: Long, weightKg: Double, reps: Int) {
        viewModelScope.launch {
            dao.insertSet(WorkoutSet(exerciseId = exerciseId, weightKg = weightKg, reps = reps))
        }
    }

    fun deleteSet(set: WorkoutSet) {
        viewModelScope.launch { dao.deleteSet(set) }
    }
}

/** ตรวจค่าที่ผู้ใช้พิมพ์: น้ำหนัก >= 0, จำนวนครั้ง >= 1  คืน null ถ้าไม่ถูกต้อง */
fun parseSetInput(weightText: String, repsText: String): Pair<Double, Int>? {
    val weight = weightText.trim().replace(',', '.').toDoubleOrNull() ?: return null
    val reps = repsText.trim().toIntOrNull() ?: return null
    if (weight < 0 || reps < 1) return null
    return weight to reps
}
