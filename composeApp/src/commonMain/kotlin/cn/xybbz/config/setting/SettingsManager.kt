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

package cn.xybbz.config.setting

import cn.xybbz.api.TokenServer
import cn.xybbz.common.utils.CoroutineScopeUtils
import cn.xybbz.database.withTransaction
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.connection.ConnectionConfig
import cn.xybbz.localdata.data.setting.SettingsStore
import cn.xybbz.localdata.data.setting.XySettings
import cn.xybbz.localdata.enums.CacheUpperLimitEnum
import cn.xybbz.localdata.enums.DataSourceType
import cn.xybbz.localdata.enums.LanguageType
import cn.xybbz.localdata.enums.ThemeTypeEnum
import cn.xybbz.config.music.AudioFadeController
import cn.xybbz.config.network.NetWorkMonitor
import cn.xybbz.config.network.OnNetworkChangeListener
import cn.xybbz.platform.utils.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * 等待设置流追平首次读取的超时时间，避免极端情况下卡住启动门闩。
 */
private const val SETTINGS_READY_TIMEOUT_MS = 1_000L

class SettingsManager(
    private val settingsStore: SettingsStore,
    private val db: LocalDatabaseClient,
    private val audioFadeController: AudioFadeController,
    private val netWorkMonitor: NetWorkMonitor,
    private val languagePlatformManager: LanguagePlatformManager,
) {
    private val scope = CoroutineScopeUtils.getIo("settings-manager")

    /**
     * 用户偏好设置流，来自 DataStore。
     */
    val settings: StateFlow<XySettings> =
        settingsStore.settings.stateIn(scope, SharingStarted.Eagerly, XySettings())

    /**
     * 当前激活连接，null 表示尚未选择连接。
     * 由 xy_connection_config.ifActive 承载。
     */
    val activeConnection: StateFlow<ConnectionConfig?> =
        db.connectionConfigDao.selectActiveFlow()
            .stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * 当前连接 ID。
     */
    val connectionId: StateFlow<Long?> = activeConnection
        .map { it?.id }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * 当前数据源类型。
     */
    val dataSourceType: StateFlow<DataSourceType?> = activeConnection
        .map { it?.type }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * 设置就绪标记。
     * 首次读取并应用设置后置为 true，UI 以此作为启动门闩，
     * 避免首帧出现错误的主题或首屏路由。
     */
    private val _settingsReady = MutableStateFlow(false)
    val settingsReady: StateFlow<Boolean> = _settingsReady.asStateFlow()

    //i18n多语言
    val languageType = settings.map {
        it.languageType ?: languagePlatformManager.getSystemLanguageType()
    }.distinctUntilChanged()
        .stateIn(
            scope,
            SharingStarted.Eagerly,
            settings.value.languageType ?: languagePlatformManager.getSystemLanguageType()
        )

    //监听
    val onSettingsChangeListeners = mutableListOf<OnSettingsChangeListener>()

    //缓存设置
    val cacheUpperLimit = settings.map { it.cacheUpperLimit }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.value.cacheUpperLimit)

    //缓存文件所在位置
    val cacheFilePath = settings.map { it.cacheFilePath }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.value.cacheFilePath)

    //歌曲下载文件所在位置，空字符串表示使用平台默认目录
    val downloadFilePath = settings.map { it.downloadFilePath }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.value.downloadFilePath)

    //切换缓存目录后删除失败、等待重试的旧缓存目录
    val pendingCacheCleanupPaths = settings.map { it.pendingCacheCleanupPaths }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.value.pendingCacheCleanupPaths)

    /**
     * 是否允许 iOS 通过 iCloud Keychain 同步密码。
     */
    val ifSyncPasswordsByICloud = settings.map { it.ifSyncPasswordsByICloud }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.value.ifSyncPasswordsByICloud)

    /**
     * 关闭窗口时是否最小化到系统托盘。
     */
    val ifMinimizeToTray = settings.map { it.ifMinimizeToTray }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.value.ifMinimizeToTray)

    //是否为非计费网络
    var isUnmeteredWifi: Boolean = false

    //是否有连接配置
    val ifConnectionConfig = activeConnection.map {
        it != null
    }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, false)

    //连接前缀
    val baseUrl = activeConnection
        .map { it?.address }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)

    //是否显示SnackBar
    private val _ifShowSnackBar = MutableStateFlow(false)
    val ifShowSnackBar: StateFlow<Boolean> = _ifShowSnackBar.asStateFlow()

    /**
     * 主题类型
     */
    val themeType = settings.map { it.themeType }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.value.themeType)

    /**
     * 背景图片地址
     */
    val imageFilePath = settings.map { it.imageFilePath }.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.value.imageFilePath)

    //音频编码
    val audioBitRate = combine(
        settings,
        netWorkMonitor.isUnmeteredWifi
    ) { settings, isUnmeteredWifi ->
        if (!isUnmeteredWifi) settings.mobileNetworkAudioBitRate
        else settings.wifiNetworkAudioBitRate
    }.stateIn(scope, SharingStarted.Eagerly, settings.value.mobileNetworkAudioBitRate)

    //是否设置转码音质
    private val _transcodingFlow = MutableSharedFlow<TranscodingState>(0, extraBufferCapacity = 1)
    val transcodingFlow = _transcodingFlow.asSharedFlow()

    /**
     * 音乐缓存上限
     */
    private val _maxBytesFlow = MutableStateFlow(0L)

    // 音乐缓存上限的唯一响应式来源
    val maxBytesFlow = _maxBytesFlow.asStateFlow()

    //是否要进入页面
    val _ifEntryPage = MutableStateFlow(false)
    val ifEntryPage = _ifEntryPage.asStateFlow()


    /**
     * 更新当前缓存上限字节数。
     */
    fun updateMaxBytes(maxBytes: Long) {
        _maxBytesFlow.value = maxBytes
    }

    fun get(): XySettings {
        return settings.value
    }

    suspend fun getLatest(): XySettings {
        return settingsStore.read()
    }

    suspend fun initSet() {
        Log.i("Settings", "开始存储设置")
        try {
            val currentSettings = getLatest()
            // 等设置流追平本次读取结果，保证门闩打开时 UI 读到的是真实设置而不是默认值。
            withTimeoutOrNull(SETTINGS_READY_TIMEOUT_MS.milliseconds) {
                settings.first { it == currentSettings }
            }
            val activeConfig = db.connectionConfigDao.selectActiveData()
            val hasConnectionConfig = activeConfig != null
            updateIfConnectionConfig(hasConnectionConfig)
            if (activeConfig != null) {
                TokenServer.updateBaseUrl(activeConfig.address)
            }
            _ifEntryPage.value = hasConnectionConfig

            Log.i("api", "动态设置数据--读取配置")
            audioFadeController.updateFadeDurationMs(currentSettings.fadeDurationMs)
            netWorkMonitor.addListener(object : OnNetworkChangeListener {
                override fun onNetworkChange(isUnmeteredWifi: Boolean) {
                    this@SettingsManager.isUnmeteredWifi = isUnmeteredWifi
                    sengTranscodingEvent(TranscodingState.NetWorkChange)
                }
            })
            netWorkMonitor.start()
            this@SettingsManager.isUnmeteredWifi = netWorkMonitor.isUnmeteredWifi.value
        } finally {
            // 无论读取是否成功都打开门闩，避免 UI 永久停留在启动页。
            _settingsReady.value = true
        }
    }

    /**
     * 设置是否开启边下边播
     */
    suspend fun setIfEnableEdgeDownload(ifEnableEdgeDownload: Boolean) {
        updateSettings { it.copy(ifEnableEdgeDownload = ifEnableEdgeDownload) }
    }

    /**
     * 设置缓存上限
     */
    suspend fun setCacheUpperLimit(cacheUpperLimit: CacheUpperLimitEnum) {
        val oldCacheUpperLimit = settings.first().cacheUpperLimit
        updateSettings { it.copy(cacheUpperLimit = cacheUpperLimit) }
        for (listener in onSettingsChangeListeners.toList()) {
            listener.onCacheMaxBytesChanged(
                cacheUpperLimit,
                oldCacheUpperLimit
            )
        }
    }


    /**
     * 设置桌面歌词
     */
    suspend fun setIfDesktopLyrics(ifDesktopLyrics: Int) {
        updateSettings { it.copy(ifDesktopLyrics = ifDesktopLyrics) }
    }

    /**
     * 新增或更新播放速度
     */
    suspend fun saveOrUpdateDoubleSpeed(doubleSpeed: Float) {
        updateSettings { it.copy(doubleSpeed = doubleSpeed) }
    }

    /**
     * 切换当前连接。
     * 清空旧激活标记与置位新标记必须在同一事务内完成，保证至多一行激活。
     */
    suspend fun saveConnectionId(connectionId: Long?) = withContext(Dispatchers.IO) {
        db.withTransaction {
            db.connectionConfigDao.clearActive()
            if (connectionId != null) {
                db.connectionConfigDao.markActive(connectionId)
            }
        }
        updateIfConnectionConfig(connectionId != null)
    }


    /**
     * 设置是否开启所有专辑的播放历史记录
     */
    suspend fun setIfEnableAlbumHistory(ifEnableAlbumHistory: Boolean) {
        updateSettings { it.copy(ifEnableAlbumHistory = ifEnableAlbumHistory) }
    }

    /**
     * 设置是否开启所有专辑的播放历史记录
     */
    suspend fun setIfHandleAudioFocus(ifHandleAudioFocus: Boolean) {
        updateSettings { it.copy(ifHandleAudioFocus = ifHandleAudioFocus) }

        for (listener in onSettingsChangeListeners.toList()) {
            listener.onHandleAudioFocusChanged(
                ifHandleAudioFocus
            )
        }
    }

    /**
     * 设置是否开启所播放进度同步
     */
    suspend fun setIfEnableSyncPlayProgress(ifEnableSyncPlayProgress: Boolean) {
        updateSettings { it.copy(ifEnableSyncPlayProgress = ifEnableSyncPlayProgress) }
    }


    /**
     * 设置缓存大小监听方法
     */
    fun setOnListener(onSettingsChangeListener: OnSettingsChangeListener) {
        this.onSettingsChangeListeners.add(onSettingsChangeListener)
    }

    /**
     * 设置最新版本号
     */
    suspend fun setLatestVersion(version: String) {
        updateSettings { it.copy(latestVersion = version) }
    }

    /**
     * 更新语言设置
     */
    suspend fun setLanguageTypeData(languageType: LanguageType?) {
        val resolvedLanguageType = languageType ?: languagePlatformManager.getSystemLanguageType()
        updateSettings { it.copy(languageType = languageType) }
        updateLanguage(resolvedLanguageType)
    }


    /**
     * 全局更新语言设置
     */
    fun updateLanguage(languageType: LanguageType) {
        languagePlatformManager.applyLanguage(languageType)
    }

    /**
     * 更新最新版本的下载地址
     */
    suspend fun setLastApkUrl(apkUrl: String) {
        updateSettings { it.copy(lasestApkUrl = apkUrl) }
    }

    /**
     * 更新最新版本的获取时间
     */
    suspend fun setLatestVersionTime(latestVersionTime: Long) {
        updateSettings { it.copy(latestVersionTime = latestVersionTime) }
    }

    /**
     * 更新最大同时下载数量
     */
    suspend fun setMaxConcurrentDownloads(maxConcurrentDownloads: Int) {
        updateSettings { it.copy(maxConcurrentDownloads = maxConcurrentDownloads) }
    }

    /**
     * 更新渐入渐出持续时间
     */
    suspend fun setFadeDurationMs(fadeDurationMs: Long) {
        audioFadeController.updateFadeDurationMs(fadeDurationMs)
        updateSettings { it.copy(fadeDurationMs = fadeDurationMs) }
    }

    /**
     * 更新资源优先使用音乐服务接口（歌词/封面）
     */
    suspend fun setIfPriorityMusicApi(ifPriorityMusicApi: Boolean) {
        updateSettings { it.copy(ifPriorityMusicApi = ifPriorityMusicApi) }
        for (listener in onSettingsChangeListeners.toList()) {
            listener.onMusicResourceConfigChanged()
        }
    }

    /**
     * 更新自定义歌词单曲接口地址
     */
    suspend fun setCustomLrcSingleApi(customLrcSingleApi: String) {
        updateSettings { it.copy(customLrcSingleApi = customLrcSingleApi) }
    }

    /**
     * 更新自定义歌词接口鉴权
     */
    suspend fun setCustomLrcApiAuth(customLrcApiAuth: String) {
        updateSettings { it.copy(customLrcApiAuth = customLrcApiAuth) }
    }

    /**
     * 更新自定义封面接口地址
     */
    suspend fun setCustomCoverApi(customCoverApi: String) {
        updateSettings { it.copy(customCoverApi = customCoverApi) }
        for (listener in onSettingsChangeListeners.toList()) {
            listener.onMusicResourceConfigChanged()
        }
    }

    /**
     * 更新移动网络转码比特率
     */
    suspend fun setMobileNetworkAudioBitRate(mobileNetworkAudioBitRate: Int) {
        val next = updateSettings { it.copy(mobileNetworkAudioBitRate = mobileNetworkAudioBitRate) }
        if (!next.ifTranscoding)
            sengTranscodingEvent()
    }

    /**
     * 更新wifi网络转码比特率
     */
    suspend fun setWifiNetworkAudioBitRate(wifiNetworkAudioBitRate: Int) {
        val next = updateSettings { it.copy(wifiNetworkAudioBitRate = wifiNetworkAudioBitRate) }
        if (!next.ifTranscoding)
            sengTranscodingEvent()
    }

    /**
     * 更新任意网络是否转码
     */
    suspend fun setIfTranscoding(ifTranscoding: Boolean) {
        updateSettings { it.copy(ifTranscoding = ifTranscoding) }

        sengTranscodingEvent()
    }

    /**
     * 更新编码格式
     */
    suspend fun setTranscodeFormat(transcodeFormat: String) {
        val next = updateSettings { it.copy(transcodeFormat = transcodeFormat) }
        if (!next.ifTranscoding)
            sengTranscodingEvent()
    }


    /**
     * 更新主题颜色类型
     */
    suspend fun setThemeTypeData(themeType: ThemeTypeEnum) {
        updateSettings { it.copy(themeType = themeType) }
    }

    /**
     * 更新背景图片地址
     */
    suspend fun setImageFilePath(imageFilePath: String?) {
        updateSettings { it.copy(imageFilePath = imageFilePath) }
    }

    /**
     * 更新 JVM 播放器音量百分比
     */
    suspend fun setJvmVolume(jvmVolume: Int) {
        val value = jvmVolume.coerceIn(0, 100)
        updateSettings { it.copy(jvmVolume = value) }
    }

    //更新设置
    private suspend fun updateSettings(
        transform: (XySettings) -> XySettings
    ): XySettings = settingsStore.update(transform)

    /**
     * 更新缓存数据目录地址
     */
    fun updateCacheFilePath(path: String) {
        scope.launch {
            val currentSettings = getLatest()
            if (currentSettings.cacheFilePath == path) return@launch

            updateSettings { it.copy(cacheFilePath = path) }
        }
    }

    /**
     * 保存播放缓存目录。空字符串表示使用平台默认目录。
     */
    suspend fun setCacheFilePath(cacheFilePath: String) {
        updateSettings { it.copy(cacheFilePath = cacheFilePath) }
    }

    /**
     * 保存歌曲下载目录。空字符串表示使用平台默认目录。
     */
    suspend fun setDownloadFilePath(downloadFilePath: String) {
        updateSettings { it.copy(downloadFilePath = downloadFilePath) }
    }

    /**
     * 保存待清理的旧缓存目录列表。
     */
    suspend fun setPendingCacheCleanupPaths(paths: List<String>) {
        updateSettings { it.copy(pendingCacheCleanupPaths = paths.distinct()) }
    }

    /**
     * 追加一个待清理的旧缓存目录。
     */
    suspend fun addPendingCacheCleanupPath(path: String) {
        if (path.isBlank()) return
        updateSettings { settings ->
            if (path in settings.pendingCacheCleanupPaths) {
                settings
            } else {
                settings.copy(pendingCacheCleanupPaths = settings.pendingCacheCleanupPaths + path)
            }
        }
    }

    /**
     * 移除一个已经清理完成的旧缓存目录。
     */
    suspend fun removePendingCacheCleanupPath(path: String) {
        updateSettings { settings ->
            if (path !in settings.pendingCacheCleanupPaths) {
                settings
            } else {
                settings.copy(pendingCacheCleanupPaths = settings.pendingCacheCleanupPaths - path)
            }
        }
    }

    /**
     * 设置是否允许 iCloud Keychain 同步密码。
     */
    suspend fun setIfSyncPasswordsByICloud(ifSyncPasswordsByICloud: Boolean) {
        updateSettings { it.copy(ifSyncPasswordsByICloud = ifSyncPasswordsByICloud) }
    }

    /**
     * 设置是否开机自动启动。
     */
    suspend fun setIfAutoStart(ifAutoStart: Boolean) {
        updateSettings { it.copy(ifAutoStart = ifAutoStart) }
    }

    /**
     * 设置启动时是否恢复上次播放队列。
     */
    suspend fun setIfRestorePlayQueue(ifRestorePlayQueue: Boolean) {
        updateSettings { it.copy(ifRestorePlayQueue = ifRestorePlayQueue) }
    }

    /**
     * 设置关闭窗口时是否最小化到系统托盘。
     */
    suspend fun setIfMinimizeToTray(ifMinimizeToTray: Boolean) {
        updateSettings { it.copy(ifMinimizeToTray = ifMinimizeToTray) }
    }

    fun sengTranscodingEvent(transcodingState: TranscodingState = TranscodingState.Transcoding) {
        _transcodingFlow.tryEmit(transcodingState)
    }

    /**
     * 获得是否静态资源不转码 true:不转码,false 转码
     */
    fun getStatic(): Boolean {
        val settings = settings.value
        return settings.ifTranscoding || audioBitRate.value == 0
    }

    /**
     * 更新是否存在连接设置
     */
    fun updateIfConnectionConfig(ifConnectionConfig: Boolean) {
        _ifEntryPage.value = ifConnectionConfig
        updateIfShowSnackBar(ifConnectionConfig)
    }

    /**
     * 更新是否显示底部ShowSnackBar
     */
    fun updateIfShowSnackBar(ifShowSnackBar: Boolean) {
        this._ifShowSnackBar.value = ifShowSnackBar
    }

}
