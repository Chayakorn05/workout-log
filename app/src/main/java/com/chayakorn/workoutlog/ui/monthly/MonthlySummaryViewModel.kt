package com.chayakorn.workoutlog.ui.monthly

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.ExerciseGoal
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.domain.MonthlySummaries
import com.chayakorn.workoutlog.domain.MonthlySummary
import com.chayakorn.workoutlog.domain.MonthlySummaryText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class MonthlySummaryUiState(
    val isLoading: Boolean = true,
    val selectedMonth: YearMonth = YearMonth.now(),
    val availableMonths: List<YearMonth> = emptyList(),
    val summary: MonthlySummary? = null,
) {
    val canGoPrevious: Boolean
        get() = availableMonths.firstOrNull()?.let { selectedMonth.isAfter(it) } == true

    val canGoNext: Boolean
        get() = availableMonths.lastOrNull()?.let { selectedMonth.isBefore(it) } == true
}

/** จัดการข้อมูลหน้าสรุปรายเดือนและจำเดือนที่เลือกใน SavedStateHandle */
class MonthlySummaryViewModel(
    app: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(app) {

    private data class RawDataBundle(
        val workingSets: List<WorkingSetRecordRow>,
        val finishedSessions: List<WorkoutSession>,
        val cardioLogs: List<CardioLog>,
        val goals: List<ExerciseGoal>,
        val exerciseNames: Map<Long, String>,
    )

    private val db = AppDatabase.get(app)
    private val prefs = AppPrefs(app)

    /** เวลาปัจจุบัน อัปเดตเมื่อกลับมาที่แอปเพื่อไม่ให้ค้างข้ามเที่ยงคืน */
    private val todayMillis = MutableStateFlow(System.currentTimeMillis())

    private val monthArg: StateFlow<String?> = savedStateHandle.getStateFlow(ARG_MONTH, null)

    private val allExerciseNames = combine(
        db.exerciseDao().observeAll(),
        db.exerciseDao().observeArchived(),
    ) { active, archived ->
        buildMap {
            for (ex in archived) put(ex.id, ex.name)
            for (ex in active) put(ex.id, ex.name)
        }
    }

    private val rawData = combine(
        db.sessionDao().observeAllFinishedWorkingSets(),
        db.sessionDao().observeFinishedSessions(),
        db.cardioDao().observeAll(),
        db.exerciseGoalDao().observeAll(),
        allExerciseNames,
        ::RawDataBundle,
    )

    val uiState: StateFlow<MonthlySummaryUiState> = combine(
        rawData,
        monthArg,
        todayMillis,
    ) { data, requestedMonth, now ->
        val zone = ZoneId.systemDefault()
        val currentMonth = YearMonth.from(Instant.ofEpochMilli(now).atZone(zone))
        val available = MonthlySummaries.availableMonths(
            finishedSessions = data.finishedSessions,
            cardioLogs = data.cardioLogs,
            nowMillis = now,
            zone = zone,
        )
        val selected = MonthlySummaryText.resolveMonth(
            arg = requestedMonth,
            availableMonths = available,
            fallback = currentMonth,
        )
        val summary = MonthlySummaries.build(
            month = selected,
            workingSets = data.workingSets,
            finishedSessions = data.finishedSessions,
            cardioLogs = data.cardioLogs,
            goals = data.goals,
            exerciseNames = data.exerciseNames,
            nowMillis = now,
            zone = zone,
        )
        MonthlySummaryUiState(
            isLoading = false,
            selectedMonth = selected,
            availableMonths = available,
            summary = summary,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthlySummaryUiState())

    init {
        markSeen(savedStateHandle.get<String>(ARG_MONTH))
    }

    /** ผู้ใช้เปิดหรือเลื่อนมาที่เดือนก่อนหน้าเดือนปัจจุบันเอง -> ซ่อนการ์ดบน Home */
    private fun markSeen(month: String?) {
        if (month != null && month == YearMonth.now().minusMonths(1).toString()) {
            prefs.monthlySummarySeenMonth = month
        }
    }

    fun refreshNow() {
        todayMillis.value = System.currentTimeMillis()
    }

    fun goToPreviousMonth() {
        val state = uiState.value
        val first = state.availableMonths.firstOrNull() ?: return
        val prev = state.selectedMonth.minusMonths(1)
        if (!prev.isBefore(first)) {
            savedStateHandle[ARG_MONTH] = prev.toString()
            markSeen(prev.toString())
        }
    }

    fun goToNextMonth() {
        val state = uiState.value
        val last = state.availableMonths.lastOrNull() ?: return
        val next = state.selectedMonth.plusMonths(1)
        if (!next.isAfter(last)) {
            savedStateHandle[ARG_MONTH] = next.toString()
            markSeen(next.toString())
        }
    }

    companion object {
        const val ARG_MONTH = "month"
    }
}
