package com.chayakorn.workoutlog.ui.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.ui.common.MuscleGroupFilterRow
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular

/** Bottom Sheet เลือกเพิ่มหลายท่าพร้อมกันเข้าตารางฝึก พร้อมค้นหาและกรองกลุ่มกล้ามเนื้อ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    exercises: List<Exercise>,
    onAdd: (List<Long>) -> Unit,
    onCreateExercise: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    var selectedGroupName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedIds by rememberSaveable { mutableStateOf(LongArray(0)) }

    val availableGroups = remember(exercises) {
        val present = exercises.mapTo(HashSet()) { it.primaryGroup }
        MuscleGroup.entries.filter { it in present }
    }
    val selectedGroup = selectedGroupName?.let { name ->
        availableGroups.firstOrNull { it.name == name }
    }
    LaunchedEffect(availableGroups, selectedGroupName) {
        if (selectedGroupName != null && selectedGroup == null) {
            selectedGroupName = null
        }
    }

    val availableIdSet = remember(exercises) { exercises.mapTo(HashSet()) { it.id } }
    val activeSelectedIds = remember(selectedIds, availableIdSet) {
        selectedIds.filter { it in availableIdSet }
    }

    val trimmedQuery = query.trim()
    val filtered = remember(exercises, trimmedQuery, selectedGroup) {
        exercises.filter { ex ->
            (trimmedQuery.isEmpty() ||
                ex.name.contains(trimmedQuery, ignoreCase = true) ||
                ex.targetMuscle.contains(trimmedQuery, ignoreCase = true)) &&
                (selectedGroup == null || ex.primaryGroup == selectedGroup)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            // สูงคงที่ เพื่อไม่ให้แถวตัวกรองเลื่อนหนีนิ้วเมื่อจำนวนท่าที่กรองได้เปลี่ยน
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.ScreenPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "เพิ่มท่าจากคลัง",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onCreateExercise) {
                    Text("สร้างท่าใหม่")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("ค้นหาชื่อท่าหรือกล้ามเนื้อ") },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "ล้างคำค้น",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.outlineVariant,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.ScreenPadding),
            )

            MuscleGroupFilterRow(
                groups = availableGroups,
                selected = selectedGroup,
                onSelect = { selectedGroupName = it?.name },
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = if (exercises.isEmpty()) "ท่าในคลังอยู่ในตารางนี้ครบแล้ว"
                            else "ไม่พบท่าที่ตรงกับเงื่อนไข",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 20.dp),
                        )
                    }
                }
                itemsIndexed(filtered, key = { _, it -> it.id }) { index, ex ->
                    val selectedOrder = activeSelectedIds.indexOf(ex.id)
                    val isSelected = selectedOrder >= 0
                    if (index > 0) {
                        HorizontalDivider(
                            color = colors.outlineVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .toggleable(
                                value = isSelected,
                                role = Role.Checkbox,
                                onValueChange = { checked ->
                                    selectedIds = if (checked) {
                                        (activeSelectedIds + ex.id).distinct().toLongArray()
                                    } else {
                                        activeSelectedIds.filterNot { it == ex.id }.toLongArray()
                                    }
                                },
                            )
                            .padding(horizontal = Dimens.ScreenPadding, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val badgeModifier = if (isSelected) {
                            Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(colors.primary)
                        } else {
                            Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, colors.outline, CircleShape)
                        }
                        Box(modifier = badgeModifier, contentAlignment = Alignment.Center) {
                            if (isSelected) {
                                Text(
                                    text = (selectedOrder + 1).toString(),
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onPrimary,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ex.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (ex.targetMuscle.isNotBlank()) {
                                Text(
                                    text = ex.targetMuscle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val picked = activeSelectedIds
                    selectedIds = LongArray(0)
                    onAdd(picked)
                    onDismiss()
                },
                enabled = activeSelectedIds.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.ScreenPadding)
                    .padding(top = 4.dp)
                    .heightIn(min = 52.dp),
            ) {
                Text(
                    text = if (activeSelectedIds.isEmpty()) "เลือกท่าที่จะเพิ่ม"
                    else "เพิ่ม ${activeSelectedIds.size} ท่า",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}
