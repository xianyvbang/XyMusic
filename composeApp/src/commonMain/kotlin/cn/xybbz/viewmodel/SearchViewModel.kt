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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Transaction
import cn.xybbz.assembler.MusicPlayAssembler
import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.common.constants.Constants
import cn.xybbz.common.enums.DownloadTypes
import cn.xybbz.platform.utils.Log
import cn.xybbz.config.download.enqueueMusicDownload
import cn.xybbz.config.music.MusicCommonController
import cn.xybbz.download.DownloaderManager
import cn.xybbz.download.database.DownloadDatabaseClient
import cn.xybbz.download.utils.playableDownloadFilePath
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.album.XyAlbum
import cn.xybbz.localdata.data.artist.XyArtist
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.localdata.data.search.SearchHistory
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class SearchViewModel(
    private val db: LocalDatabaseClient,
    private val downloadDb: DownloadDatabaseClient,
    private val dataSourceManager: DataSourceManager,
    val musicController: MusicCommonController,
    private val downloaderManager: DownloaderManager,
) : ViewModel() {

    /** 当前连接下已完成下载的音乐 ID 流。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    val downloadMusicIdsFlow: Flow<List<String>> =
        dataSourceManager.connectionIdFlow
            .flatMapLatest { connectionId ->
                if (connectionId == 0L) {
                    flowOf(emptyList())
                } else {
                    downloadDb.downloadDao.getAllMusicTaskUidsFlow(
                        notTypeData = DownloadTypes.APK.toString(),
                        mediaLibraryId = connectionId.toString()
                    )
                }
            }
    val favoriteSet = db.musicDao.selectFavoriteListFlow()

    /**
     * 搜索输入的内容
     */
    var textFieldValue by mutableStateOf(TextFieldValue(text = "", selection = TextRange("".length)))
        private set

    /**
     * 搜索历史
     */
    val searchHistory = mutableStateListOf<SearchHistory>()

    //歌曲
    var musicList by mutableStateOf<List<XyMusic>>(emptyList())
        private set


    //专辑
    var albumList: List<XyAlbum> by mutableStateOf(emptyList())
        private set

    //艺术家
    var artistList: List<XyArtist> by mutableStateOf(emptyList())
        private set

    var isSearchLoad by mutableStateOf(false)
        private set

    /**
     * 是否显示搜索结果
     */
    var ifShowSearchResult by mutableStateOf(false)
        private set

    private var searchJob: Job? = null
    private var searchRequestVersion = 0


    init {
        getSearchHistoryData()
    }

    private fun getSearchHistoryData() {
        viewModelScope.launch {
            db.searchHistoryDao.selectListAll().distinctUntilChanged().collect {
                searchHistory.clear()
                searchHistory.addAll(it)
            }
        }

    }

    /**
     * 清空搜索历史
     */
    fun clearSearchHistory() {
        viewModelScope.launch {
            db.searchHistoryDao.deleteAll()
        }
    }


    fun onSearch(
        searchQuery: String,
    ) {
        val trimmedSearchQuery = searchQuery.trim()
        searchRequestVersion += 1
        val requestVersion = searchRequestVersion
        searchJob?.cancel()

        if (trimmedSearchQuery.isBlank()) {
            ifShowSearchResult = false
            isSearchLoad = false
            clearSearchResults()
            return
        }

        clearSearchResults()
        ifShowSearchResult = true
        isSearchLoad = true
        val job = viewModelScope.launch {
            try {
                val searchData = dataSourceManager.searchAll(trimmedSearchQuery)
                if (requestVersion != searchRequestVersion) {
                    return@launch
                }
                musicList = searchData.musics ?: emptyList()
                albumList = searchData.albums ?: emptyList()
                artistList = searchData.artists ?: emptyList()
                saveSearchHistory(
                    SearchHistory(
                        searchQuery = trimmedSearchQuery,
                        connectionId = dataSourceManager.getConnectionId()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestVersion == searchRequestVersion) {
                    Log.e(Constants.LOG_ERROR_PREFIX, "搜索失败: ${e.message}", e)
                }
            }
        }
        searchJob = job
        job.invokeOnCompletion {
            if (requestVersion == searchRequestVersion) {
                isSearchLoad = false
                searchJob = null
            }
        }
    }


    /**
     * 存储搜索历史
     */
    @Transaction
    suspend fun saveSearchHistory(searchHistory: SearchHistory) {
        //判断数据是否存在
        val searchQuery =
            db.searchHistoryDao.selectOneBySearchQuery(searchHistory.searchQuery)
        if (searchQuery == null) {
            db.searchHistoryDao.save(searchHistory)
        }
    }


    fun addMusic(music: XyMusic) {
        viewModelScope.launch {
            val download = downloadDb.downloadDao.getMusicCompleteTaskByUid(
                notTypeData = DownloadTypes.APK.toString(),
                uid = music.itemId,
                mediaLibraryId = dataSourceManager.getConnectionId().toString()
            )
            val playMusic = MusicPlayAssembler.toPlayMusic(
                music = music,
                ifFavoriteStatus = db.musicDao.selectIfFavoriteByMusic(music.itemId),
                filePath = playableDownloadFilePath(download?.filePath)
            )
            musicController.addMusic(
                playMusic,
                true
            )
        }

    }

    fun downloadMusic(musicData: XyMusic) {
        viewModelScope.launch {
            downloaderManager.enqueueMusicDownload(musicData, dataSourceManager)
        }
    }

    /**
     * 更新是否显示搜索结果
     */
    fun updateIfShowSearchResult(ifShowSearchResult: Boolean) {
        this.ifShowSearchResult = ifShowSearchResult
        if (!ifShowSearchResult) {
            searchRequestVersion += 1
            searchJob?.cancel()
            searchJob = null
            isSearchLoad = false
            clearSearchResults()
        }
    }

    /**
     * 更新搜索内容
     */
    fun updateSearchInput(textFieldValue: TextFieldValue){
        this.textFieldValue = textFieldValue
        if (textFieldValue.text.isBlank()) {
            updateIfShowSearchResult(false)
        }
    }

    private fun clearSearchResults() {
        musicList = emptyList()
        albumList = emptyList()
        artistList = emptyList()
    }
}
