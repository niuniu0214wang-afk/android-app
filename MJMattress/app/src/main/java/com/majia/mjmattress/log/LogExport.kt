package com.majia.mjmattress.log

import android.content.Context
import android.net.Uri
import android.os.Build
import com.majia.mjmattress.BuildConfig
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 把 files/logs 打成 zip。没有日志文件时返回 null。 */
object LogExport {
    fun packageLogs(context: Context): File? {
        val app = context.applicationContext
        val snapshot = File(app.cacheDir, "log-snapshot").apply {
            deleteRecursively()
            mkdirs()
        }
        if (!MjLog.snapshotLogs(snapshot)) {
            File(app.filesDir, LOG_DIR).listFiles().orEmpty()
                .filter { it.isFile }
                .forEach { source -> source.copyTo(File(snapshot, source.name), overwrite = true) }
        }
        val logs = snapshot.listFiles().orEmpty()
            .filter { it.isFile && it.name != DEVICE_INFO && it.length() > 0L }
            .sortedBy { it.name }
        if (logs.isEmpty()) {
            snapshot.deleteRecursively()
            return null
        }
        File(snapshot, DEVICE_INFO).writeText(deviceInfo())
        val exports = File(app.cacheDir, "exports").apply { mkdirs() }
        exports.listFiles().orEmpty().forEach { it.delete() }
        val zip = File(exports, "mattress-logs-${STAMP.format(LocalDateTime.now())}.zip")
        zipLogFiles(logs + File(snapshot, DEVICE_INFO), zip)
        snapshot.deleteRecursively()
        return zip
    }

    fun writeTo(context: Context, source: File, destination: Uri) {
        val output = context.contentResolver.openOutputStream(destination)
            ?: error("cannot open $destination")
        output.use { out ->
            source.inputStream().buffered().use { input -> input.copyTo(out) }
        }
    }

    private fun deviceInfo(): String = buildString {
        appendLine("version=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("sdk=${Build.VERSION.SDK_INT}")
        appendLine("model=${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("time=${LocalDateTime.now()}")
    }
}

private const val DEVICE_INFO = "device.txt"
private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

internal fun zipLogFiles(files: List<File>, destination: File) {
    ZipOutputStream(destination.outputStream().buffered()).use { zip ->
        files.forEach { file ->
            zip.putNextEntry(ZipEntry(file.name))
            file.inputStream().buffered().use { input -> input.copyTo(zip) }
            zip.closeEntry()
        }
    }
}
