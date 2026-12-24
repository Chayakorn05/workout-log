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
import com.chayakorn.workoutlog.domain.Calendar
import com.chayakorn.workoutlog.domain.HomeStats
import com.chayakorn.workoutlog.domain.WeekDayStatus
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
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

/** อ่านข้อมูลล่าสุดแล้ววาด widget ใหม่ */
object WidgetUpdater {
    const val ACTION_DAY_CHANGED = "com.chayakorn.workoutlog.widget.DAY_CHANGED"

    /** ความกว้าง (dp) ตั้งแต่นี้ไปใส่แถบวัน จ–อา หรือหัวข้อแบบยาวได้ */
    private const val WIDE_DP = 230f
    /** ความสูง (dp) ที่พอสำหรับแบบแถบวัน ต่ำกว่านี้ใช้แบบแถวเดียว */
    private const val WEEK_MIN_HEIGHT_DP = 150f
    /** ความสูง (dp) ที่พอสำหรับแบบแคบแต่สูง (ชื่อตารางอาจยาว 2 บรรทัด) */
    private const val TALL_MIN_HEIGHT_DP = 180f

    /** รูปแบบของ widget ตามพื้นที่ */
    private enum class Style(val layout: Int) {
        /** กว้างและสูง (4×2): แถบวัน จ–อา */
        WEEK(R.layout.widget_week),
        /** แคบแต่สูง (2×2): แถบความคืบหน้า + ปุ่มเต็มความกว้าง */
        TALL(R.layout.widget_tall),
        /** แถวเดียว (4×1) */
        COMPACT(R.layout.widget_compact),
        /** แถวเดียวและแคบ (2×1) */
        NARROW(R.layout.widget_compact),
    }

    private val dayIcons = listOf(
        R.id.widget_day_1, R.id.widget_day_2, R.id.widget_day_3, R.id.widget_day_4,
        R.id.widget_day_5, R.id.widget_day_6, R.id.widget_day_7,
    )
    private val dayLabels = listOf(
        R.id.widget_day_label_1, R.id.widget_day_label_2, R.id.widget_day_label_3, R.id.widget_day_label_4,
        R.id.widget_day_label_5, R.id.widget_day_label_6, R.id.widget_day_label_7,
    )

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
                db.routineDao().observeRoutineExerciseChanges().map { },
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
        scheduleDayAlarm(app)
    }

    private suspend fun load(context: Context): WidgetContent {
        val db = AppDatabase.get(context)
        val now = System.currentTimeMillis()
        val week = Weeks.weekOf(now)
        val finished = db.sessionDao().observeFinishedSessions().first()
        val workingSetsBySession = db.sessionDao().observeWorkingSetCounts().first()
            .associate { it.sessionId to it.workingSets }
        val scheduled = WorkoutStarter.scheduledRoutine(context)
        val unfinished = db.sessionDao().getUnfinishedSession()
        // ตารางที่แสดงบน widget: ของรอบที่ค้างอยู่ก่อน ถ้าไม่มีจึงเป็นตารางถัดไป
        val shownRoutineId = if (unfinished != null) unfinished.routineId else scheduled?.id
        val exercises = shownRoutineId?.let { db.routineDao().getRoutineExercises(it) }.orEmpty()
            .map { it.routineExercise }
        return WidgetContent.build(
            scheduled = scheduled,
            rotation = db.routineDao().observeRotation().first(),
            unfinished = unfinished,
            unfinishedRoutineName = unfinished?.routineId?.let { db.routineDao().getRoutine(it)?.name },
            exerciseCount = exercises.size,
            estimatedMinutes = shownRoutineId
                ?.let { HomeStats.estimateDurationMinutes(it, finished, exercises, workingSetsBySession) } ?: 0,
            days = Calendar.weekStrip(finished.map { it.startedAt }, now),
            sessionsThisWeek = finished.count { it.startedAt >= week.startMillis && it.startedAt < week.endMillis },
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
                    SizeF(100f, 40f) to views(context, content, Style.NARROW),
                    SizeF(WIDE_DP, 40f) to views(context, content, Style.COMPACT),
                    SizeF(100f, TALL_MIN_HEIGHT_DP) to views(context, content, Style.TALL),
                    SizeF(WIDE_DP, WEEK_MIN_HEIGHT_DP) to views(context, content, Style.WEEK),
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
        val style = when {
            width >= WIDE_DP -> if (height >= WEEK_MIN_HEIGHT_DP) Style.WEEK else Style.COMPACT
            else -> if (height >= TALL_MIN_HEIGHT_DP) Style.TALL else Style.NARROW
        }
        return views(context, content, style)
    }

    private fun views(context: Context, content: WidgetContent, style: Style) =
        RemoteViews(context.packageName, style.layout).apply {
            setTextViewText(R.id.widget_title, content.title)
            when (style) {
                Style.WEEK -> {
                    setHeaderAndMeta(content)
                    setTextViewText(R.id.widget_progress_text, content.progressText)
                    setDays(context, content.days)
                }
                Style.TALL -> {
                    setHeaderAndMeta(content)
                    setTextViewText(R.id.widget_progress_text, content.progressText)
                    setProgressBar(R.id.widget_progress, content.goal, content.progress, false)
                    setTextViewText(R.id.widget_button_text, content.buttonText)
                }
                Style.COMPACT -> setTextViewText(R.id.widget_header, content.compactHeader)
                Style.NARROW -> setTextViewText(R.id.widget_header, content.narrowHeader)
            }
            // ปุ่มที่มีแต่ไอคอน play ต้องเริ่มซ้อมได้จริง ไม่งั้นซ่อน (แตะ widget เพื่อเปิดแอปแทน)
            val showButton = content.canStart || style == Style.TALL
            setViewVisibility(R.id.widget_button, if (showButton) View.VISIBLE else View.GONE)
            setContentDescription(R.id.widget_button, content.buttonText)
            setOnClickPendingIntent(android.R.id.background, openAppIntent(context))
            setOnClickPendingIntent(
                R.id.widget_button,
                if (content.canStart) startWorkoutIntent(context) else openAppIntent(context),
            )
        }

    private fun RemoteViews.setHeaderAndMeta(content: WidgetContent) {
        setTextViewText(R.id.widget_header, content.header)
        setTextViewText(R.id.widget_meta, content.meta)
        setViewVisibility(R.id.widget_meta, if (content.meta.isEmpty()) View.GONE else View.VISIBLE)
    }

    private fun RemoteViews.setDays(context: Context, days: List<WeekDayStatus>) {
        days.forEachIndexed { i, day ->
            setImageViewResource(
                dayIcons[i],
                when {
                    day.isTrained -> R.drawable.widget_day_done
                    day.isToday -> R.drawable.widget_day_today
                    else -> R.drawable.widget_day_empty
                },
            )
            setTextViewText(dayLabels[i], day.shortLabel)
            setTextColor(
                dayLabels[i],
                context.getColor(if (day.isToday) R.color.widget_primary else R.color.widget_on_surface_muted),
            )
        }
        val trained = days.filter { it.isTrained }.joinToString(" ") { it.shortLabel }
        setContentDescription(R.id.widget_days, if (trained.isEmpty()) "ยังไม่ได้ซ้อมสัปดาห์นี้" else "ซ้อมแล้ว $trained")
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

    private fun dayAlarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, WorkoutWidget::class.java).setAction(ACTION_DAY_CHANGED),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** วาดใหม่ตอนขึ้นวันใหม่ (เที่ยงคืน) · RTC ไม่ปลุกเครื่อง จะทำงานเมื่อเครื่องตื่นครั้งถัดไป */
    private fun scheduleDayAlarm(context: Context) {
        val zone = ZoneId.systemDefault()
        val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, midnight, dayAlarmIntent(context))
    }

    fun cancelDayAlarm(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(dayAlarmIntent(context))
    }
}
