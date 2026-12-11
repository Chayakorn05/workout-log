package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutFocusTest {

    private fun focusInput(
        id: Long,
        targetSets: Int = 3,
        doneWorking: Int = 0,
        doneTotal: Int = doneWorking,
        hasUndone: Boolean = doneWorking < targetSets,
        hasUndoneWorking: Boolean = doneWorking < targetSets,
    ) = ExerciseFocusInput(
        exerciseId = id,
        targetSets = targetSets,
        doneWorkingSets = doneWorking,
        doneTotalSets = doneTotal,
        hasUndoneRows = hasUndone,
        hasUndoneWorkingRows = hasUndoneWorking,
    )

    private fun snap(
        key: Long,
        label: String = key.toString(),
        isWarmup: Boolean = false,
        isDone: Boolean = false,
        weight: String = "",
        reps: String = "",
    ) = SetRowSnapshot(
        key = key,
        label = label,
        isWarmup = isWarmup,
        isDone = isDone,
        weightText = weight,
        repsText = reps,
    )

    @Test fun `progressState classifies not started, in progress, and done`() {
        assertEquals(
            ExerciseProgressState.NOT_STARTED,
            WorkoutFocus.progressState(doneWorkingSets = 0, targetSets = 3, doneTotalSets = 0, hasUndoneRows = true),
        )
        assertEquals(
            ExerciseProgressState.IN_PROGRESS,
            WorkoutFocus.progressState(doneWorkingSets = 0, targetSets = 3, doneTotalSets = 1, hasUndoneRows = true),
        )
        assertEquals(
            ExerciseProgressState.IN_PROGRESS,
            WorkoutFocus.progressState(doneWorkingSets = 3, targetSets = 3, doneTotalSets = 3, hasUndoneRows = true),
        )
        assertEquals(
            ExerciseProgressState.DONE,
            WorkoutFocus.progressState(doneWorkingSets = 3, targetSets = 3, doneTotalSets = 3, hasUndoneRows = false),
        )
    }

    @Test fun `firstIncompleteExerciseIndex finds first exercise with unfinished working sets`() {
        val list = listOf(
            focusInput(1L, targetSets = 3, doneWorking = 3, hasUndone = false, hasUndoneWorking = false),
            focusInput(2L, targetSets = 3, doneWorking = 1, hasUndone = true, hasUndoneWorking = true),
            focusInput(3L, targetSets = 3, doneWorking = 0, hasUndone = true, hasUndoneWorking = true),
        )
        assertEquals(1, WorkoutFocus.firstIncompleteExerciseIndex(list))

        val allDone = list.map {
            it.copy(doneWorkingSets = 3, doneTotalSets = 3, hasUndoneRows = false, hasUndoneWorkingRows = false)
        }
        assertEquals(0, WorkoutFocus.firstIncompleteExerciseIndex(allDone))
    }

    @Test fun `nextIncompleteExerciseIndex searches forward then wraps around`() {
        val list = listOf(
            focusInput(1L, targetSets = 2, doneWorking = 1, hasUndone = true),
            focusInput(2L, targetSets = 2, doneWorking = 2, hasUndone = false),
            focusInput(3L, targetSets = 2, doneWorking = 0, hasUndone = true),
        )
        assertEquals(2, WorkoutFocus.nextIncompleteExerciseIndex(list, afterIndex = 1))
        assertEquals(0, WorkoutFocus.nextIncompleteExerciseIndex(list, afterIndex = 2))

        val allDone = list.map { it.copy(doneWorkingSets = 2, doneTotalSets = 2, hasUndoneRows = false, hasUndoneWorkingRows = false) }
        assertNull(WorkoutFocus.nextIncompleteExerciseIndex(allDone, afterIndex = 0))
    }

    @Test fun `resolveCurrentSetIndex uses selectedKey then first undone then last row`() {
        val rows = listOf(
            snap(10L, "W", isWarmup = true, isDone = true),
            snap(11L, "1", isDone = true),
            snap(12L, "2", isDone = false),
            snap(13L, "3", isDone = false),
        )
        assertEquals(2, WorkoutFocus.resolveCurrentSetIndex(rows, selectedKey = null))
        assertEquals(0, WorkoutFocus.resolveCurrentSetIndex(rows, selectedKey = 10L))
        assertEquals(2, WorkoutFocus.resolveCurrentSetIndex(rows, selectedKey = 999L))

        val allDone = rows.map { it.copy(isDone = true) }
        assertEquals(3, WorkoutFocus.resolveCurrentSetIndex(allDone, selectedKey = null))
    }

    @Test fun `setProgressLabel formats working set ordinal and warmup`() {
        val rows = listOf(
            snap(1L, "W", isWarmup = true, isDone = false),
            snap(2L, "1", isWarmup = false, isDone = false),
            snap(3L, "2", isWarmup = false, isDone = false),
        )
        assertEquals("Warm-up · เป้า 3 เซ็ต", WorkoutFocus.setProgressLabel(rows, currentIndex = 0, targetSets = 3))
        assertEquals("เซ็ต 1 จาก 3", WorkoutFocus.setProgressLabel(rows, currentIndex = 1, targetSets = 3))
        assertEquals("เซ็ต 2 จาก 3", WorkoutFocus.setProgressLabel(rows, currentIndex = 2, targetSets = 3))
    }

    @Test fun `findNextSet picks next undone in current exercise then advances to next exercise`() {
        val exercises = listOf(
            ExerciseFocusRows(
                exerciseName = "Bench Press",
                minReps = 8,
                maxReps = 10,
                rows = listOf(
                    snap(1L, "1", isDone = true, weight = "60", reps = "10"),
                    snap(2L, "2", isDone = false, weight = "60", reps = ""),
                ),
            ),
            ExerciseFocusRows(
                exerciseName = "RDL",
                minReps = 6,
                maxReps = 8,
                rows = listOf(
                    snap(3L, "1", isDone = false, weight = "100", reps = ""),
                ),
            ),
        )

        val sameEx = WorkoutFocus.findNextSet(exercises, currentExerciseIndex = 0)!!
        assertEquals("Bench Press", sameEx.exerciseName)
        assertEquals("2", sameEx.setLabel)
        assertEquals("60 kg × 8–10", sameEx.targetSummary)

        val nextEx = WorkoutFocus.findNextSet(
            exercises.mapIndexed { i, ex ->
                if (i == 0) ex.copy(rows = ex.rows.map { it.copy(isDone = true) }) else ex
            },
            currentExerciseIndex = 0,
        )!!
        assertEquals("RDL", nextEx.exerciseName)
        assertEquals("1", nextEx.setLabel)
        assertEquals("100 kg × 6–8", nextEx.targetSummary)

        val allDone = exercises.map { ex -> ex.copy(rows = ex.rows.map { it.copy(isDone = true) }) }
        assertNull(WorkoutFocus.findNextSet(allDone, currentExerciseIndex = 0))
    }

    @Test fun `formatPreviousShort formats previous ghost text`() {
        assertEquals("ครั้งก่อน 26 × 9 @2", WorkoutFocus.formatPreviousShort("26kg x 9 @2RIR"))
        assertEquals("ครั้งก่อน 60 × 8", WorkoutFocus.formatPreviousShort("60kg x 8"))
        assertNull(WorkoutFocus.formatPreviousShort(null))
        assertNull(WorkoutFocus.formatPreviousShort("  "))
    }

    @Test fun `stepWeightText and stepRepsText adjust and format values cleanly`() {
        assertEquals("62.5", WorkoutFocus.stepWeightText("60", 2.5))
        assertEquals("0", WorkoutFocus.stepWeightText("2", -2.5))
        assertEquals("2.5", WorkoutFocus.stepWeightText("", 2.5))

        assertEquals("8", WorkoutFocus.stepRepsText("", delta = 1, minTargetReps = 8))
        assertEquals("9", WorkoutFocus.stepRepsText("8", delta = 1, minTargetReps = 8))
        assertEquals("1", WorkoutFocus.stepRepsText("1", delta = -1, minTargetReps = 8))
    }
}
