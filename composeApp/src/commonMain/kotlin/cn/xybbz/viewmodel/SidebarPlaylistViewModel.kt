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
import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.album.XyAlbum
import cn.xybbz.startup.SessionCoordinator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

/**
 * 侧边栏歌单 ViewModel。
 */
@KoinViewModel
class SidebarPlaylistViewModel(
    private val db: LocalDatabaseClient,
    private val dataSourceManager: DataSourceManager,
    /** 登录成功或切换媒体库后刷新远程歌单。 */
    private val sessionCoordinator: SessionCoordinator,
) : ViewModel() {

    private val _playlists = MutableStateFlow<List<XyAlbum>>(emptyList())
    val playlists: StateFlow<List<XyAlbum>> get() = _playlists

    private val _isRefreshing = MutableStateFlow(false)

    /** 是否正在刷新远程歌单，用于界面展示刷新中状态。 */
    val isRefreshing: StateFlow<Boolean> get() = _isRefreshing

    /** 并发刷新计数，多个刷新任务重叠时只有全部结束才收起刷新中状态。 */
    private var refreshCount = 0

    private var playlistJob: Job? = null

    init {
        // 启动时先监听本地歌单缓存，远程刷新等数据源登录或媒体库事件就绪后再触发。
        startPlaylistObserver()
        observePlaylistChanges()
    }

    private fun observePlaylistChanges() {
        viewModelScope.launch {
            sessionCoordinator.readyOrLibraryChangedFlow.collect {
                refreshPlaylists()
            }
        }
    }

    private fun startPlaylistObserver() {
        playlistJob?.cancel()
        playlistJob = viewModelScope.launch {
            db.albumDao
                .selectPlaylistFlow()
                .distinctUntilChanged()
                .collect { list ->
                    _playlists.value = list
                }
        }
    }

    /**
     * 刷新远程歌单列表
     * @param [force] 是否强制刷新（手动点击刷新时传 true，忽略缓存）
     */
    fun refreshPlaylists(force: Boolean = false) {
        viewModelScope.launch {
            refreshCount++
            _isRefreshing.value = true
            try {
                dataSourceManager.refreshPlaylistsIfNeeded(force = force)
            } finally {
                refreshCount--
                if (refreshCount == 0) {
                    _isRefreshing.value = false
                }
            }
        }
    }

    fun savePlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            dataSourceManager.addPlaylist(name)
        }
    }
}
