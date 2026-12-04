package com.chayakorn.workoutlog.domain

import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * ผลการคำนวณแผ่นน้ำหนักต่อ 1 ข้างของบาร์เบล
 *
 * - [plates] น้ำหนักแผ่นต่อข้าง เรียงจากหนักไปเบา (kg)
 * - [remainderKg] น้ำหนักส่วนต่างต่อทั้งบาร์ที่ใส่แผ่นไม่ได้ (kg):
 *   0.0 = พอดี, > 0.0 = มีเศษที่แผ่นที่มีใส่เพิ่มไม่ได้,
 *   < 0.0 = น้ำหนักรวมต่ำกว่าบาร์ (plates จะว่าง และค่าติดลบคือจำนวน kg ที่เบากว่าบาร์)
 * - [isBarOnly] true เมื่อน้ำหนักรวมเท่ากับน้ำหนักบาร์เปล่าพอดี
 */
data class PlateResult(
    val plates: List<Double>,
    val remainderKg: Double,
    val isBarOnly: Boolean,
) {
    /** น้ำหนักเป้าหมายต่ำกว่าน้ำหนักบาร์เปล่า */
    val isBelowBar: Boolean get() = remainderKg < 0.0
}

/** คำนวณแผ่นน้ำหนักต่อข้างแบบ greedy สำหรับบาร์เบล */
object PlateCalculator {
    const val DEFAULT_BAR_KG = 20.0
    val DEFAULT_PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)

    fun perSide(
        totalKg: Double,
        barKg: Double = DEFAULT_BAR_KG,
        plates: List<Double> = DEFAULT_PLATES,
    ): PlateResult {
        if (!totalKg.isFinite() || !barKg.isFinite()) {
            return PlateResult(plates = emptyList(), remainderKg = 0.0, isBarOnly = false)
        }
        val diff = round2(totalKg - barKg)
        if (diff < 0.0) {
            // ต่ำกว่าบาร์: คืน plates ว่าง และ remainderKg ติดลบ (เบากว่าบาร์กี่ kg)
            return PlateResult(plates = emptyList(), remainderKg = diff, isBarOnly = false)
        }
        if (diff == 0.0) {
            return PlateResult(plates = emptyList(), remainderKg = 0.0, isBarOnly = true)
        }

        val sortedPlates = plates.filter { it.isFinite() && it > 0.0 }.sortedDescending()
        val chosen = mutableListOf<Double>()
        var remaining = diff
        for (plate in sortedPlates) {
            // ใส่แผ่นเท่ากันทั้ง 2 ข้าง 1 คู่ = plate * 2 kg
            val pairKg = plate * 2.0
            while (remaining + EPSILON >= pairKg) {
                chosen += plate
                remaining = round2(remaining - pairKg).coerceAtLeast(0.0)
            }
        }
        return PlateResult(
            plates = chosen,
            remainderKg = remaining,
            isBarOnly = false,
        )
    }

    /** ข้อความสรุปแผ่นต่อข้างสำหรับแสดงผล */
    fun formatSidePlates(result: PlateResult, barKg: Double = DEFAULT_BAR_KG): String = when {
        result.isBelowBar -> "ต่ำกว่าน้ำหนักบาร์ (${Format.kg(barKg)} kg)"
        result.isBarOnly -> "บาร์เปล่า"
        result.plates.isEmpty() -> "บาร์เปล่า (ใส่แผ่นไม่ได้อีก ${Format.kg(result.remainderKg)} kg)"
        else -> {
            val sideText = "ข้างละ " + result.plates.joinToString(" + ", transform = Format::kg)
            if (result.remainderKg > 0.0) "$sideText (ใส่แผ่นไม่ได้อีก ${Format.kg(result.remainderKg)} kg)"
            else sideText
        }
    }
}

/** 1 เซ็ตในแผน Warm-up */
data class WarmupSet(
    val weightKg: Double,
    val reps: Int,
)

/** คำนวณแผนเซ็ต Warm-up จากน้ำหนักทำงาน */
object WarmupCalculator {

    private val BARBELL_STEPS = listOf(0.40 to 8, 0.60 to 5, 0.80 to 3)
    private val NON_BARBELL_STEPS = listOf(0.50 to 10, 0.75 to 5)

    fun plan(
        workingKg: Double,
        isBarbell: Boolean,
        barKg: Double = PlateCalculator.DEFAULT_BAR_KG,
        stepKg: Double = 2.5,
    ): List<WarmupSet> {
        if (!workingKg.isFinite() || !stepKg.isFinite() || workingKg <= 0.0 || stepKg <= 0.0) {
            return emptyList()
        }
        val target = round2(workingKg)
        if (isBarbell) {
            if (!barKg.isFinite() || barKg < 0.0 || target <= round2(barKg)) return emptyList()
            val bar = round2(barKg)
            val candidates = buildList {
                add(WarmupSet(weightKg = bar, reps = 10))
                for ((ratio, reps) in BARBELL_STEPS) {
                    val weight = maxOf(bar, floorToStep(target * ratio, stepKg))
                    add(WarmupSet(weightKg = weight, reps = reps))
                }
            }
            return candidates
                .filter { it.weightKg > 0.0 && it.weightKg < target }
                .distinctBy { it.weightKg }
        } else {
            val candidates = NON_BARBELL_STEPS.map { (ratio, reps) ->
                WarmupSet(weightKg = floorToStep(target * ratio, stepKg), reps = reps)
            }
            return candidates
                .filter { it.weightKg > 0.0 && it.weightKg < target }
                .distinctBy { it.weightKg }
        }
    }

    /** ปัดลงให้เป็นพหุคูณของ stepKg โดยกันความคลาดเคลื่อนของ floating point */
    private fun floorToStep(value: Double, stepKg: Double): Double =
        round2(floor((value / stepKg) + EPSILON) * stepKg)
}

private const val EPSILON = 1e-9

/** ปัดเป็นทศนิยม 2 ตำแหน่ง (ทีละ 0.01) กันเลขเพี้ยนจาก floating point */
private fun round2(kg: Double): Double = (kg * 100.0).roundToLong() / 100.0
