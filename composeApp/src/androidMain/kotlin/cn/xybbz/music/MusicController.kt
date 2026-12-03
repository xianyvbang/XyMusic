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

package cn.xybbz.music

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.FileTypes
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import cn.xybbz.common.constants.Constants
import cn.xybbz.common.constants.Constants.MUSIC_PLAY_CUSTOM_COMMAND_TYPE
import cn.xybbz.common.constants.Constants.MUSIC_PLAY_CUSTOM_COMMAND_TYPE_KEY
import cn.xybbz.common.constants.Constants.MUSIC_POSITION_UPDATE_INTERVAL
import cn.xybbz.common.constants.Constants.REMOVE_FROM_FAVORITES
import cn.xybbz.common.constants.Constants.SAVE_TO_FAVORITES
import cn.xybbz.platform.constants.PlatformConstants
import cn.xybbz.platform.utils.Log
import cn.xybbz.common.enums.PlayStateEnum
import cn.xybbz.config.image.CoverImageResolver
import cn.xybbz.config.music.DownloadCacheCommonController
import cn.xybbz.config.music.MusicCommonController
import cn.xybbz.config.music.PlayerEvent
import cn.xybbz.download.utils.playableDownloadFilePath
import cn.xybbz.entity.data.ext.joinToString
import cn.xybbz.localdata.data.music.XyPlayMusic
import cn.xybbz.localdata.enums.MusicPlayTypeEnum
import cn.xybbz.localdata.enums.PlayerModeEnum
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch
import org.koin.core.component.get


/**
 * 音乐播放控制器
 */
@OptIn(UnstableApi::class)
class MusicController(
    private val application: Context,
    private val fadeController: AudioFadeAndroidController,
    // 下载缓存控制器由 DI 层注入，避免基类直接访问 Koin 容器
    downloadCacheController: DownloadCacheCommonController
) : MusicCommonController(downloadCacheController) {

    private val coverImageResolver: CoverImageResolver = get()

    lateinit var progressTicker: PlayProgressTicker
        private set

    /** 保护播放器异步回调与资源关闭之间的生命周期状态。 */
    private val lifecycleLock = Any()

    /** 标记控制器是否已经关闭，关闭后不再创建播放器资源。 */
    @Volatile
    private var isClosed = false

    private lateinit var controllerFuture: ListenableFuture<MediaController>
    private val mediaController: MediaController?
        get() {
            if (!::controllerFuture.isInitialized) {
                return null
            }
            val future = controllerFuture
            return if (future.isDone) {
                runCatching { future.get() }.getOrNull()
            } else {
                null
            }
        }

    private fun withMediaControllerOnApplicationThread(block: MediaController.() -> Unit) {
        val controller = mediaController ?: return
        if (Looper.myLooper() == controller.applicationLooper) {
            controller.block()
            return
        }
        Handler(controller.applicationLooper).post {
            val currentController = mediaController ?: return@post
            currentController.block()
        }
    }


    override fun replacePlaylistItemUrl(updateMusicUrlFun: suspend (XyPlayMusic) -> XyPlayMusic) {
        if (originMusicList.isNotEmpty()) {
            scope.launch {
                val updatedMusicList = originMusicList.map {
                    updateMusicUrlFun(it)
                }
                replacePlaylist(updatedMusicList)

                if (state == PlayStateEnum.Pause) {
                    val mediaItemList = updatedMusicList.map { musicSetMediaItem(it) }
                    withMediaControllerOnApplicationThread {
                        stop()
                        replaceMediaItems(0, updatedMusicList.size, mediaItemList)
                        prepare()
                        pause()
                    }
                } else {
                    musicInfo?.let {
                        updateCurrentMusic(
                            updateMusicUrlFun(
                                it
                            )
                        )
                    }

                    val currentIndex = curOriginIndex
                    if (currentIndex !in updatedMusicList.indices) {
                        return@launch
                    }

                    val (left, right) = splitListExcludeIndex(updatedMusicList, currentIndex)
                    if (left.isNotEmpty()) {
                        val leftItem = left.map { item ->
                            musicSetMediaItem(item)
                        }
                        withMediaControllerOnApplicationThread {
                            replaceMediaItems(0, currentIndex, leftItem)
                        }
                    }

                    if (right.isNotEmpty()) {
                        val rightItem = right.map { item ->
                            musicSetMediaItem(item)
                        }
                        withMediaControllerOnApplicationThread {
                            replaceMediaItems(
                                currentIndex + 1,
                                updatedMusicList.size,
                                rightItem
                            )
                        }
                    }
                }
            }
        }
    }

    override fun refreshPlaylistCoverMetadata() {
        if (originMusicList.isEmpty()) {
            return
        }
        val controller = mediaController ?: return
        val mediaItemList = originMusicList.map { item -> musicSetMediaItem(item) }
        val playlistSize = mediaItemList.size
        if (playlistSize == 0) {
            return
        }
        val currentIndex = when {
            controller.currentMediaItemIndex in 0 until playlistSize -> controller.currentMediaItemIndex
            curOriginIndex in 0 until playlistSize -> curOriginIndex
            else -> 0
        }
        val currentPosition = controller.currentPosition.coerceAtLeast(0L)
        val shouldResumePlay = controller.isPlaying || state == PlayStateEnum.Playing
        val shouldPause = !shouldResumePlay && state == PlayStateEnum.Pause

        controller.replaceMediaItems(0, controller.mediaItemCount, mediaItemList)
        controller.seekTo(currentIndex, currentPosition)

        if (shouldResumePlay) {
            thisPlay()
        } else if (shouldPause) {
            controller.prepare()
            controller.pause()
        }

        updateCoverRefreshVersion(1)
    }

    fun <T> splitListExcludeIndex(list: List<T>, index: Int): Pair<List<T>, List<T>> {
        require(index in list.indices) { "index 越界" }

        val first = list.subList(0, index)
        val second = list.subList(index + 1, list.size)

        return first to second
    }

    private val playerListener = XyPlayerListener(
        onGetState = { state },
        onUpdateState = { updateState(it) },
        onsetPicByte = { updatePicBytes(it) },
        onGetMusicInfo = { musicInfo },
        onSeekToNext = {
//            seekToNext()
        },
        onEventEmit = {
            updateEvent(it)
        },
        onSetCurOriginIndex = {
            setCurrentPositionData(0)
            updateOriginIndex(mediaController?.currentMediaItemIndex ?: 0)
            updateCurrentFavorite(musicInfo?.ifFavoriteStatus ?: false)
        },
        onOriginMusicListIsNotEmptyAndIndexEnd = {
            originMusicList.isNotEmpty() && curOriginIndex >= originMusicList.size - 1 && ifNextPage
        },
        onPageNumber = { pageNum },
        onMusicStartCache = {
            val playMusic = originMusicList[curOriginIndex]
            startCache(playMusic, playMusic.static)
        },
        onUpdatePlayerHistory = {
            if (musicCurrentPositionMap.containsKey(it.itemId)) {
                musicCurrentPositionMap[it.itemId]?.let { position ->
                    if (position > 0 && position > mediaController?.currentPosition!!) {
                        seekTo(position)
                    } else if (headTime > 0 && headTime > mediaController?.currentPosition!!) {
                        seekTo(headTime)
                    }
                }

            } else {
                Log.i("music", "音乐 ${it.name}没有播放进度")
            }
        }
    )

    //https://developer.android.google.cn/guide/topics/media/exoplayer/listening-to-player-events?hl=zh-cn

    /**
     * 初始化播放
     */
    override fun initController(onRestorePlaylists: (MusicCommonController.() -> Unit)?) {
        val future = synchronized(lifecycleLock) {
            if (isClosed) {
                return
            }
            MediaController.Builder(
                application,
                SessionToken(
                    application,
                    ComponentName(application, ExampleLibraryPlaybackService::class.java)
                )
            ).buildAsync().also {
                controllerFuture = it
            }
        }

        future.addListener({
            val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
            // Future 完成回调可能与 close 并发，初始化动作必须与关闭状态共用同一把锁。
            val shouldRestorePlaylists = synchronized(lifecycleLock) {
                if (isClosed) {
                    return@synchronized false
                }
                onControllerReady(controller)
                controller.apply {
                    // 设置播放监听
                    addListener(playerListener)

                    // 设置重复模式
                    // Player.REPEAT_MODE_ALL 无限重复
                    // Player.REPEAT_MODE_ONE 重复一次
                    // Player.REPEAT_MODE_OFF 不重复
                    repeatMode = Player.REPEAT_MODE_ALL
                    //单曲循环
//                    repeatMode = Player.REPEAT_MODE_ONE
                    // 设置当缓冲完毕后直接播放视频
                    playWhenReady = true
                }
                true
            }
            if (shouldRestorePlaylists && !isClosed) {
                onRestorePlaylists?.invoke(this)
            }
        }, ContextCompat.getMainExecutor(application))
    }

    override fun resume() {
        mediaController?.let {
            if (it.mediaItemCount > 0) {
                updateState(PlayStateEnum.Loading)
                // 恢复播放
                Log.i("music", "恢复播放")
                mediaController?.run {
                    prepare()
                    play()
                }
                musicInfo?.let { music ->
                    Log.i("music", "回复播放开始缓存")
                    startCache(music, music.static)
                }

            }
        }
    }

    fun thisPlay() {
        mediaController?.run {
            prepare()
            play()
        }
    }

    override fun pause() {
        mediaController?.pause()
    }

    override fun seekTo(millSeconds: Long) {
        Log.i("music", "调用seekTo $millSeconds")
        setCurrentPositionData(millSeconds)
        mediaController?.run {
            seekTo(millSeconds)
            if (state == PlayStateEnum.Pause)
                thisPlay()
//                play()
        }

    }

    override fun seekToIndex(index: Int) {
        Log.i("music", "调用seekToIndex")
        updateState(PlayStateEnum.Loading)
        setCurrentPositionData(Constants.ZERO.toLong())
        fadeController.fadeOut {
            mediaController?.seekToDefaultPosition(index)
            thisPlay()
            fadeController.fadeIn()
        }

    }

    /**
     * 根据音乐id跳转
     */
    override fun seekToItemId(itemId: String) {
        Log.i("music", "调用seekToIndex(id)")
        setCurrentPositionData(Constants.ZERO.toLong())
        val indexOfFirst = originMusicList.indexOfFirst { it.itemId == itemId }
        if (indexOfFirst != -1) {
            mediaController?.run {
                seekToDefaultPosition(indexOfFirst)
                thisPlay()
            }
        }
    }


    /**
     * 获取当前播放模式下的上一首歌曲
     */
    override fun seekToPrevious() {
        Log.i("music", "调用seekToPrevious ${mediaController?.hasPreviousMediaItem()}")

        //这里进行缓存数据替换
        updateState(PlayStateEnum.Loading)
        if (playMode == PlayerModeEnum.SINGLE_LOOP && mediaController?.hasPreviousMediaItem() != true) {
            seekToIndex((mediaController?.mediaItemCount ?: 1) - 1)
        } else {
            fadeController.fadeOut {
                mediaController?.seekToPreviousMediaItem()
                Log.i("music", "调用seekToPrevious")
                thisPlay()
                fadeController.fadeIn()
            }
        }
    }

    /**
     * 获取当前播放模式下的下一首歌曲
     */
    override fun seekToNext() {
        updateState(PlayStateEnum.Loading)
        if (playMode == PlayerModeEnum.SINGLE_LOOP && mediaController?.hasNextMediaItem() != true) {
            seekToIndex(0)
        } else {
            fadeController.fadeOut {
                mediaController?.seekToNextMediaItem()
                Log.i("music", "调用seekToNext")
                thisPlay()
                fadeController.fadeIn()
            }
        }

    }

    override fun getNextPlayableIndex(): Int {
        return mediaController?.nextMediaItemIndex?.takeIf { it in originMusicList.indices } ?: 0
    }

    override fun getPreviousPlayableIndex(): Int? {
        return mediaController?.previousMediaItemIndex?.takeIf { it in originMusicList.indices }
    }


    override fun removeItem(index: Int) {
        removeMusic(index)
        mediaController?.removeMediaItem(index)
        updateOriginIndex(mediaController?.currentMediaItemIndex ?: 0)
        if (originMusicList.isEmpty()) {
            clearPlayerList()
        }
        Log.i("music", "删除索引位置$index")
    }

    /**
     * 列表中添加数据
     */
    override fun addMusicList(
        musicList: List<XyPlayMusic>,
        artistId: String?,
        isPlayer: Boolean?
    ) {
        val nowIndex = curOriginIndex + 1
        addMusicList(musicList)
        mediaController?.run {
            val mediaItemList = musicList.map { item -> musicSetMediaItem(item) }
            addMediaItems(nowIndex, mediaItemList)
            if (isPlayer != null && isPlayer) {
                mediaController?.let { media ->
                    seekToIndex(media.nextMediaItemIndex)
                }
            }
            updateEvent(PlayerEvent.AddMusicList(artistId))
        }

    }


    /**
     * 添加下一首播放功能
     */
    override fun addNextPlayer(music: XyPlayMusic) {
        val mediaItem = musicSetMediaItem(music)
        if (originMusicList.isEmpty()) {
            addMusic(music)
            mediaController?.addMediaItem(mediaItem)
            thisPlay()
            updateEvent(PlayerEvent.AddMusicList(music.artistIds?.firstOrNull()))
            return
        }

        val existingOriginIndex = originMusicList.indexOfFirst { it.itemId == music.itemId }

        if (existingOriginIndex != PlatformConstants.INVALID_INDEX &&
            existingOriginIndex != curOriginIndex &&
            existingOriginIndex != curOriginIndex + 1
        ) {
            removeMusic(existingOriginIndex)
            mediaController?.removeMediaItem(existingOriginIndex)
            updateOriginIndex(mediaController?.currentMediaItemIndex ?: 0)
        }
        insertMusic(music)
        mediaController?.addMediaItem(mediaController?.nextMediaItemIndex ?: 0, mediaItem)
        updateEvent(PlayerEvent.AddMusicList(music.artistIds?.firstOrNull()))
    }

    /**
     * 设置当前音乐列表
     */
    override fun initMusicList(
        musicDataList: List<XyPlayMusic>,
        musicCurrentPositionMapData: Map<String, Long>?,
        originIndex: Int?,
        pageNum: Int,
        pageSize: Int,
        artistId: String?,
        ifInitPlayerList: Boolean,
        musicPlayTypeEnum: MusicPlayTypeEnum
    ) {
        super.initMusicList(
            musicDataList,
            musicCurrentPositionMapData,
            originIndex,
            pageNum,
            pageSize,
            artistId,
            ifInitPlayerList,
            musicPlayTypeEnum
        )

        downloadCacheController.cancelAllCache()

        // MediaController methods must run on the controller application thread.
        withMediaControllerOnApplicationThread {
            clearMediaItems()
            if (!ifInitPlayerList) {
                updateState(PlayStateEnum.Loading)
                musicListSetMediaItems(musicDataList, originIndex)
                thisPlay()
            } else {
                updateState(PlayStateEnum.Pause)
                musicListSetMediaItems(musicDataList, originIndex)
                prepare()
                pause()
            }

            updateEvent(PlayerEvent.AddMusicList(artistId, ifInitPlayerList))
        }
    }

    /**
     * XyPlayMusic转换成MediaItem,并且加入到播放列表
     */
    private fun musicListSetMediaItems(playMusicList: List<XyPlayMusic>, originIndex: Int?) {
        val mediaItemList = playMusicList.map { item -> musicSetMediaItem(item) }
        if (originIndex != null)
            mediaController?.setMediaItems(mediaItemList, originIndex, C.TIME_UNSET)
        else
            mediaController?.setMediaItems(mediaItemList)
    }

    /**
     * 将MusicArtistExtend转换成MediaItem
     */
    private fun musicSetMediaItem(playMusic: XyPlayMusic): MediaItem {

        //设置单个资源
        val itemId = playMusic.itemId
        var mediaItemBuilder = MediaItem.Builder()
        val customCacheKey = downloadCacheController.getCacheKey(itemId)
        mediaItemBuilder.setCustomCacheKey(customCacheKey)
        val pic = coverImageResolver.resolveMusic(playMusic).primaryUrl
        val playableFilePath = playableDownloadFilePath(playMusic.filePath)

        if (playableFilePath.isNullOrBlank()) {
            mediaItemBuilder.setUri(playMusic.musicUrl)
            val normalizeMimeType =
                MimeTypes.normalizeMimeType(MimeTypes.BASE_TYPE_AUDIO + "/${playMusic.container}")
            val mimeType =
                if (playMusic.ifHls && !playMusic.static) {
                    MimeTypes.APPLICATION_M3U8
                } else if (!playMusic.ifHls && !playMusic.static) {
                    normalizeMimeType
                } else {
                    val inferFileTypeFromMimeType =
                        FileTypes.inferFileTypeFromMimeType(normalizeMimeType)
                    if (inferFileTypeFromMimeType == -1) {
                        MimeTypes.APPLICATION_M3U8
                    } else {
                        normalizeMimeType
                    }
                }
            mediaItemBuilder.setMimeType(
                mimeType
            )

            val mediaItem =
                downloadCacheController.getMediaItem(customCacheKey)
            if (mediaItem != null && mediaItem is MediaItem) {
                mediaItemBuilder = mediaItem.buildUpon()
            }

            val mediaMetadata = MediaMetadata.Builder()
                .setTitle(playMusic.name)
                .setArtworkUri(pic?.toUri())
                .setDurationMs(playMusic.runTimeTicks)
                .setArtist(playMusic.artists?.joinToString()) // 可以设置其他元数据信息，例如专辑、时长等
                .build()
            mediaItemBuilder.setMediaMetadata(mediaMetadata)
        } else {
            val mediaMetadata = MediaMetadata.Builder()
                .setTitle(playMusic.name)
                .setArtworkUri(pic?.toUri())
                .setArtist(playMusic.artists?.joinToString()) // 可以设置其他元数据信息，例如专辑、时长等
                .build()
            mediaItemBuilder.setUri(playableFilePath.toUri())
                .setMediaMetadata(mediaMetadata)
        }
        return mediaItemBuilder.setMediaId(itemId)
            .build()
    }


    /**
     * 生成当前播放模式下的歌曲列表
     */
    override fun updatePlayerMode() {
        Log.i("music", "设置播放模式${playMode}")
        // MediaController 的状态变更必须切回它自己的 application thread 执行，
        // 否则在恢复播放列表或后台协程里调用时会触发线程校验异常。
        withMediaControllerOnApplicationThread {
            when (playMode) {
                PlayerModeEnum.RANDOM_PLAY -> {
                    shuffleModeEnabled = true
                    repeatMode = Player.REPEAT_MODE_ALL
                }

                PlayerModeEnum.SINGLE_LOOP -> {
                    shuffleModeEnabled = false
                    repeatMode = Player.REPEAT_MODE_ONE
                }

                else -> {
                    shuffleModeEnabled = false
                    repeatMode = Player.REPEAT_MODE_ALL
                }
            }
        }
    }

    /**
     * 设置倍速
     */
    override fun setDoubleSpeed(value: Float) {
        mediaController?.setPlaybackSpeed(value)
    }

    /**
     * 清空播放列表
     */
    override fun clearPlayerList() {
        stopProgressTicker()
        withMediaControllerOnApplicationThread {
            clearMediaItems()
        }
        fadeController.release()
        super.clearPlayerList()
    }

    /**
     * 安全启动播放进度 ticker。
     */
    internal fun startProgressTicker() {
        synchronized(lifecycleLock) {
            if (!isClosed && ::progressTicker.isInitialized) {
                progressTicker.start()
            }
        }
    }

    /**
     * 安全停止播放进度 ticker。
     */
    internal fun stopProgressTicker() {
        synchronized(lifecycleLock) {
            if (::progressTicker.isInitialized) {
                progressTicker.stop()
            }
        }
    }

    /**
     * 在播放器控制器就绪后创建进度 ticker。
     */
    fun onControllerReady(controller: MediaController) {
        synchronized(lifecycleLock) {
            if (isClosed) {
                return
            }
            if (::progressTicker.isInitialized) {
                progressTicker.close()
            }
            progressTicker = PlayProgressTicker(
                controller = controller,
                intervalMs = MUSIC_POSITION_UPDATE_INTERVAL,
                scope.coroutineContext
            ) { position ->
                setCurrentPositionData(position)
            }
        }
    }


    /**
     * 更新当前音乐的收藏信息->更新UI数据
     */
    override fun updateCurrentFavorite(isFavorite: Boolean) {
        Log.i("music", "收藏响应${isFavorite}")
        super.updateCurrentFavorite(isFavorite)
        musicInfo?.let {
            updateButtonCommend(isFavorite)
        }
    }


    /**
     * 更新自定义按钮状态
     */
    fun updateButtonCommend(isFavorite: Boolean) {
        val args = Bundle()
        args.putString(MUSIC_PLAY_CUSTOM_COMMAND_TYPE_KEY, MUSIC_PLAY_CUSTOM_COMMAND_TYPE)
        //根据不同传值进行判断是否要调用session里的收藏方法
        if (isFavorite) {
            val removeFavorites = SessionCommand(REMOVE_FROM_FAVORITES, Bundle.EMPTY)
            mediaController?.sendCustomCommand(removeFavorites, args)
        } else {
            val sessionCommand = SessionCommand(SAVE_TO_FAVORITES, Bundle.EMPTY)
            mediaController?.sendCustomCommand(sessionCommand, args)
        }
    }


    override fun close() {
        // 先封闭异步回调入口，再取消连接并释放已创建的播放器资源。
        val shouldReleaseController = synchronized(lifecycleLock) {
            if (isClosed) {
                return
            }
            isClosed = true
            if (::progressTicker.isInitialized) {
                progressTicker.close()
            }
            if (::controllerFuture.isInitialized) {
                if (!controllerFuture.isDone) {
                    controllerFuture.cancel(false)
                }
                controllerFuture.isDone
            } else {
                false
            }
        }
        if (shouldReleaseController) {
            withMediaControllerOnApplicationThread {
                clearMediaItems()
                removeListener(playerListener)
                release()
            }
        }
        fadeController.close()
        super.close()
    }
}
