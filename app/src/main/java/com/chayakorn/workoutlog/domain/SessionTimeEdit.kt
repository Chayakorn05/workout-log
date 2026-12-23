package com.chayakorn.workoutlog.domain

import java.time.Instant
import java.time.ZoneId

data class SessionTimeEditResult(
    val startedAt: Long?,
    val endedAt: Long?,
    val isNextDay: Boolean,
    val error: String?,
) {
    val durationMillis: Long
        get() = if (startedAt != null && endedAt != null) (endedAt - startedAt).coerceAtLeast(0L) else 0L
}

/** คำนวณและตรวจสอบเวลาเริ่ม–จบของรอบซ้อมที่แก้ไข (pure Kotlin) */
object SessionTimeEdit {

    const val ERROR_END_BEFORE_OR_EQUAL_START = "เวลาจบต้องหลังเวลาเริ่ม"
    const val ERROR_END_IN_FUTURE = "เวลาจบอยู่ในอนาคต"

    /**
     * คำนวณ [startedAt] และ [endedAt] ใหม่โดยคงวันที่เริ่มเดิมไว้
     * ถ้าชั่วโมง:นาทีไม่เปลี่ยนจากเดิมจะคง millis เดิมไว้ (รวมรอบเดิมที่ยาวเกิน 24 ชม. และไม่แตะเวลาจบ)
     */
    fun evaluate(
        originalStartedAt: Long,
        originalEndedAt: Long,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        exactEndMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): SessionTimeEditResult {
        val origStartZdt = Instant.ofEpochMilli(originalStartedAt).atZone(zone)
        val origEndZdt = Instant.ofEpochMilli(originalEndedAt).atZone(zone)
        val startDate = origStartZdt.toLocalDate()

        val startChanged = startHour != origStartZdt.hour || startMinute != origStartZdt.minute
        val newStartedAt = if (!startChanged) {
            originalStartedAt
        } else {
            startDate.atTime(startHour, startMinute).atZone(zone).toInstant().toEpochMilli()
        }

        val newEndedAt = if (exactEndMillis != null) {
            if (exactEndMillis <= newStartedAt) {
                return SessionTimeEditResult(
                    startedAt = newStartedAt,
                    endedAt = null,
                    isNextDay = false,
                    error = ERROR_END_BEFORE_OR_EQUAL_START,
                )
            }
            exactEndMillis
        } else {
            val endChanged = endHour != origEndZdt.hour || endMinute != origEndZdt.minute
            val keepOriginalEnd = !endChanged && originalEndedAt > newStartedAt &&
                (!startChanged || originalEndedAt - newStartedAt >= 60_000L)
            if (!keepOriginalEnd && startHour == endHour && startMinute == endMinute) {
                return SessionTimeEditResult(
                    startedAt = newStartedAt,
                    endedAt = null,
                    isNextDay = false,
                    error = ERROR_END_BEFORE_OR_EQUAL_START,
                )
            }
            if (keepOriginalEnd) {
                originalEndedAt
            } else {
                val wrapsNextDay = endHour < startHour || (endHour == startHour && endMinute < startMinute)
                val endDate = if (wrapsNextDay) startDate.plusDays(1) else startDate
                endDate.atTime(endHour, endMinute).atZone(zone).toInstant().toEpochMilli()
            }
        }

        val endDate = Instant.ofEpochMilli(newEndedAt).atZone(zone).toLocalDate()
        val isNextDay = endDate.isAfter(startDate)

        if (newEndedAt > nowMillis) {
            return SessionTimeEditResult(
                startedAt = newStartedAt,
                endedAt = newEndedAt,
                isNextDay = isNextDay,
                error = ERROR_END_IN_FUTURE,
            )
        }

        return SessionTimeEditResult(
            startedAt = newStartedAt,
            endedAt = newEndedAt,
            isNextDay = isNextDay,
            error = null,
        )
    }

    /** เวลาเซ็ตสุดท้ายที่อยู่ในช่วง [startedAt, endedAt] เดิม (ไม่นับเซ็ตที่เพิ่มย้อนหลังทีหลัง) */
    fun lastSetWithin(
        startedAt: Long,
        endedAt: Long,
        loggedAts: List<Long>,
    ): Long? = loggedAts.asSequence()
        .filter { it in startedAt..endedAt }
        .maxOrNull()
}
