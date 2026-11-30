package cn.xybbz.di

import cn.xybbz.api.client.version.VersionApiClient
import cn.xybbz.config.setting.SettingsManager
import cn.xybbz.config.update.AppUpdateManager
import cn.xybbz.download.DownloaderManager
import cn.xybbz.download.database.DownloadDatabaseClient
import cn.xybbz.platform.ContextWrapper
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Singleton

/**
 * 应用更新模块，向关于页提供统一的更新管理器。
 */
@Module
@Configuration
class UpdateModule {

    @Singleton
    fun appUpdateManager(
        versionApiClient: VersionApiClient,
        settingsManager: SettingsManager,
        downloaderManager: DownloaderManager,
        downloadDb: DownloadDatabaseClient,
        contextWrapper: ContextWrapper,
    ): AppUpdateManager {
        return AppUpdateManager(
            versionApiClient = versionApiClient,
            settingsManager = settingsManager,
            downloaderManager = downloaderManager,
            downloadDb = downloadDb,
            contextWrapper = contextWrapper,
        )
    }
}
