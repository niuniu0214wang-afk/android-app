package com.majia.mjmattress.log

import android.app.Application
import android.util.Log
import com.majia.mjmattress.BuildConfig
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import com.mattress.device.protocol.Log as CoreLog
import com.mattress.device.protocol.Logger
import timber.log.Timber

/** 全应用日志。Logcat 和 files/logs 各一份，网络日志也走这里。 */
object MjLog : CoreLog {
    @Volatile
    private var fileTree: FileLogTree? = null

    fun install(app: Application) {
        if (Timber.forest().any { it is FileLogTree }) return
        val debug = BuildConfig.DEBUG
        val files = FileLogTree(
            directory = File(app.filesDir, LOG_DIR),
            minPriority = if (debug) Log.VERBOSE else Log.INFO,
        )
        fileTree = files
        if (debug) {
            Timber.plant(Timber.DebugTree())
        } else {
            Timber.plant(LogcatTree(Log.WARN))
        }
        Timber.plant(files)
        Logger.install(this)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            files.write(Log.ERROR, "Crash", "uncaught on ${thread.name}", error)
            previous?.uncaughtException(thread, error)
        }
    }

    override fun d(tag: String, message: String) = tag(tag).d(message)

    override fun i(tag: String, message: String) = tag(tag).i(message)

    override fun e(tag: String, message: String, error: Throwable?) = tag(tag).e(message, error)

    fun tag(tag: String): Tagged = Tagged(tag)

    class Tagged internal constructor(private val tag: String) {
        fun d(message: String, throwable: Throwable? = null) = log(Log.DEBUG, tag, message, throwable)

        fun i(message: String, throwable: Throwable? = null) = log(Log.INFO, tag, message, throwable)

        fun e(message: String, throwable: Throwable? = null) = log(Log.ERROR, tag, message, throwable)
    }

    /** 等落盘结束后，把当前日志文件复制出来，避免打包时读到正在滚动的文件。 */
    internal fun snapshotLogs(destination: File): Boolean {
        val tree = fileTree ?: return false
        tree.copySnapshot(destination)
        return true
    }

    private fun log(priority: Int, tag: String, message: String, throwable: Throwable?) {
        val forest = Timber.tag(tag)
        when (priority) {
            Log.DEBUG -> if (throwable == null) forest.d(message) else forest.d(throwable, message)
            Log.INFO -> if (throwable == null) forest.i(message) else forest.i(throwable, message)
            else -> if (throwable == null) forest.e(message) else forest.e(throwable, message)
        }
    }
}

internal const val LOG_DIR = "logs"

private class LogcatTree(private val minPriority: Int) : Timber.Tree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority < minPriority) return
        val text = if (t == null) message else "$message\n${Log.getStackTraceString(t)}"
        Log.println(priority, tag ?: "Mattress", text)
    }
}

private class FileLogTree(
    directory: File,
    private val minPriority: Int,
) : Timber.Tree() {
    private val folder = directory.apply { mkdirs() }
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "mattress-log").apply { isDaemon = true }
    }

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority < minPriority) return
        val line = format(priority, tag, message, t)
        executor.execute { append(line) }
    }

    fun write(priority: Int, tag: String, message: String, throwable: Throwable) {
        append(format(priority, tag, message, throwable))
    }

    fun flush() {
        val done = CountDownLatch(1)
        executor.execute { done.countDown() }
        done.await(3, TimeUnit.SECONDS)
    }

    fun copySnapshot(destination: File) {
        flush()
        synchronized(folder) {
            destination.mkdirs()
            folder.listFiles().orEmpty().filter { it.isFile }.forEach { source ->
                source.copyTo(File(destination, source.name), overwrite = true)
            }
        }
    }

    private fun append(line: String) {
        synchronized(folder) {
            val current = File(folder, "mattress.log")
            if (current.length() >= MAX_BYTES) {
                File(folder, "mattress.log.${MAX_FILES - 1}").delete()
                for (index in (MAX_FILES - 2) downTo 1) {
                    val older = File(folder, "mattress.log.$index")
                    if (older.exists()) older.renameTo(File(folder, "mattress.log.${index + 1}"))
                }
                current.renameTo(File(folder, "mattress.log.1"))
            }
            File(folder, "mattress.log").appendText(line + "\n")
        }
    }

    private fun format(priority: Int, tag: String?, message: String, t: Throwable?): String {
        val level = when (priority) {
            Log.VERBOSE -> "V"
            Log.DEBUG -> "D"
            Log.INFO -> "I"
            Log.WARN -> "W"
            Log.ERROR -> "E"
            else -> priority.toString()
        }
        return buildString {
            append(TIME.format(LocalDateTime.now()))
            append(' ')
            append(level)
            append('/')
            append(tag ?: "Mattress")
            append(": ")
            append(message)
            if (t != null) {
                append('\n')
                append(Log.getStackTraceString(t))
            }
        }
    }

    private companion object {
        const val MAX_BYTES = 1024 * 1024
        const val MAX_FILES = 10
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
    }
}
