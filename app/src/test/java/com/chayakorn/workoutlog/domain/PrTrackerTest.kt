package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PrTrackerTest {

    private fun set(
        weightKg: Double,
        reps: Int,
        sessionId: Long = 1L,
        setOrder: Int = 1,
        id: Long = sessionId * 100 + setOrder,
    ) = SetLog(
        id = id,
        sessionId = sessionId,
        exerciseId = 1L,
        setOrder = setOrder,
        isWarmup = false,
        weightKg = weightKg,
        reps = reps,
        loggedAt = sessionId * 1_000L + setOrder,
    )

    @Test fun `high-rep exercise tracks weight and reps PRs while ignoring first session`() {
        val tracker = PrTracker()

        // รอบแรก: แม้เซ็ตหลังหนักหรือครั้งมากกว่าก็ไม่นับ PR
        tracker.startSession()
        assertNull(tracker.offer(set(5.0, 15, sessionId = 1L, setOrder = 1)))
        assertNull(tracker.offer(set(7.5, 15, sessionId = 1L, setOrder = 2)))
        assertNull(tracker.offer(set(7.5, 16, sessionId = 1L, setOrder = 3)))

        // รอบที่ 2: ทำครั้งมากขึ้นที่น้ำหนักสูงสุดเดิม -> REPS PR
        tracker.startSession()
        val repsHit = tracker.offer(set(7.5, 18, sessionId = 2L, setOrder = 1))
        assertNotNull(repsHit)
        assertEquals(PrKind.REPS, repsHit!!.kind)
        assertEquals(2, repsHit.deltaReps)
        assertNull(repsHit.deltaE1rm)
        assertNull(repsHit.deltaWeightKg)

        // เสมอเดิม -> ไม่ใช่ PR
        assertNull(tracker.offer(set(7.5, 18, sessionId = 2L, setOrder = 2)))

        // น้ำหนักเบากว่าแต่ครั้งมากกว่า -> ไม่ใช่ PR
        assertNull(tracker.offer(set(5.0, 25, sessionId = 2L, setOrder = 3)))

        // หนักกว่าเดิม -> WEIGHT PR และรีเซ็ต repsAtMaxWeight เป็นของน้ำหนักใหม่
        val weightHit = tracker.offer(set(10.0, 14, sessionId = 2L, setOrder = 4))
        assertNotNull(weightHit)
        assertEquals(PrKind.WEIGHT, weightHit!!.kind)
        assertEquals(2.5, weightHit.deltaWeightKg!!, 1e-9)
        assertNull(weightHit.deltaE1rm)
        assertNull(weightHit.deltaReps)

        // รอบที่ 3: ที่น้ำหนักใหม่ 10 kg ทำ 15 ครั้ง (มากกว่า 14) -> REPS PR
        tracker.startSession()
        val nextRepsHit = tracker.offer(set(10.0, 15, sessionId = 3L, setOrder = 1))
        assertNotNull(nextRepsHit)
        assertEquals(PrKind.REPS, nextRepsHit!!.kind)
        assertEquals(1, nextRepsHit.deltaReps)
    }

    @Test fun `standard e1RM exercise behaves consistently with Epley formula`() {
        val tracker = PrTracker()

        tracker.startSession()
        assertNull(tracker.offer(set(60.0, 10, sessionId = 1L))) // e1RM = 80.0

        tracker.startSession()
        // เท่าเดิม -> ไม่นับ
        assertNull(tracker.offer(set(60.0, 10, sessionId = 2L, setOrder = 1)))
        // น้ำหนักมากขึ้นแต่ e1RM ต่ำกว่า (65×6 = 78 < 80) -> ไม่นับเมื่อมีฐาน e1RM
        assertNull(tracker.offer(set(65.0, 6, sessionId = 2L, setOrder = 2)))
        // e1RM สูงกว่า (66×10 = 88) -> E1RM PR (+8.0)
        val hit = tracker.offer(set(66.0, 10, sessionId = 2L, setOrder = 3))
        assertNotNull(hit)
        assertEquals(PrKind.E1RM, hit!!.kind)
        assertEquals(8.0, hit.deltaE1rm!!, 1e-9)
    }

    @Test fun `mixed exercise transitions cleanly between non-e1RM and e1RM baselines`() {
        // กรณี 1: รอบแรก >12 ครั้ง (ไม่มี e1RM) -> รอบสอง 10 ครั้งหนักกว่า (WEIGHT PR + สร้างฐาน e1RM) -> รอบสามเทียบด้วย e1RM
        val tracker1 = PrTracker()
        tracker1.startSession()
        assertNull(tracker1.offer(set(10.0, 15, sessionId = 1L)))

        tracker1.startSession()
        val hitWeight = tracker1.offer(set(12.5, 10, sessionId = 2L)) // e1RM = 16.67, แต่ยังไม่มีฐาน e1RM ณ ต้นรอบ
        assertNotNull(hitWeight)
        assertEquals(PrKind.WEIGHT, hitWeight!!.kind)
        assertEquals(2.5, hitWeight.deltaWeightKg!!, 1e-9)

        tracker1.startSession()
        val hitE1rm = tracker1.offer(set(12.5, 11, sessionId = 3L)) // ตอนนี้มีฐาน e1RM แล้ว -> E1RM PR
        assertNotNull(hitE1rm)
        assertEquals(PrKind.E1RM, hitE1rm!!.kind)
        assertEquals(12.5 * (1 + 11 / 30.0) - 12.5 * (1 + 10 / 30.0), hitE1rm.deltaE1rm!!, 1e-9)

        // กรณี 2: รอบแรกมี e1RM -> รอบสองเล่น >12 ครั้ง (ไม่มี e1RM) ที่น้ำหนักสูงสุดเดิม -> REPS PR
        val tracker2 = PrTracker()
        tracker2.startSession()
        assertNull(tracker2.offer(set(60.0, 10, sessionId = 1L)))

        tracker2.startSession()
        assertNull(tracker2.offer(set(50.0, 15, sessionId = 2L, setOrder = 1))) // น้ำหนักเบากว่า 60 -> ไม่ใช่ PR
        val hitReps = tracker2.offer(set(60.0, 15, sessionId = 2L, setOrder = 2))
        assertNotNull(hitReps)
        assertEquals(PrKind.REPS, hitReps!!.kind)
        assertEquals(5, hitReps.deltaReps)
    }

    @Test fun `latestPr, SessionPrs, and AnalyticsSummary agree on high-rep exercises`() {
        val t1 = 1_715_000_000_000L
        val t2 = t1 + 86_400_000L
        val t3 = t2 + 86_400_000L

        val s1 = set(5.0, 15, sessionId = 1L, setOrder = 1, id = 101L)
        val s2a = set(5.0, 17, sessionId = 2L, setOrder = 1, id = 201L) // REPS PR (+2)
        val s2b = set(5.0, 18, sessionId = 2L, setOrder = 2, id = 202L) // REPS PR (+1) -> hit สุดท้ายของรอบ 2
        val s3 = set(7.5, 15, sessionId = 3L, setOrder = 1, id = 301L)  // WEIGHT PR (+2.5)

        val rows = listOf(
            WorkingSetRecordRow(s1, "Lateral Raise", t1),
            WorkingSetRecordRow(s2a, "Lateral Raise", t2),
            WorkingSetRecordRow(s2b, "Lateral Raise", t2),
            WorkingSetRecordRow(s3, "Lateral Raise", t3),
        )

        val latest = HomeStats.latestPr(rows)
        assertNotNull(latest)
        assertEquals(7.5, latest!!.weightKg, 1e-9)
        assertEquals(15, latest.reps)
        assertNull(latest.e1rm)
        assertNull(latest.deltaE1rm)
        assertEquals(2.5, latest.deltaWeightKg!!, 1e-9)

        // SessionPrs รอบ 2 ได้ป้ายที่เซ็ต 202 (hit สุดท้าย) และรอบ 3 ได้ที่ 301
        assertEquals(setOf(202L), SessionPrs.findPrSetIds(false, listOf(s2a, s2b), listOf(s1)))
        assertEquals(setOf(301L), SessionPrs.findPrSetIds(false, listOf(s3), listOf(s1, s2a, s2b)))

        // AnalyticsSummary นับ 2 PR (รอบ 2 นับ 1, รอบ 3 นับ 1)
        val summary = AnalyticsSummary.from(rows, emptyList(), nowMillis = t3, weeks = null)
        assertEquals(2, summary.prCount)
    }
}
