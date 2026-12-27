package com.chayakorn.workoutlog.ui.analytics

import com.chayakorn.workoutlog.data.SetWithSessionTime
import kotlinx.coroutines.flow.distinctUntilChanged
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.BodyMeasurement
import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.ExerciseGoal
import com.chayakorn.workoutlog.data.MeasurementType
import com.chayakorn.workoutlog.data.SessionSpan
import com.chayakorn.workoutlog.domain.Analytics
import com.chayakorn.workoutlog.domain.AnalyticsRange
import com.chayakorn.workoutlog.domain.AnalyticsSummary
import com.chayakorn.workoutlog.domain.BodyWeightChartPoint
import com.chayakorn.workoutlog.domain.BodyWeightRange
import com.chayakorn.workoutlog.domain.BodyWeightStats
import com.chayakorn.workoutlog.domain.CardioStats
import com.chayakorn.workoutlog.domain.CardioWeek
import com.chayakorn.workoutlog.domain.DayEnergy
import com.chayakorn.workoutlog.domain.Energy
import com.chayakorn.workoutlog.domain.ExerciseGoalProgress
import com.chayakorn.workoutlog.domain.ExerciseGoals
import com.chayakorn.workoutlog.domain.ExerciseMetric
import com.chayakorn.workoutlog.domain.ExerciseRecords
import com.chayakorn.workoutlog.domain.MonthVolume
import com.chayakorn.workoutlog.domain.MuscleVolume
import com.chayakorn.workoutlog.domain.PacePoint
import com.chayakorn.workoutlog.domain.Sex
import com.chayakorn.workoutlog.domain.TimeRange
import com.chayakorn.workoutlog.domain.TrendPoint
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** พลังงานสุทธิรวมของ 1 สัปดาห์ (เริ่มวันจันทร์ 00:00) */
data class WeekEnergy(
    val weekStartMillis: Long,
    val strengthKcal: Double,
    val cardioKcal: Double,
) {
    val totalKcal: Double get() = strengthKcal + cardioKcal
}

data class AnalyticsUiState(
    val isLoading: Boolean = true,
    val range: AnalyticsRange = AnalyticsRange.MONTHS_3,
    val summary: AnalyticsSummary = AnalyticsSummary(),
    val exercises: List<Exercise> = emptyList(),
    val selectedExerciseId: Long? = null,
    val trends: Map<ExerciseMetric, List<TrendPoint>> = emptyMap(),
    val records: ExerciseRecords = ExerciseRecords(),
    val selectedExerciseGoalProgress: ExerciseGoalProgress? = null,
    val weeklyVolumes: List<WeekVolume> = emptyList(),
    val monthlyVolumes: List<MonthVolume> = emptyList(),
    val isMonthlyVolume: Boolean = false,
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
    val measurements: List<BodyMeasurement> = emptyList(),
    val energyDays: List<DayEnergy> = emptyList(),
    val energyWeekStartMillis: Long? = null,
    val energyWeekOffset: Int = 0,
    val energyWeekly: List<WeekEnergy> = emptyList(),
    val cardioWeeks: List<CardioWeek> = emptyList(),
    val cardioGoalMinutes: Int = AppPrefs.DEFAULT_WEEKLY_CARDIO_GOAL_MINUTES,
    val bmrKcal: Int? = null,
    val paceTrends: Map<CardioType, List<PacePoint>> = emptyMap(),
) {
    val selectedExercise: Exercise? get() = exercises.firstOrNull { it.id == selectedExerciseId }
}

private const val ENERGY_WEEKS = 12

/** แท็บ Analytics (requirement ข้อ 3.6) */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val sessionDao = db.sessionDao()
    private val routineDao = db.routineDao()
    private val bodyWeightDao = db.bodyWeightDao()
    private val cardioDao = db.cardioDao()
    private val exerciseGoalDao = db.exerciseGoalDao()
    private val measurementDao = db.bodyMeasurementDao()
    private val prefs = AppPrefs(app)

    /** แถวและเป้าของท่าเดียวกันเสมอ กันค่าของท่าเดิมค้างตอนสลับท่า */
    private data class SelectedExerciseData(
        val exerciseId: Long?,
        val rows: List<SetWithSessionTime>,
        val goal: ExerciseGoal?,
    )

    private data class ExerciseStatsBundle(
        val exerciseId: Long?,
        val trends: Map<ExerciseMetric, List<TrendPoint>>,
        val records: ExerciseRecords,
        val goalProgress: ExerciseGoalProgress?,
    )

    private data class VolumeBundle(
        val weekly: List<WeekVolume>,
        val monthly: List<MonthVolume>,
        val isMonthly: Boolean,
    )

    private data class BodyWeightBundle(
        val logs: List<BodyWeightLog>,
        val goalWeightKg: Double?,
        val range: BodyWeightRange,
        val chartPoints: List<BodyWeightChartPoint>,
        val weeklyChangeKg: Double?,
        val latestAvgKg: Double?,
        val todayEpochDay: Long,
        val measurements: List<BodyMeasurement>,
    )

    private data class EnergyRawData(
        val spans: List<SessionSpan>,
        val cardios: List<CardioLog>,
        val weights: List<BodyWeightLog>,
    )

    private data class EnergyPrefsData(
        val heightCm: Int?,
        val birthYear: Int?,
        val sex: Sex?,
        val cardioGoalMinutes: Int,
    )

    private data class EnergyTimingData(
        val currentWeek: TimeRange,
        val selectedWeek: TimeRange,
        val offset: Int,
        val todayEpochDay: Long,
    )

    private data class EnergyBundle(
        val days: List<DayEnergy>,
        val weekStartMillis: Long,
        val weekOffset: Int,
        val weekly: List<WeekEnergy>,
        val cardioWeeks: List<CardioWeek>,
        val cardioGoalMinutes: Int,
        val bmrKcal: Int?,
        val paceTrends: Map<CardioType, List<PacePoint>>,
    )

    private val range = MutableStateFlow(AnalyticsRange.MONTHS_3)
    private val selectedId = MutableStateFlow<Long?>(null)
    private val baseWeek = MutableStateFlow(Weeks.weekOf(System.currentTimeMillis()))
    /** 0 = สัปดาห์นี้, -1 = สัปดาห์ที่แล้ว ... */
    private val weekOffset = MutableStateFlow(0)
    private val energyWeekOffset = MutableStateFlow(0)
    private val bodyWeightRange = MutableStateFlow(BodyWeightRange.DAYS_90)
    private val todayEpochDay = MutableStateFlow(LocalDate.now().toEpochDay())

    private val exercises = sessionDao.observeExercisesWithHistory()

    /** ท่าที่เลือก: ถ้ายังไม่ได้เลือกหรือท่านั้นหายไป ใช้ท่าแรกที่มีประวัติ */
    private val effectiveSelection = combine(exercises, selectedId) { list, id ->
        id?.takeIf { sel -> list.any { it.id == sel } } ?: list.firstOrNull()?.id
    }

    private val selectedExerciseData = effectiveSelection.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) {
            flowOf(SelectedExerciseData(null, emptyList(), null))
        } else {
            combine(sessionDao.observeWorkingSetsWithTime(id), exerciseGoalDao.observe(id)) { rows, goal ->
                SelectedExerciseData(id, rows, goal)
            }
        }
    }

    /** ข้อมูลของท่าที่เลือก: กราฟ 3 ตัวชี้วัด (ตามช่วงเวลา) + สถิติส่วนตัวและเป้าน้ำหนัก (ทุกช่วงเวลา) */
    private val exerciseStats = combine(selectedExerciseData, range, baseWeek) { (exerciseId, rows, goal), selectedRange, current ->
        val zone = ZoneId.systemDefault()
        val rangeStart = selectedRange.startMillis(current.startMillis, zone)
        val filtered = if (rangeStart == null) {
            rows
        } else {
            rows.filter { it.sessionStartedAt >= rangeStart && it.sessionStartedAt < current.endMillis }
        }
        ExerciseStatsBundle(
            exerciseId = exerciseId,
            trends = Analytics.exerciseTrends(filtered),
            records = ExerciseRecords.from(rows),
            goalProgress = goal?.let { ExerciseGoals.progress(it, rows) },
        )
    }

    /** Volume ตามช่วงเวลา: 3/6 เดือนเป็นรายสัปดาห์, ทั้งหมดไม่เกิน 26 สัปดาห์เป็นรายสัปดาห์ เกินกว่านั้นรวมเป็นรายเดือน */
    private val volumeBundle = combine(baseWeek, range, todayEpochDay, ::Triple).flatMapLatest { (current, selectedRange, today) ->
        val zone = ZoneId.systemDefault()
        val from = selectedRange.startMillis(current.startMillis, zone) ?: 0L
        sessionDao.observeWorkingSetsInRange(from, current.endMillis).map { rows ->
            val weeks = selectedRange.weeks
            if (weeks != null) {
                VolumeBundle(
                    weekly = Analytics.weeklyVolume(rows, weeks, current.startMillis, zone),
                    monthly = emptyList(),
                    isMonthly = false,
                )
            } else {
                val working = rows.filter { !it.set.isWarmup }
                if (working.isEmpty()) {
                    VolumeBundle(emptyList(), emptyList(), isMonthly = false)
                } else {
                    val firstStartedAt = working.minOf { it.sessionStartedAt }
                    val firstMonday = Instant.ofEpochMilli(Weeks.weekOf(firstStartedAt, zone).startMillis)
                        .atZone(zone)
                        .toLocalDate()
                    val currentMonday = Instant.ofEpochMilli(current.startMillis)
                        .atZone(zone)
                        .toLocalDate()
                    val spanWeeks = (ChronoUnit.WEEKS.between(firstMonday, currentMonday) + 1L)
                        .coerceAtLeast(1L)
                        .toInt()
                    if (spanWeeks <= Analytics.ALL_VOLUME_MAX_WEEKS) {
                        VolumeBundle(
                            weekly = Analytics.weeklyVolume(rows, spanWeeks, current.startMillis, zone),
                            monthly = emptyList(),
                            isMonthly = false,
                        )
                    } else {
                        // ใช้วันนี้ ไม่ใช่วันสุดท้ายของสัปดาห์ เพราะสัปดาห์ที่คร่อมเดือนจะทำให้ได้เดือนหน้าที่ยังไม่มาถึง
                        val todayMillis = LocalDate.ofEpochDay(today).atStartOfDay(zone).toInstant().toEpochMilli()
                        VolumeBundle(
                            weekly = emptyList(),
                            monthly = Analytics.monthlyVolume(rows, todayMillis, zone),
                            isMonthly = true,
                        )
                    }
                }
            }
        }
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
        range,
    ) { workingSets, sessions, current, selectedRange ->
        AnalyticsSummary.from(
            workingSets = workingSets,
            finishedSessions = sessions,
            nowMillis = current.startMillis,
            weeks = selectedRange.weeks,
            zone = ZoneId.systemDefault(),
        )
    }

    private val bodyWeightLogs = bodyWeightDao.observeAll()
    private val measurements = measurementDao.observeAll()

    private val bodyWeightBundle = combine(
        bodyWeightLogs,
        prefs.observeGoalWeightKg(),
        bodyWeightRange,
        todayEpochDay,
        measurements,
    ) { logs, goalKg, range, today, measurementList ->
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
            measurements = measurementList,
        )
    }

    private val energyWeekRange = combine(baseWeek, energyWeekOffset) { base, offset ->
        val millis = Instant.ofEpochMilli(base.startMillis).atZone(ZoneId.systemDefault())
            .plusWeeks(offset.toLong()).toInstant().toEpochMilli()
        Weeks.weekOf(millis)
    }

    private val energyRawData = combine(
        sessionDao.observeSessionSpans(),
        cardioDao.observeAll(),
        bodyWeightLogs,
        ::EnergyRawData,
    )

    private val energyPrefsData = combine(
        prefs.observeHeightCm(),
        prefs.observeBirthYear(),
        prefs.observeSex(),
        prefs.observeWeeklyCardioGoalMinutes(),
        ::EnergyPrefsData,
    )

    private val energyTimingData = combine(
        baseWeek,
        energyWeekRange,
        energyWeekOffset,
        todayEpochDay,
        ::EnergyTimingData,
    )

    private val energyBundle = combine(
        energyRawData,
        energyPrefsData,
        energyTimingData,
    ) { raw, ep, timing ->
        val zone = ZoneId.systemDefault()
        val selectedMonday = Instant.ofEpochMilli(timing.selectedWeek.startMillis).atZone(zone).toLocalDate()
        val selectedSunday = selectedMonday.plusDays(6)
        val energyDays = Energy.daily(
            spans = raw.spans,
            cardio = raw.cardios,
            bodyWeights = raw.weights,
            fromEpochDay = selectedMonday.toEpochDay(),
            toEpochDay = selectedSunday.toEpochDay(),
            zone = zone,
        )

        val currentMonday = Instant.ofEpochMilli(timing.currentWeek.startMillis).atZone(zone).toLocalDate()
        val firstMonday = currentMonday.minusWeeks((ENERGY_WEEKS - 1).toLong())
        val lastSunday = currentMonday.plusDays(6)
        val rangeDays = Energy.daily(
            spans = raw.spans,
            cardio = raw.cardios,
            bodyWeights = raw.weights,
            fromEpochDay = firstMonday.toEpochDay(),
            toEpochDay = lastSunday.toEpochDay(),
            zone = zone,
        )
        val energyWeekly = rangeDays.chunked(7).mapIndexed { index, weekDays ->
            val weekStartMillis = firstMonday.plusWeeks(index.toLong())
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
            WeekEnergy(
                weekStartMillis = weekStartMillis,
                strengthKcal = weekDays.sumOf { it.strengthKcal },
                cardioKcal = weekDays.sumOf { it.cardioKcal },
            )
        }

        val cardioWeeks = CardioStats.weeklyMinutes(
            logs = raw.cardios,
            weeks = ENERGY_WEEKS,
            nowMillis = timing.currentWeek.startMillis,
            zone = zone,
        )

        val latestWeightKg = raw.weights.maxByOrNull { it.epochDay }?.weightKg
        val currentYear = LocalDate.ofEpochDay(timing.todayEpochDay).year
        val bmrKcal = Energy.bmr(
            weightKg = latestWeightKg,
            heightCm = ep.heightCm,
            birthYear = ep.birthYear,
            sex = ep.sex,
            currentYear = currentYear,
        )?.roundToInt()

        val paceTrends = CardioStats.paceTrend(raw.cardios)

        EnergyBundle(
            days = energyDays,
            weekStartMillis = timing.selectedWeek.startMillis,
            weekOffset = timing.offset,
            weekly = energyWeekly,
            cardioWeeks = cardioWeeks,
            cardioGoalMinutes = ep.cardioGoalMinutes,
            bmrKcal = bmrKcal,
            paceTrends = paceTrends,
        )
    }

    val uiState: StateFlow<AnalyticsUiState> = combine(
        combine(exercises, exerciseStats, ::Pair),
        combine(range, summary, volumeBundle) { selectedRange, sum, vol -> Triple(selectedRange, sum, vol) },
        combine(weekRange, weekOffset, volumes) { range, offset, v -> Triple(range, offset, v) },
        bodyWeightBundle,
        energyBundle,
    ) { (list, stats), (selectedRange, sum, vol), (week, offset, v), bw, energy ->
        AnalyticsUiState(
            isLoading = false,
            range = selectedRange,
            summary = sum,
            exercises = list, selectedExerciseId = stats.exerciseId,
            trends = stats.trends, records = stats.records,
            selectedExerciseGoalProgress = stats.goalProgress,
            weeklyVolumes = vol.weekly,
            monthlyVolumes = vol.monthly,
            isMonthlyVolume = vol.isMonthly,
            week = week, weekOffset = offset, volumes = v,
            bodyWeights = bw.logs,
            goalWeightKg = bw.goalWeightKg,
            bodyWeightRange = bw.range,
            bodyWeightChartPoints = bw.chartPoints,
            bodyWeightWeeklyChangeKg = bw.weeklyChangeKg,
            bodyWeightLatestAvgKg = bw.latestAvgKg,
            bodyWeightTodayEpochDay = bw.todayEpochDay,
            measurements = bw.measurements,
            energyDays = energy.days,
            energyWeekStartMillis = energy.weekStartMillis,
            energyWeekOffset = energy.weekOffset,
            energyWeekly = energy.weekly,
            cardioWeeks = energy.cardioWeeks,
            cardioGoalMinutes = energy.cardioGoalMinutes,
            bmrKcal = energy.bmrKcal,
            paceTrends = energy.paceTrends,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    fun selectRange(newRange: AnalyticsRange) {
        range.value = newRange
    }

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

    /** เลื่อนสัปดาห์ของแท็บแคลอรี (ไม่เลยสัปดาห์ปัจจุบัน) */
    fun shiftEnergyWeek(delta: Int) {
        energyWeekOffset.value = (energyWeekOffset.value + delta).coerceAtMost(0)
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

    fun saveExerciseGoal(exerciseId: Long, weightKg: Double, reps: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            exerciseGoalDao.upsert(
                ExerciseGoal(
                    exerciseId = exerciseId,
                    weightKg = weightKg,
                    reps = reps,
                )
            )
        }
    }

    fun deleteExerciseGoal(exerciseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            exerciseGoalDao.delete(exerciseId)
        }
    }

    fun saveMeasurement(type: MeasurementType, epochDay: Long, valueCm: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            measurementDao.upsert(
                BodyMeasurement(
                    type = type,
                    epochDay = epochDay,
                    valueCm = valueCm,
                    loggedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    fun deleteMeasurement(type: MeasurementType, epochDay: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            measurementDao.deleteByDay(type, epochDay)
        }
    }
}
