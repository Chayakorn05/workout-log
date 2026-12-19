package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.WorkoutSession

/** ข้อความและตัวเลขที่แสดงบน widget หน้าจอหลัก (คำนวณล้วน ไม่ผูกกับ Android) */
data class WidgetContent(
    val header: String,
    val title: String,
    val progressText: String,
    val goal: Int,
    /** ความยาวแถบความคืบหน้า (ไม่เกิน [goal]) */
    val progress: Int,
    val buttonText: String,
    /** false = ไม่มีตารางให้เริ่ม ปุ่มจะแค่เปิดแอป */
    val canStart: Boolean,
) {
    companion object {
        /**
         * @param scheduled ตารางถัดไปจาก [RoutineRotation.scheduled]
         * @param rotation ตารางในรอบสลับเรียงตามลำดับ
         * @param unfinished รอบที่ซ้อมค้างอยู่ (มาก่อนตารางถัดไปเสมอ)
         * @param unfinishedRoutineName ชื่อตารางของรอบที่ค้าง (null = ตารางถูกลบไปแล้ว)
         */
        fun build(
            scheduled: Routine?,
            rotation: List<Routine>,
            unfinished: WorkoutSession?,
            unfinishedRoutineName: String?,
            sessionsThisWeek: Int,
            weeklyGoal: Int,
        ): WidgetContent {
            val goal = weeklyGoal.coerceAtLeast(1)
            val done = sessionsThisWeek.coerceAtLeast(0)
            val label = rotation.takeIf { it.size >= 2 }
                ?.indexOfFirst { it.id == scheduled?.id }
                ?.takeIf { it >= 0 }
                ?.let { RoutineRotation.labelFor(it + 1) }
            return WidgetContent(
                header = when {
                    unfinished != null -> "ซ้อมค้างอยู่"
                    label != null -> "รอบถัดไป · $label"
                    else -> "รอบถัดไป"
                },
                title = when {
                    unfinished != null -> unfinishedRoutineName ?: "รอบซ้อมที่ยังไม่จบ"
                    else -> scheduled?.name ?: "ยังไม่ได้เลือกตารางฝึก"
                },
                progressText = "สัปดาห์นี้ $done/$goal ครั้ง" + if (done >= goal) " ✓" else "",
                goal = goal,
                progress = done.coerceAtMost(goal),
                buttonText = when {
                    unfinished != null -> "ซ้อมต่อ"
                    scheduled != null -> "เริ่มซ้อม"
                    else -> "เปิดแอป"
                },
                canStart = unfinished != null || scheduled != null,
            )
        }
    }
}
