package com.chayakorn.workoutlog.ui.home

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.BackupFiles
import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.data.WorkoutStarter
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.BackupReminder
import com.chayakorn.workoutlog.domain.BackupReminderInfo
import com.chayakorn.workoutlog.domain.BodyWeightStats
import com.chayakorn.workoutlog.domain.Calendar
import com.chayakorn.workoutlog.domain.CardioStats
import com.chayakorn.workoutlog.domain.DayEnergy
import com.chayakorn.workoutlog.domain.DeloadAdvice
import com.chayakorn.workoutlog.domain.DeloadAdvisor
import com.chayakorn.workoutlog.domain.Energy
import com.chayakorn.workoutlog.domain.HomeStats
import com.chayakorn.workoutlog.domain.LatestPr
import com.chayakorn.workoutlog.domain.MonthlySummaries
import com.chayakorn.workoutlog.domain.MonthlySummary
import com.chayakorn.workoutlog.domain.MovingAveragePoint
import com.chayakorn.workoutlog.domain.ProgressionAlert
import com.chayakorn.workoutlog.domain.ProgressionAlerts
import com.chayakorn.workoutlog.domain.RoutineRotation
import com.chayakorn.workoutlog.domain.Sex
import com.chayakorn.workoutlog.domain.WeekDayStatus
import com.chayakorn.workoutlog.domain.WeekVolume
import com.chayakorn.workoutlog.domain.Weeks
import com.chayakorn.workoutlog.domain.WorkoutMath
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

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
    val cardioDaysThisWeek: Set<LocalDate> = emptySet(),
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
    val todayEnergy: DayEnergy? = null,
    val bmrKcal: Int? = null,
    val cardioMinutesThisWeek: Int = 0,
    val cardioGoalMinutes: Int = AppPrefs.DEFAULT_WEEKLY_CARDIO_GOAL_MINUTES,
    val lastCardioType: CardioType = CardioType.TREADMILL,
    val cardioTimerStartedAt: Long? = null,
    val cardioTimerType: CardioType? = null,
    val heightCm: Int? = null,
    val birthYear: Int? = null,
    val sex: Sex? = null,
    val backupReminder: BackupReminderInfo? = null,
    val backupMessage: String? = null,
    val monthlySummaryCard: MonthlySummary? = null,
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

    private data class ProfileBundle(
        val heightCm: Int?,
        val birthYear: Int?,
        val sex: Sex?,
    )

    private data class CardioPrefsBundle(
        val goalMinutes: Int,
        val timerStartedAt: Long?,
        val timerType: CardioType?,
    )

    private data class EnergyCardioBundle(
        val todayEnergy: DayEnergy?,
        val bmrKcal: Int?,
        val cardioMinutesThisWeek: Int,
        val cardioDaysThisWeek: Set<LocalDate>,
        val cardioGoalMinutes: Int,
        val lastCardioType: CardioType,
        val cardioTimerStartedAt: Long?,
        val cardioTimerType: CardioType?,
        val heightCm: Int?,
        val birthYear: Int?,
        val sex: Sex?,
    )

    private data class SecondaryHomeBundle(
        val bodyWeight: BodyWeightBundle,
        val deload: DeloadBundle,
        val energyCardio: EnergyCardioBundle,
    )

    private data class BackupPrefsBundle(
        val lastBackupAt: Long?,
        val autoFailed: Boolean,
        val snoozeUntilEpochDay: Long?,
    )

    private val db = AppDatabase.get(app)
    private val routineDao = db.routineDao()
    private val sessionDao = db.sessionDao()
    private val bodyWeightDao = db.bodyWeightDao()
    private val cardioDao = db.cardioDao()
    private val prefs = AppPrefs(app)

    /** เวลาปัจจุบัน (อัปเดตเมื่อหน้ากลับมาโฟกัส) ใช้คำนวณวันที่และสัปดาห์ปัจจุบัน */
    private val todayMillis = MutableStateFlow(System.currentTimeMillis())
    /** สัปดาห์ปัจจุบัน (จันทร์–อาทิตย์) */
    private val currentWeek = todayMillis.map { Weeks.weekOf(it) }.distinctUntilChanged()
    /** ตารางที่ผู้ใช้เลือกเปลี่ยนชั่วคราวเฉพาะรอบนี้ (ไม่บันทึกลงฐานข้อมูล) */
    private val overrideRoutineId = MutableStateFlow<Long?>(null)
    private val backupMessageFlow = MutableStateFlow<String?>(null)
    private var backupExporting = false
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
    ) { rot, lastId, active -> RoutineRotation.scheduled(rot, lastId, active) }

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
    private val workingSetsBySession = sessionDao.observeWorkingSetCounts()
        .map { list -> list.associate { it.sessionId to it.workingSets } }
    private val finishedSessionsWithCounts = combine(finishedSessions, workingSetsBySession, ::Pair)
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
    private val weekDays = combine(finishedSessions, todayMillis) { sessions, now ->
        Calendar.weekStrip(sessions.map { it.startedAt }, now)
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
        finishedSessionsWithCounts,
        alerts,
    ) { sel, items, (sessions, workingSetsMap), alertList ->
        val estMin = sel.routine?.let { r ->
            HomeStats.estimateDurationMinutes(r.id, sessions, items.map { it.routineExercise }, workingSetsMap)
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

    private val bodyWeightLogs = bodyWeightDao.observeAll()
    private val cardioLogs = cardioDao.observeAll()
    private val sessionSpans = sessionDao.observeSessionSpans()

    private val bodyWeightBundle = combine(
        bodyWeightLogs,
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

    private val profileBundle = combine(
        prefs.observeHeightCm(),
        prefs.observeBirthYear(),
        prefs.observeSex(),
        ::ProfileBundle,
    )

    private val cardioPrefsBundle = combine(
        prefs.observeWeeklyCardioGoalMinutes(),
        prefs.observeCardioTimerStartedAt(),
        prefs.observeCardioTimerType(),
        ::CardioPrefsBundle,
    )

    private val energyPrefsAndNow = combine(
        profileBundle,
        cardioPrefsBundle,
        todayMillis,
    ) { profile, cardioPrefs, now -> Triple(profile, cardioPrefs, now) }

    private val energyCardioBundle = combine(
        sessionSpans,
        cardioLogs,
        bodyWeightLogs,
        energyPrefsAndNow,
    ) { spans, cardios, weights, (profile, cardioPrefs, now) ->
        val zone = ZoneId.systemDefault()
        val todayDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val todayEpochDay = todayDate.toEpochDay()
        val todayEnergy = Energy.daily(
            spans = spans,
            cardio = cardios,
            bodyWeights = weights,
            fromEpochDay = todayEpochDay,
            toEpochDay = todayEpochDay,
            zone = zone,
        ).firstOrNull()
        val latestWeightKg = weights.maxByOrNull { it.epochDay }?.weightKg
        val bmrKcal = Energy.bmr(
            weightKg = latestWeightKg,
            heightCm = profile.heightCm,
            birthYear = profile.birthYear,
            sex = profile.sex,
            currentYear = todayDate.year,
        )?.roundToInt()
        val weekRange = Weeks.weekOf(now, zone)
        val cardioDaysThisWeek = cardios.asSequence()
            .filter { it.startedAt >= weekRange.startMillis && it.startedAt < weekRange.endMillis }
            .mapTo(mutableSetOf()) { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
        EnergyCardioBundle(
            todayEnergy = todayEnergy,
            bmrKcal = bmrKcal,
            cardioMinutesThisWeek = CardioStats.weekMinutes(cardios, nowMillis = now, zone = zone),
            cardioDaysThisWeek = cardioDaysThisWeek,
            cardioGoalMinutes = cardioPrefs.goalMinutes,
            lastCardioType = cardios.maxByOrNull { it.loggedAt }?.type ?: CardioType.TREADMILL,
            cardioTimerStartedAt = cardioPrefs.timerStartedAt,
            cardioTimerType = cardioPrefs.timerType,
            heightCm = profile.heightCm,
            birthYear = profile.birthYear,
            sex = profile.sex,
        )
    }

    private val secondaryHomeBundle = combine(
        bodyWeightBundle,
        deloadBundle,
        energyCardioBundle,
        ::SecondaryHomeBundle,
    )

    private val backupPrefsBundle = combine(
        prefs.observeLastBackupAt(),
        prefs.observeAutoBackupEnabled(),
        prefs.observeAutoBackupFailed(),
        prefs.observeBackupSnoozeUntilEpochDay(),
    ) { lastAt, enabled, failed, snoozeUntil ->
        BackupPrefsBundle(
            lastBackupAt = lastAt,
            autoFailed = enabled && failed,
            snoozeUntilEpochDay = snoozeUntil,
        )
    }

    private val backupReminder = combine(
        finishedSessions,
        combine(cardioLogs, bodyWeightLogs, db.bodyMeasurementDao().observeAll()) { cardios, weights, measurements ->
            cardios.map { it.loggedAt } + weights.map { it.loggedAt } + measurements.map { it.loggedAt }
        },
        backupPrefsBundle,
        todayMillis,
    ) { sessions, otherLoggedAt, bp, now ->
        BackupReminder.evaluate(
            lastBackupAt = bp.lastBackupAt,
            autoFailed = bp.autoFailed,
            sessionEndedAt = sessions.mapNotNull { it.endedAt },
            otherLoggedAt = otherLoggedAt,
            snoozeUntilEpochDay = bp.snoozeUntilEpochDay,
            nowMillis = now,
            zone = ZoneId.systemDefault(),
        )
    }

    private val monthlySummaryCard = combine(
        finishedSessions,
        cardioLogs,
        allFinishedWorkingSets,
        prefs.observeMonthlySummarySeenMonth(),
        todayMillis,
    ) { sessions, cardios, workingSets, seenMonth, now ->
        val zone = ZoneId.systemDefault()
        val cardMonth = MonthlySummaries.homeCardMonth(
            nowMillis = now,
            seenMonth = seenMonth,
            finishedSessions = sessions,
            cardioLogs = cardios,
            zone = zone,
        ) ?: return@combine null
        // คำนวณ MonthlySummaries.build เฉพาะตอนที่ต้องแสดงการ์ด
        MonthlySummaries.build(
            month = cardMonth,
            workingSets = workingSets,
            finishedSessions = sessions,
            cardioLogs = cardios,
            goals = emptyList(),
            exerciseNames = emptyMap(),
            nowMillis = now,
            zone = zone,
        )
    }

    private val backupBundle = combine(backupReminder, backupMessageFlow, monthlySummaryCard, ::Triple)

    val uiState: StateFlow<HomeUiState> = combine(
        routineSummaryBundle,
        weekStatsBundle,
        extrasBundle,
        secondaryHomeBundle,
        backupBundle,
    ) { routineBundle, weekBundle, extras, secondary, (reminder, backupMsg, monthlyCard) ->
        val sel = routineBundle.selection
        val bw = secondary.bodyWeight
        val deload = secondary.deload
        val energy = secondary.energyCardio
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
            cardioDaysThisWeek = energy.cardioDaysThisWeek,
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
            todayEnergy = energy.todayEnergy,
            bmrKcal = energy.bmrKcal,
            cardioMinutesThisWeek = energy.cardioMinutesThisWeek,
            cardioGoalMinutes = energy.cardioGoalMinutes,
            lastCardioType = energy.lastCardioType,
            cardioTimerStartedAt = energy.cardioTimerStartedAt,
            cardioTimerType = energy.cardioTimerType,
            heightCm = energy.heightCm,
            birthYear = energy.birthYear,
            sex = energy.sex,
            backupReminder = reminder,
            backupMessage = backupMsg,
            monthlySummaryCard = monthlyCard,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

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
        prefs.startDeload(today)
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
        prefs.endDeload()
        todayMillis.value = System.currentTimeMillis()
    }

    /** บันทึกหรือแก้ไขกิจกรรมคาร์ดิโอ (insert เมื่อ id=0, ล้างตัวจับเวลาหากบันทึกจากการจับเวลา) */
    fun saveCardio(log: CardioLog, fromTimer: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            if (log.id == 0L) {
                cardioDao.insert(log)
            } else {
                cardioDao.update(log)
            }
            val timerStart = prefs.cardioTimerStartedAt
            if (fromTimer || (timerStart != null && log.startedAt == timerStart)) {
                prefs.cardioTimerStartedAt = null
                prefs.cardioTimerType = null
            }
            todayMillis.value = System.currentTimeMillis()
        }
    }

    /** เริ่มจับเวลาคาร์ดิโอ (เก็บใน prefs เพื่อให้อยู่รอดเมื่อปิดแอป) */
    fun startCardioTimer(type: CardioType) {
        prefs.cardioTimerType = type
        prefs.cardioTimerStartedAt = System.currentTimeMillis()
    }

    /** ยกเลิกการจับเวลาคาร์ดิโอที่กำลังวิ่งอยู่ */
    fun cancelCardioTimer() {
        prefs.cardioTimerStartedAt = null
        prefs.cardioTimerType = null
    }

    /** ตั้งเป้าหมายนาทีคาร์ดิโอต่อสัปดาห์ (0 = ปิด) */
    fun setCardioGoal(min: Int) {
        prefs.weeklyCardioGoalMinutes = min
    }

    /** บันทึกหรือล้างข้อมูลส่วนตัวสำหรับคำนวณ BMR */
    fun saveProfile(height: Int?, year: Int?, sex: Sex?) {
        prefs.heightCm = height
        prefs.birthYear = year
        prefs.sex = sex
    }

    /** ซ่อนการ์ดเตือนสำรองข้อมูลเป็นเวลา 7 วัน */
    fun snoozeBackupReminder() {
        val now = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        prefs.backupSnoozeUntilEpochDay = today + BackupReminder.SNOOZE_DAYS
        todayMillis.value = now
    }

    /** ส่งออกไฟล์สำรองจากการ์ดเตือนบนหน้า Home */
    fun exportBackupTo(uri: Uri) {
        if (backupExporting) return
        backupExporting = true
        viewModelScope.launch {
            val resultMessage = try {
                val data = BackupFiles.exportToUri(getApplication(), uri)
                "ส่งออกข้อมูลแล้ว (${data.sessions.size} รอบ · ${data.setLogs.size} เซ็ต)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "ส่งออกไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            } finally {
                backupExporting = false
            }
            backupMessageFlow.value = resultMessage
        }
    }

    /** ปิดการ์ดสรุปรายเดือนบนหน้า Home */
    fun dismissMonthlySummary(month: YearMonth) {
        prefs.monthlySummarySeenMonth = month.toString()
    }

    fun clearBackupMessage() {
        backupMessageFlow.value = null
    }

    /** ปุ่มเริ่มซ้อม: ซ้อมต่อรอบที่ค้างอยู่ หรือสร้างรอบใหม่จากตารางถัดไป (กันกดซ้ำ) */
    fun startOrResume(onReady: (sessionId: Long) -> Unit) {
        if (starting) return
        starting = true
        viewModelScope.launch {
            try {
                var isNew = false
                val sessionId = WorkoutStarter.resumeOrStart(getApplication()) {
                    isNew = true
                    uiState.value.routine
                } ?: return@launch
                // ตารางที่เปลี่ยนชั่วคราวใช้ได้ครั้งเดียว
                if (isNew) overrideRoutineId.value = null
                onReady(sessionId)
            } finally {
                starting = false
            }
        }
    }
}
