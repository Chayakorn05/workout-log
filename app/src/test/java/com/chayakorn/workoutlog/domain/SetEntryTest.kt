package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetEntryTest {

    // ---------- SetRows.carryWeightAfterComplete ----------

    @Test fun `carryWeightAfterComplete fills following empty and carried working rows only`() {
        val rows = listOf(
            WeightCarryRow(isWarmup = true, isDone = false, weight = "", weightCarried = false),   // 0: warm-up ก่อนหน้า -> ไม่แตะ
            WeightCarryRow(isWarmup = false, isDone = false, weight = "", weightCarried = false),  // 1: working ก่อนหน้า -> ไม่แตะ
            WeightCarryRow(isWarmup = false, isDone = true, weight = "65", weightCarried = false), // 2: แถวที่เพิ่งติ๊ก
            WeightCarryRow(isWarmup = true, isDone = false, weight = "", weightCarried = false),   // 3: warm-up ถัดไป -> ไม่แตะ
            WeightCarryRow(isWarmup = false, isDone = false, weight = "", weightCarried = false),  // 4: ว่าง -> เติม + weightCarried=true
            WeightCarryRow(isWarmup = false, isDone = false, weight = "60", weightCarried = true), // 5: เคยส่งต่อมา -> อัปเดตเป็น 65
            WeightCarryRow(isWarmup = false, isDone = false, weight = "70", weightCarried = false),// 6: ผู้ใช้พิมพ์/รอบก่อน -> ไม่แตะ
            WeightCarryRow(isWarmup = false, isDone = true, weight = "", weightCarried = false),   // 7: ติ๊กแล้ว -> ไม่แตะ
        )

        val result = SetRows.carryWeightAfterComplete(rows, completedIndex = 2, formattedWeight = "65")

        assertEquals(
            listOf("", "", "65", "", "65", "65", "70", ""),
            result.map { it.weight },
        )
        assertEquals(
            listOf(false, false, false, false, true, true, false, false),
            result.map { it.weightCarried },
        )
    }

    @Test fun `carryWeightAfterComplete does nothing when completed row is warmup or index out of bounds`() {
        val rows = listOf(
            WeightCarryRow(isWarmup = true, isDone = true, weight = "20", weightCarried = false),
            WeightCarryRow(isWarmup = false, isDone = false, weight = "", weightCarried = false),
        )

        assertEquals(rows, SetRows.carryWeightAfterComplete(rows, completedIndex = 0, formattedWeight = "20"))
        assertEquals(rows, SetRows.carryWeightAfterComplete(rows, completedIndex = -1, formattedWeight = "20"))
        assertEquals(rows, SetRows.carryWeightAfterComplete(rows, completedIndex = 5, formattedWeight = "20"))
    }

    // ---------- SetInput.errorMessage ----------

    @Test fun `errorMessage reports blank and out of range inputs clearly`() {
        assertEquals("กรอกน้ำหนักและจำนวนครั้งก่อนติ๊ก", SetInput.errorMessage("", ""))
        assertEquals("กรอกน้ำหนักและจำนวนครั้งก่อนติ๊ก", SetInput.errorMessage("  ", " "))
        assertEquals("กรอกน้ำหนักก่อนติ๊ก (ใช้น้ำหนักตัวใส่ 0)", SetInput.errorMessage("", "10"))
        assertEquals("กรอกจำนวนครั้งก่อนติ๊ก", SetInput.errorMessage("60", ""))
        assertEquals("น้ำหนักต้องอยู่ระหว่าง 0–1000 kg", SetInput.errorMessage("1001", "10"))
        assertEquals("น้ำหนักต้องอยู่ระหว่าง 0–1000 kg", SetInput.errorMessage(".", "10"))
        assertEquals("จำนวนครั้งต้องอยู่ระหว่าง 1–100", SetInput.errorMessage("60", "0"))
        assertEquals("จำนวนครั้งต้องอยู่ระหว่าง 1–100", SetInput.errorMessage("60", "101"))
        assertNull(SetInput.errorMessage("0", "12"))
        assertNull(SetInput.errorMessage("62,5", "8"))
    }
}
