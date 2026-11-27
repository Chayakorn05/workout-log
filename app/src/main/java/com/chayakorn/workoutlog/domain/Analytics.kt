package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithGroup
import com.chayakorn.workoutlog.data.SetWithSessionTime

/** 1 จุดบนกราฟ e1RM = ค่าดีที่สุดของรอบนั้น */
data class E1rmPoint(
    val sessionStartedAt: Long,
    val e1rm: Double,
    /** เซ็ตที่ให้ e1RM สูงสุดในรอบนั้น */
    val bestSet: SetLog,
)

/** สถานะเทียบกับเป้า 10–20 Effective Sets ต่อสัปดาห์ */
enum class VolumeStatus(val label: String) {
    BELOW("ต่ำกว่าเป้า"),
    WITHIN("ตามเป้า"),
    ABOVE("เกินเป้า"),
}

data class MuscleVolume(val group: MuscleGroup, val effectiveSets: Double) {
    val status: VolumeStatus
        get() = when {
            effectiveSets < Analytics.WEEKLY_TARGET_MIN -> VolumeStatus.BELOW
            effectiveSets > Analytics.WEEKLY_TARGET_MAX -> VolumeStatus.ABOVE
            else -> VolumeStatus.WITHIN
        }
}

/** ตรรกะหน้า Analytics (requirement ข้อ 3.6) */
object Analytics {

    const val WEEKLY_TARGET_MIN = 10.0
    const val WEEKLY_TARGET_MAX = 20.0

    /** เซ็ตที่ท่านั้นเป็นกลุ่มรอง นับเป็นครึ่งเซ็ต */
    const val SECONDARY_WEIGHT = 0.5

    /** แปลงเซ็ตทั้งหมดของท่าเป็นจุดบนกราฟ (1 จุดต่อรอบ) เรียงตามเวลา  รอบที่คำนวณ e1RM ไม่ได้ (ทุกเซ็ต > 12 ครั้ง) ถูกข้าม */
    fun e1rmTrend(rows: List<SetWithSessionTime>): List<E1rmPoint> =
        rows.groupBy { it.sessionStartedAt }
            .mapNotNull { (time, list) ->
                list.mapNotNull { row -> WorkoutMath.e1rm(row.set)?.let { it to row.set } }
                    .maxByOrNull { it.first }
                    ?.let { (e1rm, set) -> E1rmPoint(time, e1rm, set) }
            }
            .sortedBy { it.sessionStartedAt }

    /**
     * Effective Sets ต่อกลุ่มกล้ามเนื้อ: กลุ่มหลัก = 1 เซ็ต, กลุ่มรอง = 0.5 เซ็ต
     * @param alwaysShow กลุ่มที่ต้องแสดงแม้เป็น 0 (เช่น กลุ่มที่อยู่ในตารางหลัก)
     * ผลลัพธ์เรียงตามลำดับใน enum MuscleGroup
     */
    fun weeklyEffectiveSets(rows: List<SetWithGroup>, alwaysShow: Set<MuscleGroup> = emptySet()): List<MuscleVolume> {
        val totals = mutableMapOf<MuscleGroup, Double>()
        rows.filter { WorkoutMath.isEffective(it.set) }.forEach { row ->
            totals.merge(row.primaryGroup, 1.0, Double::plus)
            row.secondaryGroup?.takeIf { it != row.primaryGroup }?.let { totals.merge(it, SECONDARY_WEIGHT, Double::plus) }
        }
        return MuscleGroup.entries
            .filter { it in alwaysShow || (totals[it] ?: 0.0) > 0 }
            .map { MuscleVolume(it, totals[it] ?: 0.0) }
    }

    /** การเปลี่ยนแปลงของ e1RM จากจุดแรกถึงจุดล่าสุด (null ถ้ามีไม่ถึง 2 จุด) */
    fun e1rmChange(points: List<E1rmPoint>): Double? =
        if (points.size < 2) null else points.last().e1rm - points.first().e1rm
}
