package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.CardioLog
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** นาทีคาร์ดิโอรวมของ 1 สัปดาห์ (เริ่มวันจันทร์ 00:00) */
data class CardioWeek(
    val weekStartMillis: Long,
    val minutes: Int,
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
}
