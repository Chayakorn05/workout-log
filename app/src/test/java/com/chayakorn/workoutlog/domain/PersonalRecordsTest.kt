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
}
