package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetContentTest {

    private val a = Routine(id = 1, name = "Full Body A", isActive = true, rotationOrder = 1)
    private val b = Routine(id = 2, name = "Full Body B", rotationOrder = 2)

    private fun build(
        scheduled: Routine? = a,
        rotation: List<Routine> = emptyList(),
        unfinished: WorkoutSession? = null,
        unfinishedRoutineName: String? = null,
        done: Int = 0,
        goal: Int = 3,
        exercises: Int = 14,
        minutes: Int = 62,
    ) = WidgetContent.build(
        scheduled, rotation, unfinished, unfinishedRoutineName, exercises, minutes, emptyList(), done, goal,
    )

    @Test
    fun `shows next routine with rotation letter`() {
        val c = build(scheduled = b, rotation = listOf(a, b), done = 2, goal = 4)
        assertEquals("รอบถัดไป · B", c.header)
        assertEquals("รอบถัดไป · B · 2/4 ครั้ง", c.compactHeader)
        assertEquals("B · 2/4 ครั้ง", c.narrowHeader)
        assertEquals("Full Body B", c.title)
        assertEquals("14 ท่า · ~62 นาที", c.meta)
        assertEquals("สัปดาห์นี้ 2/4 ครั้ง", c.progressText)
        assertEquals(2 to 4, c.progress to c.goal)
        assertEquals("เริ่มซ้อม", c.buttonText)
        assertTrue(c.canStart)
    }

    @Test
    fun `no letter when rotation has fewer than two routines`() {
        assertEquals("รอบถัดไป", build(rotation = listOf(a)).header)
        assertEquals("รอบถัดไป", build().header)
        assertEquals("0/3 ครั้ง", build().narrowHeader)
    }

    @Test
    fun `meta skips unknown parts`() {
        assertEquals("14 ท่า", build(minutes = 0).meta)
        assertEquals("", build(scheduled = null, exercises = 0, minutes = 0).meta)
    }

    @Test
    fun `unfinished session comes before next routine`() {
        val c = build(
            scheduled = b, rotation = listOf(a, b),
            unfinished = WorkoutSession(id = 9, routineId = a.id), unfinishedRoutineName = a.name,
        )
        assertEquals("ซ้อมค้างอยู่", c.header)
        assertEquals("ซ้อมค้างอยู่", c.narrowHeader)
        assertEquals("Full Body A", c.title)
        assertEquals("ซ้อมต่อ", c.buttonText)
    }

    @Test
    fun `unfinished session of a deleted routine can still resume`() {
        val c = build(scheduled = null, unfinished = WorkoutSession(id = 9, routineId = null))
        assertEquals("รอบซ้อมที่ยังไม่จบ", c.title)
        assertTrue(c.canStart)
    }

    @Test
    fun `no routine only opens the app`() {
        val c = build(scheduled = null)
        assertEquals("ยังไม่ได้เลือกตารางฝึก", c.title)
        assertEquals("เปิดแอป", c.buttonText)
        assertFalse(c.canStart)
    }

    @Test
    fun `bar is capped at goal but text keeps the real count`() {
        val c = build(done = 5, goal = 3)
        assertEquals("สัปดาห์นี้ 5/3 ครั้ง ✓", c.progressText)
        assertEquals(3, c.progress)
    }

    @Test
    fun `rotation of one routine falls back to main routine`() {
        assertEquals(a, RoutineRotation.scheduled(listOf(b), lastRoutineId = null, fallback = a))
        assertEquals(b, RoutineRotation.scheduled(listOf(a, b), lastRoutineId = a.id, fallback = a))
    }
}
