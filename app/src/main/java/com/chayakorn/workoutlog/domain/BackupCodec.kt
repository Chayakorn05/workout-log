package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.BodyMeasurement
import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.CardioIntensity
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.ExerciseGoal
import com.chayakorn.workoutlog.data.MeasurementType
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.RoutineExercise
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkoutSession

/** การตั้งค่าที่ไม่ได้อยู่ในฐานข้อมูลแต่ต้องย้ายไปพร้อมไฟล์สำรอง */
data class BackupSettings(
    /** น้ำหนักตัวเป้าหมาย (null = ไม่ได้ตั้งเป้า) */
    val goalWeightKg: Double?,
    /** เป้าหมายจำนวนครั้งต่อสัปดาห์ (null = ไม่มีในไฟล์ ให้คงค่าเดิมในเครื่องไว้) */
    val weeklyGoal: Int? = null,
    /** สถานะ deload (null = ไม่มีในไฟล์ ให้คงสถานะเดิมในเครื่องไว้) */
    val deload: BackupDeload? = null,
    /** เป้าหมายคาร์ดิโอรายสัปดาห์เป็นนาที (null = ไม่มีในไฟล์ ให้คงค่าเดิมในเครื่องไว้) */
    val weeklyCardioGoalMinutes: Int? = null,
    /** ข้อมูลโปรไฟล์ร่างกายสำหรับ BMR (null = ไม่มีในไฟล์ ให้คงค่าเดิมในเครื่องไว้) */
    val profile: BackupProfile? = null,
)

/** สถานะ deload ตอนส่งออก (ค่า null = ไม่ได้ตั้งไว้ ตอนนำเข้าจะล้างค่าในเครื่อง) */
data class BackupDeload(
    /** วันที่เริ่มสัปดาห์ deload */
    val startEpochDay: Long?,
    /** ซ่อนคำแนะนำ deload จนถึงวันที่ */
    val snoozeUntilEpochDay: Long?,
)

/** ข้อมูลโปรไฟล์สำหรับคำนวณ BMR ตอนส่งออก (ค่า null = ไม่ได้ตั้งไว้ ตอนนำเข้าจะล้างค่าในเครื่อง) */
data class BackupProfile(
    val heightCm: Int?,
    val birthYear: Int?,
    val sex: String?,
)

/** ข้อมูลสำรองทั้งระบบสำหรับส่งออก / นำเข้าไฟล์ JSON */
data class BackupData(
    val formatVersion: Int = CURRENT_VERSION,
    val exportedAt: Long,
    val appVersion: String,
    val exercises: List<Exercise>,
    val routines: List<Routine>,
    val routineExercises: List<RoutineExercise>,
    val sessions: List<WorkoutSession>,
    val setLogs: List<SetLog>,
    val bodyWeights: List<BodyWeightLog> = emptyList(),
    /** null = ไฟล์จากเวอร์ชันเก่าที่ไม่มีส่วนนี้ ต้องคงค่าเดิมในเครื่องไว้ */
    val settings: BackupSettings? = null,
    /** null = ไฟล์จากเวอร์ชันเก่าที่ไม่มีส่วนนี้ ตอนกู้คืนต้องคงคาร์ดิโอเดิมในเครื่องไว้ */
    val cardioLogs: List<CardioLog>? = null,
    /** null = ไฟล์จากเวอร์ชันเก่าที่ไม่มีส่วนนี้ ตอนกู้คืนให้จับคู่เป้าเดิมตามชื่อท่า */
    val exerciseGoals: List<ExerciseGoal>? = null,
    /** null = ไฟล์จากเวอร์ชันเก่าที่ไม่มีส่วนนี้ ตอนกู้คืนต้องคงสัดส่วนเดิมในเครื่องไว้ */
    val bodyMeasurements: List<BodyMeasurement>? = null,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

/**
 * แปลง BackupData <-> JSON ด้วย pure Kotlin (ไม่พึ่ง org.json หรือ reflection)
 * ใช้งานได้ทั้งบน Android, R8 minify และ JVM unit test
 */
object BackupCodec {

    private const val MILLIS_PER_DAY = 86_400_000L

    fun encode(data: BackupData): String = buildString {
        val w = JsonWriter(this)
        w.obj {
            w.field("formatVersion", data.formatVersion)
            w.field("exportedAt", data.exportedAt)
            w.field("appVersion", data.appVersion)
            w.arrayField("exercises", data.exercises) { ex ->
                w.obj {
                    w.field("id", ex.id)
                    w.field("name", ex.name)
                    w.field("targetMuscle", ex.targetMuscle)
                    w.field("primaryGroup", ex.primaryGroup.name)
                    w.nullableStringField("secondaryGroup", ex.secondaryGroup?.name)
                    w.field("equipment", ex.equipment)
                    w.field("defaultIncrementKg", ex.defaultIncrementKg)
                    w.field("defaultRestSeconds", ex.defaultRestSeconds)
                    w.field("formNotes", ex.formNotes)
                    w.field("isArchived", ex.isArchived)
                }
            }
            w.arrayField("routines", data.routines) { r ->
                w.obj {
                    w.field("id", r.id)
                    w.field("name", r.name)
                    w.field("description", r.description)
                    w.field("isActive", r.isActive)
                    w.field("createdAt", r.createdAt)
                    w.nullableIntField("rotationOrder", r.rotationOrder)
                }
            }
            w.arrayField("routineExercises", data.routineExercises) { re ->
                w.obj {
                    w.field("id", re.id)
                    w.field("routineId", re.routineId)
                    w.field("exerciseId", re.exerciseId)
                    w.field("position", re.position)
                    w.field("targetSets", re.targetSets)
                    w.field("minReps", re.minReps)
                    w.field("maxReps", re.maxReps)
                    w.field("targetRir", re.targetRir)
                    w.field("restSeconds", re.restSeconds)
                    w.nullableDoubleField("incrementKgOverride", re.incrementKgOverride)
                }
            }
            w.arrayField("sessions", data.sessions) { s ->
                w.obj {
                    w.field("id", s.id)
                    w.nullableLongField("routineId", s.routineId)
                    w.field("startedAt", s.startedAt)
                    w.nullableLongField("endedAt", s.endedAt)
                    w.field("notes", s.notes)
                    w.field("isDeload", s.isDeload)
                }
            }
            w.arrayField("setLogs", data.setLogs) { log ->
                w.obj {
                    w.field("id", log.id)
                    w.field("sessionId", log.sessionId)
                    w.field("exerciseId", log.exerciseId)
                    w.field("setOrder", log.setOrder)
                    w.field("isWarmup", log.isWarmup)
                    w.field("weightKg", log.weightKg)
                    w.field("reps", log.reps)
                    w.nullableDoubleField("rir", log.rir)
                    w.field("note", log.note)
                    w.field("loggedAt", log.loggedAt)
                }
            }
            w.arrayField("bodyWeights", data.bodyWeights) { bw ->
                w.obj {
                    w.field("epochDay", bw.epochDay)
                    w.field("weightKg", bw.weightKg)
                    w.field("loggedAt", bw.loggedAt)
                }
            }
            data.cardioLogs?.let { logs ->
                w.arrayField("cardioLogs", logs) { c ->
                    w.obj {
                        w.field("id", c.id)
                        w.field("type", c.type.name)
                        w.field("startedAt", c.startedAt)
                        w.field("durationSeconds", c.durationSeconds)
                        w.field("intensity", c.intensity.name)
                        w.nullableDoubleField("distanceKm", c.distanceKm)
                        w.nullableIntField("avgHeartRate", c.avgHeartRate)
                        w.nullableIntField("machineKcal", c.machineKcal)
                        w.field("note", c.note)
                        w.field("loggedAt", c.loggedAt)
                    }
                }
            }
            data.exerciseGoals?.let { goals ->
                w.arrayField("exerciseGoals", goals) { g ->
                    w.obj {
                        w.field("exerciseId", g.exerciseId)
                        w.field("weightKg", g.weightKg)
                        w.field("reps", g.reps)
                        w.field("createdAt", g.createdAt)
                    }
                }
            }
            data.bodyMeasurements?.let { measurements ->
                w.arrayField("bodyMeasurements", measurements) { m ->
                    w.obj {
                        w.field("type", m.type.name)
                        w.field("epochDay", m.epochDay)
                        w.field("valueCm", m.valueCm)
                        w.field("loggedAt", m.loggedAt)
                    }
                }
            }
            data.settings?.let { settings ->
                w.objField("settings") {
                    w.nullableDoubleField("goalWeightKg", settings.goalWeightKg)
                    w.nullableIntField("weeklyGoal", settings.weeklyGoal)
                    settings.deload?.let { deload ->
                        w.objField("deload") {
                            w.nullableLongField("startEpochDay", deload.startEpochDay)
                            w.nullableLongField("snoozeUntilEpochDay", deload.snoozeUntilEpochDay)
                        }
                    }
                    settings.weeklyCardioGoalMinutes?.let {
                        w.field("weeklyCardioGoalMinutes", it)
                    }
                    settings.profile?.let { profile ->
                        w.objField("profile") {
                            w.nullableIntField("heightCm", profile.heightCm)
                            w.nullableIntField("birthYear", profile.birthYear)
                            w.nullableStringField("sex", profile.sex)
                        }
                    }
                }
            }
        }
        append('\n')
    }

    fun decode(json: String): Pair<BackupData?, String?> {
        val root = try {
            JsonParser(json).parseRootObject()
        } catch (e: BackupParseException) {
            return null to "รูปแบบไฟล์สำรองไม่ถูกต้อง: ${e.message}"
        }
        return validateAndBuild(root)
    }

    private fun validateAndBuild(root: Map<String, Any?>): Pair<BackupData?, String?> {
        return try {
            val formatVersion = root.reqInt("formatVersion")
            if (formatVersion < 1) return null to "เวอร์ชันไฟล์สำรองไม่ถูกต้อง ($formatVersion)"
            if (formatVersion > BackupData.CURRENT_VERSION) {
                return null to "ไฟล์สำรองนี้สร้างจากแอปเวอร์ชันใหม่กว่า (format v$formatVersion) กรุณาอัปเดตแอปก่อนนำเข้า"
            }
            val exportedAt = root.reqLong("exportedAt")
            val appVersion = root.reqString("appVersion")

            val exercises = root.reqArray("exercises").mapIndexed { i, item ->
                val o = item.asObj("exercises[$i]")
                val primary = parseGroup(o.reqString("primaryGroup"), "exercises[$i].primaryGroup")
                val secondary = o.optString("secondaryGroup")?.let { parseGroup(it, "exercises[$i].secondaryGroup") }
                val name = o.reqString("name").trim()
                requireRule(name.isNotEmpty()) { "ชื่อท่าใน exercises[$i] ว่างเปล่า" }
                val inc = o.reqDouble("defaultIncrementKg")
                requireRule(inc.isFinite() && inc > 0 && inc <= 50) { "ค่าเพิ่มน้ำหนักของ \"$name\" ไม่ถูกต้อง" }
                val rest = o.reqInt("defaultRestSeconds")
                requireRule(rest in 0..900) { "เวลาพักของ \"$name\" ไม่ถูกต้อง" }
                val id = o.reqLong("id")
                requireRule(id > 0) { "รหัสท่า \"$name\" ไม่ถูกต้อง" }
                Exercise(
                    id = id,
                    name = name,
                    targetMuscle = o.reqString("targetMuscle"),
                    primaryGroup = primary,
                    secondaryGroup = secondary?.takeIf { it != primary },
                    equipment = o.optString("equipment") ?: "",
                    defaultIncrementKg = inc,
                    defaultRestSeconds = rest,
                    formNotes = o.optString("formNotes") ?: "",
                    isArchived = o.reqBoolean("isArchived"),
                )
            }

            val rawRoutines = root.reqArray("routines").mapIndexed { i, item ->
                val o = item.asObj("routines[$i]")
                val id = o.reqLong("id")
                val name = o.reqString("name").trim()
                val createdAt = o.reqLong("createdAt")
                requireRule(id > 0 && name.isNotEmpty() && createdAt >= 0) { "ข้อมูลตารางฝึก routines[$i] ไม่ถูกต้อง" }
                Routine(
                    id = id,
                    name = name,
                    description = o.optString("description") ?: "",
                    isActive = o.reqBoolean("isActive"),
                    createdAt = createdAt,
                    rotationOrder = o.optInt("rotationOrder"),
                )
            }

            val routineExercises = root.reqArray("routineExercises").mapIndexed { i, item ->
                val o = item.asObj("routineExercises[$i]")
                val id = o.reqLong("id")
                val position = o.reqInt("position")
                val targetSets = o.reqInt("targetSets")
                val minReps = o.reqInt("minReps")
                val maxReps = o.reqInt("maxReps")
                val targetRir = o.reqDouble("targetRir")
                val restSeconds = o.reqInt("restSeconds")
                val incOverride = o.optDouble("incrementKgOverride")
                requireRule(id > 0 && position >= 1 && targetSets in 1..10) { "ข้อมูลท่าในตาราง routineExercises[$i] ไม่ถูกต้อง" }
                requireRule(minReps in 1..100 && maxReps in minReps..100) { "ช่วงจำนวนครั้งของ routineExercises[$i] ไม่ถูกต้อง" }
                requireRule(targetRir.isFinite() && targetRir in 0.0..5.0 && restSeconds in 0..900) { "ค่า RIR หรือเวลาพักของ routineExercises[$i] ไม่ถูกต้อง" }
                requireRule(incOverride == null || (incOverride.isFinite() && incOverride > 0 && incOverride <= 50)) {
                    "ค่าเพิ่มน้ำหนักของ routineExercises[$i] ไม่ถูกต้อง"
                }
                RoutineExercise(
                    id = id,
                    routineId = o.reqLong("routineId"),
                    exerciseId = o.reqLong("exerciseId"),
                    position = position,
                    targetSets = targetSets,
                    minReps = minReps,
                    maxReps = maxReps,
                    targetRir = targetRir,
                    restSeconds = restSeconds,
                    incrementKgOverride = incOverride,
                )
            }

            val sessions = root.reqArray("sessions").mapIndexed { i, item ->
                val o = item.asObj("sessions[$i]")
                val id = o.reqLong("id")
                val startedAt = o.reqLong("startedAt")
                val endedAt = o.optLong("endedAt")
                requireRule(id > 0 && startedAt >= 0) { "ข้อมูลรอบซ้อม sessions[$i] ไม่ถูกต้อง" }
                WorkoutSession(
                    id = id,
                    routineId = o.optLong("routineId"),
                    startedAt = startedAt,
                    endedAt = endedAt,
                    notes = o.optString("notes") ?: "",
                    isDeload = o.optBoolean("isDeload") ?: false,
                )
            }

            val setLogs = root.reqArray("setLogs").mapIndexed { i, item ->
                val o = item.asObj("setLogs[$i]")
                val id = o.reqLong("id")
                val setOrder = o.reqInt("setOrder")
                val weightKg = o.reqDouble("weightKg")
                val reps = o.reqInt("reps")
                val rir = o.optDouble("rir")
                val loggedAt = o.reqLong("loggedAt")
                requireRule(id > 0 && setOrder >= 1 && loggedAt >= 0) { "ข้อมูลเซ็ต setLogs[$i] ไม่ถูกต้อง" }
                requireRule(weightKg.isFinite() && weightKg >= 0 && weightKg <= SetInput.MAX_WEIGHT_KG) {
                    "น้ำหนักของ setLogs[$i] ไม่ถูกต้อง"
                }
                requireRule(reps in 1..SetInput.MAX_REPS) { "จำนวนครั้งของ setLogs[$i] ไม่ถูกต้อง" }
                requireRule(rir == null || (rir.isFinite() && rir >= 0)) { "ค่า RIR ของ setLogs[$i] ไม่ถูกต้อง" }
                SetLog(
                    id = id,
                    sessionId = o.reqLong("sessionId"),
                    exerciseId = o.reqLong("exerciseId"),
                    setOrder = setOrder,
                    isWarmup = o.reqBoolean("isWarmup"),
                    weightKg = weightKg,
                    reps = reps,
                    rir = rir,
                    note = o.optString("note") ?: "",
                    loggedAt = loggedAt,
                )
            }

            val bodyWeights = root.optArray("bodyWeights")?.mapIndexed { i, item ->
                val o = item.asObj("bodyWeights[$i]")
                val epochDay = o.reqLong("epochDay")
                val weightKg = o.reqDouble("weightKg")
                val loggedAt = o.reqLong("loggedAt")
                requireRule(
                    weightKg.isFinite() &&
                        weightKg in BodyWeightInput.MIN_WEIGHT_KG..BodyWeightInput.MAX_WEIGHT_KG
                ) {
                    "น้ำหนักตัวของ bodyWeights[$i] ไม่ถูกต้อง"
                }
                requireRule(loggedAt >= 0) { "เวลาบันทึกของ bodyWeights[$i] ไม่ถูกต้อง" }
                BodyWeightLog(
                    epochDay = epochDay,
                    weightKg = weightKg,
                    loggedAt = loggedAt,
                )
            }.orEmpty()

            val cardioLogs = root.optArray("cardioLogs")?.mapIndexed { i, item ->
                val o = item.asObj("cardioLogs[$i]")
                val id = o.reqLong("id")
                val startedAt = o.reqLong("startedAt")
                val durationSeconds = o.reqInt("durationSeconds")
                val distanceKm = o.optDouble("distanceKm")
                val avgHeartRate = o.optInt("avgHeartRate")
                val machineKcal = o.optInt("machineKcal")
                val loggedAt = o.reqLong("loggedAt")
                requireRule(id > 0 && startedAt >= 0 && loggedAt >= 0) {
                    "ข้อมูลคาร์ดิโอ cardioLogs[$i] ไม่ถูกต้อง"
                }
                requireRule(durationSeconds > 0) { "ระยะเวลาของ cardioLogs[$i] ไม่ถูกต้อง" }
                requireRule(distanceKm == null || (distanceKm.isFinite() && distanceKm >= 0.0)) {
                    "ระยะทางของ cardioLogs[$i] ไม่ถูกต้อง"
                }
                requireRule(avgHeartRate == null || avgHeartRate > 0) {
                    "อัตราการเต้นหัวใจของ cardioLogs[$i] ไม่ถูกต้อง"
                }
                requireRule(machineKcal == null || machineKcal >= 0) {
                    "แคลอรีจากเครื่องของ cardioLogs[$i] ไม่ถูกต้อง"
                }
                CardioLog(
                    id = id,
                    type = parseCardioType(o.reqString("type")),
                    startedAt = startedAt,
                    durationSeconds = durationSeconds,
                    intensity = parseCardioIntensity(o.reqString("intensity")),
                    distanceKm = distanceKm,
                    avgHeartRate = avgHeartRate,
                    machineKcal = machineKcal,
                    note = o.optString("note") ?: "",
                    loggedAt = loggedAt,
                )
            }

            val exerciseGoals = root.optArray("exerciseGoals")?.mapIndexed { i, item ->
                val o = item.asObj("exerciseGoals[$i]")
                val exerciseId = o.reqLong("exerciseId")
                val weightKg = o.reqDouble("weightKg")
                val reps = o.reqInt("reps")
                val createdAt = o.reqLong("createdAt")
                requireRule(exerciseId > 0) { "รหัสท่าของ exerciseGoals[$i] ไม่ถูกต้อง" }
                requireRule(weightKg.isFinite() && weightKg > 0.0 && weightKg <= ExerciseGoals.MAX_WEIGHT_KG) { "น้ำหนักเป้าหมายของ exerciseGoals[$i] ไม่ถูกต้อง" }
                requireRule(reps in 1..ExerciseGoals.MAX_REPS) { "จำนวนครั้งของ exerciseGoals[$i] ไม่ถูกต้อง" }
                requireRule(createdAt >= 0) { "เวลาสร้างของ exerciseGoals[$i] ไม่ถูกต้อง" }
                ExerciseGoal(
                    exerciseId = exerciseId,
                    weightKg = weightKg,
                    reps = reps,
                    createdAt = createdAt,
                )
            }

            val bodyMeasurements = root.optArray("bodyMeasurements")?.mapIndexed { i, item ->
                val o = item.asObj("bodyMeasurements[$i]")
                val type = parseMeasurementType(o.reqString("type"), "bodyMeasurements[$i].type")
                val epochDay = o.reqLong("epochDay")
                val valueCm = o.reqDouble("valueCm")
                val loggedAt = o.reqLong("loggedAt")
                requireRule(valueCm.isFinite() && valueCm in 10.0..300.0) {
                    "ค่าสัดส่วนของ bodyMeasurements[$i] ไม่ถูกต้อง"
                }
                requireRule(loggedAt >= 0) { "เวลาบันทึกของ bodyMeasurements[$i] ไม่ถูกต้อง" }
                BodyMeasurement(
                    type = type,
                    epochDay = epochDay,
                    valueCm = valueCm,
                    loggedAt = loggedAt,
                )
            }

            val settings = root["settings"]?.asObj("settings")?.let { o ->
                val goalWeightKg = o.optDouble("goalWeightKg")
                requireRule(
                    goalWeightKg == null ||
                        goalWeightKg in BodyWeightInput.MIN_WEIGHT_KG..BodyWeightInput.MAX_WEIGHT_KG
                ) {
                    "น้ำหนักเป้าหมายในไฟล์สำรองไม่ถูกต้อง"
                }
                val weeklyGoal = o.optInt("weeklyGoal")
                requireRule(
                    weeklyGoal == null || weeklyGoal in AppPrefs.MIN_WEEKLY_GOAL..AppPrefs.MAX_WEEKLY_GOAL
                ) {
                    "เป้าหมายจำนวนครั้งต่อสัปดาห์ในไฟล์สำรองไม่ถูกต้อง"
                }
                val deload = o["deload"]?.asObj("deload")?.let { d ->
                    // วันที่เกินจริง (เช่น เคยตั้งนาฬิกาเครื่องผิด) ให้ทิ้งเฉพาะค่านั้น ไม่ปฏิเสธประวัติซ้อมทั้งไฟล์
                    // +1 วันเผื่อเขตเวลา เพราะ exportedAt คิดวันแบบ UTC
                    val latestStart = Math.floorDiv(exportedAt, MILLIS_PER_DAY) + 1
                    BackupDeload(
                        startEpochDay = d.optLong("startEpochDay")?.takeIf { it in 0..latestStart },
                        snoozeUntilEpochDay = d.optLong("snoozeUntilEpochDay")
                            ?.takeIf { it in 0..(latestStart + DeloadAdvisor.SNOOZE_DAYS) },
                    )
                }
                // ค่าเกินช่วงให้ทิ้งเงียบๆ แบบเดียวกับ deload เพื่อไม่ปฏิเสธประวัติซ้อมทั้งไฟล์
                val weeklyCardioGoalMinutes = o.optInt("weeklyCardioGoalMinutes")
                    ?.takeIf { it in AppPrefs.MIN_WEEKLY_CARDIO_GOAL_MINUTES..AppPrefs.MAX_WEEKLY_CARDIO_GOAL_MINUTES }
                val profile = o["profile"]?.asObj("profile")?.let { p ->
                    val validSex = p.optString("sex")?.takeIf { raw -> Sex.entries.any { it.name == raw } }
                    BackupProfile(
                        heightCm = p.optInt("heightCm")?.takeIf { it in AppPrefs.MIN_HEIGHT_CM..AppPrefs.MAX_HEIGHT_CM },
                        birthYear = p.optInt("birthYear")?.takeIf { it in AppPrefs.MIN_BIRTH_YEAR..AppPrefs.MAX_BIRTH_YEAR },
                        sex = validSex,
                    )
                }
                BackupSettings(
                    goalWeightKg = goalWeightKg,
                    weeklyGoal = weeklyGoal,
                    deload = deload,
                    weeklyCardioGoalMinutes = weeklyCardioGoalMinutes,
                    profile = profile,
                )
            }

            // ตรวจ ID ไม่ซ้ำในแต่ละตาราง และชื่อท่าไม่ซ้ำ (case-insensitive)
            val exerciseIds = exercises.map { it.id }.toSet()
            requireRule(exerciseIds.size == exercises.size) { "พบรหัสท่าซ้ำกันในไฟล์สำรอง" }
            val exerciseNames = exercises.map { it.name.lowercase() }.toSet()
            requireRule(exerciseNames.size == exercises.size) { "พบชื่อท่าซ้ำกันในไฟล์สำรอง" }

            val routineIds = rawRoutines.map { it.id }.toSet()
            requireRule(routineIds.size == rawRoutines.size) { "พบรหัสตารางฝึกซ้ำกันในไฟล์สำรอง" }
            requireRule(routineExercises.map { it.id }.toSet().size == routineExercises.size) { "พบรหัส routineExercises ซ้ำกัน" }

            val sessionIds = sessions.map { it.id }.toSet()
            requireRule(sessionIds.size == sessions.size) { "พบรหัสรอบซ้อมซ้ำกันในไฟล์สำรอง" }
            requireRule(setLogs.map { it.id }.toSet().size == setLogs.size) { "พบรหัสเซ็ตซ้ำกันในไฟล์สำรอง" }
            requireRule(bodyWeights.map { it.epochDay }.toSet().size == bodyWeights.size) {
                "พบวันที่บันทึกน้ำหนักตัวซ้ำกันในไฟล์สำรอง"
            }
            if (cardioLogs != null) {
                requireRule(cardioLogs.map { it.id }.toSet().size == cardioLogs.size) {
                    "พบรหัสคาร์ดิโอซ้ำกันในไฟล์สำรอง"
                }
            }
            if (exerciseGoals != null) {
                requireRule(exerciseGoals.map { it.exerciseId }.toSet().size == exerciseGoals.size) {
                    "พบเป้าน้ำหนักซ้ำกันในไฟล์สำรอง"
                }
                exerciseGoals.forEach { g ->
                    requireRule(g.exerciseId in exerciseIds) {
                        "พบเป้าน้ำหนัก (exerciseId=${g.exerciseId}) ที่อ้างอิงท่าที่ไม่มีอยู่จริง"
                    }
                }
            }
            if (bodyMeasurements != null) {
                requireRule(bodyMeasurements.map { it.type to it.epochDay }.toSet().size == bodyMeasurements.size) {
                    "พบวันที่บันทึกสัดส่วนประเภทเดียวกันซ้ำกันในไฟล์สำรอง"
                }
            }

            // ตรวจความเชื่อมโยง Foreign Key ข้ามตาราง
            routineExercises.forEach { re ->
                requireRule(re.routineId in routineIds && re.exerciseId in exerciseIds) {
                    "พบท่าในตาราง (id=${re.id}) ที่อ้างอิงตารางหรือท่าที่ไม่มีอยู่จริง"
                }
            }
            sessions.forEach { s ->
                requireRule(s.routineId == null || s.routineId in routineIds) {
                    "พบรอบซ้อม (id=${s.id}) ที่อ้างอิงตารางที่ไม่มีอยู่จริง"
                }
            }
            setLogs.forEach { log ->
                requireRule(log.sessionId in sessionIds && log.exerciseId in exerciseIds) {
                    "พบเซ็ต (id=${log.id}) ที่อ้างอิงรอบซ้อมหรือท่าที่ไม่มีอยู่จริง"
                }
            }

            val normalizedRoutines = normalizeRotationOrder(normalizeActiveRoutine(rawRoutines))
            BackupData(
                formatVersion = formatVersion,
                exportedAt = exportedAt,
                appVersion = appVersion,
                exercises = exercises,
                routines = normalizedRoutines,
                routineExercises = routineExercises,
                sessions = sessions,
                setLogs = setLogs,
                bodyWeights = bodyWeights,
                settings = settings,
                cardioLogs = cardioLogs,
                exerciseGoals = exerciseGoals,
                bodyMeasurements = bodyMeasurements,
            ) to null
        } catch (e: BackupParseException) {
            null to e.message
        }
    }

    private fun normalizeActiveRoutine(routines: List<Routine>): List<Routine> {
        if (routines.isEmpty()) return routines
        val activeId = routines.firstOrNull { it.isActive }?.id
            ?: routines.minBy { it.name.lowercase() }.id
        return routines.map { it.copy(isActive = it.id == activeId) }
    }

    /** ปรับลำดับรอบสลับให้เป็น 1..n ต่อเนื่อง (ตัดค่า <= 0 เป็น null และรักษาลำดับเดิมเมื่อเลขซ้ำ) */
    private fun normalizeRotationOrder(routines: List<Routine>): List<Routine> {
        val orderById = routines
            .filter { (it.rotationOrder ?: 0) >= 1 }
            .sortedBy { it.rotationOrder }
            .mapIndexed { index, routine -> routine.id to (index + 1) }
            .toMap()
        return routines.map { it.copy(rotationOrder = orderById[it.id]) }
    }

    private fun parseGroup(raw: String, field: String): MuscleGroup = try {
        MuscleGroup.valueOf(raw)
    } catch (_: IllegalArgumentException) {
        throw BackupParseException("ไม่รู้จักกลุ่มกล้ามเนื้อ \"$raw\" ที่ $field")
    }

    private fun parseCardioType(raw: String): CardioType =
        runCatching { CardioType.valueOf(raw) }.getOrDefault(CardioType.OTHER)

    private fun parseCardioIntensity(raw: String): CardioIntensity =
        runCatching { CardioIntensity.valueOf(raw) }.getOrDefault(CardioIntensity.MODERATE)

    private fun parseMeasurementType(raw: String, field: String): MeasurementType = try {
        MeasurementType.valueOf(raw)
    } catch (_: IllegalArgumentException) {
        throw BackupParseException("ไม่รู้จักประเภทสัดส่วน \"$raw\" ที่ $field")
    }

    private inline fun requireRule(condition: Boolean, message: () -> String) {
        if (!condition) throw BackupParseException(message())
    }
}

private class BackupParseException(message: String) : RuntimeException(message)

// ---------------------------------------------------------------------------
// JSON Writer

private class JsonWriter(private val out: StringBuilder) {
    private var indent = 0
    /** true = อยู่ในรายการของ array: เขียนทั้งรายการในบรรทัดเดียว ให้ไฟล์เล็กลงเกือบครึ่งเมื่อประวัติยาวหลายปี */
    private var inline = false

    fun obj(block: () -> Unit) {
        out.append('{')
        indent++
        var first = true
        val prev = currentFirst
        currentFirst = true
        block()
        first = currentFirst
        currentFirst = prev
        indent--
        if (!first) newline()
        out.append('}')
    }

    private var currentFirst = true

    private fun nextEntry() {
        if (!currentFirst) out.append(',')
        currentFirst = false
        newline()
    }

    private fun newline() {
        if (inline) return
        out.append('\n')
        repeat(indent * 2) { out.append(' ') }
    }

    private fun key(name: String) {
        nextEntry()
        writeString(name)
        out.append(if (inline) ":" else ": ")
    }

    fun field(name: String, value: String) { key(name); writeString(value) }
    fun field(name: String, value: Int) { key(name); out.append(value) }
    fun field(name: String, value: Long) { key(name); out.append(value) }
    fun field(name: String, value: Boolean) { key(name); out.append(value) }
    fun field(name: String, value: Double) {
        require(value.isFinite()) { "Non-finite number in backup" }
        key(name)
        out.append(value)
    }

    fun nullableStringField(name: String, value: String?) {
        key(name)
        if (value == null) out.append("null") else writeString(value)
    }

    fun nullableIntField(name: String, value: Int?) {
        key(name)
        out.append(value?.toString() ?: "null")
    }

    fun nullableLongField(name: String, value: Long?) {
        key(name)
        out.append(value?.toString() ?: "null")
    }

    fun nullableDoubleField(name: String, value: Double?) {
        if (value != null) require(value.isFinite()) { "Non-finite number in backup" }
        key(name)
        out.append(value?.toString() ?: "null")
    }

    fun objField(name: String, block: () -> Unit) {
        key(name)
        obj(block)
    }

    fun <T> arrayField(name: String, items: List<T>, itemBlock: (T) -> Unit) {
        key(name)
        out.append('[')
        if (items.isNotEmpty()) {
            indent++
            items.forEachIndexed { idx, item ->
                if (idx > 0) out.append(',')
                newline()
                val wasInline = inline
                inline = true
                itemBlock(item)
                inline = wasInline
            }
            indent--
            newline()
        }
        out.append(']')
    }

    private fun writeString(s: String) {
        out.append('"')
        s.forEach { ch ->
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (ch.code < 0x20) {
                    out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    out.append(ch)
                }
            }
        }
        out.append('"')
    }
}

// ---------------------------------------------------------------------------
// JSON Parser (Recursive Descent)

private class JsonParser(private val src: String) {
    private var pos = 0
    /** ชื่อฟิลด์ซ้ำกันทุกแถว ใช้ String ตัวเดียวร่วมกัน ไม่ให้ไฟล์ที่มีหลายหมื่นเซ็ตกินหน่วยความจำ */
    private val keys = HashMap<String, String>()

    fun parseRootObject(): Map<String, Any?> {
        skipWs()
        val obj = parseObject()
        skipWs()
        if (pos != src.length) throw BackupParseException("พบอักขระเกินท้ายไฟล์ที่ตำแหน่ง $pos")
        return obj
    }

    private fun parseValue(): Any? {
        skipWs()
        if (pos >= src.length) throw BackupParseException("จบไฟล์ก่อนกำหนด")
        return when (src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> { expectLiteral("true"); true }
            'f' -> { expectLiteral("false"); false }
            'n' -> { expectLiteral("null"); null }
            '-', in '0'..'9' -> parseNumber()
            else -> throw BackupParseException("อักขระไม่คาดคิด '${src[pos]}' ที่ตำแหน่ง $pos")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        expect('{')
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (peek('}')) { pos++; return map }
        while (true) {
            skipWs()
            if (!peek('"')) throw BackupParseException("คาดหวังชื่อฟิลด์ที่ตำแหน่ง $pos")
            val k = parseString().let { keys.getOrPut(it) { it } }
            skipWs()
            expect(':')
            val v = parseValue()
            map[k] = v
            skipWs()
            when {
                peek(',') -> pos++
                peek('}') -> { pos++; return map }
                else -> throw BackupParseException("คาดหวัง ',' หรือ '}' ที่ตำแหน่ง $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val list = mutableListOf<Any?>()
        skipWs()
        if (peek(']')) { pos++; return list }
        while (true) {
            list += parseValue()
            skipWs()
            when {
                peek(',') -> pos++
                peek(']') -> { pos++; return list }
                else -> throw BackupParseException("คาดหวัง ',' หรือ ']' ที่ตำแหน่ง $pos")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        // ข้อความว่าง (โน้ตส่วนใหญ่) ไม่ต้องสร้างใหม่ทุกครั้ง
        if (peek('"')) { pos++; return "" }
        val sb = StringBuilder()
        while (pos < src.length) {
            val c = src[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= src.length) throw BackupParseException("escape ไม่สมบูรณ์ท้ายไฟล์")
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > src.length) throw BackupParseException("unicode escape ไม่สมบูรณ์")
                            val hex = src.substring(pos, pos + 4)
                            val code = hex.toIntOrNull(16) ?: throw BackupParseException("unicode escape ไม่ถูกต้อง: \\u$hex")
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> throw BackupParseException("escape ไม่รู้จัก \\$esc")
                    }
                }
                else -> {
                    if (c.code < 0x20) throw BackupParseException("อักขระควบคุมในข้อความ")
                    sb.append(c)
                }
            }
        }
        throw BackupParseException("ข้อความยังไม่ปิดเครื่องหมายคำพูด")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (peek('-')) pos++
        if (pos >= src.length || !src[pos].isDigit()) throw BackupParseException("ตัวเลขไม่ถูกต้องที่ตำแหน่ง $start")
        if (src[pos] == '0') {
            pos++
        } else {
            while (pos < src.length && src[pos].isDigit()) pos++
        }
        var isFloat = false
        if (peek('.')) {
            isFloat = true
            pos++
            if (pos >= src.length || !src[pos].isDigit()) throw BackupParseException("ทศนิยมไม่ถูกต้องที่ตำแหน่ง $start")
            while (pos < src.length && src[pos].isDigit()) pos++
        }
        if (peek('e') || peek('E')) {
            isFloat = true
            pos++
            if (peek('+') || peek('-')) pos++
            if (pos >= src.length || !src[pos].isDigit()) throw BackupParseException("เลขยกกำลังไม่ถูกต้องที่ตำแหน่ง $start")
            while (pos < src.length && src[pos].isDigit()) pos++
        }
        val raw = src.substring(start, pos)
        return if (isFloat) {
            raw.toDoubleOrNull()?.takeIf { it.isFinite() } ?: throw BackupParseException("ตัวเลขเกินขอบเขต: $raw")
        } else {
            raw.toLongOrNull() ?: raw.toDoubleOrNull()?.takeIf { it.isFinite() } ?: throw BackupParseException("ตัวเลขเกินขอบเขต: $raw")
        }
    }

    private fun expect(ch: Char) {
        if (pos >= src.length || src[pos] != ch) throw BackupParseException("คาดหวัง '$ch' ที่ตำแหน่ง $pos")
        pos++
    }

    private fun expectLiteral(lit: String) {
        if (!src.startsWith(lit, pos)) throw BackupParseException("ค่าไม่ถูกต้องที่ตำแหน่ง $pos")
        pos += lit.length
    }

    private fun peek(ch: Char): Boolean = pos < src.length && src[pos] == ch

    private fun skipWs() {
        while (pos < src.length && src[pos].let { it == ' ' || it == '\t' || it == '\n' || it == '\r' }) pos++
    }
}

@Suppress("UNCHECKED_CAST")
private fun Any?.asObj(ctx: String): Map<String, Any?> =
    this as? Map<String, Any?> ?: throw BackupParseException("คาดหวัง object ที่ $ctx")

private fun Map<String, Any?>.reqString(key: String): String =
    this[key] as? String ?: throw BackupParseException("ขาดหรือชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")

private fun Map<String, Any?>.optString(key: String): String? {
    val v = this[key] ?: return null
    return v as? String ?: throw BackupParseException("ชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")
}

private fun Map<String, Any?>.reqBoolean(key: String): Boolean =
    this[key] as? Boolean ?: throw BackupParseException("ขาดหรือชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")

private fun Map<String, Any?>.optBoolean(key: String): Boolean? {
    val v = this[key] ?: return null
    return v as? Boolean ?: throw BackupParseException("ชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")
}

private fun Map<String, Any?>.reqLong(key: String): Long =
    optLong(key) ?: throw BackupParseException("ขาดหรือชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")

private fun Map<String, Any?>.optLong(key: String): Long? {
    val v = this[key] ?: return null
    return when (v) {
        is Long -> v
        is Int -> v.toLong()
        is Double -> if (v.isFinite() && v % 1.0 == 0.0) v.toLong() else throw BackupParseException("ค่าไม่ใช่จำนวนเต็มที่ \"$key\"")
        else -> throw BackupParseException("ชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")
    }
}

private fun Map<String, Any?>.reqInt(key: String): Int =
    optInt(key) ?: throw BackupParseException("ขาดหรือชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")

private fun Map<String, Any?>.optInt(key: String): Int? {
    val v = optLong(key) ?: return null
    if (v !in Int.MIN_VALUE..Int.MAX_VALUE) throw BackupParseException("ค่าเกินขอบเขต Int ที่ \"$key\"")
    return v.toInt()
}

private fun Map<String, Any?>.reqDouble(key: String): Double =
    optDouble(key) ?: throw BackupParseException("ขาดหรือชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")

private fun Map<String, Any?>.optDouble(key: String): Double? {
    val v = this[key] ?: return null
    return when (v) {
        is Double -> v
        is Long -> v.toDouble()
        is Int -> v.toDouble()
        else -> throw BackupParseException("ชนิดข้อมูลผิดที่ฟิลด์ \"$key\"")
    }
}

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.reqArray(key: String): List<Any?> =
    this[key] as? List<Any?> ?: throw BackupParseException("ขาดหรือชนิดข้อมูลผิดที่รายการ \"$key\"")

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.optArray(key: String): List<Any?>? {
    val v = this[key] ?: return null
    return v as? List<Any?> ?: throw BackupParseException("ชนิดข้อมูลผิดที่รายการ \"$key\"")
}
