package com.chayakorn.workoutlog.ui.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.NamedRecord
import com.chayakorn.workoutlog.domain.Recommendation
import com.chayakorn.workoutlog.domain.RecordType
import com.chayakorn.workoutlog.domain.SessionSummary
import com.chayakorn.workoutlog.ui.theme.Dimens

/** หน้า Workout Summary (requirement ข้อ 3.3) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(onDone: () -> Unit, viewModel: SummaryViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("สรุปการซ้อม") }) },
        bottomBar = {
            Button(
                onClick = onDone,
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
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("เวลาซ้อม", Format.duration(s.durationMillis), "", Modifier.weight(1f))
                StatCard("Volume", Format.kg(Math.round(s.totalVolumeKg).toDouble()), "kg", Modifier.weight(1f))
                StatCard("Working Sets", s.workingSets.toString(), "", Modifier.weight(1f))
            }
        }

        item { SectionTitle("สถิติใหม่ (New PR)") }
        if (s.records.isEmpty()) {
            item { MutedText("รอบนี้ยังไม่มี PR ใหม่ (PR นับเมื่อทำได้ดีกว่ารอบก่อนๆ ของท่านั้น)") }
        } else {
            items(s.records) { RecordRow(it) }
        }

        item { SectionTitle("คำแนะนำรอบถัดไป") }
        if (s.recommendations.isEmpty()) {
            item { MutedText("ไม่มีท่าจากตารางฝึกในรอบนี้") }
        } else {
            items(s.recommendations) { RecommendationRow(it) }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, style = MaterialTheme.typography.titleLarge)
                if (unit.isNotEmpty()) {
                    Text(
                        " $unit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun RecordRow(item: NamedRecord) {
    val r = item.record
    val (what, unit) = when (r.type) {
        RecordType.MAX_WEIGHT -> "น้ำหนักสูงสุด" to "kg"
        RecordType.E1RM -> "e1RM" to "kg"
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(item.exerciseName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "$what ${Format.kg(r.previousValue)} → ${Format.kg(r.newValue)} $unit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun RecommendationRow(item: Recommendation) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (item.isIncrease) Icons.AutoMirrored.Outlined.TrendingUp else Icons.Outlined.Remove,
                contentDescription = null,
                tint = if (item.isIncrease) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(item.exerciseName, style = MaterialTheme.typography.titleMedium)
                Text(
                    item.message ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.isIncrease) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
