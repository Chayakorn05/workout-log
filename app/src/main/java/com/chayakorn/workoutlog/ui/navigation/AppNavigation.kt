package com.chayakorn.workoutlog.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.chayakorn.workoutlog.ui.about.AboutScreen
import com.chayakorn.workoutlog.ui.common.PlaceholderScreen
import com.chayakorn.workoutlog.ui.home.HomeScreen

/** ชื่อเส้นทาง (route) ของทุกหน้า */
object Routes {
    const val HOME = "home"
    const val ROUTINES = "routines"
    const val HISTORY = "history"
    const val ANALYTICS = "analytics"
    const val ABOUT = "about"
    const val ACTIVE_WORKOUT = "workout"
}

/** แท็บของ Bottom Navigation (requirement ข้อ 2) */
private enum class TopLevelTab(val route: String, val label: String, val icon: ImageVector) {
    HOME(Routes.HOME, "Home", Icons.Outlined.Home),
    ROUTINES(Routes.ROUTINES, "Routines", Icons.Outlined.FitnessCenter),
    HISTORY(Routes.HISTORY, "History", Icons.Outlined.History),
    ANALYTICS(Routes.ANALYTICS, "Analytics", Icons.Outlined.BarChart),
}

@Composable
fun AppNavigation(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // แถบเมนูล่างแสดงเฉพาะ 4 แท็บหลัก (หน้าซ้อมและ About เป็นหน้าเต็มจอ)
    val showBottomBar = TopLevelTab.entries.any { tab -> currentDestination?.route == tab.route }

    Scaffold(
        // ให้แต่ละหน้าจัดการ status bar / navigation bar เอง (หน้าจอแบบ edge-to-edge)
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            // consume: หน้าข้างในจะไม่เว้นที่ navigation bar ซ้ำ เพราะแถบเมนูล่างเว้นให้แล้ว
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onStartWorkout = { navController.navigate(Routes.ACTIVE_WORKOUT) },
                    onOpenAbout = { navController.navigate(Routes.ABOUT) },
                )
            }
            composable(Routes.ROUTINES) {
                PlaceholderScreen("Routines", "จัดการตารางฝึกและคลังท่า — จะทำในเฟส 4")
            }
            composable(Routes.HISTORY) {
                PlaceholderScreen("History", "ประวัติการซ้อมย้อนหลัง — จะทำในเฟส 4")
            }
            composable(Routes.ANALYTICS) {
                PlaceholderScreen("Analytics", "กราฟ e1RM และ Effective Sets รายสัปดาห์ — จะทำในเฟส 5")
            }
            composable(Routes.ABOUT) {
                AboutScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ACTIVE_WORKOUT) {
                PlaceholderScreen(
                    "Active Workout",
                    "หน้าบันทึกเซ็ตระหว่างซ้อม — จะทำในเฟส 3",
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}

/** สลับแท็บแบบมาตรฐาน: ไม่ซ้อนหน้าเดิม และจำสถานะของแต่ละแท็บไว้ */
private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
