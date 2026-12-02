/*
 *   XyMusic
 *   Copyright (C) 2023 xianyvbang
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 */

package cn.xybbz.config.recommender

import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.localdata.enums.MusicDataTypeEnum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

class RecentHistoryCache(
    private val db: LocalDatabaseClient,
    private val maxSize: Int = 100
) {

    suspend fun addAll(songs: List<XyMusic>, connectionId: Long) = withContext(Dispatchers.IO) {
        val mediaLibraryId = db.connectionConfigDao
            .selectConnectionConfig()
            ?.libraryIds
            ?.joinToString(",")
        db.musicDao.saveBatch(
            songs,
            MusicDataTypeEnum.RECOMMEND,
            connectionId,
            mediaLibraryId = mediaLibraryId
        )
        val songIds = db.recentHistoryDao.maxSizeSongIds(maxSize)
        db.recentHistoryDao.trimToMaxSize(maxSize)
        if (songIds.isNotEmpty())
            db.musicDao.removeByType(MusicDataTypeEnum.RECOMMEND, itemIds = songIds)
    }

    /**
     * 一次性获取推荐历史歌曲 id 快照。
     * 调用方在单次生成流程内复用该集合，避免多次查库与 List 线性查找。
     */
    suspend fun snapshot(): Set<String> = withContext(Dispatchers.IO) {
        db.recentHistoryDao.getAllIds().toSet()
    }
}
