package com.majia.mjmattress.ui.device

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.discover.PairingLoadingSpinner
import kotlinx.coroutines.delay

@Composable
fun AdjustingDeviceDialog(timeoutMs: Long = 50_000L, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        LaunchedEffect(Unit) {
            delay(timeoutMs)
            onDismiss()
        }
        Column(
            modifier = Modifier
                .width(280.dp)
                .background(Color(0xFF0E0E10), RoundedCornerShape(28.dp))
                .border(0.5.dp, Color(0xFF1C1C1E), RoundedCornerShape(28.dp))
                .padding(vertical = 32.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PairingLoadingSpinner()
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.adjusting),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}
