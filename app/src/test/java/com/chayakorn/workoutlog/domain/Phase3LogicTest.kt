package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetInputTest {
    @Test fun `weight accepts decimal comma and zero`() {
        assertEquals(62.5, SetInput.parseWeight("62,5")!!, 0.0)
        assertEquals(0.0, SetInput.parseWeight(" 0 ")!!, 0.0)
    }

    @Test fun `weight rejects junk, negative, NaN, Infinity`() {
        listOf("", "abc", "..", ".", ",", "-5", "NaN", "Infinity", "1000.1", "2000", "9999").forEach {
            assertNull(it, SetInput.parseWeight(it))
        }
    }

    @Test fun `reps must be 1 to 100`() {
        assertEquals(8, SetInput.parseReps("8"))
        assertEquals(1, SetInput.parseReps("1"))
        assertEquals(100, SetInput.parseReps("100"))
        listOf("", "0", "-1", "101", "8.5", "abc").forEach { assertNull(it, SetInput.parseReps(it)) }
    }

    @Test fun `typing filter`() {
        assertTrue(SetInput.isAcceptableWeightText("62.5"))
        assertFalse(SetInput.isAcceptableWeightText("6a"))
        assertTrue(SetInput.isAcceptableRepsText("12"))
        assertFalse(SetInput.isAcceptableRepsText("1.2"))
    }
}

class SetRowsTest {
    private fun prev(order: Int, warm: Boolean, w: Double) =
        SetLog(sessionId = 9, exerciseId = 1, setOrder = order, isWarmup = warm, weightKg = w, reps = 8, rir = 2.0)

    @Test fun `labels number working sets and skip warm-ups`() {
        assertEquals(listOf("W", "W", "1", "2"), SetRows.labels(listOf(true, true, false, false)))
        assertEquals(listOf("1", "W", "2"), SetRows.labels(listOf(false, true, false)))
    }

    @Test fun `previous matches by type and order`() {
        val last = listOf(prev(1, true, 20.0), prev(2, false, 60.0), prev(3, false, 62.5))
        val matched = SetRows.matchPrevious(listOf(true, true, false, false, false), last)
        assertEquals(listOf(20.0, null, 60.0, 62.5, null), matched.map { it?.weightKg })
    }

    @Test fun `suggested weight prefers recommended increase for working sets`() {
        val p = prev(2, false, 60.0)
        val inc = ProgressionAdvice.IncreaseWeight(60.0, 62.5, 8)
        assertEquals(62.5, SetRows.suggestedWeight(false, p, inc)!!, 0.0)
        assertEquals(60.0, SetRows.suggestedWeight(false, p, ProgressionAdvice.KeepWeight(60.0))!!, 0.0)
        assertEquals(20.0, SetRows.suggestedWeight(true, prev(1, true, 20.0), inc)!!, 0.0)
        assertNull(SetRows.suggestedWeight(false, null, ProgressionAdvice.NoHistory))
    }
}

class RestTimerStateTest {
    @Test fun `remaining time is computed from end time`() {
        val t = RestTimerState.start(90, "Squat", nowMillis = 1_000)
        assertEquals(91_000, t.endAtMillis)
        assertEquals(60_000, t.remainingMillis(31_000))
        assertEquals(0, t.remainingMillis(200_000))
        assertTrue(t.isFinished(91_000))
        assertEquals(0.5f, t.fractionRemaining(46_000), 1e-6f)
    }

    @Test fun `re-ticking soon after an undo is a correction and keeps the rest timer`() {
        assertTrue(RestTimerState.shouldStartRest(undoneAtMillis = null, nowMillis = 1_000))
        assertFalse(RestTimerState.shouldStartRest(undoneAtMillis = 1_000, nowMillis = 1_000))
        assertFalse(RestTimerState.shouldStartRest(undoneAtMillis = 1_000, nowMillis = 31_000))
        assertTrue(RestTimerState.shouldStartRest(undoneAtMillis = 1_000, nowMillis = 31_001))
    }

    @Test fun `late alarm is still worth alerting for ten minutes`() {
        val s = RestTimerState(endAtMillis = 100_000, totalSeconds = 60, label = "x")
        assertFalse(s.isStale(160_000))
        assertTrue(s.isStale(160_001))
        assertTrue(s.isWorthAlerting(160_001))
        assertTrue(s.isWorthAlerting(700_000))
        assertFalse(s.isWorthAlerting(700_001))
    }

    @Test fun `adjust plus and minus`() {
        val t = RestTimerState.start(90, "x", 0)
        assertEquals(105_000, t.adjustedBy(15, 10_000)!!.endAtMillis)
        assertEquals(75_000, t.adjustedBy(-15, 10_000)!!.endAtMillis)
        // เหลือ 10 วิ แล้วกด -15 -> หมดเวลา
        assertNull(t.adjustedBy(-15, 80_000))
        // เหลือพอดี 15 วิ ก็ถือว่าหมดเวลา
        assertNull(t.adjustedBy(-15, 75_000))
        // เวลารวมปรับตาม แต่ไม่ต่ำกว่า 1 วิ
        assertEquals(105, t.adjustedBy(15, 10_000)!!.totalSeconds)
        assertEquals(1, RestTimerState(20_000, 10, "x").adjustedBy(-15, 0)!!.totalSeconds)
    }

    @Test fun `countdown and duration formatting`() {
        assertEquals("1:30", Format.countdown(90_000))
        assertEquals("0:01", Format.countdown(400))
        assertEquals("0:00", Format.countdown(0))
        assertEquals("45:09", Format.duration(45 * 60_000L + 9_000))
        assertEquals("1:05:09", Format.duration(3_909_000))
    }
}

class SessionSummaryTest {
    private val target = ProgressionTarget(2, 8, 10, 1.5, 2.5)
    private fun set(ex: Long, w: Double, r: Int, rir: Double? = 1.0, warm: Boolean = false) =
        SetLog(sessionId = 2, exerciseId = ex, setOrder = 1, isWarmup = warm, weightKg = w, reps = r, rir = rir)

    @Test fun `summary totals, PRs and recommendations`() {
        val sets = listOf(
            set(1, 20.0, 10, null, warm = true),
            set(1, 60.0, 10), set(1, 60.0, 10),   // ผ่านเกณฑ์ -> เพิ่มน้ำหนัก
            set(2, 40.0, 8), set(2, 40.0, 7),     // ไม่ผ่าน -> คงน้ำหนัก
        )
        val exercises = listOf(
            ExerciseInfo(2, "Row", position = 2, target = target),
            ExerciseInfo(1, "Bench", position = 1, target = target),
            ExerciseInfo(3, "Curl", position = 3, target = target), // ไม่ได้เล่น
        )
        val history = mapOf(1L to listOf(set(1, 57.5, 10)), 2L to listOf(set(2, 40.0, 8)))

        val s = SessionSummaries.build(startedAt = 0, endedAt = 3_600_000, sets, exercises, history)

        assertEquals(3_600_000, s.durationMillis)
        assertEquals(60.0 * 10 * 2 + 40.0 * 8 + 40.0 * 7, s.totalVolumeKg, 1e-9)
        assertEquals(4, s.workingSets)
        assertEquals(listOf("Bench", "Bench"), s.records.map { it.exerciseName }) // น้ำหนัก + e1RM
        assertEquals(listOf("Bench", "Row"), s.recommendations.map { it.exerciseName })
        assertTrue(s.recommendations[0].isIncrease)
        assertEquals("พร้อมเพิ่มน้ำหนักเป็น 62.5 kg (เป้าใหม่: 8 ครั้ง)", s.recommendations[0].message)
        assertFalse(s.recommendations[1].isIncrease)
    }
}

class SetEditFormTest {
    @Test fun `valid edit form parses weight, reps, rir, warmup and trims note`() {
        val form = SetEditForm(weight = "62,5", reps = "10", rir = 1.0, isWarmup = true, note = "  ช้าๆ  ")
        val (validated, err) = form.validate()
        assertNull(err)
        assertEquals(62.5, validated!!.weightKg, 0.0)
        assertEquals(10, validated.reps)
        assertEquals(1.0, validated.rir!!, 0.0)
        assertTrue(validated.isWarmup)
        assertEquals("ช้าๆ", validated.note)
    }

    @Test fun `invalid weight or reps returns error`() {
        assertNotNull(SetEditForm("-1", "8", null, false).validate().second)
        assertNotNull(SetEditForm("60", "0", null, false).validate().second)
        assertNotNull(SetEditForm("60", "101", null, false).validate().second)
    }

    @Test fun `from builds form matching existing SetLog`() {
        val log = SetLog(id = 9, sessionId = 1, exerciseId = 2, setOrder = 1, isWarmup = false, weightKg = 60.0, reps = 8, rir = 2.0, note = "ok")
        assertEquals(SetEditForm("60", "8", 2.0, false, "ok"), SetEditForm.from(log))
    }
}
