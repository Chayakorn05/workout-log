package com.chayakorn.workoutlog.ui.summary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.chayakorn.workoutlog.ui.common.AnimatedNumberText
import com.chayakorn.workoutlog.ui.common.ConfettiBurst
import com.chayakorn.workoutlog.ui.common.ResponsiveValueUnit
import com.chayakorn.workoutlog.ui.common.SessionNotesField
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.common.rememberReducedMotion
import com.chayakorn.workoutlog.ui.common.workoutTopBarColors
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlin.math.abs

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
                    .heightIn(min = Dimens.BigButtonHeight),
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
            else -> Box(
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding()
                    .fillMaxSize(),
            ) {
                SummaryContent(
                    s = s,
                    missingRirSets = state.missingRirSets,
                    onRirChange = viewModel::onRirChange,
                    notes = state.notes,
                    onNotesChange = viewModel::onNotesChange,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!s.isDeload && s.records.isNotEmpty()) {
                    ConfettiBurst(Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun SummaryContent(
    s: SessionSummary,
    missingRirSets: List<MissingRirSet>,
    onRirChange: (Long, Double?) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        item {
            SummaryHeader(
                routineName = s.routineName,
                durationMillis = s.durationMillis,
                hasPr = !s.isDeload && s.records.isNotEmpty(),
                isDeload = s.isDeload,
            )
        }

        if (!s.isDeload && s.records.isNotEmpty()) {
            item { NewPrCard(records = s.records) }
        }

        item {
            StatsBentoGrid(s = s)
        }

        if (missingRirSets.isNotEmpty()) {
            item(key = "missing_rir") {
                MissingRirCard(
                    sets = missingRirSets,
                    onRirChange = onRirChange,
                )
            }
        }

        if (!s.isDeload) {
            item {
                NextSessionCard(recommendations = s.recommendations)
            }
        }

        item(key = "session_notes") {
            SummaryNotesCard(
                initialNotes = notes,
                onNotesChange = onNotesChange,
            )
        }
    }
}

private val RIR_OPTIONS = listOf(
    "0" to 0.0,
    "1" to 1.0,
    "2" to 2.0,
    "3+" to 3.0,
)

/** การ์ดแจ้งเตือนและให้ใส่ RIR สำหรับเซ็ตที่ยังไม่ได้ระบุ (แสดงรวมถึงรอบ deload เพราะ Effective Sets นับรอบ deload ด้วย) */
@Composable
private fun MissingRirCard(
    sets: List<MissingRirSet>,
    onRirChange: (Long, Double?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(false) }
    val remaining = sets.count { it.rir == null }

    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (remaining == 0) "ใส่ RIR ครบแล้ว" else "ยังไม่ได้ใส่ RIR $remaining เซ็ต",
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        color = if (remaining == 0) colors.primary else colors.onSurface,
                    )
                    Text(
                        text = "เซ็ตที่ไม่มี RIR จะไม่นับเป็น Effective Set ในสถิติต่อกล้ามเนื้อ",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        when {
                            expanded -> "ซ่อน"
                            remaining == 0 -> "แก้ไข"
                            else -> "ใส่ RIR"
                        },
                    )
                }
            }

            if (expanded) {
                sets.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.exerciseName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "เซ็ต ${item.setNumber} · ${Format.kg(item.weightKg)} kg × ${item.reps}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RIR_OPTIONS.forEach { (label, value) ->
                                val isSelected = item.rir == value
                                Surface(
                                    onClick = { onRirChange(item.id, if (isSelected) null else value) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) colors.secondary else colors.surfaceContainer,
                                    contentColor = if (isSelected) colors.onSecondary else colors.onSurface,
                                    border = if (isSelected) null else BorderStroke(1.dp, colors.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .semantics {
                                            role = Role.RadioButton
                                            selected = isSelected
                                            contentDescription = "RIR $label เซ็ต ${item.setNumber} ${item.exerciseName}"
                                        },
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.tabular(),
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryNotesCard(
    initialNotes: String,
    onNotesChange: (String) -> Unit,
) {
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "โน้ตของรอบนี้",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SessionNotesField(
                initial = initialNotes,
                onChange = onNotesChange,
            )
        }
    }
}

/** ส่วนหัวสรุปผล: ไอคอนถ้วยรางวัล + "ซ้อมเสร็จแล้ว" + ชื่อตาราง · ระยะเวลา */
@Composable
private fun SummaryHeader(
    routineName: String,
    durationMillis: Long,
    hasPr: Boolean,
    isDeload: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val reducedMotion = rememberReducedMotion()
    val trophyScale = remember { Animatable(1f) }
    LaunchedEffect(hasPr, reducedMotion) {
        if (hasPr && !reducedMotion) {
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

    val subtitle = listOfNotNull(
        routineName.takeIf { it.isNotBlank() },
        Format.duration(durationMillis),
    ).joinToString(" · ")

    WorkoutCard(
        borderColor = colors.primary.copy(alpha = 0.35f),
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
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier
                        .size(30.dp)
                        .graphicsLayer {
                            scaleX = trophyScale.value
                            scaleY = trophyScale.value
                        },
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "ซ้อมเสร็จแล้ว",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                    )
                    if (isDeload) {
                        Surface(
                            color = colors.secondary.copy(alpha = 0.16f),
                            contentColor = colors.secondary,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.secondary.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                "รอบ deload",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** การ์ดไฮไลต์ "PR ใหม่ N ท่า" พร้อมรายการที่ค่อยๆ โผล่ทีละบรรทัด */
@Composable
private fun NewPrCard(records: List<NamedRecord>) {
    val colors = MaterialTheme.colorScheme
    val groups = remember(records) { records.groupBy { it.exerciseName }.toList() }
    val exerciseCount = groups.size

    WorkoutCard(
        containerColor = colors.primaryContainer,
        contentColor = colors.onSurface,
        borderColor = colors.primary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    "PR ใหม่ $exerciseCount ท่า",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onPrimaryContainer,
                )
            }

            groups.forEachIndexed { index, (name, items) ->
                if (index > 0) {
                    HorizontalDivider(color = colors.primary.copy(alpha = 0.25f))
                }
                AnimatedPrItem(exerciseName = name, items = items, index = index)
            }
        }
    }
}

@Composable
private fun AnimatedPrItem(exerciseName: String, items: List<NamedRecord>, index: Int) {
    val reducedMotion = rememberReducedMotion()
    var visible by remember(items) { mutableStateOf(reducedMotion) }
    LaunchedEffect(items, reducedMotion) {
        if (reducedMotion) {
            visible = true
        } else {
            delay(index * 90L)
            visible = true
        }
    }

    val colors = MaterialTheme.colorScheme
    val valueTexts = items.map { item ->
        val r = item.record
        when (r.type) {
            RecordType.MAX_WEIGHT ->
                "น้ำหนักสูงสุด ${Format.kg(r.previousValue)} → ${Format.kg(r.newValue)} kg"
            RecordType.E1RM ->
                "e1RM ${Format.kg(Math.round(r.previousValue * 10) / 10.0)} → ${Format.kg(Math.round(r.newValue * 10) / 10.0)} kg"
            RecordType.REPS -> {
                val label = r.atWeightKg?.takeIf { it > 0.0 }?.let { "ที่ ${Format.kg(it)} kg ทำได้" } ?: "จำนวนครั้ง"
                "$label ${Math.round(r.previousValue)} → ${Math.round(r.newValue)} ครั้ง"
            }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) +
            slideInVertically(tween(260)) { it / 3 } +
            scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    exerciseName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                valueTexts.forEach { valueText ->
                    Text(
                        valueText,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = colors.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

/** ตารางสถิติ 2×2: Volume (+/- %), Working Sets, เวลาซ้อม และจำนวนท่า */
@Composable
private fun StatsBentoGrid(s: SessionSummary) {
    val colors = MaterialTheme.colorScheme
    val changePct = s.volumeChangePercent

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
    ) {
        val statValueStyle = MaterialTheme.typography.headlineSmall.tabular().copy(fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            StatCard(
                label = "Volume",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                valueContent = {
                    ResponsiveValueUnit(
                        unit = "kg",
                        unitStyle = MaterialTheme.typography.bodySmall,
                        unitBottomPadding = 4.dp,
                        unitSpacing = 4.dp,
                    ) {
                        AnimatedNumberText(
                            targetValue = s.totalVolumeKg,
                            formatter = Format::volume,
                            style = statValueStyle,
                            color = colors.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                supportingContent = changePct?.let { pct ->
                    {
                        val rounded = Math.round(pct)
                        val pctText = when {
                            rounded > 0 -> "+$rounded%"
                            rounded < 0 -> "−${abs(rounded)}%"
                            else -> "0%"
                        }
                        Text(
                            "$pctText จากครั้งก่อน",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = if (rounded > 0) colors.primary else colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
            StatCard(
                label = "Working Sets",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                valueContent = {
                    ResponsiveValueUnit(
                        unit = "เซ็ต",
                        unitStyle = MaterialTheme.typography.bodySmall,
                        unitBottomPadding = 4.dp,
                        unitSpacing = 4.dp,
                    ) {
                        AnimatedNumberText(
                            targetValue = s.workingSets,
                            style = statValueStyle,
                            color = colors.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            StatCard(
                label = "เวลาซ้อม",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                valueContent = {
                    Text(
                        Format.duration(s.durationMillis),
                        style = statValueStyle,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            StatCard(
                label = "จำนวนท่า",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                valueContent = {
                    ResponsiveValueUnit(
                        unit = "ท่า",
                        unitStyle = MaterialTheme.typography.bodySmall,
                        unitBottomPadding = 4.dp,
                        unitSpacing = 4.dp,
                    ) {
                        AnimatedNumberText(
                            targetValue = s.exerciseCount,
                            style = statValueStyle,
                            color = colors.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    modifier: Modifier = Modifier,
    supportingContent: (@Composable () -> Unit)? = null,
    valueContent: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                valueContent()
                if (supportingContent != null) {
                    supportingContent()
                }
            }
        }
    }
}

/** การ์ดคำแนะนำ Double Progression สำหรับรอบถัดไป */
@Composable
private fun NextSessionCard(recommendations: List<Recommendation>) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "คำแนะนำรอบหน้า",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            if (recommendations.isEmpty()) {
                Text(
                    "ไม่มีท่าจากตารางฝึกในรอบนี้",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            } else {
                recommendations.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (item.isIncrease) Icons.AutoMirrored.Outlined.TrendingUp else Icons.Outlined.Remove,
                            contentDescription = null,
                            tint = if (item.isIncrease) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.exerciseName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                            )
                            Text(
                                item.message ?: "",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp),
                                color = if (item.isIncrease) colors.primary else colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
