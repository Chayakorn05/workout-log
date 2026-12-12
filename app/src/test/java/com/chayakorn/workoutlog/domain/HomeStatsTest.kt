package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.RoutineExercise
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HomeStatsTest {

    private fun routineExercise(
        position: Int,
        targetSets: Int,
        restSeconds: Int,
        primaryGroup: MuscleGroup = MuscleGroup.CHEST,
    ): RoutineExerciseWithExercise {
        val re = RoutineExercise(
            id = position.toLong(),
            routineId = 1L,
            exerciseId = position.toLong(),
            position = position,
            targetSets = targetSets,
            minReps = 8,
            maxReps = 10,
            targetRir = 2.0,
            restSeconds = restSeconds,
        )
        val ex = Exercise(
            id = position.toLong(),
            name = "Exercise $position",
            targetMuscle = primaryGroup.displayName,
            primaryGroup = primaryGroup,
            defaultIncrementKg = 2.5,
            defaultRestSeconds = restSeconds,
        )
        return RoutineExerciseWithExercise(re, ex)
    }

    private fun finishedSession(routineId: Long, startedAt: Long, durationMinutes: Long) =
        WorkoutSession(
            id = startedAt,
            routineId = routineId,
            startedAt = startedAt,
            endedAt = startedAt + durationMinutes * 60_000L,
        )

    private fun row(
        exerciseId: Long,
        exerciseName: String,
        sessionId: Long,
        sessionStartedAt: Long,
        weightKg: Double,
        reps: Int,
        setOrder: Int = 1,
        isWarmup: Boolean = false,
        sessionIsDeload: Boolean = false,
    ) = WorkingSetRecordRow(
        set = SetLog(
            id = sessionId * 100 + setOrder,
            sessionId = sessionId,
            exerciseId = exerciseId,
            setOrder = setOrder,
            isWarmup = isWarmup,
            weightKg = weightKg,
            reps = reps,
            loggedAt = sessionStartedAt + setOrder * 1_000L,
        ),
        exerciseName = exerciseName,
        sessionStartedAt = sessionStartedAt,
        sessionIsDeload = sessionIsDeload,
    )

    @Test fun `estimateDurationMinutes averages last up to 3 finished sessions and ignores unfinished`() {
        val sessions = listOf(
            finishedSession(routineId = 1L, startedAt = 1_000L, durationMinutes = 90), // เก่าสุด ถูกตัดออก
            finishedSession(routineId = 1L, startedAt = 2_000L, durationMinutes = 50),
            finishedSession(routineId = 1L, startedAt = 3_000L, durationMinutes = 60),
            finishedSession(routineId = 1L, startedAt = 4_000L, durationMinutes = 70),
            finishedSession(routineId = 2L, startedAt = 5_000L, durationMinutes = 120), // ตารางอื่น
            WorkoutSession(id = 99L, routineId = 1L, startedAt = 6_000L, endedAt = null), // ยังไม่จบ
        )
        val minutes = HomeStats.estimateDurationMinutes(
            routineId = 1L,
            finishedSessions = sessions,
            routineExercises = emptyList(),
        )
        // เฉลี่ย (50 + 60 + 70) / 3 = 60 นาที
        assertEquals(60, minutes)
    }

    @Test fun `estimateDurationMinutes ignores deload sessions`() {
        val sessions = listOf(
            finishedSession(routineId = 1L, startedAt = 1_000L, durationMinutes = 60),
            finishedSession(routineId = 1L, startedAt = 2_000L, durationMinutes = 60).copy(isDeload = true, endedAt = 2_000L + 20 * 60_000L),
        )
        assertEquals(60, HomeStats.estimateDurationMinutes(1L, sessions, emptyList()))
    }

    @Test fun `estimateDurationMinutes falls back to formula rounded to 5 min when no finished sessions`() {
        // ท่า 1: 3 * (90 + 45) = 405s, ท่า 2: 3 * (120 + 45) = 495s -> รวม 900s = 15 นาที
        // ท่า 3: 2 * (60 + 45) = 210s -> รวม 1110s = 18.5 นาที -> ปัดเป็น 20 นาที
        val exercises = listOf(
            routineExercise(1, targetSets = 3, restSeconds = 90).routineExercise,
            routineExercise(2, targetSets = 3, restSeconds = 120).routineExercise,
            routineExercise(3, targetSets = 2, restSeconds = 60).routineExercise,
        )
        val unfinishedOnly = listOf(WorkoutSession(id = 1L, routineId = 1L, startedAt = 1_000L, endedAt = null))
        assertEquals(20, HomeStats.estimateDurationMinutes(1L, unfinishedOnly, exercises))
        assertEquals(0, HomeStats.estimateDurationMinutes(1L, emptyList(), emptyList()))
    }

    @Test fun `muscleGroups returns distinct primary groups in position order capped at 3`() {
        val items = listOf(
            routineExercise(3, 3, 90, MuscleGroup.QUADS),
            routineExercise(1, 3, 90, MuscleGroup.CHEST),
            routineExercise(2, 3, 90, MuscleGroup.CHEST), // ซ้ำ
            routineExercise(4, 3, 90, MuscleGroup.BACK),
            routineExercise(5, 3, 90, MuscleGroup.BICEPS),
        )
        assertEquals(
            listOf(MuscleGroup.CHEST, MuscleGroup.QUADS, MuscleGroup.BACK),
            HomeStats.muscleGroups(items),
        )
    }

    @Test fun `latestPr returns null when no data`() {
        assertNull(HomeStats.latestPr(emptyList()))
    }

    @Test fun `latestPr ignores sets in the first session of an exercise`() {
        val rows = listOf(
            row(1L, "Bench Press", sessionId = 10L, sessionStartedAt = 1_000L, weightKg = 60.0, reps = 8, setOrder = 1),
            row(1L, "Bench Press", sessionId = 10L, sessionStartedAt = 1_000L, weightKg = 70.0, reps = 8, setOrder = 2),
        )
        assertNull(HomeStats.latestPr(rows))
    }

    @Test fun `latestPr ignores ties and warm-up sets`() {
        val rows = listOf(
            // รอบแรก: 60 kg × 10 (e1RM = 80)
            row(1L, "Squat", sessionId = 1L, sessionStartedAt = 1_000L, weightKg = 60.0, reps = 10, setOrder = 1),
            // รอบสอง: warm-up หนักกว่า + working เท่าเดิม (tie) -> ไม่ใช่ PR
            row(1L, "Squat", sessionId = 2L, sessionStartedAt = 2_000L, weightKg = 100.0, reps = 5, setOrder = 1, isWarmup = true),
            row(1L, "Squat", sessionId = 2L, sessionStartedAt = 2_000L, weightKg = 60.0, reps = 10, setOrder = 2),
        )
        assertNull(HomeStats.latestPr(rows))
    }

    @Test fun `latestPr ignores sets over 12 reps without valid e1RM`() {
        val rows = listOf(
            row(1L, "Lateral Raise", sessionId = 1L, sessionStartedAt = 1_000L, weightKg = 10.0, reps = 15),
            row(1L, "Lateral Raise", sessionId = 2L, sessionStartedAt = 2_000L, weightKg = 12.5, reps = 10),
        )
        // รอบแรกไม่มี e1RM ที่คำนวณได้ จึงไม่มีฐานเดิมให้เทียบ -> รอบสองตั้งฐานเท่านั้น ไม่ใช่ PR
        assertNull(HomeStats.latestPr(rows))
    }

    @Test fun `latestPr picks newest PR across all exercises with accurate delta`() {
        val rows = listOf(
            // ท่า 1 (Bench Press): รอบ 1 = 60×10 (e1RM 80.0), รอบ 3 = 66×10 (e1RM 88.0, +8.0)
            row(1L, "Bench Press", sessionId = 1L, sessionStartedAt = 1_000L, weightKg = 60.0, reps = 10),
            row(1L, "Bench Press", sessionId = 3L, sessionStartedAt = 3_000L, weightKg = 66.0, reps = 10),
            // ท่า 2 (Squat): รอบ 2 = 80×6 (e1RM 96.0), รอบ 4 = 80×7 (e1RM 98.6667, +2.6667) -> ใหม่สุด
            row(2L, "Squat", sessionId = 2L, sessionStartedAt = 2_000L, weightKg = 80.0, reps = 6),
            row(2L, "Squat", sessionId = 4L, sessionStartedAt = 4_000L, weightKg = 80.0, reps = 7),
            // รอบ 5 ของ Squat ทำได้น้อยกว่าเดิม -> รอบ 4 ยังเป็น PR ล่าสุด
            row(2L, "Squat", sessionId = 5L, sessionStartedAt = 5_000L, weightKg = 80.0, reps = 5),
        )

        val pr = HomeStats.latestPr(rows)
        assertNotNull(pr)
        assertEquals(2L, pr!!.exerciseId)
        assertEquals("Squat", pr.exerciseName)
        assertEquals(80.0, pr.weightKg, 1e-9)
        assertEquals(7, pr.reps)
        assertEquals(4_000L, pr.sessionStartedAt)
        assertEquals(80.0 * (1 + 7 / 30.0) - 80.0 * (1 + 6 / 30.0), pr.deltaE1rm, 1e-9)
    }

    @Test fun `latestPr ignores deload sessions both as PRs and as first session`() {
        val rows = listOf(
            // รอบ deload แรกสุด: ไม่นับเป็นรอบแรกของท่า
            row(1L, "Bench Press", sessionId = 1L, sessionStartedAt = 1_000L, weightKg = 40.0, reps = 8, sessionIsDeload = true),
            // รอบปกติแรก: ถือเป็นรอบแรกของท่า (ไม่ใช่ PR)
            row(1L, "Bench Press", sessionId = 2L, sessionStartedAt = 2_000L, weightKg = 60.0, reps = 8),
            // รอบ deload ถัดมา: แม้หนักกว่าก็ไม่นับ PR
            row(1L, "Bench Press", sessionId = 3L, sessionStartedAt = 3_000L, weightKg = 80.0, reps = 8, sessionIsDeload = true),
        )
        assertNull(HomeStats.latestPr(rows))
    }
}
