package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.SeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseSuggestionsTest {

    @Test
    fun `ทุกกลุ่มกล้ามเนื้อมีท่าแนะนำ และชื่อไม่ซ้ำกันหรือซ้ำกับท่าตั้งต้น`() {
        val names = MuscleGroup.entries.flatMap { group ->
            ExerciseSuggestions.all(group).also { assertTrue(group.name, it.size >= 2) }.map { it.name.lowercase() }
        }
        assertEquals(names.size, names.toSet().size)
        assertTrue(names.intersect(SeedData.exercises.map { it.name.lowercase() }.toSet()).isEmpty())
    }

    @Test
    fun `ไม่แนะนำท่าที่มีในคลังแล้ว ไม่สนตัวพิมพ์และช่องว่าง`() {
        val result = ExerciseSuggestions.forGroup(MuscleGroup.CHEST, listOf(" machine chest press "))
        assertEquals(ExerciseSuggestions.all(MuscleGroup.CHEST).size - 1, result.size)
        assertTrue(result.none { it.name == "Machine Chest Press" })
    }
}
