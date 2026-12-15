package cn.xybbz.download.core

import android.os.Environment
import android.os.StatFs
import cn.xybbz.localdata.enums.DownloadStatus
import cn.xybbz.download.utils.ensureDirectoryWithFileKit
import cn.xybbz.download.utils.resolvePublicDownloadsSubdirectory
import cn.xybbz.platform.ContextWrapper
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.exhausted
import io.ktor.utils.io.readAvailable
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import kotlin.time.Clock

internal actual fun platformDefaultDownloadDirectoryPath(contextWrapper: ContextWrapper): String {
    val context = contextWrapper.context
    val publicDownloadsSubdirectory = resolvePublicDownloadsSubdirectory(contextWrapper)
    return (Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        ?.let { File(it, publicDownloadsSubdirectory) }
        ?: File(context.filesDir, "downloads")).absolutePath
}

internal actual fun createPlatformTempDownloadFilePath(
    contextWrapper: ContextWrapper,
    downloadDirectory: String,
): String {
    // Android 10+ 的分区存储不允许应用直接用 File 写公共 Downloads 目录，
    // 临时文件统一放到应用私有外部目录，下载完成后再通过 MediaStore 复制到公开下载目录。
    val directory = contextWrapper.context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        ?: contextWrapper.context.filesDir
    // 父目录创建统一走 FileKit，平台层只负责 Android 临时文件命名。
    ensureDirectoryWithFileKit(directory.absolutePath)
    return File.createTempFile("download_", ".tmp", directory).absolutePath
}

// Android 端优先通过 StatFs 查询可用空间，失败时退回 File.usableSpace。
internal actual fun platformUsableSpace(
    path: String,
    contextWrapper: ContextWrapper,
    fallbackDirectory: String,
): Long {
    val fallback = fallbackDirectory.takeIf { it.isNotBlank() }?.let(::File)
        ?: contextWrapper.context.cacheDir
    val target = resolveSpaceTarget(path, fallback)
    return runCatching {
        StatFs(target.absolutePath).availableBytes
    }.getOrElse {
        target.usableSpace
    }.coerceAtLeast(0L)
}

// Android 端使用标准 MessageDigest 计算普通文件 MD5。
internal actual fun platformFileMd5(path: String): String {
    val digest = MessageDigest.getInstance("MD5")
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    FileInputStream(File(path)).use { input ->
        while (true) {
            val bytesRead = input.read(buffer)
            if (bytesRead == -1) {
                break
            }
            digest.update(buffer, 0, bytesRead)
        }
    }
    return digest.digest().joinToString("") { byte ->
        (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
    }
}

@Suppress("BlockingMethodInNonBlockingContext")
internal actual suspend fun writeResponseToPlatformFile(
    path: String,
    startOffset: Long,
    contextWrapper: ContextWrapper?,
    expectedTotalBytes: Long,
    source: ByteReadChannel,
    onChunkWritten: suspend (currentBytes: Long) -> DownloadStatus,
): DownloadWriteResult {
    val targetFile = File(path)
    targetFile.parentFile?.absolutePath?.let(::ensureDirectoryWithFileKit)
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var currentBytes = startOffset
    // 记录上次空间校验时的写入位置，避免每个小分片都查询文件系统。
    var lastSpaceCheckBytes = startOffset
    // 记录上次空间校验时间，防止低速下载长时间不触发字节阈值。
    var lastSpaceCheckTime = Clock.System.now().toEpochMilliseconds()
    // 记录上次磁盘同步时的写入位置，避免每个小分片都 force。
    var lastSyncBytes = startOffset
    // 记录上次磁盘同步时间，覆盖低速下载长时间不触发字节阈值的场景。
    var lastSyncTime = lastSpaceCheckTime

    // 写入开始前先做一次空间兜底校验，避免打开文件后才发现磁盘不足。
    contextWrapper?.let {
        DownloadStorageGuard.ensureWriteCanContinue(
            path = path,
            currentBytes = currentBytes,
            expectedTotalBytes = expectedTotalBytes,
            contextWrapper = it,
        )
    }

    // 调用方已经通过 flowOn(Dispatchers.IO) 保证这段阻塞文件 IO 运行在 IO 线程池。
    RandomAccessFile(targetFile, "rw").use { output ->
        // 断点续传必须裁剪旧尾部并 seek 到断点，FileKit sink 不能替代这类随机写入。
        output.setLength(startOffset)
        output.seek(startOffset)

        while (!source.exhausted()) {
            val bytesRead = source.readAvailable(buffer, 0, buffer.size)
            if (bytesRead == -1) {
                break
            }
            if (bytesRead == 0) {
                continue
            }

            // 写入过程中按字节间隔或时间间隔周期性检查空间，处理外部进程抢占磁盘的情况。
            contextWrapper?.let {
                val currentTime = Clock.System.now().toEpochMilliseconds()
                val shouldCheckSpace =
                    currentBytes - lastSpaceCheckBytes >= DownloadStorageGuard.WRITE_SPACE_CHECK_INTERVAL_BYTES ||
                            currentTime - lastSpaceCheckTime >= DownloadStorageGuard.WRITE_SPACE_CHECK_INTERVAL_MILLIS
                if (shouldCheckSpace) {
                    DownloadStorageGuard.ensureWriteCanContinue(
                        path = path,
                        currentBytes = currentBytes,
                        expectedTotalBytes = expectedTotalBytes,
                        contextWrapper = it,
                    )
                    lastSpaceCheckBytes = currentBytes
                    lastSpaceCheckTime = currentTime
                }
            }

            output.write(buffer, 0, bytesRead)
            currentBytes += bytesRead

            val syncCheckTime = Clock.System.now().toEpochMilliseconds()
            val shouldSync =
                currentBytes - lastSyncBytes >= DOWNLOAD_SYNC_INTERVAL_BYTES ||
                        syncCheckTime - lastSyncTime >= DOWNLOAD_SYNC_INTERVAL_MILLIS
            if (shouldSync) {
                output.channel.force(true)
                lastSyncBytes = currentBytes
                lastSyncTime = syncCheckTime
            }

            // 每个分片写完都把控制权还给上层，便于暂停/取消即时生效。
            when (onChunkWritten(currentBytes)) {
                DownloadStatus.PAUSED -> {
                    output.channel.force(true)
                    return DownloadWriteResult(DownloadStatus.PAUSED, currentBytes)
                }

                DownloadStatus.CANCEL ->
                    return DownloadWriteResult(DownloadStatus.CANCEL, currentBytes)

                else -> Unit
            }
        }
        output.channel.force(true)
    }

    return DownloadWriteResult(DownloadStatus.COMPLETED, currentBytes)
}

// 查询磁盘空间时路径可能还不存在，因此逐级回退到已存在的父目录。
private fun resolveSpaceTarget(path: String, fallbackDirectory: File): File {
    val rawTarget = path.takeIf { it.isNotBlank() }?.let(::File) ?: fallbackDirectory
    val absoluteTarget = rawTarget.absoluteFile
    return generateSequence(absoluteTarget) { it.parentFile }
        .firstOrNull { it.exists() }
        ?.let { if (it.isFile) it.parentFile ?: it else it }
        ?: fallbackDirectory
}
