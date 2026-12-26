package com.chayakorn.workoutlog.ui.exercises

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.ExerciseGoal
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.ExerciseForm
import com.chayakorn.workoutlog.domain.ExerciseGoalProgress
import com.chayakorn.workoutlog.domain.ExerciseGoals
import com.chayakorn.workoutlog.domain.ExerciseHistory
import com.chayakorn.workoutlog.domain.ExerciseLibraryStat
import com.chayakorn.workoutlog.domain.ExerciseLibraryStats
import com.chayakorn.workoutlog.domain.ExerciseMetric
import com.chayakorn.workoutlog.domain.TrendPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ประวัติ กราฟแนวโน้ม (e1RM / น้ำหนัก / Volume) และความคืบหน้าเป้าน้ำหนักตลอดเวลาของท่า 1 ท่า */
data class ExerciseDetail(
    val history: ExerciseHistory,
    val trends: Map<ExerciseMetric, List<TrendPoint>>,
    val goalProgress: ExerciseGoalProgress? = null,
)

/** คลังท่า */
class ExerciseLibraryViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)

    val exercises: StateFlow<List<Exercise>?> = db.exerciseDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val archivedExercises: StateFlow<List<Exercise>> = db.exerciseDao().observeArchived()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val statsByExercise: StateFlow<Map<Long, ExerciseLibraryStat>> = db.sessionDao()
        .observeAllFinishedWorkingSets()
        .map(ExerciseLibraryStats::compute)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun exerciseDetail(exerciseId: Long): Flow<ExerciseDetail> =
        combine(
            db.sessionDao().observeWorkingSetsWithTime(exerciseId),
            db.exerciseGoalDao().observe(exerciseId),
        ) { rows, goal ->
            ExerciseDetail(
                history = ExerciseHistory.from(rows, limit = Int.MAX_VALUE),
                trends = Analytics.exerciseTrends(rows),
                goalProgress = goal?.let { ExerciseGoals.progress(it, rows) },
            )
        }.flowOn(Dispatchers.Default)

    fun saveGoal(exerciseId: Long, weightKg: Double, reps: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            db.exerciseGoalDao().upsert(
                ExerciseGoal(
                    exerciseId = exerciseId,
                    weightKg = weightKg,
                    reps = reps,
                )
            )
        }
    }

    fun deleteGoal(exerciseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.exerciseGoalDao().delete(exerciseId)
        }
    }

    /**
     * ลบท่า: ถ้ายังไม่เคยบันทึกเซ็ต ลบจริง  ถ้ามีประวัติแล้ว ซ่อน (archive) เพื่อเก็บประวัติไว้
     * ทั้งสองกรณีท่าจะถูกเอาออกจากทุกตาราง
     */
    fun remove(exercise: Exercise, onDone: (archived: Boolean) -> Unit) {
        viewModelScope.launch {
            val dao = db.exerciseDao()
            val archived = db.withTransaction {
                if (dao.hasHistory(exercise.id)) {
                    db.routineDao().removeExerciseFromAllRoutines(exercise.id)
                    dao.archive(exercise.id)
                    true
                } else {
                    dao.delete(exercise) // routine_exercises ถูกลบตาม (CASCADE)
                    false
                }
            }
            onDone(archived)
        }
    }

    fun unarchive(exercise: Exercise, onDone: () -> Unit) {
        viewModelScope.launch {
            db.exerciseDao().unarchive(exercise.id)
            onDone()
        }
    }
}

/** สร้าง / แก้ไขท่า  exerciseId = 0 คือสร้างใหม่ */
class ExerciseEditorViewModel(app: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(app) {

    private val exerciseId: Long = savedStateHandle[ARG_EXERCISE_ID] ?: 0L
    val isNew: Boolean get() = exerciseId == 0L

    private val dao = AppDatabase.get(app).exerciseDao()
    private var original: Exercise? = null

    data class UiState(
        val form: ExerciseForm = ExerciseForm(),
        val error: String? = null,
        val isLoading: Boolean = true,
        val saving: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState(isLoading = exerciseId != 0L))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        if (!isNew) viewModelScope.launch {
            original = dao.getById(exerciseId)
            _state.update { it.copy(form = original?.let(ExerciseForm::from) ?: it.form, isLoading = false) }
        }
    }

    fun onChange(transform: (ExerciseForm) -> ExerciseForm) =
        _state.update { it.copy(form = transform(it.form), error = null) }

    fun save(onSaved: () -> Unit) {
        val (exercise, error) = _state.value.form.validate(original)
        if (exercise == null) {
            _state.update { it.copy(error = error) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            if (dao.countByName(exercise.name, excludeId = exerciseId) > 0) {
                _state.update { it.copy(error = "มีท่าชื่อนี้อยู่แล้ว (รวมท่าที่ซ่อนไว้)", saving = false) }
                return@launch
            }
            if (isNew) dao.insert(exercise) else dao.update(exercise)
            onSaved()
        }
    }

    companion object {
        const val ARG_EXERCISE_ID = "exerciseId"
    }
}
