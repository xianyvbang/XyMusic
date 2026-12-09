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

package cn.xybbz.ui.screens

import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.xybbz.common.enums.MusicTypeEnum
import cn.xybbz.compositionLocal.LocalNavigator
import cn.xybbz.localdata.enums.PlayerModeEnum
import cn.xybbz.ui.components.MusicItemComponent
import cn.xybbz.ui.components.ScreenLazyColumn
import cn.xybbz.ui.components.TopAppBarComponent
import cn.xybbz.ui.components.TopAppBarTitle
import cn.xybbz.ui.components.manualPagingFooter
import cn.xybbz.ui.components.show
import cn.xybbz.ui.ext.composeClick
import cn.xybbz.ui.xy.XyColumnScreen
import cn.xybbz.viewmodel.LocalViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.arrow_back_24px
import xymusic.composeapp.generated.resources.local_music
import xymusic.composeapp.generated.resources.return_home
import cn.xybbz.ui.xy.XyIconButton as IconButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalScreen(localViewModel: LocalViewModel = koinViewModel<LocalViewModel>()) {

    val navigator = LocalNavigator.current
    val coroutineScope = rememberCoroutineScope()
    // 本地歌曲手写游标分页状态
    val localMusicState by localViewModel.localMusicPager.state.collectAsStateWithLifecycle()
    val musicInfo by localViewModel.musicController.musicInfoFlow.collectAsStateWithLifecycle()
    val favoriteSet by localViewModel.favoriteSet.collectAsStateWithLifecycle(emptyList())
    val listState = rememberLazyListState()

    // 首次进入加载第一页
    LaunchedEffect(Unit) {
        localViewModel.ensureLocalMusicLoaded()
    }

    // 接近底部时加载下一页
    LaunchedEffect(listState, localMusicState.items.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                if (last >= localMusicState.items.size - 5) {
                    localViewModel.loadMoreLocalMusic()
                }
            }
    }

    XyColumnScreen {
        TopAppBarComponent(
            title = {
                TopAppBarTitle(
                    title = stringResource(Res.string.local_music)
                )
            }, navigationIcon = {
                IconButton(onClick = composeClick { navigator.goBack() }) {
                    Icon(
                        painter = painterResource(Res.drawable.arrow_back_24px),
                        contentDescription = stringResource(Res.string.return_home)
                    )
                }
            })

        ScreenLazyColumn(
            state = listState,
            // 页脚由手写分页控制，避免首帧闪现“已经到底了”
            showEndFooter = false,
        ) {
            items(
                items = localMusicState.items,
                key = { it.downloadId },
                contentType = { MusicTypeEnum.MUSIC }
            ) { row ->
                MusicItemComponent(
                    music = row.music,
                    enabledPic = false,
                    onIfFavorite = {
                        row.music.itemId in favoriteSet
                    },
                    ifDownload = true,
                    ifPlay = musicInfo?.itemId == row.music.itemId,
                    backgroundColor = Color.Transparent,
                    onMusicPlay = {
                        // 只播放当前已加载的数据，不查询完整列表
                        localViewModel.musicList(
                            it,
                            downloadRows = localMusicState.items,
                            playerModeEnum = PlayerModeEnum.SEQUENTIAL_PLAYBACK
                        )
                    },
                    trailingOnClick = {
                        row.music.show()
                    },
                    trailingOnSelectClick = {
                        coroutineScope.launch {
                            row.music.show()
                        }
                    }
                )
            }
            manualPagingFooter(localMusicState)
        }
    }
}
