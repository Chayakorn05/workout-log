package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import java.time.Instant
import java.time.ZoneId

/**
 * สรุปภาพรวมหน้า Analytics (12 สัปดาห์ล่าสุดเทียบกับ 12 สัปดาห์ก่อนหน้า)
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
        private const val EPSILON = 1e-9

        fun from(
            workingSets: List<WorkingSetRecordRow>,
            finishedSessions: List<WorkoutSession>,
            nowMillis: Long,
            weeks: Int = DEFAULT_WEEKS,
            zone: ZoneId = ZoneId.systemDefault(),
        ): AnalyticsSummary {
            if (weeks <= 0) return AnalyticsSummary()

            val currentWeek = Weeks.weekOf(nowMillis, zone)
            val currentMonday = Instant.ofEpochMilli(currentWeek.startMillis).atZone(zone).toLocalDate()
            val windowStart = currentMonday.minusWeeks((weeks - 1).toLong())
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val windowEnd = currentWeek.endMillis
            val prevWindowStart = currentMonday.minusWeeks((weeks * 2 - 1).toLong())
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val prevWindowEnd = windowStart

            val sessionsInWindow = finishedSessions.count {
                it.endedAt != null && it.startedAt >= windowStart && it.startedAt < windowEnd
            }
            val avgPerWeek = sessionsInWindow.toDouble() / weeks

            val working = workingSets.filter { !it.set.isWarmup }
            val currentVolume = WorkoutMath.totalVolume(
                working.filter { it.sessionStartedAt >= windowStart && it.sessionStartedAt < windowEnd }
                    .map { it.set }
            )
            val prevVolume = WorkoutMath.totalVolume(
                working.filter { it.sessionStartedAt >= prevWindowStart && it.sessionStartedAt < prevWindowEnd }
                    .map { it.set }
            )
            val volumeChangePercent = if (prevVolume > 0.0) {
                ((currentVolume - prevVolume) / prevVolume) * 100.0
            } else {
                null
            }

            val prCount = countPrEvents(working.filter { !it.sessionIsDeload }, windowStart, windowEnd)

            return AnalyticsSummary(
                sessions = sessionsInWindow,
                avgPerWeek = avgPerWeek,
                volumeKg = currentVolume,
                volumeChangePercent = volumeChangePercent,
                prCount = prCount,
            )
        }

        /**
         * นับจำนวน PR ในช่วง [windowStart, windowEnd):
         * ใช้กฎเดียวกับ HomeStats.latestPr (e1RM สูงกว่าทุกเซ็ตก่อนหน้าของท่าเดียวกัน, ไม่นับรอบแรกของท่า)
         * และนับสูงสุด 1 PR ต่อท่าต่อ 1 รอบการซ้อม
         */
        private fun countPrEvents(
            working: List<WorkingSetRecordRow>,
            windowStart: Long,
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
                val firstSessionId = sorted.first().set.sessionId
                var bestE1rmSoFar: Double? = null
                val prSessionIds = HashSet<Long>()

                for (row in sorted) {
                    val e1rm = WorkoutMath.e1rm(row.set) ?: continue
                    if (row.set.sessionId == firstSessionId) {
                        if (bestE1rmSoFar == null || e1rm > bestE1rmSoFar) {
                            bestE1rmSoFar = e1rm
                        }
                    } else {
                        val prev = bestE1rmSoFar
                        if (prev == null) {
                            bestE1rmSoFar = e1rm
                        } else if (e1rm > prev + EPSILON) {
                            bestE1rmSoFar = e1rm
                            if (row.sessionStartedAt in windowStart until windowEnd &&
                                prSessionIds.add(row.set.sessionId)
                            ) {
                                count++
                            }
                        }
                    }
                }
            }

            return count
        }
    }
}
