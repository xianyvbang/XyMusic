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

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import cn.xybbz.common.enums.MusicTypeEnum
import cn.xybbz.platform.utils.Log
import cn.xybbz.compositionLocal.LocalMainViewModel
import cn.xybbz.compositionLocal.LocalNavigator
import cn.xybbz.entity.data.music.OnMusicPlayParameter
import cn.xybbz.localdata.enums.MusicPlayTypeEnum
import cn.xybbz.ui.components.MusicItemComponent
import cn.xybbz.ui.components.SortFilterSelectComponent
import cn.xybbz.ui.components.SwipeRefreshListComponent
import cn.xybbz.ui.components.TopAppBarComponent
import cn.xybbz.ui.components.TopAppBarTitle
import cn.xybbz.ui.components.XySelectAllComponent
import cn.xybbz.ui.components.show
import cn.xybbz.ui.ext.composeClick
import cn.xybbz.ui.xy.XyColumnScreen
import cn.xybbz.viewmodel.MusicViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.arrow_back_24px
import xymusic.composeapp.generated.resources.music
import xymusic.composeapp.generated.resources.random_play
import xymusic.composeapp.generated.resources.return_home
import xymusic.composeapp.generated.resources.shuffle_24px
import cn.xybbz.ui.xy.XyIconButton as IconButton

@Composable
fun MusicScreen(
    musicViewModel: MusicViewModel = koinViewModel<MusicViewModel>(),
) {

    val coroutineScope = rememberCoroutineScope()
    val mainViewModel = LocalMainViewModel.current
    val homeMusicPager = musicViewModel.listPage.collectAsLazyPagingItems()
    val musicInfo by musicViewModel.musicController.musicInfoFlow.collectAsStateWithLifecycle()
    val favoriteSet by musicViewModel.favoriteSet.collectAsStateWithLifecycle(emptyList())
    val downloadMusicIds by musicViewModel.downloadMusicIdsFlow.collectAsStateWithLifecycle(
        emptyList()
    )
    val sortBy by musicViewModel.sortBy.collectAsStateWithLifecycle()
    val selectUiState by musicViewModel.selectControl.uiState.collectAsStateWithLifecycle()

    XyColumnScreen {
        MusicSelectTopBarComponent(
            modifier = Modifier,
            title = stringResource(Res.string.music),
            onRandomPlayerClick = {
                coroutineScope.launch {
                    musicViewModel.musicPlayContext.randomMusic(
                        onMusicPlayParameter = OnMusicPlayParameter(musicId = "")
                    )
                }
            },
            onSelectAll = {
                coroutineScope.launch {
                    musicViewModel.selectControl.toggleSelectionAll(homeMusicPager.itemSnapshotList.items.map { it.itemId })
                }
            },
            ifOpenSelect = selectUiState.isOpen,
            isSelectAll = selectUiState.isSelectAll,
            sortFilterSelectContent = {
                // 排序、筛选与选择入口统一由组合组件承载
                SortFilterSelectComponent(
                    ifSelecting = selectUiState.isOpen,
                    onToggleSelection = {
                        if (selectUiState.isOpen) {
                            musicViewModel.selectControl.dismiss()
                        } else {
                            musicViewModel.selectControl.show(ifOpenSelect = true)
                        }
                    },
                    ifShowSortAndFilter = { musicViewModel.dataSourceManager.dataSourceType?.ifShowMusicDropdownMenu == true },
                    onIfSelectOneYear = { musicViewModel.dataSourceManager.dataSourceType?.ifMusicSelectOneYear },
                    onIfStartEndYear = { musicViewModel.dataSourceManager.dataSourceType?.ifMusicSelectStartEndYear },
                    onIfSort = { musicViewModel.dataSourceManager.dataSourceType?.ifMusicSort },
                    onIfFavoriteFilter = { musicViewModel.dataSourceManager.dataSourceType?.ifMusicFavoriteFilter },
                    onSortTypeClick = {
                        musicViewModel.setSortedData(it)
                    },
                    onSortType = { sortBy.sortType },
                    onDefaultSortType = { musicViewModel.defaultSortType },
                    onIfFavorite = { sortBy.isFavorite == true },
                    setFavorite = { musicViewModel.setFavorite(it) },
                    onYearSet = { mainViewModel.yearSet },
                    onSelectYear = { sortBy.yearList?.get(0) },
                    onSetSelectYear = { year ->
                        year?.let {
                            musicViewModel.setFilterYear(listOf(it))
                        }
                    },
                    onSelectRangeYear = { sortBy.yearList },
                    onSetSelectRangeYear = { years ->
                        musicViewModel.setFilterYear(years.mapNotNull { it })
                    },
                    onEnabledClearClick = { musicViewModel.isSortChange() }
                ) {
                    musicViewModel.clearFilterOrSort()
                }
            }
        )

        SwipeRefreshListComponent(
            collectAsLazyPagingItems = homeMusicPager
        ) { page ->
            items(
                page.itemCount,
                page.itemKey { it.itemId },
                page.itemContentType { MusicTypeEnum.MUSIC.code }) { index ->
                // 加上remember就可以防止重组
                page[index]?.let { music ->
                    MusicItemComponent(
                        music = music,
                        onIfFavorite = {
                            music.itemId in favoriteSet
                        },
                        ifDownload = music.itemId in downloadMusicIds,
                        ifPlay = musicInfo?.itemId == music.itemId,
                        onMusicPlay = {
                            musicViewModel.musicPlayContext.music(
                                onMusicPlayParameter = it,
                                index = index,
                                type = MusicPlayTypeEnum.FOUNDATION
                            )
                        },
                        backgroundColor = Color.Transparent,
                        ifSelect = selectUiState.isOpen,
                        ifSelectCheckBox = {
                            music.itemId in selectUiState.selectedMusicIds
                        },
                        trailingOnSelectClick = { select ->
                            Log.i("======", "数据是否一起变化${select}")
                            musicViewModel.selectControl.toggleSelection(
                                music.itemId,
                                onIsSelectAll = {
                                    selectUiState.selectedMusicIds.containsAll(
                                        homeMusicPager.itemSnapshotList.items.map { it.itemId }
                                    )
                                })
                        },
                        trailingOnClick = {
                            coroutineScope.launch {
                                musicViewModel.getMusicInfoById(music.itemId)?.show()
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicSelectTopBarComponent(
    modifier: Modifier,
    title: String,
    onRandomPlayerClick: () -> Unit,
    onSelectAll: () -> Unit,
    ifOpenSelect: Boolean,
    isSelectAll: Boolean,
    sortFilterSelectContent: @Composable () -> Unit
) {
    val navigator = LocalNavigator.current

    TopAppBarComponent(
        modifier = modifier,
        title = {
            if (ifOpenSelect) {

                XySelectAllComponent(
                    isSelectAll = isSelectAll,
                    onSelectAll = onSelectAll
                )
            } else {
                TopAppBarTitle(
                    title = title
                )
            }
        }, navigationIcon = {
            IconButton(
                onClick = {
                    navigator.goBack()
                },
            ) {
                Icon(
                    painter = painterResource(Res.drawable.arrow_back_24px),
                    contentDescription = stringResource(Res.string.return_home)
                )
            }


        }, actions = {
            if (ifOpenSelect) {
                // 选择模式下只保留组合组件内的退出选择按钮
                sortFilterSelectContent()
            } else {
                IconButton(onClick = composeClick {
                    onRandomPlayerClick()
                }) {
                    Icon(
                        painter = painterResource(Res.drawable.shuffle_24px),
                        contentDescription = stringResource(Res.string.random_play)
                    )
                }

                sortFilterSelectContent()
            }


        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
    )
}

