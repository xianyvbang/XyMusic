package cn.xybbz.database

import cn.xybbz.platform.ContextWrapper
import java.io.File

/**
 * Android 端数据库文件位于应用私有数据库目录。
 */
actual fun getDatabaseFilePath(contextWrapper: ContextWrapper, dbFileName: String): String {
    return contextWrapper.context.getDatabasePath(dbFileName).absolutePath
}

/**
 * Android 端通过应用私有数据库目录下的主文件判断数据库是否存在。
 */
actual fun databaseFileExists(contextWrapper: ContextWrapper, dbFileName: String): Boolean {
    return contextWrapper.context.getDatabasePath(dbFileName).exists()
}

/**
 * Android 端删除数据库主文件及 WAL、SHM、Journal 附属文件。
 */
actual fun deleteDatabaseFiles(contextWrapper: ContextWrapper, dbFileName: String): Boolean {
    val databaseFile = contextWrapper.context.getDatabasePath(dbFileName)
    val databasePath = databaseFile.absolutePath
    // 主文件最后删除，保证任一附属文件清理失败时下次启动仍会重新尝试迁移清理。
    val databaseFiles = listOf(
        File("$databasePath-wal"),
        File("$databasePath-shm"),
        File("$databasePath-journal"),
        databaseFile,
    )
    return databaseFiles.all { file ->
        !file.exists() || file.delete()
    }
}
