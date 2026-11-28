package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.RoutineExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class TargetFormTest {
    private val ok = TargetForm("2", "8", "10", "1.5", "120", "")

    @Test fun `valid form parses, blank increment means default`() {
        val (t, err) = ok.validate()
        assertNull(err)
        assertEquals(RoutineTargets(2, 8, 10, 1.5, 120, null), t)
        assertEquals(1.25, ok.copy(increment = "1,25").validate().first!!.incrementKgOverride!!, 0.0)
    }

    @Test fun `invalid values give an error`() {
        listOf(
            ok.copy(sets = "0"), ok.copy(sets = "x"), ok.copy(minReps = "12"), // max < min
            ok.copy(rir = "-1"), ok.copy(rir = "NaN"), ok.copy(rest = "1000"),
            ok.copy(increment = "0"), ok.copy(increment = "abc"),
        ).forEach { form ->
            val (t, err) = form.validate()
            assertNull(form.toString(), t)
            assertNotNull(form.toString(), err)
        }
    }

    @Test fun `form round-trips from entity`() {
        val re = RoutineExercise(1, 1, 1, 3, 2, 6, 8, 2.0, 150, 5.0)
        assertEquals(TargetForm("2", "6", "8", "2", "150", "5"), TargetForm.from(re))
    }
}

class RoutineOrderTest {
    @Test fun `move item up and down`() {
        val list = listOf("A", "B", "C", "D")
        assertEquals(listOf("A", "C", "B", "D"), RoutineOrder.move(list, 2, 1))
        assertEquals(listOf("B", "C", "A", "D"), RoutineOrder.move(list, 0, 2))
        assertEquals(list, RoutineOrder.move(list, 0, -1))
        assertEquals(list, RoutineOrder.move(list, 3, 4))
    }

    @Test fun `renumber returns only changed rows`() {
        fun re(id: Long, pos: Int) = RoutineExercise(id, 1, id, pos, 2, 8, 10, 1.5, 90)
        val changed = RoutineOrder.renumber(listOf(re(1, 1), re(3, 3), re(2, 2), re(4, 7)))
        assertEquals(listOf(3L to 2, 2L to 3, 4L to 4), changed.map { it.id to it.position })
    }
}

class HistoryGroupingTest {
    @Test fun `group by month keeping order`() {
        val zone = ZoneId.of("Asia/Bangkok")
        fun t(m: Int, d: Int) = LocalDateTime.of(2026, m, d, 10, 0).atZone(zone).toInstant().toEpochMilli()
        val sessions = listOf(t(11, 27), t(11, 3), t(10, 30), t(9, 1))
        val groups = HistoryGrouping.byMonth(sessions, zone) { it }
        assertEquals(listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 10), YearMonth.of(2026, 9)), groups.map { it.month })
        assertEquals(2, groups[0].items.size)
    }
}

class ExerciseFormTest {
    private val ok = ExerciseForm(
        name = " Hack Squat ", primaryGroup = com.chayakorn.workoutlog.data.MuscleGroup.QUADS,
        increment = "5", rest = "120",
    )

    @Test fun `valid form builds exercise, muscle text defaults to group`() {
        val (e, err) = ok.validate()
        assertNull(err)
        assertEquals("Hack Squat", e!!.name)
        assertEquals("Quads", e.targetMuscle)
        assertEquals(5.0, e.defaultIncrementKg, 0.0)
    }

    @Test fun `editing keeps id and archive flag`() {
        val base = ok.validate().first!!.copy(id = 42, isArchived = false)
        val (e, _) = ok.copy(name = "Hack Squat (Machine)").validate(base)
        assertEquals(42L, e!!.id)
        assertEquals("Hack Squat (Machine)", e.name)
    }

    @Test fun `missing name, group or bad numbers are rejected`() {
        listOf(ok.copy(name = "  "), ok.copy(primaryGroup = null), ok.copy(increment = "0"), ok.copy(rest = "abc"))
            .forEach { assertNotNull(it.toString(), it.validate().second) }
    }

    @Test fun `secondaryGroup is saved, cleared if equal to primary, and round-trips`() {
        val (saved, err) = ok.copy(secondaryGroup = com.chayakorn.workoutlog.data.MuscleGroup.GLUTES).validate()
        assertNull(err)
        assertEquals(com.chayakorn.workoutlog.data.MuscleGroup.GLUTES, saved!!.secondaryGroup)
        assertEquals(com.chayakorn.workoutlog.data.MuscleGroup.GLUTES, ExerciseForm.from(saved).secondaryGroup)

        val (sameAsPrimary, _) = ok.copy(secondaryGroup = com.chayakorn.workoutlog.data.MuscleGroup.QUADS).validate()
        assertNull(sameAsPrimary!!.secondaryGroup)
    }
}
