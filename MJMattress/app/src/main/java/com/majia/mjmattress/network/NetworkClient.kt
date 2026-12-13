package com.majia.mjmattress.network

import com.majia.mjmattress.BuildConfig
import com.majia.mjmattress.app.AppNetwork
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.log.MjLog
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.net.ConnectException
import java.util.concurrent.TimeUnit

object NetworkClient {
    internal const val BASE_URL = "https://api.sennix-core.com/"
    private const val TIMEOUT_SECONDS = 15L

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                // 没网时立刻失败，列表下拉不必空等 connect 超时。有没有网只认 AppNetwork。
                if (!AppNetwork.online.value) throw ConnectException("network unreachable")
                val original = chain.request()
                val requestBuilder = original.newBuilder()
                    .header("Accept", "*/*")
                    .header("Accept-Language", "zh-CN")
                    .header("Authorization", UserManager.current.token)
                    .header("Platform", "Android")
                // multipart 的 boundary 在 body 上，不能被 application/json 盖掉
                if (original.body?.contentType()?.type != "multipart") {
                    requestBuilder.header("Content-Type", "application/json")
                }
                val response = chain.proceed(requestBuilder.build())
                if (response.code == 401) UserManager.onUnauthorized()
                response
            }
            .addInterceptor(HttpLoggingInterceptor { message ->
                MjLog.tag("Net").i(redactHttpLog(message))
            }.apply {
                redactHeader("Authorization")
                level = if (BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BODY
                } else {
                    HttpLoggingInterceptor.Level.BASIC
                }
            })
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    }

    // 安装包不走接口日志，避免把整个 apk 写进日志文件
    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.MINUTES)
            .writeTimeout(3, TimeUnit.MINUTES)
            .callTimeout(5, TimeUnit.MINUTES)
            .build()
    }

    // 提供给各业务模块获取 API Service 的通用泛型函数
    fun <T> createService(serviceClass: Class<T>): T {
        return retrofit.create(serviceClass)
    }

    internal fun downloadTo(
        url: String,
        destination: File,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ) {
        val parent = destination.parentFile ?: error("missing parent")
        parent.mkdirs()
        val partial = File(parent, "${destination.name}.part")
        partial.delete()
        try {
            val request = Request.Builder().url(url).build()
            val expected = downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("empty body")
                val length = body.contentLength()
                var readTotal = 0L
                var reported = Int.MIN_VALUE
                val buffer = ByteArray(8 * 1024)
                body.byteStream().use { input ->
                    partial.outputStream().use { output ->
                        while (true) {
                            if (Thread.currentThread().isInterrupted) throw InterruptedException("download cancelled")
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            readTotal += count
                            val percent = downloadPercent(readTotal, length) ?: -1
                            if (percent != reported) {
                                reported = percent
                                onProgress(readTotal, length)
                            }
                        }
                    }
                }
                onProgress(readTotal, length)
                length
            }
            if (destination.exists()) destination.delete()
            if (!partial.renameTo(destination)) {
                partial.copyTo(destination, overwrite = true)
                partial.delete()
            }
            if (expected >= 0 && destination.length() != expected) {
                destination.delete()
                error("short download")
            }
        } catch (error: Throwable) {
            partial.delete()
            destination.delete()
            throw error
        }
    }
}
