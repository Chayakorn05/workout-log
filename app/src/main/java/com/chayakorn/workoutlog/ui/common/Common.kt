package com.chayakorn.workoutlog.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                maxLines = 2,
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
                maxLines = 2,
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
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(message)
            }
        },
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
        return "${fullDayName(date.dayOfWeek)} ${shortDate(millis, zone)}"
    }

    /** ชื่อวันภาษาไทยเต็ม เช่น "จันทร์", "ศุกร์" */
    fun fullDayName(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "จันทร์"
        DayOfWeek.TUESDAY -> "อังคาร"
        DayOfWeek.WEDNESDAY -> "พุธ"
        DayOfWeek.THURSDAY -> "พฤหัสบดี"
        DayOfWeek.FRIDAY -> "ศุกร์"
        DayOfWeek.SATURDAY -> "เสาร์"
        DayOfWeek.SUNDAY -> "อาทิตย์"
    }

    private val dayAndFullMonthFormatter = DateTimeFormatter.ofPattern("d MMMM", thai)

    /** ชื่อวันภาษาไทย + วันที่ + ชื่อเดือนเต็ม เช่น "ศุกร์ 25 ธันวาคม" */
    fun dayNameAndMonthDay(date: LocalDate): String =
        "${fullDayName(date.dayOfWeek)} ${dayAndFullMonthFormatter.format(date)}"
}

/**
 * ชิปตัวเลือกแบบขยายความสูงตามตัวอักษรอัตโนมัติ (heightIn(min = 32.dp))
 * ใช้แทน FilterChip เพื่อไม่ให้ตัวอักษรถูกตัดบน–ล่างเมื่อปรับ fontScale ใหญ่
 */
@Composable
fun WorkoutFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectable: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    selectedBorderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
    labelStyle: TextStyle = MaterialTheme.typography.labelLarge,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val bg = if (selected) selectedContainerColor else containerColor
    val fgBase = if (selected) selectedLabelColor else labelColor
    val fg = if (enabled) fgBase else fgBase.copy(alpha = 0.38f)
    val borderBase = if (selected) selectedBorderColor else borderColor
    val border = if (enabled) borderBase else borderBase.copy(alpha = 0.38f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 32.dp)
            .semantics {
                if (selectable) {
                    this.selected = selected
                } else {
                    this.role = Role.Button
                }
            },
        shape = RoundedCornerShape(8.dp),
        color = bg,
        contentColor = fg,
        border = BorderStroke(1.dp, border),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (trailingIcon == null) {
                // ห้ามใส่ weight ตรงนี้: ในแถวที่เลื่อนข้างได้ความกว้างไม่จำกัด ข้อความจะกว้าง 0 และหายไป
                Text(
                    text = label,
                    style = labelStyle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = label,
                        style = labelStyle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    trailingIcon()
                }
            }
        }
    }
}

/**
 * แสดงตัวเลขคู่กับหน่วย (เช่น "371.2k" + " kg") ด้วย custom Layout (ไม่ใช้ SubcomposeLayout):
 * ถ้ากว้างพอจะวางบรรทัดเดียวกันชิดฐานล่าง; ถ้าไม่พอจะย้ายหน่วยลงบรรทัดใหม่โดยคำนวณ intrinsic height ได้ถูกต้อง
 */
@Composable
fun ResponsiveValueUnit(
    unit: String,
    unitStyle: TextStyle,
    modifier: Modifier = Modifier,
    unitColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    unitBottomPadding: Dp = 3.dp,
    unitSpacing: Dp = 0.dp,
    valueContent: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val trimmedUnit = unit.trimStart()
    val effectiveSpacing = if (unitSpacing > 0.dp) unitSpacing else if (unit.startsWith(" ")) 4.dp else 0.dp
    val gapPx = with(density) { effectiveSpacing.roundToPx() }
    val bottomPadPx = with(density) { unitBottomPadding.roundToPx() }

    val measurePolicy = remember(gapPx, bottomPadPx) {
        object : MeasurePolicy {
            override fun MeasureScope.measure(
                measurables: List<Measurable>,
                constraints: Constraints,
            ): MeasureResult {
                val valueMeasurable = measurables[0]
                val unitMeasurable = measurables[1]
                val unitNaturalW = unitMeasurable.maxIntrinsicWidth(Constraints.Infinity)
                val valueNaturalW = valueMeasurable.maxIntrinsicWidth(Constraints.Infinity)
                val fitsSameLine = !constraints.hasBoundedWidth ||
                    (valueNaturalW + gapPx + unitNaturalW <= constraints.maxWidth)

                val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                return if (fitsSameLine) {
                    val unitPlaceable = unitMeasurable.measure(looseConstraints)
                    val valueMaxW = if (constraints.hasBoundedWidth) {
                        (constraints.maxWidth - gapPx - unitPlaceable.width).coerceAtLeast(0)
                    } else {
                        Constraints.Infinity
                    }
                    val valuePlaceable = valueMeasurable.measure(looseConstraints.copy(maxWidth = valueMaxW))
                    val width = (valuePlaceable.width + gapPx + unitPlaceable.width)
                        .coerceIn(constraints.minWidth, constraints.maxWidth)
                    val height = maxOf(valuePlaceable.height, unitPlaceable.height + bottomPadPx)
                        .coerceIn(constraints.minHeight, constraints.maxHeight)
                    layout(width, height) {
                        valuePlaceable.placeRelative(0, height - valuePlaceable.height)
                        unitPlaceable.placeRelative(
                            valuePlaceable.width + gapPx,
                            height - unitPlaceable.height - bottomPadPx,
                        )
                    }
                } else {
                    val valuePlaceable = valueMeasurable.measure(looseConstraints)
                    val unitPlaceable = unitMeasurable.measure(looseConstraints)
                    val width = maxOf(valuePlaceable.width, unitPlaceable.width)
                        .coerceIn(constraints.minWidth, constraints.maxWidth)
                    val height = (valuePlaceable.height + unitPlaceable.height)
                        .coerceIn(constraints.minHeight, constraints.maxHeight)
                    layout(width, height) {
                        valuePlaceable.placeRelative(0, 0)
                        unitPlaceable.placeRelative(0, valuePlaceable.height)
                    }
                }
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int,
            ): Int = maxOf(
                measurables[0].minIntrinsicWidth(height),
                measurables[1].minIntrinsicWidth(height),
            )

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int,
            ): Int = measurables[0].maxIntrinsicWidth(height) + gapPx + measurables[1].maxIntrinsicWidth(height)

            override fun IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int,
            ): Int {
                val valueM = measurables[0]
                val unitM = measurables[1]
                val unitW = unitM.maxIntrinsicWidth(Constraints.Infinity)
                val valueW = valueM.maxIntrinsicWidth(Constraints.Infinity)
                return if (width == Constraints.Infinity || valueW + gapPx + unitW <= width) {
                    val valueMaxW = if (width == Constraints.Infinity) {
                        Constraints.Infinity
                    } else {
                        (width - gapPx - unitW).coerceAtLeast(0)
                    }
                    maxOf(valueM.minIntrinsicHeight(valueMaxW), unitM.minIntrinsicHeight(unitW) + bottomPadPx)
                } else {
                    valueM.minIntrinsicHeight(width) + unitM.minIntrinsicHeight(width)
                }
            }

            override fun IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int,
            ): Int {
                val valueM = measurables[0]
                val unitM = measurables[1]
                val unitW = unitM.maxIntrinsicWidth(Constraints.Infinity)
                val valueW = valueM.maxIntrinsicWidth(Constraints.Infinity)
                return if (width == Constraints.Infinity || valueW + gapPx + unitW <= width) {
                    val valueMaxW = if (width == Constraints.Infinity) {
                        Constraints.Infinity
                    } else {
                        (width - gapPx - unitW).coerceAtLeast(0)
                    }
                    maxOf(valueM.maxIntrinsicHeight(valueMaxW), unitM.maxIntrinsicHeight(unitW) + bottomPadPx)
                } else {
                    valueM.maxIntrinsicHeight(width) + unitM.maxIntrinsicHeight(width)
                }
            }
        }
    }

    Layout(
        content = {
            Box { valueContent() }
            Text(
                text = trimmedUnit,
                style = unitStyle,
                color = unitColor,
                maxLines = 1,
                softWrap = false,
            )
        },
        modifier = modifier,
        measurePolicy = measurePolicy,
    )
}
