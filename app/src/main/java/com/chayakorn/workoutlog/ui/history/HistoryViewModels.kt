package com.chayakorn.workoutlog.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.domain.Calendar
import com.chayakorn.workoutlog.domain.Energy
import com.chayakorn.workoutlog.domain.HistoryGrouping
import com.chayakorn.workoutlog.domain.MonthGroup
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

/** แท็บ History: รวมรอบซ้อมเวทและคาร์ดิโอ จัดกลุ่มตามเดือน + ข้อมูลปฏิทินและสัปดาห์ซ้อมต่อเนื่อง */
class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val sessionDao = db.sessionDao()
    private val cardioDao = db.cardioDao()
    private val bodyWeightDao = db.bodyWeightDao()
    private val nowTrigger = MutableStateFlow(System.currentTimeMillis())

    val entries: StateFlow<List<HistoryEntry>?> = combine(
        sessionDao.observeHistory(),
        cardioDao.observeAll(),
        bodyWeightDao.observeAll(),
        sessionDao.observeSessionSpans(),
    ) { sessions, cardios, weights, spans ->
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
        (strengthEntries + cardioEntries).sortedByDescending { it.startedAt }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val groups: StateFlow<List<MonthGroup<HistoryEntry>>?> = entries
        .map { list -> list?.let { HistoryGrouping.byMonth(it) { entry -> entry.startedAt } } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val latestBodyWeightKg: StateFlow<Double?> = bodyWeightDao.observeAll()
        .map { weights -> weights.maxByOrNull { it.epochDay }?.weightKg }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** นับเฉพาะรอบซ้อมเวท */
    val weeklyStreak: StateFlow<Int> = combine(sessionDao.observeFinishedSessions(), nowTrigger) { list, now ->
        Calendar.weeklyStreak(list.map { it.startedAt }, nowMillis = now)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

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
