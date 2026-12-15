package cn.xybbz.download.core

import cn.xybbz.localdata.enums.DownloadStatus
import cn.xybbz.platform.ContextWrapper
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.absolutePath
import io.github.vinceglb.filekit.createDirectories
import io.github.vinceglb.filekit.filesDir
import io.ktor.utils.io.ByteReadChannel

internal actual fun platformDefaultDownloadDirectoryPath(contextWrapper: ContextWrapper): String {
    val directory = PlatformFile(FileKit.filesDir, "Downloads")
    directory.createDirectories()
    return directory.absolutePath()
}

internal actual fun createPlatformTempDownloadFilePath(
    contextWrapper: ContextWrapper,
    downloadDirectory: String,
): String {
    // 临时文件与实际下载目录保持一致，避免跨盘移动和独立临时目录。
    val resolvedDirectory = downloadDirectory.ifBlank {
        platformDefaultDownloadDirectoryPath(contextWrapper)
    }
    val directory = PlatformFile(resolvedDirectory)
    directory.createDirectories()
    // iOS 下载调度当前未启用；这里先给出实际下载目录下的稳定临时路径入口。
    return PlatformFile(directory, "download_${kotlin.time.Clock.System.now().toEpochMilliseconds()}.tmp")
        .absolutePath()
}

// iOS 下载随机写入尚未启用，当前先返回最大值，避免误拦截；后续接入 NSFileSystemFreeSize 时替换这里。
internal actual fun platformUsableSpace(
    path: String,
    contextWrapper: ContextWrapper,
    fallbackDirectory: String,
): Long {
    return Long.MAX_VALUE
}

// iOS 下载写入尚未启用，MD5 校验等到随机写入实现时一并接入。
internal actual fun platformFileMd5(path: String): String {
    throw NotImplementedError("Download MD5 APIs are not implemented on iOS yet.")
}

internal actual suspend fun writeResponseToPlatformFile(
    path: String,
    startOffset: Long,
    contextWrapper: ContextWrapper?,
    expectedTotalBytes: Long,
    source: ByteReadChannel,
    onChunkWritten: suspend (currentBytes: Long) -> DownloadStatus,
): DownloadWriteResult {
    throw NotImplementedError("Download random-write APIs are not implemented on iOS yet.")
}
