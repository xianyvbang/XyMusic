package cn.xybbz.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.xybbz.localdata.enums.MusicDataTypeEnum
import cn.xybbz.router.AlbumInfo
import cn.xybbz.router.JvmTopRouterData
import cn.xybbz.router.NavigationState
import cn.xybbz.router.Navigator
import cn.xybbz.router.PlatformNavigationConfig
import cn.xybbz.router.Search
import cn.xybbz.router.jvmTopRouterDataList
import cn.xybbz.startup.AppSessionState
import cn.xybbz.startup.SessionCoordinator
import cn.xybbz.ui.common.UiConstants
import cn.xybbz.ui.components.AlertDialogObject
import cn.xybbz.ui.components.DesktopWindowTitleBar
import cn.xybbz.ui.components.JvmRightClickDropdownMenuComponent
import cn.xybbz.ui.components.MusicPlaylistItemComponent
import cn.xybbz.ui.components.XyDialogIcon
import cn.xybbz.ui.components.show
import cn.xybbz.ui.ext.jvmHoverDebounceClickable
import cn.xybbz.ui.popup.MenuItemDefaultData
import cn.xybbz.ui.popup.XyDropdownMenu
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.windows.DesktopTooltipBox
import cn.xybbz.ui.xy.LazyColumnNotComponent
import cn.xybbz.ui.xy.ModalSideSheetExtendComponent
import cn.xybbz.ui.xy.XyEdit
import cn.xybbz.ui.xy.XyIconButton
import cn.xybbz.ui.xy.XyRow
import cn.xybbz.ui.xy.XyText
import cn.xybbz.ui.xy.XyTextSubSmall
import cn.xybbz.viewmodel.SidebarPlaylistViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin
import org.koin.compose.viewmodel.koinViewModel
import cn.xybbz.ui.resources.XyIcons
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.add_24px
import xymusic.composeapp.generated.resources.cancel_24px
import xymusic.composeapp.generated.resources.clear
import xymusic.composeapp.generated.resources.close
import xymusic.composeapp.generated.resources.close_24px
import xymusic.composeapp.generated.resources.create_playlist
import xymusic.composeapp.generated.resources.dialog_kicker_create
import xymusic.composeapp.generated.resources.empty_info
import xymusic.composeapp.generated.resources.logging_in
import xymusic.composeapp.generated.resources.login_exception_info
import xymusic.composeapp.generated.resources.login_failed
import xymusic.composeapp.generated.resources.more_vert_24px
import xymusic.composeapp.generated.resources.new_playlist
import xymusic.composeapp.generated.resources.no_playlists
import xymusic.composeapp.generated.resources.open_operation_menu
import xymusic.composeapp.generated.resources.playlist
import xymusic.composeapp.generated.resources.refresh
import xymusic.composeapp.generated.resources.search_24px
import xymusic.composeapp.generated.resources.search_music_album_artist
import xymusic.composeapp.generated.resources.songs_count_suffix

val jvmRouterMenuWidth = 220.dp

/** 侧边栏顶部搜索框高度 */
private val DesktopSidebarSearchHeight = 34.dp

private val DesktopLoginStatusActionHeight = 72.dp
private val DesktopLoginStatusErrorButtonSize = 44.dp
private val DesktopLoginStatusSheetMaxHeight = 400.dp

@Composable
actual fun MainScreenScaffold(
    modifier: Modifier,
    navigationConfig: PlatformNavigationConfig,
    navigationState: NavigationState,
    navigator: Navigator,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val koin = getKoin()
    val sessionCoordinator: SessionCoordinator = remember { koin.get() }
    val sidebarPlaylistViewModel = koinViewModel<SidebarPlaylistViewModel>()
    val coroutineScope = rememberCoroutineScope()
    val playlists by sidebarPlaylistViewModel.playlists.collectAsStateWithLifecycle()
    // 歌单刷新中状态，用于在“更多”按钮前展示刷新指示器
    val isRefreshingPlaylists by sidebarPlaylistViewModel.isRefreshing.collectAsStateWithLifecycle()
    val sessionState by sessionCoordinator.state.collectAsStateWithLifecycle()
    val playlistTitle = stringResource(Res.string.playlist)
    val createPlaylist = stringResource(Res.string.create_playlist)
    val newPlaylist = stringResource(Res.string.new_playlist)
    val refreshPlaylistsText = stringResource(Res.string.refresh)
    val openOperationMenu = stringResource(Res.string.open_operation_menu)
    val noPlaylistsText = stringResource(Res.string.no_playlists)
    val songsCountSuffix = stringResource(Res.string.songs_count_suffix)
    val loginFailedState = sessionState as? AppSessionState.LoginFailed
    val loginErrorHint = stringResource(loginFailedState?.errorHint ?: Res.string.empty_info)
    val loginErrorMessage = loginFailedState?.errorMessage.orEmpty()
    var playlistName by remember { mutableStateOf("") }
    // 歌单分组“更多”菜单的展开状态
    var showPlaylistMenu by remember { mutableStateOf(false) }
    var showLoginErrorSheet by remember { mutableStateOf(false) }
    // 用户主动关闭登录失败提示后置为 true，避免同一次失败重复弹出
    var loginStatusDismissed by remember { mutableStateOf(false) }
    val loginLoading =
        sessionState is AppSessionState.Restoring || sessionState is AppSessionState.LoggingIn
    val loginFailed = loginFailedState != null
    val sidebarColors = XyTheme.extendedColors
    val sidebarPanelShape = RoundedCornerShape(XyTheme.dimens.corner)

    // 侧栏当前路由，用于一级导航判断选中态
    val currentRoute = navigator.state.backStacks[navigator.state.topLevelRoute]
        ?.lastOrNull() ?: navigator.state.topLevelRoute

    LaunchedEffect(loginLoading, loginFailed) {
        if (loginLoading || !loginFailed) {
            showLoginErrorSheet = false
        }
        // 登录失败状态结束后重置关闭标记，用户下次手动登录失败时仍能收到提示
        if (!loginFailed) {
            loginStatusDismissed = false
        }
    }

    Box(modifier = modifier) {
        MainScreenBackgroundLayer(modifier = Modifier.fillMaxSize())
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            // 播放栏改到右侧内容区内渲染（见下方右侧内容的 Box），Scaffold 不再承载全宽 SnackBarHost，
            // 避免播放栏横跨整个窗口并盖住左侧边栏。
            snackbarHost = {},
            containerColor = if (XyTheme.brash.backgroundImageUri.isNullOrBlank()) {
                MaterialTheme.colorScheme.background
            } else {
                Color.Transparent
            },
        ) { paddingValues ->
            Column(modifier = Modifier.fillMaxSize()) {
                DesktopWindowTitleBar(navigator = navigator)

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    verticalAlignment = Alignment.Top,
                ) {
                    // 侧边栏列表状态：交给平台化 LazyColumn，JVM 下自动带悬停显示的桌面滚动条
                    val sidebarListState = rememberLazyListState()

                    Box(
                        modifier = Modifier
                            .width(jvmRouterMenuWidth)
                            .fillMaxHeight()
                    ) {
                        // 面板背景与裁切统一提到外层，便于在列表上方固定放置搜索框
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(sidebarPanelShape)
                                .background(sidebarColors.sidebarBackground),
                        ) {
                            // 侧边栏顶部搜索框：固定在列表上方，不随歌单列表滚动
                            DesktopSidebarSearchField(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = XyTheme.dimens.innerVerticalPadding,
                                        top = XyTheme.dimens.outerVerticalPadding,
                                        end = XyTheme.dimens.innerVerticalPadding,
                                        bottom = XyTheme.dimens.outerVerticalPadding,
                                    ),
                                onSearch = { searchQuery ->
                                    navigator.navigate(Search(searchQuery = searchQuery))
                                }
                            )

                            LazyColumnNotComponent(
                                modifier = Modifier.weight(1f),
                                state = sidebarListState,
                                // 播放栏只占右侧内容区，侧边栏底部不再被遮挡，无需预留播放栏高度
                                contentPadding = PaddingValues(
                                    bottom = XyTheme.dimens.outerVerticalPadding
                                ),
                                // 默认 bottomItem 会再补一段播放栏高度的留白，侧边栏不需要
                                bottomItem = null,
                                // 侧边栏不会被播放栏遮挡，滚动条一直延伸到面板底部
                                scrollbarBottomPadding = 0.dp,
                            ) {
                                // 一级导航：图标与文字横排，选中项左侧带细指示条并填充背景
                                // 链接管理与设置在 jvmTopRouterDataList 末尾，与这里同列排列
                                items(
                                    items = jvmTopRouterDataList,
                                    key = { it.route }
                                ) { item ->
                                    DesktopSidebarNavigationItem(
                                        item = item,
                                        selected = currentRoute == item.route,
                                        selectedBackground = sidebarColors.sidebarNavigationSelectedBackground,
                                        onClick = {
                                            if (item.route == navigationConfig.startRoute) {
                                                navigator.navigateToRoot(item.route)
                                            } else {
                                                navigator.navigate(route = item.route)
                                            }
                                        },
                                    )
                                }

                                // 歌单分组标题
                                item(key = "sidebar_playlist_header") {
                                    XyRow(
                                        paddingValues = PaddingValues(horizontal = XyTheme.dimens.innerVerticalPadding)
                                    ) {
                                        XyTextSubSmall(
                                            text = playlistTitle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        // 歌单刷新中指示器：固定槽位占位，避免刷新时“更多”按钮横向跳动
                                        Box(
                                            modifier = Modifier.size(28.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isRefreshingPlaylists) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 1.5.dp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        // 歌单分组操作入口：点击弹出菜单，包含新增与刷新
                                        Box {
                                            XyIconButton(
                                                modifier = Modifier.size(28.dp),
                                                onClick = { showPlaylistMenu = true }
                                            ) {
                                                Icon(
                                                    painter = painterResource(Res.drawable.more_vert_24px),
                                                    contentDescription = openOperationMenu,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            XyDropdownMenu(
                                                offset = DpOffset(
                                                    x = 0.dp,
                                                    y = XyTheme.dimens.outerVerticalPadding
                                                ),
                                                onIfShowMenu = { showPlaylistMenu },
                                                onSetIfShowMenu = { showPlaylistMenu = it },
                                                modifier = Modifier.width(200.dp),
                                                itemDataList = listOf(
                                                    MenuItemDefaultData(
                                                        title = newPlaylist,
                                                        leadingIcon = {
                                                            Icon(
                                                                painter = painterResource(Res.drawable.add_24px),
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp),
                                                                tint = LocalContentColor.current,
                                                            )
                                                        },
                                                        onClick = {
                                                            showPlaylistMenu = false
                                                            playlistName = newPlaylist + playlists.size
                                                            AlertDialogObject(
                                                                title = createPlaylist,
                                                                content = {
                                                                    XyEdit(
                                                                        text = playlistName,
                                                                        onChange = { playlistName = it },
                                                                        modifier = Modifier.fillMaxWidth(),
                                                                        // 去掉外层内边距，让输入框贴齐卡片内容轴
                                                                        paddingValues = PaddingValues(0.dp)
                                                                    )
                                                                },
                                                                icon = XyDialogIcon.Edit,
                                                                kicker = Res.string.dialog_kicker_create,
                                                                onDismissRequest = {},
                                                                onConfirmation = {
                                                                    coroutineScope.launch {
                                                                        sidebarPlaylistViewModel.savePlaylist(
                                                                            playlistName
                                                                        )
                                                                    }
                                                                }
                                                            ).show()
                                                        },
                                                    ),
                                                    MenuItemDefaultData(
                                                        title = refreshPlaylistsText,
                                                        leadingIcon = {
                                                            Icon(
                                                                painter = painterResource(XyIcons.refresh),
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp),
                                                                tint = LocalContentColor.current,
                                                            )
                                                        },
                                                        onClick = {
                                                            showPlaylistMenu = false
                                                            sidebarPlaylistViewModel.refreshPlaylists(force = true)
                                                        },
                                                    ),
                                                ),
                                            )
                                        }
                                    }
                                }

                                if (playlists.isEmpty()) {
                                    item(key = "sidebar_playlist_empty") {
                                        XyRow(
                                            modifier = Modifier.padding(
//                                            start = 12.dp
                                            ),
                                        ) {
                                            XyTextSubSmall(
                                                text = noPlaylistsText,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                } else {
                                    items(
                                        items = playlists,
                                        key = { it.itemId }
                                    ) { playlist ->
                                        val selectedPlaylist = currentRoute is AlbumInfo &&
                                                currentRoute.itemId == playlist.itemId &&
                                                currentRoute.dataType == MusicDataTypeEnum.PLAYLIST
                                        MusicPlaylistItemComponent(
                                            modifier = Modifier
                                                .fillMaxWidth()
//                                            .padding(horizontal = XyTheme.dimens.innerVerticalPadding)
                                                .pointerHoverIcon(PointerIcon.Hand),
                                            name = playlist.name,
                                            subordination = "${playlist.musicCount}${songsCountSuffix}",
                                            imgUrl = playlist.pic,
                                            backgroundColor = if (selectedPlaylist) {
                                                sidebarColors.sidebarPlaylistSelectedBackground
                                            } else {
                                                Color.Transparent
                                            },
                                            brush = null,
                                            onClick = {
                                                navigator.navigate(
                                                    route = AlbumInfo(
                                                        itemId = playlist.itemId,
                                                        dataType = MusicDataTypeEnum.PLAYLIST
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        DesktopLoginStatusFloatingAction(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(
                                    start = XyTheme.dimens.outerVerticalPadding,
                                    end = XyTheme.dimens.outerVerticalPadding,
                                    // 播放栏已改为只占右侧内容区，不再遮挡侧边栏，因此无需为它预留高度
                                    bottom = XyTheme.dimens.outerVerticalPadding
                                ),
                            loginLoading = loginLoading,
                            loginFailed = loginFailed && !loginStatusDismissed,
                            errorHint = loginErrorHint,
                            onErrorClick = {
                                showLoginErrorSheet = true
                            },
                            onDismiss = {
                                // 关闭提示并收起详情弹层，页面继续展示本地缓存内容
                                showLoginErrorSheet = false
                                loginStatusDismissed = true
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        content(PaddingValues())
                        // 播放栏只占右侧内容区宽度：约束直接来自这个 Box，
                        // 窗口缩放或侧边栏宽度变化时都会自动贴合右侧区域，不会遮挡左侧边栏。
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        ) {
                            snackbarHost()
                        }
                    }
                }
            }
        }
        DesktopLoginErrorSideSheet(
            show = showLoginErrorSheet,
            errorHint = loginErrorHint,
            errorMessage = loginErrorMessage,
            onClose = { showLoginErrorSheet = false }
        )
        JvmRightClickDropdownMenuComponent()
    }
}

@Composable
private fun DesktopLoginStatusFloatingAction(
    modifier: Modifier = Modifier,
    loginLoading: Boolean,
    loginFailed: Boolean,
    errorHint: String,
    onErrorClick: () -> Unit,
    /** 点击关闭按钮时回调，由调用方记录关闭状态并隐藏提示。 */
    onDismiss: () -> Unit,
) {
    if (!loginLoading && !loginFailed) {
        return
    }

    val loggingInText = stringResource(Res.string.logging_in)
    val loginFailedText = stringResource(Res.string.login_failed)
    val errorInteractionSource = remember { MutableInteractionSource() }

    // 状态语义色：连接中使用主题主色，登录失败使用危险色
    val statusColor = if (loginLoading) {
        MaterialTheme.colorScheme.primary
    } else {
        XyTheme.extendedColors.danger
    }
    // 状态色与卡片底色混合出不透明的容器色，避免半透明导致背景透出
    val statusContainerColor = statusColor.copy(alpha = 0.10f)
        .compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = jvmRouterMenuWidth),
        shape = RoundedCornerShape(XyTheme.dimens.corner),
        color = statusContainerColor,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        if (loginLoading) {
            Column(
                modifier = Modifier
                    .height(DesktopLoginStatusActionHeight)
                    .fillMaxWidth()
                    .padding(
                        horizontal = XyTheme.dimens.contentPadding,
                        vertical = XyTheme.dimens.outerVerticalPadding
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                XyTextSubSmall(
                    text = loggingInText,
                    color = statusColor,
                    maxLines = 1,
                )
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = XyTheme.dimens.innerVerticalPadding)
                        .height(4.dp),
                    color = statusColor,
                    trackColor = statusColor.copy(alpha = 0.18f).compositeOver(statusContainerColor),
                )
            }
        } else {
            DesktopTooltipBox(tooltip = loginFailedText) {
                Row(
                    modifier = Modifier
                        .height(DesktopLoginStatusActionHeight)
                        .fillMaxWidth()
                        .jvmHoverDebounceClickable(
                            interactionSource = errorInteractionSource,
                            indication = null,
                            onClick = onErrorClick
                        )
                        .padding(horizontal = XyTheme.dimens.contentPadding),
                    horizontalArrangement = Arrangement.spacedBy(XyTheme.dimens.innerVerticalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(XyIcons.warning),
                        contentDescription = loginFailedText,
                        modifier = Modifier.size(DesktopLoginStatusErrorButtonSize),
                        tint = statusColor,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        XyTextSubSmall(
                            text = loginFailedText,
                            color = statusColor,
                            maxLines = 1,
                        )
                        if (errorHint.isNotBlank()) {
                            XyTextSubSmall(
                                text = errorHint,
                                // 提示语使用危险色的弱化色，既保持状态一致又不喧宾夺主
                                color = statusColor.copy(alpha = 0.75f)
                                    .compositeOver(statusContainerColor),
                                maxLines = 1,
                            )
                        }
                    }
                    // 关闭按钮：只隐藏提示，不影响本地缓存浏览与后续手动重试
                    XyIconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(DesktopLoginStatusErrorButtonSize),
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.close_24px),
                            contentDescription = stringResource(Res.string.close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopLoginErrorSideSheet(
    show: Boolean,
    errorHint: String,
    errorMessage: String,
    onClose: () -> Unit,
) {
    ModalSideSheetExtendComponent(
        modifier = Modifier.fillMaxSize(),
        sheetWidth = 380.dp,
        sheetMaxWidth = 480.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        animationDurationMillis = UiConstants.SideSheetAnimationMillis,
        useDialog = false,
        onIfDisplay = { show },
        onClose = { onClose() },
        titleText = stringResource(Res.string.login_exception_info),
        titleSub = null,
        // 详情弹层标题栏显式关闭按钮，点击遮罩同样可以关闭
        titleTailContent = {
            XyIconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(Res.drawable.close_24px),
                    contentDescription = stringResource(Res.string.close),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = DesktopLoginStatusSheetMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = XyTheme.dimens.outerHorizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(XyTheme.dimens.outerVerticalPadding),
        ) {
            XyText(
                text = errorHint,
                overflow = TextOverflow.Visible,
                maxLines = Int.MAX_VALUE,
            )

            if (errorMessage.isNotBlank()) {
                XyTextSubSmall(
                    text = errorMessage,
                    overflow = TextOverflow.Visible,
                    maxLines = Int.MAX_VALUE,
                )
            }
        }
    }
}

/**
 * JVM 左侧栏顶部搜索框。
 *
 * 采用四角圆角的填充样式，与侧边栏导航项的圆角、悬停底色保持一致的视觉语言；
 * 输入关键字后回车跳转到搜索页。
 */
@Composable
private fun DesktopSidebarSearchField(
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 搜索关键字，仅在侧边栏内部维护
    var keyword by remember { mutableStateOf("") }
    // 是否处于聚焦态，用于驱动描边与图标强调色
    var isFocused by remember { mutableStateOf(false) }
    // 鼠标悬停态，用于微调填充底色
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    // 四角圆角，与侧边栏导航项保持同一圆角尺寸
    val fieldShape = RoundedCornerShape(XyTheme.dimens.corner)

    // 提交搜索：去除首尾空格后跳转搜索页
    fun submitSearch() {
        val searchQuery = keyword.trim()
        if (searchQuery.isNotEmpty()) {
            keyword = searchQuery
            onSearch(searchQuery)
        }
    }

    // 填充底色：默认弱填充，悬停与聚焦时加深，颜色取 onSurface 低透明度以适配深浅主题
    val containerColor by animateColorAsState(
        targetValue = when {
            isFocused || hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
        },
        label = "SidebarSearchContainer"
    )
    // 描边颜色：默认几乎不可见，聚焦时切换为主色
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        },
        label = "SidebarSearchBorder"
    )
    // 搜索图标颜色：聚焦时跟随主色
    val iconTint by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "SidebarSearchIcon"
    )

    BasicTextField(
        value = keyword,
        onValueChange = { keyword = it },
        modifier = modifier
            .height(DesktopSidebarSearchHeight)
            .onFocusChanged { isFocused = it.isFocused },
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(fieldShape)
                    .background(containerColor)
                    .border(width = 1.dp, color = borderColor, shape = fieldShape)
                    // 悬停检测挂在外层，整块输入区域都能响应
                    .hoverable(interactionSource),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    painter = painterResource(Res.drawable.search_24px),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    innerTextField()
                    // 空输入时展示提示文案
                    if (keyword.isEmpty()) {
                        XyTextSubSmall(
                            text = stringResource(Res.string.search_music_album_artist),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                // 有输入内容时展示清除按钮
                if (keyword.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(XyTheme.dimens.corner))
                            .jvmHoverDebounceClickable { keyword = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.cancel_24px),
                            contentDescription = stringResource(Res.string.clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    )
}

/**
 * JVM 左侧栏一级导航项。
 *
 * 图标与文字横排，选中时整行填充背景并在左侧显示细指示条。
 */
@Composable
private fun DesktopSidebarNavigationItem(
    item: JvmTopRouterData,
    selected: Boolean,
    selectedBackground: Color,
    onClick: () -> Unit,
) {
    // 统一的交互源，同时用于悬停检测与点击
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val backgroundColor = when {
        selected -> selectedBackground
        hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val itemShape = RoundedCornerShape(XyTheme.dimens.corner)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = XyTheme.dimens.innerVerticalPadding, vertical = 2.dp)
            .clip(itemShape)
            .background(backgroundColor)
            .jvmHoverDebounceClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = XyTheme.dimens.innerVerticalPadding,
                    vertical = XyTheme.dimens.outerVerticalPadding
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(XyTheme.dimens.contentPadding),
        ) {
            Icon(
                painter = painterResource(item.icon),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
            XyText(
                text = stringResource(item.title),
                // 选中时加粗并加深文字颜色，未选中保持常规字重与次要颜色
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 选中状态左侧指示条
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}
