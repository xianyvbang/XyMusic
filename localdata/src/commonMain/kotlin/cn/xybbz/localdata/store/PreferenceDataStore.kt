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

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import cn.xybbz.platform.ContextWrapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * 通用 DataStore Preferences 封装。
 * 统一文件位置、损坏兜底策略以及读写入口，业务层只关心自己的 key 与数据转换。
 *
 * @param fileName DataStore 文件名，各业务使用独立文件避免互相影响。
 * @param contextWrapper 平台上下文，用于解析文件所在目录。
 * @param corruptionHandler 文件损坏时的兜底策略，为空时沿用 DataStore 默认行为。
 */
class PreferenceDataStore(
    fileName: String,
    contextWrapper: ContextWrapper,
    corruptionHandler: ReplaceFileCorruptionHandler<Preferences>? = null,
) {

    /**
     * 进程内唯一的 DataStore 实例。
     */
    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.createWithPath(
        corruptionHandler = corruptionHandler,
        produceFile = { preferenceDataStoreFilePath(contextWrapper, fileName) }
    )

    /**
     * 偏好变化流。
     */
    val data: Flow<Preferences> = dataStore.data

    /**
     * 读取当前偏好快照。
     */
    suspend fun read(): Preferences = dataStore.data.first()

    /**
     * 原子读改写偏好，返回写入后的快照。
     */
    suspend fun edit(transform: (MutablePreferences) -> Unit): Preferences {
        return dataStore.edit { prefs -> transform(prefs) }
    }
}
