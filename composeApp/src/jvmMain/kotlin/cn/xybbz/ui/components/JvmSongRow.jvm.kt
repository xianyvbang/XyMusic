package cn.xybbz.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.assembler.MusicPlayAssembler
import cn.xybbz.platform.utils.DateUtil
import cn.xybbz.common.utils.MessageUtils
import cn.xybbz.config.music.MusicPlayContext
import cn.xybbz.config.image.rememberMusicCoverUrls
import cn.xybbz.download.database.DownloadDatabaseClient
import cn.xybbz.entity.data.ext.joinToString
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.ui.ext.composeClick
import cn.xybbz.ui.ext.jvmHoverDebounceClickable
import cn.xybbz.ui.popup.MenuItemDefaultData
import cn.xybbz.ui.popup.MenuItemEmphasis
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.theme.jvmCoverAccentPalette
import cn.xybbz.ui.windows.DesktopTooltipBox
import cn.xybbz.ui.windows.DesktopTooltipIconButton
import cn.xybbz.ui.xy.XyImage
import cn.xybbz.ui.xy.XyRow
import cn.xybbz.ui.xy.XyText
import cn.xybbz.ui.xy.XyTextButton
import cn.xybbz.ui.xy.downloadDoneIcon
import cn.xybbz.ui.xy.rememberSquareRequestSize
import cn.xybbz.viewmodel.SidebarPlaylistViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import cn.xybbz.ui.resources.XyIcons
import cn.xybbz.ui.resources.XyStrings
import xymusic.composeapp.generated.resources.*
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.add_to_next_play_success
import xymusic.composeapp.generated.resources.add_to_playlist
import xymusic.composeapp.generated.resources.album
import xymusic.composeapp.generated.resources.album_24px
import xymusic.composeapp.generated.resources.artist
import xymusic.composeapp.generated.resources.av_timer_24px
import xymusic.composeapp.generated.resources.chevron_right_24px
import xymusic.composeapp.generated.resources.double_speed
import xymusic.composeapp.generated.resources.download
import xymusic.composeapp.generated.resources.jvm_menu_now
import xymusic.composeapp.generated.resources.keyboard_arrow_right_24px
import xymusic.composeapp.generated.resources.more_horiz_24px
import xymusic.composeapp.generated.resources.music_note_24px
import xymusic.composeapp.generated.resources.other
import xymusic.composeapp.generated.resources.person_24px
import xymusic.composeapp.generated.resources.play_arrow_24px
import xymusic.composeapp.generated.resources.play_next
import xymusic.composeapp.generated.resources.playback
import xymusic.composeapp.generated.resources.playlist_add_24px
import xymusic.composeapp.generated.resources.playlist_play_24px
import xymusic.composeapp.generated.resources.skip_head_tail
import xymusic.composeapp.generated.resources.song_info
import xymusic.composeapp.generated.resources.speed_24px
import xymusic.composeapp.generated.resources.timer_close
import xymusic.composeapp.generated.resources.visibility_24px
import kotlin.math.absoluteValue

/**
 * 歌曲表格列开关配置。
 * 用于在首页、歌单详情、专辑详情等场景之间复用同一套行组件。
 */
internal data class SongTableColumns(
    val showFavoriteColumn: Boolean = false,
    val showInlineActions: Boolean = false,
    val showInlineDownloadButton: Boolean = true,
    val showAlbumColumn: Boolean = true,
    val showMetaColumn: Boolean = true,
    val showDurationColumn: Boolean = true,
    val showSelectionColumn: Boolean = false,
)

/**
 * 歌曲表格使用的固定宽度常量。
 * 统一放在这里，避免表头和行内容出现对不齐。
 * 标题列、专辑列与收藏列按应用窗口宽度占比计算，其余列使用固定宽度，不再按内容动态测量。
 */
internal object SongTableDefaults {
    // 标题列宽度占应用窗口宽度的比例，随窗口宽度自适应
    const val titleWidthFraction = 0.34f

    // 专辑列宽度占应用窗口宽度的比例，随窗口宽度自适应
    const val albumWidthFraction = 0.23f

    // 收藏列宽度占应用窗口宽度的比例，随窗口宽度自适应
    const val favoriteWidthFraction = 0.03f

    // 操作列宽度按 3 个与收藏按钮同尺寸的图标按钮加间距预留
    val actionsWidth = 148.dp
    val metaWidth = 120.dp
    val durationWidth = 60.dp
    val selectionWidth = 48.dp
    val coverSize = 40.dp
    val actionIconSize = 22.dp
    val actionButtonSpacing = 1.dp
    val columnSpacing = 12.dp
}

/**
 * 歌曲表格的列宽。
 *
 * @property titleWidth 标题列宽度。
 * @property albumWidth 专辑列宽度。
 * @property favoriteWidth 收藏列宽度。
 */
internal data class SongTableColumnWidths(
    val titleWidth: Dp,
    val albumWidth: Dp,
    val favoriteWidth: Dp,
)

/**
 * 按应用窗口宽度计算标题列与专辑列宽度。
 *
 * 直接读取窗口容器宽度，表头与所有行共享同一份计算结果，避免每个列表行
 * 包裹 BoxWithConstraints 带来额外的子组合与布局开销；仅在窗口宽度变化时重新计算。
 */
@Composable
internal fun rememberSongTableColumnWidths(): SongTableColumnWidths {
    val density = LocalDensity.current
    val containerWidth = LocalWindowInfo.current.containerSize.width
    return remember(containerWidth, density) {
        val windowWidth = with(density) { containerWidth.toDp() }
        SongTableColumnWidths(
            titleWidth = windowWidth * SongTableDefaults.titleWidthFraction,
            albumWidth = windowWidth * SongTableDefaults.albumWidthFraction,
            favoriteWidth = windowWidth * SongTableDefaults.favoriteWidthFraction,
        )
    }
}

/**
 * 收藏爱心色，统一从主题扩展颜色读取，避免硬编码。
 */
private val songFavoriteTint: Color
    @Composable
    get() = XyTheme.extendedColors.favorite

/**
 * 歌曲表格中的单行内容。
 * 组件直接使用 XyMusic，展示文案、收藏状态和播放状态通过参数覆盖，避免额外包装展示对象。
 */
@Composable
internal fun SongRow(
    music: XyMusic,
    index: Int,
    columns: SongTableColumns,
    ifFavorite: Boolean,
    // 当前歌曲是否已下载完成，用于展示已下载图标并禁止重复下载
    isDownloaded: Boolean = false,
    currentPlayingMusicIdFlow: Flow<String?>,
    modifier: Modifier = Modifier,
    albumText: String = defaultSongAlbumText(music),
    metaText: String = "",
    durationText: String = DateUtil.millisecondsToTime(music.runTimeTicks),
    accentColor: Color = defaultSongAccentColor(index, music),
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onFavoriteClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit = {
        AddPlaylistBottomData(
            ifShow = true,
            musicInfoList = listOf(music.itemId),
        ).show()
    },
    onMoreClick: () -> Unit = {
        music.show()
    },
    // 右键菜单中的删除回调，为空时不展示删除条目（仅本地歌曲等可删除场景传入）
    onDeleteClick: (() -> Unit)? = null,
    onSelectionClick: (String) -> Unit = {},
    showViewArtistMenuItem: Boolean = true,
    showViewAlbumMenuItem: Boolean = true,
) {
    // 按应用窗口宽度计算标题列与专辑列宽度，避免每行单独包裹 BoxWithConstraints
    val columnWidths = rememberSongTableColumnWidths()
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val coverUrls = rememberMusicCoverUrls(music)
    val rowIfPlay = rememberSongRowPlaying(
        musicId = music.itemId,
        currentPlayingMusicIdFlow = currentPlayingMusicIdFlow,
    )
    // 背景色层级：选中 > 正在播放 > 悬停 > 透明，高优先级状态不会被悬停覆盖
    val rowBackgroundColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            rowIfPlay -> MaterialTheme.colorScheme.surfaceContainerHighest
            hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120),
        label = "songRowBackground",
    )
    val menuItems = rememberSongRowContextMenuItems(
        music = music,
        onPlay = onClick,
        onOpenAlbum = onOpenAlbum,
        onOpenArtist = onOpenArtist,
        onDelete = onDeleteClick,
        showViewArtistMenuItem = showViewArtistMenuItem,
        showViewAlbumMenuItem = showViewAlbumMenuItem,
    )

    JvmRightClickDropdownMenuBox(
        modifier = modifier
            .clip(RoundedCornerShape(XyTheme.dimens.outerVerticalPadding / 2)),
        // 菜单宽度与设计稿一致，子菜单收窄一档
        menuModifier = Modifier.width(248.dp),
        // 曲目轨道：让菜单说明「在对谁操作」
        header = {
            SongContextMenuHeader(
                music = music,
                coverUrl = coverUrls.primaryUrl,
                fallbackCoverUrl = coverUrls.fallbackUrl,
                accentColor = accentColor,
                nowPlaying = rowIfPlay,
            )
        },
        itemDataList = { menuItems },
    ) {
        XyRow(
            modifier = Modifier
                .height(XyTheme.dimens.itemHeight)
                .background(rowBackgroundColor)
                .jvmHoverDebounceClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            paddingValues = PaddingValues(
                horizontal = XyTheme.dimens.innerHorizontalPadding,
                vertical = XyTheme.dimens.outerVerticalPadding + XyTheme.dimens.outerVerticalPadding / 2
            ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongTitleCell(
                music = music,
                accentColor = accentColor,
                coverUrl = coverUrls.primaryUrl,
                fallbackCoverUrl = coverUrls.fallbackUrl,
                ifPlay = rowIfPlay,
                isDownloaded = isDownloaded,
                onOpenArtist = onOpenArtist,
                // 标题列按应用宽度的比例固定
                modifier = Modifier.width(columnWidths.titleWidth),
            )
            // 收藏按钮与悬浮操作按钮合并为一个整体，按钮间距保持一致
            Row(
                horizontalArrangement = Arrangement.spacedBy(SongTableDefaults.actionButtonSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (columns.showFavoriteColumn) {
                    SongFavoriteCell(
                        isFavorite = ifFavorite,
                        // 收藏列按应用宽度的比例固定
                        width = columnWidths.favoriteWidth,
                        onClick = onFavoriteClick,
                    )
                }
                if (columns.showInlineActions) {
                    SongInlineActions(
                        hovered = hovered,
                        showDownloadButton = columns.showInlineDownloadButton,
                        isDownloaded = isDownloaded,
                        onDownloadClick = onDownloadClick,
                        onAddToPlaylistClick = onAddToPlaylistClick,
                        onMoreClick = onMoreClick,
                    )
                }
            }
            if (columns.showAlbumColumn) {
                SongAlbumCell(
                    text = albumText,
                    onClick = onOpenAlbum,
                    // 专辑列按应用宽度的比例固定
                    modifier = Modifier.width(columnWidths.albumWidth),
                )
            }
            if (columns.showMetaColumn) {
                SongTableCell(
                    text = metaText,
                    width = SongTableDefaults.metaWidth,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (columns.showDurationColumn) {
                SongTableCell(
                    text = durationText,
                    width = SongTableDefaults.durationWidth,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
            }
            if (columns.showSelectionColumn) {
                SongSelectionCell(
                    isSelected = isSelected,
                    onClick = { onSelectionClick(music.itemId) },
                )
            }
        }
    }
}

/**
 * 歌曲行播放状态。
 *
 * 由行组件按自己的 musicId 订阅当前播放歌曲 ID，避免外层页面逐行计算播放状态。
 */
@Composable
private fun rememberSongRowPlaying(
    musicId: String,
    currentPlayingMusicIdFlow: Flow<String?>,
): Boolean {
    val ifPlay by remember(currentPlayingMusicIdFlow, musicId) {
        currentPlayingMusicIdFlow
            .map { currentPlayingMusicId -> currentPlayingMusicId == musicId }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(false)
    return ifPlay
}

@Composable
private fun rememberSongRowContextMenuItems(
    music: XyMusic,
    onPlay: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    // 可空删除回调：仅本地歌曲行会传入，非空时在菜单末尾追加删除条目
    onDelete: (() -> Unit)?,
    showViewArtistMenuItem: Boolean,
    showViewAlbumMenuItem: Boolean,
    dataSourceManager: DataSourceManager = koinInject(),
    musicPlayContext: MusicPlayContext = koinInject(),
    db: LocalDatabaseClient = koinInject(),
    downloadDb: DownloadDatabaseClient = koinInject(),
    sidebarPlaylistViewModel: SidebarPlaylistViewModel = koinViewModel<SidebarPlaylistViewModel>(),
): List<MenuItemDefaultData> {
    val coroutineScope = rememberCoroutineScope()
    val playlists by sidebarPlaylistViewModel.playlists.collectAsStateWithLifecycle()
    val addToNextPlaySuccess = stringResource(Res.string.add_to_next_play_success)
    val viewSubItems = listOfNotNull(
        if (showViewArtistMenuItem) {
            songContextMenuItem(
                title = stringResource(Res.string.artist),
                iconRes = Res.drawable.person_24px,
                onClick = onOpenArtist,
            )
        } else {
            null
        },
        if (showViewAlbumMenuItem) {
            songContextMenuItem(
                title = stringResource(Res.string.album),
                iconRes = Res.drawable.album_24px,
                onClick = onOpenAlbum,
            )
        } else {
            null
        },
    )

    return listOfNotNull(
        songContextMenuItem(
            title = stringResource(Res.string.playback),
            iconRes = Res.drawable.play_arrow_24px,
            onClick = onPlay,
        ),
        songContextMenuItem(
            title = stringResource(Res.string.play_next),
            iconRes = Res.drawable.playlist_play_24px,
            onClick = {
                coroutineScope.launch {
                    val playMusic = MusicPlayAssembler.attachFilePath(
                        playMusic = db.musicDao.selectExtendById(music.itemId),
                        downloadDb = downloadDb,
                        mediaLibraryId = dataSourceManager.getConnectionId().toString(),
                    )
                    playMusic?.let { musicPlayContext.addNextPlayer(it) }
                }
                MessageUtils.sendPopTip(addToNextPlaySuccess)
            },
        ),
        songContextMenuItem(
            title = stringResource(Res.string.add_to_playlist),
            iconRes = Res.drawable.playlist_add_24px,
            trailingIconRes = Res.drawable.chevron_right_24px,
            dismissOnClick = playlists.isEmpty(),
            subItems = playlists.map { playlist ->
                songContextMenuItem(
                    title = playlist.name,
                    iconRes = Res.drawable.playlist_add_24px,
                    showLeadingIcon = false,
                    onClick = {
                        coroutineScope.launch {
                            dataSourceManager.saveMusicPlaylist(
                                playlistId = playlist.itemId,
                                musicIds = listOf(music.itemId),
                            )
                        }
                    },
                )
            },
            subMenuModifier = Modifier.width(196.dp),
            subMenuOffset = DpOffset(248.dp, 0.dp),
            onClick = {
                AddPlaylistBottomData(
                    ifShow = true,
                    musicInfoList = listOf(music.itemId),
                ).show()
            },
        ),
        songContextMenuItem(
            title = stringResource(Res.string.song_info),
            iconRes = XyIcons.info,
            onClick = { music.show(MusicBottomMenuInitialAction.SongInfo) },
        ),
        if (viewSubItems.isNotEmpty()) {
            songContextMenuItem(
                title = stringResource(Res.string.jvm_song_row_text_01),
                iconRes = Res.drawable.visibility_24px,
                trailingIconRes = Res.drawable.chevron_right_24px,
                dismissOnClick = false,
                subItems = viewSubItems,
                subMenuModifier = Modifier.width(180.dp),
                subMenuOffset = DpOffset(248.dp, 0.dp),
                onClick = {},
            )
        } else {
            null
        },
        songContextMenuItem(
            title = stringResource(Res.string.double_speed),
            iconRes = Res.drawable.speed_24px,
            onClick = { music.show(MusicBottomMenuInitialAction.DoubleSpeed) },
        ),
        songContextMenuItem(
            title = stringResource(Res.string.skip_head_tail),
            iconRes = Res.drawable.keyboard_arrow_right_24px,
            onClick = { music.show(MusicBottomMenuInitialAction.SkipBeginningAndEnd) },
        ),
        songContextMenuItem(
            title = stringResource(Res.string.timer_close),
            iconRes = Res.drawable.av_timer_24px,
            onClick = { music.show(MusicBottomMenuInitialAction.Timer) },
        ),
        // 删除条目放在菜单末尾，使用危险色与其它操作区分
        onDelete?.let { deleteAction ->
            songContextMenuItem(
                title = stringResource(Res.string.delete_local_permanently),
                iconRes = Res.drawable.delete_24px,
                emphasis = MenuItemEmphasis.Danger,
                onClick = deleteAction,
            )
        },
    )
}

private fun songContextMenuItem(
    title: String,
    iconRes: DrawableResource,
    trailingIconRes: DrawableResource? = null,
    dismissOnClick: Boolean = true,
    subItems: List<MenuItemDefaultData> = emptyList(),
    subMenuModifier: Modifier = Modifier,
    subMenuOffset: DpOffset = DpOffset(180.dp, 0.dp),
    showLeadingIcon: Boolean = true,
    // 条目强调级别，删除等危险操作传 Danger
    emphasis: MenuItemEmphasis = MenuItemEmphasis.Normal,
    onClick: () -> Unit,
): MenuItemDefaultData {
    return MenuItemDefaultData(
        title = title,
        leadingIcon = { SongContextMenuIcon(iconRes) },
        trailingIcon = trailingIconRes?.let { { SongContextMenuIcon(it) } },
        dismissOnClick = dismissOnClick,
        subItems = subItems,
        subMenuModifier = subMenuModifier,
        subMenuOffset = subMenuOffset,
        showLeadingIcon = showLeadingIcon,
        emphasis = emphasis,
        onClick = onClick,
    )
}

@Composable
private fun SongContextMenuIcon(iconRes: DrawableResource) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        // 跟随菜单条目内容色，悬停与强调态由菜单统一着色
        tint = LocalContentColor.current,
    )
}

/**
 * 歌曲右键菜单的曲目轨道：34dp 封面 + 歌名 + 等宽元数据，播放中额外显示 NOW。
 *
 * @param music 当前歌曲
 * @param coverUrl 主封面地址
 * @param fallbackCoverUrl 备用封面地址
 * @param accentColor 无封面时的渐变底色
 * @param nowPlaying 是否为当前播放歌曲
 */
@Composable
private fun SongContextMenuHeader(
    music: XyMusic,
    coverUrl: String?,
    fallbackCoverUrl: String?,
    accentColor: Color,
    nowPlaying: Boolean,
) {
    val artistsText = music.artists?.joinToString().orEmpty()
    val mediaText = getMusicMedia(music.codec, music.bitRate)
    // 元数据行：编码信息 + 艺术家，两者为空时自动省略
    val metaText = listOf(mediaText, artistsText)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    // 菜单封面按 34dp 解码，避免按原图尺寸浪费内存
    val coverRequestSize = rememberSquareRequestSize(34.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .padding(top = 4.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(XyTheme.dimens.outerVerticalPadding))
                .background(
                    Brush.linearGradient(listOf(accentColor, accentColor.copy(alpha = 0.55f)))
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (coverUrl.isNullOrBlank() && fallbackCoverUrl.isNullOrBlank()) {
                Icon(
                    painter = painterResource(Res.drawable.music_note_24px),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                XyImage(
                    modifier = Modifier.matchParentSize(),
                    model = coverUrl,
                    backModel = fallbackCoverUrl,
                    requestSize = coverRequestSize,
                    contentDescription = null,
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            XyText(
                text = music.name,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
            )
            Text(
                text = metaText,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                letterSpacing = 0.3.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (nowPlaying) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Text(
                    text = stringResource(Res.string.jvm_menu_now),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.5.sp,
                    letterSpacing = 1.4.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 标题单元格，内部包含封面、歌名和艺人名称。
 */
@Composable
private fun SongTitleCell(
    music: XyMusic,
    accentColor: Color,
    coverUrl: String?,
    fallbackCoverUrl: String?,
    ifPlay: Boolean,
    isDownloaded: Boolean,
    onOpenArtist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artistsText = music.artists?.joinToString().orEmpty()
    val mediaText = getMusicMedia(music.codec, music.bitRate)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(XyTheme.dimens.innerVerticalPadding),
    ) {
        SongCover(
            coverUrl = coverUrl,
            fallbackCoverUrl = fallbackCoverUrl,
            accent = accentColor,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            XyText(
                text = music.name,
                color = if (ifPlay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // 已下载完成时在副标题前展示下载完成图标，与移动端列表保持一致
                if (isDownloaded) {
                    Icon(
                        painter = painterResource(downloadDoneIcon),
                        contentDescription = stringResource(XyStrings.downloaded),
                        modifier = Modifier.size(14.dp),
                        tint = XyTheme.extendedColors.success,
                    )
                }
                XyTextButton(
                    text = "$mediaText $artistsText",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    onClick = onOpenArtist,
                    // 文本占满剩余宽度，超长时在图标右侧省略
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

/**
 * 收藏状态按钮列。
 *
 * @param width 收藏列宽度，由表头与行按应用宽度比例统一计算。
 */
@Composable
private fun SongFavoriteCell(
    isFavorite: Boolean,
    onClick: () -> Unit,
    width: Dp,
) {
    Box(
        modifier = Modifier.width(width),
        contentAlignment = Alignment.Center,
    ) {
        FavoriteIconButton(
            isFavorite = isFavorite,
            onClick = onClick,
            iconModifier = Modifier.size(SongTableDefaults.actionIconSize),
            favoriteTint = songFavoriteTint,
            normalTint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 选择按钮列。
 */
@Composable
private fun SongSelectionCell(
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.width(SongTableDefaults.selectionWidth),
        contentAlignment = Alignment.Center,
    ) {
        RadioButton(
            selected = isSelected,
            onClick = onClick,
            modifier = Modifier.jvmHoverDebounceClickable(),
        )
    }
}

/**
 * 行内悬浮操作区。
 * 为了保持列宽稳定，区域始终占位，只在 hover 时显示按钮。
 */
@Composable
private fun SongInlineActions(
    hovered: Boolean,
    showDownloadButton: Boolean,
    isDownloaded: Boolean,
    onDownloadClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    // 始终保留操作区宽度，避免悬停显隐时整行布局跳动
    Box(
        modifier = Modifier.width(SongTableDefaults.actionsWidth),
    ) {
        AnimatedVisibility(
            visible = hovered,
            enter = fadeIn(),
            exit = fadeOut(),
            // 显示时从操作区左端开始排列，保证与收藏按钮之间的间距一致
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SongTableDefaults.actionButtonSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDownloadButton) {
                    if (isDownloaded) {
                        // 已下载完成：仅展示下载完成图标并禁用点击，避免重复下载
                        HoverActionIcon(
                            iconRes = downloadDoneIcon,
                            tooltip = stringResource(XyStrings.downloaded),
                            enabled = false,
                            contentColor = XyTheme.extendedColors.success,
                            onClick = {},
                        )
                    } else {
                        HoverActionIcon(
                            iconRes = XyIcons.download,
                            tooltip = stringResource(Res.string.download),
                            onClick = onDownloadClick,
                        )
                    }
                }
                HoverActionIcon(
                    iconRes = Res.drawable.playlist_add_24px,
                    tooltip = stringResource(Res.string.add_to_playlist),
                    onClick = onAddToPlaylistClick,
                )
                HoverActionIcon(
                    iconRes = Res.drawable.more_horiz_24px,
                    tooltip = stringResource(Res.string.other),
                    onClick = onMoreClick,
                )
            }
        }
    }
}

/**
 * 行内悬浮操作按钮的统一外观封装。
 */
@Composable
private fun HoverActionIcon(
    iconRes: DrawableResource,
    tooltip: String,
    enabled: Boolean = true,
    // 自定义图标颜色，为空时按启用状态使用默认的次要文本色
    contentColor: Color? = null,
    onClick: () -> Unit,
) {
    DesktopTooltipIconButton(
        tooltip = tooltip,
        onClick = composeClick { onClick() },
        enabled = enabled,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(SongTableDefaults.actionIconSize),
            tint = contentColor ?: if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(
                alpha = 0.38f
            ),
        )
    }
}

/**
 * 歌曲封面展示。
 * 有可用图片时优先显示图片，没有时回退到渐变占位块和默认音符图标。
 */
@Composable
private fun SongCover(
    coverUrl: String?,
    fallbackCoverUrl: String?,
    accent: Color,
) {
    // 行内封面按固定展示尺寸解码，避免按服务端原图解码拖慢列表渲染。
    val coverRequestSize = rememberSquareRequestSize(SongTableDefaults.coverSize)

    Box(
        modifier = Modifier
            .size(SongTableDefaults.coverSize)
            .clip(RoundedCornerShape(XyTheme.dimens.outerVerticalPadding / 2))
            .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.55f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (coverUrl.isNullOrBlank() && fallbackCoverUrl.isNullOrBlank()) {
            Icon(
                painter = painterResource(Res.drawable.music_note_24px),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            XyImage(
                modifier = Modifier.matchParentSize(),
                model = coverUrl,
                backModel = fallbackCoverUrl,
                requestSize = coverRequestSize,
                contentDescription = null,
            )
        }
    }
}

/**
 * 专辑单元格。
 * 宽度由外部传入，用于吸收表格剩余空间；
 * 专辑名称被截断时，鼠标移入展示完整名称提示。
 */
@Composable
private fun SongAlbumCell(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 仅当专辑名超出列宽时才开启提示，避免出现无意义的重复提示
    var hasOverflow by remember(text) { mutableStateOf(false) }

    val content: @Composable () -> Unit = {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.CenterStart,
        ) {
            XyTextButton(
                text = text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                onClick = onClick,
                onTextLayout = { textLayoutResult ->
                    hasOverflow = textLayoutResult.hasVisualOverflow
                },
            )
        }
    }

    if (hasOverflow && text.isNotBlank()) {
        DesktopTooltipBox(tooltip = text) {
            content()
        }
    } else {
        content()
    }
}

/**
 * 表格中的文本单元格。
 * width 为空时不限制宽度，由调用方通过 modifier（例如 weight）决定尺寸。
 */
@Composable
internal fun SongTableCell(
    text: String,
    width: Dp? = null,
    color: Color,
    textAlign: TextAlign = TextAlign.Start,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier.then(if (width == null) Modifier else Modifier.width(width)),
        contentAlignment = Alignment.CenterStart,
    ) {
        XyText(
            text = text,
            color = color,
            modifier = Modifier,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Normal,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
            ),
            textAlign = textAlign,
            onClick = onClick,
        )
    }

}

/**
 * 表头里用于给无标题列预留宽度的占位块。
 */
@Composable
internal fun SongTableSpacer(width: Dp) {
    Spacer(modifier = Modifier.width(width))
}

internal fun defaultSongAccentColor(
    index: Int,
    music: XyMusic,
): Color {
    // 封面占位配色统一取桌面端常量，与明暗主题无关，避免列表滚动时颜色跳变
    val palette = jvmCoverAccentPalette
    val paletteIndex = (music.itemId.hashCode().absoluteValue + index) % palette.size
    return palette[paletteIndex]
}

internal fun defaultSongAlbumText(music: XyMusic): String {
    return music.albumName?.takeIf { it.isNotBlank() } ?: music.album
}
