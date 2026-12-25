package com.chayakorn.workoutlog.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.ui.theme.Dimens
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** ส่วนหัวมาตรฐานของแท็บหลัก: ไม่มีพื้นหลังแยกจากหน้า และจัดการระยะ status bar */
@Composable
fun ScreenHeader(
    overline: String?,
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding()
            .padding(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (overline != null) {
                Text(
                    overline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** ส่วนหัวมาตรฐานของหน้าย่อย: ปุ่มย้อนกลับ + overline + title บนพื้นหลังกลมกลืน */
@Composable
fun SubScreenHeader(
    overline: String?,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding()
            .padding(start = 4.dp, end = Dimens.ScreenPadding, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "กลับ",
                tint = colors.onSurface,
            )
        }
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            if (!overline.isNullOrBlank()) {
                Text(
                    overline,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** สี TopAppBar ของหน้าย่อยให้กลมกลืนกับพื้นหลังหน้า */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun workoutTopBarColors() = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background,
    scrolledContainerColor = MaterialTheme.colorScheme.background,
)

/** การ์ดมาตรฐานกลางของแอป: ข้อความสี onSurface คมชัด, มุมมน 16.dp, ขอบบาง 1.dp */
@Composable
fun WorkoutCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        border = BorderStroke(1.dp, borderColor),
        content = content,
    )
}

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
    private val shortDateYearFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", thai)
    private val shortDateTimeFormatter = DateTimeFormatter.ofPattern("d MMM HH:mm", thai)
    private val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", thai)
    private val shortMonthFormatter = DateTimeFormatter.ofPattern("MMM yyyy", thai)

    fun dayAndTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        dayAndTimeFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun fullDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        fullDateFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun time(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        timeFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun shortDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        shortDateFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** เหมือน [shortDate] แต่ต่อท้ายด้วยปีเมื่อไม่ใช่ปีเดียวกับ [today] (กราฟและสถิติที่ย้อนข้ามปี) */
    fun shortDateWithYear(
        millis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone),
    ): String {
        val date = Instant.ofEpochMilli(millis).atZone(zone)
        return if (date.year == today.year) shortDateFormatter.format(date) else shortDateYearFormatter.format(date)
    }

    fun shortDateTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        shortDateTimeFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun month(month: YearMonth, zone: ZoneId = ZoneId.systemDefault()): String =
        monthFormatter.format(month.atDay(1).atStartOfDay(zone))

    /** ชื่อเดือนย่อภาษาไทย + ปี เช่น "พ.ค. 2026" (ใช้กับแกน x ของกราฟรายเดือน) */
    fun shortMonth(month: YearMonth, zone: ZoneId = ZoneId.systemDefault()): String =
        shortMonthFormatter.format(month.atDay(1).atStartOfDay(zone))

    /** ชื่อวันภาษาไทย + วันที่ย่อ เช่น "ศุกร์ 5 ธ.ค." */
    fun dayAndShortDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val dayName = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "จันทร์"
            DayOfWeek.TUESDAY -> "อังคาร"
            DayOfWeek.WEDNESDAY -> "พุธ"
            DayOfWeek.THURSDAY -> "พฤหัสบดี"
            DayOfWeek.FRIDAY -> "ศุกร์"
            DayOfWeek.SATURDAY -> "เสาร์"
            DayOfWeek.SUNDAY -> "อาทิตย์"
        }
        return "$dayName ${shortDate(millis, zone)}"
    }
}
