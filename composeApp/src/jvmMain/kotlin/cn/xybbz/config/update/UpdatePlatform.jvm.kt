package cn.xybbz.config.update

import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.utils.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File

/**
 * 桌面端支持应用内自更新。
 */
actual val supportsSelfUpdate: Boolean = true

/**
 * 桌面端更新包为 Windows MSI 安装包。
 */
actual val updatePackageSuffix: String? = ".msi"

/**
 * 使用系统默认打开方式调起 MSI 安装器。
 *
 * @param contextWrapper 桌面端上下文包装，本实现不直接使用。
 * @param filePath 已下载完成的 MSI 路径。
 * @return 是否成功调起安装器。
 */
actual suspend fun installUpdatePackage(
    contextWrapper: ContextWrapper,
    filePath: String,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        if (!Desktop.isDesktopSupported()) {
            return@runCatching false
        }
        val desktop = Desktop.getDesktop()
        if (!desktop.isSupported(Desktop.Action.OPEN)) {
            return@runCatching false
        }
        // Windows 下 MSI 由系统关联的安装器打开，实现覆盖安装。
        desktop.open(File(filePath))
        true
    }.getOrElse { throwable ->
        Log.e("app-update", "调起 MSI 安装失败: $filePath", throwable)
        false
    }
}
