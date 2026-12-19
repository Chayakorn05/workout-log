package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.Routine

/** คำนวณตารางฝึกถัดไปตามรอบการสลับอัตโนมัติ (A/B/C...) */
object RoutineRotation {

    /**
     * คืนตารางฝึกสำหรับรอบถัดไป
     * - ถ้า [rotation] ว่าง -> คืน [fallback] (ตารางหลักเดิม)
     * - ถ้า [lastRoutineId] อยู่ใน [rotation] -> คืนตัวถัดไป (วนกลับตัวแรกเมื่อถึงตัวสุดท้าย)
     * - ถ้า [lastRoutineId] เป็น null หรือไม่อยู่ใน [rotation] -> คืนตัวแรกของ [rotation]
     */
    fun next(
        rotation: List<Routine>,
        lastRoutineId: Long?,
        fallback: Routine?,
    ): Routine? {
        if (rotation.isEmpty()) return fallback
        if (lastRoutineId == null) return rotation.first()
        val lastIndex = rotation.indexOfFirst { it.id == lastRoutineId }
        if (lastIndex < 0) return rotation.first()
        return rotation[(lastIndex + 1) % rotation.size]
    }

    /** ตารางถัดไปที่ใช้จริง: รอบสลับเริ่มทำงานเมื่อมีอย่างน้อย 2 ตาราง ไม่เช่นนั้นใช้ตารางหลัก [fallback] */
    fun scheduled(rotation: List<Routine>, lastRoutineId: Long?, fallback: Routine?): Routine? =
        next(if (rotation.size >= 2) rotation else emptyList(), lastRoutineId, fallback)

    /** แปลงลำดับในรอบ (เริ่มที่ 1) เป็นตัวอักษร A, B, C... (เกิน 26 ใช้เป็นตัวเลข) */
    fun labelFor(order: Int): String =
        if (order in 1..26) ('A' + (order - 1)).toString() else order.toString()
}
