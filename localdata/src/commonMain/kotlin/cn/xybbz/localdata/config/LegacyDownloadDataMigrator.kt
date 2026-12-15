package cn.xybbz.localdata.config

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import cn.xybbz.database.databaseFileExists
import cn.xybbz.database.deleteDatabaseFiles
import cn.xybbz.database.getDatabaseFilePath
import cn.xybbz.database.withTransaction
import cn.xybbz.localdata.data.download.XyDownload
import cn.xybbz.localdata.enums.DownloadStatus
import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.utils.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 旧下载库一次性数据迁移器。
 *
 * 负责把独立下载库 downloadData.db 中的 xy_download 记录导入主库，
 * 导入成功后删除旧库文件；失败时保留旧库，等待下次启动重试。
 */
class LegacyDownloadDataMigrator(
    private val db: LocalDatabaseClient,
    private val contextWrapper: ContextWrapper,
) {
    // 防止多个启动流程并发执行旧库迁移。
    private val mutex = Mutex()

    /**
     * 检测并迁移旧下载库数据，重复调用保持幂等。
     */
    suspend fun migrateIfNeeded() {
        mutex.withLock {
            try {
                if (!databaseFileExists(contextWrapper, LEGACY_DB_FILE_NAME)) {
                    return@withLock
                }
                val tasks = readLegacyTasks()
                if (tasks.isNotEmpty()) {
                    db.withTransaction {
                        tasks.chunked(INSERT_BATCH_SIZE).forEach { batch ->
                            db.downloadDao.insertIgnore(*batch.toTypedArray())
                        }
                    }
                }
                val deleted = deleteDatabaseFiles(contextWrapper, LEGACY_DB_FILE_NAME)
                if (deleted) {
                    Log.i(TAG, "旧下载库迁移完成，导入任务数：${tasks.size}")
                } else {
                    Log.w(TAG, "旧下载库迁移完成，但旧库文件清理失败，将在下次启动重试")
                }
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (throwable: Throwable) {
                // 迁移失败不阻塞应用启动，保留旧库文件等待下次启动重试。
                Log.e(TAG, "旧下载库迁移失败，保留旧库等待下次启动重试", throwable)
            }
        }
    }

    /**
     * 读取旧下载库中的全部任务，兼容 v1（无 expectedMd5）和 v2（有 expectedMd5）表结构。
     */
    private fun readLegacyTasks(): List<XyDownload> {
        val oldDbPath = getDatabaseFilePath(contextWrapper, LEGACY_DB_FILE_NAME)
        return BundledSQLiteDriver().open(oldDbPath).use { connection ->
            if (!tableExists(connection)) {
                return emptyList()
            }
            val hasExpectedMd5 = columnExists(connection, "expectedMd5")
            val expectedMd5Column = if (hasExpectedMd5) "expectedMd5" else "NULL"
            val sql = """
                SELECT id, url, fileName, filePath, fileSize, tempFilePath, $expectedMd5Column,
                       typeData, progress, totalBytes, downloadedBytes, status, error,
                       uid, title, cover, duration, mediaLibraryId, libraryId,
                       extend, data, updateTime, createTime
                FROM xy_download
            """.trimIndent()
            val tasks = mutableListOf<XyDownload>()
            connection.prepare(sql).use { statement ->
                while (statement.step()) {
                    val statusText = statement.getText(11)
                    val status = runCatching { DownloadStatus.valueOf(statusText) }.getOrNull()
                    if (status == null) {
                        Log.w(TAG, "跳过未知下载状态的任务，状态值：$statusText")
                        continue
                    }
                    tasks.add(
                        XyDownload(
                            id = statement.getLong(0),
                            url = statement.getText(1),
                            fileName = statement.getText(2),
                            filePath = statement.getText(3),
                            fileSize = statement.getLong(4),
                            tempFilePath = statement.getText(5),
                            expectedMd5 = if (hasExpectedMd5 && !statement.isNull(6)) {
                                statement.getText(6)
                            } else {
                                null
                            },
                            typeData = statement.getText(7),
                            progress = statement.getDouble(8).toFloat(),
                            totalBytes = statement.getLong(9),
                            downloadedBytes = statement.getLong(10),
                            status = status,
                            error = nullableText(statement, 12),
                            uid = nullableText(statement, 13),
                            title = nullableText(statement, 14),
                            cover = nullableText(statement, 15),
                            duration = nullableLong(statement, 16),
                            mediaLibraryId = nullableText(statement, 17),
                            libraryId = nullableText(statement, 18),
                            extend = nullableText(statement, 19),
                            data = nullableText(statement, 20),
                            updateTime = statement.getLong(21),
                            createTime = statement.getLong(22),
                        )
                    )
                }
            }
            tasks
        }
    }

    /**
     * 判断旧库中是否存在下载任务表。
     */
    private fun tableExists(connection: androidx.sqlite.SQLiteConnection): Boolean {
        return connection.prepare(
            "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'xy_download' LIMIT 1"
        ).use { statement ->
            statement.step()
        }
    }

    /**
     * 判断旧任务表是否包含指定列。
     */
    private fun columnExists(connection: androidx.sqlite.SQLiteConnection, columnName: String): Boolean {
        return connection.prepare("PRAGMA table_info('xy_download')").use { statement ->
            var found = false
            while (statement.step()) {
                if (statement.getText(1) == columnName) {
                    found = true
                    break
                }
            }
            found
        }
    }

    /**
     * 读取可空文本列。
     */
    private fun nullableText(statement: androidx.sqlite.SQLiteStatement, index: Int): String? {
        return if (statement.isNull(index)) null else statement.getText(index)
    }

    /**
     * 读取可空长整型列。
     */
    private fun nullableLong(statement: androidx.sqlite.SQLiteStatement, index: Int): Long? {
        return if (statement.isNull(index)) null else statement.getLong(index)
    }

    companion object {
        // 旧下载库文件名，以该文件是否存在作为是否还需要迁移的判断依据。
        const val LEGACY_DB_FILE_NAME = "downloadData.db"

        // 日志标签。
        private const val TAG = "LegacyDownloadDataMigrator"

        // 单次事务内批量插入的任务数量。
        private const val INSERT_BATCH_SIZE = 200
    }
}
