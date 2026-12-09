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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.common.enums.DownloadTypes
import cn.xybbz.download.DownloaderManager
import cn.xybbz.download.core.DownloadListener
import cn.xybbz.download.database.DownloadDatabaseClient
import cn.xybbz.download.database.data.XyDownload
import cn.xybbz.download.enums.DownloadStatus
import cn.xybbz.localdata.data.music.XyMusic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class DownloadViewModel(
    val downloadDb: DownloadDatabaseClient,
    private val datasourceServer: DataSourceManager,
    private val downloaderManager: DownloaderManager
) : ViewModel() {

    /** 下载中列表包含的状态：排队、下载中、暂停、失败。 */
    private val activeStatuses = listOf(
        DownloadStatus.QUEUED,
        DownloadStatus.DOWNLOADING,
        DownloadStatus.PAUSED,
        DownloadStatus.FAILED
    )

    /** 当前全部音乐下载任务数量。 */
    val downloadTaskCount: StateFlow<Int> =
        downloadDb.downloadDao.selectMusicTaskCountFlow(
            notTypeData = DownloadTypes.APK.toString(),
            mediaLibraryId = datasourceServer.getConnectionId().toString()
        )
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0
            )

    /** 当前下载中任务数量。 */
    val activeDownloadTaskCount: StateFlow<Int> =
        downloadDb.downloadDao.getAllMusicTasksDownloadCountFlow(
            notTypeData = DownloadTypes.APK.toString(),
            status = activeStatuses,
            mediaLibraryId = datasourceServer.getConnectionId().toString()
        )
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0
            )

    /**
     * 全部下载任务分页器：每页 1000 行，按 (createTime, id) 游标分页。
     *
     * 不使用 Room PagingSource，避免下载进度落库导致整页失效刷新。
     */
    val allTasksPager = CursorPager<XyDownload>(
        scope = viewModelScope,
        idOf = { it.id },
        loadPage = { cursor ->
            val tasks = downloadDb.downloadDao.selectMusicTasksAfter(
                notTypeData = DownloadTypes.APK.toString(),
                mediaLibraryId = datasourceServer.getConnectionId().toString(),
                lastCreateTime = cursor?.createTime,
                lastId = cursor?.id,
                limit = DOWNLOAD_PAGE_SIZE
            )
            CursorPage(
                items = tasks,
                nextCursor = tasks.lastOrNull()?.let { DownloadCursor(it.createTime, it.id) },
                hasMore = tasks.size == DOWNLOAD_PAGE_SIZE
            )
        }
    )

    /** 下载中任务分页器：同样使用游标分页，只查进行中的状态。 */
    val activeTasksPager = CursorPager<XyDownload>(
        scope = viewModelScope,
        idOf = { it.id },
        loadPage = { cursor ->
            val tasks = downloadDb.downloadDao.selectActiveMusicTasksAfter(
                notTypeData = DownloadTypes.APK.toString(),
                statuses = activeStatuses,
                mediaLibraryId = datasourceServer.getConnectionId().toString(),
                lastCreateTime = cursor?.createTime,
                lastId = cursor?.id,
                limit = DOWNLOAD_PAGE_SIZE
            )
            CursorPage(
                items = tasks,
                nextCursor = tasks.lastOrNull()?.let { DownloadCursor(it.createTime, it.id) },
                hasMore = tasks.size == DOWNLOAD_PAGE_SIZE
            )
        }
    )

    /** 进度/状态内存覆盖表：key 为任务 id，避免进度更新触发数据库查询。 */
    private val _taskUpdateMap = MutableStateFlow<Map<Long, XyDownload>>(emptyMap())
    val taskUpdateMap: StateFlow<Map<Long, XyDownload>> = _taskUpdateMap.asStateFlow()

    // 记录上一次状态，用于区分“进度更新”和“状态迁移”
    private val knownStatuses = mutableMapOf<Long, DownloadStatus>()

    /** 下载任务事件监听：维护进度覆盖与列表结构变化。 */
    private val downloadListener = object : DownloadListener {
        override fun onTaskUpdated(task: XyDownload) {
            _taskUpdateMap.update { it + (task.id to task) }

            val previous = knownStatuses[task.id]
            knownStatuses[task.id] = task.status
            val isActive = task.status in activeStatuses
            val wasActive = previous in activeStatuses

            when {
                // 新进入下载中列表
                isActive && !wasActive -> activeTasksPager.insertAtTop(task)
                // 完成、取消等离开下载中列表
                !isActive && wasActive -> activeTasksPager.removeByIds(setOf(task.id))
            }

            // 全部下载列表只在新任务出现时插入顶部，状态变化由 taskUpdateMap 覆盖展示
            if (previous == null) {
                allTasksPager.insertAtTop(task)
            }
        }
    }

    var isMultiSelectMode by mutableStateOf(false)
        private set

    var isSelectAll by mutableStateOf(false)
        private set

    val selectedTaskIds = mutableStateSetOf<Long>()

    init {
        downloaderManager.addListener(downloadListener)
    }

    override fun onCleared() {
        downloaderManager.removerListener(downloadListener)
        super.onCleared()
    }

    /** 加载全部下载任务第一页。 */
    fun ensureAllTasksLoaded() = allTasksPager.ensureFirstPageLoaded()

    /** 加载下载中任务第一页。 */
    fun ensureActiveTasksLoaded() = activeTasksPager.ensureFirstPageLoaded()

    /** 全部下载列表触底加载下一页。 */
    fun loadMoreAllTasks() = allTasksPager.loadMore()

    /** 下载中列表触底加载下一页。 */
    fun loadMoreActiveTasks() = activeTasksPager.loadMore()

    fun pauseDownload(id: Long) = downloaderManager.pause(id)
    fun resumeDownload(id: Long) = downloaderManager.resume(id)
    fun cancelDownload(id: Long) = downloaderManager.cancel(id)

    fun deleteDownload(id: Long) {
        downloaderManager.delete(id)
        // 删除后本地移除行，避免整页重新查询
        allTasksPager.removeByIds(setOf(id))
        activeTasksPager.removeByIds(setOf(id))
        _taskUpdateMap.update { it - id }
    }

    fun pauseDownloads(tasks: List<XyDownload>) {
        val ids = tasks
            .filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING }
            .map { it.id }
            .toLongArray()
        if (ids.isNotEmpty()) {
            downloaderManager.pause(*ids)
        }
    }

    fun resumeDownloads(tasks: List<XyDownload>) {
        val ids = tasks
            .filter { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED }
            .map { it.id }
            .toLongArray()
        if (ids.isNotEmpty()) {
            downloaderManager.resume(*ids)
        }
    }

    fun deleteDownloads(tasks: List<XyDownload>) {
        val ids = tasks.map { it.id }.toLongArray()
        if (ids.isNotEmpty()) {
            downloaderManager.delete(*ids)
            // 删除后从两个分页列表和进度覆盖表中移除
            val idSet = ids.toSet()
            allTasksPager.removeByIds(idSet)
            activeTasksPager.removeByIds(idSet)
            _taskUpdateMap.update { it - idSet }
        }
    }

    /** 暂停当前全部进行中的任务（不依赖已加载分页数据）。 */
    fun pauseAllActive() {
        viewModelScope.launch {
            val ids = downloadDb.downloadDao.selectActiveMusicTaskIds(
                notTypeData = DownloadTypes.APK.toString(),
                statuses = activeStatuses,
                mediaLibraryId = datasourceServer.getConnectionId().toString()
            )
            if (ids.isNotEmpty()) {
                downloaderManager.pause(*ids.toLongArray())
            }
        }
    }

    /** 继续当前全部已暂停/失败的任务。 */
    fun resumeAllActive() {
        viewModelScope.launch {
            val ids = downloadDb.downloadDao.selectActiveMusicTaskIds(
                notTypeData = DownloadTypes.APK.toString(),
                statuses = activeStatuses,
                mediaLibraryId = datasourceServer.getConnectionId().toString()
            )
            if (ids.isNotEmpty()) {
                downloaderManager.resume(*ids.toLongArray())
            }
        }
    }

    /** 删除当前全部进行中的任务。 */
    fun deleteAllActive() {
        viewModelScope.launch {
            val ids = downloadDb.downloadDao.selectActiveMusicTaskIds(
                notTypeData = DownloadTypes.APK.toString(),
                statuses = activeStatuses,
                mediaLibraryId = datasourceServer.getConnectionId().toString()
            )
            if (ids.isNotEmpty()) {
                downloaderManager.delete(*ids.toLongArray())
                val idSet = ids.toSet()
                allTasksPager.removeByIds(idSet)
                activeTasksPager.removeByIds(idSet)
                _taskUpdateMap.update { map -> map - idSet }
            }
        }
    }

    fun enterMultiSelectMode() {
        isMultiSelectMode = true
    }

    fun exitMultiSelectMode() {
        isMultiSelectMode = false
        isSelectAll = false
        selectedTaskIds.clear()
    }

    fun toggleSelection(taskId: Long) {
        if (selectedTaskIds.contains(taskId)) {
            isSelectAll = false
            selectedTaskIds.remove(taskId)
        } else {
            selectedTaskIds.add(taskId)
            // 用计数判断是否已全选，避免依赖全量列表
            val total = downloadTaskCount.value
            if (total > 0 && selectedTaskIds.size >= total) {
                isSelectAll = true
            }
        }
        // 如果取消了所有选择，则自动退出多选模式
        if (selectedTaskIds.isEmpty()) {
            exitMultiSelectMode()
        }
    }

    fun toggleSelectionAll() {
        viewModelScope.launch {
            if (isSelectAll) {
                selectedTaskIds.clear()
                isSelectAll = false
            } else {
                // 只查 id，不加载完整对象、不解析 JSON
                val ids = downloadDb.downloadDao.selectMusicTaskIds(
                    notTypeData = DownloadTypes.APK.toString(),
                    mediaLibraryId = datasourceServer.getConnectionId().toString()
                )
                selectedTaskIds.addAll(ids)
                isSelectAll = true
            }
        }
    }

    suspend fun getMusicInfoById(itemId: String): XyMusic? {
        return datasourceServer.selectMusicInfoById(itemId)
    }

    fun performBatchPause() {
        val idsToPause = selectedTaskIds.toLongArray()
        if (idsToPause.isNotEmpty()) {
            downloaderManager.pause(*idsToPause)
        }
        exitMultiSelectMode()
    }

    fun performBatchResume() {
        val idsToResume = selectedTaskIds.toLongArray()
        if (idsToResume.isNotEmpty()) {
            downloaderManager.resume(*idsToResume)
        }
        exitMultiSelectMode()
    }

    fun performBatchCancel() {
        val idsToCancel = selectedTaskIds.toLongArray()
        if (idsToCancel.isNotEmpty()) {
            downloaderManager.cancel(*idsToCancel)
        }
        exitMultiSelectMode()
    }

    fun performBatchDelete() {
        val idsToDelete = selectedTaskIds.toLongArray()
        if (idsToDelete.isNotEmpty()) {
            downloaderManager.delete(*idsToDelete)
            // 删除后从两个分页列表和进度覆盖表中移除
            val idSet = idsToDelete.toSet()
            allTasksPager.removeByIds(idSet)
            activeTasksPager.removeByIds(idSet)
            _taskUpdateMap.update { it - idSet }
        }
        exitMultiSelectMode()
    }

}
