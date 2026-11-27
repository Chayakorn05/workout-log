package com.chayakorn.workoutlog.data

/**
 * กลุ่มกล้ามเนื้อแบบตายตัว ใช้นับ Effective Sets รายสัปดาห์ (กราฟใน Analytics)
 * ส่วนข้อความ "กล้ามเนื้อเป้าหมาย" แบบละเอียด (เช่น "Upper Lats") เก็บแยกใน Exercise.targetMuscle
 */
enum class MuscleGroup(val displayName: String) {
    CHEST("Chest"),
    BACK("Back"),
    SHOULDERS("Shoulders"),
    BICEPS("Biceps"),
    TRICEPS("Triceps"),
    QUADS("Quads"),
    HAMSTRINGS("Hamstrings"),
    GLUTES("Glutes"),
    ADDUCTORS("Adductors"),
    CALVES("Calves"),
    ABS("Abs"),
}
