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


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cn.xybbz.common.enums.ConnectionUiType
import cn.xybbz.common.enums.img
import cn.xybbz.compositionLocal.LocalNavigator
import cn.xybbz.router.Connection
import cn.xybbz.router.ConnectionInfo
import cn.xybbz.router.SelectLibrary
import cn.xybbz.ui.components.AlertDialogObject
import cn.xybbz.ui.components.XyDialogIcon
import cn.xybbz.ui.components.XyDialogTone
import cn.xybbz.ui.components.BottomSheetObject
import cn.xybbz.ui.components.ScreenLazyColumn
import cn.xybbz.ui.components.SettingItemComponent
import cn.xybbz.ui.components.SettingParentItemComponent
import cn.xybbz.ui.components.TopAppBarComponent
import cn.xybbz.ui.components.TopAppBarTitle
import cn.xybbz.ui.components.dismiss
import cn.xybbz.ui.components.show
import cn.xybbz.ui.ext.composeClick
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.ItemTrailingArrowRight
import cn.xybbz.ui.xy.RoundedSurfaceColumn
import cn.xybbz.ui.xy.XyColumnScreen
import cn.xybbz.viewmodel.ConnectionManagementViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.add_24px
import xymusic.composeapp.generated.resources.arrow_back_24px
import xymusic.composeapp.generated.resources.confirm_delete_connection
import xymusic.composeapp.generated.resources.connection_settings_list
import xymusic.composeapp.generated.resources.delete_connection
import xymusic.composeapp.generated.resources.dialog_kicker_danger
import xymusic.composeapp.generated.resources.modify_connection
import xymusic.composeapp.generated.resources.more_vert_24px
import xymusic.composeapp.generated.resources.music_library
import xymusic.composeapp.generated.resources.return_setting_screen
import xymusic.composeapp.generated.resources.view_connection_info
import xymusic.composeapp.generated.resources.warning
import cn.xybbz.ui.xy.XyIconButton as IconButton

/**
 * 连接设置列表
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionManagement(
    connectionManagementViewModel: ConnectionManagementViewModel = koinViewModel<ConnectionManagementViewModel>()
) {
    val navigator = LocalNavigator.current
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // 跳过半展开态：仅保留隐藏与全展开两个停靠位置
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val warning = stringResource(Res.string.warning)
    // 删除确认弹窗在点击回调里创建，正文需要先在 composable 作用域解析
    val confirmDeleteConnectionText = stringResource(Res.string.confirm_delete_connection)

    XyColumnScreen {

        TopAppBarComponent(
            title = {
                TopAppBarTitle(
                    title = stringResource(Res.string.connection_settings_list)
                )
            }, actions = {
                IconButton(onClick = {
                    navigator.navigate(Connection(connectionUiType = ConnectionUiType.ADD_CONNECTION))
                }) {
                    // 添加连接按钮，使用与桌面端一致的加号图标
                    Icon(painter = painterResource(Res.drawable.add_24px), contentDescription = "")
                }
            }, navigationIcon = {
                IconButton(
                    onClick = {
                        navigator.goBack()
                    },
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.arrow_back_24px),
                        contentDescription = stringResource(Res.string.return_setting_screen)
                    )
                }
            })
        ScreenLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = lazyListState,
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                connectionManagementViewModel.connectionList,
                key = { it.id }) { connectionConfig ->
                val isCurrentConnection = connectionManagementViewModel.connectionId == connectionConfig.id
                val itemShape = RoundedCornerShape(XyTheme.dimens.corner)
                ItemTrailingArrowRight(
                    modifier = Modifier
                        .clip(itemShape),
                    backgroundColor = if (isCurrentConnection) {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    } else {
                        Color.Transparent
                    },
                    imageAlpha = if (isCurrentConnection) 1f else 0.45f,
                    name = connectionConfig.type.title + "-" + connectionConfig.username,
                    subordination = connectionConfig.address,
                    img = connectionConfig.type.img.let { img ->
                        painterResource(
                            img
                        )
                    },
                    onClick = {
                        if (!isCurrentConnection) {
                            connectionManagementViewModel.changeDataSource(connectionConfig)
                        }
                    },
                    trailingContent = {
                        IconButton(
//                                colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Red),
                            onClick = composeClick {
                                BottomSheetObject(
                                    sheetState = sheetState,
                                    state = true,
                                    titleText = connectionConfig.name,
                                    dragHandle = null,
                                    content = { sheetObject ->
                                        RoundedSurfaceColumn {
                                            SettingItemComponent(
                                                title = stringResource(Res.string.modify_connection)
                                            ) {
                                                coroutineScope.launch {
                                                    sheetState.hide()
                                                }.invokeOnCompletion {
                                                    sheetObject.dismiss()
                                                    navigator.navigate(
                                                        ConnectionInfo(connectionConfig.id)
                                                    )
                                                }

                                            }
                                            SettingItemComponent(
                                                title = stringResource(Res.string.music_library),
                                                onRouter = {
                                                    coroutineScope.launch {
                                                        sheetState.hide()
                                                    }.invokeOnCompletion {
                                                        sheetObject.dismiss()
                                                        navigator.navigate(
                                                            SelectLibrary(
                                                                connectionConfig.id,
                                                                connectionConfig.libraryIds
                                                            )
                                                        )
                                                    }
                                                }
                                            )

                                            SettingParentItemComponent(
                                                title = stringResource(Res.string.delete_connection),
                                                onClick = {
                                                    AlertDialogObject(
                                                        title = warning,
                                                        body = confirmDeleteConnectionText,
                                                        tone = XyDialogTone.Danger,
                                                        icon = XyDialogIcon.Trash,
                                                        kicker = Res.string.dialog_kicker_danger,
                                                        onConfirmation = {
                                                            coroutineScope.launch {
                                                                connectionManagementViewModel.removeConnection(
                                                                    connectionConfig.id
                                                                )
                                                                sheetState.hide()
                                                            }.invokeOnCompletion {
                                                                sheetObject.dismiss()
                                                            }
                                                        },
                                                        // 危险操作必须提供取消回调，动作区才会同时出现「取消」与「确定」
                                                        onDismissRequest = {}
                                                    ).show()

                                                }, textColor = Color.Red
                                            )
                                        }
                                    },
                                ).show()
                            }) {
                            Icon(
                                painter = painterResource(Res.drawable.more_vert_24px),
                                contentDescription =
                                    stringResource(
                                        Res.string.view_connection_info,
                                        connectionConfig.type.title + "-" + connectionConfig.username
                                    )
                            )
                        }
                    }
                )
            }
        }
    }
}


