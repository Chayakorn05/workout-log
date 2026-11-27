package com.chayakorn.workoutlog.domain

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** ช่วงแกนและเส้นกริดของกราฟ */
data class AxisScale(val min: Double, val max: Double, val ticks: List<Double>) {
    /** แปลงค่าเป็นสัดส่วน 0..1 บนแกน */
    fun fraction(value: Double): Double = if (max == min) 0.5 else (value - min) / (max - min)
}

object ChartScale {

    /**
     * หาเส้นกริดที่เป็นเลขกลมๆ (ขั้นละ 1, 2, 2.5, 5 × 10^n) ครอบช่วง [lo, hi]
     * ถ้าทุกค่าเท่ากัน ขยายช่วงออกข้างละเล็กน้อย
     */
    fun nice(lo: Double, hi: Double, targetTicks: Int = 4): AxisScale {
        var a = lo
        var b = hi
        if (a == b) {
            val pad = if (a == 0.0) 1.0 else kotlin.math.abs(a) * 0.05
            a -= pad
            b += pad
        }
        val rawStep = (b - a) / targetTicks.coerceAtLeast(1)
        val magnitude = 10.0.pow(floor(log10(rawStep)))
        val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * magnitude }.first { it >= rawStep }
        val min = floor(a / step) * step
        val max = ceil(b / step) * step
        val ticks = generateSequence(min) { it + step }.takeWhile { it <= max + step / 1000 }
            .map { (it / step).let(Math::round) * step } // ตัดเศษ floating point
            .toList()
        return AxisScale(min, max, ticks)
    }
}
