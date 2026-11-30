package cn.xybbz.config.update

import cn.xybbz.platform.ContextWrapper

/**
 * 当前平台是否支持应用内检查与下载更新。
 *
 * Android 与 JVM 支持；iOS 受系统限制不支持自更新，返回 false 用于隐藏入口。
 */
expect val supportsSelfUpdate: Boolean

/**
 * 当前平台更新包扩展名。
 *
 * Android 为 ".apk"，JVM 为 ".msi"，不支持自更新的平台返回 null。
 */
expect val updatePackageSuffix: String?

/**
 * 调起当前平台的系统安装流程。
 *
 * @param contextWrapper 平台上下文包装，用于 Android 获取包名与启动安装 Intent。
 * @param filePath 已下载完成的更新包本地路径。
 * @return 是否成功调起安装流程。
 */
expect suspend fun installUpdatePackage(
    contextWrapper: ContextWrapper,
    filePath: String,
): Boolean
