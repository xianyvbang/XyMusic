package cn.xybbz.music

import cn.xybbz.config.music.DownloadCacheCommonController
import cn.xybbz.config.music.MusicCommonController
import cn.xybbz.localdata.data.music.XyPlayMusic

class IosMusicController(
    // 下载缓存控制器由 DI 层注入，避免基类直接访问 Koin 容器
    downloadCacheController: DownloadCacheCommonController
) : MusicCommonController(downloadCacheController) {

    override fun addMusicList(
        musicList: List<XyPlayMusic>,
        artistId: String?,
        isPlayer: Boolean?
    ) {
    }

    override fun updateCurrentFavorite(isFavorite: Boolean) {
    }

    override fun clearPlayerList() {
    }

    override fun pause() {
    }

    override fun setDoubleSpeed(value: Float) {
    }
}
