package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetDraft
import com.chayakorn.workoutlog.data.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DraftRestoreTest {

    private fun draft(pos: Int, w: String, r: String, rir: Double? = null, logged: Long? = null, warm: Boolean = false) =
        SetDraft(sessionId = 1, exerciseId = 1, position = pos, isWarmup = warm, weightText = w, repsText = r, rir = rir, loggedSetId = logged)

    private fun log(id: Long, order: Int, w: Double, r: Int, rir: Double? = 2.0, warm: Boolean = false) =
        SetLog(id = id, sessionId = 1, exerciseId = 1, setOrder = order, isWarmup = warm, weightKg = w, reps = r, rir = rir)

    @Test fun `no drafts means build default rows`() {
        assertNull(DraftRestore.merge(emptyList(), listOf(log(1, 1, 60.0, 8))))
    }

    @Test fun `typed but untick values are restored in order`() {
        val rows = DraftRestore.merge(
            listOf(draft(1, "62.5", "", rir = 1.0), draft(0, "20", "10", warm = true)),
            emptyList(),
        )!!
        assertEquals(
            listOf(RestoredRow(true, "20", "10", null, null), RestoredRow(false, "62.5", "", 1.0, null)),
            rows,
        )
    }

    @Test fun `logged set values win over draft text`() {
        val rows = DraftRestore.merge(listOf(draft(0, "60", "9", logged = 7)), listOf(log(7, 1, 60.0, 8)))!!
        assertEquals(RestoredRow(false, "60", "8", 2.0, 7), rows.single())
    }

    @Test fun `draft pointing to a deleted set becomes untick`() {
        val rows = DraftRestore.merge(listOf(draft(0, "60", "8", rir = 2.0, logged = 99)), emptyList())!!
        assertEquals(RestoredRow(false, "60", "8", 2.0, null), rows.single())
    }

    @Test fun `logged sets missing from drafts are appended`() {
        val rows = DraftRestore.merge(
            listOf(draft(0, "60", "8", logged = 1), draft(1, "60", "", logged = null)),
            listOf(log(1, 1, 60.0, 8), log(2, 2, 60.0, 7)),
        )!!
        assertEquals(listOf(1L, null, 2L), rows.map { it.loggedSetId })
    }
}
