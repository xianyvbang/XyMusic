package cn.xybbz.platform.constants

/**
 * 跨模块共享的基础常量。
 *
 * 放在 xy-platform commonMain，供 api、localdata、download、composeApp 等模块复用，
 * 避免同一取值在多个模块中重复定义。
 */
object PlatformConstants {

    /**
     * 应用名称。
     */
    const val APP_NAME = "XyMusic"

    /**
     * 艺术家名称与 id 的默认分隔符。
     */
    const val ARTIST_DELIMITER = ","

    /**
     * 艺术家名称与 id 的分号分隔符。
     */
    const val ARTIST_DELIMITER_SEMICOLON = ";"

    /**
     * 斜杠分隔符。
     */
    const val SLASH_DELIMITER = "/"

    /**
     * 默认 id 占位符（字符串形态）。
     */
    const val ID_PLACEHOLDER = "-1"

    /**
     * 无效下标/无效数值占位（整数形态）。
     */
    const val INVALID_INDEX = -1

    /**
     * 下载任务在 Work 参数中使用的唯一 id 键。
     */
    const val DOWNLOAD_ID = "download_id"

    /**
     * 默认代理地址。
     */
    const val DEFAULT_PROXY_ADDRESS = "127.0.0.1:7890"
}
