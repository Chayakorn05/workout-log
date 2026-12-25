package com.chayakorn.workoutlog.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chayakorn.workoutlog.domain.BackupCodec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DaoAndDraftStoreTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun exercise(name: String, primary: MuscleGroup = MuscleGroup.CHEST, secondary: MuscleGroup? = null) = Exercise(
        name = name,
        targetMuscle = primary.displayName,
        primaryGroup = primary,
        secondaryGroup = secondary,
        defaultIncrementKg = 2.5,
        defaultRestSeconds = 90,
    )

    @Test
    fun routineDao_activeAndDuplicateGuard() = runBlocking {
        val rDao = db.routineDao()
        val eDao = db.exerciseDao()

        assertFalse(rDao.hasActiveRoutine())
        val r1 = rDao.insertRoutine(Routine(name = "B Routine", isActive = false))
        val r2 = rDao.insertRoutine(Routine(name = "A Routine", isActive = false))
        assertEquals(r2, rDao.getFirstRoutineId())

        rDao.setActiveRoutine(r1)
        assertTrue(rDao.hasActiveRoutine())
        assertEquals(r1, rDao.observeActiveRoutine().first()?.id)

        rDao.setActiveRoutine(r2)
        assertEquals(r2, rDao.observeActiveRoutine().first()?.id)

        val exId = eDao.insert(exercise("Bench Press"))
        assertFalse(rDao.containsExercise(r2, exId))
        rDao.insertRoutineExercise(
            RoutineExercise(routineId = r2, exerciseId = exId, position = 1, targetSets = 2, minReps = 8, maxReps = 10, targetRir = 1.5, restSeconds = 120)
        )
        assertTrue(rDao.containsExercise(r2, exId))

        rDao.removeExerciseFromAllRoutines(exId)
        assertFalse(rDao.containsExercise(r2, exId))
    }

    /** ตัวกรองท่าใน History: รวมท่าที่ซ่อนและท่าที่เล่นเฉพาะ deload แต่ไม่รวมท่าที่มีแค่ Warm-up หรือรอบที่ยังไม่จบ */
    @Test
    fun sessionDao_historyFilterExercises() = runBlocking {
        val sDao = db.sessionDao()
        val eDao = db.exerciseDao()
        val archived = eDao.insert(exercise("b hidden").copy(isArchived = true))
        val deloadOnly = eDao.insert(exercise("A deload"))
        val warmupOnly = eDao.insert(exercise("C warmup"))
        val unfinished = eDao.insert(exercise("D unfinished"))
        val normal = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 1_000L, endedAt = 2_000L))
        val deload = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 3_000L, endedAt = 4_000L, isDeload = true))
        val open = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 5_000L))
        sDao.insertSet(SetLog(sessionId = normal, exerciseId = archived, setOrder = 1, weightKg = 20.0, reps = 10))
        sDao.insertSet(SetLog(sessionId = normal, exerciseId = warmupOnly, setOrder = 1, isWarmup = true, weightKg = 20.0, reps = 10))
        sDao.insertSet(SetLog(sessionId = deload, exerciseId = deloadOnly, setOrder = 1, weightKg = 20.0, reps = 10))
        sDao.insertSet(SetLog(sessionId = open, exerciseId = unfinished, setOrder = 1, weightKg = 20.0, reps = 10))

        assertEquals(listOf("A deload", "b hidden"), sDao.observeAllExercisesWithHistory().first().map { it.name })
        assertEquals(3, db.backupDao().observeAllFinishedSetLogCount().first())
    }

    @Test
    fun sessionDao_renumberSetsFollowsRowOrder() = runBlocking {
        val sDao = db.sessionDao()
        val exId = db.exerciseDao().insert(exercise("Bench Press"))
        val sessionId = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 1000L))
        // ติ๊กเซ็ตจริงก่อน แล้วแทรก Warm-up ข้างหน้า: ลำดับที่บันทึกตอนติ๊กจึงซ้ำกัน
        val working = sDao.insertSet(SetLog(sessionId = sessionId, exerciseId = exId, setOrder = 1, isWarmup = false, weightKg = 60.0, reps = 8, rir = 2.0))
        val warmup = sDao.insertSet(SetLog(sessionId = sessionId, exerciseId = exId, setOrder = 1, isWarmup = true, weightKg = 20.0, reps = 10, rir = null))

        sDao.renumberSets(listOf(warmup, working))

        assertEquals(listOf(warmup to 1, working to 2), sDao.getSetsForSession(sessionId).map { it.id to it.setOrder })
    }

    @Test
    fun exerciseDao_archiveUnarchiveAndHasHistory() = runBlocking {
        val eDao = db.exerciseDao()
        val sDao = db.sessionDao()

        val exId = eDao.insert(exercise("Squat", MuscleGroup.QUADS, MuscleGroup.GLUTES))
        assertFalse(eDao.hasHistory(exId))

        val sessionId = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 1000L, endedAt = 2000L))
        sDao.insertSet(SetLog(sessionId = sessionId, exerciseId = exId, setOrder = 1, weightKg = 100.0, reps = 5, rir = 2.0))
        assertTrue(eDao.hasHistory(exId))

        eDao.archive(exId)
        assertTrue(eDao.observeAll().first().isEmpty())
        assertEquals(listOf(exId), eDao.observeArchived().first().map { it.id })

        eDao.unarchive(exId)
        assertEquals(listOf(exId), eDao.observeAll().first().map { it.id })
        assertTrue(eDao.observeArchived().first().isEmpty())
    }

    @Test
    fun sessionDao_lastSessionHistoryWeeklyAndMaxSetOrder() = runBlocking {
        val rDao = db.routineDao()
        val eDao = db.exerciseDao()
        val sDao = db.sessionDao()

        val routineId = rDao.insertRoutine(Routine(name = "Full Body", isActive = true))
        val exA = eDao.insert(exercise("Bench", MuscleGroup.CHEST))
        val exB = eDao.insert(exercise("Row", MuscleGroup.BACK))
        rDao.insertRoutineExercise(RoutineExercise(routineId = routineId, exerciseId = exB, position = 1, targetSets = 2, minReps = 8, maxReps = 10, targetRir = 2.0, restSeconds = 90))
        rDao.insertRoutineExercise(RoutineExercise(routineId = routineId, exerciseId = exA, position = 2, targetSets = 2, minReps = 8, maxReps = 10, targetRir = 2.0, restSeconds = 90))

        // Finished session 1
        val s1 = sDao.insertSession(WorkoutSession(routineId = routineId, startedAt = 1_000L, endedAt = 2_000L))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = exA, setOrder = 1, isWarmup = true, weightKg = 20.0, reps = 10, rir = null))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = exA, setOrder = 2, isWarmup = false, weightKg = 60.0, reps = 8, rir = 2.0))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = exB, setOrder = 1, isWarmup = false, weightKg = 50.0, reps = 10, rir = 1.0))

        // Finished session 2 (to be excluded when querying previous for s2)
        val s2 = sDao.insertSession(WorkoutSession(routineId = routineId, startedAt = 5_000L, endedAt = 6_000L))
        sDao.insertSet(SetLog(sessionId = s2, exerciseId = exA, setOrder = 1, isWarmup = false, weightKg = 62.5, reps = 8, rir = 1.0))

        // Unfinished session (should be ignored by getLastSessionSets)
        val s3 = sDao.insertSession(WorkoutSession(routineId = routineId, startedAt = 9_000L, endedAt = null))
        sDao.insertSet(SetLog(sessionId = s3, exerciseId = exA, setOrder = 1, isWarmup = false, weightKg = 70.0, reps = 8, rir = 1.0))

        assertEquals(2, sDao.maxSetOrder(s1, exA))
        assertEquals(0, sDao.maxSetOrder(s1, 999L))

        val lastForS2 = sDao.getLastSessionSets(exA, excludeSessionId = s2)
        assertEquals(listOf(20.0, 60.0), lastForS2.map { it.weightKg })

        val history = sDao.observeHistory().first()
        assertEquals(listOf(s2, s1), history.map { it.session.id })
        val h1 = history.first { it.session.id == s1 }
        assertEquals(2, h1.workingSets) // excludes warm-up
        assertEquals(60.0 * 8 + 50.0 * 10, h1.volumeKg, 1e-6)

        val rangeSets = sDao.observeWorkingSetsInRange(0L, 10_000L).first()
        assertEquals(3, rangeSets.size) // excludes s3 (unfinished) and warm-up

        // Ordered by active routine position: exB (pos 1) then exA (pos 2)
        val withHistory = sDao.observeExercisesWithHistory().first()
        assertEquals(listOf(exB, exA), withHistory.map { it.id })
    }

    @Test
    fun draftStore_saveLoadAndClearAndWait() = runBlocking {
        val sDao = db.sessionDao()
        val sessionId = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 1000L, endedAt = null))

        DraftStore.save(
            sDao,
            sessionId,
            exerciseId = 10L,
            drafts = listOf(SetDraft(sessionId, 10L, 0, false, "60", "8", 2.0, null)),
        )
        val loaded = DraftStore.load(sDao, sessionId)
        assertEquals(1, loaded.size)
        assertEquals("60", loaded.single().weightText)

        DraftStore.clearAndWait(sDao, sessionId)
        assertTrue(DraftStore.load(sDao, sessionId).isEmpty())

        val session = sDao.getSession(sessionId)
        assertNotNull(session)
        sDao.deleteSession(session!!)
        assertNull(sDao.getSession(sessionId))
    }

    /** งานที่เข้าคิวทีหลังต้องไม่แซงงานก่อนหน้า แม้งานก่อนหน้ากำลังรอฐานข้อมูลอยู่ */
    @Test
    fun draftStore_runsQueuedWorkStrictlyInOrder() = runBlocking {
        val sDao = db.sessionDao()
        val sessionId = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 1000L, endedAt = null))

        repeat(300) { i ->
            DraftStore.save(sDao, sessionId, 10L, listOf(SetDraft(sessionId, 10L, 0, false, "$i", "8", null, null)))
            assertEquals("$i", DraftStore.load(sDao, sessionId).singleOrNull()?.weightText)
        }
        repeat(100) {
            DraftStore.save(sDao, sessionId, 10L, listOf(SetDraft(sessionId, 10L, 0, false, "60", "8", null, null)))
            DraftStore.clearAndWait(sDao, sessionId)
            assertTrue(DraftStore.load(sDao, sessionId).isEmpty())
        }
    }

    @Test
    fun backupManager_exportAndRestoreRoundTrip() = runBlocking {
        val rDao = db.routineDao()
        val eDao = db.exerciseDao()
        val sDao = db.sessionDao()

        val ex1 = eDao.insert(exercise("RDL", MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES))
        val ex2 = eDao.insert(exercise("Curl", MuscleGroup.BICEPS, null))
        val r1 = rDao.insertRoutine(Routine(name = "Full Body", description = "หลัก", isActive = true, createdAt = 123L))
        rDao.insertRoutineExercise(
            RoutineExercise(routineId = r1, exerciseId = ex1, position = 1, targetSets = 2, minReps = 6, maxReps = 8, targetRir = 2.0, restSeconds = 150, incrementKgOverride = 5.0)
        )
        val s1 = sDao.insertSession(WorkoutSession(routineId = r1, startedAt = 1000L, endedAt = 2000L, notes = "ดีมาก"))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = ex1, setOrder = 1, isWarmup = false, weightKg = 80.0, reps = 8, rir = 2.0, note = "ฟอร์มนิ่ง", loggedAt = 1500L))

        val exported = BackupManager.export(db, appVersion = "1.2.0", nowMillis = 9999L)
        val json = BackupCodec.encode(exported)
        val (decoded, err) = BackupCodec.decode(json)
        assertNull(err)
        assertNotNull(decoded)

        // Wipe and restore into clean database
        BackupManager.restore(db, decoded!!)

        val reExported = BackupManager.export(db, appVersion = "1.2.0", nowMillis = 9999L)
        assertEquals(exported, reExported)
        assertEquals(listOf(ex1, ex2), db.backupDao().getAllExercises().map { it.id })
    }

    @Test
    fun cardioDao_insertObserveUpdateAndDelete() = runBlocking {
        val cDao = db.cardioDao()

        val id1 = cDao.insert(
            CardioLog(
                type = CardioType.WALK,
                startedAt = 1_000L,
                durationSeconds = 1_200,
                intensity = CardioIntensity.LIGHT,
                note = "เช้า",
                loggedAt = 2_000L,
            )
        )
        val id2 = cDao.insert(
            CardioLog(
                type = CardioType.RUN,
                startedAt = 5_000L,
                durationSeconds = 1_800,
                intensity = CardioIntensity.HARD,
                distanceKm = 5.0,
                avgHeartRate = 165,
                machineKcal = 420,
                note = "เย็น",
                loggedAt = 6_000L,
            )
        )

        // observeAll เรียง startedAt DESC, getAll เรียง id ASC
        assertEquals(listOf(id2, id1), cDao.observeAll().first().map { it.id })
        assertEquals(listOf(id1, id2), cDao.getAll().map { it.id })

        val updated = cDao.getAll().first { it.id == id1 }.copy(
            durationSeconds = 1_500,
            intensity = CardioIntensity.MODERATE,
            note = "แก้แล้ว",
        )
        cDao.update(updated)
        val reloaded = cDao.getAll().first { it.id == id1 }
        assertEquals(1_500, reloaded.durationSeconds)
        assertEquals(CardioIntensity.MODERATE, reloaded.intensity)
        assertEquals("แก้แล้ว", reloaded.note)

        cDao.deleteById(id2)
        assertEquals(listOf(id1), cDao.observeAll().first().map { it.id })
    }

    @Test
    fun sessionDao_observeSessionSpans() = runBlocking {
        val eDao = db.exerciseDao()
        val sDao = db.sessionDao()
        val exId = eDao.insert(exercise("Squat", MuscleGroup.QUADS))

        // รอบที่จบแล้ว มี 2 เซ็ต -> lastSetAt = MAX(loggedAt)
        val s1 = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 1_000L, endedAt = 5_000L))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = exId, setOrder = 1, weightKg = 80.0, reps = 8, loggedAt = 2_000L))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = exId, setOrder = 2, weightKg = 80.0, reps = 8, loggedAt = 3_500L))

        // รอบที่จบแล้ว ไม่มีเซ็ต -> lastSetAt = null
        val s2 = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 6_000L, endedAt = 7_000L))

        // รอบที่ยังไม่จบ -> ต้องไม่รวมในผลลัพธ์
        val s3 = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 8_000L, endedAt = null))
        sDao.insertSet(SetLog(sessionId = s3, exerciseId = exId, setOrder = 1, weightKg = 90.0, reps = 5, loggedAt = 8_500L))

        val spans = sDao.observeSessionSpans().first()
        assertEquals(
            listOf(
                SessionSpan(sessionId = s1, startedAt = 1_000L, endedAt = 5_000L, lastSetAt = 3_500L),
                SessionSpan(sessionId = s2, startedAt = 6_000L, endedAt = 7_000L, lastSetAt = null),
            ),
            spans,
        )
    }

    @Test
    fun backupManager_restoreWithoutCardioPreservesExistingCardioAndNonNullReplacesWithIds() = runBlocking {
        val eDao = db.exerciseDao()
        val cDao = db.cardioDao()
        eDao.insert(exercise("Bench Press"))

        // ไฟล์สำรองเวอร์ชันเก่า (cardioLogs = null)
        val legacyBackup = BackupManager.export(db, appVersion = "1.14.0", nowMillis = 1_000L)
            .copy(cardioLogs = null)

        val existingId = cDao.insert(
            CardioLog(
                type = CardioType.BIKE,
                startedAt = 10_000L,
                durationSeconds = 1_800,
                intensity = CardioIntensity.MODERATE,
                note = "ของเดิม",
                loggedAt = 11_000L,
            )
        )

        // กู้คืนไฟล์เก่า -> คาร์ดิโอเดิมในเครื่องต้องยังอยู่
        BackupManager.restore(db, legacyBackup)
        val preserved = cDao.getAll()
        assertEquals(1, preserved.size)
        assertEquals(existingId, preserved.single().id)
        assertEquals("ของเดิม", preserved.single().note)

        // กู้คืนไฟล์ใหม่ที่มี cardioLogs -> แทนที่ของเดิมพร้อมเก็บ id เดิมไว้
        val replacement = CardioLog(
            id = 42L,
            type = CardioType.ROWING,
            startedAt = 20_000L,
            durationSeconds = 1_200,
            intensity = CardioIntensity.HARD,
            loggedAt = 21_000L,
        )
        BackupManager.restore(db, legacyBackup.copy(cardioLogs = listOf(replacement)))
        assertEquals(listOf(replacement), cDao.getAll())
    }

    @Test
    fun sessionDao_swapAndRevertTransactionsPreserveRoutineAndSetLogs() = runBlocking {
        val rDao = db.routineDao()
        val eDao = db.exerciseDao()
        val sDao = db.sessionDao()

        val exA = eDao.insert(exercise("Bench Press", MuscleGroup.CHEST))
        val exB = eDao.insert(exercise("Machine Press", MuscleGroup.CHEST))
        val exC = eDao.insert(exercise("Dumbbell Press", MuscleGroup.CHEST))
        val r1 = rDao.insertRoutine(Routine(name = "Push", isActive = true))
        val reAId = rDao.insertRoutineExercise(
            RoutineExercise(
                routineId = r1,
                exerciseId = exA,
                position = 1,
                targetSets = 3,
                minReps = 8,
                maxReps = 10,
                targetRir = 2.0,
                restSeconds = 120,
            )
        )

        val sessionId = sDao.insertSession(WorkoutSession(routineId = r1, startedAt = 1_000L))
        val setA1 = sDao.insertSet(
            SetLog(sessionId = sessionId, exerciseId = exA, setOrder = 1, isWarmup = false, weightKg = 60.0, reps = 8, rir = 2.0)
        )
        sDao.replaceDrafts(
            sessionId,
            exA,
            listOf(
                SetDraft(sessionId, exA, position = 0, isWarmup = false, weightText = "60", repsText = "8", rir = 2.0, loggedSetId = setA1),
                SetDraft(sessionId, exA, position = 1, isWarmup = false, weightText = "60", repsText = "", rir = null, loggedSetId = null),
            ),
        )

        // 1) สลับ A (มีเซ็ตติ๊กแล้ว) -> B: เก็บ A ไว้, draft ของ A เหลือเฉพาะแถวที่ติ๊ก, B replaces A
        val itemB = SessionExercise(
            sessionId = sessionId,
            exerciseId = exB,
            replacesExerciseId = exA,
            targetSets = 2,
            minReps = 8,
            maxReps = 10,
            targetRir = 2.0,
            restSeconds = 120,
            addedAt = 2_000L,
        )
        sDao.swapSessionExercise(
            sessionId = sessionId,
            oldExerciseId = exA,
            deleteOldSessionExercise = false,
            replacementDraftsForOld = listOf(
                SetDraft(sessionId, exA, position = 0, isWarmup = false, weightText = "60", repsText = "8", rir = 2.0, loggedSetId = setA1),
            ),
            newSessionExercise = itemB,
        )
        sDao.replaceDrafts(
            sessionId,
            exB,
            listOf(SetDraft(sessionId, exB, position = 0, isWarmup = false, weightText = "", repsText = "", rir = null, loggedSetId = null)),
        )

        assertEquals(listOf(itemB), sDao.getSessionExercises(sessionId))
        assertEquals(listOf(setA1), sDao.getDrafts(sessionId).filter { it.exerciseId == exA }.map { it.loggedSetId })
        assertEquals(listOf(setA1), sDao.getSetsForSession(sessionId).map { it.id })
        assertEquals(listOf(reAId to exA), rDao.getRoutineExercises(r1).map { it.routineExercise.id to it.exercise.id })

        // 2) สลับ B (ยังไม่มีเซ็ตติ๊ก) -> C: ลบ row + draft ของ B และ C ใช้ replaces เดิมของ B (exA)
        val itemC = itemB.copy(exerciseId = exC, replacesExerciseId = exA)
        sDao.swapSessionExercise(
            sessionId = sessionId,
            oldExerciseId = exB,
            deleteOldSessionExercise = true,
            replacementDraftsForOld = null,
            newSessionExercise = itemC,
        )
        assertEquals(listOf(itemC), sDao.getSessionExercises(sessionId))
        assertTrue(sDao.getDrafts(sessionId).none { it.exerciseId == exB })

        // 3) เปลี่ยนกลับจาก C (ยังไม่มีเซ็ตติ๊ก) -> A: ลบ C + draft ของ C และลบ draft ของ A
        sDao.revertSessionExercise(
            sessionId = sessionId,
            yExerciseId = exC,
            xExerciseId = exA,
            updatedYIfKept = null,
            keptDraftsForY = null,
        )
        assertTrue(sDao.getSessionExercises(sessionId).isEmpty())
        assertTrue(sDao.getDrafts(sessionId).isEmpty())
        assertEquals(listOf(setA1), sDao.getSetsForSession(sessionId).map { it.id })
        assertEquals(listOf(reAId to exA), rDao.getRoutineExercises(r1).map { it.routineExercise.id to it.exercise.id })

        // 4) เปลี่ยนกลับเมื่อ B มีเซ็ตติ๊กแล้ว: B กลายเป็นท่าที่เพิ่ม (replaces=null) พร้อม draft ที่ติ๊ก, draft ของ A ถูกลบ
        sDao.upsertSessionExercise(itemB)
        val setB1 = sDao.insertSet(
            SetLog(sessionId = sessionId, exerciseId = exB, setOrder = 1, isWarmup = false, weightKg = 50.0, reps = 10, rir = 2.0)
        )
        sDao.replaceDrafts(
            sessionId,
            exA,
            listOf(SetDraft(sessionId, exA, position = 0, isWarmup = false, weightText = "60", repsText = "8", rir = 2.0, loggedSetId = setA1)),
        )
        sDao.replaceDrafts(
            sessionId,
            exB,
            listOf(
                SetDraft(sessionId, exB, position = 0, isWarmup = false, weightText = "50", repsText = "10", rir = 2.0, loggedSetId = setB1),
                SetDraft(sessionId, exB, position = 1, isWarmup = false, weightText = "", repsText = "", rir = null, loggedSetId = null),
            ),
        )
        sDao.revertSessionExercise(
            sessionId = sessionId,
            yExerciseId = exB,
            xExerciseId = exA,
            updatedYIfKept = itemB.copy(replacesExerciseId = null, targetSets = 1),
            keptDraftsForY = listOf(
                SetDraft(sessionId, exB, position = 0, isWarmup = false, weightText = "50", repsText = "10", rir = 2.0, loggedSetId = setB1),
            ),
        )
        val afterRevert = sDao.getSessionExercises(sessionId).single()
        assertEquals(exB, afterRevert.exerciseId)
        assertNull(afterRevert.replacesExerciseId)
        assertEquals(1, afterRevert.targetSets)
        assertTrue(sDao.getDrafts(sessionId).none { it.exerciseId == exA })
        assertEquals(listOf(setB1), sDao.getDrafts(sessionId).filter { it.exerciseId == exB }.map { it.loggedSetId })
        assertEquals(listOf(setA1, setB1), sDao.getSetsForSession(sessionId).map { it.id })
        assertEquals(listOf(reAId to exA), rDao.getRoutineExercises(r1).map { it.routineExercise.id to it.exercise.id })
    }

    @Test
    fun sessionDao_sessionExercisesCascadeAndLatestRoutineTemplate() = runBlocking {
        val rDao = db.routineDao()
        val eDao = db.exerciseDao()
        val sDao = db.sessionDao()

        val exId = eDao.insert(exercise("Lat Pulldown", MuscleGroup.BACK))
        val r1 = rDao.insertRoutine(Routine(name = "Routine 1"))
        val r2 = rDao.insertRoutine(Routine(name = "Routine 2"))
        rDao.insertRoutineExercise(
            RoutineExercise(routineId = r1, exerciseId = exId, position = 1, targetSets = 2, minReps = 8, maxReps = 10, targetRir = 2.0, restSeconds = 90)
        )
        val latestReId = rDao.insertRoutineExercise(
            RoutineExercise(routineId = r2, exerciseId = exId, position = 1, targetSets = 4, minReps = 10, maxReps = 12, targetRir = 1.5, restSeconds = 120)
        )
        val latestTemplate = rDao.getLatestTemplateForExercise(exId)
        assertNotNull(latestTemplate)
        assertEquals(latestReId, latestTemplate!!.id)
        assertEquals(4, latestTemplate.targetSets)

        val sessionId = sDao.insertSession(WorkoutSession(routineId = r1, startedAt = 1_000L))
        sDao.upsertSessionExercise(
            SessionExercise(
                sessionId = sessionId,
                exerciseId = exId,
                replacesExerciseId = null,
                targetSets = 4,
                minReps = 10,
                maxReps = 12,
                targetRir = 1.5,
                restSeconds = 120,
                addedAt = 2_000L,
            )
        )
        assertEquals(1, sDao.getSessionExercises(sessionId).size)

        // ลบรอบซ้อม -> session_exercises ถูกลบตาม (CASCADE) โดย routine_exercises ยังอยู่ครบ
        val session = sDao.getSession(sessionId)!!
        sDao.deleteSession(session)
        assertTrue(sDao.getSessionExercises(sessionId).isEmpty())
        assertEquals(1, rDao.getRoutineExercises(r1).size)
        assertEquals(1, rDao.getRoutineExercises(r2).size)
    }

    @Test
    fun sessionDao_updateSessionTimesUpdatesFinishedAndIgnoresUnfinished() = runBlocking {
        val sDao = db.sessionDao()

        val finishedId = sDao.insertSession(
            WorkoutSession(routineId = null, startedAt = 1_000L, endedAt = 5_000L)
        )
        val unfinishedId = sDao.insertSession(
            WorkoutSession(routineId = null, startedAt = 10_000L, endedAt = null)
        )

        sDao.updateSessionTimes(finishedId, startedAt = 2_000L, endedAt = 4_500L)
        sDao.updateSessionTimes(unfinishedId, startedAt = 12_000L, endedAt = 15_000L)

        val updatedFinished = sDao.getSession(finishedId)!!
        assertEquals(2_000L, updatedFinished.startedAt)
        assertEquals(4_500L, updatedFinished.endedAt)

        val untouchedUnfinished = sDao.getSession(unfinishedId)!!
        assertEquals(10_000L, untouchedUnfinished.startedAt)
        assertNull(untouchedUnfinished.endedAt)
    }

    @Test
    fun routineDao_copyRoutineCopiesExercisesAndPreservesSourceAndActive() = runBlocking {
        val rDao = db.routineDao()
        val eDao = db.exerciseDao()

        assertNull(rDao.copyRoutine(999L, "Missing", addToRotation = false))

        val ex1 = eDao.insert(exercise("Squat", MuscleGroup.QUADS))
        val ex2 = eDao.insert(exercise("Bench Press", MuscleGroup.CHEST))

        val sourceId = rDao.insertRoutine(
            Routine(
                name = "Full Body",
                description = "เน้นท่าหลัก",
                isActive = true,
                createdAt = 1_000L,
                rotationOrder = null,
            )
        )
        val re1Id = rDao.insertRoutineExercise(
            RoutineExercise(
                routineId = sourceId,
                exerciseId = ex1,
                position = 1,
                targetSets = 3,
                minReps = 5,
                maxReps = 8,
                targetRir = 1.5,
                restSeconds = 180,
                incrementKgOverride = 5.0,
            )
        )
        val re2Id = rDao.insertRoutineExercise(
            RoutineExercise(
                routineId = sourceId,
                exerciseId = ex2,
                position = 2,
                targetSets = 4,
                minReps = 8,
                maxReps = 12,
                targetRir = 2.0,
                restSeconds = 120,
                incrementKgOverride = null,
            )
        )

        val copyId = rDao.copyRoutine(sourceId, "Full Body (สำเนา)", addToRotation = false)
        assertNotNull(copyId)

        val copied = rDao.getRoutine(copyId!!)!!
        assertEquals("Full Body (สำเนา)", copied.name)
        assertEquals("เน้นท่าหลัก", copied.description)
        assertFalse(copied.isActive)
        assertNull(copied.rotationOrder)

        val sourceAfter = rDao.getRoutine(sourceId)!!
        assertEquals("Full Body", sourceAfter.name)
        assertEquals("เน้นท่าหลัก", sourceAfter.description)
        assertTrue(sourceAfter.isActive)
        assertNull(sourceAfter.rotationOrder)

        val sourceItems = rDao.getRoutineExercises(sourceId).map { it.routineExercise }
        assertEquals(listOf(re1Id, re2Id), sourceItems.map { it.id })

        val copiedItems = rDao.getRoutineExercises(copyId).map { it.routineExercise }
        assertEquals(2, copiedItems.size)
        assertTrue(copiedItems.none { it.id == re1Id || it.id == re2Id })
        assertEquals(listOf(copyId, copyId), copiedItems.map { it.routineId })
        assertEquals(listOf(1, 2), copiedItems.map { it.position })
        assertEquals(listOf(ex1, ex2), copiedItems.map { it.exerciseId })
        assertEquals(listOf(3, 4), copiedItems.map { it.targetSets })
        assertEquals(listOf(5, 8), copiedItems.map { it.minReps })
        assertEquals(listOf(8, 12), copiedItems.map { it.maxReps })
        assertEquals(listOf(1.5, 2.0), copiedItems.map { it.targetRir })
        assertEquals(listOf(180, 120), copiedItems.map { it.restSeconds })
        assertEquals(listOf(5.0, null), copiedItems.map { it.incrementKgOverride })

        assertEquals(sourceId, rDao.observeActiveRoutine().first()?.id)
    }

    @Test
    fun routineDao_copyRoutineRotationEmptyAndNonEmpty() = runBlocking {
        val rDao = db.routineDao()

        val sourceId = rDao.insertRoutine(Routine(name = "Day A", isActive = true))

        val copyBId = rDao.copyRoutine(sourceId, "Day B", addToRotation = true)!!
        assertEquals(listOf(sourceId, copyBId), rDao.getRotationIds())

        val copyCId = rDao.copyRoutine(sourceId, "Day C", addToRotation = true)!!
        assertEquals(listOf(sourceId, copyBId, copyCId), rDao.getRotationIds())
    }

    @Test
    fun sessionDao_workingSetCountsIgnoreWarmups() = runBlocking {
        val sDao = db.sessionDao()
        val exId = db.exerciseDao().insert(exercise("Bench Press"))
        val s1 = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 1_000L, endedAt = 2_000L))
        val s2 = sDao.insertSession(WorkoutSession(routineId = null, startedAt = 3_000L, endedAt = 4_000L))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = exId, setOrder = 1, isWarmup = true, weightKg = 20.0, reps = 10))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = exId, setOrder = 2, weightKg = 60.0, reps = 8))
        sDao.insertSet(SetLog(sessionId = s1, exerciseId = exId, setOrder = 3, weightKg = 60.0, reps = 8))
        sDao.insertSet(SetLog(sessionId = s2, exerciseId = exId, setOrder = 1, isWarmup = true, weightKg = 20.0, reps = 10))

        val counts = sDao.observeWorkingSetCounts().first().associate { it.sessionId to it.workingSets }
        assertEquals(mapOf(s1 to 2), counts)
    }

    @Test
    fun exerciseGoalDao_and_bodyMeasurementDao_basicOperations() = runBlocking {
        val exId = db.exerciseDao().insert(exercise("Bench Press"))
        val goalDao = db.exerciseGoalDao()
        val goal = ExerciseGoal(exerciseId = exId, weightKg = 100.0, reps = 8, createdAt = 1_000L)
        goalDao.upsert(goal)
        assertEquals(goal, goalDao.observe(exId).first())
        assertEquals(listOf(goal), goalDao.getAll())
        goalDao.delete(exId)
        assertNull(goalDao.observe(exId).first())

        val mDao = db.bodyMeasurementDao()
        mDao.upsert(BodyMeasurement(type = MeasurementType.WAIST, epochDay = 20_000L, valueCm = 80.0, loggedAt = 1_000L))
        mDao.upsert(BodyMeasurement(type = MeasurementType.WAIST, epochDay = 20_000L, valueCm = 79.5, loggedAt = 2_000L))
        mDao.upsert(BodyMeasurement(type = MeasurementType.CHEST, epochDay = 19_999L, valueCm = 98.0, loggedAt = 1_500L))
        val all = mDao.observeAll().first()
        assertEquals(2, all.size)
        assertEquals(19_999L, all[0].epochDay)
        assertEquals(79.5, all[1].valueCm, 0.0)
        mDao.deleteByDay(MeasurementType.WAIST, 20_000L)
        assertEquals(1, mDao.getAll().size)
    }

    @Test
    fun restore_oldFileKeepsGoalsByNameAndMeasurements_newFileReplacesThem() = runBlocking {
        val exId = db.exerciseDao().insert(exercise("Bench Press"))
        val goneId = db.exerciseDao().insert(exercise("Gone"))
        db.exerciseGoalDao().upsert(ExerciseGoal(exId, 100.0, 8, 1_000L))
        db.exerciseGoalDao().upsert(ExerciseGoal(goneId, 50.0, 8, 1_000L))
        db.bodyMeasurementDao().upsert(BodyMeasurement(type = MeasurementType.WAIST, epochDay = 20_000L, valueCm = 80.0))
        val full = BackupManager.export(db, "test")
        assertEquals(2, full.exerciseGoals!!.size)
        assertEquals(1, full.bodyMeasurements!!.size)

        // ไฟล์เก่า: id ของท่าเปลี่ยน ชื่อต่างแค่ตัวพิมพ์ และไม่มีท่า Gone
        val old = full.copy(
            exercises = listOf(exercise("bench press").copy(id = 77)),
            exerciseGoals = null,
            bodyMeasurements = null,
        )
        BackupManager.restore(db, old)
        assertEquals(listOf(ExerciseGoal(77, 100.0, 8, 1_000L)), db.exerciseGoalDao().getAll())
        assertEquals(1, db.bodyMeasurementDao().getAll().size)

        BackupManager.restore(db, full.copy(bodyMeasurements = emptyList()))
        assertEquals(full.exerciseGoals, db.exerciseGoalDao().getAll())
        assertEquals(0, db.bodyMeasurementDao().getAll().size)
    }
}
