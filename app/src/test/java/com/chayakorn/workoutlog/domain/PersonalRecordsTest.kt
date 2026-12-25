package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalRecordsTest {

    @Test fun `no PR on first time doing the exercise`() {
        assertTrue(PersonalRecords.find(1, emptyList(), listOf(working(60.0, 8))).isEmpty())
    }

    @Test fun `heavier weight gives both weight and e1rm PR`() {
        val prs = PersonalRecords.find(1, listOf(working(60.0, 8)), listOf(working(62.5, 8)))
        assertEquals(setOf(RecordType.MAX_WEIGHT, RecordType.E1RM), prs.map { it.type }.toSet())
        assertEquals(62.5, prs.first { it.type == RecordType.MAX_WEIGHT }.newValue, 1e-9)
        assertEquals(60.0, prs.first { it.type == RecordType.MAX_WEIGHT }.previousValue, 1e-9)
    }

    @Test fun `more reps at same weight gives e1rm PR only`() {
        val prs = PersonalRecords.find(1, listOf(working(60.0, 8)), listOf(working(60.0, 10)))
        assertEquals(listOf(RecordType.E1RM), prs.map { it.type })
    }

    @Test fun `warm-up does not count as PR`() {
        val prs = PersonalRecords.find(1, listOf(working(60.0, 8)), listOf(warmup(100.0, 8), working(60.0, 8)))
        assertTrue(prs.isEmpty())
    }

    @Test fun `equal performance is not a PR`() {
        assertTrue(PersonalRecords.find(1, listOf(working(60.0, 8)), listOf(working(60.0, 8))).isEmpty())
    }

    @Test fun `more reps at same max weight without e1RM produces REPS PR with atWeightKg`() {
        val prs = PersonalRecords.find(
            exerciseId = 1,
            history = listOf(working(5.0, 13)),
            current = listOf(working(5.0, 14), working(5.0, 15)),
        )
        assertEquals(1, prs.size)
        val pr = prs.single()
        assertEquals(RecordType.REPS, pr.type)
        assertEquals(15.0, pr.newValue, 1e-9)
        assertEquals(13.0, pr.previousValue, 1e-9)
        assertEquals(5.0, pr.atWeightKg!!, 1e-9)
    }

    @Test fun `more reps at same max weight when set exceeds 12 reps produces REPS PR even if history had e1RM`() {
        val prs = PersonalRecords.find(
            exerciseId = 1,
            history = listOf(working(60.0, 10)),
            current = listOf(working(60.0, 15)),
        )
        assertEquals(listOf(RecordType.REPS), prs.map { it.type })
        assertEquals(15.0, prs.single().newValue, 1e-9)
        assertEquals(10.0, prs.single().previousValue, 1e-9)
        assertEquals(60.0, prs.single().atWeightKg!!, 1e-9)
    }

    @Test fun `heavier weight on high-rep exercise produces MAX_WEIGHT only and no REPS`() {
        val prs = PersonalRecords.find(
            exerciseId = 1,
            history = listOf(working(5.0, 15)),
            current = listOf(working(7.5, 16)),
        )
        assertEquals(listOf(RecordType.MAX_WEIGHT), prs.map { it.type })
    }
}
