package com.chayakorn.workoutlog.data

import android.content.Context

/** การตั้งค่าเล็กๆ ของผู้ใช้ */
class AppPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** กันหน้าจอดับระหว่างซ้อม (ค่าเริ่มต้น: เปิด) */
    var keepScreenOn: Boolean
        get() = prefs.getBoolean("keepScreenOn", true)
        set(value) = prefs.edit().putBoolean("keepScreenOn", value).apply()
}
