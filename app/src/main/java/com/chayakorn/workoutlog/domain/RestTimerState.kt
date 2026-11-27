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

        fun start(seconds: Int, label: String, nowMillis: Long) =
            RestTimerState(nowMillis + seconds * 1000L, seconds, label)
    }
}
