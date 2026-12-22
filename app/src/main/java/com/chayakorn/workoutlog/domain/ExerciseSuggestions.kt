package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.MuscleGroup

/** ท่าแนะนำที่ยังไม่มีในคลัง (แตะแล้วสร้างลงคลังและใช้ได้เลย) */
data class SuggestedExercise(val name: String, val equipment: String)

/**
 * ท่าทดแทนยอดนิยมต่อกลุ่มกล้ามเนื้อ
 * ใช้ตอนสลับท่า เพราะตารางหลักมักใช้ท่าในคลังเกือบหมดแล้ว จึงไม่เหลือท่าให้เลือก
 */
object ExerciseSuggestions {

    private const val BARBELL = "Barbell"
    private const val DUMBBELL = "Dumbbell"
    private const val MACHINE = "Machine"
    private const val CABLE = "Cable"
    private const val BODYWEIGHT = "Bodyweight"

    /** ท่าแนะนำของกลุ่มนี้ที่ชื่อยังไม่ซ้ำกับท่าในคลัง (รวมท่าที่ซ่อนไว้) */
    fun forGroup(group: MuscleGroup, existingNames: Collection<String>): List<SuggestedExercise> {
        val existing = existingNames.mapTo(mutableSetOf()) { it.trim().lowercase() }
        return all(group).filter { it.name.lowercase() !in existing }
    }

    internal fun all(group: MuscleGroup): List<SuggestedExercise> = when (group) {
        MuscleGroup.CHEST -> listOf(
            SuggestedExercise("Machine Chest Press", MACHINE),
            SuggestedExercise("Dumbbell Bench Press", DUMBBELL),
            SuggestedExercise("Barbell Bench Press", BARBELL),
            SuggestedExercise("Cable Crossover", CABLE),
        )
        MuscleGroup.BACK -> listOf(
            SuggestedExercise("Seated Cable Row", CABLE),
            SuggestedExercise("Chest-Supported Row", MACHINE),
            SuggestedExercise("One-Arm Dumbbell Row", DUMBBELL),
            SuggestedExercise("Barbell Row", BARBELL),
        )
        MuscleGroup.SHOULDERS -> listOf(
            SuggestedExercise("Dumbbell Shoulder Press", DUMBBELL),
            SuggestedExercise("Cable Lateral Raise", CABLE),
            SuggestedExercise("Machine Lateral Raise", MACHINE),
            SuggestedExercise("Reverse Pec Deck", MACHINE),
        )
        MuscleGroup.BICEPS -> listOf(
            SuggestedExercise("Hammer Curl", DUMBBELL),
            SuggestedExercise("Cable Curl", CABLE),
            SuggestedExercise("Preacher Curl", MACHINE),
        )
        MuscleGroup.TRICEPS -> listOf(
            SuggestedExercise("Overhead Cable Extension", CABLE),
            SuggestedExercise("Dumbbell Overhead Extension", DUMBBELL),
            SuggestedExercise("Machine Dip", MACHINE),
        )
        MuscleGroup.QUADS -> listOf(
            SuggestedExercise("Hack Squat", MACHINE),
            SuggestedExercise("Goblet Squat", DUMBBELL),
            SuggestedExercise("Barbell Back Squat", BARBELL),
            SuggestedExercise("Bulgarian Split Squat", DUMBBELL),
        )
        MuscleGroup.HAMSTRINGS -> listOf(
            SuggestedExercise("Dumbbell RDL", DUMBBELL),
            SuggestedExercise("Lying Leg Curl", MACHINE),
            SuggestedExercise("Good Morning", BARBELL),
        )
        MuscleGroup.GLUTES -> listOf(
            SuggestedExercise("Barbell Hip Thrust", BARBELL),
            SuggestedExercise("Machine Glute Kickback", MACHINE),
            SuggestedExercise("Cable Pull-Through", CABLE),
        )
        MuscleGroup.ADDUCTORS -> listOf(
            SuggestedExercise("Cable Hip Adduction", CABLE),
            SuggestedExercise("Dumbbell Sumo Squat", DUMBBELL),
        )
        MuscleGroup.CALVES -> listOf(
            SuggestedExercise("Standing Calf Raise", MACHINE),
            SuggestedExercise("Seated Calf Raise", MACHINE),
            SuggestedExercise("Leg Press Calf Raise", MACHINE),
        )
        MuscleGroup.ABS -> listOf(
            SuggestedExercise("Cable Crunch", CABLE),
            SuggestedExercise("Machine Crunch", MACHINE),
            SuggestedExercise("Hanging Leg Raise", BODYWEIGHT),
        )
    }
}
