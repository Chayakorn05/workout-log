package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.MuscleGroup.BACK
import com.chayakorn.workoutlog.data.MuscleGroup.CHEST
import com.chayakorn.workoutlog.data.MuscleGroup.GLUTES
import com.chayakorn.workoutlog.data.MuscleGroup.HAMSTRINGS
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithGroup
import com.chayakorn.workoutlog.data.SetWithSessionTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnalyticsTest {

    private fun set(
        w: Double,
        r: Int,
        rir: Double? = 1.0,
        warm: Boolean = false,
        sessionId: Long = 1,
        order: Int = 1,
    ) = SetLog(
        id = sessionId * 100 + order,
        sessionId = sessionId,
        exerciseId = 1,
        setOrder = order,
        isWarmup = warm,
        weightKg = w,
        reps = r,
        rir = rir,
    )

    @Test fun `exerciseTrend E1RM takes best set per session, sorted, skips sessions without e1RM`() {
        val rows = listOf(
            SetWithSessionTime(set(60.0, 8, sessionId = 2, order = 1), 2_000),
            SetWithSessionTime(set(62.5, 6, sessionId = 2, order = 2), 2_000), // 62.5×1.2 = 75 < 60×1.2667 = 76
            SetWithSessionTime(set(50.0, 10, sessionId = 1, order = 1), 1_000),
            SetWithSessionTime(set(40.0, 15, sessionId = 3, order = 1), 3_000), // > 12 ครั้ง -> ไม่มี e1RM
        )
        val trend = Analytics.exerciseTrend(rows, ExerciseMetric.E1RM)
        assertEquals(listOf(1_000L, 2_000L), trend.map { it.sessionStartedAt })
        assertEquals(60.0 * (1 + 8 / 30.0), trend[1].value, 1e-9)
        assertEquals(60.0, trend[1].set!!.weightKg, 0.0)
        assertEquals(2, trend[1].setCount)
        assertEquals(trend[1].value - trend[0].value, Analytics.trendChange(trend)!!, 1e-9)
        assertNull(Analytics.trendChange(trend.take(1)))
    }

    @Test fun `exerciseTrend WEIGHT and VOLUME support high-rep sets, break ties by reps, and group by sessionId`() {
        val rows = listOf(
            // รอบ 1: มี warm-up + 2 working sets ที่น้ำหนักเท่ากัน (เลือกครั้งมากกว่า)
            SetWithSessionTime(set(100.0, 5, warm = true, sessionId = 1, order = 1), 1_000),
            SetWithSessionTime(set(10.0, 15, sessionId = 1, order = 2), 1_000),
            SetWithSessionTime(set(10.0, 18, sessionId = 1, order = 3), 1_000),
            // รอบ 2: sessionStartedAt เท่ากับรอบ 1 แต่คนละ sessionId -> แยกเป็น 2 จุด
            SetWithSessionTime(set(12.5, 14, sessionId = 2, order = 1), 1_000),
            SetWithSessionTime(set(10.0, 16, sessionId = 2, order = 2), 1_000),
        )

        val weightTrend = Analytics.exerciseTrend(rows, ExerciseMetric.WEIGHT)
        assertEquals(2, weightTrend.size)
        assertEquals(10.0, weightTrend[0].value, 1e-9)
        assertEquals(18, weightTrend[0].set!!.reps)
        assertEquals(2, weightTrend[0].setCount)
        assertEquals(12.5, weightTrend[1].value, 1e-9)
        assertEquals(14, weightTrend[1].set!!.reps)
        assertEquals(2, weightTrend[1].setCount)

        val volumeTrend = Analytics.exerciseTrend(rows, ExerciseMetric.VOLUME)
        assertEquals(2, volumeTrend.size)
        assertNull(volumeTrend[0].set)
        assertEquals(10.0 * 15 + 10.0 * 18, volumeTrend[0].value, 1e-9)
        assertEquals(2, volumeTrend[0].setCount)
        assertNull(volumeTrend[1].set)
        assertEquals(12.5 * 14 + 10.0 * 16, volumeTrend[1].value, 1e-9)
        assertEquals(2, volumeTrend[1].setCount)
    }

    @Test fun `exerciseTrend across all 3 metrics and ExerciseRecords exclude deload sessions`() {
        val rows = listOf(
            SetWithSessionTime(set(60.0, 8, sessionId = 1), 1_000, sessionIsDeload = false),
            SetWithSessionTime(set(90.0, 8, sessionId = 2), 2_000, sessionIsDeload = true),
        )
        ExerciseMetric.entries.forEach { metric ->
            val trend = Analytics.exerciseTrend(rows, metric)
            assertEquals(listOf(1_000L), trend.map { it.sessionStartedAt })
        }
        val records = ExerciseRecords.from(rows)
        assertEquals(60.0, records.maxWeight?.value ?: 0.0, 1e-9)
    }

    @Test fun `effectiveExerciseMetric falls back from E1RM to WEIGHT when no e1RM points exist`() {
        val highRepRows = listOf(SetWithSessionTime(set(10.0, 15, sessionId = 1), 1_000))
        val highRepTrends = Analytics.exerciseTrends(highRepRows)
        assertEquals(ExerciseMetric.WEIGHT, Analytics.effectiveExerciseMetric(null, highRepTrends))
        assertEquals(ExerciseMetric.WEIGHT, Analytics.effectiveExerciseMetric(ExerciseMetric.E1RM, highRepTrends))
        assertEquals(ExerciseMetric.VOLUME, Analytics.effectiveExerciseMetric(ExerciseMetric.VOLUME, highRepTrends))

        val normalRows = listOf(SetWithSessionTime(set(60.0, 8, sessionId = 1), 1_000))
        val normalTrends = Analytics.exerciseTrends(normalRows)
        assertEquals(ExerciseMetric.E1RM, Analytics.effectiveExerciseMetric(null, normalTrends))
        assertEquals(ExerciseMetric.E1RM, Analytics.effectiveExerciseMetric(ExerciseMetric.E1RM, normalTrends))
        assertEquals(ExerciseMetric.WEIGHT, Analytics.effectiveExerciseMetric(ExerciseMetric.WEIGHT, normalTrends))
        assertEquals(ExerciseMetric.VOLUME, Analytics.effectiveExerciseMetric(ExerciseMetric.VOLUME, normalTrends))
    }

    @Test fun `weekly effective sets count primary 1 and secondary 0_5, only effective sets`() {
        fun row(primary: MuscleGroup, secondary: MuscleGroup?, rir: Double? = 1.0) =
            SetWithGroup(set(60.0, 8, rir), primary, secondary, 0)
        val rows = listOf(
            row(HAMSTRINGS, GLUTES), row(HAMSTRINGS, GLUTES), // RDL 2 เซ็ต
            row(CHEST, null), row(CHEST, null, rir = 4.0),     // เซ็ตที่ 2 ไม่ effective
            row(CHEST, null, rir = null),                      // ไม่ได้ระบุ RIR
        )
        val result = Analytics.weeklyEffectiveSets(rows, alwaysShow = setOf(BACK))
        assertEquals(
            listOf(CHEST to 1.0, BACK to 0.0, HAMSTRINGS to 2.0, GLUTES to 1.0),
            result.map { it.group to it.effectiveSets },
        )
        assertEquals(VolumeStatus.BELOW, result[0].status)
    }

    @Test fun `volume status boundaries are inclusive`() {
        assertEquals(VolumeStatus.BELOW, MuscleVolume(CHEST, 9.5).status)
        assertEquals(VolumeStatus.WITHIN, MuscleVolume(CHEST, 10.0).status)
        assertEquals(VolumeStatus.WITHIN, MuscleVolume(CHEST, 20.0).status)
        assertEquals(VolumeStatus.ABOVE, MuscleVolume(CHEST, 20.5).status)
    }
}

class ChartScaleTest {
    @Test fun `nice ticks cover the range with round steps`() {
        val s = ChartScale.nice(71.3, 88.9)
        assertEquals(70.0, s.min, 1e-9)
        assertEquals(90.0, s.max, 1e-9)
        assertEquals(listOf(70.0, 75.0, 80.0, 85.0, 90.0), s.ticks)
        assertEquals(0.5, s.fraction(80.0), 1e-9)
    }

    @Test fun `single value range is widened`() {
        val s = ChartScale.nice(76.0, 76.0)
        assert(s.min < 76.0 && s.max > 76.0)
        assert(s.ticks.size >= 2)
    }
}
