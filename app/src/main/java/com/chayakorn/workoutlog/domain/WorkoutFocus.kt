package com.chayakorn.workoutlog.domain

import kotlin.math.roundToLong

/** สถานะความคืบหน้าของแต่ละท่าในโหมดโฟกัส */
enum class ExerciseProgressState {
    NOT_STARTED,
    IN_PROGRESS,
    DONE,
}

/** ข้อมูลสรุปของท่า 1 ท่าสำหรับคำนวณตำแหน่งและความคืบหน้าในโหมดโฟกัส */
data class ExerciseFocusInput(
    val exerciseId: Long,
    val targetSets: Int,
    val doneWorkingSets: Int,
    val doneTotalSets: Int,
    val hasUndoneRows: Boolean,
    val hasUndoneWorkingRows: Boolean,
)

/** ข้อมูลย่อของ 1 แถวเซ็ตสำหรับตรรกะเลือกเซ็ตปัจจุบัน / เซ็ตถัดไป */
data class SetRowSnapshot(
    val key: Long,
    val label: String,
    val isWarmup: Boolean,
    val isDone: Boolean,
    val weightText: String = "",
    val repsText: String = "",
)

/** รายการเซ็ตของ 1 ท่าสำหรับหาเซ็ตถัดไป */
data class ExerciseFocusRows(
    val exerciseName: String,
    val minReps: Int,
    val maxReps: Int,
    val rows: List<SetRowSnapshot>,
)

/** ข้อมูลเซ็ตถัดไปสำหรับแสดงในการ์ด "ถัดไป" บนหน้าจับเวลาพัก */
data class NextSetInfo(
    val exerciseName: String,
    val setLabel: String,
    val isWarmup: Boolean,
    val targetWeightText: String,
    val targetRepsText: String,
) {
    val targetSummary: String
        get() = if (targetWeightText.isNotEmpty()) "$targetWeightText × $targetRepsText" else "$targetRepsText ครั้ง"
}

/** ตรรกะล้วนของโหมดโฟกัสและการหาเซ็ตปัจจุบัน/ถัดไป */
object WorkoutFocus {

    fun progressState(
        doneWorkingSets: Int,
        targetSets: Int,
        doneTotalSets: Int,
        hasUndoneRows: Boolean,
    ): ExerciseProgressState = when {
        doneWorkingSets >= targetSets && !hasUndoneRows -> ExerciseProgressState.DONE
        doneTotalSets > 0 || doneWorkingSets > 0 -> ExerciseProgressState.IN_PROGRESS
        else -> ExerciseProgressState.NOT_STARTED
    }

    fun progressState(input: ExerciseFocusInput): ExerciseProgressState = progressState(
        doneWorkingSets = input.doneWorkingSets,
        targetSets = input.targetSets,
        doneTotalSets = input.doneTotalSets,
        hasUndoneRows = input.hasUndoneRows,
    )

    /** หา index ของท่าแรกที่ยังมี Working Set ไม่เสร็จ (fallback เป็นท่าแรกที่ยังไม่ครบ หรือ 0) */
    fun firstIncompleteExerciseIndex(exercises: List<ExerciseFocusInput>): Int {
        if (exercises.isEmpty()) return 0
        val unfinishedWorking = exercises.indexOfFirst {
            it.hasUndoneWorkingRows || it.doneWorkingSets < it.targetSets
        }
        if (unfinishedWorking >= 0) return unfinishedWorking
        val incomplete = exercises.indexOfFirst { progressState(it) != ExerciseProgressState.DONE }
        return if (incomplete >= 0) incomplete else 0
    }

    /** หา index ของท่าถัดไปที่ยังไม่ครบ (ค้นหาต่อจาก afterIndex แล้ววนกลับมาข้างหน้า) */
    fun nextIncompleteExerciseIndex(exercises: List<ExerciseFocusInput>, afterIndex: Int): Int? {
        if (exercises.isEmpty()) return null
        val safeAfter = afterIndex.coerceIn(-1, exercises.lastIndex)
        for (i in (safeAfter + 1)..exercises.lastIndex) {
            if (progressState(exercises[i]) != ExerciseProgressState.DONE) return i
        }
        for (i in 0 until safeAfter.coerceAtLeast(0)) {
            if (progressState(exercises[i]) != ExerciseProgressState.DONE) return i
        }
        return null
    }

    /** หา index ของเซ็ตที่กำลังแก้ไข: ตาม selectedKey ถ้ามี, ไม่งั้นเป็นเซ็ตแรกที่ยังไม่ติ๊ก, หรือเซ็ตสุดท้าย */
    fun resolveCurrentSetIndex(rows: List<SetRowSnapshot>, selectedKey: Long?): Int {
        if (rows.isEmpty()) return -1
        if (selectedKey != null) {
            val selected = rows.indexOfFirst { it.key == selectedKey }
            if (selected >= 0) return selected
        }
        val firstUndone = rows.indexOfFirst { !it.isDone }
        return if (firstUndone >= 0) firstUndone else rows.lastIndex
    }

    /** ข้อความบอกตำแหน่งเซ็ต เช่น "เซ็ต 2 จาก 3" หรือ "Warm-up · เป้า 3 เซ็ต" */
    fun setProgressLabel(rows: List<SetRowSnapshot>, currentIndex: Int, targetSets: Int): String {
        if (currentIndex !in rows.indices) return ""
        val row = rows[currentIndex]
        val totalWorking = maxOf(targetSets, rows.count { !it.isWarmup })
        if (row.isWarmup) return "Warm-up · เป้า $totalWorking เซ็ต"
        val workingNumber = 1 + rows.take(currentIndex).count { !it.isWarmup }
        return "เซ็ต $workingNumber จาก $totalWorking"
    }

    /** หาเซ็ตถัดไปที่ยังไม่เสร็จ โดยเริ่มค้นจากท่าปัจจุบันก่อนแล้วไล่ไปท่าถัดไป */
    fun findNextSet(exercises: List<ExerciseFocusRows>, currentExerciseIndex: Int): NextSetInfo? {
        if (exercises.isEmpty()) return null
        val start = currentExerciseIndex.coerceIn(0, exercises.lastIndex)
        val searchOrder = buildList {
            add(start)
            for (i in (start + 1)..exercises.lastIndex) add(i)
            for (i in 0 until start) add(i)
        }
        for (exIndex in searchOrder) {
            val ex = exercises[exIndex]
            val nextRow = ex.rows.firstOrNull { !it.isDone } ?: continue
            val weightText = nextRow.weightText.trim()
                .takeIf { it.isNotEmpty() }
                ?.let { "$it kg" }
                ?: ""
            val repsText = nextRow.repsText.trim()
                .takeIf { it.isNotEmpty() }
                ?: if (ex.minReps == ex.maxReps) "${ex.minReps}" else "${ex.minReps}–${ex.maxReps}"
            return NextSetInfo(
                exerciseName = ex.exerciseName,
                setLabel = nextRow.label,
                isWarmup = nextRow.isWarmup,
                targetWeightText = weightText,
                targetRepsText = repsText,
            )
        }
        return null
    }

    /** แปลงข้อความ Ghost Text เช่น "26kg x 9 @2RIR" เป็น "ครั้งก่อน 26 × 9 @2" */
    fun formatPreviousShort(previousText: String?): String? {
        if (previousText.isNullOrBlank()) return null
        val parts = previousText.split(" @", limit = 2)
        val main = parts[0].replace("kg x ", " × ").trim()
        val rir = parts.getOrNull(1)?.removeSuffix("RIR")?.trim()
        return if (!rir.isNullOrEmpty()) "ครั้งก่อน $main @$rir" else "ครั้งก่อน $main"
    }

    /** ปรับน้ำหนักขึ้น/ลงตาม increment และจัดรูปแบบเดียวกับหน้า List */
    fun stepWeightText(currentText: String, deltaKg: Double): String {
        val current = SetInput.parseWeight(currentText) ?: 0.0
        val next = ((current + deltaKg).coerceIn(0.0, SetInput.MAX_WEIGHT_KG) * 100.0).roundToLong() / 100.0
        return Format.kg(next)
    }

    /** ปรับจำนวนครั้งขึ้น/ลง ถ้าช่องว่างอยู่ให้เริ่มที่ minTargetReps */
    fun stepRepsText(currentText: String, delta: Int, minTargetReps: Int): String {
        val current = SetInput.parseReps(currentText)
        val next = if (current == null) {
            minTargetReps.coerceIn(1, SetInput.MAX_REPS)
        } else {
            (current + delta).coerceIn(1, SetInput.MAX_REPS)
        }
        return next.toString()
    }
}
