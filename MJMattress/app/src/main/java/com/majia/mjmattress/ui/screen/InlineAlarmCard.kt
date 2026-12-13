package com.majia.mjmattress.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R

/** iOS DeviceSetController's embedded sensory-alarm card for Wi-Fi mattresses. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InlineAlarmCard(viewModel: AlarmViewModel) {
    val state = viewModel.state
    var showPicker by remember { mutableStateOf(false) }
    val labels = listOf(
        stringResource(R.string.sun), stringResource(R.string.mon), stringResource(R.string.tue),
        stringResource(R.string.wed), stringResource(R.string.thu), stringResource(R.string.fri),
        stringResource(R.string.sat),
    )
    Column(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF121214), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFF27272A), RoundedCornerShape(18.dp)).padding(18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.wake), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Switch(checked = state.enabled, onCheckedChange = { viewModel.update(enabled = it) })
        }
        Box(
            Modifier.fillMaxWidth().height(52.dp).background(Color(0xFF1A1A1A), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF27272A), RoundedCornerShape(12.dp))
                .clickable(enabled = state.enabled) { showPicker = true },
            contentAlignment = Alignment.Center,
        ) {
            Text("%02d:%02d".format(state.hour, state.minute), color = Color.White, fontSize = 20.sp)
        }
        Spacer(Modifier.height(14.dp))
        val summary = when (state.days) {
            emptySet<Int>() -> stringResource(R.string.no_repeat)
            setOf(1, 2, 3, 4, 5) -> labels.slice(1..5).joinToString("、")
            setOf(0, 6) -> labels[0] + "、" + labels[6]
            (0..6).toSet() -> labels.joinToString("、")
            else -> state.days.sorted().mapNotNull(labels::getOrNull).joinToString("、")
        }
        Text("${stringResource(R.string.repeat)}  $summary", color = Color(0xFF9CA3AF), fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { index, label ->
                val selected = index in state.days
                Box(
                    Modifier.weight(1f).aspectRatio(1f).background(
                        if (selected) Color(0x2400D4FF) else Color(0xFF1A1A1A), RoundedCornerShape(10.dp),
                    ).border(1.dp, if (selected) Color(0x7300D4FF) else Color(0xFF27272A), RoundedCornerShape(10.dp))
                        .clickable(enabled = state.enabled) {
                            viewModel.update(days = if (selected) state.days - index else state.days + index)
                        },
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = if (selected) Color(0xFF00D4FF) else Color(0xFF9CA3AF), fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.wake_method), color = Color(0xFF6B7280), fontSize = 13.sp)
            Button(onClick = viewModel::save, enabled = !state.loading && !state.saving) {
                Text(if (state.saving) "…" else "Save")
            }
        }
        state.error?.let { Text(it, color = Color(0xFFFF453A), fontSize = 12.sp) }
    }
    if (showPicker) {
        val picker = rememberTimePickerState(state.hour, state.minute, true)
        AlertDialog(
            onDismissRequest = { showPicker = false },
            text = { TimePicker(picker) },
            confirmButton = { TextButton(onClick = {
                viewModel.update(hour = picker.hour, minute = picker.minute)
                showPicker = false
            }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
