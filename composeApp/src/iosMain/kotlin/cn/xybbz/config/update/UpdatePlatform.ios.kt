package cn.xybbz.config.update

import cn.xybbz.platform.ContextWrapper

/**
 * iOS 不支持应用内自更新，关于页不展示更新入口。
 */
actual val supportsSelfUpdate: Boolean = false

/**
 * iOS 没有应用内更新包扩展名。
 */
actual val updatePackageSuffix: String? = null

/**
 * iOS 暂不支持调起本地安装包。
 *
 * @return 固定返回 false。
 */
actual suspend fun installUpdatePackage(
    contextWrapper: ContextWrapper,
    filePath: String,
): Boolean = false
