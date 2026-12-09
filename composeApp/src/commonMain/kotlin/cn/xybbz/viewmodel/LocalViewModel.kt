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

package cn.xybbz.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.xybbz.assembler.MusicPlayAssembler
import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.api.converter.jsonSerializer
import cn.xybbz.common.enums.DownloadTypes
import cn.xybbz.config.music.MusicCommonController
import cn.xybbz.config.music.MusicPlayContext
import cn.xybbz.download.DownloaderManager
import cn.xybbz.download.core.DownloadListener
import cn.xybbz.download.database.DownloadDatabaseClient
import cn.xybbz.download.database.data.XyDownload
import cn.xybbz.download.enums.DownloadStatus
import cn.xybbz.download.utils.playableDownloadFilePath
import cn.xybbz.entity.data.music.OnMusicPlayParameter
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.localdata.enums.PlayerModeEnum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.KoinViewModel

/** 本地已下载歌曲行：绑定下载记录 id、排序游标、文件路径和歌曲信息。 */
data class DownloadedMusicRow(
    /** 下载记录 id，用于选择、删除和列表 key */
    val downloadId: Long,
    /** 下载记录创建时间，用于游标分页排序 */
    val createTime: Long,
    /** 下载文件最终路径 */
    val filePath: String,
    /** 解析出的歌曲信息 */
    val music: XyMusic,
)

@KoinViewModel
class LocalViewModel(
    val db: LocalDatabaseClient,
    val downloadDb: DownloadDatabaseClient,
    private val dataSourceManager: DataSourceManager,
    val musicController: MusicCommonController,
    val musicPlayContext: MusicPlayContext,
    // 本地歌曲删除需要借助下载管理器同步清理下载记录和磁盘文件
    private val downloaderManager: DownloaderManager
) : ViewModel() {

    val favoriteSet = db.musicDao.selectFavoriteListFlow()

    /** 本地已完成歌曲数量，用于空态与全选判断。 */
    val localMusicCount: StateFlow<Int> =
        downloadDb.downloadDao.getAllMusicTasksCountFlow(
            notTypeData = DownloadTypes.APK.toString(),
            status = DownloadStatus.COMPLETED,
            mediaLibraryId = dataSourceManager.getConnectionId().toString()
        )
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0
            )

    /**
     * 本地已下载歌曲分页器：按 (createTime, id) 游标分页，每页 1000 行。
     *
     * 不使用 Room PagingSource，避免下载进度落库导致整页刷新。
     */
    val localMusicPager = CursorPager<DownloadedMusicRow>(
        scope = viewModelScope,
        idOf = { it.downloadId },
        loadPage = { cursor ->
            // JSON 解析耗时，放到默认调度器执行
            withContext(Dispatchers.Default) {
                val tasks = downloadDb.downloadDao.selectMusicTasksByStatusAfter(
                    notTypeData = DownloadTypes.APK.toString(),
                    status = DownloadStatus.COMPLETED,
                    mediaLibraryId = dataSourceManager.getConnectionId().toString(),
                    lastCreateTime = cursor?.createTime,
                    lastId = cursor?.id,
                    limit = DOWNLOAD_PAGE_SIZE
                )
                CursorPage(
                    items = tasks.mapNotNull { task ->
                        task.toLocalMusicOrNull()?.let { music ->
                            DownloadedMusicRow(task.id, task.createTime, task.filePath, music)
                        }
                    },
                    // 游标基于原始数据库行，不因解析失败而中断
                    nextCursor = tasks.lastOrNull()?.let { DownloadCursor(it.createTime, it.id) },
                    hasMore = tasks.size == DOWNLOAD_PAGE_SIZE
                )
            }
        }
    )

    /** 下载完成事件监听：把新完成的歌曲插入本地列表顶部。 */
    private val downloadListener = object : DownloadListener {
        override fun onTaskUpdated(task: XyDownload) {
            if (task.status != DownloadStatus.COMPLETED) return
            if (task.typeData == DownloadTypes.APK.toString()) return
            if (task.mediaLibraryId != dataSourceManager.getConnectionId().toString()) return
            viewModelScope.launch(Dispatchers.Default) {
                task.toLocalMusicOrNull()?.let { music ->
                    localMusicPager.insertAtTop(
                        DownloadedMusicRow(task.id, task.createTime, task.filePath, music)
                    )
                }
            }
        }
    }

    init {
        downloaderManager.addListener(downloadListener)
    }

    override fun onCleared() {
        downloaderManager.removerListener(downloadListener)
        super.onCleared()
    }

    /** 页面首次展示时加载本地歌曲第一页。 */
    fun ensureLocalMusicLoaded() = localMusicPager.ensureFirstPageLoaded()

    /** 列表触底时加载下一页。 */
    fun loadMoreLocalMusic() = localMusicPager.loadMore()

    /** 查询当前媒体库下全部已完成音乐任务 id，用于全选。 */
    suspend fun getAllLocalDownloadIds(): List<Long> =
        downloadDb.downloadDao.selectMusicTaskIdsByStatus(
            notTypeData = DownloadTypes.APK.toString(),
            status = DownloadStatus.COMPLETED,
            mediaLibraryId = dataSourceManager.getConnectionId().toString()
        )

    /**
     * 播放本地歌曲。
     *
     * 只使用当前已加载的行，不查询、不解析完整列表。
     *
     * @param downloadRows 当前列表已加载的本地歌曲行
     */
    fun musicList(
        onMusicPlayParameter: OnMusicPlayParameter,
        downloadRows: List<DownloadedMusicRow>,
        playerModeEnum: PlayerModeEnum? = null
    ) {
        viewModelScope.launch {
            val downloadPathMap = downloadRows.mapNotNull { row ->
                playableDownloadFilePath(row.filePath)?.let { filePath ->
                    row.music.itemId to filePath
                }
            }.toMap()

            musicPlayContext.musicList(
                onMusicPlayParameter,
                downloadRows.map { row ->
                    MusicPlayAssembler.toPlayMusic(
                        music = row.music,
                        ifFavoriteStatus = db.musicDao.selectIfFavoriteByMusic(row.music.itemId),
                        filePath = downloadPathMap[row.music.itemId]
                    )
                },
                playerModeEnum
            )
        }
    }

    /** 把下载记录解析为本地歌曲，数据缺失时返回 null。 */
    private fun XyDownload.toLocalMusicOrNull(): XyMusic? {
        return data?.let {
            runCatching { jsonSerializer.decodeFromString<XyMusic>(it) }.getOrNull()
        }
    }

    /**
     * 按下载记录 id 删除本地已下载歌曲，同时清理下载记录与磁盘上的音乐文件。
     *
     * @param downloadIds 需要删除的下载任务 id 列表，支持批量删除。
     */
    fun deleteLocalMusicByIds(downloadIds: List<Long>) {
        if (downloadIds.isEmpty()) {
            return
        }
        viewModelScope.launch {
            // 直接按下载记录 id 删除，文件与记录由下载调度器同步清理
            downloaderManager.deleteAndAwait(*downloadIds.toLongArray(), deleteFile = true)
            // 删除后本地移除行，避免整页重新查询
            localMusicPager.removeByIds(downloadIds.toSet())
        }
    }
}
