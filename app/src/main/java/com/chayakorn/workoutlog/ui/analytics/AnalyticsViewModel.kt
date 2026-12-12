package com.chayakorn.workoutlog.ui.analytics

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.AnalyticsSummary
import com.chayakorn.workoutlog.domain.BodyWeightChartPoint
import com.chayakorn.workoutlog.domain.BodyWeightRange
import com.chayakorn.workoutlog.domain.BodyWeightStats
import com.chayakorn.workoutlog.domain.E1rmPoint
import com.chayakorn.workoutlog.domain.ExerciseRecords
import com.chayakorn.workoutlog.domain.MuscleVolume
import com.chayakorn.workoutlog.domain.TimeRange
import com.chayakorn.workoutlog.domain.WeekVolume
import com.chayakorn.workoutlog.domain.Weeks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class AnalyticsUiState(
    val isLoading: Boolean = true,
    val summary: AnalyticsSummary = AnalyticsSummary(),
    val exercises: List<Exercise> = emptyList(),
    val selectedExerciseId: Long? = null,
    val trend: List<E1rmPoint> = emptyList(),
    val records: ExerciseRecords = ExerciseRecords(),
    val weeklyVolumes: List<WeekVolume> = emptyList(),
    val week: TimeRange? = null,
    val weekOffset: Int = 0,
    val volumes: List<MuscleVolume> = emptyList(),
    val bodyWeights: List<BodyWeightLog> = emptyList(),
    val goalWeightKg: Double? = null,
    val bodyWeightRange: BodyWeightRange = BodyWeightRange.DAYS_90,
    val bodyWeightChartPoints: List<BodyWeightChartPoint> = emptyList(),
    val bodyWeightWeeklyChangeKg: Double? = null,
    val bodyWeightLatestAvgKg: Double? = null,
    val bodyWeightTodayEpochDay: Long = LocalDate.now().toEpochDay(),
) {
    val selectedExercise: Exercise? get() = exercises.firstOrNull { it.id == selectedExerciseId }
}

private const val WEEKLY_VOLUME_WEEKS = 12

/** แท็บ Analytics (requirement ข้อ 3.6) */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val sessionDao = db.sessionDao()
    private val routineDao = db.routineDao()
    private val bodyWeightDao = db.bodyWeightDao()
    private val prefs = AppPrefs(app)

    private data class BodyWeightBundle(
        val logs: List<BodyWeightLog>,
        val goalWeightKg: Double?,
        val range: BodyWeightRange,
        val chartPoints: List<BodyWeightChartPoint>,
        val weeklyChangeKg: Double?,
        val latestAvgKg: Double?,
        val todayEpochDay: Long,
    )

    private val selectedId = MutableStateFlow<Long?>(null)
    private val baseWeek = MutableStateFlow(Weeks.weekOf(System.currentTimeMillis()))
    /** 0 = สัปดาห์นี้, -1 = สัปดาห์ที่แล้ว ... */
    private val weekOffset = MutableStateFlow(0)
    private val bodyWeightRange = MutableStateFlow(BodyWeightRange.DAYS_90)
    private val todayEpochDay = MutableStateFlow(LocalDate.now().toEpochDay())

    private val exercises = sessionDao.observeExercisesWithHistory()

    /** ท่าที่เลือก: ถ้ายังไม่ได้เลือกหรือท่านั้นหายไป ใช้ท่าแรกที่มีประวัติ */
    private val effectiveSelection = combine(exercises, selectedId) { list, id ->
        id?.takeIf { sel -> list.any { it.id == sel } } ?: list.firstOrNull()?.id
    }

    /** ข้อมูลของท่าที่เลือก: กราฟ e1RM + สถิติส่วนตัว ใช้ flow เดิมร่วมกันเพื่อไม่ query ซ้ำ */
    private val exerciseStats = effectiveSelection.flatMapLatest { id ->
        if (id == null) flowOf(emptyList<E1rmPoint>() to ExerciseRecords())
        else sessionDao.observeWorkingSetsWithTime(id).map { rows ->
            Analytics.e1rmTrend(rows) to ExerciseRecords.from(rows)
        }
    }

    /** Volume รายสัปดาห์ 12 สัปดาห์ล่าสุด (รวมสัปดาห์นี้) */
    private val weeklyVolumes = baseWeek.flatMapLatest { current ->
        val zone = ZoneId.systemDefault()
        val from = Instant.ofEpochMilli(current.startMillis).atZone(zone).toLocalDate()
            .minusWeeks((WEEKLY_VOLUME_WEEKS - 1).toLong())
            .atStartOfDay(zone).toInstant().toEpochMilli()
        sessionDao.observeWorkingSetsInRange(from, current.endMillis)
            .map { rows -> Analytics.weeklyVolume(rows, WEEKLY_VOLUME_WEEKS, current.startMillis, zone) }
    }

    private val weekRange = combine(baseWeek, weekOffset) { base, offset ->
        val millis = Instant.ofEpochMilli(base.startMillis).atZone(ZoneId.systemDefault())
            .plusWeeks(offset.toLong()).toInstant().toEpochMilli()
        Weeks.weekOf(millis)
    }

    /** กลุ่มกล้ามเนื้อในตารางหลัก แสดงเสมอแม้ยังเป็น 0 (เห็นว่ากลุ่มไหนยังไม่ได้เล่น) */
    private val routineGroups = routineDao.observeActiveRoutine().flatMapLatest { routine ->
        if (routine == null) flowOf(emptySet())
        else routineDao.observeRoutineExercises(routine.id).map { items -> items.map { it.exercise.primaryGroup }.toSet() }
    }

    private val volumes = combine(weekRange, routineGroups) { range, groups -> range to groups }
        .flatMapLatest { (range, groups) ->
            sessionDao.observeWorkingSetsInRange(range.startMillis, range.endMillis)
                .map { rows -> Analytics.weeklyEffectiveSets(rows, alwaysShow = groups) }
        }

    private val summary = combine(
        sessionDao.observeAllFinishedWorkingSets(),
        sessionDao.observeFinishedSessions(),
        baseWeek,
    ) { workingSets, sessions, current ->
        AnalyticsSummary.from(
            workingSets = workingSets,
            finishedSessions = sessions,
            nowMillis = current.startMillis,
            weeks = WEEKLY_VOLUME_WEEKS,
            zone = ZoneId.systemDefault(),
        )
    }

    private val bodyWeightBundle = combine(
        bodyWeightDao.observeAll(),
        prefs.observeGoalWeightKg(),
        bodyWeightRange,
        todayEpochDay,
    ) { logs, goalKg, range, today ->
        val sorted = logs.sortedBy { it.epochDay }
        val chartPoints = BodyWeightStats.chartPoints(sorted, today, range.days)
        val latestAvg = BodyWeightStats.movingAverage(sorted, windowDays = 7).lastOrNull()?.averageKg
        val weeklyChange = BodyWeightStats.weeklyChange(sorted, today)
        BodyWeightBundle(
            logs = sorted,
            goalWeightKg = goalKg,
            range = range,
            chartPoints = chartPoints,
            weeklyChangeKg = weeklyChange,
            latestAvgKg = latestAvg,
            todayEpochDay = today,
        )
    }

    val uiState: StateFlow<AnalyticsUiState> = combine(
        combine(exercises, effectiveSelection, exerciseStats) { list, sel, stats -> Triple(list, sel, stats) },
        weeklyVolumes,
        combine(weekRange, weekOffset, volumes) { range, offset, v -> Triple(range, offset, v) },
        summary,
        bodyWeightBundle,
    ) { (list, sel, stats), weekly, (range, offset, v), sum, bw ->
        AnalyticsUiState(
            isLoading = false,
            summary = sum,
            exercises = list, selectedExerciseId = sel,
            trend = stats.first, records = stats.second,
            weeklyVolumes = weekly,
            week = range, weekOffset = offset, volumes = v,
            bodyWeights = bw.logs,
            goalWeightKg = bw.goalWeightKg,
            bodyWeightRange = bw.range,
            bodyWeightChartPoints = bw.chartPoints,
            bodyWeightWeeklyChangeKg = bw.weeklyChangeKg,
            bodyWeightLatestAvgKg = bw.latestAvgKg,
            bodyWeightTodayEpochDay = bw.todayEpochDay,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    fun selectExercise(id: Long) {
        selectedId.value = id
    }

    fun refreshWeek() {
        baseWeek.value = Weeks.weekOf(System.currentTimeMillis())
        todayEpochDay.value = LocalDate.now().toEpochDay()
    }

    /** เลื่อนสัปดาห์ (ไม่เลยสัปดาห์ปัจจุบัน) */
    fun shiftWeek(delta: Int) {
        weekOffset.value = (weekOffset.value + delta).coerceAtMost(0)
    }

    fun selectBodyWeightRange(range: BodyWeightRange) {
        bodyWeightRange.value = range
    }

    fun saveBodyWeight(epochDay: Long, weightKg: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            bodyWeightDao.upsert(
                BodyWeightLog(
                    epochDay = epochDay,
                    weightKg = weightKg,
                    loggedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    fun deleteBodyWeight(epochDay: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            bodyWeightDao.deleteByDay(epochDay)
        }
    }

    fun setGoalWeight(goalKg: Double?) {
        prefs.goalWeightKg = goalKg
    }
}
