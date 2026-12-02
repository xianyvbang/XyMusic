package cn.xybbz.download.internal

import cn.xybbz.platform.utils.Log

/**
 * 下载模块内部的日志入口。
 * 统一委托到跨模块日志门面，避免 `println` 在 Android release 包中无法关闭。
 */
internal object DownloadLogger {
    fun d(tag: String, message: String) {
        Log.d(tag, message)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        Log.e(tag, message, throwable)
    }
}
