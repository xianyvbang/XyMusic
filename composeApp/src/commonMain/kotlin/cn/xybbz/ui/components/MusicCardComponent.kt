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


import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.xybbz.common.constants.Constants
import cn.xybbz.platform.constants.PlatformConstants
import cn.xybbz.config.image.rememberAlbumCoverUrls
import cn.xybbz.config.image.rememberArtistCoverUrls
import cn.xybbz.config.image.rememberMusicCoverUrls
import cn.xybbz.config.image.rememberRawCoverUrls
import cn.xybbz.entity.data.ext.joinToString
import cn.xybbz.localdata.data.album.XyAlbum
import cn.xybbz.localdata.data.artist.XyArtist
import cn.xybbz.localdata.data.genre.XyGenre
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.ui.common.UiConstants.MusicCardImageSize
import cn.xybbz.ui.ext.composeClick
import cn.xybbz.ui.ext.debounceClickable
import cn.xybbz.ui.xy.XyImage
import cn.xybbz.ui.xy.XyItem
import cn.xybbz.ui.xy.rememberSquareRequestSize
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.cover_suffix
import xymusic.composeapp.generated.resources.music_xy_placeholder_foreground
import xymusic.composeapp.generated.resources.unknown_artist
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * 音乐卡片
 */
@OptIn(ExperimentalEncodingApi::class)
@Composable
fun MusicCardComponent(
    modifier: Modifier = Modifier,
    id: String,
    name: String,
    artistName: String? = null,
    model: Any?,
    backModel: Any? = null,
    imageSize: Dp? = null,
    enabled: Boolean = true,
    brush: Brush = Brush.linearGradient(
        colors = listOf(Color(0xff3b82f6), Color(0xff8b5cf6)),
        start = Offset(x = Float.POSITIVE_INFINITY, y = 0f), // 右上角
        end = Offset(x = 0f, y = Float.POSITIVE_INFINITY)   // 左下角
    ),
    shape: Shape,
    placeholder: DrawableResource? = Res.drawable.music_xy_placeholder_foreground,
    error: DrawableResource? = Res.drawable.music_xy_placeholder_foreground,
    fallback: DrawableResource? = Res.drawable.music_xy_placeholder_foreground,
    onRouter: (String) -> Unit,
) {
    // 卡片封面按实际展示尺寸解码，避免未传请求尺寸时按服务端原图解码。
    val coverSize = imageSize ?: MusicCardImageSize
    val coverRequestSize = rememberSquareRequestSize(coverSize)

    Column(
        modifier = modifier.width(coverSize),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1F),
            enabled = enabled,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            onClick = composeClick {
                onRouter(id)
            }) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                XyImage(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush
                        ),
                    model = model,
                    backModel = backModel,
                    requestSize = coverRequestSize,
                    placeholder = placeholder,
                    error = error,
                    fallback = fallback,
                    contentDescription = "${name}${stringResource(Res.string.cover_suffix)}",
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))


        XyItem(
            modifier = Modifier
                .then(modifier)
                .fillMaxWidth()
                .debounceClickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onRouter(id)
                },
            text = name,
            sub = artistName ?: ""
        )
    }
}


@Composable
fun MusicAlbumCardComponent(
    modifier: Modifier = Modifier,
    onItem: () -> XyAlbum?,
    imageSize: Dp? = null,
    imageUrl: String? = onItem()?.pic,
    enabled: Boolean = true,
    shape: Shape = CardDefaults.shape,
    onRouter: (String) -> Unit,
) {

    val album by remember {
        mutableStateOf(onItem())
    }
    val coverUrls = rememberAlbumCoverUrls(album)

    MusicCardComponent(
        modifier = modifier,
        id = album?.itemId ?: "",
        name = album?.name ?: "",
        artistName = album?.artists?.takeIf { it.isNotEmpty() }
            ?.joinToString(separator = PlatformConstants.SLASH_DELIMITER)
            ?: stringResource(Constants.UNKNOWN_ARTIST),
        imageSize = imageSize,
        model = coverUrls.primaryUrl,
        backModel = coverUrls.fallbackUrl,
        enabled = enabled,
        shape = shape,
        onRouter = onRouter
    )
}


@Composable
fun MusicArtistCardComponent(
    modifier: Modifier = Modifier,
    onItem: () -> XyArtist?,
    imageSize: Dp? = null,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    onRouter: (String) -> Unit,
) {

    val album by remember {
        mutableStateOf(onItem())
    }
    val coverUrls = rememberArtistCoverUrls(album)
    val name = album?.name ?: stringResource(Constants.UNKNOWN_ARTIST)
    val textBitmapModel = textToBitmap(name)

    MusicCardComponent(
        modifier = modifier,
        id = album?.artistId ?: "",
        name = name,
        imageSize = imageSize,
        model = coverUrls.primaryUrl ?: textBitmapModel,
        backModel = coverUrls.fallbackUrl ?: textBitmapModel,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xff10b981), Color(0xff06b6d4)),
            start = Offset(x = Float.POSITIVE_INFINITY, y = 0f), // 右上角
            end = Offset(x = 0f, y = Float.POSITIVE_INFINITY)   // 左下角
        ),
        enabled = enabled,
        shape = shape,
        onRouter = onRouter
    )
}

@Composable
fun MusicMusicCardComponent(
    modifier: Modifier = Modifier,
    onItem: () -> XyMusic?,
    imageSize: Dp? = null,
    imageUrl: String? = onItem()?.pic,
    shape: Shape = CardDefaults.shape,
    onRouter: (String) -> Unit,
) {

    val music by remember {
        mutableStateOf(onItem())
    }
    val coverUrls = rememberMusicCoverUrls(music)

    MusicCardComponent(
        modifier = modifier,
        id = music?.itemId ?: "",
        name = music?.name ?: "",
        artistName = music?.artists?.joinToString()
            ?: stringResource(Res.string.unknown_artist),
        imageSize = imageSize,
        model = coverUrls.primaryUrl,
        backModel = coverUrls.fallbackUrl,
        shape = shape,
        onRouter = onRouter
    )
}


@Composable
fun MusicGenreCardComponent(
    modifier: Modifier = Modifier,
    onItem: () -> XyGenre,
    imageSize: Dp? = null,
    enabled: Boolean = true,
    shape: Shape = CardDefaults.shape,
    onRouter: (String) -> Unit,
) {

    val genre by remember {
        mutableStateOf(onItem())
    }
    val coverUrls = rememberRawCoverUrls(genre.pic)

    MusicCardComponent(
        modifier = modifier,
        id = genre.itemId,
        name = genre.name,
        imageSize = imageSize,
        model = coverUrls.primaryUrl,
        backModel = coverUrls.fallbackUrl,
        enabled = enabled,
        shape = shape,
        onRouter = onRouter
    )
}

