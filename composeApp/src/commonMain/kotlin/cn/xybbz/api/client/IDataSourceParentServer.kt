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

package cn.xybbz.api.client

import androidx.paging.ExperimentalPagingApi
import androidx.paging.PagingData
import androidx.paging.RemoteMediator
import androidx.paging.map
import androidx.room.Transaction
import cn.xybbz.api.TokenServer
import cn.xybbz.api.client.data.ClientLoginInfoReq
import cn.xybbz.api.client.data.XyResponse
import cn.xybbz.api.enums.AudioCodecEnum
import cn.xybbz.api.exception.ConnectionException
import cn.xybbz.api.exception.ServiceException
import cn.xybbz.api.exception.UnauthorizedException
import cn.xybbz.api.state.ClientLoginInfoState
import cn.xybbz.assembler.MusicPlayAssembler
import cn.xybbz.common.constants.Constants
import cn.xybbz.common.constants.RemoteIdConstants
import cn.xybbz.common.enums.LoginStateType
import cn.xybbz.common.enums.LoginType
import cn.xybbz.common.enums.MusicTypeEnum
import cn.xybbz.common.enums.SortTypeEnum
import cn.xybbz.platform.constants.PlatformConstants
import cn.xybbz.platform.utils.CharUtils
import cn.xybbz.platform.utils.Log
import cn.xybbz.common.utils.MessageUtils
import cn.xybbz.config.security.ConnectionCredentialManager
import cn.xybbz.config.security.CredentialStoreException
import cn.xybbz.config.info.getPlatformInfo
import cn.xybbz.config.info.shouldShowLoginMessageTips
import cn.xybbz.config.ifSyncDataInfoCountAfterLogin
import cn.xybbz.config.scope.IoScoped
import cn.xybbz.config.setting.SettingsManager
import cn.xybbz.database.withTransaction
import cn.xybbz.download.DownloaderManager
import cn.xybbz.download.database.DownloadDatabaseClient
import cn.xybbz.entity.data.Sort
import cn.xybbz.entity.data.music.TranscodingAndMusicUrlData
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.album.FavoriteAlbum
import cn.xybbz.localdata.data.album.XyAlbum
import cn.xybbz.localdata.data.artist.FavoriteArtist
import cn.xybbz.localdata.data.artist.XyArtist
import cn.xybbz.localdata.data.artist.XyArtistExt
import cn.xybbz.localdata.data.connection.ConnectionConfig
import cn.xybbz.localdata.data.count.XyDataCount
import cn.xybbz.localdata.data.genre.XyGenre
import cn.xybbz.localdata.data.library.XyLibrary
import cn.xybbz.localdata.data.music.PlaylistMusic
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.localdata.data.music.XyPlayMusic
import cn.xybbz.localdata.data.remote.RemoteCurrent
import cn.xybbz.localdata.enums.CredentialStoreType
import cn.xybbz.localdata.enums.DataSourceType
import cn.xybbz.localdata.enums.MusicDataTypeEnum
import cn.xybbz.page.bigPager
import cn.xybbz.page.defaultPager
import cn.xybbz.page.defaultLocalPager
import cn.xybbz.page.parent.AlbumOrPlaylistMusicListRemoteMediator
import cn.xybbz.page.parent.AlbumRemoteMediator
import cn.xybbz.page.parent.ArtistAlbumListRemoteMediator
import cn.xybbz.page.parent.ArtistMusicListRemoteMediator
import cn.xybbz.page.parent.ArtistRemoteMediator
import cn.xybbz.page.parent.FavoriteMusicRemoteMediator
import cn.xybbz.page.parent.GenreAlbumListRemoteMediator
import cn.xybbz.page.parent.GenresRemoteMediator
import cn.xybbz.page.parent.MusicRemoteMediator
import cn.xybbz.platform.ContextWrapper
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import org.jetbrains.compose.resources.getString
import org.koin.core.component.get
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.logging_in
import xymusic.composeapp.generated.resources.server_version_cannot_be_obtained
import xymusic.composeapp.generated.resources.server_version_too_low
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid


/**
 * 组装未授权异常详情，供登录异常弹层展示。
 * 优先使用服务端返回的响应文本，再补上状态码与响应短语，两者重复时不重复展示。
 */
private fun UnauthorizedException.toLoginErrorDetail(): String {
    val body = message?.trim().orEmpty()
    val phrase = responsePhrase?.trim().orEmpty()
    val statusLine = buildString {
        if (statusCode > 0) append("状态码：$statusCode")
        if (phrase.isNotBlank() && phrase != body) {
            if (isNotEmpty()) append(' ')
            append(phrase)
        }
    }
    return listOf(body, statusLine).filter { it.isNotBlank() }.joinToString("\n")
}


abstract class IDataSourceParentServer(
    private val defaultParentApiClient: DefaultParentApiClient,
    /**
     * 是否为临时数据源对象，临时对象只用于连接探测和资源读取，不触发正式登录副作用。
     */
    private val isTemporaryObject: Boolean = false,
) : IDataSourceServer, IoScoped() {

    protected val db: LocalDatabaseClient = get()
    private val downloadDb: DownloadDatabaseClient = get()
    protected val settingsManager: SettingsManager = get()
    protected val contextWrapper: ContextWrapper = get()
    protected val downloaderManager: DownloaderManager = get()
    protected val credentialManager: ConnectionCredentialManager = get()

    /**
     * 当前连接上下文状态，统一承载连接配置和媒体库 ID 快照。
     */
    private val connectionState = DataSourceConnectionState()

    /**
     * 当前连接选中的媒体库 ID 列表，供具体数据源组装远程请求参数。
     */
    protected val libraryIds: List<String>?
        get() = connectionState.snapshot().libraryIds

    /**
     * 当前连接的实际服务端版本，用于按版本选择不同的接口参数。
     */
    protected fun getServerVersion(): String? =
        connectionState.snapshot().connectionConfig?.serverVersion?.takeIf { it.isNotBlank() }

    private val _mediaLibraryIdFlow = MutableStateFlow<String?>(PlatformConstants.INVALID_INDEX.toString())
    val mediaLibraryIdFlow: StateFlow<String?> = _mediaLibraryIdFlow.asStateFlow()

    /**
     * 登录状态
     */
    private val _loginSuccessEvent = MutableStateFlow(LoginStateType.UNKNOWN)
    val loginSuccessEvent = _loginSuccessEvent.asSharedFlow()


    /**
     * 统计数量刷新锁，避免登录同步和首页下拉同时请求统计接口。
     */
    private val dataInfoCountRefreshMutex = Mutex()

    /**
     * 歌单刷新锁，避免首页刷新和添加歌单弹窗同时请求歌单接口。
     */
    private val playlistRefreshMutex = Mutex()

    init {
        createScope()
    }

    @OptIn(ExperimentalAtomicApi::class)
    private val loginRetryGate = AtomicBoolean(false)

    fun ifTmpObject(): Boolean {
        return isTemporaryObject
    }

    fun getApiClient(): DefaultParentApiClient {
        return defaultParentApiClient
    }

    /**
     * 当前数据源服务是否已完成客户端初始化，可安全发起请求。
     * 未完成初始化（例如刚通过 switchDataSource 发布、尚未登录）时，HttpClient 仍处于 lateinit 未赋值状态。
     */
    fun isApiClientInitialized(): Boolean {
        return defaultParentApiClient.isHttpClientInitialized
    }

    /**
     * 预绑定本地连接上下文。
     * 启动/切换阶段会先创建数据源服务，再后台自动登录；这里仅让 getConnectionId 和媒体库选择先可读。
     * 不发送登录成功事件、不保存设置、不触发远程同步，避免把“服务可读”和“登录完成”混在一起。
     */
    fun bindLocalConnectionConfig(connectionConfig: ConnectionConfig) {
        connectionState.bindConnection(connectionConfig)
    }

    @OptIn(ExperimentalAtomicApi::class)
    fun resetLoginRetry() {
        loginRetryGate.store(false)
    }

    @OptIn(ExperimentalAtomicApi::class)
    fun tryMarkLoginRetry(): Boolean {
        return loginRetryGate.compareAndSet(expectedValue = false, newValue = true)
    }

    /**
     * 获得当前数据源类型
     */
    abstract fun getDataSourceType(): DataSourceType

    /**
     * 根据输入地址获取服务器信息
     * @param [clientLoginInfoReq] 输入信息
     */
    override suspend fun addClientAndLogin(
        clientLoginInfoReq: ClientLoginInfoReq,
        connectionConfig: ConnectionConfig?
    ): Flow<ClientLoginInfoState> {
        val popTipHint = if (shouldShowLoginMessageTips()) {
            MessageUtils.sendPopTipHint(Res.string.logging_in)
        } else {
            null
        }
        resetLoginRetry()
        return flow {
            Log.i(
                "connection",
                "开始登录连接 connectionId=${connectionConfig?.id ?: 0L}, type=${getDataSourceType().name}"
            )
            emit(ClientLoginInfoState.Connected(clientLoginInfoReq.address))
            var deviceId = getDeviceId()
            connectionConfig?.let {
                deviceId = it.deviceId
            }

            //保存客户端数据
            initApiClient(
                clientLoginInfoReq.address,
                deviceId,
                username = clientLoginInfoReq.username,
                password = clientLoginInfoReq.password
            )

            //获得服务端信息
            val responseData =
                defaultParentApiClient.login(clientLoginInfoReq)
            Log.i(
                "connection",
                "登录响应 connectionId=${connectionConfig?.id ?: 0L}, type=${getDataSourceType().name}, success=true"
            )

            //开始校验版本
            val version = responseData.version
            if (!version.isNullOrBlank()) {
                val versionAtLeast = isVersionAtLeast(version)
                if (!versionAtLeast) {
                    throw ServiceException(
                        getString(
                            Res.string.server_version_too_low,
                            version,
                            getDataSourceType().version
                        )
                    )
                }
            } else {
                throw ServiceException(getString(Res.string.server_version_cannot_be_obtained))
            }
            val userId =
                responseData.userId

            val baseConfig = connectionConfig?.copy(
                serverId = responseData.serverId ?: "",
                name = responseData.serverName ?: getDataSourceType().title,
                serverName = responseData.serverName ?: "",
                address = clientLoginInfoReq.address,
                type = getDataSourceType(),
                userId = userId.toString(),
                username = clientLoginInfoReq.username,
                currentPassword = connectionConfig.currentPassword,
                iv = "",
                credentialStoreType = CredentialStoreType.NONE,
                serverVersion = version,
                updateTime = Clock.System.now().toEpochMilliseconds(),
                lastLoginTime = Clock.System.now().toEpochMilliseconds(),
                deviceId = deviceId,
                ifEnabledDownload = responseData.ifEnabledDownload,
                ifEnabledDelete = responseData.ifEnabledDelete
            ) ?: ConnectionConfig(
                serverId = responseData.serverId ?: "",
                serverName = responseData.serverName ?: "",
                name = responseData.serverName ?: getDataSourceType().title,
                address = clientLoginInfoReq.address,
                type = getDataSourceType(),
                userId = userId.toString(),
                username = clientLoginInfoReq.username,
                currentPassword = "",
                iv = "",
                credentialStoreType = CredentialStoreType.NONE,
                serverVersion = version,
                deviceId = deviceId,
                ifEnabledDownload = responseData.ifEnabledDownload,
                ifEnabledDelete = responseData.ifEnabledDelete
            )
            val tmpConfig = credentialManager.savePassword(baseConfig, clientLoginInfoReq.password)
            popTipHint?.dismiss()
            emitAll(loginAfter(tmpConfig))
        }.flowOn(Dispatchers.IO).catch {
            Log.e(Constants.LOG_ERROR_PREFIX, "登录流程异常", it)
            popTipHint?.dismiss()
            sendLoginCompleted(LoginStateType.FAILURE)
            when (it) {
                is SocketTimeoutException -> {
                    emit(ClientLoginInfoState.ServiceTimeOutState)
                }

                // Ktor 的请求总超时异常（HttpTimeout 插件抛出），与 SocketTimeoutException 不是同一类型，
                // 不单独映射会落到通用 ErrorState，把原始异常文本暴露给用户
                is HttpRequestTimeoutException -> {
                    emit(ClientLoginInfoState.ServiceTimeOutState)
                }

                is ConnectionException -> {
                    emit(ClientLoginInfoState.ConnectError)
                }

                is UnauthorizedException -> {
                    emit(ClientLoginInfoState.UnauthorizedErrorState(it.toLoginErrorDetail()))
                }

                is CredentialStoreException -> {
                    emit(ClientLoginInfoState.CredentialStoreUnavailableState(it.message.orEmpty()))
                }

                // 业务异常需要保留服务端提示，不能按网络异常处理
                is ServiceException -> {
                    emit(ClientLoginInfoState.ErrorState(it))
                }

                // 连接被重置、DNS 解析失败、TLS 握手中断等传输层异常统一归为连接错误
                is IOException -> {
                    emit(ClientLoginInfoState.ConnectError)
                }

                else -> {
                    emit(ClientLoginInfoState.ErrorState(it))
                }
            }
        }
    }

    /**
     * 登录后的数据
     */
    private fun loginAfter(
        connectionConfig: ConnectionConfig
    ): Flow<ClientLoginInfoState> {
        return flow {
            val connectionId = db.withTransaction {
                val connectionId = if (connectionConfig.id != 0L) {
                    updateConnectionConfigColumns(connectionConfig)
                    connectionConfig.id
                } else {
                    db.connectionConfigDao.save(connectionConfig)
                }

                connectionId
            }
            val savedConnectionConfig = connectionConfig.copy(id = connectionId)
            if (ifTmpObject()) {
                connectionState.updateConnection(savedConnectionConfig)
            } else {
                connection(savedConnectionConfig)
                if (shouldShowLoginMessageTips()) {
                    MessageUtils.sendDismiss()
                }
            }

            emit(ClientLoginInfoState.UserLoginSuccess)
            // 登录成功后立刻返回结果，剩余初始化任务放到后台执行，避免阻塞当前登录流程
            if (!ifTmpObject()) {
                launchPostLoginTasks(connectionId)
            }
        }

    }

    /**
     * 获得设备id
     */
    @OptIn(ExperimentalUuidApi::class)
    open fun getDeviceId(): String {
        return Uuid.random().toString()
    }

    //todo 需要拆分方法
    /**
     * 创建连接客户端
     * @param [address] 地址
     */
    open suspend fun initApiClient(
        address: String,
        deviceId: String,
        username: String,
        password: String
    ) {
        createApiClient(deviceId, username, password)
        defaultParentApiClient.createHttpClient(address, ifTmpObject())
    }

    abstract suspend fun createApiClient(
        deviceId: String,
        username: String,
        password: String
    )

    /**
     * 自动登录
     */
    override suspend fun autoLogin(
        loginType: LoginType,
        connectionConfig: ConnectionConfig?
    ): Flow<ClientLoginInfoState> {


        //获得启用的连接信息
        val connectionConfig =
            connectionConfig ?: connectionState.snapshot().connectionConfig
            ?: db.connectionConfigDao.selectConnectionConfig() ?: return flowOf(
                ClientLoginInfoState.SelectServer
            )

//        connectionState.updateConnection(connectionConfig)
        settingsManager.saveConnectionId(connectionId = connectionConfig.id)

        val address = connectionConfig.address

        val platformInfo = getPlatformInfo(contextWrapper)
        //判断是否能连接
        return flow {

            if (connectionConfig.currentPassword.isBlank() || connectionConfig.credentialStoreType == CredentialStoreType.NONE) {
                emit(ClientLoginInfoState.NeedReloginState)
                return@flow
            }
            val password = credentialManager.loadPassword(connectionConfig)
            if (password.isNullOrBlank()) {
                emit(ClientLoginInfoState.NeedReloginState)
                return@flow
            }
            val clientLoginInfoReq = ClientLoginInfoReq(
                username = connectionConfig.username,
                password = password,
                address = address,
                appName = platformInfo.appName,
                clientVersion = getDataSourceType().version,
                serverVersion = connectionConfig.serverVersion,
                serverName = connectionConfig.serverName,
                serverId = connectionConfig.serverId,
            )
            emitAll(
                addClientAndLogin(
                    clientLoginInfoReq = clientLoginInfoReq,
                    connectionConfig = connectionConfig
                )
            )

        }.flowOn(Dispatchers.IO).catch {
            Log.e(Constants.LOG_ERROR_PREFIX, "自动登录异常", it)
            when (it) {
                is SocketTimeoutException -> {
                    emit(ClientLoginInfoState.ServiceTimeOutState)
                }

                // 自动登录同样需要把请求总超时归为超时状态，避免展示原始异常文本
                is HttpRequestTimeoutException -> {
                    emit(ClientLoginInfoState.ServiceTimeOutState)
                }

                is UnauthorizedException -> {
                    emit(ClientLoginInfoState.UnauthorizedErrorState(it.toLoginErrorDetail()))
                }

                is CredentialStoreException -> {
                    emit(ClientLoginInfoState.CredentialStoreUnavailableState(it.message.orEmpty()))
                }

                // 业务异常需要保留服务端提示，不能按网络异常处理
                is ServiceException -> {
                    emit(ClientLoginInfoState.ErrorState(it))
                }

                // 连接被重置、DNS 解析失败、TLS 握手中断等传输层异常统一归为连接错误
                is IOException -> {
                    emit(ClientLoginInfoState.ConnectError)
                }

                else -> {
                    emit(ClientLoginInfoState.ErrorState(it))
                }
            }
        }
    }


    /**
     * 获得连接id
     */
    override fun getConnectionId(): Long {
        return connectionState.snapshot().connectionConfig?.id ?: 0
    }

    /**
     * 获得连接地址
     */
    override fun getConnectionAddress(): String {
        return connectionState.snapshot().connectionConfig?.address ?: ""
    }

    /**
     * 更新连接设置
     */
    override suspend fun updateConnectionConfig(connectionConfig: ConnectionConfig) {
        updateConnectionConfigColumns(connectionConfig)
        if (connectionConfig.id == getConnectionId()) {
            bindLocalConnectionConfig(connectionConfig)
        }
    }

    /**
     * 列级落库连接配置。
     * 不包含 ifActive，避免整行写覆盖当前连接激活状态。
     */
    private suspend fun updateConnectionConfigColumns(connectionConfig: ConnectionConfig) {
        db.connectionConfigDao.updateConfigColumns(
            serverId = connectionConfig.serverId,
            serverName = connectionConfig.serverName,
            serverVersion = connectionConfig.serverVersion,
            deviceId = connectionConfig.deviceId,
            name = connectionConfig.name,
            address = connectionConfig.address,
            type = connectionConfig.type,
            userId = connectionConfig.userId,
            username = connectionConfig.username,
            currentPassword = connectionConfig.currentPassword,
            iv = connectionConfig.iv,
            credentialStoreType = connectionConfig.credentialStoreType,
            extendInfo = connectionConfig.extendInfo,
            lastLoginTime = connectionConfig.lastLoginTime,
            updateTime = connectionConfig.updateTime,
            createTime = connectionConfig.createTime,
            ifEnabledDownload = connectionConfig.ifEnabledDownload,
            ifEnabledDelete = connectionConfig.ifEnabledDelete,
            id = connectionConfig.id,
        )
    }

    /**
     * 更新媒体库设置
     */
    override suspend fun updateLibraryId(libraryIds: List<String>?, connectionId: Long) {
        if (connectionId == getConnectionId()) {
            setUpLibraryId(libraryIds)
        } else {
            db.connectionConfigDao.updateLibraryId(
                libraryIds = libraryIds?.joinToString(PlatformConstants.ARTIST_DELIMITER),
                connectionId = connectionId
            )
        }
    }

    /**
     * 同步读取本地媒体库数据
     * 登录流程中只做本地读取，保证依赖媒体库数据的页面可以立即使用本地缓存
     */
    protected suspend fun selectMediaLibrary(connectionId: Long) {
        try {
            db.libraryDao.selectListByConnectionId(connectionId)
        } catch (e: Exception) {
            Log.e(Constants.LOG_ERROR_PREFIX, "读取本地媒体库列表失败", e)
        }
    }

    /**
     * 从远程刷新媒体库列表
     * 该方法放到后台执行，避免登录时因远程请求阻塞主流程
     */
    protected suspend fun refreshMediaLibraryFromRemote(connectionId: Long) {
        try {
            val libraries = selectMediaLibraryList(connectionId)
            db.withTransaction {
                db.libraryDao.remove(connectionId)
                if (!libraries.isNullOrEmpty()) {
                    db.libraryDao.saveBatch(libraries)
                }
            }
        } catch (e: Exception) {
            Log.e(Constants.LOG_ERROR_PREFIX, "从远程刷新媒体库列表失败", e)
        }
    }

    /**
     * 获得所有收藏数据
     */
    override suspend fun initFavoriteData(connectionId: Long) {

    }

    /**
     * 检验链接版本是否大于等于支持最小版本
     * @param [currentVersion] 当前服务端版本
     * @param [targetVersion] 目标版本，默认取当前数据源支持的最低版本
     */
    fun isVersionAtLeast(
        currentVersion: String,
        targetVersion: String = getDataSourceType().version
    ): Boolean {

        val version = currentVersion
            .lowercase()                 // 转小写，避免 "V1.2.3" 这种
            .replace(Regex("[^0-9.]"), ".") // 把非数字和点替换成点
            .replace(Regex("\\.+"), ".")    // 合并多余的点
            .trim('.')

        val curParts = version.split(".").map { it.toIntOrNull() ?: 0 }
        val tarParts = targetVersion.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLength = maxOf(curParts.size, tarParts.size)

        for (i in 0 until maxLength) {
            val c = curParts.getOrElse(i) { 0 }
            val t = tarParts.getOrElse(i) { 0 }
            if (c > t) {
                return true
            } else if (c < t) {
                return false
            }
        }
        return true // 全部相等
    }


    /**
     * 获得专辑列表数据
     */
    @OptIn(ExperimentalPagingApi::class)
    override fun selectAlbumFlowList(
        sort: Sort
    ): Flow<PagingData<XyAlbum>> {
        return defaultPager(
            pageSize = Constants.UI_LIST_PAGE,
            remoteMediator = AlbumRemoteMediator(
                dataSource = getDataSourceType(),
                db = db,
                datasourceServer = this,
                connectionId = getConnectionId(),
                sort = sort
            )
        ) {
            db.albumDao.selectHomeAlbumListPage()
        }.flow
    }

    /**
     * 获得音乐列表数据
     */
    @OptIn(ExperimentalPagingApi::class)
    override fun selectMusicFlowList(
        sort: Sort
    ): Flow<PagingData<XyMusic>> {
        return defaultPager(
            remoteMediator = MusicRemoteMediator(
                db = db,
                datasourceServer = this,
                connectionId = getConnectionId(),
                sort = sort
            )
        ) {
            db.musicDao.selectHomeMusicListPage(getConnectionId())
        }.flow.map { pagingData ->
            pagingData.map { it.toPagingMusic() }
        }
    }

    /**
     * 获得艺术家
     */
    @OptIn(ExperimentalPagingApi::class)
    override fun selectArtistFlowList(): Flow<PagingData<XyArtistExt>> {
        return bigPager(
            remoteMediator = ArtistRemoteMediator(
                db = db,
                datasourceServer = this,
                dataSource = getDataSourceType(),
                connectionId = getConnectionId()
            )
        ) {
            db.artistDao.selectListPagingSource()
        }.flow
    }

    /**
     * 获得最近播放音乐列表
     */
    override suspend fun getPlayRecordMusicList(pageSize: Int): List<XyMusic> {
        return db.musicDao.selectPlayHistoryMusicList(pageSize)
    }

    /**
     * 获得专辑信息
     * @param [albumId] 专辑id
     * @return 专辑+艺术家信息
     */
    override suspend fun selectAlbumInfoById(
        albumId: String,
        dataType: MusicDataTypeEnum
    ): XyAlbum? {
        val xyAlbum = selectAlbumInfoByRemotely(albumId, dataType)

        /*if (xyAlbum == null) {
            xyAlbum = selectAlbumInfoByRemotely(albumId, dataType)
        } else {
            val ifFavorite = db.albumDao.selectFavoriteById(albumId) == true
            xyAlbum = xyAlbum.copy(ifFavorite = ifFavorite)
        }*/
        return xyAlbum
    }

    /**
     * 从本地缓存获得专辑信息
     */
    override suspend fun selectLocalAlbumInfoById(albumId: String): XyAlbum? {
        var albumInfo = db.albumDao.selectById(albumId)
        if (albumInfo != null) {
            albumInfo = albumInfo.copy(
                ifFavorite = db.albumDao.selectFavoriteById(albumId) ?: false
            )
        }
        return albumInfo
    }

    /**
     * 从远程获得专辑信息
     */
    override suspend fun selectServerAlbumInfoById(
        albumId: String,
        dataType: MusicDataTypeEnum
    ): XyAlbum? {
        return selectAlbumInfoByRemotely(albumId, dataType)
    }

    /**
     * 获得专辑或歌单内音乐列表
     * @param [itemId] 专辑id
     * @param [dataType] 数据类型
     * @return [Flow<PagingData<XyMusic>>]
     */
    @OptIn(ExperimentalPagingApi::class)
    override fun selectMusicListByParentId(
        itemId: String,
        dataType: MusicDataTypeEnum,
        sort: Sort
    ): Flow<PagingData<XyMusic>> {
        return defaultPager(
            remoteMediator = AlbumOrPlaylistMusicListRemoteMediator(
                itemId = itemId,
                datasourceServer = this,
                db = db,
                dataType = dataType,
                connectionId = getConnectionId(),
                sort = sort
            )
        ) {
            if (dataType == MusicDataTypeEnum.ALBUM)
                db.musicDao.selectAlbumMusicListPage(albumId = itemId)
            else
                db.musicDao.selectPlaylistMusicListPage(playlistId = itemId)
        }.flow
    }

    /**
     * 根据艺术家获得专辑列表
     */
    @OptIn(ExperimentalPagingApi::class)
    override fun selectAlbumListByArtistId(
        artistId: String,
        artistName: String
    ): Flow<PagingData<XyAlbum>> {
        return defaultPager(
            remoteMediator = getAlbumListRemoteMediator(artistId = artistId, artistName = artistName)
        ) {
            db.albumDao.selectArtistAlbumListPage(
                artistId
            )
        }.flow
    }

    /**
     * 根据艺术家获得音乐列表
     */
    @OptIn(ExperimentalPagingApi::class)
    override fun selectMusicListByArtistId(
        artistId: String,
        artistName: String
    ): Flow<PagingData<XyMusic>> {
        return defaultPager(
            remoteMediator = ArtistMusicListRemoteMediator(
                artistId = artistId,
                artistName = artistName,
                datasourceServer = this,
                db = db,
                connectionId = getConnectionId()
            )
        ) {
            db.musicDao.selectArtistMusicListPage(
                artistId = artistId
            )
        }.flow
    }

    /**
     * 获得歌曲列表
     */
    override suspend fun getMusicList(
        pageSize: Int,
        pageNum: Int
    ): List<XyPlayMusic>? {
        return MusicPlayAssembler.attachFilePath(
            playMusicList = db.musicDao.selectMusicExtendList(pageSize, pageNum * pageSize),
            downloadDb = downloadDb,
            mediaLibraryId = getConnectionId().toString()
        )
    }

    /**
     * getMusicListByAlbumId
     */
    override suspend fun getMusicListByAlbumId(
        albumId: String,
        pageSize: Int,
        pageNum: Int
    ): List<XyPlayMusic>? {
        return MusicPlayAssembler.attachFilePath(
            playMusicList = db.musicDao.selectMusicExtendListByAlbumId(albumId, pageSize, pageNum * pageSize),
            downloadDb = downloadDb,
            mediaLibraryId = getConnectionId().toString()
        )
    }

    /**
     * 根据艺术家获得歌曲列表
     */
    override suspend fun getMusicListByArtistId(
        artistId: String,
        pageSize: Int,
        pageNum: Int
    ): List<XyPlayMusic>? {
        return MusicPlayAssembler.attachFilePath(
            playMusicList = db.musicDao.selectMusicExtendListByArtistId(
                artistId,
                pageSize,
                pageNum * pageSize
            ),
            downloadDb = downloadDb,
            mediaLibraryId = getConnectionId().toString()
        )
    }

    /**
     * 获得收藏歌曲列表
     */
    override suspend fun getMusicListByFavorite(
        pageSize: Int,
        pageNum: Int
    ): List<XyPlayMusic>? {
        return MusicPlayAssembler.attachFilePath(
            playMusicList = db.musicDao.selectMusicExtendListByFavorite(pageSize, pageNum * pageSize),
            downloadDb = downloadDb,
            mediaLibraryId = getConnectionId().toString()
        )
    }

    /**
     * 获取远程服务器的专辑和歌单音乐列表
     * @param [startIndex] 开始索引
     * @param [pageSize] 页面大小
     * @param [isFavorite] 是否收藏
     * @param [sortType] 排序类型
     * @param [years] 年列表
     * @param [parentId] 上级id
     * @param [dataType] 数据类型
     * @return [AllResponse<XyMusic>]
     */
    abstract override suspend fun getRemoteServerMusicListByAlbumOrPlaylist(
        startIndex: Int,
        pageSize: Int,
        isFavorite: Boolean?,
        sortType: SortTypeEnum?,
        years: List<Int>?,
        parentId: String,
        dataType: MusicDataTypeEnum
    ): XyResponse<XyMusic>

    /**
     * 获得随机音乐
     */
    override suspend fun getRandomMusicExtendList(
        pageSize: Int,
        pageNum: Int
    ): List<XyPlayMusic>? {
        return transitionPlayMusic(
            getRandomMusicList(pageSize, pageNum)
        )
    }

    /**
     * 增加歌单
     * @param [name] 名称
     * @return [String?] 歌单id
     */
    override suspend fun addPlaylist(name: String): Boolean {
        return try {
            val playlistId = createPlaylist(name)
            if (!playlistId.isNullOrBlank()) {

                val album = XyAlbum(
                    itemId = playlistId,
                    name = name,
                    connectionId = getConnectionId(),
                    ifPlaylist = true,
                    musicCount = 0
                )
                db.albumDao.save(
                    album
                )
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.w(Constants.LOG_ERROR_PREFIX, "保存专辑到本地失败", e)
            false
        }

    }

    /**
     * 保存自建歌单中的音乐
     * @param [playlistId] 歌单id
     * @param [musicIds] 音乐id集合
     */
    override suspend fun saveMusicPlaylist(
        playlistId: String,
        musicIds: List<String>
    ): Boolean {
        var playlistIndex = db.musicDao.selectPlaylistIndex() ?: -1
        val playlists = musicIds.map { musicId ->
            playlistIndex += 1
            PlaylistMusic(
                playlistId = playlistId,
                musicId = musicId,
                index = playlistIndex,
                connectionId = getConnectionId()
            )
        }
        db.musicDao.savePlaylistMusic(playlists)
        //更新歌单的封面信息
        db.albumDao.updatePic(playlistId)
        return true
    }

    /**
     * 删除自建歌单中的音乐
     * @param [playlistId] 歌单id
     * @param [musicIds] 音乐id集合
     */
    override suspend fun removeMusicPlaylist(
        playlistId: String,
        musicIds: List<String>
    ): Boolean {
        db.musicDao.removeByPlaylistMusicByMusicId(
            playlistId = playlistId,
            musicIds = musicIds
        )
        //获得歌单中的第一个音乐,并写入歌单封面
        val musicInfo = db.musicDao.selectPlaylistMusicOneById(playlistId)
        if (musicInfo != null && !musicInfo.pic.isNullOrBlank()) {
            musicInfo.pic?.let {
                db.albumDao.updatePicAndCount(playlistId, it)
            }
        }
        return true
    }


    /**
     * 批量写入艺术家
     * @param [items] 艺术家信息
     */
    @Transaction
    open suspend fun saveBatchArtist(items: List<XyArtist>) {
        if (items.isNotEmpty()) {
            db.artistDao.saveArtistBatch(
                items,
                getConnectionId()
            )
        }
    }

    /**
     * 确保艺术家记录存在，避免写艺术家音乐/专辑关联表时外键校验失败。
     * 已存在时不做任何更新，防止覆盖远程拉取到的完整艺术家信息。
     * @param [artistId] 艺术家id
     * @param [artistName] 艺术家名称，未知时使用id兜底
     */
    open suspend fun ensureArtistExists(artistId: String, artistName: String?) {
        if (artistId.isBlank()) return
        val name = artistName?.takeIf { it.isNotBlank() } ?: artistId
        // 首字母分组规则与远程转换保持一致，避免艺术家列表出现空分组
        val firstChar = name.first()
        val selectChat = if (CharUtils.isEnglishLetter(firstChar)) firstChar.toString() else "#"
        db.artistDao.saveIfAbsent(
            XyArtist(
                artistId = artistId,
                name = name,
                connectionId = getConnectionId(),
                selectChat = selectChat
            )
        )
    }

    /**
     * 存储专辑和音乐中的艺术家
     */
    suspend fun saveBatchAlbum(
        baseItemList: List<XyAlbum>,
        dataType: MusicDataTypeEnum,
        ifPlaylist: Boolean = false,
        artistId: String? = null,
        genreId: String? = null
    ): List<XyAlbum> {
        val albumList = baseItemList.map { it.copy(ifPlaylist = ifPlaylist) }
        if (albumList.isNotEmpty()) {
            try {
                // 歌单列表刷新时先清理服务端已删除的歌单，再写入最新数据；
                // 只能按 id 差集删除，整体删除会通过外键级联清空仍存在歌单的歌曲关联
                if (dataType == MusicDataTypeEnum.PLAYLIST) {
                    db.albumDao.removePlaylistsNotIn(albumList.map { it.itemId })
                }
                db.albumDao.saveBatch(
                    data = albumList,
                    dataType = dataType,
                    connectionId = getConnectionId(),
                    artistId = artistId,
                    genreId = genreId
                )
            } catch (e: Exception) {
                Log.w(Constants.LOG_ERROR_PREFIX, "批量写入专辑失败", e)
            }

        }
        return albumList
    }

    /**
     * 批量写入音乐
     * @param [items] 艺术家信息
     */
    @Transaction
    open suspend fun saveBatchMusic(
        items: List<XyMusic>,
        dataType: MusicDataTypeEnum,
        artistId: String? = null,
        playlistId: String? = null
    ) {
        if (items.isNotEmpty()) {
            // 首页缓存需要单独保存下载地址；网络转换缺失时按歌曲 id 现补，避免缓存后无法下载
            val saveItems = if (dataType == MusicDataTypeEnum.HOME) {
                items.map { music ->
                    if (music.downloadUrl.isBlank()) {
                        music.copy(downloadUrl = createDownloadUrl(music.itemId))
                    } else {
                        music
                    }
                }
            } else {
                items
            }
            db.musicDao.saveBatch(
                data = saveItems,
                dataType = dataType,
                connectionId = getConnectionId(),
                artistId = artistId,
                playlistId = playlistId
            )
        }
    }

    /**
     * 批量写入流派
     * @param [items] 艺术家信息
     */
    @Transaction
    open suspend fun saveBatchGenre(
        items: List<XyGenre>
    ) {
        if (items.isNotEmpty()) {
            db.genreDao.saveBatch(
                data = items
            )
        }
    }

    /**
     * 根据id集合获得艺术家信息集合
     * @param [artistIds] 艺术家id
     * @return [List<ArtistItem>?] 艺术家信息
     */
    override suspend fun selectArtistInfoByIds(artistIds: List<String>): List<XyArtist> {
        return try {
            val tmpXyArtists = mutableListOf<XyArtist>()
            val artistItems = db.artistDao.selectByIds(artistIds)
            if (artistItems.isEmpty()) {
                val items = selectArtistsByIds(artistIds)
                tmpXyArtists.addAll(items)
            } else if (artistItems.size < artistIds.size) {
                tmpXyArtists.addAll(artistItems)
                val newArtistIds = artistItems.map { it.artistId }
                val noRepeated = newArtistIds.subtract(artistIds.toSet())
                if (noRepeated.isNotEmpty()) {
                    val items = selectArtistsByIds(noRepeated.map { it })
                    tmpXyArtists.addAll(items)
                }
            } else {
                tmpXyArtists.addAll(artistItems)
            }
            return tmpXyArtists
        } catch (e: Exception) {
            Log.e(Constants.LOG_ERROR_PREFIX, "根据id集合获得艺术家信息集合失败", e)
            emptyList()
        }

    }

    /**
     * 获得专辑,艺术家,音频,歌单数量
     */
    suspend fun updateOrSaveDataInfoCount(
        music: Int?,
        album: Int?,
        artist: Int?,
        playlist: Int?,
        genres: Int?,
        favorite: Int?,
        connectionId: Long
    ) {
        val dataCount = db.dataCountDao.selectOne(connectionId)
        if (dataCount != null) {
            db.dataCountDao.update(
                XyDataCount(
                    connectionId = connectionId,
                    musicCount = music ?: dataCount.musicCount,
                    albumCount = album ?: dataCount.albumCount,
                    artistCount = artist ?: dataCount.artistCount,
                    playlistCount = playlist ?: dataCount.playlistCount,
                    genreCount = genres ?: dataCount.genreCount,
                    favoriteCount = favorite ?: dataCount.favoriteCount
                )
            )
        } else {
            db.dataCountDao.save(
                XyDataCount(
                    connectionId = connectionId,
                    musicCount = music,
                    albumCount = album,
                    artistCount = artist,
                    playlistCount = playlist,
                    genreCount = genres,
                    favoriteCount = favorite
                )
            )
        }
    }

    /**
     * 按需刷新专辑,艺术家,音频,歌单数量。
     * 登录后台同步和首页下拉刷新共用该入口，避免同一连接短时间重复请求统计接口。
     */
    override suspend fun refreshDataInfoCountIfNeeded(
        connectionId: Long,
        force: Boolean
    ): XyDataCount? {
        return dataInfoCountRefreshMutex.withLock {
            val remoteId = RemoteIdConstants.DATA_INFO_COUNT + connectionId
            val lastRefreshTime = db.remoteCurrentDao
                .remoteKeyById(remoteId)
                ?.createTime ?: 0L
            val now = Clock.System.now().toEpochMilliseconds()
            val refreshInterval = if (force) {
                Constants.PAGE_TIME_FAILURE.minutes
            } else {
                Constants.HOME_PAGE_TIME_FAILURE.minutes
            }

            if (now - lastRefreshTime < refreshInterval.inWholeMilliseconds) {
                return@withLock db.dataCountDao.selectOne(connectionId)
            }

            getDataInfoCount(connectionId)
            db.remoteCurrentDao.insertOrReplace(
                RemoteCurrent(
                    id = remoteId,
                    connectionId = connectionId,
                    refresh = false,
                    createTime = now
                )
            )
            db.dataCountDao.selectOne(connectionId)
        }
    }

    /**
     * 按需刷新服务端歌单列表。
     * 首页刷新和添加歌单弹窗共用该入口，避免短时间重复请求歌单接口。
     *
     * @param [force] 为 true 时视为用户手动刷新，跳过冷却直接请求服务端
     */
    override suspend fun refreshPlaylistsIfNeeded(force: Boolean): List<XyAlbum>? {
        return playlistRefreshMutex.withLock {
            val connectionId = getConnectionId()
            val remoteId = RemoteIdConstants.PLAYLISTS + connectionId
            val lastRefreshTime = db.remoteCurrentDao
                .remoteKeyById(remoteId)
                ?.createTime ?: 0L
            val now = Clock.System.now().toEpochMilliseconds()

            // 手动刷新立即请求；自动刷新仍按首页节流间隔拦截，避免短时间重复请求
            if (!force && now - lastRefreshTime < Constants.HOME_PAGE_TIME_FAILURE.minutes.inWholeMilliseconds) {
                return@withLock db.albumDao.selectPlaylist()
            }

            getPlaylists()
            db.remoteCurrentDao.insertOrReplace(
                RemoteCurrent(
                    id = remoteId,
                    connectionId = connectionId,
                    refresh = false,
                    createTime = now
                )
            )
            db.albumDao.selectPlaylist()
        }
    }


    /**
     * 创建歌单
     */
    abstract suspend fun createPlaylist(name: String): String?

    /**
     * 获得艺术家列表
     */
    abstract suspend fun getArtistList(
        startIndex: Int,
        pageSize: Int,
        isFavorite: Boolean? = null,
        search: String? = null,
    ): XyResponse<XyArtist>

    /**
     * 从远程获得专辑信息
     */
    abstract suspend fun selectAlbumInfoByRemotely(
        albumId: String,
        dataType: MusicDataTypeEnum
    ): XyAlbum?

    /**
     * 根据id获得艺术家信息
     */
    override suspend fun selectArtistInfoById(artistId: String): XyArtist? {
        var artistInfo: XyArtist? = db.artistDao.selectById(artistId)
        if (artistInfo != null) {
            artistInfo =
                artistInfo.copy(ifFavorite = db.artistDao.selectFavoriteById(artistId) ?: false)
        }
        return artistInfo
    }

    /**
     * 获得流派列表
     */
    @OptIn(ExperimentalPagingApi::class)
    override suspend fun selectGenresPage(): Flow<PagingData<XyGenre>> {
        return defaultPager(
            remoteMediator = GenresRemoteMediator(
                datasourceServer = this,
                db = db,
                connectionId = getConnectionId()
            )
        ) {
            db.genreDao.selectByDataSourceType()
        }.flow
    }

    /**
     * 获得流派内音乐列表/或者专辑
     * @param [genreId] 流派id
     */
    @OptIn(ExperimentalPagingApi::class)
    override fun selectAlbumListByGenreId(genreId: String): Flow<PagingData<XyAlbum>> {
        return defaultPager(
            remoteMediator = GenreAlbumListRemoteMediator(
                genreId = genreId,
                datasourceServer = this,
                db = db,
                connectionId = getConnectionId()
            )
        ) {
            db.albumDao.selectGenreAlbumListPage(genreId)
        }.flow
    }

    /**
     * 获得收藏歌曲列表
     */
    @OptIn(ExperimentalPagingApi::class)
    override fun selectFavoriteMusicFlowList(): Flow<PagingData<XyMusic>> {
        return defaultPager(
            pageSize = Constants.UI_LIST_PAGE,
            initialLoadSize = Constants.UI_INIT_LIST_PAGE,
            prefetchDistance = 5,
            remoteMediator = FavoriteMusicRemoteMediator(
                datasourceServer = this,
                db = db,
                connectionId = getConnectionId()
            )
        ) {
            db.musicDao.selectFavoriteMusicListPage()
        }.flow
    }

    /**
     * 获得播放连接
     */
    override suspend fun getMusicPlayUrl(
        musicId: String,
        plexPlayKey: String?
    ): TranscodingAndMusicUrlData {
        val audioBitRate = settingsManager.audioBitRate.first()

        val static: Boolean =
            settingsManager.getStatic()

        val musicUrl = getChildMusicUrl(
            if (static) musicId else plexPlayKey ?: musicId,
            static,
            AudioCodecEnum.getAudioCodec(settingsManager.settings.first().transcodeFormat),
            audioBitRate,
            settingsManager.settings.first().playSessionId
        )

        return TranscodingAndMusicUrlData(
            audioBitRate = audioBitRate,
            static = static,
            musicUrl = musicUrl,
            ifHls = !static && getDataSourceType().ifHls
        )
    }

    /**
     * 获得播放链接
     */
    abstract fun getChildMusicUrl(
        musicId: String,
        static: Boolean,
        audioCodec: AudioCodecEnum?,
        audioBitRate: Int?,
        session: String?
    ): String

    /**
     * 删除数据
     * @param [musicId] 需要删除数据的id
     * @return true->删除成功,false->删除失败
     */
    abstract suspend fun removeById(musicId: String): Boolean

    /**
     * 批量删除数据
     * 按 ID 删除
     * @param [musicIds] 需要删除数据的
     * @return [Boolean?]
     */
    abstract suspend fun removeByIds(musicIds: List<String>): Boolean

    //各个服务获得媒体库方法
    abstract suspend fun selectMediaLibraryList(connectionId: Long): List<XyLibrary>?


    /**
     * 根据艺术家id获得艺术家列表
     */
    abstract suspend fun selectArtistsByIds(artistIds: List<String>): List<XyArtist>


    /**
     * 根据艺术家获得音乐列表
     */
    abstract suspend fun selectMusicListByArtistServer(
        artistId: String,
        artistName: String,
        pageSize: Int,
        startIndex: Int
    ): XyResponse<XyMusic>

    /**
     * 获取远程服务器专辑列表
     * @param [startIndex] 开始索引
     * @param [pageSize] 页面大小
     * @param [sortType] 排序类型
     * @param [isFavorite] 是否收藏
     * @param [years] 年列表
     * @return [AllResponse<XyAlbum>]
     */
    abstract suspend fun getRemoteServerAlbumList(
        startIndex: Int,
        pageSize: Int,
        sortType: SortTypeEnum? = null,
        isFavorite: Boolean? = null,
        years: List<Int>? = null,
        artistId: String? = null,
        genreId: String? = null,
    ): XyResponse<XyAlbum>


    /**
     * 获得专辑列表的RemoteMediator
     */
    @OptIn(ExperimentalPagingApi::class)
    open fun getAlbumListRemoteMediator(
        artistId: String,
        artistName: String
    ): RemoteMediator<Int, XyAlbum>? {
        return ArtistAlbumListRemoteMediator(
            artistId = artistId,
            artistName = artistName,
            datasourceServer = this,
            db = db,
            connectionId = getConnectionId()
        )
    }

    /**
     * 获取远程服务器收藏音乐列表
     * @param [startIndex] 启动索引
     * @param [pageSize] 页面大小
     * @param [isFavorite] 是最喜欢
     * @return [AllResponse<XyMusic>]
     */
    abstract suspend fun getRemoteServerFavoriteMusicList(
        startIndex: Int,
        pageSize: Int,
        isFavorite: Boolean
    ): XyResponse<XyMusic>

    /**
     * 获取远程服务器流派列表
     * @param [startIndex] 启动索引
     * @param [pageSize] 页面大小
     * @return [AllResponse<XyGenre>]
     */
    abstract suspend fun getRemoteServerGenreList(
        startIndex: Int,
        pageSize: Int
    ): XyResponse<XyGenre>


    /**
     * 获取远程服务器音乐列表
     * @param [startIndex] 启动索引
     * @param [pageSize] 页面大小
     * @param [isFavorite] 是最喜欢
     * @param [sortType] 排序类型
     * @param [years] 年
     * @return [AllResponse<XyMusic>]
     */
    abstract suspend fun getRemoteServerMusicList(
        startIndex: Int,
        pageSize: Int,
        isFavorite: Boolean?,
        sortType: SortTypeEnum?,
        years: List<Int>?
    ): XyResponse<XyMusic>

    suspend fun transitionPlayMusic(musicList: List<XyMusic>?): List<XyPlayMusic>? {
        return MusicPlayAssembler.toPlayMusicList(
            musicList = musicList,
            downloadDb = downloadDb,
            mediaLibraryId = getConnectionId().toString()
        )
    }

    fun transitionMusic(musicList: List<XyMusic>?): List<XyMusic>? {
        return musicList
    }

    /**
     * 创建下载链接
     */
    abstract fun createDownloadUrl(musicId: String): String


    /**
     * 获得是否可以下载
     */
    fun getCanDownload(): Boolean {
        return connectionState.snapshot().connectionConfig?.ifEnabledDownload ?: false
    }

    /**
     * 获取是否可以删除
     */
    fun getCanDelete(): Boolean {
        return connectionState.snapshot().connectionConfig?.ifEnabledDelete ?: false
    }

    /**
     * 设置收藏音乐信息
     */
    @Transaction
    suspend fun setFavoriteData(
        type: MusicTypeEnum,
        itemId: String,
        ifFavorite: Boolean
    ): Boolean {
        val favorite = if (ifFavorite) {
            unmarkFavoriteItem(itemId = itemId, type)
        } else {
            markFavoriteItem(itemId = itemId, type)
        }

        if (favorite != ifFavorite) {
            when (type) {
                MusicTypeEnum.MUSIC -> {
                    db.musicDao.updateFavoriteByItemId(
                        favorite,
                        itemId,
                        getConnectionId()
                    )
                }

                MusicTypeEnum.ALBUM -> {
                    val favoriteCount = db.albumDao.selectFavoriteCount(itemId)
                    if (favoriteCount <= 0) {
                        db.albumDao.saveFavoriteAlbum(
                            FavoriteAlbum(
                                albumId = itemId,
                                connectionId = getConnectionId(),
                                ifFavorite = favorite
                            )
                        )
                    } else {
                        db.albumDao.updateFavoriteByItemId(favorite, itemId)
                    }
                }

                MusicTypeEnum.ARTIST -> {
                    val favoriteCount = db.artistDao.selectFavoriteCount(itemId)
                    if (favoriteCount <= 0) {
                        db.artistDao.saveFavoriteArtist(
                            FavoriteArtist(
                                artistId = itemId,
                                connectionId = getConnectionId(),
                                ifFavorite = favorite
                            )
                        )
                    } else {
                        db.artistDao.updateFavoriteByItemId(favorite, itemId)
                    }
                }
            }
        }

        return favorite
    }

    /**
     * 获得用户id
     */
    protected fun getUserId(): String {
        return connectionState.snapshot().connectionConfig?.userId ?: ""
    }

    /**
     * 写入连接信息
     */
    suspend fun connection(connectionConfig: ConnectionConfig) {
        connectionState.updateConnection(connectionConfig)
        // 登录阶段同步读取本地媒体库缓存，保证依赖媒体库数据的页面能立即加载
        selectMediaLibrary(connectionId = connectionConfig.id)
        updateLibraryIds(connectionState.snapshot().libraryIds, true)
        settingsManager.saveConnectionId(connectionId = connectionConfig.id)
        sendLoginCompleted(LoginStateType.SUCCESS)
    }

    /**
     * 登录完成后后台执行的初始化任务
     * 这里统一处理媒体库、收藏和统计信息的异步预加载
     */
    private fun launchPostLoginTasks(connectionId: Long) {
        scope.launch {
            // 登录成功后后台刷新远程媒体库，避免阻塞当前登录流程
            runCatching {
                refreshMediaLibraryFromRemote(connectionId = connectionId)
            }.onFailure {
                Log.e(Constants.LOG_ERROR_PREFIX, "refresh media library after login failed", it)
            }

            // 根据当前连接的同步状态决定是否继续执行后续数据同步
            val shouldSync = runCatching {
                shouldSync(connectionId)
            }.getOrElse {
                Log.e(Constants.LOG_ERROR_PREFIX, "check post login sync state failed", it)
                false
            }

            // 只有需要同步时才继续拉取收藏、统计等附加数据
            if (shouldSync) {
                initOtherData(connectionId)
            }
        }
    }

    /**
     * 初始化登录后的其他数据
     */
    suspend fun initOtherData(connectionId: Long) {
        try {
            downloaderManager.initData(connectionId.toString())

            // 网络请求不能放在数据库事务内
            initFavoriteData(connectionId)

            if (ifSyncDataInfoCountAfterLogin) {
                try {
                    refreshDataInfoCountIfNeeded(connectionId)
                } catch (e: Exception) {
                    Log.e(
                        Constants.LOG_ERROR_PREFIX,
                        "failed to fetch media/album/artist/favorite/genre counts",
                        e
                    )
                }
            }

            try {
                getApiClient().ping()
            } catch (e: Exception) {
                tryMarkLoginRetry()
                throw e
            }

            val remoteId =
                RemoteIdConstants.MEDIA_LIBRARY_AND_FAVORITE + connectionId

            // 事务只负责短时间的本地原子写入
            db.withTransaction {
                db.remoteCurrentDao.deleteById(remoteId)
                db.remoteCurrentDao.insertOrReplace(
                    RemoteCurrent(
                        id = remoteId,
                        nextKey = 0,
                        total = 0,
                        connectionId = connectionId,
                        refresh = false
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(
                Constants.LOG_ERROR_PREFIX,
                "sync media/favorite/count failed",
                e
            )
        }
    }

    /**
     * 判断当前连接是否需要执行登录后的附加同步
     */
    suspend fun shouldSync(connectionId: Long = getConnectionId()): Boolean {
        val state = db.remoteCurrentDao.remoteKeyById(
            RemoteIdConstants.MEDIA_LIBRARY_AND_FAVORITE + connectionId
        )
        return (state == null) ||
                ((Clock.System.now()
                    .toEpochMilliseconds() - state.createTime) > 10.minutes.inWholeMilliseconds)
    }

    fun unConnection() {
        connectionState.clear()
    }


    /**
     * 设置媒体库id
     */
    protected open suspend fun setUpLibraryId(
        libraryIds: List<String>?,
        ifLoginSet: Boolean = false
    ) {
        updateLibraryIds(libraryIds, ifLoginSet)
        updateLocalLibraryId(libraryIds)
    }

    /**
     * 更新本地媒体库数据
     */
    protected suspend fun updateLocalLibraryId(libraryIds: List<String>?) {
        connectionState.updateLibraryIds(libraryIds)
        db.connectionConfigDao.updateLibraryId(
            libraryIds = libraryIds?.joinToString(PlatformConstants.ARTIST_DELIMITER),
            connectionId = getConnectionId()
        )
    }

    @OptIn(ExperimentalUuidApi::class)
    suspend fun updateLibraryIds(libraryIds: List<String>?, ifLoginSet: Boolean = false) {
        connectionState.updateLibraryIds(libraryIds)
        if (!ifLoginSet) {
            updateDataSourceRemoteKey()
            _mediaLibraryIdFlow.update {
                libraryIds?.sorted()?.joinToString(PlatformConstants.ARTIST_DELIMITER)
            }
        }

    }

    /**
     * 发送登录动作完成通知(不管失败或成功)
     */
    private fun sendLoginCompleted(loginState: LoginStateType) {
        _loginSuccessEvent.tryEmit(loginState)
    }

    suspend fun updateDataSourceRemoteKey(remoteCurrentId: String? = null) {
        if (!remoteCurrentId.isNullOrBlank()) {
            db.remoteCurrentDao.updateByIdAndConnectionId(
                getConnectionId(),
                remoteCurrentId + getConnectionId()
            )
        } else {
            db.remoteCurrentDao.updateByConnectionId(getConnectionId())
        }
    }


    override fun close() {
        defaultParentApiClient.release()
        TokenServer.clearAllData()
        unConnection()
        sendLoginCompleted(LoginStateType.UNKNOWN)
    }

}
