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

import cn.xybbz.platform.ContextWrapper
import okio.Path
import okio.Path.Companion.toPath
import java.io.File

/**
 * 桌面端设置文件落在应用数据根目录。
 */
internal actual fun settingsDataStoreFilePath(contextWrapper: ContextWrapper, fileName: String): Path {
    // DataStore 只负责创建文件本身，父目录需要提前存在
    contextWrapper.dataDirectory.mkdirs()
    return File(contextWrapper.dataDirectory, fileName).absolutePath.toPath()
}
