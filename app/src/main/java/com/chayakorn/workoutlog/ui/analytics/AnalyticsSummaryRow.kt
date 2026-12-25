package com.chayakorn.workoutlog.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.domain.AnalyticsSummary
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.ui.common.AnimatedNumberText
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.tabular
import java.util.Locale
import kotlin.math.abs

/** แถวสรุปภาพรวมตามช่วงเวลาที่เลือก: จำนวนรอบซ้อม, Volume รวม และจำนวน PR */
@Composable
fun AnalyticsSummaryRow(
    summary: AnalyticsSummary,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val valueStyle = MaterialTheme.typography.titleLarge.tabular().copy(fontWeight = FontWeight.Bold)
    val subStyle = MaterialTheme.typography.labelSmall.tabular()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SummaryBentoTile(
            label = "ซ้อม",
            modifier = Modifier.weight(1f).fillMaxHeight(),
            valueContent = {
                AnimatedNumberText(
                    targetValue = summary.sessions,
                    style = valueStyle,
                    color = colors.onSurface,
                    maxLines = 1,
                )
            },
            subContent = {
                Text(
                    text = String.format(Locale.US, "%.1f/สัปดาห์", summary.avgPerWeek),
                    style = subStyle,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )

        SummaryBentoTile(
            label = "Volume",
            modifier = Modifier.weight(1f).fillMaxHeight(),
            valueContent = {
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedNumberText(
                        targetValue = summary.volumeKg,
                        formatter = Format::compact,
                        style = valueStyle,
                        color = colors.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = " kg",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            },
            subContent = {
                summary.volumeChangePercent?.let { pct ->
                    val rounded = Math.round(pct)
                    val pctText = when {
                        rounded > 0 -> "+$rounded%"
                        rounded < 0 -> "−${abs(rounded)}%"
                        else -> "0%"
                    }
                    Text(
                        text = pctText,
                        style = subStyle,
                        color = if (rounded >= 0) colors.primary else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        )

        SummaryBentoTile(
            label = "PR",
            modifier = Modifier.weight(1f).fillMaxHeight(),
            valueContent = {
                AnimatedNumberText(
                    targetValue = summary.prCount,
                    style = valueStyle,
                    color = colors.primary,
                    maxLines = 1,
                )
            },
            subContent = {
                Text(
                    text = "ครั้ง",
                    style = subStyle,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

@Composable
private fun SummaryBentoTile(
    label: String,
    modifier: Modifier = Modifier,
    valueContent: @Composable () -> Unit,
    subContent: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    WorkoutCard(
        modifier = modifier,
        containerColor = colors.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                valueContent()
            }
            subContent()
        }
    }
}
