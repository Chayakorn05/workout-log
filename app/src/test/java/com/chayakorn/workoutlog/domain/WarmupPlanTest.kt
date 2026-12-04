package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupPlanTest {

    // ---------------------------------------------------------------------
    // WarmupCalculator

    @Test fun `100kg barbell generates 4 standard warmup sets`() {
        val sets = WarmupCalculator.plan(workingKg = 100.0, isBarbell = true)
        assertEquals(
            listOf(
                WarmupSet(20.0, 10),
                WarmupSet(40.0, 8),
                WarmupSet(60.0, 5),
                WarmupSet(80.0, 3),
            ),
            sets,
        )
    }

    @Test fun `60kg barbell rounds down to step and deduplicates when step clamps to bar`() {
        // step 2.5: 40% = 24 -> 22.5, 60% = 36 -> 35, 80% = 48 -> 47.5
        assertEquals(
            listOf(
                WarmupSet(20.0, 10),
                WarmupSet(22.5, 8),
                WarmupSet(35.0, 5),
                WarmupSet(47.5, 3),
            ),
            WarmupCalculator.plan(workingKg = 60.0, isBarbell = true),
        )
        // step 5.0: 40% = 24 -> 20 ซ้ำกับบาร์เปล่า จึงถูกตัดออก
        assertEquals(
            listOf(
                WarmupSet(20.0, 10),
                WarmupSet(35.0, 5),
                WarmupSet(45.0, 3),
            ),
            WarmupCalculator.plan(workingKg = 60.0, isBarbell = true, stepKg = 5.0),
        )
        // 45kg barbell: 40% = 18 ต่ำกว่าบาร์ 20 -> ปัดขึ้นเป็นบาร์แล้วตัดซ้ำ
        assertEquals(
            listOf(
                WarmupSet(20.0, 10),
                WarmupSet(25.0, 5),
                WarmupSet(35.0, 3),
            ),
            WarmupCalculator.plan(workingKg = 45.0, isBarbell = true),
        )
    }

    @Test fun `barbell at or below bar weight returns empty`() {
        assertEquals(emptyList<WarmupSet>(), WarmupCalculator.plan(workingKg = 20.0, isBarbell = true))
        assertEquals(emptyList<WarmupSet>(), WarmupCalculator.plan(workingKg = 15.0, isBarbell = true))
    }

    @Test fun `dumbbell or machine uses 50 and 75 percent`() {
        assertEquals(
            listOf(WarmupSet(20.0, 10), WarmupSet(30.0, 5)),
            WarmupCalculator.plan(workingKg = 40.0, isBarbell = false),
        )
        // 15kg: 50% = 7.5, 75% = 11.25 -> ปัดลงเป็น 10.0
        assertEquals(
            listOf(WarmupSet(7.5, 10), WarmupSet(10.0, 5)),
            WarmupCalculator.plan(workingKg = 15.0, isBarbell = false),
        )
        // 5kg: 50% = 2.5, 75% = 3.75 -> 2.5 ซ้ำ จึงเหลือ 1 เซ็ต
        assertEquals(
            listOf(WarmupSet(2.5, 10)),
            WarmupCalculator.plan(workingKg = 5.0, isBarbell = false),
        )
    }

    @Test fun `zero or negative working weight returns empty`() {
        assertEquals(emptyList<WarmupSet>(), WarmupCalculator.plan(workingKg = 0.0, isBarbell = true))
        assertEquals(emptyList<WarmupSet>(), WarmupCalculator.plan(workingKg = 0.0, isBarbell = false))
        assertEquals(emptyList<WarmupSet>(), WarmupCalculator.plan(workingKg = -10.0, isBarbell = false))
    }

    // ---------------------------------------------------------------------
    // PlateCalculator

    @Test fun `plates for 100kg`() {
        val result = PlateCalculator.perSide(100.0)
        assertEquals(PlateResult(plates = listOf(25.0, 15.0), remainderKg = 0.0, isBarOnly = false), result)
        assertFalse(result.isBelowBar)
    }

    @Test fun `plates for 62_5kg`() {
        val result = PlateCalculator.perSide(62.5)
        assertEquals(PlateResult(plates = listOf(20.0, 1.25), remainderKg = 0.0, isBarOnly = false), result)
    }

    @Test fun `plates for 21kg has unloadable remainder`() {
        val result = PlateCalculator.perSide(21.0)
        assertEquals(PlateResult(plates = emptyList(), remainderKg = 1.0, isBarOnly = false), result)
        assertFalse(result.isBelowBar)
    }

    @Test fun `plates for 15kg is below bar`() {
        val result = PlateCalculator.perSide(15.0)
        assertEquals(PlateResult(plates = emptyList(), remainderKg = -5.0, isBarOnly = false), result)
        assertTrue(result.isBelowBar)
    }

    @Test fun `plates for 142_5kg uses multiple 25kg plates`() {
        val result = PlateCalculator.perSide(142.5)
        assertEquals(
            PlateResult(plates = listOf(25.0, 25.0, 10.0, 1.25), remainderKg = 0.0, isBarOnly = false),
            result,
        )
    }

    @Test fun `plates for bar only and floating point precision`() {
        assertEquals(
            PlateResult(plates = emptyList(), remainderKg = 0.0, isBarOnly = true),
            PlateCalculator.perSide(20.0),
        )
        // กันเลขเพี้ยน floating point เช่น 0.6 - 0.2 - 0.2 - 0.2
        assertEquals(
            PlateResult(plates = listOf(0.1, 0.1, 0.1), remainderKg = 0.0, isBarOnly = false),
            PlateCalculator.perSide(totalKg = 20.6, barKg = 20.0, plates = listOf(0.1)),
        )
    }
}
