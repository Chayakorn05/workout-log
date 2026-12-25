package com.chayakorn.workoutlog.ui.analytics

import com.chayakorn.workoutlog.data.MeasurementType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.domain.ExerciseMetric
import com.chayakorn.workoutlog.ui.common.ScreenHeader
import com.chayakorn.workoutlog.ui.common.rememberReducedMotion
import com.chayakorn.workoutlog.ui.theme.Dimens

/** แท็บ Analytics แบบ Dashboard: ช่วงเวลา + แถวสรุป + แท็บย่อย ความแข็งแรง / Volume / กล้ามเนื้อ / ร่างกาย / แคลอรี */
@Composable
fun AnalyticsScreen(
    requestedTab: AnalyticsTab? = null,
    onConsumeRequestedTab: () -> Unit = {},
    viewModel: AnalyticsViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotion()

    var selectedTab by rememberSaveable { mutableStateOf(requestedTab ?: AnalyticsTab.STRENGTH) }
    var selectedMetric by rememberSaveable { mutableStateOf<ExerciseMetric?>(null) }
    var selectedPoint by rememberSaveable(state.selectedExerciseId, state.range) { mutableStateOf<Int?>(null) }
    var showStrengthTable by rememberSaveable { mutableStateOf(false) }
    var selectedWeek by rememberSaveable(state.range) { mutableStateOf<Int?>(null) }
    var showVolumeTable by rememberSaveable { mutableStateOf(false) }
    // null = น้ำหนัก
    var selectedMeasurement by rememberSaveable { mutableStateOf<MeasurementType?>(null) }
    var selectedWeightPoint by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedEnergyDay by rememberSaveable(state.energyWeekStartMillis) { mutableStateOf<Int?>(null) }
    var selectedCardioWeek by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            selectedTab = requestedTab
            // การ์ดน้ำหนักบน Home ต้องพามาที่น้ำหนัก ไม่ใช่สัดส่วนที่ดูค้างไว้
            if (requestedTab == AnalyticsTab.BODY_WEIGHT) selectedMeasurement = null
            onConsumeRequestedTab()
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshWeek()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                overline = state.range.overline,
                title = "Analytics",
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = 4.dp,
                bottom = Dimens.ScreenPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            item {
                AnalyticsRangeChips(
                    selectedRange = state.range,
                    onSelectRange = { newRange ->
                        selectedPoint = null
                        selectedWeek = null
                        viewModel.selectRange(newRange)
                    },
                )
            }
            item {
                AnalyticsSummaryRow(summary = state.summary)
            }
            item {
                AnalyticsTabChips(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                )
            }
            item {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
                        }
                    },
                    label = "analyticsTabContent",
                ) { tab ->
                    when (tab) {
                        AnalyticsTab.STRENGTH -> StrengthTabContent(
                            state = state,
                            requestedMetric = selectedMetric,
                            onSelectMetric = {
                                selectedMetric = it
                                selectedPoint = null
                            },
                            selectedPoint = selectedPoint,
                            onSelectPoint = { selectedPoint = it },
                            showTable = showStrengthTable,
                            onToggleTable = { showStrengthTable = !showStrengthTable },
                            onSelectExercise = viewModel::selectExercise,
                            onSaveExerciseGoal = viewModel::saveExerciseGoal,
                            onDeleteExerciseGoal = viewModel::deleteExerciseGoal,
                        )
                        AnalyticsTab.VOLUME -> WeeklyVolumeTabContent(
                            state = state,
                            selectedWeek = selectedWeek,
                            onSelectWeek = { selectedWeek = it },
                            showTable = showVolumeTable,
                            onToggleTable = { showVolumeTable = !showVolumeTable },
                        )
                        AnalyticsTab.MUSCLES -> MuscleSetsTabContent(
                            state = state,
                            onShiftWeek = viewModel::shiftWeek,
                        )
                        AnalyticsTab.BODY_WEIGHT -> BodyWeightTabContent(
                            state = state,
                            selectedMeasurementType = selectedMeasurement,
                            onSelectMeasurementType = { selectedMeasurement = it },
                            selectedPoint = selectedWeightPoint,
                            onSelectPoint = { selectedWeightPoint = it },
                            onSelectRange = viewModel::selectBodyWeightRange,
                            onSaveWeight = viewModel::saveBodyWeight,
                            onDeleteWeight = viewModel::deleteBodyWeight,
                            onSetGoal = viewModel::setGoalWeight,
                            onSaveMeasurement = viewModel::saveMeasurement,
                            onDeleteMeasurement = viewModel::deleteMeasurement,
                        )
                        AnalyticsTab.ENERGY -> EnergyTabContent(
                            state = state,
                            selectedDayIndex = selectedEnergyDay,
                            onSelectDay = { selectedEnergyDay = it },
                            onShiftWeek = { delta ->
                                selectedEnergyDay = null
                                viewModel.shiftEnergyWeek(delta)
                            },
                            selectedCardioWeek = selectedCardioWeek,
                            onSelectCardioWeek = { selectedCardioWeek = it },
                        )
                    }
                }
            }
        }
    }
}
