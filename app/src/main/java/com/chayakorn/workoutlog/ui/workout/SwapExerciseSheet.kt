package com.chayakorn.workoutlog.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.domain.ExerciseSuggestions
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular

/** Bottom Sheet สำหรับเลือกสลับท่าหรือเพิ่มท่าใหม่เฉพาะรอบซ้อมนี้ (รวมสร้างท่าใหม่ในแผ่นเดิม) */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SwapExerciseSheet(
    replacingBlock: ExerciseBlockUi?,
    candidates: List<SwapCandidate>,
    /** ชื่อท่าทั้งหมดในคลัง (รวมที่ซ่อน) null = ยังโหลดไม่เสร็จ จึงยังไม่แสดงท่าแนะนำ */
    libraryNames: Set<String>?,
    onSelectCandidate: (Long) -> Unit,
    onCreateAndUse: (name: String, group: MuscleGroup?, equipment: String, onResult: (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val stateKey = replacingBlock?.exerciseId ?: -1L

    var query by rememberSaveable(stateKey) { mutableStateOf("") }
    var showCreateForm by rememberSaveable(stateKey) { mutableStateOf(false) }
    var newName by rememberSaveable(stateKey) { mutableStateOf("") }
    var selectedGroupName by rememberSaveable(stateKey) { mutableStateOf<String?>(null) }
    var createError by rememberSaveable(stateKey) { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    val selectedGroup = selectedGroupName?.let { name ->
        MuscleGroup.entries.firstOrNull { it.name == name }
    }

    val trimmedQuery = query.trim()
    val filtered = remember(candidates, trimmedQuery) {
        if (trimmedQuery.isEmpty()) candidates
        else candidates.filter { c ->
            c.name.contains(trimmedQuery, ignoreCase = true) ||
                c.targetMuscle.contains(trimmedQuery, ignoreCase = true) ||
                c.primaryGroup.displayName.contains(trimmedQuery, ignoreCase = true) ||
                c.primaryGroup.thaiSearchLabel().contains(trimmedQuery, ignoreCase = true)
        }
    }

    // ท่าแนะนำที่ยังไม่มีในคลัง ใช้ id ติดลบเพื่อแยกจากท่าจริง
    val suggested = remember(replacingBlock?.primaryGroup, libraryNames, trimmedQuery) {
        val group = replacingBlock?.primaryGroup
        if (group == null || libraryNames == null) emptyList()
        else ExerciseSuggestions.forGroup(group, libraryNames)
            .filter { it.name.contains(trimmedQuery, ignoreCase = true) }
            .mapIndexed { i, s ->
                SwapCandidate(
                    id = -1L - i, name = s.name, targetMuscle = "", primaryGroup = group,
                    equipment = s.equipment, lastText = "แตะเพื่อเพิ่มเข้าคลังและใช้เลย",
                )
            }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!creating) onDismiss() },
        sheetState = sheetState,
        containerColor = colors.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = Dimens.ScreenPadding)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ส่วนหัว
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (replacingBlock != null) "สลับ ${replacingBlock.name}" else "เพิ่มท่า",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "เฉพาะรอบนี้ ตารางหลักไม่เปลี่ยน",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            if (replacingBlock != null && replacingBlock.rows.any { it.isDone }) {
                val remainingSets = maxOf(1, replacingBlock.targetSets - replacingBlock.doneWorkingSets)
                Surface(
                    color = colors.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "เซ็ตที่ติ๊กแล้วยังเป็นของท่าเดิม เหลืออีก $remainingSets เซ็ตให้ท่าใหม่",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            if (!showCreateForm) {
                // ช่องค้นหา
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
                    modifier = Modifier.fillMaxWidth(),
                )

                if (filtered.isEmpty() && suggested.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "ไม่พบท่า",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                newName = trimmedQuery
                                createError = null
                                showCreateForm = true
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = if (trimmedQuery.isNotEmpty()) "+ สร้าง \"$trimmedQuery\"" else "+ สร้างท่าใหม่",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    if (replacingBlock != null) {
                        val sameGroup = filtered.filter { it.primaryGroup == replacingBlock.primaryGroup }
                        val otherGroup = filtered.filter { it.primaryGroup != replacingBlock.primaryGroup }

                        if (sameGroup.isNotEmpty()) {
                            CandidateSectionHeader("กล้ามเนื้อเดียวกัน · ${replacingBlock.primaryGroup.displayName}")
                            CandidateSectionList(
                                items = sameGroup,
                                onSelect = { id ->
                                    onSelectCandidate(id)
                                    onDismiss()
                                },
                            )
                        }
                        if (suggested.isNotEmpty()) {
                            CandidateSectionHeader("แนะนำ ${replacingBlock.primaryGroup.displayName} · ยังไม่มีในคลัง")
                            CandidateSectionList(
                                items = suggested,
                                onSelect = { id ->
                                    val pick = suggested.firstOrNull { it.id == id }
                                    if (pick != null && !creating) {
                                        creating = true
                                        onCreateAndUse(pick.name, null, pick.equipment) { error ->
                                            creating = false
                                            if (error == null) {
                                                onDismiss()
                                            } else {
                                                newName = pick.name
                                                createError = error
                                                showCreateForm = true
                                            }
                                        }
                                    }
                                },
                            )
                        }
                        if (otherGroup.isNotEmpty()) {
                            CandidateSectionHeader("ท่าอื่นในคลัง")
                            CandidateSectionList(
                                items = otherGroup,
                                onSelect = { id ->
                                    onSelectCandidate(id)
                                    onDismiss()
                                },
                            )
                        }
                    } else {
                        CandidateSectionList(
                            items = filtered,
                            onSelect = { id ->
                                onSelectCandidate(id)
                                onDismiss()
                            },
                        )
                    }

                    // แถว "+ สร้างท่าใหม่" อยู่ท้ายรายการเสมอ
                    Surface(
                        color = colors.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                newName = trimmedQuery
                                createError = null
                                showCreateForm = true
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "+ สร้างท่าใหม่",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primary,
                            )
                        }
                    }
                }
            } else {
                // ฟอร์มสร้างท่าใหม่ในแผ่นเดิม
                OutlinedTextField(
                    value = newName,
                    onValueChange = {
                        newName = it
                        createError = null
                    },
                    label = { Text("ชื่อท่า") },
                    singleLine = true,
                    enabled = !creating,
                    isError = createError != null,
                    supportingText = createError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (replacingBlock == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "กลุ่มกล้ามเนื้อหลัก",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant,
                        )
                        val chipColors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.surfaceContainerHigh,
                            labelColor = colors.onSurfaceVariant,
                            selectedContainerColor = colors.primaryContainer,
                            selectedLabelColor = colors.onPrimaryContainer,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            MuscleGroup.entries.forEach { group ->
                                val selected = selectedGroup == group
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (!creating) {
                                            selectedGroupName = group.name
                                            createError = null
                                        }
                                    },
                                    enabled = !creating,
                                    label = { Text(group.displayName) },
                                    colors = chipColors,
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "ใช้กล้ามเนื้อและเวลาพักเดียวกับ ${replacingBlock.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            showCreateForm = false
                            createError = null
                        },
                        enabled = !creating,
                    ) {
                        Text("ย้อนกลับ")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (creating) return@Button
                            creating = true
                            onCreateAndUse(newName, selectedGroup, "") { error ->
                                creating = false
                                if (error != null) {
                                    createError = error
                                } else {
                                    onDismiss()
                                }
                            }
                        },
                        enabled = !creating,
                    ) {
                        Text("สร้างและใช้เลย")
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun CandidateSectionList(
    items: List<SwapCandidate>,
    onSelect: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, candidate ->
                if (index > 0) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                }
                val historyText = candidate.lastText ?: "ยังไม่มีประวัติ"
                val subtitle = if (candidate.equipment.isNotBlank()) {
                    "${candidate.equipment} · $historyText"
                } else {
                    historyText
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clickable { onSelect(candidate.id) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = candidate.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun MuscleGroup.thaiSearchLabel(): String = when (this) {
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
