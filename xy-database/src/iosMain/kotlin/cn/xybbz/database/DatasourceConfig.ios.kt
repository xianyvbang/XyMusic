package cn.xybbz.database

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import cn.xybbz.platform.ContextWrapper
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

actual inline fun <reified T : DatabaseClient> createDatabaseClientBuilder(
    dbFileName: String,
    contextWrapper: ContextWrapper
): RoomDatabase.Builder<T> {
    val dbFilePath = documentDirectory() + "/${dbFileName}"
    return Room.databaseBuilder<T>(
        name = dbFilePath,
    )
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
}

@OptIn(ExperimentalForeignApi::class)
fun documentDirectory(): String {
    val documentDirectory = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = false,
        error = null,
    )
    return requireNotNull(documentDirectory?.path)
}

/**
 * iOS 端数据库文件位于文档目录。
 */
actual fun getDatabaseFilePath(contextWrapper: ContextWrapper, dbFileName: String): String {
    return documentDirectory() + "/${dbFileName}"
}

/**
 * iOS 端通过文档目录下的主文件判断数据库是否存在。
 */
@OptIn(ExperimentalForeignApi::class)
actual fun databaseFileExists(contextWrapper: ContextWrapper, dbFileName: String): Boolean {
    return NSFileManager.defaultManager.fileExistsAtPath(getDatabaseFilePath(contextWrapper, dbFileName))
}

/**
 * iOS 端删除数据库主文件及 WAL、SHM、Journal 附属文件。
 */
@OptIn(ExperimentalForeignApi::class)
actual fun deleteDatabaseFiles(contextWrapper: ContextWrapper, dbFileName: String): Boolean {
    val basePath = getDatabaseFilePath(contextWrapper, dbFileName)
    val fileManager = NSFileManager.defaultManager
    // 主文件最后删除，保证任一附属文件清理失败时下次启动仍会重新尝试迁移清理。
    return listOf("-wal", "-shm", "-journal", "").all { suffix ->
        val path = basePath + suffix
        if (!fileManager.fileExistsAtPath(path)) {
            true
        } else {
            fileManager.removeItemAtPath(path, error = null)
        }
    }
}
