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

package cn.xybbz.localdata.data.setting

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import cn.xybbz.localdata.store.JsonPreferenceStore
import cn.xybbz.localdata.store.PreferenceDataStore
import cn.xybbz.platform.ContextWrapper
import kotlinx.coroutines.flow.Flow

/**
 * 用户偏好设置存储。
 * 通用 DataStore 的创建与读写由 localdata.store 提供，这里只绑定文件名、key 与数据模型。
 */
class SettingsStore(contextWrapper: ContextWrapper) {

    companion object {
        /**
         * DataStore 文件名。
         */
        private const val FILE_NAME = "xy_settings.preferences_pb"

        /**
         * 偏好 JSON 在 Preferences 中的 key。
         */
        private const val KEY = "xy_settings_json"
    }

    /**
     * 偏好存储，文件损坏时回退空配置。
     */
    private val store = JsonPreferenceStore(
        store = PreferenceDataStore(
            fileName = FILE_NAME,
            contextWrapper = contextWrapper,
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
        ),
        key = KEY,
        serializer = XySettings.serializer(),
        defaultProvider = { XySettings() }
    )

    /**
     * 偏好变化流，内容相同不重复下发。
     */
    val settings: Flow<XySettings> = store.value

    /**
     * 读取当前偏好快照。
     */
    suspend fun read(): XySettings = store.read()

    /**
     * 原子读改写偏好，返回写入后的值。
     */
    suspend fun update(transform: (XySettings) -> XySettings): XySettings = store.update(transform)
}
