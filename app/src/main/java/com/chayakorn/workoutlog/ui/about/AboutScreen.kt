package com.chayakorn.workoutlog.ui.about

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chayakorn.workoutlog.BuildConfig
import com.chayakorn.workoutlog.data.AutoBackup
import com.chayakorn.workoutlog.domain.AutoBackupPolicy
import com.chayakorn.workoutlog.domain.CsvExport
import com.chayakorn.workoutlog.domain.CsvExportType
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.ui.common.ConfirmDialog
import com.chayakorn.workoutlog.ui.common.OutlinedButton
import com.chayakorn.workoutlog.ui.common.SubScreenHeader
import com.chayakorn.workoutlog.ui.common.ThaiDates
import com.chayakorn.workoutlog.ui.common.WorkoutCard
import com.chayakorn.workoutlog.ui.theme.Dimens
import com.chayakorn.workoutlog.ui.theme.tabular
import java.time.LocalDate

private data class ConceptItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val body: String,
)

private val CONCEPT_ITEMS = listOf(
    ConceptItem(
        icon = Icons.Outlined.FitnessCenter,
        title = "RIR (Reps In Reserve)",
        subtitle = "ประเมินความหนักจากจำนวนครั้งที่เหลือ",
        body = "จำนวนครั้งที่ยังเหลือแรงทำต่อได้เมื่อจบเซ็ต เช่น RIR 2 = ยังทำได้อีก 2 ครั้ง " +
            "ใช้คุมความหนักให้ใกล้ขีดจำกัดพอดี เซ็ตที่ RIR ไม่เกิน 3 นับเป็น Effective Set",
    ),
    ConceptItem(
        icon = Icons.AutoMirrored.Outlined.TrendingUp,
        title = "Double Progression",
        subtitle = "เพิ่มครั้งก่อน แล้วค่อยเพิ่มน้ำหนัก",
        body = "เพิ่มจำนวนครั้งก่อน แล้วค่อยเพิ่มน้ำหนัก: เมื่อทุกเซ็ตทำได้ถึงจำนวนครั้งสูงสุดของเป้าที่ RIR ตามเป้า " +
            "แอปจะแนะนำให้เพิ่มน้ำหนักและกลับไปเริ่มที่จำนวนครั้งต่ำสุด",
    ),
    ConceptItem(
        icon = Icons.Outlined.CloudOff,
        title = "Offline-First",
        subtitle = "เก็บข้อมูลในเครื่อง 100% ไม่ง้อเน็ต",
        body = "ข้อมูลทั้งหมดบันทึกในเครื่องทันที ไม่ต้องใช้อินเทอร์เน็ต ใช้ในยิมที่ไม่มีสัญญาณได้เต็มที่",
    ),
    ConceptItem(
        icon = Icons.Outlined.Functions,
        title = "สูตรที่ใช้",
        subtitle = "e1RM (Epley) และ Total Volume",
        body = "e1RM (Epley) = น้ำหนัก × (1 + ครั้ง ÷ 30) คิดเฉพาะเซ็ตที่ไม่เกิน 12 ครั้ง\n" +
            "Total Volume = ผลรวม น้ำหนัก × ครั้ง ของ Working Sets\n" +
            "เซ็ต Warm-up ไม่นับรวมในสถิติ",
    ),
)

/** หน้า About / ตั้งค่าและข้อมูล (requirement ข้อ 3.7) */
@Composable
fun AboutScreen(onBack: () -> Unit, viewModel: AboutViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val colors = MaterialTheme.colorScheme
    var startDeloadDialogOpen by rememberSaveable { mutableStateOf(false) }
    var endDeloadDialogOpen by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.prepareImportFrom(uri) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) viewModel.onAutoBackupFolderSelected(uri) }

    // แยก launcher 3 ตัวตามชนิดไฟล์ กันค่าที่รอผลหายเมื่อหมุนจอหรือ process ถูกปิด
    val csvSetsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportCsvTo(CsvExportType.SETS, uri) }

    val csvCardioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportCsvTo(CsvExportType.CARDIO, uri) }

    val csvBodyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportCsvTo(CsvExportType.BODY, uri) }
    // สำรองไม่สำเร็จมักเพราะโฟลเดอร์เดิมหายไป ถ้าเปิดที่เดิมจะไปโผล่ที่รากของเครื่องซึ่งเลือกไม่ได้
    val pickerStart = AutoBackup.pickerStartUri(state.autoBackupFolderUri.takeUnless { state.autoBackupFailed })

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearMessage()
    }

    Scaffold(
        topBar = {
            SubScreenHeader(
                overline = "เวอร์ชัน ${BuildConfig.VERSION_NAME}",
                title = "ตั้งค่าและข้อมูล",
                onBack = onBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = 4.dp,
                    bottom = padding.calculateBottomPadding() + Dimens.ScreenPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            WorkoutCard(
                containerColor = colors.primaryContainer,
                borderColor = colors.primary.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "สำรองข้อมูล",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer,
                        )
                        Text(
                            "${Format.grouped(state.sessionCount.toLong())} รอบ · ${Format.grouped(state.setCount.toLong())} เซ็ต",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Text(
                        "ข้อมูลทั้งหมดเก็บในเครื่อง (Offline-First) สามารถส่งออกเป็นไฟล์ .json เพื่อสำรองหรือย้ายไปยังเครื่องอื่นได้",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    val lastBackupText = state.lastBackupAt?.let { at ->
                        val kindLabel = if (state.lastBackupWasAuto) "อัตโนมัติ" else "ส่งออกเอง"
                        "สำรองล่าสุด ${ThaiDates.shortDateTime(at)} · $kindLabel"
                    } ?: "ยังไม่มีบันทึกว่าเคยสำรอง"
                    Text(
                        lastBackupText,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { exportLauncher.launch("workout-log-backup-${LocalDate.now()}.json") },
                            enabled = !state.busy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ส่งออก", maxLines = 2)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            enabled = !state.busy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onPrimaryContainer),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("นำเข้า", maxLines = 2)
                        }
                    }
                }
            }

            WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "สำรองอัตโนมัติ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                            )
                            Text(
                                if (state.hasAutoBackupFolder) {
                                    "สัปดาห์ละครั้ง ตอนเปิดแอปหรือจบรอบ"
                                } else {
                                    "สัปดาห์ละครั้ง ตอนเปิดแอปหรือจบรอบ · เปิดแล้วเลือกหรือสร้างโฟลเดอร์เก็บไฟล์"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = state.autoBackupEnabled,
                            enabled = !state.busy,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    if (state.hasAutoBackupFolder) {
                                        viewModel.setAutoBackupEnabled(true)
                                    } else {
                                        folderPickerLauncher.launch(pickerStart)
                                    }
                                } else {
                                    viewModel.setAutoBackupEnabled(false)
                                }
                            },
                        )
                    }

                    if (state.autoBackupEnabled) {
                        if (state.autoBackupFailed) {
                            Text(
                                "สำรองล่าสุดไม่สำเร็จ เลือกโฟลเดอร์ใหม่แล้วลองอีกครั้ง",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error,
                            )
                        }
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "โฟลเดอร์",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                                Text(
                                    state.autoBackupFolderLabel.ifBlank { "ที่เก็บข้อมูลในเครื่อง" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = { folderPickerLauncher.launch(pickerStart) },
                                enabled = !state.busy,
                            ) {
                                Text("เปลี่ยน")
                            }
                        }
                        Text(
                            "เก็บไว้ ${AutoBackupPolicy.KEEP_FILES} ไฟล์ล่าสุด",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = viewModel::runAutoBackupNow,
                            enabled = !state.busy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("สำรองตอนนี้")
                        }
                        Text(
                            "ไฟล์อยู่ในมือถือเครื่องนี้ ควรกดส่งออกไปเก็บนอกเครื่องเป็นระยะ",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "ส่งออกเป็นตาราง (CSV)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    Text(
                        "เปิดใน Excel หรือ Google Sheets ได้ ใช้กู้คืนข้อมูลไม่ได้",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    CsvExportButton(
                        title = "การซ้อม",
                        count = state.csvSetCount,
                        unitLabel = CsvExportType.SETS.unitLabel,
                        enabled = !state.busy && state.csvSetCount > 0,
                        onClick = {
                            csvSetsLauncher.launch(CsvExport.fileName(CsvExportType.SETS, LocalDate.now()))
                        },
                    )
                    CsvExportButton(
                        title = "คาร์ดิโอ",
                        count = state.csvCardioCount,
                        unitLabel = CsvExportType.CARDIO.unitLabel,
                        enabled = !state.busy && state.csvCardioCount > 0,
                        onClick = {
                            csvCardioLauncher.launch(CsvExport.fileName(CsvExportType.CARDIO, LocalDate.now()))
                        },
                    )
                    CsvExportButton(
                        title = "ร่างกาย",
                        count = state.csvBodyCount,
                        unitLabel = CsvExportType.BODY.unitLabel,
                        enabled = !state.busy && state.csvBodyCount > 0,
                        onClick = {
                            csvBodyLauncher.launch(CsvExport.fileName(CsvExportType.BODY, LocalDate.now()))
                        },
                    )
                }
            }

            WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "สัปดาห์ deload",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    if (state.isDeloadActive) {
                        Text(
                            "กำลัง deload · เหลืออีก ${state.deloadDaysRemaining} วัน",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.secondary,
                        )
                        OutlinedButton(
                            onClick = { endDeloadDialogOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("จบ deload")
                        }
                    } else {
                        Text(
                            "ลดเซ็ตลงครึ่งหนึ่ง น้ำหนักราว 60% นาน 7 วัน",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { startDeloadDialogOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("เริ่ม deload")
                        }
                    }
                }
            }

            Text(
                "แนวคิดที่แอปใช้",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CONCEPT_ITEMS.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        }
                        ExpandableInfoRow(
                            icon = item.icon,
                            title = item.title,
                            subtitle = item.subtitle,
                            body = item.body,
                        )
                    }
                }
            }

            Text(
                "อื่น ๆ",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            WorkoutCard(modifier = Modifier.fillMaxWidth()) {
                ExpandableInfoRow(
                    icon = Icons.Outlined.Info,
                    title = "ข้อจำกัดความรับผิดชอบ",
                    subtitle = "สำหรับบันทึกการฝึก ไม่ใช่คำแนะนำทางการแพทย์",
                    body = "แอปนี้มีไว้เพื่อบันทึกการออกกำลังกายเท่านั้น ไม่ใช่คำแนะนำทางการแพทย์ " +
                        "ควรปรึกษาแพทย์หรือผู้เชี่ยวชาญก่อนเริ่มโปรแกรมออกกำลังกาย " +
                        "และหยุดทันทีหากรู้สึกเจ็บหรือผิดปกติ",
                )
            }

            Text(
                "Workout Log · Science-Based Workout Tracker",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }

    state.pendingImport?.let { d ->
        ConfirmDialog(
            title = "ยืนยันการนำเข้าข้อมูล?",
            message = "พบ ${d.exercises.size} ท่า · ${d.routines.size} ตารางฝึก · ${d.sessions.size} รอบซ้อม · ${d.setLogs.size} เซ็ต\nการนำเข้าจะแทนที่ข้อมูลทั้งหมดในเครื่องปัจจุบัน",
            confirmLabel = "นำเข้าและแทนที่",
            onConfirm = viewModel::confirmImport,
            onDismiss = viewModel::cancelImport,
        )
    }

    if (startDeloadDialogOpen) {
        ConfirmDialog(
            title = "เริ่มสัปดาห์ deload?",
            message = "รอบที่เริ่มหลังจากนี้ 7 วัน จะลดเซ็ตลงครึ่งหนึ่งและแนะนำน้ำหนักราว 60% รอบที่ซ้อมค้างอยู่ไม่เปลี่ยน",
            confirmLabel = "เริ่ม deload",
            destructive = false,
            onConfirm = viewModel::startDeload,
            onDismiss = { startDeloadDialogOpen = false },
        )
    }

    if (endDeloadDialogOpen) {
        ConfirmDialog(
            title = "จบสัปดาห์ deload?",
            message = "หลังจากจบ deload แอปจะกลับไปแนะนำน้ำหนักและจำนวนเซ็ตตามปกติ",
            confirmLabel = "จบ deload",
            destructive = false,
            onConfirm = viewModel::endDeload,
            onDismiss = { endDeloadDialogOpen = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CsvExportButton(
    title: String,
    count: Int,
    unitLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val countText = if (count > 0) "${Format.grouped(count.toLong())} $unitLabel" else "ยังไม่มีข้อมูล"
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        // FlowRow: ตัวอักษรใหญ่แล้วไม่พอบรรทัดเดียว จำนวนจะลงบรรทัดใหม่แทนการโดนตัด
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(end = 8.dp).align(Alignment.CenterVertically),
            )
            Text(
                text = countText,
                style = MaterialTheme.typography.bodySmall.tabular(),
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }
}

@Composable
private fun ExpandableInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    body: String,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "ย่อ" else "ขยาย",
                tint = colors.onSurfaceVariant,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
            )
        }
    }
}
