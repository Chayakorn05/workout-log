package com.chayakorn.workoutlog

import android.app.Application
import com.chayakorn.workoutlog.timer.RestTimerController
import com.chayakorn.workoutlog.widget.WidgetUpdater

class WorkoutApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // สร้างช่องแจ้งเตือน และกู้สถานะตัวจับเวลาพัก (ถ้าแอปถูกปิดระหว่างพัก)
        RestTimerController.init(this)
        WidgetUpdater.startObserving(this)
    }
}
