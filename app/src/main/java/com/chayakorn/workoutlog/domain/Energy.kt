package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.CardioIntensity
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.data.SessionSpan
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** เพศสำหรับคำนวณ BMR สูตร Mifflin-St Jeor */
enum class Sex {
    MALE,
    FEMALE,
}

/** พลังงานสุทธิที่ใช้ใน 1 วัน (กิโลแคลอรี, หักพลังงานขณะพัก 1 MET แล้ว) */
data class DayEnergy(
    val epochDay: Long,
    val strengthKcal: Double,
    val cardioKcal: Double,
    /** true เมื่อมีกิจกรรมในวันนั้นที่คำนวณไม่ได้เพราะไม่มีข้อมูลน้ำหนักตัว */
    val missingWeight: Boolean,
) {
    val totalKcal: Double
        get() = strengthKcal + cardioKcal
}

/** ตรรกะคำนวณพลังงานจากเวทเทรนนิง คาร์ดิโอ และ BMR (ฟังก์ชันล้วน ทดสอบได้) */
object Energy {

    /** 2024 Compendium 02054: เวทเทรนนิงทั่วไป (8–15 ครั้งหลายท่า) */
    const val WEIGHT_TRAINING_MET = 3.5

    private const val MILLIS_PER_HOUR = 3_600_000.0
    private const val SESSION_TAIL_CAP_MILLIS = 10L * 60L * 1_000L

    /**
     * ค่า MET อ้างอิง 2024 Adult Compendium of Physical Activities
     * หมายเหตุ: ค่าที่มีเครื่องหมาย * คือค่าที่ประมาณขึ้นเพราะ Compendium ไม่มีรหัสระดับความหนักนั้นโดยตรง
     */
    fun met(type: CardioType, intensity: CardioIntensity): Double = when (type) {
        CardioType.TREADMILL -> when (intensity) {
            CardioIntensity.LIGHT -> 4.8    // 17358
            CardioIntensity.MODERATE -> 6.5 // 12028
            CardioIntensity.HARD -> 9.3     // 12050
        }
        CardioType.WALK -> when (intensity) {
            CardioIntensity.LIGHT -> 3.0    // 17170
            CardioIntensity.MODERATE -> 3.8 // 17190
            CardioIntensity.HARD -> 4.8     // 17200
        }
        CardioType.RUN -> when (intensity) {
            CardioIntensity.LIGHT -> 6.5    // 12028
            CardioIntensity.MODERATE -> 8.5 // 12030
            CardioIntensity.HARD -> 10.5    // 12060
        }
        CardioType.BIKE -> when (intensity) {
            CardioIntensity.LIGHT -> 4.0    // 01214
            CardioIntensity.MODERATE -> 6.0 // 01220
            CardioIntensity.HARD -> 8.0     // 01228
        }
        CardioType.ELLIPTICAL -> when (intensity) {
            CardioIntensity.LIGHT -> 4.0    // * ประมาณ (Compendium ไม่มี)
            CardioIntensity.MODERATE -> 5.0 // 02048
            CardioIntensity.HARD -> 9.0     // 02049
        }
        CardioType.ROWING -> when (intensity) {
            CardioIntensity.LIGHT -> 4.0    // * ประมาณ (Compendium ไม่มี)
            CardioIntensity.MODERATE -> 5.0 // 02071
            CardioIntensity.HARD -> 7.5     // 02072
        }
        CardioType.STAIRS -> when (intensity) {
            CardioIntensity.LIGHT -> 7.0    // * ประมาณ (Compendium ไม่มี)
            CardioIntensity.MODERATE -> 8.0 // * ประมาณ (Compendium ไม่มี)
            CardioIntensity.HARD -> 9.3     // 02065
        }
        CardioType.OTHER -> when (intensity) {
            CardioIntensity.LIGHT -> 4.0    // * ประมาณ (Compendium ไม่มี)
            CardioIntensity.MODERATE -> 5.0 // * ประมาณ (Compendium ไม่มี)
            CardioIntensity.HARD -> 7.3     // 02000
        }
    }

    /** พลังงานสุทธิ (kcal) โดยหักพลังงานขณะพัก 1 MET ออกเพื่อไม่ให้นับซ้ำกับ BMR */
    fun netKcal(met: Double, weightKg: Double, durationMillis: Long): Double {
        if (!met.isFinite() || !weightKg.isFinite() || weightKg <= 0.0 || durationMillis <= 0L) {
            return 0.0
        }
        val netMet = (met - 1.0).coerceAtLeast(0.0)
        return netMet * weightKg * (durationMillis / MILLIS_PER_HOUR)
    }

    /** แคลอรีของคาร์ดิโอ 1 ครั้ง: ใช้ค่าจากเครื่องถ้ามี ไม่งั้นคำนวณจาก MET และน้ำหนักตัว */
    fun cardioKcal(log: CardioLog, weightKg: Double?): Double? {
        log.machineKcal?.let { return it.toDouble().coerceAtLeast(0.0) }
        if (weightKg == null) return null
        val durationMillis = log.durationSeconds.coerceAtLeast(0).toLong() * 1_000L
        return netKcal(met(log.type, log.intensity), weightKg, durationMillis)
    }

    /** ระยะเวลารอบซ้อมเวท (ms) ตัดปลายไม่เกิน 10 นาทีหลังเซ็ตสุดท้ายเพื่อกันกรณีลืมกด Finish */
    fun sessionDurationMillis(span: SessionSpan): Long {
        val cappedEnd = minOf(span.endedAt, (span.lastSetAt ?: span.endedAt) + SESSION_TAIL_CAP_MILLIS)
        return (cappedEnd - span.startedAt).coerceAtLeast(0L)
    }

    /** น้ำหนักตัวล่าสุดในวันที่ [epochDay] หรือก่อนหน้า (คืน null ถ้ายังไม่มีข้อมูล) */
    fun weightOn(epochDay: Long, logs: List<BodyWeightLog>): Double? =
        logs.asSequence()
            .filter { it.epochDay <= epochDay }
            .maxByOrNull { it.epochDay }
            ?.weightKg

    /** อัตราการเผาผลาญพื้นฐาน (BMR, kcal/วัน) ตามสูตร Mifflin-St Jeor */
    fun bmr(
        weightKg: Double?,
        heightCm: Int?,
        birthYear: Int?,
        sex: Sex?,
        currentYear: Int = LocalDate.now().year,
    ): Double? {
        if (weightKg == null || heightCm == null || birthYear == null || sex == null) return null
        val age = currentYear - birthYear
        if (!weightKg.isFinite() || weightKg <= 0.0 || heightCm <= 0 || age < 0) return null
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * age
        return when (sex) {
            Sex.MALE -> base + 5.0
            Sex.FEMALE -> base - 161.0
        }
    }

    /** พลังงานสุทธิรายวันครบทุกวันในช่วง [fromEpochDay]..[toEpochDay] เรียงเก่าไปใหม่ (นับวันตามเวลาเริ่ม) */
    fun daily(
        spans: List<SessionSpan>,
        cardio: List<CardioLog>,
        bodyWeights: List<BodyWeightLog>,
        fromEpochDay: Long,
        toEpochDay: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<DayEnergy> {
        if (fromEpochDay > toEpochDay) return emptyList()

        val spansByDay = spans.groupBy { epochDayOf(it.startedAt, zone) }
        val cardioByDay = cardio.groupBy { epochDayOf(it.startedAt, zone) }
        val sortedWeights = bodyWeights.sortedBy { it.epochDay }

        val result = ArrayList<DayEnergy>((toEpochDay - fromEpochDay + 1L).toInt())
        var weightIdx = 0
        var latestWeight: Double? = null

        for (day in fromEpochDay..toEpochDay) {
            while (weightIdx < sortedWeights.size && sortedWeights[weightIdx].epochDay <= day) {
                latestWeight = sortedWeights[weightIdx].weightKg
                weightIdx++
            }
            val weight = latestWeight
            var strengthKcal = 0.0
            var cardioKcal = 0.0
            var missingWeight = false

            spansByDay[day].orEmpty().forEach { span ->
                val durationMillis = sessionDurationMillis(span)
                if (durationMillis > 0L) {
                    if (weight != null) {
                        strengthKcal += netKcal(WEIGHT_TRAINING_MET, weight, durationMillis)
                    } else {
                        missingWeight = true
                    }
                }
            }

            cardioByDay[day].orEmpty().forEach { log ->
                val kcal = cardioKcal(log, weight)
                if (kcal != null) {
                    cardioKcal += kcal
                } else {
                    missingWeight = true
                }
            }

            result.add(
                DayEnergy(
                    epochDay = day,
                    strengthKcal = strengthKcal,
                    cardioKcal = cardioKcal,
                    missingWeight = missingWeight,
                )
            )
        }
        return result
    }

    private fun epochDayOf(timeMillis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(timeMillis).atZone(zone).toLocalDate().toEpochDay()
}
