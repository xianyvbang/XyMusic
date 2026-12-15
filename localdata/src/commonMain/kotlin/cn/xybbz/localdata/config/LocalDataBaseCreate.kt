package cn.xybbz.localdata.config

import cn.xybbz.database.getRoomDatabase
import cn.xybbz.platform.ContextWrapper

internal const val DB_FILE_NAME = "appData.db"

/**
 * 创建LocalDatabaseClient对象
 */
fun getLocalRoomDatabase(contextWrapper: ContextWrapper): LocalDatabaseClient {
    return getRoomDatabase(
        DB_FILE_NAME,
        contextWrapper,
        Migration_4_5,
        Migration_5_6,
        Migration_6_7,
        Migration_7_8,
        Migration_8_9,
        Migration_9_10,
        Migration_10_11,
        Migration_11_12,
        Migration_12_13,
        Migration_13_14,
        Migration_14_15,
        Migration_15_16,
        Migration_16_17
    )
}
