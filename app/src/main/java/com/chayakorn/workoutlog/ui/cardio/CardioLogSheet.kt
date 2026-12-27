package com.chayakorn.workoutlog.ui.cardio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Rowing
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stairs
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chayakorn.workoutlog.data.CardioIntensity
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.domain.Energy
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.OutlinedButton
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.rememberFullSheetState
import com.chayakorn.workoutlog.ui.theme.CardioColors
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

private const val DEFAULT_DURATION_MINUTES = 30
private const val MIN_DURATION_MINUTES = 1
private const val MAX_DURATION_MINUTES = 600
private const val MAX_DISTANCE_KM = 500.0
private const val MIN_HEART_RATE = 30
private const val MAX_HEART_RATE = 240
private const val MIN_MACHINE_KCAL = 0
private const val MAX_MACHINE_KCAL = 5000

/** ข้อมูลตั้งต้นเมื่อเปิดฟอร์มบันทึกคาร์ดิโอจากการจับเวลา */
data class CardioPrefill(
    val type: CardioType,
    val startedAt: Long,
    val durationSeconds: Int,
)

/** ไอคอนประจำประเภทกิจกรรมคาร์ดิโอ */
fun cardioTypeIcon(type: CardioType): ImageVector = when (type) {
    CardioType.TREADMILL -> Icons.Outlined.Speed
    CardioType.WALK -> Icons.AutoMirrored.Outlined.DirectionsWalk
    CardioType.RUN -> Icons.AutoMirrored.Outlined.DirectionsRun
    CardioType.BIKE -> Icons.AutoMirrored.Outlined.DirectionsBike
    CardioType.ELLIPTICAL -> Icons.Outlined.Loop
    CardioType.ROWING -> Icons.Outlined.Rowing
    CardioType.STAIRS -> Icons.Outlined.Stairs
    CardioType.OTHER -> Icons.Outlined.MoreHoriz
}

/** Bottom Sheet สำหรับบันทึกหรือแก้ไขกิจกรรมคาร์ดิโอ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardioLogSheet(
    initial: CardioLog?,
    bodyWeightKg: Double?,
    onSave: (CardioLog) -> Unit,
    onDismiss: () -> Unit,
    defaultType: CardioType = CardioType.TREADMILL,
    prefill: CardioPrefill? = null,
    onDelete: (() -> Unit)? = null,
    onStartTimer: ((CardioType) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberFullSheetState()
    val zone = remember { ZoneId.systemDefault() }
    val stateKey = initial?.id ?: prefill?.startedAt ?: -1L

    val originalDurationSeconds = initial?.durationSeconds ?: prefill?.durationSeconds
    val initialMinutes = remember(stateKey, originalDurationSeconds) {
        originalDurationSeconds?.let { (it / 60.0).roundToInt().coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES) }
            ?: DEFAULT_DURATION_MINUTES
    }
    val originalStartedAt = initial?.startedAt ?: prefill?.startedAt
    val initialStartZdt = remember(stateKey, originalStartedAt) {
        val millis = originalStartedAt
            ?: (System.currentTimeMillis() - DEFAULT_DURATION_MINUTES * 60_000L)
        Instant.ofEpochMilli(millis).atZone(zone)
    }
    val hasInitialDetails = initial != null && (
        initial.distanceKm != null ||
            initial.avgHeartRate != null ||
            initial.machineKcal != null ||
            initial.note.isNotBlank()
        )

    var selectedType by rememberSaveable(stateKey) {
        mutableStateOf(initial?.type ?: prefill?.type ?: defaultType)
    }
    var durationText by rememberSaveable(stateKey) {
        mutableStateOf(initialMinutes.toString())
    }
    var durationEdited by rememberSaveable(stateKey) { mutableStateOf(false) }
    var selectedIntensity by rememberSaveable(stateKey) {
        mutableStateOf(initial?.intensity ?: CardioIntensity.MODERATE)
    }
    var useJustFinished by rememberSaveable(stateKey) {
        mutableStateOf(initial == null && prefill == null)
    }
    var selectedEpochDay by rememberSaveable(stateKey) {
        mutableLongStateOf(initialStartZdt.toLocalDate().toEpochDay())
    }
    var selectedHour by rememberSaveable(stateKey) {
        mutableIntStateOf(initialStartZdt.hour)
    }
    var selectedMinute by rememberSaveable(stateKey) {
        mutableIntStateOf(initialStartZdt.minute)
    }
    var timeEdited by rememberSaveable(stateKey) { mutableStateOf(false) }

    var showDetails by rememberSaveable(stateKey) { mutableStateOf(hasInitialDetails) }
    var distanceText by rememberSaveable(stateKey) {
        mutableStateOf(initial?.distanceKm?.let(Format::kg) ?: "")
    }
    var heartRateText by rememberSaveable(stateKey) {
        mutableStateOf(initial?.avgHeartRate?.toString() ?: "")
    }
    var machineKcalText by rememberSaveable(stateKey) {
        mutableStateOf(initial?.machineKcal?.toString() ?: "")
    }
    var noteText by rememberSaveable(stateKey) {
        mutableStateOf(initial?.note ?: "")
    }

    var durationError by rememberSaveable(stateKey) { mutableStateOf<String?>(null) }
    var timeError by rememberSaveable(stateKey) { mutableStateOf<String?>(null) }
    var distanceError by rememberSaveable(stateKey) { mutableStateOf<String?>(null) }
    var heartRateError by rememberSaveable(stateKey) { mutableStateOf<String?>(null) }
    var machineKcalError by rememberSaveable(stateKey) { mutableStateOf<String?>(null) }

    var datePickerOpen by rememberSaveable(stateKey) { mutableStateOf(false) }
    var timePickerOpen by rememberSaveable(stateKey) { mutableStateOf(false) }
    var confirmDeleteOpen by rememberSaveable(stateKey) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val parsedDurationMinutes = durationText.trim().toIntOrNull()
        ?.takeIf { it in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES }
    val effectiveDurationSeconds = parsedDurationMinutes?.let { mins ->
        if (!durationEdited && originalDurationSeconds != null && mins == initialMinutes) {
            originalDurationSeconds
        } else {
            mins * 60
        }
    }
    val parsedMachineKcalPreview = machineKcalText.trim().toIntOrNull()
        ?.takeIf { it in MIN_MACHINE_KCAL..MAX_MACHINE_KCAL }

    if (confirmDeleteOpen && onDelete != null) {
        ConfirmDialog(
            title = "ลบรายการคาร์ดิโอ?",
            message = "รายการนี้จะถูกลบออกจากประวัติอย่างถาวร",
            confirmLabel = "ลบ",
            destructive = true,
            onConfirm = {
                onDelete()
                onDismiss()
            },
            onDismiss = { confirmDeleteOpen = false },
        )
    }

    if (datePickerOpen) {
        val todayLocal = remember { LocalDate.now(zone) }
        val maxUtcMillis = remember(todayLocal) {
            todayLocal.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val impliedStart = remember(useJustFinished, selectedEpochDay, selectedHour, selectedMinute, effectiveDurationSeconds) {
            if (useJustFinished) {
                val secs = effectiveDurationSeconds ?: (DEFAULT_DURATION_MINUTES * 60)
                Instant.ofEpochMilli(System.currentTimeMillis() - secs * 1_000L).atZone(zone)
            } else {
                LocalDate.ofEpochDay(selectedEpochDay).atTime(selectedHour, selectedMinute).atZone(zone)
            }
        }
        val initialUtcMillis = remember(impliedStart) {
            impliedStart.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= maxUtcMillis
                override fun isSelectableYear(year: Int): Boolean = year <= todayLocal.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val pickedDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            if (useJustFinished) {
                                selectedHour = impliedStart.hour
                                selectedMinute = impliedStart.minute
                                useJustFinished = false
                            }
                            selectedEpochDay = pickedDate.toEpochDay()
                            timeEdited = true
                            timeError = null
                        }
                        datePickerOpen = false
                    },
                ) {
                    Text("ตกลง")
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerOpen = false }) {
                    Text("ยกเลิก")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (timePickerOpen) {
        val impliedStart = remember(useJustFinished, selectedEpochDay, selectedHour, selectedMinute, effectiveDurationSeconds) {
            if (useJustFinished) {
                val secs = effectiveDurationSeconds ?: (DEFAULT_DURATION_MINUTES * 60)
                Instant.ofEpochMilli(System.currentTimeMillis() - secs * 1_000L).atZone(zone)
            } else {
                LocalDate.ofEpochDay(selectedEpochDay).atTime(selectedHour, selectedMinute).atZone(zone)
            }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = impliedStart.hour,
            initialMinute = impliedStart.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { timePickerOpen = false },
            title = { Text("เลือกเวลาเริ่ม") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (useJustFinished) {
                            selectedEpochDay = impliedStart.toLocalDate().toEpochDay()
                            useJustFinished = false
                        }
                        selectedHour = timePickerState.hour
                        selectedMinute = timePickerState.minute
                        timeEdited = true
                        timeError = null
                        timePickerOpen = false
                    },
                ) {
                    Text("ตกลง")
                }
            },
            dismissButton = {
                TextButton(onClick = { timePickerOpen = false }) {
                    Text("ยกเลิก")
                }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = Dimens.ScreenPadding)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ส่วนหัว
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (initial != null) "แก้ไขคาร์ดิโอ" else "บันทึกคาร์ดิโอ",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                )
                if (onDelete != null) {
                    TextButton(
                        onClick = { confirmDeleteOpen = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                    ) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("ลบ", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // ตารางประเภทคาร์ดิโอ 8 ชนิด: ปกติ 4 คอลัมน์ · จอแคบที่ขยายตัวอักษรใช้ 3 คอลัมน์ ชื่อจะได้ไม่ถูกตัดกลางคำ
            val typeColumns = if (LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 270f) 3 else 4
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CardioType.entries.chunked(typeColumns).forEach { rowTypes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowTypes.forEach { type ->
                            CardioTypeTile(
                                type = type,
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(typeColumns - rowTypes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            // ระยะเวลา (นาที)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "ระยะเวลา (นาที)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val current = durationText.trim().toIntOrNull() ?: DEFAULT_DURATION_MINUTES
                            val next = (current - 5).coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
                            durationText = next.toString()
                            durationEdited = true
                            durationError = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CardioColors.Main),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .sizeIn(minWidth = 56.dp, minHeight = 48.dp)
                            .semantics { contentDescription = "ลด 5 นาที" },
                    ) {
                        Text("−5", style = MaterialTheme.typography.labelLarge.tabular())
                    }

                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { input ->
                            if (input.length <= 3 && input.all(Char::isDigit)) {
                                durationText = input
                                durationEdited = true
                                durationError = null
                            }
                        },
                        singleLine = true,
                        isError = durationError != null,
                        supportingText = durationError?.let { msg -> { Text(msg) } },
                        suffix = { Text("นาที") },
                        textStyle = LocalTextStyle.current.tabular().copy(textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.weight(1f),
                    )

                    OutlinedButton(
                        onClick = {
                            val current = durationText.trim().toIntOrNull() ?: DEFAULT_DURATION_MINUTES
                            val next = (current + 5).coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
                            durationText = next.toString()
                            durationEdited = true
                            durationError = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CardioColors.Main),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .sizeIn(minWidth = 56.dp, minHeight = 48.dp)
                            .semantics { contentDescription = "เพิ่ม 5 นาที" },
                    ) {
                        Text("+5", style = MaterialTheme.typography.labelLarge.tabular())
                    }
                }
            }

            // ความหนัก 3 ระดับ
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "ความหนัก",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    CardioIntensity.entries.forEachIndexed { index, intensity ->
                        SegmentedButton(
                            selected = selectedIntensity == intensity,
                            onClick = { selectedIntensity = intensity },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = CardioIntensity.entries.size,
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = CardioColors.Container,
                                activeContentColor = CardioColors.Main,
                                activeBorderColor = CardioColors.Main,
                            ),
                            label = {
                                Text(
                                    intensity.displayName,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }

            // วันและเวลาเริ่ม
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "วันและเวลาเริ่ม",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                val dateLabel = if (useJustFinished) {
                    "เพิ่งเสร็จ"
                } else {
                    val pickedDate = LocalDate.ofEpochDay(selectedEpochDay)
                    val pickedMillis = pickedDate.atStartOfDay(zone).toInstant().toEpochMilli()
                    val short = ThaiDates.shortDate(pickedMillis, zone)
                    if (pickedDate.year != LocalDate.now(zone).year) "$short ${pickedDate.year}" else short
                }
                val timeLabel = if (useJustFinished) {
                    "เลือกเวลา"
                } else {
                    String.format(Locale.ROOT, "%02d:%02d", selectedHour, selectedMinute)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PickerFieldChip(
                        icon = Icons.Outlined.CalendarToday,
                        text = dateLabel,
                        isError = timeError != null,
                        onClick = { datePickerOpen = true },
                        modifier = Modifier.weight(1f),
                    )
                    PickerFieldChip(
                        icon = Icons.Outlined.Schedule,
                        text = timeLabel,
                        isError = timeError != null,
                        onClick = { timePickerOpen = true },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (timeError != null) {
                    Text(
                        text = timeError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }
            }

            // รายละเอียดเพิ่มเติม (ไม่บังคับ)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showDetails = !showDetails }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "รายละเอียดเพิ่มเติม",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = if (showDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(visible = showDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = distanceText,
                            onValueChange = { input ->
                                if (input.length <= 6 && input.all { it.isDigit() || it == '.' || it == ',' }) {
                                    distanceText = input
                                    distanceError = null
                                }
                            },
                            label = { Text("ระยะทาง (km)") },
                            placeholder = { Text("เช่น 3.5") },
                            suffix = { Text("km") },
                            singleLine = true,
                            isError = distanceError != null,
                            supportingText = distanceError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = heartRateText,
                            onValueChange = { input ->
                                if (input.length <= 3 && input.all(Char::isDigit)) {
                                    heartRateText = input
                                    heartRateError = null
                                }
                            },
                            label = { Text("ชีพจรเฉลี่ย (bpm)") },
                            placeholder = { Text("เช่น 135") },
                            suffix = { Text("bpm") },
                            singleLine = true,
                            isError = heartRateError != null,
                            supportingText = heartRateError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = machineKcalText,
                            onValueChange = { input ->
                                if (input.length <= 4 && input.all(Char::isDigit)) {
                                    machineKcalText = input
                                    machineKcalError = null
                                }
                            },
                            label = { Text("แคลอรีจากหน้าเครื่อง (kcal)") },
                            placeholder = { Text("ไม่บังคับ") },
                            suffix = { Text("kcal") },
                            singleLine = true,
                            isError = machineKcalError != null,
                            supportingText = machineKcalError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("โน้ต") },
                            placeholder = { Text("เช่น ความชัน 8% ความเร็ว 5.5") },
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // แถบแสดงแคลอรีสด
            LiveKcalBanner(
                type = selectedType,
                intensity = selectedIntensity,
                durationSeconds = effectiveDurationSeconds,
                machineKcal = parsedMachineKcalPreview,
                bodyWeightKg = bodyWeightKg,
            )

            // ปุ่มบันทึก (+ ปุ่มจับเวลาแทนเมื่อเป็นรายการใหม่ไม่มี prefill)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (saving) return@Button
                        var valid = true

                        val mins = durationText.trim().toIntOrNull()
                        if (mins == null || mins !in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES) {
                            durationError = "ระบุระยะเวลา 1–600 นาที"
                            valid = false
                        } else {
                            durationError = null
                        }

                        val distTrim = distanceText.trim()
                        val parsedDistance: Double? = if (distTrim.isEmpty()) {
                            distanceError = null
                            null
                        } else {
                            val v = distTrim.replace(',', '.').toDoubleOrNull()
                            if (v == null || !v.isFinite() || v <= 0.0 || v > MAX_DISTANCE_KM) {
                                distanceError = "ระยะทางต้องมากกว่า 0 และไม่เกิน 500 km"
                                showDetails = true
                                valid = false
                                null
                            } else {
                                distanceError = null
                                v
                            }
                        }

                        val hrTrim = heartRateText.trim()
                        val parsedHr: Int? = if (hrTrim.isEmpty()) {
                            heartRateError = null
                            null
                        } else {
                            val v = hrTrim.toIntOrNull()
                            if (v == null || v !in MIN_HEART_RATE..MAX_HEART_RATE) {
                                heartRateError = "ชีพจรเฉลี่ยต้องอยู่ระหว่าง 30–240 bpm"
                                showDetails = true
                                valid = false
                                null
                            } else {
                                heartRateError = null
                                v
                            }
                        }

                        val kcalTrim = machineKcalText.trim()
                        val parsedKcal: Int? = if (kcalTrim.isEmpty()) {
                            machineKcalError = null
                            null
                        } else {
                            val v = kcalTrim.toIntOrNull()
                            if (v == null || v !in MIN_MACHINE_KCAL..MAX_MACHINE_KCAL) {
                                machineKcalError = "แคลอรีต้องอยู่ระหว่าง 0–5,000 kcal"
                                showDetails = true
                                valid = false
                                null
                            } else {
                                machineKcalError = null
                                v
                            }
                        }

                        val finalDurationSeconds = if (mins != null && mins in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES) {
                            if (!durationEdited && originalDurationSeconds != null && mins == initialMinutes) {
                                originalDurationSeconds
                            } else {
                                mins * 60
                            }
                        } else {
                            0
                        }

                        val nowMillis = System.currentTimeMillis()
                        val finalStartedAt = when {
                            useJustFinished -> nowMillis - finalDurationSeconds * 1_000L
                            !timeEdited && originalStartedAt != null -> originalStartedAt
                            else -> LocalDate.ofEpochDay(selectedEpochDay)
                                .atTime(selectedHour, selectedMinute)
                                .atZone(zone)
                                .toInstant()
                                .toEpochMilli()
                        }

                        if (!useJustFinished && finalStartedAt > nowMillis) {
                            timeError = "เวลาเริ่มต้องไม่เป็นเวลาในอนาคต"
                            valid = false
                        } else {
                            timeError = null
                        }

                        if (!valid) return@Button

                        saving = true
                        onSave(
                            CardioLog(
                                id = initial?.id ?: 0L,
                                type = selectedType,
                                startedAt = finalStartedAt,
                                durationSeconds = finalDurationSeconds,
                                intensity = selectedIntensity,
                                distanceKm = parsedDistance,
                                avgHeartRate = parsedHr,
                                machineKcal = parsedKcal,
                                note = noteText.trim(),
                                loggedAt = initial?.loggedAt ?: nowMillis,
                            )
                        )
                        onDismiss()
                    },
                    enabled = !saving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardioColors.Main,
                        contentColor = CardioColors.OnMain,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                ) {
                    Text("บันทึก", style = MaterialTheme.typography.labelLarge)
                }

                if (onStartTimer != null && initial == null && prefill == null) {
                    OutlinedButton(
                        onClick = {
                            if (saving) return@OutlinedButton
                            saving = true
                            onStartTimer(selectedType)
                            onDismiss()
                        },
                        enabled = !saving,
                        border = BorderStroke(1.dp, CardioColors.Main.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CardioColors.Main),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("จับเวลาแทน", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardioTypeTile(
    type: CardioType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (selected) CardioColors.Container else colors.surfaceContainerHigh,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) CardioColors.Main else colors.outline,
        ),
        modifier = modifier
            .heightIn(min = 68.dp)
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = cardioTypeIcon(type),
                contentDescription = null,
                tint = if (selected) CardioColors.Main else colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = type.displayName,
                style = MaterialTheme.typography.labelSmall.copy(
                    lineHeight = 15.sp,
                    letterSpacing = 0.sp,
                ),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) CardioColors.Main else colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PickerFieldChip(
    icon: ImageVector,
    text: String,
    isError: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = colors.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (isError) colors.error else colors.outline,
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isError) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LiveKcalBanner(
    type: CardioType,
    intensity: CardioIntensity,
    durationSeconds: Int?,
    machineKcal: Int?,
    bodyWeightKg: Double?,
) {
    val colors = MaterialTheme.colorScheme
    val message = when {
        machineKcal != null -> "จากหน้าเครื่อง ${Format.grouped(machineKcal.toLong())} kcal"
        bodyWeightKg == null -> "บันทึกน้ำหนักตัวก่อน เพื่อให้แอปประมาณแคลอรี"
        durationSeconds != null -> {
            val kcal = Energy.cardioKcal(
                log = CardioLog(
                    type = type,
                    startedAt = 0L,
                    durationSeconds = durationSeconds,
                    intensity = intensity,
                    machineKcal = null,
                ),
                weightKg = bodyWeightKg,
            )
            if (kcal != null) {
                "แอปประมาณให้ ~${Format.grouped(kcal.roundToInt().toLong())} kcal"
            } else {
                "บันทึกน้ำหนักตัวก่อน เพื่อให้แอปประมาณแคลอรี"
            }
        }
        else -> "ระบุระยะเวลาเพื่อประมาณแคลอรี"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardioColors.Container.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, CardioColors.Main.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = CardioColors.Main,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = colors.onSurface,
            )
        }
    }
}
