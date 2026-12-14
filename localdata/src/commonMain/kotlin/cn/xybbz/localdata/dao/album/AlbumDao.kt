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

package cn.xybbz.localdata.dao.album

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import cn.xybbz.localdata.data.album.ArtistAlbum
import cn.xybbz.localdata.data.album.FavoriteAlbum
import cn.xybbz.localdata.data.album.GenreAlbum
import cn.xybbz.localdata.data.album.HomeAlbum
import cn.xybbz.localdata.data.album.MaximumPlayAlbum
import cn.xybbz.localdata.data.album.NewestAlbum
import cn.xybbz.localdata.data.album.PlayHistoryAlbum
import cn.xybbz.localdata.data.album.XyAlbum
import cn.xybbz.localdata.enums.MusicDataTypeEnum
import kotlinx.coroutines.flow.Flow

@Dao
interface AlbumDao {

    @Upsert
    suspend fun saveDataBatch(data: List<XyAlbum>)

    @Transaction
    suspend fun saveBatch(
        data: List<XyAlbum>,
        dataType: MusicDataTypeEnum,
        connectionId: Long,
        artistId: String? = null,
        genreId: String? = null
    ) {
        saveDataBatch(data)
        //写入FavoriteAlbum
        val favoriteAlbums = data.filter { it.ifFavorite }.map {
            FavoriteAlbum(
                it.itemId,
                connectionId
            )
        }
        if (favoriteAlbums.isNotEmpty())
            saveBatchFavoriteAlbum(favoriteAlbums)
        when (dataType) {
            MusicDataTypeEnum.HOME -> {
                var index = selectHomeIndex() ?: -1
                saveHomeAlbum(data.map {
                    index += 1
                    HomeAlbum(
                        albumId = it.itemId,
                        index = index,
                        connectionId = connectionId
                    )
                })
            }

            MusicDataTypeEnum.FAVORITE -> {}
            MusicDataTypeEnum.ALBUM -> {}
            MusicDataTypeEnum.ARTIST -> {
                artistId?.let { artist ->
                    var index = selectArtistIndex() ?: -1
                    saveArtistAlbum(data.map {
                        index += 1
                        ArtistAlbum(
                            artistId = artistId,
                            albumId = it.itemId,
                            index = index,
                            connectionId = connectionId
                        )
                    })
                }
            }

            MusicDataTypeEnum.PLAY_HISTORY -> {
                var index = selectPlayHistoryIndex() ?: -1
                savePlayHistoryAlbum(
                    data.map {
                        index += 1
                        PlayHistoryAlbum(
                            albumId = it.itemId,
                            index = index,
                            connectionId = connectionId
                        )
                    }
                )
            }

            MusicDataTypeEnum.PLAY_QUEUE -> {}
            MusicDataTypeEnum.MAXIMUM_PLAY -> {

                var index = selectMaximumPlayIndex() ?: -1
                saveMaximumPlayAlbum(
                    data.map {
                        index += 1
                        MaximumPlayAlbum(
                            albumId = it.itemId,
                            index = index,
                            connectionId = connectionId
                        )
                    }
                )

            }

            MusicDataTypeEnum.NEWEST -> {
                var index = selectNewestIndex() ?: -1
                saveNewestAlbum(data.map {
                    index += 1
                    NewestAlbum(
                        albumId = it.itemId,
                        index = index,
                        connectionId = connectionId
                    )
                })
            }

            MusicDataTypeEnum.GENRE -> {
                genreId?.let { genreId ->
                    var index = selectGenreIndex(genreId) ?: -1
                    saveGenrePlayAlbum(data.map {
                        index += 1
                        GenreAlbum(
                            albumId = it.itemId,
                            genreId = genreId,
                            index = index,
                            connectionId = connectionId
                        )
                    })
                }

            }

            MusicDataTypeEnum.PLAYLIST -> {}
            MusicDataTypeEnum.RECOMMEND -> {}
            MusicDataTypeEnum.ARTIST_POPULAR -> {}
            MusicDataTypeEnum.SIMILAR_MUSIC -> {}
        }

    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveHomeAlbum(data: List<HomeAlbum>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveArtistAlbum(data: List<ArtistAlbum>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveNewestAlbum(data: List<NewestAlbum>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlayHistoryAlbum(data: List<PlayHistoryAlbum>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMaximumPlayAlbum(data: List<MaximumPlayAlbum>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveGenrePlayAlbum(data: List<GenreAlbum>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBatchFavoriteAlbum(data: List<FavoriteAlbum>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFavoriteAlbum(data: FavoriteAlbum)

    @Query("select `index` from homealbum where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectHomeIndex(): Int?

    @Query("select `index` from artistalbum where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectArtistIndex(): Int?

    @Query("select `index` from newestalbum where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectNewestIndex(): Int?

    @Query("select `index` from playhistoryalbum where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectPlayHistoryIndex(): Int?

    /** 查询最多播放专辑当前使用的最大排序索引。 */
    @Query("select `index` from maximumplayalbum where connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectMaximumPlayIndex(): Int?

    /** 查询指定流派专辑当前使用的最大排序索引。 */
    @Query("select `index` from genrealbum where genreId = :genreId and connectionId = (select id from xy_connection_config where ifActive = 1) order by `index` desc limit 1")
    suspend fun selectGenreIndex(genreId: String): Int?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun save(data: XyAlbum): Long

    @Update
    suspend fun update(data: XyAlbum)

    @Query("update xy_album set name = :name where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun updateName(itemId: String, name: String)

    @Query("update xy_album set pic = (select pic from xy_music where itemId = (select musicId from playlistmusic where playlistId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1) limit 1) and connectionId = (select id from xy_connection_config where ifActive = 1)) where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun updatePic(itemId: String)

    @Query("update xy_album set pic = :pic,musicCount = (select count(musicId) from playlistmusic where playlistId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)) where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun updatePicAndCount(itemId: String, pic: String)

    /**
     * 按艺术家id获得音乐分页列表
     * @param [artistId] 艺术家id
     * @return [PagingSource<Int, MusicArtistExtend>]
     */
    @Transaction
    @Query(
        """
        select xa.* from artistalbum aa
        inner join xy_album xa on aa.albumId = xa.itemId and aa.connectionId = xa.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id and aa.connectionId = active_cc.id
        where  aa.artistId = :artistId
    """
    )
    fun selectArtistAlbumListPage(artistId: String): PagingSource<Int, XyAlbum>

    /**
     * 获得流派专辑分页信息
     */
    @Transaction
    @Query(
        """
        select mi.* from genrealbum ga
        inner join xy_album mi on ga.albumId = mi.itemId and ga.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and ga.connectionId = active_cc.id
        where ga.genreId = :genreId
        order by `index`
    """
    )
    fun selectGenreAlbumListPage(genreId: String): PagingSource<Int, XyAlbum>

    /**
     * 获得专辑分页信息
     */
    @Transaction
    @Query(
        """
        select mi.* from homealbum ha
        inner join xy_album mi on ha.albumId = mi.itemId and ha.connectionId = mi.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on mi.connectionId = active_cc.id and ha.connectionId = active_cc.id
        order by `index`
    """
    )
    fun selectHomeAlbumListPage(): PagingSource<Int, XyAlbum>

    /**
     * 根据数据类型删除音乐
     */
    @Transaction
    suspend fun removeByType(
        dataType: MusicDataTypeEnum,
        artistId: String? = null,
        genreId: String? = null
    ) {
        when (dataType) {
            MusicDataTypeEnum.HOME -> {
                removeHomeAlbum()
            }

            MusicDataTypeEnum.FAVORITE -> {}
            MusicDataTypeEnum.ALBUM -> {}
            MusicDataTypeEnum.ARTIST -> {
                artistId?.let {
                    removeArtistAlbum(artistId)
                }
            }

            MusicDataTypeEnum.PLAY_HISTORY -> {
                removePlayHistoryAlbum()
            }

            MusicDataTypeEnum.PLAY_QUEUE -> {}
            MusicDataTypeEnum.MAXIMUM_PLAY -> {
                removeMaximumPlayAlbum()
            }

            MusicDataTypeEnum.NEWEST -> {
                removeNewestAlbum()
            }

            MusicDataTypeEnum.GENRE -> {
                genreId?.let {
                    removeGenreAlbum(genreId)
                }
            }
            MusicDataTypeEnum.PLAYLIST -> {}
            MusicDataTypeEnum.RECOMMEND -> {}
            MusicDataTypeEnum.ARTIST_POPULAR -> {}
            MusicDataTypeEnum.SIMILAR_MUSIC -> {}
        }
        removeByNotQuote()
    }

    @Query(
        """
        delete from homealbum where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeHomeAlbum()

    @Query(
        """
        delete from ArtistAlbum where artistId = :artistId and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeArtistAlbum(artistId: String)

    @Query(
        """
        delete from NewestAlbum where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeNewestAlbum()


    @Query(
        """
        delete from playhistoryalbum where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removePlayHistoryAlbum()

    @Query(
        """
        delete from maximumplayalbum where connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeMaximumPlayAlbum()

    @Query(
        """
        delete from genrealbum where genreId = :genreId and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun removeGenreAlbum(genreId: String)

    /**
     *  删除没有被引用的数据
     */
    @Query(
        """
        DELETE FROM xy_album 
        WHERE connectionId = (select id from xy_connection_config where ifActive = 1)
          AND NOT EXISTS (SELECT 1 FROM homealbum ha WHERE ha.albumId = xy_album.itemId AND ha.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM genrealbum ga WHERE ga.albumId = xy_album.itemId AND ga.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM newestalbum na WHERE na.albumId = xy_album.itemId AND na.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM playhistoryalbum pha WHERE pha.albumId = xy_album.itemId AND pha.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM maximumplayalbum mpa WHERE mpa.albumId = xy_album.itemId AND mpa.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM artistalbum aa WHERE aa.albumId = xy_album.itemId AND aa.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM favoritealbum fa WHERE fa.albumId = xy_album.itemId AND fa.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM albummusic am WHERE am.albumId = xy_album.itemId AND am.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM playlistmusic pm WHERE pm.playlistId = xy_album.itemId AND pm.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM xy_enable_progress ep WHERE ep.albumId = xy_album.itemId AND ep.connectionId = xy_album.connectionId)
          AND NOT EXISTS (SELECT 1 FROM skip_time st WHERE st.albumId = xy_album.itemId AND st.connectionId = xy_album.connectionId)
          and ifPlaylist = 0
    """
    )
    suspend fun removeByNotQuote()


    @Query("delete from xy_album")
    suspend fun removeAll()

    @Transaction
    suspend fun removeAllWithReferences() {
        removeHomeAlbumAll()
        removeArtistAlbumAll()
        removeNewestAlbumAll()
        removePlayHistoryAlbumAll()
        removeMaximumPlayAlbumAll()
        removeGenreAlbumAll()
        removeFavoriteAlbumAll()
        removeAll()
    }

    @Transaction
    suspend fun removeByConnectionIdWithReferences(connectionId: Long) {
        removeHomeAlbumByConnectionId(connectionId)
        removeArtistAlbumByConnectionId(connectionId)
        removeNewestAlbumByConnectionId(connectionId)
        removePlayHistoryAlbumByConnectionId(connectionId)
        removeMaximumPlayAlbumByConnectionId(connectionId)
        removeGenreAlbumByConnectionId(connectionId)
        removeFavoriteAlbumByConnectionId(connectionId)
        removeByConnectionId(connectionId)
    }

    /**
     * 根据链接id删除专辑
     */
    @Query("delete from xy_album where connectionId = :connectionId")
    suspend fun removeByConnectionId(connectionId: Long)

    @Query("delete from homealbum")
    suspend fun removeHomeAlbumAll()

    @Query("delete from homealbum where connectionId = :connectionId")
    suspend fun removeHomeAlbumByConnectionId(connectionId: Long)

    @Query("delete from artistalbum")
    suspend fun removeArtistAlbumAll()

    @Query("delete from artistalbum where connectionId = :connectionId")
    suspend fun removeArtistAlbumByConnectionId(connectionId: Long)

    @Query("delete from newestalbum")
    suspend fun removeNewestAlbumAll()

    @Query("delete from newestalbum where connectionId = :connectionId")
    suspend fun removeNewestAlbumByConnectionId(connectionId: Long)

    @Query("delete from playhistoryalbum")
    suspend fun removePlayHistoryAlbumAll()

    @Query("delete from playhistoryalbum where connectionId = :connectionId")
    suspend fun removePlayHistoryAlbumByConnectionId(connectionId: Long)

    @Query("delete from maximumplayalbum")
    suspend fun removeMaximumPlayAlbumAll()

    @Query("delete from maximumplayalbum where connectionId = :connectionId")
    suspend fun removeMaximumPlayAlbumByConnectionId(connectionId: Long)

    @Query("delete from genrealbum")
    suspend fun removeGenreAlbumAll()

    @Query("delete from genrealbum where connectionId = :connectionId")
    suspend fun removeGenreAlbumByConnectionId(connectionId: Long)

    @Query("delete from favoritealbum")
    suspend fun removeFavoriteAlbumAll()

    @Query("delete from favoritealbum where connectionId = :connectionId")
    suspend fun removeFavoriteAlbumByConnectionId(connectionId: Long)

    @Query("delete from xy_album where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun removeById(itemId: String)

    /**
     * 删除服务端已不存在的歌单。
     * 仍然存在的歌单行必须保留：PlaylistMusic 依赖该行的外键（ON DELETE CASCADE），
     * 整体删除会连带清空歌单的歌曲关联，导致歌单详情页在缓存冷却期内一直为空。
     *
     * @param [keepItemIds] 本次从服务端拉取到的歌单 id，必须非空
     */
    @Query(
        """
        delete from xy_album where ifPlaylist = 1
        and connectionId = (select id from xy_connection_config where ifActive = 1)
        and itemId not in (:keepItemIds)
    """
    )
    suspend fun removePlaylistsNotIn(keepItemIds: List<String>)

    /**
     * 根据id获得专辑信息数据
     */
    @Query(
        """
        select itemId,pic,name,artistIds,artists,genreIds,connectionId,year,
        premiereDate,ifPlaylist,musicCount,createTime from xy_album
        where itemId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1) 
    """
    )
    suspend fun selectById(itemId: String): XyAlbum?

    /**
     * 根据id获得专辑收藏信息
     */
    @Query(
        """
        select ifFavorite from favoritealbum
        where albumId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1) 
    """
    )
    suspend fun selectFavoriteById(itemId: String): Boolean?

    /**
     * 根据数据源获得最新专辑列表数据
     */
    @Query(
        """
        select xa.itemId,xa.pic,xa.name,xa.artistIds,xa.artists,xa.genreIds,xa.connectionId,xa.year,
        xa.premiereDate,xa.ifPlaylist,xa.musicCount,xa.createTime from newestalbum na
        inner join xy_album xa on na.albumId = xa.itemId and na.connectionId = xa.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id and na.connectionId = active_cc.id
        order by `index`
        limit :limit
    """
    )
    fun selectNewestListFlow(limit: Int): Flow<List<XyAlbum>>

    @Query(
        """
        select xa.itemId,xa.pic,xa.name,xa.artistIds,xa.artists,xa.genreIds,xa.connectionId,xa.year,
        xa.premiereDate,xa.ifPlaylist,xa.musicCount,xa.createTime from newestalbum na
        inner join xy_album xa on na.albumId = xa.itemId and na.connectionId = xa.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id and na.connectionId = active_cc.id
        order by `index`
        limit :limit
    """
    )
    suspend fun selectNewestList(limit: Int): List<XyAlbum>

    /**
     * 根据数据源获得歌单列表数据
     */
    @Query(
        """
        select xa.itemId,xa.pic,xa.name,xa.artistIds,xa.artists,xa.genreIds,xa.connectionId,xa.year,
        xa.premiereDate,xa.ifPlaylist,xa.musicCount,xa.createTime,
        (select count(musicId) from playlistmusic where connectionId = xa.connectionId and playlistId = xa.itemId) as musicCount
        from xy_album xa
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id
        where ifPlaylist = 1
        order by xa.createTime
    """
    )
    fun selectPlaylistFlow(): Flow<List<XyAlbum>>

    /**
     * 根据数据源获得歌单列表数据
     */
    @Query(
        """
         select xa.itemId,xa.pic,xa.name,xa.artistIds,xa.artists,xa.genreIds,xa.connectionId,xa.year,
        xa.premiereDate,xa.ifPlaylist,xa.musicCount,xa.createTime,
        (select count(musicId) from playlistmusic where connectionId = xa.connectionId and playlistId = xa.itemId) as musicCount
        from xy_album xa
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id
        where ifPlaylist = 1
        order by xa.createTime
    """
    )
    suspend fun selectPlaylist(): List<XyAlbum>


    /**
     * 查询所有数据
     */
    @Query("""
        select itemId,pic,name,artistIds,artists,genreIds,connectionId,year,
        premiereDate,ifPlaylist,musicCount,createTime from xy_album
    """)
    suspend fun selectAllData(): List<XyAlbum>

    /**
     * 根据艺术家id获得专辑列表
     */
    @Query(
        """
        select albumId from ArtistAlbum
        where artistId = :artistId
        and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun selectListByArtistId(artistId: String): List<String>


    /**
     * 获得最多播放的limit条数据
     */
    @Query(
        """
        select xa.itemId,xa.pic,xa.name,xa.artistIds,xa.artists,xa.genreIds,xa.connectionId,xa.year,
        xa.premiereDate,xa.ifPlaylist,xa.musicCount,xa.createTime from maximumplayalbum mpm
        inner join xy_album xa on mpm.albumId = xa.itemId and mpm.connectionId = xa.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id and mpm.connectionId = active_cc.id
        order by `index`
        limit :limit
    """
    )
    fun selectMaximumPlayAlbumListFlow(
        limit: Int
    ): Flow<List<XyAlbum>>

    @Query(
        """
        select xa.itemId,xa.pic,xa.name,xa.artistIds,xa.artists,xa.genreIds,xa.connectionId,xa.year,
        xa.premiereDate,xa.ifPlaylist,xa.musicCount,xa.createTime from maximumplayalbum mpm
        inner join xy_album xa on mpm.albumId = xa.itemId and mpm.connectionId = xa.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id and mpm.connectionId = active_cc.id
        order by `index`
        limit :limit
    """
    )
    suspend fun selectMaximumPlayAlbumList(
        limit: Int
    ): List<XyAlbum>

    /**
     * 获得播放历史的limit条数据
     */
    @Query(
        """
        select xa.itemId,xa.pic,xa.name,xa.artistIds,xa.artists,xa.genreIds,xa.connectionId,xa.year,
        xa.premiereDate,xa.ifPlaylist,xa.musicCount,xa.createTime from playhistoryalbum phm
        inner join xy_album xa on phm.albumId = xa.itemId and phm.connectionId = xa.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id and phm.connectionId = active_cc.id
        order by `index`
        limit :limit
    """
    )
    fun selectPlayHistoryAlbumListFlow(
        limit: Int
    ): Flow<List<XyAlbum>>

    @Query(
        """
        select xa.itemId,xa.pic,xa.name,xa.artistIds,xa.artists,xa.genreIds,xa.connectionId,xa.year,
        xa.premiereDate,xa.ifPlaylist,xa.musicCount,xa.createTime from playhistoryalbum phm
        inner join xy_album xa on phm.albumId = xa.itemId and phm.connectionId = xa.connectionId
        inner join (select id from xy_connection_config where ifActive = 1) active_cc on xa.connectionId = active_cc.id and phm.connectionId = active_cc.id
        order by `index`
        limit :limit
    """
    )
    suspend fun selectPlayHistoryAlbumList(
        limit: Int
    ): List<XyAlbum>


    @Query(
        """
        update favoritealbum set ifFavorite = :ifFavorite where albumId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1)
    """
    )
    suspend fun updateFavoriteByItemId(ifFavorite: Boolean, itemId: String)

    @Query("""
        select count(albumId) from favoritealbum where albumId = :itemId and connectionId = (select id from xy_connection_config where ifActive = 1) 
    """)
    suspend fun selectFavoriteCount(itemId: String): Int
}
