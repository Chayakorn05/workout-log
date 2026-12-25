package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * สรุปภาพรวมหน้า Analytics ตามช่วงเวลาที่เลือก
 * (หากกำหนดจำนวนสัปดาห์จะเทียบ Volume กับช่วงก่อนหน้าที่มีจำนวนสัปดาห์เท่ากันเมื่อมีข้อมูลครบช่วง)
 */
data class AnalyticsSummary(
    val sessions: Int = 0,
    val avgPerWeek: Double = 0.0,
    val volumeKg: Double = 0.0,
    val volumeChangePercent: Double? = null,
    val prCount: Int = 0,
) {
    companion object {
        const val DEFAULT_WEEKS = 12

        fun from(
            workingSets: List<WorkingSetRecordRow>,
            finishedSessions: List<WorkoutSession>,
            nowMillis: Long,
            weeks: Int? = DEFAULT_WEEKS,
            zone: ZoneId = ZoneId.systemDefault(),
        ): AnalyticsSummary {
            if (weeks != null && weeks <= 0) return AnalyticsSummary()

            val currentWeek = Weeks.weekOf(nowMillis, zone)
            val currentMonday = Instant.ofEpochMilli(currentWeek.startMillis).atZone(zone).toLocalDate()
            val windowEnd = currentWeek.endMillis
            val working = workingSets.filter { !it.set.isWarmup }

            if (weeks == null) {
                val finishedInWindow = finishedSessions.filter {
                    it.endedAt != null && it.startedAt < windowEnd
                }
                val sessionsInWindow = finishedInWindow.size
                val spanWeeks = finishedInWindow.minOfOrNull { it.startedAt }?.let { first ->
                    val firstMonday = Instant.ofEpochMilli(Weeks.weekOf(first, zone).startMillis)
                        .atZone(zone)
                        .toLocalDate()
                    (ChronoUnit.WEEKS.between(firstMonday, currentMonday) + 1L).coerceAtLeast(1L)
                } ?: 1L
                val avgPerWeek = sessionsInWindow.toDouble() / spanWeeks
                val currentVolume = WorkoutMath.totalVolume(
                    working.filter { it.sessionStartedAt < windowEnd }.map { it.set }
                )
                val prCount = countPrEvents(
                    working = working.filter { !it.sessionIsDeload },
                    windowStart = null,
                    windowEnd = windowEnd,
                )
                return AnalyticsSummary(
                    sessions = sessionsInWindow,
                    avgPerWeek = avgPerWeek,
                    volumeKg = currentVolume,
                    volumeChangePercent = null,
                    prCount = prCount,
                )
            }

            val windowStart = currentMonday.minusWeeks((weeks - 1).toLong())
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val prevStartDate = currentMonday.minusWeeks((weeks * 2 - 1).toLong())
            val prevWindowStart = prevStartDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val prevFirstWeekEnd = prevStartDate.plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val prevWindowEnd = windowStart

            val sessionsInWindow = finishedSessions.count {
                it.endedAt != null && it.startedAt >= windowStart && it.startedAt < windowEnd
            }
            val avgPerWeek = sessionsInWindow.toDouble() / weeks

            val currentVolume = WorkoutMath.totalVolume(
                working.filter { it.sessionStartedAt >= windowStart && it.sessionStartedAt < windowEnd }
                    .map { it.set }
            )
            val prevVolume = WorkoutMath.totalVolume(
                working.filter { it.sessionStartedAt >= prevWindowStart && it.sessionStartedAt < prevWindowEnd }
                    .map { it.set }
            )
            // เทียบ % เฉพาะเมื่อข้อมูล working set แรกสุดเริ่มภายในสัปดาห์แรกของช่วงก่อนหน้า (มีข้อมูลครบช่วง)
            val earliestWorkingAt = working.minOfOrNull { it.sessionStartedAt }
            val volumeChangePercent = if (
                prevVolume > 0.0 &&
                earliestWorkingAt != null &&
                earliestWorkingAt < prevFirstWeekEnd
            ) {
                ((currentVolume - prevVolume) / prevVolume) * 100.0
            } else {
                null
            }

            val prCount = countPrEvents(
                working = working.filter { !it.sessionIsDeload },
                windowStart = windowStart,
                windowEnd = windowEnd,
            )

            return AnalyticsSummary(
                sessions = sessionsInWindow,
                avgPerWeek = avgPerWeek,
                volumeKg = currentVolume,
                volumeChangePercent = volumeChangePercent,
                prCount = prCount,
            )
        }

        /**
         * นับจำนวน PR ในช่วง [windowStart, windowEnd) (ถ้า [windowStart] เป็น null นับทั้งหมดก่อน [windowEnd]):
         * ใช้กติกาเดียวกับ [PrTracker] และ [HomeStats.latestPr] โดยนับสูงสุด 1 PR ต่อท่าต่อ 1 รอบการซ้อม
         */
        internal fun countPrEvents(
            working: List<WorkingSetRecordRow>,
            windowStart: Long?,
            windowEnd: Long,
        ): Int {
            if (working.isEmpty()) return 0
            var count = 0

            working.groupBy { it.set.exerciseId }.values.forEach { exerciseRows ->
                val sorted = exerciseRows.sortedWith(
                    compareBy<WorkingSetRecordRow>(
                        { it.sessionStartedAt },
                        { it.set.sessionId },
                        { it.set.setOrder },
                        { it.set.loggedAt },
                        { it.set.id },
                    )
                )
                val tracker = PrTracker()
                var currentSessionId: Long? = null
                val prSessionIds = HashSet<Long>()

                for (row in sorted) {
                    if (row.set.sessionId != currentSessionId) {
                        currentSessionId = row.set.sessionId
                        tracker.startSession()
                    }
                    if (tracker.offer(row.set) != null) {
                        val inWindow = (windowStart == null || row.sessionStartedAt >= windowStart) &&
                            row.sessionStartedAt < windowEnd
                        if (inWindow && prSessionIds.add(row.set.sessionId)) {
                            count++
                        }
                    }
                }
            }

            return count
        }
    }
}
