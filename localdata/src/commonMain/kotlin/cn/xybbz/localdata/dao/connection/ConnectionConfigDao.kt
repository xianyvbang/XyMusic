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

package cn.xybbz.localdata.dao.connection

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import cn.xybbz.localdata.data.connection.ConnectionConfig
import cn.xybbz.localdata.enums.CredentialStoreType
import cn.xybbz.localdata.enums.DataSourceType
import kotlinx.coroutines.flow.Flow

@Dao
interface ConnectionConfigDao {

    /**
     * 新增连接配置，ifActive 由激活方法单独维护。
     */
    @Insert
    suspend fun save(data: ConnectionConfig): Long

    /**
     * 当前激活连接。
     * 加 limit 1 防御历史脏数据出现多行激活。
     */
    @Query("select * from xy_connection_config where ifActive = 1 limit 1")
    suspend fun selectActiveData(): ConnectionConfig?

    /**
     * 当前激活连接的变化流。
     */
    @Query("select * from xy_connection_config where ifActive = 1 limit 1")
    fun selectActiveFlow(): Flow<ConnectionConfig?>

    /**
     * 清除当前激活标记。
     * 调用方必须与 markActive 处于同一事务。
     */
    @Query("update xy_connection_config set ifActive = 0 where ifActive = 1")
    suspend fun clearActive()

    /**
     * 将指定连接标记为激活。
     * 调用方必须与 clearActive 处于同一事务。
     */
    @Query("update xy_connection_config set ifActive = 1 where id = :connectionId")
    suspend fun markActive(connectionId: Long)

    @Query("select * from xy_connection_config where ifActive = 1 limit 1")
    suspend fun selectConnectionConfig(): ConnectionConfig?

    @Query("select * from xy_connection_config order by createTime desc limit 1 ")
    suspend fun selectConnectionConfigOrderByCreateTime(): ConnectionConfig?

    @Query("select * from xy_connection_config where ifActive = 1 limit 1")
    fun selectConnectionConfigFlow(): Flow<ConnectionConfig?>

    @Query("select * from xy_connection_config")
    suspend fun selectAllData(): List<ConnectionConfig>

    @Query("delete from xy_connection_config")
    suspend fun removeAll()

    @Query(
        """
        select xcc.* from xy_connection_config xcc
    """
    )
    fun selectAllDataExtFlow(): Flow<List<ConnectionConfig>>

    @Query(
        """
        select xcc.* from xy_connection_config xcc
    """
    )
    fun selectAllDataFlow(): Flow<List<ConnectionConfig>>

    @Query("select * from xy_connection_config where id = :id")
    suspend fun selectById(id: Long): ConnectionConfig

    @Query("select * from xy_connection_config where id = :id")
    fun selectByIdFlow(id: Long): Flow<ConnectionConfig?>

    @Query("select count(id) from xy_connection_config")
    suspend fun selectCount(): Int

    @Query("update xy_connection_config set libraryIds = :libraryIds where id = :connectionId")
    suspend fun updateLibraryId(libraryIds: String?, connectionId: Long)

    @Query("update xy_connection_config set address = :address where id = :connectionId")
    suspend fun updateAddress(address: String, connectionId: Long)

    @Query("delete from xy_connection_config where id = :connectionId")
    suspend fun removeById(connectionId: Long)

    @Query("update xy_connection_config set name = :name where id = :connectionId")
    suspend fun updateName(name: String, connectionId: Long)

    /**
     * 列级更新连接配置。
     * 不包含 ifActive（当前连接状态）与 libraryIds（只经 updateLibraryId 变更），
     * 避免整行写把当前连接状态覆盖掉。
     */
    @Query(
        """
        update xy_connection_config set
            serverId = :serverId, serverName = :serverName, serverVersion = :serverVersion,
            deviceId = :deviceId, name = :name, address = :address, type = :type,
            userId = :userId, username = :username, currentPassword = :currentPassword,
            iv = :iv, credentialStoreType = :credentialStoreType, extendInfo = :extendInfo,
            lastLoginTime = :lastLoginTime, updateTime = :updateTime, createTime = :createTime,
            ifEnabledDownload = :ifEnabledDownload, ifEnabledDelete = :ifEnabledDelete
        where id = :id
        """
    )
    suspend fun updateConfigColumns(
        serverId: String,
        serverName: String,
        serverVersion: String,
        deviceId: String,
        name: String,
        address: String,
        type: DataSourceType,
        userId: String,
        username: String,
        currentPassword: String,
        iv: String,
        credentialStoreType: CredentialStoreType,
        extendInfo: String?,
        lastLoginTime: Long,
        updateTime: Long,
        createTime: Long,
        ifEnabledDownload: Boolean,
        ifEnabledDelete: Boolean,
        id: Long,
    )

    /**
     * 仅更新凭据存储类型，用于 iCloud 开关迁移。
     */
    @Query("update xy_connection_config set credentialStoreType = :type where id = :id")
    suspend fun updateCredentialStoreType(type: CredentialStoreType, id: Long)
}
