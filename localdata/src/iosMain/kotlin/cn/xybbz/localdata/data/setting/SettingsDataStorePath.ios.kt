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

import cn.xybbz.database.documentDirectory
import cn.xybbz.platform.ContextWrapper
import okio.Path
import okio.Path.Companion.toPath

/**
 * iOS 平台设置文件落在应用文档目录，与本地数据库同目录。
 */
internal actual fun settingsDataStoreFilePath(contextWrapper: ContextWrapper, fileName: String): Path =
    "${documentDirectory()}/$fileName".toPath()
