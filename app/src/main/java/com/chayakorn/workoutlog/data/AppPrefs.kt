package com.chayakorn.workoutlog.data

import android.content.Context
import android.content.SharedPreferences
import com.chayakorn.workoutlog.domain.Sex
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

    /** เริ่มสัปดาห์ deload ตั้งแต่วันที่กำหนด และล้างการซ่อนคำแนะนำ */
    fun startDeload(todayEpochDay: Long) {
        deloadStartEpochDay = todayEpochDay
        deloadSnoozeUntilEpochDay = null
    }

    /** จบสัปดาห์ deload ก่อนกำหนด */
    fun endDeload() {
        deloadStartEpochDay = null
    }

    /** เป้าหมายคาร์ดิโอรายสัปดาห์เป็นนาที (0..1000, ค่าเริ่มต้น: 150, 0 = ปิด) */
    var weeklyCardioGoalMinutes: Int
        get() = prefs.getInt(KEY_WEEKLY_CARDIO_GOAL_MINUTES, DEFAULT_WEEKLY_CARDIO_GOAL_MINUTES)
            .coerceIn(MIN_WEEKLY_CARDIO_GOAL_MINUTES, MAX_WEEKLY_CARDIO_GOAL_MINUTES)
        set(value) = prefs.edit()
            .putInt(
                KEY_WEEKLY_CARDIO_GOAL_MINUTES,
                value.coerceIn(MIN_WEEKLY_CARDIO_GOAL_MINUTES, MAX_WEEKLY_CARDIO_GOAL_MINUTES),
            )
            .apply()

    fun observeWeeklyCardioGoalMinutes(): Flow<Int> =
        observeKey(KEY_WEEKLY_CARDIO_GOAL_MINUTES) { weeklyCardioGoalMinutes }

    /** ส่วนสูงเป็นเซนติเมตร (100..250, null = ยังไม่ระบุ) */
    var heightCm: Int?
        get() = if (prefs.contains(KEY_HEIGHT_CM)) {
            prefs.getInt(KEY_HEIGHT_CM, 0).takeIf { it in MIN_HEIGHT_CM..MAX_HEIGHT_CM }
        } else {
            null
        }
        set(value) {
            val editor = prefs.edit()
            if (value == null) {
                editor.remove(KEY_HEIGHT_CM)
            } else {
                editor.putInt(KEY_HEIGHT_CM, value.coerceIn(MIN_HEIGHT_CM, MAX_HEIGHT_CM))
            }
            editor.apply()
        }

    fun observeHeightCm(): Flow<Int?> = observeKey(KEY_HEIGHT_CM) { heightCm }

    /** ปีเกิด ค.ศ. (1900..2100, null = ยังไม่ระบุ) */
    var birthYear: Int?
        get() = if (prefs.contains(KEY_BIRTH_YEAR)) {
            prefs.getInt(KEY_BIRTH_YEAR, 0).takeIf { it in MIN_BIRTH_YEAR..MAX_BIRTH_YEAR }
        } else {
            null
        }
        set(value) {
            val editor = prefs.edit()
            if (value == null) {
                editor.remove(KEY_BIRTH_YEAR)
            } else {
                editor.putInt(KEY_BIRTH_YEAR, value.coerceIn(MIN_BIRTH_YEAR, MAX_BIRTH_YEAR))
            }
            editor.apply()
        }

    fun observeBirthYear(): Flow<Int?> = observeKey(KEY_BIRTH_YEAR) { birthYear }

    /** เพศสำหรับคำนวณ BMR (null = ยังไม่ระบุ) */
    var sex: Sex?
        get() = prefs.getString(KEY_SEX, null)?.let { runCatching { Sex.valueOf(it) }.getOrNull() }
        set(value) = putOrRemoveString(KEY_SEX, value?.name)

    fun observeSex(): Flow<Sex?> = observeKey(KEY_SEX) { sex }

    /** เวลาเริ่มจับเวลาคาร์ดิโอ (epoch millis, อยู่รอดเมื่อแอปถูกปิด; ไม่ต้องสำรอง) */
    var cardioTimerStartedAt: Long?
        get() = if (prefs.contains(KEY_CARDIO_TIMER_STARTED_AT)) {
            prefs.getLong(KEY_CARDIO_TIMER_STARTED_AT, 0L)
        } else {
            null
        }
        set(value) = putOrRemoveLong(KEY_CARDIO_TIMER_STARTED_AT, value)

    fun observeCardioTimerStartedAt(): Flow<Long?> =
        observeNullableLong(KEY_CARDIO_TIMER_STARTED_AT) { cardioTimerStartedAt }

    /** ประเภทคาร์ดิโอที่กำลังจับเวลาอยู่ */
    var cardioTimerType: CardioType?
        get() = prefs.getString(KEY_CARDIO_TIMER_TYPE, null)?.let { runCatching { CardioType.valueOf(it) }.getOrNull() }
        set(value) = putOrRemoveString(KEY_CARDIO_TIMER_TYPE, value?.name)

    fun observeCardioTimerType(): Flow<CardioType?> = observeKey(KEY_CARDIO_TIMER_TYPE) { cardioTimerType }

    /** เวลาที่สำรองข้อมูลสำเร็จล่าสุด (epoch millis, ไม่ว่าส่งออกเองหรืออัตโนมัติ; ไม่ใส่ในไฟล์สำรอง) */
    var lastBackupAt: Long?
        get() = if (prefs.contains(KEY_LAST_BACKUP_AT)) prefs.getLong(KEY_LAST_BACKUP_AT, 0L) else null
        set(value) = putOrRemoveLong(KEY_LAST_BACKUP_AT, value)

    fun observeLastBackupAt(): Flow<Long?> = observeNullableLong(KEY_LAST_BACKUP_AT) { lastBackupAt }

    /** การสำรองครั้งล่าสุดเป็นการสำรองอัตโนมัติหรือไม่ (ไม่ใส่ในไฟล์สำรอง) */
    var lastBackupWasAuto: Boolean
        get() = prefs.getBoolean(KEY_LAST_BACKUP_WAS_AUTO, false)
        set(value) = prefs.edit().putBoolean(KEY_LAST_BACKUP_WAS_AUTO, value).apply()

    fun observeLastBackupWasAuto(): Flow<Boolean> =
        observeKey(KEY_LAST_BACKUP_WAS_AUTO) { lastBackupWasAuto }

    /** เปิดใช้การสำรองอัตโนมัติหรือไม่ (ค่าเริ่มต้น: ปิด; ไม่ใส่ในไฟล์สำรอง) */
    var autoBackupEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, value).apply()

    fun observeAutoBackupEnabled(): Flow<Boolean> =
        observeKey(KEY_AUTO_BACKUP_ENABLED) { autoBackupEnabled }

    /** URI ของโฟลเดอร์สำรองอัตโนมัติ (ไม่ใส่ในไฟล์สำรอง) */
    var autoBackupFolderUri: String?
        get() = prefs.getString(KEY_AUTO_BACKUP_FOLDER_URI, null)
        set(value) = putOrRemoveString(KEY_AUTO_BACKUP_FOLDER_URI, value)

    fun observeAutoBackupFolderUri(): Flow<String?> =
        observeKey(KEY_AUTO_BACKUP_FOLDER_URI) { autoBackupFolderUri }

    /** เวลาที่สำรองอัตโนมัติสำเร็จล่าสุด (epoch millis; ไม่ใส่ในไฟล์สำรอง) */
    var lastAutoBackupAt: Long?
        get() = if (prefs.contains(KEY_LAST_AUTO_BACKUP_AT)) prefs.getLong(KEY_LAST_AUTO_BACKUP_AT, 0L) else null
        set(value) = putOrRemoveLong(KEY_LAST_AUTO_BACKUP_AT, value)

    fun observeLastAutoBackupAt(): Flow<Long?> =
        observeNullableLong(KEY_LAST_AUTO_BACKUP_AT) { lastAutoBackupAt }

    /** แฮช SHA-256 ของข้อมูลสำรองอัตโนมัติล่าสุด (ไม่ใส่ในไฟล์สำรอง) */
    var lastAutoBackupHash: String?
        get() = prefs.getString(KEY_LAST_AUTO_BACKUP_HASH, null)
        set(value) = putOrRemoveString(KEY_LAST_AUTO_BACKUP_HASH, value)

    fun observeLastAutoBackupHash(): Flow<String?> =
        observeKey(KEY_LAST_AUTO_BACKUP_HASH) { lastAutoBackupHash }

    /** การสำรองอัตโนมัติครั้งล่าสุดล้มเหลวหรือไม่ (ไม่ใส่ในไฟล์สำรอง) */
    var autoBackupFailed: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BACKUP_FAILED, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_BACKUP_FAILED, value).apply()

    fun observeAutoBackupFailed(): Flow<Boolean> =
        observeKey(KEY_AUTO_BACKUP_FAILED) { autoBackupFailed }

    /** ซ่อนการ์ดเตือนสำรองข้อมูลบนหน้า Home จนถึงวันที่ (epochDay; ไม่ใส่ในไฟล์สำรอง) */
    var backupSnoozeUntilEpochDay: Long?
        get() = if (prefs.contains(KEY_BACKUP_SNOOZE_UNTIL_EPOCH_DAY)) {
            prefs.getLong(KEY_BACKUP_SNOOZE_UNTIL_EPOCH_DAY, 0L)
        } else {
            null
        }
        set(value) = putOrRemoveLong(KEY_BACKUP_SNOOZE_UNTIL_EPOCH_DAY, value)

    fun observeBackupSnoozeUntilEpochDay(): Flow<Long?> =
        observeNullableLong(KEY_BACKUP_SNOOZE_UNTIL_EPOCH_DAY) { backupSnoozeUntilEpochDay }

    /** เดือนที่ผู้ใช้เปิดดูหรือปิดการ์ดสรุปรายเดือนแล้ว (รูปแบบ "yyyy-MM"; ไม่ใส่ในไฟล์สำรอง) */
    var monthlySummarySeenMonth: String?
        get() = prefs.getString(KEY_MONTHLY_SUMMARY_SEEN_MONTH, null)
        set(value) = putOrRemoveString(KEY_MONTHLY_SUMMARY_SEEN_MONTH, value)

    fun observeMonthlySummarySeenMonth(): Flow<String?> =
        observeKey(KEY_MONTHLY_SUMMARY_SEEN_MONTH) { monthlySummarySeenMonth }

    private fun putOrRemoveLong(key: String, value: Long?) {
        val editor = prefs.edit()
        if (value == null) editor.remove(key) else editor.putLong(key, value)
        editor.apply()
    }

    private fun putOrRemoveString(key: String, value: String?) {
        val editor = prefs.edit()
        if (value == null) editor.remove(key) else editor.putString(key, value)
        editor.apply()
    }

    private fun observeNullableLong(targetKey: String, read: () -> Long?): Flow<Long?> =
        observeKey(targetKey, read)

    private fun <T> observeKey(targetKey: String, read: () -> T): Flow<T> = callbackFlow {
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
        const val DEFAULT_WEEKLY_CARDIO_GOAL_MINUTES = 150
        const val MIN_WEEKLY_CARDIO_GOAL_MINUTES = 0
        const val MAX_WEEKLY_CARDIO_GOAL_MINUTES = 1000
        const val MIN_HEIGHT_CM = 100
        const val MAX_HEIGHT_CM = 250
        const val MIN_BIRTH_YEAR = 1900
        const val MAX_BIRTH_YEAR = 2100
        private const val KEY_WEEKLY_GOAL = "weeklyGoal"
        private const val KEY_FOCUS_WORKOUT_MODE = "focusWorkoutMode"
        private const val KEY_GOAL_WEIGHT_KG = "goalWeightKg"
        private const val KEY_DELOAD_START_EPOCH_DAY = "deloadStartEpochDay"
        private const val KEY_DELOAD_SNOOZE_UNTIL_EPOCH_DAY = "deloadSnoozeUntilEpochDay"
        private const val KEY_WEEKLY_CARDIO_GOAL_MINUTES = "weeklyCardioGoalMinutes"
        private const val KEY_HEIGHT_CM = "heightCm"
        private const val KEY_BIRTH_YEAR = "birthYear"
        private const val KEY_SEX = "sex"
        private const val KEY_CARDIO_TIMER_STARTED_AT = "cardioTimerStartedAt"
        private const val KEY_CARDIO_TIMER_TYPE = "cardioTimerType"
        private const val KEY_LAST_BACKUP_AT = "lastBackupAt"
        private const val KEY_LAST_BACKUP_WAS_AUTO = "lastBackupWasAuto"
        private const val KEY_AUTO_BACKUP_ENABLED = "autoBackupEnabled"
        private const val KEY_AUTO_BACKUP_FOLDER_URI = "autoBackupFolderUri"
        private const val KEY_LAST_AUTO_BACKUP_AT = "lastAutoBackupAt"
        private const val KEY_LAST_AUTO_BACKUP_HASH = "lastAutoBackupHash"
        private const val KEY_AUTO_BACKUP_FAILED = "autoBackupFailed"
        private const val KEY_BACKUP_SNOOZE_UNTIL_EPOCH_DAY = "backupSnoozeUntilEpochDay"
        private const val KEY_MONTHLY_SUMMARY_SEEN_MONTH = "monthlySummarySeenMonth"
    }
}
