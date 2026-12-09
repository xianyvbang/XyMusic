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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 下载列表游标：与 ORDER BY createTime DESC, id DESC 对应。 */
data class DownloadCursor(val createTime: Long, val id: Long)

/** 手写分页状态。 */
data class ManualPageState<T>(
    val items: List<T> = emptyList(),
    val initialLoading: Boolean = false,
    val loadingMore: Boolean = false,
    val endReached: Boolean = false,
    val loaded: Boolean = false,
) {
    /** 首次加载完成且确实没有数据。 */
    val isEmpty: Boolean
        get() = loaded && items.isEmpty()
}

/** 本地/下载列表每页行数。 */
const val DOWNLOAD_PAGE_SIZE = 1000

/** 一页查询结果；hasMore 和 nextCursor 基于原始数据库行计算，不受过滤影响。 */
data class CursorPage<T>(
    val items: List<T>,
    val nextCursor: DownloadCursor?,
    val hasMore: Boolean,
)

/**
 * 通用游标分页器。
 *
 * 不依赖 Room PagingSource，不会因为 xy_download 表任意更新而自动刷新。
 */
class CursorPager<T>(
    private val scope: CoroutineScope,
    private val idOf: (T) -> Long,
    private val loadPage: suspend (DownloadCursor?) -> CursorPage<T>,
) {
    private val _state = MutableStateFlow(ManualPageState<T>())
    val state: StateFlow<ManualPageState<T>> = _state.asStateFlow()

    // 保证首次加载与加载更多串行执行，避免重复请求
    private val mutex = Mutex()
    // 下一页游标，null 表示从头开始
    private var nextCursor: DownloadCursor? = null

    /** 页面首次展示时触发，幂等。 */
    fun ensureFirstPageLoaded() {
        if (_state.value.loaded || _state.value.initialLoading) return
        loadFirstPage()
    }

    /** 加载第一页，会重置为仅第一页数据。 */
    fun loadFirstPage() {
        scope.launch {
            mutex.withLock {
                _state.update {
                    it.copy(initialLoading = true, loadingMore = false, endReached = false)
                }
                runCatching { loadPage(null) }
                    .onSuccess { page ->
                        nextCursor = page.nextCursor
                        _state.value = ManualPageState(
                            items = page.items.distinctBy(idOf),
                            initialLoading = false,
                            endReached = !page.hasMore,
                            loaded = true,
                        )
                        // 整页都被过滤掉但数据库还有数据时，继续加载下一页
                        if (_state.value.items.isEmpty() && page.hasMore) {
                            loadMore()
                        }
                    }
                    .onFailure {
                        _state.update { state -> state.copy(initialLoading = false, loaded = true) }
                    }
            }
        }
    }

    /** 加载下一页。 */
    fun loadMore() {
        val snapshot = _state.value
        if (!snapshot.loaded || snapshot.initialLoading || snapshot.loadingMore || snapshot.endReached) {
            return
        }
        val cursor = nextCursor ?: return
        scope.launch {
            mutex.withLock {
                val current = _state.value
                if (!current.loaded || current.loadingMore || current.endReached) return@withLock
                _state.update { it.copy(loadingMore = true) }
                runCatching { loadPage(cursor) }
                    .onSuccess { page ->
                        nextCursor = page.nextCursor
                        _state.update { state ->
                            state.copy(
                                items = (state.items + page.items).distinctBy(idOf),
                                loadingMore = false,
                                endReached = !page.hasMore,
                            )
                        }
                    }
                    .onFailure {
                        _state.update { it.copy(loadingMore = false) }
                    }
            }
        }
    }

    /** 新任务插入顶部；仅在首屏已加载时生效。 */
    fun insertAtTop(item: T) {
        _state.update { state ->
            if (!state.loaded) return@update state
            if (state.items.any { idOf(it) == idOf(item) }) state
            else state.copy(items = listOf(item) + state.items)
        }
    }

    /** 删除后本地移除，避免整页重载。 */
    fun removeByIds(ids: Set<Long>) {
        if (ids.isEmpty()) return
        _state.update { state ->
            state.copy(items = state.items.filterNot { idOf(it) in ids })
        }
    }

    /** 重置分页状态，例如切换媒体库。 */
    fun reset() {
        nextCursor = null
        _state.value = ManualPageState()
    }
}
