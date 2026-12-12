package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.BodyWeightLog
import kotlin.math.abs

/** จุดค่าเฉลี่ยเคลื่อนที่ของน้ำหนักตัวใน 1 วัน */
data class MovingAveragePoint(
    val epochDay: Long,
    val averageKg: Double,
)

/** จุดข้อมูลสำหรับกราฟน้ำหนักตัว (น้ำหนักรายวัน + ค่าเฉลี่ย 7 วัน) */
data class BodyWeightChartPoint(
    val epochDay: Long,
    val weightKg: Double,
    val movingAvgKg: Double,
)

/** ตัวเลือกช่วงเวลาบนกราฟน้ำหนักตัว */
enum class BodyWeightRange(val label: String, val days: Int?) {
    DAYS_30("30 วัน", 30),
    DAYS_90("90 วัน", 90),
    ALL("ทั้งหมด", null),
}

/** ตรวจและแปลงค่าน้ำหนักตัวที่ผู้ใช้กรอก (20.0..400.0 kg, ทศนิยมไม่เกิน 1 ตำแหน่ง) */
object BodyWeightInput {
    const val MIN_WEIGHT_KG = 20.0
    const val MAX_WEIGHT_KG = 400.0
    private val VALID_PATTERN = Regex("^\\d+(?:[.,]\\d)?$")

    fun isAcceptableText(text: String): Boolean =
        text.length <= 6 && text.all { it.isDigit() || it == '.' || it == ',' }

    fun parse(text: String): Double? {
        val trimmed = text.trim()
        if (!VALID_PATTERN.matches(trimmed)) return null
        val value = trimmed.replace(',', '.').toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() && it in MIN_WEIGHT_KG..MAX_WEIGHT_KG }
    }

    fun validate(text: String): Pair<Double?, String?> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null to "กรุณากรอกน้ำหนักตัว"
        if (!VALID_PATTERN.matches(trimmed)) return null to "กรอกตัวเลขทศนิยมไม่เกิน 1 ตำแหน่ง"
        val value = trimmed.replace(',', '.').toDoubleOrNull()
        if (value == null || !value.isFinite() || value !in MIN_WEIGHT_KG..MAX_WEIGHT_KG) {
            return null to "น้ำหนักต้องอยู่ระหว่าง 20–400 kg"
        }
        return value to null
    }
}

/** ตรรกะคำนวณสถิติน้ำหนักตัว (ฟังก์ชันล้วน ทดสอบได้) */
object BodyWeightStats {

    /**
     * ค่าเฉลี่ยเคลื่อนที่ตามจำนวนวันปฏิทิน ([windowDays] วันย้อนหลังรวมวันนั้น)
     * นับจาก epochDay ไม่ใช่นับตามจำนวนรายการ
     */
    fun movingAverage(logs: List<BodyWeightLog>, windowDays: Int = 7): List<MovingAveragePoint> {
        if (logs.isEmpty() || windowDays <= 0) return emptyList()
        val sorted = logs.sortedBy { it.epochDay }
        val result = ArrayList<MovingAveragePoint>(sorted.size)
        var startIdx = 0
        var sum = 0.0
        for (endIdx in sorted.indices) {
            val current = sorted[endIdx]
            sum += current.weightKg
            val minDay = current.epochDay - (windowDays - 1).toLong()
            while (startIdx <= endIdx && sorted[startIdx].epochDay < minDay) {
                sum -= sorted[startIdx].weightKg
                startIdx++
            }
            val count = endIdx - startIdx + 1
            result.add(MovingAveragePoint(epochDay = current.epochDay, averageKg = sum / count))
        }
        return result
    }

    /**
     * การเปลี่ยนแปลงรายสัปดาห์: ค่าเฉลี่ย 7 วันล่าสุด ลบด้วย ค่าเฉลี่ย 7 วันก่อนหน้านั้น
     * คืน null ถ้าช่วงใดช่วงหนึ่งไม่มีข้อมูล
     */
    fun weeklyChange(logs: List<BodyWeightLog>, todayEpochDay: Long): Double? {
        val currentStart = todayEpochDay - 6L
        val prevStart = todayEpochDay - 13L
        val prevEnd = todayEpochDay - 7L

        val currentLogs = logs.filter { it.epochDay in currentStart..todayEpochDay }
        val prevLogs = logs.filter { it.epochDay in prevStart..prevEnd }
        if (currentLogs.isEmpty() || prevLogs.isEmpty()) return null

        val currentAvg = currentLogs.sumOf { it.weightKg } / currentLogs.size
        val prevAvg = prevLogs.sumOf { it.weightKg } / prevLogs.size
        return currentAvg - prevAvg
    }

    /** ส่วนต่างถึงเป้าหมาย: goal - latest (ค่าติดลบ = ต้องลดน้ำหนัก), null ถ้ายังไม่ตั้งเป้า */
    fun remainingToGoal(latestKg: Double, goalKg: Double?): Double? =
        goalKg?.let { it - latestKg }

    /** true เมื่อแนวโน้มรายสัปดาห์กำลังขยับเข้าหาเป้าหมาย */
    fun isMovingTowardGoal(weeklyChangeKg: Double?, latestKg: Double?, goalKg: Double?): Boolean {
        if (weeklyChangeKg == null || latestKg == null || goalKg == null) return false
        val remaining = remainingToGoal(latestKg, goalKg) ?: return false
        val roundedChange = round1(weeklyChangeKg)
        return when {
            remaining < 0.0 -> roundedChange < 0.0
            remaining > 0.0 -> roundedChange > 0.0
            else -> false
        }
    }

    /** กรองข้อมูลย้อนหลัง [days] วันรวมวันนี้ (null = คืนทั้งหมดเรียงตามวันที่) */
    fun filterRange(logs: List<BodyWeightLog>, todayEpochDay: Long, days: Int?): List<BodyWeightLog> {
        val sorted = logs.sortedBy { it.epochDay }
        if (days == null) return sorted
        if (days <= 0) return emptyList()
        val minDay = todayEpochDay - (days - 1).toLong()
        return sorted.filter { it.epochDay in minDay..todayEpochDay }
    }

    /** สร้างจุดกราฟในช่วงที่เลือก โดยคำนวณค่าเฉลี่ย 7 วันจากข้อมูลทั้งหมดก่อนกรองช่วง */
    fun chartPoints(
        logs: List<BodyWeightLog>,
        todayEpochDay: Long,
        days: Int?,
    ): List<BodyWeightChartPoint> {
        if (logs.isEmpty()) return emptyList()
        val sorted = logs.sortedBy { it.epochDay }
        val averages = movingAverage(sorted, windowDays = 7).associate { it.epochDay to it.averageKg }
        return filterRange(sorted, todayEpochDay, days).map { log ->
            BodyWeightChartPoint(
                epochDay = log.epochDay,
                weightKg = log.weightKg,
                movingAvgKg = averages[log.epochDay] ?: log.weightKg,
            )
        }
    }

    fun round1(value: Double): Double {
        val rounded = Math.round(value * 10.0) / 10.0
        return if (rounded == 0.0) 0.0 else rounded
    }

    fun formatSignedDeltaKg(delta: Double): String {
        val rounded = round1(delta)
        return when {
            rounded > 0.0 -> "+${Format.kg(rounded)} kg"
            rounded < 0.0 -> "−${Format.kg(abs(rounded))} kg"
            else -> "0 kg"
        }
    }
}
