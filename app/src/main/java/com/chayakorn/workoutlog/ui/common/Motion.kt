package com.chayakorn.workoutlog.ui.common

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.random.Random

/** ตรวจว่าผู้ใช้ปิดแอนิเมชันของระบบหรือไม่ (ANIMATOR_DURATION_SCALE == 0) */
fun isReducedMotionEnabled(context: Context): Boolean =
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isReducedMotionEnabled(context) }
}

/** ตัวเลขที่วิ่งนับขึ้นจาก 0 เมื่อแสดงครั้งแรก (~600ms) และเคารพ reduced motion */
@Composable
fun AnimatedNumberText(
    targetValue: Double,
    formatter: (Double) -> String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    durationMillis: Int = 600,
) {
    val reducedMotion = rememberReducedMotion()
    var animStart by remember { mutableDoubleStateOf(0.0) }
    var lastRendered by remember { mutableDoubleStateOf(0.0) }
    val animProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(targetValue, reducedMotion) {
        if (reducedMotion) {
            animStart = targetValue
            animProgress.snapTo(1f)
        } else {
            animStart = lastRendered
            if (animStart != targetValue) {
                animProgress.snapTo(0f)
                animProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
                )
                animStart = targetValue
            } else {
                animProgress.snapTo(1f)
            }
        }
    }

    val displayValue = if (reducedMotion) {
        targetValue
    } else {
        animStart + (targetValue - animStart) * animProgress.value
    }
    lastRendered = displayValue

    Text(
        text = formatter(displayValue),
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = overflow,
    )
}

@Composable
fun AnimatedNumberText(
    targetValue: Int,
    modifier: Modifier = Modifier,
    formatter: (Int) -> String = { it.toString() },
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    durationMillis: Int = 600,
) {
    AnimatedNumberText(
        targetValue = targetValue.toDouble(),
        formatter = { formatter(it.roundToInt()) },
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = overflow,
        durationMillis = durationMillis,
    )
}

private data class ConfettiParticle(
    val startX: Float,
    val startY: Float,
    val vx: Float,
    val vy: Float,
    val widthDp: Float,
    val heightDp: Float,
    val initialAngle: Float,
    val spinDegPerSec: Float,
    val colorIndex: Int,
)

/** เอฟเฟกต์ Confetti สั้นๆ (~1.5 วิ) ครั้งเดียวเมื่อมี PR ใหม่ (วาดด้วย Canvas ล้วน) */
@Composable
fun ConfettiBurst(modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) return

    var finished by rememberSaveable { mutableStateOf(false) }
    if (finished) return

    val colors = MaterialTheme.colorScheme
    val palette = remember(colors.primary, colors.secondary) {
        listOf(colors.primary, colors.secondary, Color.White)
    }
    val particles = remember {
        val rng = Random(2026)
        List(48) {
            ConfettiParticle(
                startX = 0.18f + rng.nextFloat() * 0.64f,
                startY = 0.04f + rng.nextFloat() * 0.12f,
                vx = (rng.nextFloat() - 0.5f) * 0.9f,
                vy = -0.55f + rng.nextFloat() * 0.35f,
                widthDp = 6f + rng.nextFloat() * 5f,
                heightDp = 4f + rng.nextFloat() * 6f,
                initialAngle = rng.nextFloat() * 360f,
                spinDegPerSec = (rng.nextFloat() - 0.5f) * 720f,
                colorIndex = rng.nextInt(3),
            )
        }
    }

    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1500, easing = LinearEasing),
        )
        finished = true
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progress.value
        val tSec = p * 1.5f
        val gravity = 1.35f
        val alpha = if (p > 0.7f) (1f - (p - 0.7f) / 0.3f).coerceIn(0f, 1f) else 1f
        if (alpha <= 0f) return@Canvas

        particles.forEach { particle ->
            val px = (particle.startX + particle.vx * tSec) * size.width
            val py = (particle.startY + particle.vy * tSec + 0.5f * gravity * tSec * tSec) * size.height
            if (py > size.height + 40f || px < -40f || px > size.width + 40f) return@forEach

            val w = particle.widthDp.dp.toPx()
            val h = particle.heightDp.dp.toPx()
            val angle = particle.initialAngle + particle.spinDegPerSec * tSec
            val particleColor = palette[particle.colorIndex].copy(alpha = alpha)

            rotate(degrees = angle, pivot = Offset(px, py)) {
                drawRoundRect(
                    color = particleColor,
                    topLeft = Offset(px - w / 2f, py - h / 2f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
    }
}
