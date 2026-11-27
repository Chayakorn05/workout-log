package com.chayakorn.workoutlog

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.chayakorn.workoutlog.ui.navigation.AppNavigation
import com.chayakorn.workoutlog.ui.theme.WorkoutTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // แอปใช้ธีมมืดเสมอ: ไอคอน status bar / navigation bar เป็นสีขาว
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            WorkoutTheme {
                AppNavigation()
            }
        }
    }
}
