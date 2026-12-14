package cn.xybbz.localdata.dao.genre

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import cn.xybbz.localdata.data.genre.XyGenre

@Dao
interface XyGenreDao {

    @Upsert
    suspend fun saveBatch(data: List<XyGenre>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(data: XyGenre)

    @Query("delete from xy_genre where connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun remove()

    @Query("select * from xy_genre where connectionId = (select id from xy_connection_config where ifActive = 1)")
    fun selectByDataSourceType(): PagingSource<Int, XyGenre>

    @Query("delete from xy_genre where connectionId = :connectionId")
    suspend fun removeByConnectionId(connectionId: Long)

    @Query("delete from xy_genre")
    suspend fun removeAll()

    @Query("select * from xy_genre")
    suspend fun selectAll():List<XyGenre>

    @Query("select * from xy_genre where itemId = :genreId and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun selectById(genreId: String): XyGenre?

    @Query("select count(itemId) from xy_genre where connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun selectCount():Int
}
