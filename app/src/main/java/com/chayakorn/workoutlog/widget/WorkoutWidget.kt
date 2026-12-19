package com.chayakorn.workoutlog.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.launch

/** widget "รอบซ้อมถัดไป" บนหน้าจอหลัก (ตัวรับคำสั่งจากระบบ ส่วนการวาดอยู่ใน [WidgetUpdater]) */
class WorkoutWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // ขึ้นสัปดาห์ใหม่ หรือเวลา/โซนเวลาของเครื่องเปลี่ยน: จำนวนครั้งของ "สัปดาห์นี้" อาจเปลี่ยน
            WidgetUpdater.ACTION_WEEK_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    /** วาง widget ใหม่, เปิดเครื่อง หรืออัปเดตแอป */
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetUpdater.startObserving(context)
        refresh(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    override fun onDisabled(context: Context) = WidgetUpdater.cancelWeekAlarm(context)

    private fun refresh(context: Context) {
        val pending = goAsync()
        WidgetUpdater.scope.launch {
            try {
                WidgetUpdater.refresh(context)
            } finally {
                pending.finish()
            }
        }
    }
}
