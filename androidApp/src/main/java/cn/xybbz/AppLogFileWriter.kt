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
import cn.xybbz.platform.utils.Log
import cn.xybbz.platform.utils.LogFileSink
import cn.xybbz.platform.utils.LogLevel
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Android 运行日志落盘器。
 *
 * 通过 [Log] 门面注入，把 INFO 及以上级别的日志异步追加到应用私有 logs 目录，
 * 按天切分成文件并只保留最近若干天，便于线上问题排查且不会无限占用存储。
 * DEBUG 日志只进 Logcat，避免高频调试日志拖慢磁盘。
 */
internal object AppLogFileWriter : LogFileSink {

    /** 日志标签，仅用于记录落盘自身异常。 */
    private const val TAG = "AppLog"

    /** 运行日志目录名，位于应用私有 files 目录下。 */
    private const val LOG_DIR_NAME = "logs"

    /** 日志文件名前缀。 */
    private const val FILE_PREFIX = "app-"

    /** 日志文件名后缀。 */
    private const val FILE_SUFFIX = ".log"

    /** 最多保留的日志文件数量，超出时删除最旧的文件。 */
    private const val MAX_LOG_FILES = 7

    /** 落盘的最小级别，DEBUG 只进 Logcat，避免高频日志拖慢磁盘。 */
    private val MIN_LEVEL = LogLevel.ERROR

    /** 日志文件名中的日期格式，用于按天切分。 */
    private val FILE_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /** 日志行内时间格式。 */
    private val LINE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

    /** 日志目录，初始化后固定。 */
    private var logDir: File? = null

    /** 写盘线程，用于避免落盘失败时日志递归入队。 */
    @Volatile
    private var workerThread: Thread? = null

    /** 当前日志文件对应的日期文本。 */
    private var currentDateText: String? = null

    /** 当前正在写入的日志文件。 */
    private var currentFile: File? = null

    /**
     * 单线程执行器：串行写文件，避免并发追加乱序；
     * 队列满时丢弃新日志，保证不阻塞业务线程。
     */
    private val executor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(1024),
        { runnable ->
            Thread(runnable, "xy-log-file").apply {
                isDaemon = true
                workerThread = this
            }
        },
        ThreadPoolExecutor.DiscardPolicy()
    )

    /**
     * 初始化日志目录并向 [Log] 门面注入接收器，重复调用直接忽略。
     *
     * @param context 应用上下文，用于定位私有目录。
     */
    fun init(context: Context) {
        synchronized(this) {
            if (logDir != null) return
            val dir = File(context.filesDir, LOG_DIR_NAME)
            if (!dir.exists() && !dir.mkdirs()) {
                Log.e(TAG, "运行日志目录创建失败: ${dir.absolutePath}")
                return
            }
            logDir = dir
            trimOldLogs(dir)
            Log.setFileSink(this)
        }
    }

    override fun write(level: LogLevel, tag: String, message: String, throwable: Throwable?) {
        if (level.ordinal < MIN_LEVEL.ordinal) return
        // 写盘线程自身产生的日志不再入队，避免落盘失败时递归写日志。
        if (Thread.currentThread() === workerThread) return
        val timestamp = LocalDateTime.now()
        val line = buildLine(level, tag, message, throwable, timestamp)
        runCatching { executor.execute { append(line, timestamp) } }
    }

    /**
     * 拼接单行日志：时间、级别、线程、标签、内容，异常时追加完整堆栈。
     */
    private fun buildLine(
        level: LogLevel,
        tag: String,
        message: String,
        throwable: Throwable?,
        timestamp: LocalDateTime
    ): String {
        return buildString {
            append(LINE_TIME_FORMAT.format(timestamp))
            append(' ')
            append(level.name.padEnd(5))
            append(" [")
            append(Thread.currentThread().name)
            append("] [")
            append(tag)
            append("] ")
            append(message)
            append('\n')
            if (throwable != null) {
                val stackWriter = StringWriter()
                PrintWriter(stackWriter).use { throwable.printStackTrace(it) }
                append(stackWriter)
            }
        }
    }

    /**
     * 追加写入日志文件，写盘失败只记录平台日志，不影响业务线程。
     */
    private fun append(line: String, timestamp: LocalDateTime) {
        runCatching {
            val dir = logDir ?: return
            val file = resolveFile(dir, timestamp.toLocalDate())
            file.appendText(line)
        }.onFailure { error ->
            Log.e(TAG, "运行日志写入失败", error)
        }
    }

    /**
     * 解析当天日志文件，跨天时切换文件并清理超量历史日志。
     */
    private fun resolveFile(dir: File, date: LocalDate): File {
        val dateText = FILE_DATE_FORMAT.format(date)
        val existing = currentFile
        if (dateText == currentDateText && existing != null) return existing
        val file = File(dir, "$FILE_PREFIX$dateText$FILE_SUFFIX")
        currentDateText = dateText
        currentFile = file
        trimOldLogs(dir)
        return file
    }

    /**
     * 只保留最新的若干天日志，避免长期运行占满用户存储。
     */
    private fun trimOldLogs(dir: File) {
        val logs = dir.listFiles { file -> file.isFile && file.name.startsWith(FILE_PREFIX) }
            ?.sortedByDescending { it.name }
            ?: return
        logs.drop(MAX_LOG_FILES).forEach { it.delete() }
    }
}
