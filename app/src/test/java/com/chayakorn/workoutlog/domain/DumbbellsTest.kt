package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DumbbellsTest {

    @Test fun `isDumbbell matches English and Thai case-insensitively`() {
        assertTrue(Dumbbells.isDumbbell("Dumbbell"))
        assertTrue(Dumbbells.isDumbbell("adjustable DUMBBELL"))
        assertTrue(Dumbbells.isDumbbell("ดัมเบล"))
        assertTrue(Dumbbells.isDumbbell("ดัมเบล 1 คู่"))
        assertFalse(Dumbbells.isDumbbell("Barbell"))
        assertFalse(Dumbbells.isDumbbell("Machine"))
        assertFalse(Dumbbells.isDumbbell(""))
    }

    @Test fun `defaultIncrement returns 2 for dumbbell and 2_5 otherwise`() {
        assertEquals(2.0, Dumbbells.defaultIncrement("Dumbbell"), 1e-9)
        assertEquals(2.0, Dumbbells.defaultIncrement("ดัมเบล"), 1e-9)
        assertEquals(2.5, Dumbbells.defaultIncrement("Barbell"), 1e-9)
        assertEquals(2.5, Dumbbells.defaultIncrement(""), 1e-9)
    }

    @Test fun `incrementWhenReplacing keeps old value for same type and switches default across types`() {
        assertEquals(5.0, Dumbbells.incrementWhenReplacing("Barbell", 5.0, "Machine"), 1e-9)
        assertEquals(1.0, Dumbbells.incrementWhenReplacing("Dumbbell", 1.0, "ดัมเบล"), 1e-9)
        assertEquals(2.0, Dumbbells.incrementWhenReplacing("Barbell", 5.0, "Dumbbell"), 1e-9)
        assertEquals(2.5, Dumbbells.incrementWhenReplacing("Dumbbell", 2.0, "Cable"), 1e-9)
        // ฟอร์มสร้างท่าตอนสลับไม่ได้ถามอุปกรณ์ จึงคงค่าของท่าเดิม
        assertEquals(1.0, Dumbbells.incrementWhenReplacing("Dumbbell", 1.0, ""), 1e-9)
    }

    @Test fun `ExerciseForm withEquipment updates default increment only when creating new exercise`() {
        val initial = ExerciseForm(equipment = "", increment = "2.5")

        val toDumbbell = initial.withEquipment("Dumbbell", followEquipmentDefault = true)
        assertEquals("2", toDumbbell.increment)

        val backToBarbell = toDumbbell.withEquipment("Barbell", followEquipmentDefault = true)
        assertEquals("2.5", backToBarbell.increment)

        val customInc = initial.copy(increment = "1.25").withEquipment("Dumbbell", followEquipmentDefault = true)
        assertEquals("1.25", customInc.increment)

        val editingExisting = initial.withEquipment("Dumbbell", followEquipmentDefault = false)
        assertEquals("2.5", editingExisting.increment)
    }
}
