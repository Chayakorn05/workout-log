package com.chayakorn.workoutlog.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.chayakorn.workoutlog.MainActivity
import com.chayakorn.workoutlog.R
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.WorkoutStarter
import com.chayakorn.workoutlog.domain.Weeks
import com.chayakorn.workoutlog.domain.WidgetContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

/** อ่านข้อมูลล่าสุดแล้ววาด widget ใหม่ */
object WidgetUpdater {
    const val ACTION_WEEK_CHANGED = "com.chayakorn.workoutlog.widget.WEEK_CHANGED"

    /** ความสูง (dp) ที่พอสำหรับแบบเต็ม ต่ำกว่านี้ใช้แบบแถวเดียว */
    private const val FULL_MIN_HEIGHT_DP = 150f
    /** ความกว้าง (dp) ที่แบบแถวเดียวพอใส่ข้อความในปุ่ม แคบกว่านี้ปุ่มเหลือแค่ไอคอน */
    private const val BUTTON_TEXT_MIN_WIDTH_DP = 230f

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val observing = AtomicBoolean(false)
    /** อ่านและวาดทีละครั้ง เพื่อให้ครั้งที่วาดหลังสุดเป็นข้อมูลใหม่สุดเสมอ */
    private val refreshMutex = Mutex()

    private fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, WorkoutWidget::class.java))
            ?: IntArray(0)

    /** วาดใหม่ทุกครั้งที่ตาราง รอบซ้อม หรือเป้าต่อสัปดาห์เปลี่ยน ขณะที่แอปทำงานอยู่ · ไม่ทำอะไรถ้าไม่มี widget วางไว้ */
    fun startObserving(context: Context) {
        val app = context.applicationContext
        if (widgetIds(app).isEmpty() || !observing.compareAndSet(false, true)) return
        val db = AppDatabase.get(app)
        scope.launch {
            // ใช้เป็นแค่สัญญาณว่าข้อมูลเปลี่ยน: Room ส่งค่าใหม่ทุกครั้งที่ตาราง routines / workout_sessions ถูกแก้
            merge(
                db.routineDao().observeRoutines().map { },
                db.sessionDao().observeUnfinishedSession().map { },
                AppPrefs(app).observeWeeklyGoal().map { },
            ).conflate().collect { refresh(app) }
        }
    }

    suspend fun refresh(context: Context) = refreshMutex.withLock {
        val app = context.applicationContext
        val ids = widgetIds(app)
        if (ids.isEmpty()) return@withLock
        val content = load(app)
        val manager = AppWidgetManager.getInstance(app)
        ids.forEach { id -> manager.updateAppWidget(id, responsiveViews(app, manager, id, content)) }
        scheduleWeekAlarm(app)
    }

    private suspend fun load(context: Context): WidgetContent {
        val db = AppDatabase.get(context)
        val week = Weeks.weekOf(System.currentTimeMillis())
        val unfinished = db.sessionDao().getUnfinishedSession()
        return WidgetContent.build(
            scheduled = WorkoutStarter.scheduledRoutine(context),
            rotation = db.routineDao().observeRotation().first(),
            unfinished = unfinished,
            unfinishedRoutineName = unfinished?.routineId?.let { db.routineDao().getRoutine(it)?.name },
            sessionsThisWeek = db.sessionDao().observeFinishedSessionCount(week.startMillis, week.endMillis).first(),
            weeklyGoal = AppPrefs(context).weeklyGoal,
        )
    }

    /** Android 12+ ส่งทุกขนาดให้ launcher เลือกเอง · รุ่นก่อนหน้าเลือกจากขนาดที่ launcher แจ้ง */
    private fun responsiveViews(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        content: WidgetContent,
    ): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return RemoteViews(
                mapOf(
                    SizeF(100f, 40f) to views(context, content, full = false, showButtonText = false),
                    SizeF(BUTTON_TEXT_MIN_WIDTH_DP, 40f) to views(context, content, full = false),
                    SizeF(100f, FULL_MIN_HEIGHT_DP) to views(context, content, full = true),
                    // launcher เลือกขนาดที่ใกล้เคียงที่สุด จึงต้องมีแบบเต็มที่กว้างด้วย ไม่งั้น 4×2 จะได้แบบแถวเดียว
                    SizeF(BUTTON_TEXT_MIN_WIDTH_DP, FULL_MIN_HEIGHT_DP) to views(context, content, full = true),
                )
            )
        }
        val options = manager.getAppWidgetOptions(id)
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val width = options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
        )
        val height = options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
        )
        val full = height >= FULL_MIN_HEIGHT_DP
        return views(context, content, full, showButtonText = full || width >= BUTTON_TEXT_MIN_WIDTH_DP)
    }

    private fun views(context: Context, content: WidgetContent, full: Boolean, showButtonText: Boolean = true) =
        RemoteViews(context.packageName, if (full) R.layout.widget_full else R.layout.widget_compact).apply {
            setTextViewText(R.id.widget_header, content.header)
            setTextViewText(R.id.widget_title, content.title)
            setTextViewText(R.id.widget_progress_text, content.progressText)
            setProgressBar(R.id.widget_progress, content.goal, content.progress, false)
            setTextViewText(R.id.widget_button_text, content.buttonText)
            setViewVisibility(R.id.widget_button_text, if (showButtonText) View.VISIBLE else View.GONE)
            setContentDescription(R.id.widget_button, content.buttonText)
            setOnClickPendingIntent(android.R.id.background, openAppIntent(context))
            setOnClickPendingIntent(
                R.id.widget_button,
                if (content.canStart) startWorkoutIntent(context) else openAppIntent(context),
            )
        }

    /** เหมือนแตะไอคอนแอป: กลับไปหน้าที่เปิดค้างไว้ */
    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClass(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun startWorkoutIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(MainActivity.ACTION_START_WORKOUT)
            .setClass(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun weekAlarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, WorkoutWidget::class.java).setAction(ACTION_WEEK_CHANGED),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** วาดใหม่ตอนขึ้นสัปดาห์ใหม่ (จันทร์ 00:00) · RTC ไม่ปลุกเครื่อง จะทำงานเมื่อเครื่องตื่นครั้งถัดไป */
    private fun scheduleWeekAlarm(context: Context) {
        val nextWeek = Weeks.weekOf(System.currentTimeMillis()).endMillis
        context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, nextWeek, weekAlarmIntent(context))
    }

    fun cancelWeekAlarm(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(weekAlarmIntent(context))
    }
}
