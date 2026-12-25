package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.BodyMeasurement
import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkoutSession
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** ประเภทไฟล์ CSV ที่ส่งออกได้ */
enum class CsvExportType(val filePrefix: String, val unitLabel: String) {
    SETS("workout-sets", "เซ็ต"),
    CARDIO("workout-cardio", "ครั้ง"),
    BODY("workout-body", "ค่า"),
}

/** ช่องข้อมูล CSV พร้อมตัวระบุว่าเป็นข้อความที่ผู้ใช้กรอกเองหรือไม่ (เพื่อกันสูตร Excel) */
data class CsvCell(val value: String, val userText: Boolean = false)

/** ตัวเข้ารหัสไฟล์ CSV แบบล้วน (UTF-8 BOM, comma, CRLF, กันสูตร Excel) */
object CsvExport {

    const val UTF8_BOM = "\uFEFF"
    private const val CRLF = "\r\n"

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    fun fileName(type: CsvExportType, date: LocalDate): String =
        "${type.filePrefix}-${date.format(DATE_FORMATTER)}.csv"

    /** ปัดไม่เกิน 2 ตำแหน่ง ไม่มีศูนย์ท้าย ใช้จุดทศนิยมและเลขอารบิกเสมอ */
    fun formatNumber(value: Double): String {
        if (!value.isFinite()) return ""
        val scaled = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (scaled.compareTo(BigDecimal.ZERO) == 0) "0" else scaled.toPlainString()
    }

    /** เติม ' หน้าข้อความที่ขึ้นต้นด้วยอักขระสูตรของ Excel (= + - @ tab CR) */
    fun sanitizeFormula(text: String): String {
        if (text.isEmpty()) return text
        val first = text[0]
        return if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            "'$text"
        } else {
            text
        }
    }

    /** Escape ช่อง CSV ตามมาตรฐาน RFC 4180 และกันสูตรเมื่อเป็นข้อความจากผู้ใช้ */
    fun escapeField(raw: String, isUserText: Boolean = false): String {
        val text = if (isUserText) sanitizeFormula(raw) else raw
        val needsQuotes = text.any { it == ',' || it == '"' || it == '\r' || it == '\n' }
        return if (needsQuotes) {
            "\"${text.replace("\"", "\"\"")}\""
        } else {
            text
        }
    }

    fun encode(headers: List<String>, rows: List<List<CsvCell>>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(headers.joinToString(",") { escapeField(it, isUserText = false) })
        sb.append(CRLF)
        for (row in rows) {
            sb.append(row.joinToString(",") { escapeField(it.value, isUserText = it.userText) })
            sb.append(CRLF)
        }
        return sb.toString()
    }

    /**
     * สร้าง CSV เซ็ตการซ้อมเวท (1 แถวต่อเซ็ต เฉพาะรอบที่จบแล้ว)
     * เรียงรอบเก่าไปใหม่ แล้วตามลำดับที่เล่นจริง (loggedAt แรกสุดของท่าในรอบนั้น แล้ว setOrder)
     */
    fun encodeSets(
        sessions: List<WorkoutSession>,
        setLogs: List<SetLog>,
        exercises: List<Exercise>,
        routines: List<Routine>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<String, Int> {
        val headers = listOf(
            "วันที่",
            "เริ่มซ้อม",
            "ตาราง",
            "ท่า",
            "กล้ามเนื้อ",
            "เซ็ต",
            "Warm-up",
            "น้ำหนัก (kg)",
            "ครั้ง",
            "RIR",
            "Volume (kg)",
            "e1RM (kg)",
            "deload",
            "โน้ตเซ็ต",
            "โน้ตรอบ",
        )
        val exerciseById = exercises.associateBy { it.id }
        val routineById = routines.associateBy { it.id }
        val setsBySession = setLogs.groupBy { it.sessionId }
        val finishedSessions = sessions
            .filter { it.endedAt != null }
            .sortedWith(compareBy({ it.startedAt }, { it.id }))

        val rows = ArrayList<List<CsvCell>>()
        for (session in finishedSessions) {
            val sessionSets = setsBySession[session.id].orEmpty()
            if (sessionSets.isEmpty()) continue

            val zonedStart = Instant.ofEpochMilli(session.startedAt).atZone(zone)
            val dateText = zonedStart.format(DATE_FORMATTER)
            val timeText = zonedStart.format(TIME_FORMATTER)
            val routineName = session.routineId?.let { routineById[it]?.name } ?: HistoryFilter.DELETED_ROUTINE_LABEL
            val deloadText = if (session.isDeload) "ใช่" else ""

            val orderedSets = sessionSets
                .groupBy { it.exerciseId }
                .entries
                .sortedWith(
                    compareBy(
                        { entry -> entry.value.minOf { it.loggedAt } },
                        { entry -> entry.key },
                    )
                )
                .flatMap { entry ->
                    entry.value.sortedWith(compareBy({ it.setOrder }, { it.loggedAt }, { it.id }))
                }

            for (set in orderedSets) {
                val exercise = exerciseById[set.exerciseId]
                val rirText = set.rir?.let { if (it >= 3.0) "3+" else formatNumber(it) }.orEmpty()
                val volumeText = if (set.isWarmup) "" else formatNumber(set.weightKg * set.reps)
                val e1rmText = WorkoutMath.e1rm(set)?.let(::formatNumber).orEmpty()
                rows += listOf(
                    CsvCell(dateText),
                    CsvCell(timeText),
                    CsvCell(routineName, userText = true),
                    CsvCell(exercise?.name.orEmpty(), userText = true),
                    CsvCell(exercise?.targetMuscle.orEmpty(), userText = true),
                    CsvCell(set.setOrder.toString()),
                    CsvCell(if (set.isWarmup) "ใช่" else ""),
                    CsvCell(formatNumber(set.weightKg)),
                    CsvCell(set.reps.toString()),
                    CsvCell(rirText),
                    CsvCell(volumeText),
                    CsvCell(e1rmText),
                    CsvCell(deloadText),
                    CsvCell(set.note, userText = true),
                    CsvCell(session.notes, userText = true),
                )
            }
        }
        return encode(headers, rows) to rows.size
    }

    /** สร้าง CSV คาร์ดิโอ (เก่าไปใหม่) */
    fun encodeCardio(
        cardioLogs: List<CardioLog>,
        bodyWeights: List<BodyWeightLog>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<String, Int> {
        val headers = listOf(
            "วันที่",
            "เวลา",
            "ประเภท",
            "นาที",
            "ความหนัก",
            "ระยะ (km)",
            "ชีพจร",
            "kcal",
            "โน้ต",
        )
        val sortedLogs = cardioLogs.sortedWith(compareBy({ it.startedAt }, { it.id }))
        val rows = sortedLogs.map { log ->
            val zoned = Instant.ofEpochMilli(log.startedAt).atZone(zone)
            val epochDay = zoned.toLocalDate().toEpochDay()
            val dayWeight = Energy.weightOn(epochDay, bodyWeights)
            val kcalText = Energy.cardioKcal(log, dayWeight)?.roundToInt()?.toString().orEmpty()
            val minutes = log.durationSeconds.coerceAtLeast(0) / 60.0
            listOf(
                CsvCell(zoned.format(DATE_FORMATTER)),
                CsvCell(zoned.format(TIME_FORMATTER)),
                CsvCell(log.type.displayName, userText = true),
                CsvCell(formatNumber(minutes)),
                CsvCell(log.intensity.displayName),
                CsvCell(log.distanceKm?.let(::formatNumber).orEmpty()),
                CsvCell(log.avgHeartRate?.toString().orEmpty()),
                CsvCell(kcalText),
                CsvCell(log.note, userText = true),
            )
        }
        return encode(headers, rows) to rows.size
    }

    /** สร้าง CSV ร่างกาย (รวมน้ำหนักตัวและสัดส่วน เรียงตามวันที่เก่าไปใหม่) */
    fun encodeBody(
        bodyWeights: List<BodyWeightLog>,
        measurements: List<BodyMeasurement>,
    ): Pair<String, Int> {
        val headers = listOf("วันที่", "รายการ", "ค่า", "หน่วย")
        data class BodyRow(val epochDay: Long, val kindOrder: Int, val typeOrder: Int, val cells: List<CsvCell>)

        val combined = ArrayList<BodyRow>(bodyWeights.size + measurements.size)
        for (w in bodyWeights) {
            combined += BodyRow(
                epochDay = w.epochDay,
                kindOrder = 0,
                typeOrder = 0,
                cells = listOf(
                    CsvCell(LocalDate.ofEpochDay(w.epochDay).format(DATE_FORMATTER)),
                    CsvCell("น้ำหนักตัว"),
                    CsvCell(formatNumber(w.weightKg)),
                    CsvCell("kg"),
                ),
            )
        }
        for (m in measurements) {
            combined += BodyRow(
                epochDay = m.epochDay,
                kindOrder = 1,
                typeOrder = m.type.ordinal,
                cells = listOf(
                    CsvCell(LocalDate.ofEpochDay(m.epochDay).format(DATE_FORMATTER)),
                    CsvCell(m.type.label),
                    CsvCell(formatNumber(m.valueCm)),
                    CsvCell("cm"),
                ),
            )
        }
        val rows = combined
            .sortedWith(compareBy({ it.epochDay }, { it.kindOrder }, { it.typeOrder }))
            .map { it.cells }
        return encode(headers, rows) to rows.size
    }
}
