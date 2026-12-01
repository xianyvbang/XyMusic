package cn.xybbz.config.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cn.xybbz.api.client.version.VersionApiClient
import cn.xybbz.api.client.version.data.AssetItem
import cn.xybbz.api.client.version.data.ReleasesData
import cn.xybbz.common.constants.Constants
import cn.xybbz.common.enums.DownloadTypes
import cn.xybbz.common.utils.CoroutineScopeUtils
import cn.xybbz.common.utils.MessageUtils
import cn.xybbz.config.info.getPlatformInfo
import cn.xybbz.config.setting.SettingsManager
import cn.xybbz.download.DownloaderManager
import cn.xybbz.download.core.DownloadRequest
import cn.xybbz.download.database.DownloadDatabaseClient
import cn.xybbz.download.database.data.XyDownload
import cn.xybbz.download.enums.DownloadStatus
import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.utils.GitHubVersionVersionUtils
import cn.xybbz.platform.utils.Log
import kotlinx.coroutines.launch
import kotlin.time.Clock
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.download_failed
import xymusic.composeapp.generated.resources.get_latest_version
import xymusic.composeapp.generated.resources.get_latest_version_fail
import xymusic.composeapp.generated.resources.get_latest_version_success
import xymusic.composeapp.generated.resources.install_package_failed
import xymusic.composeapp.generated.resources.now_new_version
import xymusic.composeapp.generated.resources.update_package_missing

/**
 * 应用更新管理器。
 *
 * 统一负责版本检查、更新包选择、下载任务投递、下载状态跟踪与安装调起，
 * Android 与 JVM 共用同一套流程，平台差异由 [UpdatePlatform] 的 actual 提供。
 */
class AppUpdateManager(
    private val versionApiClient: VersionApiClient,
    private val settingsManager: SettingsManager,
    private val downloaderManager: DownloaderManager,
    private val downloadDb: DownloadDatabaseClient,
    private val contextWrapper: ContextWrapper,
) {

    // 更新模块内部协程作用域，随应用生命周期常驻。
    private val scope = CoroutineScopeUtils.getIo("app-update")

    // 当前版本号，来自平台信息。
    var currentVersion by mutableStateOf("")
        private set

    // 最新版本号，来自 GitHub Release 的 tag。
    var latestVersion by mutableStateOf("")
        private set

    // 当前是否已经是最新版本。
    var ifMaxVersion by mutableStateOf(true)
        private set

    // 是否正在请求版本信息，用于防止重复点击。
    var checking by mutableStateOf(false)
        private set

    // 最新版本的 Release 信息。
    var releasesInfo by mutableStateOf<ReleasesData?>(null)
        private set

    // 最近一次 APK/MSI 更新下载任务，供界面展示进度。
    var apkDownloadInfo by mutableStateOf<XyDownload?>(null)
        private set

    // 本次需要自动安装的下载地址，仅在用户主动发起更新时写入。
    private var pendingInstallUrl: String? = null

    // 已执行过安装的任务 id，避免数据库流重复回调导致反复调起安装器。
    private var installedTaskId: Long? = null

    init {
        // 初始化时先填充当前版本，保证关于页未点击检查前也能展示。
        currentVersion = getPlatformInfo(contextWrapper).platformVersion
        // 订阅最近一次更新任务，实时驱动进度展示与完成后自动安装。
        scope.launch {
            downloadDb.downloadDao.getOneApkFlow(DownloadTypes.APK.name).collect { task ->
                // 只保留与当前最新更新包地址一致的任务，避免历史安装包被误安装。
                val currentTask = task?.takeIf { it.url == selectUpdateAsset()?.browserDownloadUrl }
                apkDownloadInfo = currentTask
                if (currentTask != null) {
                    installWhenDownloadCompleted(currentTask)
                }
            }
        }
    }

    /**
     * 检查最新版本。
     *
     * @param showToast 是否通过全局提示反馈检查结果。
     * @return 是否成功获取到版本信息。
     */
    suspend fun checkLatestVersion(showToast: Boolean = true): Boolean {
        if (checking) {
            return false
        }
        checking = true
        if (showToast) {
            MessageUtils.sendPopTipSuccess(Res.string.get_latest_version)
        }
        return try {
            currentVersion = getPlatformInfo(contextWrapper).platformVersion
            val info = selectLatestRelease(versionApiClient.downloadApi().getReleasesInfoList())
            if (info == null) {
                if (showToast) {
                    MessageUtils.sendPopTipError(Res.string.get_latest_version_fail)
                }
                false
            } else {
                releasesInfo = info
                latestVersion = info.tagName
                // 持久化版本信息与下载地址，供后续复用，无需新增数据库字段。
                settingsManager.setLatestVersion(info.tagName)
                settingsManager.setLatestVersionTime(Clock.System.now().toEpochMilliseconds())
                selectUpdateAsset()?.let { asset ->
                    settingsManager.setLastApkUrl(asset.browserDownloadUrl)
                    // 检查完成后同步一次已有任务状态，保证再次进入关于页时仍能看到进度。
                    apkDownloadInfo = downloadDb.downloadDao.getByTypeAndUrl(
                        typeData = DownloadTypes.APK.name,
                        url = asset.browserDownloadUrl,
                    )
                }
                ifMaxVersion =
                    GitHubVersionVersionUtils.isLatestVersion(currentVersion, latestVersion)
                if (showToast) {
                    if (ifMaxVersion) {
                        MessageUtils.sendPopTipSuccess(Res.string.now_new_version)
                    } else {
                        MessageUtils.sendPopTipSuccess(Res.string.get_latest_version_success)
                    }
                }
                true
            }
        } catch (e: Exception) {
            Log.e(Constants.LOG_ERROR_PREFIX, "获取 GitHub 版本号失败", e)
            if (showToast) {
                MessageUtils.sendPopTipError(Res.string.get_latest_version_fail)
            }
            false
        } finally {
            checking = false
        }
    }

    /**
     * 下载并安装当前平台对应的更新包。
     *
     * 已有同地址任务时根据状态决定直接安装、继续下载或复用进行中的任务。
     */
    fun downloadAndInstall() {
        val asset = selectUpdateAsset()
        if (asset == null || asset.browserDownloadUrl.isBlank()) {
            MessageUtils.sendPopTipError(Res.string.update_package_missing)
            return
        }
        val downloadUrl = asset.browserDownloadUrl
        pendingInstallUrl = downloadUrl
        scope.launch {
            try {
                val existingTask = downloadDb.downloadDao.getByTypeAndUrl(
                    typeData = DownloadTypes.APK.name,
                    url = downloadUrl,
                )
                when {
                    // 首次下载：投递任务，完成后由状态订阅自动安装。
                    existingTask == null -> {
                        downloaderManager.enqueue(
                            DownloadRequest(
                                url = downloadUrl,
                                fileName = asset.name,
                                fileSize = asset.size,
                                uid = asset.id.toString(),
                                title = "XyMusic $latestVersion",
                                type = DownloadTypes.APK.name,
                            )
                        )
                    }

                    existingTask.status == DownloadStatus.DOWNLOADING ||
                            existingTask.status == DownloadStatus.QUEUED -> Unit

                    existingTask.status == DownloadStatus.COMPLETED -> installTask(existingTask)

                    // 已暂停、失败或取消的任务复用原记录继续下载。
                    else -> downloaderManager.resume(existingTask.id)
                }
            } catch (e: Exception) {
                Log.e(Constants.LOG_ERROR_PREFIX, "投递更新包下载任务失败", e)
                MessageUtils.sendPopTipError(Res.string.download_failed)
            }
        }
    }

    /**
     * 取消当前更新包下载。
     */
    fun cancelDownload() {
        val task = apkDownloadInfo ?: return
        if (task.status == DownloadStatus.DOWNLOADING ||
            task.status == DownloadStatus.QUEUED ||
            task.status == DownloadStatus.PAUSED
        ) {
            pendingInstallUrl = null
            downloaderManager.cancel(task.id)
        }
    }

    /**
     * 安装已经下载完成的更新包。
     */
    fun installDownloaded() {
        val task = apkDownloadInfo ?: return
        if (task.status == DownloadStatus.COMPLETED) {
            installTask(task)
        }
    }

    /**
     * 从 Release 列表中选择版本号最高的发布信息。
     *
     * 仓库可能把新版本标记为预发布，而 /releases/latest 会忽略预发布版本，
     * 因此这里自行按 tag 版本号比较，保证检查更新能拿到真正的最新版本。
     */
    private fun selectLatestRelease(releases: List<ReleasesData>): ReleasesData? {
        return releases
            .filter { it.tagName.isNotBlank() }
            .reduceOrNull { best, current ->
                // 当前最佳版本不低于已有最佳版本时保留，否则替换为更高版本。
                if (GitHubVersionVersionUtils.isLatestVersion(best.tagName, current.tagName)) best else current
            }
    }

    /**
     * 选择当前平台的更新包资产。
     *
     * @return 匹配扩展名的资产；平台不支持自更新或未找到时返回 null。
     */
    private fun selectUpdateAsset(): AssetItem? {
        val suffix = updatePackageSuffix ?: return null
        return releasesInfo?.assets?.lastOrNull { asset ->
            asset.name.endsWith(suffix, ignoreCase = true)
        }
    }

    /**
     * 下载完成后自动调起安装。
     *
     * 只有用户主动发起的同一地址任务才自动安装，避免历史任务触发意外安装。
     */
    private fun installWhenDownloadCompleted(task: XyDownload) {
        if (task.status != DownloadStatus.COMPLETED) {
            return
        }
        if (task.url != pendingInstallUrl || task.filePath.isBlank()) {
            return
        }
        if (installedTaskId == task.id) {
            return
        }
        installTask(task)
    }

    /**
     * 在 IO 线程调起平台安装流程。
     */
    private fun installTask(task: XyDownload) {
        installedTaskId = task.id
        scope.launch {
            val installed = installUpdatePackage(contextWrapper, task.filePath)
            if (!installed) {
                MessageUtils.sendPopTipError(Res.string.install_package_failed)
            }
        }
    }
}
