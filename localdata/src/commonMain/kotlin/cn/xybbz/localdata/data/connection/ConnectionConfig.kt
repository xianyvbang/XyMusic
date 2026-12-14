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

package cn.xybbz.localdata.data.connection

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import cn.xybbz.database.converter.StringListTypeConverter
import cn.xybbz.localdata.enums.CredentialStoreType
import cn.xybbz.localdata.enums.DataSourceType
import kotlin.time.Clock

@Entity(tableName = "xy_connection_config")
data class ConnectionConfig(
    /**
     * 链接id
     */
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /**
     * 链接服务id
     */
    val serverId: String = "",
    /**
     * 服务端名称
     */
    val serverName: String = "",
    /**
     * 服务端版本
     */
    val serverVersion: String,

    /**
     * 连接设备标识
     */
    val deviceId: String = "",

    /**
     * 链接名称
     */
    val name: String,
    /**
     * 链接地址 http/https
     */
    val address: String,
    /**
     * 链接类型
     */
    val type: DataSourceType,
    /**
     * 用户id
     */
    val userId: String,
    /**
     * 用户名
     */
    val username: String = "",
    /**
     * 当前密码引用值，由平台安全存储返回。
     */
    val currentPassword: String = "",
    /**
     * 仅供特定平台实现保留的附加字段。
     */
    val iv: String = "",
    /**
     * 当前连接使用的凭据存储类型。
     */
    val credentialStoreType: CredentialStoreType = CredentialStoreType.NONE,

    /**
     * 媒体库Id
     */
    @field:TypeConverters(StringListTypeConverter::class)
    val libraryIds: List<String>? = null,

    /**
     * 扩展信息
     */
    val extendInfo: String? = null,
    /**
     * 最后登陆时间
     */
    val lastLoginTime: Long = Clock.System.now().toEpochMilliseconds(),
    /**
     * 更新数据时间
     */
    val updateTime: Long = Clock.System.now().toEpochMilliseconds(),
    /**
     * 第一次链接时间
     */
    val createTime: Long = Clock.System.now().toEpochMilliseconds(),

    /**
     * 是否开启下载功能
     */
    val ifEnabledDownload: Boolean,
    /**
     * 是否开启删除功能
     */
    val ifEnabledDelete: Boolean,
    /**
     * 是否为当前激活连接。
     * 全表至多一行为 true，仅通过 ConnectionConfigDao 的专用更新方法维护。
     */
    val ifActive: Boolean = false,
)
