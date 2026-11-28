package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog

/** ตรวจค่าที่ผู้ใช้พิมพ์ในช่องน้ำหนัก / จำนวนครั้ง */
object SetInput {
    const val MAX_WEIGHT_KG = 1000.0
    const val MAX_REPS = 100

    /** รับทั้ง "62.5" และ "62,5"  ไม่รับค่าติดลบ, NaN, Infinity */
    fun parseWeight(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 && it <= MAX_WEIGHT_KG }

    fun parseReps(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 1..MAX_REPS }

    /** กรองตัวอักษรตอนพิมพ์: ตัวเลข จุด จุลภาค เท่านั้น */
    fun isAcceptableWeightText(text: String) = text.length <= 6 && text.all { it.isDigit() || it == '.' || it == ',' }
    fun isAcceptableRepsText(text: String) = text.length <= 3 && text.all { it.isDigit() }
}

/** ตรรกะของตารางบันทึกเซ็ตในหน้า Active Workout */
object SetRows {

    /** ป้ายคอลัมน์ Set: Warm-up = "W", Working = 1, 2, 3 … (นับข้าม Warm-up) */
    fun labels(warmupFlags: List<Boolean>): List<String> {
        var n = 0
        return warmupFlags.map { if (it) "W" else (++n).toString() }
    }

    /**
     * จับคู่แต่ละแถวกับเซ็ตของรอบที่แล้ว (คอลัมน์ Previous)
     * Warm-up ตัวที่ n คู่กับ Warm-up ตัวที่ n ของรอบก่อน, Working ก็เช่นกัน
     */
    fun matchPrevious(warmupFlags: List<Boolean>, previous: List<SetLog>): List<SetLog?> {
        val prevWarmups = previous.filter { it.isWarmup }.sortedBy { it.setOrder }
        val prevWorking = previous.filter { !it.isWarmup }.sortedBy { it.setOrder }
        var w = 0
        var k = 0
        return warmupFlags.map { isWarmup -> if (isWarmup) prevWarmups.getOrNull(w++) else prevWorking.getOrNull(k++) }
    }

    /** น้ำหนักที่เติมให้ล่วงหน้าในแถวใหม่: น้ำหนักใหม่ที่แนะนำ > น้ำหนักรอบก่อน > ว่าง */
    fun suggestedWeight(isWarmup: Boolean, previous: SetLog?, advice: ProgressionAdvice): Double? = when {
        isWarmup -> previous?.weightKg
        advice is ProgressionAdvice.IncreaseWeight -> advice.newWeightKg
        else -> previous?.weightKg
    }
}

/** ฟอร์มแก้ไข / เพิ่มเซ็ตย้อนหลังในหน้า History */
data class SetEditForm(
    val weight: String,
    val reps: String,
    val rir: Double?,
    val isWarmup: Boolean,
    val note: String = "",
) {
    data class Validated(
        val weightKg: Double,
        val reps: Int,
        val rir: Double?,
        val isWarmup: Boolean,
        val note: String,
    )

    fun validate(): Pair<Validated?, String?> {
        val w = SetInput.parseWeight(weight)
        val r = SetInput.parseReps(reps)
        val error = when {
            w == null -> "น้ำหนักต้องอยู่ระหว่าง 0–${SetInput.MAX_WEIGHT_KG.toInt()} kg"
            r == null -> "จำนวนครั้งต้องอยู่ระหว่าง 1–${SetInput.MAX_REPS}"
            else -> null
        }
        if (error != null) return null to error
        return Validated(w!!, r!!, rir, isWarmup, note.trim()) to null
    }

    companion object {
        fun from(set: SetLog) = SetEditForm(
            weight = Format.kg(set.weightKg),
            reps = set.reps.toString(),
            rir = set.rir,
            isWarmup = set.isWarmup,
            note = set.note,
        )
    }
}
