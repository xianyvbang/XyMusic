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

package cn.xybbz.localdata.store

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import cn.xybbz.platform.json.baseJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * 以单个 JSON 字符串持久化数据类的通用偏好存储。
 * 负责 JSON 编解码、默认值兜底以及基于 [PreferenceDataStore] 的原子读写。
 *
 * @param store 底层 DataStore 封装。
 * @param key 数据在 Preferences 中的 key。
 * @param serializer 数据类的序列化器。
 * @param defaultProvider 没有数据或解析失败时使用的默认值来源。
 */
class JsonPreferenceStore<T>(
    private val store: PreferenceDataStore,
    key: String,
    private val serializer: KSerializer<T>,
    private val defaultProvider: () -> T,
) {

    /**
     * 容忍未知与缺失字段的编解码器，便于后续增删字段。
     *
     * 基础配置来自 [baseJson]，这里额外开启 coerceInputValues：
     * 枚举等字段出现未知值时回退默认值，避免单个字段异常导致整份偏好被重置。
     */
    private val json = Json(from = baseJson) {
        coerceInputValues = true
    }

    /**
     * 数据在 Preferences 中对应的 key。
     */
    private val preferencesKey = stringPreferencesKey(key)

    /**
     * 数据变化流，内容相同不重复下发。
     */
    val value: Flow<T> = store.data.map { it.decode() }.distinctUntilChanged()

    /**
     * 读取当前数据快照。
     */
    suspend fun read(): T = store.read().decode()

    /**
     * 原子读改写数据，返回写入后的值。
     */
    suspend fun update(transform: (T) -> T): T {
        val preferences = store.edit { prefs ->
            prefs[preferencesKey] = json.encodeToString(serializer, transform(prefs.decode()))
        }
        return preferences.decode()
    }

    /**
     * 解析 JSON 字符串，缺失或解析失败时回退默认值。
     */
    private fun Preferences.decode(): T {
        val text = this[preferencesKey] ?: return defaultProvider()
        return runCatching { json.decodeFromString(serializer, text) }.getOrNull() ?: defaultProvider()
    }
}
