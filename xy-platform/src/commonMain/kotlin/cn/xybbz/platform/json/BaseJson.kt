package cn.xybbz.platform.json

import kotlinx.serialization.json.Json

/**
 * 跨模块共享的 JSON 编解码基础配置。
 *
 * 网络层、持久层、各平台缓存层都从这里派生自己的 [Json] 实例，避免同一套基础配置重复书写。
 * 各使用点通过 `Json(from = baseJson) { ... }` 叠加自己的差异化开关（如缓存索引需要 `prettyPrint`、
 * 偏好存储需要 `coerceInputValues`），这样既复用基础配置，又不会互相影响。
 *
 * 当前包含的配置项：
 * 1. `ignoreUnknownKeys`：JSON 多字段不报错，便于后续增删字段兼容旧数据。
 * 2. `encodeDefaults`：默认值也写入，保证持久化内容自描述完整。
 * 3. `explicitNulls`：null 不输出，减少冗余字段。
 */
val baseJson: Json = Json {
    // JSON 多字段不报错，兼容旧版本或未来版本写入的字段
    ignoreUnknownKeys = true
    // 默认值也写入，便于排查和自描述
    encodeDefaults = true
    // null 字段不输出
    explicitNulls = false
}
