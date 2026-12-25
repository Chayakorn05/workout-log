package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.CardioIntensity
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.data.ExerciseGoal
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class MonthlySummaryTest {

    private val bangkok: ZoneId = ZoneId.of("Asia/Bangkok")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 18, minute: Int = 0): Long =
        LocalDate.of(year, month, day).atTime(hour, minute).atZone(bangkok).toInstant().toEpochMilli()

    private fun session(id: Long, startedAt: Long, finished: Boolean = true, isDeload: Boolean = false) =
        WorkoutSession(
            id = id,
            routineId = 1L,
            startedAt = startedAt,
            endedAt = if (finished) startedAt + 3_600_000L else null,
            isDeload = isDeload,
        )

    private fun row(
        exerciseId: Long,
        sessionId: Long,
        sessionStartedAt: Long,
        weightKg: Double,
        reps: Int,
        setOrder: Int = 1,
        isWarmup: Boolean = false,
        sessionIsDeload: Boolean = false,
        exerciseName: String = "Ex $exerciseId",
    ) = WorkingSetRecordRow(
        set = SetLog(
            id = sessionId * 100 + setOrder,
            sessionId = sessionId,
            exerciseId = exerciseId,
            setOrder = setOrder,
            isWarmup = isWarmup,
            weightKg = weightKg,
            reps = reps,
            loggedAt = sessionStartedAt + setOrder * 1_000L,
        ),
        exerciseName = exerciseName,
        sessionStartedAt = sessionStartedAt,
        sessionIsDeload = sessionIsDeload,
    )

    private fun cardio(id: Long, startedAt: Long, durationSeconds: Int) = CardioLog(
        id = id,
        type = CardioType.WALK,
        startedAt = startedAt,
        durationSeconds = durationSeconds,
        intensity = CardioIntensity.LIGHT,
        loggedAt = startedAt + durationSeconds * 1_000L,
    )

    @Test
    fun `current month compares same day range against previous month`() {
        // วันนี้ 10 พ.ค. 2024 → เทียบ พ.ค. 1..10 กับ เม.ย. 1..10 (ไม่นับ เม.ย. 15)
        val now = millis(2024, 5, 10, 18, 0)
        val sessions = listOf(
            session(1, millis(2024, 4, 5)),
            session(2, millis(2024, 4, 15)), // เกินช่วงเทียบ
            session(3, millis(2024, 5, 3)),
            session(4, millis(2024, 5, 10)),
        )
        val rows = listOf(
            row(1, 1, millis(2024, 4, 5), 100.0, 10),  // 1000
            row(1, 2, millis(2024, 4, 15), 120.0, 10), // ไม่นับในช่วงเทียบ แต่ยังเป็นฐานของ PR
            row(1, 3, millis(2024, 5, 3), 150.0, 10),  // 1500
        )
        val cardioLogs = listOf(
            cardio(1, millis(2024, 4, 6), 1800),  // 30 นาที
            cardio(2, millis(2024, 4, 20), 3600), // ไม่นับ
            cardio(3, millis(2024, 5, 4), 2700),  // 45 นาที
        )
        val summary = MonthlySummaries.build(
            month = YearMonth.of(2024, 5),
            workingSets = rows,
            finishedSessions = sessions,
            cardioLogs = cardioLogs,
            goals = emptyList(),
            exerciseNames = mapOf(1L to "Squat"),
            nowMillis = now,
            zone = bangkok,
        )
        assertTrue(summary.isCurrentMonth)
        assertEquals(10, summary.comparedThroughDay)
        assertEquals(YearMonth.of(2024, 4), summary.previousMonth)
        assertEquals(MonthTotals(2, 1500.0, 1, 45), summary.current)
        assertEquals(MonthTotals(1, 1000.0, 0, 30), summary.previous)
        assertEquals(50, summary.volumeChangePercent)
    }

    @Test
    fun `march 31 clamps previous february comparison to 28 days in non-leap year`() {
        val now = millis(2025, 3, 31, 12, 0)
        val sessions = listOf(
            session(1, millis(2025, 2, 28, 20, 0)),
            session(2, millis(2025, 3, 31, 10, 0)),
        )
        val summary = MonthlySummaries.build(
            month = YearMonth.of(2025, 3),
            workingSets = emptyList(),
            finishedSessions = sessions,
            cardioLogs = emptyList(),
            goals = emptyList(),
            exerciseNames = emptyMap(),
            nowMillis = now,
            zone = bangkok,
        )
        assertTrue(summary.isCurrentMonth)
        assertEquals(28, summary.comparedThroughDay)
        assertEquals(1, summary.previous!!.sessions)
        assertEquals(1, summary.current.sessions)
    }

    @Test
    fun `finished month compares full month with null comparedThroughDay across year boundary`() {
        val now = millis(2025, 2, 10, 12, 0)
        val sessions = listOf(
            session(1, millis(2024, 12, 31, 22, 0)),
            session(2, millis(2025, 1, 1, 8, 0)),
            session(3, millis(2025, 1, 31, 22, 0)),
        )
        val rows = listOf(
            row(1, 1, millis(2024, 12, 31, 22, 0), 100.0, 10),
            row(1, 2, millis(2025, 1, 1, 8, 0), 100.0, 8),
        )
        val summary = MonthlySummaries.build(
            month = YearMonth.of(2025, 1),
            workingSets = rows,
            finishedSessions = sessions,
            cardioLogs = emptyList(),
            goals = emptyList(),
            exerciseNames = mapOf(1L to "Bench"),
            nowMillis = now,
            zone = bangkok,
        )
        assertFalse(summary.isCurrentMonth)
        assertNull(summary.comparedThroughDay)
        assertEquals(YearMonth.of(2024, 12), summary.previousMonth)
        assertEquals(2, summary.current.sessions)
        assertEquals(1, summary.previous!!.sessions)
        assertEquals(-20, summary.volumeChangePercent)
    }

    @Test
    fun `previous is null for brand new user and zero when older history exists`() {
        val now = millis(2025, 5, 10, 12, 0)
        val newUser = MonthlySummaries.build(
            month = YearMonth.of(2025, 5),
            workingSets = emptyList(),
            finishedSessions = listOf(session(1, millis(2025, 5, 5))),
            cardioLogs = emptyList(),
            goals = emptyList(),
            exerciseNames = emptyMap(),
            nowMillis = now,
            zone = bangkok,
        )
        assertNull(newUser.previous)
        assertNull(newUser.volumeChangePercent)

        val returningUser = MonthlySummaries.build(
            month = YearMonth.of(2025, 5),
            workingSets = listOf(row(1, 2, millis(2025, 5, 5), 100.0, 5)),
            finishedSessions = listOf(
                session(1, millis(2025, 1, 5)), // มีข้อมูลเก่าก่อน เม.ย.
                session(2, millis(2025, 5, 5)),
            ),
            cardioLogs = emptyList(),
            goals = emptyList(),
            exerciseNames = emptyMap(),
            nowMillis = now,
            zone = bangkok,
        )
        assertEquals(MonthTotals(0, 0.0, 0, 0), returningUser.previous)
        assertNull(returningUser.volumeChangePercent)
    }

    @Test
    fun `warmup excluded from everything and deload included only in volume`() {
        val now = millis(2025, 5, 20, 12, 0)
        val rows = listOf(
            row(1, 1, millis(2025, 4, 10), 100.0, 10, isWarmup = true),
            row(1, 1, millis(2025, 4, 10), 60.0, 10),
            row(1, 2, millis(2025, 5, 5), 80.0, 10, sessionIsDeload = true), // นับ volume ไม่นับ PR / improvement / goal
        )
        val goals = listOf(ExerciseGoal(exerciseId = 1L, weightKg = 75.0, reps = 8))
        val summary = MonthlySummaries.build(
            month = YearMonth.of(2025, 5),
            workingSets = rows,
            finishedSessions = listOf(session(1, millis(2025, 4, 10)), session(2, millis(2025, 5, 5), isDeload = true)),
            cardioLogs = emptyList(),
            goals = goals,
            exerciseNames = mapOf(1L to "Squat"),
            nowMillis = now,
            zone = bangkok,
        )
        assertEquals(800.0, summary.current.volumeKg, 1e-9)
        assertEquals(0, summary.current.prCount)
        assertTrue(summary.improvements.isEmpty())
        assertTrue(summary.goalsReached.isEmpty())
    }

    @Test
    fun `homeCardMonth shows only on days 1 through 7 when previous month has activity and unseen`() {
        val prevSessions = listOf(session(1, millis(2025, 4, 15)))
        val expected = YearMonth.of(2025, 4)

        assertEquals(expected, MonthlySummaries.homeCardMonth(millis(2025, 5, 1), null, prevSessions, emptyList(), bangkok))
        assertEquals(expected, MonthlySummaries.homeCardMonth(millis(2025, 5, 7), null, prevSessions, emptyList(), bangkok))
        assertNull(MonthlySummaries.homeCardMonth(millis(2025, 5, 8), null, prevSessions, emptyList(), bangkok))
        assertNull(MonthlySummaries.homeCardMonth(millis(2025, 5, 3), "2025-04", prevSessions, emptyList(), bangkok))
        assertNull(MonthlySummaries.homeCardMonth(millis(2025, 5, 3), null, emptyList(), emptyList(), bangkok))
    }

    @Test
    fun `availableMonths spans from earliest activity to current month without gaps`() {
        val now = millis(2025, 4, 10)
        assertEquals(
            listOf(YearMonth.of(2025, 4)),
            MonthlySummaries.availableMonths(emptyList(), emptyList(), now, bangkok),
        )
        val months = MonthlySummaries.availableMonths(
            finishedSessions = listOf(session(1, millis(2025, 1, 20))),
            cardioLogs = listOf(cardio(1, millis(2024, 12, 31), 600)),
            nowMillis = now,
            zone = bangkok,
        )
        assertEquals(
            listOf(
                YearMonth.of(2024, 12),
                YearMonth.of(2025, 1),
                YearMonth.of(2025, 2),
                YearMonth.of(2025, 3),
                YearMonth.of(2025, 4),
            ),
            months,
        )
    }

    @Test
    fun `improvements take top 3 sorted by percentage gain and goalsReached picks goals met in month`() {
        val now = millis(2025, 5, 25)
        val rows = listOf(
            // ท่า 1: 100 -> 110 (+10%)
            row(1, 1, millis(2025, 4, 1), 100.0, 1),
            row(1, 2, millis(2025, 5, 2), 110.0, 1),
            // ท่า 2: 100 -> 130 (+30%)
            row(2, 1, millis(2025, 4, 1), 100.0, 1),
            row(2, 2, millis(2025, 5, 2), 130.0, 1),
            // ท่า 3: 100 -> 120 (+20%)
            row(3, 1, millis(2025, 4, 1), 100.0, 1),
            row(3, 2, millis(2025, 5, 2), 120.0, 1),
            // ท่า 4: 100 -> 105 (+5%) -> ไม่ติด top 3
            row(4, 1, millis(2025, 4, 1), 100.0, 1),
            row(4, 2, millis(2025, 5, 2), 105.0, 1),
        )
        val goals = listOf(
            ExerciseGoal(exerciseId = 1L, weightKg = 100.0, reps = 1), // ถึงตั้งแต่ เม.ย.
            ExerciseGoal(exerciseId = 2L, weightKg = 125.0, reps = 1), // ถึงครั้งแรก พ.ค.
        )
        val summary = MonthlySummaries.build(
            month = YearMonth.of(2025, 5),
            workingSets = rows,
            finishedSessions = emptyList(),
            cardioLogs = emptyList(),
            goals = goals,
            exerciseNames = mapOf(1L to "A", 2L to "B", 3L to "C", 4L to "D"),
            nowMillis = now,
            zone = bangkok,
        )
        assertEquals(listOf(2L, 3L, 1L), summary.improvements.map { it.exerciseId })
        assertEquals(listOf(2L), summary.goalsReached.map { it.exerciseId })
    }

    @Test
    fun `improvement that rounds to the same e1RM is not listed`() {
        val summary = MonthlySummaries.build(
            month = YearMonth.of(2024, 5),
            workingSets = listOf(
                row(1, 1, millis(2024, 4, 5), 52.5, 9),  // 68.25
                row(1, 2, millis(2024, 5, 3), 50.0, 11), // 68.33
            ),
            finishedSessions = listOf(session(1, millis(2024, 4, 5)), session(2, millis(2024, 5, 3))),
            cardioLogs = emptyList(),
            goals = emptyList(),
            exerciseNames = emptyMap(),
            nowMillis = millis(2024, 5, 10),
            zone = bangkok,
        )
        assertTrue(summary.improvements.isEmpty())
    }
}
