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

package cn.xybbz.localdata.dao.download

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cn.xybbz.localdata.data.download.XyDownload
import cn.xybbz.localdata.enums.DownloadStatus
import kotlinx.coroutines.flow.Flow

/**
 * 下载任务数据访问接口
 */
@Dao
interface XyDownloadDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg xyDownload: XyDownload): List<Long>

    /**
     * 仅在主键不存在时插入下载任务，供旧库数据迁移使用，避免覆盖主库中已有任务。
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(vararg xyDownload: XyDownload): List<Long>

    @Query("select * from xy_download where id = :id")
    suspend fun selectById(id: Long): XyDownload?

    @Query("update xy_download set status = :status where id = :id")
    suspend fun updateStatus(id: Long, status: DownloadStatus)

    @Query("update xy_download set progress = :progress, downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, updateTime = :updateTime where id = :id")
    suspend fun updateProgress(
        id: Long,
        progress: Float,
        downloadedBytes: Long,
        totalBytes: Long,
        updateTime: Long
    )

    @Query("SELECT status FROM xy_download WHERE id = :id")
    suspend fun getStatusById(id: Long): DownloadStatus?

    @Query("UPDATE xy_download SET status = :status, error = :error, updateTime = :updateTime WHERE id = :id")
    suspend fun updateOnError(
        id: Long,
        status: DownloadStatus,
        error: String?,
        updateTime: Long
    )

    @Query("update xy_download set status = :status, progress = 100, downloadedBytes = totalBytes, updateTime = :updateTime, filePath = :finalPath WHERE id = :id")
    suspend fun updateOnSuccess(
        id: Long,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        finalPath: String,
        updateTime: Long
    )

    @Query("UPDATE xy_download SET status = :status, updateTime = :updateTime WHERE id IN (:ids)")
    suspend fun updateStatuses(ids: List<Long>, status: DownloadStatus, updateTime: Long)


    @Query("DELETE FROM xy_download WHERE id IN (:id)")
    suspend fun deleteById(vararg id: Long)

    @Query("DELETE FROM xy_download")
    suspend fun removeAll()


    @Query("SELECT * FROM xy_download WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<XyDownload>

    /**
     * 按歌曲 ID 查询指定媒体库下的音乐下载任务，不限制任务状态。
     */
    @Query("SELECT * FROM xy_download WHERE uid IN (:musicIds) and typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)")
    suspend fun getMusicTasksByUids(
        musicIds: List<String>,
        notTypeData: String,
        mediaLibraryId: String?
    ): List<XyDownload>

    @Query("SELECT * FROM xy_download WHERE uid IN (:musicIds) and status = :status and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)")
    suspend fun getDataByUids(
        musicIds: List<String>,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        mediaLibraryId: String?
    ): List<XyDownload>

    @Query("SELECT * FROM xy_download where ((:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) or typeData = :typeData)")
    suspend fun getAllTasksSuspend(
        mediaLibraryId: String?,
        typeData: String? = null
    ): List<XyDownload>

    @Query("SELECT * FROM xy_download where typeData =:typeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC")
    fun getAllTasksFlow(typeData: String, mediaLibraryId: String?): Flow<List<XyDownload>>

    @Query("SELECT * FROM xy_download where typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC")
    fun getAllMusicTasksFlow(
        notTypeData: String? = null,
        mediaLibraryId: String?
    ): Flow<List<XyDownload>>

    @Query("SELECT * FROM xy_download where status = :status and typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC")
    fun getAllMusicTasksFlow(
        notTypeData: String,
        status: DownloadStatus,
        mediaLibraryId: String?
    ): Flow<List<XyDownload>>

    @Query("SELECT uid FROM xy_download where status = :status and typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC")
    fun getAllMusicTaskUidsFlow(
        notTypeData: String,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        mediaLibraryId: String?
    ): Flow<List<String>>

    @Query("SELECT count(id) FROM xy_download where status = :status and typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC")
    fun getAllMusicTasksCountFlow(
        notTypeData: String,
        status: DownloadStatus,
        mediaLibraryId: String?
    ): Flow<Int>

    @Query("SELECT count(id) FROM xy_download where status in (:status) and typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC")
    fun getAllMusicTasksDownloadCountFlow(
        notTypeData: String,
        status: List<DownloadStatus>,
        mediaLibraryId: String?
    ): Flow<Int>

    /**
     * 当前激活连接下已下载音乐 ID 流。
     * 下载表已并入主库，直接关联激活连接配置表，切换连接时 Room 会自动触发重查。
     */
    @Query(
        """
        SELECT d.uid FROM xy_download d
        INNER JOIN xy_connection_config cc ON d.mediaLibraryId = CAST(cc.id AS TEXT)
        WHERE cc.ifActive = 1
          AND d.status = :status
          AND d.typeData != :notTypeData
        ORDER BY d.createTime DESC
        """
    )
    fun getActiveConnectionMusicTaskUidsFlow(
        notTypeData: String,
        status: DownloadStatus = DownloadStatus.COMPLETED
    ): Flow<List<String>>

    /**
     * 当前激活连接下指定状态的音乐任务数量流。
     */
    @Query(
        """
        SELECT count(d.id) FROM xy_download d
        INNER JOIN xy_connection_config cc ON d.mediaLibraryId = CAST(cc.id AS TEXT)
        WHERE cc.ifActive = 1
          AND d.status = :status
          AND d.typeData != :notTypeData
        """
    )
    fun getActiveConnectionMusicTasksCountFlow(
        notTypeData: String,
        status: DownloadStatus
    ): Flow<Int>

    /**
     * 当前激活连接下指定状态集合（如下载中）的音乐任务数量流。
     */
    @Query(
        """
        SELECT count(d.id) FROM xy_download d
        INNER JOIN xy_connection_config cc ON d.mediaLibraryId = CAST(cc.id AS TEXT)
        WHERE cc.ifActive = 1
          AND d.status IN (:status)
          AND d.typeData != :notTypeData
        """
    )
    fun getActiveConnectionMusicTasksDownloadCountFlow(
        notTypeData: String,
        status: List<DownloadStatus>
    ): Flow<Int>

    @Query("SELECT * FROM xy_download where typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC")
    suspend fun getAllMusicTasks(
        notTypeData: String,
        mediaLibraryId: String?
    ): List<XyDownload>

    @Query("SELECT * FROM xy_download where uid = :uid and typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC limit 1")
    suspend fun getMusicTaskByUid(
        notTypeData: String,
        uid: String,
        mediaLibraryId: String?
    ): XyDownload?

    @Query("SELECT * FROM xy_download where uid = :uid and typeData != :notTypeData and status = :status and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC limit 1")
    suspend fun getMusicCompleteTaskByUid(
        uid: String,
        notTypeData: String,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        mediaLibraryId: String?
    ): XyDownload?

    @Query("select * from xy_download where typeData = :typeData and url = :url and status != :notStatus limit 1")
    suspend fun getByTypeAndUrl(
        typeData: String,
        url: String,
        notStatus: DownloadStatus = DownloadStatus.CANCEL
    ): XyDownload?


    @Query("SELECT * FROM xy_download where typeData = :typeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC limit 1")
    fun getOneFlow(typeData: String, mediaLibraryId: String?): Flow<XyDownload?>

    @Query("SELECT * FROM xy_download where typeData = :typeData and status != :notStatus ORDER BY createTime DESC limit 1")
    fun getOneApkFlow(
        typeData: String,
        notStatus: DownloadStatus = DownloadStatus.CANCEL
    ): Flow<XyDownload?>

    @Query("SELECT * FROM xy_download where typeData = :typeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId) ORDER BY createTime DESC limit 1")
    suspend fun getOne(typeData: String, mediaLibraryId: String?): XyDownload?

    /**
     * 按状态游标分页查询音乐任务。
     *
     * 游标为 (createTime, id)，与 ORDER BY createTime DESC, id DESC 对应，
     * 避免新增/删除导致 OFFSET 错位。
     */
    @Query(
        """
        SELECT * FROM xy_download
        WHERE status = :status
          AND typeData != :notTypeData
          AND (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)
          AND (
            :lastCreateTime IS NULL
            OR createTime < :lastCreateTime
            OR (createTime = :lastCreateTime AND id < :lastId)
          )
        ORDER BY createTime DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun selectMusicTasksByStatusAfter(
        notTypeData: String,
        status: DownloadStatus,
        mediaLibraryId: String?,
        lastCreateTime: Long?,
        lastId: Long?,
        limit: Int
    ): List<XyDownload>

    /** 全量音乐任务（不限状态）的游标分页查询。 */
    @Query(
        """
        SELECT * FROM xy_download
        WHERE typeData != :notTypeData
          AND (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)
          AND (
            :lastCreateTime IS NULL
            OR createTime < :lastCreateTime
            OR (createTime = :lastCreateTime AND id < :lastId)
          )
        ORDER BY createTime DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun selectMusicTasksAfter(
        notTypeData: String,
        mediaLibraryId: String?,
        lastCreateTime: Long?,
        lastId: Long?,
        limit: Int
    ): List<XyDownload>

    /** 指定状态集合（下载中列表）的游标分页查询。 */
    @Query(
        """
        SELECT * FROM xy_download
        WHERE status IN (:statuses)
          AND typeData != :notTypeData
          AND (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)
          AND (
            :lastCreateTime IS NULL
            OR createTime < :lastCreateTime
            OR (createTime = :lastCreateTime AND id < :lastId)
          )
        ORDER BY createTime DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun selectActiveMusicTasksAfter(
        notTypeData: String,
        statuses: List<DownloadStatus>,
        mediaLibraryId: String?,
        lastCreateTime: Long?,
        lastId: Long?,
        limit: Int
    ): List<XyDownload>

    /** 全部音乐任务数量轻量 Flow（用于全选与计数展示）。 */
    @Query(
        "SELECT count(id) FROM xy_download where typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)"
    )
    fun selectMusicTaskCountFlow(
        notTypeData: String,
        mediaLibraryId: String?
    ): Flow<Int>

    /** 按状态查询全部任务 id，只取 id，不加载完整对象、不解析 JSON。 */
    @Query(
        "SELECT id FROM xy_download where status = :status and typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)"
    )
    suspend fun selectMusicTaskIdsByStatus(
        notTypeData: String,
        status: DownloadStatus,
        mediaLibraryId: String?
    ): List<Long>

    /** 查询全部任务 id（不限状态）。 */
    @Query(
        "SELECT id FROM xy_download where typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)"
    )
    suspend fun selectMusicTaskIds(
        notTypeData: String,
        mediaLibraryId: String?
    ): List<Long>

    /** 按状态集合查询全部任务 id（下载中列表）。 */
    @Query(
        "SELECT id FROM xy_download where status IN (:statuses) and typeData != :notTypeData and (:mediaLibraryId IS NULL OR mediaLibraryId = :mediaLibraryId)"
    )
    suspend fun selectActiveMusicTaskIds(
        notTypeData: String,
        statuses: List<DownloadStatus>,
        mediaLibraryId: String?
    ): List<Long>
}
