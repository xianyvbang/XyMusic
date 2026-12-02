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

import cn.xybbz.config.music.AudioFadeController
import cn.xybbz.config.network.NetWorkMonitor
import cn.xybbz.config.setting.LanguagePlatformManager
import cn.xybbz.config.setting.SettingsManager
import cn.xybbz.localdata.config.LocalDatabaseClient
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Singleton


@Module
@Configuration
class SettingsModule {

    @Singleton
    fun settingsManager(
        db: LocalDatabaseClient,
        audioFadeController: AudioFadeController,
        netWorkMonitor: NetWorkMonitor,
        languagePlatformManager: LanguagePlatformManager
    ): SettingsManager {
        // 构造期不再同步读库：首帧所需设置由 SettingsManager 在后台读取完成后再打开就绪门闩，
        // 避免在 DI 解析时阻塞主线程打开数据库并执行迁移。
        return SettingsManager(
            db = db,
            audioFadeController = audioFadeController,
            netWorkMonitor = netWorkMonitor,
            languagePlatformManager = languagePlatformManager
        )
    }
}
