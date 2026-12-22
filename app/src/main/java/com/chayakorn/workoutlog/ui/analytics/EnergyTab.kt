package com.chayakorn.workoutlog.ui.analytics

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.domain.DayEnergy
import com.chayakorn.workoutlog.domain.Format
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
        state.bestPace.isNotEmpty()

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

        // การ์ด 3: เพซที่ดีที่สุด (แสดงเมื่อมีข้อมูลระยะทาง)
        if (state.bestPace.isNotEmpty()) {
            BestPaceCard(bestPace = state.bestPace)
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
                    text = "${formatShortDate(shown.weekStartMillis)} – ${formatShortDate(weekEnd)}",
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
            text = "แตะหรือลากบนกราฟเพื่อดูแต่ละสัปดาห์",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun BestPaceCard(bestPace: Map<CardioType, CardioPaceRecord>) {
    val colors = MaterialTheme.colorScheme
    EnergyCard {
        Text(
            text = "เพซตามชนิด",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        bestPace.entries.forEachIndexed { index, (type, record) ->
            if (index > 0) {
                HorizontalDivider(color = colors.outlineVariant)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = cardioTypeIcon(type),
                    contentDescription = null,
                    tint = CardioColors.Main,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = type.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "เร็วสุด ${formatPace(record.bestPaceSecPerKm)}",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = CardioColors.Main,
                    )
                    Text(
                        text = "ล่าสุด ${formatPace(record.latestPaceSecPerKm)}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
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

private fun formatPace(secondsPerKm: Int): String =
    String.format(Locale.ROOT, "%d:%02d /km", secondsPerKm / 60, secondsPerKm % 60)
