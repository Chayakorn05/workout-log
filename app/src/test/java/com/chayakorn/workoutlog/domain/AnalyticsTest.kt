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

    private fun set(w: Double, r: Int, rir: Double? = 1.0, warm: Boolean = false) =
        SetLog(sessionId = 1, exerciseId = 1, setOrder = 1, isWarmup = warm, weightKg = w, reps = r, rir = rir)

    @Test fun `e1rm trend takes best set per session, sorted, skips sessions without e1rm`() {
        val rows = listOf(
            SetWithSessionTime(set(60.0, 8), 2_000),
            SetWithSessionTime(set(62.5, 6), 2_000), // 62.5×1.2 = 75 < 60×1.2667 = 76
            SetWithSessionTime(set(50.0, 10), 1_000),
            SetWithSessionTime(set(40.0, 15), 3_000), // > 12 ครั้ง -> ไม่มี e1RM
        )
        val trend = Analytics.e1rmTrend(rows)
        assertEquals(listOf(1_000L, 2_000L), trend.map { it.sessionStartedAt })
        assertEquals(60.0 * (1 + 8 / 30.0), trend[1].e1rm, 1e-9)
        assertEquals(60.0, trend[1].bestSet.weightKg, 0.0)
        assertEquals(trend[1].e1rm - trend[0].e1rm, Analytics.e1rmChange(trend)!!, 1e-9)
        assertNull(Analytics.e1rmChange(trend.take(1)))
    }

    @Test fun `e1rmTrend and ExerciseRecords exclude deload sessions`() {
        val rows = listOf(
            SetWithSessionTime(set(60.0, 8), 1_000, sessionIsDeload = false),
            SetWithSessionTime(set(90.0, 8), 2_000, sessionIsDeload = true),
        )
        val trend = Analytics.e1rmTrend(rows)
        assertEquals(listOf(1_000L), trend.map { it.sessionStartedAt })
        val records = ExerciseRecords.from(rows)
        assertEquals(60.0, records.maxWeight?.value ?: 0.0, 1e-9)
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
