package com.majia.mjmattress.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 深色确认框。底部按钮收紧，默认点外面不关闭。
 */
@Composable
fun AppDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String? = null,
    confirmColor: Color = Color(0xFF00B2FF),
    dismissColor: Color = Color(0xFF8E8E93),
    confirmEnabled: Boolean = true,
    showConfirm: Boolean = true,
    showDismiss: Boolean = dismissText != null,
    onDismissClick: () -> Unit = onDismissRequest,
    dismissOnClickOutside: Boolean = false,
    dismissOnBackPress: Boolean = true,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnClickOutside = dismissOnClickOutside,
            dismissOnBackPress = dismissOnBackPress,
        ),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1C1C1E),
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(start = 24.dp, top = 22.dp, end = 12.dp, bottom = 12.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Spacer(Modifier.height(14.dp))
                Column(Modifier.padding(end = 12.dp)) {
                    content()
                }
                if ((showDismiss && dismissText != null) || showConfirm) {
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showDismiss && dismissText != null) {
                                AppDialogButton(
                                    text = dismissText,
                                    color = dismissColor,
                                    onClick = onDismissClick,
                                )
                            }
                            if (showConfirm) {
                                AppDialogButton(
                                    text = confirmText,
                                    color = confirmColor,
                                    fontWeight = FontWeight.SemiBold,
                                    enabled = confirmEnabled,
                                    onClick = onConfirm,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateDownloadProgress(progress: Int?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (progress == null) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = Color(0xFF00B2FF),
                trackColor = Color(0xFF3A3A3C),
                strokeCap = StrokeCap.Round,
            )
        } else {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = Color(0xFF00B2FF),
                trackColor = Color(0xFF3A3A3C),
                strokeCap = StrokeCap.Round,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (progress == null) {
                stringResource(R.string.check_update_downloading)
            } else {
                stringResource(R.string.check_update_downloading_progress, progress)
            },
            color = Color(0xFF8E8E93),
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun AppDialogButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    fontWeight: FontWeight = FontWeight.Normal,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.height(32.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
    ) {
        Text(
            text = text,
            color = if (enabled) color else Color(0xFF6E6E73),
            fontSize = 15.sp,
            fontWeight = fontWeight,
        )
    }
}
