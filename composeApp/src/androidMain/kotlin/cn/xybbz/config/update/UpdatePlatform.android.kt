package cn.xybbz.config.update

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.utils.Log
import java.io.File

/**
 * Android 支持应用内自更新。
 */
actual val supportsSelfUpdate: Boolean = true

/**
 * Android 更新包为 APK。
 */
actual val updatePackageSuffix: String? = ".apk"

/**
 * 通过 FileProvider 暴露 APK 并调起系统安装器。
 *
 * @param contextWrapper 应用上下文包装。
 * @param filePath 已下载完成的 APK 路径。
 * @return 是否成功启动安装 Intent。
 */
actual suspend fun installUpdatePackage(
    contextWrapper: ContextWrapper,
    filePath: String,
): Boolean {
    return runCatching {
        val context = contextWrapper.context
        // 安装包可能位于公共下载目录，必须通过 FileProvider 生成可临时读取的 content URI。
        val apkUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            File(filePath),
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        context.startActivity(intent)
        true
    }.getOrElse { throwable ->
        Log.e("app-update", "调起 APK 安装失败: $filePath", throwable)
        false
    }
}
