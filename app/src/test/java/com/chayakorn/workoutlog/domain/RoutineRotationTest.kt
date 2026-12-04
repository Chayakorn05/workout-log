package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.Routine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoutineRotationTest {

    private val routineA = Routine(id = 1, name = "Full Body A", isActive = true, rotationOrder = 1)
    private val routineB = Routine(id = 2, name = "Full Body B", isActive = false, rotationOrder = 2)
    private val routineC = Routine(id = 3, name = "Full Body C", isActive = false, rotationOrder = 3)
    private val fallback = Routine(id = 99, name = "Main Routine", isActive = true)

    @Test
    fun `empty rotation returns fallback`() {
        assertEquals(fallback, RoutineRotation.next(emptyList(), lastRoutineId = 1L, fallback = fallback))
        assertNull(RoutineRotation.next(emptyList(), lastRoutineId = null, fallback = null))
    }

    @Test
    fun `no workout history picks first routine in rotation`() {
        val result = RoutineRotation.next(listOf(routineA, routineB), lastRoutineId = null, fallback = fallback)
        assertEquals(routineA, result)
    }

    @Test
    fun `after A picks B`() {
        val result = RoutineRotation.next(listOf(routineA, routineB), lastRoutineId = routineA.id, fallback = fallback)
        assertEquals(routineB, result)
    }

    @Test
    fun `after last routine wraps back to first`() {
        val result = RoutineRotation.next(listOf(routineA, routineB), lastRoutineId = routineB.id, fallback = fallback)
        assertEquals(routineA, result)
    }

    @Test
    fun `last routine not in rotation picks first`() {
        val result = RoutineRotation.next(listOf(routineA, routineB), lastRoutineId = 999L, fallback = fallback)
        assertEquals(routineA, result)
    }

    @Test
    fun `three-routine rotation cycles A to B to C to A`() {
        val rotation = listOf(routineA, routineB, routineC)
        assertEquals(routineA, RoutineRotation.next(rotation, lastRoutineId = null, fallback = fallback))
        assertEquals(routineB, RoutineRotation.next(rotation, lastRoutineId = routineA.id, fallback = fallback))
        assertEquals(routineC, RoutineRotation.next(rotation, lastRoutineId = routineB.id, fallback = fallback))
        assertEquals(routineA, RoutineRotation.next(rotation, lastRoutineId = routineC.id, fallback = fallback))
    }

    @Test
    fun `labelFor formats A to Z and falls back to number`() {
        assertEquals("A", RoutineRotation.labelFor(1))
        assertEquals("B", RoutineRotation.labelFor(2))
        assertEquals("Z", RoutineRotation.labelFor(26))
        assertEquals("27", RoutineRotation.labelFor(27))
    }
}
