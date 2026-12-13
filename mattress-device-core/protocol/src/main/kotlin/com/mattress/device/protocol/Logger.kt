package com.mattress.device.protocol

/** 协议和连接的日志实现。纯 JVM 不引用 Android Log，未安装时什么都不做。 */
interface Log {
    fun d(tag: String, message: String)

    fun i(tag: String, message: String)

    fun e(tag: String, message: String, error: Throwable? = null)
}

/** App 启动时 [install] 自己的实现。 */
object Logger {
    @Volatile
    private var output: Log = Empty

    fun install(log: Log) {
        output = log
    }

    fun d(tag: String, message: String) = output.d(tag, message)

    fun i(tag: String, message: String) = output.i(tag, message)

    fun e(tag: String, message: String, error: Throwable? = null) = output.e(tag, message, error)

    private object Empty : Log {
        override fun d(tag: String, message: String) = Unit

        override fun i(tag: String, message: String) = Unit

        override fun e(tag: String, message: String, error: Throwable?) = Unit
    }
}
