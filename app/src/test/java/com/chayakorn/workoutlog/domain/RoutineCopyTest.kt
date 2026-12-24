package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutineCopyTest {

    @Test
    fun `normal name appends copy suffix`() {
        assertEquals("Full Body (สำเนา)", RoutineCopy.suggestName("Full Body", emptyList()))
        assertEquals("Full Body (สำเนา)", RoutineCopy.suggestName("Full Body", listOf("Upper", "Lower")))
    }

    @Test
    fun `existing copies increment suffix number`() {
        assertEquals(
            "Full Body (สำเนา 2)",
            RoutineCopy.suggestName("Full Body", listOf("Full Body", "Full Body (สำเนา)")),
        )
        assertEquals(
            "Full Body (สำเนา 3)",
            RoutineCopy.suggestName(
                "Full Body",
                listOf("Full Body", "Full Body (สำเนา)", "Full Body (สำเนา 2)"),
            ),
        )
    }

    @Test
    fun `source already ending with copy suffix strips before suggesting`() {
        assertEquals(
            "Full Body (สำเนา 2)",
            RoutineCopy.suggestName("Full Body (สำเนา)", listOf("Full Body", "Full Body (สำเนา)")),
        )
        assertEquals(
            "Full Body (สำเนา 3)",
            RoutineCopy.suggestName(
                "Full Body (สำเนา 2)",
                listOf("Full Body", "Full Body (สำเนา)", "Full Body (สำเนา 2)"),
            ),
        )
        assertEquals(
            "Full Body (สำเนา)",
            RoutineCopy.suggestName("Full Body (สำเนา 2)", listOf("Full Body (สำเนา 2)")),
        )
    }

    @Test
    fun `duplicate check ignores case and surrounding whitespace`() {
        assertEquals(
            "Push (สำเนา 3)",
            RoutineCopy.suggestName("  Push  ", listOf("  push (สำเนา) ", "PUSH (สำเนา 2)")),
        )
    }
}
