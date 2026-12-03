package cn.xybbz.config.music

import cn.xybbz.common.enums.PlayStateEnum
import cn.xybbz.localdata.data.music.XyPlayMusic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 播放控制器播放列表状态机测试。
 *
 * 基类不直接依赖 Koin 容器后，可以在 JVM 单测里直接构造假控制器，
 * 覆盖上一首/下一首环绕、插入删除、片尾跳过和分页保护等易回归逻辑。
 */
class MusicCommonControllerPlaylistTest {

    /** 构造指定 id 的播放歌曲，其余字段使用测试默认值。 */
    private fun music(id: String): XyPlayMusic {
        return XyPlayMusic(
            itemId = id,
            pic = null,
            name = id,
            album = "album",
            albumName = null,
            container = null,
            artists = null,
            artistIds = null,
            size = null,
            filePath = null,
            runTimeTicks = 0L,
            plexPlayKey = null,
            static = false,
            audioBitRate = 0,
        )
    }

    /** 未设置播放索引时不应返回可播放位置。 */
    @Test
    fun indexResolutionReturnsNullWhenNoCurrentIndex() {
        val controller = FakeMusicController()
        controller.replacePlaylist(listOf(music("a"), music("b")))

        assertNull(controller.getNextPlayableIndex())
        assertNull(controller.getPreviousPlayableIndex())
    }

    /** 播放列表首尾应支持上一首/下一首环绕。 */
    @Test
    fun indexResolutionWrapsAroundListEdges() {
        val controller = FakeMusicController()
        controller.replacePlaylist(listOf(music("a"), music("b"), music("c")))

        controller.updateOriginIndex(2)
        assertEquals(0, controller.getNextPlayableIndex())
        assertEquals(1, controller.getPreviousPlayableIndex())

        controller.updateOriginIndex(0)
        assertEquals(1, controller.getNextPlayableIndex())
        assertEquals(2, controller.getPreviousPlayableIndex())
    }

    /** 新歌应插入到当前播放位置之后。 */
    @Test
    fun insertMusicInsertsAfterCurrentIndex() {
        val controller = FakeMusicController()
        controller.replacePlaylist(listOf(music("a"), music("b"), music("c")))
        controller.updateOriginIndex(1)

        controller.insertMusic(music("inserted"))

        assertEquals(
            listOf("a", "b", "inserted", "c"),
            controller.originMusicList.map { it.itemId }
        )
    }

    /** 删除越界索引应被忽略，避免误删其他歌曲。 */
    @Test
    fun removeMusicIgnoresOutOfRangeIndex() {
        val controller = FakeMusicController()
        controller.replacePlaylist(listOf(music("a"), music("b")))

        controller.removeMusic(9)
        assertEquals(2, controller.originMusicList.size)

        controller.removeMusic(0)
        assertEquals(listOf("b"), controller.originMusicList.map { it.itemId })
    }

    /** 到达片尾时间后应只触发一次下一首，避免连续进度回调重复跳歌。 */
    @Test
    fun tailSkipSeeksNextOnlyOnce() {
        val controller = FakeMusicController()
        controller.replacePlaylist(listOf(music("a"), music("b")))
        controller.updateOriginIndex(0)
        controller.updateState(PlayStateEnum.Playing)
        controller.setHeadAndEntTime(headTime = 0L, endTime = 5L)

        controller.setCurrentPositionData(5_000L)
        assertEquals(1, controller.seekToNextCount)
        assertEquals(0L, controller.progressStateFlow.value)

        controller.setCurrentPositionData(6_000L)
        assertEquals(1, controller.seekToNextCount)
    }

    /** 未开启播放状态时不应触发片尾跳过，进度应正常更新。 */
    @Test
    fun tailSkipRequiresPlayingState() {
        val controller = FakeMusicController()
        controller.replacePlaylist(listOf(music("a")))
        controller.updateOriginIndex(0)
        controller.updateState(PlayStateEnum.Pause)
        controller.setHeadAndEntTime(headTime = 0L, endTime = 5L)

        controller.setCurrentPositionData(5_000L)

        assertEquals(0, controller.seekToNextCount)
        assertEquals(5_000L, controller.progressStateFlow.value)
    }

    /** 连续三次下一页为空后应停止继续请求，重新开始时应恢复加载能力。 */
    @Test
    fun emptyNextPageStopsLoadingUntilRestart() {
        val controller = FakeMusicController()

        controller.updateIfGetNextPageMusicDataIsNullCount(3)
        assertFalse(controller.ifNextPage)

        controller.updateRestartCount()
        assertTrue(controller.ifNextPage)
    }

    /** 单曲进度应支持写入、整体替换和删除。 */
    @Test
    fun playbackProgressMapSupportsPutReplaceAndRemove() {
        val controller = FakeMusicController()

        controller.putMusicCurrentPosition("a", 1_000L)
        controller.putMusicCurrentPosition("b", 2_000L)
        assertEquals(mapOf("a" to 1_000L, "b" to 2_000L), controller.musicCurrentPositionMap)

        controller.removeMusicCurrentPosition("a")
        assertEquals(mapOf("b" to 2_000L), controller.musicCurrentPositionMap)

        controller.replaceMusicCurrentPositionMap(mapOf("c" to 3_000L))
        assertEquals(mapOf("c" to 3_000L), controller.musicCurrentPositionMap)
    }

    /**
     * 测试用播放控制器：把所有平台播放能力替换为空实现，只保留基类状态机逻辑。
     */
    private class FakeMusicController : MusicCommonController(FakeDownloadCacheController()) {

        /** 记录下一首跳转次数，用于验证片尾跳过只触发一次。 */
        var seekToNextCount = 0

        override fun initController(onRestorePlaylists: (MusicCommonController.() -> Unit)?) {
        }

        override fun addMusicList(
            musicList: List<XyPlayMusic>,
            artistId: String?,
            isPlayer: Boolean?
        ) {
        }

        override fun pause() {
        }

        override fun resume() {
        }

        override fun seekTo(positionMs: Long) {
        }

        override fun seekToNext() {
            seekToNextCount++
        }

        override fun seekToPrevious() {
        }

        override fun seekToIndex(index: Int) {
        }

        override fun seekToItemId(itemId: String) {
        }

        override fun setDoubleSpeed(value: Float) {
        }

        override fun addNextPlayer(music: XyPlayMusic) {
        }

        override fun replacePlaylistItemUrl(updateMusicUrlFun: suspend (XyPlayMusic) -> XyPlayMusic) {
        }

        override fun refreshPlaylistCoverMetadata() {
        }

        override fun updatePlayerMode() {
        }
    }

    /**
     * 测试用缓存控制器：不访问 Koin 容器和真实文件系统。
     */
    private class FakeDownloadCacheController : DownloadCacheCommonController() {
        override fun clearCache() {
        }

        override fun getCacheSize() {
        }

        override fun cacheMedia(music: XyPlayMusic, ifStatic: Boolean) {
        }

        override fun cancelAllCache() {
        }

        override fun getMediaItem(cacheKey: String): Any? {
            return null
        }
    }
}
