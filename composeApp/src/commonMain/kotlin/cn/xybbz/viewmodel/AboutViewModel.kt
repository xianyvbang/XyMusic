package cn.xybbz.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.xybbz.api.client.version.data.ReleasesData
import cn.xybbz.config.info.getPlatformInfo as getPlatformInfoOf
import cn.xybbz.config.update.AppUpdateManager
import cn.xybbz.localdata.data.download.XyDownload
import cn.xybbz.platform.ContextWrapper
import cn.xybbz.localdata.config.LocalDatabaseClient
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class AboutViewModel(
    private val db: LocalDatabaseClient,
    private val contextWrapper: ContextWrapper,
    private val appUpdateManager: AppUpdateManager,
) : ViewModel() {

    // 当前平台版本信息，关于页直接展示。
    var versionInfo by mutableStateOf("")
        private set

    // 当前应用版本号。
    val currentVersion: String
        get() = appUpdateManager.currentVersion

    // 最新版本号。
    val latestVersion: String
        get() = appUpdateManager.latestVersion

    // 是否已经是最新版本。
    val ifMaxVersion: Boolean
        get() = appUpdateManager.ifMaxVersion

    // 是否正在检查版本。
    val checking: Boolean
        get() = appUpdateManager.checking

    // 最新版本 Release 信息，用于展示更新日志。
    val releasesInfo: ReleasesData?
        get() = appUpdateManager.releasesInfo

    // 当前更新包下载任务，用于展示进度。
    val apkDownloadInfo: XyDownload?
        get() = appUpdateManager.apkDownloadInfo

    /**
     * 检查更新。
     *
     * @param onResult 检查结束后的回调，参数为是否存在新版本。
     */
    fun checkUpdate(onResult: (hasUpdate: Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val success = appUpdateManager.checkLatestVersion(true)
            onResult(success && !appUpdateManager.ifMaxVersion)
        }
    }

    /**
     * 下载并安装更新包。
     */
    fun downloadAndInstall() {
        appUpdateManager.downloadAndInstall()
    }

    /**
     * 取消更新包下载。
     */
    fun cancelDownload() {
        appUpdateManager.cancelDownload()
    }

    /**
     * 安装已经下载完成的更新包。
     */
    fun installDownloaded() {
        appUpdateManager.installDownloaded()
    }

    override fun onCleared() {
        super.onCleared()
    }

    /**
     * 刷新当前平台版本信息。
     */
    fun getPlatformInfo() {
        versionInfo = getPlatformInfoOf(contextWrapper).platformVersion
    }

}
