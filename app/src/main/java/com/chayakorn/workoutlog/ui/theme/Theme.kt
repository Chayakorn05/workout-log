package com.chayakorn.workoutlog.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * ธีมมืดเป็นค่าเริ่มต้น (requirement ข้อ 1)
 * คอนทราสต์สูง ตัวอักษรใหญ่กว่าค่าปกติ อ่านง่ายในยิมแม้ตอนเหนื่อย
 */

private val Lime = Color(0xFFB4F05A)
private val LimeDark = Color(0xFF26360C)
private val Teal = Color(0xFF5ED6C4)
private val Background = Color(0xFF0E1013)
private val Surface = Color(0xFF16191E)
private val SurfaceHigh = Color(0xFF20242B)
private val OnSurface = Color(0xFFECEEF1)
private val OnSurfaceMuted = Color(0xFFA3A9B3)
private val Outline = Color(0xFF747B86)

private val WorkoutDarkColors = darkColorScheme(
    primary = Lime,
    onPrimary = Color(0xFF101A00),
    primaryContainer = LimeDark,
    onPrimaryContainer = Lime,
    secondary = Teal,
    onSecondary = Color(0xFF00201C),
    // ใช้เป็นพื้นหลังแท็บที่เลือกอยู่ใน Bottom Navigation
    secondaryContainer = LimeDark,
    onSecondaryContainer = Lime,
    background = Background,
    onBackground = OnSurface,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = OnSurfaceMuted,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = Color(0xFF2A2F37),
    outline = Outline,
    outlineVariant = Color(0xFF2A2F37),
    error = Color(0xFFFF8A80),
)

/** สีประจำคาร์ดิโอ (ฟ้า) แยกจากเวท (เขียว) และ deload (teal) */
object CardioColors {
    val Main = Color(0xFF6CB8FF)
    val OnMain = Color(0xFF04213A)
    val Container = Color(0xFF17344E)
}

/** สีแจ้งเตือน (เหลืองอำพัน) ใช้กับการ์ดเตือนสำรองข้อมูล */
val WarningColor = Color(0xFFFFC46B)
val OnWarningColor = Color(0xFF281900)

private val base = Typography()

/** ขยายตัวอักษรขึ้นจากค่าปกติประมาณ 10–15% และใช้ tabular figures กับสไตล์หัวข้อ/ตัวเลขเด่น */
private val WorkoutTypography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    headlineSmall = base.headlineSmall.copy(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    titleLarge = base.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    titleMedium = base.titleMedium.copy(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontSize = 15.sp, lineHeight = 22.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall = base.bodySmall.copy(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = base.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
)

/** เปิดใช้ Tabular Figures (tnum) เพื่อไม่ให้ตัวเลข/ตัวจับเวลากระตุกเวลาเปลี่ยนค่า */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** ขนาดมาตรฐานที่ใช้ร่วมกันทั้งแอป */
object Dimens {
    val ScreenPadding = 16.dp
    /** ปุ่มหลักขนาดใหญ่ กดง่ายด้วยนิ้วโป้ง */
    val BigButtonHeight = 72.dp
    val CardSpacing = 12.dp
}

@Composable
fun WorkoutTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WorkoutDarkColors, typography = WorkoutTypography, content = content)
}
