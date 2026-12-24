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
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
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

    // ช่องเดิมเป็นระดับ LOW ซึ่ง Android ซ่อนจากหน้าล็อก และเพิ่มระดับช่องที่สร้างแล้วไม่ได้ จึงต้องใช้ id ใหม่
    const val CHANNEL_RUNNING = "rest_timer_running_v2"
    private const val CHANNEL_RUNNING_OLD = "rest_timer_running"
    const val CHANNEL_DONE = "rest_timer_done"
    internal const val ACTION_MINUS = "com.chayakorn.workoutlog.timer.REST_MINUS"
    internal const val ACTION_PLUS = "com.chayakorn.workoutlog.timer.REST_PLUS"
    internal const val ACTION_SKIP = "com.chayakorn.workoutlog.timer.REST_SKIP"
    private const val NOTIFICATION_ID = 1001
    private const val ALARM_REQUEST_CODE = 2001
    private const val MINUS_REQUEST_CODE = 2002
    private const val PLUS_REQUEST_CODE = 2003
    private const val SKIP_REQUEST_CODE = 2004

    private lateinit var appContext: Context
    private val _state = MutableStateFlow<RestTimerState?>(null)
    val state: StateFlow<RestTimerState?> = _state.asStateFlow()

    /** เผื่อ alarm มาก่อนเวลาเล็กน้อย */
    private const val ALARM_TOLERANCE_MILLIS = 1_000L

    /** เรียกตอนแอปเริ่ม (WorkoutApplication) และตอน alarm ดังขณะแอปถูกปิด  เรียกซ้ำได้ */
    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        createChannels()
        // หมดอายุแล้วยังไม่ล้างตรงนี้: แอปอาจถูกเปิดขึ้นมาเพราะ alarm ที่มาช้า ซึ่งต้องแจ้งเตือนก่อน (onAlarm)
        savedState()?.let { if (!it.isStale(System.currentTimeMillis())) _state.value = it }
    }

    /** ผู้ใช้เปิดแอปเอง: เวลาพักที่หมดไปนานแล้วไม่ต้องแจ้งเตือนอีก */
    fun discardStale() {
        if (_state.value == null && savedState() != null) skip()
    }

    /** alarm ดัง: ถ้าแอปถูกปิดไปและ alarm มาช้า สถานะจะอยู่แค่ใน SharedPreferences */
    @Synchronized
    fun onAlarm() {
        if (_state.value != null) {
            complete()
            return
        }
        val saved = savedState() ?: return
        skip()
        if (saved.isWorthAlerting(System.currentTimeMillis())) alertDone(saved.label)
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
        alertDone(current.label)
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

    private fun savedState(): RestTimerState? {
        val prefs = prefs()
        val endAt = prefs.getLong(KEY_END, 0)
        if (endAt == 0L) return null
        return RestTimerState(endAt, prefs.getInt(KEY_TOTAL, 1), prefs.getString(KEY_LABEL, "") ?: "")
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

    private fun actionIntent(requestCode: Int, action: String): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        requestCode,
        Intent(appContext, RestTimerReceiver::class.java).setAction(action),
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
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent())
            .addAction(0, "−${RestTimerState.ADJUST_STEP_SECONDS} วิ", actionIntent(MINUS_REQUEST_CODE, ACTION_MINUS))
            .addAction(0, "+${RestTimerState.ADJUST_STEP_SECONDS} วิ", actionIntent(PLUS_REQUEST_CODE, ACTION_PLUS))
            .addAction(0, "ข้าม", actionIntent(SKIP_REQUEST_CODE, ACTION_SKIP))
            .build()

    private fun buildDoneNotification(label: String) =
        NotificationCompat.Builder(appContext, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("ครบเวลาพักแล้ว 💪")
            .setContentText(if (label.isBlank()) "ไปเซ็ตถัดไปได้เลย" else "ไปเซ็ตถัดไป: $label")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(VIBRATION)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .setContentIntent(openAppIntent())
            .build()

    /** บอกว่าครบเวลาพัก: ใช้การแจ้งเตือนถ้าทำได้ ไม่อย่างนั้นสั่นและเล่นเสียงเอง */
    private fun alertDone(label: String) {
        if (canNotify()) notify(buildDoneNotification(label)) else alertWithoutNotification()
    }

    private fun alertWithoutNotification() {
        @Suppress("DEPRECATION") // แบบ VibrationAttributes มีตั้งแต่ Android 13
        appContext.getSystemService(Vibrator::class.java)
            ?.vibrate(VibrationEffect.createWaveform(VIBRATION, -1), ALERT_AUDIO)
        // เก็บตัวแปรไว้ ไม่ให้เสียงถูกตัดกลางคันเพราะ object ถูกเก็บกวาด
        ringtone = RingtoneManager.getRingtone(appContext, ALERT_SOUND)?.apply {
            audioAttributes = ALERT_AUDIO
            play()
        }
    }

    private var ringtone: Ringtone? = null

    @SuppressLint("MissingPermission") // ตรวจสิทธิ์ใน canNotify() แล้ว
    private fun notify(notification: android.app.Notification) {
        if (canNotify()) NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
    }

    private fun canNotify(): Boolean =
        NotificationManagerCompat.from(appContext).areNotificationsEnabled() && (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            )

    private val VIBRATION = longArrayOf(0, 400, 200, 400)
    private val ALERT_SOUND get() = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    private val ALERT_AUDIO: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun createChannels() {
        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(CHANNEL_RUNNING_OLD)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_RUNNING, "กำลังพัก", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "แสดงเวลาพักที่เหลือและปุ่มควบคุม เห็นได้จากหน้าล็อก (ไม่มีเสียง)"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "ครบเวลาพัก", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "แจ้งเตือนพร้อมเสียงและสั่นเมื่อครบเวลาพัก"
                enableVibration(true)
                vibrationPattern = VIBRATION
                setSound(ALERT_SOUND, ALERT_AUDIO)
            }
        )
    }
}

/** รับ alarm ตอนครบเวลาพัก (ทำงานแม้แอปไม่ได้เปิดอยู่) */
class RestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // แอปอาจถูกปิดไปแล้ว -> init ใหม่เพื่ออ่านสถานะจาก SharedPreferences
        RestTimerController.init(context)
        when (intent.action) {
            RestTimerController.ACTION_MINUS -> RestTimerController.adjust(-RestTimerState.ADJUST_STEP_SECONDS)
            RestTimerController.ACTION_PLUS -> RestTimerController.adjust(RestTimerState.ADJUST_STEP_SECONDS)
            RestTimerController.ACTION_SKIP -> RestTimerController.skip()
            else -> RestTimerController.onAlarm()
        }
    }
}
