package com.chayakorn.workoutlog.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.chayakorn.workoutlog.data.WorkoutStarter
import com.chayakorn.workoutlog.ui.about.AboutScreen
import com.chayakorn.workoutlog.ui.analytics.AnalyticsScreen
import com.chayakorn.workoutlog.ui.analytics.AnalyticsTab
import com.chayakorn.workoutlog.ui.exercises.ExerciseEditorScreen
import com.chayakorn.workoutlog.ui.exercises.ExerciseEditorViewModel
import com.chayakorn.workoutlog.ui.exercises.ExerciseLibraryScreen
import com.chayakorn.workoutlog.ui.history.HistoryScreen
import com.chayakorn.workoutlog.ui.history.SessionDetailScreen
import com.chayakorn.workoutlog.ui.history.SessionDetailViewModel
import com.chayakorn.workoutlog.ui.home.HomeScreen
import com.chayakorn.workoutlog.ui.monthly.MonthlySummaryScreen
import com.chayakorn.workoutlog.ui.monthly.MonthlySummaryViewModel
import com.chayakorn.workoutlog.ui.routines.RoutineEditorScreen
import com.chayakorn.workoutlog.ui.routines.RoutineEditorViewModel
import com.chayakorn.workoutlog.ui.routines.RoutinesScreen
import com.chayakorn.workoutlog.ui.summary.SummaryScreen
import com.chayakorn.workoutlog.ui.summary.SummaryViewModel
import com.chayakorn.workoutlog.ui.workout.ActiveWorkoutScreen
import com.chayakorn.workoutlog.ui.workout.ActiveWorkoutViewModel
import kotlinx.coroutines.flow.first
import java.time.YearMonth

/** ชื่อเส้นทาง (route) ของทุกหน้า */
object Routes {
    const val HOME = "home"
    const val ROUTINES = "routines"
    const val HISTORY = "history"
    const val ANALYTICS = "analytics"
    const val ABOUT = "about"
    const val ACTIVE_WORKOUT = "workout/{sessionId}"
    const val SUMMARY = "summary/{sessionId}"

    const val ROUTINE_EDITOR = "routine/{routineId}"
    const val EXERCISE_LIBRARY = "exercises"
    const val EXERCISE_EDITOR = "exercise/{exerciseId}"
    const val SESSION_DETAIL = "history/{sessionId}"
    const val MONTHLY_SUMMARY = "month/{month}"

    fun activeWorkout(sessionId: Long) = "workout/$sessionId"
    fun routineEditor(routineId: Long) = "routine/$routineId"
    /** exerciseId = 0 คือสร้างท่าใหม่ */
    fun exerciseEditor(exerciseId: Long = 0) = "exercise/$exerciseId"
    fun sessionDetail(sessionId: Long) = "history/$sessionId"
    fun monthlySummary(month: YearMonth) = "month/$month"
    fun summary(sessionId: Long) = "summary/$sessionId"
}

/** แท็บของ Bottom Navigation (requirement ข้อ 2) */
private enum class TopLevelTab(val route: String, val label: String, val icon: ImageVector) {
    HOME(Routes.HOME, "Home", Icons.Outlined.Home),
    ROUTINES(Routes.ROUTINES, "Routines", Icons.Outlined.FitnessCenter),
    HISTORY(Routes.HISTORY, "History", Icons.Outlined.History),
    ANALYTICS(Routes.ANALYTICS, "Analytics", Icons.Outlined.BarChart),
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    /** true = กดปุ่มเริ่มซ้อมมาจาก widget */
    startWorkoutRequested: Boolean = false,
    onStartWorkoutHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    LaunchedEffect(startWorkoutRequested) {
        if (!startWorkoutRequested) return@LaunchedEffect
        // รอให้ NavHost พร้อมก่อน (กรณีเพิ่งเปิดแอป)
        val current = navController.currentBackStackEntryFlow.first()
        val sessionId = WorkoutStarter.resumeOrStart(context) { WorkoutStarter.scheduledRoutine(context) }
        val alreadyOpen = current.destination.route == Routes.ACTIVE_WORKOUT &&
            current.arguments?.getLong(ActiveWorkoutViewModel.ARG_SESSION_ID) == sessionId
        if (sessionId != null && !alreadyOpen) navController.navigate(Routes.activeWorkout(sessionId))
        onStartWorkoutHandled()
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    var pendingAnalyticsTab by remember { mutableStateOf<AnalyticsTab?>(null) }
    // แถบเมนูล่างแสดงเฉพาะ 4 แท็บหลัก (หน้าซ้อมและ About เป็นหน้าเต็มจอ)
    val showBottomBar = TopLevelTab.entries.any { tab -> currentDestination?.route == tab.route }

    Scaffold(
        // ให้แต่ละหน้าจัดการ status bar / navigation bar เอง (หน้าจอแบบ edge-to-edge)
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    NavigationBar {
                        TopLevelTab.entries.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navController.navigateToTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(tab.label) },
                                // กำหนดเอง: ค่าเริ่มต้นของ Material3 ตั้งแต่ 1.4 เป็นสี secondary ไม่เข้ากับไอคอน
                                colors = NavigationBarItemDefaults.colors(
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            )
                        }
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
                    onOpenWorkout = { id -> navController.navigate(Routes.activeWorkout(id)) },
                    onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    onOpenAnalytics = { navController.navigateToTab(Routes.ANALYTICS) },
                    onOpenBodyWeightAnalytics = {
                        pendingAnalyticsTab = AnalyticsTab.BODY_WEIGHT
                        navController.navigateToTab(Routes.ANALYTICS)
                    },
                    onOpenEnergyAnalytics = {
                        pendingAnalyticsTab = AnalyticsTab.ENERGY
                        navController.navigateToTab(Routes.ANALYTICS)
                    },
                    onOpenMonthlySummary = { month ->
                        navController.navigate(Routes.monthlySummary(month))
                    },
                )
            }
            composable(Routes.ROUTINES) {
                RoutinesScreen(
                    onOpenRoutine = { id -> navController.navigate(Routes.routineEditor(id)) },
                    onOpenLibrary = { navController.navigate(Routes.EXERCISE_LIBRARY) },
                )
            }
            composable(
                Routes.ROUTINE_EDITOR,
                arguments = listOf(navArgument(RoutineEditorViewModel.ARG_ROUTINE_ID) { type = NavType.LongType }),
            ) {
                RoutineEditorScreen(
                    onBack = { navController.popBackStack() },
                    onCreateExercise = { navController.navigate(Routes.exerciseEditor()) },
                )
            }
            composable(Routes.EXERCISE_LIBRARY) {
                ExerciseLibraryScreen(
                    onBack = { navController.popBackStack() },
                    onOpenExercise = { id -> navController.navigate(Routes.exerciseEditor(id)) },
                    onCreateExercise = { navController.navigate(Routes.exerciseEditor()) },
                )
            }
            composable(
                Routes.EXERCISE_EDITOR,
                arguments = listOf(navArgument(ExerciseEditorViewModel.ARG_EXERCISE_ID) { type = NavType.LongType }),
            ) {
                ExerciseEditorScreen(onDone = { navController.popBackStack() })
            }
            composable(Routes.HISTORY) {
                HistoryScreen(
                    onOpenSession = { id -> navController.navigate(Routes.sessionDetail(id)) },
                    onOpenMonthlySummary = { month -> navController.navigate(Routes.monthlySummary(month)) },
                )
            }
            composable(
                Routes.MONTHLY_SUMMARY,
                arguments = listOf(navArgument(MonthlySummaryViewModel.ARG_MONTH) { type = NavType.StringType }),
            ) {
                MonthlySummaryScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.SESSION_DETAIL,
                arguments = listOf(navArgument(SessionDetailViewModel.ARG_SESSION_ID) { type = NavType.LongType }),
            ) {
                SessionDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ANALYTICS) {
                AnalyticsScreen(
                    requestedTab = pendingAnalyticsTab,
                    onConsumeRequestedTab = { pendingAnalyticsTab = null },
                )
            }
            composable(Routes.ABOUT) {
                AboutScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.ACTIVE_WORKOUT,
                arguments = listOf(navArgument(ActiveWorkoutViewModel.ARG_SESSION_ID) { type = NavType.LongType }),
            ) {
                ActiveWorkoutScreen(
                    onBack = { navController.popBackStack() },
                    onFinished = { id ->
                        // ไปหน้าสรุป และเอาหน้าซ้อมออกจาก back stack (กด back จากสรุปจะกลับ Home)
                        navController.navigate(Routes.summary(id)) { popUpTo(Routes.HOME) }
                    },
                    onDiscarded = { navController.popBackStack() },
                )
            }
            composable(
                Routes.SUMMARY,
                arguments = listOf(navArgument(SummaryViewModel.ARG_SESSION_ID) { type = NavType.LongType }),
            ) {
                SummaryScreen(onDone = { navController.popBackStack() })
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
