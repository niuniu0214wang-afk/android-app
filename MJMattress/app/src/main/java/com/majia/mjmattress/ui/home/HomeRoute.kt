package com.majia.mjmattress.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import com.majia.mjmattress.ui.screen.DeviceListScreen
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.R
import com.majia.mjmattress.log.formatByteSize
import com.majia.mjmattress.network.model.AppUpdateInfo
import com.majia.mjmattress.ui.AppDialog
import com.majia.mjmattress.ui.UpdateDownloadProgress
import com.majia.mjmattress.ui.screen.InstallReadyApk

@Composable
fun HomeRoute(
    onLoggedOut: () -> Unit,
    onOpenControl: () -> Unit,
    onAddDevice: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val downloadFailedMsg = stringResource(R.string.check_update_download_failed)
    LaunchedEffect(Unit) { viewModel.checkUpdateOnce() }
    LaunchedEffect(viewModel.sessionEnded) {
        if (viewModel.sessionEnded) onLoggedOut()
    }
    InstallReadyApk(
        file = viewModel.updateReady,
        onInstalled = viewModel::consumeUpdateReady,
    )
    LaunchedEffect(viewModel.downloadFailed) {
        if (!viewModel.downloadFailed) return@LaunchedEffect
        viewModel.consumeDownloadFailed()
        Toast.makeText(context, downloadFailedMsg, Toast.LENGTH_SHORT).show()
    }
    viewModel.offeredUpdate?.let { update ->
        HomeUpdateDialog(
            update = update,
            downloading = viewModel.isDownloadingUpdate,
            progress = viewModel.downloadProgress,
            onDismiss = viewModel::dismissUpdate,
            onConfirm = viewModel::downloadOfferedUpdate,
        )
    }
    val deviceUnavailable = stringResource(R.string.device_unavailable)
    Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Black) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            DeviceListScreen(
                onAdd = onAddDevice,
                onDevice = { device ->
                    if (device.subDevices.isEmpty()) {
                        Toast.makeText(context, deviceUnavailable, Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.changeDevice(device)
                        onOpenControl()
                    }
                },
            )
        }
    }
}

@Composable
private fun HomeUpdateDialog(
    update: AppUpdateInfo,
    downloading: Boolean,
    progress: Int?,
    onDismiss: (skip: Boolean) -> Unit,
    onConfirm: () -> Unit,
) {
    var skip by remember { mutableStateOf(false) }
    val notes = update.releaseNotes.ifBlank { stringResource(R.string.check_update_notes_empty) }
    AppDialog(
        title = stringResource(R.string.check_update_found, update.versionName),
        onDismissRequest = { if (!downloading) onDismiss(skip) },
        onDismissClick = { onDismiss(skip) },
        confirmText = stringResource(R.string.check_update_now),
        onConfirm = onConfirm,
        dismissText = stringResource(R.string.check_update_later),
        showConfirm = !downloading,
        dismissOnBackPress = !downloading,
    ) {
        if (downloading) {
            UpdateDownloadProgress(progress)
        } else {
            Column(
                modifier = Modifier
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(notes, color = Color(0xFF8E8E93), fontSize = 14.sp, lineHeight = 20.sp)
                update.fileSize?.let { size ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.check_update_size, formatByteSize(size)),
                        color = Color(0xFF8E8E93),
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Row(
                    modifier = Modifier.clickable { skip = !skip },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = skip,
                        onCheckedChange = { skip = it },
                        modifier = Modifier.size(20.dp),
                        colors = CheckboxDefaults.colors(
                            checkedColor = Color(0xFF00B2FF),
                            uncheckedColor = Color(0xFF8E8E93),
                            checkmarkColor = Color.White,
                        ),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.check_update_skip),
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}
