package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog

/** ตัวช่วยสร้างเซ็ตสำหรับเทสต์ */
fun working(weight: Double, reps: Int, rir: Double? = 1.0, order: Int = 1) =
    SetLog(sessionId = 1, exerciseId = 1, setOrder = order, isWarmup = false, weightKg = weight, reps = reps, rir = rir)

fun warmup(weight: Double, reps: Int) =
    SetLog(sessionId = 1, exerciseId = 1, setOrder = 1, isWarmup = true, weightKg = weight, reps = reps, rir = null)
