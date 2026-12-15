package cn.xybbz.startup

import cn.xybbz.config.HomeDataRepository
import cn.xybbz.config.proxy.ProxyConfigServer
import cn.xybbz.config.setting.SettingsManager
import cn.xybbz.localdata.config.LegacyDownloadDataMigrator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch

/**
 * 应用启动阶段的轻量初始化器。
 * 这里只处理主题设置、首页缓存和代理配置，不再触发 DataSourceManager 或播放器重依赖。
 */
class StartupInitializer(
    private val homeDataRepository: HomeDataRepository,
    private val proxyConfigServer: ProxyConfigServer,
    private val settingsManager: SettingsManager,
    private val sessionCoordinator: SessionCoordinator,
    private val legacyDownloadDataMigrator: LegacyDownloadDataMigrator,
) {

    /**
     * 启动轻量初始化任务。
     *
     * @param coroutineScope 应用级协程作用域，任务会在 IO 调度器中执行。
     */
    fun start(coroutineScope: CoroutineScope) {

        coroutineScope.launch(Dispatchers.IO) {
            // 旧下载库必须在会话恢复和下载器 rehydrate 之前完成导入。
            legacyDownloadDataMigrator.migrateIfNeeded()
            settingsManager.initSet()

            // 首页缓存独立于会话登录，挂到应用级作用域并行初始化，避免随登录取消被连带取消。
            coroutineScope.launch(Dispatchers.IO) {
                homeDataRepository.initData()
            }
            // 代理配置是登录的硬前置，必须等待初始化完成后再恢复会话。
            proxyConfigServer.initConfig()
            // 当前已在 IO 协程中，直接挂起启动会话，不再额外 launch 一层。
            sessionCoordinator.start(coroutineScope)
        }
    }
}
