package cn.xybbz.localdata.dao.count

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import cn.xybbz.localdata.data.count.XyDataCount
import kotlinx.coroutines.flow.Flow

@Dao
interface XyDataCountDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(data: XyDataCount)

    @Update
    suspend fun update(data: XyDataCount)

    @Query("select * from xy_data_count where connectionId = :connectionId")
    suspend fun selectOne(connectionId: Long): XyDataCount?

    @Query("select * from xy_data_count where connectionId = (select id from xy_connection_config where ifActive = 1)")
    fun selectOneFlow(): Flow<XyDataCount?>

    @Query("select * from xy_data_count where connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun selectOne(): XyDataCount?

    @Query("select * from xy_data_count where connectionId = :connectionId")
    fun selectOneByConnectionId(connectionId: Long): Flow<XyDataCount?>

    @Query("delete from xy_data_count where connectionId = :connectionId")
    suspend fun removeByConnectionId(connectionId: Long)

    @Query("delete from xy_data_count")
    suspend fun removeAll()
}
