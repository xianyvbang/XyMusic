package cn.xybbz.localdata.config

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import cn.xybbz.database.getDatabaseFilePath
import cn.xybbz.database.getRoomDatabase
import cn.xybbz.localdata.data.download.XyDownload
import cn.xybbz.localdata.enums.DownloadStatus
import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.constants.PlatformConstants
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 旧下载库数据迁移测试。
 */
class LegacyDownloadDataMigratorTest {

    /**
     * v1 旧库没有 expectedMd5 列，迁移后字段应完整保留且旧库文件被清理。
     */
    @Test
    fun migratesVersionOneDatabaseAndDeletesLegacyFiles() = runBlocking {
        val root = createTempDirectory()
        val contextWrapper = createTestContextWrapper(root)
        val db = getRoomDatabase<LocalDatabaseClient>("appData.db", contextWrapper)
        try {
            val legacyPath = createLegacyDatabase(contextWrapper, includeExpectedMd5 = false)
            File("$legacyPath-wal").writeText("wal")
            File("$legacyPath-shm").writeText("shm")
            File("$legacyPath-journal").writeText("journal")
            val migrator = LegacyDownloadDataMigrator(db, contextWrapper)

            migrator.migrateIfNeeded()

            val task = db.downloadDao.selectById(7L)
            assertEquals("https://example.test/v1.mp3", task?.url)
            assertEquals("v1.mp3", task?.fileName)
            assertEquals("/music/v1.mp3", task?.filePath)
            assertEquals(100L, task?.fileSize)
            assertEquals("/tmp/v1.tmp", task?.tempFilePath)
            assertNull(task?.expectedMd5)
            assertEquals("SUBSONIC", task?.typeData)
            assertEquals(100f, task?.progress)
            assertEquals(DownloadStatus.COMPLETED, task?.status)
            assertEquals("song-v1", task?.uid)
            assertEquals("media-1", task?.mediaLibraryId)
            assertEquals(1000L, task?.updateTime)
            assertEquals(900L, task?.createTime)
            assertFalse(File(legacyPath).exists())
            assertFalse(File("$legacyPath-wal").exists())
            assertFalse(File("$legacyPath-shm").exists())
            assertFalse(File("$legacyPath-journal").exists())
        } finally {
            db.close()
            root.deleteRecursively()
        }
    }

    /**
     * v2 旧库包含 expectedMd5 列，迁移后需要保留该值以及进行中的任务状态。
     */
    @Test
    fun migratesVersionTwoDatabaseWithExpectedMd5() = runBlocking {
        val root = createTempDirectory()
        val contextWrapper = createTestContextWrapper(root)
        val db = getRoomDatabase<LocalDatabaseClient>("appData.db", contextWrapper)
        try {
            createLegacyDatabase(contextWrapper, includeExpectedMd5 = true)
            val migrator = LegacyDownloadDataMigrator(db, contextWrapper)

            migrator.migrateIfNeeded()

            val task = db.downloadDao.selectById(11L)
            assertEquals("https://example.test/v2.mp3", task?.url)
            assertEquals("0123456789abcdef0123456789abcdef", task?.expectedMd5)
            assertEquals(42.5f, task?.progress)
            assertEquals(500L, task?.downloadedBytes)
            assertEquals(DownloadStatus.DOWNLOADING, task?.status)
            assertEquals("error-message", task?.error)
            assertEquals("song-v2", task?.uid)
            assertEquals("title-v2", task?.title)
            assertEquals("cover-v2", task?.cover)
            assertEquals(180000L, task?.duration)
        } finally {
            db.close()
            root.deleteRecursively()
        }
    }

    /**
     * 重复迁移不能覆盖主库中已经存在并更新过的任务进度。
     */
    @Test
    fun migrationDoesNotOverwriteExistingMainDatabaseTask() = runBlocking {
        val root = createTempDirectory()
        val contextWrapper = createTestContextWrapper(root)
        val db = getRoomDatabase<LocalDatabaseClient>("appData.db", contextWrapper)
        try {
            db.downloadDao.insert(
                XyDownload(
                    id = 5L,
                    url = "https://example.test/current.mp3",
                    fileName = "current.mp3",
                    filePath = "/music/current.mp3",
                    fileSize = 100L,
                    tempFilePath = "/tmp/current.tmp",
                    typeData = "SUBSONIC",
                    progress = 80f,
                    status = DownloadStatus.DOWNLOADING,
                    updateTime = 2000L,
                    createTime = 1000L,
                )
            )
            createLegacyDatabase(contextWrapper, includeExpectedMd5 = false)
            val migrator = LegacyDownloadDataMigrator(db, contextWrapper)

            migrator.migrateIfNeeded()

            val task = db.downloadDao.selectById(5L)
            assertEquals("https://example.test/current.mp3", task?.url)
            assertEquals(80f, task?.progress)
            assertEquals(DownloadStatus.DOWNLOADING, task?.status)
            assertFalse(
                File(
                    getDatabaseFilePath(
                        contextWrapper,
                        LegacyDownloadDataMigrator.LEGACY_DB_FILE_NAME,
                    )
                ).exists()
            )
        } finally {
            db.close()
            root.deleteRecursively()
        }
    }

    /**
     * 旧库文件损坏时迁移应吞掉异常并保留旧库文件，避免阻塞启动。
     */
    @Test
    fun corruptLegacyDatabaseIsKeptWithoutThrowing() = runBlocking {
        val root = createTempDirectory()
        val contextWrapper = createTestContextWrapper(root)
        val db = getRoomDatabase<LocalDatabaseClient>("appData.db", contextWrapper)
        try {
            val legacyPath = getDatabaseFilePath(
                contextWrapper,
                LegacyDownloadDataMigrator.LEGACY_DB_FILE_NAME,
            )
            File(legacyPath).apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6))
            }
            val migrator = LegacyDownloadDataMigrator(db, contextWrapper)

            migrator.migrateIfNeeded()

            assertTrue(File(legacyPath).exists())
            assertNull(db.downloadDao.selectById(7L))
        } finally {
            db.close()
            root.deleteRecursively()
        }
    }

    /**
     * 创建临时测试目录。
     */
    private fun createTempDirectory(): File {
        return Files.createTempDirectory("xy-legacy-download-migration-test").toFile()
    }

    /**
     * 创建隔离的 JVM 平台上下文。
     */
    private fun createTestContextWrapper(root: File): ContextWrapper {
        return ContextWrapper.createForTest(
            properties = mapOf(
                ContextWrapper.PACKAGE_NAME_PROPERTY to PlatformConstants.APP_NAME,
                ContextWrapper.DATA_ROOT_PROPERTY to File(root, "XyMusicData").absolutePath,
            ),
        )
    }

    /**
     * 创建旧下载库并写入一条测试任务，返回旧库路径。
     */
    private fun createLegacyDatabase(
        contextWrapper: ContextWrapper,
        includeExpectedMd5: Boolean,
    ): String {
        val legacyPath = getDatabaseFilePath(
            contextWrapper,
            LegacyDownloadDataMigrator.LEGACY_DB_FILE_NAME,
        )
        File(legacyPath).parentFile?.mkdirs()
        BundledSQLiteDriver().open(legacyPath).use { connection ->
            val expectedColumn = if (includeExpectedMd5) "expectedMd5 TEXT," else ""
            val expectedValue = if (includeExpectedMd5) "'0123456789abcdef0123456789abcdef'," else ""
            connection.execSQL(
                """
                CREATE TABLE xy_download (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    url TEXT NOT NULL,
                    fileName TEXT NOT NULL,
                    filePath TEXT NOT NULL,
                    fileSize INTEGER NOT NULL,
                    tempFilePath TEXT NOT NULL,
                    $expectedColumn
                    typeData TEXT NOT NULL,
                    progress REAL NOT NULL,
                    totalBytes INTEGER NOT NULL,
                    downloadedBytes INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    error TEXT,
                    uid TEXT,
                    title TEXT,
                    cover TEXT,
                    duration INTEGER,
                    mediaLibraryId TEXT,
                    libraryId TEXT,
                    extend TEXT,
                    data TEXT,
                    updateTime INTEGER NOT NULL,
                    createTime INTEGER NOT NULL
                )
                """.trimIndent()
            )
            if (includeExpectedMd5) {
                connection.execSQL(
                    """
                    INSERT INTO xy_download (
                        id, url, fileName, filePath, fileSize, tempFilePath, expectedMd5,
                        typeData, progress, totalBytes, downloadedBytes, status, error,
                        uid, title, cover, duration, mediaLibraryId, libraryId,
                        extend, data, updateTime, createTime
                    ) VALUES (
                        11, 'https://example.test/v2.mp3', 'v2.mp3', '/music/v2.mp3', 1000, '/tmp/v2.tmp',
                        $expectedValue
                        'SUBSONIC', 42.5, 1000, 500, 'DOWNLOADING', 'error-message',
                        'song-v2', 'title-v2', 'cover-v2', 180000, 'media-1', 'library-1',
                        'extend-v2', 'data-v2', 1001, 901
                    )
                    """.trimIndent()
                )
            } else {
                connection.execSQL(
                    """
                    INSERT INTO xy_download (
                        id, url, fileName, filePath, fileSize, tempFilePath,
                        typeData, progress, totalBytes, downloadedBytes, status, error,
                        uid, title, cover, duration, mediaLibraryId, libraryId,
                        extend, data, updateTime, createTime
                    ) VALUES (
                        7, 'https://example.test/v1.mp3', 'v1.mp3', '/music/v1.mp3', 100, '/tmp/v1.tmp',
                        'SUBSONIC', 100.0, 100, 100, 'COMPLETED', NULL,
                        'song-v1', 'title-v1', 'cover-v1', 120000, 'media-1', 'library-1',
                        'extend-v1', 'data-v1', 1000, 900
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    """
                    INSERT INTO xy_download (
                        id, url, fileName, filePath, fileSize, tempFilePath,
                        typeData, progress, totalBytes, downloadedBytes, status, error,
                        uid, title, cover, duration, mediaLibraryId, libraryId,
                        extend, data, updateTime, createTime
                    ) VALUES (
                        5, 'https://example.test/legacy.mp3', 'legacy.mp3', '/music/legacy.mp3', 100, '/tmp/legacy.tmp',
                        'SUBSONIC', 10.0, 100, 10, 'COMPLETED', NULL,
                        'song-legacy', 'title-legacy', 'cover-legacy', 120000, 'media-1', 'library-1',
                        'extend-legacy', 'data-legacy', 1000, 900
                    )
                    """.trimIndent()
                )
            }
        }
        return legacyPath
    }
}
