package com.chayakorn.workoutlog

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.chayakorn.workoutlog.data.AutoBackup
import com.chayakorn.workoutlog.timer.RestTimerController
import com.chayakorn.workoutlog.ui.navigation.AppNavigation
import com.chayakorn.workoutlog.ui.theme.WorkoutTheme

class MainActivity : ComponentActivity() {
    /** true = เพิ่งกดปุ่มเริ่มซ้อมบน widget และยังไม่ได้เปิดหน้าซ้อม */
    private var startWorkoutRequested by mutableStateOf(false)

    override fun onStart() {
        super.onStart()
        AutoBackup.runIfDue(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // แอปใช้ธีมมืดเสมอ: ไอคอน status bar / navigation bar เป็นสีขาว
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        RestTimerController.discardStale()
        // intent เดิมจะกลับมาอีกตอนหมุนจอหรือเปิดจากรายการแอปล่าสุด: นับเฉพาะการกดจริงครั้งแรก
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromRecents) handleIntent(intent)
        setContent {
            WorkoutTheme {
                AppNavigation(
                    startWorkoutRequested = startWorkoutRequested,
                    onStartWorkoutHandled = { startWorkoutRequested = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.action == ACTION_START_WORKOUT) startWorkoutRequested = true
    }

    companion object {
        /** ปุ่มเริ่มซ้อม/ซ้อมต่อบน widget */
        const val ACTION_START_WORKOUT = "com.chayakorn.workoutlog.START_WORKOUT"
    }
}
