package cn.xybbz.assembler

import cn.xybbz.download.utils.playableDownloadFilePath
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.localdata.data.music.XyPlayMusic

object MusicPlayAssembler {

    fun toPlayMusic(
        music: XyMusic,
        filePath: String? = null,
        ifFavoriteStatus: Boolean
    ): XyPlayMusic {
        return XyPlayMusic(
            itemId = music.itemId,
            pic = music.pic,
            name = music.name,
            album = music.album,
            albumName = music.albumName,
            container = music.container,
            artists = music.artists,
            artistIds = music.artistIds,
            ifFavoriteStatus = ifFavoriteStatus,
            size = music.size,
            filePath = filePath,
            runTimeTicks = music.runTimeTicks,
            plexPlayKey = music.plexPlayKey,
            ifHls = false,
            musicUrl = "",
            static = true,
            audioBitRate = 0
        )
    }

    suspend fun toPlayMusicList(
        musicList: List<XyMusic>?,
        db: LocalDatabaseClient,
        mediaLibraryId: String? = null
    ): List<XyPlayMusic>? {
        val safeMusicList = musicList ?: return null
        val downloadMap = buildDownloadMap(
            itemIds = safeMusicList.map { it.itemId },
            db = db,
            mediaLibraryId = mediaLibraryId
        )

        return safeMusicList.map { music ->
            toPlayMusic(
                music = music,
                filePath = downloadMap[music.itemId],
                music.ifFavoriteStatus
            )
        }
    }

    suspend fun toPlayMusic(
        music: XyMusic?,
        db: LocalDatabaseClient,
        mediaLibraryId: String? = null
    ): XyPlayMusic? {
        return toPlayMusicList(
            musicList = music?.let(::listOf),
            db = db,
            mediaLibraryId = mediaLibraryId
        )?.firstOrNull()
    }

    suspend fun attachFilePath(
        playMusicList: List<XyPlayMusic>?,
        db: LocalDatabaseClient,
        mediaLibraryId: String? = null
    ): List<XyPlayMusic>? {
        val safePlayMusicList = playMusicList ?: return null
        val downloadMap = buildDownloadMap(
            itemIds = safePlayMusicList.map { it.itemId },
            db = db,
            mediaLibraryId = mediaLibraryId
        )

        return safePlayMusicList.map { playMusic ->
            playMusic.copy(filePath = downloadMap[playMusic.itemId])
        }
    }

    suspend fun attachFilePath(
        playMusic: XyPlayMusic?,
        db: LocalDatabaseClient,
        mediaLibraryId: String? = null
    ): XyPlayMusic? {
        return attachFilePath(
            playMusicList = playMusic?.let(::listOf),
            db = db,
            mediaLibraryId = mediaLibraryId
        )?.firstOrNull()
    }

    private suspend fun buildDownloadMap(
        itemIds: List<String>,
        db: LocalDatabaseClient,
        mediaLibraryId: String?
    ): Map<String, String> {
        if (itemIds.isEmpty()) {
            return emptyMap()
        }

        return db.downloadDao
            .getDataByUids(
                musicIds = itemIds,
                mediaLibraryId = mediaLibraryId
            )
            .mapNotNull { download ->
                val filePath = playableDownloadFilePath(download.filePath) ?: return@mapNotNull null
                download.uid?.let { uid -> uid to filePath }
            }
            .toMap()
    }
}
