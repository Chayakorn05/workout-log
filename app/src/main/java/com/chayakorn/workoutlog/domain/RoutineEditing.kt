package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.RoutineExercise

/** ค่าเป้าหมายของท่าในตาราง ที่ผ่านการตรวจแล้ว */
data class RoutineTargets(
    val targetSets: Int,
    val minReps: Int,
    val maxReps: Int,
    val targetRir: Double,
    val restSeconds: Int,
    /** null = ใช้ค่ามาตรฐานของท่า */
    val incrementKgOverride: Double?,
)

/** ข้อความในฟอร์มแก้เป้าหมาย (ยังไม่ได้ตรวจ) */
data class TargetForm(
    val sets: String,
    val minReps: String,
    val maxReps: String,
    val rir: String,
    val rest: String,
    val increment: String,
) {
    /** คืน (ค่าที่ตรวจแล้ว, null) หรือ (null, ข้อความผิดพลาด) */
    fun validate(): Pair<RoutineTargets?, String?> {
        val sets = sets.trim().toIntOrNull()
        val min = minReps.trim().toIntOrNull()
        val max = maxReps.trim().toIntOrNull()
        val rir = rir.trim().replace(',', '.').toDoubleOrNull()
        val rest = rest.trim().toIntOrNull()
        val incText = increment.trim().replace(',', '.')
        val inc = if (incText.isEmpty()) null else incText.toDoubleOrNull()

        val error = when {
            sets == null || sets !in 1..10 -> "จำนวนเซ็ตต้องอยู่ระหว่าง 1–10"
            min == null || min !in 1..100 -> "จำนวนครั้งต่ำสุดต้องอยู่ระหว่าง 1–100"
            max == null || max !in 1..100 -> "จำนวนครั้งสูงสุดต้องอยู่ระหว่าง 1–100"
            max < min -> "จำนวนครั้งสูงสุดต้องไม่น้อยกว่าต่ำสุด"
            rir == null || !rir.isFinite() || rir < 0 || rir > 5 -> "RIR ต้องอยู่ระหว่าง 0–5"
            rest == null || rest !in 0..900 -> "เวลาพักต้องอยู่ระหว่าง 0–900 วินาที"
            incText.isNotEmpty() && (inc == null || !inc.isFinite() || inc <= 0 || inc > 50) ->
                "น้ำหนักที่เพิ่มต่อรอบต้องมากกว่า 0 และไม่เกิน 50 kg (เว้นว่าง = ใช้ค่ามาตรฐานของท่า)"
            else -> null
        }
        if (error != null) return null to error
        return RoutineTargets(sets!!, min!!, max!!, rir!!, rest!!, inc) to null
    }

    companion object {
        fun from(re: RoutineExercise) = TargetForm(
            sets = re.targetSets.toString(),
            minReps = re.minReps.toString(),
            maxReps = re.maxReps.toString(),
            rir = Format.kg(re.targetRir),
            rest = re.restSeconds.toString(),
            increment = re.incrementKgOverride?.let(Format::kg) ?: "",
        )
    }
}

/** จัดลำดับท่าในตาราง */
object RoutineOrder {

    /** ย้ายรายการจาก index [from] ไป [to] */
    fun <T> move(items: List<T>, from: Int, to: Int): List<T> {
        if (from !in items.indices || to !in items.indices || from == to) return items
        return items.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** ตั้ง position ใหม่เป็น 1..n ตามลำดับในลิสต์ คืนเฉพาะแถวที่เปลี่ยน (ไว้ update ลง DB) */
    fun renumber(items: List<RoutineExercise>): List<RoutineExercise> =
        items.mapIndexedNotNull { i, item -> if (item.position == i + 1) null else item.copy(position = i + 1) }
}
