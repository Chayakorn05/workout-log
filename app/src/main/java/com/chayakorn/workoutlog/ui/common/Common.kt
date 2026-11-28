package com.chayakorn.workoutlog.ui.common

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** ช่องกรอกตัวเลขในฟอร์ม (แป้นตัวเลข) */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    decimal: Boolean = false,
    placeholder: String? = null,
    supportingText: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> if (text.length <= 6 && text.all { it.isDigit() || (decimal && (it == '.' || it == ',')) }) onValueChange(text) },
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = supportingText?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Next,
        ),
        modifier = modifier,
    )
}

/** กล่องยืนยันการกระทำที่ย้อนกลับไม่ได้ (เช่น ลบ) */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } },
    )
}

/** วันเวลาภาษาไทย (ชื่อวัน/เดือนภาษาไทย ปีเป็น ค.ศ. ตามปฏิทินของเครื่อง) */
object ThaiDates {
    private val thai = Locale.forLanguageTag("th-TH")
    private val dayAndTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy · HH:mm", thai)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", thai)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", thai)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", thai)
    private val shortDateTimeFormatter = DateTimeFormatter.ofPattern("d MMM HH:mm", thai)
    private val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", thai)

    fun dayAndTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        dayAndTimeFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun fullDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        fullDateFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun time(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        timeFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun shortDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        shortDateFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun shortDateTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        shortDateTimeFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun month(month: YearMonth, zone: ZoneId = ZoneId.systemDefault()): String =
        monthFormatter.format(month.atDay(1).atStartOfDay(zone))
}
