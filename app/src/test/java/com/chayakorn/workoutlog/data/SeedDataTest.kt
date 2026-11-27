package com.chayakorn.workoutlog.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedDataTest {

    private val seed = SeedData.exercises

    @Test fun `routine has 14 exercises in required order`() {
        assertEquals("Full Body (Science-Based)", SeedData.ROUTINE_NAME)
        assertEquals(14, seed.size)
        assertEquals("RDL (Romanian Deadlift)", seed.first().name)
        assertEquals("Hip Adduction", seed.last().name)
        assertEquals("Lateral Raise", seed[10].name)
    }

    @Test fun `names are unique`() {
        assertEquals(seed.size, seed.map { it.name }.toSet().size)
    }

    @Test fun `targets are sane`() {
        seed.forEach {
            assertEquals(it.name, 2, it.targetSets)
            assertTrue(it.name, it.minReps in 1..it.maxReps)
            assertTrue(it.name, it.incrementKg == 2.5 || it.incrementKg == 5.0)
            assertTrue(it.name, it.restSeconds in listOf(90, 120, 150))
            assertTrue(it.name, it.formNotes.isNotBlank())
        }
    }

    @Test fun `spot check values from requirement`() {
        val rdl = seed[0]
        assertEquals(listOf(6, 8, 150), listOf(rdl.minReps, rdl.maxReps, rdl.restSeconds))
        assertEquals(2.0, rdl.targetRir, 0.0)
        assertEquals(5.0, rdl.incrementKg, 0.0)

        val lateral = seed.first { it.name == "Lateral Raise" }
        assertEquals(0.5, lateral.targetRir, 0.0)
        assertEquals(12 to 15, lateral.minReps to lateral.maxReps)

        val legPress = seed.first { it.name == "Leg Press" }
        assertEquals(1.5, legPress.targetRir, 0.0)
        assertEquals(MuscleGroup.QUADS, legPress.primaryGroup)
    }
}
