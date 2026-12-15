package cn.xybbz.database

import cn.xybbz.platform.ContextWrapper

/**
 * 获取数据库文件在当前平台的完整路径。
 */
expect fun getDatabaseFilePath(contextWrapper: ContextWrapper, dbFileName: String): String

/**
 * 判断数据库主文件在当前平台是否存在。
 */
expect fun databaseFileExists(contextWrapper: ContextWrapper, dbFileName: String): Boolean

/**
 * 删除数据库主文件及其 WAL、SHM、Journal 附属文件。
 */
expect fun deleteDatabaseFiles(contextWrapper: ContextWrapper, dbFileName: String): Boolean
