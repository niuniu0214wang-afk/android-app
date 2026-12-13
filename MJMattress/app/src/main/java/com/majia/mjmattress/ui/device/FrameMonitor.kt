package com.majia.mjmattress.ui.device

import androidx.compose.foundation.layout.Box
import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.session.sameMac
import com.mattress.device.DeviceFrame
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun FrameMonitorEntry(modifier: Modifier) {
    val mac = DeviceManager.getInstance().deviceInfo?.mac.orEmpty()
    val rows = remember(mac) { mutableStateListOf<String>() }
    var open by remember(mac) { mutableStateOf(false) }


    LaunchedEffect(mac) {
        val clock = SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT)
        fun append(channel: String, frame: DeviceFrame) {
            if (!sameMac(mac, frame.target)) return
            val direction = if (frame.sent) "TX" else "RX"
            val time = clock.format(Date(frame.timestamp))
            if (rows.size == 200) rows.removeAt(rows.lastIndex)
            rows.add(0, "$time  $channel  $direction\n${frame.hex}")
        }
        launch { DeviceSession.bleFrames.collect { append("BLE", it) } }
        launch { DeviceSession.mqttFrames.collect { append("MQTT", it) } }
    }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.live_device_frames)) },
            text = {
                if (rows.isEmpty()) {
                    Text(stringResource(R.string.waiting_for_frames))
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                        items(rows.size) { index ->
                            Text(rows[index], Modifier.padding(vertical = 4.dp),
                                fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.close)) }
            },
        )
    }

    Box(modifier.pointerInput(mac) {
        val taps = ArrayDeque<Long>()
        detectTapGestures {
            val now = SystemClock.uptimeMillis()
            while (taps.isNotEmpty() && now - taps.first() > 900L) taps.removeFirst()
            taps.addLast(now)
            if (taps.size == 3) {
                taps.clear()
                open = true
            }
        }
    })
}
