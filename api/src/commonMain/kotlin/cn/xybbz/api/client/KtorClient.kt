package cn.xybbz.api.client

import cn.xybbz.api.constants.ApiConstants.DEFAULT_TIMEOUT_MILLISECONDS
import cn.xybbz.api.converter.ValidatingJsonConverter
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.ProxyConfig
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders

expect fun provideClient(): HttpClient

expect fun provideClient(proxy: ProxyConfig?): HttpClient

internal fun HttpClientConfig<*>.installXyCommonClientConfig() {
    install(Logging) {
        logger = object : Logger {
            private val logger = KotlinLogging.logger {}
            override fun log(message: String) {
                logger.info { HttpLogSanitizer.sanitize(message) }
            }
        }
        level = if (KtorClient.debug) LogLevel.ALL else LogLevel.NONE
        // 下载核心的请求统一携带 Range 头，响应体是 APK/音频等大二进制流。
        // 这类响应一旦进入 HTTP 日志，Ktor 的二进制探测可能误判为文本而整包读入内存，
        // 既会刷出大量乱码日志，也会拖慢下载甚至导致内存溢出，因此不记录下载请求的日志。
        filter { request -> request.headers[HttpHeaders.Range] == null }
    }
    install(ContentNegotiation) {
        // 使用带业务状态校验的 JSON 转换器，Subsonic 响应反序列化后立即校验 status
        register(ContentType.Application.Json, ValidatingJsonConverter())
    }
    install(HttpTimeout) {
        requestTimeoutMillis = DEFAULT_TIMEOUT_MILLISECONDS
        connectTimeoutMillis = DEFAULT_TIMEOUT_MILLISECONDS
        socketTimeoutMillis = DEFAULT_TIMEOUT_MILLISECONDS
    }
}
