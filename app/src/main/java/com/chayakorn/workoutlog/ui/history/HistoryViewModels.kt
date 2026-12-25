package com.chayakorn.workoutlog.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithSessionTime
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.domain.Calendar
import com.chayakorn.workoutlog.domain.Energy
import com.chayakorn.workoutlog.domain.HistoryFilter
import com.chayakorn.workoutlog.domain.HistoryGrouping
import com.chayakorn.workoutlog.domain.MonthGroup
import com.chayakorn.workoutlog.domain.RoutineFilter
import com.chayakorn.workoutlog.domain.RoutineOption
import com.chayakorn.workoutlog.domain.SessionPrs
import com.chayakorn.workoutlog.domain.SessionTimeEdit
import com.chayakorn.workoutlog.domain.SetEditForm
import com.chayakorn.workoutlog.domain.WorkoutMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** รายการประวัติ 1 รายการ (ซ้อมเวท หรือ คาร์ดิโอ) */
sealed interface HistoryEntry {
    val startedAt: Long

    data class Strength(val item: SessionListItem, val kcal: Int? = null) : HistoryEntry {
        override val startedAt: Long get() = item.session.startedAt
    }

    data class Cardio(
        val log: CardioLog,
        val kcal: Int?,
        val bodyWeightKg: Double? = null,
    ) : HistoryEntry {
        override val startedAt: Long get() = log.startedAt
    }
}

/** สถานะหน้า History ทั้งหมดรวมเป็นก้อนเดียว กันจังหวะแสดงผลเซ็ตของท่าเก่าคู่กับชื่อท่าใหม่ */
data class HistoryUiState(
    val allEntries: List<HistoryEntry>? = null,
    val filteredEntries: List<HistoryEntry>? = null,
    val groups: List<MonthGroup<HistoryEntry>>? = null,
    val exerciseOptions: List<Exercise> = emptyList(),
    val routineOptions: List<RoutineOption> = emptyList(),
    val selectedExerciseId: Long? = null,
    val selectedExerciseName: String? = null,
    val selectedRoutineFilter: RoutineFilter? = null,
    val selectedRoutineLabel: String? = null,
    val bestSetBySessionId: Map<Long, SetLog> = emptyMap(),
    val hasStrengthSessions: Boolean = false,
    val isFiltered: Boolean = false,
    val weeklyStreak: Int = 0,
)

private data class HistoryBaseData(
    val sessions: List<SessionListItem>,
    val allEntries: List<HistoryEntry>,
    val exerciseOptions: List<Exercise>,
    val routineOptions: List<RoutineOption>,
)

private data class HistoryFilterSelection(
    val exerciseId: Long?,
    val routineFilter: RoutineFilter?,
    val loadedExerciseId: Long?,
    val loadedSets: List<SetWithSessionTime>,
)

/** แท็บ History: รวมรอบซ้อมเวทและคาร์ดิโอ จัดกลุ่มตามเดือน ตัวกรองท่า/ตาราง + ข้อมูลปฏิทินและสัปดาห์ซ้อมต่อเนื่อง */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    app: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val sessionDao = db.sessionDao()
    private val cardioDao = db.cardioDao()
    private val bodyWeightDao = db.bodyWeightDao()
    private val nowTrigger = MutableStateFlow(System.currentTimeMillis())

    private val selectedExerciseIdFlow: StateFlow<Long?> =
        savedStateHandle.getStateFlow(KEY_FILTER_EXERCISE_ID, null)
    private val selectedRoutineKeyFlow: StateFlow<String?> =
        savedStateHandle.getStateFlow(KEY_FILTER_ROUTINE_KEY, null)

    private val selectedExerciseSetsFlow = selectedExerciseIdFlow.flatMapLatest { exId ->
        if (exId == null) flowOf(null to emptyList())
        else sessionDao.observeWorkingSetsWithTime(exId).map { rows -> exId to rows }
    }

    private val baseDataFlow = combine(
        sessionDao.observeHistory(),
        cardioDao.observeAll(),
        bodyWeightDao.observeAll(),
        sessionDao.observeSessionSpans(),
        sessionDao.observeAllExercisesWithHistory(),
    ) { sessions, cardios, weights, spans, exerciseOptions ->
        val zone = ZoneId.systemDefault()
        val spanById = spans.associateBy { it.sessionId }
        val strengthEntries = sessions.map { item ->
            val epochDay = Instant.ofEpochMilli(item.session.startedAt).atZone(zone).toLocalDate().toEpochDay()
            val kcal = spanById[item.session.id]?.let { span ->
                Energy.weightOn(epochDay, weights)?.let { weight ->
                    Energy.netKcal(Energy.WEIGHT_TRAINING_MET, weight, Energy.sessionDurationMillis(span)).roundToInt()
                }
            }
            HistoryEntry.Strength(item, kcal)
        }
        val cardioEntries = cardios.map { log ->
            val epochDay = Instant.ofEpochMilli(log.startedAt).atZone(zone).toLocalDate().toEpochDay()
            val dayWeight = Energy.weightOn(epochDay, weights)
            val kcal = Energy.cardioKcal(log, dayWeight)?.roundToInt()
            HistoryEntry.Cardio(log = log, kcal = kcal, bodyWeightKg = dayWeight)
        }
        HistoryBaseData(
            sessions = sessions,
            allEntries = (strengthEntries + cardioEntries).sortedByDescending { it.startedAt },
            exerciseOptions = exerciseOptions,
            routineOptions = HistoryFilter.routineOptions(sessions),
        )
    }.flowOn(Dispatchers.Default)

    private val filterSelectionFlow = combine(
        selectedExerciseIdFlow,
        selectedRoutineKeyFlow,
        selectedExerciseSetsFlow,
    ) { exId, routineKey, (loadedExId, loadedSets) ->
        HistoryFilterSelection(
            exerciseId = exId,
            routineFilter = RoutineFilter.fromKey(routineKey),
            loadedExerciseId = loadedExId,
            loadedSets = loadedSets,
        )
    }

    /** นับเฉพาะรอบซ้อมเวท */
    private val weeklyStreakFlow = combine(sessionDao.observeFinishedSessions(), nowTrigger) { list, now ->
        Calendar.weeklyStreak(list.map { it.startedAt }, nowMillis = now)
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        baseDataFlow,
        filterSelectionFlow,
        weeklyStreakFlow,
    ) { base, sel, streak ->
        val availableExerciseIds = base.exerciseOptions.mapTo(HashSet()) { it.id }
        val resolvedExerciseId = HistoryFilter.resolveExerciseId(sel.exerciseId, availableExerciseIds)
        val selectedExercise = resolvedExerciseId?.let { id ->
            base.exerciseOptions.firstOrNull { it.id == id }
        }
        val resolvedRoutine = HistoryFilter.resolveRoutineFilter(sel.routineFilter, base.routineOptions)
        val selectedRoutineLabel = resolvedRoutine?.let { rf ->
            base.routineOptions.firstOrNull { it.filter == rf }?.label
        }
        val isFiltered = resolvedExerciseId != null || resolvedRoutine != null
        clearStaleFilters(
            staleExerciseId = sel.exerciseId.takeIf { resolvedExerciseId == null },
            staleRoutineKey = sel.routineFilter?.toKey().takeIf { resolvedRoutine == null },
        )

        val exerciseSetsReady = resolvedExerciseId == null || sel.loadedExerciseId == resolvedExerciseId
        val rawSetLogs = if (resolvedExerciseId != null && exerciseSetsReady) {
            sel.loadedSets.map { it.set }
        } else {
            emptyList()
        }
        val exerciseSessionIds = if (resolvedExerciseId != null && exerciseSetsReady) {
            rawSetLogs.mapTo(HashSet()) { it.sessionId }
        } else {
            null
        }
        val bestSetBySessionId = if (resolvedExerciseId != null && exerciseSetsReady) {
            HistoryFilter.bestSetsBySession(rawSetLogs)
        } else {
            emptyMap()
        }

        val filteredEntries = when {
            !isFiltered -> base.allEntries
            !exerciseSetsReady -> null
            else -> base.allEntries.filterIsInstance<HistoryEntry.Strength>().filter { entry ->
                HistoryFilter.matches(
                    item = entry.item,
                    routineFilter = resolvedRoutine,
                    exerciseSessionIds = exerciseSessionIds,
                )
            }
        }
        val groups = filteredEntries?.let { list ->
            HistoryGrouping.byMonth(list) { entry -> entry.startedAt }
        }

        HistoryUiState(
            allEntries = base.allEntries,
            filteredEntries = filteredEntries,
            groups = groups,
            exerciseOptions = base.exerciseOptions,
            routineOptions = base.routineOptions,
            selectedExerciseId = resolvedExerciseId,
            selectedExerciseName = selectedExercise?.name,
            selectedRoutineFilter = resolvedRoutine,
            selectedRoutineLabel = selectedRoutineLabel,
            bestSetBySessionId = bestSetBySessionId,
            hasStrengthSessions = base.sessions.isNotEmpty(),
            isFiltered = isFiltered,
            weeklyStreak = streak,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun selectExerciseFilter(exerciseId: Long?) {
        savedStateHandle[KEY_FILTER_EXERCISE_ID] = exerciseId
    }

    fun selectRoutineFilter(filter: RoutineFilter?) {
        savedStateHandle[KEY_FILTER_ROUTINE_KEY] = filter?.toKey()
    }

    /** ท่าหรือตารางที่กรองไว้หายไปแล้ว (เช่น ลบรอบสุดท้าย) ล้างค่าที่จำไว้ ไม่ให้กลับมากรองเองภายหลัง */
    private fun clearStaleFilters(staleExerciseId: Long?, staleRoutineKey: String?) {
        if (staleExerciseId == null && staleRoutineKey == null) return
        viewModelScope.launch {
            if (staleExerciseId != null && selectedExerciseIdFlow.value == staleExerciseId) selectExerciseFilter(null)
            if (staleRoutineKey != null && selectedRoutineKeyFlow.value == staleRoutineKey) selectRoutineFilter(null)
        }
    }

    fun clearFilters() {
        savedStateHandle[KEY_FILTER_EXERCISE_ID] = null
        savedStateHandle[KEY_FILTER_ROUTINE_KEY] = null
    }

    fun refreshNow() {
        nowTrigger.value = System.currentTimeMillis()
    }

    fun updateCardio(log: CardioLog) {
        viewModelScope.launch(Dispatchers.IO) {
            cardioDao.update(log)
        }
    }

    fun deleteCardio(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            cardioDao.deleteById(id)
        }
    }

    companion object {
        private const val KEY_FILTER_EXERCISE_ID = "history_filter_exercise_id"
        private const val KEY_FILTER_ROUTINE_KEY = "history_filter_routine_key"
    }
}

/** เซ็ตของท่าหนึ่งในรอบนั้น */
data class ExerciseHistoryBlock(val exerciseId: Long, val name: String, val sets: List<SetLog>) {
    val volumeKg: Double get() = WorkoutMath.totalVolume(sets)
    val bestE1rm: Double? get() = WorkoutMath.bestE1rm(sets)
}

/** รายละเอียดของรอบซ้อม 1 รอบ */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionDetailViewModel(app: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(app) {

    private val sessionId: Long = checkNotNull(savedStateHandle[ARG_SESSION_ID])
    private val db = AppDatabase.get(app)
    private val dao = db.sessionDao()

    data class UiState(
        val session: WorkoutSession? = null,
        val routineName: String? = null,
        val blocks: List<ExerciseHistoryBlock> = emptyList(),
        val prSetIds: Set<Long> = emptySet(),
        val lastSetWithinSession: Long? = null,
        val isLoading: Boolean = true,
    ) {
        private val allSets get() = blocks.flatMap { it.sets }
        val totalVolume: Double get() = WorkoutMath.totalVolume(allSets)
        val workingSets: Int get() = WorkoutMath.workingSetCount(allSets)
        val effectiveSets: Int get() = WorkoutMath.effectiveSetCount(allSets)
        val prCount: Int get() = prSetIds.size
    }

    private val sessionFlow = dao.observeSession(sessionId)

    private val earlierWorkingSetsFlow = sessionFlow.flatMapLatest { session ->
        if (session == null) flowOf(emptyList())
        else dao.observeEarlierWorkingSetsForSession(sessionId, session.startedAt)
    }

    val uiState: StateFlow<UiState> = combine(
        sessionFlow,
        dao.observeSetsWithNames(sessionId),
        db.routineDao().observeRoutines(),
        earlierWorkingSetsFlow,
    ) { session, rows, routines, earlierWorkingSets ->
        // rows เรียงตามลำดับท่าในตารางมาแล้ว -> จัดกลุ่มโดยคงลำดับ
        val blocks = rows.groupBy { it.set.exerciseId }.map { (id, list) ->
            ExerciseHistoryBlock(id, list.first().exerciseName, list.map { it.set })
        }
        val currentSets = blocks.flatMap { it.sets }
        val prSetIds = SessionPrs.findPrSetIds(
            isDeload = session?.isDeload ?: true,
            currentSets = currentSets,
            earlierWorkingSets = earlierWorkingSets,
        )
        val lastSetWithinSession = session?.endedAt?.let { endedAt ->
            SessionTimeEdit.lastSetWithin(
                startedAt = session.startedAt,
                endedAt = endedAt,
                loggedAts = currentSets.map { it.loggedAt },
            )
        }
        UiState(
            session = session,
            routineName = routines.firstOrNull { it.id == session?.routineId }?.name,
            blocks = blocks,
            prSetIds = prSetIds,
            lastSetWithinSession = lastSetWithinSession,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun updateTimes(startedAt: Long, endedAt: Long) {
        if (endedAt <= startedAt) return
        viewModelScope.launch {
            dao.updateSessionTimes(sessionId, startedAt, endedAt)
        }
    }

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
