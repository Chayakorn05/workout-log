package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetDraft
import com.chayakorn.workoutlog.data.SetLog

/** 1 แถวที่กู้คืนได้ (ยังไม่มีป้าย/Ghost Text) */
data class RestoredRow(
    val isWarmup: Boolean,
    val weight: String,
    val reps: String,
    val rir: Double?,
    val loggedSetId: Long?,
)

/**
 * รวม draft ที่บันทึกไว้กับเซ็ตที่บันทึกจริงใน DB ของท่าหนึ่ง
 *  - SetLog เป็นข้อมูลจริง: แถวที่ติ๊กแล้วใช้ค่าจาก SetLog เสมอ
 *  - draft ที่อ้าง SetLog ที่ไม่มีแล้ว (ถูกยกเลิก) กลายเป็นแถวที่ยังไม่ติ๊ก
 *  - SetLog ที่ไม่มี draft อ้างถึง (เช่น แอปถูกปิดก่อนบันทึก draft) ต่อท้าย
 * คืน null ถ้าไม่มี draft ของท่านี้ (ให้สร้างแถวเริ่มต้นตามปกติ)
 */
object DraftRestore {

    fun merge(drafts: List<SetDraft>, logged: List<SetLog>): List<RestoredRow>? {
        if (drafts.isEmpty()) return null
        val loggedById = logged.associateBy { it.id }
        val used = mutableSetOf<Long>()

        val rows = drafts.sortedBy { it.position }.map { d ->
            val set = d.loggedSetId?.let(loggedById::get)
            if (set != null && used.add(set.id)) fromLog(set)
            else RestoredRow(d.isWarmup, d.weightText, d.repsText, d.rir, loggedSetId = null)
        }
        val missing = logged.filter { it.id !in used }.sortedBy { it.setOrder }.map(::fromLog)
        return rows + missing
    }

    private fun fromLog(set: SetLog) = RestoredRow(
        isWarmup = set.isWarmup,
        weight = Format.kg(set.weightKg),
        reps = set.reps.toString(),
        rir = set.rir,
        loggedSetId = set.id,
    )
}
