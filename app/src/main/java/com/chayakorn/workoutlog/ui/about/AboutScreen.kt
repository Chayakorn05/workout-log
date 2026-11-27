package com.chayakorn.workoutlog.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chayakorn.workoutlog.BuildConfig
import com.chayakorn.workoutlog.ui.theme.Dimens

/** หน้า About (requirement ข้อ 3.7) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("เกี่ยวกับแอป") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "กลับ")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardSpacing),
        ) {
            Text("Workout Log", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Science-Based Workout Tracker · เวอร์ชัน ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ConceptCard(
                "RIR (Reps In Reserve)",
                "จำนวนครั้งที่ยังเหลือแรงทำต่อได้เมื่อจบเซ็ต เช่น RIR 2 = ยังทำได้อีก 2 ครั้ง " +
                    "ใช้คุมความหนักให้ใกล้ขีดจำกัดพอดี เซ็ตที่ RIR ไม่เกิน 3 นับเป็น Effective Set",
            )
            ConceptCard(
                "Double Progression",
                "เพิ่มจำนวนครั้งก่อน แล้วค่อยเพิ่มน้ำหนัก: เมื่อทุกเซ็ตทำได้ถึงจำนวนครั้งสูงสุดของเป้าที่ RIR ตามเป้า " +
                    "แอปจะแนะนำให้เพิ่มน้ำหนักและกลับไปเริ่มที่จำนวนครั้งต่ำสุด",
            )
            ConceptCard(
                "Offline-First",
                "ข้อมูลทั้งหมดบันทึกในเครื่องทันที ไม่ต้องใช้อินเทอร์เน็ต ใช้ในยิมที่ไม่มีสัญญาณได้เต็มที่",
            )
            ConceptCard(
                "สูตรที่ใช้",
                "e1RM (Epley) = น้ำหนัก × (1 + ครั้ง ÷ 30) คิดเฉพาะเซ็ตที่ไม่เกิน 12 ครั้ง\n" +
                    "Total Volume = ผลรวม น้ำหนัก × ครั้ง ของ Working Sets\n" +
                    "เซ็ต Warm-up ไม่นับรวมในสถิติ",
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("ข้อจำกัดความรับผิดชอบ", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "แอปนี้มีไว้เพื่อบันทึกการออกกำลังกายเท่านั้น ไม่ใช่คำแนะนำทางการแพทย์ " +
                            "ควรปรึกษาแพทย์หรือผู้เชี่ยวชาญก่อนเริ่มโปรแกรมออกกำลังกาย " +
                            "และหยุดทันทีหากรู้สึกเจ็บหรือผิดปกติ",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConceptCard(title: String, body: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
