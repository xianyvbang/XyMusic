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

package cn.xybbz.di

import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.config.setting.SettingsManager
import cn.xybbz.download.DownloaderManager
import cn.xybbz.download.core.DownloaderConfig
import cn.xybbz.download.core.HttpClientFactory
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.platform.ContextWrapper
import io.ktor.client.HttpClient
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Singleton

@Module
@Configuration
class DownloadModule {

    @Singleton
    fun downLoadManager(
        contextWrapper: ContextWrapper,
        db: LocalDatabaseClient,
        settingsManager: SettingsManager,
        dataSourceManager: DataSourceManager
    ): DownloaderManager {
        val settings = settingsManager.get()
        val downLoadManager =
            DownloaderManager(
                contextWrapper,
                db.downloadDao,
                // 自定义下载目录为空时沿用平台默认目录；目录不可用的情况由下载引擎在执行时回落到默认目录。
                config = DownloaderConfig.Builder(contextWrapper)
                    .setMaxConcurrentDownloads(settings.maxConcurrentDownloads)
                    .setFinalDirectory(settings.downloadFilePath)
                    .build(),
                httpClientFactory = object : HttpClientFactory {
                    override fun createHttpClient(): HttpClient {
                        return dataSourceManager.getHttpClient()
                    }

                    override fun releaseHttpClient(client: HttpClient) {
                        // 这里返回的是数据源层共享 HttpClient，下载任务结束不能关闭它。
                    }
                }
            )
        return downLoadManager;
    }
}
