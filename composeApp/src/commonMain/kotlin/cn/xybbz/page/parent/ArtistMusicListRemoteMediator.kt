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

package cn.xybbz.page.parent

import androidx.paging.ExperimentalPagingApi
import cn.xybbz.api.client.IDataSourceParentServer
import cn.xybbz.api.client.data.XyResponse
import cn.xybbz.common.constants.RemoteIdConstants
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.localdata.enums.MusicDataTypeEnum

@OptIn(ExperimentalPagingApi::class)
class ArtistMusicListRemoteMediator(
    private val artistId: String,
    private val artistName: String,
    private val datasourceServer: IDataSourceParentServer,
    private val db: LocalDatabaseClient,
    private val connectionId: Long
) : DefaultRemoteMediator<XyMusic, XyMusic>(
    db,
    RemoteIdConstants.ARTIST + RemoteIdConstants.MUSIC + artistId + connectionId,
    connectionId
) {

    /**
     * 获得远程服务对象列表
     * @param [loadKey] 页码 从0开始
     * @param [pageSize] 页面大小
     */
    override suspend fun getRemoteServerObjectList(
        loadKey: Int,
        pageSize: Int
    ): XyResponse<XyMusic> {
        return datasourceServer.selectMusicListByArtistServer(
            artistId = artistId,
            artistName = artistName,
            pageSize = pageSize,
            startIndex = loadKey * pageSize
        )
    }

    /**
     * 删除本地数据库对象列表
     */
    override suspend fun removeLocalObjectList() {
        db.musicDao.removeByType(MusicDataTypeEnum.ARTIST, artistId)
    }

    /**
     * 存储对象列表到本地数据库
     */
    override suspend fun saveBatchLocalObjectList(items: List<XyMusic>) {
        // 先确保艺术家记录存在，否则写入艺术家音乐关联表会触发外键约束失败
        datasourceServer.ensureArtistExists(artistId, artistName)
        datasourceServer.saveBatchMusic(
            items,
            MusicDataTypeEnum.ARTIST,
            artistId = artistId
        )
    }
}