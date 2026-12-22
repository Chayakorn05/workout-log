package com.chayakorn.workoutlog.domain

/**
 * สถานะของตัวจับเวลาพัก เก็บเป็น "เวลาที่จะครบ" (ไม่ใช่ตัวนับถอยหลัง)
 * จึงแม่นยำเสมอ แม้แอปถูกพักหรือถูกปิดไปแล้วเปิดใหม่
 */
data class RestTimerState(
    val endAtMillis: Long,
    val totalSeconds: Int,
    val label: String,
) {
    fun remainingMillis(nowMillis: Long): Long = (endAtMillis - nowMillis).coerceAtLeast(0)

    fun isFinished(nowMillis: Long): Boolean = nowMillis >= endAtMillis

    /** ครบเวลาไปนานแล้ว (เช่น เปิดแอปใหม่ทีหลัง) */
    fun isStale(nowMillis: Long): Boolean = nowMillis - endAtMillis > STALE_AFTER_MILLIS

    /** alarm มาช้า แต่ยังไม่ช้าเกินกว่าจะมีประโยชน์ */
    fun isWorthAlerting(nowMillis: Long): Boolean = nowMillis - endAtMillis <= LATE_ALERT_LIMIT_MILLIS

    /** สัดส่วนเวลาที่เหลือ 0..1 สำหรับแถบความคืบหน้า */
    fun fractionRemaining(nowMillis: Long): Float =
        (remainingMillis(nowMillis).toFloat() / (totalSeconds * 1000f)).coerceIn(0f, 1f)

    /** ปรับเวลา ±วินาที  คืน null ถ้าปรับแล้วหมดเวลาพอดีหรือเลยไปแล้ว */
    fun adjustedBy(seconds: Int, nowMillis: Long): RestTimerState? {
        val newEnd = endAtMillis + seconds * 1000L
        if (newEnd <= nowMillis) return null
        return copy(endAtMillis = newEnd, totalSeconds = (totalSeconds + seconds).coerceAtLeast(1))
    }

    companion object {
        /** เวลาพักของเซ็ต Warm-up (สั้นกว่าเวลาพักของท่า) */
        const val WARMUP_REST_SECONDS = 60
        const val ADJUST_STEP_SECONDS = 15

        /** เอาติ๊กออกแล้วติ๊กใหม่ภายในเวลานี้ = แก้เลขที่พิมพ์ผิด ไม่ใช่เพิ่งทำเซ็ตเสร็จ */
        const val CORRECTION_WINDOW_MILLIS = 30_000L

        /** ครบเวลาไปนานเกินนี้แล้ว ไม่แสดงตัวจับเวลาในแอปอีก */
        const val STALE_AFTER_MILLIS = 60_000L

        /** ระบบปลุกช้า (เช่น โหมดประหยัดแบต) แต่ไม่เกินเวลานี้ ยังแจ้งเตือนให้ */
        const val LATE_ALERT_LIMIT_MILLIS = 10 * 60_000L

        /** ติ๊กเซ็ตนี้ต้องเริ่มจับเวลาพักใหม่ไหม (undoneAtMillis = เวลาที่เอาติ๊กออกล่าสุด, null = ไม่เคย) */
        fun shouldStartRest(undoneAtMillis: Long?, nowMillis: Long): Boolean =
            undoneAtMillis == null || nowMillis - undoneAtMillis > CORRECTION_WINDOW_MILLIS

        fun start(seconds: Int, label: String, nowMillis: Long) =
            RestTimerState(nowMillis + seconds * 1000L, seconds, label)
    }
}
