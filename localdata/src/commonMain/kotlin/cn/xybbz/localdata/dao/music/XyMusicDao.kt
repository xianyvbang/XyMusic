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

package cn.xybbz.localdata.dao.music

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.Update
import cn.xybbz.localdata.data.music.AlbumMusic
import cn.xybbz.localdata.data.music.ArtistPopularMusic
import cn.xybbz.localdata.data.music.ArtistMusic
import cn.xybbz.localdata.data.music.FavoriteMusic
import cn.xybbz.localdata.data.music.HomeMusic
import cn.xybbz.localdata.data.music.MaximumPlayMusic
import cn.xybbz.localdata.data.music.NewestMusic
import cn.xybbz.localdata.data.music.PlayHistoryMusic
import cn.xybbz.localdata.data.music.PlayQueueMusic
import cn.xybbz.localdata.data.music.PlaylistMusic
import cn.xybbz.localdata.data.music.SimilarMusic
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.localdata.data.music.XyPlayMusic
import cn.xybbz.localdata.data.recommend.XyDailyRecommendHistory
import cn.xybbz.localdata.enums.MusicDataTypeEnum
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock

@Dao
interface XyMusicDao {

    @Transaction
    suspend fun saveDataBatch(data: List<XyMusic>): List<Long> {
        val saveBatch = saveBatch(data)
        var favoriteIndex = selectFavoriteIndex() ?: -1
        saveFavoriteMusic(data.filter { it.ifFavoriteStatus }.map {
            favoriteIndex += 1
            FavoriteMusic(
                musicId = it.itemId,
                index = favoriteIndex,
                connectionId = it.connectionId
            )
        })
        return saveBatch
    }


    /** 批量新增或更新音乐，避免 REPLACE 先删除旧行而触发关联表级联删除。 */
    @Upsert
    suspend fun saveBatch(data: List<XyMusic>): List<Long>

    @Transaction
    suspend fun saveBatch(
        data: List<XyMusic>,
        dataType: MusicDataTypeEnum,
        connectionId: Long,
        artistId: String? = null,
        playlistId: String? = null,
        mediaLibraryId: String? = null,
        sourceMusicId: String? = null
    ) {
        saveDataBatch(data)
        when (dataType) {
            MusicDataTypeEnum.HOME -> {

                var index = selectHomeIndex() ?: -1
                saveHomeMusic(data.map {
                    index += 1
                    HomeMusic(
                        musicId = it.itemId,
                        pic = it.pic,
                        name = it.name,
                        // 首页缓存单独保存下载地址，避免后续还原时丢失
                        downloadUrl = it.downloadUrl,
                        artists = it.artists,
                        album = it.album,
                        albumName = it.albumName,
                        codec = it.codec,
                        bitRate = it.bitRate,
                        runTimeTicks = it.runTimeTicks,
                        index = index,
                        connectionId = connectionId
                    )
                })
            }

            MusicDataTypeEnum.FAVORITE -> {
                var index = selectFavoriteIndex() ?: -1
                saveFavoriteMusic(data.map {
                    index += 1
                    FavoriteMusic(
                        musicId = it.itemId,
                        index = index,
                        connectionId = connectionId
                    )
                })
            }

            MusicDataTypeEnum.ALBUM -> {
                var index = selectAlbumIndex() ?: -1
                val albumMusicList = data.map {
                    index += 1
                    AlbumMusic(
                        albumId = it.album,
                        musicId = it.itemId,
                        index = index,
                        connectionId = connectionId
                    )
                }
                saveAlbumMusic(albumMusicList)
            }

            MusicDataTypeEnum.ARTIST -> {
                var index = selectArtistIndex() ?: -1
                artistId?.let { artist ->
                    saveArtistMusic(data.map {
                        index += 1
                        ArtistMusic(
                            artistId = artistId,
                            musicId = it.itemId,
                            index = index,
                            connectionId = connectionId
                        )
                    })
                }
            }

            MusicDataTypeEnum.PLAY_HISTORY -> {
                var index = selectPlayHistoryIndex() ?: -1
                savePlayHistoryMusic(data.map {
                    index += 1
                    PlayHistoryMusic(
                        musicId = it.itemId,
                        index = index,
                        connectionId = connectionId
                    )
                })
            }

            MusicDataTypeEnum.PLAY_QUEUE -> {
                var index = selectPlayQueueIndex() ?: -1
                savePlayQueueMusic(data.map {
                    index += 1
                    PlayQueueMusic(
                        musicId = it.itemId,
                        index = index,
                        connectionId = connectionId
                    )
                })
            }

            MusicDataTypeEnum.MAXIMUM_PLAY -> {
                var index = selectMaximumPlayIndex() ?: -1
                saveMaximumPlayMusic(data.map {
                    index += 1
                    MaximumPlayMusic(
                        musicId = it.itemId,
                        index = index,
                        connectionId = connectionId
                    )
                })
            }

            MusicDataTypeEnum.NEWEST -> {
                var index = selectNewestIndex() ?: -1
                saveNewestMusic(data.map {
                    index += 1
                    NewestMusic(
                        musicId = it.itemId,
                        index = index,
                        connectionId = connectionId
                    )
                })
            }

            MusicDataTypeEnum.GENRE -> {

            }

            MusicDataTypeEnum.PLAYLIST -> {
                var index = -1
                playlistId?.let {
                    val playlistMusic = data.map {
                        index += 1
                        PlaylistMusic(
                            playlistId = playlistId,
                            musicId = it.itemId,
                            index = index,
                            connectionId = connectionId
                        )
                    }
                    savePlaylistMusic(playlistMusic)
                }
            }

            MusicDataTypeEnum.RECOMMEND -> {
                val now = Clock.System.now().toEpochMilliseconds()
                saveRecommendedMusic(data.mapIndexed { index, item ->
                    XyDailyRecommendHistory(
                        songId = item.itemId,
                        connectionId = connectionId,
                        mediaLibraryId = mediaLibraryId,
                        recommendIndex = index,
                        timestamp = now
                    )
                })
            }

            MusicDataTypeEnum.ARTIST_POPULAR -> {
                artistId?.takeIf { it.isNotBlank() }?.let { artistKey ->
                    val now = Clock.System.now().toEpochMilliseconds()
                    removeArtistPopularMusic(artistKey, connectionId)
                    saveArtistPopularMusic(data.mapIndexed { index, item ->
                        ArtistPopularMusic(
                            artistKey = artistKey,
                            musicId = item.itemId,
                            connectionId = connectionId,
                            index = index,
                            cachedAt = now
                        )
                    })
                }
            }

            MusicDataTypeEnum.SIMILAR_MUSIC -> {
                sourceMusicId?.takeIf { it.isNotBlank() }?.let { sourceId ->
                    val now = Clock.System.now().toEpochMilliseconds()
                    removeSimilarMusic(sourceId, connectionId)
                    saveSimilarMusic(data.mapIndexed { index, item ->
                        SimilarMusic(
                            sourceMusicId = sourceId,
                            musicId = item.itemId,
                            connectionId = connectionId,
                            index = index,
                            cachedAt = now
                        )
                    })
                }
            }
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveHomeMusic(data: List<HomeMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFavoriteMusic(data: List<FavoriteMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAlbumMusic(data: List<AlbumMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveArtistMusic(data: List<ArtistMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlayHistoryMusic(data: List<PlayHistoryMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlayQueueMusic(data: List<PlayQueueMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMaximumPlayMusic(data: List<MaximumPlayMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveNewestMusic(data: List<NewestMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlaylistMusic(data: List<PlaylistMusic>)


    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRecommendedMusic(data: List<XyDailyRecommendHistory>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveArtistPopularMusic(data: List<ArtistPopularMusic>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSimilarMusic(data: List<SimilarMusic>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun save(data: XyMusic): Long

    @Update
    suspend fun update(data: XyMusic)

    @Query("delete from xy_music")
    suspend fun removeAll()

    @Transaction
    suspend fun removeAllWithReferences() {
        removeHomeMusicAll()
        removeFavoriteMusicAll()
        removeAlbumMusicAll()
        removeArtistMusicAll()
        removePlayHistoryMusicAll()
        removePlayQueueMusicAll()
        removeMaximumPlayMusicAll()
        removeNewestMusicAll()
        removePlaylistMusicAll()
        removeRecommendedMusicAll()
        removeArtistPopularMusicAll()
        removeSimilarMusicAll()
        removeAll()
    }

    @Transaction
    suspend fun removeByConnectionId(connectionId: Long) {
        removeHomeMusicByConnectionId(connectionId)
        removeFavoriteMusicByConnectionId(connectionId)
        removeAlbumMusicByConnectionId(connectionId)
        removeArtistMusicByConnectionId(connectionId)
        removePlayHistoryMusicByConnectionId(connectionId)
        removePlayQueueMusicByConnectionId(connectionId)
        removeMaximumPlayMusicByConnectionId(connectionId)
        removeNewestMusicByConnectionId(connectionId)
        removePlaylistMusicByConnectionId(connectionId)
        removeRecommendedMusicByConnectionId(connectionId)
        removeArtistPopularMusicByConnectionId(connectionId)
        removeSimilarMusicByConnectionId(connectionId)
        removeMusicByConnectionId(connectionId)
    }

    @Transaction
    suspend fun removeByType(
        dataType: MusicDataTypeEnum,
        artistId: String? = null,
        playlistId: String? = null,
        albumId: String? = null,
        itemIds: List<String>? = null,
        ifRemoveMusic: Boolean = true
    ) {
        when (dataType) {
            MusicDataTypeEnum.HOME -> {
                removeHomeMusic()
            }

            MusicDataTypeEnum.FAVORITE -> {
                removeFavoriteMusic()
            }

            MusicDataTypeEnum.ALBUM -> {
                albumId?.let {
                    removeAlbumMusic(albumId)
                }
            }

            MusicDataTypeEnum.ARTIST -> {
                artistId?.let { artist ->
                    removeArtistMusic(artist)
                }
            }

            MusicDataTypeEnum.PLAY_HISTORY -> {
                removePlayHistoryMusic()
            }

            MusicDataTypeEnum.PLAY_QUEUE -> {
                removePlayQueueMusic()
            }

            MusicDataTypeEnum.MAXIMUM_PLAY -> {
                removeMaximumPlayMusic()
            }

            MusicDataTypeEnum.NEWEST -> {
                removeNewestMusic()
            }

            MusicDataTypeEnum.GENRE -> {

            }

            MusicDataTypeEnum.PLAYLIST -> {
                playlistId?.let {
                    removePlaylistMusic(playlistId)
                }
            }

            MusicDataTypeEnum.RECOMMEND -> {
                if (!itemIds.isNullOrEmpty()) {
                    removeRecommendedMusicByItems(itemIds)
                } else {
                    removeRecommendedMusic()
                }
            }

            MusicDataTypeEnum.ARTIST_POPULAR -> {
                artistId?.let { artistKey ->
                    removeArtistPopularMusic(artistKey)
                }
            }

            MusicDataTypeEnum.SIMILAR_MUSIC -> {
                itemIds?.firstOrNull()?.let { sourceMusicId ->
                    removeSimilarMusic(sourceMusicId)
                }
            }
        }
        if (ifRemoveMusic)
            removeByNotQuote()
    }

    @Query(
        """
        delete from homemusic where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeHomeMusic()

    @Query(
        """
        delete from favoritemusic where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeFavoriteMusic()

    @Query(
        """
        delete from albumMusic where albumId = :albumId and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeAlbumMusic(albumId: String)

    @Query(
        """
        delete from artistMusic where artistId = :artistId and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeArtistMusic(artistId: String)

    @Query(
        """
        delete from playHistoryMusic where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removePlayHistoryMusic()

    @Query(
        """
        delete from playQueueMusic where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removePlayQueueMusic()

    @Query(
        """
        delete from maximumPlayMusic where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeMaximumPlayMusic()

    @Query(
        """
        delete from newestMusic where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeNewestMusic()

    @Query(
        """
        delete from playlistMusic where playlistId = :playlistId and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removePlaylistMusic(playlistId: String)

    @Query(
        """
        delete from xy_daily_recommend_history where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeRecommendedMusic()

    @Query(
        """
        delete from ArtistPopularMusic
        where artistKey = :artistKey
        and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeArtistPopularMusic(artistKey: String)

    @Query(
        """
        delete from ArtistPopularMusic
        where artistKey = :artistKey
        and connectionId = :connectionId
    """
    )
    suspend fun removeArtistPopularMusic(artistKey: String, connectionId: Long)

    @Query(
        """
        delete from SimilarMusic
        where sourceMusicId = :sourceMusicId
        and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeSimilarMusic(sourceMusicId: String)

    @Query(
        """
        delete from SimilarMusic
        where sourceMusicId = :sourceMusicId
        and connectionId = :connectionId
    """
    )
    suspend fun removeSimilarMusic(sourceMusicId: String, connectionId: Long)

    @Query(
        """
        delete from xy_daily_recommend_history
        where songId in (:itemIds)
        and connectionId = (select id from xy_connection_config where ifActive = 1)
        and (
            (mediaLibraryId is null and (select libraryIds from xy_connection_config where id = (select id from xy_connection_config where ifActive = 1)) is null)
            or mediaLibraryId = (select libraryIds from xy_connection_config where id = (select id from xy_connection_config where ifActive = 1))
        )
    """
    )
    suspend fun removeRecommendedMusicByItems(itemIds: List<String>)

    @Query("delete from homemusic")
    suspend fun removeHomeMusicAll()

    @Query("delete from homemusic where connectionId = :connectionId")
    suspend fun removeHomeMusicByConnectionId(connectionId: Long)

    @Query("delete from favoritemusic")
    suspend fun removeFavoriteMusicAll()

    @Query("delete from favoritemusic where connectionId = :connectionId")
    suspend fun removeFavoriteMusicByConnectionId(connectionId: Long)

    @Query("delete from albummusic")
    suspend fun removeAlbumMusicAll()

    @Query("delete from albummusic where connectionId = :connectionId")
    suspend fun removeAlbumMusicByConnectionId(connectionId: Long)

    @Query("delete from artistmusic")
    suspend fun removeArtistMusicAll()

    @Query("delete from artistmusic where connectionId = :connectionId")
    suspend fun removeArtistMusicByConnectionId(connectionId: Long)

    @Query("delete from playhistorymusic")
    suspend fun removePlayHistoryMusicAll()

    @Query("delete from playhistorymusic where connectionId = :connectionId")
    suspend fun removePlayHistoryMusicByConnectionId(connectionId: Long)

    @Query("delete from playqueuemusic")
    suspend fun removePlayQueueMusicAll()

    @Query("delete from playqueuemusic where connectionId = :connectionId")
    suspend fun removePlayQueueMusicByConnectionId(connectionId: Long)

    @Query("delete from maximumplaymusic")
    suspend fun removeMaximumPlayMusicAll()

    @Query("delete from maximumplaymusic where connectionId = :connectionId")
    suspend fun removeMaximumPlayMusicByConnectionId(connectionId: Long)

    @Query("delete from newestmusic")
    suspend fun removeNewestMusicAll()

    @Query("delete from newestmusic where connectionId = :connectionId")
    suspend fun removeNewestMusicByConnectionId(connectionId: Long)

    @Query("delete from playlistmusic")
    suspend fun removePlaylistMusicAll()

    @Query("delete from playlistmusic where connectionId = :connectionId")
    suspend fun removePlaylistMusicByConnectionId(connectionId: Long)

    @Query("delete from xy_daily_recommend_history")
    suspend fun removeRecommendedMusicAll()

    @Query("delete from xy_daily_recommend_history where connectionId = :connectionId")
    suspend fun removeRecommendedMusicByConnectionId(connectionId: Long)

    @Query("delete from artistpopularmusic")
    suspend fun removeArtistPopularMusicAll()

    @Query("delete from artistpopularmusic where connectionId = :connectionId")
    suspend fun removeArtistPopularMusicByConnectionId(connectionId: Long)

    @Query("delete from similarmusic")
    suspend fun removeSimilarMusicAll()

    @Query("delete from similarmusic where connectionId = :connectionId")
    suspend fun removeSimilarMusicByConnectionId(connectionId: Long)

    @Query("delete from xy_music where connectionId = :connectionId")
    suspend fun removeMusicByConnectionId(connectionId: Long)


    /**
     *  删除没有被引用的数据
     */
    @Query(
        """
        DELETE FROM xy_music 
        WHERE connectionId = (select id from xy_connection_config where ifActive = 1)
          AND NOT EXISTS (SELECT 1 FROM HomeMusic hm WHERE hm.musicId = xy_music.itemId AND hm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM AlbumMusic am WHERE am.musicId = xy_music.itemId AND am.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM ArtistMusic am WHERE am.musicId = xy_music.itemId AND am.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM PlaylistMusic pm WHERE pm.musicId = xy_music.itemId AND pm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM favoritemusic fm WHERE fm.musicId = xy_music.itemId AND fm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM maximumplaymusic mpm WHERE mpm.musicId = xy_music.itemId AND mpm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM newestmusic nm WHERE nm.musicId = xy_music.itemId AND nm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM playhistorymusic phm WHERE phm.musicId = xy_music.itemId AND phm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM playqueuemusic pqm WHERE pqm.musicId = xy_music.itemId AND pqm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM xy_daily_recommend_history drh WHERE drh.songId = xy_music.itemId AND drh.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM artistpopularmusic apm WHERE apm.musicId = xy_music.itemId AND apm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM similarmusic sm WHERE sm.musicId = xy_music.itemId AND sm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM similarmusic sm WHERE sm.sourceMusicId = xy_music.itemId AND sm.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM progress pr WHERE pr.musicId = xy_music.itemId AND pr.connectionId = xy_music.connectionId)
          AND NOT EXISTS (SELECT 1 FROM xy_lrc_config lc WHERE lc.itemId = xy_music.itemId AND lc.connectionId = xy_music.connectionId)
    """
    )
    suspend fun removeByNotQuote()


    /**
     * 获得音乐分页信息
     * @return [PagingSource<Int, XyMusic>]
     */
    @Query(
        """
        select hm.*
        from HomeMusic hm
        where hm.connectionId = :connectionId
        order by hm.`index`, hm.musicId
    """
    )
    fun selectHomeMusicListPage(connectionId: Long): PagingSource<Int, HomeMusic>

    /**
     * 获得音乐分页信息
     * @return [PagingSource<Int, XyMusic>]
     */
    @Query(
        """
        select hm.* from HomeMusic hm
        inner join xy_music mi on hm.musicId = mi.itemId and hm.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and hm.connectionId = active_cc.id
        WHERE (:ifFavorite IS NULL OR EXISTS (
            select 1 from favoritemusic fm
            where fm.musicId = mi.itemId
            and fm.connectionId = mi.connectionId
            and fm.ifFavorite = 1
        ))
        AND (:startYear IS NULL OR mi.year between :startYear and :endYear)
        order by hm.`index`
    """
    )
    fun selectHomeMusicListPageByYear(
        ifFavorite: Boolean?,
        startYear: Int?,
        endYear: Int?
    ): PagingSource<Int, HomeMusic>


    /**
     * 获得收藏分页信息
     */
    @Transaction
    @Query(
        """
        select mi.* from favoritemusic fm
        inner join xy_music mi on fm.musicId = mi.itemId and fm.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and fm.connectionId = active_cc.id
        order by `index`
    """
    )
    fun selectFavoriteMusicListPage(): PagingSource<Int, XyMusic>

    @Query(
        """
        select DISTINCT musicId from favoritemusic fm where ifFavorite = 1 and connectionId = (select id from xy_connection_config where ifActive = 1) 
    """
    )
    fun selectFavoriteListFlow(): Flow<List<String>>

    /**
     * 按艺术家id获得音乐分页列表
     * @param [artistId] 艺术家id
     * @return [PagingSource<Int, MusicArtistExtend>]
     */
    @Transaction
    @Query(
        """
        select mi.* from artistmusic am
        inner join xy_music mi on am.musicId = mi.itemId and am.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and am.connectionId = active_cc.id
        where  am.artistId = :artistId
        order by `index`
    """
    )
    fun selectArtistMusicListPage(artistId: String): PagingSource<Int, XyMusic>

    /**
     * 按专辑id获得音乐分页列表
     * @param [albumId] 专辑id
     * @return [PagingSource<Int, MusicArtistExtend>]
     */
    @Transaction
    @Query(
        """
        select mi.* from albummusic am
        inner join xy_music mi on am.musicId = mi.itemId and am.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and am.connectionId = active_cc.id
        where  am.albumId = :albumId
        order by `index`
    """
    )
    fun selectAlbumMusicListPage(albumId: String): PagingSource<Int, XyMusic>

    /**
     * 按歌单id获得音乐分页列表
     * @param [playlistId] 歌单id
     * @return [PagingSource<Int, MusicArtistExtend>]
     */
    @Transaction
    @Query(
        """
        select mi.* from playlistmusic pm
        inner join xy_music mi on pm.musicId = mi.itemId and pm.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and pm.connectionId = active_cc.id
        where  pm.playlistId = :playlistId
        order by `index`
    """
    )
    fun selectPlaylistMusicListPage(playlistId: String): PagingSource<Int, XyMusic>


    /**
     * 获得音乐分页信息
     * @return [List<XyMusic>]
     */
    fun selectLimitMusicListFlow(
        dataType: MusicDataTypeEnum,
        limit: Int
    ): Flow<List<XyMusic>> {
        return when (dataType) {
            MusicDataTypeEnum.HOME -> {
                flow {}
            }

            MusicDataTypeEnum.FAVORITE -> {
                flow {}
            }

            MusicDataTypeEnum.ALBUM -> {
                flow {}
            }

            MusicDataTypeEnum.ARTIST -> {
                flow {}
            }

            MusicDataTypeEnum.PLAY_HISTORY -> {
                selectPlayHistoryMusicExtendListFlow(limit)
            }

            MusicDataTypeEnum.PLAY_QUEUE -> {
                flow {}
            }

            MusicDataTypeEnum.MAXIMUM_PLAY -> {
                selectMaximumPlayMusicExtendListFlow(limit)
            }

            MusicDataTypeEnum.NEWEST -> {
                flow {}
            }

            MusicDataTypeEnum.GENRE -> {
                flow {}
            }

            MusicDataTypeEnum.PLAYLIST -> {
                flow {}
            }

            MusicDataTypeEnum.RECOMMEND -> {
                flow {}
            }

            MusicDataTypeEnum.ARTIST_POPULAR -> {
                flow {}
            }

            MusicDataTypeEnum.SIMILAR_MUSIC -> {
                flow {}
            }
        }
    }

    @Query(
        """
         select itemId,mi.pic,mi.name,mi.album,mi.albumName as albumName,mi.container,mi.artists,mi.artistIds,fm.ifFavorite as ifFavoriteStatus,
                mi.size,null as filePath,mi.runTimeTicks,mi.plexPlayKey as plexPlayKey,'' as musicUrl, 0 as ifHls, 1 as static,0 as audioBitRate
        from HomeMusic hm
        inner join xy_music mi on hm.musicId = mi.itemId and hm.connectionId = mi.connectionId
        left join favoritemusic fm on hm.musicId = fm.musicId and fm.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and hm.connectionId = active_cc.id
        order by hm.`index`
        limit :limit offset :startIndex 
    """
    )
    suspend fun selectMusicExtendList(
        limit: Int,
        startIndex: Int
    ): List<XyPlayMusic>

    /**
     * 获得播放历史的limit条数据
     */
    @Query(
        """
        select mi.* from PlayHistoryMusic phm
        inner join xy_music mi on phm.musicId = mi.itemId and phm.connectionId = mi.connectionId
         where phm.connectionId = (select id from xy_connection_config where ifActive = 1)
        and mi.connectionId = (select id from xy_connection_config where ifActive = 1)
        order by phm.`index`
        limit :limit
    """
    )
    fun selectPlayHistoryMusicExtendListFlow(
        limit: Int
    ): Flow<List<XyMusic>>

    @Query(
        """
        select mi.* from PlayHistoryMusic phm
        inner join xy_music mi on phm.musicId = mi.itemId and phm.connectionId = mi.connectionId
         where phm.connectionId = (select id from xy_connection_config where ifActive = 1)
        and mi.connectionId = (select id from xy_connection_config where ifActive = 1)
        order by phm.`index`
        limit :limit
    """
    )
    suspend fun selectPlayHistoryMusicExtendList(
        limit: Int
    ): List<XyMusic>

    /**
     * 获得播放历史的limit条数据
     */
    @Query(
        """
        select mi.* from PlayHistoryMusic phm
        inner join xy_music mi on phm.musicId = mi.itemId and phm.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and phm.connectionId = active_cc.id
        order by `index`
        limit :limit
    """
    )
    suspend fun selectPlayHistoryMusicList(
        limit: Int
    ): List<XyMusic>

    /**
     * 获得播放列表的数据
     */
    @Query(
        """
        select itemId,mi.pic,mi.name,mi.album,mi.albumName as albumName,mi.container,mi.artists,mi.artistIds,fm.ifFavorite as ifFavoriteStatus,mi.size,null as filePath,
                mi.runTimeTicks,mi.plexPlayKey as plexPlayKey,'' as musicUrl, 0 as ifHls, 1 as static,0 as audioBitRate
        from playqueuemusic pqm
        inner join xy_music mi on pqm.musicId = mi.itemId and pqm.connectionId = mi.connectionId
        left join favoritemusic fm on pqm.musicId = fm.musicId and fm.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and pqm.connectionId = active_cc.id
        order by pqm.`index`
    """
    )
    suspend fun selectPlayQueuePlayMusicList(): List<XyPlayMusic>


    @Query(
        """
        select * from playqueuemusic where musicId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1) limit 1
    """
    )
    suspend fun selectPlayQueueByItemId(itemId: String): PlayQueueMusic?

    /**
     * 获得歌单中音乐的数据
     */
    @Query(
        """
        select mi.* from playlistmusic pqm
        inner join xy_music mi on pqm.musicId = mi.itemId and pqm.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and pqm.connectionId = active_cc.id
        order by `index`
    """
    )
    suspend fun selectPlaylistMusicList(): List<XyMusic>

    /**
     * 获得最多播放的limit条数据
     */
    @Query(
        """
        select mi.* from maximumplaymusic mpm
        inner join xy_music mi on mpm.musicId = mi.itemId and mpm.connectionId = mi.connectionId
         where mpm.connectionId = (select id from xy_connection_config where ifActive = 1)
        and mi.connectionId = (select id from xy_connection_config where ifActive = 1)
        order by mpm.`index`
        limit :limit
    """
    )
    fun selectMaximumPlayMusicExtendListFlow(
        limit: Int
    ): Flow<List<XyMusic>>


    @Query(
        """
        select mi.* from maximumplaymusic mpm
        inner join xy_music mi on mpm.musicId = mi.itemId and mpm.connectionId = mi.connectionId
         where mpm.connectionId = (select id from xy_connection_config where ifActive = 1)
        and mi.connectionId = (select id from xy_connection_config where ifActive = 1)
        order by mpm.`index`
        limit :limit
    """
    )
    suspend fun selectMaximumPlayMusicExtendList(
        limit: Int
    ): List<XyMusic>


    @Query(
        """
        select mi.* from xy_daily_recommend_history mpm
        inner join xy_music mi on mpm.songId = mi.itemId and mpm.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mpm.connectionId = active_cc.id
        inner join xy_connection_config xcc on xcc.id = active_cc.id
        where mi.connectionId = active_cc.id
        and (
            (mpm.mediaLibraryId is null and xcc.libraryIds is null)
            or mpm.mediaLibraryId = xcc.libraryIds
        )
        order by mpm.timestamp, mpm.recommendIndex desc 
        limit :limit
    """
    )
    fun selectRecommendedMusicExtendListFlow(
        limit: Int
    ): Flow<List<XyMusic>>

    @Query(
        """
        select mi.* from xy_daily_recommend_history mpm
        inner join xy_music mi on mpm.songId = mi.itemId and mpm.connectionId = mi.connectionId
        where mpm.connectionId = (select id from xy_connection_config where ifActive = 1)
        and mi.connectionId = (select id from xy_connection_config where ifActive = 1)
        and (
            (mpm.mediaLibraryId is null and (select libraryIds from xy_connection_config where id = (select id from xy_connection_config where ifActive = 1)) is null)
            or mpm.mediaLibraryId = (select libraryIds from xy_connection_config where id = (select id from xy_connection_config where ifActive = 1))
        )
        order by mpm.timestamp, mpm.recommendIndex desc 
        limit :limit
    """
    )
    suspend fun selectRecommendedMusicExtendList(
        limit: Int
    ): List<XyMusic>

    @Query(
        """
        select mi.* from artistpopularmusic apm
        inner join xy_music mi on apm.musicId = mi.itemId and apm.connectionId = mi.connectionId
        where apm.artistKey = :artistKey
        and apm.connectionId = :connectionId
        and mi.connectionId = :connectionId
        order by apm.`index`, apm.musicId
    """
    )
    suspend fun selectArtistPopularMusicList(
        artistKey: String,
        connectionId: Long
    ): List<XyMusic>

    @Query(
        """
        select min(cachedAt) from artistpopularmusic
        where artistKey = :artistKey
        and connectionId = :connectionId
    """
    )
    suspend fun selectArtistPopularMusicCachedAt(
        artistKey: String,
        connectionId: Long
    ): Long?

    @Query(
        """
        select mi.* from similarmusic sm
        inner join xy_music mi on sm.musicId = mi.itemId and sm.connectionId = mi.connectionId
        where sm.sourceMusicId = :sourceMusicId
        and sm.connectionId = :connectionId
        and mi.connectionId = :connectionId
        order by sm.`index`, sm.musicId
    """
    )
    suspend fun selectSimilarMusicList(
        sourceMusicId: String,
        connectionId: Long
    ): List<XyMusic>

    @Query(
        """
        select min(cachedAt) from similarmusic
        where sourceMusicId = :sourceMusicId
        and connectionId = :connectionId
    """
    )
    suspend fun selectSimilarMusicCachedAt(
        sourceMusicId: String,
        connectionId: Long
    ): Long?


    /**
     * 根据id查询XyItem详情
     * @param [itemId] 音乐 ID
     * @return [XyItem?]
     */
    @Query("select * from xy_music where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)limit 1")
    suspend fun selectById(
        itemId: String
    ): XyMusic?

    @Query(
        """
        select itemId,mi.pic,mi.name,mi.album,mi.albumName as albumName,mi.container,mi.artists,mi.artistIds,fm.ifFavorite as ifFavoriteStatus,mi.size,null as filePath,
                mi.runTimeTicks,mi.plexPlayKey as plexPlayKey,'' as musicUrl, 0 as ifHls, 1 as static,0 as audioBitRate
        from xy_music mi 
        left join favoritemusic fm on mi.itemId = fm.musicId and fm.connectionId = mi.connectionId
        where mi.itemId = :itemId
        and mi.connectionId = (select id from xy_connection_config where ifActive = 1)
        limit 1
    """
    )
    suspend fun selectExtendById(
        itemId: String
    ): XyPlayMusic?

    @Query("select * from xy_music where itemId in (:itemIds) and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun selectByIds(
        itemIds: List<String>
    ): List<XyMusic>

    /**
     * 根据 id 列表批量查询音乐详情。
     *
     * 注意：SQLite 的 in 查询不保证返回顺序与传入顺序一致，调用方如需保持顺序，
     * 必须按自己的 id 顺序对结果重新排序。
     */
    @Query(
        """
        select itemId,xm.pic,xm.name,xm.album,xm.albumName as albumName,xm.container,xm.artists,xm.artistIds,fm.ifFavorite as ifFavoriteStatus,xm.size,null as filePath,
                xm.runTimeTicks,xm.plexPlayKey as plexPlayKey,'' as musicUrl, 0 as ifHls, 1 as static,0 as audioBitRate
        from xy_music xm 
        left join favoritemusic fm on xm.itemId = fm.musicId and fm.connectionId = xm.connectionId
        where xm.itemId in (:itemIds) 
        and xm.connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun selectExtendByIds(
        itemIds: List<String>
    ): List<XyPlayMusic>

    /**
     * 根据id查询XyItem详情
     * @param [itemId] 音乐 ID
     * @return [XyItem?]
     */
    @Query("select * from xy_music where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)limit 1")
    fun selectByIdFlow(
        itemId: String
    ): Flow<XyMusic?>

    /**
     * 根据itemId,数据源数据类型删除数据
     * @param [itemId] 项目id
     */
    @Query(
        """
        delete from xy_music where 
        itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1) 
    """
    )
    suspend fun removeByItemId(itemId: String)

    /**
     * 根据musicId删除所有数据
     */
    @Query(
        """
        delete from xy_music where itemId in (:itemIds) and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeByItemIds(itemIds: List<String>)

    /**
     * 获得当前链接里的所有音乐信息
     */
    @Query("select * from xy_music where connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun selectAllData(): List<XyMusic>

    /**
     * 获得播放次数最多的歌曲
     */
    @Transaction
    @Query(
        """
       select mi.* from artistmusic am
        inner join xy_music mi on am.musicId = mi.itemId and am.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and am.connectionId = active_cc.id
        order by `index`
        limit :limit
    """
    )
    suspend fun selectMaximumPlayMusicList(
        limit: Int
    ): List<XyMusic>


    /**
     * 更新收藏状态
     */
    @Transaction
    suspend fun updateFavoriteByItemId(ifFavorite: Boolean, itemId: String, connectionId: Long) {

        val favoriteIndex = selectFavoriteIndex() ?: -1
        saveFavoriteMusic(
            FavoriteMusic(
                musicId = itemId,
                connectionId = connectionId,
                ifFavorite = ifFavorite,
                index = favoriteIndex + 1
            )
        )
//        updateMusicFavorite(ifFavorite, itemId)
    }

    /**
     * 更新收藏状态
     */
    @Query("update xy_music set ifFavoriteStatus = :ifFavorite where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1) ")
    suspend fun updateMusicFavorite(ifFavorite: Boolean, itemId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFavoriteMusic(data: FavoriteMusic)


    /**
     * 根据创建时间排序,保留最新的20条
     */
    @Transaction
    suspend fun deletePlayHistory() {
        deletePlayHistoryMusic()
        removeByNotQuote()
    }

    /**
     * 根据创建时间排序,保留最新的20条
     */
    @Query(
        """
    DELETE FROM playhistorymusic
    WHERE musicId IN (
        SELECT musicId FROM playhistorymusic
         where connectionId = (select id from xy_connection_config where ifActive = 1)
        ORDER BY `index` ASC
        LIMIT (SELECT COUNT(*) FROM playhistorymusic where connectionId = (select id from xy_connection_config where ifActive = 1)) - 20
    )
    AND connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun deletePlayHistoryMusic()

    /**
     * 更新播放次数
     */
    @Query("update xy_music set playedCount = playedCount + 1 where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun updateByPlayedCount(itemId: String)

    /**
     * 获得播放历史数量
     */
    @Query(
        """
        select count(musicId) from playhistorymusic where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun selectPlayHistoryCount(): Long

    @Query("select `index` from homemusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectHomeIndex(): Int?

    @Query("select `index` from favoritemusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectFavoriteIndex(): Int?

    @Query("select `index` from albummusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectAlbumIndex(): Int?

    @Query("select `index` from artistmusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectArtistIndex(): Int?

    @Query("select `index` from playlistmusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectPlaylistIndex(): Int?

    @Query("select `index` from playhistorymusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectPlayHistoryIndex(): Int?

    @Query("select `index` from playqueuemusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectPlayQueueIndex(): Int?

    @Query("select `index` from maximumplaymusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectMaximumPlayIndex(): Int?

    @Query("select `index` from newestmusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectNewestIndex(): Int?

    @Query("select `index` from playlistmusic where connectionId = (select id from xy_connection_config where ifActive = 1) and playlistId = :playlistId and musicId in (:musicIds)")
    suspend fun selectMusicIndexByPlaylistId(playlistId: String, musicIds: List<String>): List<Int>


    @Query("select `index` from playhistorymusic where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` limit 1")
    suspend fun selectPlayHistoryIndexAsc(): Int?

    /**
     * 根据数据源获得歌单音乐关联数据
     */
    @Query(
        """
        select pm.*
        from playlistmusic pm 
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on pm.connectionId = active_cc.id
        order by `index`
    """
    )
    suspend fun selectPlaylistMusic(): List<PlaylistMusic>

    /**
     * 根据数据源获得歌单音乐关联数据
     */
    @Query(
        """
        select pm.*
        from playlistmusic pm 
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on pm.connectionId = active_cc.id
        where pm.playlistId = :playlistId
        order by `index`
    """
    )
    suspend fun selectPlaylistMusicById(playlistId: String): List<PlaylistMusic>

    /**
     * 根据数据源获得歌单音乐关联数据
     */
    @Query(
        """
        select xm.*
        from playlistmusic pm 
        inner join xy_music xm on xm.itemId = pm.musicId and xm.connectionId = pm.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on pm.connectionId = active_cc.id
        where pm.playlistId = :playlistId
        order by `index` limit 1
    """
    )
    suspend fun selectPlaylistMusicOneById(playlistId: String): XyMusic?

    /**
     * 根据itemIds获得音乐列表
     */
    @Query("select * from xy_music where connectionId = (select id from xy_connection_config where ifActive = 1) and itemId in (:itemIds)")
    suspend fun selectMusicListByItemIds(itemIds: List<String>): List<XyMusic>

    @Query(
        """
        select itemId,xm.pic,xm.name,xm.album,xm.albumName as albumName,xm.container,xm.artists,xm.artistIds,fm.ifFavorite as ifFavoriteStatus,xm.size,null as filePath,
                xm.runTimeTicks,xm.plexPlayKey as plexPlayKey,'' as musicUrl, 0 as ifHls, 1 as static,0 as audioBitRate
        from albummusic am
        inner join xy_music xm on am.musicId = xm.itemId and am.connectionId = xm.connectionId
        left join favoritemusic fm on xm.itemId = fm.musicId and fm.connectionId = xm.connectionId
         inner join (select id from xy_connection_config where ifActive = 1) active_cc on xm.connectionId = active_cc.id and am.connectionId = active_cc.id
        where am.albumId = :albumId
        order by am.`index`
        limit :limit offset :startIndex
    """
    )
    suspend fun selectMusicExtendListByAlbumId(
        albumId: String,
        limit: Int,
        startIndex: Int
    ): List<XyPlayMusic>


    @Query(
        """
        select itemId,xm.pic,xm.name,xm.album,xm.albumName as albumName,xm.container,xm.artists,xm.artistIds,xm.artistIds,fm.ifFavorite as ifFavoriteStatus,xm.size,null as filePath,
                xm.runTimeTicks,xm.plexPlayKey as plexPlayKey,'' as musicUrl, 0 as ifHls, 1 as static,0 as audioBitRate
        from artistmusic am
        inner join xy_music xm on am.musicId = xm.itemId and am.connectionId = xm.connectionId
        left join favoritemusic fm on xm.itemId = fm.musicId and fm.connectionId = xm.connectionId
         inner join (select id from xy_connection_config where ifActive = 1) active_cc on xm.connectionId = active_cc.id and am.connectionId = active_cc.id
        where am.artistId = :artistId
        order by am.`index`
        limit :limit offset :startIndex
    """
    )
    suspend fun selectMusicExtendListByArtistId(
        artistId: String,
        limit: Int,
        startIndex: Int
    ): List<XyPlayMusic>

    @Query(
        """
        select itemId,xm.pic,xm.name,xm.album,xm.albumName as albumName,xm.container,xm.artists,xm.artistIds,fm.ifFavorite as ifFavoriteStatus,xm.size,null as filePath,
                xm.runTimeTicks,xm.plexPlayKey as plexPlayKey,'' as musicUrl, 0 as ifHls, 1 as static,0 as audioBitRate
        from favoritemusic fm
        inner join xy_music xm on fm.musicId = xm.itemId and fm.connectionId = xm.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xm.connectionId = active_cc.id and fm.connectionId = active_cc.id
        order by fm.`index`
        limit :limit offset :startIndex
    """
    )
    suspend fun selectMusicExtendListByFavorite(
        limit: Int,
        startIndex: Int
    ): List<XyPlayMusic>

    /**
     * 根据indexNumber删除数据
     */
    @Query("delete from playlistmusic where playlistId = :playlistId and `index` in (:musicIndex) and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun removeByPlaylistMusicByIndex(playlistId: String, musicIndex: List<String>)

    /**
     * 根据音乐id删除数据
     */
    @Query("delete from playlistmusic where playlistId = :playlistId and musicId in (:musicIds) and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun removeByPlaylistMusicByMusicId(playlistId: String, musicIds: List<String>)

    /**
     * 根据音乐id删除数据
     */
    @Query("delete from playlistmusic where playlistId = :playlistId and musicId = :musicId and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun removeByPlaylistMusicByMusicId(playlistId: String, musicId: String)

    @Query(
        """
        SELECT EXISTS (
            SELECT 1
            FROM favoritemusic
            WHERE connectionId = (select id from xy_connection_config where ifActive = 1)
            AND musicId = :itemId
            AND ifFavorite = 1
            AND `index` IS NOT NULL
        )
    """
    )
    suspend fun selectIfFavoriteByMusic(itemId: String): Boolean
}
