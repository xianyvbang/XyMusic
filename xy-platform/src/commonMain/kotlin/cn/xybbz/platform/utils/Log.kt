package cn.xybbz.platform.utils

import io.github.oshai.kotlinlogging.KotlinLogging

/**
 * 跨模块统一日志门面。
 */
object Log {
    private val logger = KotlinLogging.logger {}

    fun i(tag: String, msg: String) {
        logger.info { "[$tag] $msg" }
    }

    fun d(tag: String, msg: String) {
        logger.debug { "[$tag] $msg" }
    }

    fun e(tag: String, msg: String?) {
        logger.error { "[$tag] $msg" }
    }

    fun e(tag: String, msg: String?, e: Throwable) {
        logger.error(e) { "[$tag] $msg" }
    }
}
