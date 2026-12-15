package cn.xybbz.database

import cn.xybbz.platform.ContextWrapper

/**
 * JVM 端数据库文件位于上下文指定的持久数据库目录。
 */
actual fun getDatabaseFilePath(contextWrapper: ContextWrapper, dbFileName: String): String {
    return getJvmDatabaseFile(dbFileName, contextWrapper).absolutePath
}

/**
 * JVM 端通过持久数据库目录下的主文件判断数据库是否存在。
 */
actual fun databaseFileExists(contextWrapper: ContextWrapper, dbFileName: String): Boolean {
    return getJvmDatabaseFile(dbFileName, contextWrapper).exists()
}

/**
 * JVM 端删除数据库主文件及 WAL、SHM、Journal 附属文件。
 */
actual fun deleteDatabaseFiles(contextWrapper: ContextWrapper, dbFileName: String): Boolean {
    val databaseFiles = getJvmDatabaseFiles(dbFileName, contextWrapper)
    // 主文件最后删除，保证任一附属文件清理失败时下次启动仍会重新尝试迁移清理。
    val orderedFiles = databaseFiles.drop(1) + databaseFiles.first()
    return orderedFiles.all { file ->
        !file.exists() || runCatching { file.delete() }.getOrDefault(false)
    }
}
