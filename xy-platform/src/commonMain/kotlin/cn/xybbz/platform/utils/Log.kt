package cn.xybbz.platform.utils

import io.github.oshai.kotlinlogging.KotlinLogging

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
 */
object Log {
    private val logger = KotlinLogging.logger {}

    fun d(tag: String, msg: String, throwable: Throwable? = null) {
        if (throwable == null) {
            logger.debug { "[$tag] $msg" }
        } else {
            logger.debug(throwable) { "[$tag] $msg" }
        }
    }

    fun i(tag: String, msg: String, throwable: Throwable? = null) {
        if (throwable == null) {
            logger.info { "[$tag] $msg" }
        } else {
            logger.info(throwable) { "[$tag] $msg" }
        }
    }

    fun w(tag: String, msg: String, throwable: Throwable? = null) {
        if (throwable == null) {
            logger.warn { "[$tag] $msg" }
        } else {
            logger.warn(throwable) { "[$tag] $msg" }
        }
    }

    fun e(tag: String, msg: String?, throwable: Throwable? = null) {
        if (throwable == null) {
            logger.error { "[$tag] $msg" }
        } else {
            logger.error(throwable) { "[$tag] $msg" }
        }
    }
}
