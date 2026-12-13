package com.majia.mjmattress.ui.screen

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.showFieldClearIcon
import com.majia.mjmattress.ui.AppDialog
import com.majia.mjmattress.ui.UpdateDownloadProgress
import com.majia.mjmattress.log.LOG_REMARK_LIMIT
import com.majia.mjmattress.log.LogExport
import com.majia.mjmattress.log.formatByteSize
import com.majia.mjmattress.network.model.AppUpdateInfo
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun toast(context: Context, message: String) {
    Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
}

private const val EXPORT_TAP_COUNT = 5
private const val EXPORT_TAP_WINDOW_MS = 5_000L

internal fun recordTitleTap(taps: ArrayDeque<Long>, now: Long): Boolean {
    taps.addLast(now)
    val start = now - EXPORT_TAP_WINDOW_MS
    while (taps.isNotEmpty() && taps.first() < start) taps.removeFirst()
    return taps.size >= EXPORT_TAP_COUNT
}

private val CardBg = Color(0xFF0E0E10)
private val CardBorder = Color(0xFF1C1C1E)
private val LabelText = Color(0xFF8E8E93)

@Composable
fun AboutUsScreen(
    onBackClick: () -> Unit = {},
    onPrivacyClick: () -> Unit = {},
    onTermsClick: () -> Unit = {},
    onFeedbackClick: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var awaitingFolder by remember { mutableStateOf(false) }
    var pendingZip by remember { mutableStateOf<File?>(null) }
    var showExportLogs by remember { mutableStateOf(false) }
    var showUploadDialog by remember { mutableStateOf(false) }
    var pendingUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    val titleTaps = remember { ArrayDeque<Long>() }
    val logUploadedMsg = stringResource(R.string.upload_logs_success)
    val logEmptyMsg = stringResource(R.string.upload_logs_empty)
    val logFailedMsg = stringResource(R.string.upload_logs_failed)
    val logTooLargeMsg = stringResource(R.string.upload_logs_too_large)
    val latestMsg = stringResource(R.string.check_update_latest)
    val updateFailedMsg = stringResource(R.string.check_update_failed)
    val downloadFailedMsg = stringResource(R.string.check_update_download_failed)
    LaunchedEffect(Unit) {
        viewModel.uiEventFlow.collect { event ->
            when (event) {
                ProfileViewModel.ProfileUiEvent.LogUploaded -> {
                    showUploadDialog = false
                    toast(context, logUploadedMsg)
                }
                ProfileViewModel.ProfileUiEvent.LogEmpty -> {
                    showUploadDialog = false
                    toast(context, logEmptyMsg)
                }
                is ProfileViewModel.ProfileUiEvent.LogFailed -> {
                    showUploadDialog = false
                    val message = when {
                        event.tooLarge -> logTooLargeMsg
                        event.message.isNotBlank() -> event.message
                        else -> logFailedMsg
                    }
                    toast(context, message)
                }
                ProfileViewModel.ProfileUiEvent.UpdateUpToDate -> toast(context, latestMsg)
                is ProfileViewModel.ProfileUiEvent.UpdateAvailable -> pendingUpdate = event.update
                is ProfileViewModel.ProfileUiEvent.UpdateFailed ->
                    toast(context, event.message.ifBlank { updateFailedMsg })
                is ProfileViewModel.ProfileUiEvent.UpdateDownloaded -> pendingUpdate = null
                ProfileViewModel.ProfileUiEvent.DownloadFailed -> toast(context, downloadFailedMsg)
                else -> Unit
            }
        }
    }
    InstallReadyApk(
        file = viewModel.downloadedApk,
        onInstalled = viewModel::consumeDownloadedApk,
    )
    val emptyMsg = stringResource(R.string.export_logs_empty)
    val failedMsg = stringResource(R.string.export_logs_failed)
    val savedMsg = stringResource(R.string.export_logs_saved)
    val saveLogs = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val file = pendingZip
        pendingZip = null
        if (uri == null || file == null) {
            file?.delete()
            awaitingFolder = false
            exporting = false
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val saved = try {
                withContext(Dispatchers.IO) { runCatching { LogExport.writeTo(context, file, uri) }.isSuccess }
            } catch (cancelled: CancellationException) {
                file.delete()
                throw cancelled
            }
            file.delete()
            awaitingFolder = false
            exporting = false
            toast(context, if (saved) savedMsg else failedMsg)
        }
    }
    val exportLogs: () -> Unit = {
        if (!exporting && !awaitingFolder) {
            exporting = true
            scope.launch {
                val packaged = try {
                    Result.success(withContext(Dispatchers.IO) { LogExport.packageLogs(context) })
                } catch (cancelled: CancellationException) {
                    exporting = false
                    throw cancelled
                } catch (error: Exception) {
                    Result.failure(error)
                }
                val file = packaged.getOrNull()
                when {
                    packaged.isFailure -> {
                        exporting = false
                        toast(context, failedMsg)
                    }
                    file == null -> {
                        exporting = false
                        toast(context, emptyMsg)
                    }
                    else -> {
                        pendingZip = file
                        awaitingFolder = true
                        val launched = runCatching { saveLogs.launch(file.name) }
                        exporting = false
                        if (launched.isFailure) {
                            pendingZip = null
                            awaitingFolder = false
                            file.delete()
                            toast(context, failedMsg)
                        }
                    }
                }
            }
        }
    }
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.go_back),
                tint = LabelText,
                modifier = Modifier
                    .size(36.dp)
                    .clickable { onBackClick() }
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.about_us),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clickable {
                        if (!showExportLogs && recordTitleTap(titleTaps, SystemClock.elapsedRealtime())) {
                            showExportLogs = true
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(CardBg, RoundedCornerShape(18.dp))
                .border(0.5.dp, CardBorder, RoundedCornerShape(18.dp))
        ) {
            AboutItem(
                title = stringResource(R.string.privacy_policy),
                subtitle = stringResource(R.string.view),
                onClick = onPrivacyClick
            )
            Divider()
            AboutItem(
                title = stringResource(R.string.terms),
                subtitle = stringResource(R.string.view),
                onClick = onTermsClick
            )
            Divider()
            AboutItem(
                title = stringResource(R.string.app_version),
                subtitle = when {
                    viewModel.isCheckingUpdate -> stringResource(R.string.check_update_checking)
                    viewModel.isDownloadingUpdate -> {
                        val progress = viewModel.downloadProgress
                        if (progress == null) {
                            stringResource(R.string.check_update_downloading)
                        } else {
                            stringResource(R.string.check_update_downloading_progress, progress)
                        }
                    }
                    versionName.isEmpty() -> stringResource(R.string.check_update_tap)
                    else -> stringResource(R.string.check_update_version_hint, versionName)
                },
                onClick = if (viewModel.isCheckingUpdate || viewModel.isDownloadingUpdate) {
                    null
                } else {
                    { viewModel.checkUpdate() }
                },
            )
            Divider()
            AboutItem(
                title = stringResource(R.string.upload_logs),
                subtitle = stringResource(
                    if (viewModel.isUploadingLog) R.string.upload_logs_uploading else R.string.upload_logs_hint
                ),
                onClick = if (viewModel.isUploadingLog) null else {
                    { showUploadDialog = true }
                },
            )
            Divider()
            AboutItem(
                title = stringResource(R.string.one_tap_feedback),
                subtitle = stringResource(R.string.submit_issue),
                onClick = onFeedbackClick
            )
            if (showExportLogs) {
                Divider()
                AboutItem(
                    title = stringResource(R.string.export_logs),
                subtitle = stringResource(
                    when {
                        exporting -> R.string.export_logs_packing
                        awaitingFolder -> R.string.export_logs_choose
                        else -> R.string.export_logs_hint
                    }
                ),
                onClick = if (exporting || awaitingFolder) null else exportLogs
                )
            }
        }
    }
    pendingUpdate?.let { update ->
        AppUpdateDialog(
            update = update,
            downloading = viewModel.isDownloadingUpdate,
            progress = viewModel.downloadProgress,
            onDismiss = {
                viewModel.cancelDownload()
                pendingUpdate = null
            },
            onConfirm = { viewModel.downloadUpdate(update) },
        )
    }
    if (showUploadDialog) {
        UploadLogDialog(
            uploading = viewModel.isUploadingLog,
            onDismiss = { if (!viewModel.isUploadingLog) showUploadDialog = false },
            onConfirm = { remark -> viewModel.uploadLogs(remark) },
        )
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(
        color = CardBorder,
        thickness = 0.5.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun UploadLogDialog(
    uploading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var remark by remember { mutableStateOf("") }
    AppDialog(
        title = stringResource(R.string.upload_logs),
        onDismissRequest = { if (!uploading) onDismiss() },
        confirmText = stringResource(R.string.upload_logs_submit),
        onConfirm = { onConfirm(remark) },
        dismissText = stringResource(R.string.cancel),
        showConfirm = !uploading,
        showDismiss = !uploading,
        dismissOnBackPress = !uploading,
    ) {
            if (uploading) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = Color(0xFF00B2FF))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.upload_logs_uploading),
                        color = LabelText,
                        fontSize = 14.sp,
                    )
                }
            } else {
                Column {
                    Text(
                        text = stringResource(R.string.upload_logs_desc),
                        color = LabelText,
                        fontSize = 14.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val remarkInteraction = remember { MutableInteractionSource() }
                    val remarkFocused by remarkInteraction.collectIsFocusedAsState()
                    OutlinedTextField(
                        value = remark,
                        onValueChange = { if (it.length <= LOG_REMARK_LIMIT) remark = it },
                        placeholder = {
                            Text(stringResource(R.string.upload_logs_desc_hint), color = Color(0xFF6E6E73))
                        },
                        minLines = 3,
                        maxLines = 4,
                        interactionSource = remarkInteraction,
                        trailingIcon = if (showFieldClearIcon(remarkFocused, remark)) {
                            {
                                IconButton(onClick = { remark = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.clear_input),
                                        tint = LabelText,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF2C2C2E),
                            unfocusedContainerColor = Color(0xFF2C2C2E),
                            focusedBorderColor = Color(0xFF3C3C40),
                            unfocusedBorderColor = Color(0xFF3C3C40),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${remark.length}/$LOG_REMARK_LIMIT",
                        color = Color(0xFF6E6E73),
                        fontSize = 12.sp,
                    )
                }
            }
    }
}

@Composable
private fun AppUpdateDialog(
    update: AppUpdateInfo,
    downloading: Boolean,
    progress: Int?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val notes = update.releaseNotes.ifBlank { stringResource(R.string.check_update_notes_empty) }
    AppDialog(
        title = stringResource(R.string.check_update_found, update.versionName),
        onDismissRequest = { if (!downloading) onDismiss() },
        onDismissClick = onDismiss,
        confirmText = stringResource(R.string.check_update_now),
        onConfirm = onConfirm,
        dismissText = stringResource(R.string.check_update_later),
        showConfirm = !downloading,
        dismissOnBackPress = !downloading,
    ) {
        if (downloading) {
            UpdateDownloadProgress(progress)
        } else {
            Column(modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                Text(text = notes, color = LabelText, fontSize = 14.sp)
                val size = update.fileSize
                if (size != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.check_update_size, formatByteSize(size)),
                        color = LabelText,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutItem(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = LabelText,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
    }
}
