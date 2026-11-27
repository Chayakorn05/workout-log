package com.chayakorn.workoutlog.ui.workout

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.DraftStore
import com.chayakorn.workoutlog.data.SetDraft
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.domain.DoubleProgression
import com.chayakorn.workoutlog.domain.DraftRestore
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.ProgressionAdvice
import com.chayakorn.workoutlog.domain.ProgressionTarget
import com.chayakorn.workoutlog.domain.RestTimerState
import com.chayakorn.workoutlog.domain.SetInput
import com.chayakorn.workoutlog.domain.SetRows
import com.chayakorn.workoutlog.timer.RestTimerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.NonCancellable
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
    val targetSets: Int,
    val minReps: Int,
    val maxReps: Int,
    val targetRir: Double,
    val restSeconds: Int,
    val formNotes: String,
    val advice: ProgressionAdvice,
    val rows: List<SetRowUi>,
) {
    val adviceMessage: String? get() = DoubleProgression.message(advice)
    val canIncrease: Boolean get() = advice is ProgressionAdvice.IncreaseWeight
    val doneWorkingSets: Int get() = rows.count { it.isDone && !it.isWarmup }
}

data class ActiveWorkoutUiState(
    val isLoading: Boolean = true,
    val sessionMissing: Boolean = false,
    val routineName: String = "",
    val startedAt: Long = 0,
    val blocks: List<ExerciseBlockUi> = emptyList(),
    val keepScreenOn: Boolean = true,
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

    private val _uiState = MutableStateFlow(ActiveWorkoutUiState(keepScreenOn = prefs.keepScreenOn))
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    /** เซ็ตของรอบที่แล้ว ต่อท่า (คอลัมน์ Previous) */
    private val lastSets = mutableMapOf<Long, List<SetLog>>()
    private var nextKey = 1L

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val session = sessionDao.getSession(sessionId)
        if (session == null) {
            _uiState.update { it.copy(isLoading = false, sessionMissing = true) }
            return
        }
        val routine = session.routineId?.let { routineDao.getRoutine(it) }
        val items = session.routineId?.let { routineDao.getRoutineExercises(it) }.orEmpty()
        val logged = sessionDao.getSetsForSession(sessionId).groupBy { it.exerciseId }
        // ค่าที่กรอกค้างไว้จากครั้งก่อน (กด back / แอปถูกปิดกลางคัน)
        val drafts = DraftStore.load(sessionDao, sessionId).groupBy { it.exerciseId }

        val blocks = items.map { item ->
            val last = sessionDao.getLastSessionSets(item.exercise.id, excludeSessionId = sessionId)
            lastSets[item.exercise.id] = last
            buildBlock(item, last, logged[item.exercise.id].orEmpty(), drafts[item.exercise.id].orEmpty())
        }
        _uiState.update {
            it.copy(isLoading = false, routineName = routine?.name ?: "", startedAt = session.startedAt, blocks = blocks)
        }
    }

    private fun buildBlock(
        item: RoutineExerciseWithExercise,
        last: List<SetLog>,
        logged: List<SetLog>,
        drafts: List<SetDraft>,
    ): ExerciseBlockUi {
        val re = item.routineExercise
        val advice = DoubleProgression.advise(last, ProgressionTarget.from(item))
        val base = ExerciseBlockUi(
            exerciseId = item.exercise.id, position = re.position, name = item.exercise.name,
            targetMuscle = item.exercise.targetMuscle, targetSets = re.targetSets,
            minReps = re.minReps, maxReps = re.maxReps, targetRir = re.targetRir,
            restSeconds = re.restSeconds, formNotes = item.exercise.formNotes,
            advice = advice, rows = emptyList(),
        )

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
        val missing = re.targetSets - rows.count { !it.isWarmup }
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
            else row.copy(weight = SetRows.suggestedWeight(row.isWarmup, previous[i], block.advice)?.let(Format::kg) ?: "")
        })
    }

    // ---------------------------------------------------------------------
    // การแก้ไขแถว

    /** แก้ไขการ์ดของท่าหนึ่ง แล้วบันทึก draft ของท่านั้นทันที */
    private fun updateBlock(exerciseId: Long, transform: (ExerciseBlockUi) -> ExerciseBlockUi) {
        _uiState.update { state ->
            state.copy(blocks = state.blocks.map { if (it.exerciseId == exerciseId) transform(it) else it })
        }
        _uiState.value.blocks.firstOrNull { it.exerciseId == exerciseId }?.let(::saveDraft)
    }

    private fun saveDraft(block: ExerciseBlockUi) {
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
        if (SetInput.isAcceptableWeightText(text)) updateRow(exerciseId, key) { it.copy(weight = text, hasError = false) }
    }

    fun onRepsChange(exerciseId: Long, key: Long, text: String) {
        if (SetInput.isAcceptableRepsText(text)) updateRow(exerciseId, key) { it.copy(reps = text, hasError = false) }
    }

    /** กดค่าเดิมซ้ำ = ยกเลิกการเลือก */
    fun onRirSelect(exerciseId: Long, key: Long, rir: Double) =
        updateRow(exerciseId, key) { if (it.isDone) it else it.copy(rir = if (it.rir == rir) null else rir) }

    /** สลับ Warm-up ⇄ Working (เซ็ตที่บันทึกแล้วก็สลับได้ อัปเดตใน DB ด้วย) */
    fun onToggleWarmup(exerciseId: Long, key: Long) {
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
        if (id != null && id != PENDING) viewModelScope.launch { sessionDao.updateSetWarmup(id, newValue) }
    }

    fun onAddSet(exerciseId: Long) = updateBlock(exerciseId) { block ->
        val lastRow = block.rows.lastOrNull()
        val newRow = SetRowUi(key = nextKey++, isWarmup = false, weight = lastRow?.weight ?: "", reps = "", rir = null)
        prefillWeights(refresh(block.copy(rows = block.rows + newRow)))
    }

    /** ลบแถวที่ยังไม่ได้บันทึก */
    fun onRemoveRow(exerciseId: Long, key: Long) = updateBlock(exerciseId) { block ->
        refresh(block.copy(rows = block.rows.filterNot { it.key == key && !it.isDone }))
    }

    /**
     * ปุ่มติ๊กจบเซ็ต: ตรวจค่า -> บันทึกลง DB ทันที -> เริ่มนับเวลาพัก
     * @return true ถ้าบันทึกได้ (หน้าจอจะสั่นตอบสนอง)
     */
    fun onCompleteSet(exerciseId: Long, key: Long): Boolean {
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
        viewModelScope.launch {
            // NonCancellable: ถ้าผู้ใช้กด back ทันทีหลังติ๊ก เซ็ตยังถูกบันทึกจนเสร็จ
            val id = withContext(NonCancellable) {
                sessionDao.insertSet(
                    SetLog(
                        sessionId = sessionId, exerciseId = exerciseId, setOrder = index + 1,
                        isWarmup = row.isWarmup, weightKg = weight, reps = reps, rir = row.rir,
                    )
                )
            }
            updateRow(exerciseId, key) { it.copy(loggedSetId = id) }
        }

        val rest = if (row.isWarmup) RestTimerState.WARMUP_REST_SECONDS else block.restSeconds
        RestTimerController.start(rest, block.name)
        return true
    }

    /** กดติ๊กซ้ำที่เซ็ตที่จบแล้ว = ยกเลิก (ลบออกจาก DB แล้วแก้ไขได้) */
    fun onUndoSet(exerciseId: Long, key: Long) {
        val (block, index) = findRow(exerciseId, key) ?: return
        val id = block.rows[index].loggedSetId ?: return
        if (id == PENDING) return
        updateRow(exerciseId, key) { it.copy(loggedSetId = null) }
        viewModelScope.launch { sessionDao.deleteSetById(id) }
    }

    fun onToggleKeepScreenOn() {
        val newValue = !_uiState.value.keepScreenOn
        prefs.keepScreenOn = newValue
        _uiState.update { it.copy(keepScreenOn = newValue) }
    }

    /**
     * จบการซ้อม
     * @param onDone sessionId ถ้าบันทึกผล, null ถ้าไม่มีเซ็ตเลย (ลบรอบนี้ทิ้ง)
     */
    fun finishWorkout(onDone: (Long?) -> Unit) {
        RestTimerController.skip()
        DraftStore.clear(sessionDao, sessionId)
        viewModelScope.launch {
            val hasSets = sessionDao.getSetsForSession(sessionId).isNotEmpty()
            if (hasSets) {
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
