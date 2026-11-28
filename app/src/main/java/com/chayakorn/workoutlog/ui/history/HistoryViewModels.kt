package com.chayakorn.workoutlog.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.domain.HistoryGrouping
import com.chayakorn.workoutlog.domain.MonthGroup
import com.chayakorn.workoutlog.domain.SetEditForm
import com.chayakorn.workoutlog.domain.WorkoutMath
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** แท็บ History: รายการรอบซ้อม จัดกลุ่มตามเดือน */
class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    val groups: StateFlow<List<MonthGroup<SessionListItem>>?> = AppDatabase.get(app).sessionDao().observeHistory()
        .map { list -> HistoryGrouping.byMonth(list) { it.session.startedAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** เซ็ตของท่าหนึ่งในรอบนั้น */
data class ExerciseHistoryBlock(val exerciseId: Long, val name: String, val sets: List<SetLog>) {
    val volumeKg: Double get() = WorkoutMath.totalVolume(sets)
    val bestE1rm: Double? get() = WorkoutMath.bestE1rm(sets)
}

/** รายละเอียดของรอบซ้อม 1 รอบ */
class SessionDetailViewModel(app: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(app) {

    private val sessionId: Long = checkNotNull(savedStateHandle[ARG_SESSION_ID])
    private val db = AppDatabase.get(app)
    private val dao = db.sessionDao()

    data class UiState(
        val session: WorkoutSession? = null,
        val routineName: String? = null,
        val blocks: List<ExerciseHistoryBlock> = emptyList(),
        val isLoading: Boolean = true,
    ) {
        private val allSets get() = blocks.flatMap { it.sets }
        val totalVolume: Double get() = WorkoutMath.totalVolume(allSets)
        val workingSets: Int get() = WorkoutMath.workingSetCount(allSets)
        val effectiveSets: Int get() = WorkoutMath.effectiveSetCount(allSets)
    }

    val uiState: StateFlow<UiState> = combine(
        dao.observeSession(sessionId),
        dao.observeSetsWithNames(sessionId),
        db.routineDao().observeRoutines(),
    ) { session, rows, routines ->
        // rows เรียงตามลำดับท่าในตารางมาแล้ว -> จัดกลุ่มโดยคงลำดับ
        val blocks = rows.groupBy { it.set.exerciseId }.map { (id, list) ->
            ExerciseHistoryBlock(id, list.first().exerciseName, list.map { it.set })
        }
        UiState(
            session = session,
            routineName = routines.firstOrNull { it.id == session?.routineId }?.name,
            blocks = blocks,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun saveNotes(notes: String) {
        viewModelScope.launch { dao.updateNotes(sessionId, notes.trim()) }
    }

    fun updateSet(original: SetLog, validated: SetEditForm.Validated) {
        viewModelScope.launch {
            dao.updateSet(
                original.copy(
                    weightKg = validated.weightKg,
                    reps = validated.reps,
                    rir = validated.rir,
                    isWarmup = validated.isWarmup,
                    note = validated.note,
                )
            )
        }
    }

    fun addSet(exerciseId: Long, validated: SetEditForm.Validated) {
        viewModelScope.launch {
            val order = dao.maxSetOrder(sessionId, exerciseId) + 1
            dao.insertSet(
                SetLog(
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    setOrder = order,
                    isWarmup = validated.isWarmup,
                    weightKg = validated.weightKg,
                    reps = validated.reps,
                    rir = validated.rir,
                    note = validated.note,
                )
            )
        }
    }

    fun deleteSet(set: SetLog) {
        viewModelScope.launch { dao.deleteSet(set) }
    }

    /** ลบรอบนี้ออกจากประวัติ (เซ็ตทั้งหมดถูกลบตาม) */
    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            dao.getSession(sessionId)?.let { dao.deleteSession(it) }
            onDeleted()
        }
    }

    companion object {
        const val ARG_SESSION_ID = "sessionId"
    }
}
