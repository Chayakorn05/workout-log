package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import kotlin.math.abs

/** ตัวกรองตารางฝึกในหน้า History */
sealed interface RoutineFilter {
    data class ById(val routineId: Long) : RoutineFilter
    data object Deleted : RoutineFilter

    fun toKey(): String = when (this) {
        is ById -> routineId.toString()
        Deleted -> DELETED_KEY
    }

    companion object {
        private const val DELETED_KEY = "deleted"

        fun fromKey(key: String?): RoutineFilter? = when {
            key.isNullOrBlank() -> null
            key == DELETED_KEY -> Deleted
            else -> key.toLongOrNull()?.let(::ById)
        }
    }
}

/** ตัวเลือกตารางฝึกในชีตกรองหน้า History */
data class RoutineOption(
    val filter: RoutineFilter,
    val label: String,
)

/** ตรรกะการกรองประวัติการซ้อมและเลือกเซ็ตดีสุด (ฟังก์ชันล้วน ไม่พึ่ง Android) */
object HistoryFilter {

    const val DELETED_ROUTINE_LABEL = "ตารางที่ถูกลบไปแล้ว"
    private const val E1RM_TIE_EPSILON = 1e-9

    /** สร้างรายการตัวเลือกตารางฝึกจากรอบที่จบแล้ว เรียงตามชื่อไม่สนตัวพิมพ์ */
    fun routineOptions(sessions: List<SessionListItem>): List<RoutineOption> {
        val byId = LinkedHashMap<Long, String>()
        var hasDeleted = false
        for (item in sessions) {
            val routineId = item.session.routineId
            if (routineId == null) {
                hasDeleted = true
            } else if (!byId.containsKey(routineId)) {
                byId[routineId] = item.routineName?.takeIf { it.isNotBlank() } ?: DELETED_ROUTINE_LABEL
            }
        }
        val named = byId.entries
            .sortedBy { it.value.lowercase() }
            .map { (id, name) -> RoutineOption(RoutineFilter.ById(id), name) }
        return if (hasDeleted) {
            named + RoutineOption(RoutineFilter.Deleted, DELETED_ROUTINE_LABEL)
        } else {
            named
        }
    }

    /** ตรวจว่ารอบซ้อมผ่านเงื่อนไขตัวกรองทั้งตารางและท่าหรือไม่ (AND) */
    fun matches(
        item: SessionListItem,
        routineFilter: RoutineFilter?,
        exerciseSessionIds: Set<Long>?,
    ): Boolean {
        val routineOk = when (routineFilter) {
            null -> true
            is RoutineFilter.ById -> item.session.routineId == routineFilter.routineId
            RoutineFilter.Deleted -> item.session.routineId == null
        }
        val exerciseOk = exerciseSessionIds == null || item.session.id in exerciseSessionIds
        return routineOk && exerciseOk
    }

    /** คืน id ท่าที่ยังอยู่ในตัวเลือก ถ้าไม่มีแล้วคืน null */
    fun resolveExerciseId(selectedId: Long?, availableIds: Set<Long>): Long? =
        if (selectedId != null && selectedId in availableIds) selectedId else null

    /** คืนตัวกรองตารางที่ยังอยู่ในตัวเลือก ถ้าไม่มีแล้วคืน null */
    fun resolveRoutineFilter(selected: RoutineFilter?, options: List<RoutineOption>): RoutineFilter? =
        if (selected != null && options.any { it.filter == selected }) selected else null

    /**
     * เลือกเซ็ตดีสุดจาก Working Sets:
     * 1) ถ้ามีเซ็ตที่คำนวณ e1RM ได้ เลือก e1RM สูงสุด (เสมอกันเลือกน้ำหนักมากกว่า แล้วจำนวนครั้งมากกว่า)
     * 2) ถ้าไม่มีเซ็ตไหนคำนวณ e1RM ได้ เลือกน้ำหนักมากสุด แล้วจำนวนครั้งมากสุด
     */
    fun bestSet(sets: List<SetLog>): SetLog? {
        val working = sets.filter { !it.isWarmup }
        if (working.isEmpty()) return null

        val withE1rm = working.mapNotNull { set ->
            WorkoutMath.e1rm(set)?.let { e1rm -> set to e1rm }
        }
        if (withE1rm.isNotEmpty()) {
            return withE1rm.reduce { best, candidate ->
                val eDiff = candidate.second - best.second
                when {
                    abs(eDiff) > E1RM_TIE_EPSILON -> if (eDiff > 0) candidate else best
                    candidate.first.weightKg != best.first.weightKg ->
                        if (candidate.first.weightKg > best.first.weightKg) candidate else best
                    candidate.first.reps > best.first.reps -> candidate
                    else -> best
                }
            }.first
        }

        return working.reduce { best, candidate ->
            when {
                candidate.weightKg != best.weightKg ->
                    if (candidate.weightKg > best.weightKg) candidate else best
                candidate.reps > best.reps -> candidate
                else -> best
            }
        }
    }

    /** หาเซ็ตดีสุดของแต่ละรอบซ้อม */
    fun bestSetsBySession(sets: List<SetLog>): Map<Long, SetLog> =
        sets.groupBy { it.sessionId }.mapNotNull { (sessionId, sessionSets) ->
            bestSet(sessionSets)?.let { sessionId to it }
        }.toMap()

    /** จัดรูปแบบบรรทัดสรุปเซ็ตดีสุดบน SessionCard */
    fun formatBestSet(exerciseName: String, set: SetLog): String =
        if (set.weightKg <= 0.0) {
            "$exerciseName · ดีสุด ${set.reps} ครั้ง"
        } else {
            "$exerciseName · ดีสุด ${Format.kg(set.weightKg)} kg × ${set.reps}"
        }
}
