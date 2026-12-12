package com.chayakorn.workoutlog.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** การตั้งค่าเล็กๆ ของผู้ใช้ */
class AppPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** กันหน้าจอดับระหว่างซ้อม (ค่าเริ่มต้น: เปิด) */
    var keepScreenOn: Boolean
        get() = prefs.getBoolean("keepScreenOn", true)
        set(value) = prefs.edit().putBoolean("keepScreenOn", value).apply()

    /** โหมดโฟกัสทีละท่าในหน้า Active Workout (ค่าเริ่มต้น: ปิด = แบบรายการ) */
    var focusWorkoutMode: Boolean
        get() = prefs.getBoolean(KEY_FOCUS_WORKOUT_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_FOCUS_WORKOUT_MODE, value).apply()

    /** เป้าหมายจำนวนครั้งที่ซ้อมต่อสัปดาห์ (1..7, ค่าเริ่มต้น: 3) */
    var weeklyGoal: Int
        get() = prefs.getInt(KEY_WEEKLY_GOAL, DEFAULT_WEEKLY_GOAL).coerceIn(MIN_WEEKLY_GOAL, MAX_WEEKLY_GOAL)
        set(value) = prefs.edit().putInt(KEY_WEEKLY_GOAL, value.coerceIn(MIN_WEEKLY_GOAL, MAX_WEEKLY_GOAL)).apply()

    /** สังเกตการเปลี่ยนแปลงเป้าหมายรายสัปดาห์ */
    fun observeWeeklyGoal(): Flow<Int> = callbackFlow {
        trySend(weeklyGoal)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_WEEKLY_GOAL || key == null) {
                trySend(weeklyGoal)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    /** น้ำหนักตัวเป้าหมาย (20.0..400.0 kg, null = ยังไม่ได้ตั้งเป้า) */
    var goalWeightKg: Double?
        get() = prefs.getString(KEY_GOAL_WEIGHT_KG, null)
            ?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it in MIN_GOAL_WEIGHT_KG..MAX_GOAL_WEIGHT_KG }
        set(value) {
            val editor = prefs.edit()
            if (value == null || !value.isFinite()) {
                editor.remove(KEY_GOAL_WEIGHT_KG)
            } else {
                editor.putString(
                    KEY_GOAL_WEIGHT_KG,
                    value.coerceIn(MIN_GOAL_WEIGHT_KG, MAX_GOAL_WEIGHT_KG).toString(),
                )
            }
            editor.apply()
        }

    /** สังเกตการเปลี่ยนแปลงน้ำหนักตัวเป้าหมาย */
    fun observeGoalWeightKg(): Flow<Double?> = callbackFlow {
        trySend(goalWeightKg)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_GOAL_WEIGHT_KG || key == null) {
                trySend(goalWeightKg)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    /** วันที่เริ่มสัปดาห์ deload (epochDay, null = ไม่ได้อยู่ในช่วง deload) */
    var deloadStartEpochDay: Long?
        get() = if (prefs.contains(KEY_DELOAD_START_EPOCH_DAY)) prefs.getLong(KEY_DELOAD_START_EPOCH_DAY, 0L) else null
        set(value) = putOrRemoveLong(KEY_DELOAD_START_EPOCH_DAY, value)

    fun observeDeloadStartEpochDay(): Flow<Long?> = observeNullableLong(KEY_DELOAD_START_EPOCH_DAY) { deloadStartEpochDay }

    /** ซ่อนคำแนะนำ deload จนถึงวันที่ (epochDay) */
    var deloadSnoozeUntilEpochDay: Long?
        get() = if (prefs.contains(KEY_DELOAD_SNOOZE_UNTIL_EPOCH_DAY)) {
            prefs.getLong(KEY_DELOAD_SNOOZE_UNTIL_EPOCH_DAY, 0L)
        } else {
            null
        }
        set(value) = putOrRemoveLong(KEY_DELOAD_SNOOZE_UNTIL_EPOCH_DAY, value)

    fun observeDeloadSnoozeUntilEpochDay(): Flow<Long?> =
        observeNullableLong(KEY_DELOAD_SNOOZE_UNTIL_EPOCH_DAY) { deloadSnoozeUntilEpochDay }

    private fun putOrRemoveLong(key: String, value: Long?) {
        val editor = prefs.edit()
        if (value == null) editor.remove(key) else editor.putLong(key, value)
        editor.apply()
    }

    private fun observeNullableLong(targetKey: String, read: () -> Long?): Flow<Long?> = callbackFlow {
        trySend(read())
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == targetKey || key == null) {
                trySend(read())
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    companion object {
        const val DEFAULT_WEEKLY_GOAL = 3
        const val MIN_WEEKLY_GOAL = 1
        const val MAX_WEEKLY_GOAL = 7
        const val MIN_GOAL_WEIGHT_KG = 20.0
        const val MAX_GOAL_WEIGHT_KG = 400.0
        private const val KEY_WEEKLY_GOAL = "weeklyGoal"
        private const val KEY_FOCUS_WORKOUT_MODE = "focusWorkoutMode"
        private const val KEY_GOAL_WEIGHT_KG = "goalWeightKg"
        private const val KEY_DELOAD_START_EPOCH_DAY = "deloadStartEpochDay"
        private const val KEY_DELOAD_SNOOZE_UNTIL_EPOCH_DAY = "deloadSnoozeUntilEpochDay"
    }
}
