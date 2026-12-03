package cn.xybbz.platform.utils

import io.github.oshai.kotlinlogging.KotlinLogging
import kotlin.concurrent.Volatile

/**
 * 日志级别：日志门面与文件落盘接收器共用，避免各平台自定义字符串比较。
 */
enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR
}

/**
 * 文件日志接收器：由平台在启动阶段注入，把门面日志追加到本地文件。
 *
 * 实现方必须自行保证写入是异步的，不能阻塞调用日志的业务线程。
 */
fun interface LogFileSink {
    /**
     * 写入一条日志。
     *
     * @param level 日志级别。
     * @param tag 日志标签。
     * @param message 日志内容。
     * @param throwable 关联异常，可为空。
     */
    fun write(level: LogLevel, tag: String, message: String, throwable: Throwable?)
}

/**
 * 跨模块统一日志门面。
 *
 * 使用约定：
 * 1. 项目内只允许通过本门面输出日志，禁止直接使用 `android.util.Log`、`println` 或 `printStackTrace()`。
 * 2. tag 使用稳定的模块名（如 `Music`、`Cache`、`Settings`），禁止使用 `=====` 之类的占位符。
 * 3. 异常记录规则：
 *    - 可恢复异常用 [w] 记录并返回兜底值，不再向上抛出；
 *    - 不可恢复异常用 [e] 记录后继续抛出，且只在最外层记录一次，避免重复堆栈；
 *    - 协程的 `CancellationException` 必须直接透传，不能记录后吞掉。
 * 4. 需要运行日志落盘的平台，应在启动阶段调用 [setFileSink] 注入接收器。
 */
object Log {
    private val logger = KotlinLogging.logger {}

    // 文件日志接收器，未注入时日志只输出到平台日志（Logcat/控制台）。
    @Volatile
    private var fileSink: LogFileSink? = null

    /**
     * 注入或移除文件日志接收器。
     *
     * @param sink 接收器实现，传 null 表示关闭落盘。
     */
    fun setFileSink(sink: LogFileSink?) {
        fileSink = sink
    }

    fun d(tag: String, msg: String, throwable: Throwable? = null) {
        if (throwable == null) {
            logger.debug { "[$tag] $msg" }
        } else {
            logger.debug(throwable) { "[$tag] $msg" }
        }
        dispatch(LogLevel.DEBUG, tag, msg, throwable)
    }

    fun i(tag: String, msg: String, throwable: Throwable? = null) {
        if (throwable == null) {
            logger.info { "[$tag] $msg" }
        } else {
            logger.info(throwable) { "[$tag] $msg" }
        }
        dispatch(LogLevel.INFO, tag, msg, throwable)
    }

    fun w(tag: String, msg: String, throwable: Throwable? = null) {
        if (throwable == null) {
            logger.warn { "[$tag] $msg" }
        } else {
            logger.warn(throwable) { "[$tag] $msg" }
        }
        dispatch(LogLevel.WARN, tag, msg, throwable)
    }

    fun e(tag: String, msg: String?, throwable: Throwable? = null) {
        if (throwable == null) {
            logger.error { "[$tag] $msg" }
        } else {
            logger.error(throwable) { "[$tag] $msg" }
        }
        dispatch(LogLevel.ERROR, tag, msg.orEmpty(), throwable)
    }

    /**
     * 把日志转交文件接收器。
     * 接收器异常不能影响业务日志输出，这里统一兜底吞掉。
     */
    private fun dispatch(level: LogLevel, tag: String, msg: String, throwable: Throwable?) {
        val sink = fileSink ?: return
        runCatching { sink.write(level, tag, msg, throwable) }
    }
}
