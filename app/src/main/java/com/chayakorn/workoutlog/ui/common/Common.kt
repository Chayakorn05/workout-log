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
import java.text.SimpleDateFormat
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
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
    private val thai = Locale("th", "TH")

    fun dayAndTime(millis: Long): String = SimpleDateFormat("EEE d MMM yyyy · HH:mm", thai).format(Date(millis))

    fun fullDate(millis: Long): String = SimpleDateFormat("EEEE d MMMM yyyy", thai).format(Date(millis))

    fun time(millis: Long): String = SimpleDateFormat("HH:mm", thai).format(Date(millis))

    fun month(month: YearMonth): String {
        val millis = month.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return SimpleDateFormat("MMMM yyyy", thai).format(Date(millis))
    }
}
