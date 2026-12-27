package com.chayakorn.workoutlog.ui.summary

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.DraftStore
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.domain.ExerciseInfo
import com.chayakorn.workoutlog.domain.ProgressionTarget
import com.chayakorn.workoutlog.domain.SessionSummaries
import com.chayakorn.workoutlog.domain.SessionSummary
import com.chayakorn.workoutlog.domain.WorkoutMath
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MissingRirSet(
    val id: Long,
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val rir: Double? = null,
)

data class SummaryUiState(
    val isLoading: Boolean = true,
    val summary: SessionSummary? = null,
    val notes: String = "",
    val missingRirSets: List<MissingRirSet> = emptyList(),
)

/** หน้า Workout Summary: คำนวณตอนเปิดหน้า และคำนวณซ้ำเมื่อเติม RIR */
class SummaryViewModel(app: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(app) {

    private val sessionId: Long = checkNotNull(savedStateHandle[ARG_SESSION_ID])
    private val db = AppDatabase.get(app)

    private val _uiState = MutableStateFlow(SummaryUiState())
    val uiState: StateFlow<SummaryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val session = db.sessionDao().getSession(sessionId)
            if (session == null) {
                _uiState.value = SummaryUiState(isLoading = false, summary = null)
                return@launch
            }
            val (built, sets, exercises) = computeSummary(session)
            val missing = buildMissingRirSets(sets, exercises)
            _uiState.value = SummaryUiState(
                isLoading = false,
                summary = built,
                notes = session.notes,
                missingRirSets = missing,
            )
        }
    }

    private suspend fun computeSummary(session: WorkoutSession): Triple<SessionSummary, List<SetLog>, List<ExerciseInfo>> {
        val sessionDao = db.sessionDao()
        val sets = sessionDao.getSetsForSession(sessionId)
        val routine = session.routineId?.let { db.routineDao().getRoutine(it) }
        val routineName = routine?.name ?: if (session.routineId == null) "ตารางที่ถูกลบไปแล้ว" else ""
        val routineItems = session.routineId?.let { db.routineDao().getRoutineExercises(it) }.orEmpty()
            .associateBy { it.exercise.id }

        val exerciseIds = sets.map { it.exerciseId }.distinct()
        val exercises = exerciseIds.mapNotNull { id ->
            val item = routineItems[id]
            val name = item?.exercise?.name ?: db.exerciseDao().getById(id)?.name ?: return@mapNotNull null
            ExerciseInfo(
                id = id, name = name,
                position = item?.routineExercise?.position,
                target = item?.let(ProgressionTarget::from),
            )
        }
        val history = if (session.isDeload) {
            emptyMap()
        } else {
            exerciseIds.associateWith { sessionDao.getWorkingSetHistory(it, excludeSessionId = sessionId) }
        }
        // รอบ deload ไม่เทียบ Volume กับรอบก่อน และรอบปกติก็ไม่เทียบกับรอบ deload (query ข้ามให้แล้ว)
        val previousVolumeKg = if (session.isDeload) null else session.routineId?.let { routineId ->
            val prevId = sessionDao.getPreviousFinishedSessionId(
                routineId = routineId,
                excludeSessionId = sessionId,
                beforeStartedAt = session.startedAt,
            )
            prevId?.let { id -> WorkoutMath.totalVolume(sessionDao.getSetsForSession(id)) }
        }

        val built = SessionSummaries.build(
            startedAt = session.startedAt,
            endedAt = session.endedAt ?: System.currentTimeMillis(),
            sets = sets,
            exercises = exercises,
            history = history,
            routineName = routineName,
            previousVolumeKg = previousVolumeKg,
            isDeload = session.isDeload,
        )
        return Triple(built, sets, exercises)
    }

    private fun buildMissingRirSets(sets: List<SetLog>, exercises: List<ExerciseInfo>): List<MissingRirSet> {
        val orderedExercises = exercises.sortedWith(
            compareBy<ExerciseInfo>({ it.position ?: Int.MAX_VALUE }, { it.name })
        )
        val setsByExercise = sets.groupBy { it.exerciseId }
        return buildList {
            orderedExercises.forEach { ex ->
                val workingSets = setsByExercise[ex.id].orEmpty()
                    .filter { !it.isWarmup }
                    .sortedWith(compareBy<SetLog>({ it.setOrder }, { it.id }))
                workingSets.forEachIndexed { index, set ->
                    if (set.rir == null) {
                        add(
                            MissingRirSet(
                                id = set.id,
                                exerciseName = ex.name,
                                setNumber = index + 1,
                                weightKg = set.weightKg,
                                reps = set.reps,
                                rir = null,
                            )
                        )
                    }
                }
            }
        }
    }

    fun onRirChange(setId: Long, rir: Double?) {
        if (_uiState.value.summary == null) return
        _uiState.update { state ->
            state.copy(
                missingRirSets = state.missingRirSets.map { item ->
                    if (item.id == setId) item.copy(rir = rir) else item
                }
            )
        }
        viewModelScope.launch {
            withContext(NonCancellable) {
                DraftStore.runInQueue {
                    db.sessionDao().updateSetRir(setId, rir)
                    // คำนวณในคิวเดียวกัน: แตะหลายเซ็ตเร็วๆ ผลเก่าจะไม่มาทับผลใหม่
                    db.sessionDao().getSession(sessionId)?.let { session ->
                        val rebuilt = computeSummary(session).first
                        _uiState.update { it.copy(summary = rebuilt) }
                    }
                }
            }
        }
    }

    fun onNotesChange(text: String) {
        if (_uiState.value.summary == null) return
        _uiState.update { it.copy(notes = text) }
        val trimmed = text.trim()
        viewModelScope.launch {
            withContext(NonCancellable) {
                DraftStore.runInQueue {
                    db.sessionDao().updateNotes(sessionId, trimmed)
                }
            }
        }
    }

    companion object {
        const val ARG_SESSION_ID = "sessionId"
    }
}
