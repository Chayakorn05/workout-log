package com.chayakorn.workoutlog.ui.routines

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.RoutineExercise
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.RoutineSummary
import com.chayakorn.workoutlog.domain.HomeStats
import com.chayakorn.workoutlog.domain.RoutineOrder
import com.chayakorn.workoutlog.domain.RoutineTargets
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** ข้อมูลการ์ดตารางฝึก 1 ใบ (รวมระยะเวลาประมาณการและกลุ่มกล้ามเนื้อ) */
data class RoutineCardUi(
    val summary: RoutineSummary,
    val estimatedMinutes: Int,
    val muscleGroups: List<MuscleGroup>,
)

/** หน้ารายการตารางฝึก */
class RoutinesViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val routineDao = db.routineDao()
    private val finishedWithCounts = combine(
        db.sessionDao().observeFinishedSessions(),
        db.sessionDao().observeWorkingSetCounts(),
    ) { sessions, counts ->
        sessions to counts.associate { it.sessionId to it.workingSets }
    }

    val routines: StateFlow<List<RoutineCardUi>?> = combine(
        routineDao.observeRoutineSummaries(),
        routineDao.observeAllRoutineExercises(),
        finishedWithCounts,
    ) { summaries, allItems, (finishedSessions, workingSetsMap) ->
        val itemsByRoutine = allItems.groupBy { it.routineExercise.routineId }
        summaries.map { summary ->
            val items = itemsByRoutine[summary.routine.id].orEmpty()
            RoutineCardUi(
                summary = summary,
                estimatedMinutes = HomeStats.estimateDurationMinutes(
                    routineId = summary.routine.id,
                    finishedSessions = finishedSessions,
                    routineExercises = items.map { it.routineExercise },
                    workingSetsBySession = workingSetsMap,
                ),
                muscleGroups = HomeStats.muscleGroups(items),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** รายการตารางในรอบการสลับ เรียงตาม rotationOrder (1..n) */
    val rotation: StateFlow<List<Routine>> = routineDao.observeRotation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** สร้างตารางใหม่ (ถ้ายังไม่มีตารางหลัก ให้ตารางนี้เป็นตารางหลัก) */
    fun createRoutine(name: String, onCreated: (Long) -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = db.withTransaction {
                val hasActive = routineDao.hasActiveRoutine()
                routineDao.insertRoutine(Routine(name = trimmed, isActive = !hasActive))
            }
            onCreated(id)
        }
    }

    /** คัดลอกตารางพร้อมท่าและค่าเป้าทั้งหมด */
    fun copyRoutine(sourceId: Long, name: String, addToRotation: Boolean, onCopied: (Long) -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val newId = routineDao.copyRoutine(sourceId, trimmed, addToRotation) ?: return@launch
            onCopied(newId)
        }
    }

    fun setActive(id: Long) {
        viewModelScope.launch { routineDao.setActiveRoutine(id) }
    }

    /** เพิ่มตารางต่อท้ายรอบการสลับ */
    fun addToRotation(routineId: Long) {
        viewModelScope.launch {
            db.withTransaction {
                val current = routineDao.getRotationIds()
                if (routineId in current) return@withTransaction
                routineDao.setRotation(current + routineId)
            }
        }
    }

    /** ขยับลำดับตารางในรอบสลับขึ้น (-1) หรือลง (+1) */
    fun moveInRotation(index: Int, delta: Int) {
        viewModelScope.launch {
            db.withTransaction {
                val current = routineDao.getRotationIds().toMutableList()
                val target = index + delta
                if (index !in current.indices || target !in current.indices) return@withTransaction
                val moved = current.removeAt(index)
                current.add(target, moved)
                routineDao.setRotation(current)
            }
        }
    }

    /** เอาตารางออกจากรอบสลับ และเรียงลำดับที่เหลือใหม่ 1..n */
    fun removeFromRotation(routineId: Long) {
        viewModelScope.launch {
            db.withTransaction {
                val remaining = routineDao.getRotationIds().filter { it != routineId }
                routineDao.setRotation(remaining)
            }
        }
    }

    /** ลบตาราง (ประวัติการซ้อมยังอยู่) ถ้าลบตารางหลักให้ตารางแรกที่เหลือเป็นหลักแทน และเรียงรอบสลับที่เหลือใหม่ 1..n */
    fun deleteRoutine(routine: Routine) {
        viewModelScope.launch {
            db.withTransaction {
                routineDao.deleteRoutine(routine)
                if (!routineDao.hasActiveRoutine()) {
                    routineDao.getFirstRoutineId()?.let { routineDao.markActive(it) }
                }
                if (routine.rotationOrder != null) {
                    val remaining = routineDao.getRotationIds()
                    routineDao.setRotation(remaining)
                }
            }
        }
    }
}

/** หน้าแก้ไขตารางฝึก 1 ตาราง */
class RoutineEditorViewModel(app: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(app) {

    val routineId: Long = checkNotNull(savedStateHandle[ARG_ROUTINE_ID])

    private val db = AppDatabase.get(app)
    private val routineDao = db.routineDao()
    private val finishedWithCounts = combine(
        db.sessionDao().observeFinishedSessions(),
        db.sessionDao().observeWorkingSetCounts(),
    ) { sessions, counts ->
        sessions to counts.associate { it.sessionId to it.workingSets }
    }

    data class UiState(
        val routine: Routine? = null,
        val items: List<RoutineExerciseWithExercise> = emptyList(),
        /** ท่าในคลังที่ยังไม่อยู่ในตารางนี้ (ใช้ตอนกดเพิ่มท่า) */
        val availableExercises: List<Exercise> = emptyList(),
        val estimatedMinutes: Int = 0,
        val isLoading: Boolean = true,
    )

    val uiState: StateFlow<UiState> = combine(
        routineDao.observeRoutine(routineId),
        routineDao.observeRoutineExercises(routineId),
        db.exerciseDao().observeAll(),
        finishedWithCounts,
    ) { routine, items, library, (finishedSessions, workingSetsMap) ->
        val inRoutine = items.map { it.exercise.id }.toSet()
        val estimatedMinutes = HomeStats.estimateDurationMinutes(
            routineId = routineId,
            finishedSessions = finishedSessions,
            routineExercises = items.map { it.routineExercise },
            workingSetsBySession = workingSetsMap,
        )
        UiState(
            routine = routine,
            items = items,
            availableExercises = library.filterNot { it.id in inRoutine },
            estimatedMinutes = estimatedMinutes,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun rename(name: String, description: String) {
        val routine = uiState.value.routine ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { routineDao.updateRoutine(routine.copy(name = trimmed, description = description.trim())) }
    }

    /** ขยับท่าขึ้น (-1) หรือลง (+1) */
    fun move(index: Int, delta: Int) {
        val current = uiState.value.items.map { it.routineExercise }
        val moved = RoutineOrder.move(current, index, index + delta)
        if (moved === current) return
        viewModelScope.launch { routineDao.updateRoutineExercises(RoutineOrder.renumber(moved)) }
    }

    fun remove(item: RoutineExercise) {
        viewModelScope.launch {
            db.withTransaction {
                routineDao.deleteRoutineExercise(item)
                val rest = routineDao.getRoutineExercises(routineId).map { it.routineExercise }
                routineDao.updateRoutineExercises(RoutineOrder.renumber(rest))
            }
        }
    }

    /** เพิ่มหลายท่าต่อท้ายตารางใน transaction เดียว ด้วยเป้าหมายเริ่มต้น (แก้ได้ภายหลัง) */
    fun addExercises(exerciseIds: List<Long>) {
        if (exerciseIds.isEmpty()) return
        viewModelScope.launch {
            db.withTransaction {
                val exerciseDao = db.exerciseDao()
                var nextPos = routineDao.maxPosition(routineId) + 1
                exerciseIds.distinct().forEach { exerciseId ->
                    if (routineDao.containsExercise(routineId, exerciseId)) return@forEach
                    val exercise = exerciseDao.getById(exerciseId) ?: return@forEach
                    if (exercise.isArchived) return@forEach
                    routineDao.insertRoutineExercise(
                        RoutineExercise(
                            routineId = routineId,
                            exerciseId = exerciseId,
                            position = nextPos++,
                            targetSets = DEFAULT_SETS,
                            minReps = DEFAULT_MIN_REPS,
                            maxReps = DEFAULT_MAX_REPS,
                            targetRir = DEFAULT_RIR,
                            restSeconds = exercise.defaultRestSeconds,
                        )
                    )
                }
            }
        }
    }

    fun updateTargets(item: RoutineExercise, t: RoutineTargets) {
        viewModelScope.launch {
            routineDao.updateRoutineExercise(
                item.copy(
                    targetSets = t.targetSets, minReps = t.minReps, maxReps = t.maxReps,
                    targetRir = t.targetRir, restSeconds = t.restSeconds, incrementKgOverride = t.incrementKgOverride,
                )
            )
        }
    }

    companion object {
        const val ARG_ROUTINE_ID = "routineId"
        const val DEFAULT_SETS = 2
        const val DEFAULT_MIN_REPS = 8
        const val DEFAULT_MAX_REPS = 12
        const val DEFAULT_RIR = 2.0
    }
}
