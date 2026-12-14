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

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import cn.xybbz.platform.ContextWrapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 用户偏好设置存储。
 * 使用 DataStore Preferences 单 key JSON 保存 [XySettings]，
 * 写入通过 edit 事务完成，避免读改写竞态。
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
        private val KEY = stringPreferencesKey("xy_settings_json")
    }

    /**
     * 容忍未知与缺失字段的编解码器，便于后续增删偏好字段。
     */
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    /**
     * 进程内唯一 DataStore 实例，文件损坏时回退空配置。
     */
    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.createWithPath(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { settingsDataStoreFilePath(contextWrapper, FILE_NAME) }
    )

    /**
     * 偏好变化流，内容相同不重复下发。
     */
    val settings: Flow<XySettings> = dataStore.data.map { it.decode() }.distinctUntilChanged()

    /**
     * 读取当前偏好快照。
     */
    suspend fun read(): XySettings = dataStore.data.first().decode()

    /**
     * 原子读改写偏好，返回写入后的值。
     */
    suspend fun update(transform: (XySettings) -> XySettings): XySettings {
        return dataStore.edit { prefs ->
            prefs[KEY] = json.encodeToString(transform(prefs.decode()))
        }.decode()
    }

    /**
     * 解析偏好 JSON，解析失败按默认值兜底。
     */
    private fun Preferences.decode(): XySettings {
        val text = this[KEY] ?: return XySettings()
        return runCatching { json.decodeFromString<XySettings>(text) }.getOrNull() ?: XySettings()
    }
}
