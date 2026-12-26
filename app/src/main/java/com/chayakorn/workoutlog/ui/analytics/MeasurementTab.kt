package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.BodyMeasurement
import com.chayakorn.workoutlog.data.MeasurementType
import com.chayakorn.workoutlog.domain.ChartDescriptions
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.TrendPoint
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.OutlinedButton
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs

private const val MIN_MEASUREMENT_CM = 10.0
private const val MAX_MEASUREMENT_CM = 300.0
private const val MEASUREMENT_PAGE_SIZE = 30

/** แท็บย่อยบันทึกและดูกราฟสัดส่วนร่างกายตาม [type] */
@Composable
fun MeasurementTabContent(
    type: MeasurementType,
    allMeasurements: List<BodyMeasurement>,
    todayEpochDay: Long,
    onSave: (type: MeasurementType, epochDay: Long, valueCm: Double) -> Unit,
    onDelete: (type: MeasurementType, epochDay: Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val entries = remember(allMeasurements, type) {
        allMeasurements.filter { it.type == type }.sortedBy { it.epochDay }
    }
    var selectedPoint by remember(type, entries) { mutableStateOf<Int?>(null) }
    var addDialogOpen by remember(type) { mutableStateOf(false) }
    var editEntry by remember(type) { mutableStateOf<BodyMeasurement?>(null) }
    var pendingDeleteEntry by remember(type) { mutableStateOf<BodyMeasurement?>(null) }

    if (addDialogOpen) {
        AddMeasurementDialog(
            type = type,
            todayEpochDay = todayEpochDay,
            entries = entries,
            onConfirm = { epochDay, valueCm ->
                onSave(type, epochDay, valueCm)
                selectedPoint = null
            },
            onDismiss = { addDialogOpen = false },
        )
    }

    editEntry?.let { entry ->
        EditMeasurementDialog(
            type = type,
            entry = entry,
            onConfirm = { newCm ->
                onSave(type, entry.epochDay, newCm)
                selectedPoint = null
                editEntry = null
            },
            onRequestDelete = { pendingDeleteEntry = entry },
            onDismiss = { editEntry = null },
        )
    }

    pendingDeleteEntry?.let { entry ->
        ConfirmDialog(
            title = "ลบรายการ${type.label}?",
            message = "ต้องการลบ${type.label}วันที่ ${ThaiDates.dayAndShortDate(epochDayToMillis(entry.epochDay))} (${Format.kg(entry.valueCm)} cm) ใช่หรือไม่?",
            confirmLabel = "ลบ",
            onConfirm = {
                onDelete(type, entry.epochDay)
                selectedPoint = null
                editEntry = null
            },
            onDismiss = { pendingDeleteEntry = null },
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        if (entries.isEmpty()) {
            WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "เริ่มบันทึก${type.label}เพื่อติดตามการเปลี่ยนแปลงตามเวลา",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { addDialogOpen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("+ บันทึก${type.label}")
                    }
                }
            }
            return@Column
        }

        // การ์ดค่าล่าสุดและกราฟแนวโน้ม
        WorkoutCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                val first = entries.first()
                val latest = entries.last()
                val shown = selectedPoint?.let { entries.getOrNull(it) } ?: latest
                val deltaFromFirst = if (selectedPoint == null && entries.size >= 2) {
                    latest.valueCm - first.valueCm
                } else {
                    null
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = Format.kg(shown.valueCm),
                        style = MaterialTheme.typography.headlineMedium.tabular(),
                        color = colors.onSurface,
                    )
                    Text(
                        text = " cm",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.padding(bottom = 2.dp)) {
                        Text(
                            text = ThaiDates.dayAndShortDate(epochDayToMillis(shown.epochDay)),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.onSurfaceVariant,
                        )
                        // ใช้สีกลางเสมอ เพราะค่าเพิ่มหรือลดไม่ได้แปลว่าดีขึ้นหรือแย่ลง
                        if (deltaFromFirst != null) {
                            Text(
                                text = "${formatSignedCm(deltaFromFirst)} ตั้งแต่ ${ThaiDates.shortDateWithYear(epochDayToMillis(first.epochDay))}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                val trendPoints = remember(entries) {
                    entries.map {
                        TrendPoint(
                            sessionStartedAt = epochDayToMillis(it.epochDay),
                            value = it.valueCm,
                            set = null,
                            setCount = 1,
                        )
                    }
                }
                val chartDescription = remember(type, trendPoints) {
                    ChartDescriptions.measurementTrend(type.label, trendPoints)
                }
                TrendLineChart(
                    points = trendPoints,
                    selectedIndex = selectedPoint,
                    onSelect = { selectedPoint = it },
                    formatTick = Format::kg,
                    contentDescription = chartDescription,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Text(
                    text = "แตะหรือลากบนกราฟเพื่อดูแต่ละวัน",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { addDialogOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("+ บันทึก${type.label}")
                }
            }
        }

        // ประวัติ (ใหม่สุดก่อน แสดงทีละ 30 รายการ)
        WorkoutCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                var shownCount by rememberSaveable(type.name) { mutableIntStateOf(MEASUREMENT_PAGE_SIZE) }
                val historyDesc = entries.asReversed()
                val total = historyDesc.size
                val visibleCount = shownCount.coerceAtMost(total)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ประวัติ${type.label}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                    )
                    if (total > MEASUREMENT_PAGE_SIZE) {
                        Text(
                            text = "แสดง $visibleCount จาก $total วัน",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                for (index in 0 until visibleCount) {
                    val entry = historyDesc[index]
                    if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                    val prev = historyDesc.getOrNull(index + 1)
                    val delta = prev?.let { entry.valueCm - it.valueCm }
                    MeasurementHistoryRow(
                        entry = entry,
                        deltaCm = delta,
                        onClick = { editEntry = entry },
                    )
                }
                if (visibleCount < total) {
                    OutlinedButton(
                        onClick = { shownCount += MEASUREMENT_PAGE_SIZE },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("ดูเพิ่ม")
                    }
                }
            }
        }
    }
}

@Composable
private fun MeasurementHistoryRow(
    entry: BodyMeasurement,
    deltaCm: Double?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = ThaiDates.dayAndShortDate(epochDayToMillis(entry.epochDay)),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Text(
            text = "${Format.kg(entry.valueCm)} cm",
            style = MaterialTheme.typography.bodyMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = deltaCm?.let(::formatSignedCm) ?: "–",
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 68.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMeasurementDialog(
    type: MeasurementType,
    todayEpochDay: Long,
    entries: List<BodyMeasurement>,
    onConfirm: (epochDay: Long, valueCm: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val latestValue = entries.lastOrNull()?.valueCm
    var selectedEpochDay by remember { mutableLongStateOf(todayEpochDay) }
    val existingForSelectedDay = entries.firstOrNull { it.epochDay == selectedEpochDay }
    var text by remember(selectedEpochDay) {
        mutableStateOf((existingForSelectedDay?.valueCm ?: latestValue)?.let(Format::kg) ?: "")
    }
    var error by remember(selectedEpochDay) { mutableStateOf<String?>(null) }
    var datePickerOpen by remember { mutableStateOf(false) }

    if (datePickerOpen) {
        val todayDate = LocalDate.ofEpochDay(todayEpochDay)
        val todayUtcMillis = todayDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val selectedUtcMillis = LocalDate.ofEpochDay(selectedEpochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtcMillis
                override fun isSelectableYear(year: Int): Boolean = year <= todayDate.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                            if (picked <= todayEpochDay) {
                                selectedEpochDay = picked
                            }
                        }
                        datePickerOpen = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("ตกลง") }
            },
            dismissButton = {
                TextButton(
                    onClick = { datePickerOpen = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("ยกเลิก") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("บันทึก${type.label}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { datePickerOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    val dateLabel = ThaiDates.fullDate(epochDayToMillis(selectedEpochDay))
                    Text(if (selectedEpochDay == todayEpochDay) "วันนี้ ($dateLabel)" else dateLabel)
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { next ->
                        if (isAcceptableMeasurementText(next)) {
                            text = next
                            error = null
                        }
                    },
                    label = { Text("${type.label} (cm)") },
                    placeholder = { Text("เช่น 83.5") },
                    suffix = { Text("cm") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } }
                        ?: if (existingForSelectedDay != null) {
                            {
                                val day = if (selectedEpochDay == todayEpochDay) "วันนี้" else "วันที่เลือก"
                                Text("มีข้อมูล${day}แล้ว (${Format.kg(existingForSelectedDay.valueCm)} cm) · บันทึกเพื่อแทนที่")
                            }
                        } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val (parsed, msg) = validateMeasurementCm(text)
                    if (parsed != null) {
                        onConfirm(selectedEpochDay, parsed)
                        onDismiss()
                    } else {
                        error = msg
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("บันทึก") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("ยกเลิก") }
        },
    )
}

@Composable
private fun EditMeasurementDialog(
    type: MeasurementType,
    entry: BodyMeasurement,
    onConfirm: (Double) -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(entry) { mutableStateOf(Format.kg(entry.valueCm)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("แก้ไข${type.label}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    ThaiDates.fullDate(epochDayToMillis(entry.epochDay)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { next ->
                        if (isAcceptableMeasurementText(next)) {
                            text = next
                            error = null
                        }
                    },
                    label = { Text("${type.label} (cm)") },
                    suffix = { Text("cm") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = onRequestDelete,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("ลบรายการนี้", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val (parsed, msg) = validateMeasurementCm(text)
                    if (parsed != null) {
                        onConfirm(parsed)
                    } else {
                        error = msg
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("บันทึก") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("ยกเลิก") }
        },
    )
}

private fun isAcceptableMeasurementText(text: String): Boolean =
    text.length <= 6 && text.all { it.isDigit() || it == '.' || it == ',' }

private fun validateMeasurementCm(text: String): Pair<Double?, String?> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null to "กรุณากรอกค่าที่วัดได้"
    val parsed = trimmed.replace(',', '.').toDoubleOrNull()
    if (parsed == null || !parsed.isFinite() || parsed !in MIN_MEASUREMENT_CM..MAX_MEASUREMENT_CM) {
        return null to "ค่าต้องอยู่ระหว่าง 10–300 cm"
    }
    val rounded = Math.round(parsed * 10.0) / 10.0
    return rounded to null
}

private fun formatSignedCm(delta: Double): String {
    val rounded = Math.round(delta * 10.0) / 10.0
    val normalized = if (rounded == 0.0) 0.0 else rounded
    return when {
        normalized > 0.0 -> "+${Format.kg(normalized)} cm"
        normalized < 0.0 -> "−${Format.kg(abs(normalized))} cm"
        else -> "0 cm"
    }
}
