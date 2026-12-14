package cn.xybbz.localdata.dao.remote

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cn.xybbz.localdata.data.remote.RemoteCurrent

@Dao
interface RemoteCurrentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(remoteKey: RemoteCurrent)

    @Query("SELECT * FROM remote_current WHERE id = :query and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun remoteKeyById(query: String): RemoteCurrent?

    @Query("update remote_current set nextKey =:nextKey ,total = :total where id = :id and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun updateNextKey(id:String,nextKey:Int,total:Int): Int

    @Query("update remote_current set prevKey =:prevKey,total = :total where id = :id and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun updatePrevKey(id:String,prevKey:Int,total:Int)

    @Query("DELETE FROM remote_current WHERE id = :query and connectionId = (select id from xy_connection_config where ifActive = 1)")
    suspend fun deleteById(query: String)

    @Query("delete from remote_current where connectionId = :connectionId")
    suspend fun removeByConnectionId(connectionId:Long)

    @Query("delete from remote_current")
    suspend fun removeAll()

    @Query("update remote_current set refresh = 1  where connectionId = :connectionId")
    suspend fun updateByConnectionId(connectionId: Long)

    @Query("update remote_current set refresh = 1  where connectionId = :connectionId and id = :id")
    suspend fun updateByIdAndConnectionId(connectionId: Long,id: String)
}