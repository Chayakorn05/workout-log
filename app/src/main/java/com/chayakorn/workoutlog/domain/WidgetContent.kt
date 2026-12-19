package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.WorkoutSession

/** ข้อความและตัวเลขที่แสดงบน widget หน้าจอหลัก (คำนวณล้วน ไม่ผูกกับ Android) */
data class WidgetContent(
    val header: String,
    /** หัวข้อของแบบแถวเดียว: รวมจำนวนครั้งไว้ด้วย */
    val compactHeader: String,
    /** หัวข้อของแบบแถวเดียวที่แคบมาก */
    val narrowHeader: String,
    val title: String,
    /** เช่น "14 ท่า · ~62 นาที" (ว่าง = ไม่แสดง) */
    val meta: String,
    /** แถบ จ–อา */
    val days: List<WeekDayStatus>,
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
         * @param exerciseCount จำนวนท่าของตารางที่แสดงอยู่
         * @param estimatedMinutes เวลาซ้อมโดยประมาณของตารางที่แสดงอยู่ (0 = ไม่รู้)
         */
        fun build(
            scheduled: Routine?,
            rotation: List<Routine>,
            unfinished: WorkoutSession?,
            unfinishedRoutineName: String?,
            exerciseCount: Int,
            estimatedMinutes: Int,
            days: List<WeekDayStatus>,
            sessionsThisWeek: Int,
            weeklyGoal: Int,
        ): WidgetContent {
            val goal = weeklyGoal.coerceAtLeast(1)
            val done = sessionsThisWeek.coerceAtLeast(0)
            val label = rotation.takeIf { it.size >= 2 }
                ?.indexOfFirst { it.id == scheduled?.id }
                ?.takeIf { it >= 0 }
                ?.let { RoutineRotation.labelFor(it + 1) }
            val count = "$done/$goal ครั้ง" + if (done >= goal) " ✓" else ""
            val header = when {
                unfinished != null -> "ซ้อมค้างอยู่"
                label != null -> "รอบถัดไป · $label"
                else -> "รอบถัดไป"
            }
            return WidgetContent(
                header = header,
                compactHeader = "$header · $count",
                narrowHeader = when {
                    unfinished != null -> header
                    label != null -> "$label · $count"
                    else -> count
                },
                meta = listOfNotNull(
                    "$exerciseCount ท่า".takeIf { exerciseCount > 0 },
                    "~$estimatedMinutes นาที".takeIf { estimatedMinutes > 0 },
                ).joinToString(" · "),
                days = days,
                title = when {
                    unfinished != null -> unfinishedRoutineName ?: "รอบซ้อมที่ยังไม่จบ"
                    else -> scheduled?.name ?: "ยังไม่ได้เลือกตารางฝึก"
                },
                progressText = "สัปดาห์นี้ $count",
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
