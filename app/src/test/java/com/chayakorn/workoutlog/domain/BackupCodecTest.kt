package com.chayakorn.workoutlog.domain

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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private fun sampleBackup() = BackupData(
        formatVersion = 1,
        exportedAt = 1_700_000_000_000L,
        appVersion = "1.2.0",
        exercises = listOf(
            Exercise(
                id = 1, name = "RDL \"Barbell\"\nLine2", targetMuscle = "Hamstrings & Glutes",
                primaryGroup = MuscleGroup.HAMSTRINGS, secondaryGroup = MuscleGroup.GLUTES,
                equipment = "Barbell \\ Rack", defaultIncrementKg = 5.0, defaultRestSeconds = 150,
                formNotes = "คุมจังหวะ \"ช้า\"\t2 วิ", isArchived = false,
            ),
            Exercise(
                id = 2, name = "Curl", targetMuscle = "Biceps",
                primaryGroup = MuscleGroup.BICEPS, secondaryGroup = null,
                equipment = "", defaultIncrementKg = 2.5, defaultRestSeconds = 90,
                formNotes = "", isArchived = true,
            ),
        ),
        routines = listOf(
            Routine(id = 10, name = "Full Body", description = "ตารางหลัก", isActive = true, createdAt = 100L),
            Routine(id = 11, name = "Upper", description = "", isActive = false, createdAt = 200L),
        ),
        routineExercises = listOf(
            RoutineExercise(100, 10, 1, 1, 2, 6, 8, 2.0, 150, 5.0),
            RoutineExercise(101, 10, 2, 2, 2, 10, 12, 1.0, 90, null),
        ),
        sessions = listOf(
            WorkoutSession(id = 1000, routineId = 10, startedAt = 5000L, endedAt = 8000L, notes = "นอนพอ"),
            WorkoutSession(id = 1001, routineId = null, startedAt = 9000L, endedAt = null, notes = ""),
        ),
        setLogs = listOf(
            SetLog(1, 1000, 1, 1, true, 40.0, 8, null, "วอร์ม", 5100L),
            SetLog(2, 1000, 1, 2, false, 80.0, 8, 2.0, "", 5300L),
        ),
    )

    @Test
    fun `encode and decode round-trips all fields including Thai and special characters`() {
        val original = sampleBackup()
        val json = BackupCodec.encode(original)
        val (decoded, err) = BackupCodec.decode(json)
        assertNull(err)
        assertEquals(original, decoded)
    }

    @Test
    fun `rejects malformed json and unsupported format version`() {
        val (badJson, err1) = BackupCodec.decode("{broken")
        assertNull(badJson)
        assertNotNull(err1)

        val futureJson = BackupCodec.encode(sampleBackup().copy(formatVersion = 2))
        val (future, err2) = BackupCodec.decode(futureJson)
        assertNull(future)
        assertTrue(err2!!.contains("v2"))
    }

    @Test
    fun `rejects unknown muscle group and duplicate exercise names`() {
        val valid = BackupCodec.encode(sampleBackup())
        val badGroup = valid.replace("\"HAMSTRINGS\"", "\"UNKNOWN_MUSCLE\"")
        assertNull(BackupCodec.decode(badGroup).first)

        val dupNames = BackupCodec.encode(
            sampleBackup().copy(
                exercises = listOf(
                    sampleBackup().exercises[0],
                    sampleBackup().exercises[1].copy(name = "rdl \"barbell\"\nline2"),
                )
            )
        )
        assertNull(BackupCodec.decode(dupNames).first)
    }

    @Test
    fun `rejects broken foreign keys`() {
        val brokenRe = sampleBackup().copy(
            routineExercises = listOf(RoutineExercise(100, 999, 1, 1, 2, 6, 8, 2.0, 150, null))
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(brokenRe)).first)

        val brokenSession = sampleBackup().copy(
            sessions = listOf(WorkoutSession(1000, 999, 5000L, 8000L, ""))
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(brokenSession)).first)

        val brokenSet = sampleBackup().copy(
            setLogs = listOf(SetLog(1, 1000, 999, 1, false, 60.0, 8, 2.0, "", 5100L))
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(brokenSet)).first)
    }

    @Test
    fun `normalizes active routine when 0 or multiple active`() {
        val zeroActive = sampleBackup().copy(
            routines = listOf(
                Routine(id = 10, name = "Zulu", isActive = false, createdAt = 100L),
                Routine(id = 11, name = "Alpha", isActive = false, createdAt = 200L),
            )
        )
        val (resZero, errZero) = BackupCodec.decode(BackupCodec.encode(zeroActive))
        assertNull(errZero)
        assertEquals(listOf(false, true), resZero!!.routines.map { it.isActive })

        val twoActive = sampleBackup().copy(
            routines = listOf(
                Routine(id = 10, name = "First", isActive = true, createdAt = 100L),
                Routine(id = 11, name = "Second", isActive = true, createdAt = 200L),
            )
        )
        val (resTwo, errTwo) = BackupCodec.decode(BackupCodec.encode(twoActive))
        assertNull(errTwo)
        assertEquals(listOf(true, false), resTwo!!.routines.map { it.isActive })
    }

    @Test
    fun `round-trips routine rotationOrder`() {
        val withRotation = sampleBackup().copy(
            routines = listOf(
                Routine(id = 10, name = "Full Body A", description = "ตารางหลัก", isActive = true, createdAt = 100L, rotationOrder = 1),
                Routine(id = 11, name = "Full Body B", description = "", isActive = false, createdAt = 200L, rotationOrder = 2),
                Routine(id = 12, name = "Bonus", description = "", isActive = false, createdAt = 300L, rotationOrder = null),
            )
        )
        val json = BackupCodec.encode(withRotation)
        val (decoded, err) = BackupCodec.decode(json)
        assertNull(err)
        assertEquals(withRotation, decoded)
        assertEquals(listOf(1, 2, null), decoded!!.routines.map { it.rotationOrder })
    }

    @Test
    fun `imports legacy json without rotationOrder field as null`() {
        val json = BackupCodec.encode(sampleBackup())
        // ลบฟิลด์ rotationOrder ออกจาก JSON เพื่อจำลองไฟล์สำรองเวอร์ชันเก่า
        val legacyJson = json.replace(Regex(",\\s*\"rotationOrder\":\\s*(?:null|-?\\d+)"), "")
        assertTrue(!legacyJson.contains("rotationOrder"))

        val (decoded, err) = BackupCodec.decode(legacyJson)
        assertNull(err)
        assertEquals(listOf(null, null), decoded!!.routines.map { it.rotationOrder })
    }

    @Test
    fun `normalizes duplicate, gapped, and non-positive rotationOrder`() {
        val messy = sampleBackup().copy(
            routines = listOf(
                Routine(id = 10, name = "Neg", isActive = true, createdAt = 100L, rotationOrder = -2),
                Routine(id = 11, name = "Zero", isActive = false, createdAt = 200L, rotationOrder = 0),
                Routine(id = 12, name = "Dup1", isActive = false, createdAt = 300L, rotationOrder = 2),
                Routine(id = 13, name = "Dup2", isActive = false, createdAt = 400L, rotationOrder = 2),
                Routine(id = 14, name = "High", isActive = false, createdAt = 500L, rotationOrder = 7),
            )
        )
        val (decoded, err) = BackupCodec.decode(BackupCodec.encode(messy))
        assertNull(err)
        assertEquals(listOf(null, null, 1, 2, 3), decoded!!.routines.map { it.rotationOrder })
    }

    @Test
    fun `round-trips bodyWeights`() {
        val withWeights = sampleBackup().copy(
            bodyWeights = listOf(
                BodyWeightLog(epochDay = 20_000L, weightKg = 72.4, loggedAt = 1_700_000_000_000L),
                BodyWeightLog(epochDay = 20_002L, weightKg = 71.9, loggedAt = 1_700_172_800_000L),
            )
        )
        val json = BackupCodec.encode(withWeights)
        val (decoded, err) = BackupCodec.decode(json)
        assertNull(err)
        assertEquals(withWeights, decoded)
    }

    @Test
    fun `old json without bodyWeights decodes to empty list`() {
        val json = BackupCodec.encode(sampleBackup())
        val legacyJson = json.replace(Regex(",\\s*\"bodyWeights\":\\s*\\[\\s*]"), "")
        assertTrue(!legacyJson.contains("bodyWeights"))

        val (decoded, err) = BackupCodec.decode(legacyJson)
        assertNull(err)
        assertTrue(decoded!!.bodyWeights.isEmpty())
    }

    @Test
    fun `rejects invalid body weight and duplicate epochDay`() {
        val tooLight = sampleBackup().copy(
            bodyWeights = listOf(BodyWeightLog(epochDay = 20_000L, weightKg = 19.9, loggedAt = 1_000L))
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(tooLight)).first)

        val tooHeavy = sampleBackup().copy(
            bodyWeights = listOf(BodyWeightLog(epochDay = 20_000L, weightKg = 400.1, loggedAt = 1_000L))
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(tooHeavy)).first)

        val duplicateDay = sampleBackup().copy(
            bodyWeights = listOf(
                BodyWeightLog(epochDay = 20_000L, weightKg = 72.0, loggedAt = 1_000L),
                BodyWeightLog(epochDay = 20_000L, weightKg = 72.5, loggedAt = 2_000L),
            )
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(duplicateDay)).first)
    }

    @Test
    fun `round-trips session isDeload`() {
        val withDeload = sampleBackup().copy(
            sessions = listOf(
                WorkoutSession(id = 1000, routineId = 10, startedAt = 5000L, endedAt = 8000L, notes = "deload", isDeload = true),
                WorkoutSession(id = 1001, routineId = null, startedAt = 9000L, endedAt = 12000L, notes = "", isDeload = false),
            )
        )
        val json = BackupCodec.encode(withDeload)
        val (decoded, err) = BackupCodec.decode(json)
        assertNull(err)
        assertEquals(withDeload, decoded)
        assertEquals(listOf(true, false), decoded!!.sessions.map { it.isDeload })
    }

    @Test
    fun `old json without isDeload decodes to false`() {
        val json = BackupCodec.encode(sampleBackup())
        val legacyJson = json.replace(Regex(",\\s*\"isDeload\":\\s*(?:true|false)"), "")
        assertTrue(!legacyJson.contains("isDeload"))

        val (decoded, err) = BackupCodec.decode(legacyJson)
        assertNull(err)
        assertEquals(listOf(false, false), decoded!!.sessions.map { it.isDeload })
    }

    @Test
    fun `round-trips goal weight including not set`() {
        listOf(68.5, 70.0, null).forEach { goal ->
            val original = sampleBackup().copy(settings = BackupSettings(goalWeightKg = goal))
            val (decoded, err) = BackupCodec.decode(BackupCodec.encode(original))
            assertNull(err)
            assertEquals(original, decoded)
        }
    }

    @Test
    fun `old json without settings decodes to null settings`() {
        val legacyJson = BackupCodec.encode(sampleBackup())
        assertTrue(!legacyJson.contains("settings"))

        val (decoded, err) = BackupCodec.decode(legacyJson)
        assertNull(err)
        assertNull(decoded!!.settings)
    }

    @Test
    fun `rejects out of range goal weight`() {
        listOf(19.9, 400.1).forEach { goal ->
            val bad = sampleBackup().copy(settings = BackupSettings(goalWeightKg = goal))
            val (decoded, err) = BackupCodec.decode(BackupCodec.encode(bad))
            assertNull(decoded)
            assertTrue(err!!.contains("น้ำหนักเป้าหมาย"))
        }
    }

    @Test
    fun `round-trips weekly goal and treats missing field as null`() {
        listOf(1, 5, 7).forEach { goal ->
            val original = sampleBackup().copy(settings = BackupSettings(goalWeightKg = 68.5, weeklyGoal = goal))
            val (decoded, err) = BackupCodec.decode(BackupCodec.encode(original))
            assertNull(err)
            assertEquals(original, decoded)
        }

        val json = BackupCodec.encode(sampleBackup().copy(settings = BackupSettings(goalWeightKg = 68.5, weeklyGoal = 5)))
        val withoutField = json.replace(Regex(",\\s*\"weeklyGoal\":\\s*5"), "")
        assertTrue(!withoutField.contains("weeklyGoal"))
        val (decoded, err) = BackupCodec.decode(withoutField)
        assertNull(err)
        assertEquals(BackupSettings(goalWeightKg = 68.5, weeklyGoal = null), decoded!!.settings)
    }

    @Test
    fun `rejects out of range weekly goal`() {
        listOf(0, 8).forEach { goal ->
            val bad = sampleBackup().copy(settings = BackupSettings(goalWeightKg = null, weeklyGoal = goal))
            val (decoded, err) = BackupCodec.decode(BackupCodec.encode(bad))
            assertNull(decoded)
            assertTrue(err!!.contains("ครั้งต่อสัปดาห์"))
        }
    }

    /** ส่งออกวันที่ 20_000 (epochDay) */
    private fun backupWithDeload(deload: BackupDeload?) = sampleBackup().copy(
        exportedAt = 20_000L * 86_400_000L,
        settings = BackupSettings(goalWeightKg = null, weeklyGoal = 3, deload = deload),
    )

    @Test
    fun `round-trips deload state including not set`() {
        listOf(
            BackupDeload(startEpochDay = 19_998, snoozeUntilEpochDay = null),
            BackupDeload(startEpochDay = null, snoozeUntilEpochDay = 20_007),
            BackupDeload(startEpochDay = 19_900, snoozeUntilEpochDay = 20_003),
            BackupDeload(startEpochDay = null, snoozeUntilEpochDay = null),
        ).forEach { deload ->
            val original = backupWithDeload(deload)
            val (decoded, err) = BackupCodec.decode(BackupCodec.encode(original))
            assertNull(err)
            assertEquals(original, decoded)
        }
    }

    @Test
    fun `settings without deload decodes to null deload`() {
        val json = BackupCodec.encode(backupWithDeload(null))
        assertTrue(!json.contains("\"deload\""))
        val (decoded, err) = BackupCodec.decode(json)
        assertNull(err)
        assertNull(decoded!!.settings!!.deload)
        assertEquals(3, decoded.settings!!.weeklyGoal)
    }

    @Test
    fun `drops impossible deload dates but keeps the rest of the backup`() {
        val edge = BackupDeload(startEpochDay = 20_001, snoozeUntilEpochDay = 20_008)
        assertEquals(edge, BackupCodec.decode(BackupCodec.encode(backupWithDeload(edge))).first!!.settings!!.deload)

        listOf(
            BackupDeload(startEpochDay = 20_002, snoozeUntilEpochDay = 20_009),
            BackupDeload(startEpochDay = -1, snoozeUntilEpochDay = -1),
        ).forEach { bad ->
            val original = backupWithDeload(bad)
            val (decoded, err) = BackupCodec.decode(BackupCodec.encode(original))
            assertNull(err)
            assertEquals(BackupDeload(null, null), decoded!!.settings!!.deload)
            assertEquals(original.setLogs, decoded.setLogs)
        }
    }

    @Test
    fun `round-trips cardioLogs and omits field when null`() {
        val withoutCardio = sampleBackup()
        val legacyJson = BackupCodec.encode(withoutCardio)
        assertTrue(!legacyJson.contains("\"cardioLogs\""))
        val (legacyDecoded, legacyErr) = BackupCodec.decode(legacyJson)
        assertNull(legacyErr)
        assertNull(legacyDecoded!!.cardioLogs)

        val withCardio = sampleBackup().copy(
            cardioLogs = listOf(
                CardioLog(
                    id = 5,
                    type = CardioType.TREADMILL,
                    startedAt = 10_000L,
                    durationSeconds = 1_800,
                    intensity = CardioIntensity.MODERATE,
                    distanceKm = 4.2,
                    avgHeartRate = 142,
                    machineKcal = 280,
                    note = "เดินชัน \"8%\"",
                    loggedAt = 12_000L,
                ),
                CardioLog(
                    id = 9,
                    type = CardioType.BIKE,
                    startedAt = 20_000L,
                    durationSeconds = 900,
                    intensity = CardioIntensity.LIGHT,
                    distanceKm = null,
                    avgHeartRate = null,
                    machineKcal = null,
                    note = "",
                    loggedAt = 21_000L,
                ),
            ),
        )
        val json = BackupCodec.encode(withCardio)
        assertTrue(json.contains("\"cardioLogs\""))
        val (decoded, err) = BackupCodec.decode(json)
        assertNull(err)
        assertEquals(withCardio, decoded)

        // รายการว่างยังต้อง decode เป็น emptyList (ไม่ใช่ null) เพื่อแยกจากไฟล์เก่า
        val emptyCardio = sampleBackup().copy(cardioLogs = emptyList())
        val (emptyDecoded, emptyErr) = BackupCodec.decode(BackupCodec.encode(emptyCardio))
        assertNull(emptyErr)
        assertEquals(emptyList<CardioLog>(), emptyDecoded!!.cardioLogs)
    }

    @Test
    fun `maps unknown cardio enums to OTHER and MODERATE and rejects non-positive duration`() {
        val withCardio = sampleBackup().copy(
            cardioLogs = listOf(
                CardioLog(
                    id = 1,
                    type = CardioType.RUN,
                    startedAt = 10_000L,
                    durationSeconds = 1_200,
                    intensity = CardioIntensity.HARD,
                    loggedAt = 11_000L,
                ),
            ),
        )
        val unknownEnumJson = BackupCodec.encode(withCardio)
            .replace("\"RUN\"", "\"SWIMMING\"")
            .replace("\"HARD\"", "\"EXTREME\"")
        val (decoded, err) = BackupCodec.decode(unknownEnumJson)
        assertNull(err)
        val log = decoded!!.cardioLogs!!.single()
        assertEquals(CardioType.OTHER, log.type)
        assertEquals(CardioIntensity.MODERATE, log.intensity)

        val zeroDuration = withCardio.copy(
            cardioLogs = listOf(withCardio.cardioLogs!!.single().copy(durationSeconds = 0)),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(zeroDuration)).first)

        val duplicateIds = withCardio.copy(
            cardioLogs = listOf(
                withCardio.cardioLogs!!.single(),
                withCardio.cardioLogs!!.single().copy(startedAt = 20_000L),
            ),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(duplicateIds)).first)
    }

    @Test
    fun `round-trips cardio goal and profile settings and drops out-of-range values silently`() {
        val original = sampleBackup().copy(
            settings = BackupSettings(
                goalWeightKg = 70.0,
                weeklyGoal = 4,
                weeklyCardioGoalMinutes = 180,
                profile = BackupProfile(heightCm = 175, birthYear = 1995, sex = Sex.MALE.name),
            ),
        )
        val (decoded, err) = BackupCodec.decode(BackupCodec.encode(original))
        assertNull(err)
        assertEquals(original, decoded)

        // weeklyCardioGoalMinutes = 0 (ปิดเป้า) และ profile ที่เป็น null ทั้งหมดต้อง round-trip ได้
        val disabled = sampleBackup().copy(
            settings = BackupSettings(
                goalWeightKg = null,
                weeklyCardioGoalMinutes = 0,
                profile = BackupProfile(heightCm = null, birthYear = null, sex = null),
            ),
        )
        val (disabledDecoded, disabledErr) = BackupCodec.decode(BackupCodec.encode(disabled))
        assertNull(disabledErr)
        assertEquals(disabled, disabledDecoded)

        // ค่าเกินช่วงหรือเพศไม่รู้จักให้ทิ้งเงียบๆ ไม่ปฏิเสธทั้งไฟล์
        val outOfRange = sampleBackup().copy(
            settings = BackupSettings(
                goalWeightKg = 70.0,
                weeklyCardioGoalMinutes = 1_500,
                profile = BackupProfile(heightCm = 90, birthYear = 1850, sex = "OTHER"),
            ),
        )
        val (sanitized, sanitizedErr) = BackupCodec.decode(BackupCodec.encode(outOfRange))
        assertNull(sanitizedErr)
        assertNull(sanitized!!.settings!!.weeklyCardioGoalMinutes)
        assertEquals(BackupProfile(null, null, null), sanitized.settings!!.profile)
        assertEquals(outOfRange.setLogs, sanitized.setLogs)
    }

    @Test
    fun `round-trips exerciseGoals and bodyMeasurements and legacy json decodes to null`() {
        val legacyJson = BackupCodec.encode(sampleBackup())
        assertTrue(!legacyJson.contains("\"exerciseGoals\""))
        assertTrue(!legacyJson.contains("\"bodyMeasurements\""))
        val (legacyDecoded, legacyErr) = BackupCodec.decode(legacyJson)
        assertNull(legacyErr)
        assertNull(legacyDecoded!!.exerciseGoals)
        assertNull(legacyDecoded.bodyMeasurements)

        val full = sampleBackup().copy(
            exerciseGoals = listOf(
                ExerciseGoal(exerciseId = 1L, weightKg = 100.0, reps = 8, createdAt = 1_000L),
            ),
            bodyMeasurements = listOf(
                BodyMeasurement(type = MeasurementType.WAIST, epochDay = 20_000L, valueCm = 80.5, loggedAt = 2_000L),
                BodyMeasurement(type = MeasurementType.CHEST, epochDay = 20_000L, valueCm = 98.0, loggedAt = 2_000L),
            ),
        )
        val (decoded, err) = BackupCodec.decode(BackupCodec.encode(full))
        assertNull(err)
        assertEquals(full, decoded)
    }

    @Test
    fun `rejects invalid exerciseGoals and bodyMeasurements`() {
        // exerciseGoal: unknown exerciseId, duplicate exerciseId, non-positive weight, bad reps
        val unknownGoalEx = sampleBackup().copy(
            exerciseGoals = listOf(ExerciseGoal(exerciseId = 999L, weightKg = 80.0, reps = 8, createdAt = 1L)),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(unknownGoalEx)).first)

        val dupGoal = sampleBackup().copy(
            exerciseGoals = listOf(
                ExerciseGoal(exerciseId = 1L, weightKg = 80.0, reps = 8, createdAt = 1L),
                ExerciseGoal(exerciseId = 1L, weightKg = 90.0, reps = 5, createdAt = 2L),
            ),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(dupGoal)).first)

        val badGoalWeight = sampleBackup().copy(
            exerciseGoals = listOf(ExerciseGoal(exerciseId = 1L, weightKg = 0.0, reps = 8, createdAt = 1L)),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(badGoalWeight)).first)

        val badGoalReps = sampleBackup().copy(
            exerciseGoals = listOf(ExerciseGoal(exerciseId = 1L, weightKg = 80.0, reps = 101, createdAt = 1L)),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(badGoalReps)).first)

        // bodyMeasurement: unknown type, out-of-range valueCm, duplicate (type, epochDay)
        val validM = sampleBackup().copy(
            bodyMeasurements = listOf(
                BodyMeasurement(type = MeasurementType.WAIST, epochDay = 20_000L, valueCm = 80.0, loggedAt = 1L),
            ),
        )
        val unknownType = BackupCodec.encode(validM).replace("\"WAIST\"", "\"NECK\"")
        assertNull(BackupCodec.decode(unknownType).first)

        val tooSmall = sampleBackup().copy(
            bodyMeasurements = listOf(
                BodyMeasurement(type = MeasurementType.ARM, epochDay = 20_000L, valueCm = 9.9, loggedAt = 1L),
            ),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(tooSmall)).first)

        val tooLarge = sampleBackup().copy(
            bodyMeasurements = listOf(
                BodyMeasurement(type = MeasurementType.HIPS, epochDay = 20_000L, valueCm = 300.1, loggedAt = 1L),
            ),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(tooLarge)).first)

        val dupMeasurement = sampleBackup().copy(
            bodyMeasurements = listOf(
                BodyMeasurement(type = MeasurementType.WAIST, epochDay = 20_000L, valueCm = 80.0, loggedAt = 1L),
                BodyMeasurement(type = MeasurementType.WAIST, epochDay = 20_000L, valueCm = 81.0, loggedAt = 2L),
            ),
        )
        assertNull(BackupCodec.decode(BackupCodec.encode(dupMeasurement)).first)
    }

    /** ไฟล์ต้องไม่บวมจนเกินเพดานนำเข้า: ประวัติ 5 ปี (ราว 35,000 เซ็ต) เคยได้ 8.6 MB จากเพดาน 10 MB */
    @Test
    fun encode_writesOneRecordPerLine_andStaysSmall() {
        val base = sampleBackup()
        val template = base.setLogs.first()
        val sets = (1L..2_000L).map { template.copy(id = it, setOrder = 1, note = "") }
        val json = BackupCodec.encode(base.copy(setLogs = sets))

        val setLines = json.substringAfter("\"setLogs\"").substringBefore("\n  ]").lines().drop(1)
        assertEquals(2_000, setLines.size)
        assertTrue(setLines.all { it.trim().startsWith("{\"id\":") && it.trim().trimEnd(',').endsWith("}") })
        assertTrue("bytes ต่อเซ็ต = ${json.length / sets.size}", json.length / sets.size < 190)
        assertEquals(sets, BackupCodec.decode(json).first!!.setLogs)
    }

    /** ไฟล์จากรุ่นก่อน 1.26 เขียน 1 ฟิลด์ต่อบรรทัด ต้องยังนำเข้าได้เหมือนเดิม */
    @Test
    fun decode_readsOldIndentedLayout() {
        val data = sampleBackup()
        val compact = BackupCodec.encode(data)
        // แตกบรรทัดเฉพาะเครื่องหมายที่อยู่นอกข้อความ ให้หน้าตาเหมือนไฟล์รุ่นเก่า
        val old = buildString {
            var inString = false
            var escaped = false
            compact.forEach { c ->
                append(c)
                when {
                    escaped -> escaped = false
                    inString && c == '\\' -> escaped = true
                    c == '"' -> inString = !inString
                    !inString && (c == ',' || c == '{') -> append("\n      ")
                    !inString && c == ':' -> append(' ')
                }
            }
        }
        assertTrue(old.length > compact.length)
        assertEquals(BackupCodec.decode(compact).first, BackupCodec.decode(old).first)
    }
}
