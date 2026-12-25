package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MuscleGroup

/** ฟอร์มสร้าง/แก้ไขท่าในคลัง (ยังไม่ได้ตรวจ) */
data class ExerciseForm(
    val name: String = "",
    val targetMuscle: String = "",
    val primaryGroup: MuscleGroup? = null,
    val secondaryGroup: MuscleGroup? = null,
    val equipment: String = "",
    val increment: String = "2.5",
    val rest: String = "90",
    val formNotes: String = "",
) {
    /** เปลี่ยนอุปกรณ์ในฟอร์ม: ถ้า [followEquipmentDefault] และช่องเพิ่มต่อรอบยังเป็นค่าเริ่มต้นของอุปกรณ์เดิม ให้เปลี่ยนตามอุปกรณ์ใหม่ */
    fun withEquipment(newEquipment: String, followEquipmentDefault: Boolean): ExerciseForm {
        if (!followEquipmentDefault) return copy(equipment = newEquipment)
        val wasDumbbell = Dumbbells.isDumbbell(equipment)
        val isNowDumbbell = Dumbbells.isDumbbell(newEquipment)
        if (wasDumbbell == isNowDumbbell) return copy(equipment = newEquipment)
        val currentInc = increment.trim().replace(',', '.').toDoubleOrNull()
        val previousDefault = Dumbbells.defaultIncrement(equipment)
        return if (currentInc != null && currentInc == previousDefault) {
            copy(equipment = newEquipment, increment = Format.kg(Dumbbells.defaultIncrement(newEquipment)))
        } else {
            copy(equipment = newEquipment)
        }
    }

    /** คืน (ท่าที่สร้างจากฟอร์ม, null) หรือ (null, ข้อความผิดพลาด)  base = ท่าเดิมถ้าเป็นการแก้ไข */
    fun validate(base: Exercise? = null): Pair<Exercise?, String?> {
        val n = name.trim()
        val inc = increment.trim().replace(',', '.').toDoubleOrNull()
        val restSec = rest.trim().toIntOrNull()
        val error = when {
            n.isEmpty() -> "กรุณาใส่ชื่อท่า"
            n.length > 60 -> "ชื่อท่ายาวเกินไป"
            primaryGroup == null -> "กรุณาเลือกกลุ่มกล้ามเนื้อหลัก"
            inc == null || !inc.isFinite() || inc <= 0 || inc > 50 -> "น้ำหนักที่เพิ่มต่อรอบต้องมากกว่า 0 และไม่เกิน 50 kg"
            restSec == null || restSec !in 0..900 -> "เวลาพักต้องอยู่ระหว่าง 0–900 วินาที"
            else -> null
        }
        if (error != null) return null to error
        val muscle = targetMuscle.trim().ifEmpty { primaryGroup!!.displayName }
        val secondary = secondaryGroup?.takeIf { it != primaryGroup }
        val exercise = (base ?: Exercise(name = n, targetMuscle = muscle, primaryGroup = primaryGroup!!, defaultIncrementKg = inc!!, defaultRestSeconds = restSec!!))
            .copy(
                name = n, targetMuscle = muscle, primaryGroup = primaryGroup!!, secondaryGroup = secondary,
                equipment = equipment.trim(), defaultIncrementKg = inc!!, defaultRestSeconds = restSec!!,
                formNotes = formNotes.trim(),
            )
        return exercise to null
    }

    companion object {
        fun from(e: Exercise) = ExerciseForm(
            name = e.name, targetMuscle = e.targetMuscle, primaryGroup = e.primaryGroup,
            secondaryGroup = e.secondaryGroup, equipment = e.equipment,
            increment = Format.kg(e.defaultIncrementKg), rest = e.defaultRestSeconds.toString(), formNotes = e.formNotes,
        )
    }
}
