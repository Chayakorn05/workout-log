package com.chayakorn.workoutlog.ui.workout

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.DraftStore
import com.chayakorn.workoutlog.data.SetDraft
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.domain.DeloadAdvisor
import com.chayakorn.workoutlog.domain.DoubleProgression
import com.chayakorn.workoutlog.domain.DraftRestore
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.ProgressionAdvice
import com.chayakorn.workoutlog.domain.ProgressionTarget
import com.chayakorn.workoutlog.domain.RestTimerState
import com.chayakorn.workoutlog.domain.SetInput
import com.chayakorn.workoutlog.domain.SetRows
import com.chayakorn.workoutlog.domain.WarmupSet
import com.chayakorn.workoutlog.timer.RestTimerController
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
) {
    val isDone: Boolean get() = loggedSetId != null
}

/** การ์ดของท่า 1 ท่าในหน้า Active Workout */
data class ExerciseBlockUi(
    val exerciseId: Long,
    val position: Int,
    val name: String,
    val targetMuscle: String,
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
) {
    val adviceMessage: String? get() = if (isDeload) null else DoubleProgression.message(advice)
    val canIncrease: Boolean get() = !isDeload && advice is ProgressionAdvice.IncreaseWeight
    val doneWorkingSets: Int get() = rows.count { it.isDone && !it.isWarmup }
    val isBarbell: Boolean get() = equipment.contains("barbell", ignoreCase = true)
}

data class ActiveWorkoutUiState(
    val isLoading: Boolean = true,
    val sessionMissing: Boolean = false,
    val routineName: String = "",
    val startedAt: Long = 0,
    val blocks: List<ExerciseBlockUi> = emptyList(),
    val keepScreenOn: Boolean = true,
    val focusMode: Boolean = false,
    val isDeload: Boolean = false,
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
    private val prefs = AppPrefs(app)

    private val _uiState = MutableStateFlow(
        ActiveWorkoutUiState(
            keepScreenOn = prefs.keepScreenOn,
            focusMode = prefs.focusWorkoutMode,
        )
    )
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    /** เซ็ตของรอบที่แล้ว ต่อท่า (คอลัมน์ Previous) */
    private val lastSets = mutableMapOf<Long, List<SetLog>>()
    private var nextKey = 1L
    private var finishing = false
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
            _uiState.update { it.copy(isLoading = false, sessionMissing = true) }
            return
        }
        val isDeload = session.isDeload
        val routine = session.routineId?.let { routineDao.getRoutine(it) }
        val items = session.routineId?.let { routineDao.getRoutineExercises(it) }.orEmpty()
        val logged = sessionDao.getSetsForSession(sessionId).groupBy { it.exerciseId }
        // ค่าที่กรอกค้างไว้จากครั้งก่อน (กด back / แอปถูกปิดกลางคัน)
        val drafts = DraftStore.load(sessionDao, sessionId).groupBy { it.exerciseId }

        val routineBlocks = items.map { item ->
            val last = sessionDao.getLastSessionSets(item.exercise.id, excludeSessionId = sessionId)
            lastSets[item.exercise.id] = last
            buildBlock(item, last, logged[item.exercise.id].orEmpty(), drafts[item.exercise.id].orEmpty(), isDeload)
        }
        // ท่าที่บันทึกเซ็ตไปแล้วในรอบนี้ แต่ไม่อยู่ในตารางแล้ว (เช่น ถูกลบ/เอาออกจากตารางระหว่างซ้อม)
        val inRoutine = items.mapTo(mutableSetOf()) { it.exercise.id }
        val orphanBlocks = logged.keys.filter { it !in inRoutine }.mapIndexedNotNull { idx, exerciseId ->
            val exercise = db.exerciseDao().getById(exerciseId) ?: return@mapIndexedNotNull null
            val last = sessionDao.getLastSessionSets(exerciseId, excludeSessionId = sessionId)
            lastSets[exerciseId] = last
            val exLogged = logged[exerciseId].orEmpty()
            val exDrafts = drafts[exerciseId].orEmpty()
            val base = ExerciseBlockUi(
                exerciseId = exercise.id,
                position = items.size + idx + 1,
                name = exercise.name,
                targetMuscle = exercise.targetMuscle,
                equipment = exercise.equipment,
                targetSets = maxOf(1, exLogged.count { !it.isWarmup }),
                minReps = 8,
                maxReps = 12,
                targetRir = 2.0,
                restSeconds = exercise.defaultRestSeconds,
                formNotes = exercise.formNotes,
                incrementKg = exercise.defaultIncrementKg.takeIf { it > 0.0 } ?: 2.5,
                advice = ProgressionAdvice.NoHistory,
                rows = emptyList(),
                isDeload = isDeload,
            )
            buildRows(base, targetSets = base.targetSets, logged = exLogged, drafts = exDrafts)
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                routineName = routine?.name ?: if (session.routineId == null) "ตารางที่ถูกลบไปแล้ว" else "",
                startedAt = session.startedAt,
                blocks = routineBlocks + orphanBlocks,
                isDeload = isDeload,
            )
        }
    }

    private fun buildBlock(
        item: RoutineExerciseWithExercise,
        last: List<SetLog>,
        logged: List<SetLog>,
        drafts: List<SetDraft>,
        isDeload: Boolean,
    ): ExerciseBlockUi {
        val re = item.routineExercise
        val incrementKg = item.incrementKg.takeIf { it > 0.0 } ?: 2.5
        val targetSets = if (isDeload) DeloadAdvisor.deloadSets(re.targetSets) else re.targetSets
        val rawAdvice = DoubleProgression.advise(last, ProgressionTarget.from(item))
        val advice = if (isDeload && rawAdvice is ProgressionAdvice.IncreaseWeight) {
            ProgressionAdvice.KeepWeight(rawAdvice.currentWeightKg)
        } else {
            rawAdvice
        }
        val base = ExerciseBlockUi(
            exerciseId = item.exercise.id, position = re.position, name = item.exercise.name,
            targetMuscle = item.exercise.targetMuscle, equipment = item.exercise.equipment,
            targetSets = targetSets,
            minReps = re.minReps, maxReps = re.maxReps, targetRir = re.targetRir,
            restSeconds = re.restSeconds, formNotes = item.exercise.formNotes,
            incrementKg = incrementKg,
            advice = advice, rows = emptyList(),
            isDeload = isDeload,
        )
        return buildRows(base, targetSets, logged, drafts)
    }

    private fun buildRows(
        base: ExerciseBlockUi,
        targetSets: Int,
        logged: List<SetLog>,
        drafts: List<SetDraft>,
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
        val missing = targetSets - rows.count { !it.isWarmup }
        repeat(missing.coerceAtLeast(0)) {
            rows += SetRowUi(key = nextKey++, isWarmup = false, weight = "", reps = "", rir = null)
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
        if (finishing) return
        _uiState.update { state ->
            state.copy(blocks = state.blocks.map { if (it.exerciseId == exerciseId) transform(it) else it })
        }
        _uiState.value.blocks.firstOrNull { it.exerciseId == exerciseId }?.let(::saveDraft)
    }

    private fun saveDraft(block: ExerciseBlockUi) {
        if (finishing) return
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
        if (finishing) return
        if (SetInput.isAcceptableWeightText(text)) updateRow(exerciseId, key) { it.copy(weight = text, hasError = false) }
    }

    fun onRepsChange(exerciseId: Long, key: Long, text: String) {
        if (finishing) return
        if (SetInput.isAcceptableRepsText(text)) updateRow(exerciseId, key) { it.copy(reps = text, hasError = false) }
    }

    /** กดค่าเดิมซ้ำ = ยกเลิกการเลือก */
    fun onRirSelect(exerciseId: Long, key: Long, rir: Double) {
        if (finishing) return
        updateRow(exerciseId, key) { if (it.isDone) it else it.copy(rir = if (it.rir == rir) null else rir) }
    }

    /** สลับ Warm-up ⇄ Working (เซ็ตที่บันทึกแล้วก็สลับได้ อัปเดตใน DB ด้วย) */
    fun onToggleWarmup(exerciseId: Long, key: Long) {
        if (finishing) return
        val (block, index) = findRow(exerciseId, key) ?: return
        val row = block.rows[index]
        val newValue = !row.isWarmup
        updateBlock(exerciseId) { b ->
            val updated = b.rows.map {
                if (it.key != key) it
                // แถวที่ยังไม่ได้กรอกจำนวนครั้ง: เติมน้ำหนักแนะนำใหม่ตามประเภทเซ็ต (Warm-up ไม่ใช้น้ำหนักของ Working Set)
                else if (!it.isDone && it.reps.isBlank()) it.copy(isWarmup = newValue, weight = "")
                else it.copy(isWarmup = newValue)
            }
            prefillWeights(refresh(b.copy(rows = updated)))
        }
        val id = row.loggedSetId
        if (id != null && id != PENDING) {
            launchWrite { withContext(NonCancellable) { sessionDao.updateSetWarmup(id, newValue) } }
        }
    }

    fun onAddSet(exerciseId: Long) {
        if (finishing) return
        updateBlock(exerciseId) { block ->
            val lastRow = block.rows.lastOrNull()
            val newRow = SetRowUi(key = nextKey++, isWarmup = false, weight = lastRow?.weight ?: "", reps = "", rir = null)
            prefillWeights(refresh(block.copy(rows = block.rows + newRow)))
        }
    }

    /** แทรกเซ็ต Warm-up ก่อนแถว working แรก (แทนที่แถว warm-up ที่ยังไม่ติ๊ก และไม่กระทบแถวที่ติ๊กแล้ว) */
    fun onApplyWarmupSets(exerciseId: Long, sets: List<WarmupSet>) {
        if (finishing || sets.isEmpty()) return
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
        if (finishing) return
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
        if (finishing) return false
        val (block, index) = findRow(exerciseId, key) ?: return false
        val row = block.rows[index]
        if (row.isDone) return false
        val weight = SetInput.parseWeight(row.weight)
        val reps = SetInput.parseReps(row.reps)
        if (weight == null || reps == null) {
            updateRow(exerciseId, key) { it.copy(hasError = true) }
            return false
        }

        updateRow(exerciseId, key) { it.copy(loggedSetId = PENDING, weight = Format.kg(weight), reps = reps.toString()) }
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
            if (!finishing) updateRow(exerciseId, key) { it.copy(loggedSetId = id) }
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
        if (finishing) return
        val (block, index) = findRow(exerciseId, key) ?: return
        val id = block.rows[index].loggedSetId ?: return
        if (id == PENDING) return
        undoneAt[key] = SystemClock.elapsedRealtime()
        updateRow(exerciseId, key) { it.copy(loggedSetId = null) }
        launchWrite { withContext(NonCancellable) { sessionDao.deleteSetById(id) } }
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
            pendingWrites.toList().joinAll()
            DraftStore.clearAndWait(sessionDao, sessionId)
            val hasSets = sessionDao.getSetsForSession(sessionId).isNotEmpty()
            if (hasSets) {
                // แทรก Warm-up หรือลบแถวหลังติ๊กไปแล้ว ทำให้ลำดับที่บันทึกตอนติ๊กซ้ำหรือสลับกันได้
                _uiState.value.blocks.forEach { block ->
                    sessionDao.renumberSets(
                        block.rows.mapNotNull { if (it.loggedSetId == PENDING) savedIds[it.key] else it.loggedSetId }
                    )
                }
                sessionDao.finishSession(sessionId, System.currentTimeMillis())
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
