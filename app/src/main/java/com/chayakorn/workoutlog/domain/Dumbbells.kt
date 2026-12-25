package com.chayakorn.workoutlog.domain

/** ตรรกะสำหรับท่าดัมเบล (น้ำหนักบันทึกต่อลูก/ข้างเดียว) */
object Dumbbells {

    const val DEFAULT_INCREMENT_KG = 2.0
    const val OTHER_DEFAULT_INCREMENT_KG = 2.5

    /** ตรวจว่าเป็นท่าดัมเบลหรือไม่ (มีคำว่า "dumbbell" หรือ "ดัมเบล" ไม่สนตัวพิมพ์) */
    fun isDumbbell(equipment: String): Boolean =
        equipment.contains("dumbbell", ignoreCase = true) ||
            equipment.contains("ดัมเบล", ignoreCase = true)

    /** ค่าเพิ่มน้ำหนักเริ่มต้นตามอุปกรณ์: ดัมเบล 2.0 kg, อื่น ๆ 2.5 kg */
    fun defaultIncrement(equipment: String): Double =
        if (isDumbbell(equipment)) DEFAULT_INCREMENT_KG else OTHER_DEFAULT_INCREMENT_KG

    /**
     * ค่าเพิ่มน้ำหนักเมื่อสร้างท่าใหม่สลับจากท่าเดิม:
     * ถ้าเป็นดัมเบลเหมือนกันหรือไม่ใช่เหมือนกัน ใช้ค่าของท่าเดิม; ถ้าต่างกันใช้ค่าเริ่มต้นของอุปกรณ์ใหม่
     * ไม่ได้ระบุอุปกรณ์ใหม่ (ฟอร์มสร้างท่าตอนสลับไม่มีช่องนี้) ใช้ค่าของท่าเดิม
     */
    fun incrementWhenReplacing(
        oldEquipment: String,
        oldIncrementKg: Double,
        newEquipment: String,
    ): Double = if (newEquipment.isBlank() || isDumbbell(oldEquipment) == isDumbbell(newEquipment)) {
        oldIncrementKg
    } else {
        defaultIncrement(newEquipment)
    }
}
