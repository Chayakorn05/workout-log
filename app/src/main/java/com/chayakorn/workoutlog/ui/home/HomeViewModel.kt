package com.chayakorn.workoutlog.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.domain.Calendar
import com.chayakorn.workoutlog.domain.ProgressionAlert
import com.chayakorn.workoutlog.domain.ProgressionAlerts
import com.chayakorn.workoutlog.domain.RoutineRotation
import com.chayakorn.workoutlog.domain.Weeks
import com.chayakorn.workoutlog.domain.WorkoutMath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    /** ตารางถัดไปที่ใช้แสดงและเริ่มรอบ (หลังคำนวณรอบสลับ + override ชั่วคราวแล้ว) */
    val routine: Routine? = null,
    /** ตารางทั้งหมดในระบบ (สำหรับเมนู 'เปลี่ยนตาราง' ชั่วคราว) */
    val allRoutines: List<Routine> = emptyList(),
    /** ตารางในรอบการสลับ เรียงตามลำดับ (เริ่มใช้งานเมื่อมีอย่างน้อย 2 ตาราง) */
    val rotation: List<Routine> = emptyList(),
    /** true เมื่อผู้ใช้เปลี่ยนตารางชั่วคราวต่างจากตารางตามรอบ */
    val isOverridden: Boolean = false,
    val exerciseCount: Int = 0,
    val sessionsThisWeek: Int = 0,
    val effectiveSetsThisWeek: Int = 0,
    val alerts: List<ProgressionAlert> = emptyList(),
    /** รอบที่ยังไม่จบ (แอปถูกปิดหรือกดกลับระหว่างซ้อม) -> ปุ่มเปลี่ยนเป็น "ซ้อมต่อ" */
    val unfinishedSession: WorkoutSession? = null,
    /** จำนวนสัปดาห์ที่ซ้อมต่อเนื่อง */
    val weeklyStreak: Int = 0,
) {
    /** เปิดใช้งานรอบสลับเมื่อมีตารางในรอบอย่างน้อย 2 ตาราง */
    val isRotationActive: Boolean get() = rotation.size >= 2
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private data class RoutineSelection(
        val routine: Routine?,
        val allRoutines: List<Routine>,
        val rotation: List<Routine>,
        val isOverridden: Boolean,
    )

    private val db = AppDatabase.get(app)
    private val routineDao = db.routineDao()
    private val sessionDao = db.sessionDao()

    /** สัปดาห์ปัจจุบัน (จันทร์–อาทิตย์) อัปเดตเมื่อหน้ากลับมาโฟกัส */
    private val currentWeek = MutableStateFlow(Weeks.weekOf(System.currentTimeMillis()))
    /** ตารางที่ผู้ใช้เลือกเปลี่ยนชั่วคราวเฉพาะรอบนี้ (ไม่บันทึกลงฐานข้อมูล) */
    private val overrideRoutineId = MutableStateFlow<Long?>(null)
    private var starting = false

    private val activeRoutine = routineDao.observeActiveRoutine()
    private val rotation = routineDao.observeRotation()
    private val allRoutines = routineDao.observeRoutines()
    private val lastFinishedRoutineId = sessionDao.observeLastFinishedRoutineId()

    /** ตารางถัดไปตามรอบสลับ (ถ้ามีตารางในรอบน้อยกว่า 2 ให้ใช้ตารางหลักตามปกติ) */
    private val scheduledRoutine = combine(
        rotation,
        lastFinishedRoutineId,
        activeRoutine,
    ) { rot, lastId, active ->
        val effectiveRotation = if (rot.size >= 2) rot else emptyList()
        RoutineRotation.next(effectiveRotation, lastId, active)
    }

    private val selectionState = combine(
        scheduledRoutine,
        overrideRoutineId,
        allRoutines,
        rotation,
    ) { scheduled, overrideId, all, rot ->
        val overridden = overrideId?.let { id -> all.firstOrNull { it.id == id } }
        val current = overridden ?: scheduled
        RoutineSelection(
            routine = current,
            allRoutines = all,
            rotation = rot,
            isOverridden = overridden != null && overridden.id != scheduled?.id,
        )
    }

    private val selectedRoutine = selectionState.map { it.routine }.distinctUntilChangedBy { it?.id }

    private val routineItems = selectedRoutine.flatMapLatest { routine ->
        routine?.let { routineDao.observeRoutineExercises(it.id) } ?: flowOf(emptyList())
    }

    private val sessionsThisWeek = currentWeek.flatMapLatest { week ->
        sessionDao.observeFinishedSessionCount(week.startMillis, week.endMillis)
    }

    private val effectiveSetsThisWeek = currentWeek.flatMapLatest { week ->
        sessionDao.observeWorkingSetsInRange(week.startMillis, week.endMillis)
            .map { rows -> rows.count { WorkoutMath.isEffective(it.set) } }
    }

    private val finishedSessions = sessionDao.observeFinishedSessions()

    /** คำนวณใหม่ทุกครั้งที่ตารางถัดไปเปลี่ยน หรือมีรอบซ้อมจบเพิ่ม */
    private val alerts = combine(routineItems, finishedSessions) { items, _ -> items }
        .mapLatest { items ->
            val lastSets = items.associate { it.exercise.id to sessionDao.getLastSessionSets(it.exercise.id) }
            ProgressionAlerts.build(items, lastSets)
        }

    /** สัปดาห์ซ้อมต่อเนื่อง คำนวณจากรอบที่จบแล้วและอัปเดตเมื่อสัปดาห์เปลี่ยน */
    private val weeklyStreak = combine(finishedSessions, currentWeek) { sessions, _ ->
        Calendar.weeklyStreak(sessions.map { it.startedAt })
    }

    private val baseState = combine(
        selectionState, routineItems, sessionsThisWeek, effectiveSetsThisWeek, alerts,
    ) { sel, items, sessions, effective, alertList ->
        HomeUiState(
            isLoading = false,
            routine = sel.routine,
            allRoutines = sel.allRoutines,
            rotation = sel.rotation,
            isOverridden = sel.isOverridden,
            exerciseCount = items.size,
            sessionsThisWeek = sessions,
            effectiveSetsThisWeek = effective,
            alerts = alertList,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        baseState,
        sessionDao.observeUnfinishedSession(),
        weeklyStreak,
    ) { state, unfinished, streak ->
        state.copy(unfinishedSession = unfinished, weeklyStreak = streak)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun refreshWeek() {
        currentWeek.value = Weeks.weekOf(System.currentTimeMillis())
    }

    /** เลือกตารางอื่นชั่วคราวสำหรับการเริ่มรอบครั้งนี้เท่านั้น */
    fun selectRoutineForNextSession(routineId: Long) {
        overrideRoutineId.value = routineId
    }

    /** ปุ่ม Start Workout: ซ้อมต่อรอบที่ค้างอยู่ หรือสร้างรอบใหม่จากตารางถัดไป (กันกดซ้ำ) */
    fun startOrResume(onReady: (sessionId: Long) -> Unit) {
        if (starting) return
        starting = true
        viewModelScope.launch {
            try {
                val existing = sessionDao.getUnfinishedSession()
                if (existing != null) {
                    onReady(existing.id)
                    return@launch
                }
                val routine = uiState.value.routine ?: return@launch
                val sessionId = sessionDao.insertSession(WorkoutSession(routineId = routine.id))
                overrideRoutineId.value = null
                onReady(sessionId)
            } finally {
                starting = false
            }
        }
    }
}
