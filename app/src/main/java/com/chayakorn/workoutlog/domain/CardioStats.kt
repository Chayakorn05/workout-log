package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** นาทีคาร์ดิโอรวมของ 1 สัปดาห์ (เริ่มวันจันทร์ 00:00) */
data class CardioWeek(
    val weekStartMillis: Long,
    val minutes: Int,
)

/** 1 จุดบนกราฟแนวโน้มเพซ (วินาทีต่อกิโลเมตร) */
data class PacePoint(
    val startedAt: Long,
    val secondsPerKm: Int,
)

/** ตรรกะคำนวณสถิติคาร์ดิโอ (ฟังก์ชันล้วน ทดสอบได้) */
object CardioStats {

    /** นาทีคาร์ดิโอรวมทั้งหมด (ปัดลงจากวินาทีรวม) */
    fun totalMinutes(logs: List<CardioLog>): Int {
        val totalSeconds = logs.sumOf { it.durationSeconds.coerceAtLeast(0).toLong() }
        return (totalSeconds / 60L).toInt()
    }

    /** นาทีคาร์ดิโอรวมในสัปดาห์ของ [nowMillis] (จันทร์–อาทิตย์) */
    fun weekMinutes(
        logs: List<CardioLog>,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Int {
        val range = Weeks.weekOf(nowMillis, zone)
        return totalMinutes(logs.filter { it.startedAt >= range.startMillis && it.startedAt < range.endMillis })
    }

    /** นาทีคาร์ดิโอรายสัปดาห์ย้อนหลัง [weeks] สัปดาห์รวมสัปดาห์ปัจจุบัน เรียงเก่าไปใหม่ครบทุกสัปดาห์ */
    fun weeklyMinutes(
        logs: List<CardioLog>,
        weeks: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<CardioWeek> {
        if (weeks <= 0) return emptyList()
        val currentWeek = Weeks.weekOf(nowMillis, zone)
        val currentMonday = Instant.ofEpochMilli(currentWeek.startMillis).atZone(zone).toLocalDate()
        val logsByWeekStart = logs.groupBy { Weeks.weekOf(it.startedAt, zone).startMillis }

        return ((weeks - 1) downTo 0).map { offset ->
            val weekStartMillis = currentMonday.minusWeeks(offset.toLong())
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
            CardioWeek(
                weekStartMillis = weekStartMillis,
                minutes = totalMinutes(logsByWeekStart[weekStartMillis].orEmpty()),
            )
        }
    }

    /** เพซเฉลี่ยเป็นวินาทีต่อกิโลเมตร (คืน null ถ้าระยะทางเป็น null หรือ <= 0) */
    fun paceSecondsPerKm(log: CardioLog): Int? {
        val distanceKm = log.distanceKm ?: return null
        if (!distanceKm.isFinite() || distanceKm <= 0.0 || log.durationSeconds <= 0) return null
        return (log.durationSeconds / distanceKm).roundToInt()
    }

    /**
     * แนวโน้มเพซแยกตามชนิดคาร์ดิโอ เรียงเก่า→ใหม่ (เฉพาะรายการที่มีระยะทาง > 0 และระยะเวลา > 0)
     * ชนิดที่ไม่มีรายการที่มีระยะทางจะไม่รวมอยู่ในผลลัพธ์
     */
    fun paceTrend(logs: List<CardioLog>): Map<CardioType, List<PacePoint>> {
        if (logs.isEmpty()) return emptyMap()
        val byType = logs.groupBy { it.type }
        return buildMap {
            CardioType.entries.forEach { type ->
                val points = byType[type].orEmpty()
                    .mapNotNull { log ->
                        paceSecondsPerKm(log)?.let { pace -> Triple(log.startedAt, log.id, pace) }
                    }
                    .sortedWith(compareBy<Triple<Long, Long, Int>>({ it.first }, { it.second }))
                    .map { PacePoint(startedAt = it.first, secondsPerKm = it.third) }
                if (points.isNotEmpty()) {
                    put(type, points)
                }
            }
        }
    }
}
