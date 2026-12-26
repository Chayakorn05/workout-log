package com.chayakorn.workoutlog.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.OutlinedButton as Material3OutlinedButton

/**
 * ปุ่มแบบมีขอบของแอป ใช้แทนของ Material3 ทุกจุด
 *
 * สีเริ่มต้นของ Material3 ตั้งแต่ 1.4 เป็นตัวอักษรเทาและขอบจาง บนพื้นมืดของแอปดูเหมือนปุ่มกดไม่ได้
 * จึงกำหนดสีไว้ที่นี่ ให้ตัวอักษรเป็นสีหลักและขอบเห็นชัด
 */
@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = MaterialTheme.colorScheme.primary,
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    ),
    border: BorderStroke = BorderStroke(
        1.dp,
        with(MaterialTheme.colorScheme) { if (enabled) outline else onSurface.copy(alpha = 0.12f) },
    ),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = Material3OutlinedButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    shape = shape,
    colors = colors,
    border = border,
    contentPadding = contentPadding,
    content = content,
)
