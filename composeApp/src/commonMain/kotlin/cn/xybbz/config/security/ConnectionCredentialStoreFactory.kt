package cn.xybbz.config.security

import org.koin.core.annotation.Singleton

/** 连接凭据在系统安全存储中统一使用的服务名称。 */
internal const val CONNECTION_CREDENTIALS_SERVICE = "cn.xybbz.connection.credentials"

/**
 * 连接凭据存储工厂。
 */
@Singleton
expect class ConnectionCredentialStoreFactory() {
    /**
     * 返回当前平台使用的凭据存储实现。
     */
    fun create(): ConnectionCredentialStore
}
