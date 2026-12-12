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

package cn.xybbz.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SheetValue.Expanded
import androidx.compose.material3.SheetValue.Hidden
import androidx.compose.material3.SheetValue.PartiallyExpanded
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.LazyColumnNotComponent
import cn.xybbz.ui.xy.XyEdit
import cn.xybbz.viewmodel.PlaylistBottomViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.add_24px
import xymusic.composeapp.generated.resources.add_to_playlist
import xymusic.composeapp.generated.resources.create_playlist
import xymusic.composeapp.generated.resources.new_playlist
import xymusic.composeapp.generated.resources.songs_count_suffix
import cn.xybbz.ui.xy.XyIconButton as IconButton

val playlistObject by mutableStateOf(
    AddPlaylistBottomData(
        ifShow = false,
        musicInfoList = emptyList()
    )
)

@Immutable
class AddPlaylistBottomData() {
    var ifShow: Boolean by mutableStateOf(false)
    var onClose: (suspend (Boolean) -> Unit)? = null
    var onItemClick: (suspend (Boolean) -> Unit)? = null
    var musicIdList: List<String> by mutableStateOf(emptyList())

    constructor(
        ifShow: Boolean = false,
        onClose: (suspend (Boolean) -> Unit)? = null,
        onItemClick: (suspend (Boolean) -> Unit)? = null,
        musicInfoList: List<String>
    ) : this() {
        this.ifShow = ifShow
        this.onClose = onClose
        this.musicIdList = musicInfoList
        this.onItemClick = onItemClick
    }

    /**
     * 将另外一个对象复制到新对象中
     */
    fun thisCopyData(data: AddPlaylistBottomData) {
        this.ifShow = data.ifShow
        this.onClose = data.onClose
        this.musicIdList = data.musicIdList
        this.onItemClick = data.onItemClick
    }

    /**
     * 关闭显示
     */
    fun dismiss() {
        this.ifShow = false
        this.musicIdList = emptyList()
        onClose = null
        onItemClick = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPlaylistBottomComponent(
    playlistBottomViewModel: PlaylistBottomViewModel = koinViewModel<PlaylistBottomViewModel>()
) {
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = false
    )

    val newPlaylist = stringResource(Res.string.new_playlist)

    MusicBottomMenuPlatformSheet(
        modifier = Modifier,
        bottomSheetState = sheetState,
        onClose = { bool ->
            coroutineScope.launch {
                playlistObject.onClose?.invoke(bool)
            }.invokeOnCompletion {
                playlistObject.dismiss()
            }
        },
        onIfDisplay = { playlistObject.ifShow },
        titleText = stringResource(Res.string.add_to_playlist),
        titleTailContent = {
            IconButton(onClick = {
                var playlistName by mutableStateOf(
                    "${newPlaylist}${playlistBottomViewModel.playlists.size}"
                )
                AlertDialogObject(
                    title = newPlaylist,
                    content = {
                        XyEdit(
                            text = playlistName,
                            onChange = {
                                playlistName = it
                            },
                            modifier = Modifier.fillMaxWidth(),
                            // 去掉外层内边距，让输入框贴齐卡片内容轴
                            paddingValues = PaddingValues(0.dp)
                        )
                    },
                    onDismissRequest = {
                    },
                    onConfirmation = {
                        //新增歌单
                        coroutineScope.launch {
                            //2025年2月7日 13:42:58 增加歌单,修改为服务端增加
                            playlistBottomViewModel.dataSourceManager.addPlaylist(
                                playlistName
                            )
                        }
                    }
                ).show()
            }) {
                Icon(
                    painter = painterResource(Res.drawable.add_24px),
                    contentDescription = stringResource(Res.string.create_playlist)
                )
            }
        }
    ) {

        val ifLoadPlaylist by remember {
            derivedStateOf {
                playlistObject.ifShow && playlistBottomViewModel.isInit
            }
        }

        LaunchedEffect(ifLoadPlaylist) {
            snapshotFlow { ifLoadPlaylist }.collect {
                if (it) {
                    playlistBottomViewModel.getServerPlaylists()
                }
            }
        }

        LazyColumnNotComponent(
            modifier = Modifier
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(XyTheme.dimens.outerVerticalPadding / 2),
        ) {
            itemsIndexed(
                playlistBottomViewModel.playlists,
                key = { _, item -> item.itemId }) { _, item ->
                //歌单信息
                MusicPlaylistItemComponent(
                    modifier = Modifier.padding(horizontal = XyTheme.dimens.outerHorizontalPadding),
                    name = item.name,
                    subordination = "${item.musicCount}${stringResource(Res.string.songs_count_suffix)}",
                    imgUrl = item.pic,
//                    brush = null,
                    backgroundColor = Color.Transparent,
                    onClick = {
                        if (playlistObject.musicIdList.isNotEmpty())
                            coroutineScope.launch {
                                sheetState.hide()
                                playlistBottomViewModel.dataSourceManager.saveMusicPlaylist(
                                    playlistId = item.itemId,
                                    musicIds = playlistObject.musicIdList
                                )
                                playlistObject.onClose?.invoke(false)
                                playlistObject.onItemClick?.invoke(false)
                            }.invokeOnCompletion {
                                playlistObject.dismiss()
                            }
                    }
                )
            }
        }
    }
}

fun AddPlaylistBottomData.show() = apply {
    playlistObject.thisCopyData(this)
}

