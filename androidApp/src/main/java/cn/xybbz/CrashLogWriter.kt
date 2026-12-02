/*
 *   XyMusic
 *   Copyright (C) 2023 xianyvbang
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 */

package cn.xybbz

import android.content.Context
import android.os.Build
import cn.xybbz.platform.utils.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 崩溃日志本地落盘工具。
 * 未捕获异常写入应用私有目录，供用户反馈问题后取回；不做任何网络上报。
 */
internal object CrashLogWriter {

    /** 崩溃日志目录名，位于应用私有 files 目录下。 */
    private const val CRASH_DIR_NAME = "crash"

    /** 最多保留的崩溃日志文件数量，超出时删除最旧的文件。 */
    private const val MAX_LOG_FILES = 5

    /** 日志文件名中的时间格式。 */
    private const val FILE_TIME_PATTERN = "yyyyMMdd_HHmmss_SSS"

    /**
     * 写入一条崩溃日志。
     *
     * @param context 应用上下文，用于定位私有目录。
     * @param thread 发生未捕获异常的线程。
     * @param throwable 未捕获异常。
     */
    fun write(context: Context, thread: Thread, throwable: Throwable) {
        runCatching {
            val dir = File(context.filesDir, CRASH_DIR_NAME)
            if (!dir.exists() && !dir.mkdirs()) return

            val timestamp = System.currentTimeMillis()
            val timeText = SimpleDateFormat(FILE_TIME_PATTERN, Locale.CHINA).format(Date(timestamp))
            val file = File(dir, "crash-$timeText.log")
            file.writeText(buildLog(thread, throwable, timestamp))
            trimOldLogs(dir)
        }.onFailure { error ->
            // 落盘失败不能影响崩溃流程本身，这里只记录一条错误日志。
            Log.e("CrashLog", "崩溃日志写入失败", error)
        }
    }

    /**
     * 拼接崩溃日志内容：应用版本、设备信息、线程信息与完整堆栈。
     */
    private fun buildLog(thread: Thread, throwable: Throwable, timestamp: Long): String {
        val stackWriter = StringWriter()
        PrintWriter(stackWriter).use { throwable.printStackTrace(it) }
        return buildString {
            appendLine("时间: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.CHINA).format(Date(timestamp))}")
            appendLine("版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("线程: ${thread.name}")
            appendLine("异常: ${throwable::class.qualifiedName}")
            appendLine()
            append(stackWriter.toString())
        }
    }

    /**
     * 只保留最新的若干条崩溃日志，避免长期占用用户存储空间。
     */
    private fun trimOldLogs(dir: File) {
        val logs = dir.listFiles { file -> file.isFile && file.name.startsWith("crash-") }
            ?.sortedByDescending { it.name }
            ?: return
        logs.drop(MAX_LOG_FILES).forEach { it.delete() }
    }
}
