package com.chayakorn.workoutlog.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.ui.theme.Dimens

/** แถวตัวกรองกลุ่มกล้ามเนื้อที่ใช้ร่วมกันในคลังท่าและแผ่นเลือกท่า */
@Composable
fun MuscleGroupFilterRow(
    groups: List<MuscleGroup>,
    selected: MuscleGroup?,
    onSelect: (MuscleGroup?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = Dimens.ScreenPadding),
) {
    if (groups.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = colors.surfaceContainerHigh,
        labelColor = colors.onSurfaceVariant,
        selectedContainerColor = colors.primaryContainer,
        selectedLabelColor = colors.onPrimaryContainer,
    )
    LazyRow(
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        item(key = "all") {
            val isSelected = selected == null
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(null) },
                label = { Text("ทั้งหมด", maxLines = 1, softWrap = false) },
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = colors.outlineVariant,
                    selectedBorderColor = colors.primary.copy(alpha = 0.5f),
                ),
            )
        }
        items(groups, key = { it.name }) { group ->
            val isSelected = selected == group
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) null else group) },
                label = { Text(group.thaiLabel(), maxLines = 1, softWrap = false) },
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = colors.outlineVariant,
                    selectedBorderColor = colors.primary.copy(alpha = 0.5f),
                ),
            )
        }
    }
}

internal fun MuscleGroup.thaiLabel(): String = when (this) {
    MuscleGroup.CHEST -> "อก"
    MuscleGroup.BACK -> "หลัง"
    MuscleGroup.SHOULDERS -> "ไหล่"
    MuscleGroup.BICEPS -> "ไบเซ็ป"
    MuscleGroup.TRICEPS -> "ไตรเซ็ป"
    MuscleGroup.QUADS -> "ต้นขาหน้า"
    MuscleGroup.HAMSTRINGS -> "ต้นขาหลัง"
    MuscleGroup.GLUTES -> "ก้น"
    MuscleGroup.ADDUCTORS -> "ขาด้านใน"
    MuscleGroup.CALVES -> "น่อง"
    MuscleGroup.ABS -> "หน้าท้อง"
}
