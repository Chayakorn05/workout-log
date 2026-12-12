package com.chayakorn.workoutlog.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.BodyWeightStats
import com.chayakorn.workoutlog.domain.Calendar
import com.chayakorn.workoutlog.domain.DeloadAdvice
import com.chayakorn.workoutlog.domain.DeloadAdvisor
import com.chayakorn.workoutlog.domain.HomeStats
import com.chayakorn.workoutlog.domain.LatestPr
import com.chayakorn.workoutlog.domain.MovingAveragePoint
import com.chayakorn.workoutlog.domain.ProgressionAlert
import com.chayakorn.workoutlog.domain.ProgressionAlerts
import com.chayakorn.workoutlog.domain.RoutineRotation
import com.chayakorn.workoutlog.domain.WeekVolume
import com.chayakorn.workoutlog.domain.Weeks
import com.chayakorn.workoutlog.domain.WorkoutMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** สถานะรายวันในแถบสัปดาห์ จ–อา */
data class WeekDayStatus(
    val date: LocalDate,
    val shortLabel: String,
    val isTrained: Boolean,
    val isToday: Boolean,
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val todayMillis: Long = System.currentTimeMillis(),
    /** ตารางถัดไปที่ใช้แสดงและเริ่มรอบ (หลังคำนวณรอบสลับ + override ชั่วคราวแล้ว) */
    val routine: Routine? = null,
    /** ตารางทั้งหมดในระบบ (สำหรับเมนู 'เปลี่ยนตาราง' ชั่วคราว) */
    val allRoutines: List<Routine> = emptyList(),
    /** ตารางในรอบการสลับ เรียงตามลำดับ (เริ่มใช้งานเมื่อมีอย่างน้อย 2 ตาราง) */
    val rotation: List<Routine> = emptyList(),
    /** true เมื่อผู้ใช้เปลี่ยนตารางชั่วคราวต่างจากตารางตามรอบ */
    val isOverridden: Boolean = false,
    val exerciseCount: Int = 0,
    val estimatedMinutes: Int = 0,
    val muscleGroups: List<MuscleGroup> = emptyList(),
    val weekDays: List<WeekDayStatus> = emptyList(),
    val sessionsThisWeek: Int = 0,
    val weeklyGoal: Int = AppPrefs.DEFAULT_WEEKLY_GOAL,
    val effectiveSetsThisWeek: Int = 0,
    val weeklyVolumes: List<WeekVolume> = emptyList(),
    val latestPr: LatestPr? = null,
    val alerts: List<ProgressionAlert> = emptyList(),
    /** รอบที่ยังไม่จบ (แอปถูกปิดหรือกดกลับระหว่างซ้อม) -> ปุ่มเปลี่ยนเป็น "ซ้อมต่อ" */
    val unfinishedSession: WorkoutSession? = null,
    /** จำนวนสัปดาห์ที่ซ้อมต่อเนื่อง */
    val weeklyStreak: Int = 0,
    val latestBodyWeight: BodyWeightLog? = null,
    val hasTodayBodyWeight: Boolean = false,
    val bodyWeightWeeklyChangeKg: Double? = null,
    val goalWeightKg: Double? = null,
    val bodyWeightSparkline: List<MovingAveragePoint> = emptyList(),
    val isDeloadActive: Boolean = false,
    val deloadDaysRemaining: Int = 0,
    val deloadAdvice: DeloadAdvice = DeloadAdvice(shouldDeload = false),
) {
    /** เปิดใช้งานรอบสลับเมื่อมีตารางในรอบอย่างน้อย 2 ตาราง */
    val isRotationActive: Boolean get() = rotation.size >= 2

    /** Volume รวมของสัปดาห์นี้ (kg) */
    val thisWeekVolumeKg: Double get() = weeklyVolumes.lastOrNull()?.volumeKg ?: 0.0

    /** ตัวอักษรลำดับรอบของตารางที่เลือกอยู่ (A, B, ...) หรือ null ถ้ารอบสลับยังไม่เปิด/ไม่อยู่ในรอบ */
    val currentRotationLabel: String?
        get() {
            if (!isRotationActive) return null
            val id = routine?.id ?: return null
            val index = rotation.indexOfFirst { it.id == id }
            return if (index >= 0) RoutineRotation.labelFor(index + 1) else null
        }
}

private const val HOME_VOLUME_WEEKS = 8
private val THAI_SHORT_DAYS = listOf("จ", "อ", "พ", "พฤ", "ศ", "ส", "อา")

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private data class RoutineSelection(
        val routine: Routine?,
        val allRoutines: List<Routine>,
        val rotation: List<Routine>,
        val isOverridden: Boolean,
    )

    private data class RoutineSummaryBundle(
        val selection: RoutineSelection,
        val items: List<RoutineExerciseWithExercise>,
        val estimatedMinutes: Int,
        val alerts: List<ProgressionAlert>,
    )

    private data class WeekStatsBundle(
        val weekDays: List<WeekDayStatus>,
        val sessionsThisWeek: Int,
        val weeklyGoal: Int,
        val effectiveSetsThisWeek: Int,
        val weeklyVolumes: List<WeekVolume>,
    )

    private data class ExtrasBundle(
        val unfinishedSession: WorkoutSession?,
        val weeklyStreak: Int,
        val latestPr: LatestPr?,
        val todayMillis: Long,
    )

    private data class BodyWeightBundle(
        val latest: BodyWeightLog?,
        val hasToday: Boolean,
        val weeklyChangeKg: Double?,
        val goalKg: Double?,
        val sparkline: List<MovingAveragePoint>,
    )

    private data class DeloadBundle(
        val isActive: Boolean,
        val daysRemaining: Int,
        val advice: DeloadAdvice,
    )

    private val db = AppDatabase.get(app)
    private val routineDao = db.routineDao()
    private val sessionDao = db.sessionDao()
    private val bodyWeightDao = db.bodyWeightDao()
    private val prefs = AppPrefs(app)

    /** เวลาปัจจุบัน (อัปเดตเมื่อหน้ากลับมาโฟกัส) ใช้คำนวณวันที่และสัปดาห์ปัจจุบัน */
    private val todayMillis = MutableStateFlow(System.currentTimeMillis())
    /** สัปดาห์ปัจจุบัน (จันทร์–อาทิตย์) */
    private val currentWeek = todayMillis.map { Weeks.weekOf(it) }.distinctUntilChanged()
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

    private val finishedSessions = sessionDao.observeFinishedSessions()
    private val allFinishedWorkingSets = sessionDao.observeAllFinishedWorkingSets()
    private val targetRirByRoutineExercise = routineDao.observeAllRoutineExercises()
        .map { list ->
            list.associate { (it.routineExercise.routineId to it.routineExercise.exerciseId) to it.routineExercise.targetRir }
        }

    private val sessionsThisWeek = currentWeek.flatMapLatest { week ->
        sessionDao.observeFinishedSessionCount(week.startMillis, week.endMillis)
    }

    private val effectiveSetsThisWeek = currentWeek.flatMapLatest { week ->
        sessionDao.observeWorkingSetsInRange(week.startMillis, week.endMillis)
            .map { rows -> rows.count { WorkoutMath.isEffective(it.set) } }
    }

    /** Volume รายสัปดาห์ 8 สัปดาห์ล่าสุด สำหรับการ์ด Sparkline */
    private val weeklyVolumes = currentWeek.flatMapLatest { current ->
        val zone = ZoneId.systemDefault()
        val from = Instant.ofEpochMilli(current.startMillis).atZone(zone).toLocalDate()
            .minusWeeks((HOME_VOLUME_WEEKS - 1).toLong())
            .atStartOfDay(zone).toInstant().toEpochMilli()
        sessionDao.observeWorkingSetsInRange(from, current.endMillis)
            .map { rows -> Analytics.weeklyVolume(rows, HOME_VOLUME_WEEKS, current.startMillis, zone) }
    }

    /** แถบสถานะรายวัน จ–อา ของสัปดาห์นี้จากรอบที่ซ้อมจบแล้ว */
    private val weekDays = combine(finishedSessions, currentWeek, todayMillis) { sessions, week, now ->
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val monday = Instant.ofEpochMilli(week.startMillis).atZone(zone).toLocalDate()
        val counts = Calendar.sessionsByDay(sessions.map { it.startedAt }, zone)
        (0..6).map { offset ->
            val date = monday.plusDays(offset.toLong())
            WeekDayStatus(
                date = date,
                shortLabel = THAI_SHORT_DAYS[offset],
                isTrained = (counts[date] ?: 0) > 0,
                isToday = date == today,
            )
        }
    }

    /** คำนวณใหม่ทุกครั้งที่ตารางถัดไปเปลี่ยน หรือมีรอบซ้อมจบเพิ่ม */
    private val alerts = combine(routineItems, finishedSessions) { items, _ -> items }
        .mapLatest { items ->
            val lastSets = items.associate { it.exercise.id to sessionDao.getLastSessionSets(it.exercise.id) }
            ProgressionAlerts.build(items, lastSets)
        }

    /** สัปดาห์ซ้อมต่อเนื่อง คำนวณจากรอบที่จบแล้วและอัปเดตเมื่อสัปดาห์เปลี่ยน */
    private val weeklyStreak = combine(finishedSessions, todayMillis) { sessions, now ->
        Calendar.weeklyStreak(sessions.map { it.startedAt }, now)
    }

    private val latestPr = allFinishedWorkingSets
        .map { rows -> HomeStats.latestPr(rows) }

    private val routineSummaryBundle = combine(
        selectionState,
        routineItems,
        finishedSessions,
        alerts,
    ) { sel, items, sessions, alertList ->
        val estMin = sel.routine?.let { r ->
            HomeStats.estimateDurationMinutes(r.id, sessions, items.map { it.routineExercise })
        } ?: 0
        RoutineSummaryBundle(
            selection = sel,
            items = items,
            estimatedMinutes = estMin,
            alerts = alertList,
        )
    }

    private val weekStatsBundle = combine(
        weekDays,
        sessionsThisWeek,
        prefs.observeWeeklyGoal(),
        effectiveSetsThisWeek,
        weeklyVolumes,
    ) { days, sessionsCount, goal, effective, volumes ->
        WeekStatsBundle(
            weekDays = days,
            sessionsThisWeek = sessionsCount,
            weeklyGoal = goal,
            effectiveSetsThisWeek = effective,
            weeklyVolumes = volumes,
        )
    }

    private val extrasBundle = combine(
        sessionDao.observeUnfinishedSession(),
        weeklyStreak,
        latestPr,
        todayMillis,
    ) { unfinished, streak, pr, now ->
        ExtrasBundle(
            unfinishedSession = unfinished,
            weeklyStreak = streak,
            latestPr = pr,
            todayMillis = now,
        )
    }

    private val bodyWeightBundle = combine(
        bodyWeightDao.observeAll(),
        prefs.observeGoalWeightKg(),
        todayMillis,
    ) { logs, goalKg, now ->
        val todayEpochDay = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val sorted = logs.sortedBy { it.epochDay }
        val minDay = todayEpochDay - 29L
        val sparkline = BodyWeightStats.movingAverage(sorted, windowDays = 7)
            .filter { it.epochDay in minDay..todayEpochDay }
        BodyWeightBundle(
            latest = sorted.lastOrNull(),
            hasToday = sorted.any { it.epochDay == todayEpochDay },
            weeklyChangeKg = BodyWeightStats.weeklyChange(sorted, todayEpochDay),
            goalKg = goalKg,
            sparkline = sparkline,
        )
    }

    private val deloadPrefsAndNow = combine(
        prefs.observeDeloadStartEpochDay(),
        prefs.observeDeloadSnoozeUntilEpochDay(),
        todayMillis,
    ) { start, snooze, now -> Triple(start, snooze, now) }

    private val deloadBundle = combine(
        allFinishedWorkingSets,
        targetRirByRoutineExercise,
        finishedSessions,
        deloadPrefsAndNow,
    ) { workingSets, targetRirMap, sessions, (deloadStart, snoozeUntil, now) ->
        val zone = ZoneId.systemDefault()
        val todayEpochDay = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
        DeloadBundle(
            isActive = DeloadAdvisor.isDeloadActive(deloadStart, todayEpochDay),
            daysRemaining = DeloadAdvisor.deloadDaysRemaining(deloadStart, todayEpochDay),
            advice = DeloadAdvisor.advise(
                workingSets = workingSets,
                targetRirByRoutineExercise = targetRirMap,
                finishedSessions = sessions,
                deloadStartEpochDay = deloadStart,
                deloadSnoozeUntilEpochDay = snoozeUntil,
                nowMillis = now,
                zone = zone,
            ),
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        routineSummaryBundle,
        weekStatsBundle,
        extrasBundle,
        bodyWeightBundle,
        deloadBundle,
    ) { routineBundle, weekBundle, extras, bw, deload ->
        val sel = routineBundle.selection
        HomeUiState(
            isLoading = false,
            todayMillis = extras.todayMillis,
            routine = sel.routine,
            allRoutines = sel.allRoutines,
            rotation = sel.rotation,
            isOverridden = sel.isOverridden,
            exerciseCount = routineBundle.items.size,
            estimatedMinutes = routineBundle.estimatedMinutes,
            muscleGroups = HomeStats.muscleGroups(routineBundle.items),
            weekDays = weekBundle.weekDays,
            sessionsThisWeek = weekBundle.sessionsThisWeek,
            weeklyGoal = weekBundle.weeklyGoal,
            effectiveSetsThisWeek = weekBundle.effectiveSetsThisWeek,
            weeklyVolumes = weekBundle.weeklyVolumes,
            latestPr = extras.latestPr,
            alerts = routineBundle.alerts,
            unfinishedSession = extras.unfinishedSession,
            weeklyStreak = extras.weeklyStreak,
            latestBodyWeight = bw.latest,
            hasTodayBodyWeight = bw.hasToday,
            bodyWeightWeeklyChangeKg = bw.weeklyChangeKg,
            goalWeightKg = bw.goalKg,
            bodyWeightSparkline = bw.sparkline,
            isDeloadActive = deload.isActive,
            deloadDaysRemaining = deload.daysRemaining,
            deloadAdvice = deload.advice,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun refreshWeek() {
        todayMillis.value = System.currentTimeMillis()
    }

    /** ตั้งเป้าหมายจำนวนครั้งต่อสัปดาห์ (1..7) */
    fun setWeeklyGoal(goal: Int) {
        prefs.weeklyGoal = goal
    }

    /** บันทึกหรืออัปเดตน้ำหนักตัวของวันนี้ */
    fun logTodayBodyWeight(weightKg: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
            bodyWeightDao.upsert(
                BodyWeightLog(
                    epochDay = today,
                    weightKg = weightKg,
                    loggedAt = now,
                )
            )
        }
    }

    /** เลือกตารางอื่นชั่วคราวสำหรับการเริ่มรอบครั้งนี้เท่านั้น */
    fun selectRoutineForNextSession(routineId: Long) {
        overrideRoutineId.value = routineId
    }

    /** เริ่มสัปดาห์ deload 7 วันตั้งแต่วันนี้ */
    fun startDeload() {
        val now = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        prefs.deloadStartEpochDay = today
        prefs.deloadSnoozeUntilEpochDay = null
        todayMillis.value = now
    }

    /** ซ่อนคำแนะนำ deload เป็นเวลา 7 วัน */
    fun snoozeDeload() {
        val now = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        prefs.deloadSnoozeUntilEpochDay = today + DeloadAdvisor.SNOOZE_DAYS
        todayMillis.value = now
    }

    /** จบสัปดาห์ deload ก่อนกำหนด */
    fun endDeload() {
        prefs.deloadStartEpochDay = null
        todayMillis.value = System.currentTimeMillis()
    }

    /** ปุ่มเริ่มซ้อม: ซ้อมต่อรอบที่ค้างอยู่ หรือสร้างรอบใหม่จากตารางถัดไป (กันกดซ้ำ) */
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
                val today = Instant.ofEpochMilli(System.currentTimeMillis())
                    .atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
                val sessionId = sessionDao.insertSession(
                    WorkoutSession(
                        routineId = routine.id,
                        isDeload = DeloadAdvisor.isDeloadActive(prefs.deloadStartEpochDay, today),
                    )
                )
                overrideRoutineId.value = null
                onReady(sessionId)
            } finally {
                starting = false
            }
        }
    }
}
