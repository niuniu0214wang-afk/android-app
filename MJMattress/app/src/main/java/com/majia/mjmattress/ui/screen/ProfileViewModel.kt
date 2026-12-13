package com.majia.mjmattress.ui.screen

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.BuildConfig
import com.majia.mjmattress.app.DeviceIds
import com.majia.mjmattress.log.LOG_UPLOAD_LIMIT_BYTES
import com.majia.mjmattress.log.LogExport
import com.majia.mjmattress.log.clipLogRemark
import com.majia.mjmattress.log.looksLikeZip
import com.majia.mjmattress.log.phoneInfoJson
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.NetworkClient
import com.majia.mjmattress.network.model.AppUpdateInfo
import com.majia.mjmattress.network.model.GetRecentDeviceDto
import com.majia.mjmattress.network.model.NetworkResult
import com.majia.mjmattress.network.model.toUpdateInfo
import com.majia.mjmattress.network.downloadPercent
import com.majia.mjmattress.network.resolveDownloadUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: NetRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    var isDeletingAccount by mutableStateOf(false)
        private set
    var isUploadingLog by mutableStateOf(false)
        private set
    var isCheckingUpdate by mutableStateOf(false)
        private set
    var isDownloadingUpdate by mutableStateOf(false)
        private set
    var downloadProgress by mutableStateOf<Int?>(null)
        private set
    var downloadedApk by mutableStateOf<File?>(null)
        private set

    private var downloadJob: Job? = null
    private var progressGeneration = 0

    sealed class ProfileUiEvent {
        data class DeleteAccountResult(val success: Boolean) : ProfileUiEvent()
        data object LogUploaded : ProfileUiEvent()
        data object LogEmpty : ProfileUiEvent()
        data class LogFailed(val message: String, val tooLarge: Boolean = false) : ProfileUiEvent()
        data object UpdateUpToDate : ProfileUiEvent()
        data class UpdateAvailable(val update: AppUpdateInfo) : ProfileUiEvent()
        data class UpdateFailed(val message: String) : ProfileUiEvent()
        data class UpdateDownloaded(val file: File) : ProfileUiEvent()
        data object DownloadFailed : ProfileUiEvent()
    }

    private val _uiEventChannel = Channel<ProfileUiEvent>()
    val uiEventFlow = _uiEventChannel.receiveAsFlow()


    fun updateRecentUseDevice(device: GetRecentDeviceDto) {
        viewModelScope.launch {
            val subDeviceId = device.subDevices.firstOrNull()?.subDeviceId ?: return@launch
            authRepository.updateRecentUseDevice(DeviceIds.text(device.deviceId), DeviceIds.text(subDeviceId))
        }
    }

    /**
     * 注销账号
     */
    fun deleteAccount(password: String) {
        if (isDeletingAccount) return
        viewModelScope.launch {
            isDeletingAccount = true
            val result = authRepository.deleteAccount(password)
            isDeletingAccount = false
            _uiEventChannel.send(ProfileUiEvent.DeleteAccountResult(result is NetworkResult.Success))
        }
    }

    /** 打包本地日志并上传。问题描述可空。 */
    fun uploadLogs(remark: String) {
        if (isUploadingLog) return
        isUploadingLog = true
        viewModelScope.launch {
            var packaged: File? = null
            try {
                packaged = withContext(Dispatchers.IO) { LogExport.packageLogs(context) }
                val file = packaged
                when {
                    file == null -> _uiEventChannel.send(ProfileUiEvent.LogEmpty)
                    file.length() > LOG_UPLOAD_LIMIT_BYTES ->
                        _uiEventChannel.send(ProfileUiEvent.LogFailed(message = "", tooLarge = true))
                    else -> when (val result = authRepository.uploadAppLog(
                        file = file,
                        phoneInfo = phoneInfoJson(
                            Build.MANUFACTURER,
                            Build.BRAND,
                            Build.MODEL,
                            Build.VERSION.SDK_INT,
                        ),
                        appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})".take(64),
                        platform = "Android",
                        osVersion = "Android ${Build.VERSION.RELEASE}".take(64),
                        remark = clipLogRemark(remark),
                    )) {
                        is NetworkResult.Success -> _uiEventChannel.send(ProfileUiEvent.LogUploaded)
                        is NetworkResult.Error -> _uiEventChannel.send(ProfileUiEvent.LogFailed(result.message))
                        is NetworkResult.Exception -> _uiEventChannel.send(ProfileUiEvent.LogFailed(""))
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiEventChannel.send(ProfileUiEvent.LogFailed(""))
            } finally {
                packaged?.delete()
                isUploadingLog = false
            }
        }
    }

    fun checkUpdate() {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        viewModelScope.launch {
            try {
                when (val result = authRepository.checkAppUpdate(BuildConfig.VERSION_CODE)) {
                    is NetworkResult.Success -> {
                        val url = resolveDownloadUrl(NetworkClient.BASE_URL, result.data.downloadUrl)
                        when {
                            !result.data.hasUpdate -> _uiEventChannel.send(ProfileUiEvent.UpdateUpToDate)
                            url == null -> _uiEventChannel.send(ProfileUiEvent.UpdateFailed(""))
                            else -> _uiEventChannel.send(
                                ProfileUiEvent.UpdateAvailable(result.data.toUpdateInfo(url))
                            )
                        }
                    }
                    is NetworkResult.Error -> _uiEventChannel.send(ProfileUiEvent.UpdateFailed(result.message))
                    is NetworkResult.Exception -> _uiEventChannel.send(ProfileUiEvent.UpdateFailed(""))
                }
            } finally {
                isCheckingUpdate = false
            }
        }
    }

    fun downloadUpdate(update: AppUpdateInfo) {
        if (isDownloadingUpdate) return
        isDownloadingUpdate = true
        downloadProgress = null
        val generation = ++progressGeneration
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            val dir = File(context.cacheDir, "updates")
            val dest = File(dir, "update-${update.versionCode}.apk")
            try {
                withContext(Dispatchers.IO) {
                    dir.mkdirs()
                    dir.listFiles().orEmpty().forEach { it.delete() }
                }
                when (val result = authRepository.downloadFile(update.downloadUrl, dest) { read, total ->
                    val next = downloadPercent(read, total)
                    viewModelScope.launch(Dispatchers.Main.immediate) {
                        if (generation != progressGeneration) return@launch
                        downloadProgress = next
                    }
                }) {
                    is NetworkResult.Success -> {
                        val apk = withContext(Dispatchers.IO) { looksLikeZip(dest) }
                        if (apk) {
                            savePendingInstall(context, update.versionCode)
                            downloadedApk = dest
                            _uiEventChannel.send(ProfileUiEvent.UpdateDownloaded(dest))
                        } else {
                            dest.delete()
                            _uiEventChannel.send(ProfileUiEvent.DownloadFailed)
                        }
                    }
                    else -> {
                        dest.delete()
                        _uiEventChannel.send(ProfileUiEvent.DownloadFailed)
                    }
                }
            } catch (cancelled: CancellationException) {
                dest.delete()
                throw cancelled
            } finally {
                progressGeneration++
                isDownloadingUpdate = false
                downloadProgress = null
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
    }

    fun consumeDownloadedApk() {
        clearPendingInstall(context)
        downloadedApk = null
    }
}
