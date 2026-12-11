package com.chayakorn.workoutlog.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.chayakorn.workoutlog.data.MuscleGroup.*

/** 1 ท่าในตารางเริ่มต้น: ข้อมูลท่า + เป้าหมายในตาราง */
data class SeedExercise(
    val name: String,
    val targetMuscle: String,
    val primaryGroup: MuscleGroup,
    val secondaryGroup: MuscleGroup?,
    val equipment: String,
    val targetSets: Int,
    val minReps: Int,
    val maxReps: Int,
    val targetRir: Double,
    val restSeconds: Int,
    val incrementKg: Double,
    val formNotes: String,
)

/** ข้อมูลตั้งต้นเมื่อเปิดแอปครั้งแรก (requirement ข้อ 6) */
object SeedData {

    const val ROUTINE_NAME = "Full Body (Science-Based)"
    /** ชื่อเดิมของท่าที่ 6 (ใช้ใน migration 4→5 เท่านั้น) */
    const val OLD_WIDE_GRIP_ROW = "Wide Grip Cable Row"
    const val T_BAR_ROW = "T-Bar Row"
    const val T_BAR_ROW_TARGET = "Mid-Back & Lats"
    const val T_BAR_ROW_EQUIPMENT = "T-Bar"
    const val T_BAR_ROW_FORM_NOTES = "หลังตรง อกแนบเบาะ (ถ้ามี) ดึงด้ามเข้าหาท้องส่วนล่าง บีบสะบักค้างสั้น ๆ แล้วผ่อนลงจนแขนเหยียดสุด"

    /** ชื่อเดิมของท่าที่ 3 (ใช้ใน migration 5→6 เท่านั้น) */
    const val OLD_INCLINE_BENCH = "Incline Bench Press"
    const val INCLINE_DB_PRESS = "Incline Dumbbell Press"
    const val INCLINE_DB_PRESS_EQUIPMENT = "Dumbbell"
    const val INCLINE_DB_PRESS_FORM_NOTES = "วอร์ม 2 เซ็ตเบาๆ ก่อนเริ่ม ปรับม้านั่งชัน 30–45 องศา ลดดัมเบลลงข้างอกบนช้าๆ แล้วดันขึ้นเข้าหากัน"

    const val ROUTINE_DESCRIPTION = "ตารางฝึกทั้งตัว 14 ท่า ท่าละ 2 เซ็ต เน้นคุม RIR และเพิ่มน้ำหนักแบบ Double Progression"

    val exercises: List<SeedExercise> = listOf(
        SeedExercise("RDL (Romanian Deadlift)", "Hamstrings & Glutes", HAMSTRINGS, GLUTES, "Barbell",
            2, 6, 8, 2.0, 150, 5.0,
            "วอร์ม 2 เซ็ตเบาๆ ก่อนเริ่ม คุมจังหวะลง 2–3 วิ ยืดหลังขาให้ตึงสุด"),
        SeedExercise("Leg Press", "Quads & Glutes", QUADS, GLUTES, "Machine",
            2, 8, 10, 1.5, 150, 5.0,
            "วางเท้าค่อนข้างต่ำเพื่อเน้นหน้าขา ลงลึกสุดโดยก้นไม่ลอยจากเบาะ"),
        SeedExercise(INCLINE_DB_PRESS, "Upper Chest", CHEST, null, INCLINE_DB_PRESS_EQUIPMENT,
            2, 8, 10, 1.5, 120, 2.5,
            INCLINE_DB_PRESS_FORM_NOTES),
        SeedExercise("Lat Pulldown (Wide Grip)", "Upper Lats", BACK, null, "Cable",
            2, 8, 10, 1.5, 120, 2.5,
            "กางศอกออกข้างลำตัว ดึงบาร์ลงระดับอกบน ปล่อยแขนยืดขึ้นสุด"),
        SeedExercise("Close-Grip Lat Pulldown", "Lower Lats", BACK, null, "Cable",
            2, 8, 10, 1.5, 120, 2.5,
            "จับแคบ/ขนาน บีบศอกแนบชิดลำตัว ดึงลงด้านหน้าเน้นบีบปีกส่วนล่าง"),
        SeedExercise(T_BAR_ROW, T_BAR_ROW_TARGET, BACK, null, T_BAR_ROW_EQUIPMENT,
            2, 10, 12, 1.5, 120, 2.5,
            T_BAR_ROW_FORM_NOTES),
        SeedExercise("Shoulder Press", "Front & Side Delts", SHOULDERS, null, "Machine",
            2, 8, 10, 1.5, 120, 2.5,
            "นั่งพิงเบาะชัน 75–80 องศา กดศอกมาด้านหน้าเล็กน้อย"),
        SeedExercise("Chest Fly", "Chest", CHEST, null, "Machine",
            2, 10, 12, 1.0, 90, 2.5,
            "กางแขนออกให้หน้าอกถูกยืดตึงที่สุด ค้าง 0.5–1 วิ ก่อนบีบเข้าหากัน"),
        SeedExercise("Leg Extension", "Quads", QUADS, null, "Machine",
            2, 10, 12, 1.0, 90, 5.0,
            "เตะขึ้นสุดแล้วต้านน้ำหนักลงช้าๆ ให้หน้าขาถูกยืดเต็มที่"),
        SeedExercise("Leg Curl", "Hamstrings", HAMSTRINGS, null, "Machine",
            2, 10, 12, 1.0, 90, 5.0,
            "ล็อกสะโพกติดเบาะ พับขาเข้าหาตัวแล้วผ่อนกลับช้าๆ"),
        SeedExercise("Lateral Raise", "Side Delts", SHOULDERS, null, "Dumbbell",
            2, 12, 15, 0.5, 90, 2.5,
            "ยกออกด้านข้างกึ่งเฉียงหน้าเล็กน้อย ไม่ยักไหล่ คุมจังหวะลง"),
        SeedExercise("Bicep Curl", "Biceps", BICEPS, null, "Dumbbell",
            2, 10, 12, 1.0, 90, 2.5,
            "ล็อกศอกให้นิ่งไม่เหวี่ยงตัว ปล่อยแขนเหยียดสุดในจังหวะลง"),
        SeedExercise("Tricep Pushdown", "Triceps", TRICEPS, null, "Cable",
            2, 10, 12, 1.0, 90, 2.5,
            "กดศอกชิดลำตัว เหยียดแขนลงจนสุดแล้วผ่อนขึ้นช้าๆ"),
        SeedExercise("Hip Adduction", "Adductors", ADDUCTORS, null, "Machine",
            2, 12, 15, 1.0, 90, 5.0,
            "หนีบเข้าหากันแล้วต้านจังหวะกางออกช้าๆ ให้ต้นขาด้านในยืดเต็มที่"),
    )

    /**
     * ใส่ข้อมูลตั้งต้นด้วย SQL ตรงๆ ใน callback ตอนสร้างฐานข้อมูล
     * (ทำใน transaction เดียวกับการสร้างตาราง จึงมีข้อมูลพร้อมก่อน query แรกเสมอ)
     * ชื่อคอลัมน์ต้องตรงกับชื่อ field ใน Entities.kt
     */
    fun insertInto(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()
        val routineId = db.insert("routines", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
            put("name", ROUTINE_NAME)
            put("description", ROUTINE_DESCRIPTION)
            put("isActive", 1)
            put("createdAt", now)
            putNull("rotationOrder")
        })
        exercises.forEachIndexed { index, seed ->
            val exerciseId = db.insert("exercises", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
                put("name", seed.name)
                put("targetMuscle", seed.targetMuscle)
                put("primaryGroup", seed.primaryGroup.name)
                put("secondaryGroup", seed.secondaryGroup?.name)
                put("equipment", seed.equipment)
                put("defaultIncrementKg", seed.incrementKg)
                put("defaultRestSeconds", seed.restSeconds)
                put("formNotes", seed.formNotes)
                put("isArchived", 0)
            })
            db.insert("routine_exercises", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
                put("routineId", routineId)
                put("exerciseId", exerciseId)
                put("position", index + 1)
                put("targetSets", seed.targetSets)
                put("minReps", seed.minReps)
                put("maxReps", seed.maxReps)
                put("targetRir", seed.targetRir)
                put("restSeconds", seed.restSeconds)
                putNull("incrementKgOverride")
            })
        }
    }
}
