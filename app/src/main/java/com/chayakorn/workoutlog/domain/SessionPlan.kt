package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SessionExercise

enum class PlannedExerciseSource {
    ROUTINE,
    CHANGE,
    ORPHAN,
}

/** 1 รายการท่าที่จัดลำดับแล้วสำหรับแสดงในหน้า Active Workout */
data class PlannedExercise(
    val exerciseId: Long,
    val position: Int,
    val source: PlannedExerciseSource,
    val change: SessionExercise? = null,
    val isAdded: Boolean = false,
    val isSuperseded: Boolean = false,
)

/**
 * คำนวณลำดับการ์ดในรอบซ้อมจากท่าในตาราง, รายการปรับเปลี่ยนเฉพาะรอบ (session_exercises)
 * และชุด exerciseId ที่มีเซ็ตบันทึกแล้วหรือมี draft
 */
object SessionPlan {

    fun build(
        routineExerciseIds: List<Long>,
        changes: List<SessionExercise>,
        exerciseIdsWithData: Set<Long>,
    ): List<PlannedExercise> {
        val sortedChanges = changes
            .sortedWith(compareBy<SessionExercise>({ it.addedAt }, { it.exerciseId }))
            .distinctBy { it.exerciseId }
        val routineSet = routineExerciseIds.toSet()
        val changeById = sortedChanges.associateBy { it.exerciseId }
        val validParentIds = routineSet + changeById.keys

        // ท่าที่ถูกท่าอื่นในรอบนี้มาแทนที่โดยตรง
        val supersededIds = sortedChanges.mapNotNullTo(mutableSetOf()) { it.replacesExerciseId }

        // จัดกลุ่มท่าที่มาแทนตามท่าที่มันแทน (ไม่นับ self-loop)
        val childrenByReplaces = sortedChanges
            .filter { it.replacesExerciseId != null && it.replacesExerciseId != it.exerciseId }
            .groupBy { it.replacesExerciseId!! }

        val visited = mutableSetOf<Long>()
        val result = mutableListOf<PlannedExercise>()

        fun visit(exerciseId: Long) {
            if (!visited.add(exerciseId)) return

            val isSuperseded = exerciseId in supersededIds
            val shouldShow = !isSuperseded || exerciseId in exerciseIdsWithData
            if (shouldShow) {
                val change = changeById[exerciseId]
                val inRoutine = exerciseId in routineSet
                val source = when {
                    inRoutine -> PlannedExerciseSource.ROUTINE
                    change != null -> PlannedExerciseSource.CHANGE
                    else -> PlannedExerciseSource.ORPHAN
                }
                result += PlannedExercise(
                    exerciseId = exerciseId,
                    position = result.size + 1,
                    source = source,
                    change = if (source == PlannedExerciseSource.CHANGE) change else null,
                    isAdded = source == PlannedExerciseSource.CHANGE && change?.replacesExerciseId == null,
                    isSuperseded = isSuperseded,
                )
            }

            childrenByReplaces[exerciseId].orEmpty().forEach { child ->
                visit(child.exerciseId)
            }
        }

        // 1. ท่าในตารางตามลำดับเดิม (+ ท่าที่มาแทนต่อจากท่าที่แทนทันที)
        routineExerciseIds.forEach(::visit)

        // 2. ท่าที่เพิ่มเข้ามา (replaces null) และ change ที่ชี้ท่าที่ไม่อยู่ในตาราง/changes แล้ว
        sortedChanges
            .filter { it.replacesExerciseId == null || it.replacesExerciseId !in validParentIds }
            .forEach { visit(it.exerciseId) }

        // 3. กันโซ่วนซ้ำที่ไม่มีรากจากตารางหรือท่าเพิ่ม
        sortedChanges.forEach { change ->
            if (change.exerciseId !in visited) visit(change.exerciseId)
        }

        // 4. orphan เดิมที่มีเซ็ตบันทึกหรือ draft แต่ไม่อยู่ในตารางและ changes
        exerciseIdsWithData.sorted().forEach { exId ->
            if (visited.add(exId)) {
                result += PlannedExercise(
                    exerciseId = exId,
                    position = result.size + 1,
                    source = PlannedExerciseSource.ORPHAN,
                    change = null,
                    isAdded = false,
                    isSuperseded = exId in supersededIds,
                )
            }
        }

        return result
    }
}
