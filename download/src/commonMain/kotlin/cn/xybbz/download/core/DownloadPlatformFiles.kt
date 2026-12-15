package cn.xybbz.download.core

import cn.xybbz.localdata.enums.DownloadStatus
import cn.xybbz.download.utils.deleteFileIfEmptyWithFileKit
import cn.xybbz.download.utils.deleteFileWithFileKit
import cn.xybbz.download.utils.fileLengthWithFileKit
import cn.xybbz.platform.ContextWrapper
import io.ktor.utils.io.ByteReadChannel

// 下载临时文件累计写入达到该阈值时做一次磁盘同步，避免每个分片都 fsync。
internal const val DOWNLOAD_SYNC_INTERVAL_BYTES = 8L * 1024L * 1024L

// 下载临时文件距离上次同步超过该时间时做一次磁盘同步，覆盖低速下载场景。
internal const val DOWNLOAD_SYNC_INTERVAL_MILLIS = 10_000L

// 下载过程中和文件系统相关的能力统一从这里走 expect/actual，避免 commonMain 直接碰平台 API。
internal data class DownloadWriteResult(
    val status: DownloadStatus,
    val totalBytesWritten: Long,
)

internal object DownloadPlatformFiles {
    // 解析平台默认下载目录。
    fun defaultDownloadDirectory(contextWrapper: ContextWrapper): String =
        platformDefaultDownloadDirectoryPath(contextWrapper)

    // 创建下载使用的临时文件路径；临时文件与实际下载目录保持一致，不再使用独立临时目录。
    fun createTempDownloadFilePath(
        contextWrapper: ContextWrapper,
        downloadDirectory: String,
    ): String =
        createPlatformTempDownloadFilePath(contextWrapper, downloadDirectory)

    fun fileLength(path: String): Long = fileLengthWithFileKit(path)

    // 计算普通文件的 MD5，供下载完成和迁移后的完整性校验使用。
    fun fileMd5(path: String): String = platformFileMd5(path)

    // 查询指定路径所在磁盘当前可用空间；fallbackDirectory 为空时使用平台默认下载目录。
    fun usableSpace(
        path: String,
        contextWrapper: ContextWrapper,
        fallbackDirectory: String = "",
    ): Long =
        platformUsableSpace(path, contextWrapper, fallbackDirectory)

    suspend fun deleteFile(path: String): Boolean = deleteFileWithFileKit(path)

    suspend fun deleteFileIfEmpty(path: String): Boolean = deleteFileIfEmptyWithFileKit(path)

    // 将网络响应持续写入文件，并在每个分片后回调上层决定是否继续；上下文和预期总大小用于写入中兜底校验磁盘空间。
    suspend fun writeResponseToFile(
        path: String,
        startOffset: Long,
        contextWrapper: ContextWrapper?,
        expectedTotalBytes: Long,
        source: ByteReadChannel,
        onChunkWritten: suspend (currentBytes: Long) -> DownloadStatus,
    ): DownloadWriteResult =
        writeResponseToPlatformFile(
            path = path,
            startOffset = startOffset,
            contextWrapper = contextWrapper,
            expectedTotalBytes = expectedTotalBytes,
            source = source,
            onChunkWritten = onChunkWritten,
        )
}

// 默认下载目录依赖平台上下文，只返回路径，目录创建由 commonMain 统一交给 FileKit。
internal expect fun platformDefaultDownloadDirectoryPath(contextWrapper: ContextWrapper): String

// 临时文件创建需要平台生成唯一文件名；Android 因分区存储落在应用私有目录，其它平台直接落在实际下载目录。
internal expect fun createPlatformTempDownloadFilePath(
    contextWrapper: ContextWrapper,
    downloadDirectory: String,
): String

// 查询路径所在磁盘可用空间；path 为空时回退到 fallbackDirectory（空则用平台默认目录）。
internal expect fun platformUsableSpace(
    path: String,
    contextWrapper: ContextWrapper,
    fallbackDirectory: String,
): Long

// 计算普通路径文件的 MD5；content Uri 等平台特殊目标由平台层自行处理。
internal expect fun platformFileMd5(path: String): String

// 断点续传需要 seek/setLength，FileKit sink 不能安全替代，仍由平台层实现随机写入。
internal expect suspend fun writeResponseToPlatformFile(
    path: String,
    startOffset: Long,
    contextWrapper: ContextWrapper?,
    expectedTotalBytes: Long,
    source: ByteReadChannel,
    onChunkWritten: suspend (currentBytes: Long) -> DownloadStatus,
): DownloadWriteResult
