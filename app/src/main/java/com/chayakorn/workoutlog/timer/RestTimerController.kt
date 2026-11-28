package com.chayakorn.workoutlog.timer

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.chayakorn.workoutlog.MainActivity
import com.chayakorn.workoutlog.R
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.RestTimerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ตัวจับเวลาพัก (requirement ข้อ 3.2 Floating Rest Timer)
 *
 * ทำงานได้แม้ล็อกจอหรือสลับแอป โดย:
 *  1. เก็บ "เวลาที่จะครบ" ไว้ใน SharedPreferences (แอปถูกปิดแล้วเปิดใหม่ก็ยังนับต่อถูก)
 *  2. ตั้ง AlarmManager แบบ exact + allowWhileIdle ให้ปลุกเครื่องตอนครบเวลา -> RestTimerReceiver
 *  3. ระหว่างพัก แสดงการแจ้งเตือนแบบนับถอยหลัง (chronometer) ที่ระบบนับเอง ไม่ต้องให้แอปทำงานค้าง
 *  4. ครบเวลา -> แจ้งเตือนความสำคัญสูงพร้อมเสียงและสั่น
 */
object RestTimerController {

    private const val PREFS = "rest_timer"
    private const val KEY_END = "endAt"
    private const val KEY_TOTAL = "total"
    private const val KEY_LABEL = "label"

    const val CHANNEL_RUNNING = "rest_timer_running"
    const val CHANNEL_DONE = "rest_timer_done"
    private const val NOTIFICATION_ID = 1001
    private const val ALARM_REQUEST_CODE = 2001

    private lateinit var appContext: Context
    private val _state = MutableStateFlow<RestTimerState?>(null)
    val state: StateFlow<RestTimerState?> = _state.asStateFlow()

    /** ครบเวลาไปนานเกินนี้แล้ว (เช่น เปิดแอปใหม่ทีหลัง) ถือว่าหมดอายุ ไม่ต้องแจ้งเตือนย้อนหลัง */
    private const val STALE_AFTER_MILLIS = 60_000L

    /** เผื่อ alarm มาก่อนเวลาเล็กน้อย */
    private const val ALARM_TOLERANCE_MILLIS = 1_000L

    /** เรียกตอนแอปเริ่ม (WorkoutApplication) และตอน alarm ดังขณะแอปถูกปิด  เรียกซ้ำได้ */
    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        createChannels()
        val prefs = prefs()
        val endAt = prefs.getLong(KEY_END, 0)
        if (endAt == 0L) return
        if (System.currentTimeMillis() - endAt > STALE_AFTER_MILLIS) {
            skip()
        } else {
            _state.value = RestTimerState(endAt, prefs.getInt(KEY_TOTAL, 1), prefs.getString(KEY_LABEL, "") ?: "")
        }
    }

    fun start(seconds: Int, label: String) = apply(RestTimerState.start(seconds, label, System.currentTimeMillis()))

    /** ปุ่ม -15 / +15 วินาที */
    fun adjust(seconds: Int) {
        val current = _state.value ?: return
        val adjusted = current.adjustedBy(seconds, System.currentTimeMillis())
        if (adjusted == null) skip() else apply(adjusted)
    }

    /** ปุ่ม Skip หรือจบการซ้อม: ยกเลิกโดยไม่แจ้งเตือน */
    fun skip() {
        cancelAlarm()
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
        clear()
    }

    /**
     * ครบเวลา: เรียกได้ทั้งจาก alarm และจากหน้าจอ (ถ้าเปิดแอปอยู่)
     * เรียกซ้ำได้ ทำงานแค่ครั้งแรก
     */
    @Synchronized
    fun complete() {
        val current = _state.value ?: return
        if (!current.isFinished(System.currentTimeMillis() + ALARM_TOLERANCE_MILLIS)) return
        cancelAlarm()
        clear()
        notify(buildDoneNotification(current.label))
    }

    // ---------------------------------------------------------------------

    private fun apply(newState: RestTimerState) {
        _state.value = newState
        prefs().edit()
            .putLong(KEY_END, newState.endAtMillis)
            .putInt(KEY_TOTAL, newState.totalSeconds)
            .putString(KEY_LABEL, newState.label)
            .apply()
        scheduleAlarm(newState.endAtMillis)
        notify(buildRunningNotification(newState))
    }

    private fun clear() {
        _state.value = null
        prefs().edit().clear().apply()
    }

    private fun prefs() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        appContext, ALARM_REQUEST_CODE,
        Intent(appContext, RestTimerReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun scheduleAlarm(endAt: Long) {
        val alarmManager = appContext.getSystemService(AlarmManager::class.java)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, alarmIntent())
        } else {
            // ไม่ได้สิทธิ์ exact alarm: ยังปลุกได้แต่อาจช้ากว่ากำหนดเล็กน้อย
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, alarmIntent())
        }
    }

    private fun cancelAlarm() {
        appContext.getSystemService(AlarmManager::class.java).cancel(alarmIntent())
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        appContext, 0,
        Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun buildRunningNotification(state: RestTimerState) =
        NotificationCompat.Builder(appContext, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("พัก ${Format.countdown(state.totalSeconds * 1000L)}")
            .setContentText(state.label)
            .setWhen(state.endAtMillis)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(openAppIntent())
            .build()

    private fun buildDoneNotification(label: String) =
        NotificationCompat.Builder(appContext, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("ครบเวลาพักแล้ว 💪")
            .setContentText(if (label.isBlank()) "ไปเซ็ตถัดไปได้เลย" else "ไปเซ็ตถัดไป: $label")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(VIBRATION)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .setContentIntent(openAppIntent())
            .build()

    @SuppressLint("MissingPermission") // ตรวจสิทธิ์ใน canNotify() แล้ว
    private fun notify(notification: android.app.Notification) {
        if (canNotify()) NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private val VIBRATION = longArrayOf(0, 400, 200, 400)

    private fun createChannels() {
        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_RUNNING, "กำลังพัก", NotificationManager.IMPORTANCE_LOW).apply {
                description = "แสดงเวลาพักที่เหลือระหว่างซ้อม"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "ครบเวลาพัก", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "แจ้งเตือนพร้อมเสียงและสั่นเมื่อครบเวลาพัก"
                enableVibration(true)
                vibrationPattern = VIBRATION
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
        )
    }
}

/** รับ alarm ตอนครบเวลาพัก (ทำงานแม้แอปไม่ได้เปิดอยู่) */
class RestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // แอปอาจถูกปิดไปแล้ว -> init ใหม่เพื่ออ่านสถานะจาก SharedPreferences
        RestTimerController.init(context)
        RestTimerController.complete()
    }
}
