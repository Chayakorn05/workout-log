package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.domain.CardioStats
import com.chayakorn.workoutlog.domain.ChartDescriptions
import com.chayakorn.workoutlog.domain.DayEnergy
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.PacePoint
import com.chayakorn.workoutlog.domain.TrendPoint
import com.chayakorn.workoutlog.domain.Weeks
import com.chayakorn.workoutlog.ui.cardio.cardioTypeIcon
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.CardioColors
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.util.Locale
import kotlin.math.roundToInt

/** แท็บ 5: แคลอรีและคาร์ดิโอ (เผาผลาญรายสัปดาห์ + นาทีคาร์ดิโอ 12 สัปดาห์ + เพซ + BMR) */
@Composable
fun EnergyTabContent(
    state: AnalyticsUiState,
    selectedDayIndex: Int?,
    onSelectDay: (Int?) -> Unit,
    onShiftWeek: (Int) -> Unit,
    selectedCardioWeek: Int? = null,
    onSelectCardioWeek: (Int?) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val hasAnyActivity = state.energyWeekly.any { it.totalKcal > 0.0 } ||
        state.cardioWeeks.any { it.minutes > 0 } ||
        state.energyDays.any { it.missingWeight } ||
        state.paceTrends.isNotEmpty()

    if (!state.isLoading && !hasAnyActivity && state.bmrKcal == null) {
        EnergyCard {
            Text(
                "ยังไม่มีข้อมูลการเผาผลาญ จบการซ้อมเวทหรือบันทึกคาร์ดิโอแล้วสถิติจะขึ้นที่นี่",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        // การ์ด 1: เผาผลาญสัปดาห์นี้ (กราฟแท่งซ้อน 7 วัน)
        WeeklyBurnCard(
            days = state.energyDays,
            weekStartMillis = state.energyWeekStartMillis,
            weekOffset = state.energyWeekOffset,
            energyWeekly = state.energyWeekly,
            selectedDayIndex = selectedDayIndex,
            onSelectDay = onSelectDay,
            onShiftWeek = onShiftWeek,
        )

        // การ์ด 2: นาทีคาร์ดิโอ 12 สัปดาห์
        CardioMinutesCard(
            state = state,
            selectedCardioWeek = selectedCardioWeek,
            onSelectCardioWeek = onSelectCardioWeek,
        )

        // การ์ด 3: แนวโน้มเพซ (แสดงเมื่อมีข้อมูลระยะทาง ทุกช่วงเวลา)
        if (state.paceTrends.isNotEmpty()) {
            BestPaceCard(paceTrends = state.paceTrends)
        }

        // การ์ด 4: ต่อวัน (BMR)
        DailyBmrCard(bmrKcal = state.bmrKcal)

        // หมายเหตุท้าย
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (state.energyDays.any { it.missingWeight }) {
                Text(
                    text = "บางวันคำนวณไม่ได้ เพราะยังไม่มีน้ำหนักตัวก่อนวันนั้น",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondary,
                )
            }
            Text(
                text = "ค่าประมาณจากชนิด เวลา และน้ำหนักตัว ไม่รวมก้าวเดินและกิจกรรมทั่วไป",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeeklyBurnCard(
    days: List<DayEnergy>,
    weekStartMillis: Long?,
    weekOffset: Int,
    energyWeekly: List<WeekEnergy>,
    selectedDayIndex: Int?,
    onSelectDay: (Int?) -> Unit,
    onShiftWeek: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val strengthInt = days.sumOf { it.strengthKcal }.roundToInt()
    val cardioInt = days.sumOf { it.cardioKcal }.roundToInt()
    val totalInt = strengthInt + cardioInt
    val activeDays = days.count { it.totalKcal > 0.0 }
    val avgPerActiveDay = if (activeDays > 0) (totalInt.toDouble() / activeDays).roundToInt() else 0

    EnergyCard {
        Text(
            text = "เผาผลาญสัปดาห์นี้",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            IconButton(onClick = { onShiftWeek(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "สัปดาห์ก่อน")
            }
            val weekText = weekStartMillis?.let { start ->
                val end = Weeks.weekOf(start).endMillis - 1
                "${formatShortDate(start)} – ${formatShortDate(end)}" + if (weekOffset == 0) " (สัปดาห์นี้)" else ""
            } ?: ""
            Text(
                text = weekText,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onShiftWeek(+1) }, enabled = weekOffset < 0) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "สัปดาห์ถัดไป")
            }
        }

        // ยอดรวมและค่าเฉลี่ยต่อวันที่ออกกำลัง
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = if (totalInt > 0) "~${Format.grouped(totalInt.toLong())}" else "0",
                style = MaterialTheme.typography.headlineMedium.tabular(),
                color = colors.onSurface,
            )
            Text(
                text = " kcal",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.padding(bottom = 2.dp)) {
                if (activeDays > 0) {
                    Text(
                        text = "เฉลี่ย ~${Format.grouped(avgPerActiveDay.toLong())} kcal/วันที่ออกกำลัง ($activeDays วัน)",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "ยังไม่มีข้อมูลในสัปดาห์นี้",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                val nonZeroWeeks = energyWeekly.filter { it.totalKcal > 0.0 }
                if (nonZeroWeeks.size >= 2) {
                    val avg12w = (nonZeroWeeks.sumOf { it.totalKcal } / nonZeroWeeks.size).roundToInt()
                    Text(
                        text = "เฉลี่ย ~${Format.grouped(avg12w.toLong())} kcal/สัปดาห์ (${nonZeroWeeks.size} สัปดาห์)",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        val selectedDay = selectedDayIndex?.let { days.getOrNull(it) }
        if (selectedDay != null) {
            val dayStrength = selectedDay.strengthKcal.roundToInt()
            val dayCardio = selectedDay.cardioKcal.roundToInt()
            val dayTotal = dayStrength + dayCardio
            val dayDate = ThaiDates.dayAndShortDate(epochDayToMillis(selectedDay.epochDay))
            val detail = if (dayTotal > 0) {
                "$dayDate · ~${Format.grouped(dayTotal.toLong())} kcal (เวท ${Format.grouped(dayStrength.toLong())} · คาร์ดิโอ ${Format.grouped(dayCardio.toLong())})"
            } else if (selectedDay.missingWeight) {
                "$dayDate · ยังไม่มีน้ำหนักตัวก่อนวันนี้"
            } else {
                "$dayDate · พัก"
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        WeeklyEnergyStackedBarChart(
            days = days,
            selectedIndex = selectedDayIndex,
            onSelect = { onSelectDay(it) },
            modifier = Modifier.padding(top = 8.dp),
        )

        // คำอธิบายสี + ยอดแยกที่ปัดแล้วรวมเท่ายอดหลัก
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EnergyLegendDot(
                color = colors.primary,
                label = "เวท ${Format.grouped(strengthInt.toLong())}",
            )
            Text(
                text = "แตะแท่งเพื่อดูรายวัน",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            EnergyLegendDot(
                color = CardioColors.Main,
                label = "คาร์ดิโอ ${Format.grouped(cardioInt.toLong())}",
            )
        }
    }
}

@Composable
private fun CardioMinutesCard(
    state: AnalyticsUiState,
    selectedCardioWeek: Int?,
    onSelectCardioWeek: (Int?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val weeks = state.cardioWeeks
    val goal = state.cardioGoalMinutes

    EnergyCard {
        Text(
            text = "นาทีคาร์ดิโอ 12 สัปดาห์",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
        )
        if (weeks.isEmpty() || weeks.all { it.minutes == 0 }) {
            Text(
                text = "ยังไม่มีบันทึกคาร์ดิโอในช่วง 12 สัปดาห์ล่าสุด",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            return@EnergyCard
        }

        val shownIdx = selectedCardioWeek?.takeIf { it in weeks.indices } ?: weeks.lastIndex
        val shown = weeks[shownIdx]
        val weekEnd = Weeks.weekOf(shown.weekStartMillis).endMillis - 1
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = Format.grouped(shown.minutes.toLong()),
                style = MaterialTheme.typography.headlineMedium.tabular(),
                color = CardioColors.Main,
            )
            Text(
                text = " นาที",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.padding(bottom = 2.dp)) {
                Text(
                    text = "${formatShortDate(shown.weekStartMillis)} – ${formatShortDate(weekEnd)}" +
                        if (shownIdx == weeks.lastIndex) " · ยังไม่จบ" else "",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                )
                if (goal > 0) {
                    val goalLabel = if (shown.minutes >= goal) {
                        "ถึงเป้า ${Format.grouped(goal.toLong())} นาทีแล้ว"
                    } else {
                        "เป้า ${Format.grouped(goal.toLong())} นาที/สัปดาห์"
                    }
                    Text(
                        text = goalLabel,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = if (shown.minutes >= goal) CardioColors.Main else colors.onSurfaceVariant,
                    )
                }
            }
        }

        CardioWeeklyMinutesBarChart(
            weeks = weeks,
            goalMinutes = goal,
            selectedIndex = selectedCardioWeek,
            onSelect = { onSelectCardioWeek(it) },
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "แตะหรือลากบนกราฟเพื่อดูแต่ละสัปดาห์" +
                if (weeks.last().minutes > 0) " · แท่งเส้นประ = สัปดาห์นี้ยังไม่จบ" else "",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun BestPaceCard(paceTrends: Map<CardioType, List<PacePoint>>) {
    val colors = MaterialTheme.colorScheme
    val types = remember(paceTrends) { paceTrends.keys.toList() }
    if (types.isEmpty()) return

    var selectedTypeName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedType = types.firstOrNull { it.name == selectedTypeName } ?: types.first()
    val points = paceTrends[selectedType].orEmpty()
    if (points.isEmpty()) return

    var selectedIndex by remember(selectedType, points) { mutableStateOf<Int?>(null) }
    val shown = selectedIndex?.let { points.getOrNull(it) } ?: points.last()
    val bestSec = remember(points) { points.minOf { it.secondsPerKm } }
    val bestSpeed = remember(points) { points.maxOf { it.speedKmh } }
    val useSpeed = CardioStats.usesSpeed(selectedType)
    val hasSpeedType = remember(types) { types.any { CardioStats.usesSpeed(it) } }

    EnergyCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = cardioTypeIcon(selectedType),
                contentDescription = null,
                tint = CardioColors.Main,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = when {
                    types.size > 1 && hasSpeedType -> "เพซและความเร็วตามชนิด"
                    types.size > 1 -> "เพซตามชนิด"
                    useSpeed -> "ความเร็ว · ${selectedType.displayName}"
                    else -> "เพซ · ${selectedType.displayName}"
                },
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
        }

        if (types.size > 1) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(types, key = { it.name }) { type ->
                    val isSelected = type == selectedType
                    Surface(
                        onClick = {
                            selectedTypeName = type.name
                            selectedIndex = null
                        },
                        modifier = Modifier.semantics { this.selected = isSelected },
                        color = if (isSelected) CardioColors.Main else colors.surfaceContainer,
                        contentColor = if (isSelected) CardioColors.OnMain else colors.onSurfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        border = if (isSelected) null else BorderStroke(1.dp, colors.outline),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = cardioTypeIcon(type),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = if (useSpeed) formatSpeedShort(shown.speedKmh) else formatPaceShort(shown.secondsPerKm),
                style = MaterialTheme.typography.headlineMedium.tabular(),
                color = CardioColors.Main,
            )
            Text(
                text = if (useSpeed) " km/h" else " /km",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.padding(bottom = 2.dp)) {
                Text(
                    text = formatShortDate(shown.startedAt),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = if (useSpeed) {
                        "เร็วสุด ${formatSpeedShort(bestSpeed)} km/h"
                    } else {
                        "เร็วสุด ${formatPaceShort(bestSec)}"
                    },
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = CardioColors.Main,
                )
            }
        }

        if (points.size >= 2) {
            val trendPoints = remember(points, useSpeed) {
                points.map {
                    TrendPoint(
                        sessionStartedAt = it.startedAt,
                        value = if (useSpeed) it.speedKmh else it.secondsPerKm.toDouble(),
                        set = null,
                        setCount = 1,
                    )
                }
            }
            val chartDescription = remember(selectedType, points, useSpeed) {
                ChartDescriptions.paceTrend(selectedType.displayName, points, useSpeed = useSpeed)
            }
            TrendLineChart(
                points = trendPoints,
                selectedIndex = selectedIndex,
                onSelect = { selectedIndex = it },
                formatTick = { v -> if (useSpeed) formatSpeedShort(v) else formatPaceShort(v.roundToInt()) },
                contentDescription = chartDescription,
                color = CardioColors.Main,
                invertY = !useSpeed,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text = "ยิ่งสูงยิ่งเร็ว · นับเฉพาะครั้งที่ใส่ระยะทาง · แตะหรือลากบนกราฟเพื่อดูแต่ละครั้ง",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DailyBmrCard(bmrKcal: Int?) {
    val colors = MaterialTheme.colorScheme
    EnergyCard {
        Text(
            text = "ต่อวัน",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        if (bmrKcal != null) {
            Text(
                text = "BMR ~${Format.grouped(bmrKcal.toLong())} kcal",
                style = MaterialTheme.typography.headlineSmall.tabular(),
                color = colors.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "พลังงานพื้นฐานขณะพักต่อวัน (สูตร Mifflin-St Jeor)",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        } else {
            Text(
                text = "ยังไม่มีค่า BMR · ใส่ส่วนสูง อายุ เพศ และน้ำหนักตัวที่การ์ดเผาผลาญในหน้า Home",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EnergyLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EnergyCard(content: @Composable () -> Unit) {
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

private fun formatPaceShort(secondsPerKm: Int): String {
    val safe = secondsPerKm.coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", safe / 60, safe % 60)
}

private fun formatSpeedShort(kmh: Double): String =
    String.format(Locale.ROOT, "%.1f", kmh)
