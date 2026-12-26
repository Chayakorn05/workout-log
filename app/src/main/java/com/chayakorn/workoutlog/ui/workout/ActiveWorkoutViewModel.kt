package com.chayakorn.workoutlog.ui.workout

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.AutoBackup
import com.chayakorn.workoutlog.data.DraftStore
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.SessionExercise
import com.chayakorn.workoutlog.data.SetDraft
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.domain.DeloadAdvisor
import com.chayakorn.workoutlog.domain.DoubleProgression
import com.chayakorn.workoutlog.domain.DraftRestore
import com.chayakorn.workoutlog.domain.Dumbbells
import com.chayakorn.workoutlog.domain.ExerciseHistory
import com.chayakorn.workoutlog.domain.ExerciseLibraryStats
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.PlannedExerciseSource
import com.chayakorn.workoutlog.domain.ProgressionAdvice
import com.chayakorn.workoutlog.domain.ProgressionTarget
import com.chayakorn.workoutlog.domain.RestTimerState
import com.chayakorn.workoutlog.domain.SessionPlan
import com.chayakorn.workoutlog.domain.SetInput
import com.chayakorn.workoutlog.domain.SetRows
import com.chayakorn.workoutlog.domain.WarmupSet
import com.chayakorn.workoutlog.domain.WeightCarryRow
import com.chayakorn.workoutlog.timer.RestTimerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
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
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 1 แถวในตารางบันทึกเซ็ต */
data class SetRowUi(
    val key: Long,
    val isWarmup: Boolean,
    val weight: String,
    val reps: String,
    val rir: Double?,
    /** id ใน DB เมื่อกดติ๊กจบเซ็ตแล้ว  null = ยังไม่จบ  PENDING = กำลังบันทึก */
    val loggedSetId: Long? = null,
    val label: String = "",
    val previousText: String? = null,
    val hasError: Boolean = false,
    val weightCarried: Boolean = false,
) {
    val isDone: Boolean get() = loggedSetId != null
}

/** การ์ดของท่า 1 ท่าในหน้า Active Workout */
data class ExerciseBlockUi(
    val exerciseId: Long,
    val position: Int,
    val name: String,
    val targetMuscle: String,
    val primaryGroup: MuscleGroup = MuscleGroup.CHEST,
    val equipment: String = "",
    val targetSets: Int,
    val minReps: Int,
    val maxReps: Int,
    val targetRir: Double,
    val restSeconds: Int,
    val formNotes: String,
    val incrementKg: Double = 2.5,
    val advice: ProgressionAdvice,
    val rows: List<SetRowUi>,
    val isDeload: Boolean = false,
    val replacesName: String? = null,
    val isAdded: Boolean = false,
    val isSuperseded: Boolean = false,
) {
    val adviceMessage: String? get() = if (isDeload) null else DoubleProgression.message(advice)
    val canIncrease: Boolean get() = !isDeload && advice is ProgressionAdvice.IncreaseWeight
    val doneWorkingSets: Int get() = rows.count { it.isDone && !it.isWarmup }
    val isBarbell: Boolean get() = equipment.contains("barbell", ignoreCase = true)
    val isDumbbell: Boolean get() = Dumbbells.isDumbbell(equipment)
    val canSwap: Boolean get() = !isSuperseded && doneWorkingSets < targetSets
    val canRevert: Boolean get() = replacesName != null && !isSuperseded
    val canRemove: Boolean get() = isAdded && rows.none { it.isDone }
}

/** ท่าทางเลือกในตัวเลือกสลับหรือเพิ่มท่าเฉพาะรอบนี้ */
data class SwapCandidate(
    val id: Long,
    val name: String,
    val targetMuscle: String,
    val primaryGroup: MuscleGroup,
    val equipment: String,
    val lastText: String?,
)

data class ActiveWorkoutUiState(
    val isLoading: Boolean = true,
    val sessionMissing: Boolean = false,
    val routineName: String = "",
    val startedAt: Long = 0,
    val blocks: List<ExerciseBlockUi> = emptyList(),
    val keepScreenOn: Boolean = true,
    val focusMode: Boolean = false,
    val isDeload: Boolean = false,
    val notes: String = "",
) {
    val loggedSetCount: Int get() = blocks.sumOf { b -> b.rows.count { it.isDone } }
}

/**
 * หน้า Active Workout
 * เซ็ตที่กดติ๊กแล้วบันทึกลงตาราง set_logs ทันที
 * ทุกแถว (รวมค่าที่พิมพ์ค้างไว้แต่ยังไม่ติ๊ก) บันทึกเป็น draft ทุกครั้งที่แก้ไข
 * -> กด back หรือแอปถูกปิดกลางคัน กลับมาแล้วค่าที่กรอกยังอยู่ครบ (requirement ข้อ 7)
 */
class ActiveWorkoutViewModel(app: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(app) {

    val sessionId: Long = checkNotNull(savedStateHandle[ARG_SESSION_ID])

    private val db = AppDatabase.get(app)
    private val sessionDao = db.sessionDao()
    private val routineDao = db.routineDao()
    private val exerciseDao = db.exerciseDao()
    private val prefs = AppPrefs(app)

    private val _uiState = MutableStateFlow(
        ActiveWorkoutUiState(
            keepScreenOn = prefs.keepScreenOn,
            focusMode = prefs.focusWorkoutMode,
        )
    )
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    /** รวบรวม id ท่าทั้งหมดที่เกี่ยวข้องกับรอบนี้ (ตาราง + changes + การ์ดบนจอ) */
    private val sessionReferencedIds = MutableStateFlow<Set<Long>>(emptySet())

    /** ท่าในคลังที่ไม่ถูกซ่อนและยังไม่อยู่ในรอบนี้ (ใช้ในหน้าตัวเลือกสลับ/เพิ่มท่า) */
    val pickerItems: StateFlow<List<SwapCandidate>> = combine(
        exerciseDao.observeAll(),
        sessionDao.observeAllFinishedWorkingSets().map(ExerciseLibraryStats::compute).flowOn(Dispatchers.Default),
        sessionReferencedIds,
        _uiState,
    ) { exercises, stats, referencedIds, state ->
        val excluded = referencedIds + state.blocks.map { it.exerciseId }
        exercises.asSequence()
            .filter { it.id !in excluded }
            .map { ex ->
                val stat = stats[ex.id]
                val lastText = if (stat?.lastWeightKg != null && stat.lastReps != null) {
                    "ล่าสุด ${Format.kg(stat.lastWeightKg)} kg × ${stat.lastReps}"
                } else {
                    null
                }
                SwapCandidate(
                    id = ex.id,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle,
                    primaryGroup = ex.primaryGroup,
                    equipment = ex.equipment,
                    lastText = lastText,
                )
            }
            .toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** เซ็ตของรอบที่แล้ว ต่อท่า (คอลัมน์ Previous) */
    private val lastSets = mutableMapOf<Long, List<SetLog>>()
    private var nextKey = 1L
    private var finishing = false
    private var notesLoaded = false
    /** ชื่อท่าทั้งหมดในคลังรวมท่าที่ซ่อนไว้ (กันแนะนำท่าที่มีอยู่แล้ว)  null = ยังโหลดไม่เสร็จ */
    val libraryNames: StateFlow<Set<String>?> = combine(
        exerciseDao.observeAll(),
        exerciseDao.observeArchived(),
    ) { active, archived -> (active + archived).mapTo(mutableSetOf()) { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var restructuring = false
    private var restructureJob: Job? = null
    private val isBusy: Boolean get() = finishing || restructuring
    /** id ใน DB ของแถวที่ติ๊กในรอบนี้ (key ของแถว -> id) ใช้เรียงลำดับเซ็ตตอนจบ */
    private val savedIds = mutableMapOf<Long, Long>()
    /** เวลาที่เอาติ๊กออกล่าสุดของแต่ละแถว ใช้แยกการแก้เลขออกจากการทำเซ็ตจริง */
    private val undoneAt = mutableMapOf<Long, Long>()

    /** การติ๊กครั้งล่าสุดเริ่มจับเวลาพักใหม่ (false = แค่แก้เลขของเซ็ตที่ทำไปแล้ว) */
    var lastCompletionStartedRest = false
        private set

    private val pendingWrites = mutableSetOf<Job>()

    private fun launchWrite(block: suspend () -> Unit) {
        val job = viewModelScope.launch { block() }
        pendingWrites += job
        job.invokeOnCompletion { pendingWrites -= job }
    }

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val session = sessionDao.getSession(sessionId)
        if (session == null) {
            sessionReferencedIds.value = emptySet()
            _uiState.update { it.copy(isLoading = false, sessionMissing = true) }
            return
        }
        val isDeload = session.isDeload
        val routine = session.routineId?.let { routineDao.getRoutine(it) }
        val items = session.routineId?.let { routineDao.getRoutineExercises(it) }.orEmpty()
        val changes = sessionDao.getSessionExercises(sessionId)
        val logged = sessionDao.getSetsForSession(sessionId).groupBy { it.exerciseId }
        // ค่าที่กรอกค้างไว้จากครั้งก่อน (กด back / แอปถูกปิดกลางคัน)
        val drafts = DraftStore.load(sessionDao, sessionId).groupBy { it.exerciseId }

        val routineByExId = items.associateBy { it.exercise.id }
        val planned = SessionPlan.build(
            routineExerciseIds = items.map { it.exercise.id },
            changes = changes,
            exerciseIdsWithData = logged.keys + drafts.keys,
        )

        val blocks = planned.mapNotNull { entry ->
            val exLogged = logged[entry.exerciseId].orEmpty()
            val exDrafts = drafts[entry.exerciseId].orEmpty()
            when (entry.source) {
                PlannedExerciseSource.ROUTINE -> {
                    val item = routineByExId[entry.exerciseId] ?: return@mapNotNull null
                    val re = item.routineExercise
                    val last = sessionDao.getLastSessionSets(item.exercise.id, excludeSessionId = sessionId)
                    lastSets[item.exercise.id] = last
                    buildBlock(
                        exercise = item.exercise,
                        position = entry.position,
                        targetSets = if (isDeload) DeloadAdvisor.deloadSets(re.targetSets) else re.targetSets,
                        progressionTargetSets = re.targetSets,
                        minReps = re.minReps,
                        maxReps = re.maxReps,
                        targetRir = re.targetRir,
                        restSeconds = re.restSeconds,
                        incrementKg = item.incrementKg,
                        last = last,
                        logged = exLogged,
                        drafts = exDrafts,
                        isDeload = isDeload,
                        computeAdvice = true,
                        isSuperseded = entry.isSuperseded,
                    )
                }
                PlannedExerciseSource.CHANGE -> {
                    val change = entry.change ?: return@mapNotNull null
                    val exercise = exerciseDao.getById(change.exerciseId) ?: return@mapNotNull null
                    val replacesName = change.replacesExerciseId?.let { oldId ->
                        routineByExId[oldId]?.exercise?.name ?: exerciseDao.getById(oldId)?.name
                    }
                    val last = sessionDao.getLastSessionSets(exercise.id, excludeSessionId = sessionId)
                    lastSets[exercise.id] = last
                    buildBlock(
                        exercise = exercise,
                        position = entry.position,
                        // targetSets ใน session_exercises ผ่านการปรับ deload แล้วตอนสร้าง ห้ามลดซ้ำ
                        targetSets = change.targetSets,
                        progressionTargetSets = change.targetSets,
                        minReps = change.minReps,
                        maxReps = change.maxReps,
                        targetRir = change.targetRir,
                        restSeconds = change.restSeconds,
                        incrementKg = exercise.defaultIncrementKg,
                        last = last,
                        logged = exLogged,
                        drafts = exDrafts,
                        isDeload = isDeload,
                        computeAdvice = true,
                        replacesName = replacesName,
                        isAdded = entry.isAdded,
                        isSuperseded = entry.isSuperseded,
                    )
                }
                PlannedExerciseSource.ORPHAN -> {
                    val exercise = exerciseDao.getById(entry.exerciseId) ?: return@mapNotNull null
                    val last = sessionDao.getLastSessionSets(exercise.id, excludeSessionId = sessionId)
                    lastSets[exercise.id] = last
                    val loggedCount = maxOf(1, exLogged.count { !it.isWarmup })
                    buildBlock(
                        exercise = exercise,
                        position = entry.position,
                        targetSets = loggedCount,
                        progressionTargetSets = loggedCount,
                        minReps = 8,
                        maxReps = 12,
                        targetRir = 2.0,
                        restSeconds = exercise.defaultRestSeconds,
                        incrementKg = exercise.defaultIncrementKg,
                        last = last,
                        logged = exLogged,
                        drafts = exDrafts,
                        isDeload = isDeload,
                        computeAdvice = false,
                        isSuperseded = entry.isSuperseded,
                    )
                }
            }
        }.mapIndexed { index, block -> block.copy(position = index + 1) }

        savedIds.clear()
        undoneAt.clear()
        sessionReferencedIds.value = routineByExId.keys +
            changes.map { it.exerciseId } +
            blocks.map { it.exerciseId }

        val loadedNotes = if (!notesLoaded) {
            notesLoaded = true
            session.notes
        } else {
            _uiState.value.notes
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                routineName = routine?.name ?: if (session.routineId == null) "ตารางที่ถูกลบไปแล้ว" else "",
                startedAt = session.startedAt,
                blocks = blocks,
                isDeload = isDeload,
                notes = loadedNotes,
            )
        }
    }

    private fun buildBlock(
        exercise: Exercise,
        position: Int,
        targetSets: Int,
        progressionTargetSets: Int,
        minReps: Int,
        maxReps: Int,
        targetRir: Double,
        restSeconds: Int,
        incrementKg: Double,
        last: List<SetLog>,
        logged: List<SetLog>,
        drafts: List<SetDraft>,
        isDeload: Boolean,
        computeAdvice: Boolean,
        replacesName: String? = null,
        isAdded: Boolean = false,
        isSuperseded: Boolean = false,
    ): ExerciseBlockUi {
        val safeIncrement = incrementKg.takeIf { it > 0.0 } ?: 2.5
        val effectiveTargetSets = if (isSuperseded) {
            maxOf(1, logged.count { !it.isWarmup })
        } else {
            targetSets
        }
        val advice = if (!computeAdvice) {
            ProgressionAdvice.NoHistory
        } else {
            val target = ProgressionTarget(
                targetSets = progressionTargetSets,
                minReps = minReps,
                maxReps = maxReps,
                targetRir = targetRir,
                incrementKg = safeIncrement,
            )
            val rawAdvice = DoubleProgression.advise(last, target)
            if (isDeload && rawAdvice is ProgressionAdvice.IncreaseWeight) {
                ProgressionAdvice.KeepWeight(rawAdvice.currentWeightKg)
            } else {
                rawAdvice
            }
        }
        val base = ExerciseBlockUi(
            exerciseId = exercise.id,
            position = position,
            name = exercise.name,
            targetMuscle = exercise.targetMuscle,
            primaryGroup = exercise.primaryGroup,
            equipment = exercise.equipment,
            targetSets = effectiveTargetSets,
            minReps = minReps,
            maxReps = maxReps,
            targetRir = targetRir,
            restSeconds = restSeconds,
            formNotes = exercise.formNotes,
            incrementKg = safeIncrement,
            advice = advice,
            rows = emptyList(),
            isDeload = isDeload,
            replacesName = replacesName,
            isAdded = isAdded,
            isSuperseded = isSuperseded,
        )
        return buildRows(base, effectiveTargetSets, logged, drafts, fillMissing = !isSuperseded)
    }

    private fun buildRows(
        base: ExerciseBlockUi,
        targetSets: Int,
        logged: List<SetLog>,
        drafts: List<SetDraft>,
        fillMissing: Boolean = true,
    ): ExerciseBlockUi {
        // มี draft: คืนค่าตามที่ผู้ใช้กรอกไว้ทุกแถว (ไม่เติมน้ำหนักแนะนำทับ)
        DraftRestore.merge(drafts, logged)?.let { restored ->
            return refresh(base.copy(rows = restored.map {
                SetRowUi(key = nextKey++, isWarmup = it.isWarmup, weight = it.weight, reps = it.reps, rir = it.rir, loggedSetId = it.loggedSetId)
            }))
        }

        // ไม่มี draft: แถวที่บันทึกไว้แล้ว + แถวว่างให้ครบจำนวนเซ็ตเป้าหมาย
        val rows = logged.sortedBy { it.setOrder }.map { set ->
            SetRowUi(
                key = nextKey++, isWarmup = set.isWarmup,
                weight = Format.kg(set.weightKg), reps = set.reps.toString(), rir = set.rir,
                loggedSetId = set.id,
            )
        }.toMutableList()
        if (fillMissing) {
            val missing = targetSets - rows.count { !it.isWarmup }
            repeat(missing.coerceAtLeast(0)) {
                rows += SetRowUi(key = nextKey++, isWarmup = false, weight = "", reps = "", rir = null)
            }
        }

        return prefillWeights(refresh(base.copy(rows = rows)))
    }

    /** คำนวณป้าย Set (W/1/2…) และ Ghost Text ใหม่ทุกครั้งที่แถวเปลี่ยน */
    private fun refresh(block: ExerciseBlockUi): ExerciseBlockUi {
        val flags = block.rows.map { it.isWarmup }
        val labels = SetRows.labels(flags)
        val previous = SetRows.matchPrevious(flags, lastSets[block.exerciseId].orEmpty())
        return block.copy(rows = block.rows.mapIndexed { i, row ->
            row.copy(label = labels[i], previousText = previous[i]?.let(Format::previous))
        })
    }

    /** เติมน้ำหนักแนะนำในแถวที่ยังว่างและยังไม่จบ */
    private fun prefillWeights(block: ExerciseBlockUi): ExerciseBlockUi {
        val flags = block.rows.map { it.isWarmup }
        val previous = SetRows.matchPrevious(flags, lastSets[block.exerciseId].orEmpty())
        return block.copy(rows = block.rows.mapIndexed { i, row ->
            if (row.isDone || row.weight.isNotEmpty()) row
            else {
                val suggested = if (block.isDeload && !row.isWarmup) {
                    DeloadAdvisor.deloadWeight(previous[i]?.weightKg, block.incrementKg)
                } else {
                    SetRows.suggestedWeight(row.isWarmup, previous[i], block.advice)
                }
                row.copy(weight = suggested?.let(Format::kg) ?: "")
            }
        })
    }

    // ---------------------------------------------------------------------
    // การแก้ไขแถว

    /** แก้ไขการ์ดของท่าหนึ่ง แล้วบันทึก draft ของท่านั้นทันที */
    private fun updateBlock(exerciseId: Long, transform: (ExerciseBlockUi) -> ExerciseBlockUi) {
        if (isBusy) return
        _uiState.update { state ->
            state.copy(blocks = state.blocks.map { if (it.exerciseId == exerciseId) transform(it) else it })
        }
        _uiState.value.blocks.firstOrNull { it.exerciseId == exerciseId }?.let(::saveDraft)
    }

    private fun saveDraft(block: ExerciseBlockUi) {
        if (isBusy) return
        // ระหว่างรอ insert เซ็ต (PENDING) ยังไม่บันทึก รอบถัดไปที่ได้ id จริงจะบันทึกแทน
        if (block.rows.any { it.loggedSetId == PENDING }) return
        DraftStore.save(sessionDao, sessionId, block.exerciseId, block.rows.mapIndexed { i, row ->
            SetDraft(
                sessionId = sessionId, exerciseId = block.exerciseId, position = i,
                isWarmup = row.isWarmup, weightText = row.weight, repsText = row.reps,
                rir = row.rir, loggedSetId = row.loggedSetId,
            )
        })
    }

    private fun updateRow(exerciseId: Long, key: Long, transform: (SetRowUi) -> SetRowUi) =
        updateBlock(exerciseId) { block -> block.copy(rows = block.rows.map { if (it.key == key) transform(it) else it }) }

    private fun findRow(exerciseId: Long, key: Long): Pair<ExerciseBlockUi, Int>? {
        val block = _uiState.value.blocks.firstOrNull { it.exerciseId == exerciseId } ?: return null
        val index = block.rows.indexOfFirst { it.key == key }
        return if (index < 0) null else block to index
    }

    fun onWeightChange(exerciseId: Long, key: Long, text: String) {
        if (isBusy) return
        if (SetInput.isAcceptableWeightText(text)) {
            updateRow(exerciseId, key) { it.copy(weight = text, hasError = false, weightCarried = false) }
        }
    }

    fun onRepsChange(exerciseId: Long, key: Long, text: String) {
        if (isBusy) return
        if (SetInput.isAcceptableRepsText(text)) updateRow(exerciseId, key) { it.copy(reps = text, hasError = false) }
    }

    /** กดค่าเดิมซ้ำ = ยกเลิกการเลือก */
    fun onRirSelect(exerciseId: Long, key: Long, rir: Double) {
        if (isBusy) return
        updateRow(exerciseId, key) { if (it.isDone) it else it.copy(rir = if (it.rir == rir) null else rir) }
    }

    /** สลับ Warm-up ⇄ Working (เซ็ตที่บันทึกแล้วก็สลับได้ อัปเดตใน DB ด้วย) */
    fun onToggleWarmup(exerciseId: Long, key: Long) {
        if (isBusy) return
        val (block, index) = findRow(exerciseId, key) ?: return
        val row = block.rows[index]
        val newValue = !row.isWarmup
        updateBlock(exerciseId) { b ->
            val updated = b.rows.map {
                if (it.key != key) it
                // แถวที่ยังไม่ได้กรอกจำนวนครั้ง: เติมน้ำหนักแนะนำใหม่ตามประเภทเซ็ต (Warm-up ไม่ใช้น้ำหนักของ Working Set)
                else if (!it.isDone && it.reps.isBlank()) it.copy(isWarmup = newValue, weight = "", weightCarried = false)
                else it.copy(isWarmup = newValue, weightCarried = false)
            }
            prefillWeights(refresh(b.copy(rows = updated)))
        }
        val id = row.loggedSetId
        if (id != null && id != PENDING) {
            launchWrite { withContext(NonCancellable) { sessionDao.updateSetWarmup(id, newValue) } }
        }
    }

    fun onAddSet(exerciseId: Long) {
        if (isBusy) return
        updateBlock(exerciseId) { block ->
            val lastRow = block.rows.lastOrNull()
            val newRow = SetRowUi(key = nextKey++, isWarmup = false, weight = lastRow?.weight ?: "", reps = "", rir = null)
            prefillWeights(refresh(block.copy(rows = block.rows + newRow)))
        }
    }

    /** แทรกเซ็ต Warm-up ก่อนแถว working แรก (แทนที่แถว warm-up ที่ยังไม่ติ๊ก และไม่กระทบแถวที่ติ๊กแล้ว) */
    fun onApplyWarmupSets(exerciseId: Long, sets: List<WarmupSet>) {
        if (isBusy || sets.isEmpty()) return
        updateBlock(exerciseId) { block ->
            val kept = block.rows.filterNot { it.isWarmup && !it.isDone }
            // ข้ามเซ็ตวอร์มที่ติ๊กไปแล้ว (น้ำหนักเดียวกัน) ไม่ให้เพิ่มซ้ำ
            val doneWarmupKg = kept.filter { it.isWarmup && it.isDone }
                .mapNotNull { SetInput.parseWeight(it.weight) }
                .toSet()
            val newWarmups = sets.filterNot { it.weightKg in doneWarmupKg }.map { set ->
                SetRowUi(
                    key = nextKey++,
                    isWarmup = true,
                    weight = Format.kg(set.weightKg),
                    reps = set.reps.toString(),
                    rir = null,
                )
            }
            val firstWorkingIndex = kept.indexOfFirst { !it.isWarmup }
            val merged = if (firstWorkingIndex < 0) {
                kept + newWarmups
            } else {
                kept.subList(0, firstWorkingIndex) + newWarmups + kept.subList(firstWorkingIndex, kept.size)
            }
            refresh(block.copy(rows = merged))
        }
    }

    /** ลบแถวที่ยังไม่ได้บันทึก (เหลือไว้อย่างน้อย 1 แถว) */
    fun onRemoveRow(exerciseId: Long, key: Long) {
        if (isBusy) return
        updateBlock(exerciseId) { block ->
            if (block.rows.size <= 1) block
            else refresh(block.copy(rows = block.rows.filterNot { it.key == key && !it.isDone }))
        }
    }

    /**
     * ปุ่มติ๊กจบเซ็ต: ตรวจค่า -> บันทึกลง DB ทันที -> เริ่มนับเวลาพัก
     * @return true ถ้าบันทึกได้ (หน้าจอจะสั่นตอบสนอง)
     */
    fun onCompleteSet(exerciseId: Long, key: Long): Boolean {
        if (isBusy) return false
        val (block, index) = findRow(exerciseId, key) ?: return false
        val row = block.rows[index]
        if (row.isDone) return false
        val weight = SetInput.parseWeight(row.weight)
        val reps = SetInput.parseReps(row.reps)
        if (weight == null || reps == null) {
            updateRow(exerciseId, key) { it.copy(hasError = true) }
            return false
        }

        val formattedWeight = Format.kg(weight)
        // แก้แถวที่เพิ่งติ๊กและส่งต่อน้ำหนักให้แถวถัดไปในการอัปเดตครั้งเดียว เพื่อบันทึก draft รอบเดียวหลังได้ id จริง
        updateBlock(exerciseId) { b ->
            val updatedRows = b.rows.mapIndexed { i, r ->
                if (i == index) {
                    r.copy(loggedSetId = PENDING, weight = formattedWeight, reps = reps.toString(), hasError = false)
                } else {
                    r
                }
            }
            val carried = SetRows.carryWeightAfterComplete(
                rows = updatedRows.map {
                    WeightCarryRow(
                        isWarmup = it.isWarmup,
                        isDone = it.isDone,
                        weight = it.weight,
                        weightCarried = it.weightCarried,
                    )
                },
                completedIndex = index,
                formattedWeight = formattedWeight,
            )
            b.copy(
                rows = updatedRows.mapIndexed { i, r ->
                    r.copy(weight = carried[i].weight, weightCarried = carried[i].weightCarried)
                }
            )
        }
        launchWrite {
            // NonCancellable: ถ้าผู้ใช้กด back ทันทีหลังติ๊ก เซ็ตยังถูกบันทึกจนเสร็จ
            val id = withContext(NonCancellable) {
                sessionDao.insertSet(
                    SetLog(
                        sessionId = sessionId, exerciseId = exerciseId, setOrder = index + 1,
                        isWarmup = row.isWarmup, weightKg = weight, reps = reps, rir = row.rir,
                    )
                )
            }
            savedIds[key] = id
            if (!isBusy) updateRow(exerciseId, key) { it.copy(loggedSetId = id) }
        }

        lastCompletionStartedRest = RestTimerState.shouldStartRest(undoneAt.remove(key), SystemClock.elapsedRealtime())
        if (lastCompletionStartedRest) {
            val rest = if (row.isWarmup) RestTimerState.WARMUP_REST_SECONDS else block.restSeconds
            RestTimerController.start(rest, block.name)
        }
        return true
    }

    /** กดติ๊กซ้ำที่เซ็ตที่จบแล้ว = ยกเลิก (ลบออกจาก DB แล้วแก้ไขได้) */
    fun onUndoSet(exerciseId: Long, key: Long) {
        if (isBusy) return
        val (block, index) = findRow(exerciseId, key) ?: return
        val id = block.rows[index].loggedSetId ?: return
        if (id == PENDING) return
        undoneAt[key] = SystemClock.elapsedRealtime()
        updateRow(exerciseId, key) { it.copy(loggedSetId = null) }
        launchWrite { withContext(NonCancellable) { sessionDao.deleteSetById(id) } }
    }

    /** เริ่มจับเวลาพักเอง (ถ้ากำลังนับอยู่ให้เริ่มใหม่ทับ) */
    fun startRest(exerciseId: Long, isWarmup: Boolean = false): Boolean {
        if (isBusy) return false
        val block = _uiState.value.blocks.firstOrNull { it.exerciseId == exerciseId } ?: return false
        val rest = if (isWarmup) RestTimerState.WARMUP_REST_SECONDS else block.restSeconds
        RestTimerController.start(rest, block.name)
        return true
    }

    // ---------------------------------------------------------------------
    // สลับท่า / เพิ่มท่า / เปลี่ยนกลับ เฉพาะรอบซ้อมนี้

    private fun resolvedLoggedId(row: SetRowUi): Long? =
        if (row.loggedSetId == PENDING) savedIds[row.key] else row.loggedSetId

    private inline fun launchRestructure(crossinline block: suspend () -> Unit) {
        if (isBusy) return
        restructuring = true
        val job = viewModelScope.launch {
            try {
                pendingWrites.toList().joinAll()
                block()
                load()
            } finally {
                restructuring = false
            }
        }
        restructureJob = job
        job.invokeOnCompletion { if (restructureJob === job) restructureJob = null }
    }

    /** ตรวจใน DB ว่าท่านี้อยู่ในรอบซ้อมนี้แล้วหรือไม่ (ในตารางหลัก, changes, เซ็ตที่บันทึก หรือ draft) */
    private suspend fun isExerciseInSessionDb(exerciseId: Long): Boolean {
        val session = sessionDao.getSession(sessionId) ?: return true
        val routineItems = session.routineId?.let { routineDao.getRoutineExercises(it) }.orEmpty()
        if (routineItems.any { it.exercise.id == exerciseId }) return true
        if (sessionDao.getSessionExercises(sessionId).any { it.exerciseId == exerciseId }) return true
        if (sessionDao.getSetsForSession(sessionId).any { it.exerciseId == exerciseId }) return true
        if (sessionDao.getDrafts(sessionId).any { it.exerciseId == exerciseId }) return true
        return false
    }

    private suspend fun performSwapInDb(oldId: Long, newExerciseId: Long) {
        val oldBlock = _uiState.value.blocks.firstOrNull { it.exerciseId == oldId } ?: return
        if (!oldBlock.canSwap) return

        withContext(NonCancellable) {
            DraftStore.runInQueue {
                if (isExerciseInSessionDb(newExerciseId)) return@runInQueue
                exerciseDao.getById(newExerciseId) ?: return@runInQueue
                val changes = sessionDao.getSessionExercises(sessionId)
                val tickedRows = oldBlock.rows.filter { it.isDone }

                if (tickedRows.isNotEmpty()) {
                    val keptDrafts = tickedRows.mapIndexed { i, row ->
                        SetDraft(
                            sessionId = sessionId,
                            exerciseId = oldId,
                            position = i,
                            isWarmup = row.isWarmup,
                            weightText = row.weight,
                            repsText = row.reps,
                            rir = row.rir,
                            loggedSetId = resolvedLoggedId(row),
                        )
                    }
                    val newItem = SessionExercise(
                        sessionId = sessionId,
                        exerciseId = newExerciseId,
                        replacesExerciseId = oldId,
                        targetSets = maxOf(1, oldBlock.targetSets - oldBlock.doneWorkingSets),
                        minReps = oldBlock.minReps,
                        maxReps = oldBlock.maxReps,
                        targetRir = oldBlock.targetRir,
                        restSeconds = oldBlock.restSeconds,
                        addedAt = System.currentTimeMillis(),
                    )
                    sessionDao.swapSessionExercise(
                        sessionId = sessionId,
                        oldExerciseId = oldId,
                        deleteOldSessionExercise = false,
                        replacementDraftsForOld = keptDrafts,
                        newSessionExercise = newItem,
                    )
                } else {
                    val existingX = changes.firstOrNull { it.exerciseId == oldId }
                    val newItem = SessionExercise(
                        sessionId = sessionId,
                        exerciseId = newExerciseId,
                        replacesExerciseId = if (existingX != null) existingX.replacesExerciseId else oldId,
                        targetSets = maxOf(1, oldBlock.targetSets),
                        minReps = oldBlock.minReps,
                        maxReps = oldBlock.maxReps,
                        targetRir = oldBlock.targetRir,
                        restSeconds = oldBlock.restSeconds,
                        addedAt = existingX?.addedAt ?: System.currentTimeMillis(),
                    )
                    sessionDao.swapSessionExercise(
                        sessionId = sessionId,
                        oldExerciseId = oldId,
                        deleteOldSessionExercise = existingX != null,
                        replacementDraftsForOld = null,
                        newSessionExercise = newItem,
                    )
                }
            }
        }
    }

    private suspend fun performAddInDb(exerciseId: Long) {
        withContext(NonCancellable) {
            DraftStore.runInQueue {
                val session = sessionDao.getSession(sessionId) ?: return@runInQueue
                if (isExerciseInSessionDb(exerciseId)) return@runInQueue
                val exercise = exerciseDao.getById(exerciseId) ?: return@runInQueue
                val template = routineDao.getLatestTemplateForExercise(exerciseId)
                val rawTargetSets = template?.targetSets ?: 3
                val targetSets = if (session.isDeload) DeloadAdvisor.deloadSets(rawTargetSets) else rawTargetSets
                sessionDao.upsertSessionExercise(
                    SessionExercise(
                        sessionId = sessionId,
                        exerciseId = exerciseId,
                        replacesExerciseId = null,
                        targetSets = targetSets,
                        minReps = template?.minReps ?: 8,
                        maxReps = template?.maxReps ?: 12,
                        targetRir = template?.targetRir ?: 2.0,
                        restSeconds = template?.restSeconds ?: exercise.defaultRestSeconds,
                        addedAt = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    /** สลับท่าในรอบซ้อมนี้เป็นท่าใหม่ โดยไม่แก้ตารางหลัก */
    fun swapExercise(oldId: Long, newExerciseId: Long) {
        if (isBusy || oldId == newExerciseId) return
        val oldBlock = _uiState.value.blocks.firstOrNull { it.exerciseId == oldId } ?: return
        if (!oldBlock.canSwap) return
        if (_uiState.value.blocks.any { it.exerciseId == newExerciseId }) return

        launchRestructure { performSwapInDb(oldId, newExerciseId) }
    }

    /** ยกเลิกการสลับท่าเพื่อกลับไปใช้ท่าก่อนหน้า */
    fun revertSwap(yId: Long) {
        if (isBusy) return
        val yBlock = _uiState.value.blocks.firstOrNull { it.exerciseId == yId } ?: return
        if (!yBlock.canRevert) return

        launchRestructure {
            withContext(NonCancellable) {
                DraftStore.runInQueue {
                    val yChange = sessionDao.getSessionExercises(sessionId).firstOrNull { it.exerciseId == yId }
                        ?: return@runInQueue
                    val xId = yChange.replacesExerciseId ?: return@runInQueue
                    val tickedRowsY = yBlock.rows.filter { it.isDone }
                    if (tickedRowsY.isEmpty()) {
                        sessionDao.revertSessionExercise(
                            sessionId = sessionId,
                            yExerciseId = yId,
                            xExerciseId = xId,
                            updatedYIfKept = null,
                            keptDraftsForY = null,
                        )
                    } else {
                        val keptDraftsY = tickedRowsY.mapIndexed { i, row ->
                            SetDraft(
                                sessionId = sessionId,
                                exerciseId = yId,
                                position = i,
                                isWarmup = row.isWarmup,
                                weightText = row.weight,
                                repsText = row.reps,
                                rir = row.rir,
                                loggedSetId = resolvedLoggedId(row),
                            )
                        }
                        sessionDao.revertSessionExercise(
                            sessionId = sessionId,
                            yExerciseId = yId,
                            xExerciseId = xId,
                            updatedYIfKept = yChange.copy(
                                replacesExerciseId = null,
                                targetSets = maxOf(1, yBlock.doneWorkingSets),
                            ),
                            keptDraftsForY = keptDraftsY,
                        )
                    }
                }
            }
        }
    }

    /** เพิ่มท่าเข้ามาระหว่างซ้อมเฉพาะรอบนี้ */
    fun addExercise(exerciseId: Long) {
        if (isBusy) return
        if (_uiState.value.blocks.any { it.exerciseId == exerciseId }) return

        launchRestructure { performAddInDb(exerciseId) }
    }

    /** ลบท่าที่เพิ่มเข้ามาเฉพาะรอบนี้ (ทำได้เมื่อยังไม่ติ๊กสักแถว) */
    fun removeAdded(exerciseId: Long) {
        if (isBusy) return
        val block = _uiState.value.blocks.firstOrNull { it.exerciseId == exerciseId } ?: return
        if (!block.canRemove) return

        launchRestructure {
            withContext(NonCancellable) {
                DraftStore.runInQueue {
                    if (sessionDao.getSetsForSession(sessionId).any { it.exerciseId == exerciseId }) {
                        return@runInQueue
                    }
                    sessionDao.removeAddedSessionExercise(sessionId, exerciseId)
                }
            }
        }
    }

    /** สร้างท่าใหม่ลงคลังแล้วนำมาสลับหรือเพิ่มในรอบนี้ทันที */
    fun createAndUse(
        name: String,
        group: MuscleGroup?,
        replaceId: Long?,
        equipment: String = "",
        onResult: (String?) -> Unit,
    ) {
        if (isBusy) {
            onResult("กำลังบันทึกอยู่ ลองอีกครั้ง")
            return
        }
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            onResult("กรุณาใส่ชื่อท่า")
            return
        }
        if (trimmed.length > 60) {
            onResult("ชื่อท่ายาวเกินไป")
            return
        }
        if (replaceId == null && group == null) {
            onResult("กรุณาเลือกกลุ่มกล้ามเนื้อหลัก")
            return
        }
        if (replaceId != null) {
            val oldBlock = _uiState.value.blocks.firstOrNull { it.exerciseId == replaceId }
            if (oldBlock == null || !oldBlock.canSwap) {
                onResult("ไม่สามารถสลับท่านี้ได้")
                return
            }
        }

        restructuring = true
        val job = viewModelScope.launch {
            try {
                if (exerciseDao.countByName(trimmed) > 0) {
                    val existing = exerciseDao.getByName(trimmed)
                    val message = if (existing?.isArchived == true) {
                        "มีท่านี้อยู่ในท่าที่ซ่อนไว้ กรุณาไปเลิกซ่อนในคลังท่า"
                    } else {
                        "มีท่าชื่อนี้อยู่แล้ว"
                    }
                    onResult(message)
                    return@launch
                }

                val newExercise = if (replaceId != null) {
                    val oldEx = exerciseDao.getById(replaceId)
                    if (oldEx == null) {
                        onResult("ไม่พบท่าเดิม")
                        return@launch
                    }
                    Exercise(
                        name = trimmed,
                        targetMuscle = oldEx.targetMuscle,
                        primaryGroup = oldEx.primaryGroup,
                        secondaryGroup = oldEx.secondaryGroup,
                        equipment = equipment,
                        defaultIncrementKg = Dumbbells.incrementWhenReplacing(
                            oldEquipment = oldEx.equipment,
                            oldIncrementKg = oldEx.defaultIncrementKg,
                            newEquipment = equipment,
                        ),
                        defaultRestSeconds = oldEx.defaultRestSeconds,
                        formNotes = "",
                    )
                } else {
                    Exercise(
                        name = trimmed,
                        targetMuscle = group!!.displayName,
                        primaryGroup = group,
                        secondaryGroup = null,
                        equipment = equipment,
                        defaultIncrementKg = Dumbbells.defaultIncrement(equipment),
                        defaultRestSeconds = 90,
                        formNotes = "",
                    )
                }

                val newId = exerciseDao.insert(newExercise)
                if (newId <= 0L) {
                    onResult("มีท่าชื่อนี้อยู่แล้ว")
                    return@launch
                }

                pendingWrites.toList().joinAll()
                if (replaceId != null) {
                    performSwapInDb(replaceId, newId)
                } else {
                    performAddInDb(newId)
                }
                load()
                onResult(null)
            } finally {
                restructuring = false
            }
        }
        restructureJob = job
        job.invokeOnCompletion { if (restructureJob === job) restructureJob = null }
    }

    /** ประวัติรอบทั้งหมดและสถิติ PR ของท่านี้ (ไม่รวมรอบที่กำลังซ้อมอยู่) */
    fun exerciseHistory(exerciseId: Long): Flow<ExerciseHistory> =
        sessionDao.observeWorkingSetsWithTime(exerciseId)
            .map { rows -> ExerciseHistory.from(rows, limit = Int.MAX_VALUE) }
            .flowOn(Dispatchers.Default)

    fun onNotesChange(text: String) {
        if (finishing) return
        _uiState.update { it.copy(notes = text) }
        val trimmed = text.trim()
        launchWrite {
            withContext(NonCancellable) {
                DraftStore.runInQueue {
                    sessionDao.updateNotes(sessionId, trimmed)
                }
            }
        }
    }

    fun onToggleKeepScreenOn() {
        val newValue = !_uiState.value.keepScreenOn
        prefs.keepScreenOn = newValue
        _uiState.update { it.copy(keepScreenOn = newValue) }
    }

    fun onToggleFocusMode() {
        val newValue = !_uiState.value.focusMode
        prefs.focusWorkoutMode = newValue
        _uiState.update { it.copy(focusMode = newValue) }
    }

    /**
     * จบการซ้อม (รอคิวเขียนเซ็ตและ draft ที่ค้างอยู่ทั้งหมดให้เสร็จก่อน เพื่อกัน race condition)
     * @param onDone sessionId ถ้าบันทึกผล, null ถ้าไม่มีเซ็ตเลย (ลบรอบนี้ทิ้ง)
     */
    fun finishWorkout(onDone: (Long?) -> Unit) {
        if (finishing) return
        finishing = true
        RestTimerController.skip()
        viewModelScope.launch {
            restructureJob?.join()
            pendingWrites.toList().joinAll()
            DraftStore.clearAndWait(sessionDao, sessionId)
            val hasSets = sessionDao.getSetsForSession(sessionId).isNotEmpty()
            if (hasSets) {
                // แทรก Warm-up หรือลบแถวหลังติ๊กไปแล้ว ทำให้ลำดับที่บันทึกตอนติ๊กซ้ำหรือสลับกันได้
                _uiState.value.blocks.forEach { block ->
                    sessionDao.renumberSets(
                        block.rows.mapNotNull(::resolvedLoggedId)
                    )
                }
                sessionDao.finishSessionAndClearChanges(sessionId, System.currentTimeMillis())
                AutoBackup.runIfDue(getApplication())
                onDone(sessionId)
            } else {
                sessionDao.getSession(sessionId)?.let { sessionDao.deleteSession(it) }
                onDone(null)
            }
        }
    }

    companion object {
        const val ARG_SESSION_ID = "sessionId"
        /** id ชั่วคราวระหว่างรอ insert ลง DB */
        private const val PENDING = -1L
    }
}
