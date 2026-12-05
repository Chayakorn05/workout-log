package com.chayakorn.workoutlog.ui.summary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.NamedRecord
import com.chayakorn.workoutlog.domain.Recommendation
import com.chayakorn.workoutlog.domain.RecordType
import com.chayakorn.workoutlog.domain.SessionSummary
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.workoutTopBarColors
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlinx.coroutines.delay

/** หน้า Workout Summary (requirement ข้อ 3.3) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(onDone: () -> Unit, viewModel: SummaryViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("สรุปการซ้อม") }, colors = workoutTopBarColors()) },
        bottomBar = {
            Button(
                onClick = onDone,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(Dimens.ScreenPadding)
                    .fillMaxWidth()
                    .height(Dimens.BigButtonHeight),
            ) { Text("เสร็จสิ้น", style = MaterialTheme.typography.titleLarge) }
        },
    ) { padding ->
        val s = state.summary
        when {
            state.isLoading -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            s == null -> Box(Modifier.padding(padding).fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("ไม่พบรอบการซ้อมนี้", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> SummaryContent(s, Modifier.padding(padding))
        }
    }
}

@Composable
private fun SummaryContent(s: SessionSummary, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        item { SummaryHeader(prCount = s.records.size) }

        item {
            // ใช้ IntrinsicSize.Min + fillMaxHeight เพื่อให้การ์ดทั้ง 3 ช่องสูงเท่ากันเสมอ
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard("เวลาซ้อม", Format.duration(s.durationMillis), "", Modifier.weight(1f).fillMaxHeight())
                StatCard("Volume", Format.volume(s.totalVolumeKg), "kg", Modifier.weight(1f).fillMaxHeight())
                StatCard("Working Sets", s.workingSets.toString(), "", Modifier.weight(1f).fillMaxHeight())
            }
        }

        item { SectionTitle("สถิติใหม่ (New PR)") }
        if (s.records.isEmpty()) {
            item { MutedText("รอบนี้ยังไม่มี PR ใหม่ (PR นับเมื่อทำได้ดีกว่ารอบก่อนๆ ของท่านั้น)") }
        } else {
            itemsIndexed(s.records) { index, record -> AnimatedRecordRow(record, index) }
        }

        item { SectionTitle("คำแนะนำรอบถัดไป") }
        if (s.recommendations.isEmpty()) {
            item { MutedText("ไม่มีท่าจากตารางฝึกในรอบนี้") }
        } else {
            items(s.recommendations) { RecommendationRow(it) }
        }
    }
}

/** ส่วนหัวสรุปผลพร้อมไอคอนถ้วยรางวัล (เด้งเบาๆ ครั้งเดียวเมื่อมี PR) */
@Composable
private fun SummaryHeader(prCount: Int) {
    val colors = MaterialTheme.colorScheme
    val trophyScale = remember { Animatable(1f) }
    LaunchedEffect(prCount) {
        if (prCount > 0) {
            trophyScale.snapTo(0.8f)
            trophyScale.animateTo(
                targetValue = 1.18f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            trophyScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }
    WorkoutCard(
        borderColor = colors.primary.copy(alpha = 0.3f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.16f),
                            colors.surfaceContainerHigh,
                        )
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            scaleX = trophyScale.value
                            scaleY = trophyScale.value
                        },
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    "ซ้อมเสร็จเรียบร้อย!",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                )
                Text(
                    if (prCount > 0) "ทำสถิติใหม่ได้ $prCount รายการในรอบนี้"
                    else "บันทึกผลการซ้อมครบเรียบร้อยแล้ว",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (prCount > 0) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    value,
                    style = MaterialTheme.typography.titleLarge.tabular().copy(fontSize = 20.sp, lineHeight = 26.sp),
                    color = colors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(3.dp))
                    Text(
                        unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))

@Composable
private fun MutedText(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** แสดงรายการ New PR แบบไล่ทีละรายการ (fade + slide + scale) */
@Composable
private fun AnimatedRecordRow(item: NamedRecord, index: Int) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(item) {
        delay(index * 90L)
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(280)) +
            slideInVertically(tween(280)) { it / 3 } +
            scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
    ) {
        RecordRow(item)
    }
}

@Composable
private fun RecordRow(item: NamedRecord) {
    val colors = MaterialTheme.colorScheme
    val r = item.record
    val (what, unit) = when (r.type) {
        RecordType.MAX_WEIGHT -> "น้ำหนักสูงสุด" to "kg"
        RecordType.E1RM -> "e1RM" to "kg"
    }
    WorkoutCard(
        containerColor = colors.primaryContainer,
        contentColor = colors.onSurface,
        borderColor = colors.primary.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = colors.onPrimaryContainer)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(item.exerciseName, style = MaterialTheme.typography.titleMedium)
                Text(
                    // e1RM ปัดเป็นทศนิยม 1 ตำแหน่งให้ตรงกับหน้า Analytics (น้ำหนักจริงแสดงตามที่บันทึก)
                    if (r.type == RecordType.E1RM) {
                        "$what ${Format.kg(Math.round(r.previousValue * 10) / 10.0)} → ${Format.kg(Math.round(r.newValue * 10) / 10.0)} $unit"
                    } else {
                        "$what ${Format.kg(r.previousValue)} → ${Format.kg(r.newValue)} $unit"
                    },
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun RecommendationRow(item: Recommendation) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (item.isIncrease) Icons.AutoMirrored.Outlined.TrendingUp else Icons.Outlined.Remove,
                contentDescription = null,
                tint = if (item.isIncrease) colors.primary else colors.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(item.exerciseName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(
                    item.message ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.isIncrease) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}
