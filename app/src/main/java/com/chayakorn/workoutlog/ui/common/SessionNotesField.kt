package com.chayakorn.workoutlog.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization

/** ช่องจดโน้ตของรอบซ้อม (แยก state ด้วย rememberSaveable กันเคอร์เซอร์กระโดดระหว่างบันทึก) */
@Composable
fun SessionNotesField(
    initial: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable { mutableStateOf(initial) }

    OutlinedTextField(
        value = text,
        onValueChange = { next ->
            text = next
            onChange(next)
        },
        label = { Text("โน้ต") },
        placeholder = { Text("เช่น นอนน้อย, เจ็บไหล่ซ้าย") },
        minLines = 2,
        maxLines = 6,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Default,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
