package cn.xybbz.localdata.dao.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cn.xybbz.localdata.data.library.XyLibrary
import kotlinx.coroutines.flow.Flow

@Dao
interface XyLibraryDao {

    @Insert(onConflict = OnConflictStrategy.Companion.REPLACE)
    suspend fun saveBatch(data: List<XyLibrary>)

    @Query("delete from xy_library where connectionId = :connectionId")
    suspend fun remove(connectionId:Long)

    @Query("select * from xy_library where connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun selectListByDataSourceType(): List<XyLibrary>

    @Query("select count(id) from xy_library where connectionId = :connectionId")
    suspend fun selectLibraryCount(connectionId:Long): Int

    @Query("select * from xy_library where connectionId = :connectionId")
    suspend fun selectListByConnectionId(connectionId: Long): List<XyLibrary>

    @Query("select * from xy_library where connectionId = (select id from xy_connection_config where ifActive = 1)")
    fun selectListByDataSourceTypeFlow(): Flow<List<XyLibrary>>

    @Query("delete from xy_library where connectionId = :connectionId")
    suspend fun removeByConnectionId(connectionId: Long)

    @Query("delete from xy_library")
    suspend fun removeAll()

}